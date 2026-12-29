package cn.lsnh.neoecocompat;

import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

@EventBusSubscriber(modid = NeoEcoCompat.MOD_ID)
public final class CompatConfig {
    public enum SagMillBonusMode {
        /** Drop probabilistic (<100%) secondary outputs and apply no grinding ball multiplier. */
        NONE,
        /** Median grinding ball bonus (1.35x output, 1.50x bonus chance) with deterministic proportional scaling. */
        BALANCED,
        /** Maximum grinding ball bonus (1.75x output, 2.40x bonus chance) with deterministic proportional scaling. */
        HIGHEST
    }

    public static final ModConfigSpec SPEC;

    // Ender IO
    public static final ModConfigSpec.BooleanValue ENDERIO_INCLUDE_ALLOY_SMELTING;
    public static final ModConfigSpec.BooleanValue ENDERIO_INCLUDE_SMELTING;
    public static final ModConfigSpec.BooleanValue ENDERIO_INCLUDE_SLICING;
    public static final ModConfigSpec.BooleanValue ENDERIO_INCLUDE_SAG_MILLING;
    public static final ModConfigSpec.EnumValue<SagMillBonusMode> ENDERIO_SAG_MILL_BONUS_MODE;
    public static final ModConfigSpec.IntValue ENDERIO_SAG_MILL_MAX_SCALE;

    // Mekanism (item / fluid)
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CRUSHING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_ENRICHING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SMELTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_COMBINING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SAWING;
    public static final ModConfigSpec.BooleanValue MEKANISM_ALLOW_PROBABILISTIC_SAWMILL;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_EVAPORATING;

    // Mekanism (chemical - requires Applied Mekanistics)
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_METALLURGIC_INFUSING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_COMPRESSING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_PURIFYING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_INJECTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_NUCLEOSYNTHESIZING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_REACTION;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_OXIDIZING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CHEMICAL_CONVERSION;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CRYSTALLIZING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_DISSOLUTION;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_WASHING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CHEMICAL_INFUSING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_ACTIVATING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CENTRIFUGING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SEPARATING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_ROTARY;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_PIGMENT_EXTRACTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_PIGMENT_MIXING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_PAINTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SPS;

    // Mekanism addons (Mekanism: Sun & Mekanism: More Machine - optional, auto-skipped when absent)
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SUN_ASSEMBLE;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SUN_ALLOYER;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SUN_TRANSMUTATION;
    public static final ModConfigSpec.BooleanValue MEKANISM_SUN_TRANSMUTATION_BALANCE_MODE;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_MM_RECYCLING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_MM_AMBIENT_GAS_COLLECTOR;

    // Powah! (optional, auto-skipped when absent)
    public static final ModConfigSpec.BooleanValue POWAH_INCLUDE_ENERGIZING;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.translation("neoecoae_compat.configuration.enderio").push("enderio");
        ENDERIO_INCLUDE_ALLOY_SMELTING = builder
            .comment("Adapt Ender IO Alloy Smelter recipes (enderio:alloy_smelting).")
            .translation("neoecoae_compat.configuration.enderio.includeAlloySmelting")
            .define("includeAlloySmelting", true);
        ENDERIO_INCLUDE_SMELTING = builder
            .comment("Include Ender IO Alloy Smelter smelting-flagged recipes (isSmelting = true) alongside alloying recipes.")
            .translation("neoecoae_compat.configuration.enderio.includeSmeltingRecipes")
            .define("includeSmeltingRecipes", true);
        ENDERIO_INCLUDE_SLICING = builder
            .comment("Adapt Ender IO Slice'N'Splice recipes (enderio:slicing).")
            .translation("neoecoae_compat.configuration.enderio.includeSlicing")
            .define("includeSlicing", true);
        ENDERIO_INCLUDE_SAG_MILLING = builder
            .comment("Adapt Ender IO SAG Mill recipes (enderio:sag_milling) into deterministic proportional workstation recipes.")
            .translation("neoecoae_compat.configuration.enderio.includeSagMilling")
            .define("includeSagMilling", true);
        ENDERIO_SAG_MILL_BONUS_MODE = builder
            .comment(
                "SAG Mill probabilistic byproduct & grinding ball scaling mode (default: BALANCED).",
                "NONE: no grinding ball bonus, drop probabilistic (<100%) secondary outputs.",
                "BALANCED: median grinding ball bonus (1.35x output, 1.5x chance) converted to exact proportional outputs.",
                "HIGHEST: maximum grinding ball bonus (1.75x output, 2.4x chance) converted to exact proportional outputs."
            )
            .translation("neoecoae_compat.configuration.enderio.sagMillBonusMode")
            .defineEnum("sagMillBonusMode", SagMillBonusMode.BALANCED);
        ENDERIO_SAG_MILL_MAX_SCALE = builder
            .comment(
                "Maximum input scaling multiplier when converting fractional SAG Mill outputs to integers (default: 40).",
                "Prevents ultra-rare drops (e.g. 0.5% diamond from coal ore) from inflating minimum batch sizes or slowing JEI transfer checks.",
                "Set to 0 for unlimited exact LCM scaling."
            )
            .translation("neoecoae_compat.configuration.enderio.sagMillMaxScale")
            .defineInRange("sagMillMaxScale", 40, 0, 10_000);
        builder.pop();

