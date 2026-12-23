# 验证记录（声视界 1.1.4）

验证日期：2026-12-22（1.0.0 主流程）；2026-12-23（1.0.1 方向引导修复、1.1.0 功能验证、1.1.4 电视页保活/后台播放/历史返回/取消自动全屏/诊断迁移验证）

> 说明：3.3、3.5.2、3.5.4 等小节保留的是 1.0.x/1.1.0 历史行为（自动全屏、电视不后台、设置页销毁电视页），这些行为已在 1.1.4 取消或改变；当前行为与验证见 3.6。

## 1. 构建环境

| 项目 | 值 |
| --- | --- |
| 构建系统 | Gradle Wrapper 8.7 + Android Gradle Plugin 8.5.2 |
| Kotlin | 2.0.21（Compose Compiler Plugin 2.0.21） |
| JDK | 21（JetBrains Runtime / Temurin 21 均可） |
| compileSdk / targetSdk / minSdk | 34 / 34 / 26 |
| Compose BOM | 2024.09.03 |
| Media3 | 1.4.1（exoplayer、exoplayer-hls、ui、session） |
| 模拟器 | Android Emulator 36.5.11，WHPX 加速；系统镜像 android-37.0 google_apis_playstore_ps16k x86_64（Android 17，16 KB page size） |
| 模拟器设备 | 手机 AVD `casting_api37`（1080×2400 @ 420dpi）；平板 AVD `casting_tablet`（2560×1600 @ 320dpi） |
| WebView | com.google.android.webview `145.0.7632.218`（Android 17 模拟器）；对照实验使用同版本 Chrome 145 |

构建命令与结果：

```powershell
.\gradlew.bat :app:assembleDebug
# BUILD SUCCESSFUL

.\gradlew.bat :app:testDebugUnitTest
# BUILD SUCCESSFUL
```

APK（1.1.4）：

- 路径：`dist/shengshijie-1.1.4-debug.apk`
- 大小：14,455,707 字节
- SHA-256：`B8C963232F0FADA493A35808CF987D4B94A995FB25563740CDF79EE3098B964C`
- 签名：APK Signature Scheme v2 验证通过（仓库内调试签名）
- badging：`package com.deepseed.casting`，`versionCode 7`，`versionName 1.1.4`，`minSdk 26`，`targetSdk 34`，`application-label 声视界`
- 权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`WAKE_LOCK`、`FOREGROUND_SERVICE`、`FOREGROUND_SERVICE_MEDIA_PLAYBACK`、`POST_NOTIFICATIONS`（及 AndroidX 自动生成的动态接收器权限）

## 2. JVM 单元测试

执行结果（1.1.4 重新执行）：**39 个用例，0 失败，1 跳过**（跳过项为默认关闭的第三方站点联调用例）。

| 测试类 | 用例数 | 结果 | 覆盖点 |
| --- | --- | --- | --- |
| `HtmlTextTest` | 1 | 通过 | 命名/数字 HTML 实体解码 |
| `PasteTextParserTest` | 12 | 通过 | EXTINF 复制文本、带属性 EXTINF、EXTGRP、纯文本列表、PLS、radio-browser JSON、JSON 包装对象、radioinfo 行 HTML、BOM/CRLF、批内去重、空输入 |
| `StationRepositoryTest` | 11 | 通过 | 追加顺序、收藏置顶且相对顺序稳定、取消收藏回落原位、新增追加到收藏之后、URL 规范化去重、批内去重、无效地址跳过、空名称回退、删除与落盘、收藏落盘、重载恢复 |
| `RadioInfoParserTest` | 4 | 通过 | 真实抓取的 30 条 ReelAudio `jazz` 结果、实体/单引号属性、非 HTTP 过滤与去重、空页面 |
| `RadioInfoClientTest` | 2 | 1 通过 / 1 跳过 | 非法 baseUrl 拒绝；真实站点搜索（`LIVE_RADIOINFO_TEST=1` 时才执行） |
| `DiscoverSelectionTest` | 4 | 通过 | 结果内规范化 URL 去重、已有列表标记、不同名称同 URL 仍算重复、只返回已勾选且可添加的候选、默认端口与根路径归一化 |
| `WebViewCompatTest` | 2 | 通过 | Chrome 兼容 UA 去除 `wv`/`Version/4.0` 并保留 Chrome 版本 |
| `WebViewDiagnosticsTest` | 3 | 通过 | 页面快照解析（含 viewport/#app-content 高度）、空白页判定、原生探测结果摘要 |

