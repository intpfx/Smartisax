# Smartisax Kotlin 原生 Shell 与 Bottom Sheet 迁移设计

日期：2026-07-21

状态：已获用户设计批准，待实施计划

目标分支：`codex/kotlin-native-dock`

## 1. 背景

SmartisaxShell 当前把 MapLibre 地图与 Dock 一起渲染在同一个 WebView 中。Dock
拖拽通过 JavaScript 在每个动画帧修改元素高度，会触发布局、绘制与 WebView
合成；在 Smartisan R2 的 90 Hz 屏幕上，实机诊断已观察到拖拽闪烁、空白和显著
掉帧。

现有应用层同时包含 16 个项目自有 Java 文件，共约 10,315 行。主要入口和运行时
组件包括：

- `ShellActivity`
- `ShellBridge`
- `DevicePortalService` 与 `PortalBootReceiver`
- Agent Runtime、Provider、Action、Config 与 One Step Controller
- Accessibility、输入、截图、投屏和 WebRTC Runtime

本次迁移不只替换拖拽算法，而是把 Dock 从 WebView 中完整移出，并将所有可维护的
项目自有 Android 应用代码迁移到 Kotlin。

## 2. 目标

1. Dock 全部使用 Kotlin 原生 Android View 实现。
2. 使用 Material `BottomSheetBehavior` 提供折叠、半高、展开、速度吸附和嵌套滚动。
3. WebView 仅承载 MapLibre 地图，不再渲染或控制 Dock。
4. 将项目自有 Activity、Service、Receiver、Agent、Portal、Accessibility、输入、
   截图、投屏和 WebRTC 控制代码全部迁移为 Kotlin。
5. 拆分 `ShellBridge` 单体，原生 UI 通过类型化接口调用系统能力，不经过 JSON 或
   JavaScript。
6. 单个功能失败只能局部降级，不能导致整个 Dock 空白、透明或失去交互。
7. 迁移过程中保持外部 Portal、Agent 和 WebRTC 协议兼容。
8. 通过离线、自动化和 Smartisan R2 实机证据证明功能、稳定性与性能。

## 3. 非目标与保留边界

- 不重写第三方 WebRTC AAR 或其中的 Java/native 实现。
- 不重写 MapLibre JavaScript 引擎；地图仍由 WebView/WebGL 渲染。
- 不重写 Android Framework、Material Components 或 Smartisan 系统服务。
- 不在语言迁移过程中顺带更改 Portal HTTP、WebRTC DataChannel 或模型 API 协议。
- 不以 Compose 重建界面；本次使用 Android Views，降低依赖体积和 WebView 混合层
  的接入复杂度。
- Bash/Python ROM 构建、验证和刷机脚本不属于 Android 应用源码迁移范围。
- 本设计不授权刷写、重启、卸载、清理数据或其他实机写操作；这些操作继续受项目
  的逐步确认门禁约束。

最终验收时，`apps/SmartisaxShell/src` 下项目自有 `.java` 文件数量必须为 0。
依赖库内部包含 Java 字节码不违反该边界。

## 4. 总体架构

应用根视图改为 `CoordinatorLayout`：

```text
ShellActivity
└── CoordinatorLayout
    ├── MapWebViewHost
    │   └── WebView / MapLibre
    ├── NativeDockView
    │   ├── DragHandle
    │   ├── SearchHeader
    │   └── RecyclerView
    └── SmartisaxTouchMarkerView
```

`NativeDockView` 绑定 Material `BottomSheetBehavior`。地图和 Dock 是两个独立原生
View 子树：地图 renderer 失败、页面重载或断网时，Dock 仍保持绘制、状态和交互。

### 4.1 Kotlin 应用图

使用显式构造的 `SmartisaxAppGraph` 管理依赖，避免在迁移期引入大型依赖注入框架：

```text
ShellViewModel
├── QuickControlsController
├── BrightnessController
├── WirelessAdbController
├── ThemeController
├── HeadingController
├── PortalController
├── AgentController
└── MapCommandGateway
```

Controller 面向 Kotlin 类型返回状态和错误；平台私有接口集中在 `platform` 包中，
不泄漏到 View 或 ViewModel。

