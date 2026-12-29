# 平台直播（斗鱼）- 2026-08-01

## 2026-12-29 09:39 - PR #28 直播角标焦点

- `PlatformLiveScreen.kt`：将聚焦状态绑定到整个角标焦点组，组内左右键用于切换按钮，不触发换房；组外沿用原换房逻辑。ADB 5554 的 B 站真实房间，右键移动到「弹幕设置」后确认成功打开弹窗，并保持原房间。

## 2026-12-28 21:12 - PR #23 虎牙快速取流接入与 ADB 验收

- `DeviceHuyaMpResolver.kt`、`DeviceHuyaMpResolverTest.kt`：并入 PR #23 `b3994cb` 的公开 `mp.huya.com` 房间解析与本地 anti-code 签名；解决与 #25 的 `PlatformLiveRepository.kt` 冲突，保留 B 站登录/弹幕与现有快手公开目录地址复用。`DeviceLiveHttp` 允许 `mp.huya.com` 并复用限大小/可取消请求；只接受虎牙官方 CDN，放开真实接口返回的 `http` FLV，并用同一响应的 `sHlsUrl`/`sHlsAntiCode` 生成 HLS 备选。强制刷新/自动恢复回退原有 WebView 官方页面路径。测试覆盖多 CDN、HLS、外部域名/路径过滤、离线、取消、优先级及回退。5554 隔离签名 Release `com.tvbox.app.huyaqa`：先确认旧接入过滤 `http` 导致回退，修正后截图徽标为 `蓝光50M / FLV / AL 1/6`、`蓝光20M / FLV / AL 1/6`。998 与 485503 在 40–50 秒观测窗口持续换帧；518 曾 50 秒正常，密集复测有连接 EOF/缓冲；919191 一次经 Media3 回退约 36 秒、另一轮快速解析超时走旧方案后卡住。主机同一候选可连续读取 12 秒，HLS 返回有效 `#EXTM3U`；不宣称所有房间稳定。`DirectFlvInput.kt` 增加不含 URL/令牌的输入诊断（响应码、字节数、耗时、错误类名）。309 项单测通过，`lintVitalRelease`、正式证书、APK v2、16 KB 对齐通过。APK `app/build/outputs/tvbox-test-apks/TVBox-v1.5.2-pr23-huya-adb-tested-release.apk`，6,118,032 字节，SHA-256 `e83df4df449b560c79bdeebaf1384d9e7b99b2cc789486de2829c8fe687c24a6`。未发布新版本或改 OTA；详情见 `app/build/outputs/pr23-huya-qa/验收报告.md`。

## 2026-12-28 18:17 - 合入端侧弹幕与扫码登录

- 准备以 #25 的上游提交为合并父节点，并保留本地已验收的弹幕、二维码、安全边界和生命周期修正。合并树同时保留 #23 的快手公开目录地址复用及对应测试，按现有校验规则处理平台公开下发地址，抽测仍未通过持续播放。未引入 #23 的虎牙本机重建防盗链签名实现，#23 不整单合并；虎牙播放逻辑沿用现有版本。此前在 5554 已验证三站实时弹幕与开关，用户反馈 #25 无问题。未改版本号、更新清单或安装任何新 APK。

## 2026-12-28 18:00 - PR #25 真实房间 ADB 验收

- 5554 的独立签名 Release 在斗鱼、虎牙、B 站各抽一个真实房间，均出画并收到弹幕。实测菜单键打开设置、关闭不影响视频、返回房间列表；B 站样本退出到后台后须手动继续，随后画面和弹幕恢复。B 站二维码已显示，未使用账号完成登录，登录后画质及退出待复测。正式包未覆盖。详见 `app/build/outputs/pr25-qa/验收报告.md`。本轮未改源码。

## 2026-12-28 17:37 - PR #25 端侧直播弹幕与 B 站扫码测试版

