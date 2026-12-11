package me.zuogeren.longhotbar.hotbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalInt;
import me.zuogeren.longhotbar.LongHotbarMod;
import me.zuogeren.longhotbar.config.LongHotbarConfig;
import me.zuogeren.longhotbar.mixin.KeyMappingAccessor;
import me.zuogeren.longhotbar.mixin.MultiPlayerGameModeAccessor;
import me.zuogeren.longhotbar.util.ClientScreens;
import me.zuogeren.longhotbar.util.GuiCompat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
//#if MC >= 12102
import net.minecraft.client.ScrollWheelHandler;
import org.joml.Vector2i;
//#endif
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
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

    /** 容器界面打开前暂存的扩展栏状态（用于开启“打开容器自动归位”时在关闭后复原）。 */
    private boolean hasSavedScreenRestore = false;
    private HotbarRowType savedRowBeforeScreen = HotbarRowType.HOTBAR;
    private int savedColBeforeScreen = 0;
    private int savedFrontRowBeforeScreen = 0;
    private boolean savedHadBorrowBeforeScreen = false;

    /** ClientSort 整理结束后的视觉行重排挂起状态。 */
    private boolean pendingReorderAfterClientSort = false;
    private boolean pendingReorderHotbarScope = false;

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
     * 返回当前扩展快捷栏选中的视觉主手物品（用于第一人称手持与 HUD 物品名称的即时预览，
     * 无需等待防抖延迟或服务端同步）。
     */
    public ItemStack resolveVisualSelectedItem(LocalPlayer player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        if (!LongHotbarMod.isActive()
                || !config.instantVisualHeldItem
                || player.isSpectator()
                || (player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND)) {
            return player.getMainHandItem();
        }
        HotbarRowType row = effectiveSelectedRow(displayedRows());
        int slot = resolveVisualInventorySlot(row, selectedColumn);
        if (slot < 0 || slot >= Inventory.INVENTORY_SIZE) {
            return player.getMainHandItem();
        }
        return player.getInventory().getItem(slot);
    }

    /**
     * 每帧渲染前同步一次状态：确保模块刚开启时高亮与玩家当前主手槽对齐，
     * 并在未挂起防抖时把外部改动的物理槽同步到 HUD。
     */
    public void syncCursorForRender(LocalPlayer player) {
        if (player == null) {
            return;
        }
        flushPendingClientSortReorder();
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
        if (mode == HotbarSwitchMode.ROW_SWAP) {
            if (visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] == 0) {
                selectedColumn = vanillaSelected;
            } else if (!hasSavedScreenRestore) {
                resyncSelectionToPhysicalFront();
            }
        } else if (mode == HotbarSwitchMode.SINGLE_RESTORE) {
            if (selectedRow == HotbarRowType.HOTBAR && borrowedHotbarSlot < 0) {
                selectedColumn = vanillaSelected;
            } else if (borrowedHotbarSlot < 0 && !hasSavedScreenRestore) {
                resyncSelectionToPhysicalFront();
            }
        } else if (mode == HotbarSwitchMode.SINGLE_KEEP) {
            if (selectedRow == HotbarRowType.HOTBAR) {
                selectedColumn = vanillaSelected;
            } else {
                resyncSelectionToPhysicalFront();
            }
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
        hasSavedScreenRestore = false;
        pendingReorderAfterClientSort = false;
        restoreBorrowedOrRowsOnDisable();
        resetStateOnly();
    }

    public void onResetWorldOrPlayer() {
        pendingSwap = false;
        hasSavedScreenRestore = false;
        pendingReorderAfterClientSort = false;
        resetStateOnly();
        if (mc.player != null) {
            selectedColumn = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
            cursorInitialized = true;
        }
    }

    /**
     * 在即将打开容器界面前调用：清理挂起防抖，并在“打开容器自动归位”模式下
     * 使用当前活动菜单将换位/借位槽位临时还原到原始物理排布。
     */
    public void onContainerScreenOpening(Screen nextScreen) {
        if (!(nextScreen instanceof AbstractContainerScreen<?>)) {
            return;
        }
        if (!LongHotbarMod.isActive()
                || !isInGameContext()
                || mc.player.isSpectator()) {
            pendingSwap = false;
            return;
        }
        boolean autoRestore =
                config.clientSortCompatMode == HotbarClientSortCompatMode.AUTO_RESTORE_ON_SCREEN
                        && !(nextScreen instanceof CreativeModeInventoryScreen);
        if (autoRestore) {
            AbstractContainerMenu menu = mc.player.containerMenu;
            if (!canSendMenuPackets(menu)) {
                if (pendingSwap) {
                    pendingSwap = false;
                    resyncSelectionToPhysicalFront();
                }
                return;
            }
            if (pendingSwap) {
                if (!hasSavedScreenRestore) {
                    savedRowBeforeScreen = pendingTargetRow;
                    savedColBeforeScreen = clampSlot(pendingTargetColumn);
                    savedFrontRowBeforeScreen = Math.max(0, findInitialRowAtPhysical(0));
                    savedHadBorrowBeforeScreen =
                            config.switchMode == HotbarSwitchMode.SINGLE_RESTORE
                                    && pendingTargetRow != HotbarRowType.HOTBAR;
                }
                pendingSwap = false;
                if (hasSwappedPhysicalState()) {
                    if (restoreAllSwappedToIdentity(menu, savedColBeforeScreen)) {
                        hasSavedScreenRestore = true;
                        selectedRow = HotbarRowType.HOTBAR;
                        selectedColumn = clampSlot(savedColBeforeScreen);
                        applyVanillaSelectedSlot(selectedColumn);
                    }
                } else if (savedRowBeforeScreen != HotbarRowType.HOTBAR || savedHadBorrowBeforeScreen) {
                    hasSavedScreenRestore = true;
                    selectedRow = HotbarRowType.HOTBAR;
                    selectedColumn = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
                } else {
                    selectedRow = HotbarRowType.HOTBAR;
                    selectedColumn = clampSlot(savedColBeforeScreen);
                    applyVanillaSelectedSlot(selectedColumn);
                }
                return;
            }
            if (!hasSwappedPhysicalState()) {
                return;
            }
            if (!hasSavedScreenRestore) {
                savedRowBeforeScreen = selectedRow;
                savedColBeforeScreen = selectedColumn;
                savedFrontRowBeforeScreen = Math.max(0, findInitialRowAtPhysical(0));
                savedHadBorrowBeforeScreen = borrowedHotbarSlot >= 0;
            }
            if (restoreAllSwappedToIdentity(menu, savedColBeforeScreen)) {
                hasSavedScreenRestore = true;
                selectedRow = HotbarRowType.HOTBAR;
                selectedColumn = clampSlot(savedColBeforeScreen);
                applyVanillaSelectedSlot(selectedColumn);
            }
            return;
        }

        if (pendingSwap && !flushPendingSwap()) {
            pendingSwap = false;
            resyncSelectionToPhysicalFront();
        }
    }

    /** 容器界面关闭回到游戏主画面后，若此前执行过临时归位，则恢复玩家原本选中的扩展栏。 */
    public void onContainerScreenClosed() {
        flushPendingClientSortReorder();
        if (!hasSavedScreenRestore || ClientScreens.current(mc) != null) {
            return;
        }
        HotbarRowType targetRow = savedRowBeforeScreen;
        int targetCol = clampSlot(savedColBeforeScreen);
        int targetFrontRow = savedFrontRowBeforeScreen;
        boolean hadBorrow = savedHadBorrowBeforeScreen;
        hasSavedScreenRestore = false;

        if (!LongHotbarMod.isActive() || !isInGameContext() || mc.player.isSpectator()) {
            return;
        }
        HotbarSwitchMode mode = config.switchMode;
        if (mode == HotbarSwitchMode.ROW_SWAP) {
            selectedRow = targetRow;
            selectedColumn = targetCol;
            if (!executeRowSwapToFront(targetRow, targetCol)) {
                scheduleImmediateRetry(targetRow, targetCol);
            }
        } else if (mode == HotbarSwitchMode.ON_USE_CONFIRM) {
            selectedRow = targetRow;
            selectedColumn = targetCol;
            if (targetFrontRow > 0) {
                HotbarRowType frontRow = HotbarRowType.byInitialPhysicalRow(targetFrontRow);
                if (!executeRowSwapToFront(frontRow, targetCol)) {
                    scheduleImmediateRetry(frontRow, targetCol);
                }
            } else {
                applyVanillaSelectedSlot(targetCol);
            }
        } else if (mode == HotbarSwitchMode.SINGLE_RESTORE) {
            selectedRow = targetRow;
            selectedColumn = targetCol;
            if (hadBorrow && targetRow != HotbarRowType.HOTBAR) {
                if (!executeSingleBorrowToHand(targetRow, targetCol)) {
                    scheduleImmediateRetry(targetRow, targetCol);
                }
            } else {
                applyVanillaSelectedSlot(targetCol);
            }
        }
    }

    /**
     * 供 ClientSort 判定某个容器槽位是否属于“快捷栏”：
     * 未开启兼容、非玩家背包槽位或处于非背包标签的创造模式面板时返回 null，交由 ClientSort 原逻辑处理。
     */
    public Boolean resolveClientSortHotbarSlot(Slot slot) {
        if (!LongHotbarMod.isActive() || !isInGameContext() || slot == null) {
            return null;
        }
        if (config.clientSortCompatMode == HotbarClientSortCompatMode.DISABLED) {
            return null;
        }
        if (!(slot.container instanceof Inventory)) {
            return null;
        }
        if (ClientScreens.current(mc) instanceof CreativeModeInventoryScreen creative
                && !hasCreativeBackpackSlots(creative)) {
            return null;
        }
        int containerSlot = slot.getContainerSlot();
        if (containerSlot < 0 || containerSlot >= TOTAL_ROWS * SLOTS_PER_BAR) {
            return null;
        }
        int visualRow = resolveVisualRowAtPhysicalSlot(containerSlot);
        if (config.clientSortHotbarScope == HotbarClientSortScope.ALL_DISPLAYED_ROWS) {
            return displayedRows().contains(HotbarRowType.byInitialPhysicalRow(visualRow));
        }
        return visualRow == 0;
    }

    /** 在 ClientSort 开始执行玩家背包整理时登记，待其操作队列结束后同步重排视觉行顺序。 */
    public void onClientSortOperatorStarted(Object operator) {
        if (!LongHotbarMod.isActive()
                || !config.clientSortReorderAfterSort
                || !isInGameContext()) {
            return;
        }
        Slot originSlot = HotbarClientSortState.getOriginSlot(operator);
        if (originSlot == null || !(originSlot.container instanceof Inventory)) {
            return;
        }
        int containerSlot = originSlot.getContainerSlot();
        if (containerSlot < 0 || containerSlot >= TOTAL_ROWS * SLOTS_PER_BAR) {
            return;
        }
        Boolean resolved = resolveClientSortHotbarSlot(originSlot);
        pendingReorderHotbarScope =
                resolved != null ? resolved.booleanValue() : containerSlot < SLOTS_PER_BAR;
        pendingReorderAfterClientSort = true;
    }

    private void flushPendingClientSortReorder() {
        if (!pendingReorderAfterClientSort || HotbarClientSortState.isOperatingClient()) {
            return;
        }
        boolean targetHotbarScope = pendingReorderHotbarScope;
        pendingReorderAfterClientSort = false;
        reorderVisualRowsAfterSort(targetHotbarScope);
    }

    private void reorderVisualRowsAfterSort(boolean targetHotbarScope) {
        if (!LongHotbarMod.isActive() || !config.clientSortReorderAfterSort || !isInGameContext()) {
            return;
        }
        if (config.switchMode != HotbarSwitchMode.ROW_SWAP
                && config.switchMode != HotbarSwitchMode.ON_USE_CONFIRM) {
            return;
        }
        int[] fillOrder = {1, 2, 3, 0};
        List<Integer> targetVisualRows = new ArrayList<>(TOTAL_ROWS);
        List<Integer> targetPhysicalRows = new ArrayList<>(TOTAL_ROWS);
        for (int row : fillOrder) {
            if (isVisualRowClientSortHotbar(row) == targetHotbarScope) {
                targetVisualRows.add(row);
            }
            int mappedInitial = findInitialRowAtPhysical(row);
            boolean physIsHotbar = mappedInitial >= 0
                    ? isVisualRowClientSortHotbar(mappedInitial)
                    : (row == 0);
            if (physIsHotbar == targetHotbarScope) {
                targetPhysicalRows.add(row);
            }
        }
        if (targetVisualRows.size() > 1 && targetVisualRows.size() == targetPhysicalRows.size()) {
            for (int i = 0; i < targetVisualRows.size(); i++) {
                visualRowToPhysicalRow[targetVisualRows.get(i)] = targetPhysicalRows.get(i);
            }
        }
        int frontInitial = findInitialRowAtPhysical(0);
        if (frontInitial >= 0 && !pendingSwap) {
            selectedRow = HotbarRowType.byInitialPhysicalRow(frontInitial);
        }
    }

    private boolean isVisualRowClientSortHotbar(int initialRow) {
        if (config.clientSortCompatMode != HotbarClientSortCompatMode.DISABLED
                && config.clientSortHotbarScope == HotbarClientSortScope.ALL_DISPLAYED_ROWS) {
            return displayedRows().contains(HotbarRowType.byInitialPhysicalRow(initialRow));
        }
        return initialRow == 0;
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

        selectRowAndColumn(selectedRow, col, true);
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
        boolean attackOrUse = isKeyTriggered(mc.options.keyAttack) || isKeyTriggered(mc.options.keyUse);
        boolean itemAction =
                attackOrUse
                        || isKeyTriggered(mc.options.keyDrop)
                        || isKeyTriggered(mc.options.keySwapOffhand)
                        || isKeyTriggered(mc.options.keyPickItem);
        if (pendingSwap) {
            if (itemAction || System.nanoTime() >= pendingDeadlineNanos) {
                flushPendingSwap();
            }
            return;
        }
        if (attackOrUse
                && config.switchMode == HotbarSwitchMode.ON_USE_CONFIRM
                && visualRowToPhysicalRow[selectedRow.initialPhysicalRow()] != 0) {
            executeRowSwapToFront(selectedRow, selectedColumn);
        }
    }

    public void tick() {
        flushPendingClientSortReorder();
        if (!LongHotbarMod.isActive() || !isInGameContext()) {
            return;
        }
        List<HotbarRowType> displayed = displayedRows();
        if (!displayed.contains(selectedRow)) {
            selectRowAndColumn(HotbarRowType.HOTBAR, selectedColumn, true);
        }

        flushDuePendingSwap();
    }

    public void flushDuePendingSwap() {
        if (!LongHotbarMod.isActive() || !isInGameContext()) {
            return;
        }
        if (pendingSwap && System.nanoTime() >= pendingDeadlineNanos) {
            flushPendingSwap();
        }
    }

    private static boolean isKeyTriggered(KeyMapping key) {
        return key != null && (key.isDown() || ((KeyMappingAccessor) key).longHotbar$getClickCount() > 0);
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
            pendingSwap = false;
            if (targetRow == HotbarRowType.HOTBAR) {
                applyVanillaSelectedSlot(targetCol);
            } else if (!executeSingleKeepToHand(targetRow, targetCol)) {
                scheduleImmediateRetry(targetRow, targetCol);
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

    private boolean flushPendingSwap() {
        HotbarRowType targetRow = pendingTargetRow;
        int targetCol = pendingTargetColumn;
        HotbarSwitchMode mode = config.switchMode;
        if (executeSwapForMode(mode, targetRow, targetCol)) {
            pendingSwap = false;
            return true;
        }
        return false;
    }

    private boolean executeSwapForMode(HotbarSwitchMode mode, HotbarRowType targetRow, int targetCol) {
        return switch (mode) {
            case ROW_SWAP -> executeRowSwapToFront(targetRow, targetCol);
            case SINGLE_RESTORE -> executeSingleBorrowToHand(targetRow, targetCol);
            case SINGLE_KEEP -> executeSingleKeepToHand(targetRow, targetCol);
            case ON_USE_CONFIRM -> true;
        };
    }

    private boolean executeSingleKeepToHand(HotbarRowType targetRow, int targetCol) {
        if (targetRow == HotbarRowType.HOTBAR) {
            applyVanillaSelectedSlot(targetCol);
            return true;
        }
        if (!canSendInventoryPackets()) {
            return false;
        }
        int invSlot = targetRow.initialPhysicalRow() * SLOTS_PER_BAR + targetCol;
        int hotbarSlot = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
        if (!executeSingleSlotSwap(invSlot, hotbarSlot)) {
            return false;
        }
        selectedRow = HotbarRowType.HOTBAR;
        selectedColumn = hotbarSlot;
        applyVanillaSelectedSlot(hotbarSlot);
        return true;
    }

    private void resyncSelectionToPhysicalFront() {
        if (mc.player == null) {
            return;
        }
        int vanillaSelected = clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
        HotbarSwitchMode mode = config.switchMode;
        if (mode == HotbarSwitchMode.ROW_SWAP) {
            int frontInitial = findInitialRowAtPhysical(0);
            selectedRow = frontInitial >= 0 ? HotbarRowType.byInitialPhysicalRow(frontInitial) : HotbarRowType.HOTBAR;
            selectedColumn = vanillaSelected;
        } else if (mode == HotbarSwitchMode.SINGLE_RESTORE) {
            if (borrowedHotbarSlot >= 0 && borrowedBackpackInitialSlot >= SLOTS_PER_BAR) {
                selectedRow = HotbarRowType.byInitialPhysicalRow(borrowedBackpackInitialSlot / SLOTS_PER_BAR);
                selectedColumn = borrowedBackpackInitialSlot % SLOTS_PER_BAR;
            } else {
                selectedRow = HotbarRowType.HOTBAR;
                selectedColumn = vanillaSelected;
            }
        } else if (mode == HotbarSwitchMode.SINGLE_KEEP) {
            selectedRow = HotbarRowType.HOTBAR;
            selectedColumn = vanillaSelected;
        }
    }

    private boolean executeRowSwapToFront(HotbarRowType targetRow, int targetCol) {
        if (!canSendInventoryPackets()) {
            return false;
        }
        return executeRowSwapToFrontUsingMenu(mc.player.inventoryMenu, targetRow, targetCol);
    }

    private boolean executeRowSwapToFrontUsingMenu(
            AbstractContainerMenu handler, HotbarRowType targetRow, int targetCol) {
        int targetInitialRow = targetRow.initialPhysicalRow();
        int currentPhysicalRow = visualRowToPhysicalRow[targetInitialRow];
        if (currentPhysicalRow == 0) {
            applyVanillaSelectedSlot(targetCol);
            return true;
        }
        if (!canSendMenuPackets(handler)) {
            return false;
        }
        Inventory inventory = mc.player.getInventory();
        int holderInitialRow = findInitialRowAtPhysical(0);
        int[] screenSlots = new int[SLOTS_PER_BAR];

        for (int i = 0; i < SLOTS_PER_BAR; i++) {
            int backpackInvSlot = currentPhysicalRow * SLOTS_PER_BAR + i;
            OptionalInt screenSlot = handler.findSlot(inventory, backpackInvSlot);
            if (screenSlot.isEmpty()) {
                return false;
            }
            screenSlots[i] = screenSlot.getAsInt();
        }
        for (int i = 0; i < SLOTS_PER_BAR; i++) {
            GuiCompat.swapSlot(mc, handler.containerId, screenSlots[i], i, mc.player);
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
        if (!canSendInventoryPackets()) {
            return false;
        }
        return returnBorrowedSlotUsingMenu(mc.player.inventoryMenu);
    }

    private boolean returnBorrowedSlotUsingMenu(AbstractContainerMenu handler) {
        if (borrowedHotbarSlot < 0 || borrowedBackpackInitialSlot < SLOTS_PER_BAR) {
            borrowedHotbarSlot = -1;
            borrowedBackpackInitialSlot = -1;
            return true;
        }
        if (!canSendMenuPackets(handler)) {
            return false;
        }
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
        int fallbackCol = mc.player == null ? selectedColumn : clampSlot(GuiCompat.selectedSlot(mc.player.getInventory()));
        restoreAllSwappedToIdentity(mc.player.inventoryMenu, fallbackCol);
    }

    private boolean restoreAllSwappedToIdentity(AbstractContainerMenu handler, int fallbackCol) {
        if (!canSendMenuPackets(handler)) {
            return false;
        }
        if (borrowedHotbarSlot >= 0 && !returnBorrowedSlotUsingMenu(handler)) {
            return false;
        }
        for (int guard = 0; guard < TOTAL_ROWS + 2; guard++) {
            int holderAtZero = findInitialRowAtPhysical(0);
            if (holderAtZero > 0) {
                int occupantInHolderHome = findInitialRowAtPhysical(holderAtZero);
                if (occupantInHolderHome < 0 || occupantInHolderHome == holderAtZero) {
                    break;
                }
                if (!executeRowSwapToFrontUsingMenu(
                        handler, HotbarRowType.byInitialPhysicalRow(occupantInHolderHome), fallbackCol)) {
                    return false;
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
            if (!executeRowSwapToFrontUsingMenu(handler, HotbarRowType.byInitialPhysicalRow(mismatched), fallbackCol)) {
                return false;
            }
        }
        if (visualRowToPhysicalRow[0] != 0) {
            return executeRowSwapToFrontUsingMenu(handler, HotbarRowType.HOTBAR, fallbackCol);
        }
        return true;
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

    private boolean canSendMenuPackets(AbstractContainerMenu handler) {
        if (!isInGameContext() || mc.player.isSpectator() || handler == null) {
            return false;
        }
        return handler == mc.player.containerMenu && handler.getCarried().isEmpty();
    }

    private boolean hasSwappedPhysicalState() {
        if (borrowedHotbarSlot >= 0) {
            return true;
        }
        for (int i = 0; i < TOTAL_ROWS; i++) {
            if (visualRowToPhysicalRow[i] != i) {
                return true;
            }
        }
        return false;
    }

    private int resolveVisualRowAtPhysicalSlot(int containerSlot) {
        int physRow = containerSlot / SLOTS_PER_BAR;
        HotbarSwitchMode mode = config.switchMode;
        if (mode == HotbarSwitchMode.ROW_SWAP || mode == HotbarSwitchMode.ON_USE_CONFIRM) {
            int initialRow = findInitialRowAtPhysical(physRow);
            return initialRow >= 0 ? initialRow : physRow;
        }
        if (mode == HotbarSwitchMode.SINGLE_RESTORE
                && borrowedHotbarSlot >= 0
                && borrowedBackpackInitialSlot >= SLOTS_PER_BAR) {
            if (containerSlot == borrowedHotbarSlot) {
                return borrowedBackpackInitialSlot / SLOTS_PER_BAR;
            }
            if (containerSlot == borrowedBackpackInitialSlot) {
                return 0;
            }
        }
        return physRow;
    }

    private static boolean hasCreativeBackpackSlots(CreativeModeInventoryScreen creative) {
        for (Slot slot : creative.getMenu().slots) {
            if (slot.container instanceof Inventory
                    && slot.getContainerSlot() >= SLOTS_PER_BAR
                    && slot.getContainerSlot() < TOTAL_ROWS * SLOTS_PER_BAR) {
                return true;
            }
        }
        return false;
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
