package cn.lsnh.neoecocompat;

import appeng.api.upgrades.Upgrades;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(NeoEcoCompat.MOD_ID);

    public static final ResourceLocation ENDERIO_CARD_ID = NeoEcoCompat.id("workstation_module_enderio");
    public static final ResourceLocation MEKANISM_BASIC_CARD_ID = NeoEcoCompat.id("workstation_module_mekanism_basic");
    public static final ResourceLocation MEKANISM_CARD_ID = NeoEcoCompat.id("workstation_module_mekanism");
    public static final ResourceLocation POWAH_CARD_ID = NeoEcoCompat.id("workstation_module_powah");

    @Nullable
    public static DeferredItem<Item> ENDERIO_MODULE_CARD;
    @Nullable
    public static DeferredItem<Item> MEKANISM_BASIC_MODULE_CARD;
    @Nullable
    public static DeferredItem<Item> MEKANISM_MODULE_CARD;
    @Nullable
    public static DeferredItem<Item> POWAH_MODULE_CARD;

    public static final List<DeferredItem<BlockItem>> BLOCK_ITEMS = new ArrayList<>();

    private ModItems() {}

    public static void register(IEventBus modEventBus) {
        if (ModList.get().isLoaded("enderio")) {
            ENDERIO_MODULE_CARD = ITEMS.registerItem(ENDERIO_CARD_ID.getPath(), Upgrades::createUpgradeCardItem);
        }
        if (ModList.get().isLoaded("mekanism")) {
            MEKANISM_BASIC_MODULE_CARD = ITEMS.registerItem(MEKANISM_BASIC_CARD_ID.getPath(), Upgrades::createUpgradeCardItem);
            MEKANISM_MODULE_CARD = ITEMS.registerItem(MEKANISM_CARD_ID.getPath(), Upgrades::createUpgradeCardItem);
        }
        if (ModList.get().isLoaded("powah")) {
            POWAH_MODULE_CARD = ITEMS.registerItem(POWAH_CARD_ID.getPath(), Upgrades::createUpgradeCardItem);
        }
        for (var block : ModBlocks.allBlocks()) {
            BLOCK_ITEMS.add(ITEMS.registerSimpleBlockItem(block));
        }
        ITEMS.register(modEventBus);
    }

    public static void appendToCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (ENDERIO_MODULE_CARD != null) {
            event.accept(ENDERIO_MODULE_CARD.get());
        }
        if (MEKANISM_BASIC_MODULE_CARD != null) {
            event.accept(MEKANISM_BASIC_MODULE_CARD.get());
        }
        if (MEKANISM_MODULE_CARD != null) {
            event.accept(MEKANISM_MODULE_CARD.get());
        }
        if (POWAH_MODULE_CARD != null) {
            event.accept(POWAH_MODULE_CARD.get());
        }
        for (var blockItem : BLOCK_ITEMS) {
            event.accept(blockItem.get());
        }
    }
}
