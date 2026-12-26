# TVBox 平台直播端侧直连接入说明

本文记录 TVBox Android 主工程本地签名测试版 **v1.5.1（10501，2026-12-26）** 的实现，供维护或其他项目接入参考。这里的「本地」指**在 Android 设备上获取分类、房间和播放线路**，不是离线播放，也不是本机起一个代理服务。网络路径为「设备 → 平台官网或公开接口 → 平台 CDN」，不配置 TVBox 直播服务器地址，也不向自建服务器回退。本方案只涉及「直播」，不改变普通「电视」的 IPTV 订阅逻辑。

## 1. 整体流程

```text
进入「直播」 → 从应用内读取五个平台入口
            → 设备直连平台，加载分类和当前页房间
选中房间    → 根据平台和房间 ID 请求公开元数据，检查房间状态
            → 从公开 JSON / 页面数据，或官方房间播放器的请求获取候选
            → 校验地址和格式，携带对应播放请求头
            → TVBox 播放器直接连 CDN，解封装、解码、出画
播放失败    → 尝试剩余线路 → 耗尽后在本机重取一次 → 提示手动重试
```

- `PlatformLiveRepository` 向界面提供 `getSites()`、`getCategoryTree(site)`、`getRooms(site, categoryId, page)`、`resolve(room, forceRefresh)` 四个入口。应用通过 `MainActivity.kt` 的 ViewModel 工厂注入带 Android Context 的 `DefaultPlatformLiveRepository`。无 Context 的构造方法仍能走静态元数据解析，但不带 WebView 辅助功能。
- `DevicePlatformLiveDirectory` 把各站不同返回结构归一为父分类、子分类、房间卡片和分页信息。首页不需要先从服务端拿平台列表；只有打开具体站点后，才向该站请求目录。抖音目前只读取公开分类页的首批房间，不保证支持后续分页。
- `DevicePlatformLiveResolver` 即点即取，不把短时有效的播放 URL 持久化。解析结果是 `ResolvedPlatformLiveStream`，包含房间标识、标题、主播、清晰度、播放请求头和多个 `PlatformLiveStreamCandidate`（线路名、协议、URL）。**有候选地址不等于已经出画。**

## 2. 各平台怎么取流

| 平台 | 设备侧取流方式 | 交给哪个播放器 |
| --- | --- | --- |
| 虎牙 | 检查公开房间状态后，优先加载虎牙官方移动房间页，取其实际发出的媒体请求。若这一阶段未取到，使用公开页面已下发的 FLV/HLS 候选，不自行生成签名。旧静态路线在实测中有只传几秒就结束的情况。 | HTTP-FLV 优先 Direct FLV，不兼容时切同一线路的 Media3；HLS 走 Media3。 |
| 斗鱼 | 先从 `betard` 取房间状态和公开媒体字段；无有效候选时，在设备的 WebView 加载官方房间页。允许公开房间在斗鱼同一 HTTPS 站点跳转到别名；匹配当前房号的媒体请求，可接收对应的 `edgesrv.com` CDN 链路。 | Media3。 |
| B 站 | 通过公开房间接口校验开播状态、取得规范房间号，再从播放信息接口按协议、容器和 AVC 编码筛选，使用实际返回的清晰度。 | Media3。 |
| 抖音 | 从公开直播页的页面数据读取房间和 H.264 播放信息，处理页面拆分下发的静态文本，核对房间号和开播状态，再取已返回的 FLV/HLS 地址。 | HTTP-FLV 优先 Direct FLV，不兼容时用 Media3；HLS 走 Media3。 |
| 快手 | 读取公开房间 `__INITIAL_STATE__` 中当前房间的 `liveStream`；从 `playUrls.h264.adaptationSet.representation[]` 提取可见清晰度，另收 `hlsPlayUrl`，不把分享页当播放地址；跳过当前 FLV 解封装不支持的旧 HEVC 变体。 | Media3。能拿到候选，实播仍有绿屏或停帧。 |

### 虎牙和斗鱼的 WebView 做什么？

`PublicRoomPlayer` 只用系统 WebView 在设备内加载官方房间页，让平台自己的网页播放器发出公开媒体请求。观察到合法的媒体请求后，WebView 不消费媒体响应；应用保留原始 URL 与匹配的播放 UA、Origin、Referer，由原生播放器另行连接。**WebView 负责找线路，不负责最终播放；不弹出系统浏览器。**

- 不注入原生 JS 接口，不向媒体播放器复制 WebView 的 Cookie 或凭据，不自行重建或改写平台签名。没有通过登录、验证码、付费或私密房间限制的备用办法。
- 媒体地址要求 HTTPS、正常端口、匹配的平台 CDN 和媒体路径。斗鱼额外检查路径中的房号；虎牙限制到对应的官方媒体路径。等待上限 12 秒，结束或取消时释放 WebView。电视固件缺少可用 WebView 时，只能尝试已经从公开数据获得的候选。
- 虎牙移动页媒体与桌面静态候选不混在同一套请求头里。成功拿到移动页线路就使用它；没取到才交付静态候选。移植时不要把一套头全局套给不同平台或不同来源。

