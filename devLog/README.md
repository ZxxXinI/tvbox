# TVBox AI Dev Log

### 2026-12-07 11:24 - v1.4.5 已发布至 GitHub

- 发行说明加入 GitHub 频道列表订阅可能因网络问题超时的提醒。GitHub 公开 APK 和更新清单已通过匿名下载校验。 [发布日志](release.md)

### 2026-12-07 11:14 - 合并 HLS 去广告并准备 v1.4.5

- 将 HLS 点播去广告实验与电视源格式兼容合并到主线。源码版本递增至 1.4.5（10405），用于本地签名 Release 构建。发行说明待审核。 [发布日志](release.md)

### 2026-12-07 11:03 - 添加去广告实验开关

- 「设置 → 播放」新增默认开启的「去广告（实验）」，本机保存，关闭时使用普通播放流程。 [贴片广告日志](hls-midroll.md)

### 2026-12-07 10:22 - 魔都和爱奇艺原样本贴片漏跳修复

- 对已抽帧确认的两种广告素材加入精确分片匹配，分片头请求支持有限回退。180 项单元测试及签名 Release 包校验通过。 [贴片广告日志](hls-midroll.md)

### 2026-12-07 09:49 - 修复量子及 360 测试线路贴片未跳过

- 观察单码率主清单的媒体子清单，并兼容量子写在分界前的广告注释。新增日志用于核对实际跳过。 [贴片广告日志](hls-midroll.md)

### 2026-12-06 19:25 - HLS 贴片广告跳过实验

- 点播实验分支按实际清单识别单组贴片，按原播放时间轴跳过。保留跨组片段和正片叠加文字。 [贴片广告日志](hls-midroll.md)

### 2026-12-05 09:34 - 电视源支持 M3U 扩展、FongMi JSON 与 GB18030

- 「设置 → 电视源」兼容 M3U 扩展分组和播放请求头，可从 FongMi JSON 导入分组、频道及备用线路，旧版 TXT 支持 GB18030。177 项单元测试与签名 Release 构建通过。 [直播源日志](live-source.md)

### 2026-12-05 08:33 - 电视 TXT 与在线订阅兼容

- 「设置 → 电视源」支持在线和本地 TXT 频道列表。内置源同步支持无分组频道与同一行的多条备用线路。173 项单元测试和 Release Kotlin 编译通过。 [直播源日志](live-source.md)

### 2026-12-01 21:06 - v1.4.4 双平台发布与 OTA

- GitHub 和 Gitee 发布 v1.4.4，并核对两边公开的 APK 和更新清单。相同的 `update.json` 同步到两个主分支，供对应版本的应用检查更新。 [发布日志](release.md)

### 2026-12-01 20:57 - v1.4.4 正式包构建

- 主工程升级至 1.4.4（10404）。发布说明收录自定义电视源、频道双栏、首页分类筛选和扫码输入，并加入 AI Agent 开发声明。170 项单元测试和签名 Release 构建通过。 [发布日志](release.md)

### 2026-12-01 20:39 - 撤回电视本机线路检测

- 撤回「电视」本机线路检测试验。新版以已提交的频道双栏、自定义电视源、首页筛选和扫码输入为基础。 [电视源日志](live-source.md)
- 撤回后重新运行主工程单元测试，170 项全部通过。

### 2026-12-01 20:12 - 电视默认线路本机检测

- 「电视」仅检测当前频道的默认源线路，确认两条可用后停止。播放画面左下角用细分段进度表示检测状态。 [电视源日志](live-source.md)
- 174 项单元测试全部通过，Release Kotlin 编译通过。

### 2026-12-01 13:04 - 电视竖排频道双栏

- 「电视」打开频道面板后直接显示竖排分组和频道。仅有一个可用源时隐藏源切换入口，多源时可在标题栏切换浏览范围。 [电视源日志](live-source.md)
- 170 项单元测试、签名 Release 构建、关键 Lint、APK 签名及对齐校验通过。

### 2026-12-01 11:40 - 电视节目源分组和 AI 扫码快捷键

- 电视频道面板可先选节目源，再按源内分组找频道。多个源可通过「全部频道」合并浏览。 [电视源日志](live-source.md)
- 已配置的 AI 推荐页支持按遥控器菜单键打开扫码窗口，入口显示绿色小字。 [AI 推荐日志](ai-recommend.md)
- 170 项单元测试、签名 Release 构建及 APK 对齐校验通过。

### 2026-12-01 11:17 - 搜索与 AI 推荐输入栏

- 搜索和 AI 推荐把「手机扫码输入」放到输入框左侧。搜索的「菜单键」改用绿色小字。AI 可在手机端输入找片需求并在电视上生成推荐。 [扫码日志](phone-search.md) · [AI 推荐日志](ai-recommend.md)

### 2026-12-01 10:51 - 手机扫码联网提示统一为 WIFI

- 手机扫码弹窗和二维码生成失败提示统一使用「WIFI」，搜索弹窗继续说明盒子可接网线。 [扫码日志](phone-search.md)

### 2026-11-30 10:06 - 本地电视源路径导入

- 「导入本地文件」优先打开系统文件选择器，返回后提供路径输入及手机扫码。电视读取路径后进入分组预览，读取受限时提供系统授权入口。 [电视源日志](live-source.md)
- 166 项单元测试、Release 编译和关键 Lint 通过。

### 2026-11-29 10:29 - 首页点播分类筛选

- 首页选择电影或连续剧后按当前源展开可用的「类型」「板块」「年份」。条件可叠加，翻页继续携带已选条件，切换来源或一级分类时重新加载筛选选项。 [首页日志](home-player-ui.md)
- 全量 162 项单元测试、签名 Release 构建、关键 Lint 及 ZIP 对齐校验通过。

### 2026-11-28 21:50 - 自定义电视源和平台直播页标题

- 「设置 → 电视源」支持扫码或手动添加订阅地址，通过系统文件选择器导入本地 M3U，以及按分组选取条目。关闭默认源时，仅加载自定义源。 [电视源日志](live-source.md)
- 平台直播浏览页左上角标题改为「直播」。 [平台直播日志](platform-live.md)
- 全量 159 项单元测试和 Debug 构建通过。

### 2026-11-28 09:36 - v1.4.3 双平台发行与 OTA 清单

- GitHub 和 Gitee 发行版使用已确认的发布说明，附件采用同一份签名 APK 和 `update.json`。
- 已匿名下载 Gitee APK 并核对大小和 SHA-256。两个仓库的 `main/update.json` 指向这份 Gitee 附件，GitHub 清单为使用旧入口的应用提供一次升级。 [发布日志](release.md)

### 2026-11-28 09:24 - v1.4.3 构建和 Gitee OTA 迁移

- 将新版首页、选集和播放控件、自定义大模型及默认数据源在线同步纳入 v1.4.3（10403）。
- 新版改为从 Gitee 读取在线更新清单。两个仓库的 OTA 清单在 Gitee 安装包校验完成后同步启用。
- 155 项单元测试、签名 Release 构建、关键 Lint 和 APK ZIP 对齐通过。 [发布日志](release.md)

### 2026-11-28 08:59 - 详情页选集对齐与播放快捷键样式

- 详情页同一条播放线路的选集按钮采用统一宽高，文字居中，长标题换行。选中时以描边提示。
- 播放页的上一集和下一集使用与首页一致的小号绿色数字。155 项单元测试、Release 构建、关键 Lint、签名及 APK 对齐校验通过。 [首页与播放器日志](home-player-ui.md)

### 2026-11-28 08:41 - AI 推荐增加配置引导

- 当前服务商配置不完整时，进入 AI 推荐显示「请先配置大模型」。按「去配置」聚焦设置的大模型服务商，完成设置后返回 AI 推荐。
- 155 项单元测试、Release 构建、关键 Lint、APK 签名和 ZIP 对齐校验通过。 [AI 推荐日志](ai-recommend.md)

