package me.zuogeren.longhotbar.hotbar;

//#if MC < 12000
//$$ import com.mojang.blaze3d.vertex.PoseStack;
//#endif
import java.util.List;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.ui.HotbarLayoutEditorScreen;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
import net.minecraft.client.AttackIndicatorStatus;
//#if MC >= 12100
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.client.Minecraft;
//#if MC >= 12000
import net.minecraft.client.gui.GuiGraphicsExtractor;
//#endif
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 扩展快捷栏渲染器：复刻原版贴图拼接与物品槽位绘制（兼容材质包）。
 *
 * <p>同时负责计算纵向堆叠时上方原版 HUD（血条、饥饿条、经验/定位栏、物品名与 ActionBar）
 * 需要整体向上顺移的像素高度。
 */
public final class HotbarRenderer {

    public static final int VANILLA_HOTBAR_WIDTH = 182;
    public static final int HOTBAR_HEIGHT = 22;
    public static final int OFFHAND_WIDTH = 22;
    public static final int OFFHAND_HEIGHT = 24;
    public static final float CUSTOM_PIVOT_Y = -HOTBAR_HEIGHT / 2.0F;
    private static final int SLOT_STEP = 20;
    private static final int SLOTS_PER_BAR = 9;
    private static final int CENTER_HUD_HALF_WIDTH = 96;

    private HotbarRenderer() {}

//#if MC >= 12100
    public static void render(GuiGraphicsExtractor graphics, DeltaTracker deltaTracker) {
        render(graphics, GuiCompat.partialTick(deltaTracker));
    }
//#endif

