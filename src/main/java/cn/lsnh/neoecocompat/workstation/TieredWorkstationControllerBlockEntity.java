package cn.lsnh.neoecocompat.workstation;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.config.PowerUnit;
import appeng.api.crafting.IPatternDetails;
import appeng.api.inventories.InternalInventory;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridMultiblock;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyService;
import appeng.api.networking.security.IActionSource;
import appeng.api.networking.ticking.IGridTickable;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.networking.ticking.TickingRequest;
import appeng.api.orientation.BlockOrientation;
import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.MEStorage;
import appeng.api.util.AECableType;
import appeng.blockentity.grid.AENetworkedPoweredBlockEntity;
import appeng.blockentity.networking.CreativeEnergyCellBlockEntity;
import cn.dancingsnow.neoecoae.all.NERecipeTypes;
import cn.dancingsnow.neoecoae.api.workstation.ECOWorkstationModules;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.ECOLargeIntegratedWorkingStationInputHatchBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermalDifficulty;
import cn.dancingsnow.neoecoae.config.NEConfig;
import cn.dancingsnow.neoecoae.grid.crafting.execution.worker.lifecycle.ECOCraftingJobLifecycle;
import cn.dancingsnow.neoecoae.integration.ae2.AE2PatternIntrospection;
import cn.dancingsnow.neoecoae.integration.ae2lt.WorkstationLightningInputs;
import cn.dancingsnow.neoecoae.integration.appflux.WorkstationFluxEnergy;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlanContext;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlacementPlan;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockPlacementService;
import cn.dancingsnow.neoecoae.multiblock.placement.MultiBlockRotation;
import cn.dancingsnow.neoecoae.multiblock.placement.PlannedBlock;
import cn.dancingsnow.neoecoae.multiblock.placement.RequiredItem;
import cn.dancingsnow.neoecoae.multiblock.placement.WorldPlannedBlock;
import cn.dancingsnow.neoecoae.recipe.CoolingRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipe;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationRecipes;
import cn.lsnh.neoecocompat.ModMultiBlocks;
import cn.lsnh.neoecocompat.compat.ae2ts.Ae2tsCompatBridge;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Core controller for Compact (2x2x2, 0.5x energy, 1/4 parallelism, 1 card) and
 * Mega (5x3x3, 2.0x energy, up to 2.1B parallelism, 6 cards) Integrated Working Stations.
 * Fully compatible with ECO's native Smart Cooling Controller and all NeoECOAE / addon upgrade cards.
 */
