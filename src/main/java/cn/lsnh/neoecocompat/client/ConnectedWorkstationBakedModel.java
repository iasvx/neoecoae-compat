package cn.lsnh.neoecocompat.client;

import cn.dancingsnow.neoecoae.blocks.ECOLargeIntegratedWorkingStationSmartCoolingModule;
import cn.lsnh.neoecocompat.ModBlocks;
import cn.lsnh.neoecocompat.ModMultiBlocks;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationInterfaceBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationOutputHatchBlock;
import cn.lsnh.neoecocompat.workstation.TieredWorkstationPartBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Seamless 16-state Connected Texture (CTM) BakedModel for ALL formed Compact & Mega workstation
 * blocks AND ECO's Smart Cooling Module when embedded inside a Compact or Mega workstation.
 *
 * Also applies companion front-panel louver overlays to the left half of Compact's 2x2 front face
 * (adjacent to Controller and Pattern Bus) so the 2x2 cube reads as one balanced, complete machine.
 */
public final class ConnectedWorkstationBakedModel extends BakedModelWrapper<BakedModel> {
    public enum HullSet {
        COMPACT("compact_casing"),
        MEGA("mega_casing"),
        MEGA_CORE("mega_core"),
        MEGA_CORE_WORKING("mega_core_working");

        final ResourceLocation[] spriteIds = new ResourceLocation[16];

        HullSet(String prefix) {
            for (int i = 0; i < 16; i++) {
                spriteIds[i] = NeoEcoCompat.id("block/ctm/" + prefix + "_" + i);
            }
        }
    }

    public enum Role {
        CASING_OR_CORE(null, null),
        COMPACT_CONTROLLER("overlay_compact_controller_idle", "overlay_compact_controller_working"),
        MEGA_CONTROLLER("overlay_mega_controller_idle", "overlay_mega_controller_working"),
        COMPACT_INTERFACE("overlay_compact_interface", null),
        MEGA_INTERFACE("overlay_mega_interface", null),
        INPUT_HATCH("overlay_input_hatch", null),
        OUTPUT_HATCH("overlay_output_hatch", null),
        SMART_COOLING("overlay_smart_cooling", null);

        @Nullable final ResourceLocation primaryOverlay;
        @Nullable final ResourceLocation workingOverlay;

        Role(@Nullable String primary, @Nullable String working) {
            this.primaryOverlay = primary == null ? null : NeoEcoCompat.id("block/ctm/" + primary);
            this.workingOverlay = working == null ? null : NeoEcoCompat.id("block/ctm/" + working);
        }

        boolean hasOverlay() { return primaryOverlay != null; }
    }

    private static final ResourceLocation COMPACT_FRONT_UPPER_ID = NeoEcoCompat.id("block/ctm/overlay_compact_front_upper");
    private static final ResourceLocation COMPACT_FRONT_LOWER_ID = NeoEcoCompat.id("block/ctm/overlay_compact_front_lower");
    private static final ResourceLocation MEGA_CORE_DOCK_UP_ID       = NeoEcoCompat.id("block/ctm/overlay_mega_dock_up");
    private static final ResourceLocation MEGA_CORE_DOCK_RIGHT_ID    = NeoEcoCompat.id("block/ctm/overlay_mega_dock_right");
    private static final ResourceLocation MEGA_CORE_DOCK_DOWN_ID     = NeoEcoCompat.id("block/ctm/overlay_mega_dock_down");
    private static final ResourceLocation MEGA_CORE_DOCK_LEFT_ID     = NeoEcoCompat.id("block/ctm/overlay_mega_dock_left");
    private static final ResourceLocation MEGA_CTRL_TOP_IDLE_ID      = NeoEcoCompat.id("block/ctm/overlay_mega_controller_top_idle");
    private static final ResourceLocation MEGA_CTRL_TOP_WORKING_ID   = NeoEcoCompat.id("block/ctm/overlay_mega_controller_top_working");

