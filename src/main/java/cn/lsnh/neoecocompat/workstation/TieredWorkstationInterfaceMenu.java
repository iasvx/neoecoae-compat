package cn.lsnh.neoecocompat.workstation;

import appeng.api.inventories.InternalInventory;
import appeng.api.upgrades.IUpgradeInventory;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.SlotSemantic;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.PatternProviderMenu;
import appeng.menu.slot.RestrictedInputSlot;
import cn.lsnh.neoecocompat.compat.ae2pattern.PatternDiskBridge;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Pattern bus menu for Compact (up to 63 patterns, 4 capacity cards) and Mega (up to 270 patterns, 8 capacity cards).
 * Mirrors NeoECOAE's LargeIntegratedWorkingStationPatternProviderMenu so addon mixins (AppFlux / EAEP)
 * cannot duplicate UPGRADE or ENCODED_PATTERN slots during super(...) construction.
 */
public class TieredWorkstationInterfaceMenu extends PatternProviderMenu {
    private final WorkstationTier tier;

    public TieredWorkstationInterfaceMenu(
        MenuType<? extends TieredWorkstationInterfaceMenu> menuType,
        int id,
        Inventory playerInventory,
        PatternProviderLogicHost host,
        WorkstationTier tier
    ) {
        super(menuType, id, playerInventory, host);
        this.tier = tier;

        TieredWorkstationPatternProvider provider = (TieredWorkstationPatternProvider) logic;
        InternalInventory patternInv = provider.getMenuPatternInventory();
        for (int i = 0; i < tier.maxPatternSlots(); i++) {
            super.addSlot(new TieredPatternSlot(patternInv, i, provider), SlotSemantics.ENCODED_PATTERN);
        }
        IUpgradeInventory upgrades = provider.getUpgrades();
        for (int i = 0; i < tier.upgradeSlots(); i++) {
            super.addSlot(new TieredUpgradeSlot(upgrades, i, provider), SlotSemantics.UPGRADE);
        }
    }

    public WorkstationTier getTier() { return tier; }

    public int getPatternSlotCount() {
        return logic.getPatternInv().size();
    }

    public IUpgradeInventory getCapacityUpgrades() {
        return ((TieredWorkstationPatternProvider) logic).getUpgrades();
    }

    /**
     * Always discard superclass/addon-injected STORAGE, ENCODED_PATTERN, and UPGRADE slots.
     * Our constructor adds the exact physical slots via super.addSlot(...) after super returns.
     */
    @Override
    protected Slot addSlot(Slot slot, SlotSemantic semantic) {
        if (semantic == SlotSemantics.STORAGE
            || semantic == SlotSemantics.ENCODED_PATTERN
            || semantic == SlotSemantics.UPGRADE) {
            return slot;
        }
        return super.addSlot(slot, semantic);
    }

    @Override
    protected boolean isValidQuickMoveDestination(Slot slot, ItemStack stack, boolean fromPlayerSide) {
        if (fromPlayerSide) {
            SlotSemantic target = Upgrades.isUpgradeCardItem(stack)
                ? SlotSemantics.UPGRADE : SlotSemantics.ENCODED_PATTERN;
            if (getSlotSemantic(slot) != target) {
                return false;
            }
        }
        return super.isValidQuickMoveDestination(slot, stack, fromPlayerSide);
    }

    private static final class TieredPatternSlot extends RestrictedInputSlot {
        private final TieredWorkstationPatternProvider provider;

        TieredPatternSlot(InternalInventory inv, int index, TieredWorkstationPatternProvider provider) {
            super(PlacableItemType.ENCODED_PATTERN, inv, index);
            this.provider = provider;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return provider.canInsertPattern(getSlotIndex())
                && (super.mayPlace(stack) || PatternDiskBridge.isAuxiliaryContainer(stack));
        }
    }

    private static final class TieredUpgradeSlot extends RestrictedInputSlot {
        private final TieredWorkstationPatternProvider provider;

        TieredUpgradeSlot(IUpgradeInventory inv, int index, TieredWorkstationPatternProvider provider) {
            super(PlacableItemType.UPGRADES, inv, index);
            this.provider = provider;
            setNotDraggable();
        }

        @Override
        public boolean mayPickup(Player player) {
            return (!AEItems.CAPACITY_CARD.is(getItem()) || provider.canRemoveCapacityCard()) && super.mayPickup(player);
        }
    }
}
