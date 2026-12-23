# 声视界（CastWave）

一个可以在 Android 手机和平板上收听网络广播、收看网络电视的 App。首版面向 **荣耀 Magic8 Pro（MagicOS 10 / Android 16）**，同时做了 Pad 自适应布局。

- 技术栈：Kotlin 2.0 + Jetpack Compose（Material 3）+ Media3/ExoPlayer 1.4 + Android WebView
- 包名：`com.deepseed.casting`
- 版本：`1.1.4`（电视页保活与后台播放、WebView 历史返回、取消自动全屏、移除 App 内代理、电视诊断迁入设置、魔法上网提示）
- 最低系统：Android 8.0（API 26）；`targetSdk 34` / `compileSdk 34`

| 手机 · 电台列表 | 手机 · 正在播放 | Pad · 双栏 |
| --- | --- | --- |
| ![手机电台列表](docs/screenshots/phone-radio-list.png) | ![手机正在播放](docs/screenshots/phone-now-playing.png) | ![Pad 双栏](docs/screenshots/tablet-two-pane.png) |

> 上图 Pad 数据与手机数据为验证期间产生（包含一次真实的 ReelAudio 搜索）。1.1.4 的电视页保活、后台播放、历史返回、取消自动全屏、诊断迁移和提示流程由本地测试页与模拟器验证；真实 famelack 站点需在系统 VPN/魔法上网环境复测，原因见下文「已知限制」。

## 功能一览

| # | 需求 | 实现方式 |
| --- | --- | --- |
| 1 | 直接接入 famelack.com 界面并保持页面状态 | 「电视」页用 WebView 加载 `https://famelack.com/`，首次访问才创建；之后切页签、打开设置/正在播放、退到后台再回来都不卸载、不重载。页面加载完成后注入监听脚本，捕获 `<video>`/`<audio>` 事件、Video.js `.vjs-playing` 和 `html.video-open` 状态，用于电台互斥与后台播放。系统返回优先走 WebView 历史，历史到底才弹出退出确认。点击频道/开始播放不再自动隐藏标题栏、导航栏或系统栏；站点自己的全屏按钮仍通过 `WebChromeClient.onShowCustomView` 进入原生全屏。另注入 CSS 覆盖 famelack 手机页的横屏引导遮罩。 |
| 2 | 支持设置网络广播源，复制文本后自动解析电台信息和列表 | 入口在「设置 → 导入广播源」：支持 M3U / EXTINF、PLS、`名称 + 地址` 纯文本、radio-browser JSON、radioinfo 结果页 HTML。文本框内容变化即自动解析并预览；确认后追加入库。还支持填入远程 M3U/PLS/文本地址，拉取后自动解析。 |
| 3 | 收藏当前广播并把收藏放到排序列表最前面 | 列表项、正在播放页、迷你播放器都有收藏星标。仓库按「收藏优先，其次原始追加顺序」排序；收藏状态持久化。 |
| 4 | 支持 Pad 自适应桌面展开 | 主导航只有「电台 / 发现 / 电视」，手机底部导航、Pad 侧边栏（≥ 600dp）；≥ 840dp 时「电台」页变为左列表 + 右播放面板的双栏布局；Pad 横竖屏切换实时重排，不打断播放。Pad 的电视页继续沿用侧边栏 + 单一主内容区，不新增应用级双栏；页面保活、返回、取消自动全屏和后台播放与手机一致。 |
| 5 | 集成 radioinfo.duckdns.org，查询结果可勾选后追加到列表末尾 | 「发现」页调用 `https://radioinfo.duckdns.org/search?name=<关键词>`，解析 `station-row` 的地址、名称、国家、语言、风格。搜索只生成候选，完成后弹出结果列表供勾选；只有勾选的电台才会加入列表。重复地址（结果内部重复与已存在于列表）按规范化 URL 过滤，最终写库时仓库再次校验；未勾选/取消不写入。 |
| 6 | 支持广播频道删除 | 列表项和正在播放页均提供删除按钮，二次确认后删除并持久化；若删除的是当前播放频道会同时停止播放。 |
| 7 | Android 版本先支持荣耀 Magic8 Pro 的版本 | 使用 Android 标准 API（无厂商私有依赖），`minSdk 26` / `targetSdk 34`，可在 MagicOS 10（Android 16）安装运行；已在 Android 17 手机和平板模拟器（16 KB page size 镜像）完成主流程验证。真机专项验证见「已知限制」。 |
| 8 | 广播与电视都支持后台播放 | 广播播放器使用 Media3 `MediaSessionService`，提供系统媒体通知/锁屏播控。电视使用 `TvPlaybackService` 前台服务（常驻通知、partial wake lock）；Home、锁屏、切换其他 App 或 App 内其他页签时继续播放。开始播放原生广播会暂停电视音频并停止电视前台服务；开始电视播放会暂停原生广播。手动退出、移除任务或关闭电视播放时停止服务。 |
| 9 | 电视页加载兜底 | 移除 App 内「WebView 代理」功能，WebView 使用系统网络/VPN。保留 Chrome 兼容 UA；20 秒未完成加载时显示超时提示、重试、清缓存重试和浏览器入口。 |
| 10 | 电视页诊断（移至设置） | 电视页顶栏不再显示「诊断」按钮；设置主菜单新增「电视页诊断」子页。可查看 WebView 版本、UA、当前 URL、页面 DOM/可见性、视口与 `#app-content` 高度、控制台消息，并直接用系统网络探测 famelack 首页和数据接口；提供重新读取、测试连接、复制报告、浏览器打开、清缓存/站点数据、默认 UA 重载。从未打开过电视页时显示空状态与「前往电视页」。 |
| 11 | 电视页真实渲染修复 | WebView 在尚未完成布局（宽高为 0）时加载页面，Chromium 会把 CSS 视口高度单位（`vh`/`svh`/`dvh`）算成 0，famelack 的整条高度链随之坍缩，表现为 DOM/诊断看起来正常、画面却只有站点背景色。1.1.3 设置 `MATCH_PARENT` 布局参数，并等 WebView 实际宽高大于 0 后才 `loadUrl`；诊断快照同时报告 `viewport` 和 `#app-content` 高度，便于以后识别同类问题。 |
| 12 | 主页加载失败提示魔法上网 | 电视主页首次加载失败（主框架网络/HTTP 错误、20 秒超时或空白页）且当前网络尚未加载成功时弹出标题为「看电视需要魔法上网」的提示；说明需要系统 VPN/魔法上网，App 不再提供内置代理；提示内和错误页均提供文字为「魔法/VPN」的链接，点击用系统浏览器打开 `https://www.xmrth.lol/auth/register?code=aukx`。提示包含「重试」「打开系统设置」「关闭」，每次加载失败只弹一次；子资源错误和站点子页错误不触发。 |

