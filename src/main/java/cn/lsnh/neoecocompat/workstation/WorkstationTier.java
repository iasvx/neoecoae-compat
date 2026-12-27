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

    public int parallelismForCoolingTier(int coolingTier) {
        return switch (coolingTier) {
            case 9 -> tier9Parallelism;
            case 6 -> tier6Parallelism;
            case 2 -> tier2Parallelism;
            default -> baseParallelism;
        };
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
        if (!overclocked || !activeCooling) return 0;
        if (coolantMaxOverclock >= 9) return 9;
        if (coolantMaxOverclock >= 6) return 6;
        if (coolantMaxOverclock >= 2) return 2;
        return 0;
    }
}
