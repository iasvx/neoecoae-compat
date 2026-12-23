package cn.lsnh.neoecocompat;

import appeng.helpers.patternprovider.PatternProviderLogicHost;
import appeng.menu.implementations.MenuTypeBuilder;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceMenu;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, NeoEcoCompat.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<TieredWorkstationInterfaceMenu>> COMPACT_INTERFACE =
        MENUS.register("compact_workstation_interface", () ->
            MenuTypeBuilder.create(
                (id, inv, host) -> new TieredWorkstationInterfaceMenu(ModMenus.COMPACT_INTERFACE.get(), id, inv, host, WorkstationTier.COMPACT),
                PatternProviderLogicHost.class
            ).buildUnregistered(NeoEcoCompat.id("compact_workstation_interface")));

    public static final DeferredHolder<MenuType<?>, MenuType<TieredWorkstationInterfaceMenu>> MEGA_INTERFACE =
        MENUS.register("mega_workstation_interface", () ->
            MenuTypeBuilder.create(
                (id, inv, host) -> new TieredWorkstationInterfaceMenu(ModMenus.MEGA_INTERFACE.get(), id, inv, host, WorkstationTier.MEGA),
                PatternProviderLogicHost.class
            ).buildUnregistered(NeoEcoCompat.id("mega_workstation_interface")));

    private ModMenus() {}

    public static void register(IEventBus modEventBus) {
        MENUS.register(modEventBus);
    }
}
