package cn.lsnh.neoecocompat.workstation;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridMultiblock;
import appeng.api.networking.IGridNode;
import appeng.api.orientation.BlockOrientation;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Iterator;
import java.util.Objects;
import java.util.Set;

/**
 * Casing & Superconducting Matrix Core block entity.
 * Conducts the ME network internally inside the formed multiblock without exposing external cable or power ports
 * (all external AE / Overload Frequency Card connections enter through the Pattern Bus).
 */
public class TieredWorkstationPartBlockEntity extends AENetworkedBlockEntity {
    @Nullable
    private BlockPos controllerPos;

    public TieredWorkstationPartBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        getMainNode()
            .setFlags(GridFlags.MULTIBLOCK)
            .setIdlePowerUsage(0)
            .addService(IGridMultiblock.class, this::getMultiblockNodes);
        onGridConnectableSidesChanged();
    }

    private Iterator<IGridNode> getMultiblockNodes() {
        var c = controller();
        if (c != null) return c.getMultiblockNodes();
        IGridNode self = getMainNode().getNode();
        return self != null ? Collections.singleton(self).iterator() : Collections.emptyIterator();
    }

    @Override
    public void onReady() {
        if (getMainNode().isReady()) return;
        super.onReady();
        onGridConnectableSidesChanged();
    }

    @Nullable
    public BlockPos getControllerPos() {
        return controllerPos;
    }

    public void attach(@Nullable BlockPos controllerPos, boolean ignoredPowerPort) {
        boolean changed = !Objects.equals(this.controllerPos, controllerPos);
        this.controllerPos = controllerPos;
        if (level != null && !level.isClientSide) {
            BlockState state = getBlockState();
            if (state.hasProperty(TieredWorkstationPartBlock.FORMED) && state.hasProperty(TieredWorkstationPartBlock.POWER_PORT)) {
                BlockState next = state
                    .setValue(TieredWorkstationPartBlock.FORMED, controllerPos != null)
                    .setValue(TieredWorkstationPartBlock.POWER_PORT, false);
                if (next.hasProperty(TieredWorkstationPartBlock.WORKING) && controllerPos == null) {
                    next = next.setValue(TieredWorkstationPartBlock.WORKING, false);
                }
                if (next != state) {
                    level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
                }
            }
            if (changed) {
                if (getMainNode().isReady()) {
                    onGridConnectableSidesChanged();
                }
                markForUpdate();
            }
        }
    }

    public void setWorkingState(boolean working) {
        if (level == null || level.isClientSide) return;
        BlockState state = getBlockState();
        if (state.hasProperty(TieredWorkstationPartBlock.WORKING)) {
            boolean target = controllerPos != null && working;
            if (state.getValue(TieredWorkstationPartBlock.WORKING) != target) {
                level.setBlock(worldPosition, state.setValue(TieredWorkstationPartBlock.WORKING, target), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Nullable
    private TieredWorkstationControllerBlockEntity controller() {
        if (controllerPos == null || level == null || !level.hasChunkAt(controllerPos)) return null;
        return level.getBlockEntity(controllerPos) instanceof TieredWorkstationControllerBlockEntity c && c.isFormed() ? c : null;
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        var c = controller();
        if (c == null) return EnumSet.noneOf(Direction.class);
        return c.getInternalConnections(worldPosition);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.NONE;
    }
}
