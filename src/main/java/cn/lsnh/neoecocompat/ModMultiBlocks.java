package cn.lsnh.neoecocompat;

import cn.dancingsnow.neoecoae.all.NEMultiBlocks;
import cn.dancingsnow.neoecoae.api.multiblock.ECOMultiblockRequirement;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockDefinition;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationOutputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPartBlock;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Registers MultiBlockDefinitions for Compact (2x2x2) and Mega (5x3x3) workstations
 * into NeoECOAE's preview registry (JEI / EMI) and supplies them to MultiBlockPlacementService.
 */
public final class ModMultiBlocks {
    public static final ResourceLocation ECO_SMART_COOLING_ID =
        ResourceLocation.fromNamespaceAndPath("neoecoae", "large_integrated_working_station_smart_cooling_module");

    private static MultiBlockDefinition compactDefinition;
    private static MultiBlockDefinition compactSmartCoolingDefinition;
    private static MultiBlockDefinition megaDefinition;
    private static MultiBlockDefinition megaSmartCoolingDefinition;
    private static MultiBlockDefinition megaDualBusDefinition;
    private static MultiBlockDefinition megaDualBusSmartCoolingDefinition;
    private static boolean addedToEcoDefinitions;

    private ModMultiBlocks() {}

    /**
     * Appends Compact and Mega definitions into NeoECOAE's multiblock definition list.
     * Invoked lazily at the tail of {@code NEMultiBlocks.<clinit>} so we never trigger
     * {@code NEMultiBlocks} class initialization before {@code NEConfig} has loaded.
     */
    public static synchronized void registerInto(List<MultiBlockDefinition> target) {
        ensureBuilt();
        if (!addedToEcoDefinitions) {
            if (!target.contains(compactDefinition)) {
                target.add(compactDefinition);
            }
            if (!target.contains(megaDefinition)) {
                target.add(megaDefinition);
            }
            addedToEcoDefinitions = true;
        }
    }

    public static synchronized void registerDefinitions() {
        registerInto(NEMultiBlocks.DEFINITIONS);
    }

    private static void ensureBuilt() {
        if (compactDefinition == null) {
            compactDefinition = buildCompact(false);
        }
        if (megaDefinition == null) {
            megaDefinition = buildMega(false, false);
        }
    }

    public static synchronized MultiBlockDefinition forTier(WorkstationTier tier) {
        ensureBuilt();
        return tier == WorkstationTier.COMPACT ? compactDefinition : megaDefinition;
    }

    /**
     * Returns the JEI / EMI preview variant for the given tier with optional Smart Cooling Module
     * (at (1,1,1) for Compact, (1,2,2) for Mega) and optional 2nd Pattern Bus (at (1,1,2) for Mega).
     */
    public static synchronized MultiBlockDefinition forPreview(
        WorkstationTier tier,
        boolean smartCooling,
        boolean dualBus
    ) {
        ensureBuilt();
        if (tier == WorkstationTier.COMPACT) {
            if (!smartCooling) return compactDefinition;
            if (compactSmartCoolingDefinition == null) {
                compactSmartCoolingDefinition = buildCompact(true);
            }
            return compactSmartCoolingDefinition;
        }
        if (!smartCooling && !dualBus) return megaDefinition;
        if (smartCooling && !dualBus) {
            if (megaSmartCoolingDefinition == null) {
                megaSmartCoolingDefinition = buildMega(true, false);
            }
            return megaSmartCoolingDefinition;
        }
        if (!smartCooling) {
            if (megaDualBusDefinition == null) {
                megaDualBusDefinition = buildMega(false, true);
            }
            return megaDualBusDefinition;
        }
        if (megaDualBusSmartCoolingDefinition == null) {
            megaDualBusSmartCoolingDefinition = buildMega(true, true);
        }
        return megaDualBusSmartCoolingDefinition;
    }

