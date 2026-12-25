package cn.lsnh.neoecocompat.client;

import cn.lsnh.neoecocompat.NeoEcoCompat;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationControllerBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static cn.lsnh.neoecocompat.client.WorkstationAmbientHelper.*;

/**
 * Lightweight 60fps BlockEntityRenderer for the Compact Integrated Working Station (2x2x2).
 * Renders:
 *  1. Temperature-reactive LCD energy waveform on the front Controller screen (stationary when overclock OFF)
 *  2. Synchronized temperature 1px Outer Chassis Pinstripe across all 5 exposed faces
 *  3. Synchronized temperature glow on the 2x2 face center cross-hubs & companion front circuit traces
 *  4. Soft undulating vertical-wall snowflake/flame overlays (no top/bottom animation, delicate edge framing
 *     around front/back/side functional blocks)
 *  5. Muted unlit slate-gray offline state when disconnected from ME or unpowered
 */
public final class CompactWorkstationRenderer implements BlockEntityRenderer<TieredWorkstationControllerBlockEntity> {
    private static final ResourceLocation SCREEN_WAVE_TEX =
        NeoEcoCompat.id("textures/block/ctm/compact_screen_wave.png");
    private static final ResourceLocation HUB_GLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/compact_hub_glow.png");
    private static final ResourceLocation TRIM_GLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_trim_glow.png");
    private static final ResourceLocation SNOW_OVERLAY_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_frost_snowflakes.png");
    private static final ResourceLocation FLAME_OVERLAY_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_preheat_flames.png");

    private static final float SCREEN_OUTSET = 0.5032f;
    private static final float HUB_OUTSET = 0.5028f;
    private static final float TRIM_OUTSET = 0.5024f;
    private static final float AMBIENT_OUTSET = 0.5018f;
    private static final int OFFLINE_GRAY_A = 0x5C6270;
    private static final int OFFLINE_GRAY_B = 0x4E5462;

    public CompactWorkstationRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(TieredWorkstationControllerBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(2.0D);
    }

    @Override
    public int getViewDistance() {
        return 72;
    }

