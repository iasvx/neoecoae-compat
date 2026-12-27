package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.config.NEConfig;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationControllerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Authorizes formed Compact & Mega Integrated Working Stations with the ae2ts:time_tech upgrade card
 * in AE2 Time Tech's TimeWorkstationCard.consumer(owner), allowing TimeKey.INSTANCE extraction and insertion.
 */
@Pseudo
@Mixin(targets = "org.ae2ts.ae2ts.compat.TimeWorkstationCard", remap = false)
public abstract class TimeWorkstationCardMixin {
    @Inject(method = "consumer", at = @At("HEAD"), cancellable = true, require = 0)
    private static void neoecoaeCompat$authorizeTieredWorkstation(
        Object owner,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (owner instanceof TieredWorkstationControllerBlockEntity controller
            && controller.isFormed()
            && (NEConfig.largeWorkstationIgnoreUpgradeCards
                || controller.getInstalledModuleIds().contains(Ae2tsCompatBridge.TIME_TECH_MODULE_ID))) {
            cir.setReturnValue(true);
        }
    }
}
