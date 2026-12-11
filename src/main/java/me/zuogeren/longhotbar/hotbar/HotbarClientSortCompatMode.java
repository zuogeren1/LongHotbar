package me.zuogeren.longhotbar.hotbar;

/** 与 ClientSort 等背包整理模组配合时的换位兼容模式。 */
public enum HotbarClientSortCompatMode {
    /** 不额外发包，直接让 ClientSort 按 LongHotbar 当前视觉布局识别快捷栏与背包槽位。 */
    SLOT_MAPPING,
    /** 打开背包或箱子等容器界面时自动归位行顺序，关闭后再恢复之前的扩展行。 */
    AUTO_RESTORE_ON_SCREEN,
    /** 不做处理，完全按物理槽位 0~8 交由整理模组自行判定。 */
    DISABLED
}
