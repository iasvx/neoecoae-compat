package cn.lsnh.neoecocompat.mixin;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.GenericStack;
import cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay;
import cn.dancingsnow.neoecoae.integration.jei.WorkstationItemStackRenderer;
import cn.dancingsnow.neoecoae.integration.jei.categories.IntegrationWorkingStationCategory;
import cn.dancingsnow.neoecoae.integration.jei.categories.LargeWorkingStationCategory;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismJeiHelper;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.neoforge.NeoForgeTypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Arrays;
import java.util.List;

@Pseudo
@Mixin(value = LargeWorkingStationCategory.class, remap = false)
public abstract class LargeWorkingStationCategoryMixin {
    @Shadow
    @Final
    private IntegrationWorkingStationCategory layout;

    @Inject(
        method = "setRecipe(Lmezz/jei/api/gui/builder/IRecipeLayoutBuilder;Lcn/dancingsnow/neoecoae/recipe/LargeWorkstationRecipe;Lmezz/jei/api/recipe/IFocusGroup;)V",
        at = @At("HEAD"),
        cancellable = true
    )
    private void neoecoaeCompat$setRecipeWithChemicals(
        IRecipeLayoutBuilder builder,
        LargeWorkstationRecipe recipe,
        IFocusGroup focuses,
        CallbackInfo ci
    ) {
        if (!MekanismJeiHelper.hasChemicalSlot(recipe)) {
            return;
        }

        // Standard item/fluid inputs & primary item/fluid outputs
        layout.setRecipe(builder, new RecipeHolder<>(recipe.id(), recipe.display()), focuses);

        int inputSlot = 0;
        for (var fluid : recipe.additionalFluidInputs()) {
            builder.addInputSlot(
                    LargeWorkstationRecipeDisplay.slotX(inputSlot),
                    LargeWorkstationRecipeDisplay.slotY(recipe, inputSlot++)
                )
                .setStandardSlotBackground()
                .addIngredients(NeoForgeTypes.FLUID_STACK, Arrays.asList(fluid.getFluids()));
        }

        boolean leftTankAvailable = MekanismJeiHelper.usesLeftTankForChemical(recipe);
        for (var extra : recipe.extraInputs()) {
            if (MekanismJeiHelper.isChemical(extra)) {
                if (leftTankAvailable) {
                    var tankSlot = builder.addInputSlot(5, 9);
                    MekanismJeiHelper.addChemicalIngredient(tankSlot, extra, 16, 58);
                    leftTankAvailable = false;
                } else {
                    var extraSlot = builder.addInputSlot(
                            LargeWorkstationRecipeDisplay.slotX(inputSlot),
                            LargeWorkstationRecipeDisplay.slotY(recipe, inputSlot++)
                        )
                        .setStandardSlotBackground();
                    MekanismJeiHelper.addChemicalIngredient(extraSlot, extra, 16, 16);
                }
            } else {
                builder.addInvisibleIngredients(RecipeIngredientRole.INPUT)
                    .addItemStack(GenericStack.wrapInItemStack(extra.what(), extra.amount()));
            }
        }

        boolean rightTankAvailable = MekanismJeiHelper.usesRightTankForChemical(recipe);
        int outputSlotIndex = 0;
        int outputBaseY = LargeWorkstationRecipeDisplay.outputY(recipe);
        for (var output : recipe.additionalOutputs()) {
            if (MekanismJeiHelper.isChemical(output)) {
                if (rightTankAvailable) {
                    var tankSlot = builder.addOutputSlot(147, 9);
                    MekanismJeiHelper.addChemicalIngredient(tankSlot, output, 16, 58);
                    rightTankAvailable = false;
                } else {
                    int x = LargeWorkstationRecipeDisplay.slotX(outputSlotIndex);
                    int y = outputBaseY + (outputSlotIndex / LargeWorkstationRecipeDisplay.COLUMNS) * 18;
                    outputSlotIndex++;
                    var extraSlot = builder.addOutputSlot(x, y).setStandardSlotBackground();
                    MekanismJeiHelper.addChemicalIngredient(extraSlot, output, 16, 16);
                }
            } else {
                int x = LargeWorkstationRecipeDisplay.slotX(outputSlotIndex);
                int y = outputBaseY + (outputSlotIndex / LargeWorkstationRecipeDisplay.COLUMNS) * 18;
                outputSlotIndex++;
                var outputSlot = builder.addOutputSlot(x, y).setStandardSlotBackground();
                if (output.what() instanceof AEItemKey item) {
                    outputSlot.addItemStack(item.toStack(Math.toIntExact(output.amount())));
                } else if (output.what() instanceof AEFluidKey fluid) {
                    outputSlot.addIngredients(NeoForgeTypes.FLUID_STACK, List.of(fluid.toStack(Math.toIntExact(output.amount()))));
                } else {
                    outputSlot.addItemStack(GenericStack.wrapInItemStack(output.what(), output.amount()));
                }
                WorkstationItemStackRenderer.configure(outputSlot);
            }
        }

        var cards = LargeWorkstationRecipeDisplay.cards(recipe);
        var infoLayout = LargeWorkstationRecipeDisplay.layout(recipe);
        for (int i = 0; i < cards.size(); i++) {
            var card = cards.get(i);
            builder.addSlot(RecipeIngredientRole.CATALYST, infoLayout.cardX(i), infoLayout.cardY(i))
                .addItemStack(card.stack())
                .addRichTooltipCallback((view, tooltip) -> tooltip.addAll(card.tooltip()));
        }

        ci.cancel();
    }
}
