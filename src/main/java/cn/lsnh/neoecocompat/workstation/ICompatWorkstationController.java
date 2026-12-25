package cn.lsnh.neoecocompat.workstation;

import net.minecraft.network.chat.Component;

/**
 * Contract exposed by our Compact and Mega workstation controllers so ECO's native
 * Smart Cooling Controller can regulate temperature and auto-pull coolant from ME seamlessly.
 */
public interface ICompatWorkstationController {
    boolean isCompatFormed();
    boolean isCompatActiveCooling();
    boolean isCompatTemperatureEnabled();
    boolean hasCompatSmartCoolingProblem();
    double getCompatTemperatureKelvin();
    int getCompatCoolantPerTick();
    double getCompatSmartCoolingPower();
    long getCompatCoolantStockCapMb();
    Component getCompatSmartCoolingStatusText();
    void onCompatCoolantChanged();
    void revalidateStructure();
}
