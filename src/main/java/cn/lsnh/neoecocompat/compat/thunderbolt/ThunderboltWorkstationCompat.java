package cn.lsnh.neoecocompat.compat.thunderbolt;

import appeng.api.crafting.IPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.stacks.KeyCounter;
import appeng.helpers.patternprovider.PatternProviderLogicHost;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.UUID;

/**
 * Optional zero-dependency bridge registering Compact & Mega Workstation Pattern Providers
 * with Thunderbolt's BatchProviderAdapters so AE2 / Thunderbolt / AE2LT batch CPUs push full
 * batches instead of falling back to single-craft pushPattern.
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
            Class<?> adaptersCls = Class.forName(ADAPTERS_CLASS, false, cl);
            Class<?> adapterIface = Class.forName(ADAPTER_IFACE, false, cl);
            Class<?> batchProviderIface = Class.forName(BATCH_PROVIDER_IFACE, false, cl);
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
            NeoEcoCompat.LOGGER.info("Registered Thunderbolt batch adapter for Compact & Mega Integrated Working Stations.");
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
     * Scales one-copy inputs into a single workstation batch and returns leftover unaccepted crafts,
     * matching NeoECOAE's ECOThunderboltWorkstationBridge contract.
     */
    public static long pushBatch(
        TieredWorkstationPatternProvider provider,
        IPatternDetails pattern,
        KeyCounter[] oneCopy,
        long requested,
        @Nullable UUID jobId
    ) {
        if (requested <= 0L) return requested;
        long accepted = Math.min(requested, provider.eco$getAvailableParallelSlots());
        if (accepted <= 0L) return requested;

        KeyCounter[] totals = new KeyCounter[oneCopy.length];
        try {
            for (int slot = 0; slot < oneCopy.length; slot++) {
                KeyCounter total = new KeyCounter();
                if (oneCopy[slot] != null) {
                    for (var entry : oneCopy[slot]) {
                        total.add(entry.getKey(), Math.multiplyExact(entry.getLongValue(), accepted));
                    }
                }
                totals[slot] = total;
            }
        } catch (ArithmeticException overflow) {
            return requested;
        }
        return provider.eco$pushPatternBatch(pattern, totals, accepted, jobId)
            ? requested - accepted
            : requested;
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
