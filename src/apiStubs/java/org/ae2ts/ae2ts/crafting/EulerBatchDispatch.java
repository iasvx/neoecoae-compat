package org.ae2ts.ae2ts.crafting;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;

/** Compile-only stub for optional AE2 Time Tech (ae2ts) EulerBatchDispatch$Receiver integration. */
public final class EulerBatchDispatch {
    private EulerBatchDispatch() {}

    public interface Receiver extends ICraftingProvider {
        long capacity(IPatternDetails pattern);

        long pushCopies(IPatternDetails pattern, KeyCounter[] oneCopySlots, long requestedCopies);
    }
}
