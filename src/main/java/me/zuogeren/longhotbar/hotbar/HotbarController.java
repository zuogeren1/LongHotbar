package me.zuogeren.longhotbar.hotbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.mixin.MultiPlayerGameModeAccessor;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
import net.minecraft.client.Minecraft;
//#if MC >= 12102
import net.minecraft.client.ScrollWheelHandler;
import org.joml.Vector2i;
//#endif
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * 扩展快捷栏的状态机与换手控制器。
 *
 * <p>核心职责：
 * <ul>
 *     <li>维护「视觉栏位 → 当前实际背包物理行」的映射，保证滚轮切行后各格子视觉位置不乱跳；</li>
 *     <li>统一处理滚轮跨栏、1~9 快速跳回第 1 栏与切栏快捷键；</li>
 *     <li>带防抖延迟执行服务器背包交换，并在使用物品期间顺延，避免抢槽位。</li>
 * </ul>
 */
public final class HotbarController {
    private static final int SLOTS_PER_BAR = 9;
    private static final int TOTAL_ROWS = 4;

    private final LongHotbarConfig config;
    private final Minecraft mc = Minecraft.getInstance();
//#if MC >= 12102
    private final ScrollWheelHandler scrollWheelHandler = new ScrollWheelHandler();
//#endif

    /** 下标为 {@link HotbarRowType#initialPhysicalRow()}，值为该行当前实际所在的物理行号 (0..3)。 */
    private final int[] visualRowToPhysicalRow = new int[] {0, 1, 2, 3};

    private HotbarRowType selectedRow = HotbarRowType.HOTBAR;
    private int selectedColumn = 0;

    /** 单格借位模式下记录被借出的热键槽 (0..8) 与对应背包原始槽 (9..35)。 */
    private int borrowedHotbarSlot = -1;
    private int borrowedBackpackInitialSlot = -1;

    /** 延迟防抖任务状态。 */
    private boolean pendingSwap = false;
    private HotbarRowType pendingTargetRow = HotbarRowType.HOTBAR;
    private int pendingTargetColumn = 0;
    private long pendingDeadlineNanos = 0L;

    /** 刚开启时从当前原版选中槽对齐一次，避免首次开启高亮位置错位。 */
    private boolean cursorInitialized = false;

    public HotbarController(LongHotbarConfig config) {
        this.config = config;
    }

    public List<HotbarRowType> displayedRows() {
        List<HotbarRowType> rows = new ArrayList<>(TOTAL_ROWS);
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

    public HotbarRowType selectedRow() {
        return selectedRow;
    }

    public int selectedColumn() {
        return selectedColumn;
    }

    /** 根据当前所选行，返回渲染层应高亮显示的栏位（当所选行被临时隐藏时回落到第 1 栏）。 */
    public HotbarRowType effectiveSelectedRow(List<HotbarRowType> displayed) {
        return displayed.contains(selectedRow) ? selectedRow : HotbarRowType.HOTBAR;
    }

    /** 计算某一格在视觉上应当展示的物理槽位下标（0..35）。 */
    public int resolveVisualInventorySlot(HotbarRowType row, int column) {
        HotbarSwitchMode mode = config.switchMode;
        if (mode == HotbarSwitchMode.SINGLE_RESTORE
                && borrowedHotbarSlot >= 0
                && borrowedBackpackInitialSlot >= SLOTS_PER_BAR) {
            int baseSlot = row.initialPhysicalRow() * SLOTS_PER_BAR + column;
            if (baseSlot == borrowedHotbarSlot) {
                return borrowedBackpackInitialSlot;
            }
            if (baseSlot == borrowedBackpackInitialSlot) {
                return borrowedHotbarSlot;
            }
            return baseSlot;
        }
        if (mode == HotbarSwitchMode.ROW_SWAP || mode == HotbarSwitchMode.ON_USE_CONFIRM) {
            int physicalRow = visualRowToPhysicalRow[row.initialPhysicalRow()];
            return physicalRow * SLOTS_PER_BAR + column;
        }
        return row.initialPhysicalRow() * SLOTS_PER_BAR + column;
    }

    public ItemStack resolveVisualItem(Inventory inventory, HotbarRowType row, int column) {
        int slot = resolveVisualInventorySlot(row, column);
        if (slot < 0 || slot >= Inventory.INVENTORY_SIZE) {
            return ItemStack.EMPTY;
        }
        return inventory.getItem(slot);
    }

    /**
     * 每帧渲染前同步一次状态：确保模块刚开启时高亮与玩家当前主手槽对齐，
     * 并在未挂起防抖时把外部改动的物理槽同步到 HUD。
     */
    public void syncCursorForRender(LocalPlayer player) {
        if (player == null) {
            return;
        }
        int vanillaSelected = clampSlot(GuiCompat.selectedSlot(player.getInventory()));
        if (!cursorInitialized) {
            cursorInitialized = true;
            selectedRow = HotbarRowType.HOTBAR;
            selectedColumn = vanillaSelected;
            return;
        }
        if (pendingSwap) {
            return;
        }
        HotbarSwitchMode mode = config.switchMode;
        if (mode == HotbarSwitchMode.ROW_SWAP
                && visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] == 0) {
            selectedColumn = vanillaSelected;
        } else if (mode == HotbarSwitchMode.SINGLE_RESTORE
                && selectedRow == HotbarRowType.HOTBAR
                && borrowedHotbarSlot < 0) {
            selectedColumn = vanillaSelected;
        } else if (mode == HotbarSwitchMode.SINGLE_KEEP && selectedRow == HotbarRowType.HOTBAR) {
            selectedColumn = vanillaSelected;
        }
    }

