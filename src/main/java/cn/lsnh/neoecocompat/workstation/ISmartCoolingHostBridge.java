package cn.lsnh.neoecocompat.workstation;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

/**
 * Duck interface injected via Mixin onto ECO's ECOLargeIntegratedWorkingStationInputHatchBlockEntity
 * so ECO's native Smart Cooling Module can attach to our Compact and Mega multiblocks.
 */
public interface ISmartCoolingHostBridge {
    void neoecoaeCompat$setCompatController(@Nullable BlockPos controllerPos);
    @Nullable BlockPos neoecoaeCompat$getCompatControllerPos();
    @Nullable ICompatWorkstationController neoecoaeCompat$getCompatController();
    void neoecoaeCompat$requestImmediateCoolantSync();
}