    private static final ChunkRenderTypeSet CUTOUT = ChunkRenderTypeSet.of(RenderType.cutout());
    private static final ModelProperty<int[]> FACE_MASKS = new ModelProperty<>();
    private static final ModelProperty<Integer> EXPOSED_HORIZONTAL_MASK = new ModelProperty<>();
    private static final ModelProperty<HullSet> RESOLVED_HULL = new ModelProperty<>();
    /** Per-face companion overlay for Compact Casing: 0=none, 1=upper front grille, 2=lower front grille. */
    private static final ModelProperty<int[]> COMPACT_COMPANION_OVERLAY = new ModelProperty<>();
    /** Per-face 4-bit mask (1=up,2=right,4=down,8=left) of adjacent Mega Core blocks on the same face plane. */
    private static final ModelProperty<int[]> MEGA_CORE_DOCK_MASKS = new ModelProperty<>();

    @Nullable
    private final HullSet fixedHull;
    private final Role role;
    private final Map<HullSet, TextureAtlasSprite[]> cachedHullSprites = new EnumMap<>(HullSet.class);
    private volatile TextureAtlasSprite cachedPrimaryOverlay;
    private volatile TextureAtlasSprite cachedWorkingOverlay;
    private volatile TextureAtlasSprite cachedCompactUpper;
    private volatile TextureAtlasSprite cachedCompactLower;
    private volatile TextureAtlasSprite[] cachedMegaDockSprites;
    private volatile TextureAtlasSprite cachedMegaTopIdle;
    private volatile TextureAtlasSprite cachedMegaTopWorking;

    public ConnectedWorkstationBakedModel(BakedModel original, @Nullable HullSet fixedHull, Role role) {
        super(original);
        this.fixedHull = fixedHull;
        this.role = role;
    }

    public static void wrapModels(ModelEvent.ModifyBakingResult event) {
        ResourceLocation compactCasing = ModBlocks.COMPACT_CASING.getId();
        ResourceLocation compactCtrl   = ModBlocks.COMPACT_CONTROLLER.getId();
        ResourceLocation compactIface  = ModBlocks.COMPACT_INTERFACE.getId();
        ResourceLocation compactIn     = ModBlocks.COMPACT_INPUT_HATCH.getId();
        ResourceLocation compactOut    = ModBlocks.COMPACT_OUTPUT_HATCH.getId();

        ResourceLocation megaCasing    = ModBlocks.MEGA_CASING.getId();
        ResourceLocation megaCore      = ModBlocks.MEGA_CORE.getId();
        ResourceLocation megaCtrl      = ModBlocks.MEGA_CONTROLLER.getId();
        ResourceLocation megaIface     = ModBlocks.MEGA_INTERFACE.getId();
        ResourceLocation megaIn        = ModBlocks.MEGA_INPUT_HATCH.getId();
        ResourceLocation megaOut       = ModBlocks.MEGA_OUTPUT_HATCH.getId();

        ResourceLocation ecoSmartCooling = ModMultiBlocks.ECO_SMART_COOLING_ID;

        event.getModels().replaceAll((id, model) -> {
            if (model instanceof ConnectedWorkstationBakedModel) return model;
            ResourceLocation loc = id.id();
            if (loc.equals(ecoSmartCooling) && !"inventory".equals(id.variant())) {
                return new ConnectedWorkstationBakedModel(model, null, Role.SMART_COOLING);
            }
            if (!id.variant().contains("formed=true")) return model;
            if (loc.equals(compactCasing)) return new ConnectedWorkstationBakedModel(model, HullSet.COMPACT, Role.CASING_OR_CORE);
            if (loc.equals(compactCtrl))   return new ConnectedWorkstationBakedModel(model, HullSet.COMPACT, Role.COMPACT_CONTROLLER);
            if (loc.equals(compactIface))  return new ConnectedWorkstationBakedModel(model, HullSet.COMPACT, Role.COMPACT_INTERFACE);
            if (loc.equals(compactIn))     return new ConnectedWorkstationBakedModel(model, HullSet.COMPACT, Role.INPUT_HATCH);
            if (loc.equals(compactOut))    return new ConnectedWorkstationBakedModel(model, HullSet.COMPACT, Role.OUTPUT_HATCH);

            if (loc.equals(megaCasing))    return new ConnectedWorkstationBakedModel(model, HullSet.MEGA, Role.CASING_OR_CORE);
            if (loc.equals(megaCore))      return new ConnectedWorkstationBakedModel(model, HullSet.MEGA_CORE, Role.CASING_OR_CORE);
            if (loc.equals(megaCtrl))      return new ConnectedWorkstationBakedModel(model, HullSet.MEGA, Role.MEGA_CONTROLLER);
            if (loc.equals(megaIface))     return new ConnectedWorkstationBakedModel(model, HullSet.MEGA, Role.MEGA_INTERFACE);
            if (loc.equals(megaIn))        return new ConnectedWorkstationBakedModel(model, HullSet.MEGA, Role.INPUT_HATCH);
            if (loc.equals(megaOut))       return new ConnectedWorkstationBakedModel(model, HullSet.MEGA, Role.OUTPUT_HATCH);
            return model;
        });
    }

