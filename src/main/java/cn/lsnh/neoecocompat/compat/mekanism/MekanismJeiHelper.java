package cn.lsnh.neoecocompat.compat.mekanism;

import appeng.api.stacks.GenericStack;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import me.ramidzkh.mekae2.ae2.MekanismKey;
import mekanism.api.IMekanismAccess;
import mekanism.api.chemical.ChemicalStack;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.ingredients.IIngredientRenderer;
import mezz.jei.api.ingredients.IIngredientType;
import org.jetbrains.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.util.List;

/**
 * Shared JEI layout & Mekanism chemical slot rendering helper.
 * Renders MekanismKey inputs/outputs using Mekanism's native JEI ChemicalStack ingredient type so
 * JEI displays them properly (with mB tooltips & R/U lookup) and Applied Mekanistics's
 * ChemicalIngredientConverter encodes them automatically into AE2 Processing Patterns.
 */
public final class MekanismJeiHelper {
    @Nullable
    private static final Constructor<?> CHEMICAL_RENDERER_CTOR = resolveChemicalRendererCtor();

    private MekanismJeiHelper() {}

    public static boolean isChemical(@Nullable GenericStack stack) {
        return stack != null && stack.what() instanceof MekanismKey && stack.amount() > 0L;
    }

    public static boolean hasChemicalSlot(LargeWorkstationRecipe recipe) {
        for (GenericStack input : recipe.extraInputs()) {
            if (isChemical(input)) {
                return true;
            }
        }
        for (GenericStack output : recipe.additionalOutputs()) {
            if (isChemical(output)) {
                return true;
            }
        }
        return false;
    }

    public static int countChemicals(List<GenericStack> stacks) {
        int count = 0;
        for (GenericStack stack : stacks) {
            if (isChemical(stack)) {
                count++;
            }
        }
        return count;
    }

    public static boolean usesLeftTankForChemical(LargeWorkstationRecipe recipe) {
        return recipe.display().inputFluid().ingredient().isEmpty()
            && countChemicals(recipe.extraInputs()) > 0;
    }

    public static boolean usesRightTankForChemical(LargeWorkstationRecipe recipe) {
        return !recipe.display().hasFluidOutput()
            && countChemicals(recipe.additionalOutputs()) > 0;
    }

    public static int extraInputSlotCount(LargeWorkstationRecipe recipe) {
        int chemicalInputs = countChemicals(recipe.extraInputs());
        int overflowChemicals = Math.max(0, chemicalInputs - (usesLeftTankForChemical(recipe) ? 1 : 0));
        return recipe.additionalFluidInputs().size() + overflowChemicals;
    }

    public static int extraOutputSlotCount(LargeWorkstationRecipe recipe) {
        int totalOutputs = recipe.additionalOutputs().size();
        return Math.max(0, totalOutputs - (usesRightTankForChemical(recipe) ? 1 : 0));
    }

    public static ChemicalStack toChemicalStack(GenericStack stack) {
        MekanismKey key = (MekanismKey) stack.what();
        return key.withAmount(Math.max(1L, stack.amount()));
    }

    public static void addChemicalIngredient(IRecipeSlotBuilder slot, GenericStack stack, int width, int height) {
        ChemicalStack chemicalStack = toChemicalStack(stack);
        IIngredientType<ChemicalStack> type = IMekanismAccess.INSTANCE.jeiHelper()
            .getChemicalStackHelper()
            .getIngredientType();
        slot.addIngredient(type, chemicalStack);
        IIngredientRenderer<ChemicalStack> renderer = createRenderer(Math.max(1L, chemicalStack.getAmount()), width, height);
        if (renderer != null) {
            slot.setCustomRenderer(type, renderer);
        }
    }

    @Nullable
    private static Constructor<?> resolveChemicalRendererCtor() {
        try {
            Class<?> clazz = Class.forName("mekanism.client.recipe_viewer.jei.ChemicalStackRenderer");
            return clazz.getConstructor(long.class, int.class, int.class);
        } catch (ReflectiveOperationException | LinkageError e) {
            NeoEcoCompat.LOGGER.debug("Unable to resolve Mekanism ChemicalStackRenderer(long, int, int); falling back to default JEI renderer", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    @Nullable
    private static IIngredientRenderer<ChemicalStack> createRenderer(long capacityMb, int width, int height) {
        if (CHEMICAL_RENDERER_CTOR == null) {
            return null;
        }
        try {
            return (IIngredientRenderer<ChemicalStack>) CHEMICAL_RENDERER_CTOR.newInstance(capacityMb, width, height);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
