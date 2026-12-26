# D5 Memory/Knowledge 治理声明（N-07）

> 适用范围：`D5-PM-CORE`、`D5-PM-RISK-BUDGET`、`D5-TASK-ACCEPTANCE`、`D5-OKR-ALIGNMENT`、
> `D5-OKR-REVIEW-SCORE`、`D5-INDICATOR-GOVERNANCE`、`D5-INDICATOR-ASK-ANOMALY`、`D5-REPORT-INSIGHT`
> 对应的 24 条 D5 Action 与 15 个 `D5*` ObjectType。
> 依据：`spec/constitution/architecture.md` 与 `spec/ontology/` 中已登记的对象敏感级别及字段 `pii`/`sensitive` 标记。

## 1. Memory 范围（memory_scope）

- 仅允许在单次 Action 调用周期内缓存归一化参数、草稿预览结果与幂等键摘要；**不跨租户、不跨用户持久化对话记忆**。
- QUERY 类 Action 的结果集仅在请求响应内使用，不写入 Agent 长期记忆；DRAFT 类草稿在人工确认前仅以 `requestKey` 关联预览态。
- 草稿与确认状态以业务表与 Outbox 事件为准（如 `D5ProjectPlanDrafted`、`D5TaskBreakdownDrafted`、`D5OkrScoreSuggested`、`D5ReportSubscribed`），不另建记忆副本。

## 2. Knowledge 范围（knowledge_scopes）

- 仅引用租户内已登记对象与语义契约：`spec/ontology/metrics/`、`spec/ontology/glossary/`、`spec/ontology/rules/` 中 D5 条目及对应真实业务表（`pm_project`、`pm_risk`、`pm_budget_item`、`collab_task`、`collab_task_acceptance`、`fe_okr_objective`、`fe_okr_relation`、`fe_okr_review`、`fe_okr_score`、`ind_indicator`、`ind_lineage_edge`、`ind_series_value`、`ind_ops_ingest`、`pm_daily_snapshot`、`ind_subscription`）。
- 指标问答与异常归因只引用 `ind_indicator`、`ind_series_value` 与确定性口径公式，并附来源引用；禁止将演示数据或外部未授权语料写入知识范围。

## 3. TTL 与保留期

| 数据类别 | TTL / 保留期 |
|---|---|
| 请求内参数与查询缓存 | 单次请求结束即释放，最长 300 秒 |
| 草稿预览态（按 `requestKey`） | 86400 秒（与 Action `idempotency.ttl_seconds` 一致） |
| 幂等记录与审计留痕 | 按租户审计策略保留，事件 Outbox 保留 180 天（与 Event `retention_days` 一致） |
| 业务状态数据 | 以真实业务表为准，按领域归档/迁移策略处理 |

## 4. 隔离

- 所有 24 条 Action 均为 `data_scope: "tenant"`，Policy condition 强制 `resource.tenantId == subject.tenantId`。
- Memory 与 Knowledge 查询必须携带 `tenantId` 与主体权限码；`requires_confirmation=true` 的 L2/L3 写操作与 `requires_human_approval=true` 的 L3 写操作不得由 Agent 自动执行（`agent_allowed=false`）。
- `pii=true` / `sensitive=true` 字段（如负责人姓名、金额、评分、订阅接收人）按 ObjectType 标记裁剪与脱敏，仅对具备相应权限的主体可见。

## 5. 删除策略

- 租户或用户注销/权限回收时，按 `tenantId`/`userId` 清理对应草稿预览态、幂等缓存与检索索引；业务表与审计记录遵循不可篡改留痕要求，不物理删除审计与 Outbox 历史事件。
- 草稿过期（`requestKey` TTL 到期）后自动失效，重新调用按新幂等键处理，不复用旧预览态。
