package me.zuogeren.longhotbar.hotbar;

/** 选中非第一栏物品时，将其换到手上的同步策略。 */
public enum HotbarSwitchMode {
    ROW_SWAP,
    SINGLE_RESTORE,
    SINGLE_KEEP,
    ON_USE_CONFIRM
}
