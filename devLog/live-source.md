# 直播源切换与 result.txt 解析 - 2026-08-01

## 2027-01-01 15:04 - 电视直播频道栏空闲收起

- `LiveScreen.kt`：电视直播频道栏在打开或最后一次按键、点击、滚动后等待 3 秒再收起，触摸按住不计时。收起沿用播放器焦点恢复逻辑，仅隐藏界面。隐藏手机控制栏的「播放信息」入口，播放诊断及故障恢复逻辑保留。
- `LiveChannelMenu.kt`：隐藏频道栏中的「播放信息」按钮；列表首行的向上焦点改接现有节目源选择或关闭按钮，无可用入口时保持在当前行。
- 签名 Release：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-tv-channel-auto-hide-test-release.apk`，版本 1.5.3（10503），6134612 字节，SHA-256：`888428134a1e7ec83ccc1b0bd5c17255605dc61ebbfc1d32e46f244cebc779e2`。316 项单测、Release 关键 Lint、正式证书和 16 KB 对齐校验通过。未安装、未做设备 UI 实测、未发布。
- [返回主日志](README.md)

## 2026-12-31 10:48 - Flexus 首次发布过滤后的默认电视清单

- 关闭无用服务后内存压力恢复，手动触发原 6 小时任务成功。4,949 条去重地址中发布 798 条，覆盖 62/72 个频道：央视卫视 45/45、香港 6/6、少儿 11/20、灵鹿整合 0/1。扫描与筛选耗时 317.88 秒，含上游下载和发布共 324.58 秒。
- 已匿名下载公网 `/tvbox/result.txt`，HTTP 200，78,104 字节，SHA-256 `064a13612a93ace4edcadbcd96292ab6e8bf89b7b34d0e47407c89d44ccf7030`；与服务器日志和发布文件一致，按应用文本格式复算覆盖与线路数一致。
- 正式服务对重定向到未登记主机端口组合做额外限制，有 411 条因此未计入；与上一轮只读基准的网络条件与策略不完全相同。HLS 清单校验通过不代表实播通过。Azure、定时器、客户端和 OTA 均未调整。


## 2026-12-31 09:29 - Flexus 默认电视源 HLS 过滤

- `scripts/tvbox-tv-playlist/` 新增 `sync_hls.py`、`hls_health.py` 和单测，修改安装脚本与 systemd 服务。每轮从上游去重，按有效 HLS 清单筛选后原子发布，设覆盖保护、限时与资源上限。8 项单测在本机和 Flexus 通过。
- Flexus 实际触发已确认；内存压力保护记录 `available_kib=15996`、`memory_full_avg10=48.0`，首次未发布。旧 `result.txt` SHA-256 不变，服务器回环 HTTP 200，定时器仍 active。未改 Caddy、Azure、APK 或 OTA；未提交或推送。


## 2026-12-26 17:33 - 默认电视频道清单迁移至 Flexus，Azure 保留备用

- 目的：把「电视」默认频道清单移到 Flexus，降低对 Azure 主清单的依赖，不影响首页影视源、用户自定义电视源和平台直播。
- `scripts/tvbox-tv-playlist/`：部署独立 Python 同步脚本和 systemd service/timer；6 小时同步，2 MiB 上限，先校验再原子发布，失败保留旧文件。验证并备份 Caddy 后只新增 `/tvbox/result.txt`；Azure 无变更。
- `LiveRepository.kt`：调整默认清单优先级为 Flexus → Azure → 原第三备用，每站最多 12 秒。`LiveRepositoryTest.kt` 覆盖主源有效时不请求备用、主源 503 或空列表时切备用。
- 验证：Flexus 定时器已启用；两个公网清单完整返回 HTTP 200、各 2374 条线路记录，规范化后哈希一致，原首页 `sources.json` 仍返回 HTTP 200。部署期间 Flexus 的 SSH 存在间歇性超时，通过 Azure 跳板完成部署，用户设备不经过跳板。
- 284 项单测、Release 关键 Lint、签名证书和 16 KB 对齐通过，未安装或逐台实播、未发布。APK `app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-flexus-tv-playlist-test-release.apk`，6003344 字节，SHA-256 `69df224fc0b2a263d0756cc285239a1940d5f8bcff5acc34c19a4c8db4bbed92`。[运维说明](../docs/flexus-电视频道清单维护.md)

## 2026-12-25 22:05 - 移除网页源，自定义在线电视订阅每 6 小时刷新

- `AppSettings.kt`、`SettingsScreen.kt`、`TvSourceManager.kt`、`LiveScreen.kt`、`TvBoxViewModel.kt`：移除网页源入口、开关和独立配置。旧配置字段按未知字段忽略，不影响默认源开关或已有自定义源。
- `LiveRepository.kt`、`TvSubscriptionCache.kt`、`MainActivity.kt`：自定义在线订阅按上次成功时间计算 6 小时间隔，将成功频道表保存在应用缓存目录。前台到期刷新，回前台补查，后台暂停；失败或无可用频道时保留上次成功结果，前台约 5 分钟后重试。已选分组持续生效，手动刷新仍可立即请求。定时任务不请求默认源，不重读本地导入文件。
- `TvBoxViewModel.kt`、`LiveScreen.kt`、`LiveChannelMenu.kt`：自动刷新不重建播放器，当前节目沿用正在播放的线路；频道面板按分组、名称保持频道身份，选台后使用新列表。首次编译发现两个频道计数引用遗漏，补回列表引用后重新构建通过。
- 单测通过共 233 项，覆盖 6 小时时点、重建仓库读缓存、失败回退与重试、手动刷新、前后台取消及续查、当前频道被移除时不中断播放和忽略旧网页源字段。`lintVitalRelease`、签名及 16 KB 对齐校验通过；未进行设备实播或安装，未发布。
- 测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-tv-subscription-refresh-test-release.apk`（10500），5790352 字节，SHA-256 `b9b36d4d0e52998e41315c9ed040d29f7a10e77ef3a001df2e35101cc218c7e9`。

