package cn.lsnh.neoecocompat.workstation;

import cn.lsnh.neoecocompat.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jetbrains.annotations.Nullable;

public class TieredWorkstationPartBlock extends Block implements EntityBlock {
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty POWER_PORT = BooleanProperty.create("power_port");
    public static final BooleanProperty WORKING = BooleanProperty.create("working");

    private final WorkstationTier tier;
    private final boolean core;

    public TieredWorkstationPartBlock(WorkstationTier tier, boolean core, Properties properties) {
        super(properties);
        this.tier = tier;
        this.core = core;
        registerDefaultState(stateDefinition.any()
            .setValue(FORMED, false)
            .setValue(POWER_PORT, false)
            .setValue(WORKING, false));
    }

    public WorkstationTier getTier() { return tier; }
    public boolean isCore() { return core; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FORMED, POWER_PORT, WORKING);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(state.getBlock()) && level instanceof ServerLevel serverLevel) {
            TieredWorkstationStructure.notifyNearbyControllers(serverLevel, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        BlockPos owner = null;
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TieredWorkstationPartBlockEntity part) {
            owner = part.getControllerPos();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel) {
            if (owner != null && serverLevel.hasChunkAt(owner)
                && serverLevel.getBlockEntity(owner) instanceof ICompatWorkstationController controller) {
                controller.revalidateStructure();
            } else {
                TieredWorkstationStructure.notifyNearbyControllers(serverLevel, pos);
            }
        }
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TieredWorkstationPartBlockEntity(ModBlockEntities.WORKSTATION_PART.get(), pos, state);
    }
}
