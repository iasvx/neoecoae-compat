package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.all.NEMultiBlocks;
import cn.lsnh.neoecocompat.ModMultiBlocks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lazily appends Compact and Mega multiblock definitions into {@link NEMultiBlocks#DEFINITIONS}
 * once NeoECOAE itself initializes {@link NEMultiBlocks} (after {@code NEConfig} has loaded),
 * preventing premature class-loading that would freeze ECO's max-length configs at 0.
 */
@Mixin(value = NEMultiBlocks.class, remap = false)
public abstract class NEMultiBlocksMixin {
    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void neoecoaeCompat$appendTieredMultiblocks(CallbackInfo ci) {
        ModMultiBlocks.registerInto(NEMultiBlocks.DEFINITIONS);
    }
}
