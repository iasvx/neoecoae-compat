package cn.lsnh.neoecocompat.workstation;

import appeng.api.stacks.AEFluidKey;
import appeng.api.stacks.GenericStack;
import cn.dancingsnow.neoecoae.grid.crafting.display.format.DisplayNumbers;
import cn.dancingsnow.neoecoae.gui.common.AE2TextField;
import cn.dancingsnow.neoecoae.gui.common.ECOModularUI;
import cn.dancingsnow.neoecoae.gui.common.FluidHatchInterfaceConfig;
import cn.dancingsnow.neoecoae.gui.common.GuideButton;
import cn.dancingsnow.neoecoae.gui.common.HostSideButtonBar;
import cn.dancingsnow.neoecoae.integration.ae2.keyreuse.ECOKeyFactory;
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
import com.lowdragmc.lowdraglib2.gui.ui.elements.BindableValue;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.FluidSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.TextElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.HoverTooltips;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * ECO-styled 176x168 ModularUI for Compact & Mega Coolant Input Hatch
 * (Network Pull Card + JEI/EMI ghost fluid drag + adjustable stock target mB)
 * and Coolant Output Hatch (AE2 Overflow Destruction Card + Overflow/Complete Void toggle).
 */
public final class TieredHatchUI {
    private static final int WIDTH = 176;
    private static final int HEIGHT = 168;
    private static final ResourceLocation INPUT_ATLAS = NeoEcoCompat.id("textures/gui/tiered_hatch_gui.png");
    private static final ResourceLocation OUTPUT_ATLAS = NeoEcoCompat.id("textures/gui/tiered_output_hatch_gui.png");
    private static final int TEXT_DARK = 0xFF303448;
    private static final long MB_PER_BUCKET = 1_000L;

    private TieredHatchUI() {}

    public static ModularUI createInputHatchUI(TieredWorkstationInputHatchBlockEntity hatch, Player player) {
        UIElement root = basePanel(INPUT_ATLAS, hatch.getBlockState().getBlock().getDescriptionId(), player);

        // Tank (left)
        FluidSlot tankSlot = new FluidSlot();
        tankSlot.bind(hatch.tank, 0);
        tankSlot.setAllowClickFilled(true);
        tankSlot.setAllowClickDrained(true);
        tankSlot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        tankSlot.slotStyle(s -> s.fillDirection(FillDirection.DOWN_TO_UP));
        tankSlot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(15).top(26).width(22).height(50));
        root.addChild(tankSlot);

        // Top-right: Network Pull Card slot (148, 31)
        addUpgradeSlot(root, hatch.getUpgradeInventory(), 148, 31, "gui.neoecoae_compat.hatch.pull_card_empty");

