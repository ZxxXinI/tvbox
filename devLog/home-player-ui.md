# Home / Player UI - 2026-06-30

## 2026-12-26 11:55 - 详情页操作按钮统一焦点样式

- DetailScreen.kt：默认/影院主题宽屏右上角的「立即播放」「展开全文」「返回」统一复用 SettingsActionButton，常态深色、聚焦时绿色，保留禁用、文字溢出判断、触屏布局与返回行为。
- ImmersiveDetail.kt：沉浸主题详情页的播放/继续观看主按钮不再常亮，和其余两个操作共享同一焦点样式。全量单测和 Release 关键 Lint 通过，未做设备视觉复测。

## 2026-12-26 11:18 - 历史页右上角按钮改为焦点高亮

- `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`：历史页标题栏的「清空历史」与「返回」复用 `SettingsActionButton`。未聚焦使用深色底，聚焦才以绿色区分；空历史禁用清空、清空二次确认及返回焦点维持原行为。
- `:app:compileDebugKotlin` 通过；未安装、未打包、未发布。

## 2026-12-26 11:05 - 搜索双标签与首页入口统一

- `SearchWorkspace.kt`、`SearchScreen.kt`、`TvSearchLayout.kt`、`SearchIconButton.kt`：增加统一搜索页与「片名搜索 / AI 推荐」标签。保留 TV 的等宽首排、遥控器键盘、纯文字联想、海报结果、扫码和触屏输入；上键可回标签，标签确认/下键可进内容。
- `MainActivity.kt`、`TvBoxApp.kt`、`DefaultHome.kt`、`ImmersiveHome.kt`、`components/Common.kt`：三种主题不再单独展示 AI 入口。首页遥控 2、3 保留直达，搜索内非文字编辑时可按数字切换；绿色数字遵循全局提示设置，其他快捷键不重排。
- 两种模式单独保存输入、结果及列表/卡片状态，详情返回原标签并按现有焦点恢复机制定位。当前未进行真机交互验收，未生成 APK。

## 2026-12-26 10:32 - 搜索工具栏图标与尺寸统一

- `SearchIconButton.kt`、`TvSearchLayout.kt`：扫码及搜索改为二维码、放大镜图标；电视键盘首排五个按钮等宽、等高，图标居中对齐，保留遥控器原导航及绿色菜单键提示开关。图标保留无障碍文字标签。
- `SearchScreen.kt`：触屏的关键词框两侧使用等尺寸图标按钮，返回放在标题栏；AI 推荐的扫码入口、片名联想和检索逻辑不变。
- Debug/Release Kotlin 编译、238 项全量单测及 Release 关键 Lint 通过；未上设备做界面验证。

## 2026-12-26 09:48 - 默认与影院主题详情页统一滚动

- `DetailScreen.kt`：将简介和线路放到选集的同一个纵向懒加载网格，移除固定高度的简介滚动区与独立选集视口。宽屏保留原操作区，窄屏将播放、展开和返回放到下面。完整简介弹窗、线路横向滚动和沉浸主题行为保持不变。
- 初次进入时聚焦顶部操作；从播放返回时恢复当前集，切换线路时不主动把焦点从标签拉走。当前仅检查编译、233 项单元测试和 `lintVitalRelease`，未进行遥控器或触屏真机验证。
- 同版本号签名测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.1-unified-detail-scroll-test-release.apk`，5806736 字节，SHA-256 `6ebef5e83b1f9aecd59503dfd7cf262b87838f2677c21afc8a6f5595ca79b714`；已校验正式签名和 16 KB 对齐，未提交、未安装、未发布。

## 2026-12-25 21:38 - 片名联想恢复纯文字候选

- `SearchScreen.kt`、`TvSearchLayout.kt` 移除候选缩略图组件；`TitleSuggestionRepository.kt`、`TvBoxViewModel.kt` 恢复只处理片名的模型，不再解析或加载联想封面。搜索结果继续使用原有海报卡片。
- 保留点击候选后回填并发起一次正式搜索。单测覆盖忽略封面/链接字段及点击即搜；同步更新片名联想接入文档。
- 全量 234 项单元测试、关键 Lint、Release 构建、签名与 16 KB 对齐校验通过，未安装或发布。测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-text-only-suggestions-test-release.apk`（10500），5790352 字节，SHA-256 `0228b8804244b0134b9ef8f06c95abb305a343881ea744e6c2fb063f69462f43`。

## 2026-12-25 21:26 - 片名联想增加封面与点击即搜

- `TitleSuggestionRepository.kt`：在片名之外读取可选 `picture_url`，仅允许爱奇艺图片 CDN 的标准 HTTP(S) 地址并统一使用 HTTPS，不采纳播放链接。抽查真实候选确认有图和无图均存在，并验证一张电视剧封面可用 HTTPS 获取（HTTP 200，JPEG）。
- `SearchScreen.kt`、`TvSearchLayout.kt`：电视与触屏候选均在片名左侧展示小封面，缺图时仍可正常使用候选。正式搜索结果的海报和逻辑不变。
- `TvBoxViewModel.kt`：选择当前候选时回填并调用既有正式搜索，取消旧联想，不额外请求新一轮联想；被清除的候选不能重复提交。同步更新 `docs/爱奇艺片名联想接入说明.md`。
- `TitleSuggestionRepositoryTest.kt`、`TvBoxBrowseRecoveryTest.kt`：覆盖封面域名校验、缺图回退、点击后只提交一次正式搜索。234 项单测通过，关键 Lint、签名及 16 KB 对齐校验通过。未安装或发布。
- 测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-title-suggestion-covers-test-release.apk`（10500），5,790,352 字节，SHA-256 `26e28fdbc3aec8a7e6f1153e5fd57acd427a6c1091ccd2d322780b3bdd0c2e72`。

## 2026-12-25 21:15 - 电视搜索双栏与遥控器键盘

- `SearchScreen.kt`、`TvSearchLayout.kt`：电视模式宽屏增加左侧关键词、扫码输入、光标左移、光标右移、退格、搜索及 A–Z、0–9 键盘。绿色焦点与实际文字光标相互独立。右侧放置片名联想和搜索结果，跨栏可通过遥控器方向键进入和返回。片名联想选中后只回填并聚焦搜索；手机版及小窗口复用原触屏搜索。搜索、扫码提交与影视源逻辑不变。
- `SearchTextEditing.kt`、`SearchTextEditingTest.kt`：为光标移动、插入和逐字符删除提供独立逻辑，覆盖中文、补充字符、输入首尾和选中范围。
- 233 项单元测试、`lintVitalRelease`、Release 构建、签名和 16 KB 对齐校验通过；未安装到设备验证遥控器实机操作。
- 本地签名测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-tv-search-keyboard-test-release.apk`（10500），5,790,352 字节，SHA-256 `78dd93168b68b8258f76b19412d91c1ae9ad1ba78f405a978748143bce0b92ee`。未发布。

## 2026-12-25 17:59 - 影视源管理入口、扫码提示与长集名

