package cn.lsnh.neoecocompat.workstation;

import appeng.api.config.LockCraftingMode;
import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.inventories.BaseInternalInventory;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.IUpgradeableObject;
import appeng.api.upgrades.UpgradeInventories;
import appeng.core.definitions.AEItems;
import appeng.helpers.patternprovider.PatternProviderLogic;
import appeng.util.inv.AppEngInternalInventory;
import appeng.util.inv.filter.IAEItemFilter;
import cn.dancingsnow.neoecoae.api.me.diagnostics.ECOProcessingTargetProvider;
import cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider;
import cn.dancingsnow.neoecoae.integration.ae2.AE2PatternIntrospection;
import cn.dancingsnow.neoecoae.integration.extendedaeplus.ECOExtendedAEPlusBlocking;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;
import cn.lsnh.neoecocompat.compat.ae2pattern.PatternDiskBridge;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import cn.lsnh.neoecocompat.mixin.PatternProviderLogicInvoker;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * PatternProviderLogic for Compact (base 27, +4 cards x 9 = 63) and Mega (base 54, +8 cards x 27 = 270).
 * Implements ECOParallelCraftingProvider & ECOProcessingTargetProvider, plus optional direct
 * Thunderbolt IBatchCraftingProvider and AE2 Time Tech EulerBatchDispatch$Receiver via gated mixins.
 */
