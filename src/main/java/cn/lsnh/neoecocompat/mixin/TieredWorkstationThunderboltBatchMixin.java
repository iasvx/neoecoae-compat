package cn.lsnh.neoecocompat.mixin;

import appeng.api.crafting.IPatternDetails;
import appeng.api.stacks.KeyCounter;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import com.moakiee.thunderbolt.api.crafting.batch.BatchJobView;
import com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

import java.util.UUID;

/**
 * Directly implements Thunderbolt Core's IBatchCraftingProvider on Compact & Mega Workstation
 * Pattern Providers when thunderbolt is loaded (matching NeoECOAE's LargeWorkstationPatternProvider),
 * eliminating dynamic Proxy overhead and allowing both Thunderbolt and AE2TS to recognize it natively.
 */
@Pseudo
@Mixin(value = TieredWorkstationPatternProvider.class, remap = false)
public abstract class TieredWorkstationThunderboltBatchMixin implements IBatchCraftingProvider {
    @Override
    public long getBatchCapacity(IPatternDetails pattern) {
        try {
            return ((TieredWorkstationPatternProvider) (Object) this).getAvailableParallelSlotsForPattern(pattern);
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    @Override
    public long pushBatch(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requested) {
        if (requested <= 0L) {
            return 0L;
        }
        try {
            long leftover = ((TieredWorkstationPatternProvider) (Object) this).pushBatchCopies(
                pattern,
                oneCopySlots,
                requested,
                Ae2tsCompatBridge.currentDispatchOwner()
            );
            return Math.clamp(leftover, 0L, requested);
        } catch (Throwable ignored) {
            return requested;
        }
    }

    @Override
    public long pushBatch(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requested, BatchJobView jobView) {
        if (requested <= 0L) {
            return 0L;
        }
        try {
            UUID jobId = jobView != null ? jobView.craftingId() : null;
            if (jobId == null) {
                jobId = Ae2tsCompatBridge.currentDispatchOwner();
            }
            long leftover = ((TieredWorkstationPatternProvider) (Object) this).pushBatchCopies(
                pattern,
                oneCopySlots,
                requested,
                jobId
            );
            return Math.clamp(leftover, 0L, requested);
        } catch (Throwable ignored) {
            return requested;
        }
    }
}
