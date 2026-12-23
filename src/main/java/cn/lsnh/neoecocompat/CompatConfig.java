package cn.lsnh.neoecocompat;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class CompatConfig {
    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue ENDERIO_INCLUDE_SMELTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_SMELTING;
    public static final ModConfigSpec.BooleanValue MEKANISM_ALLOW_PROBABILISTIC_SAWMILL;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_CHEMICAL_CONVERSION;
    public static final ModConfigSpec.BooleanValue MEKANISM_INCLUDE_ROTARY;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("enderio");
        ENDERIO_INCLUDE_SMELTING = builder
            .comment("Include Ender IO Alloy Smelter smelting-flagged recipes (isSmelting = true) alongside alloying recipes.")
            .define("includeSmeltingRecipes", true);
        builder.pop();

        builder.push("mekanism");
        MEKANISM_INCLUDE_SMELTING = builder
            .comment("Include explicit mekanism:smelting recipes (does not import vanilla minecraft:smelting recipes).")
            .define("includeSmeltingRecipes", true);
        MEKANISM_ALLOW_PROBABILISTIC_SAWMILL = builder
            .comment("Adapt Mekanism Precision Sawmill recipes with < 100% secondary output chance using their guaranteed main output only. Recipes with >= 100% secondary chance always include both outputs.")
            .define("allowProbabilisticSawmillMainOnly", true);
        MEKANISM_INCLUDE_CHEMICAL_CONVERSION = builder
            .comment("Adapt Mekanism chemical_conversion recipes (e.g. Enriched Redstone -> Redstone chemical) when Applied Mekanistics is loaded.")
            .define("includeChemicalConversion", true);
        MEKANISM_INCLUDE_ROTARY = builder
            .comment("Adapt Mekanism Rotary Condensentrator recipes (both Decondensentrating Fluid -> Chemical and Condensentrating Chemical -> Fluid directions) when Applied Mekanistics is loaded.")
            .define("includeRotary", true);
        builder.pop();

        SPEC = builder.build();
    }

    private CompatConfig() {}

    public static boolean enderioIncludeSmelting() {
        return SPEC.isLoaded() ? ENDERIO_INCLUDE_SMELTING.get() : true;
    }

    public static boolean mekanismIncludeSmelting() {
        return SPEC.isLoaded() ? MEKANISM_INCLUDE_SMELTING.get() : true;
    }

    public static boolean mekanismAllowProbabilisticSawmill() {
        return SPEC.isLoaded() ? MEKANISM_ALLOW_PROBABILISTIC_SAWMILL.get() : true;
    }

    public static boolean mekanismIncludeChemicalConversion() {
        return SPEC.isLoaded() ? MEKANISM_INCLUDE_CHEMICAL_CONVERSION.get() : true;
    }

    public static boolean mekanismIncludeRotary() {
        return SPEC.isLoaded() ? MEKANISM_INCLUDE_ROTARY.get() : true;
    }
}
