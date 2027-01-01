# TVBox 反馈服务与 Flexus 部署

本功能包括 TVBox 内直接填写、手机扫码打开的网页表单，以及仅通过 SSH 隧道访问的管理页。与电视源、影视源和 OTA 服务独立。

## Flexus 当前线上部署（2027-01-01 15:53）

| 用途 | 地址或位置 |
| --- | --- |
| 用户反馈 | `https://120.46.147.127/feedback/` |
| 公用提交上游 | `127.0.0.1:8870`，`tvbox-feedback@public.service` |
| 私有管理端 | `127.0.0.1:8871`，`tvbox-feedback@admin.service` |
| 服务、数据库 | `/opt/tvbox-feedback/feedback_service.py`、`/var/lib/tvbox-feedback/feedback.sqlite` |
| Caddy 配置 | `/etc/caddy/Caddyfile`、`/etc/caddy/tvbox-feedback-acme.caddy`、`/etc/caddy/tvbox-feedback-https.caddy` |
| 回退前快照 | `/var/backups/tvbox-feedback/Caddyfile.before-feedback`，恢复前核对之后有没有其他改动 |
| ACME | `/opt/tvbox-feedback/certbot-venv`、`/var/lib/tvbox-feedback-certbot/`、`/var/lib/tvbox-feedback-acme-webroot/` |
| 正式证书与续期 | `/etc/caddy/tvbox-feedback-tls/`；`tvbox-feedback-cert-renew.timer` 每 6 小时检查；续期成功后钩子验证证书与私钥并重载 Caddy |

裸 IP 客户端不发送 SNI 时，当前 Caddy 全局选项 `default_sni 120.46.147.127` 提供默认证书；不启用全站 HTTP 跳转，原 HTTP 电视清单沿用。ACME 已使用生产证书，续期模拟和重载钩子已通过，第一次自动生产续期尚未发生。

```powershell
# 管理页面：终端保持打开，浏览器访问 http://127.0.0.1:8871/
ssh -N -L 127.0.0.1:8871:127.0.0.1:8871 flexus
# 另开终端检查服务和续期
ssh flexus 'systemctl status tvbox-feedback@public.service tvbox-feedback@admin.service tvbox-feedback-cert-renew.timer --no-pager'
ssh flexus 'journalctl -u tvbox-feedback-cert-renew.service -n 30 --no-pager'
# 签名包显式接入线上地址
.\gradlew.bat '-PTVBOX_FEEDBACK_URL=https://120.46.147.127/feedback/' :app:assembleRelease
```

公网只代理 `/feedback/`、`/feedback/api/captcha`、`/feedback/api/submit`。已核验 HTTPS 页面默认空类型，空类型提交被拒绝、明确选择后入库，后台可标记已关闭；公网根路径返回 404，旧 HTTP 电视清单返回 200。

## 用户流程与保存范围

- 电视与手机均从「设置 → 问题反馈」进入独立分类。电视默认手机扫码，也可切换直接填写；手机默认直接填写。
- 类型：影视播放、电视直播、平台直播、应用与操作、功能建议、其他。必填类型、正文与验证码，联系方式选填。提交成功返回 `FB-…` 编号，用户无需注册；没有公开反馈列表或公开查询接口。
- App 只传已展示的版本和设备模式，以及用户填写的内容；不要在反馈中填写账号密码、接口密钥等信息。扫码的版本与模式属于电视端随链接传入的上下文，网页不采集手机型号或标识。SQLite 反馈表不存 IP，限频表只存短期用的带密钥摘要，不要为反馈路由记录请求体。
- 图形验证码有效 5 分钟，提交校验时一次性消费。应用保留失败时的正文；网页验证码错误或限流后也保留表单，可稍后重试。保留原每 10 分钟每 IP 最多取 40 次验证码、尝试 12 次提交及全局上限。成功入库额外按同一 IP 限制：最少间隔 60 秒，任意连续 10 分钟内最多 3 条。网页与 App 共用规则，超限返回 HTTP 429 和 `Retry-After`。成功限频与反馈写入在同一个 SQLite 事务，限频表只存带密钥的 IP 摘要和时间，并在后续请求中清理过期记录。轻量验证码和限频用于首版防滥用，不应视作强防机器人方案。
- 后台默认显示待处理，按状态、类型、应用版本过滤，支持处理中、已修复、已关闭、无效／垃圾。修复版本仅用于已修复，关闭原因／重复反馈编号等可填内部备注；详情展示最近状态变更，保留原反馈。
- 日常整理反馈时只查询「待处理」（`status=new`），不读取其他状态的记录，也不主动修改状态。