        // Bottom-right: JEI/EMI Phantom Marked Coolant Filter Slot (148, 53)
        MarkedCoolantSlot filterSlot = new MarkedCoolantSlot(hatch, player);
        filterSlot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(148).top(53).width(16).height(16));
        root.addChild(filterSlot);

        long maxBuckets = Math.max(1L, hatch.tank.getCapacity() / MB_PER_BUCKET);

        // RPCs for adjusting target stock amount (stored in mB, edited in B)
        RPCEmitter setTargetRpc = root.addRPCEvent(RPCEventBuilder.simple(Long.class, amountMb -> {
            if (amountMb != null && !hatch.isRemoved()) {
                hatch.setTargetAmount(amountMb);
            }
        }));
        RPCEmitter adjustTargetRpc = root.addRPCEvent(RPCEventBuilder.simple(Long.class, deltaMb -> {
            if (deltaMb != null && !hatch.isRemoved()) {
                hatch.setTargetAmount(hatch.getTargetAmount() + deltaMb);
            }
        }));

        // Synced status state
        final CompoundTag[] live = { inputSnapshot(hatch) };
        BindableValue<Tag> sync = new BindableValue<>(live[0]);
        sync.setDisplay(false);
        sync.bind(DataBindingBuilder.tagS2C(() -> inputSnapshot(hatch)).build());

        TextElement statusLine = label(Component.empty(), 47, 28, 88, 9, TEXT_DARK, 7);
        TextElement stockLabel = label(Component.empty(), 47, 38, 88, 9, 0xFF285888, 7);
        root.addChild(statusLine);
        root.addChild(stockLabel);

        // Numeric stock input field (unified unit: B) + unit label + quick - / + buttons
        AE2TextField amountField = new AE2TextField();
        amountField.setNumbersOnlyLong(0L, maxBuckets);
        amountField.setText(Long.toString(hatch.getTargetAmount() / MB_PER_BUCKET), false);
        amountField.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(47).top(49).width(48).height(13));
        amountField.setTextResponder(str -> {
            try {
                long parsedBuckets = Long.parseLong(str.trim());
                long clampedBuckets = Math.clamp(parsedBuckets, 0L, maxBuckets);
                setTargetRpc.send(clampedBuckets * MB_PER_BUCKET);
            } catch (NumberFormatException ignored) {}
        });
        amountField.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> e.hoverTooltips = new HoverTooltips(List.of(
            Component.translatable("gui.neoecoae_compat.hatch.stock_input_tip",
                DisplayNumbers.grouped(maxBuckets)).withStyle(ChatFormatting.AQUA)
        ), null, null, null));
        root.addChild(amountField);

        TextElement unitLabel = label(Component.literal("B"), 97, 52, 9, 9, TEXT_DARK, 7);
        root.addChild(unitLabel);

        // Click: ±1 B | Shift: ±64 B | Ctrl: ±512 B
        Button minusBtn = stepButton("-", 107, 49, 13, 13, () -> {
            long stepMb = Screen.hasControlDown() ? 512L * MB_PER_BUCKET
                : (Screen.hasShiftDown() ? 64L * MB_PER_BUCKET : MB_PER_BUCKET);
            adjustTargetRpc.send(-stepMb);
        }, "gui.neoecoae_compat.hatch.stock_step_tip");
        Button plusBtn = stepButton("+", 122, 49, 13, 13, () -> {
            long stepMb = Screen.hasControlDown() ? 512L * MB_PER_BUCKET
                : (Screen.hasShiftDown() ? 64L * MB_PER_BUCKET : MB_PER_BUCKET);
            adjustTargetRpc.send(stepMb);
        }, "gui.neoecoae_compat.hatch.stock_step_tip");
        root.addChild(minusBtn);
        root.addChild(plusBtn);

        TextElement hintLine = label(Component.translatable("gui.neoecoae_compat.hatch.jei_drag_short"), 47, 65, 88, 9, 0xFF4F546A, 6);
        root.addChild(hintLine);

        Runnable refresh = () -> {
            CompoundTag st = live[0];
            boolean hasCard = st.getBoolean("hasCard");
            boolean online = st.getBoolean("online");
            boolean smartManaged = st.getBoolean("smartManaged");
            long targetBuckets = st.getLong("targetAmount") / MB_PER_BUCKET;
            if (smartManaged) {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.pull_smart_managed")
                    .withStyle(ChatFormatting.DARK_AQUA));
            } else if (!hasCard) {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.pull_no_card"));
            } else if (!online) {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.pull_offline")
                    .withStyle(ChatFormatting.DARK_RED));
            } else {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.pull_active")
                    .withStyle(ChatFormatting.DARK_GREEN));
            }
            stockLabel.setText(Component.translatable(
                smartManaged ? "gui.neoecoae_compat.hatch.stock_line_smart" : "gui.neoecoae_compat.hatch.stock_line",
                DisplayNumbers.grouped(targetBuckets)));
            if (!amountField.isFocused()) {
                amountField.setText(Long.toString(targetBuckets), false);
            }
        };
        refresh.run();
        sync.registerValueListener(t -> {
            if (t instanceof CompoundTag data) {
                live[0] = data;
                refresh.run();
            }
        });
        root.addChild(sync);

        return ECOModularUI.create(root, player);
    }

    public static ModularUI createOutputHatchUI(TieredWorkstationOutputHatchBlockEntity hatch, Player player) {
        UIElement root = basePanel(OUTPUT_ATLAS, hatch.getBlockState().getBlock().getDescriptionId(), player);

        // Tank (left, drain-only)
        FluidSlot tankSlot = new FluidSlot();
        tankSlot.bind(hatch.tank, 0);
        tankSlot.setAllowClickFilled(false);
        tankSlot.setAllowClickDrained(true);
        tankSlot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        tankSlot.slotStyle(s -> s.fillDirection(FillDirection.DOWN_TO_UP));
        tankSlot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(15).top(26).width(22).height(50));
        root.addChild(tankSlot);

        // Centered single slot on right panel: AE2 Overflow Destruction Card (148, 43) — no unused empty slot!
        addUpgradeSlot(root, hatch.getUpgradeInventory(), 148, 43, "gui.neoecoae_compat.hatch.void_card_empty");

        // Synced status state
        final CompoundTag[] live = { outputSnapshot(hatch) };
        BindableValue<Tag> sync = new BindableValue<>(live[0]);
        sync.setDisplay(false);
        sync.bind(DataBindingBuilder.tagS2C(() -> outputSnapshot(hatch)).build());

        TextElement statusLine = label(Component.empty(), 48, 29, 86, 10, TEXT_DARK, 7);
        TextElement modeDesc = label(Component.empty(), 48, 41, 86, 10, 0xFF5A4E6E, 7);
        root.addChild(statusLine);
        root.addChild(modeDesc);

        Button modeBtn = hatchButton(
            () -> live[0].getBoolean("completeVoid")
                ? Component.translatable("gui.neoecoae_compat.hatch.mode_complete")
                : Component.translatable("gui.neoecoae_compat.hatch.mode_overflow"),
            48, 56, 86, 16,
            () -> live[0].getBoolean("hasCard"),
            0xFFFF7A45,
            hatch::toggleVoidMode,
            () -> List.of(
                Component.translatable("gui.neoecoae_compat.hatch.void_mode_tip_1").withStyle(ChatFormatting.GOLD),
                Component.translatable("gui.neoecoae_compat.hatch.void_mode_tip_2").withStyle(ChatFormatting.GRAY)
            )
        );
        root.addChild(modeBtn);

        Runnable refresh = () -> {
            CompoundTag st = live[0];
            boolean hasCard = st.getBoolean("hasCard");
            boolean complete = st.getBoolean("completeVoid");
            if (!hasCard) {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.void_no_card"));
                modeDesc.setText(Component.translatable("gui.neoecoae_compat.hatch.void_standby"));
            } else {
                statusLine.setText(Component.translatable("gui.neoecoae_compat.hatch.void_active")
                    .withStyle(ChatFormatting.DARK_GREEN));
                modeDesc.setText(Component.translatable(complete
                    ? "gui.neoecoae_compat.hatch.mode_complete_desc"
                    : "gui.neoecoae_compat.hatch.mode_overflow_desc"));
            }
        };
        refresh.run();
        sync.registerValueListener(t -> {
            if (t instanceof CompoundTag data) {
                live[0] = data;
                refresh.run();
            }
        });
        root.addChild(sync);

        return ECOModularUI.create(root, player);
    }

    /** Phantom fluid filter slot supporting JEI/EMI drag-and-drop AND bucket/container clicks. */
    private static final class MarkedCoolantSlot extends FluidSlot {
        private final TieredWorkstationInputHatchBlockEntity hatch;
        private final RPCEmitter clickRpc;

        MarkedCoolantSlot(TieredWorkstationInputHatchBlockEntity hatch, Player player) {
            this.hatch = hatch;
            setAllowClickFilled(false);
            setAllowClickDrained(false);
            amountLabel.setDisplay(false);
            style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
            bind(DataBindingBuilder.fluidStack(hatch::getMarkedCoolant, fluid -> {
                if (!hatch.isRemoved()) {
                    hatch.setMarkedCoolant(fluid);
                }
            }).build());
            clickRpc = addRPCEvent(RPCEventBuilder.simple(Integer.class, button -> {
                if (hatch.isRemoved() || button == null || button < 0 || button > 1) return;
                ItemStack carried = player.containerMenu != null ? player.containerMenu.getCarried() : ItemStack.EMPTY;
                if (carried.isEmpty() && button == 0) {
                    hatch.setMarkedCoolant(FluidStack.EMPTY);
                    return;
                }
                FluidStack marked = hatch.getMarkedCoolant();
                GenericStack current = marked.isEmpty() ? null : new GenericStack(ECOKeyFactory.fluid(marked), 1000L);
                GenericStack updated = FluidHatchInterfaceConfig.click(current, carried, button);
                if (updated == null) {
                    hatch.setMarkedCoolant(FluidStack.EMPTY);
                } else if (updated.what() instanceof AEFluidKey fk) {
                    hatch.setMarkedCoolant(fk.toStack(1));
                }
            }));
            if (player.level().isClientSide) {
                xeiPhantom();
            }
        }

        @Override
        public List<Component> getFullTooltipTexts(boolean withFluidName) {
            List<Component> lines = new ArrayList<>();
            FluidStack fluid = getValue();
            if (!fluid.isEmpty()) {
                lines.add(fluid.getHoverName().copy().withStyle(ChatFormatting.AQUA));
            } else {
                lines.add(Component.translatable("gui.neoecoae_compat.hatch.marked_auto").withStyle(ChatFormatting.YELLOW));
            }
            lines.add(Component.translatable("gui.neoecoae.fluid_input_hatch.filter_hint").withStyle(ChatFormatting.GRAY));
            return lines;
        }

        @Override
        protected void onMouseDown(UIEvent event) {
            event.hasHandler = true;
            event.stopImmediatePropagation();
            if (event.button == 0 || event.button == 1) {
                clickRpc.send(event.button);
            }
        }
    }

    private static UIElement basePanel(ResourceLocation atlas, String titleKey, Player player) {
        UIElement root = new UIElement();
        root.layout(l -> l.width(WIDTH).height(HEIGHT).paddingAll(0));
        root.setOverflowVisible(true);
        root.style(s -> s.backgroundTexture(SpriteTexture.of(atlas).setSprite(0, 0, WIDTH, HEIGHT)));
        root.addChild(label(Component.translatable(titleKey), 8, 7, 160, 10, TEXT_DARK, 8));
        if (ModList.get().isLoaded("guideme")) {
            root.addChild(HostSideButtonBar.left(
                GuideButton.create(player, "neoecoae_compat:neoecoae_compat_intro/cooling_hatches.md")
            ));
        }

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                int index = 9 + row * 9 + col;
                ItemSlot slot = new ItemSlot(new Slot(player.getInventory(), index, 0, 0));
                slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
                slot.slotStyle(s -> s.isPlayerSlot(true));
                int x = 8 + col * 18;
                int y = 86 + row * 18;
                slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(16).height(16).paddingAll(0));
                root.addChild(slot);
            }
        }
        for (int col = 0; col < 9; col++) {
            ItemSlot slot = new ItemSlot(new Slot(player.getInventory(), col, 0, 0));
            slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
            slot.slotStyle(s -> s.isPlayerSlot(true));
            int x = 8 + col * 18;
            int y = 144;
            slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(16).height(16).paddingAll(0));
            root.addChild(slot);
        }
        return root;
    }

    private static void addUpgradeSlot(UIElement root, IItemHandlerModifiable inv, int x, int y, String emptyTipKey) {
        ItemSlot slot = new ItemSlot(new ItemHandlerSlot(inv, 0) {
            @Override
            public int getMaxStackSize(ItemStack stack) { return 1; }
        });
        slot.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        slot.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(16).height(16).paddingAll(0));
        slot.addEventListener(UIEvents.HOVER_TOOLTIPS, e -> {
            if (inv.getStackInSlot(0).isEmpty()) {
                e.hoverTooltips = new HoverTooltips(
                    List.of(Component.translatable(emptyTipKey).withStyle(ChatFormatting.GRAY)),
                    null, null, null
                );
            }
        });
        root.addChild(slot);
    }

    private static Button stepButton(String symbol, int x, int y, int w, int h, Runnable onClientClick, String tipKey) {
        Button btn = new Button() {
            @Override
            public void drawBackgroundAdditional(GUIContext context) {
                int bx = (int) getPositionX();
                int by = (int) getPositionY();
                int bw = (int) getSizeWidth();
                int bh = (int) getSizeHeight();
                boolean hover = isHover();
                int bg = hover ? 0xFFB0B3C4 : 0xFF9EA2B6;
                context.graphics.fill(bx, by, bx + bw, by + bh, bg);
                context.graphics.fill(bx, by, bx + bw, by + 1, 0xFFE6E8F2);
                context.graphics.fill(bx, by, bx + 1, by + bh, 0xFFE6E8F2);
                context.graphics.fill(bx, by + bh - 1, bx + bw, by + bh, 0xFF5D6178);
                context.graphics.fill(bx + bw - 1, by, bx + bw, by + bh, 0xFF5D6178);
                var font = Minecraft.getInstance().font;
                context.graphics.drawString(font, symbol, bx + (bw - font.width(symbol)) / 2, by + (bh - font.lineHeight) / 2 + 1, 0xFF282C3E, false);
            }
        }.noText();
        btn.style(s -> s.backgroundTexture(IGuiTexture.EMPTY));
        btn.buttonStyle(s -> s.baseTexture(IGuiTexture.EMPTY).hoverTexture(IGuiTexture.EMPTY).pressedTexture(IGuiTexture.EMPTY));
        btn.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(w).height(h));
        btn.setOnClick(e -> { if (e.button == 0) onClientClick.run(); });
        btn.addEventListener(UIEvents.HOVER_TOOLTIPS, e ->
            e.hoverTooltips = new HoverTooltips(List.of(Component.translatable(tipKey).withStyle(ChatFormatting.GRAY)), null, null, null));
        return btn;
    }

    private static Button hatchButton(
        Supplier<Component> labelSupplier,
        int x, int y, int w, int h,
        BooleanSupplier active,
        int ledColor,
        Runnable onServerClick,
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
                String text = labelSupplier.get().getString();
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
        btn.setOnServerClick(e -> { if (e.button == 0) onServerClick.run(); });
        btn.addEventListener(UIEvents.HOVER_TOOLTIPS, e ->
            e.hoverTooltips = new HoverTooltips(tooltip.get(), null, null, null));
        return btn;
    }

    private static CompoundTag inputSnapshot(TieredWorkstationInputHatchBlockEntity hatch) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hasCard", hatch.hasNetworkPullCard());
        tag.putBoolean("online", hatch.isNetworkOnline());
        tag.putBoolean("smartManaged", hatch.isControlledBySmartCooling());
        tag.putLong("targetAmount", hatch.getTargetAmount());
        return tag;
    }

    private static CompoundTag outputSnapshot(TieredWorkstationOutputHatchBlockEntity hatch) {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("hasCard", hatch.hasVoidCard());
        tag.putBoolean("completeVoid", hatch.getVoidMode() == TieredWorkstationOutputHatchBlockEntity.VoidMode.COMPLETE);
        return tag;
    }

    private static TextElement label(Component text, int x, int y, int width, int height, int color, int fontSize) {
        TextElement el = new TextElement();
        el.setText(text);
        el.textStyle(s -> s.textColor(color).fontSize(fontSize).textShadow(false));
        el.layout(l -> l.positionType(TaffyPosition.ABSOLUTE).left(x).top(y).width(width).height(height));
        return el;
    }
}
