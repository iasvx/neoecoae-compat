package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipeGroup;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 1) Grants the full Mekanism Upgrade Card downward compatibility on every Basic Mekanism
 *    recipe variant (so both execution and JEI accepted-card lists include the full card).
 * 2) Emits the Condensentrating (Chemical -> Fluid) direction for bidirectional Mekanism
 *    Rotary Condensentrator recipes (including KubeJS rotary recipes), complementing the
 *    Decondensentrating (Fluid -> Chemical) direction emitted by the primary adapter.
 */
@Mixin(targets = "cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipeSources", remap = false)
public abstract class LargeWorkstationRecipeSourcesMixin {
    @Unique
    private static final ResourceLocation NEOECOAE_COMPAT$MEK_ROTARY =
        ResourceLocation.fromNamespaceAndPath("mekanism", "rotary");

    @Inject(method = "direct", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$grantFullMekanismCardOnBasicVariants(
        LargeWorkstationRecipe recipe,
        CallbackInfoReturnable<LargeWorkstationRecipeGroup.Variant> cir
    ) {
        LargeWorkstationRecipeGroup.Variant variant = cir.getReturnValue();
        if (variant == null || variant.unrestricted()) {
            return;
        }
        if (variant.modules().contains(MekanismWorkstationCompat.BASIC_MODULE_ID)
            && !variant.modules().contains(MekanismWorkstationCompat.MODULE_ID)) {
            Set<ResourceLocation> expanded = new LinkedHashSet<>(variant.modules());
            expanded.add(MekanismWorkstationCompat.MODULE_ID);
            cir.setReturnValue(new LargeWorkstationRecipeGroup.Variant(
                variant.recipe(),
                variant.sourceId(),
                variant.sourceType(),
                expanded,
                false,
                variant.borrowed()
            ));
        }
    }

    @Inject(method = "borrowed", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$addRotaryCondensentrating(
        RecipeHolder<?> holder,
        LargeWorkstationRecipe recipe,
        CallbackInfoReturnable<LargeWorkstationRecipeGroup.Variant> cir
    ) {
        if (cir.getReturnValue() != null || recipe == null) return;
        if (!MekanismWorkstationCompat.isAppMekLoaded()) return;
        if (!NEOECOAE_COMPAT$MEK_ROTARY.equals(recipe.sourceType())) return;
        LargeWorkstationRecipeGroup.Variant condensing =
            MekanismWorkstationCompat.adaptRotaryCondensentratingVariant(holder);
        if (condensing != null) {
            cir.setReturnValue(condensing);
        }
    }
}