    private TextureAtlasSprite[] hullSprites(HullSet hull) {
        return cachedHullSprites.computeIfAbsent(hull, h -> {
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            TextureAtlasSprite[] arr = new TextureAtlasSprite[16];
            for (int i = 0; i < 16; i++) {
                arr[i] = atlas.apply(h.spriteIds[i]);
            }
            return arr;
        });
    }

    @Nullable
    private TextureAtlasSprite overlaySprite(boolean working) {
        if (!role.hasOverlay()) return null;
        if (working && role.workingOverlay != null) {
            if (cachedWorkingOverlay == null) {
                cachedWorkingOverlay = Minecraft.getInstance()
                    .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(role.workingOverlay);
            }
            return cachedWorkingOverlay;
        }
        if (cachedPrimaryOverlay == null) {
            cachedPrimaryOverlay = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(role.primaryOverlay);
        }
        return cachedPrimaryOverlay;
    }

    private TextureAtlasSprite compactCompanionSprite(int type) {
        if (type == 1) {
            if (cachedCompactUpper == null) {
                cachedCompactUpper = Minecraft.getInstance()
                    .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(COMPACT_FRONT_UPPER_ID);
            }
            return cachedCompactUpper;
        }
        if (cachedCompactLower == null) {
            cachedCompactLower = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(COMPACT_FRONT_LOWER_ID);
        }
        return cachedCompactLower;
    }

    private TextureAtlasSprite[] megaDockSprites() {
        TextureAtlasSprite[] arr = cachedMegaDockSprites;
        if (arr == null) {
            var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
            arr = new TextureAtlasSprite[]{
                atlas.apply(MEGA_CORE_DOCK_UP_ID),
                atlas.apply(MEGA_CORE_DOCK_RIGHT_ID),
                atlas.apply(MEGA_CORE_DOCK_DOWN_ID),
                atlas.apply(MEGA_CORE_DOCK_LEFT_ID)
            };
            cachedMegaDockSprites = arr;
        }
        return arr;
    }

