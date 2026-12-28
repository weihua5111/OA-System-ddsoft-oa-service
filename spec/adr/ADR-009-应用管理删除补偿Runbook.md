# ADR-009 应用管理删除补偿 Runbook

- 状态：已登记（供 spec/actions/app.delete.json、spec/actions/app.classify.delete.json 的 `compensation` 字段引用）
- Owner：app-platform-team
- 适用范围：应用管理域 L4 删除动作 `app.delete`、`app.classify.delete`
- 生效日期：2026-12-29

## 背景

两个 L4 删除动作经 `AppAdminActionService`（`@Transactional(rollbackFor = Exception.class)`）执行后，
在同一事务内写入 `ai_outbox_event`（事件 `AppDeleted` / `AppClassifyDeleted`），并在 `AppDeleted` / `AppClassifyDeleted`
事件 payload 中保留 aggregateId 与 `logicalDelete=true`。删除为逻辑删除（`del_flag='1'`），但可能伴随
应用可见性/分类归属变化，不能静默自动反向恢复，因此按 §6.2/§7.4 登记为可验证的人工补偿 runbook。

## 补偿标识与章节

| compensation 标识 | 对应动作 | 章节 |
|---|---|---|
| `runbook:spec/adr/ADR-009-应用管理删除补偿Runbook.md#app.delete` | app.delete | [app.delete](#appdelete) |
| `runbook:spec/adr/ADR-009-应用管理删除补偿Runbook.md#app.classify.delete` | app.classify.delete | [app.classify.delete](#appclassifydelete) |

## 通用补偿前置信息

1. 通过请求 `correlationId` / `traceId` 从 `ai_outbox_event`（`event_type` = `AppDeleted` / `AppClassifyDeleted`）
   与 Action Gateway 调用记录取得被删除聚合 ID、操作者、审批记录与请求参数。
2. 确认业务影响范围（下游是否已消费事件、首页/企微应用入口是否已刷新）。
3. 恢复操作必须由具备 `sys:app:remove` / `sys:appClassify:remove` 的管理员在人工复核下执行，且保留审计记录；不得绕过 Action Gateway 静默改库。
4. 恢复后核对门户应用列表、`/app-admin` 分类树与 `/wecom/apps-standalone` 展示一致。

## app.delete

1. 依据 `AppDeleted` 事件 payload（`body.id`）确定被逻辑删除的 `fe_app` 行。
2. 由管理员复核后在数据库中把对应行 `del_flag` 由 `'1'` 恢复为 `'0'`（保持 `app_name`、`app_group`、`app_show_status`、`sort_no` 等字段原值）。
3. 校验 appName 与所属分类 `appGroup` 仍存在；若分类已删除，先完成分类恢复。
4. 记录补偿审计，保留原 `AppDeleted` 事件与恢复说明，必要时补发 `AppUpdated` 对齐事件（幂等）。

## app.classify.delete

1. 依据 `AppClassifyDeleted` 事件 payload（`body.id`）确定被逻辑删除的 `sys_app_admin_classify` 行。
2. 复核该分类下是否存在引用其 ID 的 `fe_app.app_group`；若存在，先确认应用归属再恢复分类。
3. 由管理员复核后把对应行 `del_flag` 由 `'1'` 恢复为 `'0'`，保持 `parent_id`、`group_name`、`classify_code`、`sort`、`tenant_id` 原值。
4. 校验无同名同级分类冲突；记录补偿审计，必要时补发 `AppClassifySaved` 对齐事件（幂等）。

## 验证

- 恢复后 `/sys/appAdminClassify/getTree` 能返回该分类及其所属层级。
- 恢复后 `/sys/form/app/list` 能返回该应用，`/app-admin` 页面可见。
- `ai_outbox_event` 中对应事件与恢复审计记录可追溯。