## 界面

| 场景 | 截图 |
| --- | --- |
| 首次打开（空列表） | ![首次打开](docs/screenshots/phone-empty-state.png) |
| 导入页自动解析（Pad） | ![导入解析](docs/screenshots/tablet-import-preview.png) |
| Pad 旋转后单栏 + 迷你播放器 | ![Pad 旋转](docs/screenshots/tablet-rotated-single-pane.png) |
| 1.0.x 历史截图：电视自动全屏（1.1.4 已取消） | ![电视全屏](docs/screenshots/phone-webview-fullscreen-test.png) |
| 1.0.1 方向引导修复（本地测试页，竖屏导航） | ![方向引导修复](docs/screenshots/phone-orientation-gate-fixed.png) |
| 1.0.1 电视播放横屏全屏（本地测试页） | ![横屏全屏](docs/screenshots/phone-tv-playback-landscape.png) |
| 1.1.0 设置主菜单 | ![设置主菜单](docs/screenshots/phone-settings-menu.png) |
| 1.1.0 设置内导入页 | ![设置内导入页](docs/screenshots/phone-settings-import.png) |
| 1.1.0 发现页勾选弹窗 | ![发现页勾选弹窗](docs/screenshots/phone-discover-selection.png) |

> 1.0.0/1.0.1 时期的旧截图里，主导航仍包含「导入」；1.1.0 已把导入迁入设置主菜单，新的设置/发现截图见上表最后三行。

## 快速开始

环境要求：JDK 17+（已用 JDK 21 验证）、Android SDK Platform 34、Build Tools 34.0.0。