## 2026-12-25 18:36 - 网页源改为授权频道原生播放

- 替换 18:09 的外部浏览器入口。`AppSettings.kt`、`SettingsScreen.kt`、`TvSourceManager.kt` 和 `TvBoxViewModel.kt` 独立保存授权频道清单及启用开关；保持默认开启，未配置时不发起网页源请求，关闭后保留配置。设置中可验证格式、选择频道分组、替换或移除清单。
- `LiveRepository.kt` 将已启用的网页源并入 `LiveChannelCatalog`；`LiveScreen.kt`、`LiveChannelMenu.kt` 共用现有 Media3 起播、选台和换线逻辑。一条来源失败不隐藏其他已加载频道。无内置授权地址，不包含网页抓流、解密或代理代码。
- 单元测试共 230 项通过，覆盖受控频道清单、正常频道选择、关闭时不请求、故障源隔离和未配置时保留当前频道；`lintVitalRelease`、签名 Release 和 16 KB 对齐校验通过。实际授权端点和设备播放尚未验证。
- 本地签名测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-native-web-tv-source-test-release.apk`，版本 1.5.0（10500），5,757,584 字节，SHA-256 `8dec603aaee07e55194e49085e032988986eb5a7b74ed0a5b43de9f3ded78bc3`。未上传或发布。

## 2026-12-25 18:09 - 电视网页源与央视频官网入口

- `AppSettings.kt`、`SettingsScreen.kt` 和 `TvBoxViewModel.kt`：在已有电视源设置中保存「网页源」开关，旧配置缺省开启，切换不重载直播频道、不中断当前选台。
- `LiveScreen.kt`、`LiveChannelMenu.kt` 和 `WebTvSourcesDialog.kt`：从频道面板或电视无可用直播放源的界面进入，提供央视频频道总览、CCTV-1、CCTV-5 和湖南卫视官方网页链接；仅经 Android `ACTION_VIEW` 打开网页。设备没有可用浏览器时提示。关闭后隐藏入口。
- 2026-12-23 的后续试看报告确认部分分片有加密，不能仅凭 HLS 地址当做 Media3 直播放源。本次不移植取流、签名、解密或转发代码；不从应用服务器代理任何媒体。网页播放和权限由官网处理。
- `:app:testDebugUnitTest` 227 项通过，含旧配置迁移、关闭后保存及不重载当前频道测试。未做设备网页起播验收或打包。

## 2026-12-22 11:05 - PR #17 无后缀 HLS 与首次加载计时

- `LiveStreamTypeProbe.kt` 使用可取消的 HEAD 读取重定向或响应格式，最多 2 秒；播放器从原址发起 GET。已知格式直接起播。`LiveRecovery.kt` 和 `LivePlayback.kt` 让探测和同线路 HLS 格式回退共用首次加载预算。下一线路重新计时，播放中仍使用独立的单次缓冲设置。
- 受控接口与 Android 9 模拟器验证：阻塞线路在 9.985 秒后切换，备用无后缀地址 302 至 HLS；清单只有一次 GET，分片请求携带线路请求头，画面正常渲染。215 项 Android 单元测试通过。

## 2026-12-12 08:43 - 电视直播记住频道上次播稳的线路

- QQ 群反馈同一频道的线路 1–3 无法播放，线路 4 可用。原先切台会清零线路索引，返回同一频道后重复等待前面的线路。
- `LiveLinePreferences.kt` 与 `MainActivity.kt` 将首选记录保存到本机。频道按来源、分组和名称区分，线路按地址、请求头和格式的摘要匹配。
- `LiveScreen.kt` 在现有稳定播放回调中保存记录。手动和自动切线都需要确认稳定，离开频道后的旧回调会丢弃。
- `TvBoxViewModel.kt` 在频道列表、数字选台、上下台、重新进入直播及刷新订阅时优先恢复匹配线路。已移除的线路回退到可用起播位置，当前线路出错继续走原有恢复流程。
- `LiveLinePreferencesTest.kt` 和 `TvBoxBrowseRecoveryTest.kt` 覆盖频道隔离、恢复记录、重排与删除、手动和自动记录、取消旧回调。 [主日志](README.md)
- 206 项单元测试、Release 构建、签名比对及 16 KB 对齐校验通过。版本为 1.4.6（10406），本次没有连接 Android 测试设备。

## 2026-12-08 08:07 - 电视直播按每次播放独立检测与重连

- `LiveScreen.kt`、`LivePlayback.kt` 与 `LiveRecovery.kt` 为每次换台、换线和重连单独启动计时，避免连续缓冲缺少新回调时一直转圈。使用点播等待设置，默认首播 10 秒、单次缓冲或进度停滞 15 秒。关闭自动换线后只在当前线路尝试重连。
- `PlaybackBufferMonitor.kt`、`PlayerScreen.kt` 和设置界面共用同一组时长。电视直播按 1.5 秒首播和 3 秒恢复缓冲目标准备媒体，启用解码器回退。`FongMiLivePlaylist.kt`、`LiveRepository.kt`、`Models.kt`、`LiveParser.kt` 传递媒体类型及各线路请求头。未知容器可回退至 HLS 一次。
- `TvBoxViewModel.kt` 在用户手动选择时区分新旧任务。每轮按频道线路顺序尝试，全部失败后对最后一条线路间隔 1 秒、3 秒重连，仍失败则显示「重新播放」「选择频道」。后台或音频中断时停止故障检测，手动恢复后重新加载实时节目。
- `LiveRecoveryTest.kt`、`PlaybackBufferMonitorTest.kt`、`LiveRepositoryTest.kt` 覆盖等待时间、短缓冲、停滞、切线、重试上限、取消和旧频道数据。 [主日志](README.md)
- Android 9 模拟器受控接口验收中，将首次加载设为 3 秒，卡住的首线路在 3.02 秒后切到无后缀 HLS 并出画，清单和分片均带指定请求头。持续 404 的频道共请求 3 次后显示失败操作。另一频道首次 404 后约 1.2 秒重连成功。请求记录位于 app/build/outputs/live-qa-1208/requests.log。

## 2026-12-05 09:34 - 电视源支持 M3U 扩展、FongMi JSON 与 GB18030

- `LiveParser.kt` 读取 `#EXTGRP`、`#EXTVLCOPT`、`#EXTHTTP` 与地址末尾的 `|请求头`。`Models.kt`、`LiveScreen.kt` 和 `TvBoxViewModel.kt` 按线路保存、切换并应用请求头。同一地址的不同请求配置可分别作为备用线路。
- `FongMiLivePlaylist.kt` 和 `LiveRepository.kt` 读取频道 Group 数组、内嵌分组及 `lives` 引用的外部列表。外部引用可指向 M3U、TXT 或 JSON 分组清单。在线配置支持相对订阅地址，直接输入本地配置路径时可读取该配置所在目录下的相对文件。通过系统文件选择器导入时，可读取内嵌频道及在线引用。
- `LiveRepository.kt` 先严格按 UTF-8 解码，失败再尝试 GB18030。`LocalTvSourceFile.kt`、`TvSourcePhoneForm.kt` 与 `TvSourceManager.kt` 更新文件类型及扫码提示。
- `LiveRepositoryTest.kt` 验证请求头隔离、FongMi 引用与旧编码导入。177 项单元测试均通过，签名 Release 构建、证书比对和 ZIP 对齐校验通过。Media3 HTTP 本地回环验证清单与模拟分片请求携带正确的头，普通线路未复用自定义请求头。真机完整播放未验证。
- 签名测试包为 `TVBox-v1.4.4-tv-source-formats-test-release.apk`，版本码 10404。 [返回主日志](README.md)

