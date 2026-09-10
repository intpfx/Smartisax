# 字形绘制盒检查

[夹具](../fixtures/glyph-proof.html) 使用生产包当前 Xiaodou WOFF2
原文件。它只检查「因为害怕回忆之中该死的承诺」的绘制盒，不播放歌曲、不访问 Gift
日记或联网音乐，也不代表完整播放器验收。

35 px 和 48 px 各有三个样本：`solid` 纯白无背景裁切基准、`old` 逐字渐变且
padding/margin 为 0、`patched` 逐字渐变且 padding `.5em` / margin
`-.5em`。三个版本均保留同一字体、字重、1.08
行高与换行宽度。动画、阴影、散字旋转和透明度均关闭，避免它们污染笔画统计。这是已知紧凑行高的回归夹具；若完整播放器当前计算行高不同，应另记录真实计算值，不能拿此夹具替代完整布局截图。

默认 `mask` 使用纯白到纯白的真实 CSS `linear-gradient`，仍经过
`background-clip:text`，用于隔离绘制盒裁切。`glyphProof.paint('gift')` 恢复 Gift
的 118° 原色渐变，适合观察颜色，但不要与纯白基准做墨迹强度比较。

## 默认 padding 的实测依据

2026-09-10 的 Android 15 / WebView 124.0.6367.219 对照中，旧 `.25em`
修复仍使 35px 样本顶部 7 个基准非零像素归零，其中 5 个基准亮度大于 32。
仅把 padding / margin 扩至 `.5em` / `-.5em` 后，这 7 点全部恢复非零，
35px 的 4,512 个和 48px 的 7,735 个基准非零位置全部保留，没有基准外新增位置。
两轮内容起点与行框一致，solid / old 像素完全相同，48px patched 也完全相同。
因此当前默认采用已实测足够的 `.5em`，不声称它是最小值；`.3em` 未实测。

该结论不表示 solid 与 background-clip:text 的抗锯齿或合成亮度完全一致：
`.5em` 的 35/48px 阈值交集为 90.60223% / 92.13187%，加权交集为
85.68173% / 89.15339%。原始 `.25em` 统计和控制结果分别保存在
[原始实测](../../../../hard-rom/inspect/smartisax-music-gift-20260910/android-raster-evidence/glyph-1789041418901/pixel-retention-analysis.md)
与 [padding 控制实测](../../../../hard-rom/inspect/smartisax-music-gift-20260910/android-control-evidence/glyph-1789041848763-pad-0.5/padding-control-analysis.md)。
这些是模拟器夹具证据，不是完整播放器或真机验收。

Android instrumentation 参数 `paintPadding` 仅允许 `0.25`、`0.3`、`0.5`，
默认 `0.5`，用于保留历史对照能力。测试在选择 patched 后覆盖其 padding / margin，
再等待两帧截图；每份 JSON 明确记录实际 `paintPaddingEm`、当前
`productionPaintPaddingEm: 0.5` 和是否为控制实验。历史 JSON 保持当时数值。

## 加载与截图

本地 HTTP 服务从 `apps/SmartisaxMusic` 提供页面，打开
`/tests/fixtures/glyph-proof.html`；字体默认相对引用
`../../src/main/assets/music/fonts/xiaodou-utopia-handwriting.woff2`。

Android 测试将小型 HTML 放入 androidTest assets，使用
`loadUrl("https://appassets.androidplatform.net/assets/music-qa/glyph-proof.html")`。
测试 WebView 的 `shouldInterceptRequest` 仅把这个精确 HTTPS 入口映射到测试 HTML，
把 `/assets/music/fonts/xiaodou-utopia-handwriting.woff2` 映射到 target app 原 assets
字体；其余地址返回 404。无需重复打包字体，也不改变生产页面。页面没有网络音频。
不要配合这种默认拒绝策略使用 `loadDataWithBaseURL`：Android WebView 会让主 `data:`
文档经过拦截器，若被返回 404，页面会落到 `chrome-error://chromewebdata/`，字体请求为 0。

测试保存浏览器 console、资源请求、字体请求次数、字体加载阶段和两帧计数。截图前须同时满足
`glyphProof.manifest().ready`、实际字体请求次数大于 0、`FontFaceSet` 中对应 face 的
`status === "loaded"`，以及 35/48 px 的 `document.fonts.check`。单独的
`fonts.check` 不能证明显式字体已存在；未知字体家族也可能退到系统字体后返回 true。

也可在装载前替换 `<html ... data-font-url="">` 的属性为明确字体
URL；优先级高于上述默认值。对当前文档注入时，应使用独立测试 WebView
或保存再恢复测试页面，避免覆盖用户正在运行的播放器。

公开接口：

