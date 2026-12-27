package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Grants the full Mekanism Upgrade Card downward compatibility with all recipes
 * owned by the Basic Mekanism Upgrade Card.
 */
@Mixin(value = ECOWorkstationModules.class, remap = false)
public abstract class ECOWorkstationModulesMixin {
    @Inject(method = "unlocks", at = @At("RETURN"), cancellable = true)
    private static void neoecoaeCompat$unlockBasicMekanismWithFullCard(
        ResourceLocation installed,
        ResourceLocation sourceType,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (cir.getReturnValueZ()) {
            return;
        }
        if (MekanismWorkstationCompat.MODULE_ID.equals(installed)
            && MekanismWorkstationCompat.BASIC_MODULE_ID.equals(ECOWorkstationModules.fromSourceType(sourceType).id())) {
            cir.setReturnValue(true);
        }
    }
}