## 2026-12-05 08:33 - 电视 TXT 与在线订阅兼容

- 「添加订阅地址」「导入本地文件」「手机扫码填写」支持 UTF-8 的 M3U 和 TXT 频道列表。在线地址按响应内容识别，GitHub 的文件页面链接会自动转成原始文件地址。
- 默认源与自定义源共用 TXT 解析。没有分组的频道归到「其他」，保留 `#genre#` 分组，拆分同一行中由 `#` 分隔的多条线路并去重。M3U 支持读取由 `video://` 包装的 HTTP(S) 地址。
- 使用真实清单验证解析，`iptv.php`、mpimg、`andxzb.txt`、Guovin、`iptv-pub` 和 `tv-live` 分别解析出 112、62、163、610、422 和 100 个频道。mpimg 的链接指向央视频网页，抽查返回 HTML，现有播放器无法直接播放该网页。其余频道的实际播放未逐条验证。
- 运行 `:app:testDebugUnitTest :app:compileReleaseKotlin`，173 项单元测试通过，Release Kotlin 编译成功。 [返回主日志](README.md)

## 2026-12-01 20:39 - 撤回电视本机线路检测

- 根据试用反馈撤回本机线路检测，从主工程移出 `LiveLineCheck.kt`、`LiveStreamProbe.kt` 及对应两份测试。恢复 `LiveRepository.kt`、`LiveScreen.kt`、`LiveChannelMenu.kt` 和 `TvBoxViewModel.kt` 到提交 `5adfc01` 的频道双栏与原换线逻辑。 [返回主日志](README.md)
- 撤回后重新运行主工程单元测试，170 项全部通过。

