package cn.lsnh.neoecocompat.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.helpers.patternprovider.PatternProviderLogic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = PatternProviderLogic.class, remap = false)
public interface PatternProviderLogicInvoker {
    @Invoker("onPushPatternSuccess")
    void neoecoaeCompat$onPushPatternSuccess(IPatternDetails pattern);
}
