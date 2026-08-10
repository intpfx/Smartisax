# Sidebar Top Music Preview

这是一步顶部音乐播放器的模拟器 Preview Harness。它直接复用生产
`SidebarMusicView`，但通过 `PreviewMusicEnvironment` 注入确定性的媒体、歌词和
封面夹具，因此不会访问 Android `MediaSession`、Smartisan Music Binder、一步
Provider 或真机数据。

## 覆盖范围

- 按当前设备宽度保持 `1080 x 437` 参考比例；1080px 宽 AVD 上即为精确
  `1080 x 437px` Canvas。
- 支持常规播放、暂停长歌词、无封面和无会话四种夹具。
- 播放器自身的轻触控制模式、4.2 秒退出、上一首、播放/暂停、下一首和底边
  拖动进度均走生产 View 的真实触摸路径。
- 播放器下方绘制一个非生产的 app strip/status 上下文，帮助判断顶部区域与
  一步其余 UI 的视觉关系。

它不验证 system UID、SidebarService、OEM 四窗口、Smartisan Binder、
FooDisplay 或一步手势/缩放；这些仍属于 R2 真机验收门。

## 构建与运行

```bash
./gradlew :apps:SidebarTopMusicPreview:assembleDebug
android emulator start Smartisax_API35_arm64
android run \
  --device=emulator-5554 \
  --type=ACTIVITY \
  --activity=com.smartisax.sidebar.preview.PreviewActivity \
  --apks=apps/SidebarTopMusicPreview/build/outputs/apk/debug/SidebarTopMusicPreview-debug.apk
```

运行完整的 Preview 与生产播放器 JVM/Robolectric 测试：

```bash
./gradlew \
  :apps:SidebarTopMusic:testDebugUnitTest \
  :apps:SidebarTopMusicPreview:testDebugUnitTest
```