- `DouyuDanmakuClient.kt`、`PlatformLiveDanmakuClient.kt`、`LiveDanmaku.kt`、`LiveDanmakuProtocol.kt`：斗鱼、虎牙、B 站弹幕端侧直连，限制包大小、解包和结构递归；未接入抖音、快手弹幕。
- `AppSettings.kt`、`AppSettingsRepository.kt`、`LiveDanmakuOverlay.kt`、`PlatformLiveScreen.kt`：支持弹幕开关、字号、透明度及区域。遥控器菜单键和播放面板均可打开设置。停播、退房或退到后台时停止该房间的订阅；空闲画布不逐帧刷新。
- `DeviceBilibiliSession.kt`、`BilibiliAccountDialogs.kt`、`PlatformLiveBrowserScreen.kt`、`TvBoxViewModel.kt`、`PlatformLiveRepository.kt`：增加电视和手机的 B 站账号入口、二维码、切换与本机退出；保留匿名播放回退和 #23 快手候选。修复匿名首次获取访客身份时可能重复获取同一协程锁的问题；限制账号请求重定向，校验二维码与弹幕连接域名。Cookie 放在应用私有存储，不通过 TVBox 服务转发；清晰度以 B 站实际返回为准。关闭登录弹窗或应用退后台时取消轮询。
- `DeviceBilibiliSessionTest.kt`、`BilibiliHuyaDanmakuProtocolTest.kt`、`DouyuDanmakuProtocolTest.kt`：覆盖模拟扫码确认和退出、匿名初始化、弹幕协议。303 项单测通过。主机请求 B 站真实二维码接口返回成功，轮询返回待扫码码 86101；未使用实际账号，未验证设备弹幕、扫码确认或登录后的画质。ADB 仅发现 5560，未安装。
- 签名 Release 测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.2-pr25-danmaku-bilibili-login-test-release.apk`，v1.5.2（10502），6101648 字节，SHA-256 `740d244014e28f958884643ac09b84c39c9502f03f742d806ec4f955f4f82f1a`。Release 关键 Lint、正式版同证书、v2 签名和 16 KB 对齐通过。未合并、未提交或对外发布。

## 2026-12-28 14:13 - PR #23 快手公开列表取流与 ADB 回归

- `DevicePlatformLiveDirectory.kt`、`PlatformLiveRepository.kt`：复用现有公开目录请求，内存缓存有上限；按房间所在页重取，强制刷新只使用本次列表响应，避免回用旧地址；受限或限流时停止。没有服务器回退。
- `DevicePlatformLiveResolver.kt`：按已公开返回的清晰度候选选择，复用 CDN 域名、协议、端口及受限标记校验；不改平台下发的地址。不引入虎牙本地生成防盗链签名，保留旧虎牙流程。
- 5554 现场发现快手目录 `living=false` 与公开候选同时出现，已修正这一判定；三个复测房间均开始读取 FLV，但仍有绿屏/停帧或反复缓冲，未通过连续播放验收。虎牙一个房间 40 秒观察窗口内出画且未换线，另一个房间换线后出画。见 `app/build/outputs/pr23-qa/验收报告.md`。
- `KuaishouDirectoryPlaybackTest.kt` 新增五项；全量 289 项通过，关键 Release Lint、签名及 16 KB 对齐通过。APK `app/build/outputs/tvbox-test-apks/TVBox-v1.5.2-pr23-kuaishou-adb-test-release.apk`，SHA-256 `82124715b2b8909b45cb7ab9fde97abdc1b9bbce5663c283832f24ae33fa1dd3`。未合并、未发布。

## 2026-12-26 16:41 - 虎牙、斗鱼及快手直连修复与设备复测

- 现象：虎牙静态页 FLV 取到短片段后断开，斗鱼元数据缺少直链并有别名跳转，快手遗漏嵌套清晰度信息。
- `MainActivity.kt`、`PlatformLiveRepository.kt`、`PublicRoomPlayer.kt`、`DevicePlatformLiveResolver.kt`：虎牙移动页和斗鱼公开房间通过设备系统 WebView 取回平台实际选择的播放请求，校验限定站点、房号及媒体路径，12 秒超时或退出后释放。仅使用原生播放器播放，不走自建服务。快手读取 H.264 和 HLS 候选，跳过不支持的 HEVC FLV。
- `PlatformLiveScreen.kt`、`TvBoxViewModel.kt`：快手已出帧后连续 8 次一秒采样无新增帧时结束卡住的播放，提供手动重试。切房或暂停不延用上次监测。
- `DevicePlatformLiveResolverTest.kt`、`KuaishouLiveResolverTest.kt`：补充公开线路、受限房间、别名跳转、清晰度及域名边界测试。283 项单测、Release 关键 Lint、签名与对齐通过。
- 虎牙两房间在 65 秒、50 秒观察窗口内均持续出画，未复现数秒断线；斗鱼数字别名房和普通房均出画。快手解析到候选但实播绿屏、停帧，官方页出现安全验证，未通过实播。抖音与 B 站短时出画。详情见 `app/build/outputs/local-live-repair/验收报告.md`。未对外发布。`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-live-local-repair-test-release.apk`，6003344 字节，SHA-256 `46c3fabadc320ffd960dd7c0e03c1381cb86a91199c4283b35631ca291937488`。

## 2026-12-26 15:59 - 五平台直播端侧直连与签名包 ADB 验收

- 现象：上一版只替换播放地址解析，目录仍依赖我们的服务器，服务不可用时从「直播」入口无法继续。本轮移除主 App 的平台直播服务配置及回退，不影响 OTA、影视、普通电视或旧版本的服务部署。
- `DevicePlatformLiveDirectory.kt`、`DeviceLiveHttp.kt`、`DeviceLivePageData.kt`：内置斗鱼、虎牙、B 站、抖音、快手入口；分类及房间列表由设备访问平台公开接口或读取公开页面中的静态数据，支持按已知页数继续加载。抖音目前只取公开分类页的首批，不伪造签名请求后续页。虎牙适配真实响应中的整数型浮点分类编号。
- `PlatformLiveRepository.kt`、`app/build.gradle.kts`、`TvBoxViewModel.kt`：移除 Release 的服务器地址、实验开关及对目录服务的检查，无配置即可打开。Debug 的 `FixturePlatformLiveRepository.kt` 仅保留受控测试夹具。`DevicePlatformLiveResolver.kt` 接收虎牙已下发的 HLS 备线；`PlatformLiveScreen.kt` 给无法起播的房间提供重试入口，未绕过访问限制。
- `DevicePlatformLiveDirectoryTest.kt` 等：全量 276 项单测、Release 关键 Lint、签名与 16 KB ZIP 对齐通过。`emulator-5554`（Android 9）用不含 TVBox 直播服务配置的独立签名 Release 从首页进入「直播」，五站均展示了真实目录/房间列表。B 站与抖音抽测出画并有连续帧，约十余秒内未观察到中断；虎牙真实房间能出画但反复断流，出现多次 FLV/HLS 换线；斗鱼、快手各抽两个公开房间无可用直链。未验证长时间播放和真实硬件解码。
- 签名包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-platform-live-no-server-adb-tested-release.apk`，v1.5.1（10501），6003344 字节，SHA-256 `0bbfc869bb89faa0384285220213a4ce7b64967666818fa1cbea242129f0b7ae`。日志及截图位于 `app/build/outputs/device-live-no-server-qa/`。只安装独立 QA 包，未覆盖 5554 上的主 APK，未上传或正式发布。

## 2026-12-26 15:01 - 本机取流换线修复与 ADB 验证

