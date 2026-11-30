# kkFileView 集成部署指南

kkFileView 是独立于本项目的第三方文档预览服务。**本仓库不再内置 kkFileView 源码，也不提供构建脚本**；
使用方需自行从上游官方仓库获取发行包、自行构建并独立部署。本指南说明如何把它接入 OA。

## 1. 组件边界

- OA 主应用只保存 kkFileView 的访问地址，通过 HTTP 调用 `GET {server-url}/onlinePreview?url=...`。
- kkFileView 进程由使用方独立运维，主应用不拉起、不关闭它（`kkfileview.auto-start=false`）。
- 预览能力可通过 `KKFILEVIEW_ENABLED=false` 整体关闭，关闭后 OA 走前端兜底预览 / 下载。
- 建议版本：上游最新稳定版。历史版本 5.0.2 曾出现 SSRF / 任意文件读取类漏洞，不建议新部署采用。

## 2. 获取与构建

1. 从 kkFileView 上游官方仓库获取所需版本的源码发行包或已发布的可执行包，核对许可文本
   （上游为 Apache-2.0），并按上游文档完成构建。
2. 构建产物放在独立部署目录，不要放进 OA 的部署目录；OA 仓库的 `kkfileview/` 目录已不再受版本控制。
3. 按上游要求安装 LibreOffice 等转换依赖；不需要 Office 预览时可省略。

## 3. 独立部署

### 3.1 部署位置

- kkFileView 与 OA 分机或分容器部署，使用内网地址互通。
- **不要把 8012 端口暴露到公网**。仅允许 OA 主机访问；在防火墙 / 安全组上按源 IP 限定。
- 容器部署时用服务名访问，例如 `http://kkfileview:8012`；不要用 `localhost`。

### 3.2 kkFileView 侧安全配置

在 kkFileView 自己的配置文件中确认：

| 配置项 | 要求 | 原因 |
| --- | --- | --- |
| `trust.host` | 保持默认值（解析为空集合，默认拒绝），或只填 OA 的固定 IP | 设为 `*` 会开放 SSRF 面 |
| `not.trust.host` | 显式配置内网地址黑名单（`127.0.0.1`、`10.0.0.0/8`、`192.168.0.0/16`、`169.254.0.0/16`） | 默认空集合时黑名单不生效 |
| `kk.ignore.ssl` | `false` | 防止远端源跳过证书校验 |
| `kk.enable.redirect` | `false` | 防止跟随跳转绕过主机校验 |
| `file.upload.disable` | `true` | OA 不需要上传通道 |

白名单改为 `*` 只适用于隔离测试环境，禁止用于生产。

### 3.3 启动方式示例

独立部署时由运维自行托管，例如 systemd：

```ini
[Unit]
Description=kkFileView
After=network.target

[Service]
WorkingDirectory=/opt/kkfileview
ExecStart=/usr/bin/java -jar /opt/kkfileview/kkFileView.jar
User=kkfileview
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

容器部署按上游镜像说明运行，并通过环境变量注入 `KK_TRUST_HOST` / `KK_NOT_TRUST_HOST`。

## 4. OA 侧配置

在 `application.yml` 或部署环境的环境变量中配置：

| 配置键 | 环境变量 | 默认值 | 说明 |
| --- | --- | --- | --- |
| `kkfileview.enabled` | `KKFILEVIEW_ENABLED` | `true` | 预览总开关 |
| `kkfileview.auto-start` | `KKFILEVIEW_AUTO_START` | `false` | 保持关闭，进程独立运维 |
| `kkfileview.server-url` | `KKFILEVIEW_SERVER_URL` | `http://localhost:8012` | 生产必须改为独立部署地址 |
| `kkfileview.url-policy.allowed-hosts` | `KKFILEVIEW_ALLOWED_HOSTS` | 空 | 允许交给 kkFileView 拉取的主机，多个逗号分隔；为空时只允许本地文件路径 |
| `kkfileview.url-policy.allow-internal-hosts` | `KKFILEVIEW_ALLOW_INTERNAL_HOSTS` | `false` | 白名单主机使用内网 / 环回地址时需显式开启 |
| `kkfileview.url-policy.allowed-local-roots` | `KKFILEVIEW_ALLOWED_LOCAL_ROOTS` | 空 | 限制本地文件路径的根目录；为空时不限制 |

OA 在生成 `?url=` 参数前会做来源校验：

- 无协议的本地路径：放行；配置 `allowed-local-roots` 时仅放行其下的路径。
- `http` / `https` URL：仅放行 `allowed-hosts` 中列出的主机；默认拒绝环回、链路本地与 RFC1918 地址。
- `file:` 等非 HTTP 协议、解析失败的主机、含换行的输入：一律拒绝。

因此即使文件记录被写入外部 URL，也不会形成 OA → kkFileView 的 SSRF 转发链。

示例：

```bash
export KKFILEVIEW_SERVER_URL=http://kkfileview:8012
export KKFILEVIEW_ALLOWED_HOSTS=files.example.com
export KKFILEVIEW_ALLOW_INTERNAL_HOSTS=false
```

## 5. 验证

1. 在 kkFileView 主机上确认 `http://<host>:8012/index` 返回正常页面。
2. 在 OA 上登录，调用 `GET /file/preview/status/kk`，确认 `enabled=true`、`available=true`。
3. 进入文件管理，预览 PDF / 图片 / 文本各一份，检查是否返回预览地址。
4. 关闭 OA 侧的 kkFileView 进程后再次查询状态接口，确认 `available=false` 且页面自动降级为前端预览 / 下载。
5. 在日志中搜索 `预览源未通过白名单校验`，确认外部 URL 被拒绝。

## 6. 故障排查

| 现象 | 排查方向 |
| --- | --- |
| 状态接口 `available=false` | OA 到 `server-url` 的网络连通性、kkFileView 进程、防火墙 |
| 预览报 403 | kkFileView 的 `trust.host` 是否把 OA 主机排除；OA 白名单是否漏配主机 |
| 中文文件名乱码 | 确认上游版本的 URL 编码设置，不要在 OA 侧二次解码 |
| Office 文件无法预览 | LibreOffice 是否安装并可被 kkFileView 进程用户调用 |
| 大文件预览失败 | 对比 `kkfileview.preview.max-file-size` 与转换文件大小上限 |

## 7. 升级

跟踪 kkFileView 上游安全公告；升级时先在隔离环境验证 OA 的 `?url=` 调用契约，再更新生产实例。
升级 kkFileView 不需要修改 OA 源码，只需核对本指南第 3.2 节的安全配置是否仍然生效。
