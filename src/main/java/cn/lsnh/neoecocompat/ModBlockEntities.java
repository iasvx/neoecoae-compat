package cn.lsnh.neoecocompat;

import cn.lsnh.neoecocompat.workstation.TieredWorkstationControllerBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInputHatchBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationOutputHatchBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPartBlockEntity;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, NeoEcoCompat.MOD_ID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationControllerBlockEntity>> COMPACT_CONTROLLER =
        BLOCK_ENTITIES.register("compact_workstation_controller", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationControllerBlockEntity(ModBlockEntities.COMPACT_CONTROLLER.get(), pos, state, WorkstationTier.COMPACT),
                ModBlocks.COMPACT_CONTROLLER.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationControllerBlockEntity>> MEGA_CONTROLLER =
        BLOCK_ENTITIES.register("mega_workstation_controller", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationControllerBlockEntity(ModBlockEntities.MEGA_CONTROLLER.get(), pos, state, WorkstationTier.MEGA),
                ModBlocks.MEGA_CONTROLLER.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationPartBlockEntity>> WORKSTATION_PART =
        BLOCK_ENTITIES.register("workstation_part", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationPartBlockEntity(ModBlockEntities.WORKSTATION_PART.get(), pos, state),
                ModBlocks.COMPACT_CASING.get(),
                ModBlocks.MEGA_CASING.get(),
                ModBlocks.MEGA_CORE.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationInputHatchBlockEntity>> INPUT_HATCH =
        BLOCK_ENTITIES.register("workstation_input_hatch", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationInputHatchBlockEntity(ModBlockEntities.INPUT_HATCH.get(), pos, state),
                ModBlocks.COMPACT_INPUT_HATCH.get(),
                ModBlocks.MEGA_INPUT_HATCH.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationOutputHatchBlockEntity>> OUTPUT_HATCH =
        BLOCK_ENTITIES.register("workstation_output_hatch", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationOutputHatchBlockEntity(ModBlockEntities.OUTPUT_HATCH.get(), pos, state),
                ModBlocks.COMPACT_OUTPUT_HATCH.get(),
                ModBlocks.MEGA_OUTPUT_HATCH.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationInterfaceBlockEntity>> COMPACT_INTERFACE =
        BLOCK_ENTITIES.register("compact_workstation_interface", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationInterfaceBlockEntity(ModBlockEntities.COMPACT_INTERFACE.get(), pos, state, WorkstationTier.COMPACT),
                ModBlocks.COMPACT_INTERFACE.get()
            ).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredWorkstationInterfaceBlockEntity>> MEGA_INTERFACE =
        BLOCK_ENTITIES.register("mega_workstation_interface", () ->
            BlockEntityType.Builder.of(
                (pos, state) -> new TieredWorkstationInterfaceBlockEntity(ModBlockEntities.MEGA_INTERFACE.get(), pos, state, WorkstationTier.MEGA),
                ModBlocks.MEGA_INTERFACE.get()
            ).build(null));

    private ModBlockEntities() {}

    public static void register(IEventBus modEventBus) {
        BLOCK_ENTITIES.register(modEventBus);
    }
}