## 本地验证（不需要外部依赖）

在仓库目录运行：

```powershell
python -B -m unittest discover -s scripts/tvbox-feedback -v
New-Item -ItemType Directory -Force app/build/outputs/feedback-qa | Out-Null
$db = 'app/build/outputs/feedback-qa/local-feedback.sqlite'
python -B scripts/tvbox-feedback/feedback_service.py public --db $db
```

第二个终端在相同目录运行：

```powershell
python -B scripts/tvbox-feedback/feedback_service.py admin --db app/build/outputs/feedback-qa/local-feedback.sqlite
```

手机表单的本机预览：`http://127.0.0.1:8870/feedback/`；本机管理：`http://127.0.0.1:8871/`。使用 Android 模拟器调试时，构建 Debug 可传 `-PTVBOX_FEEDBACK_URL=http://10.0.2.2:8870/feedback/` 验证应用内直填。此地址并非真实手机可扫码访问的地址，扫码验收需部署后用实际 HTTPS 地址进行。仅调试包允许本机或模拟器回环 HTTP，正式签名包不允许降级为普通 HTTP。

## Flexus 部署前确认

1. 确认 SSH、可用存储、Python 3.10+、端口占用、现有 Caddy 配置和备份。计划使用 `/opt/tvbox-feedback`、`/var/lib/tvbox-feedback` 和回环端口 `8870`（公开提交服务的上游）、`8871`（管理）。两个回环端口都不应在安全组或防火墙中公开。
2. 需要一个被 Android 和手机浏览器信任的 HTTPS 地址。若继续使用裸 IP，该 IP 也必须有客户端信任且匹配的证书；不能把现有 HTTP 电视列表地址直接拿来接收反馈。
3. 把 `scripts/tvbox-feedback/feedback_service.py` 上传为 `/opt/tvbox-feedback/feedback_service.py`，保持 root 所有、服务用户只读。`tvbox-feedback@.service` 放入 `/etc/systemd/system/`。创建仅用于服务的系统用户和组 `tvbox-feedback`（不授予登录 shell）。运行 `systemctl daemon-reload`，再 `systemctl enable --now tvbox-feedback@public.service tvbox-feedback@admin.service`。
4. 在现有可信 HTTPS 站点中，仅将 `/feedback/*` 转给 `127.0.0.1:8870`，保持路径原样；**不代理管理端口**。下面是 Caddy 路由片段，不可直接覆盖现有站点：

```caddyfile
handle /feedback/* {
    reverse_proxy 127.0.0.1:8870 {
        header_up X-TVBox-Client-IP {remote_host}
    }
}
```

该片段假设 Caddy 直接面对客户端；前面若有代理，先核实可信代理和真实客户端地址的取法，不信任客户端自填的头。代理需覆盖 `X-TVBox-Client-IP` 并有请求超时；`wsgiref` 回环服务适用于首版低流量，应在外部代理之后运行，不要直接对公网暴露。部署前对实际配置运行 `caddy validate --config /etc/caddy/Caddyfile`，通过后再 reload。公网验证只覆盖提交端、不能访问管理页，并回归验证原电视清单仍可访问。

## 打包、管理与停用

- 部署并验证后，构建时传 `-PTVBOX_FEEDBACK_URL=https://实际主机/feedback/`，也可用构建环境变量或 `local.properties` 配置同名变量；这是公开地址，不是密钥。主工程构建默认使用已部署的 Flexus HTTPS；派生包可覆盖为自己的服务，显式配置空值可停用反馈网络请求。停用时仍能打开填写界面，但无法取验证码、生成二维码或发送。
- 管理后台依赖 SSH 身份认证和回环访问，不额外建公开账号。管理员在本机运行 `ssh -N -L 127.0.0.1:8871:127.0.0.1:8871 flexus` 后，浏览器打开 `http://127.0.0.1:8871/`。只对可信管理员主机使用，服务不适合在有不受信任的本地用户的服务器上直接共享管理端口。
- 数据保存在 `/var/lib/tvbox-feedback/feedback.sqlite`，使用 SQLite 一致性备份（或停止两个服务后备份），限制备份访问。隐私说明、保留期限和备份频率由站点维护者在上线前确认。停用只移除反馈代理路由并停用两个服务，不删除数据库、不改电视源。

语法参考：Caddy 官方 `handle` 和 `reverse_proxy` 指令文档（现网配置仍须单独验证）。
