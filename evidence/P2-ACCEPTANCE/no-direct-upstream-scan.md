# P2 出口门禁：Studio 无直连上游模型扫描（2026-12-28 集成者）

结论：**P2 新增/既有服务端生产装配路径不存在直连上游模型调用**；仅保留的 legacy `OpenAiCompatibleAiProvider` / `AnthropicAiProvider` 代码在生产装配下不可达（仅单测三参构造可开启），所有 Studio 生成/视觉/URL 链路与旧 `/studio/ai/*` 端点均经平台 `ModelGateway`。

## 1. 出站 HTTP / provider 扫描

- `flowengine-studio-infrastructure/.../infrastructure/ai/OpenAiCompatibleAiProvider.java`（`@Component implements AiProvider`，直接 `java.net.http.HttpClient` 调上游，legacy Studio 私有 provider 路径）。
- `flowengine-studio-infrastructure/.../infrastructure/ai/AnthropicAiProvider.java`（`@Component implements AiProvider`，同上）。
- `flowengine-studio-domain/.../domain/ai/AiHttpSupport.java`（legacy 地址校验/sanitize；仅被上述 provider 使用）。
- `flowengine-studio-application` 主源码无 `java.net.http.HttpClient`/`HttpRequest` 出站调用（除 `ai/url/UrlSecurityPolicy` 的 URL 解析/SSRF 校验）；`flowengine-studio-api` 无出站调用；`flowengine-server` 的 Studio 类无直连上游。
- AI-07 既有扫描记录：`evidence/STUDIO-AI-07/scan-studio-direct-upstream.log`（只命中 `StudioAiApplicationService` 的 `AiProviderRegistry` 构造参数与只读报错、`StudioModelGatewayClient` 注释）。

## 2. 生产装配不可达证明

- 生产 Bean 注入：`StudioAiApplicationService` 的 `@Autowired` 构造（L81-88）注入 `ObjectProvider<ModelGatewayActionPort>` 并取 `getIfAvailable()`；`ModelGatewayActionPort` 实现为 `@Service ModelGatewayActionService`（`flowengine-modules/flowengine-system/.../service/impl/ModelGatewayActionService.java:43-45`），故生产 `gatewayClient != null`。
- 所有对外方法在 `gatewayClient != null` 时走网关分支：`listAvailable`/`listManageable`/`testConnection`/`generateStreaming`（`StudioAiApplicationService.java:118-243`）。
- 未接入网关时（`gatewayClient == null`）：
  - 生产路径 `legacyProviderFallback=false` → `requireLegacyOrThrow()` 抛 `[MODEL_GATEWAY_UNAVAILABLE] Studio 未接入平台模型网关，禁止直连上游模型`；
  - `legacyProviderFallback=true` 只在兼容既有单测的三参构造（L91-95）出现，生产不装配该构造。
- 私有 provider 配置写操作一律拒绝：`saveConfig/deleteConfig/setEnabled` 抛 `[STUDIO_AI_PROVIDER_READONLY]`（L156-166）。
- 生成/视觉/URL 新链路均只依赖 `ModelGatewayStudioGenerationModelAdapter` / `ModelGatewayVisionClient` / `StudioModelGatewayClient`（经 `ModelGatewayActionPort`）。

## 3. 残留说明

- legacy 两个 provider 类与 `DefaultAiProviderRegistry` 仍在仓库（供 legacy 单测/回归使用），但在 Spring 生产装配下无调用路径；如需彻底移除属独立清理任务，不在 P2 门禁范围。
- 评测/冒烟 runner（`evidence/**/eval/*EvalRunner.java`）使用真实 `WorkAiModelGatewayAdapter` + `SysModelEndpointMapper` 代理构造单 ACTIVE 端点，等价走网关栈，不直连上游。