- `SettingsScreen.kt`、`VideoSourceManager.kt`、`TvBoxApp.kt`：移除设置分组中的独立添加项，在「管理自定义影视源」内提供「添加影视源」。复用原扫码表单，关闭二维码后返回源管理，新打开管理页时聚焦添加入口。
- `PhoneSearchDialog.kt`：搜索及 AI 推荐共用的按钮和弹窗标题简化为「扫码输入」；菜单键角标读取与其他页面一致的快捷键提示开关，遥控器实际按键行为不变。
- `PlayerSettingsSidebar.kt`、`PlaybackSettingsRow.kt`：播放设置首页把当前集名独立放在「选集」下面并可换行。在选集列表按当前字体和可用宽度决定跨列，短集名继续双列，长集名独占整行并换行；保持当前集定位，原有切集逻辑不变。
- `:app:testDebugUnitTest` 通过，225 项单元测试通过。未做设备界面验收，未生成 APK。

## 2026-12-25 17:37 - 搜索页片名联想

- `TitleSuggestionRepository.kt`：接入爱奇艺在线搜索建议，仅发送当前编辑的词，不发送影视源配置、观看历史或账号信息。不跟随重定向，2 秒超时，限制响应大小，仅展示去重后的最多 5 条片名。不使用接口返回的链接、海报或播放信息。
- `SearchScreen.kt`：按确认稿在影片名称框下方对齐显示横向候选；下键进入，上键回到搜索框，选择只回填并聚焦「搜索」。候选未返回时不占位，扫码及原有结果列表保持原行为。
- `TvBoxViewModel.kt`：输入停顿 300 毫秒才发请求；输入变化、手动搜索、扫码、暂停页面或离开时取消旧联想。正式影视搜索、选源和播放逻辑不变。
- 单元测试 225 项全部通过，新增防抖、旧请求取消、回填后不自动搜索、接口异常回退和返回值筛选覆盖。当前网络直连接口，输入 `A` 返回《爱情公寓》等，输入 `AGZZ` 首条为《阿甘正传》。未安装到设备验收。
- 签名 Release、关键 Lint、证书比对和 16 KB 对齐通过。测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.0-title-suggestions-test-release.apk`（10500），5,757,584 字节，SHA-256 `ee6a1fdf254b175699ef495d1eec775a4bc22e4564f01b1d8ef50b0117e102b4`。

## 2026-12-25 16:06 - 默认影视源开关与自定义源删除

- `AppSettings.kt`、`AppSettingsRepository.kt` 保存默认影视源开关；旧安装缺省开启。`MovieRepository.kt` 统一输出启用的接口列表，关闭后首页、测速、搜索和续播不再调用默认影视接口。
- `SettingsScreen.kt`、`VideoSourceManager.kt` 新增「使用默认影视源」和「管理自定义影视源」；删除需二次确认，默认聚焦取消，删除后定位到相邻条目或返回。保留现有扫码添加入口，电视直播源设置不变。
- `TvBoxViewModel.kt`、`TvBoxApp.kt`、`ImmersiveHome.kt` 更新选源、首页状态及焦点相关的加载时机。关闭默认源时暂停同步并临时隐藏豆瓣热播，保留用户原偏好。删除当前源后选用剩余接口；无源时显示添加或开启提示，并保留观看历史。
- 16:05 首轮回归发现过早提交搜索时可能被忽略。将请求改为等本地设置读完后再执行，避免误查被禁用的默认源，同时保留首次查询。
- `:app:testDebugUnitTest`：221 项全部通过。新增仅使用自定义源的搜索与续播测试、删除当前和最后一个接口以及重启还原测试。未做设备 UI 验收。

## 2026-12-22 18:15 - 影视浏览缓存与首页首屏落盘

- `MovieRepository.kt` 延长已缓存的分类、片单、搜索结果和详情。成功记录写入时生成一次过期时间，读取时沿用该时间。空结果只在内存短留 5 分钟，测速实时请求，搜索主动重试重新请求各来源。详情资料超过原有 30 分钟的播放地址时效时先展示资料，再更新线路，继续观看仍查询当时可用的地址。
- 新增 `HomePageCache.kt`，由 `MainActivity.kt` 注入。按来源 ID、接口地址和分区缓存首屏，最多保留 32 条记录。`Models.kt` 将卡片数据接入现有的序列化。落盘内容剥离播放线路；过期记录在后续写入时淘汰。
- `HomeCatalog.kt`、`TvBoxViewModel.kt`、`ImmersiveHome.kt` 读取本机快照后显示内容，再请求当前数据源。请求失败时保留可用快照，源配置更新后使用新键隔离。首页未刷新完成时不从快照直接翻页。
- `MovieRepositoryTest.kt`、`TvBoxBrowseRecoveryTest.kt` 验证随机期限、换源隔离、冷启动和刷新失败、详情重新请求线路。219 项单元测试通过。`emulator-5554` 使用隔离包和可暂停的请求验证沉浸与默认主题，均先显示上一版首屏，再换为网络新数据。结果保存在 `app/build/outputs/home-cache-qa/results.txt`。

## 2026-12-22 17:26 - 沉浸主题轮播操作与详情首按钮

- `ImmersiveHome.kt`、`ImmersiveThemeScreens.kt` 将静置间隔改为 10 秒。处理遥控器左右键时同步移动推荐卡焦点和背景，手动浏览或聚焦「查看详情」时停止轮播，离开操作后重新计时。
- `ImmersiveDetail.kt` 有未看完的记录时以「继续观看」或「继续第 xx 集」作为主按钮，沿用历史续播及自动选线；无记录时显示「立即播放」。线路和选集继续作为独立的播放入口。
- `emulator-5554` 隔离包验证静置轮播、左右选片和停在「查看详情」各 11 秒不切换、确认进入当前影片；详情页命中第 3 集清单和原 12 秒位置附近的 HLS 分片。215 项 Android 单测通过。
- `app/build/outputs/immersive-next-design/` 保留量子源《我拿什么奉献给你》同一张 270×405 海报的两种背景布局，另附分类片单右上角入口和右侧筛选面板预览。这两项仍为设计稿。

## 2026-12-22 10:26 - PR #16 观看记录删除操作整合

- 将 PR #16 的菜单键、长按确认键、默认取消焦点和确认键松手保护复用于历史及默认、影院、沉浸主题的继续观看卡片。弹窗只显示影片名与删除确认问题；清空历史沿用同一确认样式。
- `Common.kt`、`DefaultHome.kt`、`ImmersiveThemeScreens.kt` 统一按键处理和确认对话框；`TvBoxApp.kt`、`ImmersiveHome.kt`、`ReturnFocus.kt` 恢复取消后的原卡片、删除后的相邻卡片及空列表入口。`MainActivity.kt` 让沉浸主题继续观看卡片优先接收菜单键，其他区域仍可用菜单键展开导航。保留本地历史写入锁和已有历史标识。
- 模拟器 emulator-5554 使用独立验收包及真实量子影视封面、示例进度，验证历史页长按、菜单键、取消和删除、删空后返回按钮焦点；默认、影院、沉浸首页删除后焦点落在下一条。沉浸首页推荐区菜单键仍展开导航。209 项单元测试通过。
- PR #16 按用户要求精简文案后合并到 GitHub；Gitee main 同步相同树。现有仅本地提交的沉浸主题及继续观看整合随本地 main 合并提交保留。

## 2026-12-20 19:22 - 沉浸主题首页更多入口与分类片单

- `ImmersiveHome.kt`、`ImmersiveThemeScreens.kt` 根据当前源的分类生成剧集、电影、动漫和综艺预览，各区使用可聚焦的「更多」卡片。首页移除底部功能菜单，保留遥控器菜单键，触屏可长按首页大图打开菜单。
- `ImmersiveCatalogScreen.kt`、`HomeCatalogFilterRows.kt` 为不同分区复用现有筛选组件。接近列表底部自动追加数据，失败时可重试，片单不显示页码。
- `TvBoxViewModel.kt`、`TvBoxApp.kt` 接通分类页导航及独立加载状态。从首页带入选中的子分类，回到首页恢复「更多」焦点。从影片详情返回分类页保留筛选、滚动位置与海报焦点。筛选变化时取消旧请求，追加数据按来源及影片 ID 去重。
- 在 `emulator-5554` 用量子真实片单确认电影、动漫和综艺入口，动作片连滚时观察到 54 个不同片名。验证从详情返回后确认键可重开同一影片，从分类页返回后确认键可重开原分类页。遥控器菜单键及长按首页大图均可打开功能菜单。截图和输出见 `app/build/outputs/immersive-catalog-qa/`。
- 209 项单元测试、关键 Release Lint、证书及 16 KB 对齐通过。签名测试包为 `TVBox-v1.4.8-immersive-more-catalog-test-release.apk`，版本码 10408，大小 5,692,048 字节，SHA-256 `7fbc57beace2240048c5f7ba1494b2f5307aa18017bb5127736e2f2294ff05a1`。[主日志](README.md)

## 2026-12-20 17:47 - 沉浸主题全屏背景和详情同页滚动

- `ImmersiveThemeScreens.kt` 和 `ImmersiveHome.kt` 统一首屏和片单区的底色、筛选标签、继续观看卡片和焦点样式。根据用户最后的要求，首页和详情背景按屏幕比例等比裁切铺满整个窗口，使用深色渐变保持文字对比度。原图分辨率限制放大后的清晰度。
- `ImmersiveDetail.kt` 和 `DetailScreen.kt` 将标题、简介、播放线路和全部集数放进同一个滚动网格。背景随网格头部移动，滑到最底部可完整看到最后一排。经典详情继续使用原有选集布局。
- 在 `emulator-5554`（Android 9，1600×900）用独立验收包和量子线上接口验证。观察到首页五张真实电影卡自动轮换、遥控器可下移到深色剧集区。《我拿什么奉献给你》使用触摸滑动可完整看到第 1–42 集，遥控器方向键也可到最后一排，返回可回到首页剧集区。验收范围为页面显示与交互。截图与输出保存在 `app/build/outputs/immersive-real-data/`。
- 209 项单元测试、关键 Release Lint、签名和 16 KB ZIP 对齐通过。签名包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.8-immersive-fullscreen-test-release.apk`，版本为 1.4.8（10408），大小 5,675,664 字节，SHA-256 为 `6ac9eec97beabe70bbdbcf11f83cc53a69834828db3bb8adb2a0b2e75ac152a8`。[主日志](README.md)