测试快照文件：`app/src/test/resources/radioinfo_search_jazz.html`（真实站点 `/search?name=jazz` 结果，30 行）。

真实联调结果：

- （1.0.0 行为；1.1.0 发现页已改为先搜索再勾选添加，见 3.5.3。）
- 曾运行 `LIVE_RADIOINFO_TEST=1` 通过：返回 30 条 `jazz` 结果且全部为 HTTP(S) 地址；
- 验证期间该第三方站点出现过连接超时（宿主 Java 与模拟器都出现过），App 的「发现」页显示了「搜索失败 / 连接搜索服务超时，请检查网络后重试」并保留原列表，可点「重试」。这属于第三方服务/网络波动，而非解析逻辑。

## 3. 模拟器端到端验证（手动 + adb / uiautomator）

### 3.1 手机 AVD（1080×2400，Android 17）

> 3.1 / 3.2 / 3.3 的主流程在 1.0.0 构建上完成；1.0.1 在 `MainActivity`/`FamelackScreen` 中新增方向策略与 `html.video-open` 桥接，重新编译、单测通过，并完成了 3.4 的专项验证。
> 1.1.0 的新增/变更功能（后台播放、电视后台、发现勾选、设置导入）在最终 1.1.0 构建上的验证见 3.5。

| 验证项 | 步骤 | 结果 |
| --- | --- | --- |
| 首次启动空状态 | 安装、启动 | 显示「声视界」「还没有电台」及两个引导按钮；无崩溃 |
| M3U/EXTINF 自动解析 | 在导入页逐行输入带 `#EXTM3U`、`#EXTINF` 的 2 个电台文本 | 文本框变化后立即显示「识别到 2 个电台」与名称/主机预览；点「追加到列表（2）」后显示「已追加 2 个电台到列表末尾」 |
| 单行纯文本解析 | 输入 `TestRadio,http://example.com/a.mp3` | 识别到 1 个电台，名称 `TestRadio`，主机 `example.com` |
| 真实站点搜索 | 发现页输入 `jazz`，点「搜索并添加」 | 显示「已添加 30 个电台」；列表总数由 2 变为 32；前几条为 101 SMOOTH JAZZ、Smooth Jazz Lounge、Radio Swiss Jazz (AAC 192) 等；跳过 0 个重复 |
| 收藏置顶 | 对 `CNR News` 点收藏 | `CNR News` 立即排到第一，顶部出现「1 个收藏已置顶」；列表其余项保持相对顺序 |
| 删除 | 对 `TestRadio` 点删除，确认框点「删除」 | 确认框文案正确；删除后总数 3→2，收藏仍排第一 |
| MP3 真实播放 | 点 `Radio Paradise`（`https://stream.radioparadise.com/mp3-192`） | 进入全屏播放页；`dumpsys audio` 显示本应用 AudioTrack `state:started`（44.1 kHz）；暂停/恢复按钮可用，暂停与恢复后 AudioTrack 状态随之变化 |
| HLS 真实播放 | 点 `CNR News`（`https://satellitepull.cnr.cn/live/wxahxxgb/playlist.m3u8`） | 播放页显示 CNR News；AudioTrack `state:started`，48 kHz；无播放错误 |
| 重启持久化 | `am force-stop` 后重新启动 | 32 个电台仍在，`CNR News` 仍收藏并置顶，`Radio Paradise` 仍在；无数据丢失 |
| 设置持久化 | 设置里修改 Famelack 地址并保存；另以 `run-as` 写入设置后重启 | 修改立即生效；重启后从 `SharedPreferences` 恢复；关闭并重开设置看到新地址 |
| TV 自动全屏（local test） | 将 Famelack 地址指向本地 `http://10.0.2.2:8765/?autoplay=1`，打开电视页 | 页面加载后音频自动播放，App 隐藏标题栏、底部导航和系统栏；UI 层仅剩「退出全屏」；点它后标题栏与底部导航恢复，WebView 内容可见 |
| TV 点击播放触发全屏 | 在本地测试页先点 Stop，再点「Play Channel」 | 再次触发自动全屏（确认不是依赖页面加载的定时，而是监听 `play` 事件） |
| TV 错误态 | 指向无效地址 | 显示「无法打开 Famelack」、具体错误、地址、「重试」「在浏览器打开」 |

截图：

