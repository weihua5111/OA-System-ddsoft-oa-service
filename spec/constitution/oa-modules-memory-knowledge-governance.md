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
