package cn.lsnh.neoecocompat.workstation;

import appeng.api.upgrades.Upgrades;
import appeng.client.Point;
import appeng.client.gui.Icon;
import appeng.client.gui.implementations.PatternProviderScreen;
import appeng.client.gui.style.Blitter;
import appeng.client.gui.style.ScreenStyle;
import appeng.client.gui.widgets.Scrollbar;
import appeng.client.gui.widgets.UpgradesPanel;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.AppEngSlot;
import cn.dancingsnow.neoecoae.gui.workstation.WorkstationPatternScroll;
import cn.lsnh.neoecocompat.mixin.SlotPositionAccessor;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

import java.util.List;

/**
 * Smooth-scrolling AE2 pattern bus screen matching NeoECOAE's LargeIntegratedWorkingStationPatternProviderScreen.
 * Supports Compact (up to 63 slots, 4 capacity cards) and Mega (up to 270 slots, 8 capacity cards).
 */
public class TieredWorkstationInterfaceScreen extends PatternProviderScreen<TieredWorkstationInterfaceMenu> {
    private static final int PATTERN_LEFT = 7;
    private static final int PATTERN_TOP = 22;
    private static final int PATTERN_WIDTH = 162;

    private static final Blitter LOCKED_PATTERN = Icon.LOCKED.getBlitter().blending(true).opacity(0.35F);
    private static final Blitter PATTERN_ROW_BG = Blitter
        .texture("guis/large_integrated_working_station_interface.png", 256, 256)
        .src(7, 178, PATTERN_WIDTH, WorkstationPatternScroll.ROW_HEIGHT);

    private final WorkstationPatternScroll patternScroll = new WorkstationPatternScroll();
    private final Scrollbar patternScrollbar;
    private long lastScrollFrame;
    private boolean scrollbarDragging;
    private double scrollbarGrabOffset;

    public TieredWorkstationInterfaceScreen(
        TieredWorkstationInterfaceMenu menu,
        Inventory playerInventory,
        Component title,
        ScreenStyle style
    ) {
        super(menu, playerInventory, title, style);
        patternScroll.setSlotCount(menu.getPatternSlotCount());
        this.patternScrollbar = new PatternScrollbar();
        this.patternScrollbar.setCaptureMouseWheel(false);
        this.patternScrollbar.setRange(0, (int) patternScroll.maximum(), WorkstationPatternScroll.ROW_HEIGHT);
        widgets.add("patternScrollbar", patternScrollbar);
        try {
            widgets.add("upgrades", new UpgradesPanel(
                menu.getSlots(SlotSemantics.UPGRADE),
                () -> Upgrades.getTooltipLinesForMachine(menu.getCapacityUpgrades().getUpgradableItem())
            ));
        } catch (IllegalStateException existingPanel) {
            if (!"Duplicate id: upgrades".equals(existingPanel.getMessage())) {
                throw existingPanel;
            }
        }
    }

    @Override
    protected void init() {
        super.init();
        lastScrollFrame = System.nanoTime();
        updatePatternSlots();
    }