    private TextureAtlasSprite megaControllerTopSprite(boolean working) {
        if (working) {
            if (cachedMegaTopWorking == null) {
                cachedMegaTopWorking = Minecraft.getInstance()
                    .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                    .apply(MEGA_CTRL_TOP_WORKING_ID);
            }
            return cachedMegaTopWorking;
        }
        if (cachedMegaTopIdle == null) {
            cachedMegaTopIdle = Minecraft.getInstance()
                .getTextureAtlas(InventoryMenu.BLOCK_ATLAS)
                .apply(MEGA_CTRL_TOP_IDLE_ID);
        }
        return cachedMegaTopIdle;
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource rand, ModelData data) {
        if (role == Role.SMART_COOLING) {
            return data.has(RESOLVED_HULL) ? CUTOUT : originalModel.getRenderTypes(state, rand, data);
        }
        if (role == Role.CASING_OR_CORE && (fixedHull == HullSet.COMPACT || fixedHull == HullSet.MEGA)) {
            return CUTOUT;
        }
        return role.hasOverlay() ? CUTOUT : originalModel.getRenderTypes(state, rand, data);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData tileData) {
        ModelData base = originalModel.getModelData(level, pos, state, tileData);
        HullSet activeHull = fixedHull;
        if (role == Role.SMART_COOLING) {
            activeHull = detectSmartCoolingHull(level, pos);
            if (activeHull == null) {
                return base;
            }
        } else if (!isStateFormed(state) || activeHull == null) {
            return base;
        } else if (activeHull == HullSet.MEGA_CORE
            && state.getOptionalValue(TieredWorkstationPartBlock.WORKING).orElse(false)) {
            activeHull = HullSet.MEGA_CORE_WORKING;
        }

        int[] masks = new int[6];
        for (Direction face : Direction.values()) {
            masks[face.ordinal()] = computeFaceMask(level, pos, face, activeHull);
        }
        int exposedMask = 0;
        if (role == Role.INPUT_HATCH || role == Role.OUTPUT_HATCH || role == Role.SMART_COOLING) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                if (!connects(level, pos.relative(dir), activeHull)) {
                    exposedMask |= (1 << dir.ordinal());
                }
            }
        }

        int[] companion = null;
        if (role == Role.CASING_OR_CORE && activeHull == HullSet.COMPACT) {
            companion = detectCompactCompanionFaces(level, pos);
        }
        int[] coreDockMasks = null;
        if (activeHull == HullSet.MEGA) {
            coreDockMasks = detectMegaCoreDockMasks(level, pos);
        }

        ModelData.Builder builder = base.derive()
            .with(RESOLVED_HULL, activeHull)
            .with(FACE_MASKS, masks)
            .with(EXPOSED_HORIZONTAL_MASK, exposedMask);
        if (companion != null) {
            builder.with(COMPACT_COMPANION_OVERLAY, companion);
        }
        if (coreDockMasks != null) {
            builder.with(MEGA_CORE_DOCK_MASKS, coreDockMasks);
        }
        return builder.build();
    }

    @Nullable
    private static int[] detectMegaCoreDockMasks(BlockAndTintGetter level, BlockPos pos) {
        int[] result = null;
        for (Direction face : Direction.values()) {
            if (connects(level, pos.relative(face), HullSet.MEGA)) continue;
            int mask = computeFaceMask(level, pos, face, HullSet.MEGA_CORE);
            if (mask != 0) {
                if (result == null) result = new int[6];
                result[face.ordinal()] = mask;
            }
        }
        return result;
    }

    /**
     * Detects when a formed Compact Casing sits horizontally beside the Compact Controller or
     * Compact Pattern Bus on the front face, assigning matching intake/bus companion grilles so
     * the 2x2 front face forms one cohesive, symmetrical industrial faceplate.
     */
    @Nullable
    private static int[] detectCompactCompanionFaces(BlockAndTintGetter level, BlockPos pos) {
        int[] result = null;
        for (Direction face : Direction.Plane.HORIZONTAL) {
            if (connects(level, pos.relative(face), HullSet.COMPACT)) continue;
            int found = 0;
            for (Direction side : new Direction[]{face.getClockWise(), face.getCounterClockWise()}) {
                BlockState adj = level.getBlockState(pos.relative(side));
                if (adj.is(ModBlocks.COMPACT_CONTROLLER.get())
                    && adj.getOptionalValue(TieredWorkstationBlock.FORMED).orElse(false)
                    && adj.getOptionalValue(TieredWorkstationBlock.FACING).orElse(null) == face) {
                    found = 1;
                    break;
                }
                if (adj.is(ModBlocks.COMPACT_INTERFACE.get())
                    && adj.getOptionalValue(TieredWorkstationInterfaceBlock.FORMED).orElse(false)
                    && adj.getOptionalValue(TieredWorkstationInterfaceBlock.FACING).orElse(null) == face) {
                    found = 2;
                    break;
                }
            }
            if (found != 0) {
                if (result == null) result = new int[6];
                result[face.ordinal()] = found;
            }
        }
        return result;
    }

    @Nullable
    private static HullSet detectSmartCoolingHull(BlockAndTintGetter level, BlockPos pos) {
        int compactAdj = 0;
        int megaAdj = 0;
        for (Direction dir : Direction.values()) {
            BlockState ns = level.getBlockState(pos.relative(dir));
            Block b = ns.getBlock();
            if (isFormedCompactMember(ns, b) && !(b instanceof ECOLargeIntegratedWorkingStationSmartCoolingModule)) {
                compactAdj++;
            } else if (isFormedMegaMember(ns, b) && !(b instanceof ECOLargeIntegratedWorkingStationSmartCoolingModule)) {
                megaAdj++;
            }
        }
        if (compactAdj >= 2) return HullSet.COMPACT;
        if (megaAdj >= 2) return HullSet.MEGA;
        return null;
    }

    @Override
    public List<BakedQuad> getQuads(
        @Nullable BlockState state,
        @Nullable Direction side,
        RandomSource rand,
        ModelData extraData,
        @Nullable RenderType renderType
    ) {
        List<BakedQuad> baseQuads = originalModel.getQuads(state, side, rand, extraData, renderType);
        if (baseQuads.isEmpty()) return baseQuads;
        int[] masks = extraData.get(FACE_MASKS);
        HullSet hull = extraData.get(RESOLVED_HULL);
        if (masks == null || hull == null) return baseQuads;

        TextureAtlasSprite[] ctm = hullSprites(hull);
        Direction facing = state == null ? null : extractFacing(state);
        boolean working = state != null && state.getOptionalValue(TieredWorkstationBlock.WORKING).orElse(false);
        Integer exposedMaskObj = extraData.get(EXPOSED_HORIZONTAL_MASK);
        int exposedMask = exposedMaskObj == null ? 0 : exposedMaskObj;
        int[] companion = extraData.get(COMPACT_COMPANION_OVERLAY);
        int[] coreDockMasks = extraData.get(MEGA_CORE_DOCK_MASKS);

        List<BakedQuad> result = new ArrayList<>(baseQuads.size() + 4);
        for (BakedQuad quad : baseQuads) {
            Direction face = side != null ? side : quad.getDirection();
            if (face == null) {
                result.add(quad);
                continue;
            }
            int mask = masks[face.ordinal()] & 15;
            TextureAtlasSprite targetSprite = ctm[mask];
            if (targetSprite == null) {
                result.add(quad);
                continue;
            }
            result.add(projectWorldCanonicalSprite(quad, face, targetSprite, 0.0f));

            if (coreDockMasks != null) {
                int dockMask = coreDockMasks[face.ordinal()] & 15;
                if (dockMask != 0) {
                    TextureAtlasSprite[] docks = megaDockSprites();
                    for (int bit = 0; bit < 4; bit++) {
                        if ((dockMask & (1 << bit)) != 0 && docks[bit] != null) {
                            result.add(projectWorldCanonicalSprite(quad, face, docks[bit], 0.001f));
                        }
                    }
                }
            }

            if (shouldRenderOverlayOnFace(face, facing, exposedMask)) {
                TextureAtlasSprite ov = overlaySprite(working);
                if (ov != null) {
                    result.add(projectWorldCanonicalSprite(quad, face, ov, 0.002f));
                }
            } else if (role == Role.MEGA_CONTROLLER && face == Direction.UP && facing != null) {
                TextureAtlasSprite topOv = megaControllerTopSprite(working);
                if (topOv != null) {
                    result.add(projectRotatedTopSprite(quad, topOv, facing, 0.002f));
                }
            } else if (companion != null) {
                int compType = companion[face.ordinal()];
                if (compType > 0) {
                    TextureAtlasSprite ov = compactCompanionSprite(compType);
                    if (ov != null) {
                        result.add(projectWorldCanonicalSprite(quad, face, ov, 0.002f));
                    }
                }
            }
        }
        return result;
    }

    private boolean shouldRenderOverlayOnFace(Direction face, @Nullable Direction blockFacing, int exposedMask) {
        return switch (role) {
            case CASING_OR_CORE -> false;
            case COMPACT_CONTROLLER, MEGA_CONTROLLER, COMPACT_INTERFACE, MEGA_INTERFACE ->
                blockFacing != null && face == blockFacing;
            case INPUT_HATCH, OUTPUT_HATCH, SMART_COOLING ->
                face.getAxis().isHorizontal() && (exposedMask & (1 << face.ordinal())) != 0;
        };
    }

    @Nullable
    private static Direction extractFacing(BlockState state) {
        if (state.hasProperty(TieredWorkstationBlock.FACING)) {
            return state.getValue(TieredWorkstationBlock.FACING);
        }
        if (state.hasProperty(TieredWorkstationInterfaceBlock.FACING)) {
            return state.getValue(TieredWorkstationInterfaceBlock.FACING);
        }
        return null;
    }

    private static boolean isStateFormed(BlockState state) {
        if (state.hasProperty(TieredWorkstationPartBlock.FORMED)) return state.getValue(TieredWorkstationPartBlock.FORMED);
        if (state.hasProperty(TieredWorkstationBlock.FORMED)) return state.getValue(TieredWorkstationBlock.FORMED);
        if (state.hasProperty(TieredWorkstationInterfaceBlock.FORMED)) return state.getValue(TieredWorkstationInterfaceBlock.FORMED);
        if (state.hasProperty(TieredWorkstationInputHatchBlock.FORMED)) return state.getValue(TieredWorkstationInputHatchBlock.FORMED);
        if (state.hasProperty(TieredWorkstationOutputHatchBlock.FORMED)) return state.getValue(TieredWorkstationOutputHatchBlock.FORMED);
        return false;
    }

    private static BakedQuad projectWorldCanonicalSprite(
        BakedQuad quad,
        Direction face,
        TextureAtlasSprite newSprite,
        float normalOffset
    ) {
        int[] vertices = quad.getVertices().clone();
        int stride = vertices.length / 4;
        float ox = face.getStepX() * normalOffset;
        float oy = face.getStepY() * normalOffset;
        float oz = face.getStepZ() * normalOffset;

        for (int v = 0; v < 4; v++) {
            int offset = v * stride;
            float vx = Float.intBitsToFloat(vertices[offset]);
            float vy = Float.intBitsToFloat(vertices[offset + 1]);
            float vz = Float.intBitsToFloat(vertices[offset + 2]);

            float normU;
            float normV;
            switch (face) {
                case NORTH -> { normU = 1.0f - vx; normV = 1.0f - vy; }
                case SOUTH -> { normU = vx;        normV = 1.0f - vy; }
                case EAST  -> { normU = 1.0f - vz; normV = 1.0f - vy; }
                case WEST  -> { normU = vz;        normV = 1.0f - vy; }
                case UP    -> { normU = vx;        normV = vz; }
                case DOWN  -> { normU = vx;        normV = 1.0f - vz; }
                default    -> { normU = vx;        normV = 1.0f - vy; }
            }

            if (normalOffset != 0.0f) {
                vertices[offset]     = Float.floatToRawIntBits(vx + ox);
                vertices[offset + 1] = Float.floatToRawIntBits(vy + oy);
                vertices[offset + 2] = Float.floatToRawIntBits(vz + oz);
            }
            vertices[offset + 4] = Float.floatToRawIntBits(newSprite.getU(Math.clamp(normU, 0.0f, 1.0f)));
            vertices[offset + 5] = Float.floatToRawIntBits(newSprite.getV(Math.clamp(normV, 0.0f, 1.0f)));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), newSprite, quad.isShade(), quad.hasAmbientOcclusion());
    }

    /**
     * Projects the Mega Controller's wrap-around top dorsal bridge overlay onto the UP face,
     * rotated by the controller's horizontal facing so the front crest and rear core conduit
     * align seamlessly in all 4 cardinal orientations.
     */
    private static BakedQuad projectRotatedTopSprite(
        BakedQuad quad,
        TextureAtlasSprite newSprite,
        Direction facing,
        float normalOffset
    ) {
        int[] vertices = quad.getVertices().clone();
        int stride = vertices.length / 4;
        for (int v = 0; v < 4; v++) {
            int offset = v * stride;
            float vx = Float.intBitsToFloat(vertices[offset]);
            float vy = Float.intBitsToFloat(vertices[offset + 1]);
            float vz = Float.intBitsToFloat(vertices[offset + 2]);

            float u;
            float vCoord;
            switch (facing) {
                case SOUTH -> { u = 1.0f - vx; vCoord = 1.0f - vz; }
                case EAST  -> { u = vz;        vCoord = 1.0f - vx; }
                case WEST  -> { u = 1.0f - vz; vCoord = vx; }
                default    -> { u = vx;        vCoord = vz; } // NORTH
            }
            if (normalOffset != 0.0f) {
                vertices[offset + 1] = Float.floatToRawIntBits(vy + normalOffset);
            }
            vertices[offset + 4] = Float.floatToRawIntBits(newSprite.getU(Math.clamp(u, 0.0f, 1.0f)));
            vertices[offset + 5] = Float.floatToRawIntBits(newSprite.getV(Math.clamp(vCoord, 0.0f, 1.0f)));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), newSprite, quad.isShade(), quad.hasAmbientOcclusion());
    }

    private static int computeFaceMask(BlockAndTintGetter level, BlockPos pos, Direction face, HullSet hull) {
        Direction upDir;
        Direction rightDir;
        switch (face) {
            case NORTH -> { upDir = Direction.UP; rightDir = Direction.WEST; }
            case SOUTH -> { upDir = Direction.UP; rightDir = Direction.EAST; }
            case EAST  -> { upDir = Direction.UP; rightDir = Direction.NORTH; }
            case WEST  -> { upDir = Direction.UP; rightDir = Direction.SOUTH; }
            case UP    -> { upDir = Direction.NORTH; rightDir = Direction.EAST; }
            case DOWN  -> { upDir = Direction.SOUTH; rightDir = Direction.EAST; }
            default    -> { upDir = Direction.UP; rightDir = Direction.EAST; }
        }
        Direction downDir = upDir.getOpposite();
        Direction leftDir = rightDir.getOpposite();

        int mask = 0;
        if (connects(level, pos.relative(upDir), hull))    mask |= 1;
        if (connects(level, pos.relative(rightDir), hull)) mask |= 2;
        if (connects(level, pos.relative(downDir), hull))  mask |= 4;
        if (connects(level, pos.relative(leftDir), hull))  mask |= 8;
        return mask;
    }

    private static boolean connects(BlockAndTintGetter level, BlockPos neighborPos, HullSet hull) {
        BlockState ns = level.getBlockState(neighborPos);
        Block block = ns.getBlock();
        return switch (hull) {
            case COMPACT -> isFormedCompactMember(ns, block);
            case MEGA -> isFormedMegaMember(ns, block);
            case MEGA_CORE, MEGA_CORE_WORKING -> block == ModBlocks.MEGA_CORE.get()
                && ns.getOptionalValue(TieredWorkstationPartBlock.FORMED).orElse(false);
        };
    }

    private static boolean isFormedCompactMember(BlockState state, Block block) {
        if (block == ModBlocks.COMPACT_CASING.get()) return state.getOptionalValue(TieredWorkstationPartBlock.FORMED).orElse(false);
        if (block == ModBlocks.COMPACT_CONTROLLER.get()) return state.getOptionalValue(TieredWorkstationBlock.FORMED).orElse(false);
        if (block == ModBlocks.COMPACT_INTERFACE.get()) return state.getOptionalValue(TieredWorkstationInterfaceBlock.FORMED).orElse(false);
        if (block == ModBlocks.COMPACT_INPUT_HATCH.get()) return state.getOptionalValue(TieredWorkstationInputHatchBlock.FORMED).orElse(false);
        if (block == ModBlocks.COMPACT_OUTPUT_HATCH.get()) return state.getOptionalValue(TieredWorkstationOutputHatchBlock.FORMED).orElse(false);
        return block instanceof ECOLargeIntegratedWorkingStationSmartCoolingModule;
    }

    private static boolean isFormedMegaMember(BlockState state, Block block) {
        if (block == ModBlocks.MEGA_CASING.get() || block == ModBlocks.MEGA_CORE.get()) {
            return state.getOptionalValue(TieredWorkstationPartBlock.FORMED).orElse(false);
        }
        if (block == ModBlocks.MEGA_CONTROLLER.get()) return state.getOptionalValue(TieredWorkstationBlock.FORMED).orElse(false);
        if (block == ModBlocks.MEGA_INTERFACE.get()) return state.getOptionalValue(TieredWorkstationInterfaceBlock.FORMED).orElse(false);
        if (block == ModBlocks.MEGA_INPUT_HATCH.get()) return state.getOptionalValue(TieredWorkstationInputHatchBlock.FORMED).orElse(false);
        if (block == ModBlocks.MEGA_OUTPUT_HATCH.get()) return state.getOptionalValue(TieredWorkstationOutputHatchBlock.FORMED).orElse(false);
        return block instanceof ECOLargeIntegratedWorkingStationSmartCoolingModule;
    }
}
