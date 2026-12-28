package cn.lsnh.neoecocompat.compat.mekanism;

import cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay;
import cn.lsnh.neoecocompat.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * Deduplicates Mekanism upgrade cards in XEI (JEI/EMI) recipe displays:
 * since the Full Mekanism Upgrade Card is strictly a superset of the Basic Mekanism Upgrade Card,
 * showing the Basic card already implies the Full card also works; hide the Full card whenever
 * the Basic card is present on the same recipe.
 */
public final class MekanismRecipeCardFilter {
    private MekanismRecipeCardFilter() {}

    public static List<LargeWorkstationRecipeDisplay.DisplayCard> filterDisplayCards(
        List<LargeWorkstationRecipeDisplay.DisplayCard> cards
    ) {
        return filterDisplayCards(cards, item -> BuiltInRegistries.ITEM.getKey(item));
    }

    public static List<LargeWorkstationRecipeDisplay.DisplayCard> filterDisplayCards(
        List<LargeWorkstationRecipeDisplay.DisplayCard> cards,
        Function<Item, ResourceLocation> itemIdResolver
    ) {
        if (cards == null || cards.size() < 2) {
            return cards;
        }
        boolean hasBasic = false;
        boolean hasFull = false;
        for (LargeWorkstationRecipeDisplay.DisplayCard card : cards) {
            ResourceLocation id = itemIdResolver.apply(card.stack().getItem());
            if (ModItems.MEKANISM_BASIC_CARD_ID.equals(id)) {
                hasBasic = true;
            } else if (ModItems.MEKANISM_CARD_ID.equals(id)) {
                hasFull = true;
            }
        }
        if (!hasBasic || !hasFull) {
            return cards;
        }
        List<LargeWorkstationRecipeDisplay.DisplayCard> filtered = new ArrayList<>(cards.size() - 1);
        for (LargeWorkstationRecipeDisplay.DisplayCard card : cards) {
            ResourceLocation id = itemIdResolver.apply(card.stack().getItem());
            if (!ModItems.MEKANISM_CARD_ID.equals(id)) {
                filtered.add(card);
            }
        }
        return List.copyOf(filtered);
    }
}
