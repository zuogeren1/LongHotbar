package me.zuogeren.longhotbar.ui;

import com.mojang.blaze3d.platform.InputConstants;
//#if MC < 12000
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.hotbar.HotbarLayoutMode;
import me.zuogeren.longhotbar.hotbar.HotbarRenderer;
import me.zuogeren.longhotbar.hotbar.HotbarRowType;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
//#if MC >= 12109
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
//#endif
import net.minecraft.network.chat.Component;

/** 可视化拖拽编辑器：用于独立摆放自定义排版模式下各快捷栏行与副手栏的位置。 */
public final class HotbarLayoutEditorScreen extends Screen {
    private static final int TOOLBAR_Y = 28;
    private static final int SECOND_TOOLBAR_Y = 52;
    private static final int BUTTON_HEIGHT = 20;
    private static final int BUTTON_GAP = 4;
    private static final int SNAP_THRESHOLD = 6;
    private static final int ANGLE_SNAP_STEP = 45;
    private static final int ANGLE_SNAP_THRESHOLD = 5;
    private static final int VANILLA_OFFHAND_GAP = 7;
    private static final int ROTATION_STEM_LEN = 14;

    private final Screen parent;
    private final Supplier<Screen> savedReturnFactory;
    private final int[] draftX = new int[EditTarget.values().length];
    private final int[] draftY = new int[EditTarget.values().length];
    private final int[] draftAngle = new int[EditTarget.values().length];

    private boolean customModeEnabled;
    private boolean snapEnabled;
    private boolean rotateItems;
    private Button modeButton;
    private Button snapButton;
    private Button rotateItemsButton;
    private EditTarget selectedTarget = EditTarget.HOTBAR;
    private EditTarget draggingTarget;
    private EditTarget rotatingTarget;
    private double dragStartMouseX;
    private double dragStartMouseY;
    private int dragStartX;
    private int dragStartY;
    private int dragStartAngle;
    private Integer activeGuideScreenX;
    private Integer activeGuideScreenY;

    public HotbarLayoutEditorScreen(Screen parent, Supplier<Screen> savedReturnFactory) {
        super(GuiCompat.translatable("screen.long-hotbar.layout_editor.title"));
        this.parent = parent;
        this.savedReturnFactory = savedReturnFactory;
        LongHotbarConfig config = LongHotbarMod.config();
        loadDraftsFromConfig(config);
        this.customModeEnabled = config.layoutMode == HotbarLayoutMode.CUSTOM;
        this.snapEnabled = config.editorSnapEnabled;
        this.rotateItems = config.customRotateItems;
    }