    @Override
    protected void updateBeforeRender() {
        super.updateBeforeRender();
        long now = System.nanoTime();
        if (lastScrollFrame != 0) {
            patternScroll.advance((now - lastScrollFrame) / 1_000_000_000.0D);
        }
        lastScrollFrame = now;
        patternScrollbar.setCurrentScroll((int) Math.round(patternScroll.offset()));
        updatePatternSlots();
        hideSmartDoublingWidget("eap$SmartDoublingToggle");
        hideSmartDoublingWidget("eap$PerProviderLimitInput");
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        var bounds = patternScrollbar.getBounds();
        double thumbTop = topPos + bounds.getY() + scrollbarThumbOffset();
        if (button == 0 && patternScroll.maximum() > 0
            && mouseX >= leftPos + bounds.getX()
            && mouseX < leftPos + bounds.getX() + bounds.getWidth()
            && mouseY >= thumbTop && mouseY < thumbTop + Scrollbar.SMALL.handleHeight()) {
            scrollbarDragging = true;
            scrollbarGrabOffset = mouseY - thumbTop;
            patternScroll.stop();
            return true;
        }
        if (overPatterns(mouseX, mouseY)) {
            patternScroll.stop();
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (scrollbarDragging && button == 0) {
            var bounds = patternScrollbar.getBounds();
            double travel = bounds.getHeight() - Scrollbar.SMALL.handleHeight();
            if (travel > 0 && patternScroll.maximum() > 0) {
                patternScroll.jumpTo((mouseY - topPos - bounds.getY() - scrollbarGrabOffset)
                    / travel * patternScroll.maximum());
                patternScrollbar.setCurrentScroll((int) Math.round(patternScroll.offset()));
                updatePatternSlots();
            }
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            scrollbarDragging = false;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        if (deltaY != 0 && overPatterns(mouseX, mouseY) && patternScroll.maximum() > 0) {
            patternScroll.scrollBy(-deltaY * WorkstationPatternScroll.ROW_HEIGHT);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
    }

    private boolean overPatterns(double mouseX, double mouseY) {
        double x = mouseX - leftPos - PATTERN_LEFT;
        double y = mouseY - topPos - PATTERN_TOP;
        return x >= 1 && x < PATTERN_WIDTH - 1 && y >= 1 && y < WorkstationPatternScroll.VIEWPORT_HEIGHT - 1;
    }

    private double scrollbarThumbOffset() {
        return patternScroll.maximum() == 0 ? 0.0D
            : patternScroll.offset() / patternScroll.maximum()
            * (patternScrollbar.getBounds().getHeight() - Scrollbar.SMALL.handleHeight());
    }

    private double fractionalOffset() {
        return patternScroll.offset() - Math.floor(patternScroll.offset());
    }

    private boolean needsPatternClipping(Slot slot) {
        double top = slot.y - fractionalOffset() - 1;
        return top < PATTERN_TOP || top + 18 > PATTERN_TOP + WorkstationPatternScroll.VIEWPORT_HEIGHT;
    }

    private void clipPatterns(GuiGraphics graphics) {
        graphics.enableScissor(
            leftPos + PATTERN_LEFT + 1,
            topPos + PATTERN_TOP + 1,
            leftPos + PATTERN_LEFT + PATTERN_WIDTH - 1,
            topPos + PATTERN_TOP + WorkstationPatternScroll.VIEWPORT_HEIGHT - 1
        );
    }

    private void updatePatternSlots() {
        int visibleSlotCount = menu.getPatternSlotCount();
        patternScroll.setSlotCount(visibleSlotCount);
        patternScrollbar.setRange(0, (int) patternScroll.maximum(), WorkstationPatternScroll.ROW_HEIGHT);
        List<Slot> slots = menu.getSlots(SlotSemantics.ENCODED_PATTERN);
        int pixels = (int) Math.floor(patternScroll.offset());
        for (int index = 0; index < slots.size(); index++) {
            Slot slot = slots.get(index);
            boolean visible = index < visibleSlotCount && patternScroll.isVisible(index);
            if (slot instanceof AppEngSlot aeSlot) {
                aeSlot.setActive(visible);
            }
            SlotPositionAccessor pos = (SlotPositionAccessor) slot;
            pos.neoecoaeCompat$setX(visible ? PATTERN_LEFT + 1 + (index % WorkstationPatternScroll.COLUMNS) * 18 : -9999);
            pos.neoecoaeCompat$setY(visible ? PATTERN_TOP + 1 + (index / WorkstationPatternScroll.COLUMNS) * 18 - pixels : -9999);
        }
    }

    @Override
    public void drawBG(GuiGraphics graphics, int offsetX, int offsetY, int mouseX, int mouseY, float partialTicks) {
        super.drawBG(graphics, offsetX, offsetY, mouseX, mouseY, partialTicks);
        clipPatterns(graphics);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(offsetX, offsetY - fractionalOffset(), 0);
            int pixels = (int) Math.floor(patternScroll.offset());
            int activeRows = (menu.getPatternSlotCount() + WorkstationPatternScroll.COLUMNS - 1) / WorkstationPatternScroll.COLUMNS;
            int rowsToDraw = Math.max(WorkstationPatternScroll.VISIBLE_ROWS, activeRows);
            for (int row = 0; row < rowsToDraw; row++) {
                int rowTop = PATTERN_TOP + row * WorkstationPatternScroll.ROW_HEIGHT - pixels;
                if (rowTop + WorkstationPatternScroll.ROW_HEIGHT < PATTERN_TOP - 1
                    || rowTop > PATTERN_TOP + WorkstationPatternScroll.VIEWPORT_HEIGHT + 1) {
                    continue;
                }
                PATTERN_ROW_BG.dest(PATTERN_LEFT, rowTop).blit(graphics);
                if (row >= activeRows) {
                    for (int column = 0; column < WorkstationPatternScroll.COLUMNS; column++) {
                        LOCKED_PATTERN.dest(PATTERN_LEFT + 1 + column * 18, rowTop + 1).blit(graphics);
                    }
                }
            }
        } finally {
            graphics.pose().popPose();
            graphics.disableScissor();
        }
    }

    @Override
    public void renderSlot(GuiGraphics graphics, Slot slot) {
        if (menu.getSlotSemantic(slot) != SlotSemantics.ENCODED_PATTERN) {
            super.renderSlot(graphics, slot);
            return;
        }
        boolean clipped = needsPatternClipping(slot);
        if (clipped) clipPatterns(graphics);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, -fractionalOffset(), 0);
            super.renderSlot(graphics, slot);
        } finally {
            graphics.pose().popPose();
            if (clipped) graphics.disableScissor();
        }
    }

