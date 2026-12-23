# 声视界（CastWave）

一个可以在 Android 手机和平板上收听网络广播、收看网络电视的 App。首版面向 **荣耀 Magic8 Pro（MagicOS 10 / Android 16）**，同时做了 Pad 自适应布局。

- 技术栈：Kotlin 2.0 + Jetpack Compose（Material 3）+ Media3/ExoPlayer 1.4 + Android WebView
- 包名：`com.deepseed.casting`
- 版本：`1.1.0`（广播后台播放、发现页两步勾选、导入迁入设置主菜单）
- 最低系统：Android 8.0（API 26）；`targetSdk 34` / `compileSdk 34`

| 手机 · 电台列表 | 手机 · 正在播放 | Pad · 双栏 |
| --- | --- | --- |
| ![手机电台列表](docs/screenshots/phone-radio-list.png) | ![手机正在播放](docs/screenshots/phone-now-playing.png) | ![Pad 双栏](docs/screenshots/tablet-two-pane.png) |

> 上图 Pad 数据与手机数据为验证期间产生（包含一次真实的 ReelAudio 搜索）。电视页的自动全屏/方向引导修复由本地测试页验证，原因见下文「已知限制」。

## 功能一览

| # | 需求 | 实现方式 |
| --- | --- | --- |
| 1 | 直接接入 famelack.com 界面，选完频道后播放界面转全屏 | 「电视」页用 WebView 加载 `https://famelack.com/`。页面加载完成后注入监听脚本：捕获 `<video>` / `<audio>` 的 `play`、`ended` 事件、Video.js 播放器的 `.vjs-playing`，以及 famelack 自己的 `html.video-open` 播放器状态，通过 `CastingBridge` 通知原生层。开始播放时隐藏 App 标题栏、导航栏和系统状态栏/导航栏，进入沉浸式全屏；提供「退出全屏」浮层按钮和返回键退出。站点自身调用 HTML5 Fullscreen 时也会通过 `WebChromeClient.onShowCustomView` 接管。另注入 CSS 覆盖 famelack 手机页的横屏引导遮罩（见「更新记录」）。退到后台时卸载 WebView 页面停止电视播放，返回时重新加载首页。 |
| 2 | 支持设置网络广播源，复制文本后自动解析电台信息和列表 | 入口在「设置 → 导入广播源」：支持 M3U / EXTINF、PLS、`名称 + 地址` 纯文本、radio-browser JSON、radioinfo 结果页 HTML。文本框内容变化即自动解析并预览；确认后追加入库。还支持填入远程 M3U/PLS/文本地址，拉取后自动解析。 |
| 3 | 收藏当前广播并把收藏放到排序列表最前面 | 列表项、正在播放页、迷你播放器都有收藏星标。仓库按「收藏优先，其次原始追加顺序」排序；收藏状态持久化。 |
| 4 | 支持 Pad 自适应桌面展开 | 主导航只有「电台 / 发现 / 电视」，手机底部导航、Pad 侧边栏（≥ 600dp）；≥ 840dp 时「电台」页变为左列表 + 右播放面板的双栏布局；Pad 横竖屏切换实时重排，不打断播放。手机端电视导航页固定竖屏（站内播放器打开/原生全屏时允许旋转），避免 famelack 手机页的横屏引导遮罩。 |
| 5 | 集成 radioinfo.duckdns.org，查询结果可勾选后追加到列表末尾 | 「发现」页调用 `https://radioinfo.duckdns.org/search?name=<关键词>`，解析 `station-row` 的地址、名称、国家、语言、风格。搜索只生成候选，完成后弹出结果列表供勾选；只有勾选的电台才会加入列表。重复地址（结果内部重复与已存在于列表）按规范化 URL 过滤，最终写库时仓库再次校验；未勾选/取消不写入。 |
| 6 | 支持广播频道删除 | 列表项和正在播放页均提供删除按钮，二次确认后删除并持久化；若删除的是当前播放频道会同时停止播放。 |
| 7 | Android 版本先支持荣耀 Magic8 Pro 的版本 | 使用 Android 标准 API（无厂商私有依赖），`minSdk 26` / `targetSdk 34`，可在 MagicOS 10（Android 16）安装运行；已在 Android 17 手机和平板模拟器（16 KB page size 镜像）完成主流程验证。真机专项验证见「已知限制」。 |
| 8 | 广播后台播放，电视不后台 | 广播播放器移入 Media3 `MediaSessionService`：锁屏、切到其他 App 或按 Home 后继续播放，提供系统媒体通知/锁屏播控（Android 13+ 首次播放时请求通知权限，拒绝授权仍可播放）。电视仍由 WebView 播放，不创建前台服务；App 不可见时暂停媒体并卸载页面，保证后台不出声。 |