### 2026-11-28 08:30 - 默认主题首页换用绿色设计稿

- 默认主题首页使用含图标和数字键的顶部导航、绿色分类、横向续播卡和热播海报区。电视宽屏正常字号显示六列海报、四张续播卡。
- 153 项单元测试与 Debug 构建通过。1600×900 设备使用受控片单验证续播横向滚动、按上键回顶部及数字 1 打开历史页。
- [首页界面日志](home-player-ui.md)

### 2026-11-28 08:03 - 关于页添加开源项目入口

- 「设置 → 关于」显示 TVBox 的 GitHub 项目地址，点击或按遥控器确认可打开。
- `:app:compileDebugKotlin --offline` 通过。 [设置日志](settings.md)

### 2026-11-27 22:15 - 大模型自定义 API 与手机选模型

- 「设置 → 大模型 → 服务商」新增「自定义」。扫码可填写 API 地址和 Key、请求模型列表或手动输入模型 ID。
- 自定义配置和各内置服务商的配置分开保存。旧版模型与 Key 归到升级前选中的服务商。
- 153 项单元测试、Release 构建、关键 Lint、APK 签名及 ZIP 对齐校验通过。手机视口验证选模型和 404 后手填保存。
- [设置日志](settings.md)

### 2026-11-27 21:04 - 影院侧栏随字体档位放大

- 影院主题的侧栏宽度、图标和点击区域跟随现有字体大小三档，短屏可滚动访问底部设置。
- 150 项单元测试、Release 构建及 APK 签名校验通过。车机实际显示效果待验收。
- [设置日志](settings.md)

### 2026-11-27 20:38 - 默认视频源在线清单

- flexus 提供签名默认源清单。按 MoonTV 检查表收录 23 个地址，合并天涯的两个镜像为一个来源。
- TVBox 就绪后按北京时间每日静默检查，沿用内置备用、用户自定义源和正在播放的状态。
- 公网验证 HTTP 200、ETag 条件请求 HTTP 304、清单签名和原网站。150 项单元测试及签名 Release 构建通过。
- [多来源影视加载日志](multi-source-loading.md)

### 2026-11-27 13:29 - 发布 v1.4.2

- 将首页接口测速、首次选源和继续观看修复纳入 1.4.2（10402）。
- 完成 144 项单元测试、Release 构建及正式签名校验，同步 OTA 清单。
- [发布日志](release.md)

### 2026-11-27 11:16 - 首页数据源测速与继续观看