public class TieredWorkstationControllerBlockEntity extends AENetworkedPoweredBlockEntity
    implements IGridTickable, IGridMultiblock, ICompatWorkstationController {

    private static final int MAX_PENDING_BATCHES = 512;
    private static final int MAX_PENDING_OUTPUT_STACKS = 4096;
    private static final int MAX_BATCHES_PER_TICK = 256;
    private static final long TICK_BATCH_BUDGET_NANOS = 1_500_000L;
    private static final int MAX_PATTERN_MATCH_CACHE_SIZE = 1024;
    private static final int COOLANT_PER_TICK = LargeWorkstationThermal.COOLANT_PER_TICK;
    private static final int SMART_COOLANT_PER_TICK =
        COOLANT_PER_TICK * ECOLargeIntegratedWorkingStationBlockEntity.SMART_COOLING_COOLANT_MULTIPLIER;
    private static final int SMART_COOLING_AE_PER_TICK =
        ECOLargeIntegratedWorkingStationBlockEntity.SMART_COOLING_AE_PER_TICK;
    private static final ResourceLocation REGULAR_MODULE = DynamicModuleInventory.REGULAR_MODULE;
    private static final TagKey<Fluid> RECOVERY_COOLANTS_TAG = FluidTags.create(
        ResourceLocation.fromNamespaceAndPath("neoecoae", "workstation_recovery_coolants")
    );

    @Nullable private static final MethodHandle COOLING_RATE_HANDLE;
    @Nullable private static final MethodHandle WORKSTATION_PARALLELISM_HANDLE;

    static {
        MethodHandle rate = null;
        MethodHandle parallel = null;
        try {
            var lookup = MethodHandles.publicLookup();
            rate = lookup.findVirtual(CoolingRecipe.class, "workstationCoolingRate", MethodType.methodType(double.class));
        } catch (Throwable ignored) {}
        try {
            var lookup = MethodHandles.publicLookup();
            parallel = lookup.findVirtual(CoolingRecipe.class, "workstationParallelism", MethodType.methodType(int.class));
        } catch (Throwable ignored) {}
        COOLING_RATE_HANDLE = rate;
        WORKSTATION_PARALLELISM_HANDLE = parallel;
    }

    private final WorkstationTier tier;
    private final DynamicModuleInventory moduleInventory;
    private final Deque<PendingBatch> pendingBatches = new ArrayDeque<>();
    private final Map<ResourceLocation, Long> coolantByproductRemainders = new LinkedHashMap<>();
    private boolean hadDroppedBatchesOnLoad;

    // Multiblock topology state
    private boolean formed;
    private boolean working;
    private Set<BlockPos> memberPositions = Set.of();
    private Set<BlockPos> powerPortPositions = Set.of();
    private List<BlockPos> interfacePositions = List.of();
    @Nullable private BlockPos inputHatchPos;
    @Nullable private BlockPos outputHatchPos;
    @Nullable private BlockPos smartCoolingPos;

    // Coolant recipe cache & network sync throttle
    @Nullable private RecipeManager cachedCoolantRecipeManager;
    @Nullable private Fluid cachedCoolantFluid;
    @Nullable private RecipeHolder<CoolingRecipe> cachedCoolantRecipeHolder;
    private long lastCoolantSyncTick = -1L;

    // Settings & thermal state
    private boolean overclocked;
    private boolean activeCooling;
    private boolean preheating;
    private boolean fePreferred;
    private double temperature = LargeWorkstationThermal.MIN_TEMPERATURE;
    private boolean overheated;
    private int recoveryTicks;
    private int parallelPenaltyStep;
    private LargeWorkstationThermalDifficulty lastDifficulty = LargeWorkstationThermal.difficulty();
    private boolean lastIgnoreUpgradeCards = NEConfig.largeWorkstationIgnoreUpgradeCards;
    private long pendingProcessingCrafts;
    private double speedCredit;
    private int smartCoolingCoolantDemand;
    private int lastCoolingProblem; // 0=ok, 1=no coolant, 2=output full, 3=no power
    private int lastPauseReason;    // 0=none, 1=module mismatch, 2=missing power, 3=missing extra, 4=cooling, 5=output full
    private boolean needsInitialValidation = true;
    private double processingHeatPerSecond;
    private double preheatPerSecond;
    private double coolingPerSecond;
    private double naturalCoolingPerSecond;
    private double temperatureChangePerSecond;

    // Short visual hold for 1-tick batch completions so GUI parallel occupancy never flickers to 0
    private long lastExecutedBatchCrafts;
    private long lastExecutedBatchTick = -1L;

    // Same-tick post-accounting fast-path quota & per-pattern recipe match cache (5.6 & 5.7)
    private long fastPathWorkTick = -1L;
    private long fastPathBaseWorkThisTick;
    private final Map<IPatternDetails, CachedPatternMatch> patternMatchCache = new HashMap<>();
    private long cachedMatchReloadGen = -1L;
    private long cachedMatchModuleRevision = -1L;
    private boolean cachedMatchIgnoreUpgradeCards;

    private record CachedPatternMatch(
        boolean supported,
        @Nullable LargeWorkstationRecipes.PatternMatch match,
        boolean awaitingModule,
        @Nullable KeyCounter templatePerCraftInputs,
        @Nullable KeyCounter perCraftOutputs,
        @Nullable KeyCounter singleCopyMissingExtras
    ) {}

    // Client-side animation sync throttle & smooth visual interpolation state
    private double lastSyncedTemperature = Double.NaN;
    private boolean lastSyncedOverheated;
    private boolean lastSyncedWorking;
    private boolean lastSyncedOverclocked;
    private boolean lastSyncedActiveCooling;
    private boolean lastSyncedPreheating;
    private boolean lastSyncedSmartCooling;
    private boolean lastSyncedOnline;
    private long lastVisualSyncTick = -1L;
    private boolean clientSmartCooling;
    private boolean clientOnline;
    private double clientVisualTemperature = LargeWorkstationThermal.MIN_TEMPERATURE;
    private float clientFlowPhase;
    private long clientLastRenderNanos;

    public TieredWorkstationControllerBlockEntity(
        BlockEntityType<?> type,
        BlockPos pos,
        BlockState state,
        WorkstationTier tier
    ) {
        super(type, pos, state);
        this.tier = tier;
        this.moduleInventory = new DynamicModuleInventory(tier.hasDynamicModuleSlots(), () -> {
            setChanged();
            wakeGrid();
            markForUpdate();
            for (var iface : getInterfaceEntities()) {
                iface.onControllerModuleChanged();
            }
        });

        getMainNode()
            .setFlags(GridFlags.MULTIBLOCK)
            .setIdlePowerUsage(0)
            .addService(IGridTickable.class, this)
            .addService(IGridMultiblock.class, this);
        onGridConnectableSidesChanged();
        setInternalMaxPower(tier.maxPowerStorage());
    }

    @Override
    public InternalInventory getInternalInventory() {
        return InternalInventory.empty();
    }

    public WorkstationTier getTier() { return tier; }
    public boolean isFormed() { return formed; }
    public boolean isWorking() { return working; }
    public boolean isOverclocked() { return overclocked; }
    public boolean isActiveCooling() { return activeCooling || hasSmartCoolingModule(); }
    public boolean isRawActiveCooling() { return activeCooling; }
    public boolean isPreheating() { return preheating && !hasSmartCoolingModule(); }
    public boolean isRawPreheating() { return preheating; }
    public boolean isSmartCoolingVisual() {
        return level != null && level.isClientSide ? clientSmartCooling : hasSmartCoolingModule();
    }
    public boolean isOnlineVisual() {
        return level != null && level.isClientSide ? clientOnline : (formed && getMainNode().isActive());
    }
    public boolean isFePreferred() { return fePreferred; }
    public boolean isOverheated() {
        return isTemperatureEnabled() && (overheated || temperature >= LargeWorkstationThermal.overheatTemperature());
    }
    public double getTemperatureKelvin() { return temperature; }
    public double getClientVisualTemperature() { return clientVisualTemperature; }
    public void setClientVisualTemperature(double kelvin) { this.clientVisualTemperature = kelvin; }
    public float getClientFlowPhase() { return clientFlowPhase; }
    public void setClientFlowPhase(float phase) { this.clientFlowPhase = phase; }
    public long getClientLastRenderNanos() { return clientLastRenderNanos; }
    public void setClientLastRenderNanos(long nanos) { this.clientLastRenderNanos = nanos; }
    public int getRecoveryTicks() { return recoveryTicks; }
    public double getProcessingHeatPerSecond() { return processingHeatPerSecond; }
    public double getPreheatPerSecond() { return preheatPerSecond; }
    public double getCoolingPerSecond() { return coolingPerSecond; }
    public double getNaturalCoolingPerSecond() { return naturalCoolingPerSecond; }
    public double getTemperatureChangePerSecond() { return temperatureChangePerSecond; }
    public int getPendingBatchCount() { return pendingBatches.size(); }
    public int getLastPauseReason() { return lastPauseReason; }
    public IItemHandlerModifiable getModuleInventory() { return moduleInventory; }
    public DynamicModuleInventory getDynamicModuleInventory() { return moduleInventory; }
    public int getInstalledModuleCount() { return moduleInventory.getInstalledCount(); }

    public double getGridStoredAe() {
        var grid = getMainNode().getGrid();
        return grid == null ? 0.0D : Math.max(0.0D, grid.getEnergyService().getStoredPower());
    }

    public double getGridMaxAe() {
        var grid = getMainNode().getGrid();
        return grid == null ? 0.0D : Math.max(0.0D, grid.getEnergyService().getMaxStoredPower());
    }

    public long getMaxBufferChargePerTick() {
        return Math.max(256_000L, (long) (getAEMaxPower() * 0.05D));
    }

    public boolean hasFluxStorageSupport() {
        return WorkstationFluxEnergy.available();
    }

    public boolean hasSmartCoolingModule() {
        return getSmartCoolingModule() != null;
    }

    @Nullable
    public ECOLargeIntegratedWorkingStationInputHatchBlockEntity getSmartCoolingModule() {
        if (!formed || smartCoolingPos == null || level == null || !level.hasChunkAt(smartCoolingPos)) return null;
        if (level.getBlockEntity(smartCoolingPos) instanceof ECOLargeIntegratedWorkingStationInputHatchBlockEntity hatch
            && hatch.isSmartCoolingModule()) {
            return hatch;
        }
        return null;
    }

    @Nullable
    public TieredWorkstationInputHatchBlockEntity getInputHatch() {
        if (!formed || inputHatchPos == null || level == null || !level.hasChunkAt(inputHatchPos)) return null;
        return level.getBlockEntity(inputHatchPos) instanceof TieredWorkstationInputHatchBlockEntity h ? h : null;
    }

    @Nullable
    public TieredWorkstationOutputHatchBlockEntity getOutputHatch() {
        if (!formed || outputHatchPos == null || level == null || !level.hasChunkAt(outputHatchPos)) return null;
        return level.getBlockEntity(outputHatchPos) instanceof TieredWorkstationOutputHatchBlockEntity h ? h : null;
    }

    public List<TieredWorkstationInterfaceBlockEntity> getInterfaceEntities() {
        if (!formed || interfacePositions.isEmpty() || level == null) return List.of();
        List<TieredWorkstationInterfaceBlockEntity> result = new ArrayList<>(interfacePositions.size());
        for (BlockPos pos : interfacePositions) {
            if (level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof TieredWorkstationInterfaceBlockEntity i) {
                result.add(i);
            }
        }
        return result;
    }

    @Nullable
    public TieredWorkstationInterfaceBlockEntity getInterfaceEntity() {
        var list = getInterfaceEntities();
        return list.isEmpty() ? null : list.getFirst();
    }

    @Nullable
    public FluidTank getActiveCoolantTank() {
        var smart = getSmartCoolingModule();
        if (smart != null) return smart.tank;
        var input = getInputHatch();
        return input != null ? input.tank : null;
    }

    // ---- User toggles ----

    public void toggleOverclocked() {
        overclocked = !overclocked;
        if (!overclocked) preheating = false;
        setChanged();
        wakeGrid();
        markForUpdate();
    }

    public void toggleActiveCooling() {
        if (hasSmartCoolingModule()) return;
        activeCooling = !activeCooling;
        setChanged();
        wakeGrid();
        markForUpdate();
    }

    public void togglePreheating() {
        if (hasSmartCoolingModule() || !isTemperatureEnabled()) return;
        preheating = !preheating;
        if (preheating) overclocked = true;
        setChanged();
        wakeGrid();
        markForUpdate();
    }

    public void togglePowerPriority() {
        fePreferred = !fePreferred;
        setChanged();
        markForUpdate();
    }

    // ---- Multiblock formation & auto-build ----

    @Override
    public void onReady() {
        super.onReady();
        if (level instanceof ServerLevel serverLevel) {
            serverLevel.getServer().executeIfPossible(() -> {
                if (!isRemoved() && level == serverLevel) {
                    revalidateStructure();
                }
            });
        }
    }

    @Override
    public void revalidateStructure() {
        if (!(level instanceof ServerLevel serverLevel) || isRemoved()) return;
        needsInitialValidation = false;
        Direction facing = getBlockState().hasProperty(TieredWorkstationBlock.FACING)
            ? getBlockState().getValue(TieredWorkstationBlock.FACING)
            : Direction.NORTH;

        var result = TieredWorkstationStructure.validate(serverLevel, worldPosition, facing, tier);
        if (!result.valid()) {
            teardownMultiblock();
            return;
        }

        // Detach any old members no longer in the structure
        for (BlockPos oldPos : memberPositions) {
            if (!result.allMembers().contains(oldPos)) {
                detachMember(serverLevel, oldPos);
            }
        }

        this.formed = true;
        this.memberPositions = result.allMembers();
        this.powerPortPositions = result.powerPorts();
        this.interfacePositions = result.interfacePositions();
        this.inputHatchPos = result.inputHatchPos();
        this.outputHatchPos = result.outputHatchPos();
        this.smartCoolingPos = result.smartCoolingPos();

        if (this.smartCoolingPos != null) {
            this.activeCooling = true;
            this.preheating = false;
        }

        // Attach all members
        for (BlockPos pos : memberPositions) {
            if (pos.equals(worldPosition)) continue;
            BlockEntity be = serverLevel.getBlockEntity(pos);
            if (be instanceof TieredWorkstationPartBlockEntity part) {
                part.attach(worldPosition, powerPortPositions.contains(pos));
            } else if (be instanceof TieredWorkstationInputHatchBlockEntity hatch) {
                hatch.attach(worldPosition);
            } else if (be instanceof TieredWorkstationOutputHatchBlockEntity hatch) {
                hatch.attach(worldPosition);
            } else if (be instanceof TieredWorkstationInterfaceBlockEntity iface) {
                iface.attach(worldPosition);
            } else if (be instanceof ISmartCoolingHostBridge bridge) {
                bridge.neoecoaeCompat$setCompatController(worldPosition);
            }
        }

        syncBlockState();
        if (hadDroppedBatchesOnLoad && pendingBatches.isEmpty()) {
            hadDroppedBatchesOnLoad = false;
            for (var iface : getInterfaceEntities()) {
                iface.getWorkstationProvider().clearStaleResultLock();
            }
        }
        if (getMainNode().isReady()) {
            onGridConnectableSidesChanged();
        }
        serverLevel.invalidateCapabilities(worldPosition);
        wakeGrid();
        markForUpdate();
    }

    public void teardownMultiblock() {
        teardownMultiblock(false);
    }

    public void teardownMultiblock(boolean removing) {
        if (!(level instanceof ServerLevel serverLevel)) return;
        boolean wasFormed = this.formed;
        Set<BlockPos> oldMembers = this.memberPositions;

        this.formed = false;
        this.working = false;
        this.memberPositions = Set.of();
        this.powerPortPositions = Set.of();
        this.interfacePositions = List.of();
        this.inputHatchPos = null;
        this.outputHatchPos = null;
        this.smartCoolingPos = null;

        for (BlockPos pos : oldMembers) {
            if (!pos.equals(worldPosition)) {
                detachMember(serverLevel, pos);
            }
        }

        if (wasFormed && !removing) {
            syncBlockState();
            if (getMainNode().isReady()) {
                onGridConnectableSidesChanged();
            }
            serverLevel.invalidateCapabilities(worldPosition);
            markForUpdate();
        }
    }

    private void detachMember(ServerLevel serverLevel, BlockPos pos) {
        if (!serverLevel.hasChunkAt(pos)) return;
        BlockEntity be = serverLevel.getBlockEntity(pos);
        if (be instanceof TieredWorkstationPartBlockEntity part && worldPosition.equals(part.getControllerPos())) {
            part.attach(null, false);
        } else if (be instanceof TieredWorkstationInputHatchBlockEntity hatch && worldPosition.equals(hatch.getControllerPos())) {
            hatch.attach(null);
        } else if (be instanceof TieredWorkstationOutputHatchBlockEntity hatch && worldPosition.equals(hatch.getControllerPos())) {
            hatch.attach(null);
        } else if (be instanceof TieredWorkstationInterfaceBlockEntity iface && worldPosition.equals(iface.getControllerPos())) {
            iface.attach(null);
        } else if (be instanceof ISmartCoolingHostBridge bridge && worldPosition.equals(bridge.neoecoaeCompat$getCompatControllerPos())) {
            bridge.neoecoaeCompat$setCompatController(null);
        }
    }

    public boolean autoBuild(ServerPlayer player) {
        if (!(level instanceof ServerLevel serverLevel) || formed) return false;
        MultiBlockPlacementPlan plan = buildPlacementPlan(serverLevel);
        if (!plan.getConflictPositions().isEmpty()) {
            player.displayClientMessage(Component.translatable("gui.neoecoae_compat.workstation.build_conflict"), true);
            return false;
        }
        if (!player.isCreative() && !MultiBlockPlacementService.hasRequiredItems(player, plan.getRequiredItems())) {
            player.displayClientMessage(Component.translatable("gui.neoecoae_compat.workstation.build_missing"), true);
            return false;
        }
        boolean ok = MultiBlockPlacementService.buildInstant(serverLevel, plan, player);
        if (ok) {
            revalidateStructure();
            player.displayClientMessage(Component.translatable("gui.neoecoae_compat.workstation.build_success"), true);
        }
        return ok;
    }

    private MultiBlockPlacementPlan buildPlacementPlan(ServerLevel serverLevel) {
        if (tier == WorkstationTier.COMPACT) {
            return MultiBlockPlacementService.preview(
                serverLevel, worldPosition, getBlockState(), ModMultiBlocks.forTier(tier), 0, false);
        }
        Direction facing = getBlockState().hasProperty(TieredWorkstationBlock.FACING)
            ? getBlockState().getValue(TieredWorkstationBlock.FACING)
            : Direction.NORTH;
        BlockPos anchor = TieredWorkstationStructure.controllerAnchor(tier);
        MultiBlockPlanContext context = new MultiBlockPlanContext(0);
        ModMultiBlocks.forTier(tier).createLevel(context);

        List<WorldPlannedBlock> allBlocks = new ArrayList<>();
        List<WorldPlannedBlock> missingBlocks = new ArrayList<>();
        List<BlockPos> conflictPositions = new ArrayList<>();
        List<RequiredItem> requiredItems = new ArrayList<>();
        int reused = 0;

        for (PlannedBlock planned : context.getPlannedBlocks()) {
            BlockPos rel = planned.relativePos();
            if (rel.equals(anchor)) continue;
            BlockPos worldPos = TieredWorkstationStructure.toWorld(
                worldPosition, facing, rel.getX(), rel.getY(), rel.getZ(), tier);
            BlockState targetState = MultiBlockRotation.rotateState(planned.targetState(), facing, false);
            WorldPlannedBlock worldBlock = new WorldPlannedBlock(
                worldPos,
                targetState,
                planned.requiredItem().copy(),
                planned.requirement().transform(s -> MultiBlockRotation.rotateState(s, facing, false))
            );
            allBlocks.add(worldBlock);
            BlockState existing = serverLevel.getBlockState(worldPos);
            if (MultiBlockPlacementService.acceptsExisting(serverLevel, worldBlock, existing)) {
                reused++;
                continue;
            }
            if (existing.isAir() || existing.canBeReplaced()) {
                missingBlocks.add(worldBlock);
                mergeRequiredItem(requiredItems, worldBlock.requiredItem());
            } else {
                conflictPositions.add(worldPos);
            }
        }
        return new MultiBlockPlacementPlan(allBlocks, missingBlocks, conflictPositions, requiredItems, reused);
    }

    private static void mergeRequiredItem(List<RequiredItem> requiredItems, ItemStack toAdd) {
        for (int i = 0; i < requiredItems.size(); i++) {
            RequiredItem existing = requiredItems.get(i);
            if (ItemStack.isSameItemSameComponents(existing.stack(), toAdd)) {
                requiredItems.set(i, existing.grow(toAdd.getCount()));
                return;
            }
        }
        requiredItems.add(new RequiredItem(toAdd, toAdd.getCount()));
    }

    public EnumSet<Direction> getInternalConnections(BlockPos memberPos) {
        EnumSet<Direction> sides = EnumSet.noneOf(Direction.class);
        if (!formed || level == null) return sides;
        for (Direction dir : Direction.values()) {
            if (memberPositions.contains(memberPos.relative(dir))) {
                sides.add(dir);
            }
        }
        return sides;
    }

    @Override
    public Set<Direction> getGridConnectableSides(BlockOrientation orientation) {
        if (!formed) return EnumSet.noneOf(Direction.class);
        return getInternalConnections(worldPosition);
    }

    @Override
    public AECableType getCableConnectionType(Direction dir) {
        return AECableType.NONE;
    }

    @Override
    public Iterator<IGridNode> getMultiblockNodes() {
        List<IGridNode> nodes = new ArrayList<>();
        if (level != null && formed) {
            for (BlockPos pos : memberPositions) {
                if (!level.hasChunkAt(pos)) continue;
                BlockEntity be = level.getBlockEntity(pos);
                if (be instanceof appeng.me.helpers.IGridConnectedBlockEntity gridBe) {
                    IGridNode node = gridBe.getGridNode();
                    if (node != null) nodes.add(node);
                }
            }
        }
        return nodes.iterator();
    }

    @Override
    @Nullable
    public IEnergyStorage getEnergyStorage(@Nullable Direction side) {
        return null;
    }

    /** 2-tank read-only view [coolant input, hot coolant output] for ECO's WorkstationFluidGauge. */
    public IFluidHandler getDisplayFluidHandler() {
        return new IFluidHandler() {
            @Override public int getTanks() { return 2; }
            @Override public FluidStack getFluidInTank(int tank) {
                if (tank == 0) {
                    var t = getActiveCoolantTank();
                    return t == null ? FluidStack.EMPTY : t.getFluid();
                }
                var out = getOutputHatch();
                return out == null ? FluidStack.EMPTY : out.tank.getFluid();
            }
            @Override public int getTankCapacity(int tank) {
                if (tank == 0) {
                    var t = getActiveCoolantTank();
                    return t == null ? tier.hatchCapacity() : t.getCapacity();
                }
                var out = getOutputHatch();
                return out == null ? tier.hatchCapacity() : out.tank.getCapacity();
            }
            @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }
            @Override public int fill(FluidStack resource, FluidAction action) { return 0; }
            @Override public FluidStack drain(FluidStack resource, FluidAction action) { return FluidStack.EMPTY; }
            @Override public FluidStack drain(int maxDrain, FluidAction action) { return FluidStack.EMPTY; }
        };
    }

    private void syncBlockState() {
        if (level == null || level.isClientSide || isRemoved()) return;
        BlockState state = level.getBlockState(worldPosition);
        if (!state.is(getBlockState().getBlock())) return;
        if (state.hasProperty(TieredWorkstationBlock.FORMED) && state.hasProperty(TieredWorkstationBlock.WORKING)) {
            boolean activeWorking = formed && working;
            BlockState next = state
                .setValue(TieredWorkstationBlock.FORMED, formed)
                .setValue(TieredWorkstationBlock.WORKING, activeWorking);
            if (next != state) {
                level.setBlock(worldPosition, next, Block.UPDATE_CLIENTS);
            }
            if (tier == WorkstationTier.MEGA && !memberPositions.isEmpty()) {
                for (BlockPos pos : memberPositions) {
                    if (pos.equals(worldPosition) || !level.hasChunkAt(pos)) continue;
                    if (level.getBlockState(pos).is(cn.lsnh.neoecocompat.ModBlocks.MEGA_CORE.get())
                        && level.getBlockEntity(pos) instanceof TieredWorkstationPartBlockEntity corePart) {
                        corePart.setWorkingState(activeWorking);
                    }
                }
            }
        }
    }

    public void dropContents() {
        if (level == null || level.isClientSide) return;
        for (ItemStack stack : moduleInventory.drainAll()) {
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, stack);
        }
        if (!pendingBatches.isEmpty()) {
            IGrid grid = getMainNode().getGrid();
            MEStorage storage = grid != null ? grid.getStorageService().getInventory() : null;
            IActionSource source = IActionSource.ofMachine(this);
            Set<UUID> finishedJobs = new LinkedHashSet<>();
            for (PendingBatch batch : pendingBatches) {
                if (storage != null) {
                    if (!batch.processed && !isCounterEmpty(batch.ownedInputs)) {
                        returnCounterToStorage(batch.ownedInputs, storage, source);
                    }
                    if (!isCounterEmpty(batch.pendingOutputs)) {
                        deliverCounterToStorage(batch.pendingOutputs, storage, source);
                    }
                }
                if (batch.craftingJobId != null) {
                    finishedJobs.add(batch.craftingJobId);
                }
            }
            pendingBatches.clear();
            for (UUID jobId : finishedJobs) {
                finishJobLifecycle(level, jobId);
            }
            setChanged();
        }
    }

    // ---- Multi-card upgrade module matching ----

    public Set<ResourceLocation> getInstalledModuleIds() {
        return moduleInventory.getInstalledModuleIds();
    }

    @Nullable
    private LargeWorkstationRecipes.PatternMatch findMatchingRecipe(KeyCounter perCraftInputs, KeyCounter perCraftOutputs) {
        if (level == null) return null;
        var globalBest = LargeWorkstationRecipes.findScaled(level, perCraftInputs, perCraftOutputs);
        if (globalBest == null) return null;
        if (NEConfig.largeWorkstationIgnoreUpgradeCards) {
            return globalBest;
        }
        Set<ResourceLocation> installed = getInstalledModuleIds();
        ResourceLocation bestSourceType = globalBest.recipe().sourceType();
        for (ResourceLocation moduleId : installed) {
            if (ECOWorkstationModules.unlocks(moduleId, bestSourceType)) {
                return globalBest;
            }
        }
        // Fallback when the globally cheapest recipe belongs to an uninstalled card:
        // check installed modules for an alternative unlocked recipe variant.
        LargeWorkstationRecipes.PatternMatch best = null;
        for (ResourceLocation moduleId : installed) {
            var candidate = LargeWorkstationRecipes.findScaled(level, perCraftInputs, perCraftOutputs, moduleId);
            if (candidate != null && (best == null || isCheaper(candidate, best))) {
                best = candidate;
            }
        }
        return best;
    }

    private static boolean isCheaper(LargeWorkstationRecipes.PatternMatch a, LargeWorkstationRecipes.PatternMatch b) {
        BigDecimal costA = BigDecimal.valueOf(a.recipe().energy() + a.recipe().feEnergy()).multiply(BigDecimal.valueOf(a.multiplier()));
        BigDecimal costB = BigDecimal.valueOf(b.recipe().energy() + b.recipe().feEnergy()).multiply(BigDecimal.valueOf(b.multiplier()));
        int cmp = costA.compareTo(costB);
        return cmp != 0 ? cmp < 0 : a.recipe().id().compareTo(b.recipe().id()) < 0;
    }

    // ---- Parallelism & Thermal Calculations ----

    public boolean isTemperatureEnabled() {
        return NEConfig.largeWorkstationThermalDifficulty != LargeWorkstationThermalDifficulty.NONE;
    }

    public int getCurrentCoolingTier() {
        if (!overclocked) return 0;
        if (isTemperatureEnabled()) {
            return tier.coolingTierForTemperature(true, temperature);
        }
        CoolingRecipe cooling = findCoolantRecipe();
        int maxOverclock = cooling == null ? 0 : cooling.maxOverclock();
        return tier.coolingTierForCoolant(overclocked, isActiveCooling(), maxOverclock);
    }

    public double getOverheatEnergyMultiplier() {
        if (!isTemperatureEnabled() || NEConfig.largeWorkstationThermalDifficulty != LargeWorkstationThermalDifficulty.MEDIUM) {
            return 1.0D;
        }
        return LargeWorkstationThermal.energyMultiplier(temperature);
    }

    public double getEffectiveEnergyMultiplier() {
        return tier.energyMultiplier() * getOverheatEnergyMultiplier();
    }

    public int getMaxBatchParallelism() {
        if (!formed) return 0;
        if (isOverheated()) return 0;
        if (isTemperatureEnabled()) {
            int base = tier.parallelismForCoolingTier(getCurrentCoolingTier());
            if (LargeWorkstationThermal.mediumRules()) {
                double mult = LargeWorkstationThermal.parallelMultiplier(parallelPenaltyStep);
                if (mult < 1.0D) {
                    return Math.max(1, (int) Math.floor(base * mult));
                }
            }
            return base;
        }
        CoolingRecipe cooling = findCoolantRecipe();
        int maxOverclock = cooling == null ? 0 : cooling.maxOverclock();
        int explicit = resolveExplicitWorkstationParallelism(cooling);
        return tier.parallelismForCoolant(overclocked, isActiveCooling(), maxOverclock, explicit);
    }

    public int getPendingOutputStackCount() {
        int count = 0;
        for (PendingBatch batch : pendingBatches) {
            for (var entry : batch.pendingOutputs) {
                if (entry.getLongValue() > 0L) {
                    count++;
                }
            }
        }
        return count;
    }

    // ---- Pattern Acceptance & Batch Queue ----

    public boolean canAcceptPattern() {
        return formed
            && !isOverheated()
            && getMainNode().isActive()
            && pendingBatches.size() < MAX_PENDING_BATCHES
            && getPendingOutputStackCount() < MAX_PENDING_OUTPUT_STACKS;
    }

    public boolean containsPendingPatternInput(Set<AEKey> normalizedKeys) {
        if (normalizedKeys.isEmpty()) return false;
        for (PendingBatch batch : pendingBatches) {
            if (batch.processed || batch.returningInputs) continue;
            if (counterContainsNormalized(batch.ownedInputs, normalizedKeys)) {
                return true;
            }
        }
        return false;
    }

    public static boolean counterContainsNormalized(KeyCounter counter, Set<AEKey> normalizedKeys) {
        for (var entry : counter) {
            if (entry.getLongValue() > 0L && normalizedKeys.contains(entry.getKey().dropSecondary())) {
                return true;
            }
        }
        return false;
    }

    public boolean acceptPattern(IPatternDetails pattern, @Nullable KeyCounter[] inputHolder, boolean commit) {
        return acceptPatternInternal(pattern, inputHolder, 1L, null, null, commit);
    }

    public boolean acceptPattern(
        IPatternDetails pattern,
        @Nullable KeyCounter[] inputHolder,
        @Nullable UUID craftingJobId,
        @Nullable BlockPos sourceInterfacePos,
        boolean commit
    ) {
        return acceptPatternInternal(pattern, inputHolder, 1L, craftingJobId, sourceInterfacePos, commit);
    }

    public boolean acceptPatternBatch(
        IPatternDetails pattern,
        KeyCounter[] inputTotal,
        long craftCount,
        @Nullable UUID craftingJobId
    ) {
        return acceptPatternInternal(pattern, inputTotal, craftCount, craftingJobId, null, true);
    }

    public boolean acceptPatternBatch(
        IPatternDetails pattern,
        KeyCounter[] inputTotal,
        long craftCount,
        @Nullable UUID craftingJobId,
        @Nullable BlockPos sourceInterfacePos
    ) {
        return acceptPatternInternal(pattern, inputTotal, craftCount, craftingJobId, sourceInterfacePos, true);
    }

    private void invalidatePatternMatchCacheIfNeeded() {
        long reloadGen = AE2PatternIntrospection.reloadGeneration();
        long modRev = moduleInventory.getRevision();
        boolean ignoreCards = NEConfig.largeWorkstationIgnoreUpgradeCards;
        if (reloadGen != cachedMatchReloadGen
            || modRev != cachedMatchModuleRevision
            || ignoreCards != cachedMatchIgnoreUpgradeCards) {
            patternMatchCache.clear();
            cachedMatchReloadGen = reloadGen;
            cachedMatchModuleRevision = modRev;
            cachedMatchIgnoreUpgradeCards = ignoreCards;
        }
    }

    public static boolean matchesTemplateInputs(
        @Nullable KeyCounter[] inputHolders,
        long craftCount,
        @Nullable KeyCounter templatePerCraftInputs
    ) {
        if (inputHolders == null || templatePerCraftInputs == null || craftCount <= 0L) {
            return false;
        }
        KeyCounter totalInputs = new KeyCounter();
        for (KeyCounter holder : inputHolders) {
            if (holder != null) totalInputs.addAll(holder);
        }
        int matchedKeys = 0;
        for (var entry : totalInputs) {
            long total = entry.getLongValue();
            if (total <= 0L) continue;
            if (total % craftCount != 0L) return false;
            long perCraft = total / craftCount;
            if (templatePerCraftInputs.get(entry.getKey()) != perCraft) {
                return false;
            }
            matchedKeys++;
        }
        return matchedKeys == countCounterStacks(templatePerCraftInputs);
    }

    private boolean acceptPatternInternal(
        IPatternDetails pattern,
        @Nullable KeyCounter[] inputHolders,
        long craftCount,
        @Nullable UUID craftingJobId,
        @Nullable BlockPos sourceInterfacePos,
        boolean commit
    ) {
        if (level == null || !formed || craftCount <= 0L) return false;
        if (commit && (!canAcceptPattern() || craftCount > getMaxBatchParallelism())) {
            return false;
        }

        invalidatePatternMatchCacheIfNeeded();
        CachedPatternMatch cached = patternMatchCache.get(pattern);

        // O(1) cache hit for probe/decode checks (commit == false)
        if (!commit && inputHolders == null && cached != null) {
            return cached.supported();
        }

        KeyCounter perCraftOutputs;
        KeyCounter perCraftInputs;
        LargeWorkstationRecipes.PatternMatch match;
        boolean awaitingModule;
        KeyCounter missingExtras;

        // O(1) cache hit for commit == true when actual inputHolders match template inputs (no tag substitution)
        if (commit && cached != null && cached.supported() && cached.match() != null
            && cached.perCraftOutputs() != null && cached.templatePerCraftInputs() != null
            && (inputHolders == null || matchesTemplateInputs(inputHolders, craftCount, cached.templatePerCraftInputs()))) {
            perCraftOutputs = cached.perCraftOutputs();
            perCraftInputs = cached.templatePerCraftInputs();
            match = cached.match();
            awaitingModule = cached.awaitingModule();
            missingExtras = cached.singleCopyMissingExtras() == null
                ? new KeyCounter()
                : scaleCounter(cached.singleCopyMissingExtras(), craftCount);
            if (missingExtras == null) return false;
        } else {
            // Collect per-craft outputs from pattern
            perCraftOutputs = new KeyCounter();
            var outputs = pattern.getOutputs();
            if (outputs == null || outputs.isEmpty()) return false;
            try {
                for (GenericStack out : outputs) {
                    if (out == null || out.what() == null || out.amount() <= 0L) return false;
                    perCraftOutputs.set(out.what(), Math.addExact(perCraftOutputs.get(out.what()), out.amount()));
                }
            } catch (ArithmeticException overflow) {
                return false;
            }
            if (perCraftOutputs.isEmpty()) return false;

            // Collect per-craft inputs
            perCraftInputs = new KeyCounter();
            boolean fromTemplate = (inputHolders == null);
            if (inputHolders != null) {
                KeyCounter totalInputs = new KeyCounter();
                for (KeyCounter holder : inputHolders) {
                    if (holder != null) totalInputs.addAll(holder);
                }
                for (var entry : totalInputs) {
                    long total = entry.getLongValue();
                    if (total <= 0L || total % craftCount != 0L) return false;
                    perCraftInputs.add(entry.getKey(), total / craftCount);
                }
            } else {
                var inputs = pattern.getInputs();
                if (inputs == null) return false;
                try {
                    for (IPatternDetails.IInput input : inputs) {
                        if (input == null || input.getMultiplier() <= 0L
                            || input.getPossibleInputs() == null || input.getPossibleInputs().length == 0) {
                            return false;
                        }
                        GenericStack first = input.getPossibleInputs()[0];
                        if (first == null || first.what() == null || first.amount() <= 0L) return false;
                        long amount = Math.multiplyExact(first.amount(), input.getMultiplier());
                        perCraftInputs.set(first.what(), Math.addExact(perCraftInputs.get(first.what()), amount));
                    }
                } catch (ArithmeticException overflow) {
                    return false;
                }
            }

            if (!commit) {
                var probeMatch = findMatchingRecipe(perCraftInputs, perCraftOutputs);
                boolean probeAwaiting = false;
                if (probeMatch == null) {
                    probeMatch = LargeWorkstationRecipes.findScaled(level, perCraftInputs, perCraftOutputs);
                    probeAwaiting = (probeMatch != null);
                }
                if (fromTemplate && patternMatchCache.size() < MAX_PATTERN_MATCH_CACHE_SIZE) {
                    if (probeMatch == null) {
                        patternMatchCache.put(pattern, new CachedPatternMatch(false, null, false, null, null, null));
                    } else {
                        KeyCounter oneExtras = computeMissingExtras(probeMatch, perCraftInputs, 1L);
                        patternMatchCache.put(pattern, new CachedPatternMatch(
                            true, probeMatch, probeAwaiting, perCraftInputs, perCraftOutputs, oneExtras
                        ));
                    }
                }
                return probeMatch != null;
            }

            // Match against installed upgrade cards (or queue awaiting module)
            match = findMatchingRecipe(perCraftInputs, perCraftOutputs);
            awaitingModule = false;
            if (match == null) {
                var unfiltered = LargeWorkstationRecipes.findScaled(level, perCraftInputs, perCraftOutputs);
                if (unfiltered == null) return false;
                match = unfiltered;
                awaitingModule = true;
            }

            missingExtras = computeMissingExtras(match, perCraftInputs, craftCount);
            if (missingExtras == null) return false;

            // Populate cache when inputs match the pattern's primary template inputs
            if (cached == null && patternMatchCache.size() < MAX_PATTERN_MATCH_CACHE_SIZE) {
                KeyCounter oneExtras = computeMissingExtras(match, perCraftInputs, 1L);
                if (oneExtras != null) {
                    patternMatchCache.put(pattern, new CachedPatternMatch(
                        true, match, awaitingModule, perCraftInputs, perCraftOutputs, oneExtras
                    ));
                }
            }
        }

        // Pre-validate output scaling (including container/catalyst remainders!)
        KeyCounter totalOutputs = collectBatchOutputs(pattern, inputHolders, perCraftOutputs, craftCount);
        if (totalOutputs == null) return false;

        PendingBatch batch = new PendingBatch(UUID.randomUUID(), craftCount, craftingJobId, sourceInterfacePos);
        batch.perCraftInputs.addAll(perCraftInputs);
        batch.perCraftOutputs.addAll(perCraftOutputs);
        batch.scheduledOutputs.addAll(totalOutputs);
        batch.unlockStack = pattern.getPrimaryOutput();
        if (inputHolders != null) {
            for (KeyCounter holder : inputHolders) {
                if (holder != null) {
                    batch.ownedInputs.addAll(holder);
                    holder.clear();
                }
            }
        }
        batch.awaitingModule = awaitingModule;
        if (!awaitingModule) {
            configureBatch(batch, match, missingExtras, totalOutputs);
        }

        retainJobForRecovery(level, craftingJobId);
        pendingBatches.addLast(batch);

        // Two-phase zero-race fast path (5.6): process inputs/power into pendingOutputs now,
        // NEVER calling deliverBatchOutputs / storage.insert inside pushPattern!
        // ECO's registerPostAccounting callback will flush pendingOutputs right after job.waitingFor is updated.
        if (!awaitingModule) {
            tryExecuteFastPath(batch);
        }

        setChanged();
        wakeGrid();
        return true;
    }

    /**
     * Phase 1 of zero-race same-tick chain penetration: completes recipe execution (power + extra inputs)
     * and stages outputs into batch.pendingOutputs WITHOUT delivering them yet.
     */
    private void tryExecuteFastPath(PendingBatch batch) {
        if (level == null || level.isClientSide || !formed || isOverheated()) return;
        if (batch.awaitingModule || batch.processed || batch.returningInputs) return;
        if (getPendingOutputStackCount() >= MAX_PENDING_OUTPUT_STACKS) return;
        IGrid grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (grid == null) return;

        // Respect MEDIUM overheat slowdown and legacy coolant-only overclock rules
        if (isTemperatureEnabled() && LargeWorkstationThermal.mediumRules()
            && LargeWorkstationThermal.speedMultiplier(temperature) < 1.0D) {
            return;
        }

        int maxParallel = getMaxBatchParallelism();
        long mult = Math.max(1L, batch.patternMultiplier);
        long batchBaseWork = safeMultiply(batch.craftCount, mult);
        if (maxParallel <= 0 || batchBaseWork <= 0L || batchBaseWork > maxParallel) {
            return;
        }

        // Enforce per-tick cumulative parallelism cap across same-tick chained dispatches
        long now = level.getGameTime();
        long usedThisTick = (now == fastPathWorkTick) ? fastPathBaseWorkThisTick : 0L;
        if (usedThisTick > (long) maxParallel - batchBaseWork) {
            return;
        }

        if (!isTemperatureEnabled() && overclocked && batchBaseWork > tier.baseParallelism()) {
            return;
        }

        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        boolean creativePowerFree = !fePreferred && hasCreativeEnergy(grid);
        boolean hasMissingExtras = !isCounterEmpty(batch.missingExtraInputs);

        BigDecimal netAeToDraw = BigDecimal.ZERO;
        BigDecimal fePerAe = null;
        if (!creativePowerFree) {
            double totalMultiplier = getEffectiveEnergyMultiplier();
            fePerAe = fePerAeRatio();
            BigDecimal aeUnit = batch.aePerCraft.multiply(BigDecimal.valueOf(totalMultiplier));
            BigDecimal feUnit = batch.fePerCraft.multiply(BigDecimal.valueOf(totalMultiplier));
            BigDecimal unitAeBudget = aeUnit.add(feUnit.divide(fePerAe, MathContext.DECIMAL128));
            netAeToDraw = unitAeBudget.multiply(BigDecimal.valueOf(batch.craftCount));
            if (netAeToDraw.signum() > 0 && !simulateEnergy(grid.getEnergyService(), storage, source, netAeToDraw, fePerAe)) {
                return;
            }
        }

        if (hasMissingExtras) {
            prepareLightningSubstitution(batch, storage, source, batch.craftCount, batch.craftCount);
            if (maxExtraAffordableCrafts(batch, storage, source, batch.craftCount, batch.craftCount) < batch.craftCount) {
                return;
            }
            if (!acquireExtrasForPortion(batch, storage, source, batch.craftCount, batch.craftCount)) {
                return;
            }
        }

        if (!creativePowerFree && netAeToDraw.signum() > 0) {
            executeEnergy(grid.getEnergyService(), storage, source, netAeToDraw, fePerAe);
        }

        batch.ownedInputs.clear();
        batch.pendingOutputs.addAll(batch.scheduledOutputs);
        batch.scheduledOutputs.clear();
        batch.completedCrafts = batch.craftCount;
        batch.baseWorkProgress = 0L;
        batch.paidAeProgress = BigDecimal.ZERO;
        batch.processed = true;

        if (now != fastPathWorkTick) {
            fastPathWorkTick = now;
            fastPathBaseWorkThisTick = batchBaseWork;
        } else {
            fastPathBaseWorkThisTick += batchBaseWork;
        }
        recordProcessedBaseWork(batchBaseWork);
    }

    /**
     * Phase 2 of zero-race same-tick chain penetration: invoked by ECO's registerPostAccounting
     * immediately after job.waitingFor is updated. Only delivers already-processed pendingOutputs.
     */
    public void flushPostAccountingOutputs() {
        if (level == null || level.isClientSide || !formed || pendingBatches.isEmpty()) return;
        IGrid grid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (grid == null) return;

        List<PendingBatch> ready = null;
        for (PendingBatch batch : pendingBatches) {
            if (batch.processed && !isCounterEmpty(batch.pendingOutputs)) {
                if (ready == null) ready = new ArrayList<>();
                ready.add(batch);
            }
        }
        if (ready == null || ready.isEmpty()) return;

        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        flushAggregatedBatchOutputs(ready, grid, storage, source);
        setChanged();
    }

    private void configureBatch(
        PendingBatch batch,
        LargeWorkstationRecipes.PatternMatch match,
        KeyCounter missingExtras,
        @Nullable KeyCounter totalOutputs
    ) {
        LargeWorkstationRecipe recipe = match.recipe();
        batch.recipeId = recipe.id();
        batch.patternMultiplier = Math.max(1L, match.multiplier());
        batch.awaitingModule = false;
        batch.missingExtraInputs.clear();
        batch.missingExtraInputs.addAll(missingExtras);
        if (totalOutputs != null) {
            batch.scheduledOutputs.clear();
            batch.scheduledOutputs.addAll(totalOutputs);
        }
        batch.aePerCraft = recipe.feAlternative() && fePreferred
            ? BigDecimal.ZERO
            : BigDecimal.valueOf(recipe.energy()).multiply(BigDecimal.valueOf(match.multiplier()));
        batch.fePerCraft = recipe.feAlternative() && !fePreferred
            ? BigDecimal.ZERO
            : BigDecimal.valueOf(recipe.feEnergy()).multiply(BigDecimal.valueOf(match.multiplier()));
    }

    public long getActiveParallelCrafts() {
        int cap = getMaxBatchParallelism();
        if (cap <= 0) return 0L;
        if (level != null && lastExecutedBatchTick >= 0L && level.getGameTime() - lastExecutedBatchTick <= 8L && lastExecutedBatchCrafts > 0L) {
            return Math.min(lastExecutedBatchCrafts, (long) cap);
        }
        PendingBatch head = pendingBatches.peekFirst();
        if (head != null) {
            return (head.awaitingModule || head.returningInputs) ? 0L : Math.min(head.remainingBaseWork(), (long) cap);
        }
        return 0L;
    }

    public long getQueuedParallelCrafts() {
        long total = 0L;
        for (PendingBatch batch : pendingBatches) {
            long rem = batch.remainingBaseWork();
            if (total > Long.MAX_VALUE - rem) {
                return Long.MAX_VALUE;
            }
            total += rem;
        }
        return total;
    }

    public CompoundTag buildTasksSnapshot(int offset, int limit) {
        CompoundTag root = new CompoundTag();
        root.putInt("total", pendingBatches.size());
        int safeOffset = Math.max(0, Math.min(offset, Math.max(0, pendingBatches.size() - 1)));
        root.putInt("offset", safeOffset);
        ListTag list = new ListTag();
        if (level != null) {
            var registries = level.registryAccess();
            int index = 0;
            for (PendingBatch batch : pendingBatches) {
                if (index >= safeOffset && list.size() < limit) {
                    CompoundTag entry = new CompoundTag();
                    entry.putUUID("id", batch.id);
                    entry.putLong("count", batch.remainingCrafts());
                    entry.putBoolean("processed", batch.processed);
                    entry.putBoolean("awaitingModule", batch.awaitingModule);
                    entry.putBoolean("returning", batch.returningInputs);
                    entry.putBoolean("current", index == 0);
                    entry.putBoolean("returnable", !batch.processed && !batch.ownedInputs.isEmpty());
                    GenericStack primary = batch.unlockStack;
                    if (primary == null && !batch.perCraftOutputs.isEmpty()) {
                        var first = batch.perCraftOutputs.iterator().next();
                        primary = new GenericStack(first.getKey(), first.getLongValue());
                    }
                    if (primary != null && primary.what() != null) {
                        entry.putString("name", primary.what().getDisplayName().getString());
                        if (primary.what() instanceof AEItemKey itemKey) {
                            entry.put("item", itemKey.toStack(1).saveOptional(registries));
                        } else if (primary.what() instanceof AEFluidKey fluidKey) {
                            entry.put("fluid", fluidKey.toStack(1000).saveOptional(registries));
                        }
                    }
                    list.add(entry);
                }
                index++;
            }
        }
        root.put("tasks", list);
        return root;
    }

    public void returnSingleBatch(UUID batchId) {
        var grid = getMainNode().getGrid();
        if (grid == null || pendingBatches.isEmpty()) return;
        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        var it = pendingBatches.iterator();
        while (it.hasNext()) {
            PendingBatch batch = it.next();
            if (!batch.id.equals(batchId) || batch.processed) continue;
            batch.returningInputs = true;
            batch.paidAeProgress = BigDecimal.ZERO;
            batch.baseWorkProgress = 0L;
            if (returnCounterToStorage(batch.ownedInputs, storage, source)) {
                notifyPatternAborted(batch.sourceInterfacePos, batch.unlockStack);
                it.remove();
                finishJobIfNoRemainingBatches(batch.craftingJobId);
            }
            setChanged();
            markForUpdate();
            return;
        }
    }

    public void returnBlockedInputs() {
        var grid = getMainNode().getGrid();
        if (grid == null || pendingBatches.isEmpty()) return;
        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        var it = pendingBatches.iterator();
        while (it.hasNext()) {
            PendingBatch batch = it.next();
            if (batch.processed) continue;
            batch.returningInputs = true;
            batch.paidAeProgress = BigDecimal.ZERO;
            batch.baseWorkProgress = 0L;
            if (returnCounterToStorage(batch.ownedInputs, storage, source)) {
                notifyPatternAborted(batch.sourceInterfacePos, batch.unlockStack);
                it.remove();
                finishJobIfNoRemainingBatches(batch.craftingJobId);
            }
        }
        setChanged();
        markForUpdate();
    }

    private void notifyPatternResult(@Nullable BlockPos sourceInterfacePos, @Nullable GenericStack result) {
        if (result == null) return;
        if (sourceInterfacePos != null && level != null && level.hasChunkAt(sourceInterfacePos)
            && level.getBlockEntity(sourceInterfacePos) instanceof TieredWorkstationInterfaceBlockEntity iface) {
            iface.getWorkstationProvider().onPatternResult(result);
            return;
        }
        for (var iface : getInterfaceEntities()) {
            iface.getWorkstationProvider().onPatternResult(result);
        }
    }

    private void notifyPatternAborted(@Nullable BlockPos sourceInterfacePos, @Nullable GenericStack expectedResult) {
        if (expectedResult == null) return;
        if (sourceInterfacePos != null && level != null && level.hasChunkAt(sourceInterfacePos)
            && level.getBlockEntity(sourceInterfacePos) instanceof TieredWorkstationInterfaceBlockEntity iface) {
            iface.getWorkstationProvider().onPatternAborted(expectedResult);
            return;
        }
        for (var iface : getInterfaceEntities()) {
            iface.getWorkstationProvider().onPatternAborted(expectedResult);
        }
    }

    // ---- Ticking: Thermal, Processing & Delivery ----

    public void serverTick() {
        if (!(level instanceof ServerLevel)) return;
        if (needsInitialValidation) {
            revalidateStructure();
        }
        if (!formed) return;

        IGrid activeGrid = getMainNode().isActive() ? getMainNode().getGrid() : null;
        if (activeGrid != null) {
            chargePowerBuffer(activeGrid);
        }

        tickThermal();

        if (activeGrid != null && !pendingBatches.isEmpty()) {
            tickBatches(activeGrid);
        } else if (pendingBatches.isEmpty()) {
            lastPauseReason = 0;
        }

        boolean recentlyProcessed = lastExecutedBatchTick >= 0L
            && level.getGameTime() - lastExecutedBatchTick <= 6L;
        boolean nowWorking = formed && lastPauseReason == 0
            && (!pendingBatches.isEmpty() || recentlyProcessed);
        if (nowWorking != working) {
            working = nowWorking;
            syncBlockState();
        }

        // Stream lightweight temperature/working/thermal-mode/online state to nearby clients for real-time visual effects
        long nowTick = level.getGameTime();
        boolean smartNow = hasSmartCoolingModule();
        boolean onlineNow = formed && getMainNode().isActive();
        boolean firstSync = lastVisualSyncTick < 0L || !Double.isFinite(lastSyncedTemperature);
        boolean tempShifted = firstSync || Math.abs(temperature - lastSyncedTemperature) >= 0.12D;
        boolean stateFlipped = overheated != lastSyncedOverheated
            || working != lastSyncedWorking
            || overclocked != lastSyncedOverclocked
            || activeCooling != lastSyncedActiveCooling
            || preheating != lastSyncedPreheating
            || smartNow != lastSyncedSmartCooling
            || onlineNow != lastSyncedOnline;
        if (firstSync || ((stateFlipped || tempShifted) && nowTick - lastVisualSyncTick >= 2L)) {
            lastSyncedTemperature = temperature;
            lastSyncedOverheated = overheated;
            lastSyncedWorking = working;
            lastSyncedOverclocked = overclocked;
            lastSyncedActiveCooling = activeCooling;
            lastSyncedPreheating = preheating;
            lastSyncedSmartCooling = smartNow;
            lastSyncedOnline = onlineNow;
            lastVisualSyncTick = nowTick;
            markForUpdate();
        }
    }

    private static boolean hasCreativeEnergy(@Nullable IGrid grid) {
        if (grid == null || !grid.getEnergyService().isNetworkPowered()) {
            return false;
        }
        return !grid.getMachines(CreativeEnergyCellBlockEntity.class).isEmpty();
    }

    /**
     * Charges the controller's internal AE energy buffer from the ME network (AE energy and
     * optional Applied Flux FE storage), capped at 5%/tick (full charge in ~1 second) while
     * preserving a 1-second ME idle reserve so newly placed workstations never brown out the grid.
     * Skipped when AE-preferred on a Creative Energy Cell network (energy is unlimited).
     */
    private void chargePowerBuffer(IGrid grid) {
        if (!fePreferred && hasCreativeEnergy(grid)) {
            return;
        }
        double deficit = getAEMaxPower() - getAECurrentPower();
        if (deficit <= 0.01D) {
            return;
        }
        double requested = Math.min(deficit, Math.max(256_000.0D, getAEMaxPower() * 0.05D));
        double before = getAECurrentPower();
        if (fePreferred) {
            requested = chargeBufferFromFlux(grid, requested);
            if (requested > 0.01D) {
                chargeBufferFromGridAe(grid.getEnergyService(), requested);
            }
        } else {
            requested = chargeBufferFromGridAe(grid.getEnergyService(), requested);
            if (requested > 0.01D) {
                chargeBufferFromFlux(grid, requested);
            }
        }
        if (getAECurrentPower() > before + 0.01D) {
            setChanged();
        }
    }

    private double chargeBufferFromGridAe(IEnergyService energy, double requested) {
        if (requested <= 0.01D) return 0.0D;
        double idlePower = PowerMultiplier.CONFIG.multiply(energy.getIdlePowerUsage());
        double reserve = Math.max(1_000.0D, idlePower * 20.0D);
        double available = energy.extractAEPower(requested + reserve, Actionable.SIMULATE, PowerMultiplier.ONE);
        double charge = Math.min(requested, available - reserve);
        if (charge <= 0.01D) return requested;

        double extracted = energy.extractAEPower(charge, Actionable.MODULATE, PowerMultiplier.ONE);
        if (extracted <= 0.0D) return requested;

        double remainder = injectAEPower(extracted, Actionable.MODULATE);
        if (remainder > 0.0D) {
            energy.injectPower(remainder, Actionable.MODULATE);
        }
        return Math.max(0.0D, requested - (extracted - remainder));
    }

    private double chargeBufferFromFlux(IGrid grid, double requestedAe) {
        if (requestedAe <= 0.01D || !WorkstationFluxEnergy.available()) return requestedAe;
        double fePerAe = PowerUnit.AE.convertTo(PowerUnit.FE, PowerMultiplier.CONFIG.multiply(1));
        if (!Double.isFinite(fePerAe) || fePerAe <= 0.0D) fePerAe = 2.0D;
        // Floor so extracted FE never exceeds our remaining internal AE capacity (no refund needed)
        double wantedFeDouble = Math.floor(requestedAe * fePerAe);
        long wantedFe = (!Double.isFinite(wantedFeDouble) || wantedFeDouble >= Long.MAX_VALUE)
            ? Long.MAX_VALUE : (long) wantedFeDouble;
        if (wantedFe <= 0L) return requestedAe;

        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);
        long extractedFe = WorkstationFluxEnergy.extract(storage, wantedFe, Actionable.MODULATE, source);
        if (extractedFe <= 0L) return requestedAe;

        double extractedAe = extractedFe / fePerAe;
        double remainderAe = injectAEPower(extractedAe, Actionable.MODULATE);
        return Math.max(0.0D, requestedAe - (extractedAe - remainderAe));
    }

    @Override
    public TickingRequest getTickingRequest(IGridNode node) {
        return new TickingRequest(1, 20, !formed || pendingBatches.isEmpty());
    }

    @Override
    public TickRateModulation tickingRequest(IGridNode node, int ticksSinceLastCall) {
        return !formed || pendingBatches.isEmpty() ? TickRateModulation.SLEEP : TickRateModulation.URGENT;
    }

    private void tickBatches(IGrid grid) {
        MEStorage storage = grid.getStorageService().getInventory();
        IActionSource source = IActionSource.ofMachine(this);

        // Process up to 256 ready batches per tick with a 1.5 ms TPS guard; locally blocked batches never starve unrelated concurrent orders.
        int budget = MAX_BATCHES_PER_TICK;
        int processedBatchesThisTick = 0;
        long deadlineNanos = System.nanoTime() + TICK_BATCH_BUDGET_NANOS;
        int firstPauseReason = 0;
        boolean madeProgressThisTick = false;
        boolean dirtyThisTick = false;
        boolean globalThermalBlocked = false;
        boolean legacyCoolantPaidThisTick = false;
        boolean creativePowerFree = !fePreferred && hasCreativeEnergy(grid);
        List<PendingBatch> batchesPendingDelivery = null;

        int pendingOutputStacks = getPendingOutputStackCount();

        Iterator<PendingBatch> it = pendingBatches.iterator();
        while (budget > 0 && it.hasNext()) {
            if (processedBatchesThisTick > 0 && (processedBatchesThisTick & 3) == 0 && System.nanoTime() >= deadlineNanos) {
                break;
            }
            PendingBatch batch = it.next();
            processedBatchesThisTick++;

            // 1. Always flush any already-produced outputs first (even if globally overheated)
            if (!isCounterEmpty(batch.pendingOutputs)) {
                int beforeStacks = countCounterStacks(batch.pendingOutputs);
                boolean delivered = deliverBatchOutputs(batch, grid, storage, source);
                int afterStacks = countCounterStacks(batch.pendingOutputs);
                pendingOutputStacks = Math.max(0, pendingOutputStacks - (beforeStacks - afterStacks));
                if (batch.processed && delivered) {
                    it.remove();
                    notifyPatternResult(batch.sourceInterfacePos, batch.unlockStack);
                    dirtyThisTick = true;
                    continue;
                }
                if (!delivered) {
                    if (firstPauseReason == 0) firstPauseReason = 5;
                    continue;
                }
                dirtyThisTick = true;
            } else if (batch.processed) {
                it.remove();
                notifyPatternResult(batch.sourceInterfacePos, batch.unlockStack);
                dirtyThisTick = true;
                continue;
            }

            // 2. Detect cancelled crafting jobs via ECOCraftingJobLifecycle & return remaining inputs cleanly
            if (!batch.returningInputs && batch.craftingJobId != null && isJobTerminated(level, batch.craftingJobId)) {
                batch.returningInputs = true;
                batch.paidAeProgress = BigDecimal.ZERO;
                batch.baseWorkProgress = 0L;
                dirtyThisTick = true;
            }
            if (batch.returningInputs) {
                if (returnCounterToStorage(batch.ownedInputs, storage, source)) {
                    notifyPatternAborted(batch.sourceInterfacePos, batch.unlockStack);
                    it.remove();
                    finishJobIfNoRemainingBatches(batch.craftingJobId);
                    dirtyThisTick = true;
                } else if (firstPauseReason == 0) {
                    firstPauseReason = 5;
                }
                continue;
            }

            if (globalThermalBlocked) {
                continue;
            }

            // Output backpressure guard: pause new production when pending outputs saturate NBT budget
            if (pendingOutputStacks >= MAX_PENDING_OUTPUT_STACKS) {
                if (firstPauseReason == 0) firstPauseReason = 5;
                continue;
            }

            // 3. If awaiting upgrade card, check if a matching card was inserted
            long remaining = batch.remainingCrafts();
            if (remaining <= 0L) {
                batch.ownedInputs.clear();
                batch.scheduledOutputs.clear();
                batch.baseWorkProgress = 0L;
                batch.processed = true;
                dirtyThisTick = true;
                continue;
            }
            if (batch.awaitingModule) {
                var match = findMatchingRecipe(batch.perCraftInputs, batch.perCraftOutputs);
                if (match == null) {
                    if (firstPauseReason == 0) firstPauseReason = 1;
                    continue;
                }
                KeyCounter missingExtras = computeMissingExtras(match, batch.perCraftInputs, remaining);
                if (missingExtras == null) {
                    if (firstPauseReason == 0) firstPauseReason = 1;
                    continue;
                }
                KeyCounter remainingOutputs = isCounterEmpty(batch.scheduledOutputs)
                    ? scaleCounter(batch.perCraftOutputs, remaining)
                    : null;
                configureBatch(batch, match, missingExtras, remainingOutputs);
                dirtyThisTick = true;
            }

            // 4. Global overheat check
            if (isOverheated()) {
                if (firstPauseReason == 0) firstPauseReason = 4;
                globalThermalBlocked = true;
                continue;
            }

            // 5. Medium-difficulty overheat slowdown credit
            if (isTemperatureEnabled() && LargeWorkstationThermal.mediumRules()) {
                double speed = LargeWorkstationThermal.speedMultiplier(temperature);
                if (speed < 1.0D) {
                    speedCredit += speed;
                    if (speedCredit < 1.0D) {
                        globalThermalBlocked = true;
                        continue;
                    }
                    speedCredit -= 1.0D;
                }
            }

            // 6. In coolant-only mode (NONE), verify & pay coolant for overclocked batches
            long mult = Math.max(1L, batch.patternMultiplier);
            long batchBaseWork = safeMultiply(batch.craftCount, mult);
            boolean needsLegacyCoolant = !isTemperatureEnabled() && overclocked && batchBaseWork > tier.baseParallelism();
            if (needsLegacyCoolant && !legacyCoolantPaidThisTick) {
                if (!payLegacyCoolantTick(grid)) {
                    if (firstPauseReason == 0) firstPauseReason = 4;
                    globalThermalBlocked = true;
                    continue;
                }
                legacyCoolantPaidThisTick = true;
            }

            int maxParallel = getMaxBatchParallelism();
            if (maxParallel <= 0) {
                if (firstPauseReason == 0) firstPauseReason = 4;
                globalThermalBlocked = true;
                continue;
            }

            // 7. Determine affordable craft portion (handles both regular and oversized multiplied patterns!)
            boolean hasMissingExtras = !isCounterEmpty(batch.missingExtraInputs);
            double totalMultiplier = getEffectiveEnergyMultiplier();
            BigDecimal fePerAe = creativePowerFree ? null : fePerAeRatio();
            BigDecimal unitAeBudget = BigDecimal.ZERO;
            if (!creativePowerFree) {
                BigDecimal aeUnit = batch.aePerCraft.multiply(BigDecimal.valueOf(totalMultiplier));
                BigDecimal feUnit = batch.fePerCraft.multiply(BigDecimal.valueOf(totalMultiplier));
                unitAeBudget = aeUnit.add(feUnit.divide(fePerAe, MathContext.DECIMAL128));
            }

            if (mult > maxParallel) {
                // Oversized multiplied pattern (e.g. Compact 64 parallel handling a x1000 pattern):
                // advance up to maxParallel base crafts per tick, charging proportional power & heat,
                // and settle 1 pattern copy once baseWorkProgress reaches patternMultiplier.
                MultiplierProgressStep planned = computeMultiplierProgressStep(
                    remaining, mult, batch.baseWorkProgress, maxParallel
                );
                long step = planned.baseWorkStep();
                if (step <= 0L) continue;

                boolean completesOnePattern = planned.completedPatterns() > 0L;
                BigDecimal netAeToDraw = BigDecimal.ZERO;

                if (!creativePowerFree && unitAeBudget.signum() > 0) {
                    BigDecimal unitBaseAe = unitAeBudget.divide(BigDecimal.valueOf(mult), MathContext.DECIMAL128);
                    long targetProgress = batch.baseWorkProgress + step;
                    BigDecimal targetPaid = targetProgress >= mult
                        ? unitAeBudget
                        : unitBaseAe.multiply(BigDecimal.valueOf(targetProgress));
                    BigDecimal neededAe = targetPaid.subtract(batch.paidAeProgress).max(BigDecimal.ZERO);
                    IEnergyService energyService = grid.getEnergyService();
                    if (neededAe.signum() > 0 && !simulateEnergy(energyService, storage, source, neededAe, fePerAe)) {
                        // Scale step down to what is currently affordable
                        BigDecimal availableAe = estimateAvailableAe(energyService, storage, source, fePerAe);
                        BigDecimal totalPaidIfDrawn = batch.paidAeProgress.add(availableAe);
                        long affordableTarget = totalPaidIfDrawn.divideToIntegralValue(unitBaseAe).longValue();
                        long affordableStep = Math.min(step, Math.max(0L, affordableTarget - batch.baseWorkProgress));
                        while (affordableStep > 0L) {
                            long candTarget = batch.baseWorkProgress + affordableStep;
                            BigDecimal candPaid = candTarget >= mult
                                ? unitAeBudget
                                : unitBaseAe.multiply(BigDecimal.valueOf(candTarget));
                            BigDecimal candNet = candPaid.subtract(batch.paidAeProgress).max(BigDecimal.ZERO);
                            if (candNet.signum() <= 0 || simulateEnergy(energyService, storage, source, candNet, fePerAe)) {
                                neededAe = candNet;
                                break;
                            }
                            affordableStep = affordableStep == 1L ? 0L : affordableStep / 2L;
                        }
                        if (affordableStep <= 0L) {
                            if (hasMissingExtras) {
                                prepareLightningSubstitution(batch, storage, source, 1L, remaining);
                                if (maxExtraAffordableCrafts(batch, storage, source, 1L, remaining) <= 0L) {
                                    if (firstPauseReason == 0) firstPauseReason = 3;
                                    continue;
                                }
                            }
                            if (tryPrechargeSingleCraft(energyService, storage, source, batch, unitAeBudget, fePerAe)) {
                                budget--;
                                madeProgressThisTick = true;
                                dirtyThisTick = true;
                            } else if (firstPauseReason == 0) {
                                firstPauseReason = 2;
                            }
                            continue;
                        }
                        step = affordableStep;
                        completesOnePattern = (batch.baseWorkProgress + step) >= mult;
                    }
                    netAeToDraw = neededAe;
                }

                if (completesOnePattern && hasMissingExtras) {
                    prepareLightningSubstitution(batch, storage, source, 1L, remaining);
                    if (maxExtraAffordableCrafts(batch, storage, source, 1L, remaining) <= 0L) {
                        if (firstPauseReason == 0) firstPauseReason = 3;
                        continue;
                    }
                }

                if (!creativePowerFree && netAeToDraw.signum() > 0) {
                    IEnergyService energyService = grid.getEnergyService();
                    if (!simulateEnergy(energyService, storage, source, netAeToDraw, fePerAe)) {
                        if (firstPauseReason == 0) firstPauseReason = 2;
                        continue;
                    }
                    if (completesOnePattern && hasMissingExtras
                        && !acquireExtrasForPortion(batch, storage, source, 1L, remaining)) {
                        if (firstPauseReason == 0) firstPauseReason = 3;
                        continue;
                    }
                    executeEnergy(energyService, storage, source, netAeToDraw, fePerAe);
                } else if (completesOnePattern && hasMissingExtras
                    && !acquireExtrasForPortion(batch, storage, source, 1L, remaining)) {
                    if (firstPauseReason == 0) firstPauseReason = 3;
                    continue;
                }

                budget--;
                madeProgressThisTick = true;
                dirtyThisTick = true;
                if (completesOnePattern) {
                    batch.baseWorkProgress = 0L;
                    batch.paidAeProgress = BigDecimal.ZERO;
                    int beforeStacks = countCounterStacks(batch.pendingOutputs);
                    if (remaining <= 1L) {
                        batch.ownedInputs.clear();
                        batch.pendingOutputs.addAll(batch.scheduledOutputs);
                        batch.scheduledOutputs.clear();
                        batch.completedCrafts = batch.craftCount;
                        batch.processed = true;
                    } else {
                        consumeCounterPortion(batch.ownedInputs, 1L, remaining);
                        moveCounterPortion(batch.scheduledOutputs, batch.pendingOutputs, 1L, remaining);
                        batch.completedCrafts += 1L;
                    }
                    pendingOutputStacks += Math.max(0, countCounterStacks(batch.pendingOutputs) - beforeStacks);
                    if (batchesPendingDelivery == null) {
                        batchesPendingDelivery = new ArrayList<>();
                    }
                    batchesPendingDelivery.add(batch);
                } else {
                    batch.baseWorkProgress += step;
                    if (!creativePowerFree) {
                        batch.paidAeProgress = batch.paidAeProgress.add(netAeToDraw);
                    }
                }

                recordProcessedBaseWork(step);
                continue;
            }

            // Regular path (patternMultiplier <= maxParallel): cap per-tick pattern copies by maxParallel / patternMultiplier
            long maxPortion = Math.min(remaining, Math.max(1L, maxParallel / mult));
            long portion;
            if (creativePowerFree) {
                portion = maxPortion;
            } else {
                portion = maxAffordableCrafts(grid, storage, source, unitAeBudget, batch.paidAeProgress, maxPortion, fePerAe);
                if (portion <= 0L) {
                    // Multi-tick energy pre-charge fallback when even 1 craft exceeds instant available power (e.g. 400M/800M FE SPS).
                    // Verify extra inputs are available for at least 1 craft before charging energy so we never pre-charge stalled batches.
                    if (hasMissingExtras) {
                        prepareLightningSubstitution(batch, storage, source, 1L, remaining);
                        if (maxExtraAffordableCrafts(batch, storage, source, 1L, remaining) <= 0L) {
                            if (firstPauseReason == 0) firstPauseReason = 3;
                            continue;
                        }
                    }
                    if (tryPrechargeSingleCraft(grid.getEnergyService(), storage, source, batch, unitAeBudget, fePerAe)) {
                        budget--;
                        madeProgressThisTick = true;
                        dirtyThisTick = true;
                    } else if (firstPauseReason == 0) {
                        firstPauseReason = 2;
                    }
                    continue;
                }
            }

            // 8. Check & shrink portion against extra inputs (with HV lightning substitution & zero partial hoarding)
            if (hasMissingExtras) {
                prepareLightningSubstitution(batch, storage, source, portion, remaining);
                portion = maxExtraAffordableCrafts(batch, storage, source, portion, remaining);
                if (portion <= 0L) {
                    if (firstPauseReason == 0) firstPauseReason = 3;
                    continue;
                }
            }

            if (!creativePowerFree) {
                BigDecimal grossAeCost = unitAeBudget.multiply(BigDecimal.valueOf(portion));
                BigDecimal netAeToDraw = grossAeCost.subtract(batch.paidAeProgress).max(BigDecimal.ZERO);
                IEnergyService energyService = grid.getEnergyService();
                if (netAeToDraw.signum() > 0 && !simulateEnergy(energyService, storage, source, netAeToDraw, fePerAe)) {
                    if (firstPauseReason == 0) firstPauseReason = 2;
                    continue;
                }

                if (hasMissingExtras && !acquireExtrasForPortion(batch, storage, source, portion, remaining)) {
                    if (firstPauseReason == 0) firstPauseReason = 3;
                    continue;
                }

                if (netAeToDraw.signum() > 0) {
                    executeEnergy(energyService, storage, source, netAeToDraw, fePerAe);
                }
                batch.paidAeProgress = batch.paidAeProgress.add(netAeToDraw).subtract(grossAeCost).max(BigDecimal.ZERO);
            } else {
                if (hasMissingExtras && !acquireExtrasForPortion(batch, storage, source, portion, remaining)) {
                    if (firstPauseReason == 0) firstPauseReason = 3;
                    continue;
                }
                batch.paidAeProgress = BigDecimal.ZERO;
            }

            // 9. Advance completed crafts & move proportional outputs
            budget--;
            madeProgressThisTick = true;
            dirtyThisTick = true;
            batch.baseWorkProgress = 0L;
            int beforeStacks = countCounterStacks(batch.pendingOutputs);
            if (portion >= remaining) {
                batch.ownedInputs.clear();
                batch.pendingOutputs.addAll(batch.scheduledOutputs);
                batch.scheduledOutputs.clear();
                batch.completedCrafts = batch.craftCount;
                batch.paidAeProgress = BigDecimal.ZERO;
                batch.processed = true;
            } else {
                consumeCounterPortion(batch.ownedInputs, portion, remaining);
                moveCounterPortion(batch.scheduledOutputs, batch.pendingOutputs, portion, remaining);
                batch.completedCrafts += portion;
            }
            pendingOutputStacks += Math.max(0, countCounterStacks(batch.pendingOutputs) - beforeStacks);

            long realBaseCrafts = safeMultiply(portion, mult);
            recordProcessedBaseWork(realBaseCrafts);

            // Stage batch for aggregated per-job output delivery at the end of this tick
            if (batchesPendingDelivery == null) {
                batchesPendingDelivery = new ArrayList<>();
            }
            batchesPendingDelivery.add(batch);
        }

        // Flush outputs aggregated by craftingJobId to minimize CPU ledger updates and MEStorage events
        if (batchesPendingDelivery != null && !batchesPendingDelivery.isEmpty()) {
            boolean deliveryBlocked = flushAggregatedBatchOutputs(batchesPendingDelivery, grid, storage, source);
            if (deliveryBlocked && firstPauseReason == 0) {
                firstPauseReason = 5;
            }
            dirtyThisTick = true;
        }

        if (dirtyThisTick) {
            setChanged();
        }
        lastPauseReason = (pendingBatches.isEmpty() || madeProgressThisTick) ? 0 : firstPauseReason;
    }

    /**
     * Groups newly produced batches by craftingJobId so multiple batches belonging to the same order
     * deliver their combined outputs in a single claim/insert pass per key, while retaining exact
     * per-batch pendingOutputs if any key is only partially accepted.
     */
    private boolean flushAggregatedBatchOutputs(
        List<PendingBatch> batches,
        IGrid grid,
        MEStorage storage,
        IActionSource source
    ) {
        boolean anyBlocked = false;
        if (batches.size() == 1) {
            PendingBatch single = batches.getFirst();
            boolean delivered = deliverBatchOutputs(single, grid, storage, source);
            if (single.processed && delivered) {
                pendingBatches.remove(single);
                notifyPatternResult(single.sourceInterfacePos, single.unlockStack);
            } else if (!delivered) {
                anyBlocked = true;
            }
            return anyBlocked;
        }

        java.util.Map<UUID, List<PendingBatch>> byJob = new java.util.LinkedHashMap<>();
        List<PendingBatch> unowned = null;
        for (PendingBatch batch : batches) {
            if (batch.craftingJobId != null) {
                byJob.computeIfAbsent(batch.craftingJobId, k -> new ArrayList<>()).add(batch);
            } else {
                if (unowned == null) unowned = new ArrayList<>();
                unowned.add(batch);
            }
        }

        var craftingService = grid.getCraftingService();
        for (var entry : byJob.entrySet()) {
            if (deliverMergedJobGroup(entry.getKey(), entry.getValue(), craftingService, storage, source)) {
                anyBlocked = true;
            }
        }
        if (unowned != null && deliverMergedJobGroup(null, unowned, craftingService, storage, source)) {
            anyBlocked = true;
        }
        return anyBlocked;
    }

    private boolean deliverMergedJobGroup(
        @Nullable UUID craftingJobId,
        List<PendingBatch> group,
        appeng.api.networking.crafting.ICraftingService craftingService,
        MEStorage storage,
        IActionSource source
    ) {
        if (group.size() == 1) {
            PendingBatch single = group.getFirst();
            boolean delivered = deliverBatchOutputs(single, craftingService, storage, source);
            if (single.processed && delivered) {
                pendingBatches.remove(single);
                notifyPatternResult(single.sourceInterfacePos, single.unlockStack);
            }
            return !delivered;
        }

        KeyCounter merged = new KeyCounter();
        for (PendingBatch batch : group) {
            merged.addAll(batch.pendingOutputs);
        }

        boolean anyBlocked = false;
        for (GenericStack stack : counterEntries(merged)) {
            long totalWanted = stack.amount();
            long deliveredTotal = 0L;
            if (craftingJobId != null) {
                long routed = Ae2tsCompatBridge.tryInsertIntoCpuForJob(
                    craftingService, craftingJobId, stack.what(), totalWanted, Actionable.MODULATE
                );
                deliveredTotal += routed;
            }
            long rem = totalWanted - deliveredTotal;
            if (rem > 0L) {
                long inserted = storage.insert(stack.what(), rem, Actionable.MODULATE, source);
                deliveredTotal += inserted;
            }
            if (deliveredTotal < totalWanted) {
                anyBlocked = true;
            }
            long toDeduct = deliveredTotal;
            for (PendingBatch batch : group) {
                if (toDeduct <= 0L) break;
                long has = batch.pendingOutputs.get(stack.what());
                if (has > 0L) {
                    long take = Math.min(has, toDeduct);
                    batch.pendingOutputs.remove(stack.what(), take);
                    toDeduct -= take;
                }
            }
        }

        for (PendingBatch batch : group) {
            if (batch.processed && isCounterEmpty(batch.pendingOutputs)) {
                pendingBatches.remove(batch);
                notifyPatternResult(batch.sourceInterfacePos, batch.unlockStack);
            }
        }
        return anyBlocked;
    }

    private BigDecimal fePerAeRatio() {
        double fePerAeDouble = PowerUnit.AE.convertTo(PowerUnit.FE, PowerMultiplier.CONFIG.multiply(1));
        return BigDecimal.valueOf(fePerAeDouble > 0 && Double.isFinite(fePerAeDouble) ? fePerAeDouble : 2.0D);
    }

    private long maxAffordableCrafts(
        IGrid grid,
        MEStorage storage,
        IActionSource source,
        BigDecimal unitAeBudget,
        BigDecimal paidAeProgress,
        long remaining,
        BigDecimal fePerAe
    ) {
        if (remaining <= 0L) return 0L;
        if (unitAeBudget.signum() <= 0) return remaining;

        BigDecimal fullNet = unitAeBudget.multiply(BigDecimal.valueOf(remaining))
            .subtract(paidAeProgress).max(BigDecimal.ZERO);
        IEnergyService energyService = grid.getEnergyService();
        // Fast path: most orders fit in 1 tick without scanning total power ceiling.
        if (fullNet.signum() <= 0 || simulateEnergy(energyService, storage, source, fullNet, fePerAe)) {
            return remaining;
        }
        // Segmented path: estimate total available AE across internal buffer + Flux + grid (above idle reserve) + pre-charged credit.
        BigDecimal availableAe = estimateAvailableAe(energyService, storage, source, fePerAe);
        BigDecimal totalSpendable = availableAe.add(paidAeProgress);
        if (totalSpendable.compareTo(unitAeBudget) < 0) {
            return 0L;
        }
        BigDecimal maxPortion = totalSpendable.divideToIntegralValue(unitAeBudget);
        long candidate = maxPortion.compareTo(BigDecimal.valueOf(remaining)) >= 0
            ? remaining : maxPortion.longValue();
        while (candidate > 0L) {
            BigDecimal candidateNet = unitAeBudget.multiply(BigDecimal.valueOf(candidate))
                .subtract(paidAeProgress).max(BigDecimal.ZERO);
            if (candidateNet.signum() <= 0 || simulateEnergy(energyService, storage, source, candidateNet, fePerAe)) {
                break;
            }
            candidate = candidate == 1L ? 0L : candidate / 2L;
        }
        return candidate;
    }

    /**
     * Computes how much AE to pre-charge in a single tick toward an ultra-high-energy single craft
     * (e.g. 400M/800M FE SPS Polonium -> Antimatter) without exceeding remaining craft cost.
     */
    public static BigDecimal computePrechargeStep(BigDecimal unitAeBudget, BigDecimal paidAeProgress, BigDecimal availableAe) {
        if (unitAeBudget == null || availableAe == null || unitAeBudget.signum() <= 0 || availableAe.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal paid = paidAeProgress == null ? BigDecimal.ZERO : paidAeProgress.max(BigDecimal.ZERO);
        BigDecimal deficit = unitAeBudget.subtract(paid).max(BigDecimal.ZERO);
        if (deficit.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal step = availableAe.min(deficit);
        return step.compareTo(BigDecimal.ONE) >= 0 ? step : BigDecimal.ZERO;
    }

    private boolean tryPrechargeSingleCraft(
        IEnergyService energyService,
        MEStorage storage,
        IActionSource source,
        PendingBatch batch,
        BigDecimal unitAeBudget,
        BigDecimal fePerAe
    ) {
        if (unitAeBudget.signum() <= 0) return false;
        BigDecimal availableAe = estimateAvailableAe(energyService, storage, source, fePerAe);
        BigDecimal step = computePrechargeStep(unitAeBudget, batch.paidAeProgress, availableAe);
        if (step.signum() <= 0) {
            return false;
        }
        if (!simulateEnergy(energyService, storage, source, step, fePerAe)) {
            step = step.multiply(BigDecimal.valueOf(0.98D));
            if (step.compareTo(BigDecimal.ONE) < 0 || !simulateEnergy(energyService, storage, source, step, fePerAe)) {
                return false;
            }
        }
        executeEnergy(energyService, storage, source, step, fePerAe);
        batch.paidAeProgress = batch.paidAeProgress.add(step);
        return true;
    }

    private BigDecimal estimateAvailableAe(
        IEnergyService energyService,
        MEStorage storage,
        IActionSource source,
        BigDecimal fePerAe
    ) {
        BigDecimal total = BigDecimal.ZERO;
        double internalMax = getAECurrentPower();
        if (internalMax > 0.0D && Double.isFinite(internalMax)) {
            double simInternal = extractAEPower(internalMax, Actionable.SIMULATE, PowerMultiplier.CONFIG);
            if (simInternal > 0.0D && Double.isFinite(simInternal)) {
                total = total.add(BigDecimal.valueOf(simInternal));
            }
        }
        double gridStored = Math.max(0.0D, energyService.getStoredPower());
        if (gridStored > 0.0D && Double.isFinite(gridStored)) {
            double reserve = gridAeReserve(energyService);
            double simGrid = energyService.extractAEPower(gridStored + reserve, Actionable.SIMULATE, PowerMultiplier.CONFIG);
            double safeGrid = safeGridDrawAboveReserve(gridStored, simGrid, reserve);
            if (safeGrid > 0.0D) {
                total = total.add(BigDecimal.valueOf(safeGrid));
            }
        }
        if (WorkstationFluxEnergy.available()) {
            long simFe = WorkstationFluxEnergy.extract(storage, Long.MAX_VALUE, Actionable.SIMULATE, source);
            if (simFe > 0L) {
                total = total.add(BigDecimal.valueOf(simFe).divide(fePerAe, MathContext.DECIMAL128));
            }
        }
        return total;
    }

    private boolean canPayRecipeEnergy(
        IGrid grid,
        MEStorage storage,
        IActionSource source,
        BigDecimal aeNeeded,
        BigDecimal feNeeded
    ) {
        if (aeNeeded.signum() <= 0 && feNeeded.signum() <= 0) return true;
        BigDecimal fePerAe = fePerAeRatio();
        BigDecimal totalAeBudget = aeNeeded.add(feNeeded.divide(fePerAe, MathContext.DECIMAL128));
        if (totalAeBudget.signum() <= 0) return true;
        return simulateEnergy(grid.getEnergyService(), storage, source, totalAeBudget, fePerAe);
    }

    /**
     * Pays recipe AE & FE atomically (simulate first, then execute) using BigDecimal to avoid
     * long/double precision loss even at 2,147,483,647 parallel crafts.
     */
    private boolean payRecipeEnergy(
        IGrid grid,
        MEStorage storage,
        IActionSource source,
        BigDecimal aeNeeded,
        BigDecimal feNeeded
    ) {
        if (aeNeeded.signum() <= 0 && feNeeded.signum() <= 0) return true;

        BigDecimal fePerAe = fePerAeRatio();
        BigDecimal totalAeBudget = aeNeeded.add(feNeeded.divide(fePerAe, MathContext.DECIMAL128));
        if (totalAeBudget.signum() <= 0) return true;

        IEnergyService energyService = grid.getEnergyService();
        if (!simulateEnergy(energyService, storage, source, totalAeBudget, fePerAe)) {
            return false;
        }
        executeEnergy(energyService, storage, source, totalAeBudget, fePerAe);
        return true;
    }

    public static BigDecimal energyTolerance(BigDecimal requested) {
        if (requested == null) return BigDecimal.valueOf(0.01D);
        double d = Math.abs(requested.doubleValue());
        if (!Double.isFinite(d)) return BigDecimal.valueOf(0.01D);
        return BigDecimal.valueOf(Math.max(0.01D, Math.ulp(d) * 4.0D));
    }

    private boolean simulateEnergy(
        IEnergyService energyService,
        MEStorage storage,
        IActionSource source,
        BigDecimal totalAe,
        BigDecimal fePerAe
    ) {
        BigDecimal remainingAe = totalAe;
        if (fePreferred) {
            remainingAe = drawFlux(storage, source, remainingAe, fePerAe, Actionable.SIMULATE);
            remainingAe = drawInternalAe(remainingAe, Actionable.SIMULATE);
            remainingAe = drawGridAe(energyService, remainingAe, Actionable.SIMULATE);
        } else {
            // Prefer ME grid (preserving 1s idle reserve) so internal buffer acts as peak/offline fallback without churn.
            remainingAe = drawGridAe(energyService, remainingAe, Actionable.SIMULATE);
            remainingAe = drawInternalAe(remainingAe, Actionable.SIMULATE);
            remainingAe = drawFlux(storage, source, remainingAe, fePerAe, Actionable.SIMULATE);
        }
        return remainingAe.compareTo(energyTolerance(totalAe)) <= 0;
    }

    private void executeEnergy(
        IEnergyService energyService,
        MEStorage storage,
        IActionSource source,
        BigDecimal totalAe,
        BigDecimal fePerAe
    ) {
        BigDecimal remainingAe = totalAe;
        if (fePreferred) {
            remainingAe = drawFlux(storage, source, remainingAe, fePerAe, Actionable.MODULATE);
            remainingAe = drawInternalAe(remainingAe, Actionable.MODULATE);
            drawGridAe(energyService, remainingAe, Actionable.MODULATE);
        } else {
            remainingAe = drawGridAe(energyService, remainingAe, Actionable.MODULATE);
            remainingAe = drawInternalAe(remainingAe, Actionable.MODULATE);
            drawFlux(storage, source, remainingAe, fePerAe, Actionable.MODULATE);
        }
    }

    private BigDecimal drawFlux(
        MEStorage storage,
        IActionSource source,
        BigDecimal remainingAe,
        BigDecimal fePerAe,
        Actionable mode
    ) {
        if (remainingAe.signum() <= 0 || !WorkstationFluxEnergy.available()) return remainingAe;
        BigDecimal feWanted = remainingAe.multiply(fePerAe).setScale(0, RoundingMode.CEILING);
        long capped = feWanted.compareTo(BigDecimal.valueOf(Long.MAX_VALUE)) > 0
            ? Long.MAX_VALUE : feWanted.longValue();
        if (capped <= 0L) return remainingAe;
        long extractedFe = WorkstationFluxEnergy.extract(storage, capped, mode, source);
        if (extractedFe <= 0L) return remainingAe;
        BigDecimal paidAe = BigDecimal.valueOf(extractedFe).divide(fePerAe, MathContext.DECIMAL128);
        return remainingAe.subtract(paidAe).max(BigDecimal.ZERO);
    }

    private BigDecimal drawInternalAe(BigDecimal remainingAe, Actionable mode) {
        if (remainingAe.signum() <= 0) return remainingAe;
        double wanted = remainingAe.doubleValue();
        if (!Double.isFinite(wanted) || wanted <= 0.0D) return remainingAe;
        double extracted = extractAEPower(wanted, mode, PowerMultiplier.CONFIG);
        if (extracted <= 0.0D) return remainingAe;
        return remainingAe.subtract(BigDecimal.valueOf(extracted)).max(BigDecimal.ZERO);
    }

    private static double gridAeReserve(IEnergyService energyService) {
        double idlePower = PowerMultiplier.CONFIG.multiply(energyService.getIdlePowerUsage());
        return Math.max(1_000.0D, idlePower * 20.0D);
    }

    public static double safeGridDrawAboveReserve(double wanted, double simulatedWithReserve, double reserve) {
        if (!Double.isFinite(wanted) || wanted <= 0.0D || !Double.isFinite(simulatedWithReserve)) {
            return 0.0D;
        }
        double effectiveReserve = Math.max(0.0D, reserve);
        // When wanted is so large (> ~9e15 AE) that wanted + reserve rounds back to wanted in IEEE-754,
        // avoid precision collapse by checking whether the simulated draw reaches at least wanted.
        if (effectiveReserve > 0.0D && (wanted + effectiveReserve) == wanted) {
            return simulatedWithReserve >= wanted ? wanted : Math.max(0.0D, simulatedWithReserve - effectiveReserve);
        }
        double safeMax = Math.max(0.0D, simulatedWithReserve - effectiveReserve);
        return Math.min(wanted, safeMax);
    }

    private BigDecimal drawGridAe(IEnergyService energyService, BigDecimal remainingAe, Actionable mode) {
        if (remainingAe.signum() <= 0) return remainingAe;
        double wanted = remainingAe.doubleValue();
        if (!Double.isFinite(wanted) || wanted <= 0.0D) return remainingAe;
        double reserve = gridAeReserve(energyService);
        double probe = wanted + reserve;
        if (probe == wanted && reserve > 0.0D) {
            probe = Math.nextUp(wanted);
        }
        double simTotal = energyService.extractAEPower(probe, Actionable.SIMULATE, PowerMultiplier.CONFIG);
        double draw = safeGridDrawAboveReserve(wanted, simTotal, reserve);
        if (draw <= 0.0D) return remainingAe;
        double extracted = energyService.extractAEPower(draw, mode, PowerMultiplier.CONFIG);
        if (extracted <= 0.0D) return remainingAe;
        return remainingAe.subtract(BigDecimal.valueOf(extracted)).max(BigDecimal.ZERO);
    }

    private void prepareLightningSubstitution(
        PendingBatch batch,
        MEStorage storage,
        IActionSource source,
        long portion,
        long remaining
    ) {
        List<GenericStack> snapshot = counterEntries(batch.missingExtraInputs);
        for (GenericStack extra : snapshot) {
            GenericStack substitute = WorkstationLightningInputs.highVoltageSubstitute(extra);
            if (substitute == null) continue;
            long neededEhv = portionAmount(extra.amount(), portion, remaining);
            if (neededEhv <= 0L || storage.extract(extra.what(), neededEhv, Actionable.SIMULATE, source) >= neededEhv) {
                continue;
            }
            long neededHv = portionAmount(substitute.amount(), portion, remaining);
            if (neededHv > 0L && storage.extract(substitute.what(), neededHv, Actionable.SIMULATE, source) < neededHv) {
                continue;
            }
            try {
                long combined = Math.addExact(batch.missingExtraInputs.get(substitute.what()), substitute.amount());
                batch.missingExtraInputs.remove(extra.what(), extra.amount());
                batch.missingExtraInputs.set(substitute.what(), combined);
                setChanged();
            } catch (ArithmeticException ignored) {}
        }
    }

    private long maxExtraAffordableCrafts(
        PendingBatch batch,
        MEStorage storage,
        IActionSource source,
        long maxPortion,
        long remaining
    ) {
        long affordable = maxPortion;
        for (var entry : batch.missingExtraInputs) {
            long totalMissing = entry.getLongValue();
            if (totalMissing <= 0L) continue;
            long needed = portionAmount(totalMissing, affordable, remaining);
            if (needed <= 0L) continue;
            long available = storage.extract(entry.getKey(), needed, Actionable.SIMULATE, source);
            if (available >= needed) continue;
            if (available <= 0L) return 0L;
            // Shrink affordable count proportionally to available stock without hoarding.
            long cap = BigInteger.valueOf(available)
                .multiply(BigInteger.valueOf(remaining))
                .divide(BigInteger.valueOf(totalMissing))
                .longValue();
            if (cap <= 0L) return 0L;
            affordable = Math.min(affordable, cap);
            long recheck = portionAmount(totalMissing, affordable, remaining);
            if (recheck > available) {
                affordable = Math.max(0L, affordable - 1L);
            }
            if (affordable <= 0L) return 0L;
        }
        return affordable;
    }

    private boolean acquireExtrasForPortion(
        PendingBatch batch,
        MEStorage storage,
        IActionSource source,
        long portion,
        long remaining
    ) {
        List<GenericStack> snapshot = counterEntries(batch.missingExtraInputs);
        // All-or-nothing SIMULATE check first so we never hoard partial extras from concurrent orders.
        for (GenericStack req : snapshot) {
            long needed = portionAmount(req.amount(), portion, remaining);
            if (needed <= 0L) continue;
            if (storage.extract(req.what(), needed, Actionable.SIMULATE, source) < needed) {
                return false;
            }
        }
        boolean complete = true;
        for (GenericStack req : snapshot) {
            long needed = portionAmount(req.amount(), portion, remaining);
            if (needed <= 0L) continue;
            long extracted = storage.extract(req.what(), needed, Actionable.MODULATE, source);
            if (extracted > 0L) {
                batch.ownedInputs.add(req.what(), extracted);
                batch.missingExtraInputs.remove(req.what(), extracted);
                setChanged();
            }
            if (extracted < needed) {
                complete = false;
            }
        }
        return complete;
    }

    // ---- Thermal & ECO Smart Cooling Regulation ----

    public static double resolveCoolingRatePerSecond(@Nullable CoolingRecipe recipe) {
        if (recipe == null) return 0.0D;
        if (COOLING_RATE_HANDLE != null) {
            try {
                double rate = (double) COOLING_RATE_HANDLE.invoke(recipe);
                if (Double.isFinite(rate) && rate > 0.0D) {
                    return rate;
                }
            } catch (Throwable ignored) {}
        }
        return WorkstationTier.defaultCoolingRatePerSecond(recipe.maxOverclock());
    }

    public static int resolveExplicitWorkstationParallelism(@Nullable CoolingRecipe recipe) {
        if (recipe == null || WORKSTATION_PARALLELISM_HANDLE == null) return 0;
        try {
            int val = (int) WORKSTATION_PARALLELISM_HANDLE.invoke(recipe);
            return Math.max(0, val);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    private boolean isRecoveryCoolant(@Nullable CoolingRecipe recipe, FluidStack fluid) {
        if (recipe == null || fluid.isEmpty()) return false;
        if (level != null) {
            var fluidRegistry = level.registryAccess().registry(Registries.FLUID);
            if (fluidRegistry.isPresent()) {
                var tag = fluidRegistry.get().getTag(RECOVERY_COOLANTS_TAG);
                if (tag.isPresent() && tag.get().size() > 0) {
                    return fluid.is(RECOVERY_COOLANTS_TAG);
                }
            }
        }
        return recipe.maxOverclock() >= 9;
    }

    private static double scaledCoolingRate(double baseCoolingPerSecond, double currentTemperature) {
        if (baseCoolingPerSecond <= 0.0D || !Double.isFinite(baseCoolingPerSecond)) return 0.0D;
        if (!LargeWorkstationThermal.mediumRules()) {
            return baseCoolingPerSecond;
        }
        return baseCoolingPerSecond * Math.max(0.0D, currentTemperature - LargeWorkstationThermal.MIN_TEMPERATURE) / 85.0D;
    }

    private void tickThermal() {
        // React immediately to runtime /neoecoae workstation config toggles (difficulty & ignoreUpgradeCards)
        LargeWorkstationThermalDifficulty currentDifficulty = LargeWorkstationThermal.difficulty();
        if (currentDifficulty != lastDifficulty) {
            lastDifficulty = currentDifficulty;
            if (!isTemperatureEnabled()) {
                parallelPenaltyStep = 0;
            } else {
                double latch = LargeWorkstationThermal.overheatTemperature();
                if (temperature >= latch) {
                    temperature = latch;
                    overheated = true;
                }
                parallelPenaltyStep = LargeWorkstationThermal.mediumRules()
                    ? LargeWorkstationThermal.parallelStep(parallelPenaltyStep, temperature)
                    : 0;
            }
            setChanged();
            wakeGrid();
            markForUpdate();
        }
        boolean currentIgnoreCards = NEConfig.largeWorkstationIgnoreUpgradeCards;
        if (currentIgnoreCards != lastIgnoreUpgradeCards) {
            lastIgnoreUpgradeCards = currentIgnoreCards;
            setChanged();
            wakeGrid();
            markForUpdate();
            for (var iface : getInterfaceEntities()) {
                iface.getWorkstationProvider().updatePatterns();
            }
        }

        // Transfer any manually-inserted coolant from input hatch into ECO's smart cooling tank,
        // respecting the Input Hatch's configured stock ceiling so it never overfills past the user's cap.
        var smart = getSmartCoolingModule();
        var inputHatch = getInputHatch();
        if (smart != null && inputHatch != null && !inputHatch.tank.isEmpty()) {
            FluidStack manual = inputHatch.tank.getFluid();
            if (smart.getMarkedCoolant().isEmpty() || FluidStack.isSameFluidSameComponents(manual, smart.getMarkedCoolant())) {
                int cap = (int) Math.min((long) smart.tank.getCapacity(), Math.max(0L, inputHatch.getTargetAmount()));
                int room = Math.max(0, cap - smart.tank.getFluidAmount());
                if (room > 0) {
                    int toMove = Math.min(room, manual.getAmount());
                    int filled = smart.tank.fill(manual.copyWithAmount(toMove), IFluidHandler.FluidAction.EXECUTE);
                    if (filled > 0) inputHatch.tank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
                }
            }
        }

        if (!isTemperatureEnabled()) {
            parallelPenaltyStep = 0;
            pendingProcessingCrafts = 0L;
            processingHeatPerSecond = 0.0D;
            preheatPerSecond = 0.0D;
            coolingPerSecond = 0.0D;
            naturalCoolingPerSecond = 0.0D;
            temperatureChangePerSecond = 0.0D;
            return;
        }

        long processedCrafts = pendingProcessingCrafts;
        pendingProcessingCrafts = 0L;
        lastCoolingProblem = 0;
        smartCoolingCoolantDemand = 0;

        double prevTemp = temperature;
        double minTemp = LargeWorkstationThermal.MIN_TEMPERATURE;
        double overheatTemp = LargeWorkstationThermal.overheatTemperature();
        double load = (processedCrafts > 0L && overclocked)
            ? (LargeWorkstationThermal.mediumRules()
                ? Math.min(1.0D, processedCrafts / (double) Math.max(1, tier.tier9Parallelism()))
                : 1.0D)
            : 0.0D;

        FluidTank activeTank = getActiveCoolantTank();
        FluidStack activeFluid = activeTank == null ? FluidStack.EMPTY : activeTank.getFluid();

        if (smart != null) {
            // Smart Cooling Module active temperature regulation
            double procTick = (!overheated && load > 0.0D)
                ? LargeWorkstationThermal.heatingPerSecond(temperature) * load / LargeWorkstationThermal.TICKS_PER_SECOND
                : 0.0D;
            double preTick = 0.0D;
            double coolTick = 0.0D;
            double natTick = 0.0D;

            if (overheated) {
                RecipeHolder<CoolingRecipe> coolantHolder = findCoolantRecipeHolder();
                CoolingRecipe coolant = coolantHolder == null ? null : coolantHolder.value();
                boolean recoveryAllowed = isRecoveryCoolant(coolant, activeFluid);
                boolean consumed = isActiveCooling() && coolantHolder != null && recoveryAllowed
                    && consumeCoolant(coolantHolder, COOLANT_PER_TICK);
                var result = stepThermalWithCustomCooling(
                    temperature, true, recoveryTicks, 0.0D, 0.0D, consumed ? 1.0D : 0.0D
                );
                temperature = result.temperature();
                overheated = result.overheated();
                recoveryTicks = result.recoveryTicks();
                coolTick = result.cooling();
                if (!consumed) lastCoolingProblem = 1;
            } else {
                if (load == 0.0D && temperature > minTemp) {
                    natTick = Math.min(temperature - minTemp, LargeWorkstationThermal.IDLE_COOLING_PER_SECOND / LargeWorkstationThermal.TICKS_PER_SECOND);
                }
                double baseline = Math.clamp(temperature + procTick - natTick, minTemp, overheatTemp);
                double target = Math.clamp(smart.getTargetTemperature(), minTemp, LargeWorkstationThermal.maxTargetTemperature());
                double delta = target - baseline;
                var grid = getMainNode().getGrid();

                if (Math.abs(delta) <= 0.02D) {
                    temperature = target;
                } else if (delta > 0.0D) {
                    double heatPerTick = LargeWorkstationThermal.preheatPerSecond(baseline) / LargeWorkstationThermal.TICKS_PER_SECOND;
                    double step = Math.min(delta, heatPerTick);
                    double power = 1_000.0D * (step / Math.max(1e-6D, heatPerTick));
                    if (grid != null && payAuxPower(grid, power)) {
                        preTick = step;
                        temperature = Math.min(target, baseline + step);
                    } else {
                        temperature = baseline;
                        lastCoolingProblem = 3;
                    }
                } else {
                    RecipeHolder<CoolingRecipe> coolantHolder = findCoolantRecipeHolder();
                    CoolingRecipe coolant = coolantHolder == null ? null : coolantHolder.value();
                    if (coolantHolder == null || coolant == null) {
                        temperature = baseline;
                        lastCoolingProblem = 1;
                    } else {
                        double baseCoolingPerSec = resolveCoolingRatePerSecond(coolant);
                        double ratePerTick = scaledCoolingRate(baseCoolingPerSec, baseline)
                            / LargeWorkstationThermal.TICKS_PER_SECOND;
                        double maxDrop = ratePerTick * ECOLargeIntegratedWorkingStationBlockEntity.SMART_COOLING_COOLANT_MULTIPLIER;
                        double needed = Math.min(-delta, maxDrop);
                        int mb = clampSmartCoolantMb(needed, maxDrop);
                        smartCoolingCoolantDemand = mb;
                        double power = getCompatSmartCoolingPower();
                        if (!canConsumeCoolant(coolantHolder, mb)) {
                            temperature = baseline;
                        } else if (grid == null || !payAuxPower(grid, power)) {
                            temperature = baseline;
                            lastCoolingProblem = 3;
                        } else if (consumeCoolant(coolantHolder, mb)) {
                            coolTick = needed;
                            temperature = Math.max(minTemp, baseline - needed);
                        } else {
                            temperature = baseline;
                        }
                    }
                }
                if (temperature >= overheatTemp) {
                    temperature = overheatTemp;
                    overheated = true;
                    recoveryTicks = 0;
                }
            }
            recordThermalRates(procTick, preTick, coolTick, natTick, temperature - prevTemp);
        } else {
            // Vanilla ECO thermal step with support for custom coolant rates, arbitrary coolant tiers, and recovery tags
            var grid = getMainNode().getGrid();
            double preheatFraction = 0.0D;
            if (!overheated && preheating && overclocked && grid != null
                && temperature < LargeWorkstationThermal.maxTargetTemperature() - 2.0D
                && payAuxPower(grid, LargeWorkstationThermal.PREHEAT_AE_PER_TICK)) {
                preheatFraction = 1.0D;
            }
            RecipeHolder<CoolingRecipe> coolantHolder = findCoolantRecipeHolder();
            CoolingRecipe coolant = coolantHolder == null ? null : coolantHolder.value();
            boolean consumedCoolant = false;
            double activeCoolingRate = 0.0D;
            if (activeCooling && (overheated || temperature > minTemp || load > 0.0D)) {
                boolean allowed = coolantHolder != null && (!overheated || isRecoveryCoolant(coolant, activeFluid));
                if (allowed && consumeCoolant(coolantHolder, COOLANT_PER_TICK)) {
                    consumedCoolant = true;
                    activeCoolingRate = overheated ? 1.0D : resolveCoolingRatePerSecond(coolant);
                } else {
                    lastCoolingProblem = 1;
                }
            }
            var result = stepThermalWithCustomCooling(
                temperature, overheated, recoveryTicks, load, preheatFraction, consumedCoolant ? activeCoolingRate : 0.0D
            );
            temperature = result.temperature();
            overheated = result.overheated();
            recoveryTicks = result.recoveryTicks();
            recordThermalRates(
                result.processingHeat(),
                result.preheatHeat(),
                result.cooling(),
                result.naturalCooling(),
                temperature - prevTemp
            );
        }

        // Update MEDIUM hysteresis parallel penalty step and wake grid if parallelism bucket changed
        int nextStep = LargeWorkstationThermal.mediumRules()
            ? LargeWorkstationThermal.parallelStep(parallelPenaltyStep, temperature)
            : 0;
        if (nextStep != parallelPenaltyStep) {
            parallelPenaltyStep = nextStep;
            setChanged();
            wakeGrid();
        }
    }

    private record CustomThermalResult(
        double temperature,
        boolean overheated,
        int recoveryTicks,
        double processingHeat,
        double preheatHeat,
        double cooling,
        double naturalCooling
    ) {}

    private static CustomThermalResult stepThermalWithCustomCooling(
        double currentTemp,
        boolean isOverheated,
        int currentRecoveryTicks,
        double load,
        double preheatFraction,
        double activeCoolingPerSecond
    ) {
        double minTemp = LargeWorkstationThermal.MIN_TEMPERATURE;
        double latch = LargeWorkstationThermal.overheatTemperature();
        if (isOverheated) {
            if (activeCoolingPerSecond <= 0.0D) {
                return new CustomThermalResult(latch, true, 0, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            int nextRecovery = currentRecoveryTicks + 1;
            if (nextRecovery >= LargeWorkstationThermal.RECOVERY_TICKS) {
                double drop = Math.max(0.0D, currentTemp - minTemp);
                return new CustomThermalResult(minTemp, false, 0, 0.0D, 0.0D, drop, 0.0D);
            }
            double nextTemp = minTemp + (latch - minTemp)
                * (LargeWorkstationThermal.RECOVERY_TICKS - nextRecovery)
                / (double) LargeWorkstationThermal.RECOVERY_TICKS;
            double drop = Math.max(0.0D, currentTemp - nextTemp);
            return new CustomThermalResult(nextTemp, true, nextRecovery, 0.0D, 0.0D, drop, 0.0D);
        }

        double safeLoad = Double.isFinite(load) ? Math.max(0.0D, load) : 0.0D;
        double safePreheat = Double.isFinite(preheatFraction) ? Math.clamp(preheatFraction, 0.0D, 1.0D) : 0.0D;
        double procTick = safeLoad > 0.0D
            ? LargeWorkstationThermal.heatingPerSecond(currentTemp) * safeLoad / LargeWorkstationThermal.TICKS_PER_SECOND
            : 0.0D;
        double preTick = safePreheat > 0.0D
            ? LargeWorkstationThermal.preheatPerSecond(currentTemp) * safePreheat / LargeWorkstationThermal.TICKS_PER_SECOND
            : 0.0D;
        double heated = Math.min(latch - minTemp, Math.max(0.0D, (currentTemp - minTemp) + procTick + preTick));
        double coolTick = activeCoolingPerSecond > 0.0D
            ? Math.min(heated, scaledCoolingRate(activeCoolingPerSecond, currentTemp) / LargeWorkstationThermal.TICKS_PER_SECOND)
            : 0.0D;
        double natTick = (safeLoad == 0.0D && safePreheat == 0.0D)
            ? Math.min(heated - coolTick, LargeWorkstationThermal.IDLE_COOLING_PER_SECOND / LargeWorkstationThermal.TICKS_PER_SECOND)
            : 0.0D;
        double nextTemp = Math.clamp(minTemp + heated - coolTick - natTick, minTemp, latch);
        boolean nextOverheated = nextTemp >= latch;
        return new CustomThermalResult(nextTemp, nextOverheated, 0, procTick, preTick, coolTick, natTick);
    }

    private void recordThermalRates(double procTick, double preTick, double coolTick, double natTick, double netTick) {
        double alpha = 0.25D;
        processingHeatPerSecond = processingHeatPerSecond * (1.0D - alpha) + procTick * LargeWorkstationThermal.TICKS_PER_SECOND * alpha;
        preheatPerSecond = preheatPerSecond * (1.0D - alpha) + preTick * LargeWorkstationThermal.TICKS_PER_SECOND * alpha;
        coolingPerSecond = coolingPerSecond * (1.0D - alpha) + coolTick * LargeWorkstationThermal.TICKS_PER_SECOND * alpha;
        naturalCoolingPerSecond = naturalCoolingPerSecond * (1.0D - alpha) + natTick * LargeWorkstationThermal.TICKS_PER_SECOND * alpha;
        temperatureChangePerSecond = temperatureChangePerSecond * (1.0D - alpha) + netTick * LargeWorkstationThermal.TICKS_PER_SECOND * alpha;
    }

    @Nullable
    private RecipeHolder<CoolingRecipe> findCoolantRecipeHolder() {
        FluidTank tank = getActiveCoolantTank();
        if (level == null || tank == null || tank.isEmpty()) {
            cachedCoolantFluid = null;
            cachedCoolantRecipeHolder = null;
            return null;
        }
        FluidStack fluid = tank.getFluid();
        RecipeManager manager = level.getRecipeManager();
        if (manager == cachedCoolantRecipeManager && fluid.getFluid() == cachedCoolantFluid && fluid.isComponentsPatchEmpty()) {
            return cachedCoolantRecipeHolder;
        }
        RecipeHolder<CoolingRecipe> found = null;
        for (RecipeHolder<CoolingRecipe> holder : manager.getAllRecipesFor(NERecipeTypes.COOLING.get())) {
            if (holder.value().input().ingredient().test(fluid)) {
                found = holder;
                break;
            }
        }
        if (fluid.isComponentsPatchEmpty()) {
            cachedCoolantRecipeManager = manager;
            cachedCoolantFluid = fluid.getFluid();
            cachedCoolantRecipeHolder = found;
        }
        return found;
    }

    @Nullable
    private CoolingRecipe findCoolantRecipe() {
        RecipeHolder<CoolingRecipe> holder = findCoolantRecipeHolder();
        return holder == null ? null : holder.value();
    }

    public static int clampSmartCoolantMb(double needed, double maxDrop) {
        if (!Double.isFinite(needed) || needed <= 0.0D || !Double.isFinite(maxDrop) || maxDrop <= 1e-9D) {
            return SMART_COOLANT_PER_TICK;
        }
        double ratio = Math.min(1.0D, needed / maxDrop);
        return Math.clamp((int) Math.ceil(SMART_COOLANT_PER_TICK * ratio), 1, SMART_COOLANT_PER_TICK);
    }

    public record ByproductStep(int producedMb, long nextRemainder) {}

    public static ByproductStep computeByproductStep(
        int outputAmount,
        int inputAmount,
        int consumedMb,
        long currentRemainder
    ) {
        long rem = Math.max(0L, currentRemainder);
        if (outputAmount <= 0 || inputAmount <= 0 || consumedMb <= 0) {
            return new ByproductStep(0, rem);
        }
        long numerator = (long) outputAmount * consumedMb + rem;
        long produced = numerator / inputAmount;
        long nextRem = numerator % inputAmount;
        return new ByproductStep((int) Math.min(Integer.MAX_VALUE, produced), nextRem);
    }

    private boolean canConsumeCoolant(RecipeHolder<CoolingRecipe> holder, int mb) {
        FluidTank inTank = getActiveCoolantTank();
        if (inTank == null || inTank.getFluidAmount() < mb) {
            lastCoolingProblem = 1;
            return false;
        }
        CoolingRecipe recipe = holder.value();
        var outHatch = getOutputHatch();
        FluidStack byproduct = recipe.output();
        if (!byproduct.isEmpty() && recipe.input().amount() > 0) {
            long rem = coolantByproductRemainders.getOrDefault(holder.id(), 0L);
            ByproductStep step = computeByproductStep(byproduct.getAmount(), recipe.input().amount(), mb, rem);
            if (step.producedMb() > 0
                && (outHatch == null || !outHatch.acceptByproduct(byproduct.copyWithAmount(step.producedMb()), true))) {
                lastCoolingProblem = 2;
                return false;
            }
        }
        return true;
    }

    private boolean consumeCoolant(RecipeHolder<CoolingRecipe> holder, int mb) {
        if (!canConsumeCoolant(holder, mb)) {
            return false;
        }
        FluidTank inTank = getActiveCoolantTank();
        if (inTank == null) return false;
        CoolingRecipe recipe = holder.value();
        var outHatch = getOutputHatch();
        FluidStack byproduct = recipe.output();
        ByproductStep step = null;
        if (!byproduct.isEmpty() && recipe.input().amount() > 0) {
            long rem = coolantByproductRemainders.getOrDefault(holder.id(), 0L);
            step = computeByproductStep(byproduct.getAmount(), recipe.input().amount(), mb, rem);
        }
        inTank.drain(mb, IFluidHandler.FluidAction.EXECUTE);
        if (step != null) {
            if (step.nextRemainder() > 0L) {
                coolantByproductRemainders.put(holder.id(), step.nextRemainder());
            } else {
                coolantByproductRemainders.remove(holder.id());
            }
            if (step.producedMb() > 0 && outHatch != null) {
                outHatch.acceptByproduct(byproduct.copyWithAmount(step.producedMb()), false);
            }
        }
        return true;
    }

    private boolean payLegacyCoolantTick(IGrid grid) {
        RecipeHolder<CoolingRecipe> holder = findCoolantRecipeHolder();
        if (holder == null) return false;
        int mb = hasSmartCoolingModule() ? SMART_COOLANT_PER_TICK : COOLANT_PER_TICK;
        if (!canConsumeCoolant(holder, mb)) return false;
        if (hasSmartCoolingModule() && !payAuxPower(grid, SMART_COOLING_AE_PER_TICK)) return false;
        return consumeCoolant(holder, mb);
    }

    private boolean payAuxPower(IGrid grid, double ae) {
        if (ae <= 0.0D || !Double.isFinite(ae)) return true;
        return payRecipeEnergy(
            grid,
            grid.getStorageService().getInventory(),
            IActionSource.ofMachine(this),
            BigDecimal.valueOf(ae),
            BigDecimal.ZERO
        );
    }

    // ---- ICompatWorkstationController (ECO Smart Cooling Module bridge) ----

    @Override public boolean isCompatFormed() { return formed; }
    @Override public boolean isCompatActiveCooling() { return isActiveCooling(); }
    @Override public boolean isCompatTemperatureEnabled() { return isTemperatureEnabled(); }
    @Override public boolean hasCompatSmartCoolingProblem() { return lastCoolingProblem != 0 || overheated; }
    @Override public double getCompatTemperatureKelvin() { return temperature; }
    @Override public int getCompatCoolantPerTick() {
        return smartCoolingCoolantDemand > 0 ? smartCoolingCoolantDemand : SMART_COOLANT_PER_TICK;
    }
    @Override public double getCompatSmartCoolingPower() {
        if (NEConfig.largeWorkstationThermalDifficulty == LargeWorkstationThermalDifficulty.MEDIUM && smartCoolingCoolantDemand > 0) {
            double ratio = Math.min(1.0D, smartCoolingCoolantDemand / (double) SMART_COOLANT_PER_TICK);
            return SMART_COOLING_AE_PER_TICK * ratio * ratio;
        }
        return SMART_COOLING_AE_PER_TICK;
    }
    @Override public long getCompatCoolantStockCapMb() {
        var input = getInputHatch();
        return input != null ? Math.max(0L, input.getTargetAmount()) : -1L;
    }

    public void onInputHatchTargetChanged() {
        var smart = getSmartCoolingModule();
        if (smart instanceof ISmartCoolingHostBridge bridge) {
            bridge.neoecoaeCompat$requestImmediateCoolantSync();
        }
    }

    @Override public Component getCompatSmartCoolingStatusText() {
        if (overheated) return Component.translatable("gui.neoecoae_compat.workstation.status_overheated");
        return switch (lastCoolingProblem) {
            case 1 -> Component.translatable("gui.neoecoae_compat.workstation.cooling_no_coolant");
            case 2 -> Component.translatable("gui.neoecoae_compat.workstation.cooling_output_full");
            case 3 -> Component.translatable("gui.neoecoae_compat.workstation.cooling_no_power");
            default -> Component.translatable("gui.neoecoae_compat.workstation.cooling_active");
        };
    }
    @Override public void onCompatCoolantChanged() {
        cachedCoolantFluid = null;
        cachedCoolantRecipeHolder = null;
        wakeGrid();
        if (level != null) {
            long tick = level.getGameTime();
            if (lastCoolantSyncTick < 0L || tick - lastCoolantSyncTick >= 10L) {
                lastCoolantSyncTick = tick;
                markForUpdate();
            }
        }
    }

    private void recordProcessedBaseWork(long baseCrafts) {
        if (baseCrafts <= 0L) return;
        if (level != null) {
            long now = level.getGameTime();
            if (now != lastExecutedBatchTick) {
                lastExecutedBatchTick = now;
                lastExecutedBatchCrafts = baseCrafts;
            } else {
                lastExecutedBatchCrafts = lastExecutedBatchCrafts > Long.MAX_VALUE - baseCrafts
                    ? Long.MAX_VALUE : lastExecutedBatchCrafts + baseCrafts;
            }
        }
        if (overclocked) {
            pendingProcessingCrafts = pendingProcessingCrafts > Long.MAX_VALUE - baseCrafts
                ? Long.MAX_VALUE : pendingProcessingCrafts + baseCrafts;
        }
    }

    public record MultiplierProgressStep(long baseWorkStep, long completedPatterns, long nextBaseWorkProgress) {}

    public static MultiplierProgressStep computeMultiplierProgressStep(
        long remainingPatterns,
        long patternMultiplier,
        long baseWorkProgress,
        int maxParallel
    ) {
        if (remainingPatterns <= 0L || maxParallel <= 0) {
            return new MultiplierProgressStep(0L, 0L, Math.max(0L, baseWorkProgress));
        }
        long mult = Math.max(1L, patternMultiplier);
        if (mult <= maxParallel) {
            long portion = Math.min(remainingPatterns, Math.max(1L, maxParallel / mult));
            return new MultiplierProgressStep(safeMultiply(portion, mult), portion, 0L);
        }
        long progress = Math.clamp(baseWorkProgress, 0L, mult - 1L);
        long step = Math.min((long) maxParallel, mult - progress);
        long next = progress + step;
        if (next >= mult) {
            return new MultiplierProgressStep(step, 1L, 0L);
        }
        return new MultiplierProgressStep(step, 0L, next);
    }

    private static long safeMultiply(long a, long b) {
        if (a <= 0L || b <= 0L) return 0L;
        if (a > Long.MAX_VALUE / b) return Long.MAX_VALUE;
        return a * b;
    }

    private static int countCounterStacks(KeyCounter counter) {
        int count = 0;
        for (var entry : counter) {
            if (entry.getLongValue() > 0L) count++;
        }
        return count;
    }

    private void finishJobIfNoRemainingBatches(@Nullable UUID jobId) {
        if (level == null || jobId == null) return;
        for (PendingBatch other : pendingBatches) {
            if (jobId.equals(other.craftingJobId)) {
                return;
            }
        }
        finishJobLifecycle(level, jobId);
    }

    private static void finishJobLifecycle(@Nullable net.minecraft.world.level.Level level, @Nullable UUID jobId) {
        if (level == null || jobId == null) return;
        try {
            ECOCraftingJobLifecycle.finish(level, jobId, false);
        } catch (Throwable ignored) {}
    }

    private void wakeGrid() {
        getMainNode().ifPresent((grid, node) -> grid.getTickManager().alertDevice(node));
    }

    // ---- Counter, Remainder, Lifecycle & NBT Persistence Helpers ----

    private static void retainJobForRecovery(@Nullable net.minecraft.world.level.Level level, @Nullable UUID jobId) {
        if (level == null || jobId == null) return;
        try {
            ECOCraftingJobLifecycle.retainForRecovery(level, jobId);
        } catch (Throwable ignored) {}
    }

    private static boolean isJobTerminated(@Nullable net.minecraft.world.level.Level level, @Nullable UUID jobId) {
        if (level == null || jobId == null) return false;
        try {
            return ECOCraftingJobLifecycle.isTerminated(level, jobId);
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static long portionAmount(long amount, long count, long totalCount) {
        if (amount <= 0L || count <= 0L || totalCount <= 0L) return 0L;
        if (count >= totalCount) return amount;
        return BigInteger.valueOf(amount)
            .multiply(BigInteger.valueOf(count))
            .divide(BigInteger.valueOf(totalCount))
            .longValueExact();
    }

    private static boolean isCounterEmpty(KeyCounter counter) {
        for (var entry : counter) {
            if (entry.getLongValue() > 0L) return false;
        }
        return true;
    }

    private static List<GenericStack> counterEntries(KeyCounter counter) {
        List<GenericStack> result = new ArrayList<>();
        for (var entry : counter) {
            if (entry.getLongValue() > 0L) {
                result.add(new GenericStack(entry.getKey(), entry.getLongValue()));
            }
        }
        return result;
    }

    private static void consumeCounterPortion(KeyCounter counter, long portion, long remaining) {
        for (GenericStack stack : counterEntries(counter)) {
            long used = portionAmount(stack.amount(), portion, remaining);
            if (used > 0L) {
                counter.remove(stack.what(), used);
            }
        }
    }

    private static void moveCounterPortion(KeyCounter from, KeyCounter to, long portion, long remaining) {
        for (GenericStack stack : counterEntries(from)) {
            long moved = portionAmount(stack.amount(), portion, remaining);
            if (moved > 0L) {
                from.remove(stack.what(), moved);
                to.add(stack.what(), moved);
            }
        }
    }

    @Nullable
    private static KeyCounter collectBatchOutputs(
        IPatternDetails pattern,
        @Nullable KeyCounter[] holders,
        KeyCounter outputPerCraft,
        long craftCount
    ) {
        KeyCounter outputs = scaleCounter(outputPerCraft, craftCount);
        if (outputs == null || holders == null) {
            return outputs;
        }
        var inputs = pattern.getInputs();
        if (inputs == null || inputs.length != holders.length) {
            return outputs;
        }
        for (int slot = 0; slot < inputs.length; slot++) {
            var input = inputs[slot];
            var holder = holders[slot];
            if (input == null || holder == null) continue;
            for (var entry : holder) {
                if (entry.getLongValue() <= 0L) continue;
                AEKey remainder = input.getRemainingKey(entry.getKey());
                if (remainder == null) continue;
                long unit = templateAmount(input, entry.getKey());
                if (unit <= 0L || entry.getLongValue() % unit != 0L) {
                    return null;
                }
                long quantity = entry.getLongValue() / unit;
                try {
                    outputs.set(remainder, Math.addExact(outputs.get(remainder), quantity));
                } catch (ArithmeticException overflow) {
                    return null;
                }
            }
        }
        return outputs;
    }

    private static long templateAmount(IPatternDetails.IInput input, AEKey actual) {
        long exact = 0L;
        GenericStack[] possible = input.getPossibleInputs();
        if (possible == null) return 0L;
        for (GenericStack candidate : possible) {
            if (candidate != null && candidate.what() != null && candidate.what().equals(actual)) {
                if (exact != 0L && exact != candidate.amount()) return 0L;
                exact = candidate.amount();
            }
        }
        if (exact != 0L) return exact;
        for (GenericStack candidate : possible) {
            if (candidate != null && candidate.what() != null
                && candidate.what().getPrimaryKey().equals(actual.getPrimaryKey())) {
                if (exact != 0L && exact != candidate.amount()) return 0L;
                exact = candidate.amount();
            }
        }
        return exact;
    }

    @Nullable
    private static KeyCounter scaleCounter(KeyCounter source, long factor) {
        KeyCounter result = new KeyCounter();
        try {
            for (var entry : source) {
                result.add(entry.getKey(), Math.multiplyExact(entry.getLongValue(), factor));
            }
        } catch (ArithmeticException overflow) {
            return null;
        }
        return result;
    }

    @Nullable
    private static KeyCounter computeMissingExtras(
        LargeWorkstationRecipes.PatternMatch match,
        KeyCounter perCraftInputs,
        long craftCount
    ) {
        KeyCounter missing = new KeyCounter();
        try {
            for (GenericStack extra : match.recipe().extraInputs()) {
                if (perCraftInputs.get(extra.what()) != 0L) continue;
                long perPattern = Math.multiplyExact(extra.amount(), match.multiplier());
                long total = Math.multiplyExact(perPattern, craftCount);
                missing.set(extra.what(), Math.addExact(missing.get(extra.what()), total));
            }
        } catch (ArithmeticException overflow) {
            return null;
        }
        return missing;
    }

    /**
     * Routes outputs to the owning crafting job first:
     * - On NeoECOAE 21.3.2+: via ECOCraftingCPU.getOutputClaimSink().claimCraftingOutput(...)
     * - On NeoECOAE 21.3.1: via ECOCraftingOutputRouter.neoecoae$insertIntoCpuForJob(...)
     * Prevents cross-order output stealing under concurrent AE2/ECO/AE2TS jobs, then delivers
     * any remaining amount into MEStorage.
     */
    private static boolean deliverBatchOutputs(
        PendingBatch batch,
        IGrid grid,
        MEStorage storage,
        IActionSource source
    ) {
        return deliverBatchOutputs(batch, grid.getCraftingService(), storage, source);
    }

    private static boolean deliverBatchOutputs(
        PendingBatch batch,
        appeng.api.networking.crafting.ICraftingService craftingService,
        MEStorage storage,
        IActionSource source
    ) {
        List<GenericStack> entries = counterEntries(batch.pendingOutputs);
        boolean empty = true;
        for (GenericStack stack : entries) {
            long remaining = stack.amount();
            if (batch.craftingJobId != null) {
                long routed = Ae2tsCompatBridge.tryInsertIntoCpuForJob(
                    craftingService, batch.craftingJobId, stack.what(), remaining, Actionable.MODULATE
                );
                if (routed > 0L) {
                    batch.pendingOutputs.remove(stack.what(), routed);
                    remaining -= routed;
                }
            }
            if (remaining > 0L) {
                long inserted = storage.insert(stack.what(), remaining, Actionable.MODULATE, source);
                if (inserted > 0L) {
                    batch.pendingOutputs.remove(stack.what(), inserted);
                    remaining -= inserted;
                }
            }
            if (remaining > 0L) {
                empty = false;
            }
        }
        return empty;
    }

    private static boolean deliverCounterToStorage(KeyCounter counter, MEStorage storage, IActionSource source) {
        List<GenericStack> entries = counterEntries(counter);
        boolean empty = true;
        for (GenericStack stack : entries) {
            long inserted = storage.insert(stack.what(), stack.amount(), Actionable.MODULATE, source);
            if (inserted > 0L) counter.remove(stack.what(), inserted);
            if (inserted < stack.amount()) empty = false;
        }
        return empty;
    }

    private static boolean returnCounterToStorage(KeyCounter counter, MEStorage storage, IActionSource source) {
        return deliverCounterToStorage(counter, storage, source);
    }

    @Override
    protected void writeToStream(RegistryFriendlyByteBuf data) {
        super.writeToStream(data);
        data.writeBoolean(formed);
        data.writeBoolean(working);
        data.writeBoolean(overclocked);
        data.writeBoolean(overheated);
        data.writeBoolean(activeCooling);
        data.writeBoolean(preheating);
        data.writeBoolean(hasSmartCoolingModule());
        data.writeBoolean(formed && getMainNode().isActive());
        data.writeDouble(temperature);
    }

    @Override
    protected boolean readFromStream(RegistryFriendlyByteBuf data) {
        boolean changed = super.readFromStream(data);
        boolean prevFormed = this.formed;
        this.formed = data.readBoolean();
        this.working = data.readBoolean();
        this.overclocked = data.readBoolean();
        this.overheated = data.readBoolean();
        this.activeCooling = data.readBoolean();
        this.preheating = data.readBoolean();
        this.clientSmartCooling = data.readBoolean();
        this.clientOnline = data.readBoolean();
        double syncedTemp = data.readDouble();
        if (Double.isFinite(syncedTemp)) {
            this.temperature = syncedTemp;
        }
        // Only trigger chunk remesh if multiblock formation changed; temperature updates animate smoothly in BER!
        return changed || prevFormed != this.formed;
    }

    @Override
    public void saveAdditional(CompoundTag data, HolderLookup.Provider registries) {
        super.saveAdditional(data, registries);
        data.put("modules", moduleInventory.serializeNBT(registries));
        data.putBoolean("overclocked", overclocked);
        data.putBoolean("activeCooling", activeCooling);
        data.putBoolean("preheating", preheating);
        data.putBoolean("fePreferred", fePreferred);
        data.putDouble("temperature", temperature);
        data.putBoolean("overheated", overheated);
        data.putInt("recoveryTicks", recoveryTicks);
        if (parallelPenaltyStep > 0) {
            data.putInt("parallelPenaltyStep", parallelPenaltyStep);
        }
        if (!coolantByproductRemainders.isEmpty()) {
            CompoundTag remTag = new CompoundTag();
            for (var entry : coolantByproductRemainders.entrySet()) {
                if (entry.getValue() > 0L) {
                    remTag.putLong(entry.getKey().toString(), entry.getValue());
                }
            }
            if (!remTag.isEmpty()) {
                data.put("coolantByproductRemainders", remTag);
            }
        }

        ListTag batchList = new ListTag();
        for (PendingBatch batch : pendingBatches) {
            batchList.add(batch.save(registries));
        }
        data.put("pendingBatches", batchList);
    }

    @Override
    public void loadTag(CompoundTag data, HolderLookup.Provider registries) {
        super.loadTag(data, registries);
        if (data.contains("modules")) {
            moduleInventory.deserializeNBT(registries, data.getCompound("modules"));
        }
        overclocked = data.getBoolean("overclocked");
        activeCooling = data.getBoolean("activeCooling");
        preheating = data.getBoolean("preheating");
        fePreferred = data.getBoolean("fePreferred");
        temperature = data.contains("temperature") ? data.getDouble("temperature") : LargeWorkstationThermal.MIN_TEMPERATURE;
        overheated = data.getBoolean("overheated");
        recoveryTicks = data.getInt("recoveryTicks");
        if (data.contains("parallelPenaltyStep")) {
            parallelPenaltyStep = Math.clamp(data.getInt("parallelPenaltyStep"), 0, 15);
        } else {
            parallelPenaltyStep = LargeWorkstationThermal.mediumRules()
                ? LargeWorkstationThermal.parallelStep(0, temperature)
                : 0;
        }
        lastDifficulty = LargeWorkstationThermal.difficulty();
        lastIgnoreUpgradeCards = NEConfig.largeWorkstationIgnoreUpgradeCards;

        coolantByproductRemainders.clear();
        if (data.contains("coolantByproductRemainders", Tag.TAG_COMPOUND)) {
            CompoundTag remTag = data.getCompound("coolantByproductRemainders");
            for (String key : remTag.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                long val = remTag.getLong(key);
                if (id != null && val > 0L) {
                    coolantByproductRemainders.put(id, val);
                }
            }
        }

        pendingBatches.clear();
        hadDroppedBatchesOnLoad = false;
        ListTag batchList = data.getList("pendingBatches", Tag.TAG_COMPOUND);
        for (int i = 0; i < batchList.size(); i++) {
            PendingBatch loaded = PendingBatch.load(batchList.getCompound(i), registries, tier.tier9Parallelism());
            if (loaded != null) {
                pendingBatches.addLast(loaded);
            } else {
                hadDroppedBatchesOnLoad = true;
            }
        }
        needsInitialValidation = true;
    }

    // ---- Pending Batch Record ----

    private static final class PendingBatch {
        final UUID id;
        final long craftCount;
        long completedCrafts;
        long patternMultiplier = 1L;
        long baseWorkProgress;
        @Nullable final UUID craftingJobId;
        @Nullable final BlockPos sourceInterfacePos;
        @Nullable ResourceLocation recipeId;
        boolean awaitingModule;
        boolean returningInputs;
        boolean processed;
        BigDecimal aePerCraft = BigDecimal.ZERO;
        BigDecimal fePerCraft = BigDecimal.ZERO;
        BigDecimal paidAeProgress = BigDecimal.ZERO;
        @Nullable GenericStack unlockStack;
        final KeyCounter perCraftInputs = new KeyCounter();
        final KeyCounter perCraftOutputs = new KeyCounter();
        final KeyCounter ownedInputs = new KeyCounter();
        final KeyCounter missingExtraInputs = new KeyCounter();
        final KeyCounter scheduledOutputs = new KeyCounter();
        final KeyCounter pendingOutputs = new KeyCounter();

        PendingBatch(
            UUID id,
            long craftCount,
            @Nullable UUID craftingJobId,
            @Nullable BlockPos sourceInterfacePos
        ) {
            this.id = id;
            this.craftCount = craftCount;
            this.craftingJobId = craftingJobId;
            this.sourceInterfacePos = sourceInterfacePos;
        }

        long remainingCrafts() {
            return processed ? 0L : Math.max(0L, craftCount - completedCrafts);
        }

        long remainingBaseWork() {
            if (processed) return 0L;
            long remPatterns = remainingCrafts();
            if (remPatterns <= 0L) return 0L;
            long mult = Math.max(1L, patternMultiplier);
            long total = safeMultiply(remPatterns, mult);
            return Math.max(0L, total - Math.max(0L, baseWorkProgress));
        }

        CompoundTag save(HolderLookup.Provider registries) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("id", id);
            tag.putLong("craftCount", craftCount);
            if (completedCrafts > 0L) tag.putLong("completedCrafts", completedCrafts);
            if (patternMultiplier > 1L) tag.putLong("patternMultiplier", patternMultiplier);
            if (baseWorkProgress > 0L) tag.putLong("baseWorkProgress", baseWorkProgress);
            if (craftingJobId != null) tag.putUUID("jobId", craftingJobId);
            if (sourceInterfacePos != null) tag.putLong("sourceIface", sourceInterfacePos.asLong());
            if (recipeId != null) tag.putString("recipeId", recipeId.toString());
            tag.putBoolean("awaitingModule", awaitingModule);
            if (returningInputs) tag.putBoolean("returningInputs", true);
            tag.putBoolean("processed", processed);
            tag.putString("aePerCraft", aePerCraft.toPlainString());
            tag.putString("fePerCraft", fePerCraft.toPlainString());
            if (paidAeProgress.signum() > 0) tag.putString("paidAeProgress", paidAeProgress.toPlainString());
            if (unlockStack != null) tag.put("unlock", GenericStack.writeTag(registries, unlockStack));
            tag.put("perCraftInputs", writeCounter(perCraftInputs, registries));
            tag.put("perCraftOutputs", writeCounter(perCraftOutputs, registries));
            tag.put("ownedInputs", writeCounter(ownedInputs, registries));
            tag.put("missingExtras", writeCounter(missingExtraInputs, registries));
            tag.put("scheduledOutputs", writeCounter(scheduledOutputs, registries));
            tag.put("pendingOutputs", writeCounter(pendingOutputs, registries));
            return tag;
        }

        @Nullable
        static PendingBatch load(CompoundTag tag, HolderLookup.Provider registries, int maxTierParallelism) {
            long count = tag.getLong("craftCount");
            if (count <= 0L || count > maxTierParallelism) return null;
            UUID id = tag.hasUUID("id") ? tag.getUUID("id") : UUID.randomUUID();
            UUID jobId = tag.hasUUID("jobId") ? tag.getUUID("jobId") : null;
            BlockPos srcIface = tag.contains("sourceIface", Tag.TAG_LONG)
                ? BlockPos.of(tag.getLong("sourceIface")) : null;
            PendingBatch batch = new PendingBatch(id, count, jobId, srcIface);
            batch.completedCrafts = Math.clamp(tag.getLong("completedCrafts"), 0L, count);
            batch.patternMultiplier = Math.max(1L, tag.contains("patternMultiplier") ? tag.getLong("patternMultiplier") : 1L);
            batch.baseWorkProgress = Math.clamp(
                tag.getLong("baseWorkProgress"),
                0L,
                Math.max(0L, batch.patternMultiplier - 1L)
            );
            if (tag.contains("recipeId")) batch.recipeId = ResourceLocation.tryParse(tag.getString("recipeId"));
            batch.awaitingModule = tag.getBoolean("awaitingModule");
            batch.returningInputs = tag.getBoolean("returningInputs");
            batch.processed = tag.getBoolean("processed");
            try {
                if (tag.contains("aePerCraft")) batch.aePerCraft = new BigDecimal(tag.getString("aePerCraft"));
                if (tag.contains("fePerCraft")) batch.fePerCraft = new BigDecimal(tag.getString("fePerCraft"));
                if (tag.contains("paidAeProgress")) batch.paidAeProgress = new BigDecimal(tag.getString("paidAeProgress")).max(BigDecimal.ZERO);
            } catch (NumberFormatException ignored) {}
            if (tag.contains("unlock")) batch.unlockStack = GenericStack.readTag(registries, tag.getCompound("unlock"));
            readCounter(tag.getList("perCraftInputs", Tag.TAG_COMPOUND), batch.perCraftInputs, registries);
            readCounter(tag.getList("perCraftOutputs", Tag.TAG_COMPOUND), batch.perCraftOutputs, registries);
            readCounter(tag.getList("ownedInputs", Tag.TAG_COMPOUND), batch.ownedInputs, registries);
            readCounter(tag.getList("missingExtras", Tag.TAG_COMPOUND), batch.missingExtraInputs, registries);
            readCounter(tag.getList("scheduledOutputs", Tag.TAG_COMPOUND), batch.scheduledOutputs, registries);
            readCounter(tag.getList("pendingOutputs", Tag.TAG_COMPOUND), batch.pendingOutputs, registries);
            return batch;
        }

        private static ListTag writeCounter(KeyCounter counter, HolderLookup.Provider registries) {
            ListTag list = new ListTag();
            for (var e : counter) {
                if (e.getLongValue() > 0L) {
                    list.add(GenericStack.writeTag(registries, new GenericStack(e.getKey(), e.getLongValue())));
                }
            }
            return list;
        }

        private static void readCounter(ListTag list, KeyCounter target, HolderLookup.Provider registries) {
            for (int i = 0; i < list.size(); i++) {
                GenericStack stack = GenericStack.readTag(registries, list.getCompound(i));
                if (stack != null && stack.amount() > 0L) {
                    target.add(stack.what(), stack.amount());
                }
            }
        }
    }
}
