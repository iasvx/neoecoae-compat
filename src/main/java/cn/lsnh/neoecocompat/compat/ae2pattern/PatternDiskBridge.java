package cn.lsnh.neoecocompat.compat.ae2pattern;

import appeng.api.crafting.IPatternDetails;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.function.Supplier;

/**
 * Zero-dependency optional bridge to NeoECOAE's PatternDiskSupport facade (AE2 Pattern Disk integration).
 * Allows Compact and Mega Integrated Working Station Pattern Buses to accept Pattern Disks directly in
 * their pattern slots, decode disk-stored patterns for autocrafting, and expand disks in AE2 Pattern Access
 * Terminals — while staying safely no-op when ae2_pattern_disk is absent or on older NeoECOAE builds.
 */
public final class PatternDiskBridge {
    private static final String SUPPORT_CLASS = "cn.dancingsnow.neoecoae.integration.ae2pattern.PatternDiskSupport";
    private static final String TRACKED_HOLDER_CLASS = SUPPORT_CLASS + "$TrackedHolder";
    private static final String TERMINAL_VIEW_CLASS = SUPPORT_CLASS + "$TerminalView";

    private static volatile boolean initialized;
    @Nullable
    private static MethodHandle availableHandle;
    @Nullable
    private static MethodHandle isAuxiliaryContainerHandle;
    @Nullable
    private static MethodHandle trackHandle;
    @Nullable
    private static MethodHandle terminalViewHandle;

    @Nullable
    private static MethodHandle holderSlotChangedHandle;
    @Nullable
    private static MethodHandle holderDecodeHandle;
    @Nullable
    private static MethodHandle holderRevisionHandle;
    @Nullable
    private static MethodHandle holderOwnsAuxiliaryHandle;

    @Nullable
    private static MethodHandle viewWithHostRowsHandle;
    @Nullable
    private static MethodHandle viewInvalidateHandle;

    private PatternDiskBridge() {}

