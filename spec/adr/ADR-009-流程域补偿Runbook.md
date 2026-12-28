# ADR-009 流程域补偿 Runbook

- 状态：已登记（供 spec/actions/workflow.*.json 与 d30101.publish / d30102.decide / d30102.transfer / d30103.act 的 `compensation` 字段引用）
- Owner：workflow-domain-team
- 适用范围：流程域 L3/L4 补偿动作
  - `workflow.task.approve`、`workflow.task.reject`、`workflow.task.transfer`、`workflow.instance.withdraw`
  - `d30101.publish`（Workflow 模型发布与旧版本降级）
  - `d30102.decide`（D3 流程实例审批/驳回）
  - `d30102.transfer`（D3 流程实例转办）
  - `d30103.act`（流程仿真与人工发布）
- 生效日期：2026-12-28

## 背景

流程域的审批通过 / 驳回 / 转办 / 撤回会在同一事务内修改流程实例与待办任务状态（遗留业务表 `fe_wf_inst_info` / `fe_wf_task` / `fe_wf_step_sign_user` / `fe_wf_opinion`，或 D3 流程表 `sys_d3_workflow_model` / `sys_d3_workflow_instance` / `sys_d3_wf_ai_orch`），并写入审计与 Outbox 事件。这些动作不具备无损的自动逆操作（审批推进后引擎节点、待办指派与流程历史已变化），因此按 §6.2/§7.4 登记为可验证的人工补偿 Runbook，而非空话。

补偿必须由 workflow_admin 在双人复核下执行，并且所有 SQL 都必须带有 `tenant_id` 条件：**跨租户行受影响数必须为 0**，否则立即中止并人工核查。

## 补偿标识与章节