    public static void render(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            float partialTick) {
        if (!LongHotbarMod.isActive()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (ClientScreens.current(mc) instanceof HotbarLayoutEditorScreen) {
            return;
        }
        if (!(mc.getCameraEntity() instanceof Player player) || mc.gameMode == null) {
            return;
        }

        LongHotbarConfig config = LongHotbarMod.config();
        HotbarController controller = LongHotbarMod.controller();
        if (player == mc.player) {
            controller.syncCursorForRender(mc.player);
        }

        List<HotbarRowType> displayed = controller.displayedRows();
        if (displayed.isEmpty()) {
            return;
        }

        ItemStack offhand = player.getOffhandItem();
        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        HotbarRowType selectedRow = controller.effectiveSelectedRow(displayed);
        int selectedCol = controller.selectedColumn();

        if (config.layoutMode == HotbarLayoutMode.CUSTOM) {
            renderCustom(
                    graphics,
                    mc,
                    partialTick,
                    player,
                    controller,
                    config,
                    displayed,
                    selectedRow,
                    selectedCol,
                    offhand,
                    offhandArm);
            return;
        }

        LayoutMetrics metrics = computeMetrics(
                mc, GuiCompat.guiWidth(mc, graphics), GuiCompat.guiHeight(mc, graphics), player, config, displayed);

        GuiCompat.pushPose(graphics);
        GuiCompat.translate(graphics, metrics.anchorX, metrics.anchorY);
        if (metrics.scale != 1.0F) {
            GuiCompat.scale(graphics, metrics.scale, metrics.scale);
        }

        try {
            if (metrics.horizontal) {
                renderHorizontal(
                        graphics,
                        mc,
                        partialTick,
                        player,
                        controller,
                        displayed,
                        selectedRow,
                        selectedCol,
                        offhand,
                        offhandArm,
                        metrics.barLeft,
                        metrics.barWidth);
            } else {
                renderVertical(
                        graphics,
                        mc,
                        partialTick,
                        player,
                        controller,
                        displayed,
                        selectedRow,
                        selectedCol,
                        offhand,
                        offhandArm,
                        metrics.barLeft,
                        metrics.rowStep);
            }
        } finally {
            GuiCompat.popPose(graphics);
        }
    }

    /** 在布局编辑器中绘制单条快捷栏实时预览（无存档时也能绘制纯贴图框）。 */
    public static void renderEditorBar(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            HotbarRowType row,
            int customX,
            int customY,
            int angleDeg,
            boolean rotateItems,
            LongHotbarConfig config) {
        float scale = customScale(config);
        float anchorX = GuiCompat.guiWidth(mc, graphics) / 2.0F + config.offsetX + customX;
        float anchorY = (float) GuiCompat.guiHeight(mc, graphics) + config.offsetY + customY;

        Player player = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        HotbarController controller = LongHotbarMod.controller();
        boolean hasWorldContext = player != null && mc.gameMode != null && controller != null;
        boolean drawSelection = hasWorldContext
                ? controller.effectiveSelectedRow(controller.displayedRows()) == row
                : row == HotbarRowType.HOTBAR;
        int selectedCol = hasWorldContext ? controller.selectedColumn() : 0;
        HumanoidArm offhandArm = player != null ? player.getMainArm().getOpposite() : HumanoidArm.LEFT;
        Inventory inventory = hasWorldContext ? player.getInventory() : null;

        renderCustomBarInstance(
                graphics,
                mc,
                0.0F,
                player,
                controller,
                inventory,
                row,
                drawSelection,
                selectedCol,
                false,
                offhandArm,
                anchorX,
                anchorY,
                scale,
                angleDeg,
                rotateItems,
                1 + row.ordinal() * SLOTS_PER_BAR);
    }

    /** 在布局编辑器中绘制独立副手槽预览（即使当前副手为空也绘制边框以便拖动）。 */
    public static void renderEditorOffhand(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            int customX,
            int customY,
            int angleDeg,
            boolean rotateItems,
            LongHotbarConfig config) {
        float scale = customScale(config);
        float anchorX = GuiCompat.guiWidth(mc, graphics) / 2.0F + config.offsetX + customX;
        float anchorY = (float) GuiCompat.guiHeight(mc, graphics) + config.offsetY + customY;

        Player player = mc.getCameraEntity() instanceof Player p ? p : mc.player;
        HumanoidArm offhandArm = player != null ? player.getMainArm().getOpposite() : HumanoidArm.LEFT;
        ItemStack offhand = player != null ? player.getOffhandItem() : ItemStack.EMPTY;

        renderCustomOffhandInstance(
                graphics, mc, 0.0F, player, offhand, offhandArm, anchorX, anchorY, scale, angleDeg, rotateItems, 900);
    }

    public static float customScale(LongHotbarConfig config) {
        return (float) Math.max(0.25D, config.scaling);
    }

    /** 计算上方原版 HUD（血量/经验/定位/物品名/ActionBar）需要上移的像素数；未启用或无需避让时返回 0。 */
    public static float computeVerticalHudShift(Minecraft mc) {
        if (!LongHotbarMod.isActive()) {
            return 0.0F;
        }
        if (mc.player == null || mc.gameMode == null || mc.player.isSpectator()) {
            return 0.0F;
        }
        if (!(mc.getCameraEntity() instanceof Player player)) {
            return 0.0F;
        }
        List<HotbarRowType> displayed = LongHotbarMod.controller().displayedRows();
        if (displayed.isEmpty()) {
            return 0.0F;
        }

        LongHotbarConfig config = LongHotbarMod.config();
        int guiWidth = mc.getWindow().getGuiScaledWidth();
        int guiHeight = mc.getWindow().getGuiScaledHeight();
        if (config.layoutMode == HotbarLayoutMode.CUSTOM) {
            return computeCustomHudShift(mc, guiWidth, guiHeight, player, config, displayed);
        }

        LayoutMetrics metrics = computeMetrics(mc, guiWidth, guiHeight, player, config, displayed);

        float centerX = guiWidth / 2.0F;
        float screenLeft = metrics.anchorX + metrics.localLeft * metrics.scale;
        float screenRight = metrics.anchorX + metrics.localRight * metrics.scale;
        if (screenRight <= centerX - CENTER_HUD_HALF_WIDTH || screenLeft >= centerX + CENTER_HUD_HALF_WIDTH) {
            return 0.0F;
        }

        float screenTop = metrics.anchorY + metrics.localTop * metrics.scale;
        float vanillaTop = guiHeight - (float) HOTBAR_HEIGHT;
        return Math.max(0.0F, vanillaTop - screenTop);
    }

    private static float computeCustomHudShift(
            Minecraft mc,
            int guiWidth,
            int guiHeight,
            Player player,
            LongHotbarConfig config,
            List<HotbarRowType> displayed) {
        float scale = customScale(config);
        float centerX = guiWidth / 2.0F;
        float vanillaTop = guiHeight - (float) HOTBAR_HEIGHT;
        float maxShift = 0.0F;

        ItemStack offhand = player.getOffhandItem();
        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        boolean hasOffhand = !offhand.isEmpty();
        boolean hasIndicator = GuiCompat.attackIndicatorStatus(mc) == AttackIndicatorStatus.HOTBAR;

        for (HotbarRowType row : displayed) {
            float anchorX = centerX + config.offsetX + config.customRowX(row);
            float anchorY = (float) guiHeight + config.offsetY + config.customRowY(row);
            float halfLeft = VANILLA_HOTBAR_WIDTH / 2.0F
                    + (row == HotbarRowType.HOTBAR && hasIndicator && offhandArm == HumanoidArm.RIGHT ? 22 : 0);
            float halfRight = VANILLA_HOTBAR_WIDTH / 2.0F
                    + (row == HotbarRowType.HOTBAR && hasIndicator && offhandArm == HumanoidArm.LEFT ? 22 : 0);
            ScreenAabb aabb = computeRotatedAabb(
                    anchorX, anchorY, scale, config.customRowAngle(row), -halfLeft, halfRight, -HOTBAR_HEIGHT, 0.0F);
            if (aabb.right <= centerX - CENTER_HUD_HALF_WIDTH || aabb.left >= centerX + CENTER_HUD_HALF_WIDTH) {
                continue;
            }
            // 仅对位于屏幕底部 HUD 区域内的快捷栏避让，避免放在屏幕顶部的自定义栏把血条顶出画面
            if (aabb.bottom > vanillaTop - 110.0F && aabb.top < guiHeight) {
                maxShift = Math.max(maxShift, vanillaTop - aabb.top);
            }
        }
        if (hasOffhand) {
            float offhandAnchorX = centerX + config.offsetX + config.customOffhandX;
            float offhandAnchorY = (float) guiHeight + config.offsetY + config.customOffhandY;
            ScreenAabb aabb = computeRotatedAabb(
                    offhandAnchorX,
                    offhandAnchorY,
                    scale,
                    config.customOffhandAngle,
                    -OFFHAND_WIDTH / 2.0F,
                    OFFHAND_WIDTH / 2.0F,
                    -(OFFHAND_HEIGHT - 1),
                    1.0F);
            if (aabb.right > centerX - CENTER_HUD_HALF_WIDTH
                    && aabb.left < centerX + CENTER_HUD_HALF_WIDTH
                    && aabb.bottom > vanillaTop - 110.0F
                    && aabb.top < guiHeight) {
                maxShift = Math.max(maxShift, vanillaTop - aabb.top);
            }
        }
        return maxShift;
    }

    private static void renderCustom(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            HotbarController controller,
            LongHotbarConfig config,
            List<HotbarRowType> displayed,
            HotbarRowType selectedRow,
            int selectedCol,
            ItemStack offhand,
            HumanoidArm offhandArm) {
        float scale = customScale(config);
        Inventory inventory = player.getInventory();
        int seed = 1;

        for (HotbarRowType row : displayed) {
            float anchorX = GuiCompat.guiWidth(mc, graphics) / 2.0F + config.offsetX + config.customRowX(row);
            float anchorY = (float) GuiCompat.guiHeight(mc, graphics) + config.offsetY + config.customRowY(row);
            renderCustomBarInstance(
                    graphics,
                    mc,
                    partialTick,
                    player,
                    controller,
                    inventory,
                    row,
                    row == selectedRow,
                    selectedCol,
                    row == HotbarRowType.HOTBAR,
                    offhandArm,
                    anchorX,
                    anchorY,
                    scale,
                    config.customRowAngle(row),
                    config.customRotateItems,
                    seed);
            seed += SLOTS_PER_BAR;
        }

        if (!offhand.isEmpty()) {
            float offhandAnchorX = GuiCompat.guiWidth(mc, graphics) / 2.0F + config.offsetX + config.customOffhandX;
            float offhandAnchorY = (float) GuiCompat.guiHeight(mc, graphics) + config.offsetY + config.customOffhandY;
            renderCustomOffhandInstance(
                    graphics,
                    mc,
                    partialTick,
                    player,
                    offhand,
                    offhandArm,
                    offhandAnchorX,
                    offhandAnchorY,
                    scale,
                    config.customOffhandAngle,
                    config.customRotateItems,
                    seed);
        }
    }

    private static void renderCustomBarInstance(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            HotbarController controller,
            Inventory inventory,
            HotbarRowType row,
            boolean drawSelection,
            int selectedCol,
            boolean drawIndicator,
            HumanoidArm offhandArm,
            float anchorX,
            float anchorY,
            float scale,
            int angleDeg,
            boolean rotateItems,
            int seedStart) {
        int barLeft = -VANILLA_HOTBAR_WIDTH / 2;
        int barTop = -HOTBAR_HEIGHT;
        int normalizedAngle = LongHotbarConfig.normalizeAngle(angleDeg);
        float angleRad = (float) Math.toRadians(normalizedAngle);
        boolean uprightPass = !rotateItems && normalizedAngle != 0;

        pushRotatedPose(graphics, anchorX, anchorY, scale, angleRad);
        try {
            GuiCompat.beginSpriteBlend();
            GuiCompat.blitHotbar(graphics, barLeft, barTop);
            if (drawSelection) {
                GuiCompat.blitHotbarSelection(graphics, barLeft - 1 + selectedCol * SLOT_STEP, barTop - 1);
            }
            if (drawIndicator && !uprightPass) {
                drawAttackIndicator(graphics, mc, offhandArm, barLeft, barLeft + VANILLA_HOTBAR_WIDTH, barTop);
            }
            GuiCompat.endSpriteBlend();
            if (inventory != null && player != null && controller != null && !uprightPass) {
                int seed = seedStart;
                for (int col = 0; col < SLOTS_PER_BAR; col++) {
                    int itemX = barLeft + 3 + col * SLOT_STEP;
                    ItemStack stack = controller.resolveVisualItem(inventory, row, col);
                    extractSlot(graphics, mc, itemX, barTop + 3, partialTick, player, stack, seed++);
                }
            }
        } finally {
            GuiCompat.popPose(graphics);
        }

        if (uprightPass) {
            if (drawIndicator) {
                int indicatorX = offhandArm == HumanoidArm.RIGHT ? barLeft - 22 : barLeft + VANILLA_HOTBAR_WIDTH + 6;
                int indicatorY = barTop + 2;
                float cos = (float) Math.cos(angleRad);
                float sin = (float) Math.sin(angleRad);
                float dx = indicatorX + 9.0F;
                float dy = indicatorY + 9.0F - CUSTOM_PIVOT_Y;
                float cx = anchorX + (dx * cos - dy * sin) * scale;
                float cy = anchorY + (CUSTOM_PIVOT_Y + dx * sin + dy * cos) * scale;
                GuiCompat.pushPose(graphics);
                GuiCompat.translate(graphics, cx, cy);
                if (scale != 1.0F) {
                    GuiCompat.scale(graphics, scale, scale);
                }
                try {
                    drawAttackIndicatorAt(graphics, mc, -9, -9);
                } finally {
                    GuiCompat.popPose(graphics);
                }
            }
            if (inventory != null && player != null && controller != null) {
                int seed = seedStart;
                for (int col = 0; col < SLOTS_PER_BAR; col++) {
                    int itemX = barLeft + 3 + col * SLOT_STEP;
                    ItemStack stack = controller.resolveVisualItem(inventory, row, col);
                    renderUprightSlot(
                            graphics, mc, partialTick, player, stack, seed++, anchorX, anchorY, scale, angleRad, itemX, barTop + 3);
                }
            }
        }
    }

    private static void renderCustomOffhandInstance(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            ItemStack offhand,
            HumanoidArm offhandArm,
            float anchorX,
            float anchorY,
            float scale,
            int angleDeg,
            boolean rotateItems,
            int seed) {
        int normalizedAngle = LongHotbarConfig.normalizeAngle(angleDeg);
        float angleRad = (float) Math.toRadians(normalizedAngle);
        boolean uprightPass = !rotateItems && normalizedAngle != 0;

        pushRotatedPose(graphics, anchorX, anchorY, scale, angleRad);
        try {
            GuiCompat.beginSpriteBlend();
            drawStandaloneOffhandFrame(graphics, offhandArm);
            GuiCompat.endSpriteBlend();
            if (!uprightPass && player != null && !offhand.isEmpty()) {
                extractSlot(graphics, mc, -8, -HOTBAR_HEIGHT + 3, partialTick, player, offhand, seed);
            }
        } finally {
            GuiCompat.popPose(graphics);
        }

        if (uprightPass && player != null && !offhand.isEmpty()) {
            renderUprightSlot(
                    graphics, mc, partialTick, player, offhand, seed, anchorX, anchorY, scale, angleRad, -8, -HOTBAR_HEIGHT + 3);
        }
    }

    public static void pushRotatedPose(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            float anchorX,
            float anchorY,
            float scale,
            float angleRad) {
        GuiCompat.pushPose(graphics);
        GuiCompat.translate(graphics, anchorX, anchorY);
        if (scale != 1.0F) {
            GuiCompat.scale(graphics, scale, scale);
        }
        if (angleRad != 0.0F) {
            GuiCompat.translate(graphics, 0.0F, CUSTOM_PIVOT_Y);
            GuiCompat.rotateZ(graphics, angleRad);
            GuiCompat.translate(graphics, 0.0F, -CUSTOM_PIVOT_Y);
        }
    }

    private static void renderUprightSlot(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            ItemStack stack,
            int seed,
            float anchorX,
            float anchorY,
            float scale,
            float angleRad,
            int localItemX,
            int localItemY) {
        if (stack.isEmpty()) {
            return;
        }
        float cos = (float) Math.cos(angleRad);
        float sin = (float) Math.sin(angleRad);
        float dx = localItemX + 8.0F;
        float dy = (localItemY + 8.0F) - CUSTOM_PIVOT_Y;
        float slotCenterX = anchorX + (dx * cos - dy * sin) * scale;
        float slotCenterY = anchorY + (CUSTOM_PIVOT_Y + dx * sin + dy * cos) * scale;

        GuiCompat.pushPose(graphics);
        GuiCompat.translate(graphics, slotCenterX, slotCenterY);
        if (scale != 1.0F) {
            GuiCompat.scale(graphics, scale, scale);
        }
        try {
            extractSlot(graphics, mc, -8, -8, partialTick, player, stack, seed);
        } finally {
            GuiCompat.popPose(graphics);
        }
    }

    private static ScreenAabb computeRotatedAabb(
            float anchorX,
            float anchorY,
            float scale,
            int angleDeg,
            float localLeft,
            float localRight,
            float localTop,
            float localBottom) {
        int normalized = LongHotbarConfig.normalizeAngle(angleDeg);
        if (normalized == 0) {
            return new ScreenAabb(
                    anchorX + localLeft * scale,
                    anchorY + localTop * scale,
                    anchorX + localRight * scale,
                    anchorY + localBottom * scale);
        }
        float rad = (float) Math.toRadians(normalized);
        float cos = (float) Math.cos(rad);
        float sin = (float) Math.sin(rad);
        float[] xs = {localLeft, localRight};
        float[] ys = {localTop, localBottom};
        float minX = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;
        for (float lx : xs) {
            for (float ly : ys) {
                float dy = ly - CUSTOM_PIVOT_Y;
                float sx = anchorX + (lx * cos - dy * sin) * scale;
                float sy = anchorY + (CUSTOM_PIVOT_Y + lx * sin + dy * cos) * scale;
                if (sx < minX) minX = sx;
                if (sx > maxX) maxX = sx;
                if (sy < minY) minY = sy;
                if (sy > maxY) maxY = sy;
            }
        }
        return new ScreenAabb(minX, minY, maxX, maxY);
    }

    private static void renderVertical(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            HotbarController controller,
            List<HotbarRowType> displayed,
            HotbarRowType selectedRow,
            int selectedCol,
            ItemStack offhand,
            HumanoidArm offhandArm,
            int barLeft,
            int rowStep) {
        int bottomBarTop = -HOTBAR_HEIGHT;
        GuiCompat.beginSpriteBlend();
        for (int rowIdx = 0; rowIdx < displayed.size(); rowIdx++) {
            int barTop = bottomBarTop - rowIdx * rowStep;
            GuiCompat.blitHotbar(graphics, barLeft, barTop);
            if (displayed.get(rowIdx) == selectedRow) {
                GuiCompat.blitHotbarSelection(graphics, barLeft - 1 + selectedCol * SLOT_STEP, barTop - 1);
            }
        }

        drawOffhandFrameAndAttackIndicator(
                graphics, mc, offhand, offhandArm, barLeft, barLeft + VANILLA_HOTBAR_WIDTH, bottomBarTop);
        GuiCompat.endSpriteBlend();

        Inventory inventory = player.getInventory();
        int seed = 1;
        for (int rowIdx = 0; rowIdx < displayed.size(); rowIdx++) {
            HotbarRowType row = displayed.get(rowIdx);
            int itemY = bottomBarTop - rowIdx * rowStep + 3;
            for (int col = 0; col < SLOTS_PER_BAR; col++) {
                int itemX = barLeft + 3 + col * SLOT_STEP;
                ItemStack stack = controller.resolveVisualItem(inventory, row, col);
                extractSlot(graphics, mc, itemX, itemY, partialTick, player, stack, seed++);
            }
        }

        drawOffhandItem(
                graphics, mc, partialTick, player, offhand, offhandArm, barLeft, barLeft + VANILLA_HOTBAR_WIDTH, bottomBarTop, seed);
    }

    private static void renderHorizontal(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            HotbarController controller,
            List<HotbarRowType> displayed,
            HotbarRowType selectedRow,
            int selectedCol,
            ItemStack offhand,
            HumanoidArm offhandArm,
            int barLeft,
            int barWidth) {
        int barTop = -HOTBAR_HEIGHT;
        int totalBars = displayed.size();
        int totalSlots = totalBars * SLOTS_PER_BAR;

        GuiCompat.beginSpriteBlend();
        if (totalBars == 1) {
            GuiCompat.blitHotbar(graphics, barLeft, barTop);
        } else {
            GuiCompat.blitHotbarSlice(graphics, 0, barLeft, barTop, 1);
            for (int s = 0; s < totalSlots; s++) {
                int sliceTexX = 1 + (s % SLOTS_PER_BAR) * SLOT_STEP;
                GuiCompat.blitHotbarSlice(graphics, sliceTexX, barLeft + 1 + s * SLOT_STEP, barTop, SLOT_STEP);
            }
            GuiCompat.blitHotbarSlice(graphics, VANILLA_HOTBAR_WIDTH - 1, barLeft + barWidth - 1, barTop, 1);
        }

        int selectedRowIdx = Math.max(0, displayed.indexOf(selectedRow));
        int selectedFlat = selectedRowIdx * SLOTS_PER_BAR + selectedCol;
        GuiCompat.blitHotbarSelection(graphics, barLeft - 1 + selectedFlat * SLOT_STEP, barTop - 1);

        int barRight = barLeft + barWidth;
        drawOffhandFrameAndAttackIndicator(graphics, mc, offhand, offhandArm, barLeft, barRight, barTop);
        GuiCompat.endSpriteBlend();

        Inventory inventory = player.getInventory();
        int seed = 1;
        int itemY = barTop + 3;
        for (int rowIdx = 0; rowIdx < totalBars; rowIdx++) {
            HotbarRowType row = displayed.get(rowIdx);
            for (int col = 0; col < SLOTS_PER_BAR; col++) {
                int flat = rowIdx * SLOTS_PER_BAR + col;
                int itemX = barLeft + 3 + flat * SLOT_STEP;
                ItemStack stack = controller.resolveVisualItem(inventory, row, col);
                extractSlot(graphics, mc, itemX, itemY, partialTick, player, stack, seed++);
            }
        }

        drawOffhandItem(graphics, mc, partialTick, player, offhand, offhandArm, barLeft, barRight, barTop, seed);
    }

    private static void drawOffhandFrameAndAttackIndicator(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            ItemStack offhand,
            HumanoidArm offhandArm,
            int barLeft,
            int barRight,
            int barTop) {
        if (!offhand.isEmpty()) {
            if (offhandArm == HumanoidArm.LEFT) {
                GuiCompat.blitOffhandLeft(graphics, barLeft - 29, barTop - 1);
            } else {
                GuiCompat.blitOffhandRight(graphics, barRight, barTop - 1);
            }
        }
        drawAttackIndicator(graphics, mc, offhandArm, barLeft, barRight, barTop);
    }

    private static void drawStandaloneOffhandFrame(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            HumanoidArm offhandArm) {
        int spriteY = -HOTBAR_HEIGHT - 1;
        if (offhandArm == HumanoidArm.LEFT) {
            GuiCompat.blitOffhandLeft(graphics, -OFFHAND_WIDTH / 2, spriteY);
        } else {
            GuiCompat.blitOffhandRight(graphics, -OFFHAND_WIDTH / 2 - 7, spriteY);
        }
    }

    private static void drawAttackIndicator(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            HumanoidArm offhandArm,
            int barLeft,
            int barRight,
            int barTop) {
        int x = offhandArm == HumanoidArm.RIGHT ? barLeft - 22 : barRight + 6;
        int y = barTop + 2;
        drawAttackIndicatorAt(graphics, mc, x, y);
    }

    private static void drawAttackIndicatorAt(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            int x,
            int y) {
        if (GuiCompat.attackIndicatorStatus(mc) == AttackIndicatorStatus.HOTBAR && mc.player != null) {
            float attackStrengthScale = mc.player.getAttackStrengthScale(0.0F);
            if (attackStrengthScale < 1.0F) {
                int progress = (int) (attackStrengthScale * 19.0F);
                GuiCompat.beginSpriteBlend();
                GuiCompat.blitAttackIndicatorBg(graphics, x, y);
                GuiCompat.blitAttackIndicatorProgress(graphics, x, y, progress);
                GuiCompat.endSpriteBlend();
            }
        }
    }

    private static void drawOffhandItem(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            float partialTick,
            Player player,
            ItemStack offhand,
            HumanoidArm offhandArm,
            int barLeft,
            int barRight,
            int barTop,
            int seed) {
        if (offhand.isEmpty()) {
            return;
        }
        int itemY = barTop + 3;
        int itemX = offhandArm == HumanoidArm.LEFT ? barLeft - 26 : barRight + 10;
        extractSlot(graphics, mc, itemX, itemY, partialTick, player, offhand, seed);
    }

    private static void extractSlot(
//#if MC >= 12000
            GuiGraphicsExtractor graphics,
//#else
//$$             PoseStack graphics,
//#endif
            Minecraft mc,
            int x,
            int y,
            float partialTick,
            Player player,
            ItemStack stack,
            int seed) {
        if (stack.isEmpty()) {
            return;
        }
        float pop = stack.getPopTime() - partialTick;
        if (pop > 0.0F) {
            float squeeze = 1.0F + pop / 5.0F;
            GuiCompat.pushPose(graphics);
            GuiCompat.translate(graphics, x + 8.0F, y + 12.0F);
            GuiCompat.scale(graphics, 1.0F / squeeze, (squeeze + 1.0F) / 2.0F);
            GuiCompat.translate(graphics, -(x + 8.0F), -(y + 12.0F));
        }

        GuiCompat.drawItem(graphics, player, stack, x, y, seed);
        if (pop > 0.0F) {
            GuiCompat.popPose(graphics);
        }
        GuiCompat.drawItemDecorations(graphics, mc.font, stack, x, y);
    }

    private static LayoutMetrics computeMetrics(
            Minecraft mc,
            int guiWidth,
            int guiHeight,
            Player player,
            LongHotbarConfig config,
            List<HotbarRowType> displayed) {
        boolean horizontal = config.layoutMode == HotbarLayoutMode.HORIZONTAL;
        int totalBars = displayed.size();
        int barWidth = horizontal ? (1 + totalBars * SLOTS_PER_BAR * SLOT_STEP + 1) : VANILLA_HOTBAR_WIDTH;
        int barLeft = -barWidth / 2;
        int rowStep = HOTBAR_HEIGHT + Math.max(0, config.verticalRowGap);

        ItemStack offhand = player.getOffhandItem();
        HumanoidArm offhandArm = player.getMainArm().getOpposite();
        boolean hasOffhand = !offhand.isEmpty();
        boolean hasIndicator = GuiCompat.attackIndicatorStatus(mc) == AttackIndicatorStatus.HOTBAR;

        int extraLeft = (hasOffhand && offhandArm == HumanoidArm.LEFT) ? 29 : (hasIndicator && offhandArm == HumanoidArm.RIGHT ? 22 : 0);
        int extraRight = (hasOffhand && offhandArm == HumanoidArm.RIGHT) ? 29 : (hasIndicator && offhandArm == HumanoidArm.LEFT ? 22 : 0);

        float localLeft = barLeft - extraLeft;
        float localRight = barLeft + barWidth + extraRight;
        float localTop = horizontal ? -HOTBAR_HEIGHT : -(HOTBAR_HEIGHT + (totalBars - 1) * rowStep);

        float scale = (float) Math.max(0.25D, config.scaling);
        if (horizontal && config.autoFitWidth) {
            float maxHalf = Math.max(-localLeft, localRight);
            float availableHalf = Math.max(80.0F, guiWidth / 2.0F - 4.0F);
            if (maxHalf * scale > availableHalf) {
                scale = Math.max(0.35F, availableHalf / maxHalf);
            }
        }

        float anchorX = guiWidth / 2.0F + config.offsetX;
        float anchorY = (float) guiHeight + config.offsetY;
        return new LayoutMetrics(horizontal, barWidth, barLeft, rowStep, scale, anchorX, anchorY, localLeft, localRight, localTop);
    }

    private record ScreenAabb(float left, float top, float right, float bottom) {}

    private record LayoutMetrics(
            boolean horizontal,
            int barWidth,
            int barLeft,
            int rowStep,
            float scale,
            float anchorX,
            float anchorY,
            float localLeft,
            float localRight,
            float localTop) {}
}
