package cn.lsnh.neoecocompat.workstation;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridMultiblock;
import appeng.api.networking.IGridNode;
import appeng.api.orientation.BlockOrientation;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.core.definitions.AEItems;
import cn.dancingsnow.neoecoae.util.DrainOnlyFluidHandler;
import com.lowdragmc.lowdraglib2.gui.factory.BlockUIMenuType;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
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
 * Coolant Output Hatch supporting AE2's Overflow Destruction Card (ae2:void_card)
 * with switchable Overflow Void (keep tank full, discard excess) and Complete Void (discard all).
 */
public class TieredWorkstationOutputHatchBlockEntity extends AENetworkedBlockEntity {
    public enum VoidMode {
        OVERFLOW,
        COMPLETE;

        public VoidMode next() {
            return this == OVERFLOW ? COMPLETE : OVERFLOW;
        }
    }

    private final WorkstationTier tier;
    @Nullable
    private BlockPos controllerPos;
    private VoidMode voidMode = VoidMode.OVERFLOW;
    private long lastTankSyncTick = -1L;

    public final FluidTank tank;
    public final IFluidHandler externalHandler;
    private final ItemStackHandler upgradeInventory = new ItemStackHandler(1) {
        @Override
        public int getSlotLimit(int slot) { return 1; }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return !stack.isEmpty() && AEItems.VOID_CARD.is(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            markForUpdate();
        }
    };

    public TieredWorkstationOutputHatchBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        this.tier = state.getBlock() instanceof TieredWorkstationOutputHatchBlock b ? b.getTier() : WorkstationTier.COMPACT;
        this.tank = new FluidTank(tier.hatchCapacity()) {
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
            }
        };
        this.externalHandler = new DrainOnlyFluidHandler(this.tank);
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

    public boolean hasVoidCard() {
        ItemStack card = upgradeInventory.getStackInSlot(0);
        return !card.isEmpty() && AEItems.VOID_CARD.is(card);
    }

    public VoidMode getVoidMode() { return voidMode; }

    public void toggleVoidMode() {
        voidMode = voidMode.next();
        if (hasVoidCard() && voidMode == VoidMode.COMPLETE && !tank.isEmpty()) {
            tank.setFluid(FluidStack.EMPTY);
        }
        setChanged();
        markForUpdate();
    }

    /**
     * Accepts cooling byproduct from the workstation controller, honoring Void Card mode:
     * - No Void Card: requires full space in tank.
     * - OVERFLOW mode: fills whatever fits and voids any excess.
     * - COMPLETE mode: voids all incoming byproduct immediately.
     */
    public boolean acceptByproduct(FluidStack byproduct, boolean simulate) {
        if (byproduct.isEmpty()) return true;
        if (hasVoidCard()) {
            if (voidMode == VoidMode.COMPLETE) {
                return true;
            }
            if (!simulate) {
                tank.fill(byproduct.copy(), IFluidHandler.FluidAction.EXECUTE);
            }
            return true;
        }
        int filled = tank.fill(byproduct.copy(), simulate ? IFluidHandler.FluidAction.SIMULATE : IFluidHandler.FluidAction.EXECUTE);
        return filled >= byproduct.getAmount();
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
            if (state.hasProperty(TieredWorkstationOutputHatchBlock.FORMED)) {
                BlockState next = state.setValue(TieredWorkstationOutputHatchBlock.FORMED, controllerPos != null);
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

    public void serverTick() {
        if (!(level instanceof ServerLevel serverLevel)) return;
        if (hasVoidCard() && voidMode == VoidMode.COMPLETE && !tank.isEmpty()) {
            tank.setFluid(FluidStack.EMPTY);
            return;
        }
        if (tank.isEmpty() || serverLevel.getGameTime() % 5 != 0) return;
        var c = controller();
        EnumSet<Direction> internal = c != null ? c.getInternalConnections(worldPosition) : EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (internal.contains(side)) continue;
            BlockPos adj = worldPosition.relative(side);
            if (!serverLevel.hasChunkAt(adj)) continue;
            IFluidHandler target = serverLevel.getCapability(Capabilities.FluidHandler.BLOCK, adj, side.getOpposite());
            if (target != null && !FluidUtil.tryFluidTransfer(target, tank, tank.getFluidAmount(), true).isEmpty()) {
                return;
            }
        }
    }

    public ModularUI createUI(BlockUIMenuType.BlockUIHolder holder) {
        return TieredHatchUI.createOutputHatchUI(this, holder.player);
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
        data.putString("voidMode", voidMode.name());
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        tank.readFromNBT(registries, data);
        if (data.contains("upgrades")) {
            upgradeInventory.deserializeNBT(registries, data.getCompound("upgrades"));
        }
        if (data.contains("voidMode")) {
            try {
                voidMode = VoidMode.valueOf(data.getString("voidMode"));
            } catch (IllegalArgumentException ignored) {
                voidMode = VoidMode.OVERFLOW;
            }
        }
    }
}
