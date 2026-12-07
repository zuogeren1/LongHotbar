package me.zuogeren.longhotbar.ui;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
import me.zuogeren.longhotbar.hotbar.HotbarRenderer;
import me.zuogeren.longhotbar.hotbar.HotbarRowType;
import me.zuogeren.longhotbar.util.ClientScreens;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** 可视化拖拽编辑器：用于独立摆放自定义排版模式下各快捷栏行与副手栏的位置。 */
public final class HotbarLayoutEditorScreen extends Screen {
    private static final int TOOLBAR_Y = 28;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int SNAP_THRESHOLD = 6;
    private static final int VANILLA_OFFHAND_GAP = 7;

    private final Screen parent;
    private final Supplier<Screen> savedReturnFactory;
    private final int[] draftX = new int[EditTarget.values().length];
    private final int[] draftY = new int[EditTarget.values().length];

    private boolean customModeEnabled;
    private boolean snapEnabled;
    private Button modeButton;
    private Button snapButton;
    private EditTarget selectedTarget = EditTarget.HOTBAR;
    private EditTarget draggingTarget;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private int dragStartX;
    private int dragStartY;
    private Integer activeGuideScreenX;
    private Integer activeGuideScreenY;

    public HotbarLayoutEditorScreen(Screen parent, Supplier<Screen> savedReturnFactory) {
        super(Component.translatable("screen.long-hotbar.layout_editor.title"));
        this.parent = parent;
        this.savedReturnFactory = savedReturnFactory;
        LongHotbarConfig config = LongHotbarMod.config();
        loadDraftsFromConfig(config);
        this.customModeEnabled = config.layoutMode == HotbarLayoutMode.CUSTOM;
        this.snapEnabled = config.editorSnapEnabled;
    }

    private void loadDraftsFromConfig(LongHotbarConfig config) {
        for (EditTarget target : EditTarget.values()) {
            if (target.row != null) {
                draftX[target.ordinal()] = config.customRowX(target.row);
                draftY[target.ordinal()] = config.customRowY(target.row);
            } else {
                draftX[target.ordinal()] = config.customOffhandX;
                draftY[target.ordinal()] = config.customOffhandY;
            }
        }
    }