- [手机电台列表](../docs/screenshots/phone-radio-list.png)（1.0.0 主流程构建，32 个电台；1.1.0 主导航已精简，见 3.5）
- [手机正在播放](../docs/screenshots/phone-now-playing.png)（1.0.0 主流程构建，CNR News HLS）
- [手机 WebView 自动全屏](../docs/screenshots/phone-webview-fullscreen-test.png)（1.0.0 主流程构建，本地测试页）
- [首次启动空状态](../docs/screenshots/phone-empty-state.png)

### 3.2 平板 AVD（2560×1600 @ 320dpi，Android 17）

窗口宽 1280dp：

> 下表为 1.0.0 时的记录（侧栏当时含「导入」）；1.1.0 侧栏已改为「电台/发现/电视」并在 3.5 中验证。

| 验证项 | 结果 |
| --- | --- |
| 宽屏布局 | 左侧 `NavigationRail`（电台/发现/导入/电视）+ 电台双栏；右侧初始显示「选择一个电台开始收听」；标题栏「声视界」与收藏置顶提示正常 |
| 宽屏播放 | 点选 `CNR News` 后右侧面板显示播放页（名称、操作按钮），状态为「正在播放」；AudioTrack `state:started`，48 kHz；列表左侧仍可滚动并高亮当前项 |
| 旋屏到 800dp 宽 | 通过 `settings put system user_rotation 1` 旋为 1600×2560：切为单栏 + 侧边导航 + 底部迷你播放器；不再显示右侧播放面板；播放不中断 |
| 再旋回宽屏 | 切回双栏；正在播放面板重新出现；播放仍不中断（Activity 未重建，WebView/播放状态保留） |
| 导入页预览 | 输入一行 `Tablet Test Radio,https://stream.radioparadise.com/mp3-192`，显示「识别到 1 个电台」、名称与主机预览、「追加到列表（1）」 |
| 搜索页错误态 | 搜索 `china` 时模拟器网络到 ReelAudio 超时，页面显示「搜索失败 / 连接搜索服务超时，请检查网络后重试」+「重试」；已有 32 个电台列表不受影响 |

截图：

- [Pad 宽屏双栏](../docs/screenshots/tablet-two-pane.png)
- [Pad 旋屏单栏 + 迷你播放器](../docs/screenshots/tablet-rotated-single-pane.png)
- [Pad 导入预览](../docs/screenshots/tablet-import-preview.png)
- [Pad 搜索超时错误态](../docs/screenshots/tablet-discover-timeout.png)

### 3.3 WebView 自动全屏验证方法（本地测试页）

由于构建环境无法连接 famelack.com（DNS 可解析，但 TCP 连接超时；Java/Node/WebView 均失败），无法直接验证真实站点的页面脚本行为。为验证「选中频道后自动全屏」的原生机制，使用 `tools/famelack-test-server.js`：

```powershell
node tools\famelack-test-server.js
# 监听 0.0.0.0:8765
```

在模拟器里把 Famelack 地址设为 `http://10.0.2.2:8765/?autoplay=1`（或手动点页面上的「Play Channel」）。测试页包含一个 loop 的 WAV `<audio>` 和一个模拟 Video.js 的元素；页面播放时会触发脚本：

- 捕获 `<audio>` 的 `play` → 调用 `window.CastingBridge.onMediaPlayback("audio")`；
- 给占位元素加 `.vjs-playing` → 触发 MutationObserver → 再次上报；
- App 侧 `FamelackScreen` 的 JS 注入在 `onPageFinished` 时安装监听；
- 原生层收到回调后设置 `webFullscreen = true`，隐藏 App 外壳并通过 `WindowInsetsControllerCompat` 隐藏系统栏；
- 点「退出全屏」或按返回键设置 `webFullscreen = false` 并恢复系统栏、标题栏、导航。

在 1.0.0 主流程构建上重复了自动播放和点击播放两条路径，均能进入/退出全屏（见手机截图）。WebChromeClient 的 `onShowCustomView` 分支也已接入（站点自带全屏按钮走此路径），但没有在本地测试页上覆盖视频元素原生全屏，真实 famelack.com 上的站点全屏行为需要在可访问该站点的设备上确认。

### 3.4 1.0.1 修复：手机电视导航页出现「Turn your phone upright to continue」

**问题描述**：在手机端打开「电视」导航页时，famelack.com 的页面显示 `Turn your phone upright to continue`，无法继续浏览频道。

**站点实现取证**（从公开页面/资源获取 famelack 当前 HTML、CSS、JS 后核对，仅作为行为分析依据）：

