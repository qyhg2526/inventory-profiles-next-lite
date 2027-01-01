# IPN Lite · 一键整理精简版

**模组 ID：`inventory-profiles-next-lite`　简称：IPN Lite　中文名：一键整理精简版**

GitHub 仓库：<https://github.com/qyhg2526/inventory-profiles-next-lite>

一个面向 **Minecraft 26.4.1 / Fabric Loader 0.20.1+ / Java 25+** 的非官方客户端模组，参考 **Inventory Profiles Next（IPN）26.4** 的整理、Move 按钮、鼠标转移与快捷键行为。

> 与 IPN 官方无关。直接使用 IPN 原始的 `gui_buttons.png` 按钮贴图（未修改，见 [NOTICE](NOTICE)）。**3.1.0** 增加存储界面的双侧整理按钮（玩家背包侧红框按钮行），并让整理热键以鼠标所在侧为基准。

### 版本支持现状（请先看）

本文档（`mc-26.1.2` 分支）对应 **Minecraft 26.1.2**。维护目标为 **26.x 全部 7 个官方正式版**：每个版本都有独立源码分支、版本化 JAR 与独立 GitHub Release；不存在一个 JAR 冒充多版本兼容包。1.20–1.21.11 已不在目标范围内。逐版本表见下文「版本支持矩阵」。

## 它做什么

- 在背包、创造模式物品栏的“生存物品栏”标签页，以及工作台、熔炉、高炉、烟熏炉、铁砧、附魔台、村民交易、切石机、锻造台、砂轮、制图台、织布机、信标等所有包含玩家标准 9×3 主物品栏的界面提供整理。
- 在箱子、木桶、潜影盒、漏斗、发射器、投掷器以及其他可识别的完整矩形存储区界面显示**两侧**整理控件：容器侧顶排三个整理按钮加“全部转回玩家”；玩家背包侧底排（红框按钮行）三个整理按钮加“全部转入容器”。容器侧只整理容器；玩家侧只整理玩家主物品栏 27 格；两个 Move 按钮保持各自方向。
- 在非存储界面（工作台、熔炉、铁砧、交易、附魔台等）只提供玩家侧整理按钮，整理玩家主物品栏 27 格；快捷栏、副手、盔甲、合成/烧炼/交易等槽位不动。
- 六种内置整理规则、按行/按列带分组、同类堆叠合并逻辑保持不变。
- **IPN 风格快捷键**：`R` 整理、`R`+`T` 移动物品、`R`+`C` 在游戏中打开设置；按列/按行整理默认未绑定，可自行设置。整理热键**按鼠标所在位置选择目标**：鼠标在容器存储区域时整理容器，在玩家背包/红框按钮行时只整理玩家主物品栏 27 格（IPN `SORT_AT_CURSOR=true`）；移动热键也按鼠标悬停侧决定转移方向。
- **Mod Menu 设置界面**：在模组菜单的 **IPN Lite / 一键整理精简版**条目里打开设置，可点击改键、捕获组合键、清除绑定、重绑修饰键或恢复默认。不装 Mod Menu 也可在游戏中按默认 `R`+`C` 打开同一个设置界面。
- 所有整理与转移都通过向服务端发送原版容器点击 / `QUICK_MOVE` 完成。服务端不需要安装本模组，也不直接修改服务端数据。

## 按钮外观与布局：对齐 IPN 默认设置