    @Override
    protected void init() {
        int modeWidth = 96;
        int snapWidth = 76;
        int resetWidth = 72;
        int saveWidth = 56;
        int cancelWidth = 56;
        int totalWidth = modeWidth + snapWidth + resetWidth + saveWidth + cancelWidth + BUTTON_GAP * 4;
        int x = Math.max(4, (this.width - totalWidth) / 2);

        modeButton = addRenderableWidget(
                Button.builder(modeButtonText(), btn -> {
                            customModeEnabled = !customModeEnabled;
                            btn.setMessage(modeButtonText());
                        })
                        .bounds(x, TOOLBAR_Y, modeWidth, BUTTON_HEIGHT)
                        .build());
        x += modeWidth + BUTTON_GAP;

        snapButton = addRenderableWidget(
                Button.builder(snapButtonText(), btn -> {
                            snapEnabled = !snapEnabled;
                            btn.setMessage(snapButtonText());
                        })
                        .bounds(x, TOOLBAR_Y, snapWidth, BUTTON_HEIGHT)
                        .build());
        x += snapWidth + BUTTON_GAP;

        addRenderableWidget(
                Button.builder(Component.translatable("screen.long-hotbar.layout_editor.reset"), btn -> resetDrafts())
                        .bounds(x, TOOLBAR_Y, resetWidth, BUTTON_HEIGHT)
                        .build());
        x += resetWidth + BUTTON_GAP;

        addRenderableWidget(
                Button.builder(Component.translatable("screen.long-hotbar.layout_editor.save"), btn -> saveAndClose())
                        .bounds(x, TOOLBAR_Y, saveWidth, BUTTON_HEIGHT)
                        .build());
        x += saveWidth + BUTTON_GAP;

        addRenderableWidget(
                Button.builder(Component.translatable("screen.long-hotbar.layout_editor.cancel"), btn -> onClose())
                        .bounds(x, TOOLBAR_Y, cancelWidth, BUTTON_HEIGHT)
                        .build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.minecraft != null && this.minecraft.level == null) {
            extractMenuBackground(graphics);
        } else {
            graphics.fill(0, 0, this.width, this.height, 0x55000000);
        }

        LongHotbarConfig config = LongHotbarMod.config();
        int centerX = Math.round(this.width / 2.0F + config.offsetX);
        int centerY = Math.round(this.height / 2.0F + config.offsetY);

        // 常亮十字辅助定位线（垂直与水平基准中心线）
        int verticalLineColor = (activeGuideScreenX != null && activeGuideScreenX == centerX)
                ? 0xCCFFD147
                : 0x55FFFFFF;
        int horizontalLineColor = (activeGuideScreenY != null && activeGuideScreenY == centerY)
                ? 0xCCFFD147
                : 0x55FFFFFF;
        graphics.fill(centerX, 0, centerX + 1, this.height, verticalLineColor);
        graphics.fill(0, centerY, this.width, centerY + 1, horizontalLineColor);

        // 拖拽对齐到其它栏位或边缘时额外显示高亮吸附参考线
        if (draggingTarget != null) {
            if (activeGuideScreenX != null && activeGuideScreenX != centerX) {
                graphics.fill(activeGuideScreenX, 0, activeGuideScreenX + 1, this.height, 0xAA5CE1E6);
            }
            if (activeGuideScreenY != null && activeGuideScreenY != centerY) {
                graphics.fill(0, activeGuideScreenY, this.width, activeGuideScreenY + 1, 0xAA5CE1E6);
            }
        }

        List<EditTarget> targets = visibleTargets(config);
        float scale = HotbarRenderer.customScale(config);
        EditTarget hoveredTarget = findTargetAt(targets, config, scale, mouseX, mouseY);

        for (EditTarget target : targets) {
            int tx = draftX[target.ordinal()];
            int ty = draftY[target.ordinal()];
            if (target.row != null) {
                HotbarRenderer.renderEditorBar(graphics, this.minecraft, target.row, tx, ty, config);
            } else {
                HotbarRenderer.renderEditorOffhand(graphics, this.minecraft, tx, ty, config);
            }

            BarRect rect = targetRect(target, config, scale, tx, ty);
            int borderColor;
            if (target == draggingTarget || target == selectedTarget) {
                borderColor = 0xFFFFD147;
            } else if (target == hoveredTarget) {
                borderColor = 0xCC7AD7FF;
            } else {
                borderColor = 0x88CCCCCC;
            }
            graphics.outline(rect.x0 - 1, rect.y0 - 1, rect.width + 2, rect.height + 2, borderColor);

            Component label = Component.translatable(
                    "screen.long-hotbar.layout_editor.row_tag", target.label(), tx, ty);
            int labelWidth = this.font.width(label);
            int labelX = Math.max(2, Math.min(this.width - labelWidth - 6, rect.x0));
            int labelY = rect.y0 >= 62 ? rect.y0 - 12 : rect.y1 + 3;
            graphics.fill(labelX - 2, labelY - 1, labelX + labelWidth + 2, labelY + 9, 0xAA000000);
            graphics.text(this.font, label, labelX, labelY, borderColor);
        }

        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, 6, 0xFFFFFFFF);
        graphics.centeredText(
                this.font,
                Component.translatable("screen.long-hotbar.layout_editor.hint"),
                this.width / 2,
                16,
                0xFFCCCCCC);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        LongHotbarConfig config = LongHotbarMod.config();
        List<EditTarget> targets = visibleTargets(config);
        float scale = HotbarRenderer.customScale(config);
        EditTarget hit = findTargetAt(targets, config, scale, event.x(), event.y());
        if (hit != null) {
            selectedTarget = hit;
            draggingTarget = hit;
            dragStartMouseX = event.x();
            dragStartMouseY = event.y();
            dragStartX = draftX[hit.ordinal()];
            dragStartY = draftY[hit.ordinal()];
            activeGuideScreenX = null;
            activeGuideScreenY = null;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (draggingTarget != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            LongHotbarConfig config = LongHotbarMod.config();
            int nextX = Math.round(dragStartX + (float) (event.x() - dragStartMouseX));
            int nextY = Math.round(dragStartY + (float) (event.y() - dragStartMouseY));
            activeGuideScreenX = null;
            activeGuideScreenY = null;

            boolean shouldSnap = snapEnabled ^ event.hasShiftDown();
            if (shouldSnap) {
                SnapResult snapped = applySnap(draggingTarget, nextX, nextY, config);
                nextX = snapped.x;
                nextY = snapped.y;
                activeGuideScreenX = snapped.guideScreenX;
                activeGuideScreenY = snapped.guideScreenY;
            }

            setDraftClamped(draggingTarget, nextX, nextY, config);
            if (nextX != dragStartX || nextY != dragStartY) {
                enableCustomMode();
            }
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingTarget != null && event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            draggingTarget = null;
            activeGuideScreenX = null;
            activeGuideScreenY = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.isEscape()) {
            onClose();
            return true;
        }
        if (selectedTarget != null) {
            int step = event.hasShiftDown() ? 5 : 1;
            int dx = 0;
            int dy = 0;
            if (event.isLeft()) {
                dx = -step;
            } else if (event.isRight()) {
                dx = step;
            } else if (event.isUp()) {
                dy = -step;
            } else if (event.isDown()) {
                dy = step;
            }
            if (dx != 0 || dy != 0) {
                LongHotbarConfig config = LongHotbarMod.config();
                setDraftClamped(
                        selectedTarget,
                        draftX[selectedTarget.ordinal()] + dx,
                        draftY[selectedTarget.ordinal()] + dy,
                        config);
                enableCustomMode();
                return true;
            }
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        ClientScreens.setScreen(this.minecraft, this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private SnapResult applySnap(EditTarget target, int rawX, int rawY, LongHotbarConfig config) {
        float scale = HotbarRenderer.customScale(config);
        int centerX = Math.round(this.width / 2.0F + config.offsetX);
        int centerY = Math.round(this.height / 2.0F + config.offsetY);

        int bestX = rawX;
        int bestDistX = SNAP_THRESHOLD + 1;
        Integer guideX = null;

        // 1. 水平方向吸附：屏幕垂直中心线 (x = 0)
        if (Math.abs(rawX) < bestDistX) {
            bestDistX = Math.abs(rawX);
            bestX = 0;
            guideX = centerX;
        }

        int bestY = rawY;
        int bestDistY = SNAP_THRESHOLD + 1;
        Integer guideY = null;

        // 2. 垂直方向吸附：屏幕水平中心线
        int centeredY = Math.round(-this.height / 2.0F + ((target.topExtent() - target.bottomExtent()) * scale) / 2.0F);
        int distCenterY = Math.abs(rawY - centeredY);
        if (distCenterY < bestDistY) {
            bestDistY = distCenterY;
            bestY = centeredY;
            guideY = centerY;
        }

        // 3. 与其余可见元素对齐（中心线、上下紧贴堆叠、左右贴靠/原版副手间距）
        for (EditTarget other : visibleTargets(config)) {
            if (other == target) {
                continue;
            }
            int ox = draftX[other.ordinal()];
            int oy = draftY[other.ordinal()];

            int dSameX = Math.abs(rawX - ox);
            if (dSameX < bestDistX) {
                bestDistX = dSameX;
                bestX = ox;
                guideX = Math.round(centerX + ox);
            }

            int flushSide = Math.round(((target.baseWidth() + other.baseWidth()) / 2.0F) * scale);
            int[] sideCandidatesX = (target == EditTarget.OFFHAND || other == EditTarget.OFFHAND)
                    ? new int[] {
                        ox - flushSide,
                        ox + flushSide,
                        ox - flushSide - Math.round(VANILLA_OFFHAND_GAP * scale),
                        ox + flushSide + Math.round(VANILLA_OFFHAND_GAP * scale)
                    }
                    : new int[] {ox - flushSide, ox + flushSide};
            for (int candX : sideCandidatesX) {
                int dist = Math.abs(rawX - candX);
                if (dist < bestDistX) {
                    bestDistX = dist;
                    bestX = candX;
                    float edgeX = candX < ox
                            ? ox - (other.baseWidth() * scale) / 2.0F
                            : ox + (other.baseWidth() * scale) / 2.0F;
                    guideX = Math.round(centerX + edgeX);
                }
            }

            int dSameY = Math.abs(rawY - oy);
            if (dSameY < bestDistY) {
                bestDistY = dSameY;
                bestY = oy;
                guideY = Math.round(this.height + config.offsetY + oy - (other.topExtent() - other.bottomExtent()) * scale / 2.0F);
            }

            int stackAboveY = oy - Math.round((other.topExtent() + target.bottomExtent()) * scale);
            int stackBelowY = oy + Math.round((target.topExtent() + other.bottomExtent()) * scale);
            for (int candY : new int[] {stackAboveY, stackBelowY}) {
                int dist = Math.abs(rawY - candY);
                if (dist < bestDistY) {
                    bestDistY = dist;
                    bestY = candY;
                    guideY = Math.round(this.height + config.offsetY + (candY == stackAboveY
                            ? oy - other.topExtent() * scale
                            : oy + other.bottomExtent() * scale));
                }
            }
        }

        return new SnapResult(bestX, bestY, guideX, guideY);
    }

    private void saveAndClose() {
        LongHotbarConfig config = LongHotbarMod.config();
        for (EditTarget target : EditTarget.values()) {
            int x = draftX[target.ordinal()];
            int y = draftY[target.ordinal()];
            if (target.row != null) {
                config.setCustomRowPosition(target.row, x, y);
            } else {
                config.customOffhandX = Math.max(-2000, Math.min(2000, x));
                config.customOffhandY = Math.max(-2000, Math.min(2000, y));
            }
        }
        config.editorSnapEnabled = snapEnabled;
        if (customModeEnabled) {
            config.layoutMode = HotbarLayoutMode.CUSTOM;
        }
        config.save();

        Screen target = savedReturnFactory != null ? savedReturnFactory.get() : this.parent;
        ClientScreens.setScreen(this.minecraft, target);
    }

    private void resetDrafts() {
        LongHotbarConfig defaults = new LongHotbarConfig();
        defaults.resetCustomRowPositions();
        loadDraftsFromConfig(defaults);
    }

    private void enableCustomMode() {
        if (!customModeEnabled) {
            customModeEnabled = true;
            if (modeButton != null) {
                modeButton.setMessage(modeButtonText());
            }
        }
    }

    private Component modeButtonText() {
        return Component.translatable(
                customModeEnabled
                        ? "screen.long-hotbar.layout_editor.mode_custom"
                        : "screen.long-hotbar.layout_editor.mode_keep");
    }

    private Component snapButtonText() {
        return Component.translatable(
                snapEnabled
                        ? "screen.long-hotbar.layout_editor.snap_on"
                        : "screen.long-hotbar.layout_editor.snap_off");
    }

    private void setDraftClamped(EditTarget target, int x, int y, LongHotbarConfig config) {
        float scale = HotbarRenderer.customScale(config);
        float halfW = (target.baseWidth() * scale) / 2.0F;
        float topH = target.topExtent() * scale;
        int minX = Math.max(-2000, Math.round(-this.width / 2.0F - config.offsetX + halfW - 10));
        int maxX = Math.min(2000, Math.round(this.width / 2.0F - config.offsetX - halfW + 10));
        int minY = Math.max(-2000, Math.round(-this.height - config.offsetY + topH));
        int maxY = Math.min(2000, Math.round(-config.offsetY));

        draftX[target.ordinal()] = Math.max(minX, Math.min(maxX, x));
        draftY[target.ordinal()] = Math.max(minY, Math.min(maxY, y));
    }

    private EditTarget findTargetAt(
            List<EditTarget> targets, LongHotbarConfig config, float scale, double mouseX, double mouseY) {
        for (int i = targets.size() - 1; i >= 0; i--) {
            EditTarget target = targets.get(i);
            BarRect rect = targetRect(target, config, scale, draftX[target.ordinal()], draftY[target.ordinal()]);
            if (mouseX >= rect.x0 - 2 && mouseX <= rect.x1 + 2 && mouseY >= rect.y0 - 2 && mouseY <= rect.y1 + 2) {
                return target;
            }
        }
        return null;
    }

    private BarRect targetRect(EditTarget target, LongHotbarConfig config, float scale, int customX, int customY) {
        float anchorX = this.width / 2.0F + config.offsetX + customX;
        float anchorY = (float) this.height + config.offsetY + customY;
        int x0 = Math.round(anchorX - (target.baseWidth() / 2.0F) * scale);
        int x1 = Math.round(anchorX + (target.baseWidth() / 2.0F) * scale);
        int y0 = Math.round(anchorY - target.topExtent() * scale);
        int y1 = Math.round(anchorY + target.bottomExtent() * scale);
        return new BarRect(x0, y0, x1, y1, Math.max(1, x1 - x0), Math.max(1, y1 - y0));
    }

    private static List<EditTarget> visibleTargets(LongHotbarConfig config) {
        List<HotbarRowType> rows = displayedRows(config);
        List<EditTarget> targets = new ArrayList<>(rows.size() + 1);
        for (HotbarRowType row : rows) {
            targets.add(EditTarget.fromRow(row));
        }
        targets.add(EditTarget.OFFHAND);
        return targets;
    }

    private static List<HotbarRowType> displayedRows(LongHotbarConfig config) {
        if (LongHotbarMod.controller() != null) {
            return LongHotbarMod.controller().displayedRows();
        }
        List<HotbarRowType> rows = new ArrayList<>(4);
        rows.add(HotbarRowType.HOTBAR);
        if (config.showBottomRow) {
            rows.add(HotbarRowType.BACKPACK_BOTTOM);
        }
        if (config.showMiddleRow) {
            rows.add(HotbarRowType.BACKPACK_MIDDLE);
        }
        if (config.showTopRow) {
            rows.add(HotbarRowType.BACKPACK_TOP);
        }
        return rows;
    }

    private enum EditTarget {
        HOTBAR(HotbarRowType.HOTBAR, "screen.long-hotbar.layout_editor.row.hotbar"),
        BACKPACK_BOTTOM(HotbarRowType.BACKPACK_BOTTOM, "screen.long-hotbar.layout_editor.row.bottom"),
        BACKPACK_MIDDLE(HotbarRowType.BACKPACK_MIDDLE, "screen.long-hotbar.layout_editor.row.middle"),
        BACKPACK_TOP(HotbarRowType.BACKPACK_TOP, "screen.long-hotbar.layout_editor.row.top"),
        OFFHAND(null, "screen.long-hotbar.layout_editor.row.offhand");

        private final HotbarRowType row;
        private final String labelKey;

        EditTarget(HotbarRowType row, String labelKey) {
            this.row = row;
            this.labelKey = labelKey;
        }

        private int baseWidth() {
            return row != null ? HotbarRenderer.VANILLA_HOTBAR_WIDTH : HotbarRenderer.OFFHAND_WIDTH;
        }

        private int topExtent() {
            return row != null ? HotbarRenderer.HOTBAR_HEIGHT : HotbarRenderer.HOTBAR_HEIGHT + 1;
        }

        private int bottomExtent() {
            return row != null ? 0 : 1;
        }

        private Component label() {
            return Component.translatable(labelKey);
        }

        private static EditTarget fromRow(HotbarRowType row) {
            return switch (row) {
                case HOTBAR -> HOTBAR;
                case BACKPACK_BOTTOM -> BACKPACK_BOTTOM;
                case BACKPACK_MIDDLE -> BACKPACK_MIDDLE;
                case BACKPACK_TOP -> BACKPACK_TOP;
            };
        }
    }

    private record BarRect(int x0, int y0, int x1, int y1, int width, int height) {}

    private record SnapResult(int x, int y, Integer guideScreenX, Integer guideScreenY) {}
}