    private static BlockState smartCoolingPreviewState(BlockState fallback) {
        Block smartCooling = BuiltInRegistries.BLOCK.getOptional(ECO_SMART_COOLING_ID).orElse(null);
        if (smartCooling == null) return fallback;
        BlockState state = smartCooling.defaultBlockState();
        if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        }
        return state;
    }

    private static List<BlockState> smartCoolingAlternatives() {
        Block smartCooling = BuiltInRegistries.BLOCK.getOptional(ECO_SMART_COOLING_ID).orElse(null);
        if (smartCooling == null) return List.of();
        BlockState smartDefault = smartCooling.defaultBlockState();
        if (smartDefault.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            return BlockStateProperties.HORIZONTAL_FACING.getPossibleValues().stream()
                .map(dir -> smartDefault.setValue(BlockStateProperties.HORIZONTAL_FACING, dir))
                .toList();
        }
        return List.of(smartDefault);
    }

    private static ECOMultiblockRequirement coolingOptionalRequirement(BlockState defaultCasing) {
        List<BlockState> alts = smartCoolingAlternatives();
        return alts.isEmpty() ? ECOMultiblockRequirement.of(defaultCasing)
            : new ECOMultiblockRequirement(defaultCasing, alts);
    }

    private static ECOMultiblockRequirement megaUpperBusSlotRequirement(BlockState defaultCasing, BlockState megaInterface) {
        List<BlockState> alts = new ArrayList<>();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            alts.add(megaInterface.setValue(TieredWorkstationInterfaceBlock.FACING, dir));
        }
        alts.addAll(smartCoolingAlternatives());
        return new ECOMultiblockRequirement(defaultCasing, List.copyOf(alts));
    }

    /** Compact 2x2x2: controller at canonical anchor (1, 1, 0), footprint x=[0..1], y=[0..1], z=[0..1]. */
    private static MultiBlockDefinition buildCompact(boolean previewSmartCooling) {
        BlockState casing = ModBlocks.COMPACT_CASING.get().defaultBlockState();
        BlockState controller = ModBlocks.COMPACT_CONTROLLER.get().defaultBlockState()
            .setValue(TieredWorkstationBlock.FACING, Direction.NORTH);
        BlockState iface = ModBlocks.COMPACT_INTERFACE.get().defaultBlockState()
            .setValue(TieredWorkstationInterfaceBlock.FACING, Direction.NORTH);
        BlockState outputHatch = ModBlocks.COMPACT_OUTPUT_HATCH.get().defaultBlockState();
        BlockState inputHatch = ModBlocks.COMPACT_INPUT_HATCH.get().defaultBlockState();

        var builder = MultiBlockDefinition.builder(ModBlocks.COMPACT_CONTROLLER)
            // Lower layer (y = 0)
            .setBlock(new BlockPos(0, 0, 0), casing)
            .setBlock(new BlockPos(1, 0, 0), iface)
            .setBlock(new BlockPos(0, 0, 1), outputHatch)
            .setBlock(new BlockPos(1, 0, 1), inputHatch)
            // Upper layer (y = 1)
            .setBlock(new BlockPos(0, 1, 0), casing)
            .setBlock(new BlockPos(1, 1, 0), controller)
            .setBlock(new BlockPos(0, 1, 1), casing);
        if (previewSmartCooling) {
            builder.setBlock(new BlockPos(1, 1, 1), smartCoolingPreviewState(casing));
        } else {
            builder.setRequirement(new BlockPos(1, 1, 1), coolingOptionalRequirement(casing));
        }
        return builder
            .onFormed(ModMultiBlocks::markPreviewFormed)
            .create(def -> {});
    }

    /**
     * Mega 5x3x3: elevated controller at top front center (1, 2, 0), footprint x=[-1..3], y=[0..2], z=[0..2].
     * Back face supports Pattern Bus #1 at (1, 0, 2), optional Pattern Bus #2 directly above at (1, 1, 2),
     * and optional ECO Smart Cooling Module at top back center (1, 2, 2) or (1, 1, 2).
     */
    private static MultiBlockDefinition buildMega(boolean previewSmartCooling, boolean previewDualBus) {
        BlockState casing = ModBlocks.MEGA_CASING.get().defaultBlockState();
        BlockState core = ModBlocks.MEGA_CORE.get().defaultBlockState();
        BlockState controller = ModBlocks.MEGA_CONTROLLER.get().defaultBlockState()
            .setValue(TieredWorkstationBlock.FACING, Direction.NORTH);
        BlockState iface = ModBlocks.MEGA_INTERFACE.get().defaultBlockState()
            .setValue(TieredWorkstationInterfaceBlock.FACING, Direction.SOUTH);
        BlockState outputHatch = ModBlocks.MEGA_OUTPUT_HATCH.get().defaultBlockState();
        BlockState inputHatch = ModBlocks.MEGA_INPUT_HATCH.get().defaultBlockState();

        var builder = MultiBlockDefinition.builder(ModBlocks.MEGA_CONTROLLER);

        // Layer y = 0: full 5x3 base of casings, with Output / Pattern Bus #1 / Input centered at back (z = 2)
        for (int x = -1; x <= 3; x++) {
            for (int z = 0; z <= 2; z++) {
                BlockPos p = new BlockPos(x, 0, z);
                if (z == 2 && x == 0) builder.setBlock(p, outputHatch);
                else if (z == 2 && x == 1) builder.setBlock(p, iface);
                else if (z == 2 && x == 2) builder.setBlock(p, inputHatch);
                else builder.setBlock(p, casing);
            }
        }

        // Layer y = 1: front [casing, core, core, core, casing], mid [5x core],
        // back [casing, casing, casing/PatternBus#2/smartCooling, casing, casing]
        builder.setBlock(new BlockPos(-1, 1, 0), casing);
        builder.setBlock(new BlockPos(0, 1, 0), core);
        builder.setBlock(new BlockPos(1, 1, 0), core);
        builder.setBlock(new BlockPos(2, 1, 0), core);
        builder.setBlock(new BlockPos(3, 1, 0), casing);
        for (int x = -1; x <= 3; x++) {
            builder.setBlock(new BlockPos(x, 1, 1), core);
        }
        builder.setBlock(new BlockPos(-1, 1, 2), casing);
        builder.setBlock(new BlockPos(0, 1, 2), casing);
        if (previewDualBus) {
            builder.setBlock(new BlockPos(1, 1, 2), iface);
        } else {
            builder.setRequirement(new BlockPos(1, 1, 2), megaUpperBusSlotRequirement(casing, iface));
        }
        builder.setBlock(new BlockPos(2, 1, 2), casing);
        builder.setBlock(new BlockPos(3, 1, 2), casing);

        // Layer y = 2: elevated Controller at front center (1, 2, 0), 3x core in center row (z = 1, x = 0..2),
        // optional Smart Cooling Module at top back center (1, 2, 2), casing perimeter
        for (int x = -1; x <= 3; x++) {
            for (int z = 0; z <= 2; z++) {
                BlockPos p = new BlockPos(x, 2, z);
                if (z == 0 && x == 1) builder.setBlock(p, controller);
                else if (z == 1 && x >= 0 && x <= 2) builder.setBlock(p, core);
                else if (z == 2 && x == 1) {
                    if (previewSmartCooling) {
                        builder.setBlock(p, smartCoolingPreviewState(casing));
                    } else {
                        builder.setRequirement(p, coolingOptionalRequirement(casing));
                    }
                }
                else builder.setBlock(p, casing);
            }
        }

        return builder
            .onFormed(ModMultiBlocks::markPreviewFormed)
            .create(def -> {});
    }

    private static void markPreviewFormed(BlockPos pos, net.minecraft.world.level.Level level) {
        BlockState state = level.getBlockState(pos);
        BlockState next = state;
        if (next.hasProperty(TieredWorkstationBlock.FORMED)) {
            next = next.setValue(TieredWorkstationBlock.FORMED, true);
        } else if (next.hasProperty(TieredWorkstationPartBlock.FORMED)) {
            next = next.setValue(TieredWorkstationPartBlock.FORMED, true);
        } else if (next.hasProperty(TieredWorkstationInterfaceBlock.FORMED)) {
            next = next.setValue(TieredWorkstationInterfaceBlock.FORMED, true);
        } else if (next.hasProperty(TieredWorkstationInputHatchBlock.FORMED)) {
            next = next.setValue(TieredWorkstationInputHatchBlock.FORMED, true);
        } else if (next.hasProperty(TieredWorkstationOutputHatchBlock.FORMED)) {
            next = next.setValue(TieredWorkstationOutputHatchBlock.FORMED, true);
        }
        if (next != state) {
            level.setBlockAndUpdate(pos, next);
        }
    }
}
