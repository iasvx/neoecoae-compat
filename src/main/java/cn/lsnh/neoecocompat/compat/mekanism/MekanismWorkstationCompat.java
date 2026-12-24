package cn.lsnh.neoecocompat.compat.mekanism;

import appeng.api.stacks.GenericStack;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationRecipeAdapters;
import cn.dancingsnow.neoecoae.integration.ae2.keyreuse.ECOKeyFactory;
import cn.dancingsnow.neoecoae.recipe.IntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipeGroup;
import cn.lsnh.neoecocompat.CompatConfig;
import org.jetbrains.annotations.Nullable;
import cn.lsnh.neoecocompat.ModItems;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ChemicalChemicalToChemicalRecipe;
import mekanism.api.recipes.ChemicalCrystallizerRecipe;
import mekanism.api.recipes.ChemicalDissolutionRecipe;
import mekanism.api.recipes.ChemicalToChemicalRecipe;
import mekanism.api.recipes.CombinerRecipe;
import mekanism.api.recipes.ElectrolysisRecipe;
import mekanism.api.recipes.FluidChemicalToChemicalRecipe;
import mekanism.api.recipes.FluidToFluidRecipe;
import mekanism.api.recipes.ItemStackChemicalToItemStackRecipe;
import mekanism.api.recipes.ItemStackToChemicalRecipe;
import mekanism.api.recipes.ItemStackToItemStackRecipe;
import mekanism.api.recipes.MekanismRecipe;
import mekanism.api.recipes.MekanismRecipeTypes;
import mekanism.api.recipes.NucleosynthesizingRecipe;
import mekanism.api.recipes.PressurizedReactionRecipe;
import mekanism.api.recipes.RotaryRecipe;
import mekanism.api.recipes.SawmillRecipe;
import mekanism.api.recipes.ingredients.FluidStackIngredient;
import mekanism.api.recipes.ingredients.ItemStackIngredient;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.crafting.FluidIngredient;
import net.neoforged.neoforge.fluids.crafting.SizedFluidIngredient;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;

/**
 * Mekanism machine recipe compatibility for NeoECOAE Large Integrated Working Station.
 * Pure item/fluid machines work with Mekanism alone; chemical machines activate automatically
 * when Applied Mekanistics ("appmek") is also installed.
 */
public final class MekanismWorkstationCompat {
    public static final ResourceLocation MODULE_ID = NeoEcoCompat.id("mekanism");
    public static final ResourceLocation MINECRAFT_SMELTING_TYPE = ResourceLocation.withDefaultNamespace("smelting");

    private static final int DEFAULT_PRIORITY = 100;
    private static final SizedFluidIngredient EMPTY_FLUID = new SizedFluidIngredient(FluidIngredient.empty(), 1);
    private static final BigInteger TWO = BigInteger.valueOf(2L);
    private static final BigInteger FOUR = BigInteger.valueOf(4L);
    private static final BigInteger FIVE = BigInteger.valueOf(5L);

    private MekanismWorkstationCompat() {}