    @Override
    protected void renderSlotHighlight(GuiGraphics graphics, Slot slot, int mouseX, int mouseY, float partialTicks) {
        if (menu.getSlotSemantic(slot) != SlotSemantics.ENCODED_PATTERN) {
            super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTicks);
            return;
        }
        clipPatterns(graphics);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, -fractionalOffset(), 0);
            super.renderSlotHighlight(graphics, slot, mouseX, mouseY, partialTicks);
        } finally {
            graphics.pose().popPose();
            graphics.disableScissor();
        }
    }

    @Override
    protected boolean isHovering(Slot slot, double mouseX, double mouseY) {
        if (scrollbarDragging) return false;
        if (menu.getSlotSemantic(slot) == SlotSemantics.ENCODED_PATTERN) {
            return slot.isActive() && overPatterns(mouseX, mouseY)
                && super.isHovering(slot, mouseX, mouseY + fractionalOffset());
        }
        return super.isHovering(slot, mouseX, mouseY);
    }

    private void hideSmartDoublingWidget(String name) {
        try {
            var field = PatternProviderScreen.class.getDeclaredField(name);
            field.setAccessible(true);
            if (field.get(this) instanceof AbstractWidget widget) {
                widget.visible = false;
                widget.active = false;
                widget.setFocused(false);
                removeWidget(widget);
            }
        } catch (NoSuchFieldException ignored) {
            // EAEP is optional.
        } catch (IllegalAccessException ignored) {
        }
    }

    private final class PatternScrollbar extends Scrollbar {
        private PatternScrollbar() {
            super(Scrollbar.SMALL);
        }

        @Override
        public Rect2i getBounds() {
            var bounds = super.getBounds();
            return new Rect2i(bounds.getX(), bounds.getY(), bounds.getWidth() + 1, bounds.getHeight());
        }

        @Override
        public void drawForegroundLayer(GuiGraphics graphics, Rect2i bounds, Point mouse) {
            graphics.pose().pushPose();
            try {
                graphics.pose().translate(0, scrollbarThumbOffset(), 0);
                var sprite = patternScroll.maximum() == 0
                    ? Scrollbar.SMALL.disabledSprite() : Scrollbar.SMALL.enabledSprite();
                var track = getBounds();
                Blitter.guiSprite(sprite).dest(track.getX(), track.getY(), track.getWidth(),
                    Scrollbar.SMALL.handleHeight()).blit(graphics);
            } finally {
                graphics.pose().popPose();
            }
        }

        @Override
        public boolean onMouseDown(Point mouse, int button) {
            boolean handled = super.onMouseDown(mouse, button);
            if (handled) patternScroll.scrollTo(getCurrentScroll());
            return handled;
        }

        @Override
        public boolean onMouseWheel(Point mouse, double delta) {
            if (patternScroll.maximum() == 0) return false;
            patternScroll.scrollBy(-delta * WorkstationPatternScroll.ROW_HEIGHT);
            return true;
        }

        @Override
        public void tick() {
            int previous = getCurrentScroll();
            super.tick();
            if (getCurrentScroll() != previous) patternScroll.scrollTo(getCurrentScroll());
        }
    }
}
