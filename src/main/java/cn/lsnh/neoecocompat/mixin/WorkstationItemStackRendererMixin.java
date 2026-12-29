package cn.lsnh.neoecocompat.mixin;

import cn.dancingsnow.neoecoae.grid.crafting.display.format.BigNumberFormatter;
import cn.dancingsnow.neoecoae.integration.jei.WorkstationItemStackRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.math.BigInteger;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Caches BigNumberFormatter.formatSI() strings for JEI workstation item slot overlays so pages with
 * many multi-output recipes (e.g. scaled Ender IO SAG Mill recipes) avoid per-frame BigDecimal allocations.
 */
@Pseudo
@Mixin(value = WorkstationItemStackRenderer.class, remap = false)
public abstract class WorkstationItemStackRendererMixin {
    @Unique
    private static final int NEOECOAE_COMPAT$MAX_CACHE_SIZE = 2048;

    @Unique
    private static final ConcurrentHashMap<Integer, String> NEOECOAE_COMPAT$COUNT_LABEL_CACHE =
        new ConcurrentHashMap<>();

    @Redirect(
        method = "render(Lnet/minecraft/client/gui/GuiGraphics;Lnet/minecraft/world/item/ItemStack;)V",
        at = @At(
            value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/grid/crafting/display/format/BigNumberFormatter;formatSI(Ljava/math/BigInteger;I)Ljava/lang/String;"
        )
    )
    private String neoecoaeCompat$cachedFormatSI(BigInteger amount, int amountPerUnit) {
        if (amountPerUnit == 1 && amount != null && amount.signum() >= 0 && amount.bitLength() <= 31) {
            int key = amount.intValue();
            String cached = NEOECOAE_COMPAT$COUNT_LABEL_CACHE.get(key);
            if (cached != null) {
                return cached;
            }
            String formatted = BigNumberFormatter.formatSI(amount, amountPerUnit);
            if (NEOECOAE_COMPAT$COUNT_LABEL_CACHE.size() < NEOECOAE_COMPAT$MAX_CACHE_SIZE) {
                NEOECOAE_COMPAT$COUNT_LABEL_CACHE.put(key, formatted);
            }
            return formatted;
        }
        return BigNumberFormatter.formatSI(amount, amountPerUnit);
    }
}
