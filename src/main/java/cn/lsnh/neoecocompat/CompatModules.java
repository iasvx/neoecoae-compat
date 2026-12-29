package cn.lsnh.neoecocompat;

import cn.lsnh.neoecocompat.compat.enderio.EnderIOWorkstationCompat;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat;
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
            boolean mekanismSunLoaded = modList.isLoaded("mekanismsun");
            boolean mekmmLoaded = modList.isLoaded("mekmm");
            MekanismWorkstationCompat.register(appMekLoaded, mekanismSunLoaded, mekmmLoaded);
            NeoEcoCompat.LOGGER.info(
                "Registered NeoECOAE Large Working Station compatibility for Mekanism (appmek: {}, mekanismsun: {}, mekmm: {}).",
                appMekLoaded ? "enabled" : "disabled",
                mekanismSunLoaded ? "enabled" : "disabled",
                mekmmLoaded ? "enabled" : "disabled"
            );
        }
        if (modList.isLoaded("powah")) {
            PowahWorkstationCompat.register();
            NeoEcoCompat.LOGGER.info("Registered NeoECOAE Large Working Station compatibility for Powah! (Energizing Orb).");
        }
    }
}