- **贴图是 IPN 原图**：直接使用 IPN 26.4 的 256×256 `gui_buttons.png` 图集字节，不重画、不改色；每个按钮是 10×10 像素，悬停时显示图集中原本的蓝色高亮格。成功点击时播放原版按钮点击音效。
- **按钮左右顺序与 IPN 一致**：从左到右是 `整理 / 按列整理 / 按行整理`（以前自绘版本是相反的）。
- 普通背包及其他玩家侧界面：三个按钮组位于 GUI 右下角，与原版 IPN 的默认锚点相同；创造物品栏生存标签页整体左移 18 px 让出标签列。
- 存储容器界面：顶排（容器侧）从左到右是 `整理 / 按列整理 / 按行整理 / 全部转回玩家`，只整理容器；底排（玩家侧，紧贴物品栏标签的红框区域）从左到右是 `整理 / 按列整理 / 按行整理 / 全部转入容器`，其中三个整理按钮只整理玩家主物品栏 27 格。此布局对应 IPN 开启 `SHOW_BUTTONS_BOTH_SIDES=true` 时的排列。
- 悬停提示的文字、颜色、按键图标与 IPN 默认值保持一致：`整理物品栏 / 排序顺序: <规则> / - 滚轮更改排序顺序`；Move 按钮显示 4 条默认修饰键提示。
- 仍保留一个便利差异：IPN 上游按钮只响应左键，本模组的图标**左键与右键**都可触发（鼠标右键不会丢出光标物品）。

## Move 按钮：IPN 默认的 Move Matching 与修饰键

默认（不按修饰键）是 **移动相符物品（Move Matching）**，不是“全部转移”：

| 操作 | 行为 |
| --- | --- |
| 默认点击 Move 按钮 | 只移动**目标侧已经有同种物品存在**的来源堆叠；像箱子里已有的物品才会被玩家的同类物品补满/堆叠。目标完全为空时不移动任何东西。 |
| **按住 Shift**（默认）点击 | **移动全部（Move All）**：来源侧所有符合条件的堆叠都移到目标侧，不再要求目标已有同种物品。 |
| **按住 Alt**（默认）点击 | **包含快捷栏**：玩家一侧额外包含快捷栏 9 格与副手（IPN 的 `Include Hotbar`）。默认不包含快捷栏/副手。 |
| **按住 Ctrl**（默认）点击，或**光标上拿着物品**点击 | **只移动同类（Focus）**：只移动光标中/光标下那一类物品（物品 + 全部数据组件一致）。光标中的堆叠先按原版点击放回玩家物品栏，再移动这一类。把 Ctrl 按在按钮上且光标为空时没有“光标下格子”，不会移动。 |
| **按住 Caps Lock**（默认）点击 | **只补满现有组（Refill）**：只把已有但未满的目标组补到满，不占用空槽，也不移动目标没有的种类。朝玩家移动时与 IPN 一样会把快捷栏/副手纳入补满目标。 |

- 修饰键优先级与 IPN 源码：`Shift`（ALL）> `Ctrl / 手持堆叠`（FOCUS）> `Caps Lock`（REFILL）> 默认 `Matching`；`Alt` 独立决定是否包含快捷栏。以上按键是默认绑定，均可在设置界面「修饰键」页重新绑定。默认值和组合逻辑有 JUnit 单元测试固定。
- 两个方向：右上角 **Move-to-Player** 从容器移到玩家；右下角 **Move-to-Container** 从玩家移到容器。两者共用同一套 IPN 修饰键语义。
- 转移时把来源堆叠整组拿起，优先合并到同类未满组，再使用空格；目标装不下时把剩余部分放回原来源槽，不会丢物品或强制塞入不允许的槽。
- 只操作已识别存储槽与玩家主物品栏（Alt/Refill 时按上表加入快捷栏/副手）。不会把物品塞进合成格、烧炼槽、交易槽、盔甲槽或特殊槽。
- Move 匹配按“物品 + 数据组件完全相同”判断种类；未实现 IPN 的 `ignore_durability` 配置项。

## 鼠标滚轮转移

仅在可识别存储容器的界面上，对真实物品格滚动滚轮生效：

