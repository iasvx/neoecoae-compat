package cn.lsnh.neoecocompat.compat.ae2ts;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingService;
import appeng.api.stacks.AEKey;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.UUID;

/**
 * Zero-dependency optional bridges for:
 * 1. AE2 Time Tech (ae2ts) ImmediateOrderContext.owner() lookup so pushed patterns capture the active crafting job ID.
 * 2. NeoECOAE 21.3.2+ ECOCraftingOutputClaimSink.claimCraftingOutput(ECOCraftingOutputClaimRequest) via
 *    ECOCraftingCPU.getOutputClaimSink() for job-owned output claiming without cross-order output stealing.
 * 3. NeoECOAE 21.3.1 ECOCraftingOutputRouter.neoecoae$insertIntoCpuForJob fallback (removed in 21.3.2+),
 *    ensuring binary compatibility across NeoECOAE 21.3.1 and 21.3.2+.
 */
public final class Ae2tsCompatBridge {
    public static final ResourceLocation TIME_TECH_MODULE_ID =
        ResourceLocation.fromNamespaceAndPath("ae2ts", "time_tech");

    private static final String IMMEDIATE_ORDER_CONTEXT_CLASS =
        "org.ae2ts.ae2ts.crafting.ImmediateOrderContext";
    private static final String OUTPUT_ROUTER_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputRouter";
    private static final String ECO_CRAFTING_CPU_CLASS =
        "cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU";
    private static final String OUTPUT_CLAIM_SINK_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimSink";
    private static final String OUTPUT_CLAIM_REQUEST_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimRequest";
    private static final String OUTPUT_CLAIM_RESULT_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimResult";
    private static final String OUTPUT_CLAIM_STATUS_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimResult$Status";

    private static volatile boolean ownerLookupInitialized;
    @Nullable
    private static MethodHandle ownerHandle;

    private static volatile boolean claimSinkLookupInitialized;
    @Nullable
    private static Class<?> ecoCraftingCpuClass;
    @Nullable
    private static MethodHandle getOutputClaimSinkHandle;
    @Nullable
    private static MethodHandle claimRequestCtorHandle;
    @Nullable
    private static MethodHandle claimCraftingOutputHandle;
    @Nullable
    private static MethodHandle claimedAmountHandle;
    @Nullable
    private static MethodHandle claimStatusHandle;

    private static volatile boolean routerLookupInitialized;
    @Nullable
    private static Class<?> outputRouterClass;
    @Nullable
    private static MethodHandle insertIntoCpuForJobHandle;

    private Ae2tsCompatBridge() {}