- HTML 中有 `<div class="rotate-overlay">…<p>Turn your phone upright to continue</p></div>` 与 `<div id="app-content">`；
- CSS：`.rotate-overlay` 默认 `display:none`；在 `@media (orientation:landscape)` 中，`html.is-phone:not(.video-open) .rotate-overlay` 变为 `display:flex` 并铺满屏幕，同时 `html.is-phone:not(.video-open) #app-content { visibility:hidden; content-visibility:hidden }`；
- JS：`is-phone` 的判定为 `maxTouchPoints != 0 && (UA 移动端) && Math.min(screen.width, screen.height) < 600`；打开站点自己的电视播放器时 `ks(e)` 会 `classList.toggle('video-open', e)`，关闭播放器时移除；
- 结论：站点在手机上把「横屏 + 未打开播放器」视为不可浏览状态。除了用户把手机横过来，WebView 对 `orientation` 媒体查询的错误计算也会误触该遮罩。

**额外发现（WebView 兼容性问题）**：

在 Android 17 手机模拟器（WebView `145.0.7632.218`，竖屏 1080×2400）打开本地复现页时，通过 WebView DevTools 读取到：

- `innerWidth=411`、`innerHeight=692`、`screen.orientation.type=portrait-primary`、`window.orientation=0`，设备/Activity 均为竖屏；
- 但 `matchMedia('(orientation: landscape)').matches === true`（`portrait` 为 `false`）；
- 同一模拟器上 Chrome `145` 打开同一页面时 `landscape === false`、`portrait === true`，且页面内容正常；
- 即使临时取消竖屏锁定、把 `useWideViewPort/loadWithOverviewMode` 改为 false，WebView 仍返回相反结果。

因此仅靠锁定竖屏不能保证不出现引导；修复同时加入了页面侧覆盖和播放器状态跟踪。

**1.0.1 修复内容**：

1. `MainActivity` 增加方向策略：手机（`smallestScreenWidthDp < 600`）在电视导航/普通页面固定 `SCREEN_ORIENTATION_PORTRAIT`；当 famelack 的 `html.video-open` 为真或站点原生全屏（`customShowing`）时使用 `SCREEN_ORIENTATION_FULL_SENSOR` 允许旋转；Pad 始终 `UNSPECIFIED`（保持横竖屏自适应）。
2. `FamelackScreen` 的 JS 钩子监听 `html.video-open` 的增删，通过 `CastingBridge.onMediaPlayback('video-open')` / `onMediaEnded('video-open-closed')` 通知原生层；保留原有的 `<video>/<audio>` play/ended 与 `.vjs-playing` 监听。
3. 注入 `<style id="castwave-orientation-override">`：
   ```css
   html.is-phone:not(.video-open) .rotate-overlay{display:none !important;}
   html.is-phone:not(.video-open) #app-content{visibility:visible !important;content-visibility:visible !important;}
   ```
   直接覆盖站点的方向引导和内容隐藏规则（仅在非播放器状态生效），不依赖 WebView 的 `orientation` 媒体查询是否正确。

**验证方法**：使用 `tools/famelack-test-server.js` 新增的 `/portrait-gate` 页面，按照 famelack 当前手机页的相同选择器/类名与 `@media (orientation: landscape)` 规则模拟方向引导；模拟器将 Famelack 地址指向 `http://10.0.2.2:8765/portrait-gate`，通过 WebView DevTools 和 `uiautomator`/`dumpsys` 读取状态。

**验证结果**（1.0.1 APK，Android 17 手机模拟器）：

| 步骤 | 设备/页面状态 | 结果 |
| --- | --- | --- |
| 打开电视导航页，未播放 | 竖屏，`html.is-phone`，`html.video-open` 不存在 | 注入样式生效：`.rotate-overlay` 的 computed display 为 `none`、`#app-content` 的 visibility 为 `visible`；页面正文与按钮可见，UI 层没有「Turn your phone upright to continue」 |
| 浏览时把模拟器设备物理旋转到横屏（`adb emu rotate`，`user_rotation` 不生效于锁定的 Activity） | 设备方向为 landscape，Activity 仍锁定竖屏 | `requestedOrientation=SCREEN_ORIENTATION_PORTRAIT`；显示仍为 `1080x2400`（竖屏）；页面内容可见、无引导遮罩 |
| 点击测试页「Play TV channel」 | 页面添加 `html.video-open` 并播放音频；JS 上报 `video-open` | App 隐藏外壳进入全屏；`requestedOrientation=SCREEN_ORIENTATION_FULL_SENSOR`；由于设备已物理横置，Activity 旋转到横屏 `2400x1080`；页面内容可见、无引导遮罩；顶部有「退出全屏」 |
| 点击「退出全屏」 | `html.video-open` 仍为真 | App 外壳（导航/标题）恢复，Activity 仍为 `FULL_SENSOR`/横屏，页面内容可见；引导遮罩仍隐藏 |
| 点击「Close player」 | 页面移除 `html.video-open`，JS 上报 `video-open-closed` | App 将 `requestedOrientation` 切回 `SCREEN_ORIENTATION_PORTRAIT`；显示从 `2400x1080` 回到 `1080x2400`，底部导航恢复，页面为「Player closed」状态、无引导遮罩 |