## 2026-12-20 17:12 - 沉浸主题首页与影视详情页

- `AppSettings.kt`、`SettingsScreen.kt` 与 `TvBoxApp.kt` 增加「沉浸主题」及首页入口，沿用现有主题设置存储。
- `ImmersiveHome.kt`、`ImmersiveThemeScreens.kt` 使用当前源的电影分类生成最多五张推荐卡，前台停留在首屏时每 5 秒换一部。点推荐卡打开对应片子的详情。继续观看仅显示集数和百分比，未知时长显示已观看时间。热门剧集和高清电影各自加载与切换分类，豆瓣热播关闭后剧集区读取当前影视源。
- `MainActivity.kt` 与 `TvBoxViewModel.kt` 接通沉浸首页菜单键和数字快捷键。点击海报后按稳定标识恢复首页的滚动与焦点，功能菜单也可从列表底部打开。
- `ImmersiveDetail.kt` 使用顶部约三分之二的大图与渐变。`DetailScreen.kt` 共享完整简介、播放线路与选集网格，保持线路补充、选集与现有播放入口。没有横版剧照时使用源提供的海报裁切。
- 主工程 Debug 构建及 209 项单元测试通过。在 `emulator-5554`（Android 9）以独立包验证五张推荐卡、5 秒切换、详情跳转、遥控器下移及菜单键、继续观看百分比、两个片单的独立分类与数字 `6` 进入设置。测试使用受控数据，线上源和片源播放未纳入本次验证。临时接口已停止，独立包仍保留。 [主日志](README.md)

## 2026-12-13 11:55 - 35sp 播放时钟与全宽进度线

- `PlaybackOverlays.kt` 将北京时间设为 35sp。进度条用矩形绘制，灰色轨道和绿色已播放部分在屏幕边缘齐平。
- `PlayerScreen.kt` 将收起操作栏时的进度线直接对齐至全屏播放器底边，左右从屏幕边缘开始和结束。
- 209 项单元测试、签名 Release 构建、关键 Lint、正式版证书比对及 16 KB 对齐通过。
- 测试包为 `TVBox-v1.4.7-full-width-progress-test-release.apk`，版本 1.4.7（10407），大小 5,626,512 字节，SHA-256 为 `185da8e771087c010c5ba47be161713b624ac90153a83d65e5306e3eedb40ee1`。 [主日志](README.md)

## 2026-12-13 11:33 - 点播叠层尺寸与首页豆瓣热播开关

- `PlaybackOverlays.kt` 将北京时间的字号在当前主题基础上加 2sp。`PlayerScreen.kt` 将收起操作栏后的进度细线贴在播放器底边。
- `SettingsScreen.kt` 在「设置 → 视频接口」增加默认开启的「豆瓣热播」。`AppSettings.kt`、`AppSettingsRepository.kt` 和 `TvBoxViewModel.kt` 保存开关。关闭时取消豆瓣请求，已选热播时恢复当前影视源的未筛选列表。
- `TvBoxApp.kt` 的两种主题共用首页分类行。关闭豆瓣热播时，首项显示「全部」。继续选择其他分类时沿用原筛选逻辑。
- `TvBoxBrowseRecoveryTest.kt` 验证关闭时取消在途请求、重启后维持关闭，以及重新开启后恢复热播。209 项单元测试、签名 Release 构建、关键 Lint、正式版证书比对及 16 KB 对齐均通过。
- 测试包为 `TVBox-v1.4.7-playback-douban-test-release.apk`，版本 1.4.7（10407），大小 5,626,512 字节，SHA-256 为 `f28140db2d18f0c89a00575ae8c57459d0743299691c2db95b947ea981321097`。 [主日志](README.md)

## 2026-11-29 10:29 - 首页点播分类筛选