- **默认（无需按键）**：上滚 = 从玩家一侧向容器，转 **1 个**；下滚 = 从容器向玩家一侧，转 **1 个**。按 IPN 默认的绝对方向，不看物品栏在屏幕左侧还是右侧。
- 来源优先选择悬停格（若它在来源侧），否则按槽位顺序找第一个同种堆叠；目标优先补满第一个同类未满组，否则使用第一个可放入的空格。
- **按住 Shift**（默认）**滚动**：把悬停格对应的**一整组**堆叠左键转移到**一个**兼容目标格（先找同类未满组，否则第一个空格）；目标装不完整组时余量放回来源，不跨多个空格铺开。
- **按住 Alt**（默认）**滚动**：玩家一侧包含快捷栏/副手（IPN `Include Hotbar`）。
- **按住 Ctrl**（默认）**滚动**：不接管滚轮，交给原版处理（对应 IPN 的临时禁用卷动）。
- 这些修饰键也可在「修饰键」页改绑；`Shift` 同时用于滑动，但滚轮整组键与 Move All 键是两项独立设置。
- 每次操作都走原版容器点击；不存在直接改本地物品栏的捷径。

## Shift + 左键滑动快速转移

- 在存储容器界面按住 **Shift**，左键按在有物品的格子上并拖过其他格子；每个新进入的非空允许格都会发送一次原版 `QUICK_MOVE`（等同手动 Shift+点击），整组快速转移。
- 支持容器 → 玩家、玩家 → 容器；允许起点是容器存储槽、玩家主物品栏 27 格或快捷栏 9 格。盔甲、副手、合成/烧炼/结果/交易等特殊槽不参与。
- 需要光标为空；拿着光标物品时不启动。松开鼠标、松开 Shift、切换界面即结束。
- 这是连续原版 Shift+点击，因此快捷栏可以作为起点，也可能像手动 Shift+点击一样成为“容器回玩家”时的溢出目标。想要严格不动快捷栏，用 Move/滚轮或把快捷栏拿在光标上再操作。
- 当前是按实际进入的格子触发，未实现 IPN 的整段鼠标轨迹补扫或“慢速滑动”配置；极快地跨过多个格子时可能跳过中间格。

## IPN 快捷键

快捷键由键盘事件统一追踪，只在对应上下文生效；焦点在聊天/搜索等文本输入框、或打开了本模组设置界面时不触发。

| IPN 默认动作 | 默认绑定 | 生效上下文 | 说明 |
| --- | --- | --- | --- |
| `SORT_INVENTORY` 整理物品栏 | `R` | 容器类 GUI | 使用当前规则；**按鼠标位置选侧**：在容器存储区域时整理容器，在玩家背包/红框按钮行时只整理玩家主物品栏 27 格；无容器目标的其他界面整理玩家主物品栏。 |
| `SORT_INVENTORY_IN_COLUMNS` 按列整理 | 未绑定 | 容器类 GUI | 按鼠标所在侧选择容器或玩家主物品栏，再按列整理；使用当前规则。 |
| `SORT_INVENTORY_IN_ROWS` 按行整理 | 未绑定 | 容器类 GUI | 按鼠标所在侧选择容器或玩家主物品栏，再按行整理；使用当前规则。 |
| `MOVE_ALL_ITEMS` 移动物品 | `R` + `T` | 容器类 GUI | 默认 Move Matching；Shift/Alt/Ctrl/Caps Lock 规则与 Move 按钮相同（并遵循下方可改绑的修饰键）。鼠标悬停在容器存储槽上时朝玩家移动，否则朝容器移动（IPN `MOVE_ALL_AT_CURSOR=true`）。 |
| `OPEN_CONFIG_MENU` 打开设置 | `R` + `C` | 游戏中（没有打开界面） | 打开本模组的设置界面；装有 Mod Menu 时也可从模组列表打开。 |

**组合键语义与 IPN 相同**：`R` + `T` 不是“R 或 T”，而是同时按住的组合。默认情况下按 `R` 会先执行整理；保持按住 `R` 再按 `T` 就会接着执行移动物品（与 IPN 默认 R / R,T 的绑定关系一致）。单键热键要求按键集合完全等于绑定；移动物品是 IPN 的 `GUI_EXTRA`，允许前面还有修饰键，所以按住 `Shift` + `R` + `T` 是 Move All。

### 可在设置界面改绑的修饰键

