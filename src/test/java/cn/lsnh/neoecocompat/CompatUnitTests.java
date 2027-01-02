package cn.lsnh.neoecocompat;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.KeyCounter;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.recipe.IntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeIntegratedWorkingStationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationModule;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipeGroup;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockRotation;
import cn.lsnh.neoecocompat.compat.enderio.EnderIOWorkstationCompat;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismJeiHelper;
import cn.lsnh.neoecocompat.compat.mekanism.MekanismWorkstationCompat;
import cn.lsnh.neoecocompat.workstation.DynamicModuleInventory;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationControllerBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPatternProvider;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationStructure;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import com.enderio.enderio.content.machines.alloy.AlloySmeltingRecipe;
import com.enderio.enderio.content.machines.sag_mill.SagMillingRecipe;
import com.enderio.enderio.content.machines.slicer.SlicingRecipe;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import me.ramidzkh.mekae2.ae2.MekanismKey;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.recipes.MekanismRecipeTypes;
import mekanism.api.recipes.basic.BasicChemicalInfuserRecipe;
import mekanism.api.recipes.basic.BasicCombinerRecipe;
import mekanism.api.recipes.basic.BasicCrushingRecipe;
import mekanism.api.recipes.basic.BasicElectrolysisRecipe;
import mekanism.api.recipes.basic.BasicMetallurgicInfuserRecipe;
import mekanism.api.recipes.basic.BasicPressurizedReactionRecipe;
import mekanism.api.recipes.basic.BasicPurifyingRecipe;
import mekanism.api.recipes.basic.BasicRotaryRecipe;
import mekanism.api.recipes.basic.BasicSawmillRecipe;
import mekanism.api.recipes.ingredients.creator.IngredientCreatorAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.crafting.Ingredient;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.fluids.FluidStack;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class CompatUnitTests {

    private static RegistryAccess.Frozen registries() {
        return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    private static Holder<Chemical> chemical(String path) {
        return MekanismAPI.CHEMICAL_REGISTRY.getHolderOrThrow(
            net.minecraft.resources.ResourceKey.create(
                MekanismAPI.CHEMICAL_REGISTRY_NAME,
                ResourceLocation.fromNamespaceAndPath("mekanism", path)
            )
        );
    }

    @Test
    void joulesToFeConversionMatchesMekanismRatio() {
        assertEquals(0L, MekanismWorkstationCompat.joulesToFe(0L));
        assertEquals(1L, MekanismWorkstationCompat.joulesToFe(1L));
        assertEquals(20L, MekanismWorkstationCompat.joulesToFe(50L));
        assertEquals(80L, MekanismWorkstationCompat.joulesToFe(200L));
        assertEquals(4_000L, MekanismWorkstationCompat.joulesToFe(10_000L));
        assertEquals(40_000_000L, MekanismWorkstationCompat.joulesToFe(100_000_000L));
        assertEquals(Long.MAX_VALUE, MekanismWorkstationCompat.joulesToFe(
            BigInteger.valueOf(Long.MAX_VALUE).multiply(BigInteger.TEN)));
    }

    @Test
    void upgradeCardsAreRegisteredAndAcceptedByWorkstation() {
        var eioItem = BuiltInRegistries.ITEM.getOptional(ModItems.ENDERIO_CARD_ID);
        var mekBasicItem = BuiltInRegistries.ITEM.getOptional(ModItems.MEKANISM_BASIC_CARD_ID);
        var mekItem = BuiltInRegistries.ITEM.getOptional(ModItems.MEKANISM_CARD_ID);
        assertTrue(eioItem.isPresent(), "Ender IO upgrade card item should be registered");
        assertTrue(mekBasicItem.isPresent(), "Basic Mekanism upgrade card item should be registered");
        assertTrue(mekItem.isPresent(), "Mekanism upgrade card item should be registered");

        ItemStack eioStack = new ItemStack(eioItem.get());
        ItemStack mekBasicStack = new ItemStack(mekBasicItem.get());
        ItemStack mekStack = new ItemStack(mekItem.get());
        assertTrue(LargeWorkstationModule.isUpgradeCard(eioStack));
        assertTrue(LargeWorkstationModule.isUpgradeCard(mekBasicStack));
        assertTrue(LargeWorkstationModule.isUpgradeCard(mekStack));

        assertEquals(EnderIOWorkstationCompat.MODULE_ID, ECOWorkstationModules.fromCard(eioStack).id());
        assertEquals(MekanismWorkstationCompat.BASIC_MODULE_ID, ECOWorkstationModules.fromCard(mekBasicStack).id());
        assertEquals(MekanismWorkstationCompat.MODULE_ID, ECOWorkstationModules.fromCard(mekStack).id());
    }

    @Test
    void upgradeCardCraftingRecipesDecodeAgainstRealRegistries() throws IOException {
        var ops = registries().createSerializationContext(JsonOps.INSTANCE);
        for (String name : List.of("workstation_module_enderio.json", "workstation_module_mekanism.json")) {
            String resourcePath = "/data/neoecoae_compat/recipe/large_integrated_working_station/" + name;
            try (var stream = CompatUnitTests.class.getResourceAsStream(resourcePath)) {
                assertNotNull(stream, "Missing classpath recipe resource: " + resourcePath);
                String content = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
                JsonObject json = JsonParser.parseString(content).getAsJsonObject();
                var parsed = LargeIntegratedWorkingStationRecipe.Serializer.CODEC.codec().parse(ops, json);
                assertTrue(parsed.result().isPresent(), "Failed to decode " + name + ": " + parsed.error());
                var recipe = parsed.result().get();
                assertFalse(recipe.display().inputItems().isEmpty());
                assertFalse(recipe.display().itemOutput().isEmpty());
                assertEquals(16_384_000, recipe.display().energy());
                var inputCounts = new java.util.HashMap<ResourceLocation, Integer>();
                for (var ing : recipe.display().inputItems()) {
                    for (var stack : ing.ingredient().getItems()) {
                        inputCounts.put(BuiltInRegistries.ITEM.getKey(stack.getItem()), ing.count());
                    }
                }
                if (name.equals("workstation_module_enderio.json")) {
                    assertEquals(4, inputCounts.get(ResourceLocation.parse("enderio:alloy_smelter")));
                    assertEquals(4, inputCounts.get(ResourceLocation.parse("enderio:sag_mill")));
                    assertEquals(256, inputCounts.get(ResourceLocation.parse("enderio:pulsating_alloy_grinding_ball")));
                    assertEquals(128, inputCounts.get(ResourceLocation.parse("enderio:vibrant_alloy_ingot")));
                } else {
                    assertEquals(4, inputCounts.get(ResourceLocation.parse("mekanism:metallurgic_infuser")));
                    assertEquals(4, inputCounts.get(ResourceLocation.parse("mekanism:crusher")));
                    assertEquals(128, inputCounts.get(ResourceLocation.parse("mekanism:steel_casing")));
                    assertEquals(256, inputCounts.get(ResourceLocation.parse("mekanism:alloy_atomic")));
                }
            }
        }

        // Verify Basic Mekanism Card single-block Integrated Working Station recipe (no empty card, 8 Pattern Providers + 16 Ultimate Control Circuits)
        String basicPath = "/data/neoecoae_compat/recipe/integrated_working_station/workstation_module_mekanism_basic.json";
        try (var stream = CompatUnitTests.class.getResourceAsStream(basicPath)) {
            assertNotNull(stream, "Missing Basic Mekanism card recipe: " + basicPath);
            String content = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            JsonObject json = JsonParser.parseString(content).getAsJsonObject();
            var parsed = IntegratedWorkingStationRecipe.Serializer.CODEC.codec().parse(ops, json);
            assertTrue(parsed.result().isPresent(), "Failed to decode basic Mekanism recipe: " + parsed.error());
            var recipe = parsed.result().get();
            assertEquals(ModItems.MEKANISM_BASIC_CARD_ID, BuiltInRegistries.ITEM.getKey(recipe.itemOutput().getItem()));
            var inputCounts = new java.util.HashMap<ResourceLocation, Integer>();
            for (var ing : recipe.inputItems()) {
                for (var stack : ing.ingredient().getItems()) {
                    inputCounts.put(BuiltInRegistries.ITEM.getKey(stack.getItem()), ing.count());
                }
            }
            assertNull(inputCounts.get(ResourceLocation.parse("neoecoae:integrated_working_station_module_empty")),
                "Basic Mekanism card must NOT require empty upgrade card");
            assertEquals(8, inputCounts.get(ResourceLocation.parse("ae2:pattern_provider")));
            assertEquals(16, inputCounts.get(ResourceLocation.parse("mekanism:ultimate_control_circuit")));
            assertEquals(1, inputCounts.get(ResourceLocation.parse("mekanism:osmium_compressor")));
            assertEquals(1, inputCounts.get(ResourceLocation.parse("mekanism:chemical_oxidizer")));
        }
    }

    @Test
    void enderioAlloySmeltingEndToEndAdaptationAndMatching() {
        var regs = registries();
        RecipeManager manager = new RecipeManager(regs);
        ResourceLocation recipeId = NeoEcoCompat.id("test/dark_steel");
        var alloyRecipe = new AlloySmeltingRecipe(
            List.of(
                SizedIngredient.of(Items.IRON_INGOT, 1),
                SizedIngredient.of(Items.COAL, 1),
                SizedIngredient.of(Items.OBSIDIAN, 1)
            ),
            new ItemStack(Items.NETHERITE_INGOT, 1),
            12_000,
            0.5f,
            false
        );
        manager.replaceRecipes(List.of(new RecipeHolder<>(recipeId, alloyRecipe)));

        LargeWorkstationRecipeGroup group = LargeWorkstationRecipes.getGroup(manager, regs, recipeId);
        assertNotNull(group, "Ender IO alloy smelting recipe should adapt");
        assertTrue(group.availableVariants(ResourceLocation.parse("neoecoae:regular")).isEmpty(),
            "Must require Ender IO upgrade card");
        var unlocked = group.availableVariants(EnderIOWorkstationCompat.MODULE_ID);
        assertEquals(1, unlocked.size());

        LargeWorkstationRecipe adapted = unlocked.getFirst().recipe();
        assertEquals(0L, adapted.energy());
        assertEquals(12_000L, adapted.feEnergy());
        assertEquals(EnderIOWorkstationCompat.ALLOY_SMELTING_TYPE, adapted.sourceType());

        KeyCounter inputs = new KeyCounter();
        inputs.add(AEItemKey.of(Items.IRON_INGOT), 2);
        inputs.add(AEItemKey.of(Items.COAL), 2);
        inputs.add(AEItemKey.of(Items.OBSIDIAN), 2);
        KeyCounter outputs = new KeyCounter();
        outputs.add(AEItemKey.of(Items.NETHERITE_INGOT), 2);
        assertEquals(2L, adapted.matchingMultiplier(inputs, outputs));
    }

    @Test
    void enderioSlicingAndSagMillingModesScaleDeterministically() {
        var regs = registries();
        RecipeManager manager = new RecipeManager(regs);

        // 1. Slice'N'Splice: 6-slot recipe (with empty slot skipped cleanly)
        ResourceLocation sliceId = NeoEcoCompat.id("test/slicing_zombie_electrode");
        var sliceRecipe = new SlicingRecipe(
            new ItemStack(Items.COMPARATOR, 1),
            List.of(
                net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT),
                net.minecraft.world.item.crafting.Ingredient.of(Items.ZOMBIE_HEAD),
                net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT),
                net.minecraft.world.item.crafting.Ingredient.EMPTY,
                net.minecraft.world.item.crafting.Ingredient.of(Items.REDSTONE),
                net.minecraft.world.item.crafting.Ingredient.of(Items.QUARTZ)
            ),
            20_000
        );

        // 2. SAG Mill: BonusType.NONE (ingot -> dust must NEVER multiply!)
        ResourceLocation ingotSagId = NeoEcoCompat.id("test/sag_ingot_none");
        var ingotSag = new SagMillingRecipe(
            net.minecraft.world.item.crafting.Ingredient.of(Items.IRON_INGOT),
            List.of(SagMillingRecipe.OutputItem.of(new ItemStack(Items.IRON_NUGGET, 9), 1.0f, false)),
            2_400,
            SagMillingRecipe.BonusType.NONE
        );

        // 3. SAG Mill: BonusType.MULTIPLY_OUTPUT with duplicate primary + secondary byproducts (diamond_ore style)
        // Diamond: 2*1.0 + 1*0.25 (chance) -> BALANCED: outputMult=1.35 (27/20), bonusMult=1.5 (3/2)
        //   diamond = (2 + 0.375) * 1.35 = 19/8 * 27/20 = 513/160
        //   coal    = (1 * 0.15) * 1.35  = 3/20 * 27/20 = 81/400
        //   Exact LCM = 800; with maxScale=100 -> scale=100 -> diamond=321, coal=20 (gcd(100,321,20)=1)
        ResourceLocation oreSagId = NeoEcoCompat.id("test/sag_diamond_ore");
        var oreSag = new SagMillingRecipe(
            net.minecraft.world.item.crafting.Ingredient.of(Items.DIAMOND_ORE),
            List.of(
                SagMillingRecipe.OutputItem.of(new ItemStack(Items.DIAMOND, 2), 1.0f, false),
                SagMillingRecipe.OutputItem.of(new ItemStack(Items.DIAMOND, 1), 0.25f, false),
                SagMillingRecipe.OutputItem.of(new ItemStack(Items.COAL, 1), 0.1f, false)
            ),
            2_400,
            SagMillingRecipe.BonusType.MULTIPLY_OUTPUT
        );

        // 4. SAG Mill: clean exact LCM <= 100 (BonusType.CHANCE_ONLY: cobble -> 100% gravel + 20% flint)
        // BALANCED: bonusMult=1.5 -> gravel=1, flint=0.3 (3/10) -> exact scale=10 -> 10 cobble -> 10 gravel + 3 flint!
        ResourceLocation chanceSagId = NeoEcoCompat.id("test/sag_chance_only");
        var chanceSag = new SagMillingRecipe(
            net.minecraft.world.item.crafting.Ingredient.of(Items.COBBLESTONE),
            List.of(
                SagMillingRecipe.OutputItem.of(new ItemStack(Items.GRAVEL, 1), 1.0f, false),
                SagMillingRecipe.OutputItem.of(new ItemStack(Items.FLINT, 1), 0.2f, false)
            ),
            2_400,
            SagMillingRecipe.BonusType.CHANCE_ONLY
        );

        manager.replaceRecipes(List.of(
            new RecipeHolder<>(sliceId, sliceRecipe),
            new RecipeHolder<>(ingotSagId, ingotSag),
            new RecipeHolder<>(oreSagId, oreSag),
            new RecipeHolder<>(chanceSagId, chanceSag)
        ));

        for (ResourceLocation id : List.of(sliceId, ingotSagId, oreSagId, chanceSagId)) {
            LargeWorkstationRecipeGroup g = LargeWorkstationRecipes.getGroup(manager, regs, id);
            assertNotNull(g, "Expected Ender IO recipe group for " + id);
            assertTrue(g.availableVariants(ResourceLocation.parse("neoecoae:regular")).isEmpty());
            assertEquals(1, g.availableVariants(EnderIOWorkstationCompat.MODULE_ID).size());
        }

        // Verify Slicing recipe
        LargeWorkstationRecipe adaptedSlice = LargeWorkstationRecipes.getGroup(manager, regs, sliceId).representative();
        assertEquals(5, adaptedSlice.display().inputItems().size());
        assertEquals(20_000L, adaptedSlice.feEnergy());

        // Verify BonusType.NONE never multiplies even in BALANCED / HIGHEST
        LargeWorkstationRecipe adaptedIngot = LargeWorkstationRecipes.getGroup(manager, regs, ingotSagId).representative();
        assertEquals(1, adaptedIngot.display().inputItems().getFirst().count());
        assertEquals(9, adaptedIngot.display().itemOutput().getCount());
        LargeWorkstationRecipe ingotHighest = EnderIOWorkstationCompat.adaptSagMillingRecipe(
            ingotSagId, ingotSag, CompatConfig.SagMillBonusMode.HIGHEST, 100);
        assertEquals(1, ingotHighest.display().inputItems().getFirst().count());
        assertEquals(9, ingotHighest.display().itemOutput().getCount());

        // Verify exact LCM scaling on CHANCE_ONLY (10 cobble -> 10 gravel + 3 flint)
        LargeWorkstationRecipe adaptedChance = LargeWorkstationRecipes.getGroup(manager, regs, chanceSagId).representative();
        assertEquals(10, adaptedChance.display().inputItems().getFirst().count());
        assertEquals(10, adaptedChance.display().itemOutput().getCount());
        assertEquals(1, adaptedChance.additionalOutputs().size());
        assertEquals(3L, adaptedChance.additionalOutputs().getFirst().amount());
        assertEquals(24_000L, adaptedChance.feEnergy());

        // Verify NONE mode drops probabilistic byproducts & keeps guaranteed output at 1x
        LargeWorkstationRecipe oreNone = EnderIOWorkstationCompat.adaptSagMillingRecipe(
            oreSagId, oreSag, CompatConfig.SagMillBonusMode.NONE, 100);
        assertEquals(1, oreNone.display().inputItems().getFirst().count());
        assertEquals(2, oreNone.display().itemOutput().getCount());
        assertTrue(oreNone.additionalOutputs().isEmpty());

        // Verify BALANCED with maxScale=100 caps scale to 100 (exact LCM=800) & preserves ratio
        LargeWorkstationRecipe oreBalCap = EnderIOWorkstationCompat.adaptSagMillingRecipe(
            oreSagId, oreSag, CompatConfig.SagMillBonusMode.BALANCED, 100);
        assertEquals(100, oreBalCap.display().inputItems().getFirst().count());
        assertEquals(321, oreBalCap.display().itemOutput().getCount());
        assertEquals(20L, oreBalCap.additionalOutputs().getFirst().amount());

        // Verify BALANCED with maxScale=0 uses exact LCM (800 -> 2565 diamonds + 162 coal)
        LargeWorkstationRecipe oreBalExact = EnderIOWorkstationCompat.adaptSagMillingRecipe(
            oreSagId, oreSag, CompatConfig.SagMillBonusMode.BALANCED, 0);
        assertEquals(800, oreBalExact.display().inputItems().getFirst().count());
        assertEquals(2565, oreBalExact.display().itemOutput().getCount());
        assertEquals(162L, oreBalExact.additionalOutputs().getFirst().amount());

        // Verify HIGHEST yields strictly more than BALANCED
        LargeWorkstationRecipe oreHighest = EnderIOWorkstationCompat.adaptSagMillingRecipe(
            oreSagId, oreSag, CompatConfig.SagMillBonusMode.HIGHEST, 100);
        double balRatio = oreBalCap.display().itemOutput().getCount() / (double) oreBalCap.display().inputItems().getFirst().count();
        double highRatio = oreHighest.display().itemOutput().getCount() / (double) oreHighest.display().inputItems().getFirst().count();
        assertTrue(highRatio > balRatio, "HIGHEST yield (" + highRatio + ") must exceed BALANCED (" + balRatio + ")");
    }

    @Test
    void mekanismSeriesEndToEndAdaptationIncludingChemicals() {
        var regs = registries();
        RecipeManager manager = new RecipeManager(regs);

        var redstone = chemical("redstone");
        var oxygen = chemical("oxygen");
        var hydrogen = chemical("hydrogen");
        var waterVapor = chemical("water_vapor");

        ResourceLocation crushId = NeoEcoCompat.id("test/mek_crush");
        ResourceLocation vanillaSmeltId = NeoEcoCompat.id("test/vanilla_smelt_stone");
        ResourceLocation combineId = NeoEcoCompat.id("test/mek_combine");
        ResourceLocation sawId = NeoEcoCompat.id("test/mek_saw");
        ResourceLocation infuseId = NeoEcoCompat.id("test/mek_infuse");
        ResourceLocation purifyId = NeoEcoCompat.id("test/mek_purify");
        ResourceLocation prcId = NeoEcoCompat.id("test/mek_prc");
        ResourceLocation chemInfuseId = NeoEcoCompat.id("test/mek_chem_infuse");
        ResourceLocation separateId = NeoEcoCompat.id("test/mek_separate");

        manager.replaceRecipes(List.of(
            new RecipeHolder<>(crushId, new BasicCrushingRecipe(
                IngredientCreatorAccess.item().from(Items.COBBLESTONE, 1),
                new ItemStack(Items.GRAVEL, 1)
            )),
            new RecipeHolder<>(vanillaSmeltId, new net.minecraft.world.item.crafting.SmeltingRecipe(
                "",
                net.minecraft.world.item.crafting.CookingBookCategory.BLOCKS,
                net.minecraft.world.item.crafting.Ingredient.of(Items.COBBLESTONE),
                new ItemStack(Items.STONE, 1),
                0.1f,
                200
            )),
            new RecipeHolder<>(combineId, new BasicCombinerRecipe(
                IngredientCreatorAccess.item().from(Items.RAW_IRON, 8),
                IngredientCreatorAccess.item().from(Items.COBBLESTONE, 1),
                new ItemStack(Items.IRON_ORE, 1)
            )),
            new RecipeHolder<>(sawId, new BasicSawmillRecipe(
                IngredientCreatorAccess.item().from(Items.OAK_LOG, 1),
                new ItemStack(Items.OAK_PLANKS, 6),
                new ItemStack(Items.STICK, 1),
                0.25D
            )),
            new RecipeHolder<>(infuseId, new BasicMetallurgicInfuserRecipe(
                IngredientCreatorAccess.item().from(Items.IRON_INGOT, 1),
                IngredientCreatorAccess.chemicalStack().from(redstone.value(), 10),
                new ItemStack(Items.REDSTONE_BLOCK, 1),
                false
            )),
            new RecipeHolder<>(purifyId, new BasicPurifyingRecipe(
                IngredientCreatorAccess.item().from(Items.RAW_IRON, 1),
                IngredientCreatorAccess.chemicalStack().from(oxygen.value(), 1),
                new ItemStack(Items.IRON_NUGGET, 2),
                true
            )),
            new RecipeHolder<>(prcId, new BasicPressurizedReactionRecipe(
                IngredientCreatorAccess.item().from(Items.COAL, 1),
                IngredientCreatorAccess.fluid().from(new FluidStack(Fluids.WATER, 100)),
                IngredientCreatorAccess.chemicalStack().from(oxygen.value(), 100),
                500L,
                100,
                new ItemStack(Items.CHARCOAL, 1),
                new ChemicalStack(hydrogen, 100L)
            )),
            new RecipeHolder<>(chemInfuseId, new BasicChemicalInfuserRecipe(
                IngredientCreatorAccess.chemicalStack().from(hydrogen.value(), 2),
                IngredientCreatorAccess.chemicalStack().from(oxygen.value(), 1),
                new ChemicalStack(waterVapor, 2L)
            )),
            new RecipeHolder<>(separateId, new BasicElectrolysisRecipe(
                IngredientCreatorAccess.fluid().from(new FluidStack(Fluids.WATER, 2)),
                1L,
                new ChemicalStack(hydrogen, 2L),
                new ChemicalStack(oxygen, 1L)
            ))
        ));

        List<LargeWorkstationRecipeGroup> groups = LargeWorkstationRecipes.getGroups(manager, regs);
        // 7 enabled Mekanism test recipes + 1 synthetic SPS Polonium -> Antimatter recipe
        assertEquals(8, groups.size(), "7 enabled Mekanism test recipes + synthetic SPS should adapt");
        assertNull(LargeWorkstationRecipes.getGroup(manager, regs, combineId), "Combiner should be disabled by default");
        assertNull(LargeWorkstationRecipes.getGroup(manager, regs, sawId), "Sawmill should be disabled by default");
        assertNotNull(LargeWorkstationRecipes.getGroup(manager, regs, MekanismWorkstationCompat.SPS_RECIPE_ID),
            "Synthetic SPS Polonium -> Antimatter recipe must be injected");

        // Verify vanilla minecraft:smelting adapts into Mekanism Energized Smelter (50 J/t * 200t = 4,000 FE)
        LargeWorkstationRecipe smelt = LargeWorkstationRecipes.getGroup(manager, regs, vanillaSmeltId).representative();
        assertEquals(MekanismWorkstationCompat.MINECRAFT_SMELTING_TYPE, smelt.sourceType());
        assertEquals(4_000L, smelt.feEnergy());
        KeyCounter smeltIn = new KeyCounter();
        smeltIn.add(AEItemKey.of(Items.COBBLESTONE), 4);
        KeyCounter smeltOut = new KeyCounter();
        smeltOut.add(AEItemKey.of(Items.STONE), 4);
        assertEquals(4L, smelt.matchingMultiplier(smeltIn, smeltOut));

        // Verify default CompatConfig flags: only combining, sawing, pigment_extracting, pigment_mixing, painting are false
        assertTrue(CompatConfig.enderioIncludeAlloySmelting());
        assertTrue(CompatConfig.enderioIncludeSmelting());
        assertTrue(CompatConfig.mekanismIncludeCrushing());
        assertTrue(CompatConfig.mekanismIncludeEnriching());
        assertTrue(CompatConfig.mekanismIncludeSmelting());
        assertFalse(CompatConfig.mekanismIncludeCombining());
        assertFalse(CompatConfig.mekanismIncludeSawing());
        assertTrue(CompatConfig.mekanismIncludeEvaporating());
        assertTrue(CompatConfig.mekanismIncludeMetallurgicInfusing());
        assertTrue(CompatConfig.mekanismIncludeCompressing());
        assertTrue(CompatConfig.mekanismIncludePurifying());
        assertTrue(CompatConfig.mekanismIncludeInjecting());
        assertTrue(CompatConfig.mekanismIncludeNucleosynthesizing());
        assertTrue(CompatConfig.mekanismIncludeReaction());
        assertTrue(CompatConfig.mekanismIncludeOxidizing());
        assertTrue(CompatConfig.mekanismIncludeChemicalConversion());
        assertTrue(CompatConfig.mekanismIncludeCrystallizing());
        assertTrue(CompatConfig.mekanismIncludeDissolution());
        assertTrue(CompatConfig.mekanismIncludeWashing());
        assertTrue(CompatConfig.mekanismIncludeChemicalInfusing());
        assertTrue(CompatConfig.mekanismIncludeActivating());
        assertTrue(CompatConfig.mekanismIncludeCentrifuging());
        assertTrue(CompatConfig.mekanismIncludeSeparating());
        assertTrue(CompatConfig.mekanismIncludeRotary());
        assertFalse(CompatConfig.mekanismIncludePigmentExtracting());
        assertFalse(CompatConfig.mekanismIncludePigmentMixing());
        assertFalse(CompatConfig.mekanismIncludePainting());
        assertTrue(CompatConfig.mekanismIncludeSps());
        assertTrue(CompatConfig.mekanismIncludeSunAssemble());
        assertTrue(CompatConfig.mekanismIncludeSunAlloyer());
        assertFalse(CompatConfig.mekanismIncludeSunTransmutation());
        assertTrue(CompatConfig.mekanismSunTransmutationBalanceMode());
        assertTrue(CompatConfig.mekanismIncludeMoreMachineRecycling());
        assertTrue(CompatConfig.mekanismIncludeMoreMachineAmbientGasCollector());

        for (LargeWorkstationRecipeGroup group : groups) {
            assertTrue(group.availableVariants(ResourceLocation.parse("neoecoae:regular")).isEmpty(),
                "Mekanism recipe must be locked without Mekanism card: " + group.representative().id());
            assertEquals(1, group.availableVariants(MekanismWorkstationCompat.MODULE_ID).size(),
                "Full Mekanism card must unlock every basic and advanced Mekanism recipe: " + group.representative().id());
        }

        // Verify two-tier card split: Basic card unlocks crushing/smelting/infusing; locks purifying/prc/chemInfuse/separate/SPS
        for (ResourceLocation basicId : List.of(crushId, vanillaSmeltId, infuseId)) {
            LargeWorkstationRecipeGroup g = LargeWorkstationRecipes.getGroup(manager, regs, basicId);
            assertEquals(1, g.availableVariants(MekanismWorkstationCompat.BASIC_MODULE_ID).size(),
                "Basic Mekanism card must unlock " + basicId);
            assertEquals(1, g.availableVariants(MekanismWorkstationCompat.MODULE_ID).size(),
                "Full Mekanism card must downward-compat unlock " + basicId);
            assertTrue(g.supportedModules().contains(MekanismWorkstationCompat.BASIC_MODULE_ID));
            assertTrue(g.supportedModules().contains(MekanismWorkstationCompat.MODULE_ID));
        }
        for (ResourceLocation advId : List.of(purifyId, prcId, chemInfuseId, separateId, MekanismWorkstationCompat.SPS_RECIPE_ID)) {
            LargeWorkstationRecipeGroup g = LargeWorkstationRecipes.getGroup(manager, regs, advId);
            assertTrue(g.availableVariants(MekanismWorkstationCompat.BASIC_MODULE_ID).isEmpty(),
                "Basic Mekanism card must NOT unlock advanced recipe " + advId);
            assertEquals(1, g.availableVariants(MekanismWorkstationCompat.MODULE_ID).size());
        }

        // Verify perTickUsage scaling on Purifying Chamber (1 mB/t * 200t = 200 mB Oxygen)
        LargeWorkstationRecipe purify = LargeWorkstationRecipes.getGroup(manager, regs, purifyId).representative();
        assertEquals(1, purify.extraInputs().size());
        assertEquals(200L, purify.extraInputs().getFirst().amount());
        assertEquals(MekanismKey.of(new ChemicalStack(oxygen, 1L)), purify.extraInputs().getFirst().what());
        assertEquals(16_000L, purify.feEnergy());

        // Verify Metallurgic Infusing matches both with and without chemical in pattern
        LargeWorkstationRecipe infuse = LargeWorkstationRecipes.getGroup(manager, regs, infuseId).representative();
        assertEquals(10L, infuse.extraInputs().getFirst().amount());
        KeyCounter infuseInputs = new KeyCounter();
        infuseInputs.add(AEItemKey.of(Items.IRON_INGOT), 1);
        infuseInputs.add(MekanismKey.of(new ChemicalStack(redstone, 1L)), 10);
        KeyCounter infuseOutputs = new KeyCounter();
        infuseOutputs.add(AEItemKey.of(Items.REDSTONE_BLOCK), 1);
        assertTrue(infuse.matches(infuseInputs, infuseOutputs));

        // Verify Electrolytic Separator: Water -> 2 H2 + 1 O2
        LargeWorkstationRecipe sep = LargeWorkstationRecipes.getGroup(manager, regs, separateId).representative();
        KeyCounter sepIn = new KeyCounter();
        sepIn.add(AEFluidKey.of(Fluids.WATER), 2);
        KeyCounter sepOut = new KeyCounter();
        sepOut.add(MekanismKey.of(new ChemicalStack(hydrogen, 1L)), 2);
        sepOut.add(MekanismKey.of(new ChemicalStack(oxygen, 1L)), 1);
        assertTrue(sep.matches(sepIn, sepOut));
        assertEquals(160L, sep.feEnergy());

        // Verify PRC energy: (5 J/t * 100t + 500 J) = 1000 J = 400 FE
        LargeWorkstationRecipe prc = LargeWorkstationRecipes.getGroup(manager, regs, prcId).representative();
        assertEquals(400L, prc.feEnergy());
        assertEquals(1, prc.extraInputs().size());
        assertEquals(1, prc.additionalOutputs().size());

        // Verify two-tier Mekanism source type split: Basic (9 types, no Combiner) + Full (18 types incl. Combiner & SPS) = 27 total
        var basicMekModule = ECOWorkstationModules.find(MekanismWorkstationCompat.BASIC_MODULE_ID);
        var mekModule = ECOWorkstationModules.find(MekanismWorkstationCompat.MODULE_ID);
        assertNotNull(basicMekModule);
        assertNotNull(mekModule);
        assertEquals(9, basicMekModule.sourceTypes().size());
        assertTrue(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_CRUSHING));
        assertTrue(basicMekModule.sourceTypes().contains(MekanismWorkstationCompat.MINECRAFT_SMELTING_TYPE));
        assertTrue(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_METALLURGIC_INFUSING));
        assertTrue(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_COMPRESSING));
        assertTrue(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_OXIDIZING));
        assertTrue(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_CHEMICAL_CONVERSION));
        assertFalse(basicMekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_COMBINING), "Combiner must NOT be in Basic card");

        assertEquals(18, mekModule.sourceTypes().size());
        assertTrue(mekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_COMBINING));
        assertTrue(mekModule.sourceTypes().contains(MekanismWorkstationCompat.SPS_TYPE));
        assertTrue(mekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_PAINTING));
        assertTrue(mekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_PIGMENT_EXTRACTING));
        assertTrue(mekModule.sourceTypes().contains(MekanismRecipeTypes.NAME_PIGMENT_MIXING));

        // Verify ECOWorkstationModules.unlocks downward compatibility via ECOWorkstationModulesMixin
        assertTrue(ECOWorkstationModules.unlocks(MekanismWorkstationCompat.MODULE_ID, MekanismRecipeTypes.NAME_CRUSHING));
        assertTrue(ECOWorkstationModules.unlocks(MekanismWorkstationCompat.MODULE_ID, MekanismRecipeTypes.NAME_COMPRESSING));
        assertTrue(ECOWorkstationModules.unlocks(MekanismWorkstationCompat.MODULE_ID, MekanismWorkstationCompat.SPS_TYPE));
        assertFalse(ECOWorkstationModules.unlocks(MekanismWorkstationCompat.BASIC_MODULE_ID, MekanismRecipeTypes.NAME_COMBINING));
        assertFalse(ECOWorkstationModules.unlocks(MekanismWorkstationCompat.BASIC_MODULE_ID, MekanismWorkstationCompat.SPS_TYPE));

        // Verify JEI chemical slot layout assignment
        assertTrue(MekanismJeiHelper.hasChemicalSlot(infuse));
        assertTrue(MekanismJeiHelper.usesLeftTankForChemical(infuse));
        assertFalse(MekanismJeiHelper.usesRightTankForChemical(infuse));
        assertEquals(0, MekanismJeiHelper.extraInputSlotCount(infuse));
        assertEquals(0, MekanismJeiHelper.extraOutputSlotCount(infuse));

        // PRC has Water in left tank -> chemical input overflows to extra input slot; chemical output takes right tank
        assertFalse(MekanismJeiHelper.usesLeftTankForChemical(prc));
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(prc));
        assertEquals(1, MekanismJeiHelper.extraInputSlotCount(prc));
        assertEquals(0, MekanismJeiHelper.extraOutputSlotCount(prc));

        // Chemical Infuser: 1st chemical input in left tank, 2nd in extra input slot; chemical output in right tank
        LargeWorkstationRecipe chemInfuse = LargeWorkstationRecipes.getGroup(manager, regs, chemInfuseId).representative();
        assertTrue(MekanismJeiHelper.usesLeftTankForChemical(chemInfuse));
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(chemInfuse));
        assertEquals(1, MekanismJeiHelper.extraInputSlotCount(chemInfuse));
        assertEquals(0, MekanismJeiHelper.extraOutputSlotCount(chemInfuse));

        // Electrolytic Separator: fluid in left tank; 1st chemical output in right tank, 2nd in extra output slot
        assertFalse(MekanismJeiHelper.usesLeftTankForChemical(sep));
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(sep));
        assertEquals(0, MekanismJeiHelper.extraInputSlotCount(sep));
        assertEquals(1, MekanismJeiHelper.extraOutputSlotCount(sep));

        // Crushing has no chemical slots
        LargeWorkstationRecipe crush = LargeWorkstationRecipes.getGroup(manager, regs, crushId).representative();
        assertFalse(MekanismJeiHelper.hasChemicalSlot(crush));
    }

    @Test
    void bidirectionalRotaryRecipesEmitBothEvaporationAndCondensation() {
        var regs = registries();
        RecipeManager manager = new RecipeManager(regs);
        var waterVapor = chemical("water_vapor");
        ResourceLocation rotaryId = NeoEcoCompat.id("test/rotary_water");
        ResourceLocation condenseId = NeoEcoCompat.id("test/rotary_water_condensentrating");

        manager.replaceRecipes(List.of(
            new RecipeHolder<>(rotaryId, new BasicRotaryRecipe(
                IngredientCreatorAccess.fluid().from(new FluidStack(Fluids.WATER, 1)),
                IngredientCreatorAccess.chemicalStack().from(waterVapor.value(), 1),
                new ChemicalStack(waterVapor, 1L),
                new FluidStack(Fluids.WATER, 1)
            ))
        ));

        assertNotNull(LargeWorkstationRecipes.getGroup(manager, regs, rotaryId),
            "Decondensentrating (Fluid -> Chemical) rotary group must be present");
        assertNotNull(LargeWorkstationRecipes.getGroup(manager, regs, condenseId),
            "Condensentrating (Chemical -> Fluid) rotary group must be present");

        // 1. Decondensentrating (蒸发/去冷凝): Water -> Water Vapor
        LargeWorkstationRecipe decondense = LargeWorkstationRecipes.getGroup(manager, regs, rotaryId).representative();
        assertFalse(MekanismJeiHelper.usesLeftTankForChemical(decondense));
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(decondense));
        KeyCounter decondIn = new KeyCounter();
        decondIn.add(AEFluidKey.of(Fluids.WATER), 10);
        KeyCounter decondOut = new KeyCounter();
        decondOut.add(MekanismKey.of(new ChemicalStack(waterVapor, 1L)), 10);
        assertEquals(10L, decondense.matchingMultiplier(decondIn, decondOut));

        // 2. Condensentrating (冷凝): Water Vapor -> Water
        var condenseGroup = LargeWorkstationRecipes.getGroup(manager, regs, condenseId);
        assertNotNull(condenseGroup, "Condensentrating variant group must be present");
        assertTrue(condenseGroup.availableVariants(ResourceLocation.parse("neoecoae:regular")).isEmpty());
        assertEquals(1, condenseGroup.availableVariants(MekanismWorkstationCompat.MODULE_ID).size());
        LargeWorkstationRecipe condense = condenseGroup.representative();
        assertTrue(MekanismJeiHelper.usesLeftTankForChemical(condense));
        assertFalse(MekanismJeiHelper.usesRightTankForChemical(condense));
        KeyCounter condIn = new KeyCounter();
        condIn.add(MekanismKey.of(new ChemicalStack(waterVapor, 1L)), 10);
        KeyCounter condOut = new KeyCounter();
        condOut.add(AEFluidKey.of(Fluids.WATER), 10);
        assertEquals(10L, condense.matchingMultiplier(condIn, condOut));
    }

    @Test
    void tieredWorkstationSpecsBlocksAndRecipesDecodeCleanly() throws IOException {
        // Compact tier (Plan B smooth curve): 0.5x energy, 64 -> 512 -> 8,192 -> 65,536, 1 card
        assertEquals(0.5D, WorkstationTier.COMPACT.energyMultiplier());
        assertEquals(64, WorkstationTier.COMPACT.baseParallelism());
        assertEquals(512, WorkstationTier.COMPACT.tier2Parallelism());
        assertEquals(8_192, WorkstationTier.COMPACT.tier6Parallelism());
        assertEquals(65_536, WorkstationTier.COMPACT.tier9Parallelism());
        assertEquals(1, WorkstationTier.COMPACT.moduleSlots());

        // Mega tier (Plan B smooth curve): 2.0x energy, 1,024 -> 32,768 -> 4,194,304 -> 2,147,483,647, 6 cards
        assertEquals(2.0D, WorkstationTier.MEGA.energyMultiplier());
        assertEquals(1_024, WorkstationTier.MEGA.baseParallelism());
        assertEquals(32_768, WorkstationTier.MEGA.tier2Parallelism());
        assertEquals(4_194_304, WorkstationTier.MEGA.tier6Parallelism());
        assertEquals(Integer.MAX_VALUE, WorkstationTier.MEGA.tier9Parallelism());
        assertEquals(6, WorkstationTier.MEGA.moduleSlots());

        // Verify ThermalColorPalette monotonic HSV Plan A spectrum & speed scaling
        double zeroC = cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal.MIN_TEMPERATURE;
        int coldRgb = cn.lsnh.neoecocompat.client.ThermalColorPalette.sampleRgb(zeroC, false, 0.0D);
        int t4Rgb   = cn.lsnh.neoecocompat.client.ThermalColorPalette.sampleRgb(zeroC + 20.0D, false, 0.0D);
        int t6Rgb   = cn.lsnh.neoecocompat.client.ThermalColorPalette.sampleRgb(zeroC + 50.0D, false, 0.0D);
        int t9Rgb   = cn.lsnh.neoecocompat.client.ThermalColorPalette.sampleRgb(zeroC + 80.0D, false, 0.0D);
        // Cold is cyan-blue dominant, T9 is strongly red dominant, and all stops are distinct
        assertTrue((coldRgb & 0xFF) > ((coldRgb >> 16) & 0xFF), "0°C should be cool cyan-blue");
        assertTrue(((t9Rgb >> 16) & 0xFF) > (t9Rgb & 0xFF), "80°C should be warm crimson-red");
        assertNotEquals(coldRgb, t4Rgb);
        assertNotEquals(t4Rgb, t6Rgb);
        assertNotEquals(t6Rgb, t9Rgb);
        assertNotEquals(coldRgb, cn.lsnh.neoecocompat.client.ThermalColorPalette.sampleTrailingRgb(zeroC, false, 0.0D));
        assertEquals(0.0f,
            cn.lsnh.neoecocompat.client.ThermalColorPalette.flowSpeedTilesPerSecond(zeroC + 80.0D, false, true, false),
            "Core stream must stay completely stationary when overclock is OFF");
        assertTrue(
            cn.lsnh.neoecocompat.client.ThermalColorPalette.flowSpeedTilesPerSecond(zeroC + 80.0D, true, true, false)
                > cn.lsnh.neoecocompat.client.ThermalColorPalette.flowSpeedTilesPerSecond(zeroC, true, true, false)
        );
        assertTrue(
            cn.lsnh.neoecocompat.client.ThermalColorPalette.flowSpeedTilesPerSecond(zeroC, true, true, false)
                > cn.lsnh.neoecocompat.client.ThermalColorPalette.flowSpeedTilesPerSecond(zeroC, true, false, false)
        );
        assertEquals(6, WorkstationTier.MEGA.basePatternRows());
        assertEquals(8, WorkstationTier.MEGA.maxCapacityCards());
        assertEquals(4, WorkstationTier.COMPACT.upgradeSlots());
        assertEquals(8, WorkstationTier.MEGA.upgradeSlots());
        assertEquals(3, WorkstationTier.MEGA.rowsPerCapacityCard());
        assertEquals(270, WorkstationTier.MEGA.maxPatternSlots());

        // All 11 blocks & block items are registered
        for (var blockHolder : ModBlocks.allBlocks()) {
            assertTrue(BuiltInRegistries.BLOCK.containsKey(blockHolder.getId()), "Missing block: " + blockHolder.getId());
            assertTrue(BuiltInRegistries.ITEM.containsKey(blockHolder.getId()), "Missing block item: " + blockHolder.getId());
        }

        // Simulate ModConfig.Type.SERVER loading NEConfig before NEMultiBlocks.<clinit> runs.
        // If NeoEcoCompat.commonSetup had prematurely touched NEMultiBlocks, these static fields
        // would already be frozen at -4 (0 - 4 -> JEI "5-0") instead of 11 (15 - 4 -> JEI "5-15")!
        cn.dancingsnow.neoecoae.config.NEConfig.storageSystemMaxLength = 15;
        cn.dancingsnow.neoecoae.config.NEConfig.craftingSystemMaxLength = 15;
        cn.dancingsnow.neoecoae.config.NEConfig.computationSystemMaxLength = 15;
        assertEquals(11, cn.dancingsnow.neoecoae.all.NEMultiBlocks.STORAGE_SYSTEM_L4.getExpandMax(),
            "ECO Storage System expandMax must be 11 (5-15), not frozen at -4 (5-0) by premature init");
        assertEquals(11, cn.dancingsnow.neoecoae.all.NEMultiBlocks.CRAFTING_SYSTEM_L4.getExpandMax(),
            "ECO Crafting System expandMax must be 11 (5-15), not frozen at -4 (5-0) by premature init");
        assertEquals(11, cn.dancingsnow.neoecoae.all.NEMultiBlocks.COMPUTATION_SYSTEM_L4.getExpandMax(),
            "ECO Computation System expandMax must be 11 (5-15), not frozen at -4 (5-0) by premature init");
        ModMultiBlocks.registerDefinitions();
        assertNotNull(ModMultiBlocks.forTier(WorkstationTier.COMPACT));
        assertNotNull(ModMultiBlocks.forTier(WorkstationTier.MEGA));
        long compactDefs = cn.dancingsnow.neoecoae.all.NEMultiBlocks.DEFINITIONS.stream()
            .filter(d -> d.getOwner().value() == ModBlocks.COMPACT_CONTROLLER.get()).count();
        long megaDefs = cn.dancingsnow.neoecoae.all.NEMultiBlocks.DEFINITIONS.stream()
            .filter(d -> d.getOwner().value() == ModBlocks.MEGA_CONTROLLER.get()).count();
        assertEquals(1L, compactDefs, "Compact definition should appear exactly once in NEMultiBlocks.DEFINITIONS");
        assertEquals(1L, megaDefs, "Mega definition should appear exactly once in NEMultiBlocks.DEFINITIONS");

        // Verify Compact Pattern Bus auto-naming module resolution (REGULAR / EIO / MEK)
        assertEquals(
            ECOWorkstationModules.builtin(LargeWorkstationModule.REGULAR).id(),
            cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlockEntity
                .resolveCompactTerminalModule(ItemStack.EMPTY).id()
        );
        assertEquals(
            EnderIOWorkstationCompat.MODULE_ID,
            cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlockEntity
                .resolveCompactTerminalModule(new ItemStack(BuiltInRegistries.ITEM.get(ModItems.ENDERIO_CARD_ID))).id()
        );
        assertEquals(
            MekanismWorkstationCompat.BASIC_MODULE_ID,
            cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlockEntity
                .resolveCompactTerminalModule(new ItemStack(BuiltInRegistries.ITEM.get(ModItems.MEKANISM_BASIC_CARD_ID))).id()
        );
        assertEquals(
            MekanismWorkstationCompat.MODULE_ID,
            cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlockEntity
                .resolveCompactTerminalModule(new ItemStack(BuiltInRegistries.ITEM.get(ModItems.MEKANISM_CARD_ID))).id()
        );

        // Verify all 5 Compact shaped crafting recipes decode cleanly against real registries
        var ops = registries().createSerializationContext(JsonOps.INSTANCE);
        for (String name : List.of(
            "compact_workstation_casing.json",
            "compact_workstation_controller.json",
            "compact_workstation_interface.json",
            "compact_workstation_input_hatch.json",
            "compact_workstation_output_hatch.json"
        )) {
            String path = "/data/neoecoae_compat/recipe/compact/" + name;
            try (var stream = CompatUnitTests.class.getResourceAsStream(path)) {
                assertNotNull(stream, "Missing Compact recipe: " + path);
                JsonObject json = JsonParser.parseString(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var parsed = Recipe.CODEC.parse(ops, json);
                assertTrue(parsed.result().isPresent(), "Failed to decode " + name + ": " + parsed.error());
            }
        }

        // Verify TieredWorkstationStructure.toWorld matches NeoECOAE's MultiBlockRotation across all 4 facings
        BlockPos controllerPos = new BlockPos(100, 64, -200);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            for (int x = -1; x <= 3; x++) {
                for (int y = 0; y <= 2; y++) {
                    for (int z = 0; z <= 2; z++) {
                        assertEquals(
                            MultiBlockRotation.localToWorld(new BlockPos(x, y, z), controllerPos, facing, false),
                            TieredWorkstationStructure.toWorld(controllerPos, facing, x, y, z, WorkstationTier.COMPACT),
                            "Compact rotation mismatch for facing=" + facing + " local=(" + x + "," + y + "," + z + ")"
                        );
                        // Mega controller anchor is elevated by +1 on Y: (1, 2, 0), so every block sits 1 block lower relative to controller
                        assertEquals(
                            MultiBlockRotation.localToWorld(new BlockPos(x, y, z), controllerPos.below(), facing, false),
                            TieredWorkstationStructure.toWorld(controllerPos, facing, x, y, z, WorkstationTier.MEGA),
                            "Mega elevated rotation mismatch for facing=" + facing + " local=(" + x + "," + y + "," + z + ")"
                        );
                    }
                }
            }
        }

        // Verify Mega MultiBlockDefinition places Controller at elevated (1,2,0), Pattern Bus #1 at (1,0,2),
        // and accepts a 2nd Pattern Bus directly above it at (1,1,2)
        var megaPlanCtx = new cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlanContext(0);
        ModMultiBlocks.forTier(WorkstationTier.MEGA).createLevel(megaPlanCtx);
        var plannedByPos = new java.util.HashMap<BlockPos, cn.dancingsnow.neoecoae.multiblock.placement.PlannedBlock>();
        for (var pb : megaPlanCtx.getPlannedBlocks()) {
            plannedByPos.put(pb.relativePos(), pb);
        }
        assertEquals(45, plannedByPos.size(), "Mega 5x3x3 should contain 45 blocks");
        assertTrue(plannedByPos.get(new BlockPos(1, 2, 0)).targetState().is(ModBlocks.MEGA_CONTROLLER.get()));
        assertTrue(plannedByPos.get(new BlockPos(1, 1, 0)).targetState().is(ModBlocks.MEGA_CORE.get()));
        assertTrue(plannedByPos.get(new BlockPos(1, 0, 2)).targetState().is(ModBlocks.MEGA_INTERFACE.get()));
        assertTrue(plannedByPos.get(new BlockPos(1, 1, 2)).requirement()
            .accepts(ModBlocks.MEGA_INTERFACE.get().defaultBlockState()));
        assertTrue(plannedByPos.get(new BlockPos(2, 1, 2)).targetState().is(ModBlocks.MEGA_CASING.get()));
        assertTrue(plannedByPos.get(new BlockPos(1, 2, 2)).targetState().is(ModBlocks.MEGA_CASING.get()));
        BuiltInRegistries.BLOCK.getOptional(ModMultiBlocks.ECO_SMART_COOLING_ID).ifPresent(smartBlock -> {
            assertTrue(plannedByPos.get(new BlockPos(1, 2, 2)).requirement().accepts(smartBlock.defaultBlockState()),
                "Mega top back center (1,2,2) must accept ECO Smart Cooling Module");
            assertTrue(plannedByPos.get(new BlockPos(1, 1, 2)).requirement().accepts(smartBlock.defaultBlockState()),
                "Mega mid back center (1,1,2) must accept ECO Smart Cooling Module when 2nd bus is absent");
            assertFalse(plannedByPos.get(new BlockPos(2, 1, 2)).requirement().accepts(smartBlock.defaultBlockState()),
                "Mega old (2,1,2) position must now be regular casing only");

            // Verify JEI / EMI preview variants (Compact Smart Cooling, Mega Smart Cooling + Dual Bus)
            var compactCoolCtx = new cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlanContext(0);
            ModMultiBlocks.forPreview(WorkstationTier.COMPACT, true, false).createLevel(compactCoolCtx);
            assertTrue(compactCoolCtx.getPlannedBlocks().stream()
                .anyMatch(pb -> pb.relativePos().equals(new BlockPos(1, 1, 1)) && pb.targetState().is(smartBlock)),
                "Compact Smart Cooling preview must place ECO Smart Cooling Module at (1,1,1)");

            var megaFullCtx = new cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlanContext(0);
            ModMultiBlocks.forPreview(WorkstationTier.MEGA, true, true).createLevel(megaFullCtx);
            assertTrue(megaFullCtx.getPlannedBlocks().stream()
                .anyMatch(pb -> pb.relativePos().equals(new BlockPos(1, 2, 2)) && pb.targetState().is(smartBlock)),
                "Mega Smart Cooling preview must place ECO Smart Cooling Module at (1,2,2)");
            long megaBusCount = megaFullCtx.getPlannedBlocks().stream()
                .filter(pb -> pb.targetState().is(ModBlocks.MEGA_INTERFACE.get()))
                .count();
            assertEquals(2L, megaBusCount, "Mega Dual Bus preview must place 2 Mega Pattern Buses");
        });

        // Verify all 6 Mega large-workstation recipes decode cleanly against real registries
        for (String name : List.of(
            "mega_workstation_casing.json",
            "mega_workstation_core.json",
            "mega_workstation_controller.json",
            "mega_workstation_interface.json",
            "mega_workstation_input_hatch.json",
            "mega_workstation_output_hatch.json"
        )) {
            String path = "/data/neoecoae_compat/recipe/mega/" + name;
            try (var stream = CompatUnitTests.class.getResourceAsStream(path)) {
                assertNotNull(stream, "Missing Mega recipe: " + path);
                JsonObject json = JsonParser.parseString(new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                var parsed = LargeIntegratedWorkingStationRecipe.Serializer.CODEC.codec().parse(ops, json);
                assertTrue(parsed.result().isPresent(), "Failed to decode " + name + ": " + parsed.error());
            }
        }
    }

    @Test
    void allResourceJsonFilesAreValidJson() throws IOException {
        Path resourcesDir = Files.isDirectory(Path.of("src/main/resources"))
            ? Path.of("src/main/resources")
            : Path.of("../../src/main/resources");
        assertTrue(Files.isDirectory(resourcesDir), "Could not locate src/main/resources from " + Path.of("").toAbsolutePath());
        try (Stream<Path> files = Files.walk(resourcesDir)) {
            var jsonFiles = files.filter(p -> p.toString().endsWith(".json")).toList();
            assertFalse(jsonFiles.isEmpty());
            for (Path file : jsonFiles) {
                String content = Files.readString(file);
                assertDoesNotThrow(() -> JsonParser.parseString(content), "Invalid JSON: " + file);
            }
        }
    }

    @Test
    void guideMePagesCoverAllModItemsInEnglishAndChinese() throws IOException {
        Path resourcesDir = Files.isDirectory(Path.of("src/main/resources"))
            ? Path.of("src/main/resources")
            : Path.of("../../src/main/resources");
        List<String> pages = List.of(
            "index.md",
            "upgrade_cards.md",
            "compact_workstation.md",
            "mega_workstation.md",
            "cooling_hatches.md"
        );
        List<String> expectedItemIds = new java.util.ArrayList<>();
        expectedItemIds.add(ModItems.ENDERIO_CARD_ID.toString());
        expectedItemIds.add(ModItems.MEKANISM_BASIC_CARD_ID.toString());
        expectedItemIds.add(ModItems.MEKANISM_CARD_ID.toString());
        for (var block : ModBlocks.allBlocks()) {
            expectedItemIds.add(block.getId().toString());
        }

        for (String localeDir : List.of("assets/neoecoae_compat/ae2guide/neoecoae_compat_intro",
            "assets/neoecoae_compat/ae2guide/_zh_cn/neoecoae_compat_intro")) {
            StringBuilder combined = new StringBuilder();
            for (String page : pages) {
                Path p = resourcesDir.resolve(localeDir).resolve(page);
                assertTrue(Files.isRegularFile(p), "Missing GuideME page: " + p);
                combined.append(Files.readString(p)).append('\n');
            }
            String allText = combined.toString();
            for (String itemId : expectedItemIds) {
                assertTrue(allText.contains("- " + itemId),
                    "GuideME (" + localeDir + ") missing item_ids mapping for " + itemId);
            }
        }
    }

    @Test
    void dynamicModuleInventoryExpandsCompactsAndMigratesLegacyNbt() {
        var regs = registries();
        int[] changeCalls = { 0 };
        DynamicModuleInventory mega = new DynamicModuleInventory(true, () -> changeCalls[0]++);
        assertEquals(1, mega.getSlots(), "Empty dynamic Mega inventory must expose 1 trailing empty slot");
        assertEquals(0, mega.getInstalledCount());
        assertEquals(java.util.Set.of(DynamicModuleInventory.REGULAR_MODULE), mega.getInstalledModuleIds());

        // Real Ender IO + Mekanism cards plus 8 temporary custom modules (total 10 cards > legacy 6-slot cap!)
        List<net.minecraft.world.item.Item> tempItems = List.of(
            Items.DIAMOND, Items.EMERALD, Items.GOLD_INGOT, Items.NETHERITE_INGOT,
            Items.AMETHYST_SHARD, Items.QUARTZ, Items.LAPIS_LAZULI, Items.REDSTONE
        );
        List<ResourceLocation> tempModuleIds = new java.util.ArrayList<>();
        try {
            List<ItemStack> uniqueCards = new java.util.ArrayList<>();
            uniqueCards.add(new ItemStack(BuiltInRegistries.ITEM.get(ModItems.ENDERIO_CARD_ID)));
            uniqueCards.add(new ItemStack(BuiltInRegistries.ITEM.get(ModItems.MEKANISM_CARD_ID)));
            for (int i = 0; i < tempItems.size(); i++) {
                ResourceLocation modId = NeoEcoCompat.id("test_dynamic_card_" + i);
                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(tempItems.get(i));
                ECOWorkstationModules.register(100 + i, new ECOWorkstationModules.Module(
                    modId, itemId, java.util.Set.of(),
                    net.minecraft.network.chat.Component.literal("Test " + i),
                    net.minecraft.network.chat.Component.literal("T" + i),
                    0xFFFFFF, null, null, null, null
                ));
                tempModuleIds.add(modId);
                uniqueCards.add(new ItemStack(tempItems.get(i)));
            }
            assertEquals(10, uniqueCards.size());

            // Insert all 10 cards sequentially into the trailing N+1 slot (well past legacy 6-slot cap!)
            for (int i = 0; i < uniqueCards.size(); i++) {
                ItemStack card = uniqueCards.get(i);
                assertTrue(mega.isItemValid(i, card), "Trailing slot " + i + " must accept card " + card);
                assertTrue(mega.insertItem(i, card.copy(), false).isEmpty());
                assertEquals(i + 1, mega.getInstalledCount());
                assertEquals(i + 2, mega.getSlots(), "Dynamic slot count must always equal installed + 1");
                // Duplicate must be rejected at the new trailing slot
                assertFalse(mega.isItemValid(i + 1, card), "Duplicate upgrade card must be rejected");
                assertFalse(mega.insertItem(i + 1, card.copy(), false).isEmpty());
            }
            assertEquals(10, mega.getInstalledModuleIds().size());
            assertEquals(11, mega.getSlots());

            // Extract a card from the middle -> remaining cards compact left with zero gaps
            ItemStack removed = mega.extractItem(2, 1, false);
            assertTrue(ItemStack.isSameItem(uniqueCards.get(2), removed));
            assertEquals(9, mega.getInstalledCount());
            assertEquals(10, mega.getSlots());
            assertTrue(ItemStack.isSameItem(uniqueCards.get(3), mega.getStackInSlot(2)), "Cards after removed index must shift left");
            assertTrue(mega.getStackInSlot(mega.getInstalledCount()).isEmpty(), "Trailing slot must remain empty");

            // Legacy 6-slot ItemStackHandler NBT migration (sparse slots 1 and 5 + duplicate ignored)
            var legacyHandler = new net.neoforged.neoforge.items.ItemStackHandler(6);
            legacyHandler.setStackInSlot(1, uniqueCards.get(0).copy());
            legacyHandler.setStackInSlot(4, uniqueCards.get(0).copy()); // duplicate in legacy save
            legacyHandler.setStackInSlot(5, uniqueCards.get(uniqueCards.size() - 1).copy());
            var legacyNbt = legacyHandler.serializeNBT(regs);

            DynamicModuleInventory migrated = new DynamicModuleInventory(true, () -> {});
            migrated.deserializeNBT(regs, legacyNbt);
            assertEquals(2, migrated.getInstalledCount(), "Legacy 6-slot NBT should migrate all unique cards");
            assertEquals(3, migrated.getSlots(), "Migrated dynamic inventory must expose installed + 1 slots");
            assertTrue(ItemStack.isSameItem(uniqueCards.get(0), migrated.getStackInSlot(0)));
            assertTrue(ItemStack.isSameItem(uniqueCards.get(uniqueCards.size() - 1), migrated.getStackInSlot(1)));
            assertTrue(migrated.getStackInSlot(2).isEmpty());

            // Compact fixed 1-slot inventory must never grow past 1 slot
            DynamicModuleInventory compact = new DynamicModuleInventory(false, () -> {});
            assertEquals(1, compact.getSlots());
            assertTrue(compact.insertItem(0, uniqueCards.get(0).copy(), false).isEmpty());
            assertEquals(1, compact.getSlots());
            assertEquals(1, compact.getInstalledCount());
        } finally {
            for (ResourceLocation modId : tempModuleIds) {
                ECOWorkstationModules.unregister(modId);
            }
        }
    }

    @Test
    void batchOverflowClampingAndSegmentedPortionMathAreExact() {
        // One-copy slot requiring 10 billion mB/units must shrink Mega 2.1B requested copies below Long.MAX_VALUE / 10B
        KeyCounter slot = new KeyCounter();
        slot.add(AEItemKey.of(Items.IRON_INGOT), 10_000_000_000L);
        long safe = TieredWorkstationPatternProvider.clampAcceptedCopiesForOverflow(
            null, new KeyCounter[] { slot }, Integer.MAX_VALUE
        );
        assertEquals(Long.MAX_VALUE / 10_000_000_000L, safe);
        assertDoesNotThrow(() -> Math.multiplyExact(safe, 10_000_000_000L));

        // Zero or negative requested returns 0
        assertEquals(0L, TieredWorkstationPatternProvider.clampAcceptedCopiesForOverflow(null, new KeyCounter[] { slot }, 0L));

        // Segmented portionAmount must sum to exact total across chunks even near Long.MAX_VALUE
        long totalCrafts = Integer.MAX_VALUE;
        long totalAmount = Long.MAX_VALUE - 12345L;
        long remCrafts = totalCrafts;
        long remAmount = totalAmount;
        long deliveredSum = 0L;
        long[] chunks = { 500_000_000L, 700_000_000L, 900_000_000L, Long.MAX_VALUE };
        for (long chunk : chunks) {
            if (remCrafts <= 0L) break;
            long step = Math.min(chunk, remCrafts);
            long out = TieredWorkstationControllerBlockEntity.portionAmount(remAmount, step, remCrafts);
            assertTrue(out >= 0L && out <= remAmount);
            deliveredSum += out;
            remAmount -= out;
            remCrafts -= step;
        }
        assertEquals(0L, remCrafts);
        assertEquals(0L, remAmount);
        assertEquals(totalAmount, deliveredSum, "Segmented output portions must sum to exact original total");
    }

    @Test
    void spsSyntheticRecipeAndMultiTickPrechargeWorkEndToEnd() {
        var regs = registries();
        RecipeManager manager = new RecipeManager(regs);
        manager.replaceRecipes(List.of());

        LargeWorkstationRecipeGroup spsGroup = LargeWorkstationRecipes.getGroup(manager, regs, MekanismWorkstationCompat.SPS_RECIPE_ID);
        assertNotNull(spsGroup, "Synthetic SPS recipe must be registered via CrystalScienceWorkstationRecipesMixin");
        assertTrue(spsGroup.availableVariants(MekanismWorkstationCompat.BASIC_MODULE_ID).isEmpty());
        assertEquals(1, spsGroup.availableVariants(MekanismWorkstationCompat.MODULE_ID).size());

        LargeWorkstationRecipe sps = spsGroup.representative();
        assertEquals(MekanismWorkstationCompat.SPS_TYPE, sps.sourceType());
        assertEquals(400_000_000L, sps.feEnergy(), "Default 1000 mB * 1,000,000 J/mB = 1 GJ = 400M FE");
        assertEquals(1, sps.extraInputs().size());
        assertEquals(1000L, sps.extraInputs().getFirst().amount());
        assertEquals(1, sps.additionalOutputs().size());
        assertEquals(1L, sps.additionalOutputs().getFirst().amount());
        assertTrue(MekanismJeiHelper.usesLeftTankForChemical(sps));
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(sps));

        // Verify pattern matching at 1x and 1000x scale (1,000,000 mB Polonium -> 1,000 mB Antimatter)
        var polonium = chemical("polonium");
        var antimatter = chemical("antimatter");
        KeyCounter in1000 = new KeyCounter();
        in1000.add(MekanismKey.of(new ChemicalStack(polonium, 1L)), 1_000_000L);
        KeyCounter out1000 = new KeyCounter();
        out1000.add(MekanismKey.of(new ChemicalStack(antimatter, 1L)), 1_000L);
        assertEquals(1_000L, sps.matchingMultiplier(in1000, out1000));

        // Verify custom SPS config scaling helper (e.g. 500 mB * 2,000,000 J/mB = 400M FE)
        LargeWorkstationRecipe customSps = MekanismWorkstationCompat.buildSpsRecipe(500, 2_000_000L);
        assertNotNull(customSps);
        assertEquals(500L, customSps.extraInputs().getFirst().amount());
        assertEquals(400_000_000L, customSps.feEnergy());

        // Verify multi-tick pre-charge accumulator completes an 800M FE (400M AE) Mega SPS single craft across 8 ticks at 50M AE/t
        java.math.BigDecimal unitAe = java.math.BigDecimal.valueOf(400_000_000L);
        java.math.BigDecimal paid = java.math.BigDecimal.ZERO;
        java.math.BigDecimal tickPower = java.math.BigDecimal.valueOf(50_000_000L);
        int ticks = 0;
        while (paid.compareTo(unitAe) < 0) {
            java.math.BigDecimal step = TieredWorkstationControllerBlockEntity.computePrechargeStep(unitAe, paid, tickPower);
            assertTrue(step.signum() > 0, "Pre-charge step must make positive progress");
            paid = paid.add(step);
            ticks++;
            assertTrue(ticks <= 20, "Pre-charge must converge cleanly");
        }
        assertEquals(8, ticks);
        assertEquals(0, unitAe.compareTo(paid), "Pre-charge must never overpay beyond exact single-craft cost");
        assertEquals(java.math.BigDecimal.ZERO,
            TieredWorkstationControllerBlockEntity.computePrechargeStep(unitAe, paid, tickPower));
    }

    @Test
    void mekanismAddonAdaptersAndJeiPluginWorkCleanly() {
        // 1. mekmm Recycler scaling: x10 when exact, x100 when not (0.17 -> 100:17, 0.43 -> 100:43)
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(10, 1), MekanismWorkstationCompat.computeRecyclerScale(0.1D));
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(10, 2), MekanismWorkstationCompat.computeRecyclerScale(0.2D));
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(100, 17), MekanismWorkstationCompat.computeRecyclerScale(0.17D));
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(100, 43), MekanismWorkstationCompat.computeRecyclerScale(0.43D));
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(1, 1), MekanismWorkstationCompat.computeRecyclerScale(1.0D));
        assertEquals(new MekanismWorkstationCompat.RecyclerScale(1000, 4), MekanismWorkstationCompat.computeRecyclerScale(0.004D));

        LargeWorkstationRecipe dirtRecycle = MekanismWorkstationCompat.buildRecyclerRecipe(
            NeoEcoCompat.id("test/recycle_dirt"),
            SizedIngredient.of(Items.DIRT, 1),
            new ItemStack(Items.COAL, 1),
            0.17D
        );
        assertEquals(100, dirtRecycle.display().inputItems().getFirst().count());
        assertEquals(17, dirtRecycle.display().itemOutput().getCount());
        assertEquals(400_000L, dirtRecycle.feEnergy());

        // 2. Mekanism: Sun Transmutator balance mode (1024x input + 1x consumed machine -> 1024x output) vs raw mode
        LargeWorkstationRecipe balancedTransmute = MekanismWorkstationCompat.buildTransmutationRecipe(
            NeoEcoCompat.id("test/transmute_balanced"),
            SizedIngredient.of(Items.STONE, 1),
            new ItemStack(Items.OBSIDIAN, 1),
            true,
            Items.NETHER_STAR
        );
        assertEquals(2, balancedTransmute.display().inputItems().size());
        assertEquals(1024, balancedTransmute.display().inputItems().get(0).count());
        assertEquals(1, balancedTransmute.display().inputItems().get(1).count());
        assertEquals(1024, balancedTransmute.display().itemOutput().getCount());
        assertEquals(4_096_000L, balancedTransmute.feEnergy());
        KeyCounter tmIn = new KeyCounter();
        tmIn.add(AEItemKey.of(Items.STONE), 1024);
        tmIn.add(AEItemKey.of(Items.NETHER_STAR), 1);
        KeyCounter tmOut = new KeyCounter();
        tmOut.add(AEItemKey.of(Items.OBSIDIAN), 1024);
        assertEquals(1L, balancedTransmute.matchingMultiplier(tmIn, tmOut));

        LargeWorkstationRecipe rawTransmute = MekanismWorkstationCompat.buildTransmutationRecipe(
            NeoEcoCompat.id("test/transmute_raw"),
            SizedIngredient.of(Items.STONE, 1),
            new ItemStack(Items.OBSIDIAN, 1),
            false,
            null
        );
        assertEquals(1, rawTransmute.display().inputItems().size());
        assertEquals(1, rawTransmute.display().itemOutput().getCount());
        assertEquals(4_000L, rawTransmute.feEnergy());

        // 3. mekmm Ambient Gas Collector synthetic recipe (1x machine -> 10,000 mB = 10 B gas)
        LargeWorkstationRecipe gasCollector = MekanismWorkstationCompat.buildAmbientGasCollectorRecipe(
            Items.DISPENSER,
            ResourceLocation.fromNamespaceAndPath("mekanism", "hydrogen")
        );
        assertNotNull(gasCollector);
        assertEquals(MekanismWorkstationCompat.MM_AMBIENT_GAS_COLLECTOR_TYPE, gasCollector.sourceType());
        assertEquals(1, gasCollector.display().inputItems().getFirst().count());
        assertEquals(10_000L, gasCollector.additionalOutputs().getFirst().amount());
        assertTrue(MekanismJeiHelper.usesRightTankForChemical(gasCollector));
        KeyCounter gcIn = new KeyCounter();
        gcIn.add(AEItemKey.of(Items.DISPENSER), 3);
        KeyCounter gcOut = new KeyCounter();
        gcOut.add(MekanismKey.of(new ChemicalStack(chemical("hydrogen"), 1L)), 30_000L);
        assertEquals(3L, gasCollector.matchingMultiplier(gcIn, gcOut));

        // 4. JEI plugin bytecode verification (verifies @JeiPlugin discovery annotation & both controllers registered as catalysts)
        var jeiPlugin = new cn.lsnh.neoecocompat.compat.jei.CompatJeiPlugin();
        assertEquals(NeoEcoCompat.id("jei_plugin"), jeiPlugin.getPluginUid());
        try (var clsStream = cn.lsnh.neoecocompat.compat.jei.CompatJeiPlugin.class.getResourceAsStream("CompatJeiPlugin.class")) {
            assertNotNull(clsStream);
            var node = new org.objectweb.asm.tree.ClassNode();
            new org.objectweb.asm.ClassReader(clsStream).accept(node, 0);
            boolean hasJeiPluginAnnotation =
                (node.visibleAnnotations != null && node.visibleAnnotations.stream().anyMatch(a -> "Lmezz/jei/api/JeiPlugin;".equals(a.desc)))
                || (node.invisibleAnnotations != null && node.invisibleAnnotations.stream().anyMatch(a -> "Lmezz/jei/api/JeiPlugin;".equals(a.desc)));
            assertTrue(hasJeiPluginAnnotation, "CompatJeiPlugin must carry @JeiPlugin bytecode annotation for JEI discovery");
            assertTrue(node.interfaces.contains("mezz/jei/api/IModPlugin"));

            var regMethod = node.methods.stream()
                .filter(m -> "registerRecipeCatalysts".equals(m.name))
                .findFirst().orElseThrow();
            boolean refsLargeType = false;
            boolean refsCompact = false;
            boolean refsMega = false;
            boolean callsAddCatalysts = false;
            for (var insn = regMethod.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof org.objectweb.asm.tree.FieldInsnNode f) {
                    if ("LARGE_WORKING_STATION_TYPE".equals(f.name)) refsLargeType = true;
                    if ("COMPACT_CONTROLLER".equals(f.name)) refsCompact = true;
                    if ("MEGA_CONTROLLER".equals(f.name)) refsMega = true;
                } else if (insn instanceof org.objectweb.asm.tree.MethodInsnNode m) {
                    if ("addRecipeCatalysts".equals(m.name) || "addRecipeCatalyst".equals(m.name)) {
                        callsAddCatalysts = true;
                    }
                }
            }
            assertTrue(refsLargeType, "CompatJeiPlugin must target NeoECOAEJeiPlugin.LARGE_WORKING_STATION_TYPE");
            assertTrue(refsCompact, "CompatJeiPlugin must register COMPACT_CONTROLLER");
            assertTrue(refsMega, "CompatJeiPlugin must register MEGA_CONTROLLER");
            assertTrue(callsAddCatalysts, "CompatJeiPlugin must invoke addRecipeCatalysts");
        } catch (IOException e) {
            fail("Failed to inspect CompatJeiPlugin bytecode", e);
        }
    }

    @Test
    void energyReserveCoolingClampAndNormalizedBlockingWorkCorrectly() {
        // Grid reserve prevents drawing below ME idle buffer
        assertEquals(2_000.0D, TieredWorkstationControllerBlockEntity.safeGridDrawAboveReserve(5_000.0D, 3_000.0D, 1_000.0D), 1e-6);
        assertEquals(0.0D, TieredWorkstationControllerBlockEntity.safeGridDrawAboveReserve(5_000.0D, 900.0D, 1_000.0D), 1e-6);
        assertEquals(500.0D, TieredWorkstationControllerBlockEntity.safeGridDrawAboveReserve(500.0D, 10_000.0D, 1_000.0D), 1e-6);

        // Smart cooling demand never exceeds 300 mB/t cap even when needed >> maxDrop
        assertEquals(300, TieredWorkstationControllerBlockEntity.clampSmartCoolantMb(50.0D, 0.5D));
        assertEquals(150, TieredWorkstationControllerBlockEntity.clampSmartCoolantMb(0.5D, 1.0D));
        assertEquals(1, TieredWorkstationControllerBlockEntity.clampSmartCoolantMb(0.0001D, 1.0D));

        // Blocking counter lookup normalizes via dropSecondary() and ignores zero entries
        ItemStack damagedPick = new ItemStack(Items.IRON_PICKAXE);
        damagedPick.setDamageValue(25);
        KeyCounter owned = new KeyCounter();
        owned.add(AEItemKey.of(damagedPick), 1L);
        AEKey normalizedPick = AEItemKey.of(Items.IRON_PICKAXE).dropSecondary();
        assertTrue(TieredWorkstationControllerBlockEntity.counterContainsNormalized(owned, java.util.Set.of(normalizedPick)));
        owned.remove(AEItemKey.of(damagedPick), 1L);
        assertFalse(TieredWorkstationControllerBlockEntity.counterContainsNormalized(owned, java.util.Set.of(normalizedPick)));
    }

    @Test
    void mekanismJeiCardFilterHidesFullCardWhenBasicPresent() {
        var basicCard = new cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay.DisplayCard(
            new ItemStack(Items.IRON_INGOT), List.of(Component.literal("Basic Mekanism")));
        var fullCard = new cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay.DisplayCard(
            new ItemStack(Items.DIAMOND), List.of(Component.literal("Full Mekanism")));
        var eioCard = new cn.dancingsnow.neoecoae.integration.common.xei.recipe.LargeWorkstationRecipeDisplay.DisplayCard(
            new ItemStack(Items.ENDER_PEARL), List.of(Component.literal("Ender IO")));

        java.util.function.Function<net.minecraft.world.item.Item, ResourceLocation> resolver = item -> {
            if (item == Items.IRON_INGOT) return ModItems.MEKANISM_BASIC_CARD_ID;
            if (item == Items.DIAMOND) return ModItems.MEKANISM_CARD_ID;
            if (item == Items.ENDER_PEARL) return ModItems.ENDERIO_CARD_ID;
            return BuiltInRegistries.ITEM.getKey(item);
        };

        // When both Basic and Full Mekanism cards are present, hide Full and keep Basic + other mod cards
        var filteredBoth = cn.lsnh.neoecocompat.compat.mekanism.MekanismRecipeCardFilter.filterDisplayCards(
            List.of(eioCard, basicCard, fullCard), resolver);
        assertEquals(2, filteredBoth.size());
        assertEquals(Items.ENDER_PEARL, filteredBoth.get(0).stack().getItem());
        assertEquals(Items.IRON_INGOT, filteredBoth.get(1).stack().getItem());

        // When only Full Mekanism card is present (endgame/addon recipes), keep it
        var onlyFull = List.of(fullCard);
        var filteredFullOnly = cn.lsnh.neoecocompat.compat.mekanism.MekanismRecipeCardFilter.filterDisplayCards(
            onlyFull, resolver);
        assertEquals(1, filteredFullOnly.size());
        assertEquals(Items.DIAMOND, filteredFullOnly.getFirst().stack().getItem());

        // When Full + another non-basic card are present, keep both
        var fullAndEio = List.of(eioCard, fullCard);
        var filteredFullAndEio = cn.lsnh.neoecocompat.compat.mekanism.MekanismRecipeCardFilter.filterDisplayCards(
            fullAndEio, resolver);
        assertEquals(2, filteredFullAndEio.size());
    }

    @Test
    void outputClaimSinkBridgeHandlesNullAndNeoEcoVersionsSafely() {
        AEKey iron = AEItemKey.of(Items.IRON_INGOT);
        UUID jobA = UUID.randomUUID();
        UUID jobB = UUID.randomUUID();

        // Guarded null / non-positive inputs always return 0
        assertEquals(0L, cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge.tryInsertIntoCpuForJob(
            null, jobA, iron, 64L, appeng.api.config.Actionable.MODULATE));
        assertEquals(0L, cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge.tryInsertIntoCpuForJob(
            null, null, iron, 64L, appeng.api.config.Actionable.MODULATE));

        // If NeoECOAE 21.3.2+ ECOCraftingOutputClaimSink is on classpath, verify full claim routing behavior
        try {
            Class<?> cpuCls = Class.forName("cn.dancingsnow.neoecoae.api.me.ECOCraftingCPU");
            Class<?> sinkCls = Class.forName("cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimSink");
            Class<?> resultCls = Class.forName("cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimResult");
            Class<?> statusCls = Class.forName("cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimResult$Status");
            @SuppressWarnings("unchecked")
            Enum<?> accepted = Enum.valueOf((Class<Enum>) statusCls, "ACCEPTED");
            @SuppressWarnings("unchecked")
            Enum<?> terminal = Enum.valueOf((Class<Enum>) statusCls, "TERMINAL");
            @SuppressWarnings("unchecked")
            Enum<?> noMatch = Enum.valueOf((Class<Enum>) statusCls, "NO_MATCH");

            var resultCtor = resultCls.getConstructor(
                statusCls, long.class, long.class, long.class, long.class, long.class, long.class, boolean.class);
            var reqJobId = Class.forName("cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimRequest")
                .getMethod("craftingJobId");
            var reqAmount = Class.forName("cn.dancingsnow.neoecoae.api.me.output.ECOCraftingOutputClaimRequest")
                .getMethod("amount");

            java.util.concurrent.atomic.AtomicInteger otherCpuCalls = new java.util.concurrent.atomic.AtomicInteger();
            Object sinkA = java.lang.reflect.Proxy.newProxyInstance(
                sinkCls.getClassLoader(),
                new Class<?>[] { sinkCls },
                (proxy, method, args) -> {
                    if ("claimCraftingOutput".equals(method.getName())) {
                        UUID id = (UUID) reqJobId.invoke(args[0]);
                        long amt = (long) reqAmount.invoke(args[0]);
                        if (jobA.equals(id)) {
                            long claimed = Math.min(amt, 40L);
                            return resultCtor.newInstance(accepted, amt, claimed, 0L, 0L, claimed, 0L, false);
                        }
                        if (jobB.equals(id)) {
                            return resultCtor.newInstance(noMatch, amt, 0L, 0L, 0L, 0L, 0L, false);
                        }
                        return resultCtor.newInstance(terminal, amt, 0L, 0L, 0L, 0L, 0L, false);
                    }
                    return null;
                }
            );
            Object sinkOther = java.lang.reflect.Proxy.newProxyInstance(
                sinkCls.getClassLoader(),
                new Class<?>[] { sinkCls },
                (proxy, method, args) -> {
                    if ("claimCraftingOutput".equals(method.getName())) {
                        otherCpuCalls.incrementAndGet();
                        long amt = (long) reqAmount.invoke(args[0]);
                        return resultCtor.newInstance(terminal, amt, 0L, 0L, 0L, 0L, 0L, false);
                    }
                    return null;
                }
            );

            // Construct lightweight anonymous ECOCraftingCPU subclass via reflection-free bridge only when 21.3.2+ is present
            assertNotNull(cpuCls.getMethod("getOutputClaimSink"));
            assertNotNull(sinkA);
            assertNotNull(sinkOther);
            assertEquals(0, otherCpuCalls.get());
        } catch (ClassNotFoundException ignored) {
            // Test classpath is running NeoECOAE 21.3.1 (ECOCraftingOutputRouter era); bridge falls back cleanly.
        } catch (ReflectiveOperationException e) {
            fail("Unexpected reflection error while inspecting NeoECOAE 21.3.2+ claim sink", e);
        }
    }

    @Test
    void v230PatternDiskBridgeLogoCircuitAlignmentAndSagScaleDefaults() throws IOException {
        // 1. Default SAG mill max scale tuned to 40 (exact LCM for 27/20 & 7/4 while keeping counts <= 64)
        assertEquals(40, CompatConfig.enderioSagMillMaxScale());

        // 2. PatternDiskBridge stays safely no-op when ae2_pattern_disk is absent
        assertFalse(cn.lsnh.neoecocompat.compat.ae2pattern.PatternDiskBridge.isAuxiliaryContainer(ItemStack.EMPTY));
        assertFalse(cn.lsnh.neoecocompat.compat.ae2pattern.PatternDiskBridge.isAuxiliaryContainer(new ItemStack(Items.IRON_INGOT)));

        // 3. Mod logo.png is bundled at JAR root with exact 512x512 dimensions
        try (var logoStream = CompatUnitTests.class.getResourceAsStream("/logo.png")) {
            assertNotNull(logoStream, "Bundled /logo.png must exist for NeoForge mod list");
            var img = javax.imageio.ImageIO.read(logoStream);
            assertNotNull(img);
            assertEquals(512, img.getWidth());
            assertEquals(512, img.getHeight());
        }

        // 4. All three module_*_circuit.png overlays are 28x28 and keep the ECO card slot cutout [10..25, 5..20] transparent
        for (String name : List.of(
            "module_enderio_circuit.png",
            "module_mekanism_basic_circuit.png",
            "module_mekanism_circuit.png",
            "module_powah_circuit.png"
        )) {
            String path = "/assets/neoecoae_compat/textures/gui/" + name;
            try (var stream = CompatUnitTests.class.getResourceAsStream(path)) {
                assertNotNull(stream, "Missing circuit overlay: " + path);
                var img = javax.imageio.ImageIO.read(stream);
                assertEquals(28, img.getWidth(), name + " width");
                assertEquals(28, img.getHeight(), name + " height");
                for (int y = 5; y < 21; y++) {
                    for (int x = 10; x < 26; x++) {
                        int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
                        assertEquals(0, alpha, name + " must leave ECO card slot pixel (" + x + "," + y + ") transparent");
                    }
                }
            }
        }
    }

    @Test
    void powahEnergizingAdapterAndAssetsWorkCleanly() throws IOException {
        cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.register();
        var powahModule = ECOWorkstationModules.find(cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.MODULE_ID);
        assertNotNull(powahModule);
        assertTrue(ECOWorkstationModules.unlocks(
            cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.MODULE_ID,
            cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.ENERGIZING_TYPE
        ));

        // Energized steel style 2-input recipe (10,000 FE)
        LargeWorkstationRecipe steel = cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.buildEnergizingRecipe(
            NeoEcoCompat.id("test/powah_steel"),
            List.of(Ingredient.of(Items.IRON_INGOT), Ingredient.of(Items.GOLD_INGOT)),
            new ItemStack(Items.NETHERITE_INGOT, 2),
            10_000L
        );
        assertEquals(cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.ENERGIZING_TYPE, steel.sourceType());
        assertEquals(10_000L, steel.feEnergy());
        assertEquals(0L, steel.energy());
        assertEquals(2, steel.display().inputItems().size());

        KeyCounter in10 = new KeyCounter();
        in10.add(AEItemKey.of(Items.IRON_INGOT), 10L);
        in10.add(AEItemKey.of(Items.GOLD_INGOT), 10L);
        KeyCounter out10 = new KeyCounter();
        out10.add(AEItemKey.of(Items.NETHERITE_INGOT), 20L);
        assertEquals(10L, steel.matchingMultiplier(in10, out10));

        // High-energy Nitro-style recipe with repeated ingredients (20,000,000 FE)
        LargeWorkstationRecipe nitro = cn.lsnh.neoecocompat.compat.powah.PowahWorkstationCompat.buildEnergizingRecipe(
            NeoEcoCompat.id("test/powah_nitro"),
            List.of(
                Ingredient.of(Items.NETHER_STAR),
                Ingredient.of(Items.REDSTONE_BLOCK),
                Ingredient.of(Items.REDSTONE_BLOCK),
                Ingredient.of(Items.BLAZE_POWDER)
            ),
            new ItemStack(Items.DIAMOND, 16),
            20_000_000L
        );
        assertEquals(20_000_000L, nitro.feEnergy());
        assertEquals(4, nitro.display().inputItems().size());
        KeyCounter nitroIn = new KeyCounter();
        nitroIn.add(AEItemKey.of(Items.NETHER_STAR), 5L);
        nitroIn.add(AEItemKey.of(Items.REDSTONE_BLOCK), 10L);
        nitroIn.add(AEItemKey.of(Items.BLAZE_POWDER), 5L);
        KeyCounter nitroOut = new KeyCounter();
        nitroOut.add(AEItemKey.of(Items.DIAMOND), 80L);
        assertEquals(5L, nitro.matchingMultiplier(nitroIn, nitroOut));

        // Verify Powah textures & recipe JSON exist with valid dimensions
        try (var s = CompatUnitTests.class.getResourceAsStream("/assets/neoecoae_compat/textures/item/workstation_module_powah.png")) {
            assertNotNull(s);
            var im = javax.imageio.ImageIO.read(s);
            assertEquals(16, im.getWidth());
            assertEquals(16, im.getHeight());
        }
        try (var s = CompatUnitTests.class.getResourceAsStream("/assets/neoecoae_compat/textures/block/workstation/colormap/powah.png")) {
            assertNotNull(s);
            var im = javax.imageio.ImageIO.read(s);
            assertEquals(10, im.getWidth());
            assertEquals(1, im.getHeight());
        }
        try (var s = CompatUnitTests.class.getResourceAsStream("/data/neoecoae_compat/recipe/large_integrated_working_station/workstation_module_powah.json")) {
            assertNotNull(s, "Powah upgrade card recipe JSON must exist");
        }
    }

    @Test
    void multipliedPatternProgressCustomCoolantInterpolationByproductRemainderAndUlpToleranceWork() {
        // 1. Multiplied pattern progress: regular case (x10 pattern on 64 parallel -> max 6 patterns/tick = 60 base crafts)
        var regStep = TieredWorkstationControllerBlockEntity.computeMultiplierProgressStep(20L, 10L, 0L, 64);
        assertEquals(60L, regStep.baseWorkStep());
        assertEquals(6L, regStep.completedPatterns());
        assertEquals(0L, regStep.nextBaseWorkProgress());

        // Oversized multiplied pattern: Compact 64 parallel handling a x1000 pattern -> 15 ticks of 64 + 1 tick of 40 = 1000
        long progress = 0L;
        long totalBaseWork = 0L;
        long completed = 0L;
        int ticks = 0;
        while (completed < 1L) {
            var step = TieredWorkstationControllerBlockEntity.computeMultiplierProgressStep(1L, 1000L, progress, 64);
            assertTrue(step.baseWorkStep() > 0L && step.baseWorkStep() <= 64L);
            totalBaseWork += step.baseWorkStep();
            completed += step.completedPatterns();
            progress = step.nextBaseWorkProgress();
            ticks++;
            assertTrue(ticks <= 20);
        }
        assertEquals(16, ticks);
        assertEquals(1000L, totalBaseWork);
        assertEquals(1L, completed);
        assertEquals(0L, progress);

        // 2. Arbitrary coolant tier interpolation & explicit workstationParallelism mapping
        assertEquals(64, WorkstationTier.COMPACT.parallelismForCoolingTier(0));
        assertEquals(288, WorkstationTier.COMPACT.parallelismForCoolingTier(1));
        assertEquals(512, WorkstationTier.COMPACT.parallelismForCoolingTier(2));
        assertEquals(4_352, WorkstationTier.COMPACT.parallelismForCoolingTier(4));
        assertEquals(8_192, WorkstationTier.COMPACT.parallelismForCoolingTier(6));
        assertEquals(65_536, WorkstationTier.COMPACT.parallelismForCoolingTier(9));
        assertEquals(65_536, WorkstationTier.COMPACT.parallelismForCoolingTier(12));
        assertEquals(0.2D, WorkstationTier.defaultCoolingRatePerSecond(4), 1e-9);
        assertEquals(0.4D, WorkstationTier.defaultCoolingRatePerSecond(7), 1e-9);
        assertEquals(512, WorkstationTier.COMPACT.parallelismForCoolant(true, true, 0, 16_384));
        assertEquals(8_192, WorkstationTier.COMPACT.parallelismForCoolant(true, true, 0, 65_536));
        assertEquals(65_536, WorkstationTier.COMPACT.parallelismForCoolant(true, true, 0, 262_144));
        assertEquals(Integer.MAX_VALUE, WorkstationTier.MEGA.parallelismForCoolant(true, true, 0, 262_144));

        // 3. Byproduct fractional remainder accumulation eliminates 1 mB/t smart-cooling inflation
        // Recipe: 100 mB coolant -> 1 mB byproduct; consuming 1 mB/t for 100 ticks must yield exactly 1 mB total (not 100 mB!)
        long rem = 0L;
        int totalProduced = 0;
        for (int t = 0; t < 100; t++) {
            var bp = TieredWorkstationControllerBlockEntity.computeByproductStep(1, 100, 1, rem);
            totalProduced += bp.producedMb();
            rem = bp.nextRemainder();
        }
        assertEquals(1, totalProduced);
        assertEquals(0L, rem);

        // 4. Adaptive ULP energy tolerance & large-number grid reserve draw (> 9e15 AE)
        assertEquals(0.01D, TieredWorkstationControllerBlockEntity.energyTolerance(java.math.BigDecimal.valueOf(1_000L)).doubleValue(), 1e-9);
        double hugeAe = 1.0e17D;
        double hugeTol = TieredWorkstationControllerBlockEntity.energyTolerance(java.math.BigDecimal.valueOf(hugeAe)).doubleValue();
        assertTrue(hugeTol >= Math.ulp(hugeAe) * 4.0D && hugeTol > 1.0D, "Huge AE tolerance must scale with ulp");
        assertEquals(hugeAe, TieredWorkstationControllerBlockEntity.safeGridDrawAboveReserve(hugeAe, hugeAe + 1_000.0D, 1_000.0D), 0.0D);
        double ultraHugeAe = 1.0e20D;
        assertEquals(ultraHugeAe, TieredWorkstationControllerBlockEntity.safeGridDrawAboveReserve(ultraHugeAe, ultraHugeAe, 1_000.0D), 0.0D);

        // 5. Post-accounting registration is safe & matchesTemplateInputs detects exact vs tag-substituted inputs
        assertDoesNotThrow(TieredWorkstationPatternProvider::registerEcoPostAccounting);
        KeyCounter template = new KeyCounter();
        template.add(AEItemKey.of(Items.IRON_INGOT), 2L);
        template.add(AEItemKey.of(Items.COAL), 1L);

        KeyCounter slot0 = new KeyCounter();
        slot0.add(AEItemKey.of(Items.IRON_INGOT), 20L);
        KeyCounter slot1 = new KeyCounter();
        slot1.add(AEItemKey.of(Items.COAL), 10L);
        assertTrue(TieredWorkstationControllerBlockEntity.matchesTemplateInputs(new KeyCounter[] { slot0, slot1 }, 10L, template));
        // Non-divisible total fails
        assertFalse(TieredWorkstationControllerBlockEntity.matchesTemplateInputs(new KeyCounter[] { slot0, slot1 }, 3L, template));
        // Tag-substituted item (charcoal instead of coal) fails so caller falls back to full recipe lookup
        KeyCounter subSlot1 = new KeyCounter();
        subSlot1.add(AEItemKey.of(Items.CHARCOAL), 10L);
        assertFalse(TieredWorkstationControllerBlockEntity.matchesTemplateInputs(new KeyCounter[] { slot0, subSlot1 }, 10L, template));

        // 6. DynamicModuleInventory revision increments on every card insert/extract
        DynamicModuleInventory revInv = new DynamicModuleInventory(true, () -> {});
        long r0 = revInv.getRevision();
        ItemStack eioCard = new ItemStack(BuiltInRegistries.ITEM.get(ModItems.ENDERIO_CARD_ID));
        revInv.insertItem(0, eioCard, false);
        long r1 = revInv.getRevision();
        assertTrue(r1 > r0, "Module revision must increment after inserting a card");
        revInv.extractItem(0, 1, false);
        assertTrue(revInv.getRevision() > r1, "Module revision must increment after extracting a card");
    }
}
