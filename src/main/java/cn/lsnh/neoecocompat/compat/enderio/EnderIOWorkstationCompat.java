package cn.lsnh.neoecocompat.compat.enderio;

import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationRecipeAdapters;
import cn.dancingsnow.neoecoae.recipe.IntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeIntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.CompatConfig;
import cn.lsnh.neoecocompat.ModItems;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Ender IO Alloy Smelter compatibility for NeoECOAE Large Integrated Working Station.
 * Loaded only when the "enderio" mod is present.
 */
public final class EnderIOWorkstationCompat {
    public static final ResourceLocation MODULE_ID = NeoEcoCompat.id("enderio");
    public static final ResourceLocation ALLOY_SMELTING_TYPE = ResourceLocation.fromNamespaceAndPath("enderio", "alloy_smelting");

    private static final int DEFAULT_PRIORITY = 100;
    private static final long BASE_FE_PER_TICK = 60L;
    private static final SizedFluidIngredient EMPTY_FLUID = new SizedFluidIngredient(FluidIngredient.empty(), 1);

    private EnderIOWorkstationCompat() {}

    public static void register() {
        ECOWorkstationModules.register(DEFAULT_PRIORITY, new ECOWorkstationModules.Module(
            MODULE_ID,
            ModItems.ENDERIO_CARD_ID,
            Set.of(ALLOY_SMELTING_TYPE),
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
    }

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

    static int estimateTicks(long feEnergy) {
        if (feEnergy <= 0L) {
            return 1;
        }
        long ticks = (feEnergy + BASE_FE_PER_TICK - 1L) / BASE_FE_PER_TICK;
        return (int) Math.clamp(ticks, 1L, LargeWorkstationRecipe.MAX_PROCESSING_TICKS);
    }
}
