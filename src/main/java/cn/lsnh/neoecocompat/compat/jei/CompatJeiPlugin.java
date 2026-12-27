package cn.lsnh.neoecocompat.compat.jei;

import cn.dancingsnow.neoecoae.integration.jei.NeoECOAEJeiPlugin;
import cn.lsnh.neoecocompat.ModBlocks;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import net.minecraft.resources.ResourceLocation;

/**
 * Registers Compact & Mega Integrated Working Station controllers as JEI recipe catalysts
 * for NeoECOAE's Large Integrated Working Station recipe category (displayed in the top-left
 * catalyst column of the JEI recipe screen).
 */
@JeiPlugin
public final class CompatJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return NeoEcoCompat.id("jei_plugin");
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalysts(
            NeoECOAEJeiPlugin.LARGE_WORKING_STATION_TYPE,
            ModBlocks.COMPACT_CONTROLLER.get(),
            ModBlocks.MEGA_CONTROLLER.get()
        );
    }
}
