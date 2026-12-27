package cn.lsnh.neoecocompat.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import org.ae2ts.ae2ts.crafting.EulerBatchDispatch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

/**
 * Directly implements AE2 Time Tech's EulerBatchDispatch$Receiver on Compact & Mega Workstation
 * Pattern Providers when ae2ts is loaded, enabling native batch dispatch across Euler/non-Euler
 * Time Arrays, Brain CPUs, and ExactCpuJob ordered/unordered pipelines.
 */
@Pseudo
@Mixin(value = TieredWorkstationPatternProvider.class, remap = false)
public abstract class TieredWorkstationAe2tsReceiverMixin implements EulerBatchDispatch.Receiver {
    @Override
    public long capacity(IPatternDetails pattern) {
        try {
            return ((TieredWorkstationPatternProvider) (Object) this).getAvailableParallelSlotsForPattern(pattern);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    @Override
    public long pushCopies(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requestedCopies) {
        if (requestedCopies <= 0L) {
            return 0L;
        }
        try {
            long leftover = ((TieredWorkstationPatternProvider) (Object) this).pushBatchCopies(
                pattern,
                oneCopySlots,
                requestedCopies,
                Ae2tsCompatBridge.currentDispatchOwner()
            );
            return Math.clamp(leftover, 0L, requestedCopies);
        } catch (Throwable ignored) {
            return requestedCopies;
        }
    }
}