| IPN 设置 | 默认按键 | 用途 |
| --- | --- | --- |
| `INCLUDE_HOTBAR_MODIFIER` | 左 Alt | Move 按钮、移动物品热键、滚轮转移：包含快捷栏和副手 |
| `MOVE_ALL_MODIFIER` | 左 Shift | Move 按钮、移动物品热键：移动全部而不是 Move Matching |
| `MOVE_FOCUS_MACH_MODIFIER` | 左 Ctrl | Move 按钮、移动物品热键：只移动同类/光标焦点 |
| `MOVE_JUST_REFILL_MODIFIER` | Caps Lock | Move 按钮、移动物品热键：只补满未满组 |
| `SCROLL_FULL_STACK` | 左 Shift | 滚轮整组转移 |
| `TEMP_DISABLE` / 滚轮停用 | 左 Ctrl | 滚动时交还原版行为 |

`SCROLL_FULL_STACK` 与 `MOVE_ALL_MODIFIER` 虽然默认都为左 Shift，但彼此独立，可分别改绑。Shift+左键滑动继续使用左 Shift，不随这两项改动。

### Mod Menu 设置界面

- 需要可选的 **Mod Menu**：在模组列表找到 **IPN Lite / 一键整理精简版**（ID `inventory-profiles-next-lite`），点齿轮/配置按钮进入；不装 Mod Menu 时所有快捷键仍可用，也可在游戏中按默认 `R`+`C` 打开同一个设置界面。
- 两页：**快捷键**（5 个动作）和 **修饰键**（6 个按住生效的修饰键）。
- 点击某一行的绑定按钮后，直接按下新按键：单键松开即保存；要设置组合键就同时按住多个键（最多 4 个），全部松开后保存。捕获期间按 `Esc` 取消，按 `Backspace` 清除为未绑定。修饰键页只接受单个按住键；`Backspace` 可取消绑定。
- **恢复默认**：一次恢复全部动作与修饰键为 IPN 默认值。**完成**返回上一界面。
- 每次修改立即写入 `config/inventory-profiles-next-lite-hotkeys.properties` 并立即生效，无需重启。当前整理规则仍单独保存在 `config/inventory-profiles-next-lite.properties`，滚轮切换规则不会覆盖按键配置。首次启动改名版时若只存在旧的 `inventorysort*.properties`，会自动读取并迁移到新文件名。
- 文本文件里动作保存为 GLFW 键码逗号序列（例如 `82,84` = R+T），修饰键保存单个键码，`-1` 或空表示未绑定。一般直接在界面里改即可。

真实客户端测试截图：快捷键页默认值（与 IPN 默认一致）

![快捷键设置默认值](docs/inventory-settings-hotkeys.png)

在界面中把“按列整理”改为 `C`，并用组合键捕获 `J + K` 给“按行整理”：

![快捷键改绑与组合键捕获](docs/inventory-settings-hotkeys-rebound.png)

修饰键页：默认左 Alt、左 Shift、左 Ctrl、Caps Lock，以及单独可改的滚轮整组/停用键：

![修饰键设置页](docs/inventory-settings-modifiers.png)

## 界面预览（真实 Minecraft 26.4.1 客户端测试截图）

鼠标悬停在官方“整理”贴图上（蓝格为原图悬停态），提示文字与 IPN 默认一致：

![整理按钮与 IPN 原始提示文字](docs/inventory-sort-tooltip.png)

按物品名称整理后的玩家主物品栏 27 格：

![整理后的玩家主物品栏](docs/inventory-sort-sorted.png)

存储容器上的双侧官方图标（共 8 个，全部来自 IPN 原图）：顶排容器侧为整理/列整理/行整理/转回玩家；底排玩家侧（红框区域）为整理/列整理/行整理/转入容器：

![容器界面上的双侧 IPN 原图按钮](docs/inventory-sort-chest.png)

悬停整理按钮：

![容器界面的整理提示](docs/inventory-sort-chest-tooltip.png)

悬停 Move 按钮：显示 IPN 默认的 Move Matching、Alt 包含快捷栏、Shift 移动全部、Ctrl 只移同类、Caps Lock 只补满现有组的提示：

