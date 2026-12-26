# 手机模式

## 2026-12-26 12:53 - 历史触屏删除与影视源首页选择

- `TvBoxApp.kt`、`components/Common.kt`：手机历史卡片新增「⋯ → 删除观看记录」和长按入口，两种操作均复用单条删除确认、定位相邻记录和本机历史写入；电视遥控器操作不变。
- `TvBoxViewModel.kt`、`VideoSourceManager.kt`、`SettingsScreen.kt`：手机直填或电视扫码添加影视源不再覆盖首页首选，也不重置现有首页数据和筛选；无任何可用源时，第一条新源填补空缺。源管理列表可明确设为首页源或删除，并标出已设的首页源。
- `TvBoxBrowseRecoveryTest.kt`：验证添加和重复添加不改原首页及筛选、显式换首页、空源初始化，以及临时回退期间保留原首选。255 项全量单测、Release 关键 Lint 和 Release 构建通过。
- 签名测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-mobile-history-and-sources-test-release.apk`，v1.5.1（10501），5954192 字节，SHA-256：`3343bdb0d8f8747deacadfbd65e3cf402e4bbb2a02290888875b5f2cf0c6bbef`。包含上一轮手机直填修复，与正式 v1.5.1 同签名，APK v2、16 KB ZIP 对齐及四 ABI 校验通过。未安装、未做设备交互测试、未发布。

## 2026-12-26 12:42 - 影视源和大模型在手机端直接填写

- 问题：手机模式沿用了电视的配置入口，添加自定义影视源或配置大模型都会打开二维码，需要另外一台设备操作。
- `SettingsScreen.kt`、`MobileConfigurationForms.kt`：按设备模式分流。手机可在原生表单粘贴 MacCms 接口和填写名称；大模型支持直填模型 ID 与 API Key，自定义服务商可获取模型列表、筛选并选择，失败可手动填写。保存或返回回到原设置页面，电视配置继续扫码。
- `TvBoxViewModel.kt`、`CustomAiConfigServer.kt`：复用现有设置存储、源刷新与模型列表请求；API Key 输入掩码显示，不把已有 Key 填回表单。只有同一个自定义 API 地址留空才能使用已存的 Key，不会带到另一个地址。
- `TvBoxBrowseRecoveryTest.kt`：覆盖手机直接保存、URL 和 Key 校验、同地址保留 Key、电视不走本机直填入口；253 项全量单测与 Release 关键 Lint 通过，未打包或上设备测试。

## 2026-12-26 12:30 - 手机模式签名 Release 测试包

- 包路径：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-mobile-mode-test-release.apk`；应用 ID `com.tvbox.app`，版本 v1.5.1（10501），最低 Android 9，非 Debug。
- 文件大小：5921424 字节；SHA-256：`58dfc765fde1b3b3fa43bb6cefb0697b20c0cd6d89e2a56001812db99a949e66`。签名证书与本地保留的正式 v1.5.1 一致、APK v2 验证及 16 KB ZIP 对齐通过，保留四种原生 ABI。
- `:app:testDebugUnitTest`（250 项、无失败或跳过）、`:app:lintVitalRelease`、`:app:assembleRelease` 均通过。此包只用于本地验收，未做设备交互测试，未安装、提交或发布。

## 2026-12-26 12:26 - 首页、搜索、平台直播和设置的触控布局

- 基线：先提交上一轮搜索双标签、按钮样式及片头片尾共享改动，GitHub `9d55101` 与 Gitee `a73bbbe` 的 `main` 文件树已核对一致。手机模式开发保留为新的工作区改动。
- `MainActivity.kt`、`MobileUi.kt`、`TvBoxApp.kt`：根据已保存的设备模式选择竖屏浏览布局，手机页面使用五入口底栏，软键盘显示时收起。电视模式导航及遥控器快捷键保留。`PlayerScreen.kt` 继续按视频比例控制手机点播方向，退出时由浏览页面恢复方向；原「电视」播放控制保持不变。
- `MobileHome.kt`、`TvBoxApp.kt`：顶部历史入口、可横滑的分类与推荐卡、百分比续播卡、三列海报和更多片单；沿用数据源、动态筛选、本机历史、长按删除和播放恢复。不添加演示影片数据。
- `SearchWorkspace.kt`、`SearchScreen.kt`、`SearchIconButton.kt`：复用片名搜索和 AI 推荐，手机使用系统输入法。扫码与放大镜按钮在输入框两侧，纯文字联想点击直接搜索，结果显示海报。
- `PlatformLiveBrowserScreen.kt`、`PlatformLiveScreen.kt`：手机直播展示横滑平台/分类、搜索、收藏和双列直播间；保留加载更多、现有播放器和返回时的列表位置。
- `SettingsScreen.kt`、`MobileSettings.kt`、`AppSettings.kt`：手机以单列分组展示设置，独立进入每个分类，更新与关于分列。设置项仍使用原保存与弹窗逻辑，电视设置维持左分类、右内容。
- 验证：`MobileUiTest.kt` 覆盖设备模式判定、底栏映射、播放器屏幕方向边界和海报列数；250 项单元测试、Release 关键 Lint 通过。未做设备触屏验收、未打包、未发布。

[返回主日志](README.md)
