# MusicPlayer Dark Mode Preview

这是 Smartisan MusicPlayer 暗色模式的离线模拟器 Preview Harness。它不运行或
安装原厂 `com.smartisanos.music`，也不访问 Smartisan 私有 framework、系统签名、
媒体库、Binder 或真机设置。

Preview 使用 `1080 x 2340` 的 R2 参考画布与确定性歌曲夹具，覆盖当前真机截图中
最需要迭代的六个画面：

- `library`：歌曲库、分组标题、播放操作与底部导航
- `album`：专辑详情元信息、播放操作与曲目列表
- `queue`：播放队列与当前播放态
- `settings`：设置卡片、说明文字与开关
- `playback`：播放器标题、时间、唱盘与控制区
- `search`：搜索框、筛选页签与搜索结果

Preview 的 JVM 源集同时编译 `MusicPlayerDarkModeRuntime` 的纯 Java role
policy，并用单元测试固定 night-mask、精确 OEM class/ID 与 day-mode no-op
边界。模拟器不包含 Smartisan 私有 framework；因此这里能验证调色板与
层级，却不能替代 R2 上 TitleBar/List/Switch/Tips 的真实运行时验收。

## 构建与运行

```bash
./gradlew :apps:MusicPlayerDarkModePreview:testDebugUnitTest \
  :apps:MusicPlayerDarkModePreview:assembleDebug

android emulator start Smartisax_API35_arm64

android run \
  --device=emulator-5554 \
  --type=ACTIVITY \
  --activity=com.smartisax.music.preview.PreviewActivity \
  --apks=apps/MusicPlayerDarkModePreview/build/outputs/apk/debug/MusicPlayerDarkModePreview-debug.apk
```

启动指定画面：

```bash
adb -s emulator-5554 shell am start \
  -n com.smartisax.music.preview/.PreviewActivity \
  --es screen queue
```

也可以在预览中左右滑动，按上述顺序切换画面。

## 验收边界

本 Harness 可提前检查调色板、层级、文字对比度、间距和主要图标可见性。原厂
`TitleBar`、`TabSwitcher`、`ListContentItemSwitch`、`SwitchEx`、底部操作面板及
资源限定符在 Smartisan OS 上的实际解析，仍必须由 R2 真机 APK/ROM 验收。