- `TvBoxApp.kt` 和 `HomeCatalogFilterRows.kt` 为默认主题和影院主题共用的首页添加动态筛选区。选中电影或连续剧后展开可用的「类型」「板块」「年份」行。各行可独立恢复为「全部」，热播隐藏筛选区。
- `HomeCatalogFilters.kt`、`Models.kt` 和 `MacCmsDtos.kt` 使用源的原生子分类及片单元数据整理选项。电影类型使用源的子分类，剧集板块使用其原有地区分类。地区别名如「香港」「中国香港」归到统一显示项。
- `MacCmsApi.kt` 和 `MovieRepository.kt` 将已选条件发送到验证过的接口，按条件区分缓存。返回数据与条件不符时提示重试。实测量子、电影天堂、暴风、非凡的电影三条件组合及第二页均有效；电影天堂和非凡的剧集类型参数已组合验证。
- `TvBoxViewModel.kt` 在影片重新加载及翻页时维持筛选；切换一级分类、热播或影视源时清除上一组条件。「类型」「板块」「年份」随当前接口实际能力显示。
- `MovieRepositoryTest.kt`、`TvBoxBrowseRecoveryTest.kt` 覆盖组合请求、缓存隔离、翻页、筛选结果验证及一级分类切换。
- 全量 162 项单元测试、签名 Release 构建和关键 Lint 通过。APK 的证书与正式版一致，ZIP 对齐通过。版本为 v1.4.3（10403），文件为 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.3-home-filters-test-release.apk`，SHA-256 为 `19b1bee89185f8a0ccc7daa375e06cf1a826ead828e5f2828123241ea7fd2c07`。实机遥控器焦点待验收。
- [返回主日志](README.md)

## 2026-11-28 08:59 - 详情页选集对齐与播放快捷键样式

- 用户反馈详情页短集名靠左，长标题在单行按钮内被截断；同时要求长短按钮等宽等高，并统一播放页快捷键数字样式。
- `DetailScreen.kt` 按每条线路的标题和可用宽度统一计算列数，再以实际换行后的最大文字高度确定按钮高度。短标题保持原网格密度，长标题完整换行，所有标题居中。焦点使用绿色描边，按钮位置和尺寸保持对齐。
- `PlayerControls.kt` 显示「上一集 1」「下一集 3」。`DefaultHome.kt` 与播放操作栏复用 `components/Common.kt` 的小号绿色数字，禁用按钮用低亮度绿色。
- 使用受控 MacCMS 接口在 1600×900 设备上验证短集名七列、长标题居中换行以及方向键焦点移动。播放本地第 2 集时验证小号绿色数字，按 3 切至第 3 集，再按 1 回第 2 集。
- 155 项单元测试、Release 构建、关键 Lint、签名和 ZIP 对齐校验通过。测试包为 `app/build/outputs/tvbox-test-apks/TVBox-v1.4.2-episode-alignment-test.apk`，版本 v1.4.2（10402），5248167 字节，SHA-256 `71a1fb21a7fd478fb0b20db84f56d00ab434a3cb82cad9d66167dba7b09fba07`。
- 最终复验截图确认长标题和短日期的按钮等宽等高，焦点绿色描边与同排按钮对齐。截图位于 `app/build/episode-layout-validation/final-aligned-episodes.png` 与 `app/build/episode-layout-validation/player-episode-shortcuts.png`。
- [返回主日志](README.md)

## 2026-11-28 08:30 - 默认主题首页换用绿色设计稿

- `app/src/main/java/com/tvbox/app/ui/DefaultHome.kt` 实现新设计的品牌栏、数字快捷胶囊、分类、分区标题、续播及海报卡。使用实际数据源的封面、评分和更新信息。续播时间未知时显示已观看时间。
- `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt` 在默认主题首页应用新组件，按可用宽度和字号计算网格，宽屏正常字号最多六列，续播最多四张同屏。接入新增分区标题时同步调整遥控器返回焦点的列表下标。沿用现有数字快捷键、分类、续播和分页动作。
- `app/src/main/java/com/tvbox/app/ui/components/Common.kt` 提取豆瓣海报请求与进度格式供首页复用。搜索、历史页和影院主题继续使用各自的旧组件。
- 153 项单元测试和 Debug 构建通过。隔离包 `com.tvbox.app.homepreview` 在 `emulator-5554` 使用受控片单。确认 1600×900 画面显示六个数字入口、四张续播卡及六列影视卡，可横向浏览到第六条续播、按上键回顶部及数字 1 进入历史。影院主题仍显示侧栏与原卡片样式。
- 空历史时自动隐藏续播区。实机确认首行海报按上可回分类。顶栏滚动隐藏后重显的分支与在线豆瓣海报加载在本轮未单独复测。
- 验收截图位于 `app/build/default-home-validation/default-home-device.png`。其中素材为空封面，是用于验证布局和焦点的受控片单。 [返回主日志](README.md)

## 2026-10-13 11:37 - PR #5：搜索页重新进入时定位光标

### 文件修改、原因与目的

- `app/src/main/java/com/tvbox/app/ui/SearchScreen.kt`：合并贡献者 @lliyuu520 的修复，以 `TextFieldValue` 保存编辑状态；进入页面时使用关键词末尾选区，外部关键词变化时同步，本地编辑原样保留光标、选区和输入法组合状态。
- `devLog/README.md`、本日志：记录审查、授权合并、缺陷原因和发布边界。

### 缺陷记录

- 时间：2026-10-13 11:37。
- 表现：搜索关键词保存在 ViewModel，但页面重新组合时 String 输入框光标重建在开头，遥控器退格无法删除旧关键词。
- 修复：使用 `remember` 持有完整编辑值，初始化为 `TextRange(query.length)`；不保存旧光标到页面恢复状态。
- 临时方案：无，纳入 v1.3.13 正式修复。

### 审查与验证边界

- PR：[修复搜索框光标停在开头导致旧关键词无法删除](https://github.com/ZxxXinI/tvbox/pull/5)；贡献提交 `6dba950c3bd0d2794e1b1c92c42eecc3d64cbc55`；合并提交 `37bbbd04b05e3160473343eb2f1ce3eaa8285127`。
- 静态审查未发现阻止合并的问题，未改变搜索请求、结果滚动或卡片返回定位；PR 没有新增回归用例及 CI 检查结果。
- 构建与签名校验见 `devLog/release.md`；本轮不执行设备或功能测试，实机遥控器与输入法效果待用户验证。

### 导航

- 主日志：`devLog/README.md`；发布日志：`devLog/release.md`。

## 2026-09-30 08:27 - 所有播放页面保持亮屏

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: MacCms 电影和电视剧点播页未启用播放页面亮屏保护，系统自动锁屏仍会在观看过程中生效。
  - Purpose: 复用 `KeepScreenOnWhileVisible()`，让点播页与普通电视直播、平台直播保持一致；离开页面后恢复进入前的 `keepScreenOn` 状态。
- File path: `devLog/README.md`
  - Reason: 本次播放页亮屏修复需要进入主开发时间线。
  - Purpose: 记录修改范围并链接播放器分支日志。
- File path: `devLog/home-player-ui.md`
  - Reason: 本次修改属于点播播放器页面行为修复。
  - Purpose: 记录原因、实现方式和验证结果。

## Bug Record

- Time: 2026-09-30 08:27
- Symptoms: 使用 MacCms 接口观看电影或电视剧时，设备自动锁屏设置仍会生效并导致屏幕熄灭。
- Attempted fix: 在 `PlayerScreen` 进入组合时启用统一亮屏组件，并由组件在页面销毁时恢复原状态。
- Temporary solution: 无。

## Verification

- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`：passed，61 项测试通过，Lint 0 errors。
- 未执行设备功能测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-09-21 18:22 - 电视(4)手机页面兼容

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/LiveScreen.kt`
  - Reason: “电视(4)”普通电视直播页面沿用电视盒子布局，手机端频道面板固定在左侧且频道行不能直接点击。
  - Purpose: 手机竖屏使用底部频道面板，横屏使用自适应左侧面板；增加触摸选台、频道浏览保持和手机操作栏。
  - Purpose: 仅在普通电视直播页面临时放开手机方向，退出页面后恢复进入前的方向；电视设备继续保持横屏和原有遥控器事件处理。
- File path: `devLog/README.md`
  - Reason: 记录本次“电视(4)”页面适配并保持主时间线可导航。
  - Purpose: 登记本次修改的范围和验证结果。
- File path: `devLog/home-player-ui.md`
  - Reason: 本次修改属于普通电视直播页面 UI 和触摸交互。
  - Purpose: 记录实现边界、缺陷和验证结果。

## Bug Record

- Time: 2026-09-21 18:22
- Symptoms: 手机进入“电视(4)”时只能使用固定电视盒子布局，频道触摸选取和常用播放操作不够直接。
- Attempted fix: 在 `LiveScreen.kt` 内增加手机横竖屏布局、点击选台、触摸控制栏和页面级方向管理；保留电视端遥控器路径。
- Temporary solution: 无。

## Verification

- `.\\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`：passed。
- Lint：0 errors；未执行手机或电视设备功能测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-09-16 11:57 - Media3 控制器移除与遥控器快捷键恢复

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: Media3 原生控制器的子控件取得焦点后，TVBox 外层监听无法稳定收到数字键和菜单键；控制器可见时左右键也被交给了原生进度条。
  - Purpose: 设置 `useController=false`，让 `PlayerView` 只负责画面；禁止播放器及子控件获取焦点，由 Compose 根容器统一处理遥控器事件。
  - Purpose: 左右键每次移动 10 秒，按键重复事件以 150ms 最小间隔连续执行；数字 1/3、菜单和播放暂停键只在松开时执行一次。
  - Purpose: 菜单键恢复 `0.75x / 1x / 1.25x / 1.5x / 2x` 循环倍速，并用临时提示显示进度、切集、倍速及播放状态。

## Bug Record

- Time: 2026-09-16 11:57
- Symptoms: 更换为 Media3 原生控制器后，数字 1、数字 3 和菜单键不可用，左右键依赖原生进度条焦点。
- Attempted fix: 移除原生控制器及焦点样式代码，把遥控器处理移动到唯一可聚焦的播放页根节点，并区分 KeyDown 重复 seek 与 KeyUp 单次快捷操作。
- Temporary solution: 无。

## Verification

- `./gradlew.bat :app:compileDebugKotlin --console=plain --no-daemon`：passed。
- `./gradlew.bat :app:assembleRelease --console=plain --no-daemon`：passed。
- 按用户要求未启动应用或执行播放功能测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-09-15 21:38 - 播放器与搜索页遥控器焦点增强

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: Media3 原生播放、切集和设置按钮聚焦时仅有弱反馈，进度条小圆点也不易判断是否选中。
  - Purpose: 为原生控制按钮增加绿色底色、白色描边、图标反色和放大动画；为进度条增加聚焦背景、白色小圆点和纵向放大，并将遥控器步长固定为 10 秒以支持长按连续 seek。
- File path: `app/src/main/java/com/tvbox/app/ui/SearchScreen.kt`
  - Reason: 搜索按钮在遥控器聚焦时与未聚焦状态接近。
  - Purpose: 为搜索与返回按钮增加绿色选中色、白色焦点环、放大、阴影和粗体文字。

## Bug Record

- Time: 2026-09-15 21:38
- Symptoms: 播放器控制按钮、进度条圆点和搜索按钮的遥控器选中状态不够明显；进度条快进步长不固定。
- Attempted fix: 保留 Media3 原生控制器，在运行时为原生控件增加电视焦点状态，并调用 `DefaultTimeBar.setKeyTimeIncrement(10000)` 固定方向键步长。
- Temporary solution: 无。

## Verification

- `./gradlew.bat :app:assembleRelease --console=plain --no-daemon`：passed。
- 按用户要求未启动应用，也未执行界面和播放功能测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-08-16 20:52 - 播放器智能横竖屏比例适配

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 电影、电视剧与短剧的视频实际比例不同，手机端需要针对竖屏短剧自动适配。
  - Purpose: 监听 Media3 `VideoSize`，按真实比例区分横屏和竖屏；`PlayerView` 固定使用 `FIT` 完整显示。非电视设备播放竖屏流时自动转为竖屏，横屏流保持横屏；电视设备维持横向并使用黑边显示竖屏流；退出播放器恢复横屏。

- File path: `devLog/README.md`
  - Reason: 用户要求每次代码修改后记录开发内容。
  - Purpose: 在项目主时间线登记本次播放器比例适配。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于播放器显示与移动端交互调整。
  - Purpose: 保存实现原因、边界和验证结果。

## Bug Record

- Time: 2026-08-16 20:41
- Symptoms: `testDebugUnitTest` 的两项内容过滤测试失败。
- Attempted fix: 已定位为当前 `ContentFilter` 将屏蔽关键词改为 `x` 后，与测试期望的“伦理、电影解说”过滤规则不一致。
- Temporary solution: 此改动在本次任务前已由用户保留并提交，不擅自恢复；比例适配代码已通过 Kotlin 编译与 APK 构建。

## Verification

- `./gradlew.bat assembleDebug --console=plain --offline --no-daemon`：passed。
- `./gradlew.bat assembleRelease --console=plain --offline --no-daemon`：passed。
- `./gradlew.bat testDebugUnitTest assembleDebug --console=plain --offline --no-daemon`：比例适配编译通过；两项既有内容过滤测试失败，原因见上方缺陷记录。
- ADB `emulator-5554`：正式签名 APK 覆盖安装成功；横屏电视剧实播，系统配置保持 `land`，画面按比例完整显示且无拉伸或裁切。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-08-16 20:29 - 手机播放亮度与音量手势

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 手机端需要常见播放器的单手亮度和音量调节能力。
  - Purpose: 左半屏纵向滑动调节当前播放页窗口亮度，右半屏纵向滑动调节 `STREAM_MUSIC` 音量；上滑增加、下滑减少，并显示亮度百分比或音量级别。横向手势、单击、双击和长按维持原有行为，Media3 原生控件触摸优先。

- File path: `devLog/README.md`
  - Reason: 用户要求每次代码修改后记录开发内容。
  - Purpose: 在项目主时间线登记本次手机端播放器手势增强。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于播放器交互调整。
  - Purpose: 保存实现原因、涉及文件和验证结果。

## Bug Record

- Time: 2026-08-16 20:25
- Symptoms: 首次编译时，系统亮度回退值为浮点数，导致 Kotlin 无法推断亮度读取表达式的数值类型。
- Attempted fix: 将回退值改为整型系统亮度级别，保留最终换算为 0 到 1 的窗口亮度。
- Temporary solution: 无。

## Verification

- `./gradlew.bat testDebugUnitTest assembleDebug --console=plain --offline --no-daemon`：passed。
- `./gradlew.bat assembleRelease --console=plain --offline --no-daemon`：passed。
- ADB `emulator-5554`：正式签名 APK 覆盖安装成功；播放页左侧上滑后窗口属性 `sbrt=0.9037037`，返回详情页后该属性消失并恢复系统亮度；右侧上滑后 `STREAM_MUSIC` 从 0 调至 8/15，`dumpsys audio` 确认调用来源为 `com.tvbox.app`。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-08-03 07:53 - 默认主题恢复初始首页结构

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 默认主题不能只切换颜色，应恢复最初无侧栏的首页结构。
  - Purpose: 默认主题隐藏影院左栏和 Hero；影院主题保留现有影院布局。

- File path: `app/src/main/java/com/tvbox/app/ui/components/Common.kt`
  - Reason: 默认主题需要初始版顶部快捷入口。
  - Purpose: 默认主题显示历史(1)、搜索(2)、推荐(3)、电视(4)、直播(5)、设置(6)，并恢复旧版按钮样式。

## Bug Record

- Time: 2026-08-03 07:53
- Symptoms: 默认主题此前只改变颜色，仍显示影院主题的左栏和 Hero 结构。
- Attempted fix: 按 `TvTheme` 分支恢复初始首页结构与顶部快捷入口。
- Temporary solution: 无。

## Verification

- `compileDebugKotlin --console=plain --offline --no-daemon`：passed。
- `assembleDebug --console=plain --offline --no-daemon`：passed。
- ADB：`emulator-5554` 已验证影院主题保留左栏，切换默认主题后显示初始六按钮顶部栏。

## 2026-08-03 07:32 - 首页分界线和电视图标尺寸修正

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 左侧栏与首页内容区之间需要明确的视觉分界。
  - Purpose: 增加 1dp 灰色竖向分界线。

- File path: `app/src/main/java/com/tvbox/app/ui/components/Common.kt`
  - Reason: 项目电视图标字形在原尺寸下显示不完整。
  - Purpose: 将电视图标单独缩小到 22sp，其他图标保持原尺寸。

## Bug Record

- Time: 2026-08-03 07:32
- Symptoms: 左栏与内容区没有边界线；电视图标字形超出容器。
- Attempted fix: 增加灰色分界线，缩小电视图标。
- Temporary solution: 无。

## Verification

- `assembleDebug --console=plain --offline --no-daemon`：passed。
- ADB：`emulator-5554` 安装成功；已确认分界线可见，电视图标完整显示。

## 2026-08-03 07:24 - 项目图标和首页布局修正

## File Changes

- File path: `app/src/main/res/font/tvbox_iconfont.ttf`
  - Reason: `docs/icon/font` 提供了与项目匹配的字体图标代码。
  - Purpose: 在 Android 中加载 `home`、`tv`、`live`、`linggan_o`、`setting` 五个字形。

- File path: `app/src/main/java/com/tvbox/app/ui/components/Common.kt`
  - Reason: 左侧栏应使用项目图标，且背景应与首页一致。
  - Purpose: 用字体图标替换自绘图标，并将导航栏背景改为首页背景色。

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: Hero 底部“播放 / 详情”按钮文字显示不完整。
  - Purpose: 压缩 Hero 文案区垂直间距，保证按钮完整显示。

## Bug Record

- Time: 2026-08-03 07:24
- Symptoms: 左栏图标与项目资源不一致；左栏背景比首页深色层级不同；Hero 按钮文字被容器裁切。
- Attempted fix: 接入项目字体图标、统一背景色、收紧 Hero 布局。
- Temporary solution: 默认主题语义按用户要求暂不调整。

## Verification

- `compileDebugKotlin --console=plain --offline --no-daemon`：passed。
- `assembleDebug --console=plain --offline --no-daemon`：passed。
- ADB：`emulator-5554` 安装成功；已确认推荐为灯泡图标，播放 / 详情文字完整显示。

## 2026-07-08 19:44 - 直播手机触摸手势

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/LiveScreen.kt`
  - Reason: 用户希望手机端直播界面支持直观触摸切台和显示频道列表。
  - Purpose: 在直播播放器外层增加触摸手势：单击显示左侧频道列表；双击左半屏切换上一个频道；双击右半屏切换下一个频道。

