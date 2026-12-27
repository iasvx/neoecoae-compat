package cn.lsnh.neoecocompat.workstation;

import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import cn.lsnh.neoecocompat.ModBlockEntities;
import cn.lsnh.neoecocompat.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

public class TieredWorkstationInterfaceBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");

    private final WorkstationTier tier;

    public TieredWorkstationInterfaceBlock(WorkstationTier tier, Properties properties) {
        super(properties);
        this.tier = tier;
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(FORMED, false));
    }

    public WorkstationTier getTier() { return tier; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, FORMED);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TieredWorkstationInterfaceBlockEntity iface) {
            MenuOpener.open(
                tier == WorkstationTier.COMPACT ? ModMenus.COMPACT_INTERFACE.get() : ModMenus.MEGA_INTERFACE.get(),
                player,
                MenuLocators.forBlockEntity(iface)
            );
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof TieredWorkstationInterfaceBlockEntity iface) {
            owner = iface.getControllerPos();
            iface.dropContents();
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
    protected void neighborChanged(
        BlockState state,
        Level level,
        BlockPos pos,
        Block neighborBlock,
        BlockPos neighborPos,
        boolean movedByPiston
    ) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof TieredWorkstationInterfaceBlockEntity iface) {
            iface.onNeighborRedstoneChanged();
        }
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
        Level level,
        BlockState state,
        BlockEntityType<T> blockEntityType
    ) {
        if (level.isClientSide) return null;
        BlockEntityType<TieredWorkstationInterfaceBlockEntity> expected = tier == WorkstationTier.COMPACT
            ? ModBlockEntities.COMPACT_INTERFACE.get()
            : ModBlockEntities.MEGA_INTERFACE.get();
        return blockEntityType == expected
            ? (lvl, pos, st, be) -> ((TieredWorkstationInterfaceBlockEntity) be).serverTick()
            : null;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        BlockEntityType<TieredWorkstationInterfaceBlockEntity> type = tier == WorkstationTier.COMPACT
            ? ModBlockEntities.COMPACT_INTERFACE.get()
            : ModBlockEntities.MEGA_INTERFACE.get();
        return new TieredWorkstationInterfaceBlockEntity(type, pos, state, tier);
    }
}
