package cn.lsnh.neoecocompat.compat.powah;

import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationRecipeAdapters;
import cn.dancingsnow.neoecoae.recipe.IntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeIntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.CompatConfig;
import cn.lsnh.neoecocompat.ModItems;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Optional zero-dependency compatibility for Powah! (Rearchitected) Energizing Orb (`powah:energizing`).
 * Uses vanilla Recipe methods + reflection for energy extraction so Powah is never required at compile or runtime.
 */
public final class PowahWorkstationCompat {
    public static final ResourceLocation MODULE_ID = NeoEcoCompat.id("powah");
    public static final ResourceLocation ENERGIZING_TYPE = ResourceLocation.fromNamespaceAndPath("powah", "energizing");

    private static final int DEFAULT_PRIORITY = 100;
    private static final SizedFluidIngredient EMPTY_FLUID = new SizedFluidIngredient(FluidIngredient.empty(), 1);

    private PowahWorkstationCompat() {}

    public static void register() {
        ECOWorkstationModules.register(DEFAULT_PRIORITY, new ECOWorkstationModules.Module(
            MODULE_ID,
            ModItems.POWAH_CARD_ID,
            Set.of(ENERGIZING_TYPE),
            Component.translatable("gui.neoecoae_compat.workstation.module.powah"),
            Component.translatable("gui.neoecoae_compat.workstation.module_short.powah"),
            0xF2444E,
            NeoEcoCompat.id("textures/gui/module_powah_icon.png"),
            NeoEcoCompat.id("textures/gui/module_powah_circuit.png"),
            NeoEcoCompat.id("block/large_integrated_working_station_powah_off"),
            NeoEcoCompat.id("block/large_integrated_working_station_powah_on")
        ));

        ECOWorkstationRecipeAdapters.register(
            NeoEcoCompat.id("powah_energizing"),
            DEFAULT_PRIORITY,
            ENERGIZING_TYPE,
            PowahWorkstationCompat::adaptEnergizing
        );
    }

    static LargeWorkstationRecipe adaptEnergizing(RecipeHolder<?> holder, HolderLookup.Provider registries) {
        if (!CompatConfig.powahIncludeEnergizing()) {
            throw new IllegalArgumentException("Powah energizing disabled by config: " + holder.id());
        }
        Recipe<?> recipe = holder.value();
        List<Ingredient> rawInputs = recipe.getIngredients();
        ItemStack output = recipe.getResultItem(registries).copy();
        long feEnergy = extractEnergizingFe(recipe, holder.id());
        return buildEnergizingRecipe(holder.id(), rawInputs, output, feEnergy);
    }

    public static LargeWorkstationRecipe buildEnergizingRecipe(
        ResourceLocation id,
        List<Ingredient> rawInputs,
        ItemStack output,
        long feEnergy
    ) {
        if (rawInputs == null || rawInputs.isEmpty()) {
            throw new IllegalArgumentException("Empty Powah energizing inputs: " + id);
        }
        List<SizedIngredient> inputs = new ArrayList<>(rawInputs.size());
        for (Ingredient ing : rawInputs) {
            if (ing == null || ing.isEmpty()) continue;
            inputs.add(new SizedIngredient(ing, 1));
        }
        if (inputs.isEmpty() || inputs.size() > LargeIntegratedWorkingStationRecipe.MAX_ITEM_INPUTS) {
            throw new IllegalArgumentException("Invalid Powah energizing input count (" + inputs.size() + "): " + id);
        }
        if (output == null || output.isEmpty()) {
            throw new IllegalArgumentException("Empty Powah energizing output: " + id);
        }
        if (feEnergy < 0L) {
            throw new IllegalArgumentException("Negative Powah energizing energy: " + id);
        }

        int referenceTicks = estimateTicks(feEnergy);
        IntegratedWorkingStationRecipe display = new IntegratedWorkingStationRecipe(
            List.copyOf(inputs),
            EMPTY_FLUID,
            output.copy(),
            FluidStack.EMPTY,
            0,
            referenceTicks
        );
        return new LargeWorkstationRecipe(
            id,
            display,
            0L,
            List.of(),
            ENERGIZING_TYPE
        ).processing(referenceTicks, feEnergy, false);
    }

    private static long extractEnergizingFe(Recipe<?> recipe, ResourceLocation id) {
        Class<?> cls = recipe.getClass();
        for (String methodName : List.of("getEnergy", "energy")) {
            try {
                Method m = cls.getMethod(methodName);
                Object val = m.invoke(recipe);
                if (val instanceof Number n) {
                    return n.longValue();
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        throw new IllegalArgumentException("Unable to read FE energy from Powah energizing recipe " + id + " (" + cls.getName() + ")");
    }

    private static int estimateTicks(long feEnergy) {
        if (feEnergy <= 0L) return 20;
        long ticks = Math.max(10L, (feEnergy + 999L) / 1000L);
        return (int) Math.min(200L, ticks);
    }
}
