# 伙伴域 Memory/Knowledge 治理声明（N-07）

> 适用范围：`PARTNER-INFO` 对应的 6 条伙伴域 Action（`partner.info.list`、`partner.info.detail`、
> `partner.info.stats`、`partner.admission.list`、`partner.admission.review`、`partner.info.status.transit`）
> 与 2 个 ObjectType（`FePartner`、`FePartnerAdmission`）。
> 依据：`spec/constitution/architecture.md` 与 `spec/ontology/FePartner.json`、`spec/ontology/FePartnerAdmission.json`
> 中已登记的对象敏感级别及字段 `pii`/`sensitive` 标记。

## 1. Memory 范围（memory_scope）

- 仅允许在单次 Action 调用周期内缓存归一化参数、查询结果集与幂等键摘要；**不跨租户、不跨用户持久化对话记忆**。
- 4 条 QUERY 类 Action（`partner.info.list` / `partner.info.detail` / `partner.info.stats` / `partner.admission.list`）
  的结果集仅在请求响应内使用，不写入 Agent 长期记忆。
- 2 条 L3 COMMAND 类 Action（`partner.admission.review` / `partner.info.status.transit`）在人工确认前不产生任何
  持久化记忆；确认后以业务表（`fe_partner` / `fe_partner_admission`）与 Outbox 事件
  （`PartnerAdmissionReviewed` / `PartnerStatusTransited`）为准，不另建记忆副本。

## 2. Knowledge 范围（knowledge_scopes）

- 仅引用租户内已登记对象与语义契约：`spec/ontology/metrics/`（`partner.info.qualified_rate`、
  `partner.admission.pending_count`）、`spec/ontology/glossary/`（`partner_status_transit`、
  `partner_admission_review`）、`spec/ontology/rules/`（`partner.info.status.transition_valid`、
  `partner.admission.review.requires_submitted`）及对应真实业务表（`fe_partner`、`fe_partner_admission`）。
- 伙伴统计问答只引用 `partner.info.stats` 的确定性口径（`total` / `qualified` / `pending` / `expiring` / `amount`），
  并附来源引用；禁止将演示数据或外部未授权语料写入知识范围。
- 数据范围由 `PartnerDataScopeResolver` 收敛（`scope` 参数），Knowledge 查询不得绕过数据范围直接读全表。

## 3. TTL 与保留期

| 数据类别 | TTL / 保留期 |
|---|---|
| 请求内参数与查询缓存 | 单次请求结束即释放，最长 300 秒 |
| 幂等记录（`sys_action_invocation.request_key`） | 86400 秒（与 Action `idempotency.ttl_seconds` 一致） |
| 审计留痕与事件 Outbox | 事件 Outbox 保留 180 天（与 Event `retention_days` 一致）；审计记录按租户审计策略保留 |
| 业务状态数据 | 以 `fe_partner` / `fe_partner_admission` 为准，按领域归档/迁移策略处理 |

## 4. 隔离

- 6 条 Action 的 Policy condition 均强制 `resource.tenantId == subject.tenantId`；
  `partner.info.detail` 额外要求 `partner.scope in subject.dataScope`。
- Memory 与 Knowledge 查询必须携带 `tenantId` 与主体权限码；`requires_confirmation=true` 且
  `requires_human_approval=true` 的 L3 写操作 `agent_allowed=false`，不得由 Agent 自动执行。
- `pii=true` / `sensitive=true` 字段（如 `legalPerson`、`address`、`ownerName`、`bankAccount`、`creditCode`、
  `registerCapital`、`annualAmount`、`riskScore`、`reviewBy`、`formData`、`score`）按 ObjectType 标记裁剪与脱敏，
  仅对具备相应权限的主体可见。

## 5. 删除策略

- 租户或用户注销/权限回收时，按 `tenantId`/`userId` 清理对应查询缓存、幂等缓存与检索索引；
  业务表与审计记录遵循不可篡改留痕要求，不物理删除审计与 Outbox 历史事件。
- 幂等键过期（`requestKey` TTL 到期）后自动失效，重新调用按新幂等键处理，不复用旧幂等记录。
- 业务表删除沿用既有逻辑删除（`del_flag`），不做物理删除；伙伴退出（`exited`）为终态，保留历史可追溯。