    @Nullable
    public static UUID currentDispatchOwner() {
        if (!ownerLookupInitialized) {
            initOwnerLookup();
        }
        MethodHandle handle = ownerHandle;
        if (handle == null) {
            return null;
        }
        try {
            return (UUID) handle.invokeExact();
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Attempts job-owned output delivery directly to the owning ECO crafting CPU:
     * - On NeoECOAE 21.3.2+: claims via ECOCraftingCPU.getOutputClaimSink().claimCraftingOutput(...).
     * - On NeoECOAE 21.3.1: routes via ECOCraftingOutputRouter.neoecoae$insertIntoCpuForJob(...).
     * Returns 0 when unavailable, when the job runs on a vanilla AE2 CPU, or when the owning job no longer waits for this key.
     */
    public static long tryInsertIntoCpuForJob(
        @Nullable ICraftingService craftingService,
        @Nullable UUID craftingJobId,
        AEKey what,
        long amount,
        Actionable mode
    ) {
        if (craftingService == null || craftingJobId == null || what == null || mode == null || amount <= 0L) {
            return 0L;
        }
        if (!claimSinkLookupInitialized) {
            initClaimSinkLookup();
        }
        if (ecoCraftingCpuClass != null && claimCraftingOutputHandle != null) {
            return tryClaimViaOutputClaimSink(craftingService, craftingJobId, what, amount, mode);
        }

        if (!routerLookupInitialized) {
            initRouterLookup();
        }
        Class<?> routerCls = outputRouterClass;
        MethodHandle handle = insertIntoCpuForJobHandle;
        if (routerCls == null || handle == null || !routerCls.isInstance(craftingService)) {
            return 0L;
        }
        try {
            long routed = (long) handle.invoke(craftingService, craftingJobId, what, amount, mode);
            return Math.max(0L, Math.min(amount, routed));
        } catch (Throwable ignored) {
            return 0L;
        }
    }

    private static long tryClaimViaOutputClaimSink(
        ICraftingService craftingService,
        UUID craftingJobId,
        AEKey what,
        long amount,
        Actionable mode
    ) {
        Class<?> cpuCls = ecoCraftingCpuClass;
        MethodHandle getSink = getOutputClaimSinkHandle;
        MethodHandle requestCtor = claimRequestCtorHandle;
        MethodHandle claimMethod = claimCraftingOutputHandle;
        MethodHandle claimedAmount = claimedAmountHandle;
        MethodHandle claimStatus = claimStatusHandle;
        if (cpuCls == null || getSink == null || requestCtor == null
            || claimMethod == null || claimedAmount == null) {
            return 0L;
        }
        Object request = null;
        try {
            var cpus = craftingService.getCpus();
            if (cpus == null || cpus.isEmpty()) {
                return 0L;
            }
            for (ICraftingCPU cpu : cpus) {
                if (cpu == null || !cpu.isBusy() || !cpuCls.isInstance(cpu)) {
                    continue;
                }
                Object sink = getSink.invoke(cpu);
                if (sink == null) {
                    continue;
                }
                if (request == null) {
                    request = requestCtor.invoke(craftingJobId, what, what, amount, mode);
                }
                Object result = claimMethod.invoke(sink, request);
                if (result == null) {
                    continue;
                }
                long claimed = (long) claimedAmount.invoke(result);
                if (claimed > 0L) {
                    return Math.max(0L, Math.min(amount, claimed));
                }
                if (claimStatus != null) {
                    Object status = claimStatus.invoke(result);
                    if (status instanceof Enum<?> e && "NO_MATCH".equals(e.name())) {
                        // Found the owning CPU for craftingJobId, and it does not wait for this key.
                        return 0L;
                    }
                }
            }
        } catch (Throwable t) {
            NeoEcoCompat.LOGGER.debug("ECOCraftingOutputClaimSink claim failed: {}", t.toString());
        }
        return 0L;
    }

    private static synchronized void initOwnerLookup() {
        if (ownerLookupInitialized) return;
        try {
            if (ModList.get() != null && ModList.get().isLoaded("ae2ts")) {
                Class<?> ctx = Class.forName(IMMEDIATE_ORDER_CONTEXT_CLASS, false, Ae2tsCompatBridge.class.getClassLoader());
                ownerHandle = MethodHandles.publicLookup().findStatic(ctx, "owner", MethodType.methodType(UUID.class));
            }
        } catch (Throwable t) {
            NeoEcoCompat.LOGGER.debug("AE2TS ImmediateOrderContext.owner() unavailable: {}", t.toString());
            ownerHandle = null;
        } finally {
            ownerLookupInitialized = true;
        }
    }

    private static synchronized void initClaimSinkLookup() {
        if (claimSinkLookupInitialized) return;
        try {
            ClassLoader cl = Ae2tsCompatBridge.class.getClassLoader();
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> cpuCls = Class.forName(ECO_CRAFTING_CPU_CLASS, false, cl);
            Class<?> sinkCls = Class.forName(OUTPUT_CLAIM_SINK_CLASS, false, cl);
            Class<?> requestCls = Class.forName(OUTPUT_CLAIM_REQUEST_CLASS, false, cl);
            Class<?> resultCls = Class.forName(OUTPUT_CLAIM_RESULT_CLASS, false, cl);
            Class<?> statusCls = Class.forName(OUTPUT_CLAIM_STATUS_CLASS, false, cl);

            MethodHandle getSink = lookup.findVirtual(
                cpuCls, "getOutputClaimSink", MethodType.methodType(sinkCls));
            MethodHandle requestCtor = lookup.findConstructor(
                requestCls, MethodType.methodType(void.class, UUID.class, AEKey.class, AEKey.class, long.class, Actionable.class));
            MethodHandle claimMethod = lookup.findVirtual(
                sinkCls, "claimCraftingOutput", MethodType.methodType(resultCls, requestCls));
            MethodHandle claimedAmount = lookup.findVirtual(
                resultCls, "claimedAmount", MethodType.methodType(long.class));
            MethodHandle status = lookup.findVirtual(
                resultCls, "status", MethodType.methodType(statusCls));

            ecoCraftingCpuClass = cpuCls;
            getOutputClaimSinkHandle = getSink;
            claimRequestCtorHandle = requestCtor;
            claimCraftingOutputHandle = claimMethod;
            claimedAmountHandle = claimedAmount;
            claimStatusHandle = status;
        } catch (Throwable ignored) {
            // Expected on NeoECOAE 21.3.1 or earlier, which uses ECOCraftingOutputRouter instead.
            ecoCraftingCpuClass = null;
            getOutputClaimSinkHandle = null;
            claimRequestCtorHandle = null;
            claimCraftingOutputHandle = null;
            claimedAmountHandle = null;
            claimStatusHandle = null;
        } finally {
            claimSinkLookupInitialized = true;
        }
    }

    private static synchronized void initRouterLookup() {
        if (routerLookupInitialized) return;
        try {
            Class<?> router = Class.forName(OUTPUT_ROUTER_CLASS, false, Ae2tsCompatBridge.class.getClassLoader());
            MethodHandle handle = MethodHandles.publicLookup().findVirtual(
                router,
                "neoecoae$insertIntoCpuForJob",
                MethodType.methodType(long.class, UUID.class, AEKey.class, long.class, Actionable.class)
            );
            outputRouterClass = router;
            insertIntoCpuForJobHandle = handle;
        } catch (Throwable ignored) {
            // Expected on NeoECOAE 21.3.2+, where ECOCraftingOutputRouter was removed in favor of ECOCraftingOutputClaimSink.
            outputRouterClass = null;
            insertIntoCpuForJobHandle = null;
        } finally {
            routerLookupInitialized = true;
        }
    }
}