    public void onEnable() {
        resetStateOnly();
        if (mc.player != null) {
            selectedRow = HotbarRowType.HOTBAR;
            selectedColumn = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
            cursorInitialized = true;
        }
    }

    public void onDisable() {
        pendingSwap = false;
        restoreBorrowedOrRowsOnDisable();
        resetStateOnly();
    }

    public void onResetWorldOrPlayer() {
        pendingSwap = false;
        resetStateOnly();
        if (mc.player != null) {
            selectedColumn = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
            cursorInitialized = true;
        }
    }

    /** 一键重置视觉映射，直接重新对齐当前真实背包排布（不发任何背包交换包）。 */
    public boolean resetVisualMappingToPhysical() {
        if (!isInGameContext()) {
            return false;
        }
        pendingSwap = false;
        resetIdentityMapping();
        borrowedHotbarSlot = -1;
        borrowedBackpackInitialSlot = -1;
        selectedRow = HotbarRowType.HOTBAR;
        selectedColumn = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
        cursorInitialized = true;
        return true;
    }

//#if MC >= 12102
    public void onMouseScroll(double xOffset, double yOffset) {
        if (!LongHotbarMod.isActive() || !isInGameContext()) {
            return;
        }
        if (ClientScreens.hasScreenOrOverlay(mc) || mc.player.isSpectator()) {
            return;
        }

        boolean discrete = mc.options.discreteMouseScroll().get();
        double sensitivity = mc.options.mouseWheelSensitivity().get();
        double scaledX = (discrete ? Math.signum(xOffset) : xOffset) * sensitivity;
        double scaledY = (discrete ? Math.signum(yOffset) : yOffset) * sensitivity;
        Vector2i wheelXY = scrollWheelHandler.onMouseScroll(scaledX, scaledY);
        if (wheelXY.x == 0 && wheelXY.y == 0) {
            return;
        }
        int wheel = wheelXY.y == 0 ? -wheelXY.x : wheelXY.y;
        advanceByWheel(wheel);
    }
//#else
//$$     public boolean onLegacyMouseWheel(double direction) {
//$$         if (!LongHotbarMod.isActive() || !isInGameContext()) {
//$$             return false;
//$$         }
//$$         if (ClientScreens.hasScreenOrOverlay(mc) || mc.player.isSpectator()) {
//$$             return false;
//$$         }
//$$         int wheel = (int) Math.round(direction);
//$$         if (wheel != 0) {
//$$             advanceByWheel(wheel);
//$$         }
//$$         return true;
//$$     }
//#endif

