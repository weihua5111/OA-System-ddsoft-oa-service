# 匿名端点清单

本清单覆盖源码中全部 `@SaIgnore` 端点。新增匿名端点必须同步登记，CI 会校验清单与源码一致。
「风险控制手段」是代码已有或应当保持的约束；标记「待复核」的条目需在下一轮复核中补充业务结论。

| 标识（文件#类.方法） | 路径 | 用途 | 匿名必要性 | 风险控制手段 | 最近复核日期 |
| --- | --- | --- | --- | --- | --- |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/AdminSsoAuthController.java#AdminSsoAuthController.login` | `/fe/sso/admin/api/login` | 后台单点登录入口 | 登录前无法持有会话 | 票据验签、凭据校验、刷新令牌轮换 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/AdminSsoAuthController.java#AdminSsoAuthController.verify` | `/fe/sso/admin/api/verify` | 后台单点登录入口 | 登录前无法持有会话 | 票据验签、凭据校验、刷新令牌轮换 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/AdminSsoAuthController.java#AdminSsoAuthController.logout` | `/fe/sso/admin/api/logout` | 后台单点登录入口 | 登录前无法持有会话 | 票据验签、凭据校验、刷新令牌轮换 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/AdminSsoAuthController.java#AdminSsoAuthController.refresh` | `/fe/sso/admin/api/refresh` | 后台单点登录入口 | 登录前无法持有会话 | 票据验签、凭据校验、刷新令牌轮换 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/business/DeviceAttestationController.java#DeviceAttestationController.challenge` | `/fe/business/device-attest/challenge` | 设备证明挑战与环境登记 | 设备 enrolment 发生在登录之前 | nonce 时效、时间戳偏移、设备指纹校验 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/recruit/RecruitPostController.java#RecruitPostController.publicList` | `/fe/oa/recruit/post/public/list` | 公开招聘列表与详情 | 招聘门户面向未登录访客 | 只读数据、分页上限、字段白名单 | 2026-11-30 |
| `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/recruit/RecruitPostController.java#RecruitPostController.publicDetail` | `/fe/oa/recruit/post/public/{id}` | 公开招聘列表与详情 | 招聘门户面向未登录访客 | 只读数据、分页上限、字段白名单 | 2026-11-30 |
| `flowengine-asset-api/src/main/java/org/flowengine/asset/api/controller/AssetOpenV1Controller.java#AssetOpenV1Controller.assets` | `/asset/open/v1/assets` | 资产对外开放 REST API（列表/详情/建单） | 外部系统使用 API Key 而非 OA 登录态调用 | X-Api-Key/X-Api-Secret 鉴权、scope 校验（asset.read / bill.write）、401 拒绝、全量调用审计、建单申请人取调用方兜底 | 2026-12-25 |
| `flowengine-asset-api/src/main/java/org/flowengine/asset/api/controller/AssetOpenV1Controller.java#AssetOpenV1Controller.assetDetail` | `/asset/open/v1/assets/{id}` | 资产对外开放 REST API（列表/详情/建单） | 外部系统使用 API Key 而非 OA 登录态调用 | X-Api-Key/X-Api-Secret 鉴权、scope 校验（asset.read / bill.write）、401 拒绝、全量调用审计、建单申请人取调用方兜底 | 2026-12-25 |
| `flowengine-asset-api/src/main/java/org/flowengine/asset/api/controller/AssetOpenV1Controller.java#AssetOpenV1Controller.createBill` | `/asset/open/v1/bills` | 资产对外开放 REST API（列表/详情/建单） | 外部系统使用 API Key 而非 OA 登录态调用 | X-Api-Key/X-Api-Secret 鉴权、scope 校验（asset.read / bill.write）、401 拒绝、全量调用审计、建单申请人取调用方兜底 | 2026-12-25 |
| `flowengine-common/flowengine-common-sse/src/main/java/org/flowengine/common/sse/controller/SseController.java#SseController.close` | `${sse.path}/close` | 关闭 SSE 连接 | 连接可能先于会话失效而关闭 | 仅按连接 ID 释放资源、不读取业务数据 | 2026-11-30 |
| `flowengine-dataquery-api/src/main/java/org/flowengine/dataquery/api/controller/DataQueryOpenController.java#DataQueryOpenController.config` | `/data-query/open/{code}` | 开放数据查询配置与查询 | 对外数据接口按接口码授权 | 接口码鉴权、SQL 白名单、返回行数上限 | 2026-11-30 |
| `flowengine-dataquery-api/src/main/java/org/flowengine/dataquery/api/controller/DataQueryOpenController.java#DataQueryOpenController.query` | `/data-query/open/{code}/query` | 开放数据查询配置与查询 | 对外数据接口按接口码授权 | 接口码鉴权、SQL 白名单、返回行数上限 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/admin/ScanUploadController.java#ScanUploadController.upload` | `/admin/file_upload/scan/upload` | 表单附件扫码上传的手机端入口 | 手机扫二维码时没有 OA 会话，也不依赖我们的 App | 一次性令牌（10 分钟、仅存 Redis）、令牌只能上传不能读文件、单会话 10 个文件、每令牌每分钟 20 次限流、与统一上传同一套文件安全校验、模块固定 form | 2026-12-15 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/filemanager/FeFileManagerController.java#FeFileManagerController.anonShareInfo` | `/fe/file-manager/share/anon/info` | 匿名分享信息、子项与下载 | 分享链接供外部访问 | 分享令牌校验、有效期、下载审计 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/filemanager/FeFileManagerController.java#FeFileManagerController.anonShareChildren` | `/fe/file-manager/share/anon/children` | 匿名分享信息、子项与下载 | 分享链接供外部访问 | 分享令牌校验、有效期、下载审计 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/filemanager/FeFileManagerController.java#FeFileManagerController.anonShareDownload` | `/fe/file-manager/share/anon/download` | 匿名分享信息、子项与下载 | 分享链接供外部访问 | 分享令牌校验、有效期、下载审计 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OaOfficeCollabController.java#OaOfficeCollabController.handshake` | `/fe/file/office/collab/handshake` | 协同房间握手与快照 | relay 与前端进房时无登录态 | 共享密钥、房间权限、短时效票据 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OaOfficeCollabController.java#OaOfficeCollabController.snapshot` | `/fe/file/office/collab/snapshot/{room}` | 协同房间握手与快照 | relay 与前端进房时无登录态 | 共享密钥、房间权限、短时效票据 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OaOfficeCollabController.java#OaOfficeCollabController.saveSnapshot` | `/fe/file/office/collab/snapshot/{room}` | 协同房间握手与快照 | relay 与前端进房时无登录态 | 共享密钥、房间权限、短时效票据 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OfficeEditorCallbackController.java#OfficeEditorCallbackController.callback` | `/fe/file/office/callback` | OnlyOffice 文档回调 | Document Server 无法登录 OA | 回调 JWT 验签、状态白名单、下载源校验 | 2026-11-30 |
| `flowengine-filemanager-api/src/main/java/org/flowengine/filemanager/web/office/OfficeFileDownloadController.java#OfficeFileDownloadController.downloadDocument` | `/fe/file/office-download/document` | 服务端文档下载 | OnlyOffice 服务端到服务端的通道 | HMAC 验签、时效限制、文件大小上限 | 2026-11-30 |
| `flowengine-im-application/src/main/java/org/flowengine/application/im/web/ImTransportController.java#ImTransportController.sseConnect` | `/fe/im/transport/sse/connect` | IM SSE 连接建立 | 握手阶段尚未建立会话 | 连接票据校验、来源白名单 | 2026-11-30 |
| `flowengine-indicator-api/src/main/java/org/flowengine/indicator/api/controller/MetaController.java#MetaController.health` | `/api/health` | 指标源连通性探针 | 登录页需探测后端可用性 | 只返回健康状态、不返回业务数据 | 2026-11-30 |
| `flowengine-meeting-api/src/main/java/org/flowengine/meeting/api/controller/SigninController.java#SigninController.check` | `/api/meeting/signin/check` | 会议扫码签到链接校验 | 扫码落地页手机端无 OA 会话 | 签到码派生校验、状态门禁、只读会议摘要 | 2026-12-19 |
| `flowengine-meeting-api/src/main/java/org/flowengine/meeting/api/controller/SigninController.java#SigninController.signin` | `/api/meeting/{id}/signin` | 会议扫码签到提交 | 扫码落地页手机端无 OA 会话 | 匿名强制校验签到码、同名去重、状态门禁 | 2026-12-19 |
| `flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/SysLoginSettingsController.java#SysLoginSettingsController.getSettings` | `/system/loginSettings` | 登录页模板与设置 | 登录页渲染先于认证 | 只读配置、不含凭据 | 2026-11-30 |
| `flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/SysLoginSettingsController.java#SysLoginSettingsController.getTemplate` | `/system/loginSettings/template/{templateId}` | 登录页模板与设置 | 登录页渲染先于认证 | 只读配置、不含凭据 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/AccessController.java#AccessController.qr` | `/reservation/qr/{dynamicToken}` | 预约二维码、核销与结账 | 被邀请人扫码前无 OA 会话 | 动态 token、一次性核销、订单状态校验 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/AccessController.java#AccessController.verify` | `/reservation/access/verify` | 预约二维码、核销与结账 | 被邀请人扫码前无 OA 会话 | 动态 token、一次性核销、订单状态校验 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/AccessController.java#AccessController.checkout` | `/reservation/access/checkout` | 预约二维码、核销与结账 | 被邀请人扫码前无 OA 会话 | 动态 token、一次性核销、订单状态校验 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/ExternalController.java#ExternalController.sendCode` | `/reservation/external/send-code` | 访客/应聘人员发码、登录、下单 | 外部人员在登录前完成流程 | 发码频次限制、手机号脱敏、IP 维度限流 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/ExternalController.java#ExternalController.login` | `/reservation/external/login` | 访客/应聘人员发码、登录、下单 | 外部人员在登录前完成流程 | 发码频次限制、手机号脱敏、IP 维度限流 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/ExternalController.java#ExternalController.orders` | `/reservation/external/orders` | 访客/应聘人员发码、登录、下单 | 外部人员在登录前完成流程 | 发码频次限制、手机号脱敏、IP 维度限流 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/ExternalController.java#ExternalController.apply` | `/reservation/external/apply` | 访客/应聘人员发码、登录、下单 | 外部人员在登录前完成流程 | 发码频次限制、手机号脱敏、IP 维度限流 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/PortalController.java#PortalController.config` | `/reservation/portal/config` | 预约门户配置与复制 | 白标门户面向未登录访客 | 只读配置、敏感字段过滤 | 2026-11-30 |
| `flowengine-reservation-api/src/main/java/org/flowengine/reservation/api/controller/PortalController.java#PortalController.copy` | `/reservation/portal/copy` | 预约门户配置与复制 | 白标门户面向未登录访客 | 只读配置、敏感字段过滤 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AdminWebController.java#AdminWebController.getSystemInfo` | `/admin/system/info` | 管理端系统信息 | 登录页展示版本信息 | 仅公开版本号、不含拓扑或凭据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.login` | `/auth/login` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.loginByGet` | `/auth/login` | GET 误用登录端点的明确提示 | 前端/浏览器直接打开 GET /auth/login 时应得到明确提示而不是 401 | 不执行登录、不读写任何业务数据，固定返回 405 提示 | 2026-12-25 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.authBinding` | `/auth/binding/{source}` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.logout` | `/auth/logout` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.refresh` | `/auth/refresh` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.register` | `/auth/register` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/AuthController.java#AuthController.tenantList` | `/auth/tenant/list` | 登录、绑定、登出、刷新、注册、租户列表 | 这些操作发生在登录之前 | 密码错误计数锁定、验证码、刷新令牌轮换 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/CaptchaController.java#CaptchaController.smsCode` | `/resource/sms/code` | 短信、邮件、图形验证码 | 取码发生在登录之前 | 短信 1 分钟频次、邮件按邮箱分键、图形验证码校验 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/CaptchaController.java#CaptchaController.emailCode` | `/resource/email/code` | 短信、邮件、图形验证码 | 取码发生在登录之前 | 短信 1 分钟频次、邮件按邮箱分键、图形验证码校验 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/CaptchaController.java#CaptchaController.imageCaptcha` | `/api/oauth/captcha/image` | 短信、邮件、图形验证码 | 取码发生在登录之前 | 短信 1 分钟频次、邮件按邮箱分键、图形验证码校验 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/CaptchaController.java#CaptchaController.getCode` | `/auth/code` | 短信、邮件、图形验证码 | 取码发生在登录之前 | 短信 1 分钟频次、邮件按邮箱分键、图形验证码校验 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/IndexController.java#IndexController.index` | `/` | 首页静态入口 | 首页对未登录访客开放 | 不返回业务数据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/SsoAuthController.java#SsoAuthController.login` | `/sso/api/login` | SSO 登录、校验、登出、用户信息 | SSO 回调时无本地会话 | 票据签名、state 校验、一次性票据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/SsoAuthController.java#SsoAuthController.verify` | `/sso/api/verify` | SSO 登录、校验、登出、用户信息 | SSO 回调时无本地会话 | 票据签名、state 校验、一次性票据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/SsoAuthController.java#SsoAuthController.logout` | `/sso/api/logout` | SSO 登录、校验、登出、用户信息 | SSO 回调时无本地会话 | 票据签名、state 校验、一次性票据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/SsoAuthController.java#SsoAuthController.getUserInfo` | `/sso/api/user/info` | SSO 登录、校验、登出、用户信息 | SSO 回调时无本地会话 | 票据签名、state 校验、一次性票据 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/sso/SsoTicketController.java#SsoTicketController.createTicket` | `/sso/createTicket` | SSO 票据创建与交换 | 未登录时换取本地会话 | 短时效、一次性票据、签名校验 | 2026-11-30 |
| `flowengine-server/src/main/java/org/flowengine/web/controller/sso/SsoTicketController.java#SsoTicketController.exchangeTicket` | `/sso/exchangeTicket` | SSO 票据创建与交换 | 未登录时换取本地会话 | 短时效、一次性票据、签名校验 | 2026-11-30 |
| `flowengine-workflow-api/src/main/java/org/flowengine/workflow/web/controller/ExternalUseController.java#ExternalUseController.anonApplyStep` | `/workflow/external/anon/apply` | 匿名流程申请与表单配置 | 外部申请人在登录前提交 | 表单字段白名单、频率限制、敏感字段过滤 | 2026-11-30 |
| `flowengine-workflow-api/src/main/java/org/flowengine/workflow/web/controller/ExternalUseController.java#ExternalUseController.anonStart` | `/workflow/external/anon/start` | 匿名流程申请与表单配置 | 外部申请人在登录前提交 | 表单字段白名单、频率限制、敏感字段过滤 | 2026-11-30 |
| `flowengine-workflow-api/src/main/java/org/flowengine/workflow/web/controller/StepSettingChangeStreamController.java#StepSettingChangeStreamController.stream` | `/workflow/step/setting/stream` | 步骤设置变更推送 | 前端监听配置变化 | 仅推送状态、需复核是否可收窄为登录可见 | 2026-11-30 |
| `flowengine-workflow-api/src/main/java/org/flowengine/workflow/web/controller/WorkflowMiscController.java#WorkflowMiscController.health` | `/workflow/misc/health` | 流程服务健康检查 | 登录前后均需探测可用性 | 只返回健康状态、不暴露版本信息 | 2026-11-30 |
| `flowengine-workai-api/src/main/java/org/flowengine/workai/api/controller/AiOpenController.java#AiOpenController.hook` | `/workai/hooks/{key}` | 自动化 Webhook 触发入口 | 外部系统回调无法持有 OA 登录态，凭不可猜测的 webhookKey 触发 | webhookKey 校验、仅已启用且 triggerType=WEBHOOK 的自动化可触发、input <= 4000 字、绑定 POST | 2026-12-25 |

## 复核要求

- 每次修改鉴权规则时同步核对本清单，确认匿名端点仍有必要且控制手段有效。
- 对外服务类端点（预约、访客、招聘、匿名流程）必须保持 IP / 手机号 / 邮箱维度的频次限制。
- 新增 `@SaIgnore` 未登记时，`python3 scripts/security/check_anonymous_endpoints.py` 会失败。