    public static void register(boolean appMekLoaded) {
        Set<ResourceLocation> supportedTypes = new LinkedHashSet<>();

        // Always-available item/fluid Mekanism machines (all individually toggleable in CompatConfig)
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_CRUSHING, CompatConfig::mekanismIncludeCrushing,
            (h, r) -> adaptItemToItem(h, MekanismRecipeTypes.NAME_CRUSHING, 200, 50L));
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_ENRICHING, CompatConfig::mekanismIncludeEnriching,
            (h, r) -> adaptItemToItem(h, MekanismRecipeTypes.NAME_ENRICHING, 200, 50L));
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_SMELTING, CompatConfig::mekanismIncludeSmelting,
            (h, r) -> adaptItemToItem(h, MekanismRecipeTypes.NAME_SMELTING, 200, 50L));
        // Mekanism's Energized Smelter dynamically runs all vanilla minecraft:smelting recipes
        // (Mekanism ships 0 native mekanism:smelting JSONs; all dust->ingot & furnace recipes use minecraft:smelting).
        registerAdapter(supportedTypes, MINECRAFT_SMELTING_TYPE, CompatConfig::mekanismIncludeSmelting,
            MekanismWorkstationCompat::adaptVanillaSmelting);
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_COMBINING, CompatConfig::mekanismIncludeCombining,
            (h, r) -> adaptCombiner(h));
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_SAWING, CompatConfig::mekanismIncludeSawing,
            (h, r) -> adaptSawmill(h));
        registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_EVAPORATING, CompatConfig::mekanismIncludeEvaporating,
            (h, r) -> adaptFluidToFluid(h, MekanismRecipeTypes.NAME_EVAPORATING, 1, 200L));

        // Chemical Mekanism machines (requires Applied Mekanistics for MekanismKey support)
        if (appMekLoaded) {
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_METALLURGIC_INFUSING, CompatConfig::mekanismIncludeMetallurgicInfusing,
                (h, r) -> adaptItemChemicalToItem(h, MekanismRecipeTypes.NAME_METALLURGIC_INFUSING, 200, 50L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_COMPRESSING, CompatConfig::mekanismIncludeCompressing,
                (h, r) -> adaptItemChemicalToItem(h, MekanismRecipeTypes.NAME_COMPRESSING, 200, 100L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_PURIFYING, CompatConfig::mekanismIncludePurifying,
                (h, r) -> adaptItemChemicalToItem(h, MekanismRecipeTypes.NAME_PURIFYING, 200, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_INJECTING, CompatConfig::mekanismIncludeInjecting,
                (h, r) -> adaptItemChemicalToItem(h, MekanismRecipeTypes.NAME_INJECTING, 200, 400L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_NUCLEOSYNTHESIZING, CompatConfig::mekanismIncludeNucleosynthesizing,
                (h, r) -> adaptNucleosynthesizing(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_REACTION, CompatConfig::mekanismIncludeReaction,
                (h, r) -> adaptPressurizedReaction(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_OXIDIZING, CompatConfig::mekanismIncludeOxidizing,
                (h, r) -> adaptItemToChemical(h, MekanismRecipeTypes.NAME_OXIDIZING, 100, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_CHEMICAL_CONVERSION, CompatConfig::mekanismIncludeChemicalConversion,
                (h, r) -> adaptItemToChemical(h, MekanismRecipeTypes.NAME_CHEMICAL_CONVERSION, 20, 50L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_CRYSTALLIZING, CompatConfig::mekanismIncludeCrystallizing,
                (h, r) -> adaptCrystallizing(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_DISSOLUTION, CompatConfig::mekanismIncludeDissolution,
                (h, r) -> adaptDissolution(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_WASHING, CompatConfig::mekanismIncludeWashing,
                (h, r) -> adaptWashing(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_CHEMICAL_INFUSING, CompatConfig::mekanismIncludeChemicalInfusing,
                (h, r) -> adaptBiChemicalToChemical(h, MekanismRecipeTypes.NAME_CHEMICAL_INFUSING, 1, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_ACTIVATING, CompatConfig::mekanismIncludeActivating,
                (h, r) -> adaptChemicalToChemical(h, MekanismRecipeTypes.NAME_ACTIVATING, 1, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_CENTRIFUGING, CompatConfig::mekanismIncludeCentrifuging,
                (h, r) -> adaptChemicalToChemical(h, MekanismRecipeTypes.NAME_CENTRIFUGING, 1, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_SEPARATING, CompatConfig::mekanismIncludeSeparating,
                (h, r) -> adaptSeparating(h));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_ROTARY, CompatConfig::mekanismIncludeRotary,
                (h, r) -> adaptRotary(h));
            // Pigment machines (disabled by default in CompatConfig, toggleable by players)
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_PIGMENT_EXTRACTING, CompatConfig::mekanismIncludePigmentExtracting,
                (h, r) -> adaptItemToChemical(h, MekanismRecipeTypes.NAME_PIGMENT_EXTRACTING, 100, 100L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_PIGMENT_MIXING, CompatConfig::mekanismIncludePigmentMixing,
                (h, r) -> adaptBiChemicalToChemical(h, MekanismRecipeTypes.NAME_PIGMENT_MIXING, 1, 200L));
            registerAdapter(supportedTypes, MekanismRecipeTypes.NAME_PAINTING, CompatConfig::mekanismIncludePainting,
                (h, r) -> adaptItemChemicalToItem(h, MekanismRecipeTypes.NAME_PAINTING, 100, 100L));
        }

        ECOWorkstationModules.register(DEFAULT_PRIORITY, new ECOWorkstationModules.Module(
            MODULE_ID,
            ModItems.MEKANISM_CARD_ID,
            Set.copyOf(supportedTypes),
            Component.translatable("gui.neoecoae_compat.workstation.module.mekanism"),
            Component.translatable("gui.neoecoae_compat.workstation.module_short.mekanism"),
            0x2BA3B5,
            NeoEcoCompat.id("textures/gui/module_mekanism_icon.png"),
            NeoEcoCompat.id("textures/gui/module_mekanism_circuit.png"),
            NeoEcoCompat.id("block/large_integrated_working_station_mekanism_off"),
            NeoEcoCompat.id("block/large_integrated_working_station_mekanism_on")
        ));
    }

    private static void registerAdapter(
        Set<ResourceLocation> supportedTypes,
        ResourceLocation sourceType,
        BooleanSupplier enabledCheck,
        ECOWorkstationRecipeAdapters.Adapter adapter
    ) {
        supportedTypes.add(sourceType);
        String adapterKey = sourceType.getNamespace().equals("mekanism")
            ? "mekanism_" + sourceType.getPath()
            : "mekanism_" + sourceType.getNamespace() + "_" + sourceType.getPath();
        ECOWorkstationRecipeAdapters.register(
            NeoEcoCompat.id(adapterKey),
            DEFAULT_PRIORITY,
            sourceType,
            (holder, registries) -> {
                if (!enabledCheck.getAsBoolean()) {
                    throw new IllegalArgumentException("Mekanism recipe type disabled by config: " + sourceType);
                }
                return adapter.adapt(holder, registries);
            }
        );
    }

    // ---- Pure item / fluid adapters ----

    private static LargeWorkstationRecipe adaptVanillaSmelting(
        RecipeHolder<?> holder,
        HolderLookup.Provider registries
    ) {
        if (!(holder.value() instanceof SmeltingRecipe smelting) || smelting.isSpecial()) {
            throw new IllegalArgumentException("Expected non-special SmeltingRecipe: " + holder.id());
        }
        var ingredients = smelting.getIngredients();
        if (ingredients.size() != 1) {
            throw new IllegalArgumentException("Unexpected smelting ingredient count (" + ingredients.size() + "): " + holder.id());
        }
        Ingredient ingredient = ingredients.getFirst();
        if (ingredient == null || ingredient.isEmpty() || ingredient.getItems().length == 0) {
            throw new IllegalArgumentException("Empty smelting ingredient: " + holder.id());
        }
        ItemStack output = smelting.getResultItem(registries).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty smelting output: " + holder.id());
        }
        int baseTicks = Math.max(1, smelting.getCookingTime());
        long fe = joulesToFe(Math.multiplyExact(50L, baseTicks));
        return buildRecipe(holder.id(), MINECRAFT_SMELTING_TYPE, List.of(new SizedIngredient(ingredient, 1)),
            EMPTY_FLUID, output, FluidStack.EMPTY, List.of(), List.of(), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptItemToItem(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        ItemStackToItemStackRecipe recipe = requireRecipe(holder, ItemStackToItemStackRecipe.class);
        SizedIngredient input = extractItemInput(recipe.getInput());
        ItemStack output = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty item output: " + holder.id());
        }
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(input), EMPTY_FLUID, output, FluidStack.EMPTY,
            List.of(), List.of(), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptCombiner(RecipeHolder<?> holder) {
        CombinerRecipe recipe = requireRecipe(holder, CombinerRecipe.class);
        SizedIngredient mainInput = extractItemInput(recipe.getMainInput());
        SizedIngredient extraInput = extractItemInput(recipe.getExtraInput());
        ItemStack output = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty combiner output: " + holder.id());
        }
        long fe = joulesToFe(50L * 200L);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_COMBINING, List.of(mainInput, extraInput),
            EMPTY_FLUID, output, FluidStack.EMPTY, List.of(), List.of(), 200, fe);
    }

    private static LargeWorkstationRecipe adaptSawmill(RecipeHolder<?> holder) {
        SawmillRecipe recipe = requireRecipe(holder, SawmillRecipe.class);
        SizedIngredient input = extractItemInput(recipe.getInput());

        List<ItemStack> mainDefs = recipe.getMainOutputDefinition();
        List<ItemStack> secondaryDefs = recipe.getSecondaryOutputDefinition();
        double secondaryChance = recipe.getSecondaryChance();

        ItemStack mainOutput = mainDefs.isEmpty() ? ItemStack.EMPTY : singleOutput(mainDefs, holder.id()).copy();
        ItemStack secondaryOutput = ItemStack.EMPTY;
        if (secondaryChance > 0.0D && !secondaryDefs.isEmpty()) {
            if (secondaryChance >= 1.0D) {
                secondaryOutput = singleOutput(secondaryDefs, holder.id()).copy();
            } else if (!CompatConfig.mekanismAllowProbabilisticSawmill() || mainOutput.isEmpty()) {
                throw new IllegalArgumentException("Skipping probabilistic sawmill recipe: " + holder.id());
            }
        }

        if (mainOutput.isEmpty() && secondaryOutput.isEmpty()) {
            throw new IllegalArgumentException("Empty sawmill output: " + holder.id());
        }

        List<GenericStack> additionalOutputs = List.of();
        if (mainOutput.isEmpty()) {
            mainOutput = secondaryOutput;
        } else if (!secondaryOutput.isEmpty()) {
            if (ItemStack.isSameItemSameComponents(mainOutput, secondaryOutput)) {
                mainOutput.setCount(Math.addExact(mainOutput.getCount(), secondaryOutput.getCount()));
            } else {
                additionalOutputs = List.of(ECOKeyFactory.fromItemStack(secondaryOutput));
            }
        }

        long fe = joulesToFe(50L * 200L);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_SAWING, List.of(input),
            EMPTY_FLUID, mainOutput, FluidStack.EMPTY, List.of(), additionalOutputs, 200, fe);
    }

    private static LargeWorkstationRecipe adaptFluidToFluid(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        FluidToFluidRecipe recipe = requireRecipe(holder, FluidToFluidRecipe.class);
        SizedFluidIngredient inputFluid = extractFluidInput(recipe.getInput());
        FluidStack outputFluid = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (outputFluid.isEmpty()) {
            throw new IllegalArgumentException("Empty fluid output: " + holder.id());
        }
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(), inputFluid, ItemStack.EMPTY, outputFluid,
            List.of(), List.of(), baseTicks, fe);
    }

    // ---- Chemical adapters (invoked only when appmek is loaded) ----

    private static LargeWorkstationRecipe adaptItemChemicalToItem(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        ItemStackChemicalToItemStackRecipe recipe = requireRecipe(holder, ItemStackChemicalToItemStackRecipe.class);
        SizedIngredient itemInput = extractItemInput(recipe.getItemInput());
        long chemicalAmount = recipe.perTickUsage()
            ? Math.multiplyExact(recipe.getChemicalInput().amount(), baseTicks)
            : recipe.getChemicalInput().amount();
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(recipe.getChemicalInput(), chemicalAmount);
        ItemStack output = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty item+chemical output: " + holder.id());
        }
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(itemInput), EMPTY_FLUID, output, FluidStack.EMPTY,
            List.of(chemicalInput), List.of(), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptNucleosynthesizing(RecipeHolder<?> holder) {
        NucleosynthesizingRecipe recipe = requireRecipe(holder, NucleosynthesizingRecipe.class);
        int duration = Math.max(1, recipe.getDuration());
        SizedIngredient itemInput = extractItemInput(recipe.getItemInput());
        long chemicalAmount = recipe.perTickUsage()
            ? Math.multiplyExact(recipe.getChemicalInput().amount(), duration)
            : recipe.getChemicalInput().amount();
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(recipe.getChemicalInput(), chemicalAmount);
        ItemStack output = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty nucleosynthesizing output: " + holder.id());
        }
        // Mekanism Antiprotonic Nucleosynthesizer uses 100,000 J/t by default.
        long fe = joulesToFe(BigInteger.valueOf(100_000L).multiply(BigInteger.valueOf(duration)));
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_NUCLEOSYNTHESIZING, List.of(itemInput),
            EMPTY_FLUID, output, FluidStack.EMPTY, List.of(chemicalInput), List.of(), duration, fe);
    }

    private static LargeWorkstationRecipe adaptPressurizedReaction(RecipeHolder<?> holder) {
        PressurizedReactionRecipe recipe = requireRecipe(holder, PressurizedReactionRecipe.class);
        int duration = Math.max(1, recipe.getDuration());
        SizedIngredient itemInput = extractItemInput(recipe.getInputSolid());
        SizedFluidIngredient fluidInput = extractFluidInput(recipe.getInputFluid());
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(
            recipe.getInputChemical(), recipe.getInputChemical().amount());

        var output = singleOutput(recipe.getOutputDefinition(), holder.id());
        ItemStack itemOutput = output.item().copy();
        List<GenericStack> additionalOutputs = new ArrayList<>(1);
        if (!output.chemical().isEmpty()) {
            additionalOutputs.add(MekanismChemicalBridge.fromStack(output.chemical()));
        }
        if (itemOutput.isEmpty() && additionalOutputs.isEmpty()) {
            throw new IllegalArgumentException("Empty pressurized reaction output: " + holder.id());
        }

        BigInteger totalJoules = BigInteger.valueOf(5L)
            .multiply(BigInteger.valueOf(duration))
            .add(BigInteger.valueOf(Math.max(0L, recipe.getEnergyRequired())));
        long fe = joulesToFe(totalJoules);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_REACTION, List.of(itemInput), fluidInput,
            itemOutput, FluidStack.EMPTY, List.of(chemicalInput), additionalOutputs, duration, fe);
    }

    private static LargeWorkstationRecipe adaptItemToChemical(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        ItemStackToChemicalRecipe recipe = requireRecipe(holder, ItemStackToChemicalRecipe.class);
        SizedIngredient itemInput = extractItemInput(recipe.getInput());
        ChemicalStack chemicalOutput = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack outputStack = MekanismChemicalBridge.fromStack(chemicalOutput);
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(itemInput), EMPTY_FLUID,
            ItemStack.EMPTY, FluidStack.EMPTY, List.of(), List.of(outputStack), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptCrystallizing(RecipeHolder<?> holder) {
        ChemicalCrystallizerRecipe recipe = requireRecipe(holder, ChemicalCrystallizerRecipe.class);
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(
            recipe.getInput(), recipe.getInput().amount());
        ItemStack output = singleOutput(recipe.getOutputDefinition(), holder.id()).copy();
        if (output.isEmpty()) {
            throw new IllegalArgumentException("Empty crystallizer output: " + holder.id());
        }
        long fe = joulesToFe(400L * 200L);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_CRYSTALLIZING, List.of(), EMPTY_FLUID,
            output, FluidStack.EMPTY, List.of(chemicalInput), List.of(), 200, fe);
    }

    private static LargeWorkstationRecipe adaptDissolution(RecipeHolder<?> holder) {
        ChemicalDissolutionRecipe recipe = requireRecipe(holder, ChemicalDissolutionRecipe.class);
        int baseTicks = 100;
        SizedIngredient itemInput = extractItemInput(recipe.getItemInput());
        long chemicalAmount = recipe.perTickUsage()
            ? Math.multiplyExact(recipe.getChemicalInput().amount(), baseTicks)
            : recipe.getChemicalInput().amount();
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(recipe.getChemicalInput(), chemicalAmount);
        ChemicalStack output = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack outputStack = MekanismChemicalBridge.fromStack(output);
        long fe = joulesToFe(400L * baseTicks);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_DISSOLUTION, List.of(itemInput), EMPTY_FLUID,
            ItemStack.EMPTY, FluidStack.EMPTY, List.of(chemicalInput), List.of(outputStack), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptWashing(RecipeHolder<?> holder) {
        FluidChemicalToChemicalRecipe recipe = requireRecipe(holder, FluidChemicalToChemicalRecipe.class);
        SizedFluidIngredient fluidInput = extractFluidInput(recipe.getFluidInput());
        GenericStack chemicalInput = MekanismChemicalBridge.fromIngredient(
            recipe.getChemicalInput(), recipe.getChemicalInput().amount());
        ChemicalStack output = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack outputStack = MekanismChemicalBridge.fromStack(output);
        long fe = joulesToFe(200L);
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_WASHING, List.of(), fluidInput,
            ItemStack.EMPTY, FluidStack.EMPTY, List.of(chemicalInput), List.of(outputStack), 1, fe);
    }

    private static LargeWorkstationRecipe adaptBiChemicalToChemical(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        ChemicalChemicalToChemicalRecipe recipe = requireRecipe(holder, ChemicalChemicalToChemicalRecipe.class);
        GenericStack left = MekanismChemicalBridge.fromIngredient(
            recipe.getLeftInput(), recipe.getLeftInput().amount());
        GenericStack right = MekanismChemicalBridge.fromIngredient(
            recipe.getRightInput(), recipe.getRightInput().amount());
        ChemicalStack output = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack outputStack = MekanismChemicalBridge.fromStack(output);
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(), EMPTY_FLUID, ItemStack.EMPTY, FluidStack.EMPTY,
            MekanismChemicalBridge.mergeStacks(List.of(left, right)), List.of(outputStack), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptChemicalToChemical(
        RecipeHolder<?> holder,
        ResourceLocation sourceType,
        int baseTicks,
        long joulesPerTick
    ) {
        ChemicalToChemicalRecipe recipe = requireRecipe(holder, ChemicalToChemicalRecipe.class);
        GenericStack input = MekanismChemicalBridge.fromIngredient(
            recipe.getInput(), recipe.getInput().amount());
        ChemicalStack output = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack outputStack = MekanismChemicalBridge.fromStack(output);
        long fe = joulesToFe(Math.multiplyExact(joulesPerTick, baseTicks));
        return buildRecipe(holder.id(), sourceType, List.of(), EMPTY_FLUID, ItemStack.EMPTY, FluidStack.EMPTY,
            List.of(input), List.of(outputStack), baseTicks, fe);
    }

    private static LargeWorkstationRecipe adaptSeparating(RecipeHolder<?> holder) {
        ElectrolysisRecipe recipe = requireRecipe(holder, ElectrolysisRecipe.class);
        SizedFluidIngredient fluidInput = extractFluidInput(recipe.getInput());
        var output = singleOutput(recipe.getOutputDefinition(), holder.id());
        GenericStack leftOut = MekanismChemicalBridge.fromStack(output.left());
        GenericStack rightOut = MekanismChemicalBridge.fromStack(output.right());
        long multiplier = Math.max(1L, recipe.getEnergyMultiplier());
        // Base hydrogen electrolysis uses 2 * 200 J = 400 J (160 FE) multiplied by energyMultiplier.
        long fe = joulesToFe(BigInteger.valueOf(400L).multiply(BigInteger.valueOf(multiplier)));
        return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_SEPARATING, List.of(), fluidInput,
            ItemStack.EMPTY, FluidStack.EMPTY, List.of(),
            MekanismChemicalBridge.mergeStacks(List.of(leftOut, rightOut)), 1, fe);
    }

    private static LargeWorkstationRecipe adaptRotary(RecipeHolder<?> holder) {
        if (!CompatConfig.mekanismIncludeRotary()) {
            throw new IllegalArgumentException("Mekanism rotary disabled by config: " + holder.id());
        }
        RotaryRecipe recipe = requireRecipe(holder, RotaryRecipe.class);
        long fe = joulesToFe(50L);
        // Primary adapter emits Fluid -> Chemical (Decondensentrating) when present, or Chemical -> Fluid
        // for condensentrating-only recipes. Bidirectional recipes also emit their Condensentrating direction
        // via adaptRotaryCondensentratingVariant(...) so both evaporation and condensation are available!
        if (recipe.hasFluidToChemical()) {
            SizedFluidIngredient fluidInput = extractFluidInput(recipe.getFluidInput());
            ChemicalStack chemOutput = singleOutput(recipe.getChemicalOutputDefinition(), holder.id());
            GenericStack outputStack = MekanismChemicalBridge.fromStack(chemOutput);
            return buildRecipe(holder.id(), MekanismRecipeTypes.NAME_ROTARY, List.of(), fluidInput,
                ItemStack.EMPTY, FluidStack.EMPTY, List.of(), List.of(outputStack), 1, fe);
        }
        if (recipe.hasChemicalToFluid()) {
            return buildRotaryCondensentratingRecipe(holder.id(), recipe, fe);
        }
        throw new IllegalArgumentException("Rotary recipe has neither direction: " + holder.id());
    }

    /**
     * Emits the Condensentrating (Chemical -> Fluid) direction for bidirectional Rotary recipes
     * (including KubeJS rotary recipes where both directions live in one RecipeHolder).
     */
    @Nullable
    public static LargeWorkstationRecipeGroup.Variant adaptRotaryCondensentratingVariant(RecipeHolder<?> holder) {
        if (!CompatConfig.mekanismIncludeRotary()) return null;
        if (!(holder.value() instanceof RotaryRecipe recipe) || recipe.isIncomplete()) return null;
        if (!recipe.hasFluidToChemical() || !recipe.hasChemicalToFluid()) return null;

        ResourceLocation condenseId = ResourceLocation.fromNamespaceAndPath(
            holder.id().getNamespace(),
            holder.id().getPath() + "_condensentrating"
        );
        LargeWorkstationRecipe condenseRecipe = buildRotaryCondensentratingRecipe(condenseId, recipe, joulesToFe(50L));
        return new LargeWorkstationRecipeGroup.Variant(
            condenseRecipe,
            holder.id(),
            MekanismRecipeTypes.NAME_ROTARY,
            Set.of(MODULE_ID),
            false,
            false
        );
    }

    private static LargeWorkstationRecipe buildRotaryCondensentratingRecipe(
        ResourceLocation id,
        RotaryRecipe recipe,
        long fe
    ) {
        GenericStack chemInput = MekanismChemicalBridge.fromIngredient(
            recipe.getChemicalInput(), recipe.getChemicalInput().amount());
        FluidStack fluidOutput = singleOutput(recipe.getFluidOutputDefinition(), id).copy();
        if (fluidOutput.isEmpty()) {
            throw new IllegalArgumentException("Empty rotary fluid output: " + id);
        }
        return buildRecipe(id, MekanismRecipeTypes.NAME_ROTARY, List.of(), EMPTY_FLUID,
            ItemStack.EMPTY, fluidOutput, List.of(chemInput), List.of(), 1, fe);
    }

    // ---- Shared validation & conversion helpers ----

    private static <T extends MekanismRecipe<?>> T requireRecipe(RecipeHolder<?> holder, Class<T> expectedType) {
        if (!expectedType.isInstance(holder.value())) {
            throw new IllegalArgumentException("Unexpected recipe class for " + holder.id());
        }
        T recipe = expectedType.cast(holder.value());
        if (recipe.isIncomplete()) {
            throw new IllegalArgumentException("Incomplete Mekanism recipe: " + holder.id());
        }
        return recipe;
    }

    private static SizedIngredient extractItemInput(ItemStackIngredient input) {
        if (input == null || input.hasNoMatchingInstances()) {
            throw new IllegalArgumentException("Empty Mekanism item input");
        }
        SizedIngredient sized = input.ingredient();
        if (sized.ingredient().isEmpty() || sized.count() <= 0) {
            throw new IllegalArgumentException("Invalid Mekanism item ingredient");
        }
        return sized;
    }

    private static SizedFluidIngredient extractFluidInput(FluidStackIngredient input) {
        if (input == null || input.hasNoMatchingInstances()) {
            throw new IllegalArgumentException("Empty Mekanism fluid input");
        }
        SizedFluidIngredient sized = input.ingredient();
        if (sized.ingredient().isEmpty() || sized.amount() <= 0) {
            throw new IllegalArgumentException("Invalid Mekanism fluid ingredient");
        }
        return sized;
    }

    private static <T> T singleOutput(List<T> outputs, ResourceLocation id) {
        if (outputs == null || outputs.size() != 1) {
            throw new IllegalArgumentException("Expected deterministic single output definition for " + id);
        }
        return outputs.getFirst();
    }

    private static LargeWorkstationRecipe buildRecipe(
        ResourceLocation id,
        ResourceLocation sourceType,
        List<SizedIngredient> itemInputs,
        SizedFluidIngredient fluidInput,
        ItemStack itemOutput,
        FluidStack fluidOutput,
        List<GenericStack> extraInputs,
        List<GenericStack> additionalOutputs,
        int ticks,
        long feEnergy
    ) {
        int clampedTicks = Math.clamp(ticks, 1, LargeWorkstationRecipe.MAX_PROCESSING_TICKS);
        IntegratedWorkingStationRecipe display = new IntegratedWorkingStationRecipe(
            itemInputs,
            fluidInput,
            itemOutput,
            fluidOutput,
            0,
            clampedTicks
        );
        return new LargeWorkstationRecipe(
            id,
            display,
            0L,
            extraInputs,
            sourceType,
            List.of(),
            additionalOutputs
        ).processing(clampedTicks, feEnergy, false);
    }

    /** Mekanism default conversion: 2.5 Joules = 1 FE (ceiling to avoid zero-cost rounding). */
    public static long joulesToFe(long joules) {
        if (joules <= 0L) {
            return 0L;
        }
        return joulesToFe(BigInteger.valueOf(joules));
    }

    public static long joulesToFe(BigInteger joules) {
        if (joules.signum() <= 0) {
            return 0L;
        }
        BigInteger fe = joules.multiply(TWO).add(FOUR).divide(FIVE);
        return fe.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0 ? Long.MAX_VALUE : Math.max(1L, fe.longValue());
    }
}
