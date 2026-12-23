package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.grid.crafting.display.format.DisplayNumbers;
import cn.dancingsnow.neoecoae.multiblock.placement.RequiredItem;
import cn.lsnh.neoecocompat.ModBlocks;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.reflect.Constructor;
import java.util.List;

/**
 * Provides ECO-native bottom-left JEI / EMI preview stats (Parallel / Overclock Parallel / Size)
 * for Compact (2x2x2) and Mega (5x3x3) Integrated Working Stations.
 */
@Mixin(targets = "cn.dancingsnow.neoecoae.integration.common.xei.multiblock.MultiBlockPreviewInfo", remap = false)
public abstract class MultiBlockPreviewInfoMixin {

    @Unique
    private static volatile Constructor<?> neoecoaeCompat$rowCtor;

    @Inject(method = "rows", at = @At("HEAD"), cancellable = true)
    private static void neoecoaeCompat$tieredWorkstationRows(
        Block owner,
        List<RequiredItem> items,
        CallbackInfoReturnable<List<?>> cir
    ) {
        if (!(owner instanceof TieredWorkstationBlock block)) {
            return;
        }
        WorkstationTier tier = block.getTier();
        boolean isMega = tier == WorkstationTier.MEGA;

        int busCount = 0;
        for (RequiredItem item : items) {
            if (item.stack().getItem() instanceof BlockItem bi) {
                Block b = bi.getBlock();
                if (b == ModBlocks.MEGA_INTERFACE.get() || b == ModBlocks.COMPACT_INTERFACE.get()) {
                    busCount += item.count();
                }
            }
        }
        busCount = Math.max(1, busCount);
        int totalPatternSlots = tier.maxPatternSlots() * busCount;

        Object parallelRow;
        Object maxParallelRow;
        Object structureRow;
        if (isMega) {
            parallelRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.parallel"),
                Component.literal(DisplayNumbers.compact(tier.baseParallelism())),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.mega_parallel_help", totalPatternSlots)
            );
            maxParallelRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.max_parallel"),
                Component.literal(DisplayNumbers.compact(tier.tier9Parallelism())),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.mega_max_parallel_help")
            );
            structureRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.structure"),
                Component.literal("5×3×3"),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.mega_structure_help")
            );
        } else {
            parallelRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.parallel"),
                Component.literal(DisplayNumbers.compact(tier.baseParallelism())),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.compact_parallel_help")
            );
            maxParallelRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.max_parallel"),
                Component.literal(DisplayNumbers.compact(tier.tier9Parallelism())),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.compact_max_parallel_help")
            );
            structureRow = neoecoaeCompat$makeRow(
                Component.translatable("gui.neoecoae.multiblock.preview.info.structure"),
                Component.literal("2×2×2"),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.compact_structure_help")
            );
        }

        if (parallelRow != null && maxParallelRow != null && structureRow != null) {
            cir.setReturnValue(List.of(parallelRow, maxParallelRow, structureRow));
        }
    }

    @Unique
    private static Object neoecoaeCompat$makeRow(Component label, Component value, Component help) {
        try {
            Constructor<?> ctor = neoecoaeCompat$rowCtor;
            if (ctor == null) {
                Class<?> rowClass = Class.forName(
                    "cn.dancingsnow.neoecoae.integration.common.xei.multiblock.MultiBlockPreviewInfo$Row"
                );
                ctor = rowClass.getDeclaredConstructor(Component.class, Component.class, Component.class);
                ctor.setAccessible(true);
                neoecoaeCompat$rowCtor = ctor;
            }
            return ctor.newInstance(label, value, help);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