## 2026-12-01 20:12 - 电视默认线路本机检测

- `LiveLineCheck.kt` 按当前频道逐条检测默认源线路，达到两条可用即停止。实际播成功的线路计入可用数并优先使用。已确认失败的线路在本机同一网络下暂时跳过，缓存有效期为 10 分钟。切换频道会取消原检测，切换网络重新判断。
- `LiveStreamProbe.kt` 对 HTTP(S) 线路跟随跳转并限制整体检测时间。HLS 继续请求媒体分片，避免清单能打开但视频不可读的情况。
- `LiveScreen.kt` 和 `LiveChannelMenu.kt` 在播放画面左下角显示无文字的分段进度，频道面板仅保留重检入口。当前频道所有线路均已确认失败时，可以重新检测或选择其他频道。
- `TvBoxViewModel.kt` 保存当前网络的临时检测结果，并校验切线操作仍对应正在观看的频道。 [返回主日志](README.md)
- 174 项单元测试全部通过，覆盖 74 条线路提前停止、失败缓存过期、默认与自定义源范围，以及 HLS 分片失效和纯文本错误响应。Release Kotlin 编译通过，设备实播和焦点待验收。

## 2026-12-01 13:04 - 电视竖排频道双栏

- `LiveChannelMenu.kt` 改为左分组、右频道的竖排双栏。根据已确认的设计缩窄频道栏，当前频道用高亮表示。仅有一个可用源时直接显示频道，多源时在面板右上角选择节目源或「全部频道」。
- `LiveScreen.kt` 打开面板时定位当前频道，浏览节目源期间保留播放，确认频道才切台。方向键上下浏览、左右换栏，按返回键依次关闭源下拉和频道面板，数字选台沿用当前浏览范围。 [返回主日志](README.md)
- 170 项单元测试、签名 Release 构建及关键 Lint 通过。测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.3-vertical-channel-groups-test-release.apk` 与已发布 v1.4.3 使用相同签名，APK 对齐校验通过。SHA-256 为 `11ad2ed383345afd28ca1de2cd8640f536daddcf510fd97023cca070bf2a85b9`。遥控器焦点和手机触摸待实机验收。

## 2026-12-01 11:40 - 电视节目源和频道分组菜单

- `LiveRepository.kt` 和 `Models.kt` 按默认源及各自定义源保存独立频道目录，仍为「全部频道」合并同组同名频道的播放线路。各源的频道号独立连续编号，保留导入时勾选的分组。
- `LiveChannelMenu.kt` 和 `LiveScreen.kt` 使用现有左侧频道面板及手机布局。先选节目源，再在同一面板筛选分组和选台。返回先回节目源列表，再退出面板。打开面板时保持显示，方向键用于浏览焦点。
- `TvBoxViewModel.kt` 选台时切换播放范围，方向切台和数字选台沿用当前范围。刷新时按分组、频道名和线路地址恢复当前频道，并在原源不可用时回到合并目录。
- `LiveRepositoryTest.kt` 和 `TvBoxBrowseRecoveryTest.kt` 验证分源、合并线路、编号、刷新恢复和故障回退。 [返回主日志](README.md)
- 170 项单元测试、签名 Release 构建、关键 Lint 和 ZIP 对齐校验通过。测试包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.3-live-source-menu-test-release.apk`，SHA-256 为 `b502c3009ea3a5bbef9f87df830d9d65dceffdd966f1ed94b10fb33910803ee4`。实机焦点待验收。