```powershell
# Windows（仓库自带 Gradle Wrapper 8.7）
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest

# 安装到已连接设备（需开启 USB 调试）
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

- 如果 `local.properties` 不存在，请写入 `sdk.dir=你的 Android SDK 路径`，或设置 `ANDROID_HOME`。
- 仓库内附了一个本地构建好的可安装包：[`dist/shengshijie-1.1.4-debug.apk`](dist/shengshijie-1.1.4-debug.apk)（调试签名，仅用于体验/测试；正式发布请换成自己的 release 签名；SHA-256 `B8C963232F0FADA493A35808CF987D4B94A995FB25563740CDF79EE3098B964C`）。
- 单元测试包含一个默认跳过的第三方站点联调测试，按需运行：
  ```powershell
  $env:LIVE_RADIOINFO_TEST = "1"
  .\gradlew.bat :app:testDebugUnitTest --tests "com.deepseed.casting.data.RadioInfoClientTest"
  ```

## 使用说明

### 电台

- 点选频道开始播放。手机端会进入全屏播放页（系统栏沉浸）；点左上角返回可回到列表，此时底部显示迷你播放器。
- 广播由前台服务持有：按 Home、切到其他 App 或锁屏后继续播放，通知栏/锁屏显示正在播放的电台并可暂停/恢复。Android 13+ 首次播放会申请通知权限；即使拒绝授权，播放本身仍可继续，只是通知可能不显示。
- 星标按钮收藏/取消收藏；收藏的电台会自动置顶，列表顶部显示「N 个收藏已置顶」。
- 垃圾桶按钮删除频道，会先弹确认框。
- 播放支持普通网络音频（MP3/AAC 等）与 HLS（`.m3u8`）；如果流里带视频轨，播放页会自动显示视频。

### 发现（radioinfo.duckdns.org）

1. 输入关键词（例如 `jazz`、`china`、`news`）并点「搜索」。第一步只搜索，**不会直接修改电台列表**。
2. 搜索成功后自动弹出结果列表：按站点返回顺序列出有效且去重的候选；已在电台列表中的地址会显示「已在列表中」并禁止勾选。弹窗默认不勾选，可逐项勾选或用「全选可添加」选择全部可添加项。
3. 点「添加所选（N）」才会把勾选的电台交给仓库入库；未勾选、取消或关闭弹窗都不会添加。仓库再按规范化 URL 对最新列表做一次唯一性检查，跳过重复项并显示本次实际新增/跳过数量。
4. 添加完成后结果区显示新增名称、跳过数量与尚未添加的候选，可点「继续选择」或「去电台列表」。
5. 如果站点返回超时/HTTP 错误，会显示原因和「重试」按钮，不会破坏现有列表。

### 导入

入口：右上角齿轮 → **设置主菜单** → 「导入广播源」；电台列表为空时，首页的「粘贴广播源文本」按钮也会直接打开同一个导入页。主导航不再保留「导入」标签。

把文本粘贴进文本框即可实时看到「识别到 N 个电台」与预览；确认后点「追加到列表」。
也可以填写远程地址（M3U/PLS/文本 URL）后点「获取并解析」，内容会填入文本框再进入预览。

支持格式示例：

```text
#EXTM3U
#EXTINF:-1 tvg-country="CN" tvg-language="Chinese" group-title="新闻",中国之声
https://example.com/radio.m3u8
#EXTINF:-1,我的电台
http://example.com/live.mp3
```

也支持：

- 每行 `名称 | 地址`、`名称, 地址` 或只有地址；
- PLS：`File1=...` / `Title1=...`；
- radio-browser 风格的 JSON 数组（`name` / `url_resolved` / `url` / `tags` / `country` / `language`）；
- 直接粘贴 radioinfo 结果页 HTML；
- `samples/sample-radio.m3u` 提供了可直接粘贴的示例。

### 电视

- 默认加载 `https://famelack.com/`（可在右上角设置里改地址）。
- 电视页首次访问时才创建 WebView。之后切到电台/发现、打开设置或正在播放、Home/锁屏/切到其他 App 再回来，都保留同一个 WebView 页面和播放状态，不重新加载。
- 不再自动全屏：点击频道/开始播放不会隐藏 App 外壳或系统栏；站点自己的全屏按钮仍可进入原生全屏。手机端只在站点播放器打开（`html.video-open`）时允许旋转。
- 系统返回键优先走 WebView 历史（`canGoBack`/`goBack`）；到达历史根节点时才弹出「退出声视界？」确认框，取消保留页面和播放，确认后停止电视播放并退出。
- 顶部刷新按钮重新加载页面；网络错误时显示原因、「重试」「在浏览器打开」「清缓存重试」。
- 页面 20 秒仍未完成加载时显示超时提示。WebView 使用系统网络/VPN，不再提供 App 内 HTTP/SOCKS 代理；如需魔法上网请在系统里开启。WebView 使用 Chrome 兼容 UA，以减少站点拒绝 WebView 特征的情况。
- 电视播放期间启动原生电台会暂停网页媒体并停止电视前台服务；开始电视播放会暂停原生电台。电视使用前台服务与常驻通知，Home、锁屏或切走 App 时继续出声；手动退出、移除任务或关闭播放后停止。
- 首页首次加载失败（主框架网络/HTTP 错误、超时或空白页）会弹出「看电视需要魔法上网」提示，包含「重试」「打开系统设置」「关闭」以及文字为「魔法/VPN」的链接；点击链接会用系统浏览器打开 `https://www.xmrth.lol/auth/register?code=aukx`。同一加载尝试只提示一次；子资源错误、站点内部子页错误不触发。
- 页面加载时机：WebView 会等到自身完成布局（实际宽高大于 0）后再加载地址，避免 CSS `vh`/`svh` 被错误算成 0 导致整页高度坍缩。这个修复针对的是“页面已经加载完成、诊断里 DOM 也有内容，但画面只有背景色”的情况，不是网络超时或缓存问题。
- **手机方向**：手机端在电视导航页固定竖屏；当站点打开自己的播放器（`html.video-open`）或站点原生全屏时允许旋转，退出播放器后恢复竖屏。Pad 不锁定方向。同时 App 会覆盖 famelack 手机页的 `.rotate-overlay` 方向引导并保持 `#app-content` 可见，避免部分 WebView 在竖屏也误判 CSS `orientation: landscape` 时弹出「Turn your phone upright to continue」。