## 界面

| 场景 | 截图 |
| --- | --- |
| 首次打开（空列表） | ![首次打开](docs/screenshots/phone-empty-state.png) |
| 导入页自动解析（Pad） | ![导入解析](docs/screenshots/tablet-import-preview.png) |
| Pad 旋转后单栏 + 迷你播放器 | ![Pad 旋转](docs/screenshots/tablet-rotated-single-pane.png) |
| 电视页自动全屏（本地测试页） | ![电视全屏](docs/screenshots/phone-webview-fullscreen-test.png) |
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
- 仓库内附了一个本地构建好的可安装包：[`dist/shengshijie-1.1.0-debug.apk`](dist/shengshijie-1.1.0-debug.apk)（调试签名，仅用于体验/测试；正式发布请换成自己的 release 签名）。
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
- 在站点里选频道/开始播放后，App 自动隐藏外壳与系统栏进入全屏；右上角「退出全屏」或系统返回键返回。
- 顶部刷新按钮重新加载页面；网络错误时显示原因、「重试」「在浏览器打开」。
- 开始播放网页媒体时，App 会暂停正在播放的原生广播，避免两路声音叠在一起。
- 切换离「电视」页会销毁该页 WebView（停止网页播放）；重新进入会重新加载。
- **不后台播放**：App 不可见（Home、切到其他 App、锁屏）时，电视页会暂停媒体并卸载页面；返回电视页时重新加载配置的 Famelack 首页，原频道不会自动续播。
- **手机方向**：手机端在电视导航页固定竖屏；当站点打开自己的播放器（`html.video-open`）或站点原生全屏时允许旋转，退出播放器后恢复竖屏。Pad 不锁定方向。同时 App 会覆盖 famelack 手机页的 `.rotate-overlay` 方向引导并保持 `#app-content` 可见，避免部分 WebView 在竖屏也误判 CSS `orientation: landscape` 时弹出「Turn your phone upright to continue」。

### 设置

右上角齿轮进入全屏的**设置主菜单**，包含：

- **导入广播源**：粘贴文本或远程地址，解析后追加到电台列表；
- **Famelack 电视页面地址**：默认 `https://famelack.com/`；
- **RadioInfo 搜索服务地址**：默认 `https://radioinfo.duckdns.org`；
- 两个地址在「编辑服务地址」对话框中修改；「恢复默认」恢复两个地址。地址必须以 `http://` 或 `https://` 开头。
- 设置页是 App 内路由，打开设置时电视页会被销毁并停止；广播播放不会中断。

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
│   ├── AppSettings.kt          # 可配置的 Famelack / RadioInfo 地址
│   ├── DiscoverSelection.kt    # 发现页候选过滤、唯一性判断与勾选
│   └── HtmlText.kt             # HTML 实体解码
├── player/
│   ├── PlaybackController.kt   # MediaController 客户端与播放状态同步
│   └── PlaybackService.kt      # MediaSessionService，持有 ExoPlayer 与媒体会话
└── ui/
    ├── CastingApp.kt           # 根布局、手机/Pad 自适应、路由与对话框
    ├── Components.kt           # 表头、导航、列表项、迷你播放器、图标
    ├── RadioScreens.kt         # 电台列表、正在播放、视频/封面
    ├── DiscoverScreen.kt       # radioinfo 搜索、选择弹窗与结果
    ├── ImportScreen.kt         # 文本与远程地址导入
    ├── FamelackScreen.kt       # WebView 与自动全屏桥
    ├── SettingsScreen.kt       # 全屏设置主菜单、导入子页、地址对话框
    └── theme/Theme.kt