- 现象：上一版只在主机验证部分平台的元数据；播放器沿用逐线多次重取，可能在首条失败线路上反复等待。本次修复先换可用候选再刷新，增加 Android 设备复核。
- `DeviceLiveRecovery.kt`、`TvBoxViewModel.kt`：实验构建播放失败时先尝试剩余候选，全部失败仅重取一次，再失败停止并提示，手动确认可重新尝试。普通构建保留原换线顺序，增加迟到的重连任务不干扰已切换页面或房间的检查。
- `DevicePlatformLiveResolver.kt`：兼容抖音直播所有者字段中的房间号及公开直链表；兼容快手带协议名的无后缀地址，不因残留的直播 ID 将明确离线或错误房间误当开播。`PlatformLivePlayback.kt`、`PlatformLiveScreen.kt`：实验构建显式按已解析的协议创建媒体源，无后缀 HLS 不交给普通文件推断；不改既有解码器。
- `DeviceLiveRecoveryTest.kt`、`DevicePlatformLiveResolverTest.kt`、`DeviceLiveMetadataTest.kt`：全量 272 项单测通过；在 `emulator-5554`（Android 9）安装 `.liveqa` 与 `.liveqa.test` 隔离包。设备未配置直播解析服务时，虎牙 6 条、抖音 16 条、B 站 6 条候选成功；斗鱼和快手各两个样本均未返回可用公开地址。不代表真实房间已经实播或卡顿已解决。
- ADB 6 项通过：公开元数据检查（要求虎牙、B 站成功，实际抖音也成功），受控 AVC/AAC FLV 解码出帧和退出停止、无效 FLV 回退，以及三项 AAC/MP2 音轨回归。仅受控媒体进入播放器，未播放真实房间。原 `com.tvbox.app` 安装路径不变。记录位于 `app/build/outputs/device-live-adb-qa/`。
- 签名测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-device-live-resolve-adb-tested-release.apk`，v1.5.1（10501），6003344 字节，SHA-256 `eb6755cdab6645dd3b68a2f9bb824132d5cc26b3f5d2d99a3d14e8a4be6ca9f6`。Release 关键 Lint、正式版同证书和 16 KB 对齐通过。仅隔离 QA 构建用于 ADB 测试；未覆盖安装 Release、未提交、未上传或发布。

## 2026-12-26 14:49 - 五个平台直播本机取流对照包

- 目的：验证改变取流位置能否改善虎牙问题，不改上一版解码、缓冲、屏幕方向和目录逻辑。TVBox 原服务只提供目录和房间列表；测试构建点进房间、重连时在设备请求平台，不调用 `/v1/live/resolve`，失败提示而不回退服务。常规构建仍走既有服务端取流。
- `app/build.gradle.kts`、`PlatformLiveRepository.kt`、`TvBoxViewModel.kt`、`PlatformLiveScreen.kt`：通过 `-PTVBOX_PLATFORM_LIVE_DEVICE_RESOLVE=true` 启用实验路径，播放器提示「本机取流 · 实验版」。不改线上服务器、OTA 或版本号。
- `DeviceLiveHttp.kt`、`DeviceLivePageData.kt`、`DevicePlatformLiveResolver.kt`：在客户端读取各站公开房间数据或播放接口，只接收平台已下发的候选链接；限制请求域名、响应大小和时间，换房间可取消网络请求，不执行网页脚本、不携带服务端账号、不处理需要登录、验证或额外权限的线路，不复制 Simple Live 源码。抖音支持静态首屏数据文本记录，B 站保留平台的原始查询串。
- `DevicePlatformLiveResolverTest.kt`：覆盖五站受控响应、不向服务端兜底、过滤非平台域名、拒绝受限直播及不执行脚本。270 项全量单测与 Release 关键 Lint 通过。主机使用同一 Kotlin 实现读取真实公开房间的元数据：虎牙和 B 站样本有候选；抖音样本未开播；斗鱼和快手样本无可用的公开线路。没有拉取 CDN 视频，不代表真机实播通过；现有目录服务从本机探测超时，未关闭或改动它。
- 签名测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-device-live-resolve-test-release.apk`，v1.5.1（10501），6003344 字节，SHA-256 `2e7ef4dfbe66c2acef5f282069cea4e0242e274a946cb484c37963d83fb71cf3`，正式版同证书与 16 KB 对齐校验通过。未安装到 5554、未提交或发布。

## 2026-12-26 14:16 - 手机模式平台直播横竖屏

- 现象：平台直播页面原来由外层统一锁定横屏，手机观看竖幅主播时不能切回竖屏。用户确认上版抖音表现正常、虎牙仍有问题，本轮只改显示方向，不继续排查卡顿。
- `MobileUi.kt`、`PlatformLiveOrientation.kt`、`PlatformLiveScreen.kt`：播放页接管方向。手机等画面尺寸时先保持竖屏，之后根据 Media3 的视频尺寸或独立 FLV 后端上报的格式自动选横竖屏；同房间重连保留上次有效方向，换房间重新判断。轻点画面可手动切换并恢复自动，手动选择只作用于当前房间；退出恢复手机列表竖屏，电视模式保持横屏且不显示切换按钮。未改 IPTV、点播、取流、解码或缓冲。
- `PlatformLiveOrientationTest.kt`、`MobileUiTest.kt`：覆盖自动选择、无效尺寸、手动优先、电视锁定横屏及列表方向归属。267 项单测、Release 关键 Lint 和签名构建通过，未覆盖安装到 5554，也未验证真机旋转。
- APK：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-platform-live-orientation-test-release.apk`，v1.5.1（10501），5986960 字节，SHA-256：`60734b4bb496b3887c98c372d38c1d85efbf3a09185913e1c4ef9bce08b376be`。正式版同证书、APK v2 及 16 KB ZIP 对齐校验通过。未提交或发布。

## 2026-12-26 14:05 - 虎牙、抖音独立 HTTP-FLV 播放后端

- 现象：原 Media3 后端增加缓冲后，用户反馈仍然几秒一卡。查阅用户提供的 Simple Live 1.2.1 源码，参考其电视端独立 MediaCodec 后端的架构，未复制 GPL-3.0-only 源码、未带入 Rust/FFmpeg 库。
- `DirectFlvInput.kt`、`DirectFlvPlayback.kt`：HTTP 读取与解码分线程，复用 Media3 的 FLV 解封装；有界队列交给 Android MediaCodec 解码 AVC/AAC，AudioTrack 输出作为视频同步时钟。首次出帧或画面停滞超时、格式不支持或读流／解码失败时，停止当前后端并回退。日志只记录后端状态、解码器及粗粒度失败原因，不记录完整地址和请求头。
- `DirectFlvVideo.kt`、`PlatformLiveScreen.kt`、`PlatformLivePlaybackPolicy.kt`、`PlaybackSession.kt`、`PlaybackInfoPanel.kt`：仅虎牙、抖音的 HTTP-FLV 优先走新后端；HLS、其他平台、电视和影视点播保留原播放器。保留遥控切房，后台／焦点中断立即停播，手动恢复时重新取流；播放信息显示当前 MediaCodec 状态和解码器。未改取流服务与弹幕。
- `FlvAudioClockTest.kt`、`PlatformLivePlaybackPolicyTest.kt`：覆盖同一音频时钟的进度与时间戳跳变，以及新后端的作用范围；全量 264 项单测通过。`DirectFlvPlaybackTest.kt` 使用项目内生成的彩条和静音 AVC/AAC 测试流，确认可连续向 Surface 输出、停止后不再出帧、不支持的输入只请求一次回退。`emulator-5584` 两项新增设备测试和三项既有 MP2/AAC 测试全部通过。未覆盖真实虎牙、抖音房间长播和盒子硬解表现，未操作 5554。
- APK：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-huya-douyin-direct-flv-test-release.apk`，v1.5.1（10501），5970576 字节，SHA-256：`1c0243a2fe7ff64b36406ee4abcdc70a9ba7347b93c28a59df3f00a0d13ade11`。Release 关键 Lint、正式版同证书、APK v2、16 KB ZIP 对齐及四 ABI 校验通过。测试媒体和工具不进入 Release。未提交或发布。