    @Override
    public void render(
        TieredWorkstationControllerBlockEntity be,
        float partialTick,
        PoseStack poseStack,
        MultiBufferSource buffers,
        int packedLight,
        int packedOverlay
    ) {
        BlockState state = be.getBlockState();
        if (!state.getOptionalValue(TieredWorkstationBlock.FORMED).orElse(false)) {
            return;
        }
        Direction front = state.getOptionalValue(TieredWorkstationBlock.FACING).orElse(Direction.NORTH);
        boolean online = be.isOnlineVisual();
        boolean working = online && be.isWorking();
        boolean overclocked = online && be.isOverclocked();
        boolean overheated = online && be.isOverheated();
        boolean smartCooling = online && be.isSmartCoolingVisual();
        boolean manualCooling = online && !smartCooling && be.isRawActiveCooling();
        boolean manualPreheating = online && !smartCooling && be.isRawPreheating();

        long nowNanos = System.nanoTime();
        long prevNanos = be.getClientLastRenderNanos();
        float dt = prevNanos == 0L ? 0.016f : (float) Math.clamp((nowNanos - prevNanos) / 1_000_000_000.0D, 0.0D, 0.1D);
        be.setClientLastRenderNanos(nowNanos);

        double targetTemp = be.getTemperatureKelvin();
        double visualTemp = be.getClientVisualTemperature();
        if (!Double.isFinite(visualTemp) || prevNanos == 0L) {
            visualTemp = targetTemp;
        } else {
            visualTemp += (targetTemp - visualTemp) * Math.min(1.0D, dt * 4.5D);
        }
        be.setClientVisualTemperature(visualTemp);

        float speed = online ? ThermalColorPalette.flowSpeedTilesPerSecond(visualTemp, overclocked, working, overheated) : 0.0f;
        float phase = speed > 0.0f
            ? (be.getClientFlowPhase() + dt * speed) % 1.0f
            : be.getClientFlowPhase();
        be.setClientFlowPhase(phase);

        double timeSeconds = (nowNanos & 0xFFFFFFFFFFFFL) / 1_000_000_000.0D;
        int leadRgb, trailRgb, brightRgb;
        int screenAlpha, hubAlpha, trimAlpha, traceAlpha, dotAlpha, quadLight;

        if (!online) {
            leadRgb = OFFLINE_GRAY_A;
            trailRgb = OFFLINE_GRAY_B;
            brightRgb = OFFLINE_GRAY_A;
            screenAlpha = 135;
            hubAlpha = 115;
            trimAlpha = 105;
            traceAlpha = 110;
            dotAlpha = 110;
            quadLight = packedLight;
        } else {
            leadRgb = ThermalColorPalette.sampleRgb(visualTemp, overheated, timeSeconds);
            trailRgb = ThermalColorPalette.sampleTrailingRgb(visualTemp, overheated, timeSeconds);
            brightRgb = ThermalColorPalette.highlightRgb(leadRgb, 0.45f);
            float pulse = overclocked || working
                ? (float) (0.86D + 0.14D * Math.sin(timeSeconds * (working ? 5.2D : 2.6D)))
                : (float) (0.72D + 0.10D * Math.sin(timeSeconds * 1.8D));
            screenAlpha = Math.clamp(Math.round((working ? 240 : (overclocked ? 205 : 155)) * pulse), 100, 250);
            hubAlpha = Math.clamp(Math.round((working ? 225 : (overclocked ? 190 : 140)) * pulse), 95, 240);
            trimAlpha = Math.clamp(Math.round((working ? 195 : 155) * pulse), 95, 225);
            float traceGlow = overclocked ? (float) (0.55D + 0.45D * Math.sin(timeSeconds * 4.2D)) : 0.45f;
            float dotGlow = overclocked ? (float) (0.55D + 0.45D * Math.sin(timeSeconds * 4.2D + 1.8D)) : 0.45f;
            traceAlpha = Math.clamp(Math.round(screenAlpha * traceGlow), 70, 230);
            dotAlpha = Math.clamp(Math.round(screenAlpha * dotGlow), 70, 225);
            quadLight = LightTexture.FULL_BRIGHT;
        }

        Direction viewerRight = front.getCounterClockWise();
        Direction back = front.getOpposite();
        Vec3i f = front.getNormal();
        Vec3i r = viewerRight.getNormal();
        Vec3i b = back.getNormal();

        poseStack.pushPose();
        poseStack.translate(0.5f, 0.5f, 0.5f);
        PoseStack.Pose pose = poseStack.last();

        // 1. Controller Front LCD Screen animated temperature waveform
        VertexConsumer waveBuf = buffers.getBuffer(RenderType.entityTranslucent(SCREEN_WAVE_TEX));
        float scrHalf = 4.0f * PX;
        float u0 = 1.0f - phase;
        float u1 = u0 + 0.75f;
        emitGradientQuad(
            waveBuf, pose,
            f.getX() * SCREEN_OUTSET, 0.0f, f.getZ() * SCREEN_OUTSET,
            r.getX(), r.getY(), r.getZ(), scrHalf,
            0.0f, 1.0f, 0.0f, scrHalf,
            f.getX(), f.getY(), f.getZ(),
            u0, 4.0f * PX, u1, 12.0f * PX,
            leadRgb, trailRgb, screenAlpha, quadLight
        );

        // 2. Synchronized Temperature 1px Outer Chassis Pinstripe (all 5 exposed faces of 2x2x2 cube)
        //    + Companion front circuit traces
        VertexConsumer trimBuf = buffers.getBuffer(RenderType.entityTranslucent(TRIM_GLOW_TEX));
        renderCompactOuterPinstripe(trimBuf, pose, f, r, b, leadRgb, trailRgb, trimAlpha, quadLight);

        emitGradientQuad(
            trimBuf, pose,
            f.getX() * SCREEN_OUTSET + r.getX(), 1.5f * PX, f.getZ() * SCREEN_OUTSET + r.getZ(),
            r.getX(), r.getY(), r.getZ(), 2.0f * PX, 0.0f, 1.0f, 0.0f, 0.5f * PX,
            f.getX(), f.getY(), f.getZ(), 0, 0, 1, 1, leadRgb, brightRgb, traceAlpha, quadLight
        );
        emitGradientQuad(
            trimBuf, pose,
            f.getX() * SCREEN_OUTSET + r.getX() * (1.0f - 1.5f * PX), -1.0f + 1.5f * PX, f.getZ() * SCREEN_OUTSET + r.getZ() * (1.0f - 1.5f * PX),
            r.getX(), r.getY(), r.getZ(), 0.5f * PX, 0.0f, 1.0f, 0.0f, 0.5f * PX,
            f.getX(), f.getY(), f.getZ(), 0, 0, 1, 1, leadRgb, leadRgb, dotAlpha, quadLight
        );
        emitGradientQuad(
            trimBuf, pose,
            f.getX() * SCREEN_OUTSET + r.getX() * (1.0f + 1.5f * PX), -1.0f - 1.5f * PX, f.getZ() * SCREEN_OUTSET + r.getZ() * (1.0f + 1.5f * PX),
            r.getX(), r.getY(), r.getZ(), 0.5f * PX, 0.0f, 1.0f, 0.0f, 0.5f * PX,
            f.getX(), f.getY(), f.getZ(), 0, 0, 1, 1, trailRgb, trailRgb, dotAlpha, quadLight
        );

        // 3. 2x2 Face Center Cross-Hub Temperature Nodes
        VertexConsumer hubBuf = buffers.getBuffer(RenderType.entityTranslucent(HUB_GLOW_TEX));
        float hubHalf = 3.0f * PX;
        emitGradientQuad(hubBuf, pose,
            f.getX() * HUB_OUTSET + r.getX() * 0.5f, -0.5f, f.getZ() * HUB_OUTSET + r.getZ() * 0.5f,
            r.getX(), r.getY(), r.getZ(), hubHalf, 0, 1, 0, hubHalf,
            f.getX(), f.getY(), f.getZ(), 0, 0, 1, 1, leadRgb, trailRgb, hubAlpha, quadLight);
        emitGradientQuad(hubBuf, pose,
            r.getX() * 0.5f + b.getX() * 0.5f, HUB_OUTSET, r.getZ() * 0.5f + b.getZ() * 0.5f,
            r.getX(), r.getY(), r.getZ(), hubHalf, b.getX(), b.getY(), b.getZ(), hubHalf,
            0, 1, 0, 0, 0, 1, 1, leadRgb, trailRgb, hubAlpha, quadLight);
        float rightDist = 1.0f + HUB_OUTSET;
        emitGradientQuad(hubBuf, pose,
            r.getX() * rightDist + b.getX() * 0.5f, -0.5f, r.getZ() * rightDist + b.getZ() * 0.5f,
            b.getX(), b.getY(), b.getZ(), hubHalf, 0, 1, 0, hubHalf,
            r.getX(), r.getY(), r.getZ(), 0, 0, 1, 1, leadRgb, trailRgb, hubAlpha, quadLight);
        emitGradientQuad(hubBuf, pose,
            -r.getX() * HUB_OUTSET + b.getX() * 0.5f, -0.5f, -r.getZ() * HUB_OUTSET + b.getZ() * 0.5f,
            f.getX(), f.getY(), f.getZ(), hubHalf, 0, 1, 0, hubHalf,
            -r.getX(), -r.getY(), -r.getZ(), 0, 0, 1, 1, leadRgb, trailRgb, hubAlpha, quadLight);
        float backDist = 1.0f + HUB_OUTSET;
        emitGradientQuad(hubBuf, pose,
            r.getX() * 0.5f + b.getX() * backDist, -0.5f, r.getZ() * 0.5f + b.getZ() * backDist,
            -r.getX(), -r.getY(), -r.getZ(), hubHalf, 0, 1, 0, hubHalf,
            b.getX(), b.getY(), b.getZ(), 0, 0, 1, 1, leadRgb, trailRgb, hubAlpha, quadLight);

        // 4. Delicate Wavy Vertical-Wall Snowflake & Flame Overlays (no top/bottom animation; softer alpha)
        if (smartCooling) {
            VertexConsumer snowBuf = buffers.getBuffer(RenderType.entityTranslucent(SNOW_OVERLAY_TEX));
            float snowDrift = (float) ((timeSeconds * 0.058D) % 1.0D);
            float snowSway = (float) (Math.sin(timeSeconds * 0.50D) * 0.030D);
            float snowTintT = (float) (0.5D + 0.5D * Math.sin(timeSeconds * 0.85D));
            int snowA = ThermalColorPalette.lerpRgb(0x52C8FF, 0x8AA6FF, snowTintT);
            int snowB = ThermalColorPalette.lerpRgb(0x9CE2FF, 0xB8C6FF, snowTintT);
            int snowAlpha = Math.clamp(Math.round(72.0f * (0.90f + 0.10f * (float) Math.sin(timeSeconds * 1.2D))), 58, 84);
            renderCompactWallsAmbient(snowBuf, pose, f, r, b, 0, smartCooling,
                timeSeconds, snowSway, 1.0f - snowDrift, snowA, snowB, snowAlpha, LightTexture.FULL_BRIGHT);
        } else {
            if (manualCooling) {
                VertexConsumer snowBuf = buffers.getBuffer(RenderType.entityTranslucent(SNOW_OVERLAY_TEX));
                float snowDrift = (float) ((timeSeconds * 0.066D) % 1.0D);
                float snowSway = (float) (Math.sin(timeSeconds * 0.55D) * 0.032D);
                float snowTintT = (float) (0.5D + 0.5D * Math.sin(timeSeconds * 0.95D));
                int snowA = ThermalColorPalette.lerpRgb(0x4AC2FF, 0x849EFF, snowTintT);
                int snowB = ThermalColorPalette.lerpRgb(0x90DCFF, 0xB2C0FF, snowTintT);
                int snowAlpha = Math.clamp(Math.round(80.0f * (0.90f + 0.10f * (float) Math.sin(timeSeconds * 1.3D))), 66, 94);
                renderCompactWallsAmbient(snowBuf, pose, f, r, b, 1, false,
                    timeSeconds, snowSway, 1.0f - snowDrift, snowA, snowB, snowAlpha, LightTexture.FULL_BRIGHT);
            }
            if (manualPreheating) {
                VertexConsumer flameBuf = buffers.getBuffer(RenderType.entityTranslucent(FLAME_OVERLAY_TEX));
                float flameRise = (float) ((timeSeconds * 0.088D) % 1.0D);
                float flameSway = (float) (Math.sin(timeSeconds * 1.25D) * 0.024D);
                int flameAlpha = Math.clamp(Math.round(82.0f * (0.88f + 0.12f * (float) Math.sin(timeSeconds * 2.1D))), 66, 96);
                renderCompactWallsAmbient(flameBuf, pose, f, r, b, 2, false,
                    timeSeconds, flameSway, flameRise, 0xFF9C54, 0xFFC078, flameAlpha, LightTexture.FULL_BRIGHT);
            }
        }

        poseStack.popPose();
    }

