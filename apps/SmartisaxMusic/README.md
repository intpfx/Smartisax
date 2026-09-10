# SmartisaxMusic

Smartisax 自行开发的独立音乐播放器，包名 `com.smartisax.music`。本模块以 Gift 的全屏音乐界面为视觉与交互来源，不修改原 Smartisan 系统音乐应用。当前配置为 `minSdk 26`、`compileSdk/targetSdk 36`；Android API 版本满足最低要求不等于 WebView 支持 WebGPU。

操作仓库或设备前遵循根目录 [AGENTS.md](../../AGENTS.md)。构建 APK、浏览器出图、模拟器运行和 R2 真机验收是不同的验证阶段；本文件不授权安装、刷机或设备清理。

## 音频与画面

[PlaybackService](src/main/java/com/smartisax/music/playback/PlaybackService.kt) 中的 Media3 `ExoPlayer` / `MediaSessionService` 是生产应用唯一音频所有者，处理音频焦点、耳机断开、播放状态和会话进度。`MainActivity` 通过 `MediaController` 发送操作及读取状态；切换封面、搜索、前后台和重建 WebView 不创建另一路播放器。服务重新建立时恢复已保存曲目与位置，并以暂停状态准备播放。

[MusicWebView](src/main/java/com/smartisax/music/ui/MusicWebView.kt) 从应用内 HTTPS 资源入口 `https://appassets.androidplatform.net/assets/music/index.html` 加载 [本地页面](src/main/assets/music/index.html)，经受限桥接交换状态和命令。页面负责 DOM/SVG、字体、手势与 WebGPU，生产页面不持有 HTMLAudioElement；封面通过原生登记的当前曲目资源提供。公开音乐搜索、临时播放地址、封面和歌词由 [GdMusicCatalog](src/main/java/com/smartisax/music/catalog/GdMusicCatalog.kt) 使用 GD 的网易源取得，不依赖 Gift 开发服务、账号或生产凭据。

[gift-renderer.js](src/main/assets/music/gift-renderer.js) 保留 Gift 的完整 WGSL 材质，使用单个透明 WebGPU 画布。三层顺序为封面模糊背景、流体画布、交互与歌词。巨构月球、封面、进度环和触控层共享圆心；方向变化使用同一套 820 ms 几何插值。封面模式释放流体 GPU 资源，恢复流体时等待首帧再显影，音频会话保持独立。WebGPU 不可用时显示真实不可用状态，不用静态渐变或 WebGL 冒充原材质。

## 操作

| 入口 | 行为 |
| --- | --- |
| 灵动点 | 打开或关闭透明径向搜索星盘；结果支持拖转、惯性吸附、选择与键盘操作。空白舞台不关闭搜索，Escape 或 Android 返回键先关闭搜索。 |
| 月面短按 | 播放或暂停；流体模式在实际触点产生波纹。 |
| 绕月面拖转 | 累计角度调整真实音频进度；跨越 ±π 连续，一整圈对应整首歌的时长，边界限制在起点与终点。 |
| 月面长按 520 ms | 播放和暂停时都只切换流体月面与专辑封面；无当前封面时保持原状，歌词、歌名、进度与播放状态保留。 |
| 点击歌名 | 未缓存时保存完整歌曲及其对应封面、歌词；保存过程中再次点击取消；已缓存时删除本应用对应缓存。标题用主色注墨、成功辉光和退墨反馈状态。 |

点按、拖转、长按、取消和尾随点击互斥。已开始的拖转在松手时采用实际终点校准进度，避免保留最后一次移动事件的越界预测；取消和长按不提交拖动终点。暂停时流体时钟冻结、月球缩到原半径的 84%，进度环维持原尺寸；封面停止唱片式旋转并保留当前角度。歌词按每四行轮换低语、手写主舞台、散字三幕；没有歌词时保持空歌词场，不生成占位歌词。

手写逐字渐变使用 `.5em` padding 与 `-.5em` margin 扩大绘制盒，保留字形位置和换行。模拟器 35/48 px 控制实验中，此值保留了纯色基准的全部非零笔画位置；原 `.25em` 在 35 px 顶行仍裁掉少量边缘像素。R2 真机 DPR 2.5 的对应结果为 21,781/21,782 和 39,250/39,257 个非零像素位置保留，少量差异均为亮度 1→0；不能把模拟器的全部位置保留结果或渐变抗锯齿当作真机像素完全相同。

Gift 当前方向切换实现有一个已定位的差异：布局过渡的未缩放半径会覆盖暂停 `.84` 缩放，末帧停止重绘后可能保留满尺寸流体。这里按“暂停缩小月面、进度环保持尺寸”的明确要求处理，方向变更时也将暂停缩放应用于共享几何；不复制该末帧缺陷。暂停长按退出 Gift 中枢的分支也不属于本独立播放器。

## 完整离线缓存

[MusicRepository](src/main/java/com/smartisax/music/catalog/MusicRepository.kt) 和 [OfflineMusicCache](src/main/java/com/smartisax/music/cache/OfflineMusicCache.kt) 将缓存限定在本应用私有 `filesDir/music-cache-v1`。空搜索先显示完整本地缓存；输入关键词后合并匹配的本地与在线结果。播放优先读取已校验的本地音频，离线恢复仍由同一个原生服务执行。

缓存先把整首音频、对应封面及歌词写入同卷暂存目录，校验完整响应、长度、媒体签名和清单后原子提交。部分 HTTP 响应、截断下载、缺失对应封面、取消或容量不足不能发布为已缓存歌曲；无歌词歌曲可保存真实空歌词结果。切歌或 Activity 离开前台会取消尚未完成的缓存任务。删除仅处理已验证属于本应用的缓存包，不扫描或删除用户音乐及其他应用数据；未知、损坏的目录不作为成功缓存，也不会被顺带清理。