![Move 按钮的默认修饰键提示](docs/inventory-sort-move-tooltip.png)

有玩家主物品栏的非存储界面（工作台）：只显示玩家侧三个整理按钮：

![工作台界面上的玩家侧整理按钮](docs/inventory-sort-crafting.png)

创造模式物品栏“生存物品栏”标签页：

![创造物品栏生存标签页上的玩家侧整理按钮](docs/inventory-sort-creative.png)

### 内置整理规则

| 滚轮顺序 | 规则 | 说明 |
| --- | --- | --- |
| 1 | 默认（创造物品栏） | 对应 IPN 的 `default` 主顺序：先按自定义名称，再按创造搜索页顺序；使用当前游戏语言排序 |
| 2 | 物品名称 | 当前语言显示名；数字按数值比较（`Item 2` 在 `Item 10` 前） |
| 3 | 物品 ID | `minecraft:xxx` 字母序 |
| 4 | 物品数字 ID | 注册表数字 ID |
| 5 | 按物品数量降序 | 区域中该种类累计数量（多组/不同耐久合并算），再由默认规则决胜 |
| 6 | 按物品数量升序 | 同上，从少到多 |

切换整理规则时，把鼠标滚轮悬停在 **`整理`** 按钮上（IPN 原始布局里它位于三个整理按钮最左侧）；按行/按列共用当前规则。

### 按行整理 / 按列整理

两种模式先按当前规则排序并合并同类，再把每类放进一个带：按行优先整行/连续行段，按列优先整列/连续列段。具体沿用 IPN `PostActions.groupInRows / groupInColumns` 的带分组。9×3 里三种各一组时，按行各占一行最左，按列各占一列最上；漏斗等一维容器只能是普通整理顺序。

## 当前没有对齐/没有实现的 IPN 部分

本模组仍是 IPN 相关功能的一个独立精简实现，不是完整的 IPN：

- 只移植了与本模组现有功能有关的 IPN 动作热键（整理、按列/按行、移动物品、打开设置）。没有移植投掷、自动补货开关、交易快捷键、Profiles 快捷键、调试快捷键；没有 IPN 的完整配置目录、GUI 编辑器或按服务器配置。
- 没有锁定槽位、自动补货/自动补工具、连续合成、快速重命名、扔出匹配物品/整组投掷。
- 滚轮只实现默认单件、Shift 整组、Alt 包含快捷栏、Ctrl 放行；没有实现 IPN 的 `Z` 留一个、`X` 均匀铺开、`C` 丢弃，以及“光标上拿着堆叠时继续滚轮一次一个/自动抓取下一组”。光标拿着物品时滚轮交还原版。滚轮上下方向固定为 IPN 默认，不提供更换滚轮动作按键或切换方向的设置。
- Shift 滑动未实现轨迹补扫、滑动投掷、连续合成结果槽滑动或慢速模式；仅实现逐格 `QUICK_MOVE`。
- Move 匹配没有 `ignore_durability` 开关；IPN 的“匹配但忽略耐久”等配置未实现。
- 六种整理规则中，默认规则的复杂附魔/药水等专用比较器未全部复刻；其余并列用伤害、显示名、数字 ID、物品 ID、组件字符串做确定性排序；没有自定义规则 DSL。
- 容器识别是“非玩家槽位组成完整矩形”或一维，不包含 IPN 的全部模组专属 hints；非矩形机器界面只走玩家侧整理或忽略，不猜槽位。
- 持久化内容只有当前整理规则 `config/inventory-profiles-next-lite.properties` 和快捷键/修饰键配置 `config/inventory-profiles-next-lite-hotkeys.properties`；没有配置 Profiles、锁定槽位、按钮显示或完整 IPN 配置树。

## 版本支持矩阵

以下为 Mojang 官方 `version_manifest_v2.json` 中 26.x 的 7 个正式版（不含快照/预发布）。这些版本虽属于同一大代，仍存在真实 API 差异，例如 26.1.x 的 `Minecraft.screen` 字段、26.2 及更早的旧鼠标编号/`InputConstants`、26.3–26.4.1 的 GUI 管线变化。每个版本均由对应分支单独编译和测试。