    /**
     * Renders a sleek 1px temperature-reactive pinstripe inlaid on px 1..2 of the 2x2x2 Compact hull
     * across Front, Top, Back, Left, and Right faces.
     */
    private static void renderCompactOuterPinstripe(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float halfT = 0.5f * PX;
        float insetCenter = 1.5f * PX; // sits cleanly on Compact's outer bevel groove (px 1..2), clear of px 3..12 ports

        // Front 2x2: center (s=+0.5, y=-0.5, d=-TRIM_OUTSET)
        emitFrameRect(buf, pose,
            f.getX() * TRIM_OUTSET + r.getX() * 0.5f, -0.5f, f.getZ() * TRIM_OUTSET + r.getZ() * 0.5f,
            r.getX(), r.getY(), r.getZ(), 1.0f, 0, 1, 0, 1.0f,
            f.getX(), f.getY(), f.getZ(), insetCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);

        // Top 2x2: center (s=+0.5, y=+TRIM_OUTSET, d=+0.5)
        emitFrameRect(buf, pose,
            r.getX() * 0.5f + b.getX() * 0.5f, TRIM_OUTSET, r.getZ() * 0.5f + b.getZ() * 0.5f,
            r.getX(), r.getY(), r.getZ(), 1.0f, b.getX(), b.getY(), b.getZ(), 1.0f,
            0, 1, 0, insetCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);

        // Back 2x2: center (s=+0.5, y=-0.5, d=1+TRIM_OUTSET)
        float backDist = 1.0f + TRIM_OUTSET;
        emitFrameRect(buf, pose,
            r.getX() * 0.5f + b.getX() * backDist, -0.5f, r.getZ() * 0.5f + b.getZ() * backDist,
            -r.getX(), -r.getY(), -r.getZ(), 1.0f, 0, 1, 0, 1.0f,
            b.getX(), b.getY(), b.getZ(), insetCenter, halfT, 0.0f, trailRgb, leadRgb, alpha, light);

        // Right 2x2: center (s=1+TRIM_OUTSET, y=-0.5, d=+0.5)
        float rightDist = 1.0f + TRIM_OUTSET;
        emitFrameRect(buf, pose,
            r.getX() * rightDist + b.getX() * 0.5f, -0.5f, r.getZ() * rightDist + b.getZ() * 0.5f,
            b.getX(), b.getY(), b.getZ(), 1.0f, 0, 1, 0, 1.0f,
            r.getX(), r.getY(), r.getZ(), insetCenter, halfT, 0.0f, trailRgb, leadRgb, alpha, light);

        // Left 2x2: center (s=-TRIM_OUTSET, y=-0.5, d=+0.5)
        emitFrameRect(buf, pose,
            -r.getX() * TRIM_OUTSET + b.getX() * 0.5f, -0.5f, -r.getZ() * TRIM_OUTSET + b.getZ() * 0.5f,
            f.getX(), f.getY(), f.getZ(), 1.0f, 0, 1, 0, 1.0f,
            -r.getX(), -r.getY(), -r.getZ(), insetCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);
    }