- 新安装和旧版升级后共用一次首页数据源弹窗，测试结果聚焦最快可用接口。设置中的既有选源入口支持重新测速。
- 续播优先查询上次播成功的来源，并在原源不可用或备用线路晚到时恢复同一集和原进度。
- 144 项单元测试、签名 Release 构建及 Release 关键 Lint 通过。两种主题与续播故障场景使用模拟器和受控媒体验收。
- 本地签名验收包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.1-home-source-resume-test.apk`，版本为 1.4.1（10401），5165505 字节，SHA-256 `3c58e654d5186e8d6de8b2f1047203711ce356d7d67f98a789b6e8c7013446f7`。
- [设置日志](settings.md) · [视频源日志](multi-source-loading.md) · [播放体验日志](playback-experience.md)

### 2026-11-25 09:19 - 发布 v1.4.1

- 将直播搜索与双主题界面、首页视频源回退、播放及设置优化和 QQ 群号纳入 1.4.1（10401）。
- 通过 133 项单元测试、Release 构建和关键 Lint，核对正式签名、ZIP 对齐及 OTA 清单。
- [发布日志](release.md)记录签名校验和产物。

### 2026-11-25 09:12 - 设置页显示 QQ 群

- 应用设置新增「关于」分组，显示「QQ群：734624519」。
- [设置日志](settings.md)记录页面位置和编译验证。

### 2026-11-20 11:23 - 影院主题直播浏览界面

- 影院主题的直播页使用左侧平台和收藏栏，右侧放置分类、搜索和宽屏三列房间卡片。浏览和播放间保留房间定位。
- [平台直播日志](platform-live.md)记录主题布局、共用导航和验证结果。

### 2026-11-20 11:06 - 默认主题直播浏览界面

- 默认主题的「直播(5)」改为横排平台、一级分类下拉、二级分类标签和宽屏四列房间卡片。房间搜索和收藏可在本页操作。
- [平台直播日志](platform-live.md)记录界面、导航和构建验证。

### 2026-11-20 10:24 - 二级分类搜索直播间

- 平台直播的二级分类房间页可按主播用户名或直播标题搜索。支持逐批检查后续页、显示搜索进度和清除条件。
- [平台直播日志](platform-live.md)记录分页行为、测试和模拟器验收。

### 2026-11-20 10:05 - 直播全屏、搜索状态和扫码会话

- 影院主题的平台直播使用全屏，退出后回到对应房间。影片搜索区分接口请求失败和无匹配。
- 视频接口和大模型的扫码配置共用手机扫码搜索的会话校验，支持过期后重新生成。
- [平台直播日志](platform-live.md) · [多来源加载日志](multi-source-loading.md) · [手机扫码日志](phone-search.md)

### 2026-11-20 09:46 - 播放状态与浏览重试

- 详情补充线路时保留正在播放的集数和进度。详情与续播首次加载失败后，重试会重新执行原请求。
- 首页始终保留本机「继续观看」。首页和平台直播翻页失败时，保留已有内容并在列表底部重试原页。
- [播放体验日志](playback-experience.md) · [平台直播日志](platform-live.md)

### 2026-11-20 09:25 - 首页视频源自动切换

- 首页首屏依次尝试视频源，超时、异常或首屏为空时继续。成功后同一来源提供分类、影片和后续翻页，设置保留首选源。
- [多来源影视加载日志](multi-source-loading.md)记录切换条件、顺序和验证。

### 2026-11-20 09:01 - 精简片头与应用设置界面

- 片头页突出显示「跳过时长」和秒数，独立排列五秒调整按钮、预设和保存。
- 应用设置按五个分组展示选项和当前值。播放设置侧栏使用同行的标题和当前值。
- [播放体验模块日志](playback-experience.md)记录界面、原操作接入和验证结果。

### 2026-11-20 08:17 - 播放设置侧栏内切换子页

- 按确认的草图将画面、片头、选集和线路放入同一个右侧设置栏。返回后回到原设置项。
- [播放体验模块日志](playback-experience.md)记录各文件改动、焦点处理与验证结果。

### 2026-11-16 20:38 - 发布 v1.3.14：片头、扫码搜索与播放操作

- Branch docs: `devLog/release.md`、`devLog/playback-experience.md`、`devLog/phone-search.md`
- Summary:
  - 用户确认后授权提交并发布，将本轮片头、手机扫码、菜单快捷键、频道式设置和直接倍速循环统一纳入正式版本。
  - 版本升级至 `10314 / 1.3.14`，重新构建签名包并同步 README、CHANGELOG、Release 附件和 OTA 清单。
  - 沿用此前 59 项相关单元测试及用户反馈，不重复设备测试；仅提交主工程、对应文档和验收记录，无关文件及独立兼容日志继续保留在本地。

### 2026-11-16 20:30 - 倍速按钮循环切换及切集按键标注

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 底部倍速按钮与菜单键共用循环回调，直接切换并提示当前速度；删除倍速弹窗、旧面板枚举和重复速度列表。
  - 底部显示“上一集(1)”“下一集(3)”，保留首尾禁用规则与数字快捷键行为。
  - 仅构建本地测试包，保持版本号，不安装、提交、推送或发布；记录见 `docs/validation/2026-11-16-speed-cycle.md`。
  - 最终 59 项相关测试、Release 构建、v2 签名及 zipalign 校验通过，本地包 `TVBox-v1.3.13-speed-cycle-test.apk`；实机行为待用户验收。

### 2026-11-16 20:12 - 播放设置参照电视频道面板重绘

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 对照“电视(4)”频道面板源码，播放设置统一为 260dp 宽、同色半透明底、分隔线和绿色细焦点描边。
  - 移除操作栏式大按钮，改为左对齐的名称／当前值两层列表行；仍右上贴边、全高且无关闭按钮。
  - 仅调整播放设置，不修改电视(4)页面、播放规则或版本；构建及验证记录见 `docs/validation/2026-11-16-player-channel-style.md`。
  - 最终 55 项相关测试、Release 构建、v2 签名及 zipalign 校验通过，本地包 `TVBox-v1.3.13-player-settings-style-test.apk`；未操作设备、提交或发布。

### 2026-11-16 20:00 - 简化片头设置与播放设置侧栏

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 移除片头设置中的自定义输入框和“跟随全局”按钮，保留当前值、预设及 ±5 秒调整，已有配置不迁移或清空。
  - 播放设置缩窄、贴右侧与顶部并铺满高度，不再显示关闭按钮；返回层级及设置项焦点保持。
  - 仅离线构建本地签名包及运行相关规则测试，不操作设备、不提交、不推送或发布；记录见 `docs/validation/2026-11-16-player-ui.md`。
  - 最终 55 项相关测试与 Release 构建通过，v2 签名及 zipalign 校验通过；本地包 `TVBox-v1.3.13-player-ui-test.apk`，实机布局待用户验收。

### 2026-11-15 19:35 - 菜单键扫码快捷入口与播放设置收纳

- Branch docs: `devLog/phone-search.md`、`devLog/playback-experience.md`
- Summary:
  - 搜索页菜单键松开打开扫码输入，按钮明确显示快捷键；长按去重、取消与后台清理，不占用其它页面菜单键。
  - 播放栏保留常用操作，选集、线路、画面和片头收进播放设置；子项逐级返回，保留项目及底栏入口焦点。
  - 新增快捷键及导航纯规则测试，保留上一轮功能；仅本地构建签名包，保持版本号，不安装、提交、推送或发布。
  - 完整记录见 `docs/validation/2026-11-15-player-settings-shortcut.md`；已有独立兼容日志及工程保持原状。
  - 最终 53 项相关测试、Release 构建、v2 签名及 zipalign 校验通过；本地包 `TVBox-v1.3.13-playback-settings-test.apk`，不代表设备焦点验收已通过。

### 2026-11-15 15:04 - 自动跳过片头与手机扫码输入搜索

- Branch docs: `devLog/playback-experience.md`、`devLog/phone-search.md`
- Summary:
  - 按已确认方案实现全局默认＋本片设置，覆盖首次开播、遥控选集及自动连播，保留历史与换线进度。
  - 搜索页新增手机扫码输入窗口并直接搜索，采用有时限的一次性局域网会话，不实现语音识别。
  - 补充纯规则与本地 HTTP 单元测试，构建本地签名包；保持版本号，不操作 ADB，不提交、推送或正式发布。
  - 项目外依赖补齐登记见 `F:\Documents\Agents\20261115-1500-CODEX-TVBox.md`；保留原有独立兼容工程及无关日志。
  - 最终相关单元测试 43 项与 Release 构建通过，签名校验通过；额外全量 Lint 被现有 OTA 通知权限错误阻塞。产物与用户验收清单见 `docs/validation/2026-11-15-intro-phone-search.md`。

### 2026-10-13 11:37 - 合并 PR #5 并发布 v1.3.13：搜索输入光标

- Branch docs: `devLog/home-player-ui.md`、`devLog/release.md`
- Summary:
  - 用户授权合并并回复 PR #5，保留贡献者提交；搜索框重新进入时光标位于关键词末尾，正常编辑保留输入状态。
  - 版本升级至 `10313 / 1.3.13`，构建正式签名包，同步 Release 与 OTA 清单。
  - 本轮仅执行构建、签名和发布完整性校验，不执行设备或功能测试；无关独立兼容工程及日志不纳入提交。

### 2026-10-08 12:01 - 发布 v1.3.12：设备模式与 OTA 兼容

- Branch docs: `devLog/release.md`、`devLog/playback-experience.md`、`devLog/ota-update.md`
- Summary:
  - 用户验收后发布设备模式、电视短剧横屏、OTA 授权续接、备用下载与安装包保存能力。
  - 版本升级至 `10312 / 1.3.12`，构建签名 APK，同步 Release 附件和 OTA 清单。
  - 沿用已有定向验证与用户验收，不重复设备测试；仅提交主工程及对应文档，排除独立兼容工程与无关日志。

### 2026-10-08 11:38 - 设备模式开关与电视短剧横屏

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 设置新增电视模式/手机模式，默认电视模式并在本机保存；系统识别只显示参考结果，不覆盖手动选择。
  - 点播与电视(4)统一读取设备模式；电视进入播放页主动锁横屏，手机保留影片比例转屏和普通直播手机布局。
  - 构建 1.3.10 签名测试包供用户验收，保留此前 OTA 修复；不执行设备测试，不发布或推送。

### 2026-10-08 11:10 - 修复缺少系统下载组件的设备并支持保存 APK

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 5554 已确认缺少 DownloadProvider 和文件保存选择器；增加应用前台服务备用下载与公共下载目录保存回退。
  - 校验后可选择保存安装包，再从文件管理器安装；支持系统选择位置、Android 10+ 下载目录以及 Android 9 存储授权。
  - 1.3.10 修复测试包已覆盖安装到 5554，下载、自动拉起安装确认页、本地保存及 SHA-256 定向复查通过；证据见 `docs/validation/2026-10-08-ota-download-export.md`。
  - 源码版本恢复 1.3.11，不发布、不提交推送；未操作 192.168.0.8。

### 2026-10-08 10:28 - 生成可触发 OTA 的 1.3.10 修复测试包

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 用户指出同版本无法测试更新，本次使用最新修复代码，仅将本地测试包版本设为 `10310 / 1.3.10`，用于检测线上 `10311 / 1.3.11`。
  - 产物生成后恢复源码版本为 1.3.11，等待用户确认通过再生成 1.3.11 修复版；不更改线上 OTA 或 Release。
  - 用户自行测试；已安装更高版本的设备受降级保护，独立包名的测试应用可作为保留正式版数据的替代方案。

### 2026-10-08 10:17 - 修复 OTA 安装授权衔接与失败重试

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 下载完成后保留待授权任务，授权返回或重新进入前台时继续安装；成功启动安装器后才记录已触发。
  - 增加安装权限设置兼容入口、小窗等待授权/失败提示与重试，持久化写入按顺序执行。
  - 构建同版本签名本地包供用户测试；不执行功能测试、不操作 ADB、不发布或推送。

### 2026-10-05 20:07 - 发布 v1.3.11 并回复 Issue #3

- Branch docs: `devLog/release.md`、`devLog/playback-experience.md`
- Summary:
  - 用户确认测试无明显问题，发布自动换线进度与缓冲提示修复，以及点播全屏和画面模式。
  - 版本升级至 `10311 / 1.3.11`，构建签名 APK、同步 OTA 清单和 GitHub Release，发布后回复 Issue #3，不关闭 Issue。
  - 不重复执行测试或操作 ADB；仅提交本次主工程与相关文档，不纳入独立兼容工程和无关日志。

### 2026-10-05 19:13 - 论坛反馈修复：点播全屏与画面模式

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 点播进入沉浸式窗口，并增加可记忆的自适应、裁剪铺满和拉伸铺满选择，实时应用且不重启播放器。
  - 不强制裁剪所有影片，保留遥控器数字、菜单快捷键及亮屏、中断恢复逻辑；退出播放页恢复系统栏。
  - 用户自行完成整体验收；追加要求后仅构建签名本地包，不运行测试、不操作 ADB、不发布新版本。

### 2026-10-05 19:07 - 修复 Issue #3：自动换线进度与缓冲提示

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 自动换线复用手动换线入口，按对应集保留进度和播放意图，连续备用源失败不再丢失续播位置。
  - 恢复播放后清除缓冲提示，不在就绪回调触发换线；补充媒体身份校验及回归测试。
  - 仅修改主工程点播及关联日志，不修改缩放或版本，不发布、不安装、不执行设备功能测试。

### 2026-10-04 16:22 - README 增加友情链接

- Branch doc: `devLog/readme-maintenance.md`
- Summary:
  - 按用户提供的文案在 README 末尾增加 LINUX DO 友情链接，并同步 GitHub main 分支。
  - 仅更新文档，不改动版本号、APK、Release 附件或兼容工程。

### 2026-10-04 11:33 - 重新发布正式 v1.3.10：后台更新下载

- Branch docs: `devLog/ota-update.md`、`devLog/release.md`
- Summary:
  - 将后台下载、小型进度卡片和校验完成后的安装入口合入正式版本，保持 `10310 / 1.3.10`。
  - 重新构建签名 APK，替换现有 Release 附件并同步 OTA 校验信息与源码标签；不进行设备功能测试。
  - 已安装同版本的用户需手动下载覆盖安装；无关兼容工程及日志不纳入提交。

### 2026-10-04 10:59 - 后台更新下载与自动安装入口

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 下载由系统管理，应用内小型进度卡片不阻挡使用；返回或关闭弹窗不取消下载，启动时恢复任务。
  - 安装包校验完成后在前台打开系统安装界面；后台完成则等待返回，取消安装后保留手动入口。
  - 签名测试包已覆盖安装到 192.168.0.8，由用户自行测试；功能用于后续应用内更新。

### 2026-10-04 10:08 - 发布 v1.3.10：播放体验与继续观看

- Branch docs: `devLog/playback-experience.md`、`devLog/release.md`
- Summary:
  - 发布所有播放页亮屏、手动恢复播放、轻量控制栏、继续观看和首页焦点导航修复。
  - 版本升级至 `10310 / 1.3.10`，同步正式签名 APK 和 OTA 清单。

### 2026-10-04 09:44 - 继续观看向上返回导航

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 修复继续观看焦点被困：上键展开导航、回到顶部并聚焦导航入口。
  - 构建签名安装包并覆盖安装到 192.168.0.8，由用户自行测试。

### 2026-10-03 21:44 - 电视(4)轻量界面统一

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 普通电视直播的控制栏、频道面板和提示层统一轻量样式，保留手机横竖屏布局与电视遥控操作。
  - 构建现有版本号的签名安装包，覆盖安装到 192.168.0.8，由用户自行验收。

### 2026-10-03 21:35 - 控制栏重绘与续播超时修复

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 点播控制栏改为轻量样式；续播先请求原来源，备用源超时不再取消主请求。
  - 69 项单元测试通过，签名 Release 已覆盖安装到 192.168.0.8，由用户自行验收。

### 2026-10-03 - 播放体验、返回定位与继续观看

- Branch doc: `devLog/playback-experience.md`
- Summary:
  - 三类播放页统一后台/音频中断后的手动恢复，MacCms 点播加入 TVBox 自有操作栏。
  - 首页、搜索和历史返回恢复滚动位置与原内容焦点；首页新增最近六部未看完的继续观看。
  - 使用本地可控媒体进行 ADB 验收，交付现有版本号的签名 Release 测试包和测试报告。

### 2026-09-30 08:27 - 所有播放页面保持亮屏

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 为 MacCms 电影和电视剧点播页补齐播放期间保持亮屏，避免系统自动锁屏中断观看。
  - 普通电视直播和平台直播继续沿用现有亮屏逻辑；退出任一播放页后恢复进入前的系统锁屏状态。

### 2026-09-21 19:03 - 发布 v1.3.9：电视(4)手机页面兼容

- Branch docs: `devLog/home-player-ui.md`、`devLog/release.md`
- Summary:
  - 将已由用户验证通过的“电视(4)”手机适配纳入正式 v1.3.9，版本号为 `10309 / 1.3.9`。
  - 61 项单元测试和 Release 构建通过，签名与 OTA 清单校验通过；未重复执行设备测试。

### 2026-09-21 18:22 - 电视(4)手机页面兼容

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 仅调整主工程“电视(4)”普通电视直播页面，未修改 Android 4.4/Android 6 工程、平台直播或全局应用方向设置。
  - 手机端增加竖屏底部频道面板、横屏左侧自适应面板、触摸选台和手机操作栏；电视遥控器逻辑保持不变。
  - Debug 单元测试、Debug APK 和 Android Lint 通过；未执行设备功能测试。

### 2026-09-17 07:24 - 发布 v1.3.8：内容过滤修复与直播收藏

- Branch docs: `devLog/content-filter.md`、`devLog/platform-live.md`、`devLog/release.md`
- Summary:
  - 将误设为单字母 `x` 的过滤词恢复为“伦理”和“电影解说”，避免漏拦截与英文片名误伤。
  - 对 MacCMS 被屏蔽分类的子分类、仅带分类 ID 的影片和 AI 推荐结果实施客户端过滤；修正扩充线路后的旧测试断言。
  - 将已完成的直播亮屏与平台房间本机收藏功能纳入正式 v1.3.8；61 项单元测试和 Release 构建通过，签名与 OTA 清单校验通过。

### 2026-09-17 07:01 - 生成直播收藏功能的签名 Release 测试包

- Branch doc: `devLog/release.md`
- Summary:
  - 构建包含直播亮屏与本机收藏功能的签名 Release APK，使用现有 `1.3.7 / 10307` 版本号并命名为 `TVBox-v1.3.7-live-favorites-test.apk`。
  - 签名、包内版本和构建时平台直播服务配置已核对；未上传 GitHub，也未改动正式 `v1.3.7` OTA 清单。
  - 重新取回并核对 GitHub 正式 `TVBox-v1.3.7.apk`，与测试包分开保存；按用户要求未做设备功能测试。

### 2026-09-17 06:52 - 直播播放亮屏与平台房间本机收藏

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 普通电视直播和平台直播播放画面保持亮屏，退出播放页后恢复系统原有自动锁屏行为。
  - 在“直播(5)”平台选择页加入本机“收藏”入口；斗鱼、BILIBILI 等房间卡片右下角新增可单独聚焦的空心/实心星星。
  - 收藏按平台和房间 ID 保存在设备本地；收藏列表支持进入播放、返回和按列表顺序切换房间，不依赖平台列表加载成功。
  - Debug 编译与构建、收藏逻辑定向单元测试通过；全量单元测试中 3 个影视/豆瓣用例失败（未核对历史基线），未执行设备功能测试。

### 2026-09-16 11:57 - 正式发布 v1.3.7：播放器遥控器控制权回收

- Branch docs: `devLog/home-player-ui.md`、`devLog/release.md`
- Summary:
  - Media3 `PlayerView` 仅保留视频画面，关闭原生控制器并禁止其内部控件获取焦点。
  - 播放页根节点统一接管遥控器：方向左/右固定 10 秒且支持长按连续 seek，数字 1/3 切集，菜单键循环倍速，确认键播放/暂停。
  - 保留手机端双击、滑动、亮度、音量和长按 2 倍速手势；操作结果继续通过临时提示层显示。
  - 原 `v1.3.8` 本地候选版本号按要求回退为 `v1.3.7 / 10307`；正式 Release 重新构建并完成签名校验，未执行功能测试。

### 2026-09-15 21:38 - 发布 v1.3.7：遥控器焦点与影视线路扩充

- Branch docs: `devLog/home-player-ui.md`、`devLog/video-source-addresses.md`、`devLog/release.md`
- Summary:
  - Media3 播放按钮、进度条和搜索页操作按钮增加高对比聚焦颜色、白色描边、放大与阴影反馈。
  - 进度条遥控器步长固定为 10 秒，支持长按左右键连续快退/快进。
  - 补齐整理文档中的 32 个视频来源，重复接口合并为备用网址，并增加 YanG M3U 直播备用源与解析。
  - v1.3.7 正式签名 APK 已构建并覆盖安装到 `emulator-5554`；按用户要求未执行功能测试。

### 2026-08-29 09:20 - Android 4.4+ 完整规则文档集

- Branch doc: `devLog/android4-4-rules.md`
- Summary:
  - 新增 `Android4.4/` 多文档规则集，将主工程 v1.3.6 的完整功能、数据流、遥控器交互和验收标准整理为可交给其他开发模型执行的中文规范。
  - 明确 API 19 使用独立工程、XML + 传统 Views 和旧版 ExoPlayer 2，禁止直接复制 Compose/当前 Media3 技术栈。
  - 通过 Gate 0 至 Gate 10 分阶段覆盖点播、多来源、历史、播放管家、电视直播、平台直播、AI、扫码设置与 OTA，并要求 API 19 真机证据。

### 2026-08-25 07:46 - 发布 v1.3.6：多来源搜索与渐进补线

- Branch docs: `devLog/multi-source-loading.md`、`devLog/release.md`
- Summary:
  - 发布搜索页最多三路来源受控并行、增量去重展示，以及详情页主来源优先、后台渐进补齐播放线路。
  - 增加分类/列表内存缓存、详情缓存、失败冷却与线路健康排序；保留首页单来源分类，避免跨站分类语义混合。
  - 已完成正式签名 APK 构建、哈希和签名校验，OTA 清单指向 GitHub v1.3.6 Release 资产。
  - ADB 已验证 Debug 版的 8/8 来源搜索、16 个去重结果与三条聚合播放线路；完整单测保留两项既有内容过滤失败。

### 2026-08-25 07:16 - 多来源影视搜索与详情渐进加载

- Branch doc: `devLog/multi-source-loading.md`
- Summary:
  - 搜索改为当前来源优先、最多 3 条来源并行，并在每条来源完成时增量展示、去重结果。
  - 详情页先展示主来源，再在后台补齐替代播放线路；慢源和失败源不会阻塞首屏。
  - 新增内存缓存、来源失败冷却和健康排序；协程取消不再被误判为线路失败。
  - 新增仓库测试覆盖缓存、并发上限、去重和渐进补线；Debug APK 构建成功，完整既有测试保留两项无关失败。

### 2026-08-19 08:00 - 影视线路接口与加载优化整理

- Branch doc: `devLog/video-source-addresses.md`
- Summary:
  - 将 `ZIP0-十条影视线路地址.md` 更名为 `影视线路地址整理.md`，保留 ZIP0 十条线路和连通性实测记录。
  - 从 MoonTV 视频源页面整理 32 个影视采集源、1 个直播源及 `cache_time: 7200`，标注页面原文与此前实测地址的差异。
  - 归档小体积首屏骨架、多线路并发、渐进渲染、后端短缓存、请求合并、CDN、海报懒加载、元数据延迟加载、去重和健康监控等优化方法。

### 2026-08-16 21:02 - 发布 v1.3.5：原生播放器与智能比例适配

- Branch doc: `devLog/release.md`
- Summary:
  - 发布 Media3 原生控制、手机亮度/音量手势与横竖屏视频适配。
  - 版本升级为 `1.3.5 / 10305`，OTA 清单指向 GitHub v1.3.5 Release APK。
  - 已生成签名 APK，完成 SHA-256、大小与签名校验，并在已连接 Android 手机覆盖安装验证启动。

### 2026-08-16 20:52 - 播放器智能横竖屏比例适配

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - Media3 根据真实视频宽高和像素比例判断横屏或竖屏；播放器固定采用完整显示，不拉伸、不裁切。
  - 手机播放竖屏视频时自动请求竖屏，横屏视频保持横屏；退出播放器恢复应用默认横屏。
  - 电视设备不改变方向，竖屏视频在横向屏幕居中显示并保留两侧黑边。
  - 已在 `emulator-5554` 通过正式签名 APK 验证横屏视频实播和比例显示；完整单测受当前 `ContentFilter` 关键词改动影响，有两项既有过滤测试失败。

### 2026-08-16 20:29 - 手机播放亮度与音量手势

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 播放页左半屏纵向滑动调整当前窗口亮度，右半屏纵向滑动调整媒体音量；上滑增加、下滑减少，并用半透明提示显示实时数值。
  - 保留横向进度拖动、单击控制器、双击快进/快退或暂停，以及长按 2 倍速；原生 Media3 控件区域仍优先接收触摸。
  - 离开播放器会还原进入播放器前的窗口亮度，音量保持用户调节后的系统媒体音量。
  - 已通过单元测试与 debug/release 构建，并在 `emulator-5554` 验证亮度、音量变更和亮度还原。

### 2026-08-07 13:35 - 豆瓣热播首页与 v1.3.4

- Branch doc: `devLog/douban-hot-api.md`
- Summary:
  - 首页“全部”改为“热播”，启动默认请求豆瓣最近热门剧集；卡片点击后才用当前 MacCMS 数据源搜索真实影片详情。
  - 为豆瓣接口增加持久缓存、请求头、失败回退、分页重试和海报防盗链请求头，避免接口波动影响基础观影流程。
  - 热播卡片沿用首页海报网格尺寸与遥控焦点样式；无海报、资源未命中和接口异常均有可见状态。
  - 已在 Android 9 设备安装正式签名 APK，验证首屏、延迟搜索进入详情、返回热播页和第二页分页。

### 2026-08-07 09:50 - 豆瓣热门接口说明

- Branch doc: devLog/douban-hot-api.md
- Summary:
  - 新增 Android TVBox 使用豆瓣最近热门剧集/综艺接口的请求、分类、分页、字段映射和缓存说明。
  - 记录豆瓣海报防盗链所需的图片 Referer，以及接口失败时的回退边界。

### 2026-08-07 07:50 - 修复 v1.3.2 启动闪退并发布 v1.3.3

- Branch doc: `devLog/settings.md`、`devLog/release.md`
- Summary:
  - 定位到字体缩放对 `TextUnit.Unspecified` 字距执行乘法，引发 Compose 首帧布局异常。
  - 未指定单位现在原样保留，并新增 Typography 缩放回归测试。
  - 在已连接 Android 设备安装正式签名 APK，确认 `v1.3.3` 首页运行、进程和前台 Activity 正常，且无新的崩溃日志。

### 2026-08-06 22:45 - 发布 v1.3.2：字体大小与卡片布局适配

- Branch doc: `devLog/settings.md`、`devLog/release.md`
- Summary:
  - 发布全局“正常 / 大 / 超大”字体大小设置，选择结果保存到本机并在应用启动后恢复。
  - 所有页面文字以及首页、搜索、AI 找片、历史、选集、设置、平台直播卡片的密度随档位协调调整。
  - 完成 `testDebugUnitTest`、R8 Release 构建与 APK 签名验证，准备 GitHub 与 Gitee 的 v1.3.2 发布资产。

### 2026-08-06 22:26 - 字体大小与卡片布局设置

- Branch doc: `devLog/settings.md`
- Summary:
  - 设置页新增“字体大小”：正常、大、超大三档，默认正常并持久化到本机。
  - 全局 Material Typography 会随档位立即更新，覆盖首页、搜索、详情、历史、直播、播放器和设置页面。
  - 影视海报、搜索/AI 找片、历史、选集和平台直播卡片同步增大，字号和内容密度保持协调。

### 2026-08-03 08:40 - v1.3.1 带平台直播服务地址覆盖构建

- Branch doc: `devLog/release.md`
- Summary:
  - 使用 `TVBOX_PLATFORM_LIVE_SERVICE_URL=http://20.205.10.127:8868` 重新构建 Release APK。
  - OTA `apkUrl` 增加 `https://gh-proxy.org/` 前缀并更新 APK SHA-256。
  - 覆盖 GitHub v1.3.1 Release 的 APK 和 `update.json` 资产。

