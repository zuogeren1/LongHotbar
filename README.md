# LongHotbar

纯客户端 Fabric 模组（`mod_id`: `long-hotbar`），将背包其余三行直接展示在快捷栏中，支持**纵向堆叠**与**横向无缝超长拼接**，可通过鼠标滚轮跨栏选取并自动切换主手物品。

> 本项目从 `SlimeFunHelper+` 的 `Hotbar` 模块拆分独立，必需前置仅 `Fabric Loader` 与 `Fabric API`；可选安装 `Cloth Config` 与 `Mod Menu` 后，可在模组列表的设置界面直接可视化调整全部选项。

---

## 环境与版本支持

| 项目 | 说明 |
| --- | --- |
| Minecraft | `26.1`（兼容 `26.1` ~ `26.1.x`） / `26.2` / `26.3`（单一源码树同时构建） |
| 运行环境 | Fabric Client（`Fabric Loader >= 0.19.5`，`Java >= 25`，`Fabric API`） |
| 可选前置 | `Cloth Config`、`Mod Menu`（图形化配置界面，未安装时不影响模组正常运行） |
| 开源协议 | [GNU General Public License v3.0 或更高版本（GPL-3.0-or-later）](LICENSE) |

---

## 功能特性

- **多行快捷栏同屏展示**：可独立勾选显示背包底行（`27~35` 格）、中行（`18~26` 格）与顶行（`9~17` 格），最多同时展示 4 栏共 36 格。
- **三种排版模式**：
  - `VERTICAL`（纵向堆叠）：从下往上叠加，自动向上推移原版血条、护甲、饥饿、骑乘条、经验/定位栏、手持物品名与提示文字避免遮挡。
  - `HORIZONTAL`（横向超长）：复用原版贴图无接缝拼成一整条超长快捷栏，副手槽与攻击指示器自动贴到最外侧，支持超宽自动等比缩小。
  - `CUSTOM`（自定义位置）：每一栏（第 1 栏及背包底/中/顶行）与副手栏均可独立拖动到屏幕任意位置，支持可视化拖拽编辑器（带 Shift 吸附对齐与方向键 1px 微调）及配置页坐标微调。
- **四种换手策略（`switchMode`）**：
  - `ROW_SWAP`（整行交换，默认）：切换栏位时所有格子的屏幕位置固定不变，高亮框跨栏移动；关闭时按循环置换自动将所有行归位。
  - `SINGLE_RESTORE`（单格借位）：只临时把目标背包槽借入热键栏，切走或关闭时自动归还。
  - `SINGLE_KEEP`（单格交换）：交换目标格与当前主手格，不自动还原。
  - `ON_USE_CONFIRM`（仅预选）：滚动时只移动高亮框，按下左键/右键使用时才发包切入主手。
- **滚动防抖与数字键习惯**：支持 `debounceMs` 防抖延迟（左/右键瞬间立即生效）、`numberKeysReturnFirstBar` 控制按 `1~9` 是否回到第 1 栏。
- **原版按键绑定**：所有快捷键可在原版「选项 → 按键绑定 → 扩展快捷栏 (LongHotbar)」中自定义（默认未绑定）。

---

## 配置文件

配置文件位于 `config/long-hotbar.json`（首次启动自动生成），可直接编辑：

```json
{
  "enabled": true,
  "layoutMode": "HORIZONTAL",
  "verticalDirection": "TOP_TO_BOTTOM",
  "showBottomRow": true,
  "showMiddleRow": false,
  "showTopRow": false,
  "switchMode": "ROW_SWAP",
  "debounceMs": 100,
  "numberKeysReturnFirstBar": true,
  "autoFitWidth": true,
  "scaling": 1.0,
  "offsetX": 0,
  "offsetY": 0,
  "verticalRowGap": 0,
  "customHotbarX": 0,
  "customHotbarY": 0,
  "customBottomRowX": 0,
  "customBottomRowY": -22,
  "customMiddleRowX": 0,
  "customMiddleRowY": -44,
  "customTopRowX": 0,
  "customTopRowY": -66,
  "customOffhandX": -109,
  "customOffhandY": 0,
  "editorSnapEnabled": true
}
```

---

## 开发构建

在仓库根目录执行（需 JDK 25）：

```powershell
# 三个版本全部编译
./gradlew :26.3:compileJava :26.2:compileJava :26.1:compileJava --console=plain

# 编译打包并汇总全部成品 jar 到 build/libs/
./gradlew buildAndGather --console=plain

# 启动指定版本调试客户端（运行目录在 run/<mc>/）
./gradlew :26.3:runClient --console=plain
```

> 请勿对 `.java` 源码使用自动格式化器，否则会破坏多版本预处理器（`//#if` / `//$$`）注释标记。