## 3. 播放与故障恢复

- **Media3**：根据 URL 后缀和明确协议选择 HLS 或 FLV；没有后缀时可以使用候选的协议提示。虎牙、抖音使用单独的直播缓冲参数。
- **Direct FLV**：虎牙、抖音的 HTTP-FLV 可由 `DirectFlvInput` 用 OkHttp 读流，交给 Media3 `FlvExtractor` 解封装；`DirectFlvPlayback` 用系统 MediaCodec 解码 H.264/AAC，用 AudioTrack 输出音频并同步视频，画面交给 SurfaceView。遇到格式不兼容或连接中止，可改用 Media3 试同一条线，随后才进入常规线路恢复。
- **有限恢复**：当前候选失败时，用 `DeviceLiveRecovery` 选择下一个；候选耗尽只重新解析一轮，再失败停止并提示。切换房间、退出或暂停不能让旧任务继续控制新播放器。快手若已出帧，但连续 8 次每秒采样都没有新增渲染帧，会结束本次播放并提供「重新播放」，避免一直转圈；这不是解码或验证问题已修复的证明。
- **HTTP 与日志**：目录和静态元数据由 `DeviceLiveHttp` 请求，只访问允许的平台 HTTPS 站点，单次调用 11 秒上限、响应上限 4 MiB，支持随协程取消，不自动追随重定向。调试时检查状态、首帧、缓冲、帧进度与次数，不写完整播放 URL、授权参数或请求头到日志。

## 4. 移植到另一个 Android 项目

1. 先实现自己的统一房间模型（至少包含 `site`、`roomId`、`title`），以 `site:roomId` 当稳定标识。平台入口内置，先把分类、房间列表跑通，不从第三方服务器拿全量配置。
2. 参照每站的公开元数据结构实现独立解析器。输出统一候选和请求头；先校验房间状态、归属和域名，再交给播放器。不要缓存短时播放地址或把网页分享地址当 CDN。
3. 先用现有播放器接 HLS/FLV，再按实际卡顿情况决定是否移植 Direct FLV。仅当公开房间元数据缺地址且官方房间能匿名播放时，才考虑给对应站接 WebView 解析；注意超时和释放。
4. 独立验证「能打开平台 → 能加载房间 → 拿到候选 → 出首帧 → 持续播放」。至少覆盖一个真实普通房间和易错房间（如斗鱼别名房），对比多时点画面、播放进度及切线日志；验证码、地区限制与暂停恢复分别记录。端侧实现不代表每个平台、每个房间或所有地区都能播。

### 源码索引

- [仓库入口](../app/src/main/java/com/tvbox/app/data/PlatformLiveRepository.kt) · [分类与房间](../app/src/main/java/com/tvbox/app/data/DevicePlatformLiveDirectory.kt) · [HTTP 请求](../app/src/main/java/com/tvbox/app/data/DeviceLiveHttp.kt)
- [五站解析](../app/src/main/java/com/tvbox/app/data/DevicePlatformLiveResolver.kt) · [静态页面读取](../app/src/main/java/com/tvbox/app/data/DeviceLivePageData.kt) · [WebView 取流](../app/src/main/java/com/tvbox/app/data/PublicRoomPlayer.kt)
- [Media3 播放接入](../app/src/main/java/com/tvbox/app/ui/PlatformLivePlayback.kt) · [Direct FLV 解封装](../app/src/main/java/com/tvbox/app/ui/DirectFlvInput.kt) · [Direct FLV 解码](../app/src/main/java/com/tvbox/app/ui/DirectFlvPlayback.kt) · [播放界面与停帧处理](../app/src/main/java/com/tvbox/app/ui/PlatformLiveScreen.kt) · [恢复顺序](../app/src/main/java/com/tvbox/app/domain/DeviceLiveRecovery.kt)
- [目录单测](../app/src/test/java/com/tvbox/app/data/DevicePlatformLiveDirectoryTest.kt) · [解析单测](../app/src/test/java/com/tvbox/app/data/DevicePlatformLiveResolverTest.kt) · [快手单测](../app/src/test/java/com/tvbox/app/data/KuaishouLiveResolverTest.kt)

## 5. 已验证到什么程度

2026-12-26 在 Android 9 模拟器 `emulator-5554` 上，用隔离签名包从首页「直播」入口测试了真实房间，没有配置 TVBox 自建直播服务。

- 虎牙两间观察 65 秒、50 秒（含起播），画面持续变化，未复现数秒一次的断流换线。其中一个房间启动时转入同线路 Media3。
- 斗鱼普通房和别名房均出画；其中一个样本主要播放静态宣传画面，只确认能打开。B 站、抖音短时出画。
- 快手能解析出地址，抽测仍有绿屏、停帧；另用官方房间页测试时出现安全验证，没有尝试绕过，**也未确认绿屏就是安全验证造成的**。
- 未验证长时间实播、实体电视盒子和音频听感。详细结果见[平台直播开发日志](../devLog/platform-live.md)；截图和设备记录在本地构建输出 `app/build/outputs/local-live-repair/`。
