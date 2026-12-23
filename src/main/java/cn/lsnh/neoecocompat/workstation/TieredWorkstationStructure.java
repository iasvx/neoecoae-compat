package cn.lsnh.neoecocompat.workstation;

import cn.dancingsnow.neoecoae.blocks.ECOLargeIntegratedWorkingStationSmartCoolingModule;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInputHatchBlockEntity;
import cn.lsnh.neoecocompat.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Validates and manages Compact (2x2x2) and Mega (5x3x3) multiblock topologies.
 *
 * Canonical local space (facing NORTH, +X = right = front.getClockWise(), +Z = back = front.getOpposite()):
 * - Compact (2x2x2): controller anchor at (1, 1, 0), footprint x=[0..1], y=[0..1], z=[0..1].
 * - Mega    (5x3x3): controller anchor at (1, 2, 0) (top front center), footprint x=[-1..3], y=[0..2], z=[0..2].
 *   Mega supports a required Pattern Bus at (1, 0, 2) AND an optional 2nd Pattern Bus directly above it at (1, 1, 2),
 *   plus an optional ECO Smart Cooling Module at (1, 2, 2) (top back center, above Pattern Bus #2) or (1, 1, 2).
 */
public final class TieredWorkstationStructure {
    public record ValidationResult(
        boolean valid,
        Set<BlockPos> allMembers,
        Set<BlockPos> powerPorts,
        List<BlockPos> interfacePositions,
        @Nullable BlockPos inputHatchPos,
        @Nullable BlockPos outputHatchPos,
        @Nullable BlockPos smartCoolingPos
    ) {
        public static final ValidationResult INVALID =
            new ValidationResult(false, Set.of(), Set.of(), List.of(), null, null, null);
    }

    private TieredWorkstationStructure() {}

    public static BlockPos controllerAnchor(WorkstationTier tier) {
        return tier == WorkstationTier.MEGA ? new BlockPos(1, 2, 0) : new BlockPos(1, 1, 0);
    }

    /**
     * Transforms canonical local coordinates into world coordinates for the given tier's controller anchor.
     */
    public static BlockPos toWorld(
        BlockPos controllerPos,
        Direction front,
        int localX,
        int localY,
        int localZ,
        WorkstationTier tier
    ) {
        BlockPos anchor = controllerAnchor(tier);
        int dx = localX - anchor.getX();
        int dy = localY - anchor.getY();
        int dz = localZ - anchor.getZ();
        Direction right = front.getClockWise();
        Direction back = front.getOpposite();
        return controllerPos
            .relative(right, dx)
            .above(dy)
            .relative(back, dz);
    }

    /** Convenience overload using Compact / default (1, 1, 0) anchor. */
    public static BlockPos toWorld(BlockPos controllerPos, Direction front, int localX, int localY, int localZ) {
        return toWorld(controllerPos, front, localX, localY, localZ, WorkstationTier.COMPACT);
    }

    public static ValidationResult validate(Level level, BlockPos controllerPos, Direction front, WorkstationTier tier) {
        return tier == WorkstationTier.COMPACT
            ? validateCompact(level, controllerPos, front)
            : validateMega(level, controllerPos, front);
    }

    private static ValidationResult validateCompact(Level level, BlockPos controllerPos, Direction front) {
        Block casing = ModBlocks.COMPACT_CASING.get();
        Block iface = ModBlocks.COMPACT_INTERFACE.get();
        Block inHatch = ModBlocks.COMPACT_INPUT_HATCH.get();
        Block outHatch = ModBlocks.COMPACT_OUTPUT_HATCH.get();

        Set<BlockPos> members = new HashSet<>();
        Set<BlockPos> powerPorts = new HashSet<>();
        members.add(controllerPos);

        // Lower layer y=0
        BlockPos p000 = toWorld(controllerPos, front, 0, 0, 0, WorkstationTier.COMPACT);
        BlockPos p100 = toWorld(controllerPos, front, 1, 0, 0, WorkstationTier.COMPACT);
        BlockPos p001 = toWorld(controllerPos, front, 0, 0, 1, WorkstationTier.COMPACT);
        BlockPos p101 = toWorld(controllerPos, front, 1, 0, 1, WorkstationTier.COMPACT);
        if (!isBlock(level, p000, casing) || !isBlock(level, p100, iface)
            || !isBlock(level, p001, outHatch) || !isBlock(level, p101, inHatch)) {
            return ValidationResult.INVALID;
        }
        members.add(p000);
        members.add(p100);
        members.add(p001);
        members.add(p101);

        // Upper layer y=1
        BlockPos p010 = toWorld(controllerPos, front, 0, 1, 0, WorkstationTier.COMPACT);
        BlockPos p011 = toWorld(controllerPos, front, 0, 1, 1, WorkstationTier.COMPACT);
        BlockPos p111 = toWorld(controllerPos, front, 1, 1, 1, WorkstationTier.COMPACT);
        if (!isBlock(level, p010, casing) || !isBlock(level, p011, casing)) {
            return ValidationResult.INVALID;
        }
        members.add(p010);
        members.add(p011);
        powerPorts.add(p010);
        powerPorts.add(p011);

        BlockPos smartCoolingPos = null;
        if (isSmartCooling(level, p111)) {
            smartCoolingPos = p111;
            members.add(p111);
        } else if (isBlock(level, p111, casing)) {
            members.add(p111);
        } else {
            return ValidationResult.INVALID;
        }

        if (conflictsWithOtherController(level, controllerPos, members)) {
            return ValidationResult.INVALID;
        }

        return new ValidationResult(true, Set.copyOf(members), Set.copyOf(powerPorts),
            List.of(p100), p101, p001, smartCoolingPos);
    }

    private static ValidationResult validateMega(Level level, BlockPos controllerPos, Direction front) {
        Block casing = ModBlocks.MEGA_CASING.get();
        Block core = ModBlocks.MEGA_CORE.get();
        Block iface = ModBlocks.MEGA_INTERFACE.get();
        Block inHatch = ModBlocks.MEGA_INPUT_HATCH.get();
        Block outHatch = ModBlocks.MEGA_OUTPUT_HATCH.get();

        Set<BlockPos> members = new HashSet<>();
        Set<BlockPos> powerPorts = new HashSet<>();
        List<BlockPos> interfaces = new ArrayList<>(2);
        members.add(controllerPos);

        BlockPos inHatchPos = null;
        BlockPos outHatchPos = null;
        BlockPos smartCoolingPos = null;

        // Layer y = 0 (bottom, dy = -2 from elevated controller)
        for (int x = -1; x <= 3; x++) {
            for (int z = 0; z <= 2; z++) {
                BlockPos pos = toWorld(controllerPos, front, x, 0, z, WorkstationTier.MEGA);
                if (z == 2 && x == 0) {
                    if (!isBlock(level, pos, outHatch)) return ValidationResult.INVALID;
                    outHatchPos = pos;
                } else if (z == 2 && x == 1) {
                    if (!isBlock(level, pos, iface)) return ValidationResult.INVALID;
                    interfaces.add(pos);
                } else if (z == 2 && x == 2) {
                    if (!isBlock(level, pos, inHatch)) return ValidationResult.INVALID;
                    inHatchPos = pos;
                } else {
                    if (!isBlock(level, pos, casing)) return ValidationResult.INVALID;
                }
                members.add(pos);
            }
        }

        // Layer y = 1 (middle, dy = -1 from elevated controller)
        for (int x = -1; x <= 3; x++) {
            for (int z = 0; z <= 2; z++) {
                BlockPos pos = toWorld(controllerPos, front, x, 1, z, WorkstationTier.MEGA);
                if (z == 0) {
                    // Front middle row: [Casing, Core, Core, Core, Casing] directly beneath elevated Controller!
                    Block expected = (x >= 0 && x <= 2) ? core : casing;
                    if (!isBlock(level, pos, expected)) return ValidationResult.INVALID;
                } else if (z == 1) {
                    if (!isBlock(level, pos, core)) return ValidationResult.INVALID;
                } else {
                    if (x == 1) {
                        // Directly above Pattern Bus #1: allows optional 2nd Pattern Bus, Smart Cooling, or Casing!
                        if (isBlock(level, pos, iface)) {
                            interfaces.add(pos);
                        } else if (isSmartCooling(level, pos)) {
                            if (smartCoolingPos != null) return ValidationResult.INVALID;
                            smartCoolingPos = pos;
                        } else if (!isBlock(level, pos, casing)) {
                            return ValidationResult.INVALID;
                        }
                    } else {
                        if (!isBlock(level, pos, casing)) return ValidationResult.INVALID;
                    }
                }
                members.add(pos);
            }
        }

        // Layer y = 2 (top, dy = 0 from elevated controller at (1, 2, 0))
        for (int x = -1; x <= 3; x++) {
            for (int z = 0; z <= 2; z++) {
                if (x == 1 && z == 0) continue; // controller itself
                BlockPos pos = toWorld(controllerPos, front, x, 2, z, WorkstationTier.MEGA);
                boolean isCore = (z == 1 && x >= 0 && x <= 2);
                if (z == 2 && x == 1) {
                    // Top back center (1, 2, 2): allows optional Smart Cooling Module or Casing
                    if (isSmartCooling(level, pos)) {
                        if (smartCoolingPos != null) return ValidationResult.INVALID;
                        smartCoolingPos = pos;
                    } else if (!isBlock(level, pos, casing)) {
                        return ValidationResult.INVALID;
                    }
                } else if (!isBlock(level, pos, isCore ? core : casing)) {
                    return ValidationResult.INVALID;
                }
                members.add(pos);
                if ((x == -1 || x == 3) && (z == 0 || z == 2)) {
                    powerPorts.add(pos);
                }
            }
        }

        if (conflictsWithOtherController(level, controllerPos, members)) {
            return ValidationResult.INVALID;
        }

        return new ValidationResult(true, Set.copyOf(members), Set.copyOf(powerPorts),
            List.copyOf(interfaces), inHatchPos, outHatchPos, smartCoolingPos);
    }

    private static boolean isBlock(Level level, BlockPos pos, Block expected) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(expected);
    }

    private static boolean isSmartCooling(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ECOLargeIntegratedWorkingStationSmartCoolingModule)) {
            return false;
        }
        // Do not hijack a smart cooling module already formed in a vanilla ECO Large Workstation
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof ECOLargeIntegratedWorkingStationInputHatchBlockEntity hatch) {
            return hatch.getCluster() == null;
        }
        return false;
    }

    private static boolean conflictsWithOtherController(Level level, BlockPos selfPos, Set<BlockPos> members) {
        for (BlockPos pos : members) {
            if (pos.equals(selfPos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof TieredWorkstationPartBlockEntity part) {
                BlockPos owner = part.getControllerPos();
                if (owner != null && !owner.equals(selfPos)) return true;
            } else if (be instanceof TieredWorkstationInputHatchBlockEntity hatch) {
                BlockPos owner = hatch.getControllerPos();
                if (owner != null && !owner.equals(selfPos)) return true;
            } else if (be instanceof TieredWorkstationOutputHatchBlockEntity hatch) {
                BlockPos owner = hatch.getControllerPos();
                if (owner != null && !owner.equals(selfPos)) return true;
            } else if (be instanceof TieredWorkstationInterfaceBlockEntity iface) {
                BlockPos owner = iface.getControllerPos();
                if (owner != null && !owner.equals(selfPos)) return true;
            } else if (be instanceof ISmartCoolingHostBridge bridge) {
                BlockPos owner = bridge.neoecoaeCompat$getCompatControllerPos();
                if (owner != null && !owner.equals(selfPos)) return true;
            }
        }
        return false;
    }

    /** Scans within the max Mega footprint radius (including dy=±2 for elevated controller) to revalidate. */
    public static void notifyNearbyControllers(ServerLevel level, BlockPos changedPos) {
        List<ICompatWorkstationController> targets = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(changedPos.offset(-2, -2, -2), changedPos.offset(2, 2, 2))) {
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockEntity(pos) instanceof ICompatWorkstationController controller) {
                targets.add(controller);
            }
        }
        for (ICompatWorkstationController controller : targets) {
            controller.revalidateStructure();
        }
    }
}
