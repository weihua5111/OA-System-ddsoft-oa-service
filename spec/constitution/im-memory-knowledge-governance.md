# IM 域 Memory / Knowledge 治理声明（N-07）

> 适用范围：`D2-IM` 对应 5 条 IM AI 原生 Action（`im.conversation.context`、`im.conversation.summary`、
> `im.message.todo.extract`、`im.message.sensitive.check`、`im.reply.draft`）及 2 条投影 Action
> （`d2207.query`、`d2207.save`）、对象 `D2ImMessage`、事件 `D2ImReplyDrafted`。
> 依据：v5 架构 §2.6 角色边界宪法、§9.5 写入分级开放与兜底门禁，
> `spec/ontology/D2ImMessage.json` 中 `content` 的 `pii: true` 标记与 `context_providers` 声明。

## 1. Memory 范围（memory_scope）

- **不建立跨会话、跨用户的对话记忆库**。IM 会话事实唯一来源是既有确定性领域服务
  `ImMessageApplicationService.getChatHistory` 与 `ImSensitiveWordService`，由 `D2ActionDelegateImpl`
  委派（`im.context` / `im.sensitive.check`）；AI 侧不缓存消息正文。
- 单次 Action 调用周期内仅允许在堆内持有归一化参数、当前会话查询结果列表与 `requestKey`；
  请求返回即释放，**不跨请求持久化**，最长 300 秒。
- 唯一持久化投影为 `sys_d2_ai_projection`（幂等重放与草稿投影）与 `sys_event_outbox`
  （`D2ImReplyDrafted` 事件）；二者均按 `tenantId` 隔离，且只存投影摘要与事件载荷，不另建 Memory 副本。
- 人工接管时携带的会话 ID、已填槽位、规则结果、`traceId` 仅在本次页面交互与审计链中传递，
  不写入 Agent 长期记忆。

## 2. Knowledge 范围（knowledge_scopes）

| 类别 | 唯一来源 | 用途 |
|---|---|---|
| 对象语义 | `spec/ontology/D2ImMessage.json` | 属性、敏感标记、状态迁移（`ACTIVE → DRAFT → PENDING_REVIEW → ACTIVE`） |
| 指标口径 | `spec/ontology/metrics/im.conversation.message_count.json`、`im.reply.draft.count.json`、`im.sensitive.intercept_count.json` | 会话消息量、草稿数、敏感拦截数，页面/Agent/评测唯一口径 |
| 术语口径 | `spec/ontology/glossary/im_conversation_summary.json`、`im_reply_draft.json`、`im_sensitive_intercept.json` | 摘要、草稿、敏感拦截定义 |
| 可执行规则 | `spec/ontology/rules/im.todo.extraction.json`、`im.reply.no_auto_send.json`、`im.sensitive.block.json` | 待办识别、禁止自动外发、敏感与注入拦截 |
| 事实来源 | `ImMessageApplicationService.getChatHistory`、`ImSensitiveWordService`、`D2ImActionPort` | 会话上下文、敏感词判定、草稿投影，禁止模型直接陈述业务事实 |

- 知识范围仅限租户内已登记契约与真实领域服务；外部语料、演示数据不得写入。
- `summary` / `todos` 均基于 `context` 的同一会话数据派生，不引入第二套统计口径；
  低置信度待办（`confidence=0.7`）固定标记 `needsConfirmation=true`，只作为候选提示，不自动创建业务待办。

## 3. TTL 与保留期

| 数据类别 | TTL / 保留期 |
|---|---|
| 请求内参数与查询结果 | 单次请求结束即释放，最长 300 秒 |
| 幂等记录（`sys_d2_ai_projection.request_key`） | 86400 秒，与 Action Manifest `idempotency.ttl_seconds` 一致 |
| Outbox 事件 `D2ImReplyDrafted` | 180 天，与 Event Envelope `retention_days` 一致 |
| 审计留痕 | 按租户审计策略保留，不可篡改 |
| 业务消息正文 | 以既有 IM 业务表为准，沿用领域归档/撤回策略 |

## 4. 隔离与门控

- 全部 Action Policy 强制 `resource.tenantId == subject.tenantId`，权限码 `portal:layout:query`；
  会话上下文由 `getChatHistory(sessionId, sessionType, ...)` 按既有成员/租户范围裁剪，越权返回空集或拒绝。
- `D2ImMessage.content` 标记 `pii: true`；`summary.highlights` 截断至 120 字，`todos.text` 限制 120 字，
  `draft` 内容限制 4000 字且经 `im.sensitive.block` 检查，禁止 XSS / 脚本注入载荷进入投影。
- 写入分级由 `ImAiNativeGovernanceProperties` 收敛：`G0` 仅 L0 查询，`G1` 开放 L1 草稿，
  `G2` 仅增加确认型写入；`im.message.send` 始终位于 `disabled-actions`，Agent 通道禁止自动外发。
- 一键关闭（`IM_AI_NATIVE_ENABLED=false`）时所有 IM AI Action 返回 `D2_IM_AI_DISABLED`，
  传统 `/wecom` 聊天链路不受影响。

## 5. 删除策略

- 租户注销或权限回收时，按 `tenantId` 清理请求缓存、幂等缓存与投影检索数据；
  业务消息与审计/Outbox 历史遵循不可篡改留痕要求，不物理删除审计记录。
- `requestKey` 到期后自动失效，重放不再命中旧投影；草稿可编辑、可放弃，未确认前不产生外发消息。
- 人工接手后，页面上下文随会话切换清空，不跨会话保留 AI 提示或草稿提示。
