package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInputHatchBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal;
import cn.dancingsnow.neoecoae.gui.workstation.SmartCoolingModuleUI;
import cn.lsnh.neoecocompat.workstation.ICompatWorkstationController;
import cn.lsnh.neoecocompat.workstation.ISmartCoolingHostBridge;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Lets ECO's native Smart Cooling Controller GUI display live state for our Compact & Mega workstations.
 */
@Mixin(value = SmartCoolingModuleUI.class, remap = false)
public abstract class SmartCoolingModuleUIMixin {

    @Unique
    private static ICompatWorkstationController neoecoaeCompat$findCompatController(
        ECOLargeIntegratedWorkingStationInputHatchBlockEntity host
    ) {
        if (host.getCluster() != null && host.getCluster().getController() != null) {
            return null;
        }
        return host instanceof ISmartCoolingHostBridge bridge ? bridge.neoecoaeCompat$getCompatController() : null;
    }

    @Unique
    private static byte neoecoaeCompat$phaseOrdinal(
        ECOLargeIntegratedWorkingStationInputHatchBlockEntity host,
        ICompatWorkstationController controller
    ) {
        // SmartCoolingModuleUI.Phase order: 0=OFFLINE, 1=DISABLED, 2=ACTIVE, 3=ALERT
        if (host.getMarkedCoolant().isEmpty() && host.tank.isEmpty()) {
            return 3; // ALERT
        }
        if (!controller.isCompatTemperatureEnabled()) {
            return 1; // DISABLED
        }
        return controller.hasCompatSmartCoolingProblem() ? (byte) 3 : (byte) 2;
    }

    @Inject(method = "snapshot", at = @At("HEAD"), cancellable = true)
    private static void neoecoaeCompat$snapshot(
        ECOLargeIntegratedWorkingStationInputHatchBlockEntity host,
        CallbackInfoReturnable<Tag> cir
    ) {
        ICompatWorkstationController controller = neoecoaeCompat$findCompatController(host);
        if (controller == null) return;
        CompoundTag tag = new CompoundTag();
        tag.putByte("phase", neoecoaeCompat$phaseOrdinal(host, controller));
        tag.putDouble("target", host.getTargetTemperature());
        tag.putDouble("temperature", controller.getCompatTemperatureKelvin());
        tag.putDouble("temperatureSpan", LargeWorkstationThermal.temperatureSpan());
        tag.putInt("coolant", controller.getCompatCoolantPerTick());
        tag.putDouble("power", controller.getCompatSmartCoolingPower());
        cir.setReturnValue(tag);
    }

    @Inject(method = "status", at = @At("HEAD"), cancellable = true)
    private static void neoecoaeCompat$status(
        ECOLargeIntegratedWorkingStationInputHatchBlockEntity host,
        CallbackInfoReturnable<Component> cir
    ) {
        ICompatWorkstationController controller = neoecoaeCompat$findCompatController(host);
        if (controller == null) return;
        if (host.getMarkedCoolant().isEmpty() && host.tank.isEmpty()) {
            cir.setReturnValue(Component.translatable("gui.neoecoae.smart_cooling.unmarked"));
            return;
        }
        if (!controller.isCompatTemperatureEnabled()) {
            cir.setReturnValue(Component.translatable("gui.neoecoae.smart_cooling.disabled"));
            return;
        }
        cir.setReturnValue(controller.getCompatSmartCoolingStatusText());
    }

    @Inject(method = "statusHint", at = @At("HEAD"), cancellable = true)
    private static void neoecoaeCompat$statusHint(
        ECOLargeIntegratedWorkingStationInputHatchBlockEntity host,
        CallbackInfoReturnable<Component> cir
    ) {
        ICompatWorkstationController controller = neoecoaeCompat$findCompatController(host);
        if (controller == null) return;
        if (!controller.isCompatTemperatureEnabled()) {
            cir.setReturnValue(Component.translatable("gui.neoecoae.smart_cooling.coolant_mode"));
            return;
        }
        cir.setReturnValue(Component.empty());
    }
}
