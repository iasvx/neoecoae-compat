package cn.lsnh.neoecocompat.workstation;

import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationOverclock;
import cn.dancingsnow.neoecoae.blocks.entity.LargeWorkstationThermal;
import cn.dancingsnow.neoecoae.config.NEClientConfig;
import cn.dancingsnow.neoecoae.grid.crafting.display.format.DisplayNumbers;
import cn.dancingsnow.neoecoae.gui.common.ECOModularUI;
import cn.dancingsnow.neoecoae.gui.common.GuideButton;
import cn.dancingsnow.neoecoae.gui.common.HostSideButtonBar;
import cn.dancingsnow.neoecoae.gui.crafting.CraftingListCard;
import cn.dancingsnow.neoecoae.gui.crafting.CraftingTooltipCard;
import cn.dancingsnow.neoecoae.gui.theme.AETextures;
import cn.dancingsnow.neoecoae.gui.theme.ECOIcon;
import cn.dancingsnow.neoecoae.gui.workstation.WorkstationTextures;
import cn.dancingsnow.neoecoae.recipe.LargeWorkstationModule;
import cn.lsnh.neoecocompat.NeoEcoCompat;
import com.lowdragmc.lowdraglib2.gui.slot.ItemHandlerSlot;
import com.lowdragmc.lowdraglib2.gui.sync.bindings.impl.DataBindingBuilder;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEmitter;
import com.lowdragmc.lowdraglib2.gui.sync.rpc.RPCEventBuilder;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.FillDirection;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.elements.BindableValue;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * Polished ECO/AE2-style ModularUI for Compact (1 card slot) & Mega (dynamic installed + 1 auto-expanding card slots)
 * Integrated Working Station controllers.
 * Features ECO Parallelism Occupancy Bar, bottom-right 3-row scrollable Task Queue,
 * HostSideButtonBar controls, live thermometer, twin fluid gauges, and dynamic PCB module rack.
 */
public final class TieredWorkstationUI {
    private static final int WIDTH = 248;
    private static final int COMPACT_HEIGHT = 214;
    private static final int MEGA_Y_OFFSET = 18;
    private static final int MEGA_HEIGHT = COMPACT_HEIGHT + MEGA_Y_OFFSET;
    private static final int QUEUE_ROWS = 3;
    private static final int MEGA_MODULE_COLS = 9;
    private static final int MEGA_MODULE_VISIBLE_ROWS = 2;
    private static final int MEGA_MODULE_VIEWPORT = MEGA_MODULE_COLS * MEGA_MODULE_VISIBLE_ROWS; // 18

    private static final ResourceLocation ATLAS_COMPACT =
        NeoEcoCompat.id("textures/gui/tiered_workstation_compact.png");
    private static final ResourceLocation ATLAS_MEGA =
        NeoEcoCompat.id("textures/gui/tiered_workstation_mega.png");

    private static final int TEXT_DARK = 0xFF303448;
    private static final int TEXT_LIGHT = 0xFFECF1FA;
    private static final int TEXT_MUTED = 0xFF9EA8C2;

    private TieredWorkstationUI() {}

