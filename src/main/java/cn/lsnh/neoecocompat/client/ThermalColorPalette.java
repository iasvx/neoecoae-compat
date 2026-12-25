package cn.lsnh.neoecocompat.client;

import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal;

/**
 * Computes silky-smooth monotonic HSV temperature colors and flow speeds for the Mega Workstation's
 * Superconducting Matrix Core stream, docking rims, outer chassis pinstripe, and panoramic visor.
 *
 * Plan A (Sci-Fi ECO Spectrum): monotonically sweeps clockwise around the hue wheel
 *   0°C  Ice Cyan (196°) -> 20°C Electric Azure (226°) -> 45°C Nebula Violet (266°)
 *   -> 62°C Plasma Orchid (304°) -> 78°C Blazing Crimson-Rose (348°) -> 92°C+ Molten Red-Orange (368°/8°)
 * Zero muddy gray dead-zones anywhere across the thermal range.
 */
public final class ThermalColorPalette {
    // Unwrapped hue (degrees), saturation, value keyed by Celsius above MIN_TEMPERATURE (273.15 K)
    private static final double[] CELSIUS_STOPS = { 0.0D,   20.0D,  45.0D,  62.0D,  78.0D,  92.0D };
    private static final float[]  HUE_STOPS     = { 196.0f, 226.0f, 266.0f, 304.0f, 348.0f, 368.0f };
    private static final float[]  SAT_STOPS     = { 0.64f,  0.70f,  0.66f,  0.68f,  0.78f,  0.84f };
    private static final float[]  VAL_STOPS     = { 1.00f,  1.00f,  1.00f,  1.00f,  1.00f,  1.00f };

    private ThermalColorPalette() {}

    /**
     * Returns packed 0xRRGGBB color smoothly interpolated in HSV space across the live temperature curve.
     */
    public static int sampleRgb(double kelvin, boolean overheated, double timeSeconds) {
        if (overheated) {
            float pulse = (float) (0.5D + 0.5D * Math.sin(timeSeconds * 10.5D));
            return lerpRgb(0xD9142B, 0xFF9494, pulse);
        }
        double celsius = toCelsius(kelvin);
        return sampleHsvCelsius(celsius);
    }

    /**
     * Returns a subtly warmer harmonic companion color for left-to-right spatial gradient across the core stream.
     */
    public static int sampleTrailingRgb(double kelvin, boolean overheated, double timeSeconds) {
        if (overheated) {
            float pulse = (float) (0.5D + 0.5D * Math.sin(timeSeconds * 10.5D + 0.9D));
            return lerpRgb(0xFF2A42, 0xFFB0A0, pulse);
        }
        double celsius = Math.min(95.0D, toCelsius(kelvin) + 6.5D);
        return sampleHsvCelsius(celsius);
    }

    /**
     * Blends the temperature RGB toward white for bright crystal/chevron specular highlights.
     */
    public static int highlightRgb(int baseRgb, float whiteMix) {
        return lerpRgb(baseRgb, 0xFFFFFF, Math.clamp(whiteMix, 0.0f, 1.0f));
    }

    /**
     * Returns rightward stream speed in texture-tiles per second.
     * When overclock is OFF, the center core stream stays completely stationary (0.0).
     * When overclock is ON, gently drifts while idle and accelerates smoothly with heat & active load.
     */
    public static float flowSpeedTilesPerSecond(double kelvin, boolean overclocked, boolean working, boolean overheated) {
        if (!overclocked) {
            return 0.0f;
        }
        if (overheated) {
            return 0.14f;
        }
        float heatFrac = Math.clamp((float) (toCelsius(kelvin) / 85.0D), 0.0f, 1.2f);
        if (!working) {
            return 0.16f + 0.22f * heatFrac;
        }
        return 0.78f + 1.65f * heatFrac;
    }

    private static double toCelsius(double kelvin) {
        return Double.isFinite(kelvin)
            ? Math.clamp(kelvin - LargeWorkstationThermal.MIN_TEMPERATURE, 0.0D, 125.0D)
            : 0.0D;
    }

    private static int sampleHsvCelsius(double celsius) {
        if (celsius <= CELSIUS_STOPS[0]) {
            return hsvToRgb(HUE_STOPS[0], SAT_STOPS[0], VAL_STOPS[0]);
        }
        int last = CELSIUS_STOPS.length - 1;
        if (celsius >= CELSIUS_STOPS[last]) {
            return hsvToRgb(HUE_STOPS[last], SAT_STOPS[last], VAL_STOPS[last]);
        }
        for (int i = 0; i < last; i++) {
            double low = CELSIUS_STOPS[i];
            double high = CELSIUS_STOPS[i + 1];
            if (celsius <= high) {
                float t = (float) ((celsius - low) / (high - low));
                float h = HUE_STOPS[i] + (HUE_STOPS[i + 1] - HUE_STOPS[i]) * t;
                float s = SAT_STOPS[i] + (SAT_STOPS[i + 1] - SAT_STOPS[i]) * t;
                float v = VAL_STOPS[i] + (VAL_STOPS[i + 1] - VAL_STOPS[i]) * t;
                return hsvToRgb(h, s, v);
            }
        }
        return hsvToRgb(HUE_STOPS[last], SAT_STOPS[last], VAL_STOPS[last]);
    }

    public static int hsvToRgb(float hueDeg, float sat, float val) {
        float h = ((hueDeg % 360.0f) + 360.0f) % 360.0f;
        float s = Math.clamp(sat, 0.0f, 1.0f);
        float v = Math.clamp(val, 0.0f, 1.0f);
        float c = v * s;
        float x = c * (1.0f - Math.abs(((h / 60.0f) % 2.0f) - 1.0f));
        float m = v - c;
        float rf, gf, bf;
        if (h < 60.0f)       { rf = c; gf = x; bf = 0; }
        else if (h < 120.0f) { rf = x; gf = c; bf = 0; }
        else if (h < 180.0f) { rf = 0; gf = c; bf = x; }
        else if (h < 240.0f) { rf = 0; gf = x; bf = c; }
        else if (h < 300.0f) { rf = x; gf = 0; bf = c; }
        else                 { rf = c; gf = 0; bf = x; }
        int r = Math.clamp(Math.round((rf + m) * 255.0f), 0, 255);
        int g = Math.clamp(Math.round((gf + m) * 255.0f), 0, 255);
        int b = Math.clamp(Math.round((bf + m) * 255.0f), 0, 255);
        return (r << 16) | (g << 8) | b;
    }

    public static int lerpRgb(int c1, int c2, float t) {
        float clamped = Math.clamp(t, 0.0f, 1.0f);
        int r1 = (c1 >> 16) & 0xFF, g1 = (c1 >> 8) & 0xFF, b1 = c1 & 0xFF;
        int r2 = (c2 >> 16) & 0xFF, g2 = (c2 >> 8) & 0xFF, b2 = c2 & 0xFF;
        int r = Math.round(r1 + (r2 - r1) * clamped);
        int g = Math.round(g1 + (g2 - g1) * clamped);
        int b = Math.round(b1 + (b2 - b1) * clamped);
        return (r << 16) | (g << 8) | b;
    }
}