- File path: `devLog/README.md`
  - Reason: 用户要求每次开发后记录做了什么、为什么做。
  - Purpose: 在主时间线登记直播手机触摸手势。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于播放器和直播 UI 交互增强。
  - Purpose: 记录修改文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-07-08 19:44
- Symptoms: 无。本次为直播手机触摸交互新增。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `./gradlew.bat compileDebugKotlin --console=plain`
  - Result: passed.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-08-16 19:57 - Media3 原生播放器控制

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 自定义底部栏与 Media3 控制器重复，并会阻碍用户使用原生播放控件。
  - Purpose: 改为由 `PlayerView` 提供播放/暂停、时间轴、上/下一集和设置入口；保留手势和播放管家状态提示，并在控制器显示时将触摸交给原生控件、单击空白画面隐藏控制器后恢复手势。

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`
  - Reason: Media3 原生上/下一集需要使用播放列表，并将切换结果同步回应用状态。
  - Purpose: 增加原生切集同步和倍速状态同步，使详情页选集焦点、历史记录、播放管家和切线后的倍速保持一致。

- File path: `devLog/README.md`
  - Reason: 用户要求每次开发后记录改动。
  - Purpose: 在主时间线加入原生播放器控制改造索引。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于播放器 UI 与交互基础设施调整。
  - Purpose: 记录实现原因、文件、测试过程和焦点问题修正。

## Bug Record

- Time: 2026-08-16 19:57
- Symptoms: 播放页同时显示自定义操作栏和 Media3 控制器；自定义触摸层还会影响原生控件的点击。
- Attempted fix: 移除自定义操作栏，将剧集组装为 Media3 播放列表；控制器显示时移除手势触摸监听，隐藏后恢复手势监听。
- Temporary solution: 无。

## Verification

- `./gradlew.bat compileDebugKotlin --console=plain --offline --no-daemon`：passed。
- `./gradlew.bat testDebugUnitTest assembleRelease --console=plain --offline --no-daemon`：passed。
- ADB `emulator-5554`：安装 release 包后，验证原生控制器、原生倍速菜单、原生下一集和返回详情页后第 02 集焦点同步。
- ADB `192.168.0.7:5555`：中途 release 包曾覆盖安装成功；最终包安装时设备状态为 `offline`，未重复尝试安装，等待设备重新连接。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`
## 2026-07-08 07:43 - 影院黑 + 活力绿 UI 风格

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/theme/Theme.kt`
  - Reason: 用户希望参考 `.codex/skills/awesome-design-md-main` 中适合 TVBox 的 UI 风格，并采用前次讨论的 Spotify 式暗色播放器方向。
  - Purpose: 将全局主题收敛为近黑背景、深灰层级、Spotify Green 风格主焦点色和柔和错误/提示色。

- File path: `app/src/main/java/com/tvbox/app/ui/components/Focus.kt`
  - Reason: 电视遥控焦点需要在暗色背景上更清楚。
  - Purpose: 统一焦点边框为绿色，略微增强聚焦放大比例。

- File path: `app/src/main/java/com/tvbox/app/ui/components/Common.kt`
  - Reason: 首页头部按钮、分类和通用卡片是 TVBox 最高频视觉区域。
  - Purpose: 将头部按钮和分类改为深色胶囊按钮；海报卡片和历史卡片聚焦时使用深灰高亮。

- File path: `app/src/main/java/com/tvbox/app/ui/AiRecommendScreen.kt`
  - Reason: AI 找片页面需要与首页按钮和海报网格保持一致。
  - Purpose: AI 操作按钮改为胶囊按钮；AI 推荐卡片聚焦时高亮。

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 设置页按钮此前与首页视觉不完全一致。
  - Purpose: 设置页操作按钮改为同样的深色胶囊和绿色焦点。

- File path: `app/src/main/java/com/tvbox/app/ui/DetailScreen.kt`
  - Reason: 选集按钮在遥控器移动时需要更明显的聚焦反馈。
  - Purpose: 选集按钮聚焦或选中时统一使用绿色主色。

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 播放器提示需要与新的功能焦点色一致。
  - Purpose: 倍速、手势和播放管家提示改用绿色状态文字。

- File path: `app/src/main/java/com/tvbox/app/ui/LiveScreen.kt`
  - Reason: 直播频道列表和提示层需要融入整体播放器风格。
  - Purpose: 左侧频道列表使用近黑半透明面板，直播提示使用绿色状态文字。

- File path: `devLog/README.md`
  - Reason: 用户要求每次修改后记录做了什么、为什么做。
  - Purpose: 在主时间线登记本次 UI 风格统一。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于首页、播放器和通用 UI 风格调整。
  - Purpose: 记录涉及文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-07-08 07:43
- Symptoms: 无。本次为视觉风格统一。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `./gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`
## 2026-07-01 09:11 - 手机双击暂停修正

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 手机播放页之前双击只按左右两半处理，用户无法通过屏幕手势暂停播放。
  - Purpose: 将双击区域改成左/中/右三段；左侧快退 10 秒，中间播放/暂停，右侧快进 10 秒，并显示半透明提示。

- File path: `devLog/README.md`
  - Reason: 用户要求每次开发后记录做了什么。
  - Purpose: 在主时间线加入手机双击暂停修正索引。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次属于播放器手势缺陷修正。
  - Purpose: 记录问题症状、修正方式和验证结果。

## Bug Record

- Time: 2026-07-01 09:11
- Symptoms: 手机播放时双击屏幕只能快退或快进，无法通过手势暂停播放。
- Attempted fix: 双击区域从左右二分改为左/中/右三分，中间区域执行播放/暂停切换。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat compileDebugKotlin --console=plain`
  - Result: passed.
