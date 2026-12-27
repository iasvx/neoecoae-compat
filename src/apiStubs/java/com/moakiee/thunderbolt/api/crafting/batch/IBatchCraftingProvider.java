package com.moakiee.thunderbolt.api.crafting.batch;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

/** Compile-only stub for optional Thunderbolt Core IBatchCraftingProvider integration. */
public interface IBatchCraftingProvider extends ICraftingProvider {
    default long getBatchCapacity(IPatternDetails pattern) {
        return 0L;
    }

    long pushBatch(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requested);

    default long pushBatch(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requested, BatchJobView jobView) {
        return pushBatch(pattern, oneCopySlots, requested);
    }
}