## 2026-12-26 13:42 - 虎牙、抖音周期性卡顿诊断测试版

- 现象：加缓冲后用户仍反馈卡顿。`emulator-5554` 的已安装包哈希与上一测试包相同，现有日志确认使用 `OMX.google.h264.decoder`，但没有卡顿时的缓冲、掉帧证据，不能直接判定为软解或线路问题。
- `PlatformLiveStutterTrace.kt`、`PlatformLiveScreen.kt`：仅对虎牙、抖音新增 `TVBoxLiveTrace` 本机诊断，记录协议、线路序号、缓冲停顿、解码器、画面输出／丢弃／跳过帧数和音频供给不足事件。单次播放尝试最多 160 条，不含链接、请求头、房间名或异常原文，也不上传。沿用上一版缓冲和换线策略，不改服务端或弹幕。
- `PlatformLiveFrameWindow.kt`、`PlatformLiveFrameWindowTest.kt`：统计相邻采样窗口，不将暂停或解码计数重置误记为卡顿；全量 261 项单测、Release 关键 Lint 和签名构建均通过。待使用本包复现后通过 ADB 读 `TVBoxLiveTrace`，本轮未安装该包或验证实播改善。
- APK：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-live-stutter-diagnostics-test-release.apk`，v1.5.1（10501），5954192 字节，SHA-256：`fc3e0c23a212072379f5653dce25db329325345f1e6ecc0873130e8472819ebf`。正式版同证书、APK v2 与 16 KB ZIP 对齐已校验。未发布。

## 2026-12-26 13:33 - 虎牙、抖音平台直播缓冲优化测试版

- 现象：用户反馈这两个平台看几秒就卡一下，不要求与 Simple Live 做实播对照。此次针对反复缓冲做客户端优化，不预判真实根因。
- `PlatformLivePlaybackPolicy.kt`、`PlatformLivePlayback.kt`：虎牙、抖音启用流式缓冲 8–20 秒、起播 2.5 秒、恢复 4.5 秒并优先按已缓存时长判断。用格式和后缀显式分流 HLS 与 FLV；HLS 配置 10 秒目标直播偏移并限制至 1 倍速、不加速追边缘。参数是目标而非实际延时保证，其他平台沿用原策略。
- `PlatformLiveScreen.kt`：恢复流程按当前播放器实例跟踪状态；连续缓冲满 12 秒且仍有播放意图才重新取流，提前恢复则取消计时；明确错误继续走原故障恢复。不调整普通电视、点播、服务器或弹幕。
- `PlatformLivePlaybackPolicyTest.kt`：覆盖平台作用域、参数约束、无后缀流及带查询参数的格式识别。全量 259 项单测、Release 关键 Lint 和签名构建通过；未安装、未做直播实播或发布。
- APK：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-huya-douyin-stability-test-release.apk`，v1.5.1（10501），5954192 字节，SHA-256：`1bf052eb52ba27bd10594ebca06c3f64b61ce7ab0b3893ca1101a9ed4488f195`。正式版同证书，APK v2、16 KB ZIP 对齐和四 ABI 校验通过。

## 2026-12-22 - 合并 PR #19、#21 服务端改动

- PR #19：抖音 `a_bogus` 签名改为纯 Python `douyin_sign.py`，`DouyinResolver` 进程内调用，不再为抖音启动 Node 子进程。部署文档同步文件清单，并明确 Node.js 仍用于斗鱼动态签名。
- PR #21：保留主线更完善的 IPv4 优先、限时 IPv6 回退和仅缓存有效分类的实现，只合入虎牙 mp 接口解析、旧 HTML 回退。mp 画质标签优先采用平台 `bitRateInfo` 声明的名称，新增 8 项签名、候选与回退测试。
- 验证：服务端 38 项单元测试通过；Python 与 Node 两套抖音签名 155 组对照一致；三个真实虎牙直播间的 mp 候选 9/9 返回 200 FLV。线上服务本次未部署。

## 2026-12-22 17:26 - 平台直播顶部导航与房间同页滚动

- `PlatformLiveBrowserScreen.kt`、`PlatformLiveScreen.kt` 将标题、横向平台导航、分类和搜索作为房间网格的首个通栏项。切换平台、分类、收藏或搜索条件时回到网格顶部。影院宽屏的左侧平台栏保留，右侧标题及筛选随房间列表滚动。
- `emulator-5554` 隔离包使用 Azure 快手真实分类与房间，验证默认、影院主题下滑收起顶部导航、上滑恢复。受控分页回归覆盖最终页没有新增时聚焦第 3 个房间、新增结果后聚焦第 4 个房间，均通过遥控器确认打开对应房间。