### 2026-08-03 08:00 - 发布 v1.3.1

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级为 `1.3.1` / `10301`。
  - 归档默认主题 / 影院主题切换、影院首页图标导航和直播遥控器修复。
  - 准备 Release APK、OTA 清单和 GitHub Release 资产。

### 2026-08-03 07:53 - 恢复默认主题初始首页结构

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 默认主题恢复无左侧栏、无 Hero 的初始首页结构。
  - 首页顶部恢复“历史(1) / 搜索(2) / 推荐(3) / 电视(4) / 直播(5) / 设置(6)”六个遥控器入口。
  - 影院主题继续使用左侧图标栏、Hero 推荐和影院首页布局。
  - Debug 构建和 ADB 设备主题切换验证通过。

### 2026-08-03 07:32 - 增加首页分界线并修正电视图标尺寸

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 左侧栏与首页内容区之间增加灰色 1dp 分界线。
  - 电视字体图标缩小至 22sp，避免字形被裁切。
  - Debug 构建、安装和 ADB 首页截图验证通过。

### 2026-08-03 07:24 - 使用项目字体图标并修正影院首页布局

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 左侧导航改用 `docs/icon/font/iconfont.ttf`，推荐入口映射 `linggan_o` 图标。
  - 左栏背景与首页背景统一。
  - 收紧首页 Hero 内部间距，修复“播放 / 详情”文字被裁切。
  - 本次不调整默认主题语义，保留后续单独处理。

