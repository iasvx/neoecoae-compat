package cn.lsnh.neoecocompat.compat.enderio;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationRecipeAdapters;
import cn.dancingsnow.neoecoae.integration.ae2.keyreuse.ECOKeyFactory;
import cn.dancingsnow.neoecoae.recipe.IntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeIntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.CompatConfig;
import cn.lsnh.neoecocompat.CompatConfig.SagMillBonusMode;
import cn.lsnh.neoecocompat.ModItems;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.content.machines.sag_mill.SagMillingRecipe;
import com.enderio.enderio.content.machines.slicer.SlicingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Ender IO machine recipe compatibility for NeoECOAE Integrated Working Stations:
 * - Alloy Smelter (enderio:alloy_smelting)
 * - Slice'N'Splice (enderio:slicing)
 * - SAG Mill (enderio:sag_milling) with configurable NONE / BALANCED / HIGHEST grinding-ball
 *   expected-value scaling and safe integer batch-size normalization.
 */
public final class EnderIOWorkstationCompat {
    public static final ResourceLocation MODULE_ID = NeoEcoCompat.id("enderio");
    public static final ResourceLocation ALLOY_SMELTING_TYPE = ResourceLocation.fromNamespaceAndPath("enderio", "alloy_smelting");
    public static final ResourceLocation SLICING_TYPE = ResourceLocation.fromNamespaceAndPath("enderio", "slicing");
    public static final ResourceLocation SAG_MILLING_TYPE = ResourceLocation.fromNamespaceAndPath("enderio", "sag_milling");

    private static final int DEFAULT_PRIORITY = 100;
    private static final long BASE_FE_PER_TICK = 60L;
    private static final SizedFluidIngredient EMPTY_FLUID = new SizedFluidIngredient(FluidIngredient.empty(), 1);

    // Grinding ball rational multipliers derived from Ender IO 8.2 grinding_ball.json:
    // BALANCED: median output multiplier 1.35 (27/20, Dark Steel / Conductive Alloy), middle bonus chance 1.50 (3/2)
    // HIGHEST:  max output multiplier 1.75 (7/4, Vibrant Alloy), max bonus chance 2.40 (12/5, End Steel)
    private static final Fraction BALANCED_OUTPUT_MULT = Fraction.of(27, 20);
    private static final Fraction BALANCED_BONUS_MULT = Fraction.of(3, 2);
    private static final Fraction HIGHEST_OUTPUT_MULT = Fraction.of(7, 4);
    private static final Fraction HIGHEST_BONUS_MULT = Fraction.of(12, 5);

    private EnderIOWorkstationCompat() {}

    public static void register() {
        ECOWorkstationModules.register(DEFAULT_PRIORITY, new ECOWorkstationModules.Module(
            MODULE_ID,
            ModItems.ENDERIO_CARD_ID,
            Set.of(ALLOY_SMELTING_TYPE, SLICING_TYPE, SAG_MILLING_TYPE),
            Component.translatable("gui.neoecoae_compat.workstation.module.enderio"),
            Component.translatable("gui.neoecoae_compat.workstation.module_short.enderio"),
            0x3BB273,
            NeoEcoCompat.id("textures/gui/module_enderio_icon.png"),
            NeoEcoCompat.id("textures/gui/module_enderio_circuit.png"),
            NeoEcoCompat.id("block/large_integrated_working_station_enderio_off"),
            NeoEcoCompat.id("block/large_integrated_working_station_enderio_on")
        ));

        ECOWorkstationRecipeAdapters.register(
            NeoEcoCompat.id("enderio_alloy_smelting"),
            DEFAULT_PRIORITY,
            ALLOY_SMELTING_TYPE,
            EnderIOWorkstationCompat::adaptAlloySmelting
        );
        ECOWorkstationRecipeAdapters.register(
            NeoEcoCompat.id("enderio_slicing"),
            DEFAULT_PRIORITY,
            SLICING_TYPE,
            EnderIOWorkstationCompat::adaptSlicing
        );
        ECOWorkstationRecipeAdapters.register(
            NeoEcoCompat.id("enderio_sag_milling"),
            DEFAULT_PRIORITY,
            SAG_MILLING_TYPE,
            EnderIOWorkstationCompat::adaptSagMilling
        );
    }