    private void loadDraftsFromConfig(LongHotbarConfig config) {
        for (EditTarget target : EditTarget.values()) {
            if (target.row != null) {
                draftX[target.ordinal()] = config.customRowX(target.row);
                draftY[target.ordinal()] = config.customRowY(target.row);
                draftAngle[target.ordinal()] = config.customRowAngle(target.row);
            } else {
                draftX[target.ordinal()] = config.customOffhandX;
                draftY[target.ordinal()] = config.customOffhandY;
                draftAngle[target.ordinal()] = config.customOffhandAngle;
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

        modeButton = addRenderableWidget(GuiCompat.buildButton(x, TOOLBAR_Y, modeWidth, BUTTON_HEIGHT, modeButtonText(), btn -> {
            customModeEnabled = !customModeEnabled;
            btn.setMessage(modeButtonText());
        }));
        x += modeWidth + BUTTON_GAP;

        snapButton = addRenderableWidget(GuiCompat.buildButton(x, TOOLBAR_Y, snapWidth, BUTTON_HEIGHT, snapButtonText(), btn -> {
            snapEnabled = !snapEnabled;
            btn.setMessage(snapButtonText());
        }));
        x += snapWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x,
                TOOLBAR_Y,
                resetWidth,
                BUTTON_HEIGHT,
                GuiCompat.translatable("screen.long-hotbar.layout_editor.reset"),
                btn -> resetDrafts()));
        x += resetWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x,
                TOOLBAR_Y,
                saveWidth,
                BUTTON_HEIGHT,
                GuiCompat.translatable("screen.long-hotbar.layout_editor.save"),
                btn -> saveAndClose()));
        x += saveWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x,
                TOOLBAR_Y,
                cancelWidth,
                BUTTON_HEIGHT,
                GuiCompat.translatable("screen.long-hotbar.layout_editor.cancel"),
                btn -> onClose()));

        int itemsWidth = 108;
        int stepBtnWidth = 36;
        int resetAngleWidth = 44;
        int row2Total = itemsWidth + stepBtnWidth * 4 + resetAngleWidth + BUTTON_GAP * 5;
        int x2 = Math.max(4, (this.width - row2Total) / 2);

        rotateItemsButton = addRenderableWidget(
                GuiCompat.buildButton(x2, SECOND_TOOLBAR_Y, itemsWidth, BUTTON_HEIGHT, rotateItemsButtonText(), btn -> {
                    rotateItems = !rotateItems;
                    btn.setMessage(rotateItemsButtonText());
                }));
        x2 += itemsWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x2, SECOND_TOOLBAR_Y, stepBtnWidth, BUTTON_HEIGHT, GuiCompat.literal("-90°"), btn -> rotateSelectedBy(-90)));
        x2 += stepBtnWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x2, SECOND_TOOLBAR_Y, stepBtnWidth, BUTTON_HEIGHT, GuiCompat.literal("-15°"), btn -> rotateSelectedBy(-15)));
        x2 += stepBtnWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x2, SECOND_TOOLBAR_Y, stepBtnWidth, BUTTON_HEIGHT, GuiCompat.literal("+15°"), btn -> rotateSelectedBy(15)));
        x2 += stepBtnWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x2, SECOND_TOOLBAR_Y, stepBtnWidth, BUTTON_HEIGHT, GuiCompat.literal("+90°"), btn -> rotateSelectedBy(90)));
        x2 += stepBtnWidth + BUTTON_GAP;

        addRenderableWidget(GuiCompat.buildButton(
                x2,
                SECOND_TOOLBAR_Y,
                resetAngleWidth,
                BUTTON_HEIGHT,
                GuiCompat.translatable("screen.long-hotbar.layout_editor.reset_angle"),
                btn -> resetSelectedAngle()));
    }

//#if MC >= 260400
//$$     @Override
//$$     public void extractRenderState(GuiGraphicsExtractor graphics) {
//$$         int mouseX = graphics.mouseX();
//$$         int mouseY = graphics.mouseY();
//#elseif MC >= 260000
    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
//#elseif MC >= 12000
//$$     @Override
//$$     public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//#else
//$$     @Override
//$$     public void render(PoseStack graphics, int mouseX, int mouseY, float partialTick) {
//#endif
//#if MC >= 12002 && MC < 12106
//$$         super.renderBackground(graphics, mouseX, mouseY, partialTick);
//$$         if (this.minecraft != null && this.minecraft.level != null) {
//$$             GuiCompat.fill(graphics, 0, 0, this.width, this.height, 0x55000000);
//$$         }
//#else
        if (this.minecraft != null && this.minecraft.level == null) {
//#if MC >= 260000
            extractMenuBackground(graphics);
//#elseif MC >= 12005
//$$             renderMenuBackground(graphics);
//#elseif MC >= 12000
//$$             renderDirtBackground(graphics);
//#else
//$$             renderDirtBackground(0);
//#endif
        } else {
            GuiCompat.fill(graphics, 0, 0, this.width, this.height, 0x55000000);
        }