    public static boolean isAvailable() {
        ensureInit();
        MethodHandle handle = availableHandle;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact();
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isAuxiliaryContainer(@Nullable ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ensureInit();
        MethodHandle handle = isAuxiliaryContainerHandle;
        if (handle == null) {
            return false;
        }
        try {
            return (boolean) handle.invokeExact(stack);
        } catch (Throwable ignored) {
            return false;
        }
    }

    @Nullable
    public static TrackedDiskHolder track(
        InternalInventory slots,
        Supplier<IGrid> grid,
        Supplier<Level> level
    ) {
        ensureInit();
        MethodHandle handle = trackHandle;
        if (handle == null || !isAvailable()) {
            return null;
        }
        try {
            Object raw = handle.invoke(slots, grid, level);
            return raw == null ? null : new TrackedDiskHolder(raw);
        } catch (Throwable t) {
            NeoEcoCompat.LOGGER.debug("PatternDiskSupport.track unavailable: {}", t.toString());
            return null;
        }
    }

    @Nullable
    public static DiskTerminalView terminalView(
        InternalInventory diskSlots,
        Supplier<IGrid> grid,
        IActionHost machine,
        Runnable onChanged,
        Supplier<Level> level
    ) {
        ensureInit();
        MethodHandle handle = terminalViewHandle;
        if (handle == null || !isAvailable()) {
            return null;
        }
        try {
            Object raw = handle.invoke(diskSlots, grid, machine, onChanged, level);
            return raw == null ? null : new DiskTerminalView(raw);
        } catch (Throwable t) {
            NeoEcoCompat.LOGGER.debug("PatternDiskSupport.terminalView unavailable: {}", t.toString());
            return null;
        }
    }

    public static final class TrackedDiskHolder {
        private final Object delegate;

        private TrackedDiskHolder(Object delegate) {
            this.delegate = delegate;
        }

        public void slotChanged(int slot) {
            MethodHandle h = holderSlotChangedHandle;
            if (h == null) return;
            try {
                h.invoke(delegate, slot);
            } catch (Throwable ignored) {
            }
        }

        @SuppressWarnings("unchecked")
        public List<IPatternDetails> decode(@Nullable Level level) {
            MethodHandle h = holderDecodeHandle;
            if (h == null) return List.of();
            try {
                List<IPatternDetails> decoded = (List<IPatternDetails>) h.invoke(delegate, level);
                return decoded == null ? List.of() : decoded;
            } catch (Throwable ignored) {
                return List.of();
            }
        }

        public long revision() {
            MethodHandle h = holderRevisionHandle;
            if (h == null) return 0L;
            try {
                return (long) h.invoke(delegate);
            } catch (Throwable ignored) {
                return 0L;
            }
        }

        public boolean ownsAuxiliary(ItemStack stack) {
            if (stack == null || stack.isEmpty()) return false;
            MethodHandle h = holderOwnsAuxiliaryHandle;
            if (h == null) return false;
            try {
                return (boolean) h.invoke(delegate, stack);
            } catch (Throwable ignored) {
                return false;
            }
        }
    }

    public static final class DiskTerminalView {
        private final Object delegate;

        private DiskTerminalView(Object delegate) {
            this.delegate = delegate;
        }

        @Nullable
        public InternalInventory withHostRows(InternalInventory hostRows) {
            MethodHandle h = viewWithHostRowsHandle;
            if (h == null) return null;
            try {
                return (InternalInventory) h.invoke(delegate, hostRows);
            } catch (Throwable ignored) {
                return null;
            }
        }

        public void invalidate() {
            MethodHandle h = viewInvalidateHandle;
            if (h == null) return;
            try {
                h.invoke(delegate);
            } catch (Throwable ignored) {
            }
        }
    }

    private static void ensureInit() {
        if (!initialized) {
            init();
        }
    }

    private static synchronized void init() {
        if (initialized) return;
        try {
            ClassLoader cl = PatternDiskBridge.class.getClassLoader();
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            Class<?> supportCls = Class.forName(SUPPORT_CLASS, false, cl);
            Class<?> holderCls = Class.forName(TRACKED_HOLDER_CLASS, false, cl);
            Class<?> viewCls = Class.forName(TERMINAL_VIEW_CLASS, false, cl);

            MethodHandle avail = lookup.findStatic(supportCls, "available", MethodType.methodType(boolean.class));
            MethodHandle isAux = lookup.findStatic(supportCls, "isAuxiliaryContainer",
                MethodType.methodType(boolean.class, ItemStack.class));
            MethodHandle track = lookup.findStatic(supportCls, "track",
                MethodType.methodType(holderCls, InternalInventory.class, Supplier.class, Supplier.class));
            MethodHandle termView = lookup.findStatic(supportCls, "terminalView",
                MethodType.methodType(viewCls, InternalInventory.class, Supplier.class, IActionHost.class, Runnable.class, Supplier.class));

            MethodHandle slotChanged = lookup.findVirtual(holderCls, "slotChanged",
                MethodType.methodType(void.class, int.class));
            MethodHandle decode = lookup.findVirtual(holderCls, "decode",
                MethodType.methodType(List.class, Level.class));
            MethodHandle revision = lookup.findVirtual(holderCls, "getAuxiliaryRevision",
                MethodType.methodType(long.class));
            MethodHandle ownsAux = lookup.findVirtual(holderCls, "ownsAuxiliary",
                MethodType.methodType(boolean.class, ItemStack.class));

            MethodHandle withHostRows = lookup.findVirtual(viewCls, "withHostRows",
                MethodType.methodType(InternalInventory.class, InternalInventory.class));
            MethodHandle invalidate = lookup.findVirtual(viewCls, "invalidate",
                MethodType.methodType(void.class));

            availableHandle = avail;
            isAuxiliaryContainerHandle = isAux;
            trackHandle = track;
            terminalViewHandle = termView;
            holderSlotChangedHandle = slotChanged;
            holderDecodeHandle = decode;
            holderRevisionHandle = revision;
            holderOwnsAuxiliaryHandle = ownsAux;
            viewWithHostRowsHandle = withHostRows;
            viewInvalidateHandle = invalidate;
        } catch (Throwable ignored) {
            // Expected on NeoECOAE builds without PatternDiskSupport.
            availableHandle = null;
            isAuxiliaryContainerHandle = null;
            trackHandle = null;
            terminalViewHandle = null;
            holderSlotChangedHandle = null;
            holderDecodeHandle = null;
            holderRevisionHandle = null;
            holderOwnsAuxiliaryHandle = null;
            viewWithHostRowsHandle = null;
            viewInvalidateHandle = null;
        } finally {
            initialized = true;
        }
    }
}