### 2026-08-02 - v1.3.0 多平台直播与服务端部署

- Branch docs: `devLog/platform-live.md`, `devLog/release.md`
- Summary:
  - Android 版本升级为 `1.3.0` / `10300`。
  - README 增加五平台直播、服务器部署和 `TVBOX_PLATFORM_LIVE_SERVICE_URL` 构建说明。
  - 本次只提交源码和 Debug 构建验证，不发布 GitHub Release；`update.json` 暂时保持上一版已发布版本。

### 2026-08-02 13:26 - 多平台直播服务部署说明

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 新增 `platform_live_server/DEPLOYMENT.md`，说明服务器运行时文件、Python/Node.js 依赖、Linux systemd、Windows 启动、无 Python 主机的 Docker 部署、防火墙、Cookie 环境变量、TVBox 构建地址、接口检查和常见问题。
  - 明确服务器只解析临时地址，不代理视频流；`reference/`、Android 源码和 APK 不属于运行时依赖。

## Timeline

### 2026-08-02 - 五平台直播适配完成

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 统一服务端接入斗鱼、虎牙、哔哩哔哩、抖音、快手五个平台，保留 `/v1/live/sites`、`categories`、`rooms`、`resolve` 接口和旧响应字段。
  - 新增 B 站 WBI、虎牙 anti-code/TARS、抖音 a_bogus Node 助手、快手网页状态与 Kww 支持。
  - 缓存键改为 `(site, room_id)`；Cookie 仅从电脑服务端环境变量读取。
  - Python/Node 服务端回归测试 21/21 通过。