## 2026-12-22 11:05 - 候选线路排序、清晰度和分类缓存

- PR #18 修改 `platform_common.py`，CDN TCP 探测不请求媒体，统一限制等待时间并按端点合并。连接成功优先，PCDN 在同级降权，保留全部备用线路。服务器测得的连接时间用于排序。
- PR #20 修改 `bilibili_resolver.py`、`douyin_resolver.py`，B站画质标签对应候选线路的档位；抖音画质字段缺失时保留声明档位作为依据。
- `network.py`、`server.py` 提取 PR #21 的网络与缓存部分，按 IPv4 优先、IPv6 回退连接；有效分类缓存 10 分钟，空分类在下次请求时重试。部署说明补充新增模块。PR #19 与 #21 保持开放。
- 整合后的 30 项服务端单元测试通过。线上服务未部署，未做公网 CDN 和真实虎牙房间的长播验证。

## 2026-12-22 09:57 - PR #14 加载更多后的焦点

- 文件：`app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`。原 PR 在加载到无新增房间的末页时没有焦点恢复目标，Android 9 模拟器上焦点跳到了顶部平台标签。
- 修复：新房间到达时仍聚焦第一间新增房间；无新增且没有下一页时，滚动并聚焦最后一间可见房间。尚有下一页或加载失败时，焦点保留在加载更多或重试入口。搜索词改变时作废旧的待恢复焦点。
- 验证：emulator-5554 隔离测试包与受控分页服务。3 房间末页为空→第 3 间；4 房间末页为空→第 4 间；7 房间末页仅重复项→第 7 间；3 房间新增 2 间→第 4 间；请求失败和非末页空列表→重试或加载更多，末页为空→第 3 间。均通过遥控器确认键打开对应房间验证。209 项单元测试全部通过。

## 2026-11-28 21:50 - 简化直播页标题

- `PlatformLiveBrowserScreen.kt` 将默认主题的平台直播页左上角标题改为「直播」，与影院主题一致。 [返回主日志](README.md)

## 2026-11-20 11:23 - 影院主题直播浏览界面

- 将 `DefaultPlatformLiveScreen.kt` 扩展至共用的 `app/src/main/java/com/tvbox/app/ui/PlatformLiveBrowserScreen.kt`。影院主题宽屏采用左侧平台及收藏栏，右侧显示分类标题、搜索和二级分类标签。窄屏的平台入口改为横排，默认主题保留原横排结构。
- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt` 让两种主题复用房间列表、搜索、分页与收藏。影院主题宽屏三列，默认主题宽屏四列。收藏星标位于右下角，播放器返回后按房间定位。
- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt` 统一平台和分类的选择与恢复，直播页显示主题内的平台导航，回到首页后恢复影院主导航。
- `app/src/main/java/com/tvbox/app/ui/theme/Theme.kt` 移除旧多层直播列表的列数设置。列数由房间区域实际宽度和主题决定。
- `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt` 验证两种主题的首屏、播放返回、收藏返回、分类切换和重返直播，同时验证影院主导航的显示范围。

### 验证

- 2026-11-20 11:23 完成全量 133 项单元测试、Release 构建及 Release 关键 Lint。APK 签名、ZIP 对齐和版本 1.3.14（10314）校验通过。
- 签名包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.3.14-cinema-live-theme-test.apk`，SHA-256 为 `666686b99c7f236f14ba54d2a79ae723f1a09fb19e5c10acb07d7e9e9729b38b`。
- 盒子上的排版和遥控器焦点待实机验收。

## 2026-11-20 11:06 - 默认主题直播浏览界面

- `app/src/main/java/com/tvbox/app/ui/DefaultPlatformLiveScreen.kt` 落地默认主题方案。顶部平台使用横向排列，一级分类用下拉，二级分类用可横向滚动的标签。收藏在标题右侧，搜索与分类标题在宽屏同行。
- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt` 复用房间卡片、查询、收藏、分页和播放器返回定位。默认主题宽屏四列，较窄时调整为三列或两列。标题最多两行，星标位于右下角。
- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt` 首次进入选中首个平台，并打开该平台首个有二级分类的分组。在同一次应用运行中重新进入，或从收藏返回时恢复之前的平台和分类。平台或分类切换立即显示加载状态，取消或晚到的响应不会覆盖当前选择。
- `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt` 验证进入直播、跳过空一级分类、切换平台及分类、收藏返回和再次进入。

### 验证

- 2026-11-20 11:07 完成全量 133 项单元测试、Release 构建和 Release 关键 Lint。APK 签名、ZIP 对齐及版本 1.3.14（10314）均已校验。
- 签名包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.3.14-default-live-theme-test.apk`，SHA-256 为 `de6d90db733e8c94edaced9dc081e2cdc56cd009c316d31e2ec45f4d99515c5a`。
- 新界面的排版和遥控器焦点待实机验收。

## 2026-11-20 10:24 - 二级分类房间搜索

- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt` 在二级分类房间列表上方添加「用户名或标题」、搜索和清除。支持输入法搜索键，查询进度和无匹配状态区分已查页面与完整分类。
- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt` 匹配主播名和标题，忽略英文大小写及关键词首尾空白。复用当前平台分类的房间分页，每批最多请求后续 5 页。搜索错误保留已有结果，清除后回到已加载的全部房间。
- 搜索结果打开播放器后，上一个和下一个直播间沿用匹配结果，返回房间列表保留查询。退出二级分类会清空查询。
- `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt` 用 8 页假数据验证主播名在第 3 页命中、直播标题在第 8 页命中、单批页数及清除搜索。

### 验证