### 4.2 地图边界

地图资产改为 map-only 页面。删除 Dock DOM、Dock CSS、拖拽逻辑以及 Portal/Agent/
快捷开关轮询代码。

保留最小化 `MapJsBridge`：

- JavaScript 向 Kotlin 报告 map ready、map error 和定位状态。
- Kotlin 通过 `MapCommandGateway` 请求地图重定位、更新航向或更新主题。
- Bridge 只在受信任的 `file:///android_asset/shell/` 页面挂载。
- 外部 URL 不获得任何原生接口。

## 5. 模块划分

建议最终包结构：

```text
com.smartisax.browser
├── app
│   └── SmartisaxAppGraph.kt
├── ui/shell
│   ├── ShellActivity.kt
│   ├── ShellViewModel.kt
│   ├── DockUiState.kt
│   ├── DockIntent.kt
│   ├── NativeDockView.kt
│   └── DockAdapter.kt
├── map
│   ├── MapWebViewHost.kt
│   ├── MapJsBridge.kt
│   └── MapCommandGateway.kt
├── controls
│   ├── QuickControlsController.kt
│   ├── BrightnessController.kt
│   ├── WirelessAdbController.kt
│   ├── ThemeController.kt
│   └── HeadingController.kt
├── portal
│   ├── DevicePortalService.kt
│   ├── PortalBootReceiver.kt
│   ├── PortalServer.kt
│   ├── WebRtcSessionManager.kt
│   └── ProjectionFrameSource.kt
├── agent
│   ├── SmartisaxAgentRuntime.kt
│   ├── SmartisaxAgentProvider.kt
│   ├── SmartisaxAgentProviders.kt
│   ├── SmartisaxAgentAction.kt
│   ├── SmartisaxAgentConfig.kt
│   └── SmartisaxOneStepController.kt
├── accessibility
│   └── SmartisaxAccessibilityService.kt
└── platform
    ├── BinderGateway.kt
    ├── RootCommandExecutor.kt
    ├── SettingsGateway.kt
    ├── InputController.kt
    ├── ScreenCapture.kt
    └── ProjectionCapture.kt
```

现有约 2,479 行 `SmartisaxWebRtcRuntime` 和约 1,844 行
`DevicePortalService` 在保持协议不变的前提下按会话、传输、投屏和服务生命周期拆分。
拆分必须以特征测试为前置条件，不能与协议变更合并。

## 6. 状态流与线程模型

### 6.1 单向状态流

`ShellViewModel` 暴露 `StateFlow<DockUiState>`。原生 View 只做两件事：

1. 将用户操作转换为 `DockIntent`。
2. 根据最新 `DockUiState` 渲染。

`DockUiState` 是不可变聚合状态，至少包含：

- Bottom Sheet 状态与滚动状态
- 快捷开关与亮度
- 主题和语言
- Wireless ADB
- Portal
- Agent 配置、执行状态与 transcript
- 地图 ready/error/location 状态
- 各功能的 busy、stale 和 error 状态

原生 UI 与 Controller 之间不传递 JSON 字符串。JSON 仅保留在 Portal HTTP、模型
API、兼容配置和 Map JS 外部边界。

### 6.2 并发

- ViewModel 使用 `SupervisorJob`，一个子任务失败不会取消其他功能。
- Binder、root、网络、截图、WebRTC 和磁盘操作全部离开主线程。
- UI 更新只能发生在主线程。
- 每个快捷开关按 key 串行执行，重复点击在当前操作完成前合并或拒绝。
- 亮度拖拽使用合并更新；只提交最新值，避免每个触摸点都写系统设置。
- Portal 和 Agent 启停分别串行，避免并发 start/stop 竞态。
- 所有外部调用设置有意义的超时，并把超时转换为类型化错误。

迁移初期允许保留现有经过实机验证的 Thread/Handler/Executor 语义。不能为了“更像
Kotlin”同时把所有运行时改成 coroutine；并发模型优化必须在行为等价迁移通过后
逐模块进行。

### 6.3 状态刷新

