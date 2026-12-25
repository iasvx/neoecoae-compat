package cn.lsnh.neoecocompat;

import appeng.init.client.InitScreens;
import cn.lsnh.neoecocompat.client.CompactWorkstationRenderer;
import cn.lsnh.neoecocompat.client.ConnectedWorkstationBakedModel;
import cn.lsnh.neoecocompat.client.MegaWorkstationRenderer;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceMenu;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

@Mod(value = NeoEcoCompat.MOD_ID, dist = Dist.CLIENT)
@EventBusSubscriber(modid = NeoEcoCompat.MOD_ID, value = Dist.CLIENT)
public final class NeoEcoCompatClient {
    public NeoEcoCompatClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        InitScreens.<TieredWorkstationInterfaceMenu, TieredWorkstationInterfaceScreen>register(
            event,
            ModMenus.COMPACT_INTERFACE.get(),
            TieredWorkstationInterfaceScreen::new,
            "/screens/compact_workstation_interface.json"
        );
        InitScreens.<TieredWorkstationInterfaceMenu, TieredWorkstationInterfaceScreen>register(
            event,
            ModMenus.MEGA_INTERFACE.get(),
            TieredWorkstationInterfaceScreen::new,
            "/screens/mega_workstation_interface.json"
        );
    }

    @SubscribeEvent
    public static void modifyBakedModels(ModelEvent.ModifyBakingResult event) {
        ConnectedWorkstationBakedModel.wrapModels(event);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.COMPACT_CONTROLLER.get(), CompactWorkstationRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MEGA_CONTROLLER.get(), MegaWorkstationRenderer::new);
    }
}
