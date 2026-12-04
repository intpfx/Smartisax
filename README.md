# Smartisax

Smartisax 是一个面向 Smartisan R2 的实机改造工作区。目标设备运行
Smartisan OS 8.5.3 / Android 11。当前主路线是 hard-ROM 修改：编辑分区镜像、
重建 `super`、刷入当前使用的 B 槽、开机验证，并始终保留一份可回滚的已验证镜像。

> **原厂 8.5.3 首刷须知：** 项目未验证从原厂 8.5.3 直接刷入带 WebView M150 的 Smartisax，也没有可推荐用于这条路径的安装包。已记录的 B 槽成功案例是从已有改造版升级；Bootloader 已解锁、原厂 B 槽能启动，不代表可以直接刷入。公开仓库加官方 OTA 也不能直接复现该历史镜像。详见[首刷与复现说明](docs/reproduction-checklist.md#stock-853-and-webview-m150-first-install)。

## 独立音乐播放器

[SmartisaxMusic](apps/SmartisaxMusic/README.md) 是自行开发的独立播放器，
包名 `com.smartisax.music`，不替换系统 MusicPlayer。Gift 风格界面与原生
Media3 播放、完整私有缓存已在 R2 验证；精确拖转、暂停长按切换、前后台、
缓存冷启动与横竖屏通过。当前 R2 的 WebGPU Compatibility 连续渲染两次
触发 GPU OOM，自动兼容尝试已撤回，流体月面仍未验收。
详见 [当前状态](docs/index/current-state.md) 与模块 README。

## 当前路线

以下为已记录的状态与验收结果，不代表本次文档维护重新检查了实机。当前候选、回滚和待验收项以 `docs/index/current-state.md`、`docs/rom-archive.md` 与对应 manifest 为准。

```text
设备: Smartisan R2, Snapdragon 865/kona
序列号: <DEVICE_SERIAL>
当前活动槽位: B
root: 成功 hard-ROM 构建中使用 APatch/kp
本地大型镜像规则: `hard-rom/build/` 在一次构建/独立验证结束后的静态状态中，`super-*.sparse.img` 与 raw 分区 `*.img` 合计最多保留 3 个大型 ROM 实体，角色固定为当前物理镜像、一个回滚镜像、至多一个待刷/对照实体；raw 仅允许在构建与验证期间临时存在，候选 sparse 被接受后必须退休。用户明确要求制作新 ROM 且满 3 槽时，按 `tools/r2-retire-oldest-rom-body.sh` 自动永久删除唯一最旧、非当前物理且清单哈希一致的本地 sparse，只保留其脚本、manifest、哈希和文本证据；存在 raw、时间歧义、哈希不符或无合格非当前镜像时必须停下。当前物理镜像、冷归档及 `stock-ota/` 源 OTA ZIP 永不自动删除，源 ZIP 也不占构建镜像槽。
当前物理刷入状态: `v0.musicplayer-darkmode.3` 已在精确确认后刷入 B 槽。Connected preflight、fastboot `b/yes/no` 守卫、9/9 sparse 分片写入（231.043 秒）、`misc` 擦除、重启及 `1|_b|stopped|orange` 均 PASS。MusicPlayer 从 `/system/priv-app/MusicPlayer/MusicPlayer.apk` 解析，实际 APK SHA-256 为 `6e83c3ad5cbf17e0a42699e0adae9eac886f4013d7934ed397a49d25b49e5299`，版本 `80001/8.1.0` 且无 `/data/app` shadow；root、SELinux Enforcing、启动 Keyguard 与 10 秒 PID 稳定窗通过，目标 crash/ANR、crash buffer、包解析错误均为 0。尚未自动解锁、启动或触摸 App，真实暗色界面仍是人工验收门。
顶部音乐实机边界: `.1` 已证明播放器、歌词时间轴、前后曲/播放控制、最近项目和 PIN 路径可工作，同时暴露长歌词越界/遮挡控制区，以及 FooDisplay 最终 `text:null` 的词典失败。`.2` 的解锁后实机复测已确认顶部模糊背景/黑色打孔遮罩、单行主歌词几何、元数据和 transport 布局，播放/暂停/前后曲及 recent-items 工具通过；长歌词夹具不再碰撞控制区。FooDisplay 已从真实 Settings ViewRoot 取得非空 `Hello`，证明 `.1` 的反射取词失败已修复，但释义结果卡片仍未出现，且缩放任务坐标尚需映射，因此词典端到端仍为 partial。最终只读健康结果继续为 `PASS_POST_FLASH_HEALTH_SIDEBAR_TOP_MUSIC_2`。
顶部音乐当前版本: 当前物理 MusicPlayer `.3`、直接回滚 `.2` 和本地 `.1` 都继续携带已验证的 `v0.sidebar-top-music.3.4` Sidebar payload；其独立 sparse 已退休，但 APK/system_b/历史 sparse 哈希、脚本、manifest 与证据仍保留。顶部音乐的外观、拖动和工具交互人工边界不因 MusicPlayer 刷写而扩大。
音乐 App 暗色修复状态: `.0` 因混合资源闭包启动崩溃；`.1` 以完整资源树修复启动；`.2` 实机逐页审计确认 app-owned 主体暗化但 OEM 队列/信息头/TitleBar/Switch/Tips 仍 scoped FAIL。当前物理 `.3` 在 `.2` 上补齐队列共享 night 色并增加仅由 night 布局挂载的 8-class OEM 控件运行时适配；离线、刷写、PackageManager 和短健康门已通过，但真实界面尚未人工打开验收。当前本地为 `.1` 次级回滚、`.2` 直接回滚与 `.3` 当前物理三个 sparse，raw 为 0；已拒绝 `.0` 本体已由守卫清理。
音乐 App 当前候选: `v0.musicplayer-darkmode.3` 的 APK/runtime dex/system_b/sparse SHA-256 分别为 `6e83c3ad5cbf17e0a42699e0adae9eac886f4013d7934ed397a49d25b49e5299`、`fc279db929c2f3848e642684b20cb0463bbb03e0cf2b03073b1b1ab75210321c`、`9271322a4405847933303e0ec4bbfdc7cc1ff9a3b00bd65af4df6a76d8fb24f7` 与 `f14972aca860d82333d24dce170fd3344365c2323df5741a3452eb5018e4424d`；final free blocks 13319。离线全门、connected preflight、精确确认刷写、启动、系统包哈希和短健康门均 PASS；接下来只做用户打开后的真实暗色视觉复测。
正常锁屏状态: MusicPlayer `.3` 启动只读状态为 `isKeyguardShowing=true` 且 `mCurrentFocus=Keyguard`，Launcher 保持后置 focused app。未注入底部上滑或解锁输入，也未改 PIN、指纹、人脸、`stay_on_while_plugged_in` 或其他 `/data` 设置；启动 Keyguard PASS 不能外推为充电状态自动熄屏 PASS。
当前已验收回滚基线: `v0.kg2-torch-observer-null-guard`，sparse hash `160ce0055b33517db545e0c653d456b313f92c4449d0d22d9df56ccb50806362`。其 boot/root/SELinux/Smartisax HOME、Keyguard 30/11 与 `android.uid.system/1000`、原证书、behavior/held-stock APK hashes、PM/崩溃日志、Dock 与熄屏 OEM 闪光灯、3/3 睡眠唤醒均已验收。当前无凭据、无指纹登记、未启用人脸，因此不声称 PIN/指纹/人脸实际解锁；常用闪光灯路径也未直接触发 `torch_state` observer。
Sidebar Kotlin 重写状态: `.1` 到 `.5` 的研究、脚本、manifest、哈希和证据仍保留，但 `.5` 已退出当前运行线。当前物理 MusicPlayer `.3`、直接回滚 `.2` 和本地 `.1` 均携带已验证的 `v0.sidebar-top-music.3.4` payload；当前镜像槽为 `.1/.2/.3` 三个 sparse、零 raw。详见 `docs/research/sidebar-kotlin-rewrite-feasibility.md`。
媒体隔离状态: `IMG_1107.MOV` 的备份/源路径/临时路径与固定身份仍精确；较早的 `PASS_READ_ONLY_MEDIA_QUARANTINE_IMG1107` 仍是隔离当时的历史结果，但恢复 stock QCOM extractor 后的挂载扫描证明，仅隔离该 MOV 不足以避免 HEIC 触发的 QCOM 崩溃。
上一条 Stage 1 状态: v0.agent0.16.1-portal-stop-status，已在精确确认后刷入 B 槽并通过完整 Stage 1 真机验收。Smartisax 为 v0.7.18/versionCode 69；device APK hash `328ba67a238131bb22fa01521206df589fd86459e976735214b3b3e6ddd488a2`。刷后证明 `sys.boot_completed=1`、slot `_b`、bootanim `stopped`、verified boot `orange`、root 可用、SELinux Enforcing、Launcher/Keyguard 正常。Portal 实际启停与 HTTP 200 通过，正常 Disable 在 2.5 秒内显示 `Stopped` 且 `ERROR=-`；Mock Agent 自动状态刷新与完成通过；Settings 返回 Shell 用时 0.626 秒；20 次 Dock 拖动窗口内最大 `slow_issue_draw_command` 为 144.235 ms，`>=250 ms` 和 `>=1 s` 都为 0。flash result `PASS_FLASH_V0AGENT0161_PORTAL_STOP_STATUS`，read-only result `PASS_READ_ONLY_V0AGENT0161_PORTAL_STOP_STATUS`。
上一条 Dock 快捷开关状态: v0.agent0.14-dock-quick-toggles-scroll，已在精确确认后刷入 B 槽，正常启动并通过只读验证。它把 Smartisax 升到 v0.7.15/versionCode 66，在 v0.agent0.13 的 Dock 快捷开关基础上修复半高 Dock 的可达性：增加半高 snap、压缩 quick-toggle tile、加入 Android pan-y/momentum scroll CSS 和 Dock handle touch fallback。刷后验证：`sys.boot_completed=1`、slot `_b`、bootanim `stopped`、verified boot `orange`、root 可用、SELinux Enforcing、Smartisax 从 `/system/priv-app/SmartisaxShell/SmartisaxShell.apk` 生效、device APK hash `077fb0319ef45696ad30e9a12c63d4cb13ed7c5571b698ad9f7976fa2efabca4`、current focus `com.smartisax.browser/.ShellActivity`、`isKeyguardShowing=false`。flash result `PASS_FLASH_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`，read-only result `PASS_READ_ONLY_V0AGENT014_DOCK_QUICK_TOGGLES_SCROLL`。
上一条 Smartisax map-home 状态: v0.agent0.11-map-home-native-heading，已在精确确认后刷入 B 槽，正常启动并通过只读验证。它把 Smartisax 升到 v0.7.12/versionCode 63，在 v0.agent0.10 的目标感知 Agent/Portal/Wireless ADB 基线上加入 MapLibre WebView 地图首页、LiveSystem 风格 dock、MapLibre 本地 vendor assets 和 Native SensorManager heading bridge。刷后验证：`sys.boot_completed=1`、slot `_b`、bootanim `stopped`、verified boot `orange`、root 可用、SELinux Enforcing、Smartisax 从 `/system/priv-app/SmartisaxShell/SmartisaxShell.apk` 生效、device APK hash `d521af41fc24822ec089585095744821a4b8755c4eb5cfed24873cb133f952f3`、current focus `com.smartisax.browser/.ShellActivity`、`isKeyguardShowing=false`。flash result `PASS_FLASH_V0AGENT011_MAP_HOME_NATIVE_HEADING`，read-only result `PASS_READ_ONLY_V0AGENT011_MAP_HOME_NATIVE_HEADING`。
上一条 Agent 验证状态: v0.agent0.10-finish-target-verify，已在精确确认后刷入 B 槽，正常启动并通过只读验证。它把 Smartisax 升到 v0.7.10/versionCode 61，在 v0.9 的 worker/a11y target 基础上加入目标感知 finish 验证：Settings-open 目标可由前台包名、Settings Accessibility window/title 或真实 `com.android.settings` 节点证明完成。刷后验证：`sys.boot_completed=1`、slot `_b`、bootanim `stopped`、verified boot `orange`、root 可用、SELinux Enforcing、Smartisax device APK hash `eba484b5ab51ceb08e2afe8413e3bbd6339fde91782540cd4fbc9512687cff37`，系统 WebRTC libs hash 匹配。flash result `PASS_FLASH_V0AGENT010_FINISH_TARGET_VERIFY`，read-only result `PASS_READ_ONLY_V0AGENT010_FINISH_TARGET_VERIFY`。网络恢复后 Settings task 已接受：初次重跑 MiMo 正常返回 `one_step(enter)`，但因 keyguard readiness 卡在 `one_step_enter_not_visible`；唤醒/解锁/回 HOME/退出 One Step 后再次从 Shell 启动同一目标，Agent 在 4/5 步内进入 Settings、通过 `click_node(...)` 打开真实 Settings 节点，并以 `finish 100%` 结束 `complete`。下一步是把 Shell Agent panel 运行中状态自动刷新，以及在 `one_step enter` 前做 keyguard/readiness preflight。
Portal smoke: pairing code `<REDACTED_PAIRING_CODE>` 已跑完 6e strict 1080/60 + 1080/90 diagnostic FAIL，但证明 1080/60 packetLossDelta 从 6b 的 560 降到 0。6f pairing code `<REDACTED_PAIRING_CODE>` Safari fallback strict smoke 已 PASS，两档 H264 1080x2340 可视/反控/T2P gate 都通过；6f Chrome-side/in-app browser pairing code `<REDACTED_PAIRING_CODE>` 则证明剩余瓶颈已收敛到 1080/60 RVFC/media callback tail：1080/60 H264 1080x2340 59.76fps、packetLossDelta 0、RVFC 51.2fps、T2P p95 124.42ms，但 RVFC >34ms gaps 123 超过 <=60 门限；1080/90 PASS，59.93fps、packetLossDelta 0、RVFC 53.79fps、T2P p95 129.26ms、RVFC gaps 63。当前 6g 已刷入并只读验证；pairing codes `<REDACTED_PAIRING_CODE>` 和 `<REDACTED_PAIRING_CODE>` 的 6g localhost receiver strict smoke 尝试都已消费 code，但只形成 `CONTROL_FAIL` 证据，不是 6g 性能失败。随后复用已配对的 `http://<DEVICE_LAN_IP>:<PORT>/` 内置浏览器 Portal tab 做 direct diagnostic：两档均 H264 1080x2340、packetLossDelta 0、反控 ack 完整，1080/60 decoded 55.66fps/RVFC gaps 61，1080/90 decoded 57.36fps/RVFC gaps 83；像素 T2P 因自动化节流暂未测。Safari fresh-code `<REDACTED_PAIRING_CODE>` strict smoke 证明 6g 的 1080/60 已达门：H264 1080x2340、57.94fps、packetLossDelta 0、RVFC 56.18fps、RVFC gaps 6、T2P p95 149.2ms、move-stream PASS；1080/90 的 packetLoss/T2P/input 也通过，但页面在约 33s 后进入 hidden/blur，导致 RVFC 38.93fps、gaps 163，归类为 Safari visibility contaminated diagnostic FAIL。下一步优先把 direct-in-Portal 路径固化成 strict harness，并给 Safari/in-app-browser receiver 加 foreground/visibility guard 后重跑 1080/90；目标仍是把 1080/60 `frameGapsOver34ms` 稳定保持 <=60，同时保住 packetLossDelta 0、DataChannel ack 和 T2P p95。H264 仍是交互式默认，AV1 保留实验入口，H265/VP9 暂不默认优先。当前本机保留 v0.4 回滚 sparse、v0.portal6g sparse、v0.agent0.8/v0.agent0.9 sparse、v0.agent0.10 candidate sparse，以及 v0.agent0.9/v0.agent0.10 raw system_b。
Agent MVP: v0.agent0-vision-loop 已完成离线 build/offline verify、exact live preflight、B 槽刷入、read-only live verify、Shell/Portal/Agent 状态与 `/api/screen.png` smoke。MiMo vision provider 已用手动启动的安全 finish 任务跑通。首个 Settings tap 任务暴露坐标 grounding/finish gate 问题；`v0.agent0.1` 到 `v0.agent0.5` 依次补上 post-action/finish guard、One Step 语义动作、绑定等待、Settings-open One Step 路由和屏幕变化 reobserve；`v0.agent0.6` 增加真实 Accessibility tree 与 `click_node`；`v0.agent0.7` 证明 `getWindows()` 能看到 One Step overlay roots；`v0.agent0.8-onestep-a11y-nodes` 给 Sidebar 顶部动态 AppItem 绑定 Agent-friendly Accessibility 描述和 `ACTION_CLICK -> AppItem.openUI` listener；`v0.agent0.9-worker-a11y-targets` 修复 dead-worker status reconciliation，并证明 Settings 顶部应用节点可被 Agent 看到和点击。上一条 Agent live `v0.agent0.10-finish-target-verify` 已证明目标感知 finish 验证可接受 Settings-open 目标：accepted rerun 为 `one_step(enter)` -> stale tap reobserve -> `click_node(...)` -> `finish 100%`，最终 `complete`，`A11y Targets` 为 `13 One Step apps / 1 Settings`。
上一条 Portal 基线: v0.portal5h-webrtc-bitrate-quality 仍是上一条完整通过 Portal smoke 的低负载线。它证明了 WebRTC-only UI、默认自动启动、H.264 ICE/DTLS/SRTP 播放、DataChannel ping/tap/swipe，以及显式 bitrate 参数生效；logcat 显示编码器使用了 600kbps minBitrateBps。
本地直接回滚: `v0.sidebar-top-music.3.4` sparse image；`.3.3` 与 v0.4 本体已删除，v0.2 冷归档见 `docs/rom-archive.md`
当前 WebView 基线: v0.35.2 M150 system provider cleanup
已接受的 TextBoom/OCR 基线: v0.43e LocalPpOcrApi runtime adapter，删除 legacy CsOcr/Intsig 代码，保留 manifest ocr_key，使用 TextBoomArm32 codePath，修复 arm64 runtime，并已实机验证 BOOM_TEXT 和 BOOM_IMAGE。
下一步 TextBoom/OCR: 从 v0.43e 继续做 CamScanner 资源字符串清理，以及更广的 PP-OCR 质量/内存回归；真正强制 arm32 仍是单独的 PackageManager policy 调查。
下一步 PackageManager/Keyguard: v0.portal4b 保留来自 v0.portal2.3 的窄范围 PackageManager 签名权限授予，不做宽泛绕过；PackageInstallerSmartisan 暂停，TextBoom ABI policy 仍是 pm2，updated-system shadow repair 仍是 pm3。
USB 清理状态: v0.usb2 已实机证明；/vendor/etc/cdrom_install.iso 不存在，macOS 不再显示 Smartisan transfer-tool 卷。
HandShaker 替代状态: v0.mirror0 证明当前 ADB 传输上的 USB 和无线 scrcpy 镜像/控制；v0.portal1 到 v0.portal4c 逐步证明 direct-LAN Portal pairing、session hardening、screen PNG、tap/swipe input、H.264/MP4 playback、RTP diagnostics、media capabilities；v0.portal5a 到达真实浏览器 SDP offer 但 native library 加载失败；v0.portal5b 修复 native libwebrtc 加载并证明 ICE/DTLS/SRTP connected；v0.portal5c 证明 Canvas 不是有效的 HARDWARE bitmap 转换路线；v0.portal5d 证明 Bitmap.copy 可以喂给持续 native WebRTC screen video，包括浏览器偏好的 H.264；v0.portal5e 证明默认 H.264 negotiation 和显式 WebRTC session status/cleanup；v0.portal5f 移除 HTTP input，改用 smartisax-input WebRTC DataChannel 控制；v0.portal5g 实机证明真实 overlay 手势和第一次 quality/fps 提升；v0.portal5h 实机证明 WebRTC-only UI、默认自动启动、DataChannel 控制和显式 bitrate 参数；v0.portal5i 实机证明 Stable、Sharp、1080/30 profiles 的 token-gated WebRTC runtime tuning；v0.portal5j 证明 MediaProjection 需要 services.jar 签名权限 policy；v0.portal5j.1 证明该 policy 修复有效但暴露 token 创建处的 hidden-API 反射阻塞；v0.portal5j.2 证明 raw Binder token 修复，`createProjection=ok`，并证明 projection-texture 能在 1080x2340 H.264 下连接/控制但初始 burst 后停滞；v0.portal5k 证明 forceFrame continuity counter 能持续跑，但 browser decode 仍停在 26 frames；v0.portal5k.1 已实机证明 fresh timestamp/retain 修复，让 1080/30 稳定到 29.7fps 并让 1080/60 达到 60.15fps；v0.portal5l 已实机证明 touch-to-photon marker 和 move-stream 反控；v0.portal5m 已实机证明 latency/follow-rate smoke，1080/30 为 29.81fps，1080/60 为 59.94fps，T2P p95 降到 158.1ms；v0.portal5n 已实机证明 latest-frame-only queue collapse 和 dual move-channel，其中 1080/60 gaps 改善但 T2P 回归到约 209ms；v0.portal5o 已实机刷入并只读验证 input-frame-boost，单独 1080/60 T2P p95 降到 138.51ms，但 1080/30 仍未达标；v0.portal5p 已实机刷入并只读验证双相 input boost；v0.portal5r 已离线/preflight 准备好 60/90Hz + boost-token-retain 对照候选；v0.portal5s 已实机刷入并只读验证 60/90Hz + event-time move-stream + input-priority frame，但 strict smoke 因 Chrome presentation/RVFC 和 T2P 尾延迟未接受；v0.portal5t 已离线/preflight 准备好 marker-visible burst presentation 对照候选；v0.portal5u 已实机刷入并只读验证 durable burst-reschedule presentation，strict smoke 证明 1080/90 T2P p95 已到 134.61ms 但 Chrome RVFC/presentation gap 仍未接受；v0.portal5v 已离线/preflight 准备好 receiver presentation cadence 对照候选；v0.portal5w 已实机刷入并只读验证 quiet presentation，strict smoke 进一步锁定 video presentation/RVFC 为瓶颈；v0.portal5x 已实机刷入并只读验证 presenter-mode，strict smoke 证明 canvas 可见反馈路径能把 T2P 收回到约 140-173ms，但 RVFC/media cadence 和 90Hz packet loss 仍未接受；v0.portal5y 已实机刷入并只读验证 presentation-transport pacing，证明 90Hz input + 60fps video transport 可以消掉 packet loss，但 Chrome presentation/RVFC freeze 和 T2P 尾延迟仍未接受；v0.portal5z 已实机刷入并只读验证 video-primary ROI probe，strict/anti-throttle smoke 证明 packet loss 和 RAF 已基本干净，剩余瓶颈是 video RVFC cadence 与 marker 入流尾延迟；v0.portal6a 已实机刷入并只读验证 marker draw-sync capture boost；v0.portal6b 已实机刷入并只读验证 draw-urgent marker boost，strict smoke 证明 urgent counters 生效但 T2P/RVFC/1080/60 packet loss 仍未接受；v0.portal6c 已实机刷入并只读验证真实 Portal screenBox 可见容器修复，真实 Chrome smoke 进一步把黑屏根因定位为设备显示睡眠；v0.portal6d 已实机刷入并只读验证 display wake guard，且真实 Portal Chrome 可视 smoke 已证明 H264 1080x2340 非黑视频和双 DataChannel open；v0.portal6e 已实机刷入并只读验证 1080/60 packet-loss/encoder-transport burst 候选，strict smoke 证明 1080/60 packet loss 已清零但 RVFC/T2P strict gate 仍未接受；v0.portal6f 已实机刷入并只读验证 RVFC/presentation cadence + marker-visible T2P tail 候选，Safari fallback strict smoke 已通过两档 H264 1080x2340 可视/反控/T2P gate，内置浏览器 Chrome-side cadence smoke 已证明 1080/90 PASS 且 1080/60 只剩 RVFC >34ms gaps 超门限；v0.portal6g 已实机刷入并只读验证 1080/60 RVFC/media callback tail repair 候选，下一步跑 1080/60 + 1080/90 strict smoke；tools/r2-mirror.sh 是第一个 Mac 侧 mirror/portal helper。
```

完整状态账本见 `docs/index/current-state.md`。引用归档镜像前先看
`docs/rom-archive.md`。

## 从这里开始

首次从源码恢复工作区，请先读 [复现前置清单](docs/reproduction-checklist.md)：
设备参数、ROM/OTA、回滚镜像和工具链不随公开仓库提供，不能仅凭源码直接刷机。

- `AGENTS.md` - 面向 agent 的短操作规则和安全门禁。
- `.agents/skills/smartisan-r2-hardrom/SKILL.md` - 项目技能入口和任务路由。
- `.agents/skills/smartisan-r2-hardrom/references/` - 按主题拆分的长参考材料。
- `docs/README.md` - 文档索引。
- `docs/index/current-state.md` - 当前 ROM 与功能状态账本。
- `docs/index/hard-rom-log-toc.md` - 长证据日志的标题索引。
- `docs/index/knowledge-base.md` - 静态 ROM 源知识库地图。
- `docs/index/agent-memory-skill-map.md` - Codex memory、项目技能、文档和证据之间的边界。

## 工作区地图

- `docs/` - 文档索引、证据日志、研究笔记、归档地图和拆分索引。
- `tools/` - 构建、验证、审计、实机 preflight、OCR benchmark 和清理 helper。
- `apps/` - 小型 APK 项目，例如 Smartisax 和 OCR benchmark harness。
- `hard-rom/` - 生成镜像、manifest 和检查证据。本目录下的大型产物应保持本地/忽略。
- `reverse/smartisan-8.5.3-rom-static/` - 从 OTA 提取分区生成的静态 ROM 源知识库。
- `.agents/skills/smartisan-r2-hardrom/` - 项目级 agent 工作流知识。

更完整的目录地图见 `docs/index/workspace-layout.md`。当前任务指针见
`docs/index/next-work.md`。

## Agent 指南

Agent 应先阅读 `AGENTS.md`，在 ROM、系统应用或实机任务需要时加载
`.agents/skills/smartisan-r2-hardrom/SKILL.md` 及匹配的 reference。用
`docs/README.md` 查找支持性笔记；历史基线按版本检索，不必全量加载。
规范证据链仍然是 `docs/hard-rom-ota-trust.md`；经授权的实机或镜像操作应复核
当前状态，纯离线文档任务无需接触设备。

## 许可证

Smartisax 的源代码、脚本和文档使用 Apache License 2.0。详见 `LICENSE`
和 `NOTICE`。

公开源码分发不应包含生成的 ROM 镜像、提取的 OTA payload、私钥、设备备份、
检查 dump，或包含私人状态的实机日志。
