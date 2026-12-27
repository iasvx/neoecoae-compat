package cn.lsnh.neoecocompat.compat.ae2ts;

import appeng.api.config.Actionable;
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
 * 2. NeoECOAE 21.3.1 ECOCraftingOutputRouter.neoecoae$insertIntoCpuForJob (removed in 21.3.2+),
 *    ensuring binary compatibility with both NeoECOAE 21.3.1 and 21.3.2+ while preventing cross-order
 *    output stealing under concurrent AE2/ECO/AE2TS crafting jobs.
 */
public final class Ae2tsCompatBridge {
    public static final ResourceLocation TIME_TECH_MODULE_ID =
        ResourceLocation.fromNamespaceAndPath("ae2ts", "time_tech");

    private static final String IMMEDIATE_ORDER_CONTEXT_CLASS =
        "org.ae2ts.ae2ts.crafting.ImmediateOrderContext";
    private static final String OUTPUT_ROUTER_CLASS =
        "cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputRouter";

    private static volatile boolean ownerLookupInitialized;
    @Nullable
    private static MethodHandle ownerHandle;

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
     * Attempts job-owned output delivery via NeoECOAE 21.3.1's ECOCraftingOutputRouter if present.
     * Returns 0 on NeoECOAE 21.3.2+ (where outputs always flow through MEStorage) or when unavailable.
     */
    public static long tryInsertIntoCpuForJob(
        @Nullable ICraftingService craftingService,
        @Nullable UUID craftingJobId,
        AEKey what,
        long amount,
        Actionable mode
    ) {
        if (craftingService == null || craftingJobId == null || amount <= 0L) {
            return 0L;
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
            // Expected on NeoECOAE 21.3.2+, where ECOCraftingOutputRouter was removed in favor of MEStorage routing.
            outputRouterClass = null;
            insertIntoCpuForJobHandle = null;
        } finally {
            routerLookupInitialized = true;
        }
    }
}
