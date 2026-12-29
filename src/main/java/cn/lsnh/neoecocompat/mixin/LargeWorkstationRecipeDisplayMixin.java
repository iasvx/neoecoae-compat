package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipeGroup;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismJeiHelper;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismRecipeCardFilter;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;
import java.util.WeakHashMap;

@Pseudo
@Mixin(value = LargeWorkstationRecipeDisplay.class, remap = false)
public abstract class LargeWorkstationRecipeDisplayMixin {

    @Unique
    private static final WeakHashMap<LargeWorkstationRecipe, Object[]> NEOECOAE_COMPAT$CARDS_CACHE = new WeakHashMap<>();

    @Unique
    private static boolean neoecoaeCompat$canUseJeiChemicals() {
        return MekanismWorkstationCompat.isAppMekLoaded()
            && ModList.get() != null
            && ModList.get().isLoaded("jei");
    }

    /**
     * Short-circuit per-frame LargeWorkstationRecipeDisplay.cards(recipe, group) recomputation:
     * LargeWorkingStationCategory.draw() invokes drawInfo() -> layout() -> cards() every single frame,
     * rebuilding ItemStacks and variant tooltips on every frame. Caching by (recipe, group) identity
     * automatically invalidates whenever LargeWorkstationRecipes rebuilds its catalog.
     */
    @Inject(
        method = "cards(Lcn/dancingsnow/neoecoae/recipe/LargeWorkstationRecipe;Lcn/dancingsnow/neoecoae/recipe/LargeWorkstationRecipeGroup;)Ljava/util/List;",
        at = @At("HEAD"),
        cancellable = true
    )
    @SuppressWarnings("unchecked")
    private static void neoecoaeCompat$returnCachedCards(
        LargeWorkstationRecipe recipe,
        @Nullable LargeWorkstationRecipeGroup group,
        CallbackInfoReturnable<List<LargeWorkstationRecipeDisplay.DisplayCard>> cir
    ) {
        if (recipe == null) return;
        synchronized (NEOECOAE_COMPAT$CARDS_CACHE) {
            Object[] entry = NEOECOAE_COMPAT$CARDS_CACHE.get(recipe);
            if (entry != null && entry[0] == group) {
                cir.setReturnValue((List<LargeWorkstationRecipeDisplay.DisplayCard>) entry[1]);
            }
        }
    }

    @Inject(
        method = "cards(Lcn/dancingsnow/neoecoae/recipe/LargeWorkstationRecipe;Lcn/dancingsnow/neoecoae/recipe/LargeWorkstationRecipeGroup;)Ljava/util/List;",
        at = @At("RETURN"),
        cancellable = true
    )
    private static void neoecoaeCompat$hideFullMekanismCardWhenBasicShown(
        LargeWorkstationRecipe recipe,
        @Nullable LargeWorkstationRecipeGroup group,
        CallbackInfoReturnable<List<LargeWorkstationRecipeDisplay.DisplayCard>> cir
    ) {
        List<LargeWorkstationRecipeDisplay.DisplayCard> cards = cir.getReturnValue();
        List<LargeWorkstationRecipeDisplay.DisplayCard> filtered =
            MekanismRecipeCardFilter.filterDisplayCards(cards);
        if (filtered != cards) {
            cir.setReturnValue(filtered);
        }
        if (recipe != null && filtered != null) {
            synchronized (NEOECOAE_COMPAT$CARDS_CACHE) {
                NEOECOAE_COMPAT$CARDS_CACHE.put(recipe, new Object[] { group, filtered });
            }
        }
    }

    @Inject(method = "outputY", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$adjustOutputY(LargeWorkstationRecipe recipe, CallbackInfoReturnable<Integer> cir) {
        if (!neoecoaeCompat$canUseJeiChemicals() || !MekanismJeiHelper.hasChemicalSlot(recipe)) {
            return;
        }
        int inputRows = LargeWorkstationRecipeDisplay.rows(MekanismJeiHelper.extraInputSlotCount(recipe));
        cir.setReturnValue(LargeWorkstationRecipeDisplay.slotY(recipe, 0) + inputRows * 18);
    }

    @Inject(method = "height", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$adjustHeight(LargeWorkstationRecipe recipe, CallbackInfoReturnable<Integer> cir) {
        if (!neoecoaeCompat$canUseJeiChemicals() || !MekanismJeiHelper.hasChemicalSlot(recipe)) {
            return;
        }
        int inputs = MekanismJeiHelper.extraInputSlotCount(recipe);
        int outputs = MekanismJeiHelper.extraOutputSlotCount(recipe);
        cir.setReturnValue(LargeWorkstationRecipeDisplay.layout(recipe).height(inputs, outputs));
    }
}