### 设置

右上角齿轮进入全屏的**设置主菜单**，包含：

- **导入广播源**：粘贴文本或远程地址，解析后追加到电台列表；
- **Famelack 电视页面地址**：默认 `https://famelack.com/`；
- **RadioInfo 搜索服务地址**：默认 `https://radioinfo.duckdns.org`；
- **电视页诊断**：查看 WebView 版本/UA、页面 DOM/可见性、视口高度与 `#app-content` 高度、控制台消息，原生测试 famelack 首页和数据接口；提供清缓存、清除站点数据、默认 UA 重载、浏览器打开和复制报告。从未打开过电视页时显示空状态和「前往电视页」。
- 两个地址在「编辑服务地址」对话框中修改；「恢复默认」恢复两个地址。地址必须以 `http://` 或 `https://` 开头。
- 设置页是 App 内覆盖层；打开设置时电视页保留在下方继续播放，广播播放也不会中断。移除旧版本代理配置后，App 会在启动时清理旧的代理偏好项。

### 数据保存

- 电台列表、收藏、顺序、添加时间、来源保存在应用私有 `SharedPreferences` 中，重启后恢复。
- 设置保存在应用私有 `SharedPreferences`。
- 应用无账号、无统计上报；不主动向除上述两个站点、你添加的流地址之外的服务器发请求。

## 工程结构

