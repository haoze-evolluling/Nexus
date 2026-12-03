# Nexus 安卓端 UI 重构（BakaSU 设计体系）交接文档

> 面向：接手继续实现的 Agent / 开发者
> 更新：2026-12-03
> 当前分支：`main`（BakaSU 重构已合入；原始分阶段计划见 `C:\Users\leeha\.claude\plans\shimmying-greeting-ripple.md`）

---

## 0. 现状

BakaSU 设计体系已全面落地：分段卡片、半透明顶栏（`LargeFlexibleTopAppBar`）、Expressive 动效、液态玻璃底栏、背景图主题。旧 Activity 与旧 `ui/compose` 设置页 / 首页已删除，TV 遥控、Agent 已收敛进主壳；横屏键盘、触控板、手柄按 `colorScheme` 主题化；背景实时模糊及其依赖（haze / miuix-blur）已彻底移除。

信息架构：首页只放功能入口（输入控制 / 遥控与串流 / 快捷工具三组），设备选择与设置入口在顶栏动作；设置根页只放 7 个分类目录，子页承载实际设置项，无线音频设置已从音频页弹窗迁入 `AudioSettingsPage`。

| 验证项 | 状态 |
|---|---|
| `:app:assembleDebug` / `:app:assembleRelease` | 通过 |
| `:app:testDebugUnitTest`（17 项） | 通过 |
| `:app:verifyKotlinLineCount` | 通过 |
| `:app:lintDebug` | 43 个历史遗留 error，非本轮引入，无 baseline |
| 人工验证 | 首页、设置根页及子页、主题高级、TV 未连接、Agent 宏编辑、键盘浅色、手柄浅 / 深色 |
| 未验证 | 背景图持久化、全部底栏组合、触控板全部手势、覆盖安装迁移、API 28 / 33 / 35 矩阵 |

单测：`ThemeRepositoryTest`（10 项）、`BottomBarDestinationTest`（7 项）；JVM 跑 `org.json` 依赖 `testImplementation(libs.json)`。

---

## 1. 构建与验证

```bash
cd android
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:verifyKotlinLineCount
./gradlew :app:assembleRelease          # 发布前
./gradlew :app:lintDebug                # 收尾 / 门禁
```

模拟器（headless AVD `Medium_Phone_API_37.0`）：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am force-stop com.haoze.nexus
adb shell am start -n com.haoze.nexus/.MainActivity
adb shell input tap <x> <y>
adb exec-out screencap -p > /tmp/shot.png
```

注意：仅 `MainActivity` 可直接拉起；键盘 / 触控板 / 手柄 / TV 等横屏界面未导出，需从首页点击进入。截图显示尺寸 900×2000 对应原图 1080×2400，坐标乘 1.2。

---

## 2. 架构

```
ui/design/theme/      ThemeConfig / ThemeColorStyle / ThemePrefs / ThemeRepository /
                      ColorSchemeFactory / ThemeTypography / SystemBarController /
                      CompositionLocals / NexusThemeHolder / NexusTheme /
                      BackgroundLayer + BackgroundRenderState
ui/design/settings/   SegmentedColumn / LazySegmentedColumn / SettingsBaseWidget /
                      Settings{Switch,Choose,Dropdown,JumpPage}Widget / AppBackButton
ui/design/component/  NexusPageScaffold / ScaffoldWindowInsets / SwipeableSnackbarHost /
                      AppDialog / WarningCard / ComponentLocals
ui/navigation/        NexusRoute / NexusNavigator / NexusNavHost / NexusAppState /
                      MainScreen / MainNavigationBar
ui/screen/home/       HomePage
ui/screen/settings/   SettingsPage / AppearanceThemePages / SimpleSettingsPages /
                      BottomBarSettingsPage / AudioSettingsPage / SponsorPages
