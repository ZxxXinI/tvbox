# Flexus 电视频道清单维护

本文只说明 TVBox「电视 → TVBox 默认源」的频道清单，不涉及首页影视源 `sources.json`、自定义电视源或斗鱼等平台「直播」。Flexus 和 Azure 只发布清单，不代理频道视频流；播放时设备访问清单里的线路。

| 用途 | 位置 |
| --- | --- |
| Flexus 主清单 | `http://120.46.147.127/tvbox/result.txt` |
| Azure 备用、旧版继续使用 | `http://20.205.10.127:8787/tvbox/result.txt` |
| Flexus 上游 | `https://raw.githubusercontent.com/yanghanhanyingshi/iptv/main/result.txt` |
| 同步脚本 | `/opt/tvbox-tv-playlist/sync_hls.py`（入口）、`hls_health.py`（检测）、`sync.py`（原子落盘） |
| 已发布缓存 | `/srv/tvbox-tv-playlist/result.txt` |
| 同步服务和定时器 | `tvbox-tv-playlist.service`、`tvbox-tv-playlist.timer` |
| Caddy 路由和迁移前快照 | `/etc/caddy/Caddyfile`、`/etc/caddy/Caddyfile.before-tvbox-tv-20261226T092931Z` |

## 自动更新与回退

- Flexus 在 UTC 00:00、06:00、12:00、18:00 运行同步（北京时间 08:00、14:00、20:00、次日 02:00）。每轮从完整上游重新下载、去重和检测，通过门槛后才原子替换 `result.txt`；其他情况保留原清单，日志进 systemd journal。
- 含迁移改动的客户端依次尝试 Flexus、Azure、原有第三备用。单个服务器请求最多 12 秒；主清单请求失败或解析不到频道才尝试下一地址，不合并多份默认清单。若清单能加载但某个频道播不出来，由播放器按频道换线，不会因为单个频道失败改读 Azure 清单。
- 已发布旧包仍指向 Azure，不会自动改请求地址。Azure 的服务和 timer 本次没有停用或修改。

## HLS 检测与发布规则

- 同一 URL 只检查一次，同一频道内去重，不删除不同频道共享的地址。仅发布返回有效 HLS 清单的线路；不读视频分片，不保证实播。保留分组、频道与线路标签，无有效线路的频道不发布；每轮重测，因此线路恢复后可以重新加入。
- 全局最多 24 条并行，按初始主机最多 4 条；扫描上限 23 分钟，systemd 总上限 26 分钟。只请求清单引用的公网线路及受校验的 HTTP(S) 重定向，不输出线路 URL。任务使用较低优先级，64 MiB 内存软上限和 96 MiB 硬上限。
- 全表和「央视卫视」组分别必须达到上游与旧清单频道数较大值的 75%，且全表至少有 3 个频道。覆盖不足、扫描不全或超时则保留原清单。可用内存低于 48 MiB 或系统内存压力 `full avg10` 达到 10% 时跳过本轮。
- 备份路径：`/var/backups/tvbox-tv-playlist/20261231-0919-hls/` 保存旧 unit 与原 `result.txt`。回退仅需暂停该 timer 和 service，恢复同名 unit 与清单（清单用同目录临时文件原子替换），运行 `systemctl daemon-reload` 后重新启动 timer。无需调整 Caddy 或 Azure。
- 部署前只读基准：4,949 条去重线路中 1,060 条返回有效清单，覆盖 64/72 个频道，耗时 264.87 秒。首次上线触发日志为 `deferred`，因资源压力保留原列表；基准数不是实际线上列表内容。 2026 年 12 月 31 日北京时间 10:48 手动重跑成功，首次公网发布 798 条有效地址、覆盖 62/72 个频道，耗时 324.58 秒（含下载和发布）。

## 检查与手动同步

先 `ssh flexus`；如直连 SSH 抖动而 Azure 可达，可临时用 `ssh -J azure flexus`（仅用于运维，不是客户端流量路径）。在 Flexus 上执行：

```bash
systemctl status caddy tvbox-tv-playlist.timer --no-pager
systemctl list-timers tvbox-tv-playlist.timer --no-pager
systemctl start tvbox-tv-playlist.service
journalctl -u tvbox-tv-playlist.service -n 30 --no-pager
curl -fsS -o /dev/null -w '%{http_code} %{size_download} bytes\n' http://127.0.0.1/tvbox/result.txt
sha256sum /srv/tvbox-tv-playlist/result.txt
```

另在客户端网络检查公网地址，不能仅凭服务器回环成功就认定公网所有网络可达。

## 维护与回滚

- 本地版本见 [`scripts/tvbox-tv-playlist/`](../scripts/tvbox-tv-playlist)。初次安装脚本会先同步并验证可读，再备份、验证并重载 Caddy；发现已存在相同路由时会停止，不覆盖。平时升级同步逻辑只替换 `/opt/tvbox-tv-playlist/sync.py` 并手动启动服务验证，不重跑初装脚本。
- 如果要下线 Flexus 清单，先比较现有 Caddyfile 与迁移前快照。若快照之后无其他改动，可以恢复该快照；有其他改动则只移除 `/tvbox/result.txt` 的 `handle`。先用 `caddy validate --adapter caddyfile --config <候选文件>` 验证，再替换并 `systemctl reload caddy`；随后再次检查 `/tvbox/sources.json`。按需 `systemctl disable --now tvbox-tv-playlist.timer`，不必删除缓存或 Azure 服务。

## 首次部署验证

2026-12-26 从客户端网络完整取得两个公网清单，均返回 HTTP 200，均有 2374 条 HTTP(S) 线路记录（不是不同频道数）。去除 BOM 和行尾差异后内容一致。Flexus 原有的 `/tvbox/sources.json` 也返回 HTTP 200。此次验证为清单下载与回退逻辑，不等同于频道逐条实播。