专项截图：

- [方向引导修复后的竖屏页面](../docs/screenshots/phone-orientation-gate-fixed.png)（设备物理横置但 App 锁定竖屏，页面内容可见）
- [电视播放器打开时的横屏全屏](../docs/screenshots/phone-tv-playback-landscape.png)（`video-open` 状态下允许横屏）

**本项限制**：验证使用的是按 famelack 当前页面结构写的本地模拟页（真实 famelack.com 在本构建环境仍不可达）；真实站点需要在可访问它的 Honor Magic8 Pro / 其他真机上确认类名/结构与当前取证一致，以及系统的方向锁定/传感器行为。

### 3.5 1.1.0 验证：广播后台播放、电视不后台、发现两步勾选、设置导入

本节为最终 1.1.0 APK 在 Android 17 手机/平板模拟器上的专项验证。真实 famelack.com 与真实 radioinfo 站点在当前环境仍不可稳定访问，电视/搜索相关验证使用本地测试服务器；真实站点和真机项见第 4 节。

**准备与测试环境**：

- 手机 AVD：`casting_api37`（1080×2400 @ 420dpi）；平板 AVD：`casting_tablet`（2560×1600 @ 320dpi）。
- 运行 `node tools\famelack-test-server.js`；它现在提供：
  - `/`：手动 Play/Stop 的电视测试页；
  - `/?autoplay=1`：自动播放触发全屏的页面；
  - `/portrait-gate`：方向引导复现页；
  - `/search?name=...`：测试用 RadioInfo 搜索结果页（3 条有效唯一候选 + 1 条重复 + 1 条无效地址）；
  - `/tone.wav`：300 秒测试音频（用于后台播放验证）。
- 手机模拟器把 Famelack 地址设为 `http://10.0.2.2:8765/`、RadioInfo 地址设为 `http://10.0.2.2:8765`；通过设置内导入加入 `TestRadio,http://10.0.2.2:8765/tone.wav`。
- 通过 `adb shell dumpsys activity services`、`dumpsys media_session`、`dumpsys audio`、`dumpsys notification`、`uiautomator` 和 WebView DevTools 取证。

#### 3.5.1 广播后台播放

| 验证项 | 操作/观察 | 结果 |
| --- | --- | --- |
| 通知权限与首次播放 | 首次点播 `TestRadio` | 系统弹出通知权限请求；授权后 `POST_NOTIFICATIONS: granted=true`；通知记录含 `pkg=com.deepseed.casting`、`id=1001`、标题 `TestRadio`、2 个操作 |
| 前台服务与媒体会话 | 播放中 | `PlaybackService` `isForeground=true foregroundId=1001`；`dumpsys media_session`：`state=PLAYING(3)`；`dumpsys audio`：本应用 `AudioTrack state:started`（8000 Hz） |
| 按 Home 后 | `input keyevent 3`，等待后检查 | `PlaybackService` 仍为前台服务；媒体会话 `PLAYING`，AudioTrack `started`；播放未中断 |
| 锁屏 | `input keyevent 26` 熄灭屏幕后等待 | `dumpsys power`：`mWakefulness=Asleep`；媒体会话仍 `PLAYING`，AudioTrack 仍 `started` |
| 媒体控制暂停/恢复 | `input keyevent 127`（媒体暂停）→ 检查 → `126`（媒体播放）→ 检查 | 暂停后会话 `PAUSED(2)` 且不再有 `state:started` 的 AudioTrack；播放后恢复 `PLAYING(3)` 且 AudioTrack 重新 `started` |
| 返回 App 的 UI | 按 Home 后重新拉起 MainActivity | UI 显示「正在播放」、`TestRadio`，与媒体会话状态一致 |

说明：验证时通知权限弹窗被授权后，通知正常出现且播放继续。未在模拟器上测试拒绝授权后的通知展示和真机 OEM 后台策略；`force-stop` 会结束服务和播放，这是 Android 的预期行为。

#### 3.5.2 电视不后台