public final class TieredWorkstationPatternProvider extends PatternProviderLogic
    implements ECOParallelCraftingProvider, IUpgradeableObject, ECOProcessingTargetProvider {

    private final TieredWorkstationInterfaceBlockEntity host;
    private final WorkstationTier tier;
    private final IUpgradeInventory capacityUpgrades;
    private final InternalInventory visiblePatternInventory = new EffectivePatternInventory();

    private List<IPatternDetails> compatiblePatterns = List.of();
    private Set<IPatternDetails> compatiblePatternSet = Set.of();
    private boolean dirty = true;
    private Object lastRecipes;
    private long lastReloadGeneration = -1L;
    private long lastDiskRevision = -1L;
    @Nullable
    private TieredWorkstationControllerBlockEntity lastController;
    @Nullable
    private Target processingTarget;

    public TieredWorkstationPatternProvider(TieredWorkstationInterfaceBlockEntity host, WorkstationTier tier) {
        super(host.getMainNode(), host, tier.maxPatternSlots());
        this.host = host;
        this.tier = tier;
        this.capacityUpgrades = UpgradeInventories.forMachine(
            host.getBlockState().getBlock(),
            tier.upgradeSlots(),
            this::onCapacityUpgradesChanged
        );
        if (this.capacityUpgrades instanceof AppEngInternalInventory inv) {
            inv.setFilter(new IAEItemFilter() {
                @Override
                public boolean allowInsert(InternalInventory inventory, int slot, ItemStack stack) {
                    return capacityUpgrades.getInstalledUpgrades(stack.getItem())
                        < capacityUpgrades.getMaxInstalled(stack.getItem());
                }

                @Override
                public boolean allowExtract(InternalInventory inventory, int slot, int amount) {
                    return !AEItems.CAPACITY_CARD.is(inventory.getStackInSlot(slot)) || canRemoveCapacityCard();
                }
            });
        }
        disableSmartDoubling();
    }

    public WorkstationTier getTier() { return tier; }

    @Override
    @Nullable
    public Target neoecoae$getProcessingTarget() {
        return processingTarget;
    }

    @Override
    public InternalInventory getPatternInv() {
        return visiblePatternInventory;
    }

    public InternalInventory getMenuPatternInventory() {
        return super.getPatternInv();
    }

    @Override
    public IUpgradeInventory getUpgrades() {
        return capacityUpgrades;
    }

    public int getUnlockedPatternRows() {
        int cards = Math.clamp(capacityUpgrades.getInstalledUpgrades(AEItems.CAPACITY_CARD), 0, tier.maxCapacityCards());
        return tier.basePatternRows() + cards * tier.rowsPerCapacityCard();
    }

    public boolean canInsertPattern(int slot) {
        return slot >= 0 && slot < getUnlockedPatternRows() * WorkstationTier.PATTERN_COLUMNS;
    }

    public boolean canRemoveCapacityCard() {
        int rowsAfterRemoval = Math.max(tier.basePatternRows(), getUnlockedPatternRows() - tier.rowsPerCapacityCard());
        var inv = super.getPatternInv();
        for (int slot = rowsAfterRemoval * WorkstationTier.PATTERN_COLUMNS; slot < tier.maxPatternSlots(); slot++) {
            if (!inv.getStackInSlot(slot).isEmpty()) return false;
        }
        return true;
    }

    public int getRequiredPatternRows() {
        var inv = super.getPatternInv();
        for (int slot = inv.size() - 1; slot >= 0; slot--) {
            if (!inv.getStackInSlot(slot).isEmpty()) {
                return Math.max(getUnlockedPatternRows(), slot / WorkstationTier.PATTERN_COLUMNS + 1);
            }
        }
        return getUnlockedPatternRows();
    }

    private void onCapacityUpgradesChanged() {
        host.saveChanges();
        dirty = true;
        ICraftingProvider.requestUpdate(host.getMainNode());
        host.markForUpdate();
    }

    @Override
    public void onChangeInventory(AppEngInternalInventory inv, int slot) {
        host.saveChanges();
        host.onPatternSlotChanged(slot);
        disableSmartDoubling();
        dirty = true;
        ICraftingProvider.requestUpdate(host.getMainNode());
    }

    @Override
    public void updatePatterns() {
        disableSmartDoubling();
        dirty = true;
        ICraftingProvider.requestUpdate(host.getMainNode());
    }

    public void onMainNodeStateChanged() {
        dirty = true;
        ICraftingProvider.requestUpdate(host.getMainNode());
    }

    @Override
    public void readFromNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.readFromNBT(tag, registries);
        capacityUpgrades.readFromNBT(tag, "tieredCapacityUpgrades", registries);
        disableSmartDoubling();
        dirty = true;
    }

    private void disableSmartDoubling() {
        var manager = getConfigManager();
        for (var setting : manager.getSettings()) {
            if ("smart_doubling".equals(setting.getName())) {
                @SuppressWarnings("unchecked")
                var toggle = (appeng.api.config.Setting<appeng.api.config.YesNo>) setting;
                if (manager.getSetting(toggle) != appeng.api.config.YesNo.NO) {
                    manager.putSetting(toggle, appeng.api.config.YesNo.NO);
                }
            }
        }
    }

    @Override
    public void writeToNBT(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeToNBT(tag, registries);
        capacityUpgrades.writeToNBT(tag, "tieredCapacityUpgrades", registries);
    }

    @Override
    public PatternContainerGroup getTerminalGroup() {
        return host.getTerminalGroup();
    }

    @Override
    public List<IPatternDetails> getAvailablePatterns() {
        var controller = host.controller();
        if (host.getLevel() == null || controller == null) {
            lastController = null;
            compatiblePatterns = List.of();
            compatiblePatternSet = Set.of();
            return List.of();
        }
        Object recipes = LargeWorkstationRecipes.getSupportedRecipes(host.getLevel());
        long reloadGen = AE2PatternIntrospection.reloadGeneration();
        long diskRev = host.diskRevision();
        if (!dirty && lastController == controller && lastRecipes == recipes
            && lastReloadGeneration == reloadGen && lastDiskRevision == diskRev) {
            return compatiblePatterns;
        }
        List<IPatternDetails> result = new ArrayList<>();
        var inv = super.getPatternInv();
        for (int i = 0; i < inv.size(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) continue;
            IPatternDetails details = PatternDetailsHelper.decodePattern(stack, host.getLevel());
            if (details != null && controller.acceptPattern(details, null, false)) {
                result.add(details);
            }
        }
        for (IPatternDetails details : host.decodeDiskPatterns()) {
            if (details != null && controller.acceptPattern(details, null, false)) {
                result.add(details);
            }
        }
        compatiblePatterns = List.copyOf(result);
        compatiblePatternSet = new HashSet<>(result);
        lastController = controller;
        lastRecipes = recipes;
        lastReloadGeneration = reloadGen;
        lastDiskRevision = diskRev;
        dirty = false;
        return compatiblePatterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
        var controller = host.controller();
        if (!canDispatch(controller, pattern)) return false;
        UUID jobId = Ae2tsCompatBridge.currentDispatchOwner();
        boolean accepted = controller.acceptPattern(pattern, inputs, jobId, host.getBlockPos(), true);
        if (accepted) {
            onPatternAccepted(pattern);
        }
        return accepted;
    }

    @Override
    public int eco$getAvailableParallelSlots() {
        var controller = host.controller();
        if (controller == null || !host.getMainNode().isActive() || !controller.canAcceptPattern()
            || isCraftingLocked() || getAvailablePatterns().isEmpty()) {
            return 0;
        }
        return controller.getMaxBatchParallelism();
    }

    /**
     * Pattern-aware capacity query used by AE2 Time Tech (EulerBatchDispatch$Receiver) and
     * Thunderbolt Core (IBatchCraftingProvider) so capacity matches canDispatch() exactly.
     */
    public long getAvailableParallelSlotsForPattern(@Nullable IPatternDetails pattern) {
        var controller = host.controller();
        if (controller == null || !host.getMainNode().isActive() || !controller.canAcceptPattern()
            || isCraftingLocked()) {
            return 0L;
        }
        if (pattern == null) {
            return getAvailablePatterns().isEmpty() ? 0L : controller.getMaxBatchParallelism();
        }
        if (!canDispatch(controller, pattern)) {
            return 0L;
        }
        return controller.getMaxBatchParallelism();
    }

    @Override
    public boolean eco$pushPatternBatch(
        IPatternDetails pattern,
        KeyCounter[] inputTotal,
        long craftCount,
        @Nullable UUID craftingJobId
    ) {
        var controller = host.controller();
        if (!canDispatch(controller, pattern)) return false;
        UUID effectiveJobId = craftingJobId != null ? craftingJobId : Ae2tsCompatBridge.currentDispatchOwner();
        boolean accepted = controller.acceptPatternBatch(
            pattern, inputTotal, craftCount, effectiveJobId, host.getBlockPos()
        );
        if (accepted) {
            onPatternAccepted(pattern);
        }
        return accepted;
    }

    /**
     * Clamps requested batch copies against Long.MAX_VALUE overflow on every one-copy input and output
     * entry, so Mega's 2.1B parallelism ceiling never causes repeated ArithmeticException rejections.
     */
    public static long clampAcceptedCopiesForOverflow(
        @Nullable IPatternDetails pattern,
        @Nullable KeyCounter[] oneCopySlots,
        long requested
    ) {
        if (requested <= 0L) return 0L;
        long maxSafe = requested;
        if (oneCopySlots != null) {
            for (KeyCounter slot : oneCopySlots) {
                if (slot == null) continue;
                for (var entry : slot) {
                    long amt = entry.getLongValue();
                    if (amt > 1L) {
                        maxSafe = Math.min(maxSafe, Long.MAX_VALUE / amt);
                    }
                }
            }
        }
        if (pattern != null) {
            var outputs = pattern.getOutputs();
            if (outputs != null) {
                for (GenericStack out : outputs) {
                    if (out != null && out.amount() > 1L) {
                        maxSafe = Math.min(maxSafe, Long.MAX_VALUE / out.amount());
                    }
                }
            }
        }
        return Math.max(0L, maxSafe);
    }

    /**
     * Overflow-safe, exception-safe batch push shared by AE2TS EulerBatchDispatch$Receiver and
     * Thunderbolt IBatchCraftingProvider. Never throws RuntimeException and always returns leftover
     * copies in [0, requestedCopies] (required by AE2TS ExactCpuJob to avoid dispatchFailed latch-up).
     */
    public long pushBatchCopies(
        @Nullable IPatternDetails pattern,
        @Nullable KeyCounter[] oneCopySlots,
        long requestedCopies,
        @Nullable UUID jobId
    ) {
        if (requestedCopies <= 0L) return 0L;
        if (pattern == null || oneCopySlots == null) return requestedCopies;
        try {
            long available = getAvailableParallelSlotsForPattern(pattern);
            long accepted = Math.min(requestedCopies, available);
            accepted = clampAcceptedCopiesForOverflow(pattern, oneCopySlots, accepted);
            if (accepted <= 0L) return requestedCopies;

            UUID effectiveJobId = jobId != null ? jobId : Ae2tsCompatBridge.currentDispatchOwner();
            // If hidden recipe extraInputs overflow on a gigantic accepted count, step down cleanly.
            for (int attempt = 0; attempt < 10 && accepted > 0L; attempt++) {
                KeyCounter[] totals = scaleOneCopySlots(oneCopySlots, accepted);
                if (totals != null && eco$pushPatternBatch(pattern, totals, accepted, effectiveJobId)) {
                    return Math.max(0L, requestedCopies - accepted);
                }
                if (accepted == 1L) {
                    break;
                }
                var controller = host.controller();
                if (!canDispatch(controller, pattern)) {
                    break;
                }
                accepted = Math.max(1L, accepted / 16L);
            }
            return requestedCopies;
        } catch (Throwable ignored) {
            return requestedCopies;
        }
    }

    @Nullable
    private static KeyCounter[] scaleOneCopySlots(KeyCounter[] oneCopySlots, long copies) {
        KeyCounter[] totals = new KeyCounter[oneCopySlots.length];
        try {
            for (int slot = 0; slot < oneCopySlots.length; slot++) {
                KeyCounter total = new KeyCounter();
                if (oneCopySlots[slot] != null) {
                    for (var entry : oneCopySlots[slot]) {
                        total.add(entry.getKey(), Math.multiplyExact(entry.getLongValue(), copies));
                    }
                }
                totals[slot] = total;
            }
            return totals;
        } catch (ArithmeticException overflow) {
            return null;
        }
    }

    @Override
    public boolean isBusy() {
        var controller = host.controller();
        return controller == null || !controller.canAcceptPattern() || isCraftingLocked();
    }

    public void onPatternResult(@Nullable GenericStack result) {
        if (result == null) return;
        GenericStack unlockStack = getUnlockStack();
        if (unlockStack == null || !unlockStack.what().equals(result.what()) || result.amount() < unlockStack.amount()) {
            return;
        }
        resetCraftingLock();
    }

    public void onPatternAborted(@Nullable GenericStack expectedResult) {
        if (expectedResult == null) return;
        GenericStack unlockStack = getUnlockStack();
        if (unlockStack != null && unlockStack.what().equals(expectedResult.what())
            && unlockStack.amount() == expectedResult.amount()) {
            resetCraftingLock();
        }
    }

    public void clearStaleResultLock() {
        if (getCraftingLockedReason() == LockCraftingMode.LOCK_UNTIL_RESULT) {
            resetCraftingLock();
        }
    }

    private boolean canDispatch(@Nullable TieredWorkstationControllerBlockEntity controller, IPatternDetails pattern) {
        if (controller == null || !host.getMainNode().isActive() || !controller.canAcceptPattern() || isCraftingLocked()) {
            return false;
        }
        getAvailablePatterns();
        if (!compatiblePatternSet.contains(pattern)) return false;
        if (!isBlocking()) return true;
        // Support ExtendedAE Plus smart blocking (advanced_blocking) identically to NeoECOAE LargeWorkstationPatternProvider.
        if (ECOExtendedAEPlusBlocking.isEnabled(getConfigManager())
            && ECOExtendedAEPlusBlocking.matchesPendingInputs(pattern, controller::containsPendingPatternInput)) {
            return true;
        }
        return !controller.containsPendingPatternInput(patternInputKeys(pattern));
    }

    private boolean isCraftingLocked() {
        return getCraftingLockedReason() != LockCraftingMode.NONE;
    }

    private void onPatternAccepted(IPatternDetails pattern) {
        var controller = host.controller();
        if (controller != null && host.getLevel() != null) {
            processingTarget = new Target(host.getLevel().dimension().location(), controller.getBlockPos());
        }
        ((PatternProviderLogicInvoker) (Object) this).neoecoaeCompat$onPushPatternSuccess(pattern);
    }

    private static Set<AEKey> patternInputKeys(IPatternDetails pattern) {
        Set<AEKey> result = new HashSet<>();
        var inputs = pattern.getInputs();
        if (inputs == null) return result;
        for (IPatternDetails.IInput input : inputs) {
            if (input == null || input.getPossibleInputs() == null) continue;
            for (GenericStack candidate : input.getPossibleInputs()) {
                if (candidate != null && candidate.what() != null) {
                    result.add(candidate.what().dropSecondary());
                }
            }
        }
        return result;
    }

    private final class EffectivePatternInventory extends BaseInternalInventory {
        @Override
        public int size() {
            return getRequiredPatternRows() * WorkstationTier.PATTERN_COLUMNS;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return getMenuPatternInventory().getStackInSlot(slot);
        }

        @Override
        public void setItemDirect(int slot, ItemStack stack) {
            getMenuPatternInventory().setItemDirect(slot, stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return getMenuPatternInventory().getSlotLimit(slot);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return canInsertPattern(slot)
                && (getMenuPatternInventory().isItemValid(slot, stack)
                    || PatternDiskBridge.isAuxiliaryContainer(stack));
        }

        @Override
        public void sendChangeNotification(int slot) {
            getMenuPatternInventory().sendChangeNotification(slot);
        }
    }
}
