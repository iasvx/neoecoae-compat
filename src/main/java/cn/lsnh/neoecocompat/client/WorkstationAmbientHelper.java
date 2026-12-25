package cn.lsnh.neoecocompat.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/**
 * Shared rendering primitives for Mega & Compact workstation renderers:
 *  - Per-vertex RGB & alpha quads
 *  - Undulating sine-wave clipped ambient frost/flame strips with soft feathered fade at the middle seam
 *  - Outer chassis & docking-rim light frames
 *  - Margin strips around functional block faceplates (screens / hatches / pattern buses)
 */
final class WorkstationAmbientHelper {
    static final float PX = 1.0f / 16.0f;
    static final float AMBIENT_TILE_SCALE = 0.625f;

    private WorkstationAmbientHelper() {}

    /**
     * Emits a rectangular region [xMin..xMax] x [yMin..yMax] on a vertical face with optional
     * undulating wave clipping and soft alpha feathering toward midY.
     *
     * @param mode 0 = full wall (no middle wave cut), 1 = upper half (snow down to wavy midY),
     *             2 = lower half (flames up to wavy midY)
     */
    static void emitWavyAmbientRect(
        VertexConsumer buf, PoseStack.Pose pose,
        float ox, float oy, float oz,
        float rx, float ry, float rz,
        float nx, float ny, float nz,
        float xMin, float xMax, float yMin, float yMax,
        int mode, float midY, float waveAmp, double timeSeconds,
        float uOffset, float vOffset,
        int rgbA, int rgbB, int maxAlpha, int light
    ) {
        if (xMax <= xMin + 0.001f || yMax <= yMin + 0.001f || maxAlpha <= 0) return;

        if (mode == 0) {
            emitFaceQuad(
                buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
                xMin, xMax, yMin, yMax, yMin, yMax,
                uOffset, vOffset, rgbA, rgbB,
                maxAlpha, maxAlpha, maxAlpha, maxAlpha, light
            );
            return;
        }

        // Subdivide horizontally into narrow strips (~0.30 blocks wide) for a smooth organic wave boundary
        int steps = Math.max(2, (int) Math.ceil((xMax - xMin) / 0.30f));
        float stepW = (xMax - xMin) / steps;
        float feather = 0.45f; // vertical distance over which alpha smoothly dissolves to 0 at the wave edge

        for (int i = 0; i < steps; i++) {
            float xa = xMin + i * stepW;
            float xb = (i == steps - 1) ? xMax : (xa + stepW);
            float cutA = midY + waveOffset(xa, timeSeconds, waveAmp);
            float cutB = midY + waveOffset(xb, timeSeconds, waveAmp);

            float botA, topA, botB, topB;
            int aTopL, aBotL, aBotR, aTopR;

            if (mode == 1) {
                // Upper half: keep [max(yMin, cut), yMax], fade smoothly to 0 as y approaches cut
                if (cutA >= yMax && cutB >= yMax) continue;
                botA = Math.clamp(cutA, yMin, yMax);
                botB = Math.clamp(cutB, yMin, yMax);
                topA = yMax;
                topB = yMax;
                aTopL = featherAlpha(topA - cutA, feather, maxAlpha);
                aBotL = featherAlpha(botA - cutA, feather, maxAlpha);
                aTopR = featherAlpha(topB - cutB, feather, maxAlpha);
                aBotR = featherAlpha(botB - cutB, feather, maxAlpha);
            } else {
                // Lower half: keep [yMin, min(yMax, cut)], fade smoothly to 0 as y approaches cut
                if (cutA <= yMin && cutB <= yMin) continue;
                botA = yMin;
                botB = yMin;
                topA = Math.clamp(cutA, yMin, yMax);
                topB = Math.clamp(cutB, yMin, yMax);
                aTopL = featherAlpha(cutA - topA, feather, maxAlpha);
                aBotL = featherAlpha(cutA - botA, feather, maxAlpha);
                aTopR = featherAlpha(cutB - topB, feather, maxAlpha);
                aBotR = featherAlpha(cutB - botB, feather, maxAlpha);
            }

            if (aTopL == 0 && aBotL == 0 && aTopR == 0 && aBotR == 0) continue;

            emitFaceQuad(
                buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
                xa, xb, botA, topA, botB, topB,
                uOffset, vOffset, rgbA, rgbB,
                aTopL, aBotL, aBotR, aTopR, light
            );
        }
    }