    // ---- Alloy Smelter ----

    static LargeWorkstationRecipe adaptAlloySmelting(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        if (!CompatConfig.enderioIncludeAlloySmelting()) {
            throw new IllegalArgumentException("Ender IO alloy smelting disabled by config: " + holder.id());
        }
        if (!(holder.value() instanceof AlloySmeltingRecipe recipe)) {
            throw new IllegalArgumentException("Expected AlloySmeltingRecipe for " + holder.id());
        }
        return adaptAlloySmeltingRecipe(holder.id(), recipe, CompatConfig.enderioIncludeSmelting());
    }

    public static LargeWorkstationRecipe adaptAlloySmeltingRecipe(
        ResourceLocation id,
        AlloySmeltingRecipe recipe,
        boolean includeSmelting
    ) {
        if (recipe.isSmelting() && !includeSmelting) {
            throw new IllegalArgumentException("Alloy smelter smelting recipe disabled by config: " + id);
        }

        List<SizedIngredient> rawInputs = recipe.inputs();
        if (rawInputs == null || rawInputs.isEmpty()) {
            throw new IllegalArgumentException("Empty alloy smelting inputs: " + id);
        }

        List<SizedIngredient> inputs = new ArrayList<>(rawInputs.size());
        for (SizedIngredient input : rawInputs) {
            if (input == null || input.ingredient().isEmpty() || input.count() <= 0) {
                throw new IllegalArgumentException("Invalid alloy smelting input: " + id);
            }
            inputs.add(input);
        }
        if (inputs.size() > LargeIntegratedWorkingStationRecipe.MAX_ITEM_INPUTS) {
            throw new IllegalArgumentException("Too many alloy smelting inputs: " + id);
        }

        ItemStack output = recipe.output().copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty alloy smelting output: " + id);
        }

        long feEnergy = recipe.energy();
        if (feEnergy < 0L) {
            throw new IllegalArgumentException("Negative alloy smelting energy: " + id);
        }

        int referenceTicks = estimateTicks(feEnergy);
        IntegratedWorkingStationRecipe display = new IntegratedWorkingStationRecipe(
            List.copyOf(inputs),
            EMPTY_FLUID,
            output,
            FluidStack.EMPTY,
            0,
            referenceTicks
        );