- 2026-11-20 10:24 完成 Release 构建与签名、ZIP 对齐和版本校验。使用同签名覆盖安装至 `emulator-5554`，安装包与本地 SHA-256 一致。
- 签名包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.3.14-live-room-search-test.apk`，SHA-256 为 `d3400f3a2f50d845b64ad36a6b1405573e58f9a86a78d8f729f0a15ba37e38cb`。
- 全量 132 项单元测试和 Release 关键 Lint 通过。受控测试覆盖跨页匹配。
- 模拟器使用斗鱼「网游竞技 → 英雄联盟」真实分类。主播名片段 `MQ` 和标题片段 `BLG` 均命中，找不到房间时显示空结果，清除后恢复房间列表。带关键词返回后进入「热门游戏」，搜索条件清空。遥控器方向键可从首个房间聚焦搜索框。模拟器所用分类的测试数据只有一页。
- 截图见 `app/build/outputs/room-search-qa/match.png`、`title-match.png`、`no-match.png`、`cleared.png` 和 `other-category.png`。

## 2026-11-20 10:05 - 平台直播全屏与房间焦点

- `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt` 和 `TvBoxViewModel.kt` 在平台直播播放器中隐藏影院主题导航，返回浏览页面后恢复导航。
- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt` 复用 `PlayerViewport.kt` 的系统栏控制。首次进入房间列表时聚焦初始房间，从播放页返回时聚焦当前房间，翻页追加保持当前焦点。
- `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt` 覆盖影院主题下浏览与播放的导航栏状态。系统栏和遥控器焦点待实机验收。

## 2026-11-20 09:46 - 房间列表翻页失败可原位重试

- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt` 区分直播房间首屏错误与追加页错误。追加失败保留当前分类、最后成功的页码和已有房间，重试只请求失败页。
- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt` 追加错误显示在底部原控件。加载和失败期间保留该控件的焦点，成功追加时不重新定位房间。
- `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt` 模拟第二页失败和重试，验证请求顺序为第 1 页、第 2 页、第 2 页。真机焦点待验收。

## 2026-09-17 06:52 - 直播播放亮屏与房间收藏

### 文件变更

- `app/src/main/java/com/tvbox/app/ui/KeepScreenOnWhileVisible.kt`、`LiveScreen.kt`、`PlatformLiveScreen.kt`：直播播放页可见时保持屏幕亮起，离开后恢复原状态；收藏卡片和房间星星具备独立触控与遥控器焦点。
- `app/src/main/java/com/tvbox/app/data/PlatformLiveFavoritesRepository.kt`：用设备私有 SharedPreferences 保存收藏房间快照，以平台和房间 ID 去重，不保存过期播放地址。
- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`、`app/src/main/java/com/tvbox/app/MainActivity.kt`：接入收藏仓库、收藏列表状态、播放来源返回路径和本地刷新。
- `app/src/test/java/com/tvbox/app/data/PlatformLiveFavoritesRepositoryTest.kt`：验证跨平台同房间号不冲突、再次点击取消收藏、恢复元数据不误用旧人气。
- `README.md`：更新用户可见功能说明。

### Bug Record

- Time: 2026-09-17 06:52
- Symptoms: 手机观看直播时系统自动锁屏生效；平台直播房间无法在本机收藏并集中查看。
- Attempted fix: 播放页通过 Compose 视图的 keepScreenOn 生命周期保持亮屏；新增本机收藏存储与 UI/导航接线，平台列表失败时保留收藏入口。
- Temporary solution: 无。

### 验证

- `:app:compileDebugKotlin` 与 `:app:assembleDebug`：通过。
- `PlatformLiveFavoritesRepositoryTest` 与 `LivePlaybackWatchdogTest` 定向测试：通过。
- `:app:testDebugUnitTest`：59 项中 3 项失败，位于影视/豆瓣解析测试；本次未修改这些测试或相关解析代码，但未核对历史基线。
- 未进行手机/电视实机功能测试；本次不构建或发布新版 Release。

### Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/platform-live.md`

## 2026-08-02 - v1.3.0 服务端部署与构建配置

### 文件变更

- `platform_live_server/README.md`：补充 Docker 部署入口和 Node.js/Python 运行边界。
- `README.md`：补充五平台直播说明、服务端部署文档链接和 `TVBOX_PLATFORM_LIVE_SERVICE_URL` 构建命令。
- `app/build.gradle.kts`：将 Android 版本升级为 `1.3.0` / `10300`。

### 验证

- 使用 `TVBOX_PLATFORM_LIVE_SERVICE_URL=http://20.205.10.127:8868` 进行 Debug 构建。
- 未将服务地址写入源码、Cookie 或服务器配置文件。

## 2026-08-02 13:31 - 无 Python 主机的部署路径说明

### 文件变更

- `platform_live_server/DEPLOYMENT.md`：补充当前服务不能由 Node.js 单独启动的架构说明，并新增 Node.js 基础镜像内置 Python 的 Docker 部署方案。

### 目的

- 避免服务器 AI 错误执行 `node server.py` 或临时重写适配器。
- 在服务器主机没有 Python 时，通过 Docker 保持已验证的 Python 五平台解析实现不变。

## 2026-08-02 - 多平台通用 UI 兜底文案

### 文件变更

- `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`：移除房间列表和二级分类卡片中写死的“斗鱼”兜底文案，改为当前平台名称或通用“直播/直播分类”。

### 缺陷记录

- 时间：2026-08-02
- 症状：虎牙、哔哩哔哩、抖音或快手返回空父分类名称时，通用直播页面可能显示“斗鱼直播/斗鱼分类”。
- 修复位置：`PlatformLiveScreen.kt` 的房间列表副标题和二级分类卡片。
- 临时方案：无，已改为按当前平台动态兜底。

# 多平台直播适配 - 2026-08-02

## 统一服务端适配

### 文件变更

