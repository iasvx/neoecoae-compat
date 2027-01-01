package cn.lsnh.neoecocompat.workstation;

import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationOverclock;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal;

public enum WorkstationTier {
    COMPACT(
        "compact",
        0.5D,
        64,
        512,
        8_192,
        65_536,
        1,
        8_000_000L,
        3,
        4,
        1,
        512_000,
        0x3CABFF
    ),
    MEGA(
        "mega",
        2.0D,
        1_024,
        32_768,
        4_194_304,
        Integer.MAX_VALUE,
        6,
        256_000_000L,
        6,
        8,
        3,
        16_384_000,
        0xC87EFF
    );

    public static final int PATTERN_COLUMNS = 9;

    private final String id;
    private final double energyMultiplier;
    private final int baseParallelism;
    private final int tier2Parallelism;
    private final int tier6Parallelism;
    private final int tier9Parallelism;
    private final int moduleSlots;
    private final long maxPowerStorage;
    private final int basePatternRows;
    private final int maxCapacityCards;
    private final int rowsPerCapacityCard;
    private final int hatchCapacity;
    private final int accentColor;

    WorkstationTier(
        String id,
        double energyMultiplier,
        int baseParallelism,
        int tier2Parallelism,
        int tier6Parallelism,
        int tier9Parallelism,
        int moduleSlots,
        long maxPowerStorage,
        int basePatternRows,
        int maxCapacityCards,
        int rowsPerCapacityCard,
        int hatchCapacity,
        int accentColor
    ) {
        this.id = id;
        this.energyMultiplier = energyMultiplier;
        this.baseParallelism = baseParallelism;
        this.tier2Parallelism = tier2Parallelism;
        this.tier6Parallelism = tier6Parallelism;
        this.tier9Parallelism = tier9Parallelism;
        this.moduleSlots = moduleSlots;
        this.maxPowerStorage = maxPowerStorage;
        this.basePatternRows = basePatternRows;
        this.maxCapacityCards = maxCapacityCards;
        this.rowsPerCapacityCard = rowsPerCapacityCard;
        this.hatchCapacity = hatchCapacity;
        this.accentColor = accentColor;
    }

    public String id() { return id; }
    public double energyMultiplier() { return energyMultiplier; }
    public int baseParallelism() { return baseParallelism; }
    public int tier2Parallelism() { return tier2Parallelism; }
    public int tier6Parallelism() { return tier6Parallelism; }
    public int tier9Parallelism() { return tier9Parallelism; }
    public int moduleSlots() { return moduleSlots; }
    public boolean hasDynamicModuleSlots() { return this == MEGA; }
    public long maxPowerStorage() { return maxPowerStorage; }
    public int basePatternRows() { return basePatternRows; }
    public int maxCapacityCards() { return maxCapacityCards; }
    public int rowsPerCapacityCard() { return rowsPerCapacityCard; }
    public int upgradeSlots() { return maxCapacityCards; }
    public int maxPatternRows() { return basePatternRows + maxCapacityCards * rowsPerCapacityCard; }
    public int maxPatternSlots() { return maxPatternRows() * PATTERN_COLUMNS; }
    public int hatchCapacity() { return hatchCapacity; }
    public int accentColor() { return accentColor; }

    private static final int ECO_BASE_PARALLELISM = 256;
    private static final int ECO_TIER2_PARALLELISM = 16_384;
    private static final int ECO_TIER6_PARALLELISM = 65_536;
    private static final int ECO_TIER9_PARALLELISM = 262_144;

    public int parallelismForCoolingTier(int coolingTier) {
        if (coolingTier <= 0) return baseParallelism;
        if (coolingTier == 2) return tier2Parallelism;
        if (coolingTier == 6) return tier6Parallelism;
        if (coolingTier >= 9) return tier9Parallelism;
        double interpolated = interpolateByAnchor(
            coolingTier,
            baseParallelism,
            tier2Parallelism,
            tier6Parallelism,
            tier9Parallelism
        );
        return (int) Math.clamp(Math.round(interpolated), baseParallelism, tier9Parallelism);
    }

    /**
     * Resolves coolant-mode parallelism for arbitrary positive coolant maxOverclock tiers and optional
     * NeoECOAE 21.3.3+ explicit workstationParallelism overrides, preserving Compact/Mega tier scaling.
     */
    public int parallelismForCoolant(
        boolean overclocked,
        boolean activeCooling,
        int coolantMaxOverclock,
        int explicitWorkstationParallelism
    ) {
        if (!overclocked || !activeCooling) return baseParallelism;
        if (explicitWorkstationParallelism > 0) {
            return mapExplicitWorkstationParallelism(explicitWorkstationParallelism);
        }
        if (coolantMaxOverclock <= 0) return baseParallelism;
        return parallelismForCoolingTier(coolantMaxOverclock);
    }

    private int mapExplicitWorkstationParallelism(int explicit) {
        if (explicit <= ECO_BASE_PARALLELISM) return baseParallelism;
        if (explicit >= ECO_TIER9_PARALLELISM) return tier9Parallelism;
        double mapped;
        if (explicit <= ECO_TIER2_PARALLELISM) {
            double t = (explicit - ECO_BASE_PARALLELISM) / (double) (ECO_TIER2_PARALLELISM - ECO_BASE_PARALLELISM);
            mapped = baseParallelism + (tier2Parallelism - (double) baseParallelism) * t;
        } else if (explicit <= ECO_TIER6_PARALLELISM) {
            double t = (explicit - ECO_TIER2_PARALLELISM) / (double) (ECO_TIER6_PARALLELISM - ECO_TIER2_PARALLELISM);
            mapped = tier2Parallelism + (tier6Parallelism - (double) tier2Parallelism) * t;
        } else {
            double t = (explicit - ECO_TIER6_PARALLELISM) / (double) (ECO_TIER9_PARALLELISM - ECO_TIER6_PARALLELISM);
            mapped = tier6Parallelism + (tier9Parallelism - (double) tier6Parallelism) * t;
        }
        return (int) Math.clamp(Math.round(mapped), baseParallelism, tier9Parallelism);
    }

    public static double interpolateByAnchor(int tier, double base, double t2, double t6, double t9) {
        if (tier <= 0) return base;
        if (tier < 2) return base + (t2 - base) * (tier / 2.0D);
        if (tier == 2) return t2;
        if (tier < 6) return t2 + (t6 - t2) * ((tier - 2) / 4.0D);
        if (tier == 6) return t6;
        if (tier < 9) return t6 + (t9 - t6) * ((tier - 6) / 3.0D);
        return t9;
    }

    public static double defaultCoolingRatePerSecond(int coolingTier) {
        return interpolateByAnchor(coolingTier, 0.0D, 0.1D, 0.3D, 0.6D);
    }

    public int coolingTierForTemperature(boolean overclocked, double kelvin) {
        if (!overclocked || !Double.isFinite(kelvin) || kelvin >= LargeWorkstationThermal.overheatTemperature()) {
            return 0;
        }
        if (kelvin >= LargeWorkstationOverclock.forCoolingTier(9).minimumTemperature()) return 9;
        if (kelvin >= LargeWorkstationOverclock.forCoolingTier(6).minimumTemperature()) return 6;
        if (kelvin >= LargeWorkstationOverclock.forCoolingTier(2).minimumTemperature()) return 2;
        return 0;
    }

    public int coolingTierForCoolant(boolean overclocked, boolean activeCooling, int coolantMaxOverclock) {
        if (!overclocked || !activeCooling || coolantMaxOverclock <= 0) return 0;
        return coolantMaxOverclock;
    }
}
