# Release - 2026-06-25

## 2027-01-02 22:13 - TVBox v1.5.5 双平台正式发布

- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.5) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.5)。两站标签指向同一源码 `7908118`，发布页使用用户确认的简介；Gitee 使用 Edge `ZAI` 会话上传。
- 已在两端匿名下载完整附件：APK 6167380 字节，SHA-256 `e0d86a520c433ca3f5c519eea6a5719f9b8f775679f3839823e00f503c59ef5a`；清单 908 字节，SHA-256 `7fd8a44b224a021d17a01b04f76c2c74c8e16a583744acfa61c059f827187660`。GitHub 安装包通过公开附件 API 的分段响应核验完整字节。
- 本提交将已核验的 `update.json` 同步到两个主分支启用非强制 OTA。安装包指定 Gitee，不修改旧版本发行附件。[OTA 记录](ota-update.md)

## 2027-01-02 22:04 - TVBox v1.5.5 正式包准备

- `app/build.gradle.kts`、`README.md` 更新版本至 1.5.5（10505），`CHANGELOG.md` 保存用户确认的发布简介。README 区分 v1.4.4 至 v1.5.4 的编写说明与本版合作声明。
- 327 项 Android 单测、11 项反馈服务测试、8 项电视清单测试、Release 关键 Lint、正式证书、API 28、四种 ABI 与 16 KB 对齐通过。未安装设备。
- `TVBox-v1.5.5.apk`：6167380 字节，SHA-256 `e0d86a520c433ca3f5c519eea6a5719f9b8f775679f3839823e00f503c59ef5a`；候选 `update.json`：908 字节，SHA-256 `7fd8a44b224a021d17a01b04f76c2c74c8e16a583744acfa61c059f827187660`。发布附件通过匿名完整下载校验之前，不激活 OTA。

## 2027-01-01 18:28 - TVBox v1.5.4 双平台正式发行

- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.4) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.4)。同一标签源码 `f4e1670`，采用已确认的更新简介。Gitee 通过 Edge `ZAI` 持久会话上传。
- 两端匿名下载完整校验：APK 6150996 字节，SHA-256 `af0827dc4b7c8551c53cc70088758ee77d15c8eee8d8baa47830aceff6fa6dbf`；清单 1249 字节，SHA-256 `91a9a38407c75cd3bc45dcfb9ea9f7110d51a8c6b3791b8603639cac77bde45c`。两个公开版本的同名附件字节一致。
- 向两边主分支同步已校验清单启用 1.5.4 非强制 OTA，安装包地址使用 Gitee；不修改其他历史版本。[OTA 记录](ota-update.md)

## 2027-01-01 18:21 - TVBox v1.5.4 正式包准备

- `app/build.gradle.kts`、`README.md` 升至 1.5.4（10504），`CHANGELOG.md` 使用已确认的发布简介。正式构建已包含 Flexus HTTPS 反馈地址。
- 320 项 Android 单测、10 项反馈服务测试、8 项电视源检测测试、Release 关键 Lint、正式证书、最低 API 28、四种 ABI 与 16 KB 对齐均通过。未安装设备。
- `TVBox-v1.5.4.apk`：6150996 字节，SHA-256 `af0827dc4b7c8551c53cc70088758ee77d15c8eee8d8baa47830aceff6fa6dbf`；候选 `update.json` SHA-256 `91a9a38407c75cd3bc45dcfb9ea9f7110d51a8c6b3791b8603639cac77bde45c`。两端公开附件验证之前不激活 OTA。

## 2026-12-29 10:04 - TVBox v1.5.3 双平台正式发行

- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.3) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.3)。两边标签指向相同源码 `5270668`，保留已确认的发布简介。Gitee 通过既有 `ZAI` Edge 会话完成上传。
- 两边均匿名完整下载核验：APK 6,118,228 字节，SHA-256 `81a84b92ee9c686eec2c629e4599f4e0dec9328477778d79aaeb1be2966a0dc5`；两边更新清单 1,468 字节，SHA-256 `944b8f839aa2b179fb48a75c7c88ebe2d0ef2c28df60c6b1023c58ba1738c06a`。
- 主分支使用同一份清单启用非强制 OTA，安装包指向已校验的 Gitee 附件。[OTA 记录](ota-update.md)


## 2026-12-29 09:49 - TVBox v1.5.3 正式包准备

- `app/build.gradle.kts`、`README.md` 更新至 1.5.3（10503），`CHANGELOG.md` 收录已确认的更新简介。316 项单测、签名 Release 和关键 Lint 通过；正式证书、最低 API 28、四种 ABI 和 16 KB 对齐均已核对，本轮未安装测试设备。
- `app/build/outputs/tvbox-release/v1.5.3/TVBox-v1.5.3.apk`，6,118,228 字节，SHA-256 `81a84b92ee9c686eec2c629e4599f4e0dec9328477778d79aaeb1be2966a0dc5`。同目录 `update.json` 是待上传附件，目标为 Gitee 下载地址，不替换主分支现有 OTA 清单。
- GitHub 可通过 CLI 准备发行草稿；Gitee 的 `ZAI` Edge 会话需指定的 `gpt-6.1-terra` 处理，目前该模型不可用。保留现有公开发行与 OTA，待 Gitee 附件上传与公开校验。


## 2026-12-26 17:58 - TVBox v1.5.2 双平台正式发行

- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.2) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.2)。标签均指向源码 `6d2d589`，发行说明采用用户确认的文案。
- 两边均匿名完整下载验包；APK 6,003,344 字节，SHA-256 `8d07a3404eb7b6319356b63e54f422d568431df9c87b12c6bbfd6ec4d26e1424`。两份发行附件 `update.json` 字节一致，SHA-256 `890a8b3a707affa3f56e3f6933a52005ca8d54f36e84bed1a034295f2924e09b`。
- 将通过验证的同一份清单用于主分支非强制 OTA，包下载指向 Gitee。[OTA 记录](ota-update.md)

## 2026-12-26 17:52 - 准备 TVBox v1.5.2 正式发行

- `app/build.gradle.kts`、`README.md` 更新到 v1.5.2（10502），`CHANGELOG.md` 使用用户确认文案，仅修正重复句号。保留平台直播直连及默认电视清单主备说明，未纳入独立旧 Android 工程。
- 284 项单测、`lintVitalRelease`、设备测试 APK 编译及签名 Release 构建通过。正式包与往期签名证书一致，Android 9 最低要求、四种 ABI、16 KB 对齐、无测试媒体通过；本轮未安装设备。
- APK `app/build/outputs/tvbox-release/v1.5.2/TVBox-v1.5.2.apk`，6,003,344 字节，SHA-256 `8d07a3404eb7b6319356b63e54f422d568431df9c87b12c6bbfd6ec4d26e1424`。候选 `update.json` 先用于发布附件，公网校验通过才进入主分支。

## 2026-12-25 22:27 - TVBox v1.5.1 双平台正式发行

- GitHub/Gitee 标签 `v1.5.1` 指向同一源码 `7285690`；Gitee 使用 `ZAI` Edge 会话上传附件。两平台主分支保留各自历史、文件树一致。
- 匿名取得的两个安装包均为 5,790,352 字节，SHA-256 为 `1f00b7dc94b66133ec4342b7f7408acb31b042aa562b5c7420f31417b9c44d2a`。GitHub 通过公开附件 API 分段取得完整字节，Gitee 校验完整附件。
- 两平台 `update.json` 发行附件 SHA-256 为 `30f65257698dfa9cbe1b8ef8768af8a9466d600232f0c7f1ca4e43b1147e012b`。以相同字节同步主分支非强制 OTA。
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.1) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.1)

## 2026-12-25 22:17 - TVBox v1.5.1 正式候选包

- `app/build.gradle.kts`、`README.md` 和 `CHANGELOG.md` 更新至 1.5.1（10501）。保留 README 原先的未提交修改；未暂存任何独立旧 Android 工程或无关产物。
- 233 项单元测试全部通过，`lintVitalRelease`、正式证书、四种 ABI、Android 9 最低要求和 16 KB 对齐校验通过。未安装设备进行实机复测。
- 候选包 `app/build/outputs/tvbox-release/v1.5.1/TVBox-v1.5.1.apk`，5,790,352 字节，SHA-256 `1f00b7dc94b66133ec4342b7f7408acb31b042aa562b5c7420f31417b9c44d2a`。同目录新 `update.json` 先作发行附件，两个平台的附件验证通过后再替换主分支 OTA。[主日志](README.md)

## 2026-12-22 20:22 - TVBox v1.5.0 双平台正式发布

- GitHub 和 Gitee 的 `v1.5.0` 标签均指向源码 `c25be4c`，发行页正文与用户确认的 Markdown 一致。Gitee 使用 `ZAI` 持久会话上传。
- 两平台匿名下载的 APK 均为 5,724,816 字节，SHA-256 为 `391439640a15e8c3edae4ea5e4f08290fabed927ae31bc6504b0741847af39f4`。GitHub 直连下载超时后，通过公开附件 API 取得逐段响应，重组并核验完整文件。Gitee 整包下载通过。
- 发行附件 `update.json` 均为 1,628 字节，SHA-256 为 `2d9c6bbd4eed48ceac5f1111862e202748102ca31d49146779e5708087b8daae`，与主分支同步的清单逐字节一致。[OTA 记录](ota-update.md)
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.5.0) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.5.0)

## 2026-12-22 20:16 - 准备 TVBox v1.5.0 发布

- 合入远端 `main` 的 #19、#21，保留沉浸主题及缓存变更。`app/build.gradle.kts`、`README.md` 同步到 1.5.0（10500），`CHANGELOG.md` 收录用户确认的简介，清单在公开发行附件核验后生效。
- `platform_live_server/DEPLOYMENT.md`、`platform_live_server/README.md` 和 `devLog/platform-live.md` 恢复 UTF-8 BOM，内容逐份读回验证。
- 219 项 Android 单元测试、`lintVitalRelease`、签名 Release 构建、正式证书比对、Android 9 最低要求、四种 ABI 和 16 KB 对齐均通过。
- APK 为 `app/build/outputs/tvbox-release/v1.5.0/TVBox-v1.5.0.apk`，5,724,816 字节，SHA-256 为 `391439640a15e8c3edae4ea5e4f08290fabed927ae31bc6504b0741847af39f4`。[主日志](README.md)