        builder.translation("neoecoae_compat.configuration.mekanism").push("mekanism");
        MEKANISM_INCLUDE_CRUSHING = builder
            .comment("Adapt Mekanism Crusher recipes (mekanism:crushing).")
            .translation("neoecoae_compat.configuration.mekanism.includeCrushing")
            .define("includeCrushing", true);
        MEKANISM_INCLUDE_ENRICHING = builder
            .comment("Adapt Mekanism Enrichment Chamber recipes (mekanism:enriching).")
            .translation("neoecoae_compat.configuration.mekanism.includeEnriching")
            .define("includeEnriching", true);
        MEKANISM_INCLUDE_SMELTING = builder
            .comment("Adapt Mekanism Energized Smelter recipes (mekanism:smelting and vanilla minecraft:smelting).")
            .translation("neoecoae_compat.configuration.mekanism.includeSmeltingRecipes")
            .define("includeSmeltingRecipes", true);
        MEKANISM_INCLUDE_COMBINING = builder
            .comment("Adapt Mekanism Combiner recipes (mekanism:combining). Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includeCombining")
            .define("includeCombining", false);
        MEKANISM_INCLUDE_SAWING = builder
            .comment("Adapt Mekanism Precision Sawmill recipes (mekanism:sawing). Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includeSawing")
            .define("includeSawing", false);
        MEKANISM_ALLOW_PROBABILISTIC_SAWMILL = builder
            .comment("When sawing is enabled, adapt Precision Sawmill recipes with < 100% secondary chance using their guaranteed main output only.")
            .translation("neoecoae_compat.configuration.mekanism.allowProbabilisticSawmillMainOnly")
            .define("allowProbabilisticSawmillMainOnly", true);
        MEKANISM_INCLUDE_EVAPORATING = builder
            .comment("Adapt Mekanism Thermal Evaporation recipes (mekanism:evaporating).")
            .translation("neoecoae_compat.configuration.mekanism.includeEvaporating")
            .define("includeEvaporating", true);
        MEKANISM_INCLUDE_METALLURGIC_INFUSING = builder
            .comment("Adapt Mekanism Metallurgic Infuser recipes (mekanism:metallurgic_infusing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeMetallurgicInfusing")
            .define("includeMetallurgicInfusing", true);
        MEKANISM_INCLUDE_COMPRESSING = builder
            .comment("Adapt Mekanism Osmium Compressor recipes (mekanism:compressing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeCompressing")
            .define("includeCompressing", true);
        MEKANISM_INCLUDE_PURIFYING = builder
            .comment("Adapt Mekanism Purification Chamber recipes (mekanism:purifying) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includePurifying")
            .define("includePurifying", true);
        MEKANISM_INCLUDE_INJECTING = builder
            .comment("Adapt Mekanism Chemical Injection Chamber recipes (mekanism:injecting) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeInjecting")
            .define("includeInjecting", true);
        MEKANISM_INCLUDE_NUCLEOSYNTHESIZING = builder
            .comment("Adapt Mekanism Antiprotonic Nucleosynthesizer recipes (mekanism:nucleosynthesizing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeNucleosynthesizing")
            .define("includeNucleosynthesizing", true);
        MEKANISM_INCLUDE_REACTION = builder
            .comment("Adapt Mekanism Pressurized Reaction Chamber recipes (mekanism:reaction) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeReaction")
            .define("includeReaction", true);
        MEKANISM_INCLUDE_OXIDIZING = builder
            .comment("Adapt Mekanism Chemical Oxidizer recipes (mekanism:oxidizing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeOxidizing")
            .define("includeOxidizing", true);
        MEKANISM_INCLUDE_CHEMICAL_CONVERSION = builder
            .comment("Adapt Mekanism chemical_conversion recipes (e.g. Enriched Redstone -> Redstone chemical) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeChemicalConversion")
            .define("includeChemicalConversion", true);
        MEKANISM_INCLUDE_CRYSTALLIZING = builder
            .comment("Adapt Mekanism Chemical Crystallizer recipes (mekanism:crystallizing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeCrystallizing")
            .define("includeCrystallizing", true);
        MEKANISM_INCLUDE_DISSOLUTION = builder
            .comment("Adapt Mekanism Chemical Dissolution Chamber recipes (mekanism:dissolution) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeDissolution")
            .define("includeDissolution", true);
        MEKANISM_INCLUDE_WASHING = builder
            .comment("Adapt Mekanism Chemical Washer recipes (mekanism:washing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeWashing")
            .define("includeWashing", true);
        MEKANISM_INCLUDE_CHEMICAL_INFUSING = builder
            .comment("Adapt Mekanism Chemical Infuser recipes (mekanism:chemical_infusing) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeChemicalInfusing")
            .define("includeChemicalInfusing", true);
        MEKANISM_INCLUDE_ACTIVATING = builder
            .comment("Adapt Mekanism Solar Neutron Activator recipes (mekanism:activating) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeActivating")
            .define("includeActivating", true);
        MEKANISM_INCLUDE_CENTRIFUGING = builder
            .comment("Adapt Mekanism Isotopic Centrifuge recipes (mekanism:centrifuging) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeCentrifuging")
            .define("includeCentrifuging", true);
        MEKANISM_INCLUDE_SEPARATING = builder
            .comment("Adapt Mekanism Electrolytic Separator recipes (mekanism:separating) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeSeparating")
            .define("includeSeparating", true);
        MEKANISM_INCLUDE_ROTARY = builder
            .comment("Adapt Mekanism Rotary Condensentrator recipes (both Decondensentrating Fluid -> Chemical and Condensentrating Chemical -> Fluid directions) when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeRotary")
            .define("includeRotary", true);
        MEKANISM_INCLUDE_PIGMENT_EXTRACTING = builder
            .comment("Adapt Mekanism Pigment Extractor recipes (mekanism:pigment_extracting) when Applied Mekanistics is loaded. Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includePigmentExtracting")
            .define("includePigmentExtracting", false);
        MEKANISM_INCLUDE_PIGMENT_MIXING = builder
            .comment("Adapt Mekanism Pigment Mixer recipes (mekanism:pigment_mixing) when Applied Mekanistics is loaded. Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includePigmentMixing")
            .define("includePigmentMixing", false);
        MEKANISM_INCLUDE_PAINTING = builder
            .comment("Adapt Mekanism Painting Machine recipes (mekanism:painting) when Applied Mekanistics is loaded. Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includePainting")
            .define("includePainting", false);
        MEKANISM_INCLUDE_SPS = builder
            .comment("Synthesize Mekanism Supercritical Phase Shifter (Polonium -> Antimatter, mekanism:sps) synced with Mekanism's live SPS config when Applied Mekanistics is loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeSps")
            .define("includeSps", true);
        MEKANISM_INCLUDE_SUN_ASSEMBLE = builder
            .comment("Adapt Mekanism: Sun Assembler recipes (mekanism:assemble) when Mekanism: Sun and Applied Mekanistics are loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeSunAssemble")
            .define("includeSunAssemble", true);
        MEKANISM_INCLUDE_SUN_ALLOYER = builder
            .comment("Adapt Mekanism: Sun Alloyer recipes (mekanism:alloyer) when Mekanism: Sun and Applied Mekanistics are loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeSunAlloyer")
            .define("includeSunAlloyer", true);
        MEKANISM_INCLUDE_SUN_TRANSMUTATION = builder
            .comment("Adapt Mekanism: Sun Transmutator recipes (mekanism:transmutation) when Mekanism: Sun is loaded. Disabled by default.")
            .translation("neoecoae_compat.configuration.mekanism.includeSunTransmutation")
            .define("includeSunTransmutation", false);
        MEKANISM_SUN_TRANSMUTATION_BALANCE_MODE = builder
            .comment("Balance mode for Mekanism: Sun Transmutator (default: true). When enabled, each recipe becomes 1024x input + 1x Transmutator (consumed) -> 1024x output.")
            .translation("neoecoae_compat.configuration.mekanism.sunTransmutationBalanceMode")
            .define("sunTransmutationBalanceMode", true);
        MEKANISM_INCLUDE_MM_RECYCLING = builder
            .comment("Adapt Mekanism: More Machine Recycler recipes (mekanism:recycling) scaled to deterministic integer ratios (x10, or x100 when needed).")
            .translation("neoecoae_compat.configuration.mekanism.includeMoreMachineRecycling")
            .define("includeMoreMachineRecycling", true);
        MEKANISM_INCLUDE_MM_AMBIENT_GAS_COLLECTOR = builder
            .comment("Synthesize Mekanism: More Machine Ambient Gas Collector recipe (1x Ambient Gas Collector -> 10 B Unstable Dimensional Gas) when mekmm and Applied Mekanistics are loaded.")
            .translation("neoecoae_compat.configuration.mekanism.includeMoreMachineAmbientGasCollector")
            .define("includeMoreMachineAmbientGasCollector", true);
        builder.pop();