### 2026-08-02 11:35 - 一级分类卡片标签与斗鱼最高画质优先

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 一级分类卡片不再显示“一级分类”标签，保留分类名称和二级分类数量。
  - 斗鱼多档画质按 `rate` 降序尝试，优先使用最高画质；同一画质的多 CDN 兜底逻辑保持不变。
  - Python 单测、Android 单测、Debug 构建和 `emulator-5554` 实机播放验证通过。

### 2026-08-02 11:23 - OTA 更新地址切回 GitHub

- Branch doc: `devLog/release.md`
- Summary:
  - 应用更新清单地址切换为 `https://raw.githubusercontent.com/ZxxXinI/tvbox/main/update.json`。
  - README 的 OTA、安装和发布说明统一改为 GitHub，APK 继续使用 GitHub Release 地址。
  - Android 单元测试通过，活动代码和文档中不再保留 Gitee OTA 地址。

### 2026-08-02 11:09 - 直播线路卡顿自动换线

- Branch doc: `devLog/live-source.md`
- Summary:
  - 直播页复用缓冲监控，连续缓冲超过 6 秒、60 秒内累计缓冲超过 12 秒或发生 3 次短缓冲时自动切换线路。
  - 新增播放位置看门狗，播放状态正常但位置连续 4 秒不前进时自动切换线路。
  - 播放错误、播放结束和卡顿换线统一不显示线路失败提示；自动尝试当前频道的下一条线路。
  - 新增看门狗单元测试；Android 单元测试、Debug 构建、APK 安装和 ADB 实机播放验证通过。

### 2026-08-02 11:27 - 斗鱼一级/二级分类正式浏览

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 斗鱼分类接口不再限制“原创IP”，完整返回一级大类和二级分类。
  - 平台直播页面改为“斗鱼 → 一级大类 → 二级分类 → 直播间”的浏览流程。
  - Python 单测、Android 构建和 `emulator-5554` 实机验证通过，已验证“网游竞技 → 英雄联盟”房间列表。

### 2026-08-02 09:53 - 更新 Agnes 默认模型与请求地址确认

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - 默认模型名由 `agnes-2.0-flash` 更新为 `agnes-2.5-flash`。
  - 确认默认请求地址为 `https://apihub.agnes-ai.com/v1/chat/completions`。
  - Debug 构建、单元测试和 `emulator-5554` 安装启动验证通过。

### 2026-08-02 09:41 - 更新本地默认大模型 API Key

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - 更新本地 `TVBOX_AI_API_KEY`，仅用于本机 Debug 构建，不写入版本库或开发日志。
  - Debug 构建、单元测试和 `emulator-5554` 安装验证通过。

### 2026-08-02 09:20 - 首页入口命名与推荐页语音入口隐藏

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - 首页快捷入口调整为“推荐(3) / 电视(4) / 直播(5) / 设置(6)”，数字快捷键同步对应功能。
  - 推荐页不再展示“语音找片”按钮，语音识别实现仍保留在代码中，便于后续恢复。

### 2026-08-02 09:25 - 入口页面标题同步

- Branch docs: `devLog/ai-recommend.md`, `devLog/platform-live.md`
- Summary:
  - 推荐页顶部标题由“AI 找片”改为“推荐”。
  - 平台直播页顶部标题由“平台直播”改为“直播”。
  - 搜索页顶部标题由“搜索影片”改为“搜索”；历史、设置和电视直播页面检查后保持现状。

### 2026-08-02 09:00 - 平台直播：斗鱼弹幕验证后撤销

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 严格参照本地 `dart_simple_live` 的斗鱼弹幕协议，完成了真机登录、入组、自定义心跳和帧接收验证。
  - 当前测试房间在验证窗口只返回登录和进房等非聊天帧，未取得可展示的真实 `chatmsg`。
  - 按用户要求撤销全部弹幕与临时诊断代码，重新构建并安装稳定播放器 APK；不新增电脑服务配置。

### 2026-08-02 07:35 - 直播源分组、频道合并与线路切换

- Branch doc: `devLog/live-source.md`
- Summary:
  - 旧的无分组直播格式直接忽略，仅解析 `分组名称,#genre#` 之后的频道行。
  - 支持带或不带 `$LR•IPV4•29『线路…』` 元数据的 URL，并在播放前移除元数据。
  - 同一分组内同名频道合并为一个频道，重复 URL 去重；不同分组的同名频道保持独立。
  - 直播列表显示分组标题和逗号前的频道名称；遥控器上/下切换当前频道线路，播放失败自动尝试下一条线路。
  - Android 单元测试、Debug 构建和 ADB 实机播放/线路切换验证通过。

### 2026-08-01 22:40 - 平台直播：原创IP 分类页测试体验

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 斗鱼测试接口的分类结果限制为“原创IP”（斗鱼 ID `183`），避免测试阶段展示大量未验证分类。
  - 平台直播的分类与房间网格固定为每行 5 张卡片；卡片按可用宽度保持 16:9 封面比例。
  - 房间列表向下滚动后自动隐藏标题和副标题，释放空间给直播卡片；返回顶部时自动恢复。
  - Python 单测、Android Debug 单测与构建通过；ADB 实机验证了分类过滤、五列网格、标题收起和房间播放。