| 验证项 | 操作/观察 | 结果 |
| --- | --- | --- |
| 广播与电视切换 | 广播播放中切到电视并点测试页「Play Channel」 | 广播服务会话变为 `PAUSED(2)`；WebView 出现 `AAudio state:started`；App 外壳隐藏并显示「退出全屏」 |
| 按 Home 后 | `input keyevent 3`，等待 3 秒 | `dumpsys audio` 无 `state:started` 的 AudioTrack；`dumpsys activity services` 中没有本应用的电视前台服务（广播会话此时为 PAUSED）；电视页面被卸载 |
| 返回 App | 重新拉起 MainActivity，等待页面重新加载 | UI 恢复标题栏/底部导航，显示手动测试页；WebView DevTools 显示 `location.href=http://10.0.2.2:8765/`，`audio.paused=true`、`currentTime=0`，不会自动续播原频道 |

电视页面在 `ON_STOP` 时由 `FamelackScreen` 执行暂停 JS、`onPause()/pauseTimers()`，并加载 `about:blank` 卸载页面；`ON_START` 时重新加载配置的起始地址。

#### 3.5.3 发现页两步搜索与唯一性

测试使用本地 `/search` stub（5 行 HTML：3 个唯一有效地址、1 个与第一行规范化后重复的地址、1 个 ftp 无效地址）：

| 验证项 | 操作/观察 | 结果 |
| --- | --- | --- |
| 搜索不写库 | 点「搜索」后观察电台数量 | 电台列表仍为 1 个（未搜索前只有 `TestRadio`）；没有自动添加 |
| 选择弹窗 | 搜索 `jazz` 成功后 | 自动弹出「选择要添加的电台」；显示 3 个候选、可添加 3 个、已在列表 0 个；按钮初始为「添加所选」且不可用，默认勾选 0 |
| 只加勾选 | 勾选前 2 项并点「添加所选（2）」 | 页面显示「已添加 2 个电台」；跳过 0；还有 1 个未添加；电台列表从 1 变 3，第三项 `Local Jazz Three` 未加入 |
| 再次搜索去重 | 再次搜索 `jazz` | 弹窗显示「可添加 1 个，已在列表 2 个」；`Local Jazz One/Two` 标记「已在列表中」；只勾选并添加 `Local Jazz Three`，结果新增 1、剩余 0 |
| 取消/不勾选 | 关闭弹窗或保持默认不勾选 | 不调用仓库写入，列表不变（已在默认 0 勾选时验证按钮禁用） |

`DiscoverSelectionTest` 另覆盖了结果内重复合并、已有列表标记、不同名称同 URL 去重、无效地址过滤、只返回勾选且可添加的候选等纯逻辑。测试用 stub 中的重复/无效项由 `RadioInfoParser` 预先过滤，因此弹窗显示的是 3 个唯一有效候选。

#### 3.5.4 设置主菜单与导入迁移

- **手机**：底部栏只有「电台 / 发现 / 电视」；齿轮进入全屏「设置」主菜单，包含「导入广播源」「Famelack 电视页面地址」「RadioInfo 搜索服务地址」和版本信息；设置页内导入 `TestRadio,http://10.0.2.2:8765/tone.wav` 后显示「已追加 1 个电台到列表末尾」，点「去电台列表」关闭设置并切到电台页；返回键顺序为导入页→设置菜单→主界面；设置内地址对话框可打开、取消/返回。
- **平板**：侧边栏只有三项（电台/发现/电视），设置主菜单与「导入广播源」子页可进入并正常显示。验证时平板显示的是默认服务地址。
- 设置页为全屏路由；打开设置时主内容（包括电视 WebView）不参与组合，电视播放会停止，广播服务不受影响。

#### 3.5.5 回归与其他

- **视频轨电台**：加入 `https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8` 作为电台播放；NowPlaying 页出现 `android.view.SurfaceView`，logcat 出现 `Creating an asynchronous MediaCodec adapter for track type video` 与 `video/avc` 解码配置，未崩溃。说明服务化后的 `MediaController` + `PlayerView` 仍可显示视频轨。
- 1.0.1 的方向引导修复代码仍保留在 `FamelackScreen` 中；1.1.0 的电视测试使用手动测试页，未在 1.1.0 重新执行 3.4 的方向专项步骤。原有 MP3/HLS 播放、收藏/删除、发现错误态等基础能力的 1.0.0 记录仍见 3.1/3.2。
- 新增 4 个 `DiscoverSelectionTest`，现有 30 个测试保持通过（1 个 live 用例外默认跳过）；最终构建为 `versionCode 3 / versionName 1.1.0`。

