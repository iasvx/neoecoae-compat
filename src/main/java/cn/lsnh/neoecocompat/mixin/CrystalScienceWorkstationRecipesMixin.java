package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/**
 * Appends synthetic non-RecipeManager Mekanism workstation recipes (such as SPS
 * Polonium -> Antimatter and Mekanism: More Machine Ambient Gas Collector) alongside
 * NeoECOAE's built-in synthetic crystal growth recipes.
 */
@Mixin(targets = "cn.dancingsnow.neoecoae.recipe.CrystalScienceWorkstationRecipes", remap = false)
public abstract class CrystalScienceWorkstationRecipesMixin {
    @Inject(method = "growthRecipes()Ljava/util/List;", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$appendMekanismSyntheticRecipes(
        CallbackInfoReturnable<List<LargeWorkstationRecipe>> cir
    ) {
        List<LargeWorkstationRecipe> extras = MekanismWorkstationCompat.syntheticRecipes();
        if (extras.isEmpty()) {
            return;
        }
        List<LargeWorkstationRecipe> existing = cir.getReturnValue();
        List<LargeWorkstationRecipe> combined = new ArrayList<>(
            (existing == null ? 0 : existing.size()) + extras.size()
        );
        if (existing != null) {
            combined.addAll(existing);
        }
        combined.addAll(extras);
        cir.setReturnValue(List.copyOf(combined));
    }
}
