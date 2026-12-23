package cn.lsnh.neoecocompat;

import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationOutputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPartBlock;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(NeoEcoCompat.MOD_ID);

    // ---- Compact (Early-game 2x2x2) ----
    public static final DeferredBlock<TieredWorkstationBlock> COMPACT_CONTROLLER = BLOCKS.register(
        "compact_workstation_controller",
        () -> new TieredWorkstationBlock(WorkstationTier.COMPACT, machineProps(MapColor.METAL, 4.0F))
    );
    public static final DeferredBlock<TieredWorkstationPartBlock> COMPACT_CASING = BLOCKS.register(
        "compact_workstation_casing",
        () -> new TieredWorkstationPartBlock(WorkstationTier.COMPACT, false, machineProps(MapColor.METAL, 3.5F))
    );
    public static final DeferredBlock<TieredWorkstationInterfaceBlock> COMPACT_INTERFACE = BLOCKS.register(
        "compact_workstation_interface",
        () -> new TieredWorkstationInterfaceBlock(WorkstationTier.COMPACT, machineProps(MapColor.METAL, 3.5F))
    );
    public static final DeferredBlock<TieredWorkstationInputHatchBlock> COMPACT_INPUT_HATCH = BLOCKS.register(
        "compact_workstation_input_hatch",
        () -> new TieredWorkstationInputHatchBlock(WorkstationTier.COMPACT, machineProps(MapColor.COLOR_BLUE, 3.5F))
    );
    public static final DeferredBlock<TieredWorkstationOutputHatchBlock> COMPACT_OUTPUT_HATCH = BLOCKS.register(
        "compact_workstation_output_hatch",
        () -> new TieredWorkstationOutputHatchBlock(WorkstationTier.COMPACT, machineProps(MapColor.COLOR_ORANGE, 3.5F))
    );

    // ---- Mega (End-game 5x3x3) ----
    public static final DeferredBlock<TieredWorkstationBlock> MEGA_CONTROLLER = BLOCKS.register(
        "mega_workstation_controller",
        () -> new TieredWorkstationBlock(WorkstationTier.MEGA, machineProps(MapColor.COLOR_PURPLE, 8.0F).lightLevel(s -> s.getValue(TieredWorkstationBlock.WORKING) ? 12 : 4))
    );
    public static final DeferredBlock<TieredWorkstationPartBlock> MEGA_CASING = BLOCKS.register(
        "mega_workstation_casing",
        () -> new TieredWorkstationPartBlock(WorkstationTier.MEGA, false, machineProps(MapColor.COLOR_BLACK, 8.0F))
    );
    public static final DeferredBlock<TieredWorkstationPartBlock> MEGA_CORE = BLOCKS.register(
        "mega_workstation_core",
        () -> new TieredWorkstationPartBlock(WorkstationTier.MEGA, true, machineProps(MapColor.COLOR_MAGENTA, 8.0F).lightLevel(s -> s.getValue(TieredWorkstationPartBlock.FORMED) ? 14 : 6))
    );
    public static final DeferredBlock<TieredWorkstationInterfaceBlock> MEGA_INTERFACE = BLOCKS.register(
        "mega_workstation_interface",
        () -> new TieredWorkstationInterfaceBlock(WorkstationTier.MEGA, machineProps(MapColor.COLOR_PURPLE, 8.0F))
    );
    public static final DeferredBlock<TieredWorkstationInputHatchBlock> MEGA_INPUT_HATCH = BLOCKS.register(
        "mega_workstation_input_hatch",
        () -> new TieredWorkstationInputHatchBlock(WorkstationTier.MEGA, machineProps(MapColor.COLOR_CYAN, 8.0F))
    );
    public static final DeferredBlock<TieredWorkstationOutputHatchBlock> MEGA_OUTPUT_HATCH = BLOCKS.register(
        "mega_workstation_output_hatch",
        () -> new TieredWorkstationOutputHatchBlock(WorkstationTier.MEGA, machineProps(MapColor.COLOR_YELLOW, 8.0F))
    );

    private ModBlocks() {}

    private static BlockBehaviour.Properties machineProps(MapColor color, float strength) {
        return BlockBehaviour.Properties.of()
            .mapColor(color)
            .strength(strength, strength * 3.0F)
            .sound(SoundType.METAL)
            .requiresCorrectToolForDrops();
    }

    public static List<DeferredBlock<? extends Block>> allBlocks() {
        return List.of(
            COMPACT_CONTROLLER,
            COMPACT_CASING,
            COMPACT_INTERFACE,
            COMPACT_INPUT_HATCH,
            COMPACT_OUTPUT_HATCH,
            MEGA_CONTROLLER,
            MEGA_CASING,
            MEGA_CORE,
            MEGA_INTERFACE,
            MEGA_INPUT_HATCH,
            MEGA_OUTPUT_HATCH
        );
    }

    public static void register(IEventBus modEventBus) {
        BLOCKS.register(modEventBus);
    }
}
