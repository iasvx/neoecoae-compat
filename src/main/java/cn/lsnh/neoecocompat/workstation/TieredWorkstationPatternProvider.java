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
import cn.dancingsnow.neoecoae.api.me.provider.ECOParallelCraftingProvider;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;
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
 * Implements ECOParallelCraftingProvider for massive batched dispatch (up to 2,147,483,647 on Mega!).
 */
public final class TieredWorkstationPatternProvider extends PatternProviderLogic
    implements ECOParallelCraftingProvider, IUpgradeableObject {

    private final TieredWorkstationInterfaceBlockEntity host;
    private final WorkstationTier tier;
    private final IUpgradeInventory capacityUpgrades;
    private final InternalInventory visiblePatternInventory = new EffectivePatternInventory();

    private List<IPatternDetails> compatiblePatterns = List.of();
    private Set<IPatternDetails> compatiblePatternSet = Set.of();
    private boolean dirty = true;
    private Object lastRecipes;
    @Nullable
    private TieredWorkstationControllerBlockEntity lastController;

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
        if (!dirty && lastController == controller && lastRecipes == recipes) {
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
        compatiblePatterns = List.copyOf(result);
        compatiblePatternSet = new HashSet<>(result);
        lastController = controller;
        lastRecipes = recipes;
        dirty = false;
        return compatiblePatterns;
    }

    @Override
    public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs) {
        var controller = host.controller();
        if (!canDispatch(controller, pattern)) return false;
        boolean accepted = controller.acceptPattern(pattern, inputs, true);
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

    @Override
    public boolean eco$pushPatternBatch(
        IPatternDetails pattern,
        KeyCounter[] inputTotal,
        long craftCount,
        @Nullable UUID craftingJobId
    ) {
        var controller = host.controller();
        if (!canDispatch(controller, pattern)) return false;
        boolean accepted = controller.acceptPatternBatch(pattern, inputTotal, craftCount, craftingJobId);
        if (accepted) {
            onPatternAccepted(pattern);
        }
        return accepted;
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

    private boolean canDispatch(@Nullable TieredWorkstationControllerBlockEntity controller, IPatternDetails pattern) {
        if (controller == null || !host.getMainNode().isActive() || isCraftingLocked()) return false;
        getAvailablePatterns();
        if (!compatiblePatternSet.contains(pattern)) return false;
        if (!isBlocking()) return true;
        return !controller.containsPendingPatternInput(patternInputKeys(pattern));
    }

    private boolean isCraftingLocked() {
        return getCraftingLockedReason() != LockCraftingMode.NONE;
    }

    private void onPatternAccepted(IPatternDetails pattern) {
        ((PatternProviderLogicInvoker) (Object) this).neoecoaeCompat$onPushPatternSuccess(pattern);
    }

    private static Set<AEKey> patternInputKeys(IPatternDetails pattern) {
        Set<AEKey> result = new HashSet<>();
        for (IPatternDetails.IInput input : pattern.getInputs()) {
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
            return canInsertPattern(slot) && getMenuPatternInventory().isItemValid(slot, stack);
        }

        @Override
        public void sendChangeNotification(int slot) {
            getMenuPatternInventory().sendChangeNotification(slot);
        }
    }
}
