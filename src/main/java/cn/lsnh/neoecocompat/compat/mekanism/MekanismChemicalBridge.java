package cn.lsnh.neoecocompat.compat.mekanism;

import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import me.ramidzkh.mekae2.ae2.MekanismKey;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.ingredients.ChemicalStackIngredient;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Isolated Applied Mekanistics bridge converting Mekanism chemicals to AE2 GenericStacks.
 * Must only be loaded when both "mekanism" and "appmek" mods are present.
 */
final class MekanismChemicalBridge {
    private MekanismChemicalBridge() {}

    static GenericStack fromStack(ChemicalStack stack) {
        if (stack == null || stack.isEmpty() || stack.getAmount() <= 0L) {
            throw new IllegalArgumentException("Empty Mekanism chemical stack");
        }
        MekanismKey key = MekanismKey.of(stack);
        if (key == null) {
            throw new IllegalArgumentException("Unable to map Mekanism chemical to MekanismKey: " + stack);
        }
        return new GenericStack(key, stack.getAmount());
    }

    @Nullable
    static GenericStack fromChemicalId(ResourceLocation chemicalId, long amount) {
        if (chemicalId == null || amount <= 0L) {
            return null;
        }
        var holderOpt = MekanismAPI.CHEMICAL_REGISTRY.getHolder(chemicalId);
        if (holderOpt.isEmpty()) {
            return null;
        }
        ChemicalStack stack = new ChemicalStack(holderOpt.get(), amount);
        if (stack.isEmpty()) {
            return null;
        }
        MekanismKey key = MekanismKey.of(stack);
        return key == null ? null : new GenericStack(key, amount);
    }

    static GenericStack fromIngredient(ChemicalStackIngredient ingredient, long totalAmount) {
        if (ingredient == null || totalAmount <= 0L) {
            throw new IllegalArgumentException("Invalid Mekanism chemical ingredient");
        }
        List<ChemicalStack> representations = ingredient.getRepresentations();
        if (representations == null || representations.isEmpty()) {
            throw new IllegalArgumentException("Mekanism chemical ingredient has no matching chemicals");
        }

        ChemicalStack chosen = selectRepresentative(representations);
        if (chosen.isEmpty()) {
            throw new IllegalArgumentException("Selected Mekanism chemical representation is empty");
        }
        MekanismKey key = MekanismKey.of(chosen);
        if (key == null) {
            throw new IllegalArgumentException("Unable to map Mekanism chemical ingredient to MekanismKey: " + chosen);
        }
        return new GenericStack(key, totalAmount);
    }

    static List<GenericStack> mergeStacks(List<GenericStack> stacks) {
        if (stacks.size() <= 1) {
            return List.copyOf(stacks);
        }
        Map<AEKey, Long> merged = new LinkedHashMap<>();
        for (GenericStack stack : stacks) {
            if (stack == null || stack.what() == null || stack.amount() <= 0L) {
                throw new IllegalArgumentException("Invalid GenericStack in Mekanism recipe");
            }
            merged.merge(stack.what(), stack.amount(), Math::addExact);
        }
        List<GenericStack> result = new ArrayList<>(merged.size());
        merged.forEach((key, amount) -> result.add(new GenericStack(key, amount)));
        return List.copyOf(result);
    }

    private static ChemicalStack selectRepresentative(List<ChemicalStack> representations) {
        if (representations.size() == 1) {
            return representations.getFirst();
        }
        // Prefer Mekanism's own chemical when a tag contains multiple mod equivalents so JEI and pattern encoding stay deterministic.
        for (ChemicalStack candidate : representations) {
            if (!candidate.isEmpty()) {
                var key = candidate.getChemicalHolder().getKey();
                if (key != null && "mekanism".equals(key.location().getNamespace())) {
                    return candidate;
                }
            }
        }
        return representations.getFirst();
    }
}
