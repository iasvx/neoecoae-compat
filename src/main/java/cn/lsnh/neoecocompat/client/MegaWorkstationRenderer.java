package cn.lsnh.neoecocompat.client;

import cn.lsnh.neoecocompat.ModBlocks;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationControllerBlockEntity;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationStructure;
import cn.lsnh.neoecocompat.workstation.WorkstationTier;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import static cn.lsnh.neoecocompat.client.WorkstationAmbientHelper.*;

/**
 * Lightweight 60fps BlockEntityRenderer for the Mega Integrated Working Station (5x3x3).
 * Renders:
 *  1. Overclock-gated left-to-right flowing Superconducting Matrix Core stream (stationary when overclock OFF)
 *  2. Temperature-reactive Core Docking Rim around all 4 exposed core windows
 *  3. Temperature-reactive 1px Outer Chassis Pinstripe across all 5 exposed faces
 *  4. Panoramic Controller front visor & top dorsal conduit glow
 *  5. Soft undulating vertical-wall snowflake / flame overlays (no top/bottom animation, gentle feathered wave
 *     boundary at the midline, plus subtle framing along functional back-port edges)
 *  6. Flat unlit slate-gray offline state when disconnected from ME or unpowered
 */
public final class MegaWorkstationRenderer implements BlockEntityRenderer<TieredWorkstationControllerBlockEntity> {
    private static final ResourceLocation CORE_FLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_core_flow_stream.png");
    private static final ResourceLocation CORE_SPECULAR_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_core_flow_specular.png");
    private static final ResourceLocation VISOR_GLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_controller_visor_glow.png");
    private static final ResourceLocation TOP_GLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_controller_top_glow.png");
    private static final ResourceLocation TRIM_GLOW_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_trim_glow.png");
    private static final ResourceLocation SNOW_OVERLAY_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_frost_snowflakes.png");
    private static final ResourceLocation FLAME_OVERLAY_TEX =
        NeoEcoCompat.id("textures/block/ctm/mega_preheat_flames.png");

    private static final float BEZEL_INSET = 2.0f * PX;
    private static final float STREAM_OUTSET = 0.5032f;
    private static final float SPECULAR_OUTSET = 0.5044f;
    private static final float VISOR_OUTSET = 0.5038f;
    private static final float TRIM_OUTSET = 0.5024f;
    private static final float DOCK_RIM_OUTSET = 0.5030f;
    private static final float AMBIENT_OUTSET = 0.5018f;
    private static final float TILES_PER_BLOCK = 0.5f;
    private static final int OFFLINE_GRAY_A = 0x5C6270;
    private static final int OFFLINE_GRAY_B = 0x4E5462;
    private static final int OFFLINE_SPEC   = 0x7A808E;

    public MegaWorkstationRenderer(BlockEntityRendererProvider.Context context) {}