//#endif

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
        GuiCompat.fill(graphics, centerX, 0, centerX + 1, this.height, verticalLineColor);
        GuiCompat.fill(graphics, 0, centerY, this.width, centerY + 1, horizontalLineColor);

        // 拖拽对齐到其它栏位或边缘时额外显示高亮吸附参考线
        if (draggingTarget != null) {
            if (activeGuideScreenX != null && activeGuideScreenX != centerX) {
                GuiCompat.fill(graphics, activeGuideScreenX, 0, activeGuideScreenX + 1, this.height, 0xAA5CE1E6);
            }
            if (activeGuideScreenY != null && activeGuideScreenY != centerY) {
                GuiCompat.fill(graphics, 0, activeGuideScreenY, this.width, activeGuideScreenY + 1, 0xAA5CE1E6);
            }
        }

        List<EditTarget> targets = visibleTargets(config);
        float scale = HotbarRenderer.customScale(config);
        EditTarget hoveredTarget = findTargetAt(targets, config, scale, mouseX, mouseY);

        for (EditTarget target : targets) {
            int tx = draftX[target.ordinal()];
            int ty = draftY[target.ordinal()];
            int angleDeg = draftAngle[target.ordinal()];
            if (target.row != null) {
                HotbarRenderer.renderEditorBar(graphics, this.minecraft, target.row, tx, ty, angleDeg, rotateItems, config);
            } else {
                HotbarRenderer.renderEditorOffhand(graphics, this.minecraft, tx, ty, angleDeg, rotateItems, config);
            }

            BarRect rect = targetRect(target, config, scale, tx, ty, angleDeg);
            int borderColor;
            if (target == draggingTarget || target == rotatingTarget || target == selectedTarget) {
                borderColor = 0xFFFFD147;
            } else if (target == hoveredTarget) {
                borderColor = 0xCC7AD7FF;
            } else {
                borderColor = 0x88CCCCCC;
            }

            float anchorX = this.width / 2.0F + config.offsetX + tx;
            float anchorY = (float) this.height + config.offsetY + ty;
            HotbarRenderer.pushRotatedPose(graphics, anchorX, anchorY, scale, (float) Math.toRadians(angleDeg));
            try {
                GuiCompat.drawOutline(
                        graphics,
                        -target.baseWidth() / 2 - 1,
                        -target.topExtent() - 1,
                        target.baseWidth() + 2,
                        target.topExtent() + target.bottomExtent() + 2,
                        borderColor);
            } finally {
                GuiCompat.popPose(graphics);
            }

            if (target == selectedTarget) {
                drawRotationKnob(graphics, target, config, scale, tx, ty, angleDeg, mouseX, mouseY);
            }

            Component label = GuiCompat.translatable(
                    "screen.long-hotbar.layout_editor.row_tag", target.label(), tx, ty, angleDeg);
            int labelWidth = this.font.width(label);
            int labelX = Math.max(2, Math.min(this.width - labelWidth - 6, rect.x0));
            int labelY = rect.y0 >= 86 ? rect.y0 - 12 : rect.y1 + 3;
            GuiCompat.fill(graphics, labelX - 2, labelY - 1, labelX + labelWidth + 2, labelY + 9, 0xAA000000);
            GuiCompat.drawText(graphics, this.font, label, labelX, labelY, borderColor);
        }

//#if MC >= 260400
//$$         super.extractRenderState(graphics);
//#elseif MC >= 260000
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
//#else
//$$         super.render(graphics, mouseX, mouseY, partialTick);
//#endif
        GuiCompat.drawCenteredText(graphics, this.font, this.title, this.width / 2, 6, 0xFFFFFFFF);
        GuiCompat.drawCenteredText(
                graphics,
                this.font,
                GuiCompat.translatable("screen.long-hotbar.layout_editor.hint"),
                this.width / 2,
                16,
                0xFFCCCCCC);
    }