1.1.0 截图：

- [设置主菜单](../docs/screenshots/phone-settings-menu.png)
- [设置内导入页](../docs/screenshots/phone-settings-import.png)
- [发现页勾选弹窗](../docs/screenshots/phone-discover-selection.png)

### 3.6 1.1.4 验证：页面保活、后台播放、历史返回、取消自动全屏与诊断迁移

**环境与说明**：Android 17 / Pixel_10（1080×2424 @ 420dpi，WebView 145.0.7632.218）。本环境无法直连 `famelack.com`；1.1.4 又移除了 App 内 WebView 代理。实测中系统的 HTTP 代理设置不会进入 Android WebView（原生 `HttpURLConnection` 探测可走系统代理并返回 HTTP 200，但 WebView 仍超时），因此 1.1.4 的页面行为用本地测试服务器 `tools/famelack-test-server.js` 验证；真实 `famelack.com` 的主页失败提示用站点不可达场景验证。手机上的系统 VPN/魔法上网路径仍需真机复测。

| 检查项 | 结果与证据 |
| --- | --- |
| 首次进入才加载 | 冷启动停在电台页时不创建电视 WebView；点「电视」后加载 `http://10.0.2.2:8765/`，uiautomator 可见 `CastWave TV Test`、`Play Channel`。 |
| 跨页签/设置/后台保活 | 播放后切到电台再回电视，页面仍为同一 WebView，CDP 的 `audio.currentTime` 从 28 秒继续到 51 秒；打开设置再关闭，页面标题/历史内容仍在，未重载；按 Home 后 WebView 目标仍存在，音频 `paused=false`、`currentTime` 继续增长（`document.hidden=true`）。 |
| 电视后台播放 | 点 `Play Channel` 后 `dumpsys activity services` 出现 `com.deepseed.casting/.player.TvPlaybackService`，`isForeground=true`、媒体播放类型前台通知常驻；按 Home 后音频仍继续。 |
| 后台服务停止 | 启动本地电台 `Test Radio` 后，`TvPlaybackService` 从服务列表消失；返回电视页，CDP 显示 `audio.paused=true`。 |
| WebView 历史返回 | 通过 CDP `history.pushState` 增加历史项后按系统返回，页面 URL 从 `?history=1` 回到 `/`，App 未退出；再次按返回，弹出「退出声视界？」确认框。 |
| 退出确认 | 点「退出」后 App 进程结束，`TvPlaybackService` 不再运行；取消路径保留页面/播放（退出框显示「继续浏览」）。 |
| 取消自动全屏 | 点击 `Play Channel` 后标题「网络电视」与底部「电台/发现/电视」仍在；没有「退出全屏」浮层；电视前台服务启动。Pad 同样保持侧边栏和标题栏。 |
| 设置内诊断 | 设置主菜单出现「电视页诊断」，原电视页顶栏只剩「刷新」「设置」；从未进入电视页时诊断页显示「尚未打开电视页」与「前往电视页」；进入后显示 WebView 版本、当前 URL、`readyState`、`#app-content` 高度等；「测试连接」得到 `famelack.com` HTTP 200 / 143,874 字节、`data.famelack.com` HTTP 200 / 37,665 字节。 |
| 魔法上网弹窗 | 真实 `https://famelack.com/` 在本环境失败后，uiautomator 显示标题「看电视需要魔法上网」、正文、「魔法/VPN」「打开系统设置」「关闭」「重试」。点击「魔法/VPN」后顶层 Activity 变为 `com.android.chrome/.ChromeTabbedActivity`，`dumpsys` 的 Intent 为 `ACTION_VIEW`、`dat=https://www.xmrth.lol/auth/register?code=aukx`，确认由系统浏览器打开。 |
| 代理移除 | `app/src` 中已无 `WebViewProxy`、`ProxyController`、`androidx.webkit` 等引用；`app/build.gradle.kts` 移除 WebKit 依赖；设置菜单无代理入口，旧偏好清理代码保留。 |
| Pad 布局 | 在 Pixel_10 上用 `wm size 1600x2560` + `wm density 320`（约 800dp 宽）模拟 Pad：主导航为左侧栏，电视页占单一主内容区；播放时侧边栏与标题栏仍显示；切到电台再回电视，页面和音频继续（CDP `currentTime` 13.7 秒），未重载。 |
| 单测与构建 | `:app:assembleDebug :app:testDebugUnitTest` 成功；39 个用例、0 失败、1 跳过。 |
| APK | `dist/shengshijie-1.1.4-debug.apk`；14,455,707 字节；SHA-256 `B8C963232F0FADA493A35808CF987D4B94A995FB25563740CDF79EE3098B964C`；v2 调试签名验证通过；`versionCode 7 / versionName 1.1.4`。 |