| compensation 标识 | 对应动作 | 章节 |
|---|---|---|
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#workflow.task.approve` | workflow.task.approve | [workflow.task.approve](#workflowtaskapprove) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#workflow.task.reject` | workflow.task.reject | [workflow.task.reject](#workflowtaskreject) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#workflow.task.transfer` | workflow.task.transfer | [workflow.task.transfer](#workflowtasktransfer) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#workflow.instance.withdraw` | workflow.instance.withdraw | [workflow.instance.withdraw](#workflowinstancewithdraw) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#d30101.publish` | d30101.publish | [d30101.publish](#d30101publish) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#d30102.decide` | d30102.decide | [d30102.decide](#d30102decide) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#d30102.transfer` | d30102.transfer | [d30102.transfer](#d30102transfer) |
| `runbook:spec/adr/ADR-009-流程域补偿Runbook.md#d30103.act` | d30103.act | [d30103.act](#d30103act) |

## 通用补偿前置信息

1. 通过 `traceId` / `eventId` / `invocationId` 从 `audit_operation_log`、`fe_ai_audit_log`、`sys_action_invocation`、`ai_outbox_event`、`sys_event_outbox` 取得原始调用参数、审批记录与前后状态快照。
2. 确认业务影响范围：核对 `sys_event_outbox` / `ai_outbox_event` 中原事件是否已被下游成功消费；若已消费，先通知下游回滚或确认幂等，再执行数据库恢复。
3. 记录补偿前快照（受影响行的 `status` / `assignee` / `current_step_id` / `current_step_name` / `del_flag` 等）到审计。
4. 每条 `UPDATE` / `DELETE` 均带 `tenant_id` 条件并校验受影响行数；行数异常（0 或大于预期）即回滚整个补偿事务。
5. 补偿完成后写入 `audit_operation_log`（`module='workflow'`、`action='compensation'`、`biz_id`=任务/实例/模型ID、`detail_json` 含原事件 eventId、快照与操作者），并写入补偿 Outbox 事件（`correlation_id` 关联原事件）。
6. 补偿事件的 `event_type` 统一为原事件类型加 `/compensated` 后缀或复用原事件类型并在 payload 标记 `compensation=true`，两者择一且全链路一致。

## workflow.task.approve

1. 依据 `D3WorkflowInstanceApproved` 事件与审计快照定位 `task_id` / `inst_id` / `tenant_id`（`fe_wf_*` 表的租户列为 bigint，`fe_wf_step_sign_user.tenant_id` 为 varchar，按实际列类型传参）。
2. 回读执行后状态并确认流程未继续推进：
   ```sql
   SELECT inst_id, status, current_step_id, current_step_name
     FROM fe_wf_inst_info
    WHERE inst_id = :instId AND tenant_id = :tenantNum
      AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0;
   ```
   若当前步骤已被后续节点推进或流程已办结（status=3/9/99），停止自动补偿，走人工流程回退评审。
3. 按执行前快照恢复流程实例与待办任务：
   ```sql
   UPDATE fe_wf_inst_info
      SET status = :beforeStatus,
          current_step_id = :beforeStepId,
          current_step_name = :beforeStepName
    WHERE inst_id = :instId AND tenant_id = :tenantNum;
   -- 期望受影响行数 = 1
   UPDATE fe_wf_task
      SET status = :beforeTaskStatus,
          assignee = :beforeAssignee,
          end_time = :beforeEndTime
    WHERE task_id = :taskId AND tenant_id = :tenantNum;
   -- 期望受影响行数 = 1
   ```
4. 将本动作产生的审批意见按软删除标记（保留痕迹，不物理删除）：
   ```sql
   UPDATE fe_wf_opinion
      SET del_flag = 1
    WHERE opinion_id = :opinionId AND inst_id = :instId AND tenant_id = :tenantNum;
   ```
5. 若 Flowable 引擎任务已变更，按引擎历史与 `act_ru_task` 将原任务 assignee 恢复为 `:beforeAssignee`，并核对 `act_hi_taskinst` 中本任务完成记录。
6. 审计：`audit_operation_log` 写入 `module='workflow', action='compensation', biz_id=:taskId, biz_code='workflow.task.approve', summary='补偿审批通过', detail_json=<原eventId+前后快照>`。
7. Outbox：写入 `sys_event_outbox`（若走 AI Outbox 则写 `ai_outbox_event`），`event_type='D3WorkflowInstanceApproved'`，payload 标记 `compensation=true`，`correlation_id` 取原事件 correlationId。
8. 验证：回读 `fe_wf_inst_info.status/current_step_name`、`fe_wf_task.status/assignee/end_time`、`fe_wf_opinion.del_flag` 与快照一致；审计行与补偿 Outbox 行可按 `correlation_id` 关联；以其他租户 `tenant_id` 执行同 SQL 受影响行数 = 0。

## workflow.task.reject

1. 依据 `D3WorkflowInstanceRejected` 事件与审计快照定位 `task_id` / `inst_id` / `tenant_id`。
2. 回读 `fe_wf_inst_info` 与 `fe_wf_task`：确认实例仍处于驳回后状态且未继续流转；若已重新提交或办结，停止自动补偿。
3. 按执行前快照恢复：
   ```sql
   UPDATE fe_wf_inst_info
      SET status = :beforeStatus,
          current_step_id = :beforeStepId,
          current_step_name = :beforeStepName
    WHERE inst_id = :instId AND tenant_id = :tenantNum;
   UPDATE fe_wf_task
      SET status = :beforeTaskStatus,
          assignee = :beforeAssignee,
          end_time = :beforeEndTime
    WHERE task_id = :taskId AND tenant_id = :tenantNum;
   ```
4. 软删除本次驳回写入的 `fe_wf_opinion`（`del_flag = 1`，WHERE 带 `tenant_id`）。
5. 审计与 Outbox：写入补偿审计（`biz_code='workflow.task.reject'`）与 `D3WorkflowInstanceRejected` 补偿事件（`compensation=true`，`correlation_id` 关联原事件）。
6. 验证：回读状态、待办指派与意见软删除标记；跨租户 SQL 受影响行数 = 0。

## workflow.task.transfer

1. 依据 `D3WorkflowInstanceTransferred` 事件与审计快照定位 `task_id` / `inst_id` / `tenant_id`、转办前办理人 `:beforeAssignee` 与转办目标 `:targetAssignee`。
2. 回读当前指派，确认尚未被目标办理人办结、也未被再次转办：
   ```sql
   SELECT task_id, assignee, status FROM fe_wf_task
    WHERE task_id = :taskId AND tenant_id = :tenantNum;
   SELECT step_sign_user_id, user_id, task_id, deal_status FROM fe_wf_step_sign_user
    WHERE task_id = :taskId AND tenant_id = :tenantText AND COALESCE(del_flag, 0) = 0;
   ```
   若任务已被 `:targetAssignee` 办结，停止自动补偿并转人工。
3. 恢复任务与步骤签署人：
   ```sql
   UPDATE fe_wf_task
      SET assignee = :beforeAssignee
    WHERE task_id = :taskId AND tenant_id = :tenantNum
      AND assignee = :targetAssignee;
   -- 期望受影响行数 = 1（条件更新，避免覆盖并发转办）
   UPDATE fe_wf_step_sign_user
      SET user_id = :beforeAssignee
    WHERE task_id = :taskId AND user_id = :targetAssignee
      AND tenant_id = :tenantText AND COALESCE(del_flag, 0) = 0;
   ```
4. 同步 Flowable 引擎 assignee（`act_ru_task.ASSIGNEE_`），并核对与业务表 `fe_wf_task.assignee` 一致。
5. 审计与 Outbox：写入补偿审计（`biz_code='workflow.task.transfer'`）与 `D3WorkflowInstanceTransferred` 补偿事件（`compensation=true`）。
6. 验证：回读 `fe_wf_task.assignee` 与 `fe_wf_step_sign_user.user_id` 等于转办前办理人；引擎 assignee 一致；跨租户 SQL 受影响行数 = 0。

## workflow.instance.withdraw

1. 依据 `D3WorkflowInstanceWithdrawn` 事件与审计快照定位 `inst_id` / `tenant_id` 与撤回前当前步骤、待办任务集合。
2. 回读实例与待办：
   ```sql
   SELECT inst_id, status, current_step_id, current_step_name
     FROM fe_wf_inst_info
    WHERE inst_id = :instId AND tenant_id = :tenantNum
      AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0;
   SELECT task_id, assignee, status, end_time FROM fe_wf_task
    WHERE proc_inst_id = :instId AND tenant_id = :tenantNum AND COALESCE(del_flag, 0) = 0;
   ```
   确认实例未被重新提交、未被办结或删除；否则停止自动补偿。
3. 按快照恢复实例与待办任务：
   ```sql
   UPDATE fe_wf_inst_info
      SET status = :beforeStatus,
          current_step_id = :beforeStepId,
          current_step_name = :beforeStepName
    WHERE inst_id = :instId AND tenant_id = :tenantNum;
   UPDATE fe_wf_task
      SET status = :beforeTaskStatus,
          assignee = :beforeAssignee,
          end_time = :beforeEndTime
    WHERE task_id = :taskId AND tenant_id = :tenantNum;
   ```
4. 恢复 `fe_wf_step_sign_user` 对应待办行的 `deal_status`（按快照），并软删除本次撤回写入的 `fe_wf_opinion`（`opinion_type='withdraw'`，`del_flag = 1`，WHERE 带 `tenant_id`）。
5. 若 Flowable 已回退节点，按引擎历史恢复当前活动节点与 assignee，使引擎状态与 `fe_wf_inst_info.current_step_id` 一致。
6. 审计与 Outbox：写入补偿审计（`biz_code='workflow.instance.withdraw'`）与 `D3WorkflowInstanceWithdrawn` 补偿事件（`compensation=true`）。
7. 验证：回读实例状态、当前步骤、待办任务与签署人状态；引擎当前节点一致；跨租户 SQL 受影响行数 = 0。

## d30101.publish

1. 依据 `D3WorkflowModelPublished` 事件与审计快照确定本次发布的 `id`（model_key / version）以及被降级的同 `model_key` 旧 ACTIVE 版本 `:previousActiveId`。
2. 回读：
   ```sql
   SELECT id, model_key, version, status FROM sys_d3_workflow_model
    WHERE id = :id AND tenant_id = :tenantText;
   SELECT id, version, status FROM sys_d3_workflow_model
    WHERE model_key = :modelKey AND tenant_id = :tenantText AND status = 'ACTIVE';
   ```
   确认本版本仍为 `ACTIVE` 且未被更新发布替换；否则停止自动补偿。
3. 按快照回退：
   ```sql
   UPDATE sys_d3_workflow_model
      SET status = 'DRAFT', updated_at = now()
    WHERE id = :id AND tenant_id = :tenantText AND status = 'ACTIVE';
   -- 期望受影响行数 = 1
   UPDATE sys_d3_workflow_model
      SET status = 'ACTIVE', updated_at = now()
    WHERE id = :previousActiveId AND tenant_id = :tenantText AND status = 'DEPRECATED';
   -- 若本次为首次发布（无旧版本）则该步跳过
   ```
4. 审计：`audit_operation_log` 写入 `module='workflow', action='compensation', biz_id=:id, biz_code='d30101.publish', detail_json=<原eventId+前后快照>`。
5. Outbox：写入 `D3WorkflowModelPublished` 补偿事件（`compensation=true`，`correlation_id` 关联原事件）。
6. 验证：回读本版本为 `DRAFT`、旧版本恢复 `ACTIVE`（如存在）；同 `model_key` 下 ACTIVE 版本唯一；审计与 Outbox 可关联；跨租户 SQL 受影响行数 = 0。

## d30102.decide

补偿锚点：`runbook:spec/adr/ADR-009-流程域补偿Runbook.md#d30102.decide`。当前 `d30102.decide` 经 `D3WorkflowSliceAActionExtension` 路由到 `D3WorkflowInstanceActionService.approve/reject`，实际只写 `sys_d3_workflow_instance` 的 `status`、`current_assignee`、`last_comment`、`updated_at` 并发布 `D3WorkflowInstanceApproved` / `D3WorkflowInstanceRejected` Outbox 事件（`sys_event_outbox`）；不写 `sys_d3_confirmation`（HITL 一次性确认凭据由网关确认流程消费，补偿不重放/不回写 token），也不存在独立的流程意见表（审批意见保存在 `sys_d3_workflow_instance.last_comment`）。

1. 依据原 `D3WorkflowInstanceApproved` / `D3WorkflowInstanceRejected` 事件与 `audit_operation_log` 快照确定 `id`（`sys_d3_workflow_instance.id`）、`tenant_id`（`varchar(20)`）、执行前 `status`（应为 `RUNNING`）、执行前 `current_assignee`（`bigint`，即审批人 actorId）与执行前 `last_comment`（可为 NULL）。
2. 回读并确认实例仍停留在本次决定后的状态（`APPROVED` / `REJECTED`）、`current_assignee IS NULL`，且未被后续转办/撤回/办结覆盖：
   ```sql
   SELECT id, instance_key, model_key, title, status, starter_id, current_assignee, last_comment
     FROM sys_d3_workflow_instance
    WHERE id = :id AND tenant_id = :tenantText;
   ```
   若状态不是本次决定写入的 `:afterStatus`（取自快照，仅允许 `APPROVED` 或 `REJECTED`）或 `current_assignee` 已非 NULL，停止自动补偿并转人工核查。
3. 按执行前快照回退实例状态、当前办理人与审批意见（与 `decide` 实际写入字段一一对应）：
   ```sql
   UPDATE sys_d3_workflow_instance
      SET status = 'RUNNING',
          current_assignee = :beforeAssignee,
          last_comment = :beforeLastComment,
          updated_at = now()
    WHERE id = :id AND tenant_id = :tenantText
      AND status = :afterStatus
      AND current_assignee IS NULL;
   -- 期望受影响行数 = 1
   ```
4. 审计：`audit_operation_log` 写入 `module='workflow'`、`action='compensation'`、`biz_id=:id`、`biz_code='d30102.decide'`、`summary='补偿审批决定'`、`detail_json=<原eventId+执行前后快照>`。
5. Outbox：写入 `sys_event_outbox`，`event_type` 取原事件类型（`:afterStatus='APPROVED'` 用 `D3WorkflowInstanceApproved`，`:afterStatus='REJECTED'` 用 `D3WorkflowInstanceRejected`），`aggregate_type='D3WorkflowInstance'`、`aggregate_id=:id`、`payload` 标记 `compensation=true`，`correlation_id` 取原事件 correlationId（链路 `traceId`/`requestKey`）。
6. 验证：回读 `status='RUNNING'`、`current_assignee = :beforeAssignee`、`last_comment = :beforeLastComment`；审计行与补偿 Outbox 行可按 `correlation_id`/原 `eventId` 关联；以其他租户 `tenant_id` 执行同 SQL 受影响行数必须为 0。

## d30102.transfer

1. 依据 `D3WorkflowInstanceTransferred` 事件与审计快照确定 `id`（`sys_d3_workflow_instance.id`）、`tenant_id` 与转办前办理人 `:beforeAssignee`、转办目标 `:targetAssignee`。
2. 回读并确认状态仍为 `RUNNING` 且 `current_assignee = :targetAssignee`、未被目标办理人推进：
   ```sql
   SELECT id, instance_key, status, starter_id, current_assignee
     FROM sys_d3_workflow_instance
    WHERE id = :id AND tenant_id = :tenantText;
   ```
3. 按快照回退当前办理人：
   ```sql
   UPDATE sys_d3_workflow_instance
      SET current_assignee = :beforeAssignee, updated_at = now()
    WHERE id = :id AND tenant_id = :tenantText
      AND status = 'RUNNING' AND current_assignee = :targetAssignee;
   -- 期望受影响行数 = 1
   ```
4. 撤销本次转办产生的待办指派（如有独立待办表/Outbox 指派事件），恢复原办理人的待办视图口径。
5. 审计与 Outbox：写入补偿审计（`biz_code='d30102.transfer'`）与 `D3WorkflowInstanceTransferred` 补偿事件（`compensation=true`，`correlation_id` 关联原事件）。
6. 验证：回读 `status='RUNNING'` 且 `current_assignee = :beforeAssignee`；审计与 Outbox 可关联；跨租户 SQL 受影响行数 = 0。

## d30103.act

1. 依据 `D3WfAiSimulated` / `D3WfAiPublished` 事件与审计快照确定 `sys_d3_wf_ai_orch.id`、`tenant_id`、执行前 `status` 与 `snapshot_json`。
2. 回读确认当前状态仍为本动作执行后的状态（`SIMULATED` / `PUBLISHED`），且未被后续发布覆盖：
   ```sql
   SELECT id, biz_key, status, version, payload_json, snapshot_json
     FROM sys_d3_wf_ai_orch
    WHERE id = :id AND tenant_id = :tenantText;
   ```
3. 按执行前快照回退状态与版本：
   ```sql
   UPDATE sys_d3_wf_ai_orch
      SET status = :beforeStatus,
          version = :beforeVersion,
          snapshot_json = :beforeSnapshotJson,
          updated_at = now()
    WHERE id = :id AND tenant_id = :tenantText
      AND status = :afterStatus;
   -- 期望受影响行数 = 1
   ```
4. 若本次为发布动作，作废本次发布版本（按快照标记已发布版本为作废 / 恢复上一已发布版本指针）。
5. 审计与 Outbox：写入补偿审计（`biz_code='d30103.act'`）并按原动作实际发出的事件写入对应补偿事件（`D3WfAiSimulated` 或 `D3WfAiPublished`，payload 标记 `compensation=true`）。
6. 验证：回读 `status`、`version`、`snapshot_json` 与快照一致；审计与 Outbox 可关联；跨租户 SQL 受影响行数 = 0。

## 验证

- 补偿完成后按对应只读能力回读确认（`workflow.todo.list` / `workflow.done.list` / `workflow.initiated.list` / `workflow.inst.detail` 或 D3 查询能力）。
- 校验补偿审计与补偿 Outbox 事件可按 `correlation_id` / `eventId` 与原始调用、审批单关联。
- 逐条 SQL 以其他租户标识复核：受影响行数必须为 0（跨租户防护）。
- 本 runbook 的标识路径与锚点由 `spec_lint` 检查引用文件存在性；补偿演练证据见 `evidence/D3-RUNTIME/raw/D3-01-04-compensation-drill.json`。