//#if MC >= 12109
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        return handleMouseClicked(event.x(), event.y(), event.button());
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (handleMouseDragged(event.x(), event.y(), event.button(), event.hasShiftDown())) {
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (handleMouseReleased(event.button())) {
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
        if (handleKeyPressed(event.key(), event.hasShiftDown())) {
            return true;
        }
        return super.keyPressed(event);
    }
//#else
//$$     @Override
//$$     public boolean mouseClicked(double mouseX, double mouseY, int button) {
//$$         if (super.mouseClicked(mouseX, mouseY, button)) {
//$$             return true;
//$$         }
//$$         return handleMouseClicked(mouseX, mouseY, button);
//$$     }
//$$
//$$     @Override
//$$     public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
//$$         if (handleMouseDragged(mouseX, mouseY, button, Screen.hasShiftDown())) {
//$$             return true;
//$$         }
//$$         return super.mouseDragged(mouseX, mouseY, button, dx, dy);
//$$     }
//$$
//$$     @Override
//$$     public boolean mouseReleased(double mouseX, double mouseY, int button) {
//$$         if (handleMouseReleased(button)) {
//$$             return true;
//$$         }
//$$         return super.mouseReleased(mouseX, mouseY, button);
//$$     }
//$$
//$$     @Override
//$$     public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
//$$         if (keyCode == InputConstants.KEY_ESCAPE) {
//$$             onClose();
//$$             return true;
//$$         }
//$$         if (handleKeyPressed(keyCode, Screen.hasShiftDown())) {
//$$             return true;
//$$         }
//$$         return super.keyPressed(keyCode, scanCode, modifiers);
//$$     }
//#endif

    private boolean handleMouseClicked(double mouseX, double mouseY, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        LongHotbarConfig config = LongHotbarMod.config();
        List<EditTarget> targets = visibleTargets(config);
        float scale = HotbarRenderer.customScale(config);
        if (selectedTarget != null
                && targets.contains(selectedTarget)
                && isMouseOverRotationKnob(selectedTarget, config, scale, mouseX, mouseY)) {
            rotatingTarget = selectedTarget;
            dragStartAngle = draftAngle[selectedTarget.ordinal()];
            activeGuideScreenX = null;
            activeGuideScreenY = null;
            return true;
        }
        EditTarget hit = findTargetAt(targets, config, scale, mouseX, mouseY);
        if (hit != null) {
            selectedTarget = hit;
            draggingTarget = hit;
            dragStartMouseX = mouseX;
            dragStartMouseY = mouseY;
            dragStartX = draftX[hit.ordinal()];
            dragStartY = draftY[hit.ordinal()];
            activeGuideScreenX = null;
            activeGuideScreenY = null;
            return true;
        }
        return false;
    }

    private boolean handleMouseDragged(double mouseX, double mouseY, int button, boolean shiftDown) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT) {
            return false;
        }
        LongHotbarConfig config = LongHotbarMod.config();
        if (rotatingTarget != null) {
            float scale = HotbarRenderer.customScale(config);
            int idx = rotatingTarget.ordinal();
            float cx = this.width / 2.0F + config.offsetX + draftX[idx];
            float cy = (float) this.height + config.offsetY + draftY[idx] + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
            double rawDeg = Math.toDegrees(Math.atan2(mouseX - cx, -(mouseY - cy)));
            int nextAngle = LongHotbarConfig.normalizeAngle((int) Math.round(rawDeg));

            boolean shouldSnap = snapEnabled ^ shiftDown;
            if (shouldSnap) {
                int nearest45 = Math.round(nextAngle / (float) ANGLE_SNAP_STEP) * ANGLE_SNAP_STEP;
                if (Math.abs(nextAngle - nearest45) <= ANGLE_SNAP_THRESHOLD) {
                    nextAngle = LongHotbarConfig.normalizeAngle(nearest45);
                }
            }
            draftAngle[idx] = nextAngle;
            setDraftClamped(rotatingTarget, draftX[idx], draftY[idx], config);
            if (nextAngle != dragStartAngle) {
                enableCustomMode();
            }
            return true;
        }
        if (draggingTarget != null) {
            int nextX = Math.round(dragStartX + (float) (mouseX - dragStartMouseX));
            int nextY = Math.round(dragStartY + (float) (mouseY - dragStartMouseY));
            activeGuideScreenX = null;
            activeGuideScreenY = null;

            boolean shouldSnap = snapEnabled ^ shiftDown;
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
        return false;
    }

    private boolean handleMouseReleased(int button) {
        if ((draggingTarget != null || rotatingTarget != null) && button == InputConstants.MOUSE_BUTTON_LEFT) {
            draggingTarget = null;
            rotatingTarget = null;
            activeGuideScreenX = null;
            activeGuideScreenY = null;
            return true;
        }
        return false;
    }

    private boolean handleKeyPressed(int keyCode, boolean shiftDown) {
        if (selectedTarget == null) {
            return false;
        }
        if (keyCode == InputConstants.KEY_R) {
            rotateSelectedBy(shiftDown ? -90 : 90);
            return true;
        }
        if (keyCode == InputConstants.KEY_Q || keyCode == InputConstants.KEY_LBRACKET) {
            rotateSelectedBy(shiftDown ? -1 : -5);
            return true;
        }
        if (keyCode == InputConstants.KEY_E || keyCode == InputConstants.KEY_RBRACKET) {
            rotateSelectedBy(shiftDown ? 1 : 5);
            return true;
        }
        int step = shiftDown ? 5 : 1;
        int dx = 0;
        int dy = 0;
        if (keyCode == InputConstants.KEY_LEFT) {
            dx = -step;
        } else if (keyCode == InputConstants.KEY_RIGHT) {
            dx = step;
        } else if (keyCode == InputConstants.KEY_UP) {
            dy = -step;
        } else if (keyCode == InputConstants.KEY_DOWN) {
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
        return false;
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
        int targetAngle = draftAngle[target.ordinal()];
        float targetHalfW = rotatedHalfWidth(target, scale, targetAngle);
        float targetHalfH = rotatedHalfHeight(target, scale, targetAngle);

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
        int centeredY = Math.round(-this.height / 2.0F - HotbarRenderer.CUSTOM_PIVOT_Y * scale);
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
            int otherAngle = draftAngle[other.ordinal()];
            float otherHalfW = rotatedHalfWidth(other, scale, otherAngle);
            float otherHalfH = rotatedHalfHeight(other, scale, otherAngle);

            int dSameX = Math.abs(rawX - ox);
            if (dSameX < bestDistX) {
                bestDistX = dSameX;
                bestX = ox;
                guideX = Math.round(centerX + ox);
            }

            int flushSide = Math.round(targetHalfW + otherHalfW);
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
                    float edgeX = candX < ox ? ox - otherHalfW : ox + otherHalfW;
                    guideX = Math.round(centerX + edgeX);
                }
            }

            int dSameY = Math.abs(rawY - oy);
            if (dSameY < bestDistY) {
                bestDistY = dSameY;
                bestY = oy;
                guideY = Math.round(this.height + config.offsetY + oy + HotbarRenderer.CUSTOM_PIVOT_Y * scale);
            }

            int stackStepY = Math.round(otherHalfH + targetHalfH);
            int stackAboveY = oy - stackStepY;
            int stackBelowY = oy + stackStepY;
            for (int candY : new int[] {stackAboveY, stackBelowY}) {
                int dist = Math.abs(rawY - candY);
                if (dist < bestDistY) {
                    bestDistY = dist;
                    bestY = candY;
                    float otherCenterY = this.height + config.offsetY + oy + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
                    guideY = Math.round(candY == stackAboveY ? otherCenterY - otherHalfH : otherCenterY + otherHalfH);
                }
            }
        }

        return new SnapResult(bestX, bestY, guideX, guideY);
    }

    private void saveAndClose() {
        LongHotbarConfig config = LongHotbarMod.config();
        for (EditTarget target : EditTarget.values()) {
            int idx = target.ordinal();
            int x = draftX[idx];
            int y = draftY[idx];
            int angle = draftAngle[idx];
            if (target.row != null) {
                config.setCustomRowPosition(target.row, x, y);
                config.setCustomRowAngle(target.row, angle);
            } else {
                config.customOffhandX = Math.max(-2000, Math.min(2000, x));
                config.customOffhandY = Math.max(-2000, Math.min(2000, y));
                config.customOffhandAngle = LongHotbarConfig.normalizeAngle(angle);
            }
        }
        config.customRotateItems = rotateItems;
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

    private void rotateSelectedBy(int deltaDeg) {
        if (selectedTarget == null) {
            return;
        }
        int idx = selectedTarget.ordinal();
        draftAngle[idx] = LongHotbarConfig.normalizeAngle(draftAngle[idx] + deltaDeg);
        setDraftClamped(selectedTarget, draftX[idx], draftY[idx], LongHotbarMod.config());
        enableCustomMode();
    }

    private void resetSelectedAngle() {
        if (selectedTarget == null) {
            return;
        }
        int idx = selectedTarget.ordinal();
        if (draftAngle[idx] != 0) {
            draftAngle[idx] = 0;
            setDraftClamped(selectedTarget, draftX[idx], draftY[idx], LongHotbarMod.config());
            enableCustomMode();
        }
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
        return GuiCompat.translatable(
                customModeEnabled
                        ? "screen.long-hotbar.layout_editor.mode_custom"
                        : "screen.long-hotbar.layout_editor.mode_keep");
    }

    private Component snapButtonText() {
        return GuiCompat.translatable(
                snapEnabled
                        ? "screen.long-hotbar.layout_editor.snap_on"
                        : "screen.long-hotbar.layout_editor.snap_off");
    }

    private Component rotateItemsButtonText() {
        return GuiCompat.translatable(
                rotateItems
                        ? "screen.long-hotbar.layout_editor.items_rotate"
                        : "screen.long-hotbar.layout_editor.items_upright");
    }

    private void setDraftClamped(EditTarget target, int x, int y, LongHotbarConfig config) {
        float scale = HotbarRenderer.customScale(config);
        int angle = draftAngle[target.ordinal()];
        float halfW = rotatedHalfWidth(target, scale, angle);
        float halfH = rotatedHalfHeight(target, scale, angle);
        float pivotOffset = HotbarRenderer.CUSTOM_PIVOT_Y * scale;

        int minX = Math.max(-2000, Math.round(-this.width / 2.0F - config.offsetX + halfW - 10));
        int maxX = Math.min(2000, Math.round(this.width / 2.0F - config.offsetX - halfW + 10));
        int minY = Math.max(-2000, Math.round(-this.height - config.offsetY - pivotOffset + halfH));
        int maxY = Math.min(2000, Math.round(-config.offsetY - pivotOffset - halfH));
        if (minY > maxY) {
            minY = maxY;
        }

        draftX[target.ordinal()] = Math.max(minX, Math.min(maxX, x));
        draftY[target.ordinal()] = Math.max(minY, Math.min(maxY, y));
    }

    private EditTarget findTargetAt(
            List<EditTarget> targets, LongHotbarConfig config, float scale, double mouseX, double mouseY) {
        for (int i = targets.size() - 1; i >= 0; i--) {
            EditTarget target = targets.get(i);
            if (hitsTarget(target, config, scale, mouseX, mouseY)) {
                return target;
            }
        }
        return null;
    }

    private boolean hitsTarget(
            EditTarget target, LongHotbarConfig config, float scale, double mouseX, double mouseY) {
        int idx = target.ordinal();
        float cx = this.width / 2.0F + config.offsetX + draftX[idx];
        float cy = (float) this.height + config.offsetY + draftY[idx] + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double rad = Math.toRadians(draftAngle[idx]);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double localX = dx * cos + dy * sin;
        double localY = -dx * sin + dy * cos;
        double halfW = (target.baseWidth() / 2.0D) * scale + 2.0D;
        double halfH = ((target.topExtent() + target.bottomExtent()) / 2.0D) * scale + 2.0D;
        return Math.abs(localX) <= halfW && Math.abs(localY) <= halfH;
    }

    private void drawRotationKnob(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            EditTarget target,
            LongHotbarConfig config,
            float scale,
            int tx,
            int ty,
            int angleDeg,
            int mouseX,
            int mouseY) {
        float cx = this.width / 2.0F + config.offsetX + tx;
        float cy = (float) this.height + config.offsetY + ty + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
        int halfH = Math.round(((target.topExtent() + target.bottomExtent()) / 2.0F) * scale);
        int stemTop = -halfH - ROTATION_STEM_LEN;
        int knobY = stemTop - 2;
        boolean highlighted =
                rotatingTarget == target || isMouseOverRotationKnob(target, config, scale, mouseX, mouseY);

        GuiCompat.pushPose(graphics);
        GuiCompat.translate(graphics, cx, cy);
        if (angleDeg != 0) {
            GuiCompat.rotateZ(graphics, (float) Math.toRadians(angleDeg));
        }
        try {
            GuiCompat.fill(graphics, -1, stemTop, 1, -halfH, 0xFFFFD147);
            GuiCompat.fill(graphics, -4, knobY - 4, 4, knobY + 4, highlighted ? 0xFFFFFFFF : 0xFFFFD147);
            GuiCompat.drawOutline(graphics, -4, knobY - 4, 8, 8, 0xFF1A1A1A);
        } finally {
            GuiCompat.popPose(graphics);
        }
    }

    private boolean isMouseOverRotationKnob(
            EditTarget target, LongHotbarConfig config, float scale, double mouseX, double mouseY) {
        int idx = target.ordinal();
        float cx = this.width / 2.0F + config.offsetX + draftX[idx];
        float cy = (float) this.height + config.offsetY + draftY[idx] + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
        float knobDist = Math.round(((target.topExtent() + target.bottomExtent()) / 2.0F) * scale) + ROTATION_STEM_LEN + 2.0F;
        double rad = Math.toRadians(draftAngle[idx]);
        double kx = cx + Math.sin(rad) * knobDist;
        double ky = cy - Math.cos(rad) * knobDist;
        return Math.hypot(mouseX - kx, mouseY - ky) <= 7.0D;
    }

    private BarRect targetRect(
            EditTarget target, LongHotbarConfig config, float scale, int customX, int customY, int angleDeg) {
        float cx = this.width / 2.0F + config.offsetX + customX;
        float cy = (float) this.height + config.offsetY + customY + HotbarRenderer.CUSTOM_PIVOT_Y * scale;
        float halfW = rotatedHalfWidth(target, scale, angleDeg);
        float halfH = rotatedHalfHeight(target, scale, angleDeg);
        int x0 = Math.round(cx - halfW);
        int x1 = Math.round(cx + halfW);
        int y0 = Math.round(cy - halfH);
        int y1 = Math.round(cy + halfH);
        return new BarRect(x0, y0, x1, y1, Math.max(1, x1 - x0), Math.max(1, y1 - y0));
    }

    private static float rotatedHalfWidth(EditTarget target, float scale, int angleDeg) {
        float hw = target.baseWidth() / 2.0F;
        float hh = (target.topExtent() + target.bottomExtent()) / 2.0F;
        if (LongHotbarConfig.normalizeAngle(angleDeg) == 0) {
            return hw * scale;
        }
        double rad = Math.toRadians(angleDeg);
        return (float) ((hw * Math.abs(Math.cos(rad)) + hh * Math.abs(Math.sin(rad))) * scale);
    }

    private static float rotatedHalfHeight(EditTarget target, float scale, int angleDeg) {
        float hw = target.baseWidth() / 2.0F;
        float hh = (target.topExtent() + target.bottomExtent()) / 2.0F;
        if (LongHotbarConfig.normalizeAngle(angleDeg) == 0) {
            return hh * scale;
        }
        double rad = Math.toRadians(angleDeg);
        return (float) ((hw * Math.abs(Math.sin(rad)) + hh * Math.abs(Math.cos(rad))) * scale);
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
            return GuiCompat.translatable(labelKey);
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

//#if MC >= 12002 && MC < 12106
//$$     @Override
//$$     public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
//$$         // 1.20.2~1.21.5 的 Screen#render 会在内部调用 renderBackground，若放在 super.render 中会模糊已绘制的快捷栏预览；
//$$         // 背景已提前在 render(...) 顶部绘制。
//$$     }
//#endif

    private record BarRect(int x0, int y0, int x1, int y1, int width, int height) {}

    private record SnapResult(int x, int y, Integer guideScreenX, Integer guideScreenY) {}
}
