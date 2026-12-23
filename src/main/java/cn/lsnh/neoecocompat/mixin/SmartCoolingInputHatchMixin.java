package cn.lsnh.neoecocompat.mixin;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEFluidKey;
import appeng.api.storage.StorageHelper;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInputHatchBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.NEBlockEntity;
import cn.dancingsnow.neoecoae.config.NEConfig;
import cn.dancingsnow.neoecoae.integration.ae2.keyreuse.ECOKeyFactory;
import cn.dancingsnow.neoecoae.multiblock.cluster.NEIntegratedWorkingStationCluster;
import cn.lsnh.neoecocompat.workstation.ICompatWorkstationController;
import cn.lsnh.neoecocompat.workstation.ISmartCoolingHostBridge;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationStructure;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Bridges ECO's native Smart Cooling Module to our Compact and Mega workstation multiblocks
 * without interfering with ECO's own Large Integrated Working Station.
 */
@Mixin(value = ECOLargeIntegratedWorkingStationInputHatchBlockEntity.class, remap = false)
public abstract class SmartCoolingInputHatchMixin
    extends NEBlockEntity<NEIntegratedWorkingStationCluster, ECOLargeIntegratedWorkingStationInputHatchBlockEntity>
    implements ISmartCoolingHostBridge {

    @Shadow
    @Final
    public FluidTank tank;

    @Shadow
    private FluidStack markedCoolant;

    @Shadow
    private boolean returnUnmarkedCoolant;

    @Shadow
    public abstract boolean isSmartCoolingModule();

    @Unique
    @Nullable
    private BlockPos neoecoaeCompat$controllerPos;

    protected SmartCoolingInputHatchMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state, null);
    }

    @Override
    public void neoecoaeCompat$setCompatController(@Nullable BlockPos controllerPos) {
        if (!Objects.equals(this.neoecoaeCompat$controllerPos, controllerPos)) {
            this.neoecoaeCompat$controllerPos = controllerPos;
            if (getMainNode().isReady()) {
                onGridConnectableSidesChanged();
            }
            markForUpdate();
            if (level != null) {
                level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
            }
        }
    }

    @Override
    @Nullable
    public BlockPos neoecoaeCompat$getCompatControllerPos() {
        return neoecoaeCompat$controllerPos;
    }

    @Override
    @Nullable
    public ICompatWorkstationController neoecoaeCompat$getCompatController() {
        if (neoecoaeCompat$controllerPos == null || level == null) {
            return null;
        }
        if (!level.hasChunkAt(neoecoaeCompat$controllerPos)) {
            return null;
        }
        BlockEntity be = level.getBlockEntity(neoecoaeCompat$controllerPos);
        if (be instanceof ICompatWorkstationController controller && controller.isCompatFormed()) {
            return controller;
        }
        return null;
    }

    @Inject(method = "getGridConnectableSides", at = @At("RETURN"), cancellable = true)
    private void neoecoaeCompat$connectToCompatMultiblock(BlockOrientation orientation, CallbackInfoReturnable<Set<Direction>> cir) {
        if (cir.getReturnValue().isEmpty() && isSmartCoolingModule() && neoecoaeCompat$controllerPos != null) {
            cir.setReturnValue(EnumSet.allOf(Direction.class));
        }
    }

    @Inject(method = "notifyController", at = @At("TAIL"))
    private void neoecoaeCompat$notifyCompatController(CallbackInfo ci) {
        ICompatWorkstationController controller = neoecoaeCompat$getCompatController();
        if (controller != null) {
            controller.onCompatCoolantChanged();
        }
    }

    @Inject(method = "pullNetworkCoolant", at = @At("HEAD"), cancellable = true)
    private void neoecoaeCompat$pullCoolantForCompat(CallbackInfo ci) {
        if (getCluster() != null && getCluster().getController() != null) {
            return; // Belongs to vanilla ECO workstation
        }
        ICompatWorkstationController controller = neoecoaeCompat$getCompatController();
        if (controller == null) {
            return;
        }
        ci.cancel();

        if (returnUnmarkedCoolant && tank.isEmpty()) {
            returnUnmarkedCoolant = false;
            setChanged();
        }
        if (markedCoolant.isEmpty() && !returnUnmarkedCoolant) return;
        if (!getMainNode().isActive()) return;
        var grid = getMainNode().getGrid();
        if (grid == null) return;
        var inventory = grid.getStorageService().getInventory();
        if (!tank.isEmpty() && (returnUnmarkedCoolant
            || !FluidStack.isSameFluidSameComponents(tank.getFluid(), markedCoolant))) {
            long returned = inventory.insert(ECOKeyFactory.fluid(tank.getFluid()), tank.getFluidAmount(),
                Actionable.MODULATE, IActionSource.ofMachine(this));
            if (returned > 0) tank.drain((int) returned, IFluidHandler.FluidAction.EXECUTE);
            if (!tank.isEmpty()) return;
        }
        if (returnUnmarkedCoolant) {
            returnUnmarkedCoolant = false;
            setChanged();
        }
        if (markedCoolant.isEmpty() || !controller.isCompatActiveCooling() || tank.getSpace() <= 0) return;
        int threshold = Math.clamp(NEConfig.smartCoolingRefillThresholdPercent, 1, 100);
        if ((long) tank.getFluidAmount() * 100L >= (long) tank.getCapacity() * threshold) return;
        AEFluidKey selected = ECOKeyFactory.fluid(markedCoolant);
        int space = tank.fill(selected.toStack(tank.getSpace()), IFluidHandler.FluidAction.SIMULATE);
        if (space <= 0) return;
        long extracted = StorageHelper.poweredExtraction(grid.getEnergyService(), inventory, selected,
            space, IActionSource.ofMachine(this));
        if (extracted > 0) tank.fill(selected.toStack((int) extracted), IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    public void onReady() {
        super.onReady();
        if (isSmartCoolingModule() && level instanceof ServerLevel serverLevel) {
            TieredWorkstationStructure.notifyNearbyControllers(serverLevel, worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        BlockPos oldController = neoecoaeCompat$controllerPos;
        neoecoaeCompat$controllerPos = null;
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) {
            if (oldController != null && serverLevel.hasChunkAt(oldController)
                && serverLevel.getBlockEntity(oldController) instanceof ICompatWorkstationController controller) {
                controller.revalidateStructure();
            } else if (isSmartCoolingModule()) {
                TieredWorkstationStructure.notifyNearbyControllers(serverLevel, worldPosition);
            }
        }
    }
}
