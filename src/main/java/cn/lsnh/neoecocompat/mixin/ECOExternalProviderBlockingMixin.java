package cn.lsnh.neoecocompat.mixin;

import appeng.api.networking.crafting.ICraftingProvider;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Exempts Compact & Mega Workstation Pattern Providers from ECO's external blocking-mode gate,
 * matching ECO's native LargeWorkstationPatternProvider so batched dispatch stays enabled even
 * when blocking mode is toggled on (blocking is enforced internally per batch).
 */
@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.integration.ae2.ECOExternalProviderBlocking", remap = false)
public abstract class ECOExternalProviderBlockingMixin {
    @Inject(method = "isEnabled", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoecoaeCompat$exemptTieredWorkstation(
        ICraftingProvider provider,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (provider instanceof TieredWorkstationPatternProvider
            || (provider instanceof PatternProviderLogicHost host
                && host.getLogic() instanceof TieredWorkstationPatternProvider)) {
            cir.setReturnValue(false);
        }
    }
}