- `platform_live_server/platform_common.py`：新增统一分类树、房间分页、播放候选和解析异常数据模型。
- `platform_live_server/bilibili_resolver.py`：接入 B 站 `getList`、`getRoomList`、WBI 签名和最高 `qn` 多 CDN 播放地址。
- `platform_live_server/huya_resolver.py`：接入虎牙固定大分类、`bussLive`、`cache.php`、`HNF_GLOBAL_INIT`、anti-code 与最小 TUP3/TARS token 解析。
- `platform_live_server/douyin_resolver.py`：接入抖音 `categoryData`、分区房间列表、稳定 `webRid`、API/网页回退和最高等级 FLV/HLS 地址。
- `platform_live_server/douyin_sign.js`：从参考项目封装 `kABogus` 为 Node.js 标准输入输出助手。
- `platform_live_server/kuaishou_resolver.py`：接入快手固定大分类、分类分页、`__INITIAL_STATE__`、`playUrls` 质量分组和 `kwfv1`/`Kww`。
- `platform_live_server/server.py`：注册五个平台，保留原有接口和旧响应字段，缓存键改为 `(site, room_id)`，读取五个平台可选 Cookie 环境变量。
- `platform_live_server/test_platform_resolvers.py`：新增跨平台字段映射、签名、TARS、质量选择和缓存隔离回归测试。

### 验证

- `python -m unittest discover -s platform_live_server -p 'test_*.py' -v`：21/21 通过。
- `node --check platform_live_server/douyin_sign.js`：通过。
- 抖音签名助手实际调用：成功返回 `a_bogus`。
- 联网服务端集成检查：五个平台分类树、房间分页均成功；斗鱼、虎牙、B 站、抖音各验证到可播放房间并返回最高画质/多线路，快手分类与网页状态解析正常但测试窗口返回“请求过快/未开播”房间。
- Android `emulator-5554`：Debug APK 安装成功；“直播”入口显示斗鱼、虎牙、哔哩哔哩、抖音、快手五个平台卡片，B 站一级分类和二级分类页可正常加载。

### 缺陷记录

- 时间：2026-08-02
- 症状：B 站子分类缺少父分类参数；快手网页状态正则遇到嵌套对象时截断；虎牙 TARS struct 结束标记被误当字段。
- 修复位置：B 站分类 ID、快手/虎牙括号平衡解析、TARS 解码器。
- 临时方案：无，已由单元测试覆盖。

## 2026-08-02 11:35 - 一级分类卡片标签与最高画质优先

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`
  - Reason: 一级分类卡片不需要重复显示固定的“一级分类”说明。
  - Purpose: 让文本卡片按需显示标签，一级分类卡片仅显示分类名称和二级分类数量；平台卡片等其他标签继续保留。

- File path: `platform_live_server/douyu_resolver.py`
  - Reason: 斗鱼返回的多档画质顺序不应作为默认选择依据。
  - Purpose: 按 `rate` 从高到低尝试播放地址，优先最高画质，失败时仍按原有流程切换 CDN/降级画质。

- File path: `platform_live_server/test_douyu_resolver.py`
  - Reason: 需要锁定最高画质优先的取流行为。
  - Purpose: 新增多档 `rate` 场景测试，确认最高档位最先请求。

## Verification

- `python -m unittest discover -s platform_live_server -p 'test_*.py' -v`
  - Result: 8/8 passed.
- `$env:TVBOX_PLATFORM_LIVE_SERVICE_URL='http://192.168.0.5:8868'; .\\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: BUILD SUCCESSFUL.
- `adb -s emulator-5554 install -r app\\build\\outputs\\apk\\debug\\app-debug.apk`
  - Result: installed successfully.
- `emulator-5554` UI/playback smoke test
  - Result: 一级分类页卡片未显示“一级分类”；进入“网游竞技 → 英雄联盟”后成功进入直播间列表，播放器浮层显示 `原画2K60 / FLV / hw-h5`，确认优先使用最高画质。

## 2026-08-02 11:27 - 斗鱼一级/二级分类正式浏览

## File Changes

- File path: `platform_live_server/douyu_resolver.py`
  - Reason: 斗鱼接口同时提供 `cate1Info` 一级大类和 `cate2Info` 二级分类，需要完整传递两层数据。
  - Purpose: 新增分类树解析，保留父分类与子分类的关联信息。

- File path: `platform_live_server/server.py`
  - Reason: 原测试逻辑只返回二级分类 `183`（原创IP）。
  - Purpose: 移除测试白名单，分类接口返回 `parentCategories` 和完整 `categories`。

- File path: `app/src/main/java/com/tvbox/app/domain/Models.kt`
  - Reason: Android 端需要表达一级大分类。
  - Purpose: 新增 `PlatformLiveParentCategory` 数据模型。

- File path: `app/src/main/java/com/tvbox/app/data/PlatformLiveRepository.kt`
  - Reason: 客户端需要一次读取分类树并兼容旧服务返回。
  - Purpose: 新增 `PlatformLiveCategoryTree`，解析父分类和二级分类；旧响应缺少父分类时从子分类元数据回退生成。

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`
  - Reason: 原页面只有平台、二级分类、房间三层状态。
  - Purpose: 增加一级分类状态、选择动作、返回路径和分类树加载逻辑。

- File path: `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`
  - Reason: 用户需要先选择大分类，再选择二级分类。
  - Purpose: 增加一级分类页面，形成“平台 → 一级大类 → 二级分类 → 房间”完整浏览流程。

## Verification

- `python -m unittest discover -s . -p 'test_*.py' -v`
  - Result: 7/7 passed.
- `./gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `emulator-5554` UI smoke test
  - Result: 已验证斗鱼一级分类显示“网游竞技、单机热游、手游休闲、娱乐天地”等；进入“网游竞技”后显示二级分类“英雄联盟、热门游戏、三角洲行动”等；进入“英雄联盟”后成功显示直播间列表。
- Back navigation
  - Result: 房间 → 二级分类 → 一级大类返回路径通过。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/platform-live.md`

## 目标

## 2026-08-02 09:25 - 平台直播页标题同步

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`
  - Reason: 首页入口已改名为“直播”，平台直播页顶部仍显示旧名称。
  - Purpose: 将平台直播浏览页顶部标题统一为“直播”。

## Verification

