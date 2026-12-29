# Android TV 主屏续播

## 2026-12-29 09:39 - 修订 PR #27 本机 Watch Next 同步

- `WatchNextHistoryRepository.kt`：复用首页「继续观看」规则，最多同步最近 10 条未看完的本机历史。过滤已完成与零进度，删除历史或淘汰旧条目时删除所属卡片；同步只处理本应用的记录，不上传到服务器。按成功写入的行和元数据去重，失败或条目变化可重新写入。不支持 Leanback 或没有系统电视提供程序时，使用原历史仓库。使用系统 API，无额外依赖。
- `AndroidManifest.xml`、`MainActivity.kt`：使用 singleTop 接收带影片标识的续播意图，校验 action、地址和参数，不从外部意图接收播放 URL。
- `TvBoxViewModel.kt`：等待初始化和选源提示关闭，之后只从本机未完成记录续播原集和进度；失效记录回到历史页，新的续播意图取消旧查询。
- `WatchNextHistoryRepositoryTest.kt`、`TvBoxBrowseRecoveryTest.kt`：测试筛选、上限、去重、删除清空、进度和元数据更新、写入失败重试、重启、冷启动等待与失效回退。316 项单测、Release 构建和关键 Lint 通过。
- ADB 5554 实测冷启动和运行中续播链接的失效回退，无效参数不导航。该设备是平板系统镜像，没有 Android TV 启动器和电视提供程序，真实主屏卡片展示和点击待在 Android TV 上验证；仓库写入流程由单测模拟。

主日志：[README.md](README.md)