ui/screen/agent/      AgentPage
ui/audio/             AudioReceiverScreen / AudioReceiverDialogs / AudioDeviceCards
ui/gamepad/           GamepadScreen + Gamepad* 控件 + GamepadSkin
ui/keyboard/          KeyboardScreen / KeyboardView / KeyCap / KeyboardLayouts
ui/touchpad/          TouchpadScreen
ui/data/              SettingsPrefs
ui/compose/           仅剩主壳复用件（见下表）
```

### 关键机制

1. **主壳分页**：`MainScreen` 用 `HorizontalPager` 承载底栏目的地，项来自 `BottomBarPreferences`（2~4 个）。
2. **子页覆盖**：`navigator.canPop == true` 时 **不组合 Pager**，否则透明 Scaffold 会把首页内容透出来（已验证必须如此）；`NexusNavHost` 用 `AnimatedContent` 做左右滑入 + 淡入。
3. **返回顺序**：先 `navigator.pop()`，再「非首页 → 回首页」，最后交给系统退出。
4. **顶栏**：`NexusPageScaffold` 使用 `LargeFlexibleTopAppBar`，容器色固定 `surfaceContainer.copy(cardAlpha)`；项目不含模糊后端与相关依赖。
5. **背景层**：`BackgroundLayer` 负责背景图（Coil）+ 暗化 + 取色种子；触控板玻璃面板用 `surfaceContainerLow` 半透明。
6. **主题持久化**：保留旧键 `theme_mode_index`、`theme_color_style`、`bottom_bar_destinations`；新增 `theme_seed_color_argb`、`theme_use_dynamic_color`、`theme_palette_style`、`theme_dynamic_color_spec`、`theme_custom_background_uri`、`theme_background_dim`、`theme_use_background_seed`、`theme_high_contrast`、`theme_use_builtin_mono`、`theme_bottom_bar_style`、`card_alpha`、`card_custom_background_enabled`、`card_shadow_enabled`。

### 兼容层（勿删）

| 文件 | 原因 |
|---|---|
| `ui/compose/SettingsPreferences.kt` / `ThemeController.kt` | 写旧键时同步 `NexusThemeHolder.config`，设置页「改完立即生效」依赖它；`ThemeController.init` 由 Application 调用 |
| `ui/compose/LegacyThemeColorStyle.kt` | 旧键 `theme_color_style` 的兼容映射枚举 |
| `ui/compose/FloatingNavigationBar.kt` | `MainNavigationBar` 复用的活代码 |
| `ui/compose/NexusApp.kt` | `MainActivity` 入口（45 参数桥接） |
| `ui/compose/Recognition*Repository.kt` / `RecognitionAvatarLoader.kt` | `SponsorPages.kt` 赞助者名单 |
| `ui/compose/AgentScreen.kt` / `TvRemote*` / `CoreCommand.kt` / `TvRemoteAction.kt` | Agent 与 TV 页面及其回调 |
| `ui/compose/MacroEditorAlertDialog.kt` / `DeviceListAlertDialog.kt` / `NexusConfirmationDialog.kt` | 仍在使用的对话框 |

---

## 3. 已知问题

1. **`lintDebug` 未清零**：43 个 error 均为历史遗留（`MissingPermission`、`NewApi`、`CoarseFineLocation`、Compose `LocalContextGetResourceValueCall` 等），如需门禁请清理或建 baseline。
2. **首页列表尾项被底栏遮挡**：`BottomContentPadding = 120.dp`，首屏 "Agent Shortcuts" 会压在悬浮栏下（可滚动）。可加大内边距或给悬浮栏加渐变。
3. **子页返回后首页滚动位置重置**：隐藏 Pager 会销毁页面组合，`HomePage` 的 `LazyListState` 尚未提升。
4. **赞助者名单依赖网络**：离线时为缓存 / 空态，报错走 Snackbar。
5. **等宽字体开关未做**：`theme_use_builtin_mono` 能力已在 Repository / Config，缺 `res/font` 资源与 UI 入口。
6. **`docs/`（小写）与 `Docs/`（大写）目录并存**，本文档位于 `Docs/`；归并前先与仓库所有者确认。

---

## 4. 剩余工作

1. **lint 门禁**：清理 43 个历史 error，或先建 `lint-baseline.xml` 只卡新增问题。
2. **验证矩阵**：
   - API 28 / 33（切换点）/ 35 / 37；
   - 主题：系统 / 浅色 / 深色 / 动态色 / 10 个旧主题色 / 高对比；
   - 背景：选图 → 重启保留 → 清除 → 暗化 0~100%；
   - 底栏：5 个目的地、定制顺序与显隐、2~4 数量限制；
   - 横屏：键位坐标、手柄编辑布局、触控板全部手势；
   - 覆盖安装迁移：旧版非默认设置 → 安装新版 → 旧键与各开关保留。
3. **视觉打磨（可选）**：首页尾项底栏渐变、提升 `HomePage` 的 `LazyListState` 保留滚动位置。

---

## 5. 硬性约束

- 单个 Kotlin 文件 ≤ **600 行**（`verifyKotlinLineCount` 已接入 `check`）。
- 提交用中文 Conventional Commits，保持历史风格；禁止提交未完成或无关修改；任务完成后自动提交。
- 用户可见文案必须同时写入 `values/strings.xml` 与 `values-en/strings.xml`，Compose 内用 `stringResource`。
- 修改 UI 前先对齐现有设计规范（分段卡片、半透明顶栏、Expressive 动效），不要另起风格。
- 遇到不确定的产品 / 视觉方向，先给 2~3 个方案与取舍让用户选择。
- 横屏 HID 交互逻辑冻结，重构只允许改外观（`KeyboardView` / `KeyCap` / `KeyboardLayouts`、`touchpadGestures` 及常量、`GamepadLayoutState`、各控件触摸处理、所有 `sendX` 回调）。