    @Override
    public AABB getRenderBoundingBox(TieredWorkstationControllerBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).inflate(3.5D);
    }

    @Override
    public int getViewDistance() {
        return 96;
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
        int leadRgb, trailRgb, specLeadRgb, specTrailRgb;
        int mainAlpha, specAlpha, visorAlpha, dockRimAlpha, chassisTrimAlpha;
        int quadLight;

        if (!online) {
            leadRgb = OFFLINE_GRAY_A;
            trailRgb = OFFLINE_GRAY_B;
            specLeadRgb = OFFLINE_SPEC;
            specTrailRgb = OFFLINE_GRAY_A;
            mainAlpha = 145;
            specAlpha = 95;
            visorAlpha = 140;
            dockRimAlpha = 115;
            chassisTrimAlpha = 105;
            quadLight = packedLight;
        } else {
            leadRgb = ThermalColorPalette.sampleRgb(visualTemp, overheated, timeSeconds);
            trailRgb = ThermalColorPalette.sampleTrailingRgb(visualTemp, overheated, timeSeconds);
            specLeadRgb = ThermalColorPalette.highlightRgb(leadRgb, working ? 0.72f : 0.48f);
            specTrailRgb = ThermalColorPalette.highlightRgb(trailRgb, working ? 0.72f : 0.48f);
            float breathe = working ? 1.0f : (float) (0.80D + 0.12D * Math.sin(timeSeconds * 2.4D));
            mainAlpha = Math.clamp(Math.round((working ? 245 : (overclocked ? 215 : 185)) * breathe), 115, 255);
            specAlpha = Math.clamp(Math.round((working ? 240 : (overclocked ? 180 : 140)) * breathe), 85, 255);
            visorAlpha = Math.clamp(Math.round((working ? 250 : 215) * breathe), 140, 255);
            dockRimAlpha = Math.clamp(Math.round((working ? 220 : 180) * breathe), 110, 240);
            chassisTrimAlpha = Math.clamp(Math.round((working ? 195 : 155) * breathe), 95, 225);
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

        float halfW3 = 1.5f - BEZEL_INSET;
        float halfH1 = 0.5f - BEZEL_INSET;
        float span3Tiles = (halfW3 * 2.0f) * TILES_PER_BLOCK;
        float span1Tiles = (halfH1 * 2.0f) * TILES_PER_BLOCK;

        // 1. Primary flowing plasma & diamond stream across Front (3-wide), Top (3-wide), and Left/Right ports
        VertexConsumer streamBuf = buffers.getBuffer(RenderType.entityTranslucent(CORE_FLOW_TEX));
        renderCoreWindows(streamBuf, pose, f, r, b, STREAM_OUTSET, halfW3, halfH1, span3Tiles, span1Tiles,
            phase, leadRgb, trailRgb, mainAlpha, quadLight);

        // 2. White-hot crystal/chevron specular core layer
        VertexConsumer specBuf = buffers.getBuffer(RenderType.entityTranslucent(CORE_SPECULAR_TEX));
        renderCoreWindows(specBuf, pose, f, r, b, SPECULAR_OUTSET, halfW3, halfH1, span3Tiles, span1Tiles,
            phase, specLeadRgb, specTrailRgb, specAlpha, quadLight);

        // 3. Temperature-reactive Outer 5x3x3 Chassis Pinstripe + Core Docking Rim Glow
        VertexConsumer trimBuf = buffers.getBuffer(RenderType.entityTranslucent(TRIM_GLOW_TEX));
        renderOuterChassisPinstripe(trimBuf, pose, f, r, b, leadRgb, trailRgb, chassisTrimAlpha, quadLight);
        renderCoreDockingRims(trimBuf, pose, f, r, b, leadRgb, trailRgb, dockRimAlpha, quadLight);

        // 4. Delicate Wavy Vertical-Wall Snowflake & Flame Overlays (no top/bottom animation; softer alpha)
        if (smartCooling || manualCooling || manualPreheating) {
            Level level = be.getLevel();
            BlockPos cPos = be.getBlockPos();
            boolean midBackIsCasing = level != null && level.getBlockState(
                TieredWorkstationStructure.toWorld(cPos, front, 1, 1, 2, WorkstationTier.MEGA)).is(ModBlocks.MEGA_CASING.get());
            boolean topBackIsCasing = level != null && level.getBlockState(
                TieredWorkstationStructure.toWorld(cPos, front, 1, 2, 2, WorkstationTier.MEGA)).is(ModBlocks.MEGA_CASING.get());

            if (smartCooling) {
                VertexConsumer snowBuf = buffers.getBuffer(RenderType.entityTranslucent(SNOW_OVERLAY_TEX));
                float snowDrift = (float) ((timeSeconds * 0.058D) % 1.0D);
                float snowSway = (float) (Math.sin(timeSeconds * 0.50D) * 0.030D);
                float snowTintT = (float) (0.5D + 0.5D * Math.sin(timeSeconds * 0.85D));
                int snowA = ThermalColorPalette.lerpRgb(0x52C8FF, 0x8AA6FF, snowTintT);
                int snowB = ThermalColorPalette.lerpRgb(0x9CE2FF, 0xB8C6FF, snowTintT);
                int snowAlpha = Math.clamp(Math.round(72.0f * (0.90f + 0.10f * (float) Math.sin(timeSeconds * 1.2D))), 58, 84);
                renderMegaWallsAmbient(snowBuf, pose, f, r, b, 0, midBackIsCasing, topBackIsCasing,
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
                    renderMegaWallsAmbient(snowBuf, pose, f, r, b, 1, midBackIsCasing, topBackIsCasing,
                        timeSeconds, snowSway, 1.0f - snowDrift, snowA, snowB, snowAlpha, LightTexture.FULL_BRIGHT);
                }
                if (manualPreheating) {
                    VertexConsumer flameBuf = buffers.getBuffer(RenderType.entityTranslucent(FLAME_OVERLAY_TEX));
                    float flameRise = (float) ((timeSeconds * 0.088D) % 1.0D);
                    float flameSway = (float) (Math.sin(timeSeconds * 1.25D) * 0.024D);
                    int flameAlpha = Math.clamp(Math.round(82.0f * (0.88f + 0.12f * (float) Math.sin(timeSeconds * 2.1D))), 66, 96);
                    renderMegaWallsAmbient(flameBuf, pose, f, r, b, 2, midBackIsCasing, topBackIsCasing,
                        timeSeconds, flameSway, flameRise, 0xFF9C54, 0xFFC078, flameAlpha, LightTexture.FULL_BRIGHT);
                }
            }
        }

        // 5. Mega Controller front panoramic visor glow
        VertexConsumer visorBuf = buffers.getBuffer(RenderType.entityTranslucent(VISOR_GLOW_TEX));
        emitGradientQuad(
            visorBuf, pose,
            f.getX() * VISOR_OUTSET, f.getY() * VISOR_OUTSET, f.getZ() * VISOR_OUTSET,
            r.getX(), r.getY(), r.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f, 0.5f,
            f.getX(), f.getY(), f.getZ(),
            0.0f, 0.0f, 1.0f, 1.0f,
            leadRgb, trailRgb, visorAlpha, quadLight
        );

        // 6. Mega Controller top dorsal bridge glow
        VertexConsumer topBuf = buffers.getBuffer(RenderType.entityTranslucent(TOP_GLOW_TEX));
        emitGradientQuad(
            topBuf, pose,
            0.0f, VISOR_OUTSET, 0.0f,
            r.getX(), r.getY(), r.getZ(), 0.5f,
            b.getX(), b.getY(), b.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f,
            0.0f, 1.0f, 1.0f, 0.0f,
            leadRgb, trailRgb, visorAlpha, quadLight
        );

        poseStack.popPose();
    }

    /**
     * Renders wavy ambient snow/flame overlays across the 4 vertical walls of the 5x3x3 Mega hull
     * (NO top or bottom animation), including delicate edge margins around back functional hatches/buses!
     */
    private static void renderMegaWallsAmbient(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int mode, boolean midBackIsCasing, boolean topBackIsCasing,
        double timeSeconds, float uOffset, float vOffset,
        int colorA, int colorB, int alpha, int light
    ) {
        float m = 3.0f * PX;
        float e = 1.0f * PX;
        float midY = -1.0f;
        float amp = 0.22f;

        // --- 1. Front 5x3 wall (avoids 3x1 core [-1.5..+1.5]x[-1.5..-0.5] and controller visor [-0.5..+0.5]x[-0.5..+0.5]) ---
        float fx = f.getX() * AMBIENT_OUTSET, fz = f.getZ() * AMBIENT_OUTSET;
        // Left & right full-height flank columns (x in [-2.5+m..-1.5-e] and [+1.5+e..+2.5-m], y in [-2.5+m..+0.5-m])
        emitWavyAmbientRect(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            -2.5f + m, -1.5f - e, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            1.5f + e, 2.5f - m, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Upper center-flank wings beside controller ([-1.5-e..-0.5-e] & [+0.5+e..+1.5+e], y in [-0.5+e..+0.5-m])
        emitWavyAmbientRect(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            -1.5f - e, -0.5f - e, -0.5f + e, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            0.5f + e, 1.5f + e, -0.5f + e, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Bottom center 3-wide apron directly below core ([-1.5-e..+1.5+e], y in [-2.5+m..-1.5-e])
        emitWavyAmbientRect(buf, pose, fx, 0, fz, r.getX(), r.getY(), r.getZ(), f.getX(), f.getY(), f.getZ(),
            -1.5f - e, 1.5f + e, -2.5f + m, -1.5f - e, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 2. Right 3x3 wall (avoids 1x1 side core [+0.5..+1.5]x[-1.5..-0.5]) ---
        float sideDist = 2.0f + AMBIENT_OUTSET;
        float rxPos = r.getX() * sideDist, rzPos = r.getZ() * sideDist;
        // Front & back full-height columns
        emitWavyAmbientRect(buf, pose, rxPos, 0, rzPos, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            -0.5f + m, 0.5f - e, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, rxPos, 0, rzPos, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            1.5f + e, 2.5f - m, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Center column above & below side core
        emitWavyAmbientRect(buf, pose, rxPos, 0, rzPos, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            0.5f - e, 1.5f + e, -0.5f + e, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, rxPos, 0, rzPos, b.getX(), b.getY(), b.getZ(), r.getX(), r.getY(), r.getZ(),
            0.5f - e, 1.5f + e, -2.5f + m, -1.5f - e, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 3. Left 3x3 wall (origin at back*1, axis=front in [-1.5..+1.5], avoids core [-0.5..+0.5]x[-1.5..-0.5]) ---
        float lxPos = b.getX() - r.getX() * sideDist, lzPos = b.getZ() - r.getZ() * sideDist;
        emitWavyAmbientRect(buf, pose, lxPos, 0, lzPos, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            -1.5f + m, -0.5f - e, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, lxPos, 0, lzPos, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            0.5f + e, 1.5f - m, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, lxPos, 0, lzPos, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            -0.5f - e, 0.5f + e, -0.5f + e, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, lxPos, 0, lzPos, f.getX(), f.getY(), f.getZ(), -r.getX(), -r.getY(), -r.getZ(),
            -0.5f - e, 0.5f + e, -2.5f + m, -1.5f - e, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);

        // --- 4. Back 5x3 wall (full casing columns + dynamic center casings + subtle edge framing on functional ports!) ---
        float backDist = 2.0f + AMBIENT_OUTSET;
        float bx = b.getX() * backDist, bz = b.getZ() * backDist;
        // Far-left & far-right full-height casing columns
        emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            -2.5f + m, -1.5f, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            1.5f, 2.5f - m, -2.5f + m, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Mid-left & mid-right upper-2-block casings above Output/Input hatches
        emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            -1.5f, -0.5f, -1.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
            0.5f, 1.5f, -1.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        // Back center top (1,2,2) & middle (1,1,2): full snow/flame if plain casing, or clean border margins if functional!
        if (topBackIsCasing) {
            emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f, -0.5f, 0.5f - m, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        } else {
            emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f, -0.5f, 0.5f, 0, 0, 0, m, 3.0f * PX,
                mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        }
        if (midBackIsCasing) {
            emitWavyAmbientRect(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f, -1.5f, -0.5f, mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        } else {
            emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                -0.5f, 0.5f, -1.5f, -0.5f, 0, 0, 0, 0, 3.0f * PX,
                mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        }
        // Subtle margin framing around bottom-center 3 functional blocks (Output Hatch, Pattern Bus #1, Input Hatch)
        for (int cx = -1; cx <= 1; cx++) {
            emitFunctionalBlockMargins(buf, pose, bx, 0, bz, -r.getX(), -r.getY(), -r.getZ(), b.getX(), b.getY(), b.getZ(),
                cx - 0.5f, cx + 0.5f, -2.5f, -1.5f, 0, 0, m, 0, 3.0f * PX,
                mode, midY, amp, timeSeconds, uOffset, vOffset, colorA, colorB, alpha, light);
        }
    }

    private static void renderCoreWindows(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        float outset, float halfW3, float halfH1,
        float span3Tiles, float span1Tiles, float phase,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float u0Wide = 1.0f - phase;
        float u1Wide = u0Wide + span3Tiles;
        float vTop = BEZEL_INSET;
        float vBot = 1.0f - BEZEL_INSET;

        emitGradientQuad(buf, pose,
            f.getX() * outset, -1.0f, f.getZ() * outset,
            r.getX(), r.getY(), r.getZ(), halfW3, 0.0f, 1.0f, 0.0f, halfH1,
            f.getX(), f.getY(), f.getZ(), u0Wide, vTop, u1Wide, vBot, leadRgb, trailRgb, alpha, light);

        emitGradientQuad(buf, pose,
            b.getX(), outset, b.getZ(),
            r.getX(), r.getY(), r.getZ(), halfW3, b.getX(), b.getY(), b.getZ(), halfH1,
            0.0f, 1.0f, 0.0f, u0Wide, vTop, u1Wide, vBot, leadRgb, trailRgb, alpha, light);

        float sideDist = 2.0f + outset;
        float u0Side = 1.0f - phase;
        float u1Side = u0Side + span1Tiles;
        emitGradientQuad(buf, pose,
            b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), halfH1, 0.0f, 1.0f, 0.0f, halfH1,
            r.getX(), r.getY(), r.getZ(), u0Side, vTop, u1Side, vBot, leadRgb, trailRgb, alpha, light);

        emitGradientQuad(buf, pose,
            b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), halfH1, 0.0f, 1.0f, 0.0f, halfH1,
            -r.getX(), -r.getY(), -r.getZ(), u0Side, vTop, u1Side, vBot, leadRgb, trailRgb, alpha, light);
    }

    private static void renderCoreDockingRims(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float halfT = 0.5f * PX;
        float rimCenter = 0.5f * PX;

        emitFrameRect(buf, pose, f.getX() * DOCK_RIM_OUTSET, -1.0f, f.getZ() * DOCK_RIM_OUTSET,
            r.getX(), r.getY(), r.getZ(), 1.5f, 0.0f, 1.0f, 0.0f, 0.5f,
            f.getX(), f.getY(), f.getZ(), rimCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);

        emitFrameRect(buf, pose, b.getX(), DOCK_RIM_OUTSET, b.getZ(),
            r.getX(), r.getY(), r.getZ(), 1.5f, b.getX(), b.getY(), b.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f, rimCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);

        float sideDist = 2.0f + DOCK_RIM_OUTSET;
        emitFrameRect(buf, pose, b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), 0.5f, 0.0f, 1.0f, 0.0f, 0.5f,
            r.getX(), r.getY(), r.getZ(), rimCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);
        emitFrameRect(buf, pose, b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), 0.5f, 0.0f, 1.0f, 0.0f, 0.5f,
            -r.getX(), -r.getY(), -r.getZ(), rimCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);
    }

    private static void renderOuterChassisPinstripe(
        VertexConsumer buf, PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float halfT = 0.5f * PX;
        float insetCenter = 2.5f * PX;
        float crestGapHalf = 0.5f - 2.0f * PX;

        emitFrameRect(buf, pose, f.getX() * TRIM_OUTSET, -1.0f, f.getZ() * TRIM_OUTSET,
            r.getX(), r.getY(), r.getZ(), 2.5f, 0.0f, 1.0f, 0.0f, 1.5f,
            f.getX(), f.getY(), f.getZ(), insetCenter, halfT, crestGapHalf, leadRgb, trailRgb, alpha, light);

        emitFrameRectSplitBottom(buf, pose, b.getX(), TRIM_OUTSET, b.getZ(),
            r.getX(), r.getY(), r.getZ(), 2.5f, b.getX(), b.getY(), b.getZ(), 1.5f,
            0.0f, 1.0f, 0.0f, insetCenter, halfT, crestGapHalf, leadRgb, trailRgb, alpha, light);

        float backDist = 2.0f + TRIM_OUTSET;
        emitFrameRect(buf, pose, b.getX() * backDist, -1.0f, b.getZ() * backDist,
            -r.getX(), -r.getY(), -r.getZ(), 2.5f, 0.0f, 1.0f, 0.0f, 1.5f,
            b.getX(), b.getY(), b.getZ(), insetCenter, halfT, 0.0f, trailRgb, leadRgb, alpha, light);

        float sideDist = 2.0f + TRIM_OUTSET;
        emitFrameRect(buf, pose, b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), 1.5f, 0.0f, 1.0f, 0.0f, 1.5f,
            r.getX(), r.getY(), r.getZ(), insetCenter, halfT, 0.0f, trailRgb, leadRgb, alpha, light);

        emitFrameRect(buf, pose, b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), 1.5f, 0.0f, 1.0f, 0.0f, 1.5f,
            -r.getX(), -r.getY(), -r.getZ(), insetCenter, halfT, 0.0f, leadRgb, trailRgb, alpha, light);
    }
}