```text
app/src/main/java/com/deepseed/casting/
├── MainActivity.kt             # 单 Activity；沉浸式全屏与 WebView 全屏容器
├── AppViewModel.kt             # 播放/搜索/导入/设置状态编排
├── data/
│   ├── Models.kt               # Station / ParsedStation / AddSummary
│   ├── StationRepository.kt    # 追加、去重、收藏置顶、删除、持久化
│   ├── StationStore.kt         # SharedPreferences + Gson
│   ├── PasteTextParser.kt      # M3U/EXTINF/PLS/纯文本/JSON/只读 HTML 解析
│   ├── RadioInfoParser.kt      # ReelAudio 结果页解析
│   ├── RadioInfoClient.kt      # 搜索客户端
│   ├── SimpleHttp.kt           # 轻量 GET 客户端（gzip、超时、UTF-8）
│   ├── AppSettings.kt          # 可配置的 Famelack / RadioInfo 地址（并清理旧代理偏好）
│   ├── WebViewCompat.kt        # Chrome 兼容 UA 转换
│   ├── WebViewDiagnostics.kt   # 页面快照、控制台条目与原生网络探测
│   ├── DiscoverSelection.kt    # 发现页候选过滤、唯一性判断与勾选
│   └── HtmlText.kt             # HTML 实体解码
├── player/
│   ├── PlaybackController.kt   # MediaController 客户端与播放状态同步
│   ├── PlaybackService.kt      # MediaSessionService，持有 ExoPlayer 与媒体会话
│   └── TvPlaybackService.kt    # 电视后台播放前台服务（常驻通知 + partial wake lock）
└── ui/
    ├── CastingApp.kt           # 根布局、手机/Pad 自适应、路由与对话框
    ├── Components.kt           # 表头、导航、列表项、迷你播放器、图标
    ├── RadioScreens.kt         # 电台列表、正在播放、视频/封面
    ├── DiscoverScreen.kt       # radioinfo 搜索、选择弹窗与结果
    ├── ImportScreen.kt         # 文本与远程地址导入
    ├── FamelackScreen.kt       # 保活 WebView、播放桥、加载超时/空白兜底与魔法上网提示
    ├── TvWebController.kt      # 电视 WebView 动作回调和诊断状态
    ├── TvDiagnosticsContent.kt # 设置内电视页诊断与复制报告
    ├── SettingsScreen.kt       # 全屏设置主菜单、导入子页、诊断子页与地址对话框
    └── theme/Theme.kt
app/src/test/                   # JVM 单元测试（含 DiscoverSelectionTest）与 radioinfo 页面快照
samples/                        # 可粘贴的广播源示例
tools/famelack-test-server.js   # 播放/保活/历史/方向引导/超时/空白页/控制台错误测试页与发现页搜索 stub
docs/VERIFICATION.md            # 详细验证记录
```

## 测试与验证

完整记录见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。摘要：

- JVM 单元测试：**39 个，0 失败，1 个默认跳过**（第三方站点联调用例，设置 `LIVE_RADIOINFO_TEST=1` 才会跑）。`DiscoverSelectionTest`、`WebViewCompatTest`、`WebViewDiagnosticsTest` 以及解析/仓库测试全部通过。
- Android 17 手机模拟器（1.1.4，本地测试页）：验证了电视页首次进入才加载、切页签/打开设置/退后台再回来不重载、后台音频持续播放（`document.hidden=true` 时 `audio.paused=false`、前台服务常驻）；WebView `pushState` 后系统返回先走历史、历史到根弹出退出确认；点击频道不再隐藏标题栏或进入全屏；启动原生电台后电视音频暂停且前台服务停止；设置内诊断可实时读取 WebView 状态并完成原生连接测试。
- Android 17 手机模拟器（1.1.4）：用真实 `https://famelack.com/` 在系统网络不可达时验证了主页面失败弹窗标题、按钮和「魔法/VPN」链接；点击链接后 `dumpsys` 显示由系统 Chrome 打开 `https://www.xmrth.lol/auth/register?code=aukx`，不是 App 内 WebView。
- Android 17 手机模拟器（1.1.4，放大到 1600×2560 / 320dpi 模拟 Pad）：验证了侧边栏 + 单主内容区布局、电视页首次加载、播放时外壳仍可见、切页签后页面与音频状态保留。
- Android 17 手机模拟器（1080×2400）：1.1.0 验证了广播播放后按 Home/锁屏仍在播放、媒体通知/暂停恢复、电视退后台无声音且返回重载、发现页两步勾选与唯一性、设置内导入、视频轨电台 SurfaceView 渲染和通知权限授权；1.0.0 主流程还覆盖了 MP3/HLS 真实播放、真实搜索、收藏置顶、删除与持久化。
- Android 17 平板模拟器（2560×1600 @ 320dpi）：1.1.0 验证了侧边栏只有电台/发现/电视、设置主菜单与设置内导入；1.0.0 主流程覆盖了双栏、旋屏单栏与迷你播放器。
- 真实站点联调：1.0.0 曾验证 ReelAudio 搜索 `jazz` 返回 30 条；1.1.0 的发现页两步流程使用本地测试服务器的 `/search` stub 做确定性验证，真实站点搜索结果需在真机上按同样流程确认。
- 1.0.1 方向引导修复：用本地页面复现 famelack 手机页的 `is-phone` / `video-open` / `@media (orientation: landscape)` 逻辑并通过 Android 17 模拟器验证。验证期间发现该模拟器 WebView 145 会在竖屏也把 `(orientation: landscape)` 判为 true（同一设备 Chrome 145 则正常），因此除了手机竖屏策略外还加入了 CSS 覆盖；修复后的竖屏/横屏行为见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。

