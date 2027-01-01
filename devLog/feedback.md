# 问题反馈

## 2027-01-01 20:21 - 播放说明前置与待处理反馈整理范围

- `FeedbackSettings.kt`、`feedback_service.py`：App 扫码／直填和扫码网页中，将播放排查说明放到填写入口或表单之前，默认可见；影视默认线路注明由项目从网络收集整理，单条异常先换线，多条失败检查网络、DNS 和网关；电视默认线路单独说明。遥控快捷键仍可折叠查看，提交流程和限频未改。
- `test_feedback_service.py`：验证播放说明在表单前直接显示、快捷键折叠。反馈部署文档注明日常只查待处理（`status=new`）。网页改动仅提交本地，未部署 Flexus，未修改反馈状态。

## 2027-01-01 17:58 - 反馈成功提交限频与扫码文案精简

- `feedback_service.py`：App 和网页共用成功提交限频。同一 IP 60 秒冷却、滚动 10 分钟最多成功 3 条；原验证码与提交尝试限额不变。成功计数与反馈入库使用同一 SQLite 事务；限频用 IP 摘要，重启不丢失当前窗口计数。
- `test_feedback_service.py`：覆盖真实间隔边界、跨固定桶窗口、不同 IP、网页和 API 共用限制及重启。10 项服务端测试通过。Flexus 公网实测首条 HTTP 201、立即再次提交 HTTP 429（`Retry-After: 60`），测试数据已经记为已关闭，原电视源 HTTP 200。滚动 3 条上限在受控时间测试，未在生产环境刷满。
- `FeedbackSettings.kt`：去掉扫码页的「无需连接同一 WiFi」，保留二维码和「用手机扫码填写」。320 项 Android 单测、Release 关键 Lint、签名和 16 KB 对齐通过。签名包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-feedback-qr-copy-test-release.apk`，6150996 字节，SHA-256 `3ee927204346d0f323598d6f39245ea906b2b8e1a5975d412ad3e8c9583bc993`。未安装、未做设备 UI 实测或正式发布。

## 2027-01-01 17:38 - 问题反馈改为设置一级分类

- `SettingsWorkspace.kt`、`SettingsScreen.kt`：电视设置左栏新增「问题反馈」并移除「更新与关于」内的旧入口。焦点留在分类栏，按右键或确认可进入反馈操作；扫码标签可用左键回到分类栏。
- `MobileSettings.kt`：手机设置首页「系统」分组新增同级「问题反馈」，打开独立页，默认直填。
- `FeedbackSettings.kt` 保留扫码、必选类型提示和发送流程。部署说明同步新入口；不修改 Flexus 服务。
- 320 项 Android 单测、Release 关键 Lint、证书及 16 KB 对齐通过。签名包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-feedback-category-test-release.apk`，6150996 字节，SHA-256 `9d8b721141fbc25c3906666374a24fbc5a58344dd17c3cbf0bdb5c1ea9ca3f78`；接入现有 Flexus 反馈接口。未安装、未做设备界面测试、未发布。

## 2027-01-01 17:32 - 突出反馈类型下拉框

- `FeedbackSettings.kt`：直接填写中的类型仍不预选，展示「反馈类型（必选）」、描边、绿色「请选择反馈类型」和下拉箭头；选中后展示类型名称。遥控器打开菜单时聚焦当前项或首项，聚焦不等于选中。
- 当其他字段填写有效而类型未选时，点发送会将类型选择框滚进视野并打开列表，不发送请求，已有填写保留；服务器、扫码网页和验证码规则未改。
- 320 项 Android 单测、Release 关键 Lint、证书及 16 KB 对齐通过。签名包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-feedback-type-picker-test-release.apk`，6150996 字节，SHA-256 `55e3e4c9aa76b02b05cb9d16346b29374758559e8b7937f3d5a78589b2dbdb61`；接入原 Flexus 反馈地址。未安装或做设备 UI 走查，未发布。

## 2027-01-01 15:53 - 类型不预填及 Flexus 部署

- `FeedbackSettings.kt` 和 `feedback_service.py`：初始类型无值；App 未选择不能发送，服务端拒绝空类型。网页刷新验证码与表单出错会保留已主动选中的类型。
- Flexus 已上线 `https://120.46.147.127/feedback/`，Certbot 5.12.1 在独立虚拟环境运行，生产裸 IP 证书与模拟续期／重载均验证通过。通过 Caddy `default_sni` 支持不发送 SNI 的 IP 客户端；公网上仅放行反馈表单和两个 API。管理端口 8871 仅回环；从公网提交合成反馈后在私有管理端标记已关闭，保留测试痕迹。原 `/tvbox/result.txt` 返回 200（36833 字节），原电视频道定时器未改。
- 320 项 Android 单测、7 项服务端测试、Release 关键 Lint、正式签名及 16 KB 对齐通过。签名测试包 `app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-feedback-flexus-test-release.apk`，6150996 字节，SHA-256 `171f78c16ab3b6df571d926fb66c03379ba7598e5ac9776a71213d20c760e74f`；已写入线上 HTTPS 地址。未安装到 ADB、未实机扫码、未发布。

## 2027-01-01 15:36 - 首版实现与本地验证

- `SettingsScreen.kt` / `SettingsWorkspace.kt` / `FeedbackSettings.kt`：新增反馈入口和双模式表单，电视默认扫码，手机默认直填；返回恢复电视焦点。表单必填分类、正文和验证码，联系方式选填；失败保留正文，成功显示反馈编号。
- `FeedbackRepository.kt` / `app/build.gradle.kts`：应用与二维码使用同一个配置来源；正式包仅允许可信 HTTPS，调试可用本机模拟器 HTTP。不自动上传日志、账号或接口地址。
- `scripts/tvbox-feedback/`：独立 Python/SQLite 公开提交与管理端；验证码 5 分钟、单次消费，服务端限流；管理端仅回环和 SSH 隧道，支持状态筛选、修复版本、内部备注及状态历史。未更改 Flexus、电视源、影视源或 OTA。
- `docs/TVBox-反馈服务部署.md`：说明测试、反向代理、HTTPS、SSH 私有管理和备份。320 项 Android 单测、6 项服务端测试、回环 HTTP 提交与管理隔离检查、Release 关键 Lint、证书与 16 KB 对齐通过。未做 ADB 界面及实际手机扫码实测，未提交或发布。
- 签名预览包：`app/build/outputs/tvbox-test-apks/TVBox-v1.5.3-feedback-preview-test-release.apk`，1.5.3（10503），6150996 字节，SHA-256 `e232bd1ac1a1c3eb69a266aec6dbb6e09ec268723ac9789bb56e4c7f47adf3f7`。不含线上反馈 URL，仅预览页面。
- [返回主日志](README.md)