### 2026-08-01 21:10 - 直播源切换为 yanghanhanyingshi result.txt

- Branch doc: `devLog/live-source.md`
- Summary:
  - 默认直播源切换为 `https://wget.la/https://raw.githubusercontent.com/yanghanhanyingshi/iptv/main/result.txt`。
  - 直播解析器兼容 `频道,URL$LR…` 格式，忽略 `#genre#` 分组行和线路元数据。
  - 新增三条线路示例的回归测试，确认播放请求只使用纯 URL。

### 2026-08-01 19:29 - 平台直播：斗鱼多 CDN 自动恢复测试

- Branch doc: `devLog/platform-live.md`
- Summary:
  - 参照本地 `reference/dart_simple_live-feat-ohos-1.12.7` 的斗鱼取流方式，服务端改为一次签名后收集同清晰度的全部 CDN 候选地址。
  - Android 端改为当前线路重取地址两次、再切下一 CDN；播放结束、播放错误和持续缓冲均进入同一恢复流程。
  - Python 单元测试、Android 单测与 Debug APK 构建通过；APK 已通过 ADB 安装，实机跨越原先十余秒断流窗口后持续正常播放。

### 2026-07-08 19:58 - 发布 v1.2.10

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.10`，版本码升级到 `10210`。
  - 发布启动安装权限请求移除、直播手机触摸手势和播放器标题颜色优化。
  - 准备 release APK、`update.json` 和 GitHub Release 说明。

### 2026-07-08 19:44 - 直播手机触摸手势

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 直播播放界面新增手机触摸操作。
  - 单击屏幕显示左侧频道列表。
  - 双击左半屏切换上一个频道，双击右半屏切换下一个频道。

### 2026-07-08 19:35 - 取消启动安装权限请求

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 删除应用首次打开时主动请求“安装未知应用”权限的逻辑。
  - 保留点击更新下载和安装 APK 时的权限检查与引导。
  - 避免用户刚打开应用就被系统权限页打断。

### 2026-07-08 07:43 - 影院黑 + 活力绿 UI 风格

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 参考 Spotify 式沉浸暗色播放器风格，统一主题为近黑背景、深灰卡片和绿色功能焦点。
  - 首页、设置页、AI 找片按钮改为深色胶囊按钮，聚焦时变为绿色。
  - 海报卡片、历史卡片、AI 推荐卡片聚焦时增加深灰高亮和更明显的绿色边框。
  - 详情页选集、播放器提示、直播提示统一使用绿色作为主要状态信号。

### 2026-07-08 08:00 - 发布 v1.2.9

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.9`，版本码升级到 `10209`。
  - 将“影院黑 + 活力绿焦点”UI 风格整理为 v1.2.9 发布记录。
  - 准备 release APK、`update.json` 和 GitHub Release 说明。

### 2026-07-01 18:09 - 接入 Gitee OTA

- Branch doc: `devLog/release.md`
- Summary:
  - 新增 Gitee 仓库作为国内 OTA 清单入口。
  - 应用更新检测地址切换为 Gitee raw 的 `update.json`。
  - 根目录新增 `update.json`，后续随 `agent` 分支同步到 Gitee。

### 2026-07-01 18:03 - 撤回 S3 发布流程

- Branch doc: `devLog/release.md`
- Summary:
  - S3 存储上传不可用，当前不再维护 S3 发布脚本。
  - 删除 S3 发布脚本，README 恢复为 GitHub Release 上传 APK 和 `update.json` 的流程。
  - 后续可以考虑使用 Gitee 作为 OTA 清单和 APK 下载地址。

### 2026-07-01 10:40 - S3 发布流程

- Branch doc: `devLog/release.md`
- Summary:
  - 新增发布资产脚本，发版时同时准备 GitHub Release 和 S3 下载文件。
  - OTA 仍从 GitHub Release 获取 `update.json`，但 `apkUrl` 指向 S3，减少电视盒子下载 APK 的等待时间。
  - S3 凭据只从本机配置或环境变量读取，不写入仓库。

### 2026-07-01 09:36 - 发布 v1.2.8

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.8`，版本码升级到 `10208`。
  - 将自定义视频接口、手机播放手势和首页滚动体验整理为 v1.2.8 发布记录。
  - 准备 release APK 与 `update.json`，用于 GitHub Release 和 OTA 更新。

### 2026-07-01 09:11 - 手机双击暂停修正

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 手机播放页双击区域从左右两段改为左/中/右三段。
  - 双击左侧快退 10 秒，中间播放/暂停，右侧快进 10 秒。
  - 保留单击显示/隐藏控制栏和左右滑动拖动进度。

### 2026-07-01 09:02 - 自定义视频接口配置

- Branch doc: `devLog/settings.md`
- Summary:
  - 设置页“视频接口”保留内置线路不变，并支持扫码添加 MacCms 自定义接口。
  - 手机页面填写接口名称和 MacCms 地址后，电视端自动保存并追加到线路列表。
  - 新增接口会作为当前首页资源使用，首页、搜索、详情和 AI 找片都会走同一套线路选择。

### 2026-07-01 08:23 - 手机播放手势完善

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 手机播放页支持单击屏幕显示或隐藏底部控制栏。
  - 双击屏幕左半区快退 10 秒，双击右半区快进 10 秒。
  - 左右滑动屏幕按影片时长拖动进度，并显示半透明进度提示。
  - 保留长按屏幕临时 2 倍速播放，松手后恢复原倍速。

### 2026-06-30 21:57 - 手机播放与首页滚动交互

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 手机播放页支持长按画面临时 2 倍速播放，松手后恢复原倍速。
  - 首页影片网格向下滑动后隐藏 `TVBox` 标题和影视分类。
  - 首页影片网格回到顶部后恢复标题和影视分类。

### 2026-06-28 20:56 - 发布 v1.2.7

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.7`，版本码升级到 `10207`。
  - 将设置页大模型配置、手机扫码填写模型/API Key、设置页焦点样式归档为正式版本。
  - 准备 release APK 与 `update.json`，用于 GitHub Release 和 OTA 更新。

### 2026-06-28 19:10 - AI 手机扫码配置

- Branch doc: `devLog/settings.md`
- Summary:
  - 模型名称和 API Key 不再作为电视端输入框展示，改为可聚焦按钮。
  - 点击模型或 API Key 按钮后，电视弹出二维码和局域网地址。
  - 手机扫码打开本地配置页，填写模型名称和 API Key 后自动同步到电视设置。

### 2026-06-28 18:49 - 设置页大模型配置

- Branch doc: `devLog/settings.md`
- Summary:
  - 设置页新增大模型配置区，支持 Agnes、DeepSeek、SiliconFlow、Qwen。
  - 支持配置模型名称和 API Key；API 地址不在设置页展示。
  - AI 找片仅在用户填写 API Key 后使用设置页配置，否则继续使用 APK 内置 AI 配置。
  - 设置页主要按钮统一为空底描边、聚焦绿色填充的电视焦点样式。

### 2026-06-28 17:35 - 覆盖发布 v1.2.6

- Branch doc: `devLog/release.md`
- Summary:
  - 用户要求本次更新仍作为 `v1.2.6` 发布，不新增版本号。
  - 重新构建 release APK，并同步 `README.md` 的 `update.json` 示例 SHA-256 与大小。
  - 后续通过覆盖 GitHub Release 的 `TVBox-v1.2.6.apk` 和 `update.json` 完成同版本发布。

### 2026-06-28 17:22 - 设置首页资源与 AI 按钮焦点优化

- Branch docs: `devLog/settings.md`, `devLog/ai-recommend-focus.md`
- Summary:
  - 设置页新增“首页资源 / 首页渲染数据”下拉选择，可在量子、如意、360 等资源站之间切换首页默认数据。
  - 首页数据源选择会保存到本地设置，重启后继续使用上次选择。
  - AI 找片页顶部按钮和快捷推荐词按钮改为电视焦点样式：未选中为空底描边，选中时绿色填充并显示白色高亮边框。