### 关于 famelack.com 验证

本构建/验证环境无法直连 `famelack.com`（DNS 解析异常/TCP 连接超时）。1.1.4 按要求移除了 App 内 WebView 代理，而该模拟器的 WebView 不采用宿主机的 HTTP 代理（系统 VPN 由用户手机提供），因此 1.1.4 的页面保活、后台播放、历史返回、取消自动全屏、诊断迁移和魔法上网提示使用仓库内 `tools/famelack-test-server.js` 提供的本地页面验证；真实 famelack 站点仍需在开启系统 VPN/魔法上网的真机/模拟器上复测。本地验证项包括：

- `http://10.0.2.2:8765/`：手动点「Play Channel」验证点击频道不再自动隐藏标题栏/导航栏、后台音频继续、切页签和退后台后页面不重载、历史返回与退出确认、电视前台服务启停、原生电台接管时暂停电视；
- `http://10.0.2.2:8765/?autoplay=1`：模拟频道自动开始播放，用于后台/互斥验证；
- `http://10.0.2.2:8765/portrait-gate`：按 famelack 当前 HTML/CSS/JS 的 `is-phone`、`video-open`、`.rotate-overlay`、`#app-content` 结构模拟手机页方向引导，验证修复后竖屏浏览不出现「Turn your phone upright to continue」，播放器打开后允许横屏，关闭后恢复竖屏。
- `http://10.0.2.2:8765/search?name=...`：测试用 RadioInfo 搜索 stub，返回含结果内重复、无效和可在列表内已存在的 `station-row` 数据，用于验证发现页弹窗过滤、勾选与唯一性。
- `http://10.0.2.2:8765/blank`、`/console-error`、`/stall`：空白页兜底、JS 控制台错误与超时测试页。
- 1.1.4 的诊断入口在「设置 → 电视页诊断」；可显示 WebView 版本/UA、当前 URL、页面 DOM/可见性和控制台消息，并原生探测 `https://famelack.com/` 与 `https://data.famelack.com/tv/countries_metadata.json`。手机上仍白屏时，打开该诊断、点「测试连接」，复制报告并截图发送即可定位问题。

具体步骤与结果见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。在能访问 famelack.com 的网络上，App 默认地址就是该站点。

## 更新记录

### 1.1.4（2026-12-23）

- **电视页保活**：首次进入电视页才创建 WebView；离开电视标签、打开设置/正在播放、退到后台再回来都不卸载/不重载。设置和播放页作为覆盖层，下层电视页仍可播放并继续保留播放状态。
- **电视后台播放**：新增 `TvPlaybackService` 前台服务（常驻通知、partial wake lock），Home/锁屏/切换 App 或 App 内其他页签时继续出声；开始原生电台会暂停电视音频并停止电视服务，开始电视播放会暂停原生电台。手动退出、移除任务或播放结束时停止服务。
- **WebView 历史与退出**：系统返回先调用 WebView `canGoBack`/`goBack`，到达历史根节点时才弹「退出声视界？」确认框；取消保留页面与播放，确认后停止电视播放并退出。
- **取消自动全屏**：移除点击频道/开始播放时对 `webFullscreen` 的触发以及自定义「退出全屏」浮层；标题栏、导航栏和系统栏保持显示。站点自身全屏仍由 `onShowCustomView` 处理。
- **移除 App 内 WebView 代理**：删除设置项、`WebViewProxyManager`、`ProxyController` 相关代码与 `androidx.webkit` 依赖；旧代理偏好会在启动时清理。电视 WebView 改用系统网络/VPN。
- **诊断迁入设置**：电视页顶栏和错误面板不再有诊断入口；设置主菜单新增「电视页诊断」子页，支持空状态跳转、诊断读取、原生网络探测、复制报告、浏览器打开、清缓存和清除站点数据。
- **魔法上网提示**：主页面首次加载失败（主框架网络/HTTP 错误、20 秒超时或空白页）时，显示「看电视需要魔法上网」提示，提供「重试」「打开系统设置」「关闭」以及文字为「魔法/VPN」的系统浏览器链接。提示每次加载尝试只出现一次；子资源/站点子页错误不触发。
- **验证**：JVM 单测 39 个、0 失败、1 跳过；Android 17 手机模拟器上验证了页面保活、后台音频/前台服务、历史返回/退出确认、取消自动全屏、电台互斥、设置内诊断；真实 famelack 主页面失败时验证了魔法上网弹窗与系统浏览器链接；放大到 1600×2560 / 320dpi 模拟 Pad 验证了侧边栏 + 单主内容区和页面保活。1.1.4 的完整页面验证仍使用本地测试页；真实 famelack 需在系统 VPN/魔法上网环境复测。
- 版本号 `versionName 1.1.4`、`versionCode 7`；APK SHA-256 `B8C963232F0FADA493A35808CF987D4B94A995FB25563740CDF79EE3098B964C`。