- `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `git diff --check`
  - Result: passed. Only line-ending warnings were reported.

## 2026-08-03 06:44 - 第一套首页方案对齐

## File Changes

- `docs/design/tvbox-ui-directions.html`：归档可切换的三套首页设计原型。
- `docs/design/README.md`：说明第一套“影院 · 媒体库”方向与数字键快捷键。
- `app/src/main/java/com/tvbox/app/ui/components/Common.kt`：使用自绘 TV 导航图标；顶部仅保留首页摘要、搜索和历史，左栏不再重复搜索和历史。
- `app/src/main/java/com/tvbox/app/ui/theme/Theme.kt`：建立默认 / 影院两套动态色板。
- `app/src/main/java/com/tvbox/app/domain/AppSettings.kt`：增加 `TvTheme` 枚举与 `AppSettings.theme`。
- `app/src/main/java/com/tvbox/app/data/AppSettingsRepository.kt`：读写主题存储键。
- `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`：增加 `updateTheme`，即时更新并保存设置。
- `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`：增加主题选择控件，并保留首页数字键 1–6 快捷键。
- `app/src/main/java/com/tvbox/app/MainActivity.kt`：将当前主题传入 `TVBoxTheme`。

## Bug Record

- Time: 2026-08-03 06:44
- Symptoms: 设计稿位置不稳定；左栏文字符号与第一套图标方案不一致；首页出现重复入口；影院主题缺少设置切换入口。
- Attempted fix: 设计稿归档、左栏 Canvas 图标化、顶部入口精简、动态主题和设置持久化。
- Temporary solution: 无。

## Verification

- `compileDebugKotlin --console=plain --offline --no-daemon`：passed。
- `assembleDebug --console=plain --offline --no-daemon`：passed。
- ADB：`emulator-5554`（`1600x900`）安装成功；已验证首页、设置页、影院主题首页，以及数字键 `1` 打开历史、数字键 `6` 打开设置。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-07-01 08:23 - 手机播放手势完善

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 用户希望手机播放时具备更完整的常见视频手势。
  - Purpose: 在播放器触摸层增加单击、双击、横向滑动和长按的统一识别逻辑；单击切换底部控制栏，双击左右半区快退/快进 10 秒，横向滑动按当前影片时长计算目标进度并在松手时 seek。

- File path: `devLog/README.md`
  - Reason: 用户要求每次开发后记录做了什么。
  - Purpose: 在主时间线加入手机播放手势完善索引。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次改动属于播放器 UI 手势增强。
  - Purpose: 记录文件、原因、目的、验证结果和 ADB 测试阻塞原因。

## Bug Record

- Time: 2026-07-01 08:23
- Symptoms: ADB 覆盖安装失败，设备返回 `INSTALL_FAILED_UPDATE_INCOMPATIBLE`，原因是手机上现有 `com.tvbox.app` 签名和本地构建包签名不一致。
- Attempted fix: 先尝试安装 debug APK，再构建并安装 release APK；release APK 仍被系统拒绝。
- Temporary solution: 不擅自卸载手机旧包，等待用户确认是否允许清除本地数据后再继续实机安装测试。

## Verification

- `.\gradlew.bat compileDebugKotlin --console=plain`
  - Result: passed.
- `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `.\gradlew.bat assembleRelease --console=plain`
  - Result: passed.