### 2026-06-28 17:01 - 发布 v1.2.6

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.6`，版本码升级到 `10206`。
  - 将 AI 找片、语音入口、快捷推荐词、换一批和语音权限修复整理为 v1.2.6 发布记录。
  - 准备 release APK 与 `update.json`，用于 GitHub Release 和 OTA 更新。

### 2026-06-28 16:40 - AI 语音识别空结果修复

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - ADB 日志显示系统把 `RECOGNIZE_SPEECH` 交给小米语音 Activity，但该 Activity 很快返回空结果。
  - AI 找片语音入口改为应用内 `SpeechRecognizer`，减少对外部语音页面结果返回的依赖。
  - 新增麦克风权限声明和运行时授权；识别时显示“正在听”状态，失败时显示明确错误。

### 2026-06-28 16:26 - AI 找片交互优化

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - AI 找片页进入后默认聚焦“语音找片”，减少电视遥控器操作步数。
  - 新增快捷推荐词，用户可直接选择常见找片需求并自动提交。
  - 新增“换一批”，会把当前推荐片名作为排除名单重新请求模型。
  - 语音取消、未识别到内容或设备不支持时，在 AI 找片页面给出提示。

### 2026-06-27 20:19 - AI 推荐延迟资源匹配

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - AI 推荐页不再生成结果后立即逐条搜索资源站，改为先展示模型 JSON 内容。
  - 用户点击推荐卡片时才搜索当前影视数据源；无资源时停留在 AI 找片页提示“暂无该视频资源”。
  - 从 AI 推荐进入详情页后，遥控器返回会回到 AI 找片页。
  - 首页顶部入口移除“刷新(1)”，快捷键调整为历史(1)、搜索(2)、AI找片(3)、直播(4)、设置(5)。

### 2026-06-27 19:05 - AI 推荐卡片尺寸调整

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - AI 推荐页卡片宽度从 `260.dp` 调整为与首页一致的 `148.dp`。
  - 电视横屏下推荐页从偏大的两列卡片恢复为更接近首页的多列展示。

### 2026-06-26 22:08 - AI 找片实验入口

- Branch doc: `devLog/ai-recommend.md`
- Summary:
  - 首页新增“AI找片(6)”入口，支持文字输入和系统语音输入。
  - 新增 Agnes Chat Completions 接入，按“角色 + 任务 + 上下文 + 要求 + 输出格式”组织提示词。
  - AI 返回推荐 JSON 后，应用会用 `searchKeyword` 搜索当前影视数据源并生成可点击推荐卡片。
  - API Key 通过本地 `TVBOX_AI_API_KEY` 配置注入，不写入仓库。

### 2026-06-25 08:22 - 发布 v1.2.5

- Branch doc: `devLog/release.md`
- Summary:
  - 应用版本升级到 `1.2.5`，版本码升级到 `10205`。
  - 将播放管家阶段性能力、统计维护和 OTA 权限前置整理为 v1.2.5 发布记录。
  - 准备 release APK 与 `update.json`，用于 GitHub Release 和 OTA 更新。

### 2026-06-25 08:07 - OTA 安装权限前置

- Branch doc: `devLog/ota-update.md`
- Summary:
  - 首次启动应用时引导一次“安装未知应用”权限，用户可拒绝。
  - 检测到新版本后，点击更新会先获取安装权限，允许后再继续下载。
  - 已下载 APK 安装前仍保留权限检查，允许后继续调起系统安装器。

### 2026-06-24 19:24 - 播放管家统计维护

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 设置页新增“清空统计”按钮和确认弹窗。
  - 线路健康记录读取、记录成功、记录失败/卡顿时会被动清理 30 天前数据。
  - 线路健康记录继续保留最多 300 条，避免长期堆积。

### 2026-06-24 18:57 - 播放管家 seek 误判修复

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 手动快进/快退或拖动进度后进入 seek cooling。
  - seek 后直到下一次 READY 前不触发 5 秒缓冲换源，也不计入频繁/累计卡顿。
  - 增加 Media3 `DISCONTINUITY_REASON_SEEK` 监听，覆盖手机进度条拖动。

### 2026-06-24 09:12 - 播放管家第五阶段

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 线路健康记录新增成功、失败、卡顿次数统计。
  - 新增播放尝试去重，避免同一次播放反复进入 READY 导致成功次数虚高。
  - 设置页展示整体线路质量统计；详情页不新增次数展示。
  - 播放管家择线评分轻度参考长期成功/失败/卡顿表现。

### 2026-06-24 08:53 - 播放管家第四阶段

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 新增 `PlaybackBufferMonitor`，把卡顿识别从播放器 UI 中抽离为可测试规则。
  - 连续缓冲超过 5 秒、60 秒内频繁短缓冲、60 秒内累计缓冲过久都会记为 `SlowBuffer`。
  - 首屏短加载、快进快退后的短暂缓冲、暂停状态不会被误判为线路不稳定。

### 2026-06-19 18:42 - 播放管家第三阶段

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 新增播放前智能择线：进入播放器前根据线路成功、失败、缓冲记录计算更稳定的线路。
  - 详情页“推荐”标签复用播放管家评分，推荐显示和实际播放选择保持一致。
  - 自动换线关闭时继续尊重用户原始选择，不做播放前自动改线。

### 2026-06-19 18:18 - 播放管家第二阶段

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 设置页新增“播放管家自动换线”开关，默认开启。
  - 播放器新增“手动换线”按钮，用户可主动切换同集下一条线路。
  - 详情页播放线路显示“推荐 / 近期失败 / 较慢”状态。
  - 自动换线关闭时，播放失败只提示，不再自动切换。

### 2026-06-19 10:13 - 播放管家第一阶段

- Branch doc: `devLog/playback-agent.md`
- Summary:
  - 新增规则型播放管家 Agent 底座。
  - 播放失败或缓冲超过 15 秒时，自动记录线路健康状态并切换到同一集的下一条可用线路。
  - 播放成功后记录成功状态，避免线路被长期误判为不可用。
  - 增加播放管家提示文案和单元测试。

## Navigation

- Playback Agent: `devLog/playback-agent.md`
- AI Recommend: `devLog/ai-recommend.md`
- AI Recommend Focus: `devLog/ai-recommend-focus.md`
- Settings: `devLog/settings.md`
- OTA Update: `devLog/ota-update.md`
- Release: `devLog/release.md`
- Home / Player UI: `devLog/home-player-ui.md`
- Platform Live: `devLog/platform-live.md`
- Video Source Addresses: `devLog/video-source-addresses.md`
- Multi-source Loading: `devLog/multi-source-loading.md`

### 2026-08-03 06:44 - 首页方案归档、图标导航与主题切换

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 将三套首页切换原型归档到 `docs/design/tvbox-ui-directions.html`，补充第一套方案和遥控器快捷键说明。
  - 首页左侧导航改为图标形式；移除首页顶部重复 TV 标识和设置入口，仅保留搜索、历史。
  - 新增“默认主题 / 影院主题”持久化切换，默认主题沿用原有 Material 风格，影院主题使用影院色板。
  - 保留首页数字键 `1`–`6` 快捷键，并完成 `emulator-5554` 安装截图验证。

### 2026-08-16 19:57 - Media3 原生播放器控制

- Branch doc: `devLog/home-player-ui.md`
- Summary:
  - 移除 TVBox 自定义播放器操作栏，播放/暂停、进度、上/下一集、设置和倍速均由 Media3 `PlayerView` 原生控制器提供。
  - 当前播放源的全部剧集改为 Media3 播放列表；原生上/下一集切换后会同步详情页选集焦点、历史记录和播放管家状态。
  - 保留手机手势、数字 `1/3` 切集、播放管家自动换线与半透明状态提示；控制器可见时原生控件优先接收触摸。