## 2026-11-30 10:06 - 本地电视源路径导入

- `TvSourceManager.kt` 进入「导入本地文件」后尝试打开系统文件选择器，并保留「选择文件」「输入文件路径」「手机扫码填写」入口。两端提供路径示例 `file:///storage/emulated/0/Download/iptv.m3u`。
- `TvSourcePhoneForm.kt` 增加局域网文件路径表单。手机发送的是电视上的路径。`TvBoxViewModel.kt` 收到路径后读取播放列表，复用现有分组预览及保存流程。
- `LocalTvSourceFile.kt` 支持绝对路径和 `file://` 路径。使用规范路径验证共享存储范围和 M3U 扩展名，复用本地频道列表解析。
- `AndroidManifest.xml` 和 `TvSourceManager.kt` 接入 Android 9 / 10 存储读取权限和 Android 11 及以上的「所有文件访问」系统入口。只有按路径读取受系统限制时才显示授权操作，文件选择器使用选中文件的访问权限。
- `LiveRepositoryTest.kt`、`PhoneConfigServerTest.kt` 和 `TvBoxBrowseRecoveryTest.kt` 覆盖路径校验、扫码会话、授权后重试及导入保存。
- 166 项单元测试、Release 编译和关键 Lint 通过。系统选择器和授权页面的电视端行为待实机验收。
- [返回主日志](README.md)

## 2026-11-28 21:50 - 添加自定义电视源

- `SettingsScreen.kt` 和 `TvSourceManager.kt` 增加默认电视源开关、订阅地址输入和手机扫码、本地文件选择、分组预览与移除入口。分组初始全选，无分组时显示部分条目名称。
- `TvSourcePhoneForm.kt` 和 `TvBoxApp.kt` 复用局域网短期扫码会话及二维码弹窗。手机提交地址后由电视验证清单，用户在电视上确认后才保存。
- `LiveParser.kt` 和 `LiveRepository.kt` 验证 UTF-8 扩展 M3U 内容，允许无后缀订阅地址，并识别单节目 HLS 清单。多个来源的同组同名条目合并，重复播放地址去重。默认源关闭时，跳过全部内置源请求。
- `AppSettings.kt`、`Models.kt` 和 `AppSettingsRepository.kt` 在设备上保存开关、订阅以及本地来源所选频道。系统文件选择器授予选中文件的读取权限，导入后可移除原存储介质。
- `TvBoxViewModel.kt` 和 `LiveScreen.kt` 接入预览、保存、重新加载和电视空状态。来源变更后使旧频道列表失效，退出时关闭扫码会话和预览任务。
- `LiveRepositoryTest.kt` 和 `PhoneConfigServerTest.kt` 加入默认源开关、分组、本地保存与读取、HLS 格式校验及扫码提交回归覆盖。
- 全量 159 项单元测试及 Debug APK 构建通过。手机扫码、系统文件选择器和遥控器焦点待实机验收。
- [返回主日志](README.md)