## 构建与验证命令

以下命令从 **Smartisax 仓库根目录** 执行。使用仓库现有 Gradle、JDK 与 Android SDK 配置。

```bash
./gradlew :apps:SmartisaxMusic:testDebugUnitTest :apps:SmartisaxMusic:lintDebug :apps:SmartisaxMusic:assembleDebug
```

构建产物为 `apps/SmartisaxMusic/build/outputs/apk/debug/SmartisaxMusic-debug.apk`。这条命令不安装 APK 或接触手机。原生测试覆盖播放选择、会话恢复、歌词、网络和缓存等逻辑；Lint、编译成功不能证明屏幕视觉一致。

```bash
node --test \
  apps/SmartisaxMusic/tests/music-gesture.test.mjs \
  apps/SmartisaxMusic/tests/music-search-orbit.test.mjs \
  apps/SmartisaxMusic/tests/music-presentation.test.mjs \
  apps/SmartisaxMusic/tests/music-journey-route.test.mjs \
  apps/SmartisaxMusic/src/test/js/*.test.js \
  apps/SmartisaxMusic/src/test/js/*.test.mjs

deno run --unstable-webgpu apps/SmartisaxMusic/src/test/js/verify-gift-webgpu.mjs
```

Node 测试检查行为、状态边界和纯算法，DOM/GPU 替身测试不是出图证据。Deno 命令需要当前主机可用的真实 WebGPU adapter，编译原 WGSL 并对固定横竖屏、播放及暂停帧做读回比较；在 macOS 上运行只证明该主机 GPU 管线。可选的 [搜索源对照](tests/music-search-reference.test.mjs) 需要只读 Gift checkout 与支持 TypeScript 源加载的 Node；普通构建不需要 Gift。手写笔画的独立检查见 [glyph-proof](tests/glyph-proof/README.md)，它也不代替完整播放器截图。

## 本地浏览器视觉预览

[preview-music.mjs](../../tools/preview-music.mjs) 直接提供实际 `src/main/assets/music`，仅在 HTTP 响应中注入 [测试桥接](src/test/fixtures/browser-preview/bridge.js)。测试桥接、夹具和工具不进入 APK。

```bash
# 只下载本次公开封面、歌词与搜索结果，完成后退出，不启动服务或下载音频。
node tools/preview-music.mjs --prepare

# 只监听本机回环地址。
node tools/preview-music.mjs --port=8046
```

打开 [视觉 QA 面板](http://127.0.0.1:8046/) 或 [直接全视口夹具](http://127.0.0.1:8046/music/index.html?time=54.93&surface=fluid)。面板提供 `390 × 844`、`844 × 390` 两个固定视口、时间和月面类型；优先使用 Codex 内置浏览器检查。停止服务使用运行该命令的终端发送 Ctrl+C。

初始是《名字》李荣浩 · 黑马在 54.93 秒的**暂停视觉夹具**。初始时长来自本次参考浏览器实测；来源、封面摘要及下载时间写入被忽略的 `hard-rom/inspect/smartisax-music-gift-20260910/browser-fixture/manifest.json`。点击播放才由真正的浏览器 `HTMLAudioElement` 请求公开音频，随后以媒体元数据和事件驱动状态。页面明确区分视觉夹具与浏览器音频；缓存菜单仅切换有标识的外观夹具，不执行或证明 Android 缓存。

## 当前验收边界

本次 Android 模拟器使用 WebView `124.0.6367.219`，HTTPS 本地页面可加载，实际 renderer 报告 `WebGPU did not provide an adapter`，流体提交帧数为零。因此这个模拟器不能用于接受流体月面视觉，也不能据此推断 R2 的 WebView 能力。

2026-09-10 经用户授权在 R2（Android 11 / API 30，WebView `150.0.7871.28`）安装并测试。默认 Core adapter 为空；Compatibility adapter 能编译原 WGSL 并显示月面，但连续播放触发 KGSL 分配失败、Skia OOM，随后 WebView 终止应用进程。加入最多一帧在途限制后仍复现同类崩溃，因此生产入口撤回自动 Compatibility 尝试，保留 Core 路径及一帧背压，不以首帧成功宣称持续渲染可用。

这台 R2 的流体月面仍未通过验收。封面、原生播放、歌词和完整缓存的真实结果，以及后续手势、生命周期与横竖屏测试，见 [真机验证记录](../../hard-rom/inspect/smartisax-music-gift-20260910/r2-live-20260910-205650/real-device-verification.md)。未修改系统 WebView、实验开关、ROM 或用户的密度设置。macOS 与模拟器证据不能替代 R2 验收，也不宣称“1:1 已达成”。本地证据位于被忽略的 `hard-rom/inspect/` 目录，不作为可再分发的产品资源。

## 字体与来源

两套 WOFF2、原始音乐 CSS、WGSL、歌词与主题算法来自用户的 Gift checkout；OpenFX/maci 仅提供部分 JavaScript 移植经验和笔画绘制盒修正，未采用其压缩面板布局。详细来源见 [NOTICE](src/main/assets/music/NOTICE)。

检查到的 Gift 源码未附这两套字体的再分发许可证。本地复用不代表获得公开分发权，字体也不因此改为 Smartisax 的 Apache-2.0；公开发布含字体的 APK 前需要落实字体授权。预览下载的歌曲资源仅供本地核验，不并入源代码或 APK。