### 1.1.1–1.1.3（2026-12-23）

- **1.1.1**：电视 WebView 使用 Chrome 兼容 UA，增加 20 秒超时兜底，并曾提供 App 内本机 HTTP 代理设置（1.1.4 已移除）。
- **1.1.2**：电视页诊断、空白页兜底、清缓存/站点数据/默认 UA 重载与浏览器入口。
- **1.1.3**：修复 WebView 未完成布局就加载导致 CSS 视口高度为 0、页面 DOM 正常但只显示站点背景色的问题；保留加载时机修复和视口/`#app-content` 高度诊断。
- 各版本 `versionName 1.1.1 / 1.1.2 / 1.1.3`，`versionCode 4 / 5 / 6`。

### 1.1.0（2026-12-23）

- **广播后台播放**：新增 `PlaybackService`（Media3 `MediaSessionService`），广播由服务持有；App 退到后台/锁屏继续播放，系统媒体通知/锁屏可暂停/恢复。新增通知权限申请。
- **电视不后台**：电视 WebView 在 App 不可见时暂停媒体、卸载页面并停止站点播放；返回时重新加载首页。打开全屏设置也会销毁电视 WebView。
- **发现页两步添加**：搜索只生成候选；成功后弹出结果列表，默认不勾选，只有勾选的电台才入库。结果内重复、无效地址与已存在地址按规范化 URL 过滤，最终仓库再校验一次。
- **导入迁入设置**：主导航精简为电台/发现/电视，新增全屏设置主菜单；导入页作为设置子页保留全部原有解析能力，空列表快捷入口也走同一路径。
- 版本号 `versionName 1.1.0`、`versionCode 3`。

### 1.0.1（2026-12-23）

- 修复手机端打开「电视」导航页时出现 **Turn your phone upright to continue**：
  - 手机端电视导航页固定竖屏；只有 famelack 的播放器打开（`html.video-open`）或站点进入原生全屏时才允许旋转；Pad 保持自适应不锁定。
  - 注入 CSS 隐藏 famelack 手机页的 `.rotate-overlay` 并保持 `#app-content` 可见，防止部分 WebView 错误计算 `orientation` 媒体查询时仍显示方向引导/隐藏页面内容。
  - JS 监听 famelack 的 `html.video-open` 状态，作为播放器打开/关闭和允许旋转的判据。
- 版本号 `versionName 1.0.1`、`versionCode 2`。

## 兼容性与已知限制