    /** 响应键盘 1~9 快捷键；返回 true 表示已由控制器完全接管，无需原版再重复 setSelectedSlot。 */
    public boolean onNumberKeySelect(int slot) {
        if (!LongHotbarMod.isActive() || !isInGameContext() || mc.player.isSpectator()) {
            return false;
        }
        int col = clampSlot(slot);
        if (config.numberKeysReturnFirstBar) {
            pendingSwap = false;
            selectedRow = HotbarRowType.HOTBAR;
            selectedColumn = col;
            HotbarSwitchMode mode = config.switchMode;
            if (mode == HotbarSwitchMode.ROW_SWAP || mode == HotbarSwitchMode.ON_USE_CONFIRM) {
                if (visualRowToPhysicalRow[0] != 0) {
                    if (!executeRowSwapToFront(HotbarRowType.HOTBAR, col)) {
                        scheduleImmediateRetry(HotbarRowType.HOTBAR, col);
                    }
                    return true;
                }
            } else if (mode == HotbarSwitchMode.SINGLE_RESTORE && borrowedHotbarSlot >= 0) {
                if (!returnBorrowedSlot()) {
                    scheduleImmediateRetry(HotbarRowType.HOTBAR, col);
                }
            }
            applyVanillaSelectedSlot(col);
            return true;
        }

        selectedColumn = col;
        if (config.switchMode == HotbarSwitchMode.ROW_SWAP
                && visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] != 0) {
            if (!executeRowSwapToFront(selectedRow, col)) {
                scheduleImmediateRetry(selectedRow, col);
            }
            return true;
        }
        if (visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] == 0 && borrowedHotbarSlot < 0) {
            applyVanillaSelectedSlot(col);
        }
        return true;
    }

    /**
     * 响应中键拾取方块/实体（Pick Item）：若目标物品已位于当前展示的扩展快捷栏中，
     * 直接将选中框移动至该物品所在栏位并立即切换过去，避免原版服务端将背包物品强行抽换到当前热键槽。
     *
     * @return true 表示已由控制器接管并取消原版拾取发包；false 表示放行原版逻辑
     */
    public boolean onPickBlockOrEntity() {
        if (!LongHotbarMod.isActive() || !isInGameContext() || mc.player.isSpectator()) {
            return false;
        }
        if (ClientScreens.hasScreenOrOverlay(mc)) {
            return false;
        }
        // 创造模式按住 Ctrl 拾取方块实体数据时，保留原版逻辑以获取完整 NBT 数据
        if (GuiCompat.hasInfiniteMaterials(mc.player) && GuiCompat.hasControlDown(mc)) {
            return false;
        }

        ItemStack target = resolvePickTarget();
        if (target.isEmpty()) {
            return false;
        }

        List<HotbarRowType> displayed = displayedRows();
        if (displayed.isEmpty()) {
            return false;
        }
        Inventory inventory = mc.player.getInventory();

        // 若当前选中格已匹配目标物品，无需任何切换
        if (displayed.contains(selectedRow)) {
            ItemStack current = resolveVisualItem(inventory, selectedRow, selectedColumn);
            if (!current.isEmpty() && GuiCompat.isSameItemSameData(current, target)) {
                return true;
            }
        }

        // 优先在当前物理热键行 (0..8) 内查找，仅移动列选中框而无需换行
        for (HotbarRowType row : displayed) {
            for (int col = 0; col < SLOTS_PER_BAR; col++) {
                int visualSlot = resolveVisualInventorySlot(row, col);
                if (visualSlot >= 0 && visualSlot < SLOTS_PER_BAR) {
                    ItemStack stack = inventory.getItem(visualSlot);
                    if (!stack.isEmpty() && GuiCompat.isSameItemSameData(stack, target)) {
                        selectRowAndColumn(row, col, true);
                        return true;
                    }
                }
            }
        }

        // 若在其余已展示的扩展快捷栏行中，直接将选中框移动到该物品所在位置
        for (HotbarRowType row : displayed) {
            for (int col = 0; col < SLOTS_PER_BAR; col++) {
                ItemStack stack = resolveVisualItem(inventory, row, col);
                if (!stack.isEmpty() && GuiCompat.isSameItemSameData(stack, target)) {
                    selectRowAndColumn(row, col, true);
                    return true;
                }
            }
        }

        return false;
    }

    private ItemStack resolvePickTarget() {
        HitResult hitResult = mc.hitResult;
        if (hitResult == null || hitResult.getType() == HitResult.Type.MISS) {
            return ItemStack.EMPTY;
        }
        if (hitResult instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = mc.level.getBlockState(pos);
            return GuiCompat.cloneBlockItem(mc.level, pos, state);
        }
        if (hitResult instanceof EntityHitResult entityHit) {
            ItemStack pick = entityHit.getEntity().getPickResult();
            return pick == null ? ItemStack.EMPTY : pick;
        }
        return ItemStack.EMPTY;
    }

    /** 在攻击或使用物品前（Minecraft#handleKeybinds 之前）立即冲刷挂起的交换或预选状态。 */
    public void onPreHandleInput() {
        if (!LongHotbarMod.isActive() || !isInGameContext() || mc.player.isSpectator()) {
            return;
        }
        if (ClientScreens.hasScreenOrOverlay(mc)) {
            return;
        }
        boolean wantAction = mc.options.keyAttack.isDown() || mc.options.keyUse.isDown();
        if (!wantAction) {
            return;
        }
        if (pendingSwap) {
            flushPendingSwap();
            return;
        }
        if (config.switchMode == HotbarSwitchMode.ON_USE_CONFIRM
                && visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] != 0) {
            executeRowSwapToFront(selectedRow, selectedColumn);
        }
    }

    public void tick() {
        if (!LongHotbarMod.isActive() || !isInGameContext()) {
            return;
        }
        List<HotbarRowType> displayed = displayedRows();
        if (!displayed.contains(selectedRow)) {
            selectRowAndColumn(HotbarRowType.HOTBAR, selectedColumn, true);
        }

        if (pendingSwap && System.nanoTime() >= pendingDeadlineNanos) {
            flushPendingSwap();
        }
    }

    public boolean stepDisplayedRow(int delta) {
        if (!LongHotbarMod.isActive() || !isInGameContext() || mc.player.isSpectator()) {
            return false;
        }
        if (ClientScreens.hasScreenOrOverlay(mc)) {
            return false;
        }
        List<HotbarRowType> ordered = scrollOrderedRows();
        if (ordered.size() <= 1) {
            return false;
        }
        int currentRowIdx = Math.max(0, ordered.indexOf(selectedRow));
        int nextRowIdx = Math.floorMod(currentRowIdx + delta, ordered.size());
        selectRowAndColumn(ordered.get(nextRowIdx), selectedColumn, false);
        return true;
    }

    public void onSwitchModeChanged() {
        if (!isInGameContext()) {
            return;
        }
        pendingSwap = false;
        if (borrowedHotbarSlot >= 0) {
            returnBorrowedSlot();
        }
        if (config.switchMode == HotbarSwitchMode.SINGLE_KEEP && visualRowToPhysicalRow[0] != 0) {
            executeRowSwapToFront(HotbarRowType.HOTBAR, clampSlot(GuiCompat.selectedSlot(mc.player.getInventory())));
        }
    }

    private void advanceByWheel(int wheel) {
        if (wheel == 0) {
            return;
        }
        List<HotbarRowType> ordered = scrollOrderedRows();
        int totalSlots = ordered.size() * SLOTS_PER_BAR;
        int currentRowIdx = Math.max(0, ordered.indexOf(selectedRow));
        int flatIndex = currentRowIdx * SLOTS_PER_BAR + selectedColumn;
        int step = LongHotbarMod.isBoostScrollDown() ? Math.max(1, config.boostScrollStep) : 1;
        int delta = -Integer.signum(wheel) * step;
        int nextFlatIndex = Math.floorMod(flatIndex + delta, totalSlots);
        int nextRowIdx = nextFlatIndex / SLOTS_PER_BAR;
        int nextCol = nextFlatIndex % SLOTS_PER_BAR;
        selectRowAndColumn(ordered.get(nextRowIdx), nextCol, false);
    }

    /** 按当前排版与纵向移动方向返回滚轮遍历的栏位顺序（正序 +1 沿该列表向后移动，反序 -1 向前移动）。 */
    private List<HotbarRowType> scrollOrderedRows() {
        List<HotbarRowType> rows = displayedRows();
        if (config.layoutMode == HotbarLayoutMode.VERTICAL
                && config.verticalDirection == HotbarVerticalDirection.TOP_TO_BOTTOM) {
            Collections.reverse(rows);
        }
        return rows;
    }

    private void selectRowAndColumn(HotbarRowType targetRow, int targetCol, boolean forceImmediate) {
        targetCol = clampSlot(targetCol);
        HotbarSwitchMode mode = config.switchMode;

        if (mode == HotbarSwitchMode.ROW_SWAP && visualRowToPhysicalRow[targetRow.initialPhysicalRow()] == 0) {
            pendingSwap = false;
            selectedRow = targetRow;
            selectedColumn = targetCol;
            applyVanillaSelectedSlot(targetCol);
            return;
        }

        if (mode == HotbarSwitchMode.ON_USE_CONFIRM) {
            if (visualRowToPhysicalRow[targetRow.initialPhysicalRow()] == 0) {
                applyVanillaSelectedSlot(targetCol);
            }
            pendingSwap = false;
            selectedRow = targetRow;
            selectedColumn = targetCol;
            return;
        }

        selectedRow = targetRow;
        selectedColumn = targetCol;

        if (mode == HotbarSwitchMode.SINGLE_KEEP) {
            if (targetRow == HotbarRowType.HOTBAR) {
                applyVanillaSelectedSlot(targetCol);
            } else {
                int invSlot = targetRow.initialPhysicalRow() * SLOTS_PER_BAR + targetCol;
                int hotbarSlot = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
                if (executeSingleSlotSwap(invSlot, hotbarSlot)) {
                    selectedRow = HotbarRowType.HOTBAR;
                    selectedColumn = hotbarSlot;
                    applyVanillaSelectedSlot(hotbarSlot);
                }
            }
            return;
        }

        int debounce = forceImmediate ? 0 : Math.max(0, config.debounceMs);
        if (debounce == 0) {
            pendingSwap = false;
            if (!executeSwapForMode(mode, targetRow, targetCol)) {
                scheduleImmediateRetry(targetRow, targetCol);
            }
        } else {
            pendingSwap = true;
            pendingTargetRow = targetRow;
            pendingTargetColumn = targetCol;
            pendingDeadlineNanos = System.nanoTime() + debounce * 1_000_000L;
        }
    }

    private void flushPendingSwap() {
        HotbarRowType targetRow = pendingTargetRow;
        int targetCol = pendingTargetColumn;
        HotbarSwitchMode mode = config.switchMode;
        if (executeSwapForMode(mode, targetRow, targetCol)) {
            pendingSwap = false;
        }
    }

    private boolean executeSwapForMode(HotbarSwitchMode mode, HotbarRowType targetRow, int targetCol) {
        return switch (mode) {
            case ROW_SWAP -> executeRowSwapToFront(targetRow, targetCol);
            case SINGLE_RESTORE -> executeSingleBorrowToHand(targetRow, targetCol);
            case SINGLE_KEEP, ON_USE_CONFIRM -> true;
        };
    }

    private boolean executeRowSwapToFront(HotbarRowType targetRow, int targetCol) {
        int targetInitialRow = targetRow.initialPhysicalRow();
        int currentPhysicalRow = visualRowToPhysicalRow[targetInitialRow];
        if (currentPhysicalRow == 0) {
            applyVanillaSelectedSlot(targetCol);
            return true;
        }
        if (!canSendInventoryPackets()) {
            return false;
        }
        AbstractContainerMenu handler = mc.player.inventoryMenu;
        Inventory inventory = mc.player.getInventory();
        int holderInitialRow = findInitialRowAtPhysical(0);

        for (int i = 0; i < SLOTS_PER_BAR; i++) {
            int backpackInvSlot = currentPhysicalRow * SLOTS_PER_BAR + i;
            OptionalInt screenSlot = handler.findSlot(inventory, backpackInvSlot);
            if (screenSlot.isEmpty()) {
                return false;
            }
            GuiCompat.swapSlot(mc, handler.containerId, screenSlot.getAsInt(), i, mc.player);
        }

        if (holderInitialRow >= 0) {
            visualRowToPhysicalRow[holderInitialRow] = currentPhysicalRow;
        }
        visualRowToPhysicalRow[targetInitialRow] = 0;
        applyVanillaSelectedSlot(targetCol);
        return true;
    }

    private boolean executeSingleBorrowToHand(HotbarRowType targetRow, int targetCol) {
        if (targetRow == HotbarRowType.HOTBAR) {
            if (borrowedHotbarSlot >= 0 && !returnBorrowedSlot()) {
                return false;
            }
            applyVanillaSelectedSlot(targetCol);
            return true;
        }
        if (!canSendInventoryPackets()) {
            return false;
        }
        int targetBackpackSlot = targetRow.initialPhysicalRow() * SLOTS_PER_BAR + targetCol;
        int borrowSlot = chooseBorrowHotbarSlot();
        AbstractContainerMenu handler = mc.player.inventoryMenu;
        Inventory inventory = mc.player.getInventory();

        OptionalInt nextTargetScreenSlot = handler.findSlot(inventory, targetBackpackSlot);
        if (nextTargetScreenSlot.isEmpty()) {
            return false;
        }

        if (borrowedHotbarSlot >= 0 && borrowedBackpackInitialSlot >= SLOTS_PER_BAR) {
            OptionalInt oldBackScreenSlot = handler.findSlot(inventory, borrowedBackpackInitialSlot);
            if (oldBackScreenSlot.isPresent()) {
                GuiCompat.swapSlot(
                        mc, handler.containerId, oldBackScreenSlot.getAsInt(), borrowedHotbarSlot, mc.player);
            }
            borrowedHotbarSlot = -1;
            borrowedBackpackInitialSlot = -1;
        }

        OptionalInt refreshedTargetScreenSlot = handler.findSlot(inventory, targetBackpackSlot);
        if (refreshedTargetScreenSlot.isEmpty()) {
            return false;
        }
        GuiCompat.swapSlot(mc, handler.containerId, refreshedTargetScreenSlot.getAsInt(), borrowSlot, mc.player);

        borrowedHotbarSlot = borrowSlot;
        borrowedBackpackInitialSlot = targetBackpackSlot;
        applyVanillaSelectedSlot(borrowSlot);
        return true;
    }

    private boolean executeSingleSlotSwap(int invSlot, int hotbarSlot) {
        if (!canSendInventoryPackets()) {
            return false;
        }
        AbstractContainerMenu handler = mc.player.inventoryMenu;
        OptionalInt screenSlot = handler.findSlot(mc.player.getInventory(), invSlot);
        if (screenSlot.isEmpty()) {
            return false;
        }
        GuiCompat.swapSlot(mc, handler.containerId, screenSlot.getAsInt(), hotbarSlot, mc.player);
        return true;
    }

    private boolean returnBorrowedSlot() {
        if (borrowedHotbarSlot < 0 || borrowedBackpackInitialSlot < SLOTS_PER_BAR) {
            borrowedHotbarSlot = -1;
            borrowedBackpackInitialSlot = -1;
            return true;
        }
        if (!canSendInventoryPackets()) {
            return false;
        }
        AbstractContainerMenu handler = mc.player.inventoryMenu;
        OptionalInt screenSlot = handler.findSlot(mc.player.getInventory(), borrowedBackpackInitialSlot);
        if (screenSlot.isEmpty()) {
            return false;
        }
        GuiCompat.swapSlot(mc, handler.containerId, screenSlot.getAsInt(), borrowedHotbarSlot, mc.player);
        borrowedHotbarSlot = -1;
        borrowedBackpackInitialSlot = -1;
        return true;
    }

    private void restoreBorrowedOrRowsOnDisable() {
        if (!canSendInventoryPackets()) {
            return;
        }
        if (borrowedHotbarSlot >= 0) {
            returnBorrowedSlot();
        }
        for (int guard = 0; guard < TOTAL_ROWS + 2; guard++) {
            int holderAtZero = findInitialRowAtPhysical(0);
            if (holderAtZero > 0) {
                int occupantInHolderHome = findInitialRowAtPhysical(holderAtZero);
                if (occupantInHolderHome < 0 || occupantInHolderHome == holderAtZero) {
                    break;
                }
                if (!executeRowSwapToFront(HotbarRowType.byInitialPhysicalRow(occupantInHolderHome), selectedColumn)) {
                    break;
                }
                continue;
            }
            int mismatched = -1;
            for (int r = 1; r < TOTAL_ROWS; r++) {
                if (visualRowToPhysicalRow[r] != r) {
                    mismatched = r;
                    break;
                }
            }
            if (mismatched < 0) {
                break;
            }
            if (!executeRowSwapToFront(HotbarRowType.byInitialPhysicalRow(mismatched), selectedColumn)) {
                break;
            }
        }
        if (visualRowToPhysicalRow[0] != 0) {
            executeRowSwapToFront(HotbarRowType.HOTBAR, clampSlot(GuiCompat.selectedSlot(mc.player.getInventory())));
        }
    }

    private int chooseBorrowHotbarSlot() {
        if (borrowedHotbarSlot >= 0 && borrowedHotbarSlot < SLOTS_PER_BAR) {
            return borrowedHotbarSlot;
        }
        return mc.player == null ? 0 : clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
    }

    private boolean canSendInventoryPackets() {
        if (!isInGameContext() || mc.player.isSpectator()) {
            return false;
        }
        if (ClientScreens.hasScreenOrOverlay(mc)) {
            return false;
        }
        if (mc.player.isUsingItem()) {
            return false;
        }
        AbstractContainerMenu handler = mc.player.containerMenu;
        return handler == mc.player.inventoryMenu && handler.getCarried().isEmpty();
    }

    private void applyVanillaSelectedSlot(int slot) {
        if (mc.player == null || mc.gameMode == null) {
            return;
        }
        int clamped = clampSlot(slot);
        GuiCompat.setSelectedSlot(mc.player.getInventory(), clamped);
        ((MultiPlayerGameModeAccessor) mc.gameMode).longHotbar$ensureHasSentCarriedItem();
    }

    private void scheduleImmediateRetry(HotbarRowType targetRow, int targetCol) {
        pendingSwap = true;
        pendingTargetRow = targetRow;
        pendingTargetColumn = targetCol;
        pendingDeadlineNanos = System.nanoTime();
    }

    private int findInitialRowAtPhysical(int physicalRow) {
        for (int i = 0; i < TOTAL_ROWS; i++) {
            if (visualRowToPhysicalRow[i] == physicalRow) {
                return i;
            }
        }
        return -1;
    }

    private boolean isInGameContext() {
        return mc.player != null && mc.level != null && mc.gameMode != null;
    }

    private void resetStateOnly() {
        resetIdentityMapping();
        borrowedHotbarSlot = -1;
        borrowedBackpackInitialSlot = -1;
        selectedRow = HotbarRowType.HOTBAR;
        selectedColumn = 0;
        cursorInitialized = false;
    }

    private void resetIdentityMapping() {
        for (int i = 0; i < TOTAL_ROWS; i++) {
            visualRowToPhysicalRow[i] = i;
        }
    }

    private static int clampSlot(int slot) {
        return Math.max(0, Math.min(SLOTS_PER_BAR - 1, slot));
    }
}