    /**
     * Emits delicate ambient frost/flame strips strictly around the outer border frame (px 0..margin)
     * of a 1x1 functional block [bx0..bx1] x [by0..by1], keeping its inner port/screen 100% clear!
     */
    static void emitFunctionalBlockMargins(
        VertexConsumer buf, PoseStack.Pose pose,
        float ox, float oy, float oz,
        float rx, float ry, float rz,
        float nx, float ny, float nz,
        float bx0, float bx1, float by0, float by1,
        float outerL, float outerR, float outerB, float outerT,
        float portInset,
        int mode, float midY, float waveAmp, double timeSeconds,
        float uOffset, float vOffset,
        int rgbA, int rgbB, int maxAlpha, int light
    ) {
        float x0 = bx0 + outerL;
        float x1 = bx1 - outerR;
        float y0 = by0 + outerB;
        float y1 = by1 - outerT;
        float ix0 = bx0 + portInset;
        float ix1 = bx1 - portInset;
        float iy0 = by0 + portInset;
        float iy1 = by1 - portInset;

        // Top margin strip above inner port
        emitWavyAmbientRect(buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
            x0, x1, iy1, y1, mode, midY, waveAmp, timeSeconds, uOffset, vOffset, rgbA, rgbB, maxAlpha, light);
        // Bottom margin strip below inner port
        emitWavyAmbientRect(buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
            x0, x1, y0, iy0, mode, midY, waveAmp, timeSeconds, uOffset, vOffset, rgbA, rgbB, maxAlpha, light);
        // Left margin strip beside inner port
        emitWavyAmbientRect(buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
            x0, ix0, iy0, iy1, mode, midY, waveAmp, timeSeconds, uOffset, vOffset, rgbA, rgbB, maxAlpha, light);
        // Right margin strip beside inner port
        emitWavyAmbientRect(buf, pose, ox, oy, oz, rx, ry, rz, nx, ny, nz,
            ix1, x1, iy0, iy1, mode, midY, waveAmp, timeSeconds, uOffset, vOffset, rgbA, rgbB, maxAlpha, light);
    }

    private static float waveOffset(float x, double t, float amp) {
        return amp * (float) (
            0.65D * Math.sin(x * 2.4D + t * 0.95D)
          + 0.35D * Math.sin(x * 4.7D - t * 0.65D)
        );
    }

    private static int featherAlpha(float distFromWave, float feather, int maxAlpha) {
        if (distFromWave <= 0.0f) return 0;
        if (distFromWave >= feather) return maxAlpha;
        float f = distFromWave / feather;
        // Smoothstep curve for soft misty fade
        float smooth = f * f * (3.0f - 2.0f * f);
        return Math.clamp(Math.round(maxAlpha * smooth), 0, maxAlpha);
    }

    /**
     * Emits a vertical-wall trapezoid/quad with world-aligned UVs and independent per-corner alpha.
     */
    private static void emitFaceQuad(
        VertexConsumer buf, PoseStack.Pose pose,
        float ox, float oy, float oz,
        float rx, float ry, float rz,
        float nx, float ny, float nz,
        float xa, float xb,
        float botA, float topA,
        float botB, float topB,
        float uOffset, float vOffset,
        int leftRgb, int rightRgb,
        int aTopL, int aBotL, int aBotR, int aTopR,
        int light
    ) {
        int lr = (leftRgb >> 16) & 0xFF, lg = (leftRgb >> 8) & 0xFF, lb = leftRgb & 0xFF;
        int rr = (rightRgb >> 16) & 0xFF, rg = (rightRgb >> 8) & 0xFF, rb = rightRgb & 0xFF;
        Matrix4f mat = pose.pose();

        float uA = (xa + 4.0f) * AMBIENT_TILE_SCALE + uOffset;
        float uB = (xb + 4.0f) * AMBIENT_TILE_SCALE + uOffset;
        float vTopA = (4.0f - topA) * AMBIENT_TILE_SCALE + vOffset;
        float vBotA = (4.0f - botA) * AMBIENT_TILE_SCALE + vOffset;
        float vTopB = (4.0f - topB) * AMBIENT_TILE_SCALE + vOffset;
        float vBotB = (4.0f - botB) * AMBIENT_TILE_SCALE + vOffset;

        // Top-Left (xa, topA)
        buf.addVertex(mat, ox + rx * xa, oy + topA, oz + rz * xa)
            .setColor(lr, lg, lb, aTopL).setUv(uA, vTopA)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        // Bottom-Left (xa, botA)
        buf.addVertex(mat, ox + rx * xa, oy + botA, oz + rz * xa)
            .setColor(lr, lg, lb, aBotL).setUv(uA, vBotA)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        // Bottom-Right (xb, botB)
        buf.addVertex(mat, ox + rx * xb, oy + botB, oz + rz * xb)
            .setColor(rr, rg, rb, aBotR).setUv(uB, vBotB)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        // Top-Right (xb, topB)
        buf.addVertex(mat, ox + rx * xb, oy + topB, oz + rz * xb)
            .setColor(rr, rg, rb, aTopR).setUv(uB, vTopB)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }

