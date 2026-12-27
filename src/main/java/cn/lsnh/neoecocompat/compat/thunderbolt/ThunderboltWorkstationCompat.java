package cn.lsnh.neoecocompat.compat.thunderbolt;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.UUID;

/**
 * Fallback Thunderbolt BatchProviderAdapters registration when TieredWorkstationThunderboltBatchMixin
 * is not applied (for example in stripped environments or alternate Thunderbolt layouts).
 * When the direct mixin IS active, TieredWorkstationPatternProvider already implements
 * IBatchCraftingProvider directly with zero Proxy overhead.
 */
public final class ThunderboltWorkstationCompat {
    private static final String MOD_ID = "thunderbolt";
    private static final String ADAPTERS_CLASS = "com.moakiee.thunderbolt.api.crafting.batch.BatchProviderAdapters";
    private static final String ADAPTER_IFACE = "com.moakiee.thunderbolt.api.crafting.batch.BatchProviderAdapter";
    private static final String BATCH_PROVIDER_IFACE = "com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider";
    private static final String JOB_VIEW_IFACE = "com.moakiee.thunderbolt.api.crafting.batch.BatchJobView";

    private ThunderboltWorkstationCompat() {}

    public static void registerIfPresent() {
        if (!ModList.get().isLoaded(MOD_ID)) {
            return;
        }
        try {
            ClassLoader cl = ThunderboltWorkstationCompat.class.getClassLoader();
            Class<?> batchProviderIface = Class.forName(BATCH_PROVIDER_IFACE, false, cl);
            if (batchProviderIface.isAssignableFrom(TieredWorkstationPatternProvider.class)) {
                NeoEcoCompat.LOGGER.info("TieredWorkstationPatternProvider directly implements Thunderbolt IBatchCraftingProvider.");
                return;
            }
            Class<?> adaptersCls = Class.forName(ADAPTERS_CLASS, false, cl);
            Class<?> adapterIface = Class.forName(ADAPTER_IFACE, false, cl);
            Class<?> jobViewIface = Class.forName(JOB_VIEW_IFACE, false, cl);
            Method craftingIdMethod = jobViewIface.getMethod("craftingId");

            Object adapterProxy = Proxy.newProxyInstance(
                cl,
                new Class<?>[]{adapterIface},
                (proxy, method, args) -> {
                    if ("adapt".equals(method.getName()) && args != null && args.length >= 1) {
                        TieredWorkstationPatternProvider provider = unwrap(args[0]);
                        if (provider == null) return null;
                        return createBatchProviderProxy(cl, batchProviderIface, provider, craftingIdMethod);
                    }
                    if (method.getDeclaringClass() == Object.class) {
                        return handleObjectMethod(proxy, method, args);
                    }
                    return null;
                }
            );

            Method register = adaptersCls.getMethod("register", ResourceLocation.class, int.class, adapterIface);
            register.invoke(null, NeoEcoCompat.id("tiered_workstation_batch"), -50, adapterProxy);
            NeoEcoCompat.LOGGER.info("Registered fallback Thunderbolt batch adapter for Compact & Mega Integrated Working Stations.");
        } catch (Throwable t) {
            NeoEcoCompat.LOGGER.warn("Could not register Thunderbolt batch adapter: {}", t.toString());
        }
    }

    @Nullable
    private static TieredWorkstationPatternProvider unwrap(@Nullable Object candidate) {
        if (candidate instanceof TieredWorkstationPatternProvider p) {
            return p;
        }
        if (candidate instanceof PatternProviderLogicHost host
            && host.getLogic() instanceof TieredWorkstationPatternProvider p) {
            return p;
        }
        return null;
    }

    private static Object createBatchProviderProxy(
        ClassLoader cl,
        Class<?> batchProviderIface,
        TieredWorkstationPatternProvider provider,
        Method craftingIdMethod
    ) {
        return Proxy.newProxyInstance(
            cl,
            new Class<?>[]{batchProviderIface},
            (proxy, method, args) -> {
                String name = method.getName();
                if ("getAvailablePatterns".equals(name)) {
                    return provider.getAvailablePatterns();
                }
                if ("isBusy".equals(name)) {
                    return provider.isBusy();
                }
                if ("getBatchCapacity".equals(name)) {
                    if (args != null && args.length >= 1 && args[0] instanceof IPatternDetails pattern) {
                        return provider.getAvailableParallelSlotsForPattern(pattern);
                    }
                    return (long) provider.eco$getAvailableParallelSlots();
                }
                if ("pushPattern".equals(name) && args != null && args.length == 2) {
                    return provider.pushPattern((IPatternDetails) args[0], (KeyCounter[]) args[1]);
                }
                if ("pushBatch".equals(name) && args != null && (args.length == 3 || args.length == 4)) {
                    IPatternDetails pattern = (IPatternDetails) args[0];
                    KeyCounter[] oneCopy = (KeyCounter[]) args[1];
                    long requested = (Long) args[2];
                    UUID jobId = null;
                    if (args.length == 4 && args[3] != null) {
                        jobId = (UUID) craftingIdMethod.invoke(args[3]);
                    }
                    if (jobId == null) {
                        jobId = Ae2tsCompatBridge.currentDispatchOwner();
                    }
                    return pushBatch(provider, pattern, oneCopy, requested, jobId);
                }
                if (method.isDefault()) {
                    return InvocationHandler.invokeDefault(proxy, method, args);
                }
                if (method.getDeclaringClass() == Object.class) {
                    return handleObjectMethod(proxy, method, args);
                }
                if (method.getDeclaringClass() == ICraftingProvider.class) {
                    return method.invoke(provider, args);
                }
                return null;
            }
        );
    }

    /**
     * Overflow-safe batch scaling & dispatch matching NeoECOAE / Thunderbolt / AE2TS contracts.
     */
    public static long pushBatch(
        TieredWorkstationPatternProvider provider,
        IPatternDetails pattern,
        KeyCounter[] oneCopy,
        long requested,
        @Nullable UUID jobId
    ) {
        return provider.pushBatchCopies(pattern, oneCopy, requested, jobId);
    }

    private static Object handleObjectMethod(Object proxy, Method method, @Nullable Object[] args) {
        return switch (method.getName()) {
            case "toString" -> "TieredWorkstationThunderboltProxy";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> args != null && args.length == 1 && proxy == args[0];
            default -> null;
        };
    }
}
