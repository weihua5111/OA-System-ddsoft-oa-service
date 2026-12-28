# 六个业务模块 AI 原生 Memory/Knowledge 治理声明（N-07）

适用 Feature：`CALENDAR-RILI`、`HELP-DOCS`、`FILEMANAGER`、`INFO-PORTAL`、`DATAQUERY`、`OKR-DASHBOARDS`。
声明人：chenweihua（20261227）。性质：N-07 为 attestation_only 门禁，本文件为人工设计声明，需语义负责人评审确认。

## 1. 范围（Memory Scope / Knowledge Scope）

- **Memory**：本批六个模块的 AI 原生入口（`/rili-calendar`、`/help-docs`、`/filemanager/filemanager`、
  `/info/portal`、`/data-query/list`、`/okr/dashboards`）**不写入任何对话记忆、摘要或长期记忆**。
  所有 Action 均为确定性领域服务的直通调用（`calendar.event.*` → `OaCalendarAppService`；
  `helpdocs.*` / `file.*` → `SystemConfigApplicationService` / `FeFileQueryService` / `FeFileOperationService`；
  `infoportal.*` → `InfoArticleService`；`dataquery.*` → `DataQueryManageService` / `DataQueryOpenService`；
  `okr.*` / `d50301.*` / `d50302.*` → `flowengine-system` 的 D5 能力服务），无模型生成内容落库。
- **Knowledge**：模块的"知识"仅指其业务数据在**当前租户内、按当前登录用户的既有权限与数据范围**
  的只读查询结果（`context_providers`：`calendar.event.list`、`file.list`、`helpdocs.doc.list` 等）。
  查询结果不进入向量库、不建独立检索索引、不跨请求缓存。

## 2. TTL

- 不落库 ⇒ 无持久化 TTL；单次请求返回的结果在响应结束后即丢弃（TTL = 0）。
- 幂等投影 `sys_d2_ai_projection` 仅存写动作结果摘要（用于 `requestKey` 重放），保留期为业务数据生命周期，
  不包含对话上下文与模型输出。

## 3. 租户/用户隔离

- 所有 Action 经 Action Gateway 的 `TenantIsolationGuard` 取当前 `tenantId`，领域服务查询/更新均带
  `tenant_id` 条件；`requirePermission` 校验 Manifest 声明的权限码。
- 可见范围复用领域服务既有口径（文件=本人/公开/显式授权；日程=所有者∪协同人；门户=门户可见范围与审核态；
  数据查询=管理端权限 + 开放查询配置的启用/期限/频率规则；OKR=看板读动作的租户维度 + 应用服务数据范围）。
- `sys_d2_ai_projection` 与 `sys_event_outbox` 均按 `tenant_id` 落库，Outbox 投递以 `correlation_id=requestKey` 关联。

## 4. 删除策略

- 因不存储记忆/知识副本，无独立删除残留；业务数据被删除（如日程删除、文件移入回收站、文章删除）后，
  下一次查询即不可见。
- 若后续引入摘要缓存或知识向量化，必须先更新本声明并补充 TTL、隔离与删除同步策略，再升版本。

## 5. 与 N-07 的关系

本文件仅作为 N-07 的设计声明证据，不替代业务口径评审（`manualRemainder`：范围、TTL、隔离与删除策略属声明，
无自动推导来源，须语义负责人确认）。

## 6. 流程模块（D3-WORKFLOW-MODEL / D3-WORKFLOW-INSTANCE / D3-WF-AI-ORCH / WORKFLOW-RUNTIME）

适用 Feature：`D3-WORKFLOW-MODEL`、`D3-WORKFLOW-INSTANCE`、`D3-WF-AI-ORCH`、`WORKFLOW-RUNTIME`。
声明人：d3-workflow-team（20261228）。性质：N-07 为 attestation_only 门禁，本小节为人工设计声明，需语义负责人评审确认。

### 6.1 范围（Memory Scope / Knowledge Scope）