app/src/test/                   # JVM 单元测试（含 DiscoverSelectionTest）与 radioinfo 页面快照
samples/                        # 可粘贴的广播源示例
tools/famelack-test-server.js   # 自动全屏/方向引导/电视后台测试页与发现页搜索 stub
docs/VERIFICATION.md            # 详细验证记录
```

## 测试与验证

完整记录见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。摘要：

- JVM 单元测试：**34 个，0 失败，1 个默认跳过**（第三方站点联调用例，设置 `LIVE_RADIOINFO_TEST=1` 才会跑）。新增 `DiscoverSelectionTest` 覆盖结果内去重、已有列表标记、无效地址过滤和只添加勾选项。
- Android 17 手机模拟器（1080×2400）：1.1.0 验证了广播播放后按 Home/锁屏仍在播放、媒体通知/暂停恢复、电视退后台无声音且返回重载、发现页两步勾选与唯一性、设置内导入、视频轨电台 SurfaceView 渲染和通知权限授权；1.0.0 主流程还覆盖了 MP3/HLS 真实播放、真实搜索、收藏置顶、删除与持久化。
- Android 17 平板模拟器（2560×1600 @ 320dpi）：1.1.0 验证了侧边栏只有电台/发现/电视、设置主菜单与设置内导入；1.0.0 主流程覆盖了双栏、旋屏单栏与迷你播放器。
- 真实站点联调：1.0.0 曾验证 ReelAudio 搜索 `jazz` 返回 30 条；1.1.0 的发现页两步流程使用本地测试服务器的 `/search` stub 做确定性验证，真实站点搜索结果需在真机上按同样流程确认。
- 1.0.1 方向引导修复：用本地页面复现 famelack 手机页的 `is-phone` / `video-open` / `@media (orientation: landscape)` 逻辑并通过 Android 17 模拟器验证。验证期间发现该模拟器 WebView 145 会在竖屏也把 `(orientation: landscape)` 判为 true（同一设备 Chrome 145 则正常），因此除了手机竖屏策略外还加入了 CSS 覆盖；修复后的竖屏/横屏行为见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。

### 关于 famelack.com 验证

本构建/验证环境无法连接 `famelack.com`（DNS 解析异常/TCP 连接超时），因此「选中频道后自动全屏」、方向引导修复和电视后台停止的端到端验证使用仓库内 `tools/famelack-test-server.js` 提供的本地页面：

- `http://10.0.2.2:8765/?autoplay=1`：模拟频道开始播放，验证 App 自动隐藏标题栏/底部导航/系统栏并显示「退出全屏」；
- `http://10.0.2.2:8765/portrait-gate`：按 famelack 当前 HTML/CSS/JS 的 `is-phone`、`video-open`、`.rotate-overlay`、`#app-content` 结构模拟手机页方向引导，验证修复后竖屏浏览不出现「Turn your phone upright to continue」，播放器打开后允许横屏，关闭后恢复竖屏。
- `http://10.0.2.2:8765/`：手动点「Play Channel」的测试页，用于验证电视播放后按 Home/锁屏停止、返回重新加载页面且不自动续播。
- `http://10.0.2.2:8765/search?name=...`：测试用 RadioInfo 搜索 stub，返回含结果内重复、无效和可在列表内已存在的 `station-row` 数据，用于验证发现页弹窗过滤、勾选与唯一性。

具体步骤与结果见 [`docs/VERIFICATION.md`](docs/VERIFICATION.md)。在能访问 famelack.com 的网络上，App 默认地址就是该站点。

## 更新记录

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
- **电视后台**：为严格保证后台不出声，App 不可见时采用卸载页面而不是保留暂停画面；返回电视页后需要重新选择频道。电视页面不提供后台音频或前台服务。
- **famelack.com**：页面通过 WebView 原样嵌入，站点结构、地区可访问性、YouTube 等外部嵌入策略变化都可能影响播放；如访问不了可在设置里更换地址/镜像。若站点改用非 Video.js、非同源 iframe 的播放方式，自动全屏检测可能需要按新页面结构调整脚本。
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