```js
await window.glyphProof.ready; // FontFace.load + document.fonts.ready + 两帧；失败会拒绝
const report = await glyphProof.select(35, "solid"); // 同样适用 old / patched 与 48
// 此时仅一个样本可见，已滚入视口并等待两帧。
JSON.stringify(report); // 保存后截取无损 PNG
glyphProof.manifest(); // ready、UA、DPR、视口、字体源/hash、glyph boxes、cropCss
window.glyphFixtureDiagnostics; // 字体加载阶段、实际 fontURL、RAF 次数及错误
await glyphProof.showAll();
```

每次选中样本后再读取 `manifest.samples[0].cropCss`。它是 WebView 视口 CSS
像素坐标，不包括宿主工具栏。原生 `WebView.draw()` PNG 通常按 `devicePixelRatio`
缩放；仍须通过实际 PNG 宽度 / CSS
视口宽度确认比例和宿主偏移，不能直接猜。全屏设备截图可能含系统栏，应先确定
WebView 原点。保存原始截图、对应 manifest 和裁切 PNG。两种字号分别保存
`solid-35.png`、`old-35.png`、`patched-35.png` 与 48 px 三张裁切图。

三个裁切图须宽高相同，mask 模式、同一设备、同一视口、同一
DPR、同一字号。检查换行与 glyph
的实际起笔位置一致；仅扩大背景盒，不应换行或扩大行距。`glyphs[].boxCss` 在
patched 中包含额外 padding，不应直接要求三个 border box 完全相等。

## 墨迹统计

以下命令对**已经按各自 cropCss 裁切**的 PNG
计算阈值像素、基准相交保留率与灰度墨迹量。使用
Pillow；不要把有标题、状态字样或滚动条的整页截图传入。该统计不会渲染或修改图片。

```bash
python3 - /absolute/evidence/solid-35.png /absolute/evidence/old-35.png /absolute/evidence/patched-35.png <<'PY'
import sys
from PIL import Image

images = [Image.open(path).convert('RGB') for path in sys.argv[1:]]
if len({image.size for image in images}) != 1:
    raise SystemExit('Crop sizes differ; verify CSS-to-PNG coordinates first')
# White mask on pure black; no gradient brightness or shadow contamination.
luma = [[max(rgb) for rgb in image.getdata()] for image in images]
baseline = luma[0]
threshold = 32
base_mask = [value > threshold for value in baseline]
base_pixels = sum(base_mask)
if not base_pixels:
    raise SystemExit('Blank baseline: font/readiness/crop gate failed')
for path, pixels in zip(sys.argv[1:], luma):
    ink = [value > threshold for value in pixels]
    retained = sum(a and b for a, b in zip(base_mask, ink))
    missing = sum(a and not b for a, b in zip(base_mask, ink))
    extra = sum(b and not a for a, b in zip(base_mask, ink))
    intersection = sum(min(a, b) for a, b in zip(baseline, pixels))
    print(path, {
        'referencePixels': base_pixels, 'inkPixels': sum(ink),
        'retainedPercent': round(retained / base_pixels * 100, 5),
        'missingPixels': missing, 'extraPixels': extra,
        'weightedIntersectionPercent': round(intersection / sum(baseline) * 100, 5),
    })
PY
```

先确认旧版是否在该引擎复现裁切，再检查 patched
是否补全基准笔画。如果存在抗锯齿或子像素位移，核对位置并同时报告阈值及原始统计；不要只用总墨迹量大于基准宣称笔画完整，因为新增像素可能掩盖丢失笔画。浏览器结果、Android
模拟器结果与真机结果分别列出；实测数值须附对应原始证据，不套用到其他环境。

## 生成临时 standalone

可在仓库根执行下面片段，将原字体按字节嵌入临时 HTML，输出到已被忽略的模块 build
证据目录。可提交源夹具保持很小。生成文件约 4.3 MB，不复制进生产 assets。

```bash
python3 - <<'PY'
import base64
import hashlib
from pathlib import Path

module = Path('apps/SmartisaxMusic')
font = (module / 'src/main/assets/music/fonts/xiaodou-utopia-handwriting.woff2').read_bytes()
source = (module / 'tests/fixtures/glyph-proof.html').read_text()
expected = '9cfbd87db67538f9b011e015a78048788830f5e1c894cd1ed4211c21c14ade21'
assert hashlib.sha256(font).hexdigest() == expected, 'Font changed; refresh fixture provenance before comparing'
encoded = base64.b64encode(font).decode('ascii')
source = source.replace('data-font-url=""', f'data-font-url="data:font/woff2;base64,{encoded}"', 1)
output = module / 'build/reports/glyph-proof/glyph-proof-standalone.html'
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(source)
print(output.resolve())
PY
```

字体来源与本地使用边界沿用生产 assets
[NOTICE](../../src/main/assets/music/NOTICE)。此夹具没有为字体附加新的许可证；生成
standalone 也不改变原资源的分发条件。
