package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.integration.common.xei.multiblock.MultiBlockInfoWrapper;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockContext;
import cn.dancingsnow.neoecoae.multiblock.definition.MultiBlockDefinition;
import cn.lsnh.neoecocompat.ModMultiBlocks;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/**
 * Enables ECO's top-right Smart Cooling Module toggle in JEI / EMI multiblock previews for
 * Compact (2x2x2) and Mega (5x3x3) workstations, and adds a Dual Pattern Bus toggle for Mega.
 */
@Mixin(value = MultiBlockInfoWrapper.class, remap = false)
public abstract class MultiBlockInfoWrapperMixin {

    @Shadow
    @Final
    private MultiBlockDefinition definition;

    @Shadow
    private Button expandButton;

    @Shadow
    private Button smartCoolingButton;

    @Shadow
    private boolean smartCooling;

    @Shadow
    protected abstract void createScene();

    @Shadow
    protected abstract void setControlTooltip(UIElement element, List<Component> tooltip);

    @Unique
    private boolean neoecoaeCompat$dualBus;

    @Unique
    @Nullable
    private WorkstationTier neoecoaeCompat$tier() {
        return definition.getOwner().value() instanceof TieredWorkstationBlock block ? block.getTier() : null;
    }

    @Inject(method = "isWorkstation", at = @At("HEAD"), cancellable = true)
    private void neoecoaeCompat$treatTieredAsWorkstation(CallbackInfoReturnable<Boolean> cir) {
        if (neoecoaeCompat$tier() != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "previewDefinition", at = @At("HEAD"), cancellable = true)
    private void neoecoaeCompat$previewVariant(CallbackInfoReturnable<MultiBlockDefinition> cir) {
        WorkstationTier tier = neoecoaeCompat$tier();
        if (tier != null) {
            cir.setReturnValue(ModMultiBlocks.forPreview(tier, smartCooling, tier == WorkstationTier.MEGA && neoecoaeCompat$dualBus));
        }
    }

    @Inject(method = "addPreviewCard", at = @At("HEAD"), cancellable = true)
    private void neoecoaeCompat$skipVanillaCard(MultiBlockContext.DummyDelegated ctx, CallbackInfo ci) {
        if (neoecoaeCompat$tier() != null) {
            ci.cancel();
        }
    }

    @Inject(method = "cycleModule", at = @At("HEAD"), cancellable = true)
    private void neoecoaeCompat$toggleDualBusOnMega(int delta, CallbackInfo ci) {
        WorkstationTier tier = neoecoaeCompat$tier();
        if (tier == null) return;
        if (tier == WorkstationTier.MEGA) {
            neoecoaeCompat$dualBus = !neoecoaeCompat$dualBus;
            createScene();
        }
        ci.cancel();
    }

    @Inject(method = "createModularUI", at = @At("TAIL"))
    private void neoecoaeCompat$adjustCompactToolbar(CallbackInfoReturnable<ModularUI> cir) {
        if (neoecoaeCompat$tier() == WorkstationTier.COMPACT) {
            if (expandButton != null) {
                expandButton.setDisplay(false);
            }
            if (smartCoolingButton != null) {
                smartCoolingButton.layout(l -> l.left(12));
            }
        }
    }

    @Inject(method = "updateControlText", at = @At("TAIL"))
    private void neoecoaeCompat$updateTieredControlTooltips(CallbackInfo ci) {
        WorkstationTier tier = neoecoaeCompat$tier();
        if (tier == null) return;

        if (smartCoolingButton != null) {
            String slotKey = tier == WorkstationTier.MEGA
                ? "gui.neoecoae_compat.multiblock.preview.mega_smart_cooling_tip"
                : "gui.neoecoae_compat.multiblock.preview.compact_smart_cooling_tip";
            setControlTooltip(smartCoolingButton, List.of(
                Component.translatable("gui.neoecoae.multiblock.preview.smart_cooling." + (smartCooling ? "on" : "off")),
                Component.translatable(slotKey)
            ));
        }

        if (tier == WorkstationTier.MEGA && expandButton != null) {
            setControlTooltip(expandButton, List.of(
                Component.translatable("gui.neoecoae_compat.multiblock.preview.dual_bus." + (neoecoaeCompat$dualBus ? "on" : "off")),
                Component.translatable("gui.neoecoae_compat.multiblock.preview.dual_bus.tooltip"),
                Component.translatable("gui.neoecoae.multiblock.preview.cycle_hint")
            ));
        }
    }
}
