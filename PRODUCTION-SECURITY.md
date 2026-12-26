# 生产部署安全基线

随源码分发的密钥、口令与演示账号一律视为已公开。生产部署按本清单注入环境变量，
不要把本地兜底值带入任何对外环境。

## 1. 密钥自检与 fail-fast

`ProdSecretGuard` 在启动期检查 6 类敏感配置：JWT 签名密钥、文件下载签名密钥、OSS 签名密钥、
数据源口令、Actuator BasicAuth 口令、OnlyOffice 回调验签密钥。口令类同时检查环境变量是否注入
及配置值是否仍为源码内的兜底字面量。

- prod 等 profile 默认 `FLOWENGINE_ENFORCE_SECRETS=true`：只要存在弱配置即拒绝启动。
  是否强制由配置显式决定，不再通过 `spring.profiles.active` 隐式判断。
- dev profile 在 `application-dev.yml` 显式覆盖为 `false`，本地用公开兜底密钥开箱即用；
  这是唯一默认放行的 profile，**禁止用于任何对外部署**。
- 隔离演示环境（非 dev profile）可设 `FLOWENGINE_ENFORCE_SECRETS=false` 降级为日志留痕，并配置日志告警规则。
- 老部署只设置了 `SECURITY_STRICT_PROD_SECRETS` 时仍生效（兼容别名），新变量优先。

本地开发使用 dev profile 的公开兜底值时，直接启动即可：

```bash
mvn -pl flowengine-server spring-boot:run
```

要在本地验证严格模式（预期拒绝启动），显式覆盖：

```bash
FLOWENGINE_ENFORCE_SECRETS=true mvn -pl flowengine-server spring-boot:run
```

## 2. 必须注入的环境变量

| 环境变量 | 用途 | 生成方式 |
| --- | --- | --- |
| `SA_TOKEN_JWT_SECRET_KEY` | 登录态 JWT 签名 | `openssl rand -hex 32` |
| `FLOWENGINE_PREVIEW_TOKEN_SECRET` | 文件下载免登录验签 | `openssl rand -hex 32` |
| `OSS_ACCESS_SECRET` | 临时访问 URL 签名 | `openssl rand -hex 32` |
| `WORKAI_AI_EMBED_SECRET` | 页面嵌入令牌签名（`AiOpenAppService`）；载荷里的 userId/tenantId 被直接信任，泄露即可冒充任意用户与租户 | `openssl rand -hex 32` |
| `WORKAI_AI_SECRET` | AI 模型 API Key 落库加密（AES-256-GCM）；**无默认值**，未注入时加解密直接抛 `AiSecretUnavailableException` | `openssl rand -hex 32` |
| `JWT_SECRET` 或 `ONLYOFFICE_JWT_SECRET` | OnlyOffice 回调验签，须与 Document Server 同值 | `openssl rand -hex 32` |
| `SPRING_DATASOURCE_URL` / `SPRING_DATASOURCE_USERNAME` / `SPRING_DATASOURCE_PASSWORD` | 业务库连接 | 最小权限账号 + `sslmode=verify-full` |
| `DB_PASSWORD_KEY` | 加密 `sys_database_connection.password` | `openssl rand -hex 32` |
| `SPRING_REDIS_HOST` / `SPRING_REDIS_PASSWORD` | Redis 连接 | 强随机口令 |
| `ACTUATOR_BASIC_PASSWORD` | Actuator BasicAuth | `openssl rand -hex 24` |
| `SNAIL_JOB_TOKEN` | 调度中心接入令牌 | 由调度中心生成 |
| `FILE_COVER_CONVERTER_TOKEN` | 封面转换容器鉴权，须与 `LIBREOFFICE_CONVERTER_TOKEN` 一致 | `openssl rand -hex 32` |
| `ADMIN_USER` / `ADMIN_PASSWORD` | 初始管理员账号 | 首次登录后立即改密 |
| `MAXKEY_CLIENT_SECRET` 等第三方 OAuth 客户端密钥 | 启用对应登录方式时必填 | 由第三方平台生成 |

密钥长度不低于 32 字节；同一密钥不得跨环境复用。环境变量未注入时启动失败是预期行为，
不要通过修改 yml 默认值绕过。

## 3. 加固开关

| 配置 / 环境变量 | 默认值 | 说明 |
| --- | --- | --- |
| `FLOWENGINE_ENFORCE_SECRETS` | `true`（dev profile 为 `false`） | 弱密钥 fail-fast；dev 默认放行，隔离环境可显式设 `false` |
| `TENANT_WRITE_GUARD_MODE` | `enforce` | 无租户上下文的写操作返回 403；`log` 仅为显式观察期 |
| `FLOWENGINE_TRUSTED_PROXY_NETS` | 空（仅环回） | 反向代理网段；不配置则忽略 `X-Forwarded-For`，同出口 IP 共用一个限流桶 |
| `KKFILEVIEW_ENABLED` | `true` | 不需要预览时显式关闭 |
| `KKFILEVIEW_SERVER_URL` | `http://localhost:8012` | 指向独立部署的 kkFileView，禁止把 8012 暴露到公网 |
| `KKFILEVIEW_ALLOWED_HOSTS` | 空 | 交给 kkFileView 的 `?url=` 主机白名单，为空时仅允许本地文件路径 |
| `KKFILEVIEW_ALLOW_INTERNAL_HOSTS` | `false` | 显式允许内网 / 环回主机时再开启 |
| `KKFILEVIEW_ALLOWED_LOCAL_ROOTS` | 空 | 限制交给 kkFileView 的本地根目录，为空时不限制路径 |

反向代理部署必须配置可信代理网段，否则 IP 维度限流会因取不到真实客户端 IP 而失准。
配置多个网段时用逗号分隔，例如 `127.0.0.1/32,10.12.0.0/16`。

## 4. 权限与外围组件

- `database:sql:*`、`database:conn:*` 权限仅授予可信 DBA 角色，不得下放给普通业务账号。
  新建连接测试默认拒绝环回、链路本地与 RFC1918 目标；确需连内网库时设
  `database.conn.allow-internal-host=true`，并限制到指定网段。
- 匿名端点清单与复核记录见 [`ANONYMOUS-ENDPOINTS.md`](./ANONYMOUS-ENDPOINTS.md)。
  新增 `@SaIgnore` 必须同步登记，CI 会校验。
- kkFileView 不随本仓库分发，使用方自行下载官方发行包并独立部署。
  集成、网络与白名单配置见 [`KKFILEVIEW-INTEGRATION.md`](./KKFILEVIEW-INTEGRATION.md)。
- WebTransport 自签证书不入库；本地生成脚本见
  [`script/security/generate-webtransport-cert.sh`](./script/security/generate-webtransport-cert.sh)。
  生产应使用正式证书并配置 `IM_WEBTRANSPORT_SSL_KEY_PATH` / `IM_WEBTRANSPORT_SSL_CERT_PATH`。
- 管理口、Actuator 与 API 文档不得直接暴露公网；生产建议设
  `API_DOCS_ENABLED=false`、`KNIFE4J_PRODUCTION=true`。
