package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismJeiHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(value = LargeWorkstationRecipeDisplay.class, remap = false)
public abstract class LargeWorkstationRecipeDisplayMixin {

    @Inject(method = "outputY", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$adjustOutputY(LargeWorkstationRecipe recipe, CallbackInfoReturnable<Integer> cir) {
        if (!MekanismJeiHelper.hasChemicalSlot(recipe)) {
            return;
        }
        int inputRows = LargeWorkstationRecipeDisplay.rows(MekanismJeiHelper.extraInputSlotCount(recipe));
        cir.setReturnValue(LargeWorkstationRecipeDisplay.slotY(recipe, 0) + inputRows * 18);
    }

    @Inject(method = "height", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$adjustHeight(LargeWorkstationRecipe recipe, CallbackInfoReturnable<Integer> cir) {
        if (!MekanismJeiHelper.hasChemicalSlot(recipe)) {
            return;
        }
        int inputs = MekanismJeiHelper.extraInputSlotCount(recipe);
        int outputs = MekanismJeiHelper.extraOutputSlotCount(recipe);
        cir.setReturnValue(LargeWorkstationRecipeDisplay.layout(recipe).height(inputs, outputs));
    }
}
