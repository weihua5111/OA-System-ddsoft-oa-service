# ADR-008 组织域删除补偿 Runbook

- 状态：已登记（供 spec/actions/org.*.delete.json 的 `compensation` 字段引用）
- Owner：org-platform-team
- 适用范围：组织治理域 L4 删除动作 `org.dept.delete`、`org.position.delete`、`org.user.delete`、`org.role.delete`
- 生效日期：2026-12-28

## 背景

四个 L4 删除动作经 `OrgGovernanceActionService`（`@Transactional(rollbackFor = Exception.class)`）执行后，
在同一事务内写入 `ai_outbox_event`（事件 `DeptDeleted` / `PostDeleted` / `UserDeleted` / `RoleDeleted`），
审计记录保留操作者、事件 ID、聚合类型、聚合 ID 与前后快照。删除为数据库删除语义，无法通过单一自动化 Action
无损反向恢复，因此按 §6.2/§7.4 登记为可验证的人工补偿 runbook，而非空话。

## 补偿标识与章节

| compensation 标识 | 对应动作 | 章节 |
|---|---|---|
| `runbook:spec/adr/ADR-008-组织域删除补偿Runbook.md#org.dept.delete` | org.dept.delete | [org.dept.delete](#orgdeptdelete) |
| `runbook:spec/adr/ADR-008-组织域删除补偿Runbook.md#org.position.delete` | org.position.delete | [org.position.delete](#orgpositiondelete) |
| `runbook:spec/adr/ADR-008-组织域删除补偿Runbook.md#org.user.delete` | org.user.delete | [org.user.delete](#orguserdelete) |
| `runbook:spec/adr/ADR-008-组织域删除补偿Runbook.md#org.role.delete` | org.role.delete | [org.role.delete](#orgroledelete) |

## 通用补偿前置信息

1. 通过 `traceId` / `eventId` 从 `fe_ai_audit_log`、`ai_outbox_event` 取得原始调用参数、审批记录与事件 payload。
2. 确认业务影响范围（无下游成功消费事件或已通知下游回滚）。
3. 所有恢复操作必须由 org_admin / 系统管理员在双人复核下执行，并追加审计记录；不得静默改库。
4. 恢复后重新发布对应重建事件并核对唯一性约束与权限缓存。

## org.dept.delete

1. 依据 `DeptDeleted` 事件 payload（deptId）与操作审计记录确定被删除部门。
2. 从数据库备份 / PITR 或变更日志恢复 `sys_dept` 行（保持 tenant_id、parent_id、dept_name、dept_code、status 与删除前一致）。
3. 恢复后校验部门名称唯一、上级部门存在；如部门树缓存存在则失效缓存。
4. 记录补偿审计并补发 `DeptCreated`/`DeptUpdated` 对齐事件（幂等）。

## org.position.delete

1. 依据 `PostDeleted` 事件 payload（逐 postId）确定被删除岗位。
2. 恢复 `sys_post` 行并核对所属部门存在、岗位编码与名称唯一。
3. 若用户岗位关联在删除中被清理，按删除前审计快照恢复 `sys_user_post` 关联。
4. 记录补偿审计并补发 `PostCreated` 对齐事件（幂等）。

## org.user.delete

1. 依据 `UserDeleted` 事件 payload（逐 userId）确定被删除用户。
2. 恢复 `sys_user` 行（密码哈希保持原值，禁止写入明文密码），并核对账号/手机/邮箱唯一。
3. 依据删除前审计快照恢复 `sys_user_role`、`sys_user_post` 关联。
4. 记录补偿审计并补发 `UserCreated` 对齐事件（幂等）；必要时强制该用户重新登录。

## org.role.delete

1. 依据 `RoleDeleted` 事件 payload（逐 roleId）确定被删除角色。
2. 恢复 `sys_role` 行并核对角色名称、权限字符唯一与 data_scope 值合法。
3. 依据删除前审计快照恢复 `sys_role_menu`、`sys_role_dept`、`sys_user_role` 关联。
4. 记录补偿审计并补发 `RoleCreated` 对齐事件（幂等）；清理相关在线用户缓存。

## 验证

- 补偿完成后按原 Action 查询能力（`org.dept.query` / `org.position.query` / `org.user.query` / `org.role.query`）回读确认对象与关联存在。
- 校验 `ai_outbox_event` 中补偿事件与原始删除事件可按 correlationId / audit 记录关联。
- 本 runbook 的标识路径与锚点由 `spec_lint` 及 BE-ORG 校验脚本检查存在性。
