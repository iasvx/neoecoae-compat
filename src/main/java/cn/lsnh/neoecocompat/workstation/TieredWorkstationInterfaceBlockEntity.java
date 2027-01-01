package cn.lsnh.neoecocompat.workstation;

import appeng.api.config.AccessRestriction;
import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnit;
import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridMultiblock;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridNodeListener;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEItemKey;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.blockentity.powersink.IExternalPowerSink;
import appeng.helpers.ForgeEnergyAdapter;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.ISubMenu;
import appeng.menu.MenuOpener;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.integration.ae2.AE2PatternIntrospection;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationModule;
import cn.lsnh.neoecocompat.ModMenus;
import cn.lsnh.neoecocompat.compat.ae2pattern.PatternDiskBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Pattern Bus for Compact and Mega Integrated Working Stations.
 * Always exposes all 6 sides as AE2 grid-connectable (matching ECO's vanilla Pattern Bus),
 * so AE2 cables AND AE2 Lightning Tech (ae2lt) Overload Frequency Cards connect seamlessly
 * both before and after multiblock formation, and forwards FE/wireless energy directly to the controller.
 */
public class TieredWorkstationInterfaceBlockEntity extends AENetworkedBlockEntity
    implements PatternProviderLogicHost, IUpgradeableObject, IExternalPowerSink {

    private final WorkstationTier tier;
    private final TieredWorkstationPatternProvider provider;
    private final IEnergyStorage energyAdapter = new ForgeEnergyAdapter(this);
    @Nullable
    private BlockPos controllerPos;
    private boolean syncedWhenNodeReady;
    private long lastReloadGeneration = -1L;
    private long lastAdvertisedDiskRevision = -1L;
    @Nullable
    private PatternDiskBridge.TrackedDiskHolder diskHolder;
    @Nullable
    private PatternDiskBridge.DiskTerminalView diskTerminalView;
    private long diskTerminalViewRevision = -1L;
    @Nullable
    private InternalInventory terminalPatternInventory;
    private long terminalPatternInventoryRevision = -1L;

    public TieredWorkstationInterfaceBlockEntity(
        BlockEntityType<?> type,
        BlockPos pos,
        BlockState state,
        WorkstationTier tier
    ) {
        super(type, pos, state);
        this.tier = tier;
        this.provider = new TieredWorkstationPatternProvider(this, tier);
        // Restore multiblock + channel flags AND register IGridMultiblock service so AE2 initializes the node cleanly
        getMainNode()
            .setFlags(GridFlags.MULTIBLOCK, GridFlags.REQUIRE_CHANNEL)
            .setIdlePowerUsage(1.0D)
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
        if (controllerPos != null) {
            syncedWhenNodeReady = true;
            provider.updatePatterns();
            ICraftingProvider.requestUpdate(getMainNode());
        }
    }

    @Override
    public void onMainNodeStateChanged(IGridNodeListener.State reason) {
        super.onMainNodeStateChanged(reason);
        if (level != null && !level.isClientSide) {
            provider.onMainNodeStateChanged();
        }
    }

    public void serverTick() {
        if (level == null || level.isClientSide) return;
        provider.updateRedstoneState();
        long reloadGen = AE2PatternIntrospection.reloadGeneration();
        long diskRev = diskRevision();
        boolean reloadChanged = lastReloadGeneration >= 0L && reloadGen != lastReloadGeneration;
        boolean diskChanged = lastAdvertisedDiskRevision >= 0L && diskRev != lastAdvertisedDiskRevision;
        if (reloadChanged) {
            provider.updatePatterns();
        } else if (diskChanged) {
            provider.onDiskChanged();
        }
        lastReloadGeneration = reloadGen;
        lastAdvertisedDiskRevision = diskRev;
    }

    @Nullable
    private PatternDiskBridge.TrackedDiskHolder diskHolder() {
        PatternDiskBridge.TrackedDiskHolder current = diskHolder;
        if (current == null && PatternDiskBridge.isAvailable()) {
            current = PatternDiskBridge.track(
                provider.getPatternInv(),
                () -> getMainNode().getGrid(),
                this::getLevel
            );
            diskHolder = current;
        }
        return current;
    }

    public long diskRevision() {
        var holder = diskHolder();
        return holder == null ? 0L : holder.revision();
    }

    public List<IPatternDetails> decodeDiskPatterns() {
        var holder = diskHolder();
        return holder == null ? List.of() : holder.decode(getLevel());
    }

    public boolean ownsAuxiliary(ItemStack stack) {
        var holder = diskHolder();
        return (holder != null && holder.ownsAuxiliary(stack))
            || PatternDiskBridge.isAuxiliaryContainer(stack);
    }

    public void onPatternSlotChanged(int slot) {
        var holder = diskHolder();
        if (holder != null) {
            holder.slotChanged(slot);
        }
        lastAdvertisedDiskRevision = diskRevision();
    }

    @Override
    public InternalInventory getTerminalPatternInventory() {
        PatternDiskBridge.DiskTerminalView view = diskTerminalView();
        if (view == null) {
            return PatternProviderLogicHost.super.getTerminalPatternInventory();
        }
        long rev = diskRevision();
        if (terminalPatternInventory == null || terminalPatternInventoryRevision != rev) {
            InternalInventory combined = view.withHostRows(provider.getPatternInv());
            if (combined == null) {
                return PatternProviderLogicHost.super.getTerminalPatternInventory();
            }
            terminalPatternInventory = combined;
            terminalPatternInventoryRevision = rev;
        }
        return terminalPatternInventory;
    }

    @Nullable
    private PatternDiskBridge.DiskTerminalView diskTerminalView() {
        if (!(level instanceof ServerLevel) || !PatternDiskBridge.isAvailable()) {
            return null;
        }
        long rev = diskRevision();
        PatternDiskBridge.DiskTerminalView current = diskTerminalView;
        if (current != null) {
            if (diskTerminalViewRevision != rev) {
                current.invalidate();
                diskTerminalViewRevision = rev;
            }
            return current;
        }
        current = PatternDiskBridge.terminalView(
            provider.getPatternInv(),
            () -> getMainNode().getGrid(),
            this,
            this::saveChanges,
            this::getLevel
        );
        if (current != null) {
            diskTerminalView = current;
            diskTerminalViewRevision = rev;
        }
        return current;
    }

    public void onNeighborRedstoneChanged() {
        if (level != null && !level.isClientSide) {
            provider.updateRedstoneState();
        }
    }

    public WorkstationTier getTier() { return tier; }

    public TieredWorkstationPatternProvider getWorkstationProvider() { return provider; }

    @Nullable
    public BlockPos getControllerPos() { return controllerPos; }

    @Nullable
    public TieredWorkstationControllerBlockEntity controller() {
        if (controllerPos == null || level == null || !level.hasChunkAt(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof TieredWorkstationControllerBlockEntity c && c.isFormed() ? c : null;
    }

    public void attach(@Nullable BlockPos controllerPos) {
        boolean changed = !Objects.equals(this.controllerPos, controllerPos);
        this.controllerPos = controllerPos;
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(TieredWorkstationInterfaceBlock.FORMED)) {
                BlockState next = state.setValue(TieredWorkstationInterfaceBlock.FORMED, controllerPos != null);
                if (next != state) {
                    level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
                }
            }
            boolean needsReadySync = controllerPos != null && getMainNode().isReady() && !syncedWhenNodeReady;
            if (controllerPos == null) {
                syncedWhenNodeReady = false;
            }
            if (changed || needsReadySync) {
                if (getMainNode().isReady()) {
                    syncedWhenNodeReady = controllerPos != null;
                    onGridConnectableSidesChanged();
                }
                provider.updatePatterns();
                ICraftingProvider.requestUpdate(getMainNode());
                level.invalidateCapabilities(worldPosition);
                markForUpdate();
            }
        }
    }

    public void dropContents() {
        if (level == null || level.isClientSide) return;
        var patterns = provider.getMenuPatternInventory();
        for (int i = 0; i < patterns.size(); i++) {
            ItemStack stack = patterns.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack.copy());
                patterns.setItemDirect(i, ItemStack.EMPTY);
            }
        }
        var upgrades = provider.getUpgrades();
        for (int i = 0; i < upgrades.size(); i++) {
            ItemStack stack = upgrades.getStackInSlot(i);
            if (!stack.isEmpty()) {
                Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack.copy());
                upgrades.setItemDirect(i, ItemStack.EMPTY);
            }
        }
    }

    @Override
    public int getPriority() {
        return PatternProviderLogicHost.super.getPriority();
    }

    @Override
    public PatternProviderLogic getLogic() {
        return provider;
    }

    @Override
    public EnumSet<Direction> getTargets() {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public BlockEntity getBlockEntity() {
        return this;
    }

    @Override
    public void saveChanges() {
        super.saveChanges();
    }

    @Override
    public AEItemKey getTerminalIcon() {
        return AEItemKey.of(getBlockState().getBlock().asItem());
    }

    public void onControllerModuleChanged() {
        if (level != null && !level.isClientSide) {
            saveChanges();
            provider.updatePatterns();
            ICraftingProvider.requestUpdate(getMainNode());
            markForUpdate();
        }
    }

    public static ECOWorkstationModules.Module resolveCompactTerminalModule(ItemStack cardStack) {
        if (cardStack == null || cardStack.isEmpty() || !LargeWorkstationModule.isUpgradeCard(cardStack)) {
            return ECOWorkstationModules.builtin(LargeWorkstationModule.REGULAR);
        }
        return ECOWorkstationModules.fromCard(cardStack);
    }

    private ECOWorkstationModules.Module installedCompactModule() {
        var ctrl = controller();
        if (ctrl == null) {
            return ECOWorkstationModules.builtin(LargeWorkstationModule.REGULAR);
        }
        return resolveCompactTerminalModule(ctrl.getModuleInventory().getStackInSlot(0));
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        Component baseName = hasCustomName()
            ? getCustomName()
            : Component.translatable(getBlockState().getBlock().getDescriptionId());
        if (tier == WorkstationTier.COMPACT) {
            ECOWorkstationModules.Module module = installedCompactModule();
            Component label = Component.empty()
                .append(module.shortTitle())
                .append(" · ")
                .append(baseName);
            return new PatternContainerGroup(
                getTerminalIcon(),
                label,
                List.of(Component.translatable("gui.neoecoae.workstation.module_current", module.title()))
            );
        }
        return new PatternContainerGroup(getTerminalIcon(), baseName, List.of());
    }

    @Override
    public ItemStack getMainMenuIcon() {
        return new ItemStack(getBlockState().getBlock().asItem());
    }

    @Override
    public void returnToMainMenu(Player player, ISubMenu subMenu) {
        MenuOpener.returnTo(
            tier == WorkstationTier.COMPACT ? ModMenus.COMPACT_INTERFACE.get() : ModMenus.MEGA_INTERFACE.get(),
            player,
            subMenu.getLocator()
        );
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return provider.getUpgrades();
    }

    /** Always expose all sides so AE2 cables & ae2lt Overload Frequency Cards link before and after forming. */
    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        return EnumSet.allOf(Direction.class);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.SMART;
    }

    // ---- External FE / Wireless Power Sink forwarded to controller ----

    @Nullable
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return controller() != null ? energyAdapter : null;
    }

    @Override
    public double getExternalPowerDemand(PowerUnit externalUnit, double maxPowerRequired) {
        var c = controller();
        if (c == null) return 0.0D;
        double demandAe = Math.max(0.0D, c.getAEMaxPower() - c.getAECurrentPower());
        return Math.min(maxPowerRequired, PowerUnit.AE.convertTo(externalUnit, demandAe));
    }

    @Override
    public double injectExternalPower(PowerUnit input, double amt, Actionable mode) {
        var c = controller();
        if (c == null || !Double.isFinite(amt) || amt <= 0.0D) return amt;
        double aeAmt = input.convertTo(PowerUnit.AE, amt);
        double rejectedAe = c.injectAEPower(aeAmt, mode);
        return PowerUnit.AE.convertTo(input, rejectedAe);
    }

    @Override
    public double injectAEPower(double amt, Actionable mode) {
        var c = controller();
        return c == null ? amt : c.injectAEPower(amt, mode);
    }

    @Override
    public double getAEMaxPower() {
        var c = controller();
        return c == null ? 0.0D : c.getAEMaxPower();
    }

    @Override
    public double getAECurrentPower() {
        var c = controller();
        return c == null ? 0.0D : c.getAECurrentPower();
    }

    @Override
    public boolean isAEPublicPowerStorage() {
        return false;
    }

    @Override
    public AccessRestriction getPowerFlow() {
        return AccessRestriction.WRITE;
    }

    @Override
    public double extractAEPower(double amt, Actionable mode, PowerMultiplier multiplier) {
        return 0.0D;
    }

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        provider.writeToNBT(data, registries);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        provider.readFromNBT(data, registries);
        var holder = diskHolder;
        if (holder != null) {
            holder.slotChanged(-1);
        }
    }
}