    static void emitFrameRect(
        VertexConsumer buf, PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float insetCenter, float halfT, float topGapHalf,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float innerW = halfW - insetCenter + halfT;
        float innerH = halfH - insetCenter - halfT;
        float edgeY = halfH - insetCenter;
        float edgeX = halfW - insetCenter;

        if (topGapHalf > 0.0f && innerW > topGapHalf) {
            float segHalf = (innerW - topGapHalf) * 0.5f;
            float segOffset = topGapHalf + segHalf;
            int midRgb = ThermalColorPalette.lerpRgb(leadRgb, trailRgb, 0.5f);
            emitGradientQuad(buf, pose,
                cx - rx * segOffset + ux * edgeY, cy - ry * segOffset + uy * edgeY, cz - rz * segOffset + uz * edgeY,
                rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, leadRgb, midRgb, alpha, light);
            emitGradientQuad(buf, pose,
                cx + rx * segOffset + ux * edgeY, cy + ry * segOffset + uy * edgeY, cz + rz * segOffset + uz * edgeY,
                rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, midRgb, trailRgb, alpha, light);
        } else {
            emitGradientQuad(buf, pose,
                cx + ux * edgeY, cy + uy * edgeY, cz + uz * edgeY,
                rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
                0, 0, 1, 1, leadRgb, trailRgb, alpha, light);
        }

        emitGradientQuad(buf, pose,
            cx - ux * edgeY, cy - uy * edgeY, cz - uz * edgeY,
            rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, trailRgb, alpha, light);

        emitGradientQuad(buf, pose,
            cx - rx * edgeX, cy - ry * edgeX, cz - rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, leadRgb, leadRgb, alpha, light);

        emitGradientQuad(buf, pose,
            cx + rx * edgeX, cy + ry * edgeX, cz + rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, trailRgb, trailRgb, alpha, light);
    }

    static void emitFrameRectSplitBottom(
        VertexConsumer buf, PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float insetCenter, float halfT, float bottomGapHalf,
        int leadRgb, int trailRgb, int alpha, int light
    ) {
        float innerW = halfW - insetCenter + halfT;
        float innerH = halfH - insetCenter - halfT;
        float edgeY = halfH - insetCenter;
        float edgeX = halfW - insetCenter;

        emitGradientQuad(buf, pose,
            cx + ux * edgeY, cy + uy * edgeY, cz + uz * edgeY,
            rx, ry, rz, innerW, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, trailRgb, alpha, light);

        float segHalf = (innerW - bottomGapHalf) * 0.5f;
        float segOffset = bottomGapHalf + segHalf;
        int midRgb = ThermalColorPalette.lerpRgb(leadRgb, trailRgb, 0.5f);
        emitGradientQuad(buf, pose,
            cx - rx * segOffset - ux * edgeY, cy - ry * segOffset - uy * edgeY, cz - rz * segOffset - uz * edgeY,
            rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, leadRgb, midRgb, alpha, light);
        emitGradientQuad(buf, pose,
            cx + rx * segOffset - ux * edgeY, cy + ry * segOffset - uy * edgeY, cz + rz * segOffset - uz * edgeY,
            rx, ry, rz, segHalf, ux, uy, uz, halfT, nx, ny, nz,
            0, 0, 1, 1, midRgb, trailRgb, alpha, light);

        emitGradientQuad(buf, pose,
            cx - rx * edgeX, cy - ry * edgeX, cz - rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, leadRgb, leadRgb, alpha, light);
        emitGradientQuad(buf, pose,
            cx + rx * edgeX, cy + ry * edgeX, cz + rz * edgeX,
            rx, ry, rz, halfT, ux, uy, uz, innerH, nx, ny, nz,
            0, 0, 1, 1, trailRgb, trailRgb, alpha, light);
    }

    static void emitGradientQuad(
        VertexConsumer buf, PoseStack.Pose pose,
        float cx, float cy, float cz,
        float rx, float ry, float rz, float halfW,
        float ux, float uy, float uz, float halfH,
        float nx, float ny, float nz,
        float u0, float v0, float u1, float v1,
        int leftRgb, int rightRgb, int alpha, int light
    ) {
        int lr = (leftRgb >> 16) & 0xFF, lg = (leftRgb >> 8) & 0xFF, lb = leftRgb & 0xFF;
        int rr = (rightRgb >> 16) & 0xFF, rg = (rightRgb >> 8) & 0xFF, rb = rightRgb & 0xFF;
        Matrix4f mat = pose.pose();

        float dxW = rx * halfW, dyW = ry * halfW, dzW = rz * halfW;
        float dxH = ux * halfH, dyH = uy * halfH, dzH = uz * halfH;

        buf.addVertex(mat, cx - dxW + dxH, cy - dyW + dyH, cz - dzW + dzH)
            .setColor(lr, lg, lb, alpha).setUv(u0, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        buf.addVertex(mat, cx - dxW - dxH, cy - dyW - dyH, cz - dzW - dzH)
            .setColor(lr, lg, lb, alpha).setUv(u0, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        buf.addVertex(mat, cx + dxW - dxH, cy + dyW - dyH, cz + dzW - dzH)
            .setColor(rr, rg, rb, alpha).setUv(u1, v1)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
        buf.addVertex(mat, cx + dxW + dxH, cy + dyW + dyH, cz + dzW + dzH)
            .setColor(rr, rg, rb, alpha).setUv(u1, v0)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
