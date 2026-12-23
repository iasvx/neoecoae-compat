package cn.lsnh.neoecocompat;

import cn.lsnh.neoecocompat.compat.enderio.EnderIOWorkstationCompat;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import net.neoforged.fml.ModList;

public final class CompatModules {
    private CompatModules() {}

    public static void registerAll() {
        ModList modList = ModList.get();
        if (modList.isLoaded("enderio")) {
            EnderIOWorkstationCompat.register();
            NeoEcoCompat.LOGGER.info("Registered NeoECOAE Large Working Station compatibility for Ender IO (Alloy Smelter).");
        }
        if (modList.isLoaded("mekanism")) {
            boolean appMekLoaded = modList.isLoaded("appmek");
            MekanismWorkstationCompat.register(appMekLoaded);
            NeoEcoCompat.LOGGER.info(
                "Registered NeoECOAE Large Working Station compatibility for Mekanism (Applied Mekanistics chemical bridge: {}).",
                appMekLoaded ? "enabled" : "disabled"
            );
        }
    }
}
