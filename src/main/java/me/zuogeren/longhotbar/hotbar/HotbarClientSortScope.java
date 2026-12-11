package me.zuogeren.longhotbar.hotbar;

/** ClientSort 判定“快捷栏范围”时覆盖的扩展快捷栏行范围。 */
public enum HotbarClientSortScope {
    /** 仅把真正属于第 1 栏的 9 个槽位视作快捷栏，其余背包行仍作为普通背包参与整理与转移。 */
    FIRST_BAR_ONLY,
    /** 把当前已勾选显示的所有扩展快捷栏行都视作快捷栏，统一按 ClientSort 的快捷栏规则保护。 */
    ALL_DISPLAYED_ROWS
}
