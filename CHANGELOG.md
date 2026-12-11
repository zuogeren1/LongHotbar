## LongHotbar 1.1.0

- **Instant Held Item Preview** (`instantVisualHeldItem`, off by default): immediately previews the extended-hotbar selection in first-person hands and the HUD item name tooltip while scrolling, without waiting for debounce or server sync.
- **ClientSort Integration**:
  - Added compatibility modes (`SLOT_MAPPING`, `AUTO_RESTORE_ON_SCREEN`, `DISABLED`) and hotbar protection scope (`FIRST_BAR_ONLY`, `ALL_DISPLAYED_ROWS`).
  - Added automatic post-sort row reordering (`clientSortReorderAfterSort`, on by default) so HUD row mappings align with the sorted backpack order after sorting.
- **Server Sync & Debounce Fixes**:
  - Fixed missed debounced hotbar swaps on quick clicks, drop (`Q`), swap-offhand (`F`), middle-click pick item, number keys, and container screen openings, and added end-of-tick debounce flushing.

## LongHotbar 1.0.0

- Display and directly use 1–3 extra backpack rows (up to 36 slots) on the HUD alongside the main hotbar.
- Three layout modes: **Horizontal Long Bar**, **Vertical Stack** (with automatic vanilla HUD upward shift), and **Custom** (per-row + offhand drag-and-drop visual editor with snapping, grid crosshairs, and arbitrary-angle rotation).
- Four switching strategies: `ROW_SWAP`, `SINGLE_RESTORE`, `SINGLE_KEEP`, and `ON_USE_CONFIRM`, plus configurable swap debounce and middle-click pick-item support.
- Rebindable hold key (`Left Alt` by default) to boost scroll wheel step size (default 3 slots, customizable `1–18`).
- Optional **Cloth Config** + **Mod Menu** settings UI.
- Supports Minecraft `1.18.2`, `1.19.2`, `1.20.1`, `1.20.4`, `1.20.6`, `1.21.1`, `1.21.4`, `1.21.8`, `1.21.11`, `26.1`, `26.2`, `26.3`, and `26.4` (Fabric, client-side only).