- **真机**：当前没有连接荣耀 Magic8 Pro 真机；已按 Android 16 / MagicOS 10 的通用兼容口径构建（targetSdk 34、minSdk 26），并在 Android 17 模拟器验证。真机上的系统音频路由、后台限制（厂商省电策略可能影响前台服务/推送通知）、通知权限展示、安装未知来源等需要首次安装时确认；真实 famelack.com 与真实 radioinfo 搜索也需真机复测。
- **targetSdk 34**：为降低首版适配风险，暂未升到 35/36；如准备上架应用市场，再按商店要求升级 targetSdk 并补充相关行为验证。
- **后台播放**：已使用 MediaSessionService/前台服务和媒体通知。用户强制停止应用（force-stop）会结束播放；从最近任务划掉时 Media3 默认在播放中保持、暂停时停止；部分厂商的省电策略仍可能中断长时间后台播放，如需长时间后台播放请在系统设置里允许自启动/后台运行。Android 13+ 若拒绝通知权限，播放仍继续但通知/锁屏控件可能不可见。
- **电视后台与保活**：页面保活仅限同一进程内；冷启动、进程被系统杀死或用户手动退出后不保留页面/历史，会重新加载首页。后台播放依赖 `TvPlaybackService` 前台服务；厂商省电策略可能结束 WebView/服务，需允许后台运行。暂停/恢复由站点、频道和 WebView 行为决定，App 不注入额外的续播逻辑。
- **famelack.com**：页面通过 WebView 原样嵌入，站点结构、地区可访问性、YouTube 等外部嵌入策略变化都可能影响播放；如访问不了可在设置里更换地址/镜像。若站点改用非 Video.js、非同源 iframe 的播放方式，媒体播放检测/电台互斥脚本可能需要按新页面结构调整。
- **需要系统 VPN/魔法上网**：1.1.4 起 App 不再提供 WebView 代理设置；电视页面直接使用系统网络/VPN。如果浏览器能打开 famelack 而 App 显示主页失败提示，请先开启系统 VPN/魔法上网，再点「重试」。主页失败弹窗和错误页都提供「魔法/VPN」链接，点击后由系统浏览器打开注册链接，不会在 App 内嵌打开。1.1.3 已修复 WebView 未完成布局导致 CSS `vh`/`svh` 为 0 的白屏根因，本版本保留该加载时机与视口快照诊断。
- **诊断与仍白屏时**：1.1.4 的诊断入口在「设置 → 电视页诊断」；若仍白屏，点「测试连接」并复制报告。诊断中的 `viewport`、`#app-content` 高度、页面文本、控制台消息和原生探测结果可区分“网络/VPN 不通”“页面脚本报错”“DOM 有内容但高度为 0 或被隐藏”。当前可立即用「在浏览器打开」观看。
- **方向引导覆盖**：1.0.1 针对 famelack 当前页面结构（`.rotate-overlay`、`#app-content`、`html.video-open`）做了兼容处理；若站点改版更换类名，可能需要同步更新 `FamelackScreen.kt` 里的脚本。手机端电视导航页默认固定竖屏属于有意行为，Pad 不受此限制。
- **radioinfo.duckdns.org**：搜索页是第三方 HTML，解析依赖当前 `station-row` 结构；站点改版时需要更新 `RadioInfoParser`。站点偶发超时已做错误提示与重试。
- **发现页唯一性**：按规范化 URL 判重（协议/主机小写、去默认端口、空路径末尾斜杠归一化），不按名称判重；不同 URL 的同名频道允许共存。搜索结果生成后若列表被其他入口修改，最终入库仍会再次校验并跳过重复项。
- **版权/内容**：App 不托管任何音视频流，只播放你添加的地址或嵌入 famelack 页面展示的第三方流；请仅收听/收看你有权访问的内容。
- **发布签名**：`debug.keystore` 是调试签名，不能用于正式发布；正式发布请在 `app/build.gradle.kts` 配置自己的 `signingConfigs.release`。
- **启动页**：Android 12+ 使用系统默认启动画面（应用图标 + 深色背景）。

## 数据来源与许可

- [Famelack](https://famelack.com/)（数据集为 MIT 许可，前端为闭源站点）；本 App 以 WebView 方式接入其页面。
- [ReelAudio / radioinfo.duckdns.org](https://radioinfo.duckdns.org/)：搜索页面；其数据来自 [radio-browser.info](https://www.radio-browser.info/)。
- UI 图标路径来自 Google Material Icons（Apache 2.0）；播放使用 [AndroidX Media3](https://developer.android.com/media/media3)（Apache 2.0）；界面使用 Jetpack Compose（Apache 2.0）。

> Famelack 数据集说明建议在复用数据时保留署名：*Data sourced from Famelack (famelack.com)*；本项目只嵌入其页面，不打包数据集。
