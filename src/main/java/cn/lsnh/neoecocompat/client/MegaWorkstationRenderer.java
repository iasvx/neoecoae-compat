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
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/**
 * Lightweight 60fps BlockEntityRenderer for the Mega Integrated Working Station.
 * Renders:
 *  1. Continuous left-to-right flowing Superconducting Matrix Core stream (with dual-tone HSV thermal gradient)
 *  2. Temperature-reactive Core Docking Rim around all 4 exposed core windows
 *  3. Temperature-reactive 1px Outer Chassis Pinstripe across all 5 exposed faces of the 5x3x3 hull
 *  4. Panoramic Controller front visor & top dorsal conduit glow
 *
 * Uses a single renderer attached only to MEGA_CONTROLLER (zero chunk rebuilds when temperature changes).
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

    private static final float PX = 1.0f / 16.0f;
    private static final float BEZEL_INSET = 2.0f * PX;
    private static final float STREAM_OUTSET = 0.5032f;
    private static final float SPECULAR_OUTSET = 0.5044f;
    private static final float VISOR_OUTSET = 0.5038f;
    private static final float TRIM_OUTSET = 0.5024f;
    private static final float DOCK_RIM_OUTSET = 0.5030f;
    private static final float TILES_PER_BLOCK = 0.5f; // 32x16 texture spans 2 blocks seamlessly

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
        boolean working = be.isWorking();
        boolean overheated = be.isOverheated();

        // Smooth frame-delta visual temperature interpolation & continuous phase integration
        long nowNanos = System.nanoTime();
        long prevNanos = be.getClientLastRenderNanos();
        float dt = prevNanos == 0L ? 0.016f : (float) Math.clamp((nowNanos - prevNanos) / 1_000_000_000.0D, 0.0D, 0.1D);
        be.setClientLastRenderNanos(nowNanos);

        double targetTemp = be.getTemperatureKelvin();
        double visualTemp = be.getClientVisualTemperature();
        if (!Double.isFinite(visualTemp) || prevNanos == 0L) {
            visualTemp = targetTemp;
        } else {
            double alpha = Math.min(1.0D, dt * 4.5D);
            visualTemp += (targetTemp - visualTemp) * alpha;
        }
        be.setClientVisualTemperature(visualTemp);

        float speed = ThermalColorPalette.flowSpeedTilesPerSecond(visualTemp, working, overheated);
        float phase = (be.getClientFlowPhase() + dt * speed) % 1.0f;
        be.setClientFlowPhase(phase);

        double timeSeconds = (nowNanos & 0xFFFFFFFFFFFFL) / 1_000_000_000.0D;
        int leadRgb = ThermalColorPalette.sampleRgb(visualTemp, overheated, timeSeconds);
        int trailRgb = ThermalColorPalette.sampleTrailingRgb(visualTemp, overheated, timeSeconds);
        int specLeadRgb = ThermalColorPalette.highlightRgb(leadRgb, working ? 0.72f : 0.48f);
        int specTrailRgb = ThermalColorPalette.highlightRgb(trailRgb, working ? 0.72f : 0.48f);

        float breathe = working ? 1.0f : (float) (0.80D + 0.12D * Math.sin(timeSeconds * 2.4D));
        int mainAlpha = Math.clamp(Math.round((working ? 245 : 210) * breathe), 120, 255);
        int specAlpha = Math.clamp(Math.round((working ? 240 : 175) * breathe), 90, 255);
        int visorAlpha = Math.clamp(Math.round((working ? 250 : 215) * breathe), 140, 255);
        int dockRimAlpha = Math.clamp(Math.round((working ? 220 : 180) * breathe), 110, 240);
        int chassisTrimAlpha = Math.clamp(Math.round((working ? 195 : 155) * breathe), 95, 225);

        // Basis vectors relative to controller center (0.5, 0.5, 0.5):
        // viewerRight = front.getCounterClockWise() -> standing in front looking at machine, +viewerRight is RIGHT!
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
            phase, leadRgb, trailRgb, mainAlpha);

        // 2. White-hot crystal/chevron specular core layer
        VertexConsumer specBuf = buffers.getBuffer(RenderType.entityTranslucent(CORE_SPECULAR_TEX));
        renderCoreWindows(specBuf, pose, f, r, b, SPECULAR_OUTSET, halfW3, halfH1, span3Tiles, span1Tiles,
            phase, specLeadRgb, specTrailRgb, specAlpha);

        // 3. Temperature-reactive Outer 5x3x3 Chassis Pinstripe + Core Docking Rim Glow
        VertexConsumer trimBuf = buffers.getBuffer(RenderType.entityTranslucent(TRIM_GLOW_TEX));
        renderOuterChassisPinstripe(trimBuf, pose, f, r, b, leadRgb, trailRgb, chassisTrimAlpha);
        renderCoreDockingRims(trimBuf, pose, f, r, b, leadRgb, trailRgb, dockRimAlpha);

        // 4. Mega Controller front panoramic visor glow
        VertexConsumer visorBuf = buffers.getBuffer(RenderType.entityTranslucent(VISOR_GLOW_TEX));
        emitGradientQuad(
            visorBuf, pose,
            f.getX() * VISOR_OUTSET, f.getY() * VISOR_OUTSET, f.getZ() * VISOR_OUTSET,
            r.getX(), r.getY(), r.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f, 0.5f,
            f.getX(), f.getY(), f.getZ(),
            0.0f, 0.0f, 1.0f, 1.0f,
            leadRgb, trailRgb, visorAlpha
        );

        // 5. Mega Controller top dorsal bridge glow (aligned so v=0 sits at front crest, v=1 joins top core conduit)
        VertexConsumer topBuf = buffers.getBuffer(RenderType.entityTranslucent(TOP_GLOW_TEX));
        emitGradientQuad(
            topBuf, pose,
            0.0f, VISOR_OUTSET, 0.0f,
            r.getX(), r.getY(), r.getZ(), 0.5f,
            b.getX(), b.getY(), b.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f,
            0.0f, 1.0f, 1.0f, 0.0f,
            leadRgb, trailRgb, visorAlpha
        );

        poseStack.popPose();
    }

    private static void renderCoreWindows(
        VertexConsumer buf,
        PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        float outset,
        float halfW3, float halfH1,
        float span3Tiles, float span1Tiles,
        float phase,
        int leadRgb, int trailRgb, int alpha
    ) {
        float u0Wide = 1.0f - phase;
        float u1Wide = u0Wide + span3Tiles;
        float vTop = BEZEL_INSET;
        float vBot = 1.0f - BEZEL_INSET;

        // A. Front 3-wide core window
        emitGradientQuad(
            buf, pose,
            f.getX() * outset, -1.0f, f.getZ() * outset,
            r.getX(), r.getY(), r.getZ(), halfW3,
            0.0f, 1.0f, 0.0f, halfH1,
            f.getX(), f.getY(), f.getZ(),
            u0Wide, vTop, u1Wide, vBot,
            leadRgb, trailRgb, alpha
        );

        // B. Top 3-wide dorsal core spine (synchronized left-to-right flow with front core in all 4 facings!)
        emitGradientQuad(
            buf, pose,
            b.getX(), outset, b.getZ(),
            r.getX(), r.getY(), r.getZ(), halfW3,
            b.getX(), b.getY(), b.getZ(), halfH1,
            0.0f, 1.0f, 0.0f,
            u0Wide, vTop, u1Wide, vBot,
            leadRgb, trailRgb, alpha
        );

        // C. Right side exposed core port
        float sideDist = 2.0f + outset;
        float u0Side = 1.0f - phase;
        float u1Side = u0Side + span1Tiles;
        emitGradientQuad(
            buf, pose,
            b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), halfH1,
            0.0f, 1.0f, 0.0f, halfH1,
            r.getX(), r.getY(), r.getZ(),
            u0Side, vTop, u1Side, vBot,
            leadRgb, trailRgb, alpha
        );

        // D. Left side exposed core port
        emitGradientQuad(
            buf, pose,
            b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), halfH1,
            0.0f, 1.0f, 0.0f, halfH1,
            -r.getX(), -r.getY(), -r.getZ(),
            u0Side, vTop, u1Side, vBot,
            leadRgb, trailRgb, alpha
        );
    }

    /**
     * Renders a crisp 1px glowing temperature rim framing the perimeter of all 4 exposed Mega Core windows
     * (hugging px 0..1 right at the core-to-casing docking collar).
     */
    private static void renderCoreDockingRims(
        VertexConsumer buf,
        PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int leadRgb, int trailRgb, int alpha
    ) {
        float halfT = 0.5f * PX;
        float rimCenter = 0.5f * PX; // sits in [0..1px] right along the outer core bezel seam

        // 1. Front 3-wide core rim (dy = -1, width = 3, height = 1)
        emitFrameRect(
            buf, pose,
            f.getX() * DOCK_RIM_OUTSET, -1.0f, f.getZ() * DOCK_RIM_OUTSET,
            r.getX(), r.getY(), r.getZ(), 1.5f,
            0.0f, 1.0f, 0.0f, 0.5f,
            f.getX(), f.getY(), f.getZ(),
            rimCenter, halfT, 0.0f,
            leadRgb, trailRgb, alpha
        );

        // 2. Top 3-wide dorsal core rim (dy = 0, dz = 1, width = 3, depth = 1)
        emitFrameRect(
            buf, pose,
            b.getX(), DOCK_RIM_OUTSET, b.getZ(),
            r.getX(), r.getY(), r.getZ(), 1.5f,
            b.getX(), b.getY(), b.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f,
            rimCenter, halfT, 0.0f,
            leadRgb, trailRgb, alpha
        );

        // 3. Right & Left 1x1 side core rims
        float sideDist = 2.0f + DOCK_RIM_OUTSET;
        emitFrameRect(
            buf, pose,
            b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f, 0.5f,
            r.getX(), r.getY(), r.getZ(),
            rimCenter, halfT, 0.0f,
            leadRgb, trailRgb, alpha
        );
        emitFrameRect(
            buf, pose,
            b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), 0.5f,
            0.0f, 1.0f, 0.0f, 0.5f,
            -r.getX(), -r.getY(), -r.getZ(),
            rimCenter, halfT, 0.0f,
            leadRgb, trailRgb, alpha
        );
    }

    /**
     * Renders the 1px continuous temperature-reactive pinstripe inlaid at px 2..3 of the 5x3x3 porcelain hull
     * across Front, Top, Back, Left, and Right faces — splitting seamlessly around the elevated Controller crown.
     */
    private static void renderOuterChassisPinstripe(
        VertexConsumer buf,
        PoseStack.Pose pose,
        Vec3i f, Vec3i r, Vec3i b,
        int leadRgb, int trailRgb, int alpha
    ) {
        float halfT = 0.5f * PX;
        float insetCenter = 2.5f * PX; // sits cleanly inside px 2..3 (the recessed groove on mega_casing!)
        float crestGapHalf = 0.5f - 2.0f * PX; // controller crown spans x=2..13 on the center block

        // 1. Front 5x3 face (center at dy=-1, d=-TRIM_OUTSET; top edge splits around controller crown)
        emitFrameRect(
            buf, pose,
            f.getX() * TRIM_OUTSET, -1.0f, f.getZ() * TRIM_OUTSET,
            r.getX(), r.getY(), r.getZ(), 2.5f,
            0.0f, 1.0f, 0.0f, 1.5f,
            f.getX(), f.getY(), f.getZ(),
            insetCenter, halfT, crestGapHalf,
            leadRgb, trailRgb, alpha
        );

        // 2. Top 5x3 face (center at y=+TRIM_OUTSET, d=+1; bottom/front edge splits around controller crown)
        // Here +U = back, so front edge is the -U (bottom) edge!
        emitFrameRectSplitBottom(
            buf, pose,
            b.getX(), TRIM_OUTSET, b.getZ(),
            r.getX(), r.getY(), r.getZ(), 2.5f,
            b.getX(), b.getY(), b.getZ(), 1.5f,
            0.0f, 1.0f, 0.0f,
            insetCenter, halfT, crestGapHalf,
            leadRgb, trailRgb, alpha
        );

        // 3. Back 5x3 face (center at dy=-1, d=2 + TRIM_OUTSET; normal = back, right = -viewerRight, up = +Y)
        float backDist = 2.0f + TRIM_OUTSET;
        emitFrameRect(
            buf, pose,
            b.getX() * backDist, -1.0f, b.getZ() * backDist,
            -r.getX(), -r.getY(), -r.getZ(), 2.5f,
            0.0f, 1.0f, 0.0f, 1.5f,
            b.getX(), b.getY(), b.getZ(),
            insetCenter, halfT, 0.0f,
            trailRgb, leadRgb, alpha
        );

        // 4. Right 3x3 face (center at dy=-1, d=+1, s=2 + TRIM_OUTSET; normal = +viewerRight, right = back, up = +Y)
        float sideDist = 2.0f + TRIM_OUTSET;
        emitFrameRect(
            buf, pose,
            b.getX() + r.getX() * sideDist, -1.0f, b.getZ() + r.getZ() * sideDist,
            b.getX(), b.getY(), b.getZ(), 1.5f,
            0.0f, 1.0f, 0.0f, 1.5f,
            r.getX(), r.getY(), r.getZ(),
            insetCenter, halfT, 0.0f,
            trailRgb, leadRgb, alpha
        );

        // 5. Left 3x3 face (center at dy=-1, d=+1, s=-(2 + TRIM_OUTSET); normal = -viewerRight, right = front, up = +Y)
        emitFrameRect(
            buf, pose,
            b.getX() - r.getX() * sideDist, -1.0f, b.getZ() - r.getZ() * sideDist,
            f.getX(), f.getY(), f.getZ(), 1.5f,
            0.0f, 1.0f, 0.0f, 1.5f,
            -r.getX(), -r.getY(), -r.getZ(),
            insetCenter, halfT, 0.0f,
            leadRgb, trailRgb, alpha
        );
    }

    /**
     * Emits a rectangular 4-edge light frame inset from a face of size (2*halfW x 2*halfH).
     * If topGapHalf > 0, splits the +U (top) edge around [-topGapHalf, +topGapHalf].
     */
    private static void emitFrameRect(
        VertexConsumer buf, PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float insetCenter, float halfT, float topGapHalf,
        int leadRgb, int trailRgb, int alpha
    ) {
        float innerW = halfW - insetCenter + halfT;
        float innerH = halfH - insetCenter - halfT;
        float edgeY = halfH - insetCenter;
        float edgeX = halfW - insetCenter;

        // Top edge (+U)
        if (topGapHalf > 0.0f && innerW > topGapHalf) {
            float segHalf = (innerW - topGapHalf) * 0.5f;
            float segOffset = topGapHalf + segHalf;
            int midRgb = ThermalColorPalette.lerpRgb(leadRgb, trailRgb, 0.5f);
            // Left top segment
            emitGradientQuad(buf, pose,
                cx - rx * segOffset + ux * edgeY, cy - ry * segOffset + uy * edgeY, cz - rz * segOffset + uz * edgeY,
                rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, leadRgb, midRgb, alpha);
            // Right top segment
            emitGradientQuad(buf, pose,
                cx + rx * segOffset + ux * edgeY, cy + ry * segOffset + uy * edgeY, cz + rz * segOffset + uz * edgeY,
                rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, midRgb, trailRgb, alpha);
        } else {
            emitGradientQuad(buf, pose,
                cx + ux * edgeY, cy + uy * edgeY, cz + uz * edgeY,
                rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, leadRgb, trailRgb, alpha);
        }

        // Bottom edge (-U)
        emitGradientQuad(buf, pose,
            cx - ux * edgeY, cy - uy * edgeY, cz - uz * edgeY,
            rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, trailRgb, alpha);

        // Left edge (-R)
        emitGradientQuad(buf, pose,
            cx - rx * edgeX, cy - ry * edgeX, cz - rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, leadRgb, leadRgb, alpha);

        // Right edge (+R)
        emitGradientQuad(buf, pose,
            cx + rx * edgeX, cy + ry * edgeX, cz + rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, trailRgb, trailRgb, alpha);
    }

    /** Variant of emitFrameRect that splits the -U (bottom/front) edge around the controller crest. */
    private static void emitFrameRectSplitBottom(
        VertexConsumer buf, PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float insetCenter, float halfT, float bottomGapHalf,
        int leadRgb, int trailRgb, int alpha
    ) {
        float innerW = halfW - insetCenter + halfT;
        float innerH = halfH - insetCenter - halfT;
        float edgeY = halfH - insetCenter;
        float edgeX = halfW - insetCenter;

        // Top (+U = back) edge: continuous
        emitGradientQuad(buf, pose,
            cx + ux * edgeY, cy + uy * edgeY, cz + uz * edgeY,
            rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, trailRgb, alpha);

        // Bottom (-U = front) edge: split around controller crown
        float segHalf = (innerW - bottomGapHalf) * 0.5f;
        float segOffset = bottomGapHalf + segHalf;
        int midRgb = ThermalColorPalette.lerpRgb(leadRgb, trailRgb, 0.5f);
        emitGradientQuad(buf, pose,
            cx - rx * segOffset - ux * edgeY, cy - ry * segOffset - uy * edgeY, cz - rz * segOffset - uz * edgeY,
            rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, midRgb, alpha);
        emitGradientQuad(buf, pose,
            cx + rx * segOffset - ux * edgeY, cy + ry * segOffset - uy * edgeY, cz + rz * segOffset - uz * edgeY,
            rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, midRgb, trailRgb, alpha);

        // Left (-R) & Right (+R) edges
        emitGradientQuad(buf, pose,
            cx - rx * edgeX, cy - ry * edgeX, cz - rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, leadRgb, leadRgb, alpha);
        emitGradientQuad(buf, pose,
            cx + rx * edgeX, cy + ry * edgeX, cz + rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, trailRgb, trailRgb, alpha);
    }

    /**
     * Emits an outward-facing CCW full-bright quad with smooth horizontal left->right dual-tone RGB gradient.
     */
    private static void emitGradientQuad(
        VertexConsumer buf,
        PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float u0, float v0, float u1, float v1,
        int leftRgb,
        int rightRgb,
        int alpha
    ) {
        int lr = (leftRgb >> 16) & 0xFF, lg = (leftRgb >> 8) & 0xFF, lb = leftRgb & 0xFF;
        int rr = (rightRgb >> 16) & 0xFF, rg = (rightRgb >> 8) & 0xFF, rb = rightRgb & 0xFF;
        Matrix4f mat = pose.pose();

        float dxW = rx * halfW, dyW = ry * halfW, dzW = rz * halfW;
        float dxH = ux * halfH, dyH = uy * halfH, dzH = uz * halfH;

        // Top-Left (-W, +H)
        buf.addVertex(mat, cx - dxW + dxH, cy - dyW + dyH, cz - dzW + dzH)
            .setColor(lr, lg, lb, alpha)
            .setUv(u0, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);

        // Bottom-Left (-W, -H)
        buf.addVertex(mat, cx - dxW - dxH, cy - dyW - dyH, cz - dzW - dzH)
            .setColor(lr, lg, lb, alpha)
            .setUv(u0, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);

        // Bottom-Right (+W, -H)
        buf.addVertex(mat, cx + dxW - dxH, cy + dyW - dyH, cz + dzW - dzH)
            .setColor(rr, rg, rb, alpha)
            .setUv(u1, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);

        // Top-Right (+W, +H)
        buf.addVertex(mat, cx + dxW + dxH, cy + dyW + dyH, cz + dzW + dzH)
            .setColor(rr, rg, rb, alpha)
            .setUv(u1, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY)
            .setLight(LightTexture.FULL_BRIGHT)
            .setNormal(pose, nx, ny, nz);
    }
}