- Activity `onResume` 时刷新一次可见状态。
- Settings 状态优先使用 `ContentObserver` 或系统回调。
- Heading 和 torch 使用现有传感器/Camera callback 语义。
- 仅当 Portal 或 Agent 处于活动状态时进行局部低频轮询。
- 不再周期性重渲染整个 Dock。
- 每个功能保留最近一次成功状态；刷新失败时标记 `stale`，但不清空界面。

## 7. Bottom Sheet 与布局

### 7.1 状态

使用 Material `BottomSheetBehavior`，配置：

- `isHideable = false`
- `skipCollapsed = false`
- `fitToContents = false`
- 折叠高度约 `104dp`
- 半高约为可用高度的 68%，并按实际窗口动态计算
- 展开位置扣除系统栏 Insets
- 保存折叠状态，Activity 重建后恢复

默认状态为半高。用户点击折叠态搜索栏或 Agent 输入字段时，至少展开到半高。

### 7.2 手势

- 拖拽期间不修改 Sheet 高度，不触发 WebView DOM layout。
- Material Behavior 处理触摸追踪、速度和吸附。
- 拖拽柄与非交互头部可启动拖拽。
- `RecyclerView` 是唯一纵向嵌套滚动容器。
- 列表位于顶部并继续下拉时，手势交给 Sheet 收起。
- 向上滑动时先展开 Sheet，再滚动内部内容。
- 取消事件、多指切换和 Activity 失焦必须正确结束拖拽状态。

### 7.3 内容

头部固定显示拖拽柄和搜索栏。`RecyclerView` 使用多 view type 或
`ConcatAdapter` 渲染：

1. 亮度
2. 20 个快捷开关
3. 语言和主题
4. Wireless ADB
5. Device Portal
6. Smartisax Agent
7. 状态与刷新操作

快捷开关根据有效宽度使用 3–4 列网格。布局以 dp、Insets 和测量结果为依据，不
写死 1080x2340 物理分辨率。

### 7.4 输入法、主题和语言

- Agent 密钥或目标字段获得焦点时自动展开 Sheet。
- 使用 IME Insets/adjustResize 保证输入框和操作按钮可见。
- 深浅色使用 Material DayNight 主题并同步地图主题。
- 中文、英文文案迁移到 Android string resources。
- Android 11 上的应用内语言通过持久化配置和 localized context 恢复。

## 8. 无障碍与可用性

- 拖拽柄提供“展开、半高、收起”自定义无障碍动作和状态描述。
- 状态型快捷开关使用 Switch 语义。
- 截图、录屏、锁屏等瞬时命令使用 Button 语义。
- 所有触控目标至少 `48dp`。
- 支持 TalkBack 焦点顺序、字体缩放、横竖屏和系统动画缩放。
- Busy 只禁用对应功能，不全局禁用整个 Dock。
- 操作结果使用克制的状态提示；不得因高频状态刷新反复打断 TalkBack。
- Sheet 在数据返回前先绘制稳定背景和骨架，避免透明或空白区域。

## 9. 故障隔离

### 9.1 地图故障

使用 `WebViewClient.onRenderProcessGone` 处理 renderer 退出：

1. 标记地图为 degraded。
2. 销毁并按退避策略重建 MapWebViewHost。
3. 保留 NativeDockView、ViewModel 和其他控制器。
4. 达到重试上限后显示地图局部错误和手动重试入口。

地图断网、WebGL 初始化失败或定位失败不能影响快捷开关、Portal 或 Agent。

### 9.2 功能故障

- 单个 Controller 的错误只写入对应子状态。
- 最近一次成功数据继续显示，并标记可能过期。
- Portal 端口被占用时仅 Portal 降级。
- Agent 模型网络失败时保留配置和 transcript。
- 系统开关不可用时对应 tile 进入 unavailable，而不是让列表渲染失败。
- 未捕获协程异常必须进入统一日志并保持其他 Supervisor 子任务运行。

### 9.3 生命周期

- ViewModel 销毁时取消 UI 级任务并释放监听器。
- Activity 销毁时安全移除 JS Bridge 并销毁 WebView。
- Device Portal 和 Agent 的后台生命周期由各自 Service/Runtime 管理，不依赖
  Activity 是否可见。