        builder.translation("neoecoae_compat.configuration.powah").push("powah");
        POWAH_INCLUDE_ENERGIZING = builder
            .comment("Adapt Powah! Energizing Orb recipes (powah:energizing) when Powah is loaded.")
            .translation("neoecoae_compat.configuration.powah.includeEnergizing")
            .define("includeEnergizing", true);
        builder.pop();

        SPEC = builder.build();
    }

    private CompatConfig() {}

    @SubscribeEvent
    public static void onConfigReload(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() == SPEC) {
            LargeWorkstationRecipes.invalidate();
        }
    }

    private static boolean read(ModConfigSpec.BooleanValue value, boolean fallback) {
        return SPEC.isLoaded() ? value.get() : fallback;
    }

    public static boolean enderioIncludeAlloySmelting() { return read(ENDERIO_INCLUDE_ALLOY_SMELTING, true); }
    public static boolean enderioIncludeSmelting() { return read(ENDERIO_INCLUDE_SMELTING, true); }
    public static boolean enderioIncludeSlicing() { return read(ENDERIO_INCLUDE_SLICING, true); }
    public static boolean enderioIncludeSagMilling() { return read(ENDERIO_INCLUDE_SAG_MILLING, true); }
    public static SagMillBonusMode enderioSagMillBonusMode() {
        return SPEC.isLoaded() ? ENDERIO_SAG_MILL_BONUS_MODE.get() : SagMillBonusMode.BALANCED;
    }
    public static int enderioSagMillMaxScale() {
        return SPEC.isLoaded() ? ENDERIO_SAG_MILL_MAX_SCALE.get() : 40;
    }

    public static boolean mekanismIncludeCrushing() { return read(MEKANISM_INCLUDE_CRUSHING, true); }
    public static boolean mekanismIncludeEnriching() { return read(MEKANISM_INCLUDE_ENRICHING, true); }
    public static boolean mekanismIncludeSmelting() { return read(MEKANISM_INCLUDE_SMELTING, true); }
    public static boolean mekanismIncludeCombining() { return read(MEKANISM_INCLUDE_COMBINING, false); }
    public static boolean mekanismIncludeSawing() { return read(MEKANISM_INCLUDE_SAWING, false); }
    public static boolean mekanismAllowProbabilisticSawmill() { return read(MEKANISM_ALLOW_PROBABILISTIC_SAWMILL, true); }
    public static boolean mekanismIncludeEvaporating() { return read(MEKANISM_INCLUDE_EVAPORATING, true); }
    public static boolean mekanismIncludeMetallurgicInfusing() { return read(MEKANISM_INCLUDE_METALLURGIC_INFUSING, true); }
    public static boolean mekanismIncludeCompressing() { return read(MEKANISM_INCLUDE_COMPRESSING, true); }
    public static boolean mekanismIncludePurifying() { return read(MEKANISM_INCLUDE_PURIFYING, true); }
    public static boolean mekanismIncludeInjecting() { return read(MEKANISM_INCLUDE_INJECTING, true); }
    public static boolean mekanismIncludeNucleosynthesizing() { return read(MEKANISM_INCLUDE_NUCLEOSYNTHESIZING, true); }
    public static boolean mekanismIncludeReaction() { return read(MEKANISM_INCLUDE_REACTION, true); }
    public static boolean mekanismIncludeOxidizing() { return read(MEKANISM_INCLUDE_OXIDIZING, true); }
    public static boolean mekanismIncludeChemicalConversion() { return read(MEKANISM_INCLUDE_CHEMICAL_CONVERSION, true); }
    public static boolean mekanismIncludeCrystallizing() { return read(MEKANISM_INCLUDE_CRYSTALLIZING, true); }
    public static boolean mekanismIncludeDissolution() { return read(MEKANISM_INCLUDE_DISSOLUTION, true); }
    public static boolean mekanismIncludeWashing() { return read(MEKANISM_INCLUDE_WASHING, true); }
    public static boolean mekanismIncludeChemicalInfusing() { return read(MEKANISM_INCLUDE_CHEMICAL_INFUSING, true); }
    public static boolean mekanismIncludeActivating() { return read(MEKANISM_INCLUDE_ACTIVATING, true); }
    public static boolean mekanismIncludeCentrifuging() { return read(MEKANISM_INCLUDE_CENTRIFUGING, true); }
    public static boolean mekanismIncludeSeparating() { return read(MEKANISM_INCLUDE_SEPARATING, true); }
    public static boolean mekanismIncludeRotary() { return read(MEKANISM_INCLUDE_ROTARY, true); }
    public static boolean mekanismIncludePigmentExtracting() { return read(MEKANISM_INCLUDE_PIGMENT_EXTRACTING, false); }
    public static boolean mekanismIncludePigmentMixing() { return read(MEKANISM_INCLUDE_PIGMENT_MIXING, false); }
    public static boolean mekanismIncludePainting() { return read(MEKANISM_INCLUDE_PAINTING, false); }
    public static boolean mekanismIncludeSps() { return read(MEKANISM_INCLUDE_SPS, true); }
    public static boolean mekanismIncludeSunAssemble() { return read(MEKANISM_INCLUDE_SUN_ASSEMBLE, true); }
    public static boolean mekanismIncludeSunAlloyer() { return read(MEKANISM_INCLUDE_SUN_ALLOYER, true); }
    public static boolean mekanismIncludeSunTransmutation() { return read(MEKANISM_INCLUDE_SUN_TRANSMUTATION, false); }
    public static boolean mekanismSunTransmutationBalanceMode() { return read(MEKANISM_SUN_TRANSMUTATION_BALANCE_MODE, true); }
    public static boolean mekanismIncludeMoreMachineRecycling() { return read(MEKANISM_INCLUDE_MM_RECYCLING, true); }
    public static boolean mekanismIncludeMoreMachineAmbientGasCollector() { return read(MEKANISM_INCLUDE_MM_AMBIENT_GAS_COLLECTOR, true); }
    public static boolean powahIncludeEnergizing() { return read(POWAH_INCLUDE_ENERGIZING, true); }
}