## 2026-12-16 16:15 - TVBox v1.4.8 正式发布

- `CHANGELOG.md` 与两端发行页采用用户确认的三项说明和致谢。GitHub、Gitee 共同标签 `v1.4.8` 指向 `f335558`，相对候选提交仅修改更新记录。Gitee 使用 `ZAI` 持久会话。两个平台均显示为最新版。
- APK 复核版本 1.4.8（10408）、正式签名、四种 ABI 和 16 KB 对齐。16:09 起 GitHub 的 curl 下载多次被重置，改用匿名公开附件 API 分段下载，并以 Python 直连原始下载地址复核。两端公开下载的 `TVBox-v1.4.8.apk` 均与本地签名包一致，共 5,626,512 字节，SHA-256 为 `4f6c4bf0b26d94483886c22ae5e393bad882b01f17b0bf26207bafaf2419eec9`。
- 两端 `update.json` 均为 874 字节，SHA-256 为 `9dbd9b3469b01a72e6c44222850e9e062085248a33ebf6f6a18ed69ece3ec609`。已验证两端主分支清单与发行附件相同。[OTA 记录](ota-update.md)
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.8) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.8) · [主日志](README.md)

## 2026-12-16 15:57 - TVBox v1.4.8 签名候选包

- `app/build.gradle.kts` 升至 1.4.8（10408）。`README.md` 更新功能、贡献者和安装说明，`CHANGELOG.md` 整理待发布简介。提取到 `app/build/outputs/tvbox-release/v1.4.8/release-notes.md`。本次未更新 OTA 清单，未发布发行附件。
- PR #11 审核的提交为 `1f76913`，与 12 月 14 日一致。GitHub 合并提交 `926558b` 和 Gitee 同步提交 `09c5176` 保留 cstcood 作者信息，关联 Issue #10 已关闭。仅变更 Android 设备测试、两段样本和测试依赖。
- 15:52 首次离线构建缺少 AndroidX Test runner 及 JUnit 扩展，联网解析依赖后构建通过，未修改测试实现。209 项单元测试通过，3 项 Android 模拟器音频测试通过。`lintVitalRelease`、签名 Release 构建和 16 KB 对齐检查通过。
- `app/build/outputs/tvbox-release/v1.4.8/TVBox-v1.4.8.apk` 共 5,626,512 字节，SHA-256 为 `4f6c4bf0b26d94483886c22ae5e393bad882b01f17b0bf26207bafaf2419eec9`。签名与 v1.4.7 正式版一致。最低 Android 9，非调试包，四种 ABI 均包含 `libtvbox_mp2.so`，不含测试媒体或 FFmpeg 库。 [主日志](README.md)

## 2026-12-13 08:29 - TVBox v1.4.7 双平台发布

- 两端标签指向源码 `d0af34a`。采用用户审核的简介，署名感谢 cstcood 的 MP2 定位和验证贡献。应用包含本项目的 minimp3 实现。
- 匿名下载校验两端的 APK 均为 5,610,128 字节，SHA-256 为 `a06a047d639d2969330e9ba9303f08b72ef7db75cbd38ee15e8edff006572670`。两端发行附件 `update.json` 均为 681 字节，SHA-256 为 `a06777e188cca20d2ed2c5cc00b41339d1aab837610971cbd990c3888cc464e9`。
- 主分支 OTA 清单的 GitHub 提交为 `c28b17d`，Gitee 同步提交为 `3a0ac5d`。Gitee 实际 OTA 地址按字节校验通过。GitHub 仓库 API 清单逐字节一致，原始地址已读到版本码 10407 和对应的 APK 大小与摘要。
- Gitee 用 `ZAI` 持久会话完成发布。仓库 `AGENTS.md` 同步了用户确认的会话规则。
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.7) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.7)

## 2026-12-13 08:05 - TVBox v1.4.7 候审

- `app/build.gradle.kts` 和 `README.md` 同步到 1.4.7（10407）。README 新增「贡献者 / Contributors」，注明 cstcood 在 [PR #11](https://github.com/ZxxXinI/tvbox/pull/11) 提供的定位与验证资料。MP2 解码沿用本项目的 minimp3 集成。
- 208 项单元测试通过。签名 Release APK 的证书与 v1.4.6 正式版一致，版本、Android 9 最低要求、四种 ABI 的 MP2 原生库及 16 KB 对齐均已核验。
- Release 的关键 Lint 检查通过。全量 Lint 报告 5 项沿用自 v1.4.6 的问题，涉及更新通知权限、按键分发 API 和 VP9 常量的 Media3 标记。
- APK 路径为 `app/build/outputs/tvbox-release/v1.4.7/TVBox-v1.4.7.apk`，共 5,610,128 字节。SHA-256 为 `a06a047d639d2969330e9ba9303f08b72ef7db75cbd38ee15e8edff006572670`。
- 发行简介在同目录 `release-notes.md`，待用户确认。公开发行和 OTA 仍为 v1.4.6。 [主日志](README.md)

## 2026-12-08 16:50 - TVBox v1.4.6 双平台正式发布与 OTA

- GitHub 与 Gitee 的 v1.4.6 标签均指向源码 `14df6d7`。版本码为 10406，203 项单元测试、关键 Lint、签名 Release 构建、证书比对和 16 KB 对齐校验通过。
- Gitee 整包下载和 GitHub HTTP Range 分段整包下载均与签名 APK 一致。安装包为 5,461,243 字节，SHA-256 为 `c5ddccc744ba9dd0c84620f52561c67e87cbcde9fb0e5de2d30e4b504c20c947`。
- 两边公开下载的 `update.json` 均为 1,422 字节，SHA-256 为 `2fc79b9def4b976ebddf785e140bca0bccc2d604af79fd8036c24cd0b8e79bc3`。两个主分支同步同一份清单，APK 使用已核验的 Gitee 下载地址。
- 两个实际 OTA 地址均读到 1.4.6（10406）。Gitee 原始地址返回的清单与发行附件逐字节一致，GitHub 仓库 API 返回相同字节，GitHub Raw 在短暂缓存后也返回了 1.4.6。
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.6) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.6)

## 2026-12-08 16:43 - 准备 TVBox v1.4.6 发行版

- `app/build.gradle.kts` 更新版本号为 1.4.6（10406）。`README.md` 同步版本和 ADB 安装示例，`CHANGELOG.md` 收录用户审核通过的发行说明。

## 2026-12-07 12:26 - v1.4.5 双平台正式发布与 OTA

- 最终发布仍采用 1.4.5（10405）。GitHub 与 Gitee 的 `v1.4.5` 标签均指向最终源码 `96549e3`，旧标签对象保存在本地归档引用。发行说明收录最新点播换线、倍速、电视源兼容与 QQ 群用户番茄炒蛋的致谢。
- 194 项单元测试、签名 Release 构建、与 v1.4.4 的签名证书比对及 16 KB 对齐校验通过。两边公开下载的 APK 均为 5412091 字节，SHA-256 为 `a5257ed1ffced8e3e9d50f21e2062793c36766f5aa6b40d67a100a817df80d56`。GitHub 使用匿名续传取回完整文件。
- 两边公开下载的 `update.json` 均为 743 字节，SHA-256 为 `69da4cb1fd72af9dec296b9c9dcf9307e7794a5022bf18d779bea52a671635c9`。将同一份清单同步到两个主分支，应用内 OTA 下载链接使用 Gitee 的已核验附件。
- Gitee 的 OTA 地址已匿名下载并核对清单字节。GitHub API 与带版本参数的 Raw 地址均为 v1.4.5，常规 Raw 地址在核验时仍读到 v1.4.4 缓存。
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.5) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.5)

## 2026-12-07 11:24 - v1.4.5 GitHub 发行

- `v1.4.5` 标签在 GitHub 和 Gitee 均指向构建使用的源码 `bd509bf`。188 项单元测试、签名 Release 构建、证书比对和 16 KB 对齐校验通过。
- GitHub 发布已审核的版本简介，包含 GitHub 频道列表可能因网络超时的提醒。公开下载的 APK 为 5395707 字节，SHA-256 为 `e4146f3cd68dd5193297c146995618173ea816c4ed8f4601de46e35efc5dab4e`。
- 公开下载的更新清单为 669 字节，SHA-256 为 `961e1f20f010670e9347124a2fd4da55e60e4e17e9aea8cc2d614c6ddb0cbb48`。两仓库主分支 OTA 待 Gitee 附件核验后更新。 [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.5)

## 2026-12-07 11:14 - 准备 v1.4.5

- `app/build.gradle.kts` 和 `README.md` 将源码版本同步为 1.4.5（10405）。合并电视源格式兼容与点播「去广告（实验）」开关，准备同签名的本地 Release 包。
- 正式发行沿用发布说明审核流程，目前的公开版本为 v1.4.4。 [主日志](README.md)

## 2026-12-01 21:06 - v1.4.4 双平台发布与 OTA

- GitHub 与 Gitee 的 `v1.4.4` 标签指向发行源码 `e641b1c`。两个发行版发布已确认的说明、`TVBox-v1.4.4.apk` 和 `update.json`。
- 在 Gitee 整包下载，在 GitHub 通过公开 HTTP 分段取回 APK 的全部字节，两边的 APK 大小和 SHA-256 均与本地签名包一致。两份公开的 `update.json` 均为 751 字节，SHA-256 为 `395bdcff627e9840edabc9532d9c825cde2c881a935f4316da860c1f4b3010ce`。
- 将已校验的 `update.json` 提交到两个 `main` 分支。清单版本码为 10404，安装包使用 Gitee 的已校验附件地址。
- [GitHub 发行版](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.4) · [Gitee 发行版](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.4)

## 2026-12-01 20:57 - v1.4.4 正式包构建

- `app/build.gradle.kts` 升级到 `1.4.4 / 10404`。 `README.md` 更新版本信息并保留用户确认的 AI Agent 开发声明，`CHANGELOG.md` 收录核准的发布说明。
- 对自定义电视源、频道双栏、首页分类筛选及扫码输入所在的主工程执行 170 项单元测试和 Release 构建，关键 Lint 通过。核对 APK 最低 API 28、签名与 v1.4.3 一致、ZIP 对齐通过，已撤回的本机电视线路检测未进入 APK。
- `TVBox-v1.4.4.apk` 共 5379323 字节，SHA-256 为 `5ecb57df6689039d5d7fa57c412a220f6a4c061612cd71dc67586259ea2e7d4d`。 [主日志](README.md)

