package cn.lsnh.neoecocompat.workstation;

import appeng.api.config.Actionable;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridMultiblock;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionSource;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEFluidKey;
import appeng.api.storage.StorageHelper;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import cn.dancingsnow.neoecoae.all.NERecipeTypes;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;

/**
 * Coolant Input Hatch supporting ECO's Network Pull Card (neoecoae:network_pull_card).
 * When the Network Pull Card is installed, automatically refills coolant from the ME network.
 */
public class TieredWorkstationInputHatchBlockEntity extends AENetworkedBlockEntity {
    public static final ResourceLocation NETWORK_PULL_CARD_ID =
        ResourceLocation.fromNamespaceAndPath("neoecoae", "network_pull_card");

    private final WorkstationTier tier;
    @Nullable
    private BlockPos controllerPos;
    private FluidStack markedCoolant = FluidStack.EMPTY;
    private long targetAmount;
    private long lastTankSyncTick = -1L;

    public final FluidTank tank;
    private final ItemStackHandler upgradeInventory = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) { return 1; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return isNetworkPullCard(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            markForUpdate();
        }
    };

    public TieredWorkstationInputHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.tier = state.getBlock() instanceof TieredWorkstationInputHatchBlock b ? b.getTier() : WorkstationTier.COMPACT;
        this.targetAmount = Math.min(64_000L, tier.hatchCapacity());
        this.tank = new FluidTank(tier.hatchCapacity(), this::isValidCoolant) {
            @Override
            protected void onContentsChanged() {
                setChanged();
                if (level != null) {
                    long tick = level.getGameTime();
                    if (lastTankSyncTick < 0L || tick - lastTankSyncTick >= 10L) {
                        lastTankSyncTick = tick;
                        markForUpdate();
                    }
                }
                var c = controller();
                if (c != null) {
                    c.onCompatCoolantChanged();
                }
            }
        };
        getMainNode()
            .setFlags(GridFlags.MULTIBLOCK)
            .setIdlePowerUsage(0)
            .addService(IGridMultiblock.class, this::getMultiblockNodes);
        onGridConnectableSidesChanged();
    }

    private Iterator<IGridNode> getMultiblockNodes() {
        var c = controller();
        if (c != null) return c.getMultiblockNodes();
        IGridNode self = getMainNode().getNode();
        return self != null ? Collections.singleton(self).iterator() : Collections.emptyIterator();
    }

    @Override
    public void onReady() {
        if (getMainNode().isReady()) return;
        super.onReady();
        onGridConnectableSidesChanged();
    }

    public WorkstationTier getTier() { return tier; }

    @Nullable
    public BlockPos getControllerPos() { return controllerPos; }

    public IItemHandlerModifiable getUpgradeInventory() { return upgradeInventory; }

    public static boolean isNetworkPullCard(ItemStack stack) {
        return !stack.isEmpty() && NETWORK_PULL_CARD_ID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    public boolean hasNetworkPullCard() {
        return isNetworkPullCard(upgradeInventory.getStackInSlot(0));
    }

    public FluidStack getMarkedCoolant() { return markedCoolant.copy(); }

    public long getTargetAmount() { return targetAmount; }

    public void setTargetAmount(long amount) {
        long bounded = Math.clamp(amount, 0L, tank.getCapacity());
        if (targetAmount != bounded) {
            targetAmount = bounded;
            setChanged();
            markForUpdate();
            var c = controller();
            if (c != null) {
                c.onInputHatchTargetChanged();
            }
        }
    }

    public boolean isControlledBySmartCooling() {
        var c = controller();
        return c != null && c.hasSmartCoolingModule();
    }

    public void setMarkedCoolant(FluidStack fluid) {
        if (!fluid.isEmpty() && !isValidCoolant(fluid)) return;
        FluidStack normalized = fluid.isEmpty() ? FluidStack.EMPTY : fluid.copyWithAmount(1);
        if (FluidStack.matches(markedCoolant, normalized)) return;
        markedCoolant = normalized;
        if (!normalized.isEmpty() && targetAmount <= 0L) {
            targetAmount = Math.min(64_000L, tank.getCapacity());
        }
        setChanged();
        markForUpdate();
    }

    public void markCurrentTankFluid() {
        if (!tank.isEmpty()) {
            setMarkedCoolant(tank.getFluid());
        } else {
            setMarkedCoolant(FluidStack.EMPTY);
        }
    }

    public boolean isNetworkOnline() {
        return getMainNode().isActive() && getMainNode().getGrid() != null;
    }

    public void dropContents() {
        if (level == null || level.isClientSide) return;
        ItemStack card = upgradeInventory.getStackInSlot(0);
        if (!card.isEmpty()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, card.copy());
            upgradeInventory.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    public void attach(@Nullable BlockPos controllerPos) {
        boolean changed = !Objects.equals(this.controllerPos, controllerPos);
        this.controllerPos = controllerPos;
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(TieredWorkstationInputHatchBlock.FORMED)) {
                BlockState next = state.setValue(TieredWorkstationInputHatchBlock.FORMED, controllerPos != null);
                if (next != state) {
                    level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
                }
            }
            if (changed) {
                if (getMainNode().isReady()) onGridConnectableSidesChanged();
                markForUpdate();
            }
        }
    }

    @Nullable
    private TieredWorkstationControllerBlockEntity controller() {
        if (controllerPos == null || level == null || !level.hasChunkAt(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof TieredWorkstationControllerBlockEntity c && c.isFormed() ? c : null;
    }

    public boolean isValidCoolant(FluidStack fluid) {
        if (fluid.isEmpty() || level == null) return false;
        for (var holder : level.getRecipeManager().getAllRecipesFor(NERecipeTypes.COOLING.get())) {
            if (holder.value().input().ingredient().test(fluid)) {
                return true;
            }
        }
        return false;
    }

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;

        // When ECO's Smart Cooling Module is installed, hand off all ME coolant pulling to it
        // (Smart Cooling reads our targetAmount as its stock ceiling so the two never fight).
        if (isControlledBySmartCooling()) {
            return;
        }

        // Network Pull Card mode: automatically pull marked (or current tank) coolant from ME network every second
        if (hasNetworkPullCard()) {
            if (serverLevel.getGameTime() % 20 == 0 && getMainNode().isActive()) {
                pullFromNetwork();
            }
            return;
        }

        // Adjacent pipe/tank transfer mode
        if (tank.getSpace() <= 0 || serverLevel.getGameTime() % 5 != 0) return;
        var c = controller();
        EnumSet<Direction> internal = c != null ? c.getInternalConnections(worldPosition) : EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (internal.contains(side)) continue;
            BlockPos adj = worldPosition.relative(side);
            if (!serverLevel.hasChunkAt(adj)) continue;
            IFluidHandler source = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK, adj, side.getOpposite());
            if (source != null && !FluidUtil.tryFluidTransfer(tank, source, tank.getSpace(), true).isEmpty()) {
                return;
            }
        }
    }

    private void pullFromNetwork() {
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        var storage = grid.getStorageService().getInventory();
        var energy = grid.getEnergyService();
        var source = IActionSource.ofMachine(this);

        FluidStack desired = !markedCoolant.isEmpty() ? markedCoolant : tank.getFluid();
        if (desired.isEmpty() || !isValidCoolant(desired)) return;

        // If marked fluid changed while tank holds an older coolant, return old coolant to ME first
        if (!markedCoolant.isEmpty() && !tank.isEmpty()
            && !FluidStack.isSameFluidSameComponents(tank.getFluid(), markedCoolant)) {
            AEFluidKey oldKey = AEFluidKey.of(tank.getFluid());
            long inserted = storage.insert(oldKey, tank.getFluidAmount(), Actionable.MODULATE, source);
            if (inserted > 0) {
                tank.drain((int) inserted, IFluidHandler.FluidAction.EXECUTE);
            }
            if (!tank.isEmpty()) return;
        }

        int desiredStock = (int) Math.clamp(targetAmount, 0L, tank.getCapacity());
        int current = tank.getFluidAmount();
        if (current < desiredStock) {
            int toPull = Math.min(desiredStock - current, tank.getSpace());
            if (toPull > 0) {
                AEFluidKey key = AEFluidKey.of(desired);
                long extracted = StorageHelper.poweredExtraction(energy, storage, key, toPull, source);
                if (extracted > 0) {
                    tank.fill(key.toStack((int) extracted), IFluidHandler.FluidAction.EXECUTE);
                }
            }
        } else if (current > desiredStock && !tank.isEmpty()) {
            int excess = current - desiredStock;
            AEFluidKey key = AEFluidKey.of(tank.getFluid());
            long returned = storage.insert(key, excess, Actionable.MODULATE, source);
            if (returned > 0) {
                tank.drain((int) returned, IFluidHandler.FluidAction.EXECUTE);
            }
        }
    }

    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return TieredHatchUI.createInputHatchUI(this, holder.player);
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        var c = controller();
        return c != null ? c.getInternalConnections(worldPosition) : EnumSet.noneOf(Direction.class);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.NONE;
    }

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        tank.writeToNBT(registries, data);
        data.put("upgrades", upgradeInventory.serializeNBT(registries));
        data.put("markedCoolant", markedCoolant.saveOptional(registries));
        data.putLong("targetAmount", targetAmount);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        tank.readFromNBT(registries, data);
        if (data.contains("upgrades")) {
            upgradeInventory.deserializeNBT(registries, data.getCompound("upgrades"));
        }
        markedCoolant = FluidStack.parseOptional(registries, data.getCompound("markedCoolant"));
        if (!markedCoolant.isEmpty()) markedCoolant.setAmount(1);
        targetAmount = data.contains("targetAmount")
            ? Math.clamp(data.getLong("targetAmount"), 0L, tank.getCapacity())
            : Math.min(64_000L, tank.getCapacity());
    }
}