- **Memory**：
  - 流程 AI 编排（`d30103.save` / `d30103.act`）：仅保存 `D3WfAiOrchestration` 的 `DRAFT`/`AI_DRAFT` 编排草案、自然语言编排会话与仿真结果
    （按 `tenantId + bizKey` 归属），发布或废弃后不再作为记忆召回，不写入用户级长期偏好。
  - 流程实例运行层（`workflow.*`）：仅保留当前会话内的待办/已办/我发起的/流程详情上下文摘要与用户待确认参数，
    用于单次意图解析与确认；不落长期对话记忆，会话结束即丢弃。一次性确认令牌按 `sys_d3_confirmation` 既有有效期过期作废。
- **Knowledge**：
  - 流程模型定义、步骤/变量、已发布模型、流程实例、当前步骤与审批意见，仅在**当前租户内、按当前登录用户的既有权限与参与关系**
    （发起人 / 当前办理人 / 参与人，对应 `workflow:task:query`、`workflow:step:edit`、`workflow:task:reject`、`workflow:task:forward`、
    `ai:workflow:list/add/publish`）只读检索。
  - 查询结果不进入跨租户向量库、不建独立检索索引、不跨请求缓存；模型/实例上下文由 `context_providers`
    （`workflow.model.context`、`workflow.instance.context`、`workflow.ai_orch.context`、`tenant.context` 等）按请求装配。

### 6.2 TTL

- 运行层会话上下文不落库：TTL = 0（单次请求结束即丢弃）；一次性确认令牌按既有有效期（默认短时）自动过期。
- 流程 AI 编排草案与仿真上下文保留 30 天（不晚于业务数据生命周期，可配置），发布/废弃后转为业务数据不再参与记忆召回。
- 幂等投影与 Outbox 按 `requestKey` 保留 86400 秒（幂等窗口），不含自然语言对话原文与模型输出。

### 6.3 租户/用户隔离

- 所有 `d30101.*` / `d30102.*` / `d30103.*` / `workflow.*` Action 经 Action Gateway 的 `TenantIsolationGuard` 取当前 `tenantId`，
  领域服务查询/条件更新均带 `tenant_id` 条件；进程内 Memory 键包含 `tenantId` 与当前 `userId`。
- 运行层动作 `data_scope=tenant_and_participant`：待办/已办/我发起的/流程详情仅返回当前用户为办理人或发起人的数据；
  转办禁止自转办，撤回仅发起人可执行。模型/编排管理端查询按租户维度过滤。
- `sys_event_outbox` 与审计按 `tenant_id` 落库，`correlation_id=requestKey` 关联；跨租户请求返回 `D3_NOT_FOUND`。

### 6.4 删除/遗忘策略

- 流程实例撤回/删除或流程模型废弃后，其运行层会话上下文与摘要立即不可见；不保留独立记忆副本。
- AI 编排草案删除/作废时同步清理其草稿索引与会话上下文（逻辑删除或物理清理均可），不再进入任何检索或记忆召回。
- 支持按租户或用户触发遗忘：删除会话记忆与草稿索引；审计与 Outbox 记录按合规保留期留存，但仅用于审计追溯、不用于记忆召回。
- 若后续引入向量化知识或长期摘要，必须先更新本小节并补充 TTL、隔离与删除同步策略，再升版本。

### 6.5 权限裁剪

- 上下文注入与知识检索按当前用户权限与参与关系裁剪：无权访问的流程实例、流程模型与审批意见不进入上下文或模型可见范围。
- 写路径：L3 动作（`d30101.publish`、`d30102.decide`、`d30102.transfer`、`d30103.act`、`workflow.task.approve`、
  `workflow.task.reject`、`workflow.task.transfer`、`workflow.instance.withdraw`）必须人工确认/审批且 `agent_allowed=false`；
  L2 `workflow.instance.start` 必须确认；Agent 不可代签确认令牌。
- 本小节仅作为 N-07 的设计声明证据，不替代业务口径评审（`manualRemainder`：范围、TTL、隔离与删除策略属声明，
  无自动推导来源，须语义负责人确认）。