    /**
     * Renders wavy ambient snow/flame overlays across ALL 4 vertical walls of the 2x2x2 Compact workstation
     * (NO top or bottom animation), framing the edges around every screen/bus/hatch faceplate!
     */
    private static void renderCompactWallsAmbient(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int mode, boolean hasSmartCooling,
        double timeSeconds, float uOffset, float vOffset,
        int colorA, int colorB, int alpha, int light
    ) {
        float m = 2.0f * PX; // clear of outer 1px temperature pinstripe at px 1..2
        float midY = -0.5f;
        float amp = 0.16f;

        // --- 1. Front 2x2 wall: margin framing around all 4 front panels (Controller, Companion, Bus, Companion) ---
        float fx = f.getX() * AMBIENT_OUTSET, fz = f.getZ() * AMBIENT_OUTSET;
        // Upper-left Controller [-0.5..+0.5]x[-0.5..+0.5]
        emitFunctionalBlockMargins(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            -0.5f, 0.5f, -0.5f, 0.5f, m, 0, 0, m, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Upper-right Companion [+0.5..+1.5]x[-0.5..+0.5]
        emitFunctionalBlockMargins(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            0.5f, 1.5f, -0.5f, 0.5f, 0, m, 0, m, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Lower-left Pattern Bus [-0.5..+0.5]x[-1.5..-0.5]
        emitFunctionalBlockMargins(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            -0.5f, 0.5f, -1.5f, -0.5f, m, 0, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Lower-right Companion [+0.5..+1.5]x[-1.5..-0.5]
        emitFunctionalBlockMargins(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            0.5f, 1.5f, -1.5f, -0.5f, 0, m, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 2. Right 2x2 wall (front column plain casing [-0.5..+0.5], back-upper casing, back-lower Output Hatch) ---
        float rightDist = 1.0f + AMBIENT_OUTSET;
        float rx = r.getX() * rightDist, rz = r.getZ() * rightDist;
        emitWavyAmbientRect(buf, pose, rx, 0, rz, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            -0.5f + m, 0.5f, -1.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, rx, 0, rz, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            0.5f, 1.5f - m, -0.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitFunctionalBlockMargins(buf, pose, rx, 0, rz, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            0.5f, 1.5f, -1.5f, -0.5f, 0, m, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 3. Left 2x2 wall (origin at back*0.5, axis=front in [-1..+1]: front col [0..+1] clean, back-lower Input Hatch, back-upper optional Smart Cooling) ---
        float lx = -r.getX() * AMBIENT_OUTSET + b.getX() * 0.5f;
        float lz = -r.getZ() * AMBIENT_OUTSET + b.getZ() * 0.5f;
        emitWavyAmbientRect(buf, pose, lx, 0, lz, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            0.0f, 1.0f - m, -1.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        if (!hasSmartCooling) {
            emitWavyAmbientRect(buf, pose, lx, 0, lz, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
                -1.0f + m, 0.0f, -0.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        } else {
            emitFunctionalBlockMargins(buf, pose, lx, 0, lz, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
                -1.0f, 0.0f, -0.5f, 0.5f, m, 0, 0, m, 3.0f * PX,
                mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        }
        emitFunctionalBlockMargins(buf, pose, lx, 0, lz, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            -1.0f, 0.0f, -1.5f, -0.5f, m, 0, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 4. Back 2x2 wall (axis=-r in [-1.5..+0.5]: upper-left casing [-1.5..-0.5], upper-right optional Smart Cooling [-0.5..+0.5], lower hatches) ---
        float backDist = 1.0f + AMBIENT_OUTSET;
        float bx = b.getX() * backDist, bz = b.getZ() * backDist;
        emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            -1.5f + m, -0.5f, -0.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        if (!hasSmartCooling) {
            emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f - m, -0.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        } else {
            emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f, -0.5f, 0.5f, 0, m, 0, m, 3.0f * PX,
                mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        }
        emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            -1.5f, -0.5f, -1.5f, -0.5f, m, 0, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            -0.5f, 0.5f, -1.5f, -0.5f, 0, m, m, 0, 3.0f * PX,
            mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
    }
}