**未在本环境验证**：真实 `famelack.com` 在系统 VPN/魔法上网下 1.1.4 的页面加载/播放/退后台行为；真实站点的视频频道与 YouTube iframe 暂停逻辑；真实站点子页面加载失败不弹主页面提示的边界（代码按 `mainPageLoaded` 与主框架事件判断）；Pad 使用真实 `casting_tablet` AVD 的完整横屏流程（本次用手机镜像放大到 Pad 宽度验证布局）。

## 4. 未覆盖 / 需真机确认

- 荣耀 Magic8 Pro 真机安装与运行（当前无连接真机）；重点确认：系统安装未知来源提示、音频输出路由/蓝牙、分屏/悬浮窗、长时间后台行为、系统深色模式。
- 真实 famelack.com 页面的频道选择、播放、站点原生全屏和站点子页行为；1.1.4 移除 App 内代理后，需在开启系统 VPN/魔法上网的手机上验证页面加载、切到其他 App/锁屏后的声音持续、原生电台与电视互斥，以及站点视频/YouTube 嵌入的暂停逻辑。手机 WebView 159 上的页面渲染仍需用户安装后确认。
- 真实 radioinfo 搜索结果的发现页两步勾选流程（1.1.0 使用本地 `/search` stub 验证）；需确认真实站点返回的 30 条结果在弹窗中的显示、滚动和勾选。
- 通知权限拒绝路径、真机厂商省电策略下的长时间后台播放、蓝牙/耳机拔出和音频焦点抢占（模拟器已验证 Home/锁屏和媒体键控制）。
- Activity 被系统回收后由服务重新连接（代码已实现 MediaController 重连；本次未做强制回收 Activity 的端到端验证）。
- 折叠屏/自由窗口极端尺寸；当前按 600dp / 840dp 两档断点适配横竖屏和平板。
- 部分流地址可能受地域或站点失效影响；这不是 App 逻辑问题，播放页会显示具体错误并允许重试。

## 5. 复现验证

```powershell
# 1) 构建 + 单测（第三方站点测试默认跳过）
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest

# 2) 安装到模拟器/真机
adb install -r .\app\build\outputs\apk\debug\app-debug.apk

# 3) 可选：真实 radioinfo 联调
$env:LIVE_RADIOINFO_TEST = "1"
.\gradlew.bat :app:testDebugUnitTest --tests "com.deepseed.casting.data.RadioInfoClientTest"

# 4) 可选：电视保活 / 后台播放 / 历史返回 / 方向引导 / 发现页搜索 stub
node tools\famelack-test-server.js
# 自动播放：把 Famelack 地址改为 http://10.0.2.2:8765/?autoplay=1
# 方向引导验证：把 Famelack 地址改为 http://10.0.2.2:8765/portrait-gate
# 电视保活/后台/历史验证：把 Famelack 地址改为 http://10.0.2.2:8765/，手动点 Play Channel
# 后台验证：按 Home 后用 CDP 读 audio.currentTime；或查看 TvPlaybackService 是否 isForeground=true
# 历史返回：在 WebView 页面内产生历史后按系统返回；到根节点再按返回查看退出确认
# 发现页搜索 stub：把 RadioInfo 地址改为 http://10.0.2.2:8765，搜索任意关键词
# 测试音频：http://10.0.2.2:8765/tone.wav（300 秒，可在导入页添加为 http://10.0.2.2:8765/tone.wav）

# 5) 可选：1.1.4 真实 famelack / 系统 VPN / 诊断验证
# 在系统里开启 VPN/魔法上网（不再有 App 内 WebView 代理设置）；Famelack 地址保持 https://famelack.com/
# 设置 → 电视页诊断 → 「测试连接」；原生探测应显示 famelack.com 和 data.famelack.com 均 HTTP 200
# 页面快照应显示 viewport 与 #app-content 高度均大于 0
# 主页失败时：关闭系统 VPN 后重新进入电视页，确认弹出「看电视需要魔法上网」提示；点「魔法/VPN」应由系统浏览器打开链接
# 模拟器需足够 guest RAM（例如 -memory 3072），否则 2 GB AVD 可能触发 lowmemorykiller
# 本环境的 WebView 不使用模拟器 HTTP 代理；真实站点需用系统 VPN 验证
```