- `git diff --check`
  - Result: passed. Only line-ending warnings were reported.
- ADB:
  - Device: `192.168.0.7:5555`
  - Install blocked: existing package signature mismatch.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`

## 2026-06-30 21:57 - 手机播放与首页滚动交互

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: 用户希望手机播放时可以像常见视频 App 一样长按屏幕 2 倍速播放。
  - Purpose: 在 `PlayerView` 上监听触摸长按，长按达到系统长按时间后临时设置播放器为 `2x`，松手或取消触摸后恢复用户原来的倍速。

- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 用户希望首页向下滑动时隐藏 `TVBox` 标题和影视分类，回到顶部后再显示。
  - Purpose: 将首页影片网格滚动状态提升到 `HomeScreen`，根据 `firstVisibleItemIndex` 和 `firstVisibleItemScrollOffset` 控制顶部内容显示。

- File path: `devLog/README.md`
  - Reason: 用户要求每次开发后记录做了什么。
  - Purpose: 在主时间线加入本次手机播放和首页滚动交互索引。

- File path: `devLog/home-player-ui.md`
  - Reason: 本次改动横跨首页和播放器 UI，需要独立分支文档记录。
  - Purpose: 记录文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-06-30 21:57
- Symptoms: 无新增缺陷；本次为交互增强。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `git diff --check`
  - Result: passed. Only line-ending warnings were reported.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`