- Sensor、Camera、ContentObserver 和广播监听器必须成对注册/注销。

## 10. 构建链

引入固定版本的 Gradle Wrapper、Gradle Kotlin DSL、Android Gradle Plugin、Kotlin
Android、Material Components、AndroidX Lifecycle/RecyclerView 和必要的 coroutine
依赖。

构建约束：

- 所有版本固定，禁止 `+` 或动态版本。
- 初始迁移保持现有 minSdk/targetSdk 30 行为；compileSdk 如因工具链升级而变化，
  不得连带改变 targetSdk 合同。
- 继续运行 Bun 生成 map-only JavaScript 资产。
- 继续打包 WebRTC AAR 及 arm64-v8a/armeabi-v7a native libraries。
- 继续使用 Smartisax APK key 签名。
- 继续验证 zipalign、APK 签名、ZIP 完整性和 `resources.arsc` STORED/4-byte 对齐。
- 生成包含 APK、DEX、依赖、工具链和资产哈希的构建 manifest。
- 在迁移稳定前保留现有构建脚本作为对照，不在第一步直接删除。

最终由统一构建入口生成 APK；旧 javac-only 路径在 Kotlin 版本验收后删除。

## 11. 迁移策略

本迁移必须分阶段完成，不能一次性转换约一万行并同时改变结构。

### 阶段 0：特征基线

- 固定当前构建输入和关键 APK/资产哈希。
- 为 Agent Action、配置、Portal 状态、快捷开关状态和 WebRTC/Portal 协议补测试。
- 记录当前通过的离线脚本和实机功能门。

### 阶段 1：Kotlin 构建入口

- 添加 Gradle/Kotlin/Material 构建链。
- 允许 Java 与 Kotlin 暂时共存。
- 先证明构建、签名、资源和原 APK 行为可以复现。

### 阶段 2：纯逻辑迁移

- 迁移 Agent Action、Config、Provider interface、状态模型和解析器。
- 每个文件先保持公共合同与行为等价。
- 通过 JVM 单元测试后删除对应 Java 文件。

### 阶段 3：平台控制层迁移

- 将 `ShellBridge` 拆分为 Quick Controls、Brightness、Wireless ADB、Theme、Heading
  和平台 gateway。
- 原生 Controller 获得类型化 API。
- 保留最小 Map JS Bridge。

### 阶段 4：后台运行时迁移

- 按模块迁移 Portal、Agent、Accessibility、输入、截图、投屏和 WebRTC。
- 先语言等价，再拆分过大的 Service/Runtime。
- 每个模块分别运行协议、离线和实机回归。

### 阶段 5：Activity、地图和原生 Dock

- 迁移 `ShellActivity.kt` 与 map-only WebView。
- 接入 NativeDockView 和 BottomSheetBehavior。
- 开发候选保留显式诊断开关，可切回旧 Web Dock 比较行为。

### 阶段 6：移除旧实现

- 原生功能全部通过后删除 Dock DOM/CSS/TypeScript。
- 删除所有项目自有 `.java` 和旧 `ShellActivity.smali`。
- 移除开发期旧 Dock 回退开关，不把双实现带入最终验收 APK。
- 运行全套构建、功能、稳定性和性能门。

每一阶段独立提交，可定位、可审查、可回退。

## 12. 测试设计

### 12.1 JVM 单元测试

- Bottom Sheet snap/恢复状态计算
- Dock reducer 和 intent 处理
- 快捷开关串行与重复点击合并
- 亮度合并更新
- Portal/Agent 状态解析与错误映射
- Agent Action、Config 和 Provider 选择
- 外部 JSON 协议兼容性

测试驱动要求：每项新行为先添加失败测试，再实现最小通过代码。

### 12.2 Android/Robolectric 测试

- ViewModel 生命周期和 StateFlow 收集
- Controller 超时与 Supervisor 故障隔离
- WebView origin/Bridge 挂载边界
- map renderer gone 后 Dock 保持状态
- 语言、主题和 SavedState 恢复
- Insets、IME 和字体缩放布局

### 12.3 Instrumentation/UI 测试