| Minecraft 正式版 | 状态 |
| --- | --- |
| 26.4.1 (`main`) | ✅ 19 个单元测试、两组真实客户端 E2E、全整合包回归；Release `v3.1.0` |
| 26.4 (`mc-26.4`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.4` |
| 26.3 (`mc-26.3`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.3` |
| 26.2 (`mc-26.2`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.2` |
| 26.1.2 (`mc-26.1.2`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.1.2` |
| 26.1.1 (`mc-26.1.1`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.1.1` |
| 26.1 (`mc-26.1`) | ✅ 19 个单元测试、两组真实客户端 E2E；Release `v3.1.0-mc26.1` |

1.20–1.21.11 以及任何快照/预发布/测试版不在支持范围。请只下载与你的 Minecraft 版本完全对应的 JAR：`main` 的 `inventory-profiles-next-lite-3.1.0-mc26.1.2.jar` 用于 26.4.1，其余版本使用带 `-mc<版本>` 后缀的发行资产。每个版本同时提供源码分支与对应 Release 源码包。

## 安装

1. Minecraft **26.4.1**，Fabric Loader 0.20.1+，Java 25+。
2. 将构建出的 `inventory-profiles-next-lite-3.1.0-mc26.1.2.jar` 放进 `.minecraft/mods/`，并移除旧的 `inventory-sort-only-*.jar`，避免两个模组同时提供相同按钮/快捷键。
3. 启动即可。**不需要安装 Fabric API**，也不强制需要 Mod Menu；如果装了 Mod Menu，模组列表里的 IPN Lite（中文环境显示“一键整理精简版”）会提供设置入口。服务端也不需要该模组。

这是纯客户端模组，不注册物品、方块、命令、网络包或服务端代码。

## 构建与测试

要求 Gradle 以 JDK 25 启动（Loom 1.19.7 + MC 26.4.1）。Windows PowerShell：

```powershell
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-25'
# 清掉以前放进 build/run/clientGameTest/mods 的兼容性测试模组，避免它们影响干净环境结果
.\gradlew.bat clean test build compileGametestJava
.\gradlew.bat runClientGameTest
```

产物：`build/libs/inventory-profiles-next-lite-3.1.0-mc26.1.2.jar`。开发客户端还会下载 Mod Menu 22.0.0 以测试可选配置入口；它不会打进发布 JAR。

测试：

- `./gradlew test`：19 个纯 Java JUnit。11 个排序/点击计划属性测试 + 4 个 `MovePolicyTest`（默认 Matching、Shift 优先、Ctrl/手持 FOCUS、Caps Lock REFILL 与快捷栏规则）+ 4 个 `KeyChordTest`（未绑定、GUI 精确匹配、GUI_EXTRA 后缀匹配/Shift+移动、有序 R,C）。
- `./gradlew runClientGameTest`：独立 `gametest` 源集里的真实 26.4.1 客户端 E2E，**不进入发布 JAR**。自动启动单人世界、真实键鼠输入、集成服务端同步槽位，覆盖：
  - 官方 IPN 贴图与默认布局；左键/右键整理；滚轮在整理按钮上切换规则；
  - 普通、按列、按行、按数量降序整理；快捷栏不动；
  - 容器整理与玩家背包互不影响；工作台玩家侧整理；创造模式生存标签整理；
  - 默认 Move Matching：目标已有种类移动、未出现的绿宝石留在玩家、空目标不移动；
  - Shift Move All：连未匹配种类一起移动、空目标可用；不包含快捷栏；
  - Shift+Alt Move All：快捷栏金锭一起进入容器；
  - 光标持物 FOCUS：只移绿宝石并先合并到已有组；
  - Move-to-Player 默认 Matching：只把箱子里的钻石合并回玩家，绿宝石留在箱子；
  - Caps Lock REFILL：用真实合成的 Caps Lock 键盘事件，只补满非满组、余量返回来源、不占空格；
  - 默认滚轮：上滚两次各 1 个入箱、下滚两次各 1 个回玩家并合并；
  - Shift+滚轮：64 个泥土只先填入已有 32 组到 64，剩余 32 返回来源；第二次才整组 32 放入空格；
  - Shift+左键逐格滑动 8 个主物品栏格：全部整组快移到箱子，光标为空、快捷栏不动。
  - 存储界面双侧按钮：点击玩家物品栏标签行（红框）的玩家侧整理按钮只整理玩家主物品栏 27 格，容器里的未整理物品保持不变。
  - **第二组 `HotkeyAndConfigClientGameTest`**：
    - 默认 `R` 在背包界面整理；在箱子界面鼠标位于容器槽时 `R` 只整理箱子、鼠标位于玩家主物品栏槽或红框按钮行时 `R` 只整理玩家 27 格且箱子不变；默认 `R`+`T` 中 R 整理箱子、T 按悬停侧执行 Move Matching；
    - 通过真实 Mod Menu `modmenu` entrypoint 创建设置界面（也用 `R`+`C` 再打开验证）；
    - 在设置界面把按列整理改绑 `C`、把按行整理捕获为 `J + K`；重读磁盘文件后仍保持；关闭界面后按 `C` 实际按列整理背包；
    - 在修饰键页把 Move All 从左 Shift 改成 `G`，重读文件；回游戏按住 `G` 点击 Move 按钮真的执行 Move All；
    - 点击恢复默认后，动作/修饰键与磁盘配置全部回到 IPN 默认。

测试 Fabric API 仅用于开发测试夹具，发布 `fabric.mod.json` 不依赖 API、JAR 内也不含 Fabric API。E2E 需要 OpenGL 桌面环境；截图留在 `build/run/clientGameTest/screenshots/`。

## 项目结构

```text
src/main/java/dev/inventorysort/
  core/          纯 Java 排序算法、分带布局、SortEngine、MovePolicy 与 KeyChord
  client/        26.4.1 胶水：SortButtons(官方图集+布局+提示)、SortingService、
                 TransferService(Matching/All/Focus/Refill+滚轮)、SwipeTransfer、
                 HotkeyManager/HotkeySettings/ModConfigScreen/ModMenuIntegration
  mixin/         AbstractContainerScreen 渲染/点击/拖动/释放、MouseHandler 滚轮、
                 KeyboardHandler 键盘事件
src/test/java/   JUnit（SortEngineTest、MovePolicyTest、KeyChordTest）
src/gametest/    两组真实客户端 E2E（不进入发布 JAR）
src/main/resources/
  fabric.mod.json、Mixin 配置、中英文本地化、官方 IPN gui_buttons.png 原图
docs/            最新 E2E 产生的截图
```

## 许可与致谢

项目采用 **GNU Affero General Public License v3.0 or later（AGPL-3.0-or-later）**，见 [LICENSE](LICENSE) 与 [NOTICE](NOTICE)。

**原始贴图来源**：[Inventory Profiles Next](https://codeberg.org/Inventory-Profiles-Next-Mod/IPN) 26.4 Fabric 2.3.9 的 `assets/inventoryprofilesnext/textures/gui/gui_buttons.png`，逐字节取出放入本项目的 `assets/inventory-profiles-next-lite/textures/gui/gui_buttons.png`（SHA-256 `0fa6974f5addd999a4dfbd55016c111114ecf2a960dab5eb21c343bbe4b40e67`），未修改。IPN 及其贴图的版权归 jsnimda、Plamen K. Kosseff、Mirinimi 及贡献者所有，原项目同样以 AGPL-3.0-or-later 发布；本项目的 [NOTICE](NOTICE) 保留了出处、许可证和文件哈希。

按钮位置、图集切片、提示文字以及 Move/滚轮/滑动手势行为参考 IPN 源码与默认设置后独立实现。未打包 IPN 的 JAR、类文件或其他源代码；Inventory Profiles Next 的名称和商标归其权利人所有，本项目与官方无关。