## 2026-12-20 19:39 - 沉浸主题顶部浮层导航

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/ImmersiveHome.kt`
  - Reason: 沉浸主题首页缺少容易发现的功能导航，原功能菜单使用居中的弹窗。
  - Purpose: 增加默认收起的顶部浮层导航、右上角触摸入口、焦点请求和返回后的内容焦点恢复。
- File path: `app/src/main/java/com/tvbox/app/ui/ImmersiveThemeScreens.kt`
  - Reason: 需要让遥控器从首页英雄区域进入顶部导航。
  - Purpose: 在英雄区域监听遥控器上键并触发导航展开。
- File path: `app/src/main/java/com/tvbox/app/MainActivity.kt`
  - Reason: 菜单键需要控制顶部导航。
  - Purpose: 在沉浸主题首页使用菜单键切换导航浮层。
- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 顶部导航展开时不应显示首页二次退出提示。
  - Purpose: 根据顶部导航状态隐藏或显示首页退出提示。
- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`
  - Reason: 需要保存顶部导航的显示状态并让不同入口共用。
  - Purpose: 将沉浸主题菜单状态重命名为导航状态，并提供统一更新方法。

## Bug Record

- Time: 2026-12-20 19:39
- Symptoms: 沉浸主题首页没有常驻导航，原功能菜单弹窗覆盖内容。
- Attempted fix: 使用顶部半透明浮层承载功能入口，避免改变轮播图和片单布局。
- Temporary solution: 暂无。

## Verification

- 静态检查：已确认旧的 `immersiveHomeMenuVisible` 和 `ImmersiveHomeMenu` 引用已移除。
- 构建验证：待执行。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/home-player-ui.md`
## 2026-12-20 19:55 - 修正沉浸主题上键导航焦点

## Bug Record

- Time: 2026-12-20 19:55
- Symptoms: 在真实数据首页从内容区按上键时，焦点可能先进入右上角菜单入口，顶部导航没有稳定展开。
- Attempted fix: 移除英雄区域外层的上键拦截，仅在“查看详情”按钮上监听首次上键并展开导航。
- Temporary solution: 暂无。

## Verification

- 修改后需要重新构建隔离验收包，并在 `emulator-5554` 上复测上键路径。
## 2026-12-20 20:02 - 沉浸主题导航滚动自动收起

## File Changes

- File path: `app/src/main/java/com/tvbox/app/ui/ImmersiveHome.kt`
  - Reason: 用户反馈向下滚动首页时顶部导航不会自动隐藏。
  - Purpose: 监听 `LazyColumn` 的滚动位置，在内容开始向下滚动时收起顶部导航。

## Bug Record

- Time: 2026-12-20 20:02
- Symptoms: 顶部导航展开后持续覆盖首页内容，向下滚动不会收起。
- Attempted fix: 使用 `snapshotFlow` 观察首页列表位置变化，滚动位置增加时关闭导航浮层。
- Temporary solution: 暂无。

## Verification

- 修改后重新执行隔离包构建并在 `emulator-5554` 上验证导航收起。
## 2026-12-20 20:05 - 沉浸主题顶部导航验收完成

## Verification

- `:app:testDebugUnitTest`：209 项测试通过，失败 0，错误 0。
- `:app:assembleRelease`：通过。
- `:app:lintVitalRelease`：通过。
- 签名证书 SHA-256：`7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- 隔离包：`com.tvbox.app.immersiveqa`，设备 `emulator-5554`。
- 真实数据验证：菜单键展开、返回键关闭、向下滚动自动收起、右上角菜单入口保留。
- Release 测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.4.8-immersive-top-navigation-test-release.apk`。
## 2026-12-21 06:36 - 单条观看记录删除

## File Changes

- File path: `app/src/main/java/com/tvbox/app/data/HistoryRepository.kt`
  - Reason: 支持删除指定观看记录。
  - Purpose: 按 `apiLineId + movieId` 删除本机历史数据并持久化。
- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxViewModel.kt`
  - Reason: 页面需要调用单条删除操作。
  - Purpose: 增加删除入口并与播放进度保存共用历史写入锁。
- File path: `app/src/main/java/com/tvbox/app/ui/components/Common.kt`
  - Reason: 历史卡片和继续观看卡片需要统一处理遥控器长按确认键。
  - Purpose: 增加长按识别、删除确认弹窗和历史卡片回调。
- File path: `app/src/main/java/com/tvbox/app/ui/DefaultHome.kt`
  - Reason: 默认主题的“继续观看”卡片需要支持单条删除。
  - Purpose: 将长按删除回调传给历史卡片，普通影片卡片不启用该功能。
- File path: `app/src/main/java/com/tvbox/app/ui/ImmersiveThemeScreens.kt`
  - Reason: 沉浸主题的“继续观看”卡片需要支持单条删除。
  - Purpose: 为沉浸主题历史卡片接入统一长按处理。
- File path: `app/src/main/java/com/tvbox/app/ui/TvBoxApp.kt`
  - Reason: 历史页和默认主题首页需要显示删除确认框并刷新列表。
  - Purpose: 保存待删除记录并调用 ViewModel 删除入口。
- File path: `app/src/main/java/com/tvbox/app/ui/ImmersiveHome.kt`
  - Reason: 沉浸主题首页需要显示删除确认框并刷新列表。
  - Purpose: 接入继续观看卡片的删除状态和确认操作。
- File path: `app/src/test/java/com/tvbox/app/ui/TvBoxBrowseRecoveryTest.kt`
  - Reason: 历史仓库接口增加了单条删除方法。
  - Purpose: 更新测试替身以保持单元测试可运行。

## Bug Record

- Time: 2026-12-21 06:36
- Symptoms: 观看记录只能全部清空，无法从单张卡片删除。
- Attempted fix: 短按确认键保持播放行为，确认键长按触发删除确认框，确认后移除对应记录。
- Temporary solution: 暂无。

## Verification

- 单元测试：209 项通过。
- `emulator-5554`：历史页长按确认键弹出删除确认框，选择“删除”后卡片消失。
- 继续观看卡片使用同一删除回调链路。
## 2026-12-21 06:42 - 单条观看记录删除测试包

## Verification

- `:app:testDebugUnitTest`：209 项测试通过，失败 0，错误 0。
- `:app:assembleRelease`：通过。
- `:app:lintVitalRelease`：通过。
- Release 测试包：`app/build/outputs/tvbox-test-apks/TVBox-v1.4.8-history-delete-test-release.apk`。
- 版本：`1.4.8`，版本号 `10408`。
- 签名证书 SHA-256：`7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- SHA-256：`1446ad1b8a3a93797f8b5f2e6918adb7946d57ca4a465a928a3302a85e9718a6`。
- `emulator-5554`：历史卡片长按确认键弹出删除确认框，选择“删除”后记录消失。