## 目标

将电视直播默认数据源切换为 `yanghanhanyingshi/iptv` 生成的 `result.txt`，并兼容其分组和线路标记格式。

## 实现记录

## 本次完善（2026-08-02）

- `LiveParser.kt` 只接受有 `分组名称,#genre#` 上下文的频道行，旧的无分组格式直接丢弃。
- 频道 URL 支持带或不带 `$LR•IPV4•29『线路…』` 元数据；播放前截断第一个 `$`，没有元数据时直接使用完整 URL。
- 同一分组内按逗号前的频道名称合并多条线路并按 URL 去重；不同分组的同名频道保持独立。
- `LiveChannel` 保存分组、逗号前频道名称和 `LiveChannelLine` 线路列表。
- 直播页显示分组标题和逗号前的频道名称；遥控器上/下循环切换当前频道线路，播放失败时自动向后尝试下一条线路。
- 回归测试覆盖无分组旧格式、带/不带元数据、同名合并、重复 URL 去重及跨分组同名频道。
- ADB 设备 `192.168.0.7:5555` 已安装 Debug APK，并验证播放器解码与上/下线路切换。

## 卡顿线路自动换线（2026-08-02 11:09）

- 文件：`app/src/main/java/com/tvbox/app/domain/LivePlaybackWatchdog.kt`
  - 监控播放位置是否连续 4 秒不前进；暂停或切换媒体后重置计时，只对同一次停滞报告一次。
- 文件：`app/src/main/java/com/tvbox/app/ui/LiveScreen.kt`
  - 复用 `PlaybackBufferMonitor`，直播专用阈值为连续缓冲 6 秒、60 秒内 3 次缓冲、累计缓冲 12 秒。
  - 接入播放位置看门狗；播放错误、播放结束、缓冲过久和播放停滞统一推进当前频道下一条线路。
  - 自动换线不设置错误提示状态，线路失败时直接切换；所有线路尝试完毕也不显示线路失败文本。
- 文件：`app/src/test/java/com/tvbox/app/domain/LivePlaybackWatchdogTest.kt`
  - 覆盖正常推进、4 秒无进度、暂停重置和切换媒体重置。

### 验证

- `:app:testDebugUnitTest`：通过。
- `:app:assembleDebug`：通过。
- APK 已安装到 ADB 设备 `192.168.0.7:5555`。
- 实机前几条线路播放失败时自动推进线路，没有显示失败提示；后续线路进入 H.264/AAC 解码并持续渲染。

- 文件：`app/src/main/java/com/tvbox/app/data/LiveRepository.kt`
  - 默认地址改为 `https://wget.la/https://raw.githubusercontent.com/yanghanhanyingshi/iptv/main/result.txt`。
- 文件：`app/src/main/java/com/tvbox/app/domain/LiveParser.kt`
  - `#genre#` 行建立分组上下文，不作为频道处理；没有分组上下文的旧格式频道行直接忽略。
  - 频道行在第一个 `$` 处截断，移除 `$LR•IPV4•29『线路…』` 等线路元数据；无元数据时直接使用 URL。
  - 同组同名频道合并为一个频道并按 URL 去重，保留线路出现顺序。
- 文件：`app/src/test/java/com/tvbox/app/domain/PlaybackParserTest.kt`
  - 增加无分组旧格式、带/不带元数据、同名合并、重复 URL 去重和跨分组同名频道的回归测试。

## 缺陷记录

- 时间：2026-08-01 21:10
- 症状：原解析器将线路标记当作 URL 的一部分，导致 ExoPlayer 请求带有 `$LR…` 后缀的无效地址。
- 修复位置：`LiveParser.kt` 的直播行解析逻辑。
- 临时方案：无。

## 验证标准

- `央视卫视,#genre#` 被忽略。
- 三条示例线路解析为三条 `LiveChannel`。
- 播放 URL 不包含 `$LR…` 元数据。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/live-source.md`