        return new LargeWorkstationRecipe(
            id,
            display,
            0L,
            List.of(),
            ALLOY_SMELTING_TYPE
        ).processing(referenceTicks, feEnergy, false);
    }

    // ---- Slice'N'Splice ----

    static LargeWorkstationRecipe adaptSlicing(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        if (!CompatConfig.enderioIncludeSlicing()) {
            throw new IllegalArgumentException("Ender IO slicing disabled by config: " + holder.id());
        }
        if (!(holder.value() instanceof SlicingRecipe recipe)) {
            throw new IllegalArgumentException("Expected SlicingRecipe for " + holder.id());
        }
        return adaptSlicingRecipe(holder.id(), recipe);
    }

    public static LargeWorkstationRecipe adaptSlicingRecipe(ResourceLocation id, SlicingRecipe recipe) {
        List<Ingredient> rawInputs = recipe.inputs();
        if (rawInputs == null || rawInputs.isEmpty()) {
            throw new IllegalArgumentException("Empty slicing inputs: " + id);
        }
        List<SizedIngredient> inputs = new ArrayList<>(rawInputs.size());
        for (Ingredient ing : rawInputs) {
            if (ing == null || ing.isEmpty()) continue;
            inputs.add(new SizedIngredient(ing, 1));
        }
        if (inputs.isEmpty() || inputs.size() > LargeIntegratedWorkingStationRecipe.MAX_ITEM_INPUTS) {
            throw new IllegalArgumentException("Invalid slicing input count (" + inputs.size() + "): " + id);
        }

        ItemStack output = recipe.output().copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty slicing output: " + id);
        }

        long feEnergy = recipe.energy();
        if (feEnergy < 0L) {
            throw new IllegalArgumentException("Negative slicing energy: " + id);
        }

        int referenceTicks = estimateTicks(feEnergy);
        IntegratedWorkingStationRecipe display = new IntegratedWorkingStationRecipe(
            List.copyOf(inputs),
            EMPTY_FLUID,
            output,
            FluidStack.EMPTY,
            0,
            referenceTicks
        );

        return new LargeWorkstationRecipe(
            id,
            display,
            0L,
            List.of(),
            SLICING_TYPE
        ).processing(referenceTicks, feEnergy, false);
    }

    // ---- SAG Mill (Deterministic Proportional Scaling) ----

    static LargeWorkstationRecipe adaptSagMilling(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        if (!CompatConfig.enderioIncludeSagMilling()) {
            throw new IllegalArgumentException("Ender IO SAG milling disabled by config: " + holder.id());
        }
        if (!(holder.value() instanceof SagMillingRecipe recipe)) {
            throw new IllegalArgumentException("Expected SagMillingRecipe for " + holder.id());
        }
        return adaptSagMillingRecipe(
            holder.id(),
            recipe,
            CompatConfig.enderioSagMillBonusMode(),
            CompatConfig.enderioSagMillMaxScale()
        );
    }

    /**
     * Converts a probabilistic Ender IO SAG Mill recipe into a deterministic proportional workstation
     * recipe according to the configured grinding-ball bonus mode (NONE / BALANCED / HIGHEST) and
     * maximum scaling multiplier cap.
     *
     * Respects Ender IO's {@link SagMillingRecipe.BonusType} so recipes with BonusType.NONE
     * (e.g. ingot -> dust) never receive grinding-ball output multiplication.
     */
    public static LargeWorkstationRecipe adaptSagMillingRecipe(
        ResourceLocation id,
        SagMillingRecipe recipe,
        SagMillBonusMode mode,
        int maxScale
    ) {
        Ingredient input = recipe.input();
        if (input == null || input.isEmpty()) {
            throw new IllegalArgumentException("Empty SAG mill input: " + id);
        }
        long baseFe = recipe.energy();
        if (baseFe < 0L) {
            throw new IllegalArgumentException("Negative SAG mill energy: " + id);
        }

        SagMillingRecipe.BonusType bonusType = recipe.bonusType();
        Fraction outputMult = Fraction.ONE;
        Fraction bonusMult = Fraction.ONE;
        if (mode == SagMillBonusMode.BALANCED) {
            if (bonusType.canMultiply()) outputMult = BALANCED_OUTPUT_MULT;
            if (bonusType.doChance()) bonusMult = BALANCED_BONUS_MULT;
        } else if (mode == SagMillBonusMode.HIGHEST) {
            if (bonusType.canMultiply()) outputMult = HIGHEST_OUTPUT_MULT;
            if (bonusType.doChance()) bonusMult = HIGHEST_BONUS_MULT;
        }

        // Accumulate exact expected output per item key (merging duplicate entries like gravel 70% + gravel 30%)
        Map<AEItemKey, Fraction> merged = new LinkedHashMap<>();
        Map<AEItemKey, Fraction> guaranteedOnly = new LinkedHashMap<>();
        for (SagMillingRecipe.OutputItem out : recipe.outputs()) {
            if (out == null || !out.isPresent()) continue;
            ItemStack stack = out.getItemStack();
            if (stack == null || stack.isEmpty()) continue;
            AEItemKey key = AEItemKey.of(stack);
            if (key == null) continue;
            float rawChance = out.chance();
            if (rawChance <= 0.0f) continue;

            Fraction baseChance = Fraction.fromChance(rawChance);
            if (mode == SagMillBonusMode.NONE) {
                Fraction baseExpected = baseChance.multiply(stack.getCount());
                merged.merge(key, baseExpected, Fraction::add);
                if (rawChance >= 1.0f - 1e-6f) {
                    guaranteedOnly.merge(key, Fraction.of(stack.getCount(), 1), Fraction::add);
                }
            } else {
                // Match SagMillingRecipe.craft: expected = count * min(1, chance * bonusMult) * outputMult
                Fraction effectiveChance = baseChance.multiply(bonusMult).clampMaxOne();
                Fraction expected = effectiveChance.multiply(stack.getCount()).multiply(outputMult);
                if (expected.num > 0L) {
                    merged.merge(key, expected, Fraction::add);
                }
            }
        }

        if (mode == SagMillBonusMode.NONE) {
            // In NONE mode, emit guaranteed (100%) outputs; for recipes whose outputs are split into
            // sub-100% rows summing to >= 1.0 (e.g. cobblestone -> 70% + 30% gravel), keep floored whole counts.
            Map<AEItemKey, Long> deterministic = new LinkedHashMap<>();
            if (!guaranteedOnly.isEmpty()) {
                for (var e : guaranteedOnly.entrySet()) {
                    long whole = e.getValue().num / e.getValue().den;
                    if (whole > 0L) deterministic.put(e.getKey(), whole);
                }
            } else {
                for (var e : merged.entrySet()) {
                    long whole = e.getValue().num / e.getValue().den;
                    if (whole > 0L) deterministic.put(e.getKey(), whole);
                }
            }
            if (deterministic.isEmpty()) {
                throw new IllegalArgumentException("SAG mill recipe has no guaranteed outputs in NONE mode: " + id);
            }
            return buildSagRecipe(id, input, 1, deterministic, baseFe);
        }

        if (merged.isEmpty()) {
            throw new IllegalArgumentException("SAG mill recipe has no valid outputs: " + id);
        }

        // Compute exact LCM of all output denominators
        long exactLcm = 1L;
        boolean lcmExceededCap = false;
        long effectiveCap = maxScale <= 0 ? Long.MAX_VALUE : maxScale;
        for (Fraction f : merged.values()) {
            long next = safeLcm(exactLcm, f.den);
            if (next <= 0L || next > effectiveCap) {
                lcmExceededCap = true;
                break;
            }
            exactLcm = next;
        }

        long scale;
        Map<AEItemKey, Long> scaledOutputs = new LinkedHashMap<>();
        if (!lcmExceededCap) {
            scale = exactLcm;
            for (var e : merged.entrySet()) {
                long qty = Math.multiplyExact(e.getValue().num, scale / e.getValue().den);
                if (qty > 0L) {
                    scaledOutputs.put(e.getKey(), qty);
                }
            }
        } else {
            // Exact LCM exceeds maxScale (e.g. coal_ore with 0.5% diamond): round proportionally at maxScale
            // so batch sizes stay practical while preserving accurate expected ratios.
            scale = Math.max(1L, maxScale);
            for (var e : merged.entrySet()) {
                double expectedScaled = e.getValue().toDouble() * scale;
                long qty = Math.round(expectedScaled);
                if (qty > 0L) {
                    scaledOutputs.put(e.getKey(), qty);
                }
            }
            // Guarantee at least the primary output survives even for ultra-small maxScale
            if (scaledOutputs.isEmpty()) {
                var first = merged.entrySet().iterator().next();
                scaledOutputs.put(first.getKey(), 1L);
            }
        }

        // Reduce (scale, outputs...) by their overall GCD to obtain the smallest equivalent integer ratio
        long g = scale;
        for (long qty : scaledOutputs.values()) {
            g = gcd(g, qty);
        }
        if (g > 1L) {
            scale /= g;
            for (var entry : scaledOutputs.entrySet()) {
                entry.setValue(entry.getValue() / g);
            }
        }

        if (scale <= 0L || scale > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("SAG mill scale overflow (" + scale + "): " + id);
        }

        long scaledFe;
        try {
            scaledFe = Math.multiplyExact(baseFe, scale);
        } catch (ArithmeticException overflow) {
            scaledFe = Long.MAX_VALUE;
        }
        return buildSagRecipe(id, input, (int) scale, scaledOutputs, scaledFe);
    }

    private static LargeWorkstationRecipe buildSagRecipe(
        ResourceLocation id,
        Ingredient input,
        int inputCount,
        Map<AEItemKey, Long> outputs,
        long feEnergy
    ) {
        ItemStack mainOutput = ItemStack.EMPTY;
        List<GenericStack> additionalOutputs = new ArrayList<>(Math.max(0, outputs.size() - 1));
        boolean first = true;
        for (var entry : outputs.entrySet()) {
            long count = entry.getValue();
            if (first && count <= Integer.MAX_VALUE) {
                mainOutput = entry.getKey().toStack((int) count);
                first = false;
            } else {
                additionalOutputs.add(new GenericStack(entry.getKey(), count));
                first = false;
            }
        }

        int referenceTicks = estimateTicks(Math.max(1L, feEnergy / Math.max(1, inputCount)));
        IntegratedWorkingStationRecipe display = new IntegratedWorkingStationRecipe(
            List.of(new SizedIngredient(input, inputCount)),
            EMPTY_FLUID,
            mainOutput,
            FluidStack.EMPTY,
            0,
            referenceTicks
        );

        return new LargeWorkstationRecipe(
            id,
            display,
            0L,
            List.of(),
            SAG_MILLING_TYPE,
            List.of(),
            List.copyOf(additionalOutputs)
        ).processing(referenceTicks, feEnergy, false);
    }

    static int estimateTicks(long feEnergy) {
        if (feEnergy <= 0L) {
            return 1;
        }
        long ticks = (feEnergy + BASE_FE_PER_TICK - 1L) / BASE_FE_PER_TICK;
        return (int) Math.clamp(ticks, 1L, LargeWorkstationRecipe.MAX_PROCESSING_TICKS);
    }

    private static long gcd(long a, long b) {
        a = Math.abs(a);
        b = Math.abs(b);
        while (b != 0L) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a == 0L ? 1L : a;
    }

    private static long safeLcm(long a, long b) {
        if (a <= 0L || b <= 0L) return -1L;
        long g = gcd(a, b);
        long div = a / g;
        if (div > Long.MAX_VALUE / b) return -1L;
        return div * b;
    }

    /** Exact reduced non-negative rational number for drift-free proportional recipe scaling. */
    private record Fraction(long num, long den) {
        static final Fraction ONE = new Fraction(1L, 1L);

        static Fraction of(long num, long den) {
            if (num <= 0L) return new Fraction(0L, 1L);
            long g = gcd(num, den);
            return new Fraction(num / g, den / g);
        }

        static Fraction fromChance(float chance) {
            if (chance <= 0.0f) return new Fraction(0L, 1L);
            if (chance >= 1.0f) return ONE;
            long scaled = Math.round(chance * 10_000.0D);
            return of(scaled, 10_000L);
        }

        Fraction multiply(long k) {
            return of(Math.multiplyExact(num, k), den);
        }

        Fraction multiply(Fraction other) {
            long g1 = gcd(num, other.den);
            long g2 = gcd(other.num, den);
            return of(
                Math.multiplyExact(num / g1, other.num / g2),
                Math.multiplyExact(den / g2, other.den / g1)
            );
        }

        Fraction add(Fraction other) {
            long g = gcd(den, other.den);
            long newNum = Math.addExact(
                Math.multiplyExact(num, other.den / g),
                Math.multiplyExact(other.num, den / g)
            );
            long newDen = Math.multiplyExact(den / g, other.den);
            return of(newNum, newDen);
        }

        Fraction clampMaxOne() {
            return num >= den ? ONE : this;
        }

        double toDouble() {
            return (double) num / (double) den;
        }
    }
}