- `./gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `adb -s emulator-5554 install -r app/build/outputs/apk/debug/app-debug.apk`
  - Result: installed successfully.
- Source/UI review
  - Result: 平台直播浏览页标题已改为“直播”；当前 APK 未配置独立服务地址，因此平台页会先显示配置提示，标题需在服务可用时显示。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/platform-live.md`

为首页“平台直播”测试入口接入斗鱼服务，并解决单条临时 FLV 地址在短时间内中断后无法持续播放的问题。

本次以本地 `reference/dart_simple_live-feat-ohos-1.12.7` 为直接实现参考：保留同清晰度的全部 CDN，当前线路失败时先重取地址，再切换下一线路。

## 实现记录

### 服务端：候选 CDN 地址集

- 文件：`platform_live_server/douyu_resolver.py`
  - 房间签名只计算一次，复用于后续全部 `getH5Play` 请求。
  - 先获取清晰度和 CDN 清单，再按清晰度逐个取得 CDN 真实地址。
  - 去重候选 URL，并将 `scdn*` CDN 排到最后。
  - 移除将 `.flv` 字符串替换为 `.m3u8` 的推断，以及会额外打开直播连接的预读验证。
- 文件：`platform_live_server/server.py`
  - 解析接口新增 `streams` 数组，每项包含 CDN、协议和地址；保留首选 `url` 字段以兼容旧调用方。
- 文件：`platform_live_server/test_douyu_resolver.py`
  - 覆盖 CDN 排序/去重和单次签名复用到所有候选线路。

### Android：恢复与切线

- 文件：`app/src/main/java/com/tvbox/app/domain/Models.kt`
  - 新增 `PlatformLiveStreamCandidate`，解析结果持有候选集和当前候选索引。
- 文件：`app/src/main/java/com/tvbox/app/data/PlatformLiveRepository.kt`
  - 读取服务端 `streams`；旧服务仅返回 `url` 时回退为单候选，保证兼容。
- 文件：`app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`
  - 对同一候选线路最多重取地址两次，第二次前延迟 1 秒。
  - 两次仍失败才切换下一 CDN；所有候选耗尽后提示失败。
- 文件：`app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`
  - 将播放器错误、播放结束、持续缓冲统一交由恢复流程处理。
  - 浮层显示清晰度、协议、当前 CDN 和候选线路序号。

### 平台与分类浏览测试体验

- 文件：`platform_live_server/server.py`
  - 测试阶段只向 TVBox 返回斗鱼“原创IP”分类（斗鱼二级分类 ID 为 `183`），避免在测试入口中暴露未逐项验证的完整分类列表。
- 文件：`app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt`
  - 平台、分类和房间列表统一固定为每行 5 张卡片；图片卡片根据网格宽度保持 `16:9` 封面比例。
  - 房间网格一旦离开顶部，就自动隐藏当前分类标题与副标题；回到顶部后恢复，扩大可浏览区域。

### 斗鱼弹幕验证（已撤销）

- 参考文件：`reference/dart_simple_live-feat-ohos-1.12.7/simple_live_core/lib/src/danmaku/douyu_danmaku.dart`。
  - 验证过参考实现使用的 `wss://danmuproxy.douyu.com:8506`、`loginreq`、`joingroup`、`gid=-9999` 和 45 秒 `mrkl` 心跳流程。
  - Android 真机已成功登录房间、持续接收斗鱼二进制事件帧，且移除通用 WebSocket Ping 后不再发生 30 秒断开。
- 结果：测试窗口内仅收到 `loginres`、`uenter` 等非聊天事件，没有获得可在屏幕上验证的 `chatmsg`。
- 处理：按用户要求删除弹幕客户端、消息模型、播放器叠加层、开关入口、单元测试和临时日志；当前 APK 不包含弹幕功能，也没有新增电脑服务端口或依赖。

## 缺陷记录

- 时间：2026-08-01 19:17
- 症状：斗鱼首选 FLV 线路在约十余秒后可能关闭；原实现只返回一条地址，客户端无法切换同一清晰度的其他 CDN。
- 修复位置：`platform_live_server/douyu_resolver.py`、`TvBoxViewModel.kt`、`PlatformLiveScreen.kt`。
- 处理方案：服务端返回多 CDN 候选，Android 按“重取两次 → 下一 CDN”的顺序恢复。

## 验证结果

- Python：`python -m unittest -v test_douyu_resolver.py`，7/7 通过。
- Android：`testDebugUnitTest assembleDebug --rerun-tasks` 构建成功，44 个任务完成。
- ADB：设备 `192.168.0.7:5555` 覆盖安装 Debug APK 成功。
- 真实解析：斗鱼房间 `36252` 返回两条 CDN 候选，首选为 `hw-h5`，`scdnculinsy` 位于其后。
- 实机：进入首页“平台直播”后，已跨越此前十余秒的故障窗口并持续正常播放；用户已确认当前实机无问题。
- 分类浏览：斗鱼分类页仅显示“原创IP”一张自动聚焦的卡片；原创IP 房间页首行实测为 5 张卡片。
- 滚动行为：遥控器下移到第二行后，界面标题“原创IP / 娱乐天地”已自动隐藏，网格扩展显示空间。
- 播放回归：从原创IP房间进入播放器后，斗鱼视频正常渲染播放。
- 弹幕撤销回归：Android 单元测试与 Debug APK 构建通过；ADB 覆盖安装后可再次进入原创IP播放页，弹幕入口已不存在。

本次实机观察期间首选 CDN 没有再次主动中断，因此没有在该次会话中触发实际的第二线路切换；恢复状态机已通过源码、单元测试和 Android 构建验证，后续会在 CDN 再次波动时按事件日志继续确认。

## 运行说明

- 测试服务仍在本机 `http://192.168.0.5:8866` 运行，以保持当前设备播放不中断。
- 服务只解析和返回临时地址，视频流仍由 Android 设备直接请求斗鱼 CDN。
- 斗鱼动态签名运行依赖本机 Node.js；当前测试环境已具备该条件。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/platform-live.md`