    public static ModularUI create(TieredWorkstationControllerBlockEntity controller, Player player) {
        WorkstationTier tier = controller.getTier();
        boolean isMega = tier == WorkstationTier.MEGA;
        boolean isClient = player.level().isClientSide;
        int yOff = isMega ? MEGA_Y_OFFSET : 0;
        int height = isMega ? MEGA_HEIGHT : COMPACT_HEIGHT;
        int accentArgb = 0xFF000000 | tier.accentColor();

        UIElement root = new UIElement();
        root.layout(l -> l.width(WIDTH).height(height).paddingAll(0));
        root.setOverflowVisible(true);
        root.style(s -> s.backgroundTexture(
            SpriteTexture.of(isMega ? ATLAS_MEGA : ATLAS_COMPACT).setSprite(0, 0, WIDTH, height)
        ));

        // ---- Live synced telemetry, module scroll & task queue state ----
        final int[] scrollOffset = { 0 };
        final int[] moduleRowOffset = { 0 };
        final int[] lastInstalledCount = { controller.getInstalledModuleCount() };
        final CompoundTag[] liveState = { snapshot(controller, 0) };

        BindableValue<Integer> offsetSync = new BindableValue<>(0);
        offsetSync.setDisplay(false);
        offsetSync.bind(DataBindingBuilder.intValC2S(val -> scrollOffset[0] = Math.max(0, val)).build());
        root.addChild(offsetSync);

        BindableValue<Integer> moduleOffsetSync = new BindableValue<>(0);
        moduleOffsetSync.setDisplay(false);
        if (isMega) {
            moduleOffsetSync.bind(DataBindingBuilder.intValC2S(val -> {
                int maxRow = Math.max(0, (controller.getDynamicModuleInventory().getSlots() + MEGA_MODULE_COLS - 1) / MEGA_MODULE_COLS - MEGA_MODULE_VISIBLE_ROWS);
                moduleRowOffset[0] = Math.clamp(val, 0, maxRow);
            }).build());
            root.addChild(moduleOffsetSync);
        }

        RPCEmitter returnTaskRpc = root.addRPCEvent(RPCEventBuilder.simple(UUID.class, id -> {
            if (id != null && !controller.isRemoved()) {
                controller.returnSingleBatch(id);
            }
        }));

        BindableValue<Tag> stateSync = new BindableValue<>(liveState[0]);
        stateSync.setDisplay(false);
        stateSync.bind(DataBindingBuilder.tagS2C(() -> snapshot(controller, scrollOffset[0])).build());

        // ---- Header title & formed pill ----
        root.addChild(text(
            Component.translatable(controller.getBlockState().getBlock().getDescriptionId()),
            26, 8, 130, 10, TEXT_DARK, 8
        ));
        TextElement formedBadge = text(Component.empty(), 162, 4, 78, 8, 0xFF226B58, 7);
        formedBadge.textStyle(ts -> ts.textAlignHorizontal(Horizontal.RIGHT));
        root.addChild(formedBadge);

        // ---- Telemetry Dark Display Screen (x=7..171, y=26..80) ----
        TextElement lineParallel = text(Component.empty(), 12, 32, 154, 10, TEXT_LIGHT, 8);
        TextElement lineOccupancy = text(Component.empty(), 12, 43, 154, 9, 0xFF8DE4FF, 7);
        TextElement lineStatus = text(Component.empty(), 12, 68, 154, 9, TEXT_MUTED, 7);
        root.addChild(lineParallel);
        root.addChild(lineOccupancy);
        root.addChild(lineStatus);

        // ECO Parallelism Occupancy Bar inside recessed chevron track (x=13, y=55, w=152, h=8)
        UIElement parallelBar = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                CompoundTag st = liveState[0];
                long active = Math.max(0L, st.getLong("activeParallel"));
                long max = Math.max(1L, st.getInt("parallel"));
                double ratio = Math.clamp((double) active / (double) max, 0.0D, 1.0D);
                int fillW = active > 0L ? Math.max(3, (int) Math.round(getSizeWidth() * ratio)) : 0;
                if (fillW > 0) {
                    int x = (int) getPositionX();
                    int y = (int) getPositionY();
                    int h = (int) getSizeHeight();
                    int topColor = isMega ? 0xFFC07BFF : 0xFF4BE8AC;
                    int botColor = isMega ? 0xFF7D3AD9 : 0xFF209D71;
                    context.graphics.fillGradient(x, y, x + fillW, y + h, topColor, botColor);
                    // ECO diagonal highlight stripes across filled occupancy bar
                    int stripe = isMega ? 0x44FFFFFF : 0x44FFFFFF;
                    for (int sx = 2; sx < fillW - 2; sx += 6) {
                        context.graphics.fill(x + sx, y + 1, x + sx + 2, y + h - 1, stripe);
                    }
                }
            }
        };
        parallelBar.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(13).top(55).width(152).height(8));
        addTooltip(parallelBar, () -> buildParallelTooltip(tier, liveState[0]));
        root.addChild(parallelBar);

        // ---- Upgrade Module Bay ----
        TextElement moduleLabel = text(
            isMega
                ? Component.translatable("gui.neoecoae_compat.workstation.module_slots_dynamic", 0, 1)
                : Component.translatable("gui.neoecoae_compat.workstation.module_slots_label", tier.moduleSlots()),
            isMega ? 10 : 12, isMega ? 87 : 88, isMega ? 124 : 154, 9, TEXT_MUTED, 7
        );
        root.addChild(moduleLabel);

        TextElement moduleScrollLabel = null;
        final List<ItemSlot> megaSlots = new ArrayList<>(isMega ? MEGA_MODULE_VIEWPORT : 0);

        if (isMega) {
            moduleScrollLabel = text(Component.empty(), 134, 87, 34, 9, 0xFFC898FF, 7);
            moduleScrollLabel.textStyle(ts -> ts.textAlignHorizontal(Horizontal.RIGHT));
            root.addChild(moduleScrollLabel);

            DynamicModuleInventory dynInv = controller.getDynamicModuleInventory();
            // Client uses a plain 18-slot mirror so vanilla ContainerSetSlotPacket updates never collide with server-side compaction!
            IItemHandlerModifiable viewportHandler = isClient
                ? new ItemStackHandler(MEGA_MODULE_VIEWPORT) {
                    @Override public int getSlotLimit(int slot) { return 1; }
                }
                : new ViewportModuleHandler(dynInv, moduleRowOffset);

            // Dynamic slot backdrop + trailing '+' indicator + optional scrollbar (when visible > 18)
            UIElement moduleBayCanvas = new UIElement() {
                @Override
                public void drawBackgroundAdditional(GUIContext context) {
                    int visible = Math.max(1, liveState[0].getInt("moduleSlots"));
                    int installed = Math.max(0, visible - 1);
                    int totalRows = (visible + MEGA_MODULE_COLS - 1) / MEGA_MODULE_COLS;
                    int maxRowOff = Math.max(0, totalRows - MEGA_MODULE_VISIBLE_ROWS);
                    int rowOff = Math.clamp(moduleRowOffset[0], 0, maxRowOff);

                    int bx = (int) getPositionX();
                    int by = (int) getPositionY();
                    int gLeft = bx - 6;
                    int gTop = by - 84;

                    for (int viewIdx = 0; viewIdx < MEGA_MODULE_VIEWPORT; viewIdx++) {
                        int backingIdx = rowOff * MEGA_MODULE_COLS + viewIdx;
                        if (backingIdx >= visible) break;
                        int[] boxPos = megaSlotBoxOrigin(viewIdx, visible);
                        int sx = gLeft + boxPos[0];
                        int sy = gTop + boxPos[1];
                        boolean isPlusSlot = backingIdx == installed;
                        drawDynamicDarkSlot(context, sx, sy, accentArgb, isPlusSlot);
                    }

                    if (maxRowOff > 0) {
                        int trackX = gLeft + 169;
                        int trackY = gTop + 98;
                        int trackH = 38;
                        context.graphics.fill(trackX, trackY, trackX + 2, trackY + trackH, 0xFF282C3E);
                        int thumbH = Math.max(10, trackH * MEGA_MODULE_VISIBLE_ROWS / totalRows);
                        int thumbY = (int) Math.round((trackH - thumbH) * (double) rowOff / maxRowOff);
                        context.graphics.fill(trackX, trackY + thumbY, trackX + 2, trackY + thumbY + thumbH, accentArgb);
                    }
                }
            };
            moduleBayCanvas.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(6).top(84).width(166).height(56));
            moduleBayCanvas.addEventListener(UIEvents.MOUSE_WHEEL, e -> {
                int visible = Math.max(1, liveState[0].getInt("moduleSlots"));
                int totalRows = (visible + MEGA_MODULE_COLS - 1) / MEGA_MODULE_COLS;
                int maxRowOff = Math.max(0, totalRows - MEGA_MODULE_VISIBLE_ROWS);
                if (maxRowOff > 0 && e.deltaY != 0) {
                    int next = Math.clamp(moduleRowOffset[0] + (e.deltaY > 0 ? -1 : 1), 0, maxRowOff);
                    if (next != moduleRowOffset[0]) {
                        moduleRowOffset[0] = next;
                        moduleOffsetSync.setValue(next);
                        refreshMegaModuleSlots(megaSlots, visible, next);
                    }
                    e.stopImmediatePropagation();
                }
            });
            root.addChild(moduleBayCanvas);

            for (int i = 0; i < MEGA_MODULE_VIEWPORT; i++) {
                final int viewIdx = i;
                ItemSlot slot = new ItemSlot(new ItemHandlerSlot(viewportHandler, viewIdx) {
                    @Override
                    public int getMaxStackSize(ItemStack stack) { return 1; }

                    @Override
                    public boolean isActive() {
                        int visible = isClient
                            ? Math.max(1, liveState[0].getInt("moduleSlots"))
                            : dynInv.getSlots();
                        return moduleRowOffset[0] * MEGA_MODULE_COLS + viewIdx < visible;
                    }

                    @Override
                    public boolean mayPlace(ItemStack stack) {
                        if (!isActive() || stack.isEmpty() || !LargeWorkstationModule.isUpgradeCard(stack)) {
                            return false;
                        }
                        if (!isClient) {
                            return dynInv.isItemValid(moduleRowOffset[0] * MEGA_MODULE_COLS + viewIdx, stack);
                        }
                        return true;
                    }
                });
                slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
                slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(-10000).top(-10000).width(16).height(16).paddingAll(0));
                slot.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                    int visible = Math.max(1, liveState[0].getInt("moduleSlots"));
                    int backingIdx = moduleRowOffset[0] * MEGA_MODULE_COLS + viewIdx;
                    if (backingIdx < visible && viewportHandler.getStackInSlot(viewIdx).isEmpty()) {
                        e.hoverTooltips = new HoverTooltips(
                            List.of(
                                Component.translatable("gui.neoecoae.workstation.module_slot_empty").withStyle(ChatFormatting.GRAY),
                                Component.translatable("gui.neoecoae_compat.workstation.module_slot_dynamic_tip").withStyle(ChatFormatting.LIGHT_PURPLE)
                            ),
                            null, null, null
                        );
                    }
                });
                megaSlots.add(slot);
                root.addChild(slot);
            }
        } else {
            IItemHandlerModifiable modInv = controller.getModuleInventory();
            ItemSlot slot = new ItemSlot(new ItemHandlerSlot(modInv, 0) {
                @Override
                public int getMaxStackSize(ItemStack stack) { return 1; }
            });
            slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
            slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(81).top(101).width(16).height(16).paddingAll(0));
            slot.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
                if (modInv.getStackInSlot(0).isEmpty()) {
                    e.hoverTooltips = new HoverTooltips(
                        List.of(Component.translatable("gui.neoecoae.workstation.module_slot_empty").withStyle(ChatFormatting.GRAY)),
                        null, null, null
                    );
                }
            });
            root.addChild(slot);
        }

        // ---- Right Top: 3 Toggle Switches ----
        root.addChild(toggleSwitch(
            "gui.neoecoae_compat.workstation.btn_overclock", 179, 29, 59, 13,
            () -> liveState[0].getBoolean("overclocked"), accentArgb,
            controller::toggleOverclocked,
            () -> List.of(Component.translatable("gui.neoecoae_compat.workstation.btn_overclock_tip").withStyle(ChatFormatting.YELLOW))
        ));
        root.addChild(toggleSwitch(
            "gui.neoecoae_compat.workstation.btn_cooling", 179, 44, 59, 13,
            () -> liveState[0].getBoolean("activeCooling") || liveState[0].getBoolean("smartCooling"), 0xFF3AC4FF,
            controller::toggleActiveCooling,
            () -> List.of(Component.translatable("gui.neoecoae_compat.workstation.btn_cooling_tip").withStyle(ChatFormatting.AQUA))
        ));
        root.addChild(toggleSwitch(
            "gui.neoecoae_compat.workstation.btn_preheat", 179, 59, 59, 13,
            () -> liveState[0].getBoolean("preheating"), 0xFFFFA040,
            controller::togglePreheating,
            () -> List.of(Component.translatable("gui.neoecoae_compat.workstation.btn_preheat_tip").withStyle(ChatFormatting.GOLD))
        ));

        // ---- Right Mid: Live Thermometer + Energy Buffer Bar + Twin Fluid Gauges ----
        UIElement thermometer = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                CompoundTag st = liveState[0];
                double tempK = st.contains("tempK") ? st.getDouble("tempK") : LargeWorkstationThermal.MIN_TEMPERATURE;
                boolean overheated = st.getBoolean("overheated");
                double pct = Math.clamp(LargeWorkstationThermal.toPercent(tempK) / 100.0D, 0.0D, 1.0D);
                int fillH = Math.max(2, (int) Math.round(getSizeHeight() * pct));
                int x = (int) getPositionX();
                int bottom = (int) (getPositionY() + getSizeHeight());
                int w = (int) getSizeWidth();
                int topColor = (overheated || pct >= 0.85D) ? 0xFFFF5555 : (pct >= 0.55D ? 0xFFFFC845 : 0xFF4BE8AC);
                int botColor = (overheated || pct >= 0.85D) ? 0xFFB82525 : (pct >= 0.55D ? 0xFFD47A1E : 0xFF2896D8);
                context.graphics.fillGradient(x, bottom - fillH, x + w - 1, bottom, topColor, botColor);
            }
        };
        thermometer.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(179).top(80).width(6).height(44 + yOff));
        thermometer.addEventListener(UIEvents.HOVER_TOOLTIPS, e ->
            e.hoverTooltips = buildEcoTemperatureCard(liveState[0]));
        root.addChild(thermometer);

        UIElement energyBar = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                CompoundTag st = liveState[0];
                long stored = Math.max(0L, st.getLong("aeStored"));
                long max = Math.max(1L, st.getLong("aeMax"));
                boolean fePref = st.getBoolean("fePref");
                double ratio = Math.clamp((double) stored / (double) max, 0.0D, 1.0D);
                int fillH = stored > 0L ? Math.max(2, (int) Math.round(getSizeHeight() * ratio)) : 0;
                if (fillH > 0) {
                    int x = (int) getPositionX();
                    int bottom = (int) (getPositionY() + getSizeHeight());
                    int w = (int) getSizeWidth();
                    int topColor = fePref ? 0xFFFFD056 : (isMega ? 0xFFD08BFF : 0xFF66F2FF);
                    int botColor = fePref ? 0xFFD66A14 : (isMega ? 0xFF6F35D6 : 0xFF237AD8);
                    context.graphics.fillGradient(x, bottom - fillH, x + w - 1, bottom, topColor, botColor);
                }
            }
        };
        energyBar.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(191).top(80).width(6).height(44 + yOff));
        addTooltip(energyBar, () -> buildEnergyTooltip(tier, liveState[0]));
        root.addChild(energyBar);

        IFluidHandler displayFluids = controller.getDisplayFluidHandler();
        FluidSlot inputTank = new FluidSlot();
        inputTank.bind(displayFluids, 0);
        inputTank.setAllowClickFilled(false);
        inputTank.setAllowClickDrained(false);
        inputTank.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        inputTank.slotStyle(s -> s.fillDirection(FillDirection.DOWN_TO_UP));
        inputTank.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(202).top(79).width(16).height(46 + yOff));
        root.addChild(inputTank);

        FluidSlot outputTank = new FluidSlot();
        outputTank.bind(displayFluids, 1);
        outputTank.setAllowClickFilled(false);
        outputTank.setAllowClickDrained(false);
        outputTank.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        outputTank.slotStyle(s -> s.fillDirection(FillDirection.DOWN_TO_UP));
        outputTank.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(222).top(79).width(16).height(46 + yOff));
        root.addChild(outputTank);

        // ---- Bottom Right: ECO 3-Row Scrollable Task Queue (x=178, y=133, w=61, h=71) ----
        UIElement queueContainer = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                CompoundTag q = liveState[0].getCompound("queue");
                ListTag list = q.getList("tasks", Tag.TAG_COMPOUND);
                int total = q.getInt("total");
                int bx = (int) getPositionX();
                int by = (int) getPositionY();
                var font = Minecraft.getInstance().font;

                if (list.isEmpty()) {
                    String emptyStr = Component.translatable("gui.neoecoae_compat.workstation.queue_empty").getString();
                    float s = Math.min(0.8f, 50f / Math.max(1, font.width(emptyStr)));
                    context.pose.pushPose();
                    context.pose.translate(bx + (55 - font.width(emptyStr) * s) / 2.0f, by + 31, 0);
                    context.pose.scale(s, s, 1f);
                    context.graphics.drawString(font, emptyStr, 0, 0, 0xFF3E4258, false);
                    context.pose.popPose();
                } else {
                    var regs = player.level().registryAccess();
                    for (int i = 0; i < Math.min(QUEUE_ROWS, list.size()); i++) {
                        CompoundTag entry = list.getCompound(i);
                        int ry = by + i * 24;
                        boolean processed = entry.getBoolean("processed");
                        boolean awaiting = entry.getBoolean("awaitingModule");
                        boolean returning = entry.getBoolean("returning");
                        boolean current = entry.getBoolean("current");

                        // Status LED stripe on left of row
                        int led = awaiting ? 0xFFFF5555
                            : (returning ? 0xFFFF9840 : (processed || current ? 0xFF55FF55 : 0xFFFFD84A));
                        context.graphics.fill(bx + 2, ry + 3, bx + 4, ry + 20, led);

                        // Output item icon (or colored fluid/chemical emblem)
                        ItemStack iconStack = entry.contains("item", Tag.TAG_COMPOUND)
                            ? ItemStack.parseOptional(regs, entry.getCompound("item")) : ItemStack.EMPTY;
                        if (!iconStack.isEmpty()) {
                            context.graphics.renderItem(iconStack, bx + 6, ry + 3);
                        } else {
                            int badgeCol = entry.contains("fluid", Tag.TAG_COMPOUND) ? 0xFF44AAFF : 0xFFC07BFF;
                            context.graphics.fill(bx + 7, ry + 5, bx + 20, ry + 18, 0xFF282C3E);
                            context.graphics.fill(bx + 9, ry + 7, bx + 18, ry + 16, badgeCol);
                        }

                        // Compact count text (e.g. x2.1G)
                        String cnt = "×" + DisplayNumbers.compact(entry.getLong("count"));
                        float cs = Math.min(0.78f, 29f / Math.max(1, font.width(cnt)));
                        context.pose.pushPose();
                        context.pose.translate(bx + 24, ry + 7, 0);
                        context.pose.scale(cs, cs, 1f);
                        context.graphics.drawString(font, cnt, 0, 0, 0xFFF2F6FF, true);
                        context.pose.popPose();
                    }
                }

                // Scrollbar thumb on right track (x = bx + 57, y = by + 1..69, width = 2)
                int maxOff = Math.max(0, total - QUEUE_ROWS);
                int thumbH = maxOff == 0 ? 67 : Math.max(12, 67 * QUEUE_ROWS / Math.max(QUEUE_ROWS, total));
                int thumbY = maxOff == 0 ? 0 : (int) Math.round((67 - thumbH) * (double) Math.min(scrollOffset[0], maxOff) / maxOff);
                context.graphics.fill(bx + 58, by + 1 + thumbY, bx + 60, by + 1 + thumbY + thumbH,
                    maxOff > 0 ? accentArgb : 0xFF9EA4BC);
            }
        };
        queueContainer.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(178).top(133 + yOff).width(61).height(71));
        queueContainer.addEventListener(UIEvents.MOUSE_WHEEL, e -> {
            int total = liveState[0].getCompound("queue").getInt("total");
            int maxOff = Math.max(0, total - QUEUE_ROWS);
            if (maxOff > 0 && e.deltaY != 0) {
                int next = Math.clamp(scrollOffset[0] + (e.deltaY > 0 ? -1 : 1), 0, maxOff);
                if (next != scrollOffset[0]) {
                    scrollOffset[0] = next;
                    offsetSync.setValue(next);
                }
                e.stopImmediatePropagation();
            }
        });
        root.addChild(queueContainer);

        // Per-row click & tooltip hitboxes for the 3 task queue rows
        for (int rowIdx = 0; rowIdx < QUEUE_ROWS; rowIdx++) {
            final int idx = rowIdx;
            UIElement rowHit = new UIElement();
            rowHit.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(178).top(133 + yOff + idx * 24).width(55).height(23));
            rowHit.addEventListener(UIEvents.MOUSE_DOWN, e -> {
                if (e.button == 1) { // Right-click blocked task to return inputs to ME
                    ListTag list = liveState[0].getCompound("queue").getList("tasks", Tag.TAG_COMPOUND);
                    if (idx < list.size()) {
                        CompoundTag entry = list.getCompound(idx);
                        if (entry.getBoolean("returnable") && entry.hasUUID("id")) {
                            returnTaskRpc.send(entry.getUUID("id"));
                            e.stopImmediatePropagation();
                        }
                    }
                }
            });
            addTooltip(rowHit, () -> {
                CompoundTag q = liveState[0].getCompound("queue");
                ListTag list = q.getList("tasks", Tag.TAG_COMPOUND);
                if (idx >= list.size()) {
                    return List.of(
                        Component.translatable("gui.neoecoae_compat.workstation.queue_title", q.getInt("total"))
                            .withStyle(ChatFormatting.YELLOW),
                        Component.translatable("gui.neoecoae_compat.workstation.queue_empty_tip")
                            .withStyle(ChatFormatting.GRAY)
                    );
                }
                CompoundTag entry = list.getCompound(idx);
                List<Component> tip = new ArrayList<>();
                String name = entry.getString("name");
                tip.add(Component.literal(name.isEmpty() ? "?" : name).withStyle(ChatFormatting.WHITE));
                tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_count",
                    DisplayNumbers.grouped(entry.getLong("count"))).withStyle(ChatFormatting.AQUA));
                if (entry.getBoolean("awaitingModule")) {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.pause_module").withStyle(ChatFormatting.RED));
                } else if (entry.getBoolean("returning")) {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_returning").withStyle(ChatFormatting.GOLD));
                } else if (entry.getBoolean("processed")) {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_delivering").withStyle(ChatFormatting.GREEN));
                } else if (entry.getBoolean("current")) {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_running").withStyle(ChatFormatting.GREEN));
                } else {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_waiting").withStyle(ChatFormatting.YELLOW));
                }
                if (entry.getBoolean("returnable")) {
                    tip.add(Component.translatable("gui.neoecoae_compat.workstation.queue_return_hint").withStyle(ChatFormatting.GRAY));
                }
                return tip;
            });
            root.addChild(rowHit);
        }

        // ---- Bottom Left: Player Inventory ----
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int index = 9 + row * 9 + col;
                ItemSlot slot = new ItemSlot(new Slot(player.getInventory(), index, 0, 0));
                slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
                slot.slotStyle(s -> s.isPlayerSlot(true));
                int x = 8 + col * 18;
                int y = 132 + yOff + row * 18;
                slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(16).height(16).paddingAll(0));
                root.addChild(slot);
            }
        }
        for (int col = 0; col < 9; col++) {
            ItemSlot slot = new ItemSlot(new Slot(player.getInventory(), col, 0, 0));
            slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
            slot.slotStyle(s -> s.isPlayerSlot(true));
            int x = 8 + col * 18;
            int y = 190 + yOff;
            slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(16).height(16).paddingAll(0));
            root.addChild(slot);
        }

        // ---- Left External ECO Side Button Bar (Guide button always on top) ----
        List<UIElement> sideButtons = new ArrayList<>();
        if (ModList.get().isLoaded("guideme")) {
            sideButtons.add(GuideButton.create(player, isMega
                ? "neoecoae_compat:neoecoae_compat_intro/mega_workstation.md"
                : "neoecoae_compat:neoecoae_compat_intro/compact_workstation.md"));
        }
        sideButtons.add(sidePowerButton(controller, liveState));
        sideButtons.add(sideTempUnitButton());
        sideButtons.add(sideBuildOrReturnButton(controller, player, liveState));
        root.addChild(HostSideButtonBar.left(sideButtons.toArray(UIElement[]::new)));

        // ---- Sync listener ----
        final TextElement finalScrollLabel = moduleScrollLabel;
        Runnable refreshTexts = () -> {
            CompoundTag data = liveState[0];
            boolean formed = data.getBoolean("formed");
            boolean smartCooling = data.getBoolean("smartCooling");
            int parallel = data.getInt("parallel");
            long activeParallel = Math.max(0L, data.getLong("activeParallel"));
            int coolTier = data.getInt("coolTier");
            double tempK = data.contains("tempK") ? data.getDouble("tempK") : LargeWorkstationThermal.MIN_TEMPERATURE;
            int pause = data.getInt("pause");

            if (isMega) {
                int visibleSlots = Math.max(1, data.getInt("moduleSlots"));
                int installed = Math.max(0, data.getInt("installedModules"));
                int totalRows = (visibleSlots + MEGA_MODULE_COLS - 1) / MEGA_MODULE_COLS;
                int maxRowOff = Math.max(0, totalRows - MEGA_MODULE_VISIBLE_ROWS);
                int nextOff = Math.clamp(moduleRowOffset[0], 0, maxRowOff);
                // When installing a card pushes the trailing +1 slot past the bottom row, auto-scroll to keep +1 visible.
                if (installed > lastInstalledCount[0] && maxRowOff > 0
                    && installed >= (nextOff + MEGA_MODULE_VISIBLE_ROWS) * MEGA_MODULE_COLS) {
                    nextOff = maxRowOff;
                }
                lastInstalledCount[0] = installed;
                if (nextOff != moduleRowOffset[0]) {
                    moduleRowOffset[0] = nextOff;
                    if (isClient) {
                        moduleOffsetSync.setValue(nextOff);
                    }
                }
                moduleLabel.setText(Component.translatable(
                    "gui.neoecoae_compat.workstation.module_slots_dynamic",
                    installed,
                    visibleSlots
                ));
                if (finalScrollLabel != null) {
                    finalScrollLabel.setText(maxRowOff > 0
                        ? Component.literal((nextOff + 1) + "/" + (maxRowOff + 1))
                        : Component.empty());
                }
                refreshMegaModuleSlots(megaSlots, visibleSlots, nextOff);
            }

            formedBadge.setText(Component.translatable(formed
                ? "gui.neoecoae_compat.workstation.formed"
                : "gui.neoecoae_compat.workstation.unformed")
                .withStyle(formed ? ChatFormatting.DARK_GREEN : ChatFormatting.DARK_RED));

            lineParallel.setText(Component.translatable(
                "gui.neoecoae_compat.workstation.parallel_line",
                DisplayNumbers.grouped(parallel),
                String.format("%.1fx", tier.energyMultiplier())
            ));

            lineOccupancy.setText(Component.translatable(
                "gui.neoecoae_compat.workstation.occupancy_line",
                DisplayNumbers.compact(activeParallel),
                DisplayNumbers.compact(parallel)
            ));

            var unit = NEClientConfig.temperatureUnit();
            String coolBadge = smartCooling
                ? (coolTier == 0 ? "★" : "★" + tierTag(coolTier))
                : tierTag(coolTier);
            lineStatus.setText(Component.translatable(
                "gui.neoecoae_compat.workstation.status_line",
                unit.format(tempK, 0) + " " + coolBadge,
                pauseText(pause)
            ));
        };
        refreshTexts.run();

        stateSync.registerValueListener(tag -> {
            if (tag instanceof CompoundTag data) {
                liveState[0] = data;
                refreshTexts.run();
            }
        });
        root.addChild(stateSync);

        return ECOModularUI.create(root, player);
    }

    private static Button sidePowerButton(TieredWorkstationControllerBlockEntity controller, CompoundTag[] liveState) {
        Button button = HostSideButtonBar.createButton().noText();
        UIElement icon = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                WorkstationTextures.powerPriority(liveState[0].getBoolean("fePref")).draw(
                    context.graphics, context.mouseX, context.mouseY,
                    getPositionX(), getPositionY(), getSizeWidth(), getSizeHeight(), context.partialTick
                );
            }
        };
        icon.setAllowHitTest(false);
        icon.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(0).top(0).width(16).height(16));
        button.addChild(icon);
        button.setOnServerClick(e -> { if (e.button == 0) controller.togglePowerPriority(); });
        addTooltip(button, () -> List.of(
            Component.translatable("gui.neoecoae_compat.workstation.btn_power_prio").withStyle(ChatFormatting.GREEN),
            Component.translatable("gui.neoecoae_compat.workstation.btn_power_prio_tip").withStyle(ChatFormatting.GRAY)
        ));
        return button;
    }

    private static Button sideTempUnitButton() {
        Button button = HostSideButtonBar.createButton().noText();
        UIElement label = new UIElement() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                var font = Minecraft.getInstance().font;
                String symbol = NEClientConfig.temperatureUnit().symbol();
                float scale = Math.min(1f, 14f / Math.max(1, font.width(symbol)));
                context.pose.pushPose();
                context.pose.translate(
                    getPositionX() + (getSizeWidth() - font.width(symbol) * scale) / 2.0f,
                    getPositionY() + (getSizeHeight() - font.lineHeight * scale) / 2.0f + 1.0f,
                    0
                );
                context.pose.scale(scale, scale, 1);
                context.graphics.drawString(font, symbol, 0, 0, 0xFFF2F2F2, true);
                context.pose.popPose();
            }
        };
        label.setAllowHitTest(false);
        label.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(0).top(0).width(16).height(16));
        button.addChild(label);
        button.setOnClick(e -> { if (e.button == 0) NEClientConfig.cycleTemperatureUnit(); });
        addTooltip(button, () -> List.of(
            Component.translatable("gui.neoecoae.workstation.temperature_unit").withStyle(ChatFormatting.AQUA),
            Component.translatable("gui.neoecoae_compat.workstation.temp_unit_hint").withStyle(ChatFormatting.GRAY)
        ));
        return button;
    }

    private static Button sideBuildOrReturnButton(
        TieredWorkstationControllerBlockEntity controller,
        Player player,
        CompoundTag[] liveState
    ) {
        Button button = HostSideButtonBar.createButton().noText().addPostIcon(AETextures.icon(ECOIcon.CRAFT_HAMMER));
        button.setOnServerClick(e -> {
            if (e.button == 0 && player instanceof ServerPlayer sp) {
                if (controller.isFormed()) controller.returnBlockedInputs();
                else controller.autoBuild(sp);
            }
        });
        addTooltip(button, () -> List.of(
            Component.translatable(liveState[0].getBoolean("formed")
                ? "gui.neoecoae_compat.workstation.btn_return_inputs"
                : "gui.neoecoae_compat.workstation.btn_auto_build").withStyle(ChatFormatting.YELLOW),
            Component.translatable("gui.neoecoae_compat.workstation.btn_auto_build_tip").withStyle(ChatFormatting.GRAY)
        ));
        return button;
    }

    private static Button toggleSwitch(
        String langKey, int x, int y, int w, int h,
        BooleanSupplier active, int ledColor, Runnable onServerToggle,
        Supplier<List<Component>> tooltip
    ) {
        Button btn = new Button() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                int bx = (int) getPositionX();
                int by = (int) getPositionY();
                int bw = (int) getSizeWidth();
                int bh = (int) getSizeHeight();
                boolean on = active.getAsBoolean();
                boolean hover = isHover();
                int bg = on ? (hover ? 0xFF3E455C : 0xFF33394D) : (hover ? 0xFFB0B3C4 : 0xFF9EA2B6);
                int tl = on ? 0xFF1F2330 : 0xFFE6E8F2;
                int br = on ? 0xFF6B7290 : 0xFF5D6178;
                context.graphics.fill(bx, by, bx + bw, by + bh, bg);
                context.graphics.fill(bx, by, bx + bw, by + 1, tl);
                context.graphics.fill(bx, by, bx + 1, by + bh, tl);
                context.graphics.fill(bx, by + bh - 1, bx + bw, by + bh, br);
                context.graphics.fill(bx + bw - 1, by, bx + bw, by + bh, br);
                context.graphics.fill(bx + 3, by + 3, bx + 6, by + bh - 3, on ? ledColor : 0xFF5A5E72);
                var font = Minecraft.getInstance().font;
                String text = Component.translatable(langKey).getString();
                float scale = Math.min(0.85f, (bw - 12f) / Math.max(1, font.width(text)));
                context.pose.pushPose();
                context.pose.translate(bx + 9, by + (bh - font.lineHeight * scale) / 2.0f + 0.5f, 0);
                context.pose.scale(scale, scale, 1.0f);
                context.graphics.drawString(font, text, 0, 0, on ? 0xFFF2F6FF : 0xFF2C3042, false);
                context.pose.popPose();
            }
        }.noText();
        btn.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        btn.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY).hoverTexture(IGuiTexture.EMPTY).pressedTexture(IGuiTexture.EMPTY));
        btn.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(w).height(h));
        btn.setOnServerClick(e -> { if (e.button == 0) onServerToggle.run(); });
        addTooltip(btn, tooltip);
        return btn;
    }

    private static CompoundTag snapshot(TieredWorkstationControllerBlockEntity controller, int queueOffset) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("formed", controller.isFormed());
        tag.putBoolean("overclocked", controller.isOverclocked());
        tag.putBoolean("activeCooling", controller.isActiveCooling());
        tag.putBoolean("preheating", controller.isPreheating());
        tag.putBoolean("smartCooling", controller.hasSmartCoolingModule());
        tag.putBoolean("overheated", controller.isOverheated());
        tag.putBoolean("temperatureEnabled", controller.isTemperatureEnabled());
        tag.putInt("parallel", controller.getMaxBatchParallelism());
        tag.putLong("activeParallel", controller.getActiveParallelCrafts());
        tag.putLong("queuedParallel", controller.getQueuedParallelCrafts());
        tag.putInt("coolTier", controller.getCurrentCoolingTier());
        tag.putDouble("tempK", controller.getTemperatureKelvin());
        tag.putInt("recoveryTicks", controller.getRecoveryTicks());
        tag.putDouble("procHeat", controller.getProcessingHeatPerSecond());
        tag.putDouble("preheatRate", controller.getPreheatPerSecond());
        tag.putDouble("coolRate", controller.getCoolingPerSecond());
        tag.putDouble("natCoolRate", controller.getNaturalCoolingPerSecond());
        tag.putDouble("netTempRate", controller.getTemperatureChangePerSecond());
        tag.putDouble("energyMult", controller.getOverheatEnergyMultiplier());
        tag.putDouble("speedMult", LargeWorkstationThermal.speedMultiplier(controller.getTemperatureKelvin()));
        tag.putDouble("parallelShare", LargeWorkstationThermal.parallelCurve(controller.getTemperatureKelvin()));
        tag.putInt("batches", controller.getPendingBatchCount());
        tag.putInt("pause", controller.getLastPauseReason());
        var tank = controller.getActiveCoolantTank();
        tag.putLong("coolantMb", tank == null ? 0L : tank.getFluidAmount());
        tag.putLong("aeStored", (long) controller.getAECurrentPower());
        tag.putLong("aeMax", (long) controller.getAEMaxPower());
        tag.putLong("gridAeStored", (long) controller.getGridStoredAe());
        tag.putLong("gridAeMax", (long) controller.getGridMaxAe());
        tag.putLong("chargeRate", controller.getMaxBufferChargePerTick());
        tag.putBoolean("fluxAvail", controller.hasFluxStorageSupport());
        tag.putBoolean("fePref", controller.isFePreferred());
        tag.putInt("installedModules", controller.getInstalledModuleCount());
        tag.putInt("moduleSlots", controller.getDynamicModuleInventory().getSlots());
        tag.put("queue", controller.buildTasksSnapshot(queueOffset, QUEUE_ROWS));
        return tag;
    }

    private static int[] megaSlotBoxOrigin(int viewIdx, int visibleTotal) {
        if (visibleTotal <= MEGA_MODULE_COLS) {
            int startX = 89 - (visibleTotal * 18) / 2;
            return new int[] { startX + viewIdx * 18, 109 };
        }
        int row = viewIdx / MEGA_MODULE_COLS;
        int col = viewIdx % MEGA_MODULE_COLS;
        return new int[] { 7 + col * 18, 98 + row * 20 };
    }

    private static void refreshMegaModuleSlots(List<ItemSlot> megaSlots, int visibleTotal, int rowOffset) {
        for (int i = 0; i < megaSlots.size(); i++) {
            ItemSlot slot = megaSlots.get(i);
            int backingIdx = rowOffset * MEGA_MODULE_COLS + i;
            if (backingIdx < visibleTotal) {
                int[] box = megaSlotBoxOrigin(i, visibleTotal);
                int itemX = box[0] + 1;
                int itemY = box[1] + 1;
                slot.setDisplay(true);
                slot.layout(l -> l.left(itemX).top(itemY));
                slot.updateSlotPosition();
            } else {
                slot.setDisplay(false);
                slot.layout(l -> l.left(-10000).top(-10000));
                slot.updateSlotPosition();
            }
        }
    }

    private static void drawDynamicDarkSlot(GUIContext context, int x, int y, int accentArgb, boolean isPlusSlot) {
        int bg = isPlusSlot ? 0xFF282B3B : 0xFF2C3040;
        int tl = 0xFF12141E;
        int br = isPlusSlot ? 0xFF6A5894 : 0xFF565C76;
        context.graphics.fill(x, y, x + 18, y + 18, bg);
        context.graphics.fill(x, y, x + 17, y + 1, tl);
        context.graphics.fill(x, y, x + 1, y + 17, tl);
        context.graphics.fill(x + 1, y + 17, x + 18, y + 18, br);
        context.graphics.fill(x + 17, y + 1, x + 18, y + 18, br);
        // 4 subtle accent corner dots
        context.graphics.fill(x + 1, y + 1, x + 2, y + 2, accentArgb);
        context.graphics.fill(x + 16, y + 1, x + 17, y + 2, accentArgb);
        context.graphics.fill(x + 1, y + 16, x + 2, y + 17, accentArgb);
        context.graphics.fill(x + 16, y + 16, x + 17, y + 17, accentArgb);
        if (isPlusSlot) {
            int plusCol = 0x88C898FF;
            context.graphics.fill(x + 8, y + 5, x + 10, y + 13, plusCol);
            context.graphics.fill(x + 5, y + 8, x + 13, y + 10, plusCol);
        }
    }

    private static final class ViewportModuleHandler implements IItemHandlerModifiable {
        private final DynamicModuleInventory backing;
        private final int[] rowOffset;

        private ViewportModuleHandler(DynamicModuleInventory backing, int[] rowOffset) {
            this.backing = backing;
            this.rowOffset = rowOffset;
        }

        private int map(int viewSlot) {
            return Math.max(0, rowOffset[0]) * MEGA_MODULE_COLS + viewSlot;
        }

        @Override
        public int getSlots() {
            return MEGA_MODULE_VIEWPORT;
        }

        @Override
        @NotNull
        public ItemStack getStackInSlot(int slot) {
            return backing.getStackInSlot(map(slot));
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack) {
            backing.setStackInSlot(map(slot), stack);
        }

        @Override
        @NotNull
        public ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
            return backing.insertItem(map(slot), stack, simulate);
        }

        @Override
        @NotNull
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return backing.extractItem(map(slot), amount, simulate);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack) {
            return backing.isItemValid(map(slot), stack);
        }
    }

    private static String tierTag(int coolingTier) {
        return switch (coolingTier) {
            case 2 -> "T4";
            case 6 -> "T6";
            case 9 -> "T9";
            default -> "BASE";
        };
    }

    private static List<Component> buildParallelTooltip(WorkstationTier tier, CompoundTag st) {
        long active = Math.max(0L, st.getLong("activeParallel"));
        int max = Math.max(0, st.getInt("parallel"));
        int coolTier = st.getInt("coolTier");
        boolean tempEnabled = st.getBoolean("temperatureEnabled");
        double pct = max <= 0 ? 0.0D : Math.min(100.0D, active * 100.0D / max);

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.neoecoae_compat.workstation.parallel_bar_tip",
            DisplayNumbers.grouped(active), DisplayNumbers.grouped(max), String.format("%.1f%%", pct))
            .withStyle(ChatFormatting.AQUA));
        int batches = st.getInt("batches");
        long queued = Math.max(0L, st.getLong("queuedParallel"));
        if (batches > 0 && queued > 0L) {
            lines.add(Component.translatable("gui.neoecoae_compat.workstation.parallel_queued_line",
                batches, DisplayNumbers.grouped(queued))
                .withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("gui.neoecoae_compat.workstation.parallel_tiers_header")
            .withStyle(ChatFormatting.YELLOW));

        var unit = NEClientConfig.temperatureUnit();
        String t4Cond = tempEnabled ? "≥ " + unit.format(LargeWorkstationThermal.MIN_TEMPERATURE + 20.0D, 0) : "T4";
        String t6Cond = tempEnabled ? "≥ " + unit.format(LargeWorkstationThermal.MIN_TEMPERATURE + 50.0D, 0) : "T6";
        String t9Cond = tempEnabled ? "≥ " + unit.format(LargeWorkstationThermal.MIN_TEMPERATURE + 80.0D, 0) : "T9";

        lines.add(parallelTierRow(coolTier == 0, "gui.neoecoae_compat.workstation.parallel_tier_base",
            DisplayNumbers.grouped(tier.baseParallelism())));
        lines.add(parallelTierRow(coolTier == 2, "gui.neoecoae_compat.workstation.parallel_tier_stage",
            "T4", t4Cond, DisplayNumbers.grouped(tier.tier2Parallelism())));
        lines.add(parallelTierRow(coolTier == 6, "gui.neoecoae_compat.workstation.parallel_tier_stage",
            "T6", t6Cond, DisplayNumbers.grouped(tier.tier6Parallelism())));
        lines.add(parallelTierRow(coolTier == 9, "gui.neoecoae_compat.workstation.parallel_tier_stage",
            "T9", t9Cond, DisplayNumbers.grouped(tier.tier9Parallelism())));
        return lines;
    }

    private static Component parallelTierRow(boolean active, String key, Object... args) {
        String prefix = active ? "▶ " : "  ";
        return Component.literal(prefix)
            .append(Component.translatable(key, args))
            .withStyle(active ? ChatFormatting.GREEN : ChatFormatting.GRAY);
    }

    private static List<Component> buildEnergyTooltip(WorkstationTier tier, CompoundTag st) {
        long stored = Math.max(0L, st.getLong("aeStored"));
        long max = Math.max(1L, st.getLong("aeMax"));
        double pct = Math.min(100.0D, stored * 100.0D / max);
        long gridStored = Math.max(0L, st.getLong("gridAeStored"));
        long gridMax = Math.max(0L, st.getLong("gridAeMax"));
        long chargeRate = Math.max(0L, st.getLong("chargeRate"));
        boolean fePref = st.getBoolean("fePref");
        boolean fluxAvail = st.getBoolean("fluxAvail");

        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.neoecoae_compat.workstation.energy_bar_title")
            .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui.neoecoae_compat.workstation.energy_buffer_line",
            DisplayNumbers.compact(stored), DisplayNumbers.compact(max), String.format("%.1f%%", pct))
            .withStyle(ChatFormatting.AQUA));
        if (gridMax > 0L) {
            lines.add(Component.translatable("gui.neoecoae_compat.workstation.energy_grid_line",
                DisplayNumbers.compact(gridStored), DisplayNumbers.compact(gridMax))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        } else {
            lines.add(Component.translatable("gui.neoecoae_compat.workstation.energy_grid_offline")
                .withStyle(ChatFormatting.RED));
        }
        String prioKey = fePref
            ? (fluxAvail ? "gui.neoecoae_compat.workstation.energy_mode_fe_flux" : "gui.neoecoae_compat.workstation.energy_mode_fe")
            : "gui.neoecoae_compat.workstation.energy_mode_ae";
        lines.add(Component.translatable(prioKey).withStyle(ChatFormatting.GREEN));
        lines.add(Component.translatable("gui.neoecoae_compat.workstation.energy_meta_line",
            String.format("%.1fx", tier.energyMultiplier()), DisplayNumbers.compact(chargeRate))
            .withStyle(ChatFormatting.GRAY));
        return lines;
    }

    private static Component pauseText(int pause) {
        return switch (pause) {
            case 1 -> Component.translatable("gui.neoecoae_compat.workstation.pause_module");
            case 2 -> Component.translatable("gui.neoecoae_compat.workstation.pause_power");
            case 3 -> Component.translatable("gui.neoecoae_compat.workstation.pause_extra");
            case 4 -> Component.translatable("gui.neoecoae_compat.workstation.pause_cooling");
            case 5 -> Component.translatable("gui.neoecoae_compat.workstation.pause_output");
            default -> Component.translatable("gui.neoecoae_compat.workstation.pause_ok");
        };
    }

    private static HoverTooltips buildEcoTemperatureCard(CompoundTag state) {
        if (!state.getBoolean("temperatureEnabled")) {
            return CraftingListCard.hover(CraftingListCard.builder()
                .header(CraftingListCard.Glyph.THERMOMETER,
                    Component.translatable("gui.neoecoae.workstation.thermal"),
                    Component.translatable("gui.neoecoae.large_integrated_working_station.temperature_disabled"),
                    CraftingTooltipCard.MUTED)
                .text(Component.translatable("gui.neoecoae.workstation.thermal_disabled_hint"),
                    Component.empty(), CraftingTooltipCard.MUTED)
                .build());
        }
        var unit = NEClientConfig.temperatureUnit();
        double temperature = state.contains("tempK") ? state.getDouble("tempK") : LargeWorkstationThermal.MIN_TEMPERATURE;
        boolean overheated = state.getBoolean("overheated");
        int tierBand = LargeWorkstationOverclock.forTemperature(true, temperature).coolingTier();
        Component bandName = overheated
            ? Component.translatable("gui.neoecoae.workstation.status_overheated")
            : (tierBand == 0
                ? Component.translatable("gui.neoecoae.workstation.band_regular")
                : Component.translatable("gui.neoecoae.workstation.band", switch (tierBand) {
                    case 2 -> "T4"; case 6 -> "T6"; case 9 -> "T9"; default -> "T" + tierBand;
                }));
        long limit = overheated ? 0L : Math.max(0L, state.getInt("parallel"));

        var card = CraftingListCard.builder()
            .header(CraftingListCard.Glyph.THERMOMETER,
                Component.translatable("gui.neoecoae.workstation.temperature_setting"),
                bandName, overheated ? CraftingListCard.DANGER : CraftingTooltipCard.MUTED)
            .metrics(
                Component.translatable("gui.neoecoae.workstation.card.current_temperature"),
                Component.literal(unit.format(temperature, 2)),
                overheated ? CraftingListCard.DANGER : CraftingTooltipCard.ACCENT,
                Component.translatable("gui.neoecoae.workstation.card.current_parallel"),
                Component.literal(CraftingTooltipCard.group(limit)),
                CraftingTooltipCard.PRIMARY)
            .space(2)
            .row(null, CraftingTooltipCard.MUTED,
                Component.translatable("gui.neoecoae.workstation.card.net_change"),
                Component.translatable("gui.neoecoae.workstation.card.rate",
                    unit.formatSigned(state.getDouble("netTempRate"), 2), unit.symbol()),
                CraftingTooltipCard.PRIMARY);

        ecoRateRow(card, "processing", "+", state.getDouble("procHeat"), CraftingTooltipCard.WARN, true);
        ecoRateRow(card, "preheat", "+", state.getDouble("preheatRate"), CraftingTooltipCard.WARN, false);
        ecoRateRow(card, "cooling", "-", state.getDouble("coolRate"), CraftingTooltipCard.CYAN, true);
        ecoRateRow(card, "natural", "-", state.getDouble("natCoolRate"), CraftingTooltipCard.CYAN, false);

        double energyShare = state.contains("energyMult") ? state.getDouble("energyMult") : 1.0D;
        double speedShare = state.contains("speedMult") ? state.getDouble("speedMult") : 1.0D;
        double parallelShare = state.contains("parallelShare") ? state.getDouble("parallelShare") : 1.0D;
        if (!overheated && energyShare > 1.0D) {
            card.banner(CraftingListCard.Glyph.WARNING,
                Component.translatable("gui.neoecoae.workstation.status_overheat_penalty"),
                Component.translatable("gui.neoecoae.workstation.overheat_penalty_detail",
                    DisplayNumbers.decimal(energyShare, 2),
                    DisplayNumbers.decimal(speedShare * 100.0D, 0) + "%",
                    DisplayNumbers.decimal(parallelShare * 100.0D, 0) + "%"),
                CraftingTooltipCard.WARN, CraftingListCard.WARN_BACKGROUND);
        }
        if (LargeWorkstationThermal.mediumRules()) {
            card.row(null, CraftingTooltipCard.MUTED,
                Component.translatable("gui.neoecoae.workstation.card.overheat_range"),
                Component.translatable("gui.neoecoae.workstation.card.overheat_range_value",
                    unit.format(LargeWorkstationThermal.PENALTY_START_TEMPERATURE, 0),
                    unit.format(LargeWorkstationThermal.overheatTemperature(), 0)),
                CraftingTooltipCard.MUTED);
        }
        if (overheated) {
            int recoverySeconds = LargeWorkstationThermal.RECOVERY_TICKS / 20;
            card.banner(CraftingListCard.Glyph.WARNING,
                Component.translatable("gui.neoecoae.workstation.status_overheated"),
                Component.translatable("gui.neoecoae.workstation.recovery_progress",
                    DisplayNumbers.decimal(state.getInt("recoveryTicks") / 20.0D, 1), recoverySeconds),
                CraftingListCard.DANGER, CraftingListCard.DANGER_BACKGROUND);
        }
        return CraftingListCard.hover(card.build());
    }

    private static void ecoRateRow(CraftingListCard.Builder card, String key, String sign, double value, int color, boolean always) {
        if (!always && !(value > 0.0001D)) return;
        var unit = NEClientConfig.temperatureUnit();
        card.row(null, CraftingTooltipCard.MUTED,
            Component.translatable("gui.neoecoae.workstation.card." + key).withColor(CraftingTooltipCard.MUTED),
            Component.translatable("gui.neoecoae.workstation.card.rate_short",
                sign + unit.formatDifference(value, 2), unit.symbol()),
            color);
    }

    private static TextElement text(Component text, int x, int y, int width, int height, int color, int fontSize) {
        TextElement el = new TextElement();
        el.setText(text);
        el.textStyle(s -> s.textColor(color).fontSize(fontSize).textShadow(false));
        el.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
        return el;
    }

    private static void addTooltip(UIElement el, Supplier<List<Component>> lines) {
        el.addEventListener(UIEvents.HOVER_TOOLTIPS, e ->
            e.hoverTooltips = new HoverTooltips(lines.get(), null, null, null));
    }
}