## 2026-11-28 09:36 - v1.4.3 双平台发行与 OTA 清单

- GitHub 和 Gitee 发行版均为 v1.4.3，版本标签指向 `b82086d`。发布说明包含用户确认的「眼里有星星」致谢。
- GitHub 和 Gitee 的 `TVBox-v1.4.3.apk` 均已完整匿名下载，大小为 5248167 字节，SHA-256 为 `eb3b2fb31b55f1ca4658dc2a26e40148cf84c1e1c450c211386eafddc72b94b0`。
- `update.json` 的 APK 地址使用 Gitee 公开附件链接，版本码为 10403。两个发行版上的 JSON 均已匿名下载并逐字节核对，文件为 747 字节，SHA-256 为 `2f9ae1edea78c6993c87303c0f9d1f357dc5a78a3999038da5d3a4247c35aa97`。
- 将同一份清单提交到 GitHub 与 Gitee 的 `main`。新版使用 Gitee 清单，旧版通过已有的 GitHub 清单获取本次更新。
- [GitHub Release](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.3) · [Gitee Release](https://gitee.com/zhen-xin/tv-box/releases/tag/v1.4.3)

## 2026-11-28 09:24 - v1.4.3 构建和 Gitee OTA 迁移

- `app/build.gradle.kts` 升级到 10403 / 1.4.3。`AppUpdateRepository.kt` 将固定 OTA 清单入口更新为 Gitee 的 `main/update.json`。
- `README.md` 记录新版更新入口和双仓库发布顺序。`CHANGELOG.md` 使用用户确认的发布说明，致谢 QQ 群用户「眼里有星星」提供 Gitee 更新源建议。`AGENTS.md` 归档双平台同步流程。
- 155 项单元测试、Release 构建和关键 Lint 通过。APK 经 v2 签名和 ZIP 对齐校验，签名证书与此前正式版一致，最低 API 28。Release DEX 中已核对 Gitee 更新入口。
- `TVBox-v1.4.3.apk`，5248167 字节，SHA-256 为 `eb3b2fb31b55f1ca4658dc2a26e40148cf84c1e1c450c211386eafddc72b94b0`。
- 新版直接读取 Gitee，使用 GitHub 更新入口的旧版仍通过原地址过渡。发布代码和 APK 后，待 Gitee 附件可匿名下载且校验一致，再同步启用两个 `main` 分支上的新清单。

## 2026-11-27 13:29 - 发布 v1.4.2

- `app/build.gradle.kts` 升级至 `10402 / 1.4.2`，便于旧版通过 OTA 更新。
- 纳入首页与设置共用的测速选源弹窗、续播跨源找回原集、迟到线路恢复及耗尽后重试。
- `README.md`、`CHANGELOG.md` 同步版本说明。`update.json` 记录正式 APK 的地址、大小和校验值。
- 本次 144 项单元测试和签名 Release 构建通过。v2 签名证书与上一版一致，ZIP 对齐通过。沿用本轮模拟器受控验收结果。
- `TVBox-v1.4.2.apk` 为 5165505 字节，SHA-256 `2ad8acd7ed8bffa5674e9472fa5e2926073e5c6e4004da17198c5abcf5015817`。
- [设置日志](settings.md) · [播放体验日志](playback-experience.md) · [GitHub Release](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.2)

## 2026-11-25 09:19 - 发布 v1.4.1

- `app/build.gradle.kts` 升级为 `10401 / 1.4.1`，以便旧版收到更新。
- `app/src/main` 纳入直播双主题与房间搜索、首页自动切源、详情与续播重试、设置侧栏及 QQ 群号。
- `app/src/test` 纳入扫码配置会话、视频源切换、直播筛选和浏览恢复相关回归测试。
- `README.md`、`CHANGELOG.md` 同步功能和版本说明， `update.json` 提供实际安装包地址、大小和校验值。
- 验证通过 133 项单元测试、签名 Release 构建和关键 Lint。APK 适用于 Android 9 及以上，v2 签名与 ZIP 对齐校验通过，证书与旧版一致。
- APK `TVBox-v1.4.1.apk`，5132737 字节，SHA-256 `a9515fd5322453306c76c1ef3419b9325a65a0fc855dbacf75126bbc03c0295c`。签名证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- [主日志](README.md) · [直播日志](platform-live.md) · [设置日志](settings.md) · [GitHub Release](https://github.com/ZxxXinI/tvbox/releases/tag/v1.4.1)

## 2026-11-16 20:38 - 发布 v1.3.14：片头、扫码与播放操作

### 文件修改、原因与用途

- `app/build.gradle.kts`：用户确认后授权发布，版本升级至 `10314 / 1.3.14`，允许旧版收到 OTA 更新。
- `domain/AppSettings.kt`、`domain/IntroSkip.kt`、`data/AppSettingsRepository.kt`、`ui/IntroSkipDialog.kt`：纳入默认／本片片头设置及一次性跳转规则，不迁移历史或清除配置。
- `data/PhoneSearchServer.kt`、`ui/PhoneSearchDialog.kt`、`ui/SearchMenuShortcut.kt`、`ui/SearchScreen.kt`、`MainActivity.kt`：纳入有时限、一次性局域网输入，以及搜索页专属菜单快捷键和生命周期清理。
- `ui/PlaybackSettingsRow.kt`、`ui/PlaybackSpeed.kt`、`ui/PlayerNavigation.kt`、`ui/PlayerControls.kt`、`ui/PlayerScreen.kt`、`ui/TvBoxApp.kt`、`ui/TvBoxViewModel.kt`：纳入频道风格设置面板、逐级返回、焦点、片头接入、直接倍速循环与切集标注。
- `app/src/test/java/com/tvbox/app/data/PhoneSearchServerTest.kt`、`domain/IntroSkipTest.kt`、`ui/PlaybackSpeedTest.kt`、`ui/PlayerNavigationTest.kt`、`ui/SearchMenuShortcutTest.kt`：提交本轮规则与本地 HTTP 回归用例。
- `CHANGELOG.md`、`README.md`、`update.json`：整理正式说明、版本号、安装示例及真实 APK 校验信息，保留原有功能和友情链接。
- 用户要求明确署名：README、CHANGELOG 和 Release 发布说明注明手机扫码搜索需求建议来自 LINUX DO 社区用户 patrickpa；仅致谢创意建议，不表述为代码贡献。
- 主日志、播放／扫码模块日志及本轮五份验收记录：归档实现、测试与未覆盖的设备场景；此前未发布记录作为历史保留，不纳入其它无关文档。

### 构建与发布边界

- 此前最新相关单元测试 59 项通过，用户已确认并要求正式提交发布；本轮不重复单元或设备测试，不操作 ADB。
- `:app:assembleRelease` 构建成功（含构建自带 vital lint）；包内版本 `10314 / 1.3.14`，最低 API 28，目标 API 36。
- APK `TVBox-v1.3.14.apk`：`5083585` 字节；SHA-256 `bb080515d598a3dcd168f9112a20f8a61a732535f36e931110fb703594e159a1`。
- v2 签名、zipalign 校验通过；证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`，与已发布版本一致。
- 完整 Lint 仍有之前记录的 OTA 下载服务通知权限错误，本次不掩盖或扩改；Release 构建自带 vital lint 单独记录，不声称全量 Lint 通过。
- 仅暂存本轮主工程及相关文档，主日志中的无关独立兼容条目不提交；版本标签指向该提交，不覆盖旧标签或旧附件。
- 发布流程：构建与签名、真实 APK 校验值、精确暂存与提交、推送标签、草稿上传并校验附件、公开 Release 后推送 main，再核对公开 OTA 与匿名下载。
- Release：[TVBox v1.3.14](https://github.com/ZxxXinI/tvbox/releases/tag/v1.3.14)。应用内 OTA 或手动覆盖安装保留本机数据；手机扫码需局域网互通，片头首次默认关闭。

### 导航

- 主日志：`devLog/README.md`；模块日志：`devLog/playback-experience.md`、`devLog/phone-search.md`。

## 2026-10-13 11:37 - 发布 v1.3.13：合并搜索输入修复

### 文件修改、原因与目的

- `app/src/main/java/com/tvbox/app/ui/SearchScreen.kt`：通过合并 PR #5 纳入关键词末尾光标修复，保留贡献者提交与作者信息。
- `app/build.gradle.kts`：版本升级至 `10313 / 1.3.13`，允许旧版收到 OTA 更新。
- `CHANGELOG.md`、`README.md`、`update.json`：同步本次搜索修复、贡献者、正式版本与实际 APK 校验值；保留此前功能说明及友情链接。
- `devLog/README.md`、`devLog/home-player-ui.md`、本日志：关联缺陷审查、合并记录与发布结果；主日志中的无关兼容条目保留在本地。

### 构建与发布校验

- 用户授权合并、回复及发布；PR 已合并，合并提交 `37bbbd04b05e3160473343eb2f1ce3eaa8285127`。
- `:app:assembleRelease` 构建成功（包含构建自带 vital lint）；APK 包内版本 `10313 / 1.3.13`，最低 API 28，目标 API 36。
- `TVBox-v1.3.13.apk`：`5034437` 字节；SHA-256 `2c69db103a867ed74d28481dcafd5f395f90d87b5cef6d0592ff12e167597edf`。
- v2 签名和 zipalign 校验通过，签名证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`，与此前正式版一致。
- 不运行单元或设备功能测试，不操作 ADB，不将作者的本地构建报告描述为本轮实机验证。
- 发布顺序：核对签名与清单，精确暂存主工程及相关文档，推送标签，草稿上传并校验附件，公开 Release 后推送 main，再核对远端 OTA 清单并回复 PR。
- Release：[TVBox v1.3.13](https://github.com/ZxxXinI/tvbox/releases/tag/v1.3.13)。旧版可 OTA 更新或手动覆盖安装，保留本机数据。
- 排除 Android 4.4 / Android 6 独立工程、参考目录和其他无关文件；不修改旧 Release 或旧标签。

### 导航

- 主日志：`devLog/README.md`；模块日志：`devLog/home-player-ui.md`。

## 2026-10-08 12:01 - 发布 v1.3.12：设备模式与 OTA 兼容

### 文件修改、原因与目的

- `app/build.gradle.kts`：用户验收后明确要求发布 v1.3.12，设置 `versionCode=10312`、`versionName=1.3.12`。
- `app/src/main/java/com/tvbox/app/domain/AppSettings.kt`、`data/AppSettingsRepository.kt`、`ui/DeviceModeDetection.kt`、`ui/PlayerScreen.kt`、`ui/LiveScreen.kt`、`ui/TvBoxApp.kt`、`ui/TvBoxViewModel.kt`：纳入默认电视模式、本机设备模式选择与短剧横屏修复，用户选择优先于识别参考。
- `app/src/main/java/com/tvbox/app/MainActivity.kt`、`data/AppUpdateRepository.kt`、`data/UpdateDownloadService.kt`、`data/UpdateApkFiles.kt`、`data/UpdateApkExporter.kt`、`app/src/main/AndroidManifest.xml`：纳入授权续接、备用下载和 APK 保存；缺少系统组件时仍能下载或保存到公共目录。
- `CHANGELOG.md`、`README.md`、`update.json`：同步版本、手机模式入口、更新说明、下载示例及实际 APK 校验值，保留友情链接。
- `docs/validation/2026-10-08-ota-download-export.md`：归档此前 5554 定向复查结果及未覆盖分支，避免将有限验证描述为全部设备通过。
- `devLog/README.md`、`devLog/ota-update.md`、`devLog/playback-experience.md`、本日志：关联开发记录、用户验收和正式发布信息；无关兼容日志保持在工作区。

### 构建与发布校验

- 用户反馈设备模式没有问题并授权发布；沿用此前 5554 下载、安装器拉起及本地保存验证，本轮不重复运行功能/单元测试，不操作 ADB。
- `:app:assembleRelease` 构建通过（包含构建自带 vital lint）；最低 API 28，包内版本 `10312 / 1.3.12`。
- `TVBox-v1.3.12.apk`：`5034437` 字节；SHA-256 `54fa16b488d98475137382b2e33d8797a471e341befec1c5b0086b8195db49fe`。
- v2 签名校验通过，证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`，与已发布版本一致。
- 发布流程：仅暂存本轮主工程及相关文档，推送新标签，草稿上传 APK 和相同 OTA 清单并校验，公开 Release 后推送 main，核对远端附件与根清单。
- Release：[TVBox v1.3.12](https://github.com/ZxxXinI/tvbox/releases/tag/v1.3.12)。默认电视模式，手机用户需选择“设置 → 设备模式 → 手机模式”；旧版无法在线更新时可手动覆盖安装。
- Android 4.4 / Android 6 独立工程、无关文件与日志不纳入提交、推送或附件。

### 导航

- 主日志：`devLog/README.md`；模块日志：`devLog/ota-update.md`、`devLog/playback-experience.md`。

## 2026-10-05 20:07 - 发布 v1.3.11：自动换线与点播画面

### 文件修改、原因与目的

- `app/build.gradle.kts`：用户确认本地测试没有明显问题，版本升级至 `10311 / 1.3.11`，允许旧版正常 OTA 更新。
- `app/src/main/java/com/tvbox/app/domain/PlaybackRecovery.kt`、`PlaybackAgent.kt`、`PlaybackBufferMonitor.kt`、`ui/PlayerScreen.kt`、`ui/TvBoxViewModel.kt`：正式纳入 Issue #3 的自动换线进度、对应集数和缓冲恢复提示修复，详细缺陷记录见模块日志。
- `domain/AppSettings.kt`、`data/AppSettingsRepository.kt`、`ui/PlayerViewport.kt`、`ui/PlayerControls.kt`：纳入点播画面模式持久化和仅播放页的沉浸式窗口；不改变普通直播或独立兼容工程。
- `app/src/test/java/com/tvbox/app/domain/PlaybackRecoveryTest.kt`、`PlaybackBufferMonitorTest.kt`：纳入此前新增/调整的回归用例；本轮不重复执行测试。
- `CHANGELOG.md`、`README.md`、`update.json`：同步正式版本、修复说明、下载示例与实际 APK 校验信息，保留现有友情链接。
- `devLog/README.md`、`devLog/playback-experience.md`、本日志：关联用户验收、构建产物和正式发布流程，主日志中的无关兼容条目不提交。

### 验证与交付

- 用户已自行测试并反馈“没什么问题”；按要求不重复运行单元或设备测试，不操作 ADB。
- `:app:assembleRelease` 构建通过；包内版本 `10311 / 1.3.11`，最低 API 28，v2 签名校验通过；证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- APK `TVBox-v1.3.11.apk`：`5001469` 字节；SHA-256 `4ab85ed43e9d5fe91b0a2b525161dd6eaff1334de590a369899b395916848333`。根清单、Release 清单和 README 示例必须与 APK 一致。
- 仅暂存主工程与对应文档；先推送新标签，创建草稿 Release 并校验附件，公开 Release 后推送 main，使 OTA 不指向尚未公开的附件。
- 发布地址：[TVBox v1.3.11](https://github.com/ZxxXinI/tvbox/releases/tag/v1.3.11)；完成公开发布后回复 [Issue #3](https://github.com/ZxxXinI/tvbox/issues/3)，说明修复与升级入口，保留 Issue 开放供反馈。
- 发布流程不覆盖已有 v1.3.10 资产或修改旧标签；不上传 Android 4.4 / Android 6 工程及无关文件。

### 导航

- 主日志：`devLog/README.md`；模块日志：`devLog/playback-experience.md`。

## 2026-10-04 11:33 - 正式 v1.3.10 同版本重新上传

### 文件修改及目的

- `app/src/main/java/com/tvbox/app/MainActivity.kt`、`data/AppUpdateRepository.kt`、`ui/TvBoxViewModel.kt`、`ui/TvBoxApp.kt`、`app/src/main/res/xml/update_file_paths.xml`：将系统后台下载、应用内进度卡片、任务恢复与一次性自动安装入口纳入正式版本，解决更新弹窗关闭后缺少状态和安装入口的问题；详细缺陷记录见 `devLog/ota-update.md`。
- `CHANGELOG.md`、`README.md`、`update.json`：保持 `10310 / 1.3.10`，同步说明、实际 APK 大小及 SHA-256；明确已安装同版本用户需手动下载覆盖安装。
- `devLog/README.md`、`devLog/ota-update.md`、`devLog/release.md`：关联开发与正式重打包记录，原发布记录保留。

### 构建与发布校验

- `:app:assembleRelease` 构建通过（包含 Release vital lint），未执行设备功能测试。
- APK `TVBox-v1.3.10.apk`：`5001469` 字节；SHA-256 `cde557c130b3ea1b2045a0ea89f421bc3ef71756584232b5059127bee7701f87`。
- 包内版本 `10310 / 1.3.10`，最低 API 28；v2 签名校验通过，证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- 替换现有 v1.3.10 Release 的 APK 和配套清单，核对远程附件后同步 main 分支 OTA；同版本标签随源码更新，旧提交保留在历史中。
- 本次不重复安装：重新构建产物与此前已覆盖安装到 192.168.0.8 的后台更新测试包 SHA-256 相同。
- 排除 Android 4.4 / Android 6 独立工程及主日志中的无关 Android 4.4 条目。

### 导航

- 主日志：`devLog/README.md`；模块日志：`devLog/ota-update.md`。

## 2026-10-04 10:08 - 发布 v1.3.10：播放体验与继续观看

## File Changes

- `app/build.gradle.kts`：将版本升级至 `10310 / 1.3.10`，支持正式 OTA 更新。
- `CHANGELOG.md`、`README.md`、`update.json`：同步本轮播放亮屏、中断暂停、轻量控制栏、继续观看及焦点修复，更新正式下载地址与 APK 校验信息。
- `app/src/main`、`app/src/test`、`app/src/debug`：纳入本轮主工程代码、回归用例和仅 Debug 打包的验收入口。
- `tools`、`docs/validation/2026-10-03-playback-experience.md`：归档可重复验收工具和验证边界；缓存文件不入库。
- `devLog/README.md`、`devLog/home-player-ui.md`、`devLog/playback-experience.md`：记录本轮改动与发布导航，开发日志中的无关记录保留在工作区。

## Verification

- 执行签名 Release 构建，核对包内版本、证书、附件大小及 SHA-256，并与 OTA 清单一致性校验。
- 历史回归用例为 69 项通过；本次遵循用户要求不执行设备功能测试，不将未完成的设备续播复测或模拟器自动熄屏检查记为通过。
- Release 构建通过；APK 包内版本 `10310 / 1.3.10`，最低 API 28，v2 签名校验通过；证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- APK `TVBox-v1.3.10.apk`：`4985005` 字节；SHA-256 `6c788fecf8c96ae8373a8b2ccb640eeeb7e7703c95338eb082cac14871e08ec0`。OTA 清单与 APK 一致；Release 不包含 Debug 验收 Activity。
- 先公开 Release，再推送 main，使 OTA 指向已公开的资产。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/playback-experience.md`

## 2026-09-21 19:03 - 发布 v1.3.9：电视(4)手机页面兼容

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 用户已完成“电视(4)”手机适配验收，需要发布新版本。
  - Purpose: 设置 `versionCode=10309`、`versionName=1.3.9`。
- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 发布说明、安装示例和 OTA 信息必须与 v1.3.9 签名 APK 一致。
  - Purpose: 写入“电视(4)”手机适配说明、Release 地址、SHA-256 和 APK 大小。
- File path: `app/build/outputs/apk/release/TVBox-v1.3.9.apk`
  - Reason: 提供正式发布的签名安装包。
  - Purpose: 发布 v1.3.9 APK。

## Verification

- `:app:testDebugUnitTest`：passed，61 项测试通过。
- `:app:assembleRelease`：passed。
- APK 包内版本：`10309 / 1.3.9`；最低 API 28。
- APK 签名：passed；证书为项目现有 TVBox Release 证书。
- APK 大小：`4919465` 字节；SHA-256：`51feda6cb53005d8681fcaac3bc9833bb47eb2111e4efa9fc599d222d0a26c20`。
- 设备功能由用户已完成测试，本次未重复执行设备测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch docs: `devLog/home-player-ui.md`、`devLog/release.md`

## 2026-09-17 07:24 - 发布 v1.3.8：内容过滤修复与直播收藏

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 新功能与内容过滤修复需要高于正式 v1.3.7 的版本号，以支持 OTA 检测。
  - Purpose: 设置 `versionCode=10308`、`versionName=1.3.8`。
- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 发布说明、安装示例和 OTA 下载信息必须与签名 APK 一致。
  - Purpose: 记录过滤修复、直播亮屏与收藏功能，并写入 v1.3.8 的地址、大小和 SHA-256。
- File path: `app/build/outputs/apk/release/TVBox-v1.3.8.apk`、`app/build/outputs/apk/release/update.json`
  - Reason: 提供正式发布可用的配套产物。
  - Purpose: 构建签名 APK 与相同版本的 OTA 清单。

## Verification

- `:app:testDebugUnitTest`：passed，61 项测试通过。
- `:app:assembleRelease`：passed。
- APK 签名：passed；签名证书 SHA-256 `7244ed4db1ee7488c98d1df3c80b2ccacf72e7983aca3f6341c6268ae1dd8b09`。
- APK 包内版本：`10308 / 1.3.8`；最低 API 28；平台直播服务地址已在 Release 配置中设置。
- APK 大小：`4903077` 字节；SHA-256：`84a9dbeb2ec0c64983545d044cfbecc87dc4b8803a7d0e3a9f7c2e8c542e0d30`。
- 按用户之前的测试分工，未执行设备功能测试。

## Navigation

- Master doc: `devLog/README.md`
- Branch docs: `devLog/content-filter.md`、`devLog/platform-live.md`、`devLog/release.md`

## 2026-09-17 07:01 - 直播收藏功能 Release 测试包

## File Changes

- File path: `app/build/outputs/apk/release/TVBox-v1.3.7-live-favorites-test.apk`
  - Reason: 用户希望自行测试直播亮屏和平台房间本机收藏功能。
  - Purpose: 提供已签名的 Release 测试包，不覆盖已发布同名产物。
- File path: `devLog/README.md`、`devLog/release.md`
  - Reason: 记录构建产物与验证边界。
  - Purpose: 区分本地测试包与 GitHub 已发布的 v1.3.7。

## Verification

- `:app:assembleRelease`：passed。
- `apksigner verify --print-certs`：passed；签名证书与正式 v1.3.7 相同。
- APK 包内版本：`versionCode=10307`、`versionName=1.3.7`、最低 API 28。
- 平台直播服务地址已在 Release 构建配置中设置（未在此记录具体地址）。
- 测试 APK：`4903081` 字节，SHA-256 `0fef430c1f02bd312153bb7882ea6917c62272439478446f8497e207664ac895`。
- 正式 v1.3.7 APK 从 GitHub Release 恢复至原本地文件名并核对 SHA-256 `1d09449c9e2b5418d79db34f3db6f86e11a43b73971dee5aa6b309ea270f6011`；线上 Release 未更改。
- 没有上传、打 tag、修改 `update.json` 或执行设备功能测试；由于版本号未提高，OTA 不会把此测试包识别为更新。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-09-16 11:57 - 正式发布 v1.3.7：播放器遥控器控制权回收

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 用户确认当前功能已完善，并要求正式版本保持为 1.3.7。
  - Purpose: 将本地候选版本号从 `1.3.8 / 10308` 回退并固定为 `1.3.7 / 10307`。
- File path: `app/src/main/java/com/tvbox/app/ui/PlayerScreen.kt`
  - Reason: Media3 原生控件截获焦点和按键。
  - Purpose: 关闭原生控制器并恢复 TVBox 自有方向键、数字键、菜单键和播放暂停处理。
- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 发布说明和 OTA 清单需要与新安装包一致。
  - Purpose: 写入 v1.3.7 的完整功能说明、下载地址、大小和 SHA-256。
- File path: `app/build/outputs/apk/release/TVBox-v1.3.7.apk`、`app/build/outputs/apk/release/update.json`
  - Reason: 提供用户可继续测试的正式签名产物。
  - Purpose: 生成最终 v1.3.7 Release APK 与配套 OTA 清单。

## Bug Record

- Time: 2026-09-16 11:57
- Symptoms: 数字 1/3、菜单键失效，左右键行为受 Media3 原生控制器焦点影响。
- Attempted fix: 关闭 `PlayerView` 控制器、阻止子控件聚焦，并由 Compose 根节点统一消费遥控器事件。
- Temporary solution: 无。

## Verification

- `./gradlew.bat :app:assembleRelease --console=plain --no-daemon`：passed。
- `apksigner verify --print-certs app\\build\\outputs\\apk\\release\\TVBox-v1.3.7.apk`：passed。Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- 按用户要求未执行功能测试。
- Release assets:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.7.apk`
  - Size: `4870313`
  - SHA-256: `1d09449c9e2b5418d79db34f3db6f86e11a43b73971dee5aa6b309ea270f6011`

## Navigation

- Master doc: `devLog/README.md`
- Branch docs: `devLog/home-player-ui.md`、`devLog/release.md`

## 2026-09-15 21:38 - 发布 v1.3.7：遥控器焦点与影视线路扩充

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 本次播放器交互和线路扩充需要独立可安装版本。
  - Purpose: 将版本升级为 `1.3.7 / 10307`。
- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 版本说明、安装示例和 OTA 清单需要与新安装包保持一致。
  - Purpose: 记录焦点、进度条和线路变更，并写入 v1.3.7 的下载地址、大小和 SHA-256。
- File path: `app/build/outputs/apk/release/TVBox-v1.3.7.apk`、`app/build/outputs/apk/release/update.json`
  - Reason: 用户要求生成可安装的正式版本。
  - Purpose: 提供正式签名 APK 与配套 OTA 清单。
- File path: `devLog/README.md`、`devLog/home-player-ui.md`、`devLog/video-source-addresses.md`、`devLog/release.md`
  - Reason: 项目要求每次代码修改具备主时间线与模块记录。
  - Purpose: 归档变更原因、实现范围、产物和验证边界。

## Bug Record

- Time: 2026-09-15 21:38
- Symptoms: 播放器与搜索操作的遥控器焦点难以辨认，进度条遥控器步长不明确；整理文档中的线路尚未全部内置。
- Attempted fix: 增强焦点视觉状态、固定 10 秒 seek 步长、扩充视频源注册表并增加 M3U 直播回退。
- Temporary solution: 无。

## Verification

- `./gradlew.bat :app:assembleRelease --console=plain --no-daemon`：passed。
- `apksigner verify --print-certs app\\build\\outputs\\apk\\release\\TVBox-v1.3.7.apk`：passed。Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- ADB `emulator-5554`：`adb install -r` 覆盖安装成功；系统显示 `versionCode=10307`、`versionName=1.3.7`。
- 按用户要求未启动应用、未执行播放器 UI、搜索或线路功能测试。
- Release assets:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.7.apk`
  - Size: `4870313`
  - SHA-256: `822975349e1f4ad4926a5cc1d6a1e57fc30aa466bed7370353b375ff41bbfb9b`

## Navigation

- Master doc: `devLog/README.md`
- Branch docs: `devLog/home-player-ui.md`、`devLog/video-source-addresses.md`、`devLog/release.md`

## 2026-08-25 07:46 - 发布 v1.3.6：多来源搜索与渐进补线

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 多来源加载优化需要新版本号，才能触发已安装客户端的 OTA 更新。
  - Purpose: 将版本升级为 `1.3.6 / 10306`。

- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 版本说明、手动安装说明和 OTA 清单必须使用同一版本、下载地址、哈希与大小。
  - Purpose: 记录多来源并行搜索、渐进补线、缓存和线路冷却，并指向 v1.3.6 Release APK。

- File path: `app/build/outputs/apk/release/TVBox-v1.3.6.apk`、`app/build/outputs/apk/release/update.json`
  - Reason: GitHub Release 需要正式签名 APK 和对应 OTA 清单资产。
  - Purpose: 提供可安装且可校验的 v1.3.6 发布资产。

- File path: `devLog/README.md`、`devLog/release.md`
  - Reason: 项目要求记录每次发布的时间线和产物信息。
  - Purpose: 归档本次版本范围、验证和发布动作。

## Bug Record

- Time: 2026-08-25 07:13
- Symptoms: 全量单测中的豆瓣热播解析和内容过滤模块各有一项失败。
- Attempted fix: 核对失败文件与本次发布范围，确认均不位于多来源加载改动模块。
- Temporary solution: 保留两项既有失败，新增多来源仓库测试和 ADB 真机流程均通过。

## Verification

- `./gradlew.bat :app:assembleRelease --console=plain --offline`：passed。
- `apksigner verify --print-certs app\\build\\outputs\\apk\\release\\TVBox-v1.3.6.apk`：passed。Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- ADB `emulator-5554`：Debug v1.3.5 验证 8/8 条来源完成、16 个去重结果，并成功聚合量子、如意、红牛三条播放线路。
- Release assets:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.6.apk`
  - Size: `4870313`
  - SHA-256: `4fd6f30e25c96e71fd9a7653dfa38add2db4a6fc4f31ba340da5d7518532c1dc`

## Navigation

- Master doc: `devLog/README.md`
- Branch docs: `devLog/release.md`、`devLog/multi-source-loading.md`

## 2026-08-16 21:02 - 发布 v1.3.5：原生播放器与智能比例适配

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 播放器与手机端交互功能完成后需要提供可 OTA 更新的正式版本。
  - Purpose: 将版本更新为 `1.3.5 / 10305`。

- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 用户安装、OTA 检测和发布说明必须指向同一份 v1.3.5 安装包。
  - Purpose: 记录原生播放器、手势和比例适配，并写入 APK 下载地址、SHA-256 与文件大小。

- File path: `app/build/outputs/apk/release/TVBox-v1.3.5.apk`
  - Reason: GitHub Release 需要稳定的版本化安装包。
  - Purpose: 保存已签名 v1.3.5 APK，供手动安装和 OTA 下载。

- File path: `devLog/README.md`、`devLog/release.md`
  - Reason: 用户要求每次开发与发布后记录内容。
  - Purpose: 登记 v1.3.5 的版本范围、构建结果和完整性数据。

## Bug Record

- Time: 2026-08-16 21:02
- Symptoms: 完整单测中有两项内容过滤测试失败。
- Attempted fix: 已定位到当前 `ContentFilter` 的屏蔽词改为 `x`，与测试期望不一致。
- Temporary solution: 按用户要求保留当前过滤行为；本次正式构建、签名与播放器 ADB 验证均正常。

## Verification

- `./gradlew.bat assembleDebug --console=plain --offline --no-daemon`：passed。
- `./gradlew.bat assembleRelease --console=plain --offline --no-daemon`：passed。
- ADB `emulator-5554`：横屏影片实播，原生控制器、画面比例与播放器手势正常。
- ADB `192.168.0.7:5555`：v1.3.5 正式签名 APK 覆盖安装成功；系统显示 `versionCode=10305`、`versionName=1.3.5`，应用进程正常，未发现新的崩溃日志。
- `apksigner verify --print-certs app\build\outputs\apk\release\TVBox-v1.3.5.apk`：passed。Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.5.apk`
  - Size: `4853925`
  - SHA-256: `83499f7a98a05cdae1a11366a56af49868f0c66737396261716a22a220910ed3`

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-07 13:45 - 发布 v1.3.4：豆瓣热播首页

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 热播首页功能完成后需要提供可被 OTA 识别的正式版本。
  - Purpose: 将版本更新为 `1.3.4 / 10304`。

- File path: `CHANGELOG.md`、`README.md`、`update.json`
  - Reason: 用户安装、OTA 检测和发布说明必须指向同一个版本化 APK。
  - Purpose: 记录热播功能，并写入 v1.3.4 APK 的下载地址、SHA-256 与文件大小。

- File path: `app/build/outputs/apk/release/TVBox-v1.3.4.apk`
  - Reason: GitHub Release 需要稳定的版本化安装包。
  - Purpose: 保存已签名 v1.3.4 APK，供用户安装和 OTA 下载。

- File path: `devLog/README.md`、`devLog/douban-hot-api.md`、`devLog/release.md`
  - Reason: 需要可追溯地记录接口实现、设备测试与发布结果。
  - Purpose: 登记本次功能、验证边界和完整性数据。

## Bug Record

- Time: 2026-08-07 13:45
- Symptoms: 无。
- Attempted fix: 不适用；本次为功能发布。
- Temporary solution: 无。

## Verification

- `./gradlew.bat testDebugUnitTest assembleRelease`
  - Result: passed.
- Android 9 设备：成功覆盖安装 `v1.3.4 / 10304`，豆瓣热播首屏返回 `243` 部；点击“这一秒过火”通过量子线路进入详情页；返回后仍为热播页；加载更多后显示 `40 / 243` 部。
- `apksigner verify --print-certs app\build\outputs\apk\release\TVBox-v1.3.4.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.4.apk`
  - Size: `4853929`
  - SHA-256: `3875d84023e5b620536f7619ee2989a62f07eddc141ee1bad0e27891c898d74d`

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-07 07:50 - 发布 v1.3.3：修复启动闪退

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: v1.3.2 已发布但无法启动，必须提高版本号让已安装用户收到 OTA 修复。
  - Purpose: 将 `versionCode` 更新为 `10303`，将 `versionName` 更新为 `1.3.3`。

- File path: `CHANGELOG.md`
  - Reason: 用户需要明确知道本版本是紧急启动修复。
  - Purpose: 记录字体缩放崩溃修复和回归测试。

- File path: `README.md`
  - Reason: 当前安装、OTA 示例和手动发布命令应对应修复版。
  - Purpose: 更新版本、下载地址和 APK 校验值。

- File path: `update.json`
  - Reason: 旧版应用依赖 OTA 清单识别高版本修复。
  - Purpose: 指向 v1.3.3 Release APK，并提供实际 SHA-256 与文件大小。

- File path: `app/build/outputs/apk/release/TVBox-v1.3.3.apk`
  - Reason: GitHub 与 Gitee Release 需要稳定的版本化安装包。
  - Purpose: 保存已签名 v1.3.3 APK，供用户安装和 OTA 下载。

- File path: `devLog/README.md`
  - Reason: 主时间线需要记录线上版本问题和修复结果。
  - Purpose: 登记根因和设备验证结果。

- File path: `devLog/release.md`
  - Reason: 发布模块需要保留 v1.3.3 的完整性数据。
  - Purpose: 记录紧急修复发布准备、构建和签名验证。

## Bug Record

- Time: 2026-08-07 07:41
- Symptoms: v1.3.2 打开后立即闪退，无法进入首页。
- Attempted fix: 修正默认 `TextUnit.Unspecified` 的字体缩放逻辑，并添加回归测试。
- Temporary solution: 无，v1.3.3 为正式修复版本。

## Verification

- `./gradlew.bat testDebugUnitTest assembleRelease --console=plain --no-daemon`
  - Result: passed.
- Android 设备：安装 `v1.3.3 / 10303` 后，`MainActivity` 前台运行，PID 存在，无新崩溃日志。
- `apksigner verify --print-certs app\build\outputs\apk\release\TVBox-v1.3.3.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.3.apk`
  - Size: `4837545`
  - SHA-256: `5896f3528961df579af6ee7dea95d610b53770196d8007b2a099914053756ff2`
- GitHub 和 Gitee 将在 commit 与 tag 推送后同步 v1.3.3 代码和发布资产。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-06 22:45 - 发布 v1.3.2：字体大小与卡片布局适配

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 字体与布局设置完成后需要发布独立 Android 版本，供已有设备通过 OTA 识别更新。
  - Purpose: 将 `versionCode` 更新为 `10302`，将 `versionName` 更新为 `1.3.2`。

- File path: `CHANGELOG.md`
  - Reason: 用户需要知道本版本的可见功能变化。
  - Purpose: 登记字体大小、全局文字缩放和网格卡片适配。

- File path: `README.md`
  - Reason: 安装、OTA 示例和手动发布命令应对应当前正式版本。
  - Purpose: 更新版本、APK 文件名、下载地址、校验值和发布命令。

- File path: `update.json`
  - Reason: 已安装的旧版应用依赖该清单发现 v1.3.2 并校验下载结果。
  - Purpose: 指向 v1.3.2 Release APK，提供实际 SHA-256 与文件大小。

- File path: `app/build/outputs/apk/release/TVBox-v1.3.2.apk`
  - Reason: GitHub 和 Gitee Release 需要明确、稳定的版本化安装包名称。
  - Purpose: 保存 v1.3.2 已签名 Release APK，供上传作为发布资产。

- File path: `devLog/README.md`
  - Reason: 主开发时间线需要可追溯本次功能与发布。
  - Purpose: 登记 v1.3.2 的功能范围与构建验证。

- File path: `devLog/release.md`
  - Reason: 发布模块需要保留版本、APK 完整性数据和验证结果。
  - Purpose: 记录 v1.3.2 的正式发布准备工作。

## Bug Record

- Time: 2026-08-06 22:45
- Symptoms: 无。本次为正常功能版本发布。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `./gradlew.bat testDebugUnitTest assembleRelease --console=plain --no-daemon`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\TVBox-v1.3.2.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.2.apk`
  - Size: `4837545`
  - SHA-256: `9d35fa39208ce3bf0620677b7367d8a90964470a51dee48f95fe431715224ec5`
- GitHub 和 Gitee 将在 commit 与 tag 推送后上传 APK、`update.json`。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-03 08:40 - v1.3.1 带平台直播服务地址覆盖构建

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: Release APK 需要连接统一平台直播服务。
  - Purpose: 使用构建参数 `TVBOX_PLATFORM_LIVE_SERVICE_URL=http://20.205.10.127:8868` 注入 `BuildConfig.PLATFORM_LIVE_SERVICE_URL`。
- File path: `update.json`
  - Reason: 代理下载地址和带服务配置的 APK 需要同步到 OTA 清单。
  - Purpose: 将 `apkUrl` 改为 `https://gh-proxy.org/` 前缀，并更新 APK SHA-256。
- File path: `README.md`
  - Reason: OTA 示例必须与实际清单和 Release 资产保持一致。
  - Purpose: 更新代理下载地址、校验值和说明。
- File path: `devLog/README.md`
  - Reason: 需要记录同版本覆盖构建的配置和发布动作。
  - Purpose: 在主时间线登记带平台直播地址的 v1.3.1 覆盖构建。
- File path: `devLog/release.md`
  - Reason: 发布记录需要保留本次 APK 配置、校验值和资产更新结果。
  - Purpose: 记录带平台直播服务地址的 v1.3.1 覆盖发布。

## Bug Record

- Time: 2026-08-03 08:40
- Symptoms: 原 v1.3.1 APK 未注入平台直播服务地址，平台直播无法请求统一服务。
- Attempted fix: 使用 `TVBOX_PLATFORM_LIVE_SERVICE_URL=http://20.205.10.127:8868` 重新构建并覆盖 Release 资产。
- Temporary solution: 无。

## Verification

- `.\gradlew.bat testDebugUnitTest assembleRelease --console=plain --no-daemon`
  - Result: passed.
- Release `BuildConfig.PLATFORM_LIVE_SERVICE_URL`：`http://20.205.10.127:8868`。
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\app-release.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.1.apk`
  - Size: `4821161`
  - SHA-256: `29036c8f5f06b5a81c694aa9cb62c2ad6f418acf314a4001581204ea0229d947`
- OTA APK URL: `https://gh-proxy.org/https://github.com/ZxxXinI/tvbox/releases/download/v1.3.1/TVBox-v1.3.1.apk`
- GitHub v1.3.1 Release 资产将覆盖为本次带服务地址的 APK 和 `update.json`。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-03 08:00 - 发布 v1.3.1

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 发布默认主题 / 影院主题和直播焦点修复，需要提升 Android 版本号。
  - Purpose: 将 `versionCode` 设置为 `10301`，将 `versionName` 设置为 `1.3.1`。
- File path: `CHANGELOG.md`
  - Reason: 新版本需要记录用户可见的主题、导航和遥控器改动。
  - Purpose: 增加 v1.3.1 更新说明。
- File path: `README.md`
  - Reason: 安装、OTA 和发布示例仍指向 v1.3.0。
  - Purpose: 更新当前版本、安装示例和 v1.3.1 发布命令。
- File path: `update.json`
  - Reason: OTA 需要识别并下载 v1.3.1。
  - Purpose: 更新版本号、Release APK 地址和 v1.3.1 变更说明，构建后写入校验值。
- File path: `devLog/README.md`
  - Reason: 用户要求记录每次发布和源码变更。
  - Purpose: 在主时间线登记 v1.3.1 发布。
- File path: `devLog/release.md`
  - Reason: 发布流程需要保留版本、资产和验证记录。
  - Purpose: 记录 v1.3.1 发布涉及的文件和后续构建结果。

## Bug Record

- Time: 2026-08-03 08:00
- Symptoms: 无新增缺陷；本次为正常版本发布。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest assembleRelease --console=plain --no-daemon`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\app-release.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`。
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.3.1.apk`
  - Size: `4821161`
  - SHA-256: `d79636cbdbcb1031aae4a6ccf412106744b2700b197cc74c4db2b3dd41a19ca2`
- GitHub Release 将在 commit 和 tag 推送后创建并上传 APK、`update.json`。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-08-02 - v1.3.0 源码版本升级

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 多平台直播接入完成，需要提升 Android 版本号。
  - Purpose: 将 `versionCode` 设置为 `10300`，将 `versionName` 设置为 `1.3.0`。
- File path: `CHANGELOG.md`
  - Reason: 需要记录五平台直播和服务端部署能力。
  - Purpose: 增加 v1.3.0 变更说明。
- File path: `README.md`
  - Reason: 当前 README 缺少平台直播服务部署和构建地址说明。
  - Purpose: 增加五平台直播说明、部署文档链接和 `TVBOX_PLATFORM_LIVE_SERVICE_URL` 构建示例。

## Bug Record

- Time: 2026-08-02
- Symptoms: 无新增缺陷。本次为源码版本升级和部署文档同步。
- Attempted fix: 不适用。
- Temporary solution: 本次暂不更新 `update.json`，避免 OTA 指向尚未发布的 v1.3.0 Release。

## Verification

- 使用 `TVBOX_PLATFORM_LIVE_SERVICE_URL=http://20.205.10.127:8868` 完成 Debug 构建参数验证。
- 未发布 GitHub Release，待后续正式发布时再更新 `update.json` 和 Release 资产。

## 2026-08-02 11:23 - OTA 更新地址切回 GitHub

## File Changes

- File path: `app/src/main/java/com/tvbox/app/data/AppUpdateRepository.kt`
  - Reason: 当前 OTA 更新检测仍然请求 Gitee 地址。
  - Purpose: 将更新清单地址切换为 GitHub raw 的 `main/update.json`。

- File path: `README.md`
  - Reason: OTA 地址、安装来源和发布流程仍包含 Gitee 的当前说明。
  - Purpose: 统一记录 GitHub OTA 清单和 GitHub Release APK 发布方式。

## Bug Record

- Time: 2026-08-02 11:23
- Symptoms: 应用和文档的当前 OTA 入口仍指向 Gitee。
- Attempted fix: 切换应用清单地址和 README 当前发布说明至 GitHub。
- Temporary solution: 无。

## Verification

- `:app:testDebugUnitTest`：通过。
- 活动项目代码、README 和 `update.json` 中的当前 OTA 地址已核对为 GitHub。

## 2026-07-08 19:58 - 发布 v1.2.10

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 需要发布包含启动权限、直播手势和播放器颜色调整的正式版本。
  - Purpose: 将版本号升级到 `1.2.10`，版本码升级到 `10210`。

- File path: `CHANGELOG.md`
  - Reason: 新版本需要记录用户可见更新内容。
  - Purpose: 增加 v1.2.10 更新说明。

- File path: `README.md`
  - Reason: 安装和发布示例需要跟随当前版本。
  - Purpose: 更新 APK 文件名、版本号、校验值和 Release 命令示例。

- File path: `update.json`
  - Reason: OTA 需要识别 v1.2.10 并下载对应 APK。
  - Purpose: 更新版本码、版本名、APK 地址、SHA-256、大小和更新说明。

- File path: `app/build/outputs/apk/release/TVBox-v1.2.10.apk`
  - Reason: GitHub Release 需要上传正式安装包。
  - Purpose: 保存 v1.2.10 release APK，供用户下载安装和 OTA 使用。

- File path: `app/build/outputs/apk/release/release-notes-v1.2.10.md`
  - Reason: GitHub Release 需要清晰的中文版本说明。
  - Purpose: 记录 v1.2.10 发布内容和验证结果。

- File path: `devLog/README.md`
  - Reason: 用户要求每次修改后记录做了什么、为什么做。
  - Purpose: 在主时间线登记 v1.2.10 发布。

- File path: `devLog/release.md`
  - Reason: 本次属于正式发布任务。
  - Purpose: 记录版本升级、发布资产、校验值和验证命令。

## Bug Record

- Time: 2026-07-08 19:58
- Symptoms: 无。本次为正常版本发布。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `./gradlew.bat testDebugUnitTest assembleRelease --console=plain`
  - Result: passed.
- `Get-FileHash app/build/outputs/apk/release/TVBox-v1.2.10.apk -Algorithm SHA256`
  - Result: `b74370f955f1741040267e3efc17c1a50e6750ddfd70be65325d779751eac2b3`.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`
## 2026-07-08 08:00 - 发布 v1.2.9

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 需要发布包含新 UI 风格的正式版本。
  - Purpose: 将版本号升级到 `1.2.9`，版本码升级到 `10209`。

- File path: `CHANGELOG.md`
  - Reason: 新版本需要记录用户可见更新内容。
  - Purpose: 增加 v1.2.9 更新说明，聚焦影院黑 + 活力绿 UI 风格。

- File path: `README.md`
  - Reason: 安装和发布示例需要跟随当前版本。
  - Purpose: 更新 APK 文件名、版本号、校验值和 Release 命令示例。

- File path: `update.json`
  - Reason: OTA 需要识别 v1.2.9 并下载对应 APK。
  - Purpose: 更新版本码、版本名、APK 地址、SHA-256、大小和更新说明。

- File path: `app/build/outputs/apk/release/TVBox-v1.2.9.apk`
  - Reason: GitHub Release 需要上传正式安装包。
  - Purpose: 保存 v1.2.9 release APK，供用户下载安装和 OTA 使用。

- File path: `app/build/outputs/apk/release/release-notes-v1.2.9.md`
  - Reason: GitHub Release 需要清晰的中文版本说明。
  - Purpose: 记录 v1.2.9 发布内容和验证结果。

- File path: `app/build/outputs/apk/release/update.json`
  - Reason: GitHub Release 附件需要携带对应版本 OTA 清单。
  - Purpose: 与根目录 `update.json` 保持一致，便于手动或备份发布。

- File path: `devLog/README.md`
  - Reason: 用户要求每次修改后记录做了什么、为什么做。
  - Purpose: 在主时间线登记 v1.2.9 发布。

- File path: `devLog/release.md`
  - Reason: 本次属于正式发布任务。
  - Purpose: 记录版本升级、发布资产、校验值和验证命令。

## Bug Record

- Time: 2026-07-08 08:00
- Symptoms: 无。本次为正常版本发布。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `./gradlew.bat testDebugUnitTest assembleRelease --console=plain`
  - Result: passed.
- `Get-FileHash app/build/outputs/apk/release/TVBox-v1.2.9.apk -Algorithm SHA256`
  - Result: `68f5c2e9b5763b4ab4b245f623932dd45d68e0ff51961c3ddf45548f2e048901`.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`
## 2026-07-01 18:09 - 接入 Gitee OTA

## File Changes

- File path: `app/src/main/java/com/tvbox/app/data/AppUpdateRepository.kt`
  - Reason: GitHub 直连和代理下载在电视盒子上速度不稳定，需要切换到国内可访问的 OTA 清单地址。
  - Purpose: 将应用更新检测地址改为 `https://gitee.com/zhen-xin/tv-box/raw/agent/update.json`。
- File path: `update.json`
  - Reason: OTA 清单需要随 Gitee 仓库同步，避免依赖 GitHub Release 的 `latest/download` 地址。
  - Purpose: 新增根目录更新清单，当前指向 Gitee Release 的 `TVBox-v1.2.8.apk`。
- File path: `README.md`
  - Reason: 发布流程需要说明 GitHub 与 Gitee 双远端、Gitee OTA 清单和 Gitee Release APK。
  - Purpose: 更新安装、OTA 和发布命令说明。
- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 Gitee OTA 接入索引。
- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录 OTA 地址切换原因。
  - Purpose: 记录 Gitee OTA 接入涉及的文件、原因和后续发布方式。

## Bug Record

- Time: 2026-07-01 18:09
- Symptoms: GitHub 下载慢，S3 存储不可用。
- Attempted fix: 改用 Gitee raw 承载 `update.json`，Gitee Release 承载 APK。
- Temporary solution: GitHub Release 继续作为备份发布渠道。

## Verification

- `Get-Content -Raw -Encoding UTF8 update.json | ConvertFrom-Json`
  - Result: passed. Root `update.json` is valid JSON.
- `.\gradlew.bat testDebugUnitTest --console=plain`
  - Result: passed.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`
## 2026-07-01 18:32 - 校正 Gitee v1.2.8 下载地址

## File Changes

- File path: `update.json`
  - Reason: Gitee Release tag 已改为 `v1.2.8`，OTA APK 地址需要与正式版本号保持一致。
  - Purpose: 将当前 OTA APK 地址设置为 `/releases/download/v1.2.8/TVBox-v1.2.8.apk`。
- File path: `devLog/release.md`
  - Reason: 发布流程需要记录本次 Gitee 链路验证结果。
  - Purpose: 记录 Gitee raw 清单和 APK 下载地址验证结果。

## Bug Record

- Time: 2026-07-01 18:32
- Symptoms: Gitee Release tag 已从 `1.28` 调整为 `v1.2.8`。
- Attempted fix: 将 `update.json` 中的 `apkUrl` 改回正式版本 tag `v1.2.8`。
- Temporary solution: 后续保持 Gitee Release tag 与应用版本一致。

## Verification

- `Invoke-WebRequest -Uri "https://gitee.com/zhen-xin/tv-box/raw/agent/update.json"`
  - Result: HTTP 200.
- `Invoke-WebRequest -Uri "https://gitee.com/zhen-xin/tv-box/releases/download/v1.2.8/TVBox-v1.2.8.apk" -Method Head`
  - Result: HTTP 200.
- `git ls-remote gitee "refs/tags/*"`
  - Result: `v1.2.8` tag exists on Gitee.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-07-01 18:03 - 撤回 S3 发布流程

## File Changes

- File path: `scripts/publish-release-assets.ps1`
  - Reason: S3 存储端上传不可用，继续维护 S3 上传脚本会增加发布复杂度。
  - Purpose: 删除 S3 发布脚本，避免后续发版误用不可用链路。
- File path: `README.md`
  - Reason: README 当前仍描述 S3 下载 APK 的流程，但实际链路不可用。
  - Purpose: 恢复为 GitHub Release 上传 APK 和 `update.json` 的说明。
- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入撤回 S3 发布流程索引。
- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录方案撤回原因。
  - Purpose: 记录 S3 发布脚本删除、README 恢复和后续 Gitee 方向。

## Bug Record

- Time: 2026-07-01 18:03
- Symptoms: S3 上传不可用，V4 鉴权返回 401，V2 尝试返回服务端 500。
- Attempted fix: 删除当前 S3 发布脚本和 README 中的 S3 发布说明。
- Temporary solution: 继续使用 GitHub Release；后续可切换到 Gitee 承载 OTA 清单和 APK。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-07-01 10:40 - S3 发布流程

## File Changes

- File path: `scripts/publish-release-assets.ps1`
  - Reason: GitHub Release 下载 APK 在电视盒子上速度不稳定，即使代理也可能很慢。
  - Purpose: 新增发布脚本，生成指向 S3 的 `update.json`，并内置 AWS Signature V4 上传能力，支持把 APK 上传到 S3、把 APK 和 `update.json` 上传到 GitHub Release。
- File path: `README.md`
  - Reason: 发布链路从单纯 GitHub 下载改为 GitHub 获取清单、S3 下载 APK。
  - Purpose: 说明 S3 本地配置、`update.json` 示例、DryRun、正式上传命令，以及无需安装 AWS CLI。
- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 S3 发布流程索引。
- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录脚本、文档和验证结果。
  - Purpose: 记录 S3 发布流程涉及的文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-07-01 10:40
- Symptoms: 无新增缺陷；本次为发布链路优化。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\publish-release-assets.ps1 -VersionName 1.2.8 -VersionCode 10208 -S3Bucket c68393c9e4fe40e88ec2a07527326176 -DryRun`
  - Result: passed. Generated S3 `apkUrl` and local `update.json`; upload was intentionally skipped.
- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\publish-release-assets.ps1 -VersionName 1.2.8 -VersionCode 10208`
  - Result: first run failed before upload because Windows PowerShell had not loaded `System.Net.Http`; script now loads the assembly explicitly before creating `HttpClient`.
- `powershell -NoProfile -ExecutionPolicy Bypass -File scripts\publish-release-assets.ps1 -VersionName 1.2.8 -VersionCode 10208 -NoAcl`
  - Result: upload reached S3 but the connection failed while streaming content; script now sends a byte array body with explicit `Content-Length`.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-07-01 09:36 - v1.2.8

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 发布新版本需要提高应用版本号，确保 OTA 能识别为可更新版本。
  - Purpose: 将 `versionCode` 升级到 `10208`，将 `versionName` 升级到 `1.2.8`。

- File path: `CHANGELOG.md`
  - Reason: 已完成的自定义视频接口、手机播放手势和首页滚动体验需要归档到正式版本。
  - Purpose: 新增 `v1.2.8 - 2026-07-01` 发布记录，并清空未发布条目。

- File path: `README.md`
  - Reason: README 中安装示例、OTA 示例和发布命令仍指向旧版本。
  - Purpose: 更新示例版本到 `v1.2.8` / `10208`，并同步 release APK 的 SHA-256 与大小。

- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 v1.2.8 发布索引。

- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录版本、资产和验证结果。
  - Purpose: 记录 v1.2.8 发布涉及的文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-07-01 09:36
- Symptoms: 无新增缺陷；本次为版本发布整理。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease --console=plain`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\TVBox-v1.2.8.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`.
- `git diff --check`
  - Result: passed. Only line-ending warnings were reported.
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.2.8.apk`
  - Size: `4721013`
  - SHA-256: `598bef37d28f16898991395ea2a89e092c6320908f82ca381852d4e1403ab030`
- GitHub Release upload will be performed after commit/tag so release assets match committed source.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-06-28 20:56 - v1.2.7

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 发布新版本需要提高应用版本号，确保 OTA 能识别为可更新版本。
  - Purpose: 将 `versionCode` 升级到 `10207`，将 `versionName` 升级到 `1.2.7`。

- File path: `CHANGELOG.md`
  - Reason: 设置页大模型配置和手机扫码配置能力需要归档到正式版本。
  - Purpose: 新增 `v1.2.7 - 2026-06-28` 发布记录，并清空未发布条目。

- File path: `README.md`
  - Reason: README 中安装示例、OTA 示例和功能说明仍指向旧版本。
  - Purpose: 更新示例版本到 `v1.2.7` / `10207`，并说明手机扫码配置模型名称和 API Key。

- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 v1.2.7 发布索引。

- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录版本、资产和验证结果。
  - Purpose: 记录 v1.2.7 发布涉及的文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-06-28 20:56
- Symptoms: 无新增缺陷；本次为版本发布整理。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest assembleDebug --console=plain`
  - Result: passed.
- `.\gradlew.bat assembleRelease --console=plain`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\TVBox-v1.2.7.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`.
- `git diff --check`
  - Result: passed. Only line-ending warnings were reported.
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.2.7.apk`
  - Size: `4671861`
  - SHA-256: `f1fb17d27f90ecd853382d103a004e03a44395d26d6c8e18d0ab6000763fb088`
- GitHub Release upload will be performed after commit/tag so release assets match committed source.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-06-28 17:35 - 覆盖发布 v1.2.6

## File Changes

- File path: `CHANGELOG.md`
  - Reason: 首页资源切换和 AI 焦点优化需要归入当前 v1.2.6 说明。
  - Purpose: 在 `v1.2.6 - 2026-06-28` 版本块补充本次覆盖发布内容。
- File path: `README.md`
  - Reason: 同一个 v1.2.6 APK 重新构建后 SHA-256 与大小发生变化。
  - Purpose: 同步 `update.json` 示例中的 `apkSha256` 和 `apkSize`。
- File path: `devLog/release.md`
  - Reason: 用户要求本次更新仍发布为 v1.2.6，不新增版本号。
  - Purpose: 记录同版本覆盖发布的产物信息和验证结果。

## Verification

- `.\gradlew.bat assembleRelease --console=plain`
  - Result: passed.
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.2.6.apk`
  - Size: `4622709`
  - SHA-256: `406bdea9a3b0a107790945d3bba1d79f81c46171f765068ef7a2c99feb4ac9e8`
- GitHub Release asset upload:
  - Will be performed after commit/tag update so assets match committed source.

## Bug Record

- Time: 2026-06-28 17:35
- Symptoms: 无新增缺陷；本次为同版本覆盖发布。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-06-28 17:01 - v1.2.6

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 发布新版本需要提高应用版本号，确保 OTA 能识别为可更新版本。
  - Purpose: 将 `versionCode` 升级到 `10206`，将 `versionName` 升级到 `1.2.6`。

- File path: `CHANGELOG.md`
  - Reason: 已完成的 AI 找片和语音修复需要归档到正式版本。
  - Purpose: 新增 `v1.2.6 - 2026-06-28` 发布记录，并清空未发布条目。

- File path: `README.md`
  - Reason: README 中安装示例、OTA 示例和发布命令仍指向旧版本。
  - Purpose: 更新示例版本到 `v1.2.6` / `10206`，并在构建后同步 release APK 的 SHA-256 与大小。

- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 v1.2.6 发布索引。

- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录版本、资产和验证结果。
  - Purpose: 记录 v1.2.6 发布涉及的文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-06-28 17:01
- Symptoms: 无新增缺陷；本次为版本发布整理。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest --console=plain`
  - Result: passed.
- `.\gradlew.bat assembleRelease --console=plain`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\TVBox-v1.2.6.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`.
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.2.6.apk`
  - Size: `4606325`
  - SHA-256: `3a375705659488a45e40dd20d9abb986b84c457518168351b6f29c5b2e762937`
- GitHub Release upload will be performed after commit/tag so release assets match committed source.

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`

## 2026-06-25 08:22 - v1.2.5

## File Changes

- File path: `app/build.gradle.kts`
  - Reason: 发布新版本需要提高应用版本号，确保 OTA 能识别为可更新版本。
  - Purpose: 将 `versionCode` 升级到 `10205`，将 `versionName` 升级到 `1.2.5`。

- File path: `CHANGELOG.md`
  - Reason: 已完成的播放管家和 OTA 权限改动需要归档到正式版本。
  - Purpose: 新增 `v1.2.5 - 2026-06-25` 发布记录，并清空未发布条目。

- File path: `README.md`
  - Reason: README 中安装示例、OTA 示例和发布命令仍指向旧版本。
  - Purpose: 更新示例版本到 `v1.2.5` / `10205`，并同步 release APK 的 SHA-256 与大小。

- File path: `devLog/README.md`
  - Reason: 用户要求开发记录放在 `devLog` 文件夹下。
  - Purpose: 在主时间线加入 v1.2.5 发布索引。

- File path: `devLog/release.md`
  - Reason: 发布流程是独立维护主题，需要记录版本、资产和验证结果。
  - Purpose: 记录 v1.2.5 发布涉及的文件、原因、目的和验证结果。

## Bug Record

- Time: 2026-06-25 08:22
- Symptoms: 无新增缺陷；本次为版本发布整理。
- Attempted fix: 不适用。
- Temporary solution: 不适用。

## Verification

- `.\gradlew.bat testDebugUnitTest --console=plain`
  - Result: passed.
- `.\gradlew.bat assembleRelease --console=plain`
  - Result: passed.
- `E:\Soft\Tools\AndroidSDK\build-tools\36.1.0\apksigner.bat verify --print-certs app\build\outputs\apk\release\TVBox-v1.2.5.apk`
  - Result: passed. Certificate DN: `CN=TVBox, OU=TVBox, O=TVBox, L=Unknown, ST=Unknown, C=CN`.
- Release asset:
  - APK: `app/build/outputs/apk/release/TVBox-v1.2.5.apk`
  - Size: `4573449`
  - SHA-256: `54a1d50f713d9b1d8dac2383d493c5f2b767dbc90980ae0e6f841d61a9c844ef`

## Navigation

- Master doc: `devLog/README.md`
- Branch doc: `devLog/release.md`