- 折叠、半高、展开和快速甩动
- RecyclerView 与 Bottom Sheet 嵌套滚动
- 100 次连续拖拽循环
- 搜索、亮度、20 个快捷开关、Portal、Agent 和刷新按钮
- 旋转、前后台、Activity 重建和输入法遮挡
- TalkBack 语义与至少 48dp 触控目标审计

对会改变设备真实状态的 UI 测试使用 mock controller 或执行后恢复原值；不得用自动
测试随意触发锁屏、录屏、重启或数据清理。

### 12.4 Smartisan R2 实机门

实机安装或其他写操作必须在执行前获得明确确认。首次验证优先使用同签名 `/data/app`
候选 APK，不直接刷写 super。候选通过后，是否进入 hard-ROM 另行设计和确认。

实机功能回归至少覆盖：

- 20 个快捷开关和状态回读
- 亮度、主题、语言和 Wireless ADB
- Portal 实际启停和 HTTP 状态
- Mock Agent 启动、刷新、完成和停止
- 地图加载、定位、重定位、航向和断网错误
- 熄屏/唤醒、前后台、横竖屏和软键盘
- WebView renderer 故障下的 Dock 可用性

## 13. 性能验收

在 R2 90 Hz、完成预热后执行至少 20 轮折叠/半高/展开拖拽，并保留原始
`gfxinfo`、FrameMetrics、录屏或像素证据。

验收目标：

- 可见空白帧、透明帧和 Sheet 消失：0
- jank：低于 5%
- frame time p95：不高于 16.7 ms
- frame time p99：不高于 33.3 ms
- `>=250 ms` 卡顿帧：0
- ANR、native crash、Java/Kotlin uncaught exception：0
- 100 次连续拖拽后状态、滚动位置和输入焦点正常

若环境噪声导致门限失败，必须保留原始数据、区分启动/地图加载/拖拽窗口并重跑；不
允许只凭肉眼或挑选单次最好结果宣布通过。

## 14. 最终验收清单

1. Gradle `test`、Android 测试、Lint 和 assemble 通过。
2. APK 签名、zipalign、ZIP、`resources.arsc` 和依赖哈希通过。
3. `apps/SmartisaxShell/src` 下项目自有 `.java` 数量为 0。
4. WebView 页面中不存在 Dock DOM、Dock 拖拽或系统控制轮询。
5. Dock 全部由 Kotlin Native Views/Material Bottom Sheet 渲染。
6. Portal、Agent、WebRTC 和外部工具协议兼容。
7. 地图、Portal、Agent 和单个系统能力故障均通过局部降级测试。
8. R2 功能、生命周期、无障碍和性能门通过并保留证据。
9. 最终候选仍保留上一成功 APK/ROM 基线的明确回退路径。

## 15. 风险与控制

| 风险 | 控制措施 |
| --- | --- |
| 约一万行 Java 同时迁移导致回归不可定位 | 分模块、先特征测试、每阶段独立提交 |
| Gradle/Material 改变资源或签名形态 | 固定工具链并保留现有 APK 结构验证 |
| Kotlin 重写顺带改变并发语义 | 先行为等价，后逐模块结构化并发 |
| Bottom Sheet 与列表抢手势 | 单 RecyclerView + Material nested scrolling |
| WebView renderer 故障拖垮 Activity | MapWebViewHost 独立重建，Native Dock 保留 |
| 私有 Binder/Smartisan 接口在重构中漂移 | 集中 platform gateway，保持事务码与证据测试 |
| 自动测试误触设备危险动作 | mock controller、状态恢复、实机写操作确认门 |
| 双实现长期并存形成维护负担 | 回退开关仅限开发候选，最终验收前删除 |

## 16. 决策摘要

- 选择 Android Views + Material `BottomSheetBehavior`，不选择 Compose。
- 整个 Dock 原生化，WebView 只保留 MapLibre。
- 所有可维护的项目自有 Android Java 代码最终迁移到 Kotlin。
- 原生 UI 使用类型化状态流，外部协议边界才保留 JSON。
- 以故障隔离、分阶段迁移、实机可复现性能证据作为完成条件。
