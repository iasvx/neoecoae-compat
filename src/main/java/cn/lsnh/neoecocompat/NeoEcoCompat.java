package cn.lsnh.neoecocompat;

import appeng.api.AECapabilities;
import appeng.api.upgrades.Upgrades;
import appeng.core.definitions.AEItems;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

@Mod(NeoEcoCompat.MOD_ID)
public final class NeoEcoCompat {
    public static final String MOD_ID = "neoecoae_compat";
    public static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation NEOECOAE_MAIN_TAB = ResourceLocation.fromNamespaceAndPath("neoecoae", "main");

    public NeoEcoCompat(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, CompatConfig.SPEC);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModBlockEntities.register(modEventBus);
        ModMenus.register(modEventBus);

        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerCapabilities);
        modEventBus.addListener(this::addCreativeTabContents);

        // Register modules & recipe adapters during mod construction so client
        // ModelEvent.RegisterAdditional sees custom idle/working models before baking.
        CompatModules.registerAll();
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Upgrades.add(AEItems.CAPACITY_CARD, ModBlocks.COMPACT_INTERFACE.get(), WorkstationTier.COMPACT.maxCapacityCards());
            Upgrades.add(AEItems.CAPACITY_CARD, ModBlocks.MEGA_INTERFACE.get(), WorkstationTier.MEGA.maxCapacityCards());
            // Do NOT touch NEMultiBlocks here — NEConfig has not finished loading during FMLCommonSetupEvent.
            // NEMultiBlocksMixin lazily appends our Compact & Mega definitions at the end of NEMultiBlocks.<clinit>.
            cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider.registerEcoPostAccounting();
            cn.lsnh.neoecocompat.compat.thunderbolt.ThunderboltWorkstationCompat.registerIfPresent();
        });
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        // Register AE2 IN_WORLD_GRID_NODE_HOST capability on ALL multiblock BEs so AE2 cables,
        // internal multiblock connections, and ae2lt Overload Frequency Cards discover their IGridNode!
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.COMPACT_CONTROLLER.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.MEGA_CONTROLLER.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.COMPACT_INTERFACE.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.MEGA_INTERFACE.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.WORKSTATION_PART.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.INPUT_HATCH.get(), (be, ctx) -> be);
        event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, ModBlockEntities.OUTPUT_HATCH.get(), (be, ctx) -> be);

        event.registerBlockEntity(
            Capabilities.EnergyStorage.BLOCK,
            ModBlockEntities.COMPACT_INTERFACE.get(),
            (be, side) -> be.getEnergyStorage(side)
        );
        event.registerBlockEntity(
            Capabilities.EnergyStorage.BLOCK,
            ModBlockEntities.MEGA_INTERFACE.get(),
            (be, side) -> be.getEnergyStorage(side)
        );
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            ModBlockEntities.INPUT_HATCH.get(),
            (be, side) -> be.tank
        );
        event.registerBlockEntity(
            Capabilities.FluidHandler.BLOCK,
            ModBlockEntities.OUTPUT_HATCH.get(),
            (be, side) -> be.externalHandler
        );
    }

    private void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (!event.getTabKey().location().equals(NEOECOAE_MAIN_TAB)) {
            return;
        }
        ModItems.appendToCreativeTab(event);
    }
}
