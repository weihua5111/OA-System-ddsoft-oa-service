# 契约层可映射性补齐报告（contract-mappability）

> 生成方式：基于 `scripts/ai-native/capability_inventory.py` 运行时能力清单、`spec/mapping/action-capability.json`、`spec/ontology/`、`spec/events/`、`spec/permissions/registry.json` 与 Java 源码实读结果生成（临时生成脚本已按交付要求清理）。
> 本轮只写 `spec/actions/**`、`spec/policies/**`、`spec/schema/action/**`、`spec/reports/**`；未改任何 Java、映射表、ADR、ontology、features、inventory、scripts、doc、evidence。

## 1. 结论摘要

| 指标 | 数量 |
| --- | --- |
| 运行时能力码（distinct，capability_inventory） | 122 |
| 排除域能力码（D4/D5/D6/D7/D9） | 48 |
| 本轮在范围能力码 | 74 |
| ├ 已映射-已有契约（未改动） | 4 |
| ├ 可映射-新增语义等价契约（暂存 `spec/actions/pending/`） | 64 |
| └ 不可映射（原因见第 5 节） | 6 |

**新增文件（未修改任何既有文件）**：

| 类别 | 数量 | 路径规则 |
| --- | --- | --- |
| 动作契约（暂存） | 64 | `spec/actions/pending/<action>.json`（`collab.task.*` 文件名用 `collab-task.*.json`，与既有 mapped 一致） |
| input schema | 64 | `spec/schema/action/<action>.input.json` |
| output schema | 64 | `spec/schema/action/<action>.output.json` |
| 策略 | 65 | `spec/policies/<action>.json`（含既有 mapped `form.design.publish` 缺策略补齐 1 份） |
| 报告 | 2 | `spec/reports/contract-mappability.md` / `.json` |

**校验结论**：

- `py scripts/ai-native/spec_lint.py` → `PASS`（policies 108 → 173，actions 仍 110：根目录未变）。
- `py scripts/ai-native/wave0_gate.py --report-only` → G4 `WARN`：`有契约无实现 0、有实现无契约 0、契约未映射 0、已声明未映射 119、已声明规划态契约 106、暂缓契约 22（违规 0）`，未新增红项。
- 暂存契约（lint/G4 不扫 pending 子目录）另行自校验：`pending_actions=64 inputs=64 outputs=64 new_policies=65 errors=0 VALIDATION PASS`；输入 schema 运行时子集模拟：`simulated=64 errors=0 RUNTIME-SIM PASS`。

## 2. 口径与判定规则

### 2.1 域划分（排除 D4/D5/D6/D7/D9）

按能力运行时 `domain` 字段与 v5.2 任务域划分（`capability_inventory.collect()` 源码级解析）：

| 排除域 | 数量 | 能力码 |
| --- | --- | --- |
| D4（CRM）（runtime domain=客户） | 10 | `crm.contact.list`, `crm.customer.create`, `crm.customer.detail`, `crm.customer.list`, `crm.followup.create`, `crm.followup.list`, `crm.opportunity.create`, `crm.opportunity.list`, `crm.order.list`, `crm.product.list` |
| D5（项目）（runtime domain=项目） | 10 | `project.create`, `project.detail`, `project.issue.create`, `project.issue.list`, `project.list`, `project.member.add`, `project.member.list`, `project.milestone.list`, `project.risk.list`, `project.stage.list` |
| D5（OKR）（runtime domain=OKR） | 14 | `okr.checkin.create`, `okr.checkin.list`, `okr.cycle.list`, `okr.delete`, `okr.detail`, `okr.kr.create`, `okr.kr.list`, `okr.kr.update`, `okr.objective.create`, `okr.objective.list`, `okr.plan.create`, `okr.plan.list`, `okr.review.list`, `okr.update` |
| D6（HR）（runtime domain=考勤） | 4 | `hr.attendance.list`, `hr.leave.balance.list`, `hr.leave.list`, `hr.leave.submit` |
| D7（资产）（runtime domain=资产） | 10 | `asset.category.list`, `asset.detail`, `asset.info.update`, `asset.inventory_task.detail`, `asset.inventory_task.list`, `asset.list`, `asset.purchase_order.create`, `asset.purchase_order.detail`, `asset.purchase_order.list`, `asset.supplier.list` |
| D9 | 0 | 运行时无 D9 能力码 |

歧义口径说明：`meeting.*`/`calendar.*` 按 feature registry 归 D2；`project.form.template.list` 虽以 `project.` 前缀命名，但 runtime domain=表单，按表单域（D3）纳入；`org.form.template.list` 同样 runtime domain=表单，纳入 D3/表单。D4/D5/D6/D7/D9 域能力未新增任何契约/策略/schema。

### 2.2 可映射判定标准

一条运行时能力判为「可映射」需同时满足：

1. 存在语义等价的既有 `spec/ontology` 对象类型（object_type）；
2. 存在至少一个 `spec/permissions/registry.json` 中的**真实权限码**可作为 Action Mesh `permissions` 绑定（`ActionGatewayActionService.hasAnyPermission` 要求非空且命中用户 `menuPermission`，无登录级通配/`*`）；
3. 能力输入/输出可精确落成 JSON Schema（输入 schema 直接采用 handler 内 `parametersSchema`，输出 schema 采用 handler/gateway 真实返回键）；
4. 动作语义与能力实现一致（不编造后端不存在的行为；`events` 只引用 `spec/events` 既有事件，否则 `[]`）。

不满足 ontology 或权限条件的 6 条判为「不可映射」，见第 5 节。

### 2.3 权限绑定规则（重要偏差声明）

- 能力运行时（workai 模块）**没有任何权限校验代码**；经典业务控制器大量 GET/写端点为 `@SaCheckLogin`（无 `@SaCheckPermission`）。唯一成体系的真实权限码来自 D2/D3 治理控制器（`D2*GovernanceController` / `D3*GovernanceController`）与部分经典控制器（OaTaskController/OaTaskCommentController/OaTaskCheckItemController/FormDesignController/FormDataController/FormFieldLifecycleController/SysDept/SysPost/SysUser）。
- 本报告绑定优先级：① 同一操作在经典控制器上的真实权限码（语义严格一致，如 `task:task:edit`、`form:design:remove`、`system:dept:list`、`workflow:task:reject`）；② 无同操作码时，绑定同能力组的 D2/D3 治理控制器真实权限码（可被 Action Mesh 校验通过，但存在**语义偏差**，逐条写在表 3「备注」列）；③ 都没有 → 判不可映射（本轮仅 `notice.*`/`system.time.now` 伴随无权限点，主因均为无等价本体对象）。
- 后果提示：D2/D3 治理权限码（如 `portal:layout:query`、`portal:panel:edit`、`community:group:*`、`task:schedule:edit`、`crm:schedule:add`、`workbench:file:*`、`studio:template:*`）若未分配给普通员工角色，Action Mesh invoke 会被 `ACTION_FORBIDDEN` 拒绝（超管除外，`ActionGatewayActionService.java:816-819`）。这属于权限治理配置问题，不是契约文本问题。

### 2.4 风险分级（依据 `spec/constitution/architecture.md:275-279`）

- QUERY（READ 能力）→ `risk=L0`、`capability_type=QUERY`、`requires_confirmation=false`、`agent_allowed=true`、`dry_run=false` + `dry_run_reason`、`idempotency={none,300}`、`events=[]`、`audit.include_diff=false`。
- L1（低风险写，可撤销/记备注）→ `requires_confirmation=false`、`agent_allowed=true`：`collab.task.comment.add`、`collab.task.checklist.add`、`collab.task.checklist.toggle`、`meeting.participant.reply`、`file.folder.create`。
- L2（普通写/提交标准流程，默认必须确认）→ `requires_confirmation=true`、`requires_human_approval=false`、`agent_allowed=true`：其余写能力（含 `workflow.instance.start`）。
- L3（影响审批结果/状态流转）→ `requires_confirmation=true`、`requires_human_approval=true`、`agent_allowed=false`：`workflow.task.approve`、`workflow.task.reject`、`workflow.task.transfer`、`workflow.instance.withdraw`。
- L4（删除）→ `requires_confirmation=true`、`requires_human_approval=true`、`agent_allowed=false`：`collab.task.delete`、`form.design.delete`、`file.delete`。
- 所有 COMMAND 均带 `preconditions`/`effects` 列表、`idempotency={request_key,86400}`、`audit.required=true`、`dry_run=true`（满足 `ActionGatewayActionService.validateManifest` 第 558-595 行全部约束）。

## 3. 逐条能力判定（本轮在范围 74 条）

| # | 能力码 | 域 | 侧效 | 实现位置（文件:行） | 判定 | 动作/契约 | 策略 | 风险/权限/备注 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | `calendar.event.create` | 日程 | WRITE | `OaCalendarMeetingCapabilities.java:68` | 可映射-新增契约(暂存) | `calendar.event.create` / `spec/actions/pending/calendar.event.create.json` | `spec/policies/calendar.event.create.json` | risk=L2；perm=crm:schedule:add；D2 日程治理权限 crm:schedule:add（写权限码沿用 crm:schedule:add，读码为 task:schedule:edit），语义偏差；事件：D2ScheduleCreated |
| 2 | `calendar.event.list` | 日程 | READ | `OaCalendarMeetingCapabilities.java:27` | 可映射-新增契约(暂存) | `calendar.event.list` / `spec/actions/pending/calendar.event.list.json` | `spec/policies/calendar.event.list.json` | risk=L0；perm=task:schedule:edit；D2 日程治理权限 task:schedule:edit（写权限码沿用 crm:schedule:add，读码为 task:schedule:edit），语义偏差 |
| 3 | `file.delete` | 文件 | WRITE | `OaWorkspaceCapabilities.java:171` | 可映射-新增契约(暂存) | `file.delete` / `spec/actions/pending/file.delete.json` | `spec/policies/file.delete.json` | risk=L4；perm=workbench:file:save；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:save，语义偏差；L4 人工审批且禁止 Agent；事件：无匹配既有事件，events=[] |
| 4 | `file.detail` | 文件 | READ | `OaWorkspaceCapabilities.java:66` | 可映射-新增契约(暂存) | `file.detail` / `spec/actions/pending/file.detail.json` | `spec/policies/file.detail.json` | risk=L0；perm=workbench:file:list；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:list，语义偏差 |
| 5 | `file.folder.create` | 文件 | WRITE | `OaWorkspaceCapabilities.java:102` | 可映射-新增契约(暂存) | `file.folder.create` / `spec/actions/pending/file.folder.create.json` | `spec/policies/file.folder.create.json` | risk=L1；perm=workbench:file:save；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:save，语义偏差；事件：无匹配既有事件，events=[] |
| 6 | `file.list` | 文件 | READ | `OaWorkspaceCapabilities.java:39` | 可映射-新增契约(暂存) | `file.list` / `spec/actions/pending/file.list.json` | `spec/policies/file.list.json` | risk=L0；perm=workbench:file:list；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:list，语义偏差 |
| 7 | `file.move` | 文件 | WRITE | `OaWorkspaceCapabilities.java:126` | 可映射-新增契约(暂存) | `file.move` / `spec/actions/pending/file.move.json` | `spec/policies/file.move.json` | risk=L2；perm=workbench:file:save；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:save，语义偏差；事件：无匹配既有事件，events=[] |
| 8 | `file.rename` | 文件 | WRITE | `OaWorkspaceCapabilities.java:156` | 可映射-新增契约(暂存) | `file.rename` / `spec/actions/pending/file.rename.json` | `spec/policies/file.rename.json` | risk=L2；perm=workbench:file:save；经典文件端点无权限码；绑定 D2 文件资产治理 workbench:file:save，语义偏差；事件：无匹配既有事件，events=[] |
| 9 | `form.data.save` | 表单 | WRITE | `OaRemainingWriteCapabilities.java:46` | 可映射-新增契约(暂存) | `form.data.save` / `spec/actions/pending/form.data.save.json` | `spec/policies/form.data.save.json` | risk=L2；perm=formdata:field:edit；经典 /save 端点无权限码；绑定 formdata:field:edit（D3 表单数据治理写码），语义偏差；事件：无匹配既有事件，events=[] |
| 10 | `form.design.create` | 表单 | WRITE | `OaFormProjectCapabilities.java:100` | 可映射-新增契约(暂存) | `form.design.create` / `spec/actions/pending/form.design.create.json` | `spec/policies/form.design.create.json` | risk=L2；perm=form:design:edit；form:design:edit 与 FormDesignController formSave 端点一致；事件：无匹配既有事件，events=[] |
| 11 | `form.design.delete` | 表单 | WRITE | `OaFormProjectCapabilities.java:141` | 可映射-新增契约(暂存) | `form.design.delete` / `spec/actions/pending/form.design.delete.json` | `spec/policies/form.design.delete.json` | risk=L4；perm=form:design:remove；form:design:remove 与 FormDesignController formDelete 端点一致；L4 人工审批且禁止 Agent；事件：无匹配既有事件，events=[] |
| 12 | `form.design.detail` | 表单 | READ | `OaFormProjectCapabilities.java:62` | 可映射-新增契约(暂存) | `form.design.detail` / `spec/actions/pending/form.design.detail.json` | `spec/policies/form.design.detail.json` | risk=L0；perm=oa:formTemplate:list；FormDesignController GET 仅登录级；绑定 D3 表单设计治理 oa:formTemplate:list，语义偏差 |
| 13 | `form.design.list` | 表单 | READ | `OaFormProjectCapabilities.java:37` | 可映射-新增契约(暂存) | `form.design.list` / `spec/actions/pending/form.design.list.json` | `spec/policies/form.design.list.json` | risk=L0；perm=oa:formTemplate:list；FormDesignController GET 仅登录级；绑定 D3 表单设计治理 oa:formTemplate:list，语义偏差 |
| 14 | `form.design.publish` | 表单 | WRITE | `OaFormProjectCapabilities.java:131` | 已映射-已有契约 | `form.design.publish` / `spec/actions/form.design.publish.json` | `spec/policies/form.design.publish.json` | 既有映射未改动（本轮禁止改 mapping）；若需修正本契约语义偏差见结构性问题 |
| 15 | `form.design.update` | 表单 | WRITE | `OaFormProjectCapabilities.java:118` | 可映射-新增契约(暂存) | `form.design.update` / `spec/actions/pending/form.design.update.json` | `spec/policies/form.design.update.json` | risk=L2；perm=form:design:edit；form:design:edit 与 FormDesignController formSave 端点一致；事件：无匹配既有事件，events=[] |
| 16 | `form.design.version.list` | 表单 | READ | `OaFormProjectCapabilities.java:151` | 可映射-新增契约(暂存) | `form.design.version.list` / `spec/actions/pending/form.design.version.list.json` | `spec/policies/form.design.version.list.json` | risk=L0；perm=oa:formTemplate:list；FormDesignController GET 仅登录级；绑定 D3 表单设计治理 oa:formTemplate:list，语义偏差 |
| 17 | `form.field.version.create` | 表单 | WRITE | `OaFormProjectCapabilities.java:198` | 可映射-新增契约(暂存) | `form.field.version.create` / `spec/actions/pending/form.field.version.create.json` | `spec/policies/form.field.version.create.json` | risk=L2；perm=formdata:field:edit；formdata:field:edit 与 FormDataController 字段端点一致；事件：无匹配既有事件，events=[] |
| 18 | `form.field.version.list` | 表单 | READ | `OaFormProjectCapabilities.java:170` | 可映射-新增契约(暂存) | `form.field.version.list` / `spec/actions/pending/form.field.version.list.json` | `spec/policies/form.field.version.list.json` | risk=L0；perm=formdata:field:list；formdata:field:list 与 FormFieldLifecycleController 一致 |
| 19 | `form.instance.list` | 表单 | READ | `OaFormOrgCapabilities.java:45` | 可映射-新增契约(暂存) | `form.instance.list` / `spec/actions/pending/form.instance.list.json` | `spec/policies/form.instance.list.json` | risk=L0；perm=formdata:data:query；formdata:data:query 与 FormDataController 查询/D3 超级表单实例治理一致 |
| 20 | `form.table.create` | 表单 | WRITE | `OaFormProjectCapabilities.java:264` | 不可映射 | — | — | 原因：无等价本体对象: fe_form_table_doc 表单数据表文档无对应 ObjectType |
| 21 | `form.table.list` | 表单 | READ | `OaFormProjectCapabilities.java:240` | 不可映射 | — | — | 原因：无等价本体对象: fe_form_table_doc 表单数据表文档无对应 ObjectType |
| 22 | `im.message.send` | 消息 | WRITE | `OaRemainingWriteCapabilities.java:71` | 可映射-新增契约(暂存) | `im.message.send` / `spec/actions/pending/im.message.send.json` | `spec/policies/im.message.send.json` | risk=L2；perm=portal:layout:query；IM 经典无控制器权限；D2 IM 治理控制器对写也使用 portal:layout:query，语义偏差明显；事件：无匹配既有事件，events=[] |
| 23 | `info.article.create` | 信息系统 | WRITE | `OaWorkspaceCapabilities.java:542` | 可映射-新增契约(暂存) | `info.article.create` / `spec/actions/pending/info.article.create.json` | `spec/policies/info.article.create.json` | risk=L2；perm=community:group:add；经典 Info 控制器仅登录级（注释明示避免新增未注册权限点）；绑定 D2 信息内容治理 community:group:add，语义偏差；事件：无匹配既有事件，events=[] |
| 24 | `info.article.detail` | 信息系统 | READ | `OaWorkspaceCapabilities.java:515` | 可映射-新增契约(暂存) | `info.article.detail` / `spec/actions/pending/info.article.detail.json` | `spec/policies/info.article.detail.json` | risk=L0；perm=community:group:query；经典 Info 控制器仅登录级（注释明示避免新增未注册权限点）；绑定 D2 信息内容治理 community:group:query，语义偏差 |
| 25 | `info.article.list` | 信息系统 | READ | `OaWorkspaceCapabilities.java:490` | 可映射-新增契约(暂存) | `info.article.list` / `spec/actions/pending/info.article.list.json` | `spec/policies/info.article.list.json` | risk=L0；perm=community:group:query；经典 Info 控制器仅登录级（注释明示避免新增未注册权限点）；绑定 D2 信息内容治理 community:group:query，语义偏差 |
| 26 | `info.article.update` | 信息系统 | WRITE | `OaWorkspaceCapabilities.java:341` | 可映射-新增契约(暂存) | `info.article.update` / `spec/actions/pending/info.article.update.json` | `spec/policies/info.article.update.json` | risk=L2；perm=community:group:add；经典 Info 控制器仅登录级（注释明示避免新增未注册权限点）；绑定 D2 信息内容治理 community:group:add，语义偏差；事件：无匹配既有事件，events=[] |
| 27 | `meeting.cancel` | 会议 | WRITE | `OaCrmMeetingExtras.java:355` | 可映射-新增契约(暂存) | `meeting.cancel` / `spec/actions/pending/meeting.cancel.json` | `spec/policies/meeting.cancel.json` | risk=L2；perm=portal:panel:edit；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:panel:edit，语义偏差；事件：无匹配既有事件，events=[] |
| 28 | `meeting.create` | 会议 | WRITE | `OaCalendarMeetingCapabilities.java:129` | 可映射-新增契约(暂存) | `meeting.create` / `spec/actions/pending/meeting.create.json` | `spec/policies/meeting.create.json` | risk=L2；perm=portal:panel:edit；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:panel:edit，语义偏差；事件：无匹配既有事件，events=[] |
| 29 | `meeting.detail` | 会议 | READ | `OaCrmMeetingExtras.java:281` | 可映射-新增契约(暂存) | `meeting.detail` / `spec/actions/pending/meeting.detail.json` | `spec/policies/meeting.detail.json` | risk=L0；perm=portal:layout:query；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:layout:query，语义偏差 |
| 30 | `meeting.list` | 会议 | READ | `OaCalendarMeetingCapabilities.java:92` | 可映射-新增契约(暂存) | `meeting.list` / `spec/actions/pending/meeting.list.json` | `spec/policies/meeting.list.json` | risk=L0；perm=portal:layout:query；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:layout:query，语义偏差 |
| 31 | `meeting.participant.list` | 会议 | READ | `OaCrmMeetingExtras.java:308` | 可映射-新增契约(暂存) | `meeting.participant.list` / `spec/actions/pending/meeting.participant.list.json` | `spec/policies/meeting.participant.list.json` | risk=L0；perm=portal:layout:query；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:layout:query，语义偏差 |
| 32 | `meeting.participant.reply` | 会议 | WRITE | `OaCrmMeetingExtras.java:337` | 可映射-新增契约(暂存) | `meeting.participant.reply` / `spec/actions/pending/meeting.participant.reply.json` | `spec/policies/meeting.participant.reply.json` | risk=L1；perm=portal:panel:edit；经典 MeetingController 仅登录级；绑定 D2 会议治理 portal:panel:edit，语义偏差；事件：无匹配既有事件，events=[] |
| 33 | `notice.send` | 消息 | WRITE | `NoticeSendCapability.java:16` | 不可映射 | — | — | 原因：无等价本体对象 + 无真实权限点: 站内通知(fe_oa_notice)无对应 ObjectType（OaNotice 为 OA 公告，语义不同；ADR-003 已判定 notice.send 与 notice.publish 不可映射）；SysNoticeController 为登录级无权限码，D2NoticeGovernanceController 绑定的是公告策略 notice:options:* |
| 34 | `notice.unread.list` | 消息 | READ | `NoticeListCapability.java:16` | 不可映射 | — | — | 原因：无等价本体对象 + 无真实权限点: 站内通知未读列表(fe_oa_notice)无对应 ObjectType；无真实权限点（D2NoticeGovernanceController 的 notice:options:query 语义为公告策略而非站内通知） |
| 35 | `org.dept.list` | 组织 | READ | `OaFormOrgCapabilities.java:73` | 可映射-新增契约(暂存) | `org.dept.list` / `spec/actions/pending/org.dept.list.json` | `spec/policies/org.dept.list.json` | risk=L0；perm=system:dept:list；经典组织控制器真实权限 system:dept:list，语义一致 |
| 36 | `org.form.template.list` | 表单 | READ | `OaFormOrgCapabilities.java:18` | 可映射-新增契约(暂存) | `org.form.template.list` / `spec/actions/pending/org.form.template.list.json` | `spec/policies/org.form.template.list.json` | risk=L0；perm=oa:formTemplate:list；读 form_design；绑定 oa:formTemplate:list（D3 表单设计治理列表权限），偏差可控 |
| 37 | `org.post.list` | 组织 | READ | `OaFormOrgCapabilities.java:102` | 可映射-新增契约(暂存) | `org.post.list` / `spec/actions/pending/org.post.list.json` | `spec/policies/org.post.list.json` | risk=L0；perm=system:post:list；经典组织控制器真实权限 system:post:list，语义一致 |
| 38 | `org.user.detail` |  | READ | `OaAnnotatedCapabilities.java:24` | 可映射-新增契约(暂存) | `org.user.detail` / `spec/actions/pending/org.user.detail.json` | `spec/policies/org.user.detail.json` | risk=L0；perm=system:user:query；经典组织控制器真实权限 system:user:query，语义一致 |
| 39 | `org.user.search` | 组织 | READ | `OrgUserSearchCapability.java:16` | 可映射-新增契约(暂存) | `org.user.search` / `spec/actions/pending/org.user.search.json` | `spec/policies/org.user.search.json` | risk=L0；perm=system:user:list；经典组织控制器真实权限 system:user:list，语义一致 |
| 40 | `project.form.template.list` | 表单 | READ | `OaFormProjectCapabilities.java:220` | 不可映射 | — | — | 原因：无等价本体对象: fe_form_template 项目表单模板目录无对应 ObjectType（FormDesign 为 form_design 表单设计，语义不同） |
| 41 | `studio.asset.list` | 设计系统 | READ | `OaWorkspaceCapabilities.java:449` | 可映射-新增契约(暂存) | `studio.asset.list` / `spec/actions/pending/studio.asset.list.json` | `spec/policies/studio.asset.list.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 42 | `studio.component.list` | 设计系统 | READ | `OaWorkspaceCapabilities.java:430` | 可映射-新增契约(暂存) | `studio.component.list` / `spec/actions/pending/studio.component.list.json` | `spec/policies/studio.component.list.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 43 | `studio.page.create` | 设计系统 | WRITE | `OaWorkspaceCapabilities.java:323` | 可映射-新增契约(暂存) | `studio.page.create` / `spec/actions/pending/studio.page.create.json` | `spec/policies/studio.page.create.json` | risk=L2；perm=studio:template:save；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:save，语义偏差；事件：D3StudioSaved |
| 44 | `studio.page.detail` | 设计系统 | READ | `OaWorkspaceCapabilities.java:289` | 可映射-新增契约(暂存) | `studio.page.detail` / `spec/actions/pending/studio.page.detail.json` | `spec/policies/studio.page.detail.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 45 | `studio.page.list` | 设计系统 | READ | `OaWorkspaceCapabilities.java:266` | 可映射-新增契约(暂存) | `studio.page.list` / `spec/actions/pending/studio.page.list.json` | `spec/policies/studio.page.list.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 46 | `studio.project.create` | 设计系统 | WRITE | `OaWorkspaceCapabilities.java:251` | 可映射-新增契约(暂存) | `studio.project.create` / `spec/actions/pending/studio.project.create.json` | `spec/policies/studio.project.create.json` | risk=L2；perm=studio:template:save；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:save，语义偏差；事件：D3StudioSaved |
| 47 | `studio.project.detail` | 设计系统 | READ | `OaWorkspaceCapabilities.java:217` | 可映射-新增契约(暂存) | `studio.project.detail` / `spec/actions/pending/studio.project.detail.json` | `spec/policies/studio.project.detail.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 48 | `studio.project.list` | 设计系统 | READ | `OaWorkspaceCapabilities.java:192` | 可映射-新增契约(暂存) | `studio.project.list` / `spec/actions/pending/studio.project.list.json` | `spec/policies/studio.project.list.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 49 | `studio.version.list` | 设计系统 | READ | `OaWorkspaceCapabilities.java:468` | 可映射-新增契约(暂存) | `studio.version.list` / `spec/actions/pending/studio.version.list.json` | `spec/policies/studio.version.list.json` | risk=L0；perm=studio:template:list；经典 Studio 端点无权限码；绑定 D3 Studio 治理 studio:template:list，语义偏差 |
| 50 | `system.time.now` | 系统 | READ | `CurrentTimeCapability.java:15` | 不可映射 | — | — | 原因：无等价本体对象 + 无真实权限点: 服务器当前时间纯计算能力，无持久化对象与业务状态；无对应权限点；不属于「动作契约」范畴 |
| 51 | `task.assign` | 任务 | WRITE | `OaTaskOkrCapabilities.java:73` | 已映射-已有契约 | `collab.task.assign` / `spec/actions/collab-task.assign.json` | `spec/policies/collab-task.assign.json` | 既有映射未改动（本轮禁止改 mapping）；若需修正本契约语义偏差见结构性问题 |
| 52 | `task.checklist.add` | 任务 | WRITE | `OaTaskOkrCapabilities.java:272` | 可映射-新增契约(暂存) | `collab.task.checklist.add` / `spec/actions/pending/collab-task.checklist.add.json` | `spec/policies/collab-task.checklist.add.json` | risk=L1；perm=task:check-item:add；OaTaskCheckItemController 真实权限 task:check-item:add；事件：无匹配既有事件，events=[] |
| 53 | `task.checklist.list` | 任务 | READ | `OaTaskOkrCapabilities.java:248` | 可映射-新增契约(暂存) | `collab.task.checklist.list` / `spec/actions/pending/collab-task.checklist.list.json` | `spec/policies/collab-task.checklist.list.json` | risk=L0；perm=task:task:edit；OaTaskCheckItemController GET 仅登录级；绑定 task:task:edit（D2 任务治理列表权限），语义偏差 |
| 54 | `task.checklist.toggle` | 任务 | WRITE | `OaTaskOkrCapabilities.java:292` | 可映射-新增契约(暂存) | `collab.task.checklist.toggle` / `spec/actions/pending/collab-task.checklist.toggle.json` | `spec/policies/collab-task.checklist.toggle.json` | risk=L1；perm=task:check-item:edit；OaTaskCheckItemController 真实权限 task:check-item:edit；事件：无匹配既有事件，events=[] |
| 55 | `task.comment.add` | 任务 | WRITE | `OaTaskOkrCapabilities.java:235` | 可映射-新增契约(暂存) | `collab.task.comment.add` / `spec/actions/pending/collab-task.comment.add.json` | `spec/policies/collab-task.comment.add.json` | risk=L1；perm=task:comment:add；OaTaskCommentController 真实权限 task:comment:add；事件：无匹配既有事件，events=[] |
| 56 | `task.comment.list` | 任务 | READ | `OaTaskOkrCapabilities.java:213` | 可映射-新增契约(暂存) | `collab.task.comment.list` / `spec/actions/pending/collab-task.comment.list.json` | `spec/policies/collab-task.comment.list.json` | risk=L0；perm=task:task:edit；OaTaskCommentController GET 仅登录级；绑定 task:task:edit（D2 任务治理列表权限），语义偏差 |
| 57 | `task.complete` | 任务 | WRITE | `OaTaskOkrCapabilities.java:90` | 已映射-已有契约 | `collab.task.complete` / `spec/actions/collab-task.complete.json` | `spec/policies/collab-task.complete.json` | 既有映射未改动（本轮禁止改 mapping）；若需修正本契约语义偏差见结构性问题 |
| 58 | `task.create` | 任务 | WRITE | `OaTaskOkrCapabilities.java:51` | 已映射-已有契约 | `collab.task.create` / `spec/actions/collab-task.create.json` | `spec/policies/collab-task.create.json` | 既有映射未改动（本轮禁止改 mapping）；若需修正本契约语义偏差见结构性问题 |
| 59 | `task.delete` | 任务 | WRITE | `OaTaskOkrCapabilities.java:202` | 可映射-新增契约(暂存) | `collab.task.delete` / `spec/actions/pending/collab-task.delete.json` | `spec/policies/collab-task.delete.json` | risk=L4；perm=task:task:remove；OaTaskController 删除端点真实权限 task:task:remove；L4 人工审批且禁止 Agent；事件：无匹配既有事件，events=[] |
| 60 | `task.detail` | 任务 | READ | `OaTaskOkrCapabilities.java:114` | 可映射-新增契约(暂存) | `collab.task.detail` / `spec/actions/pending/collab-task.detail.json` | `spec/policies/collab-task.detail.json` | risk=L0；perm=task:task:edit；OaTaskController GET 仅登录级；绑定 task:task:edit（D2 任务治理列表权限），语义偏差 |
| 61 | `task.list` | 任务 | READ | `OaBizCapabilities.java:31` | 可映射-新增契约(暂存) | `collab.task.list` / `spec/actions/pending/collab-task.list.json` | `spec/policies/collab-task.list.json` | risk=L0；perm=task:task:edit；OaTaskController GET 仅登录级；绑定 task:task:edit（D2 任务治理列表权限），语义偏差 |
| 62 | `task.member.add` | 任务 | WRITE | `OaTaskOkrCapabilities.java:323` | 可映射-新增契约(暂存) | `collab.task.member.add` / `spec/actions/pending/collab-task.member.add.json` | `spec/policies/collab-task.member.add.json` | risk=L2；perm=task:task:edit；无 task:member:* 权限点；绑定 task:task:edit（负责人/创建人编辑语义），语义偏差；事件：无匹配既有事件，events=[] |
| 63 | `task.member.list` | 任务 | READ | `OaTaskOkrCapabilities.java:303` | 可映射-新增契约(暂存) | `collab.task.member.list` / `spec/actions/pending/collab-task.member.list.json` | `spec/policies/collab-task.member.list.json` | risk=L0；perm=task:task:edit；任务成员无专门权限点；绑定 task:task:edit（D2 任务治理列表权限），语义偏差 |
| 64 | `task.status.update` | 任务 | WRITE | `OaTaskOkrCapabilities.java:182` | 可映射-新增契约(暂存) | `collab.task.status.update` / `spec/actions/pending/collab-task.status.update.json` | `spec/policies/collab-task.status.update.json` | risk=L2；perm=task:task:edit；OaTaskController 更新/状态端点真实权限 task:task:edit；事件：无匹配既有事件，events=[] |
| 65 | `task.update` | 任务 | WRITE | `OaTaskOkrCapabilities.java:156` | 可映射-新增契约(暂存) | `collab.task.update` / `spec/actions/pending/collab-task.update.json` | `spec/policies/collab-task.update.json` | risk=L2；perm=task:task:edit；OaTaskController 更新/状态端点真实权限 task:task:edit；事件：无匹配既有事件，events=[] |
| 66 | `workflow.done.list` | 流程 | READ | `WorkflowDoneCapability.java:15` | 可映射-新增契约(暂存) | `workflow.done.list` / `spec/actions/pending/workflow.done.list.json` | `spec/policies/workflow.done.list.json` | risk=L0；perm=workflow:task:query；workflow:task:query 与 D3WorkflowInstanceGovernanceController 列表/待办端点一致 |
| 67 | `workflow.initiated.list` | 流程 | READ | `OaWorkflowCapabilities.java:22` | 可映射-新增契约(暂存) | `workflow.initiated.list` / `spec/actions/pending/workflow.initiated.list.json` | `spec/policies/workflow.initiated.list.json` | risk=L0；perm=workflow:task:query；workflow:task:query 与 D3WorkflowInstanceGovernanceController 列表/待办端点一致 |
| 68 | `workflow.inst.detail` | 流程 | READ | `OaWorkflowCapabilities.java:51` | 可映射-新增契约(暂存) | `workflow.inst.detail` / `spec/actions/pending/workflow.inst.detail.json` | `spec/policies/workflow.inst.detail.json` | risk=L0；perm=workflow:task:query；workflow:task:query 与 D3WorkflowInstanceGovernanceController 列表/待办端点一致 |
| 69 | `workflow.instance.start` | 流程 | WRITE | `OaWorkflowWriteCapabilities.java:48` | 可映射-新增契约(暂存) | `workflow.instance.start` / `spec/actions/pending/workflow.instance.start.json` | `spec/policies/workflow.instance.start.json` | risk=L2；perm=workflow:step:edit；workflow:step:edit 与 D3 流程实例治理发起端点一致；语义与规划态 d30102.start 重叠；事件：D3WorkflowInstanceStarted |
| 70 | `workflow.instance.withdraw` | 流程 | WRITE | `OaWorkflowWriteCapabilities.java:89` | 可映射-新增契约(暂存) | `workflow.instance.withdraw` / `spec/actions/pending/workflow.instance.withdraw.json` | `spec/policies/workflow.instance.withdraw.json` | risk=L3；perm=workflow:step:edit；workflow:step:edit 与 D3 流程实例治理撤回语义一致；L3 人工确认+人工审批且禁止 Agent；事件：D3WorkflowInstanceWithdrawn |
| 71 | `workflow.task.approve` | 流程 | WRITE | `OaWorkflowWriteCapabilities.java:65` | 可映射-新增契约(暂存) | `workflow.task.approve` / `spec/actions/pending/workflow.task.approve.json` | `spec/policies/workflow.task.approve.json` | risk=L3；perm=workflow:step:edit；workflow:step:edit 与 D3WorkflowInstanceGovernanceController 审批端点一致；L3 人工确认+人工审批且禁止 Agent；事件：D3WorkflowInstanceApproved |
| 72 | `workflow.task.reject` | 流程 | WRITE | `OaWorkflowWriteCapabilities.java:77` | 可映射-新增契约(暂存) | `workflow.task.reject` / `spec/actions/pending/workflow.task.reject.json` | `spec/policies/workflow.task.reject.json` | risk=L3；perm=workflow:task:reject；workflow:task:reject 与 D3 流程实例治理驳回端点一致；L3 人工确认+人工审批且禁止 Agent；事件：D3WorkflowInstanceRejected |
| 73 | `workflow.task.transfer` | 流程 | WRITE | `OaWorkflowWriteCapabilities.java:101` | 可映射-新增契约(暂存) | `workflow.task.transfer` / `spec/actions/pending/workflow.task.transfer.json` | `spec/policies/workflow.task.transfer.json` | risk=L3；perm=workflow:task:forward；workflow:task:forward 与 D3 流程实例治理转办端点一致；L3 人工确认+人工审批且禁止 Agent；事件：D3WorkflowInstanceTransferred |
| 74 | `workflow.todo.list` | 流程 | READ | `WorkflowTodoCapability.java:16` | 可映射-新增契约(暂存) | `workflow.todo.list` / `spec/actions/pending/workflow.todo.list.json` | `spec/policies/workflow.todo.list.json` | risk=L0；perm=workflow:task:query；workflow:task:query 与 D3WorkflowInstanceGovernanceController 列表/待办端点一致 |

## 4. 新增语义等价契约规则说明

- 输入 schema：逐条取自能力 handler 的 `parametersSchema`（Java 字符串字面量解析，未手改字段/约束），`additionalProperties=false` 与原校验一致；`workflow.todo.list`/`workflow.done.list`/`org.user.search`/`org.user.detail` 为类/注解式能力，按其源码 `parametersSchema()`/注解定义落盘。
- 输出 schema：逐条按 handler `OaCapabilitySupport.result(...)`/`mapOf(...)`/`put(...)` 真实键与 gateway 领域服务返回键（`OaActionGatewayImpl`、`CollabTaskActionService`、`FormDesignApplicationService`、`OaTask*ServiceImpl`）生成；对 `rs.getObject` 等类型不确定字段使用空 schema `{}`（不臆造类型）；`additionalProperties=true`。
- `events`：只引用已有事件且语义明确对应时填写——`D3WorkflowInstanceStarted/Approved/Rejected/Transferred/Withdrawn`、`D2ScheduleCreated`、`D3StudioSaved`；其余 `[]`（本轮禁止新增 `spec/events` 文件）。
- 命名：任务族沿用既有 `collab.task.*`（文件名 `collab-task.*.json`）；其余与能力码同名（`file.list`、`form.design.create`、`workflow.task.approve` 等），便于 1:1 映射核对；`form.data.save` 归 `FormDesign` 对象（数据记录归属表单设计），`form.instance.list` 归 `D3SuperFormInstance`。
- 补齐既有缺口：新增 `spec/policies/form.design.publish.json`（mapped 契约原有策略缺失）；`notice.publish` 为规划态暂缓契约，未补策略。

## 5. 不可映射能力与 Top 原因

| 能力码 | 域 | 实现位置 | 原因分类 | 详细原因 |
| --- | --- | --- | --- | --- |
| `form.table.create` | 表单 | `OaFormProjectCapabilities.java:264` | 无等价本体对象 | fe_form_table_doc 表单数据表文档无对应 ObjectType |
| `form.table.list` | 表单 | `OaFormProjectCapabilities.java:240` | 无等价本体对象 | fe_form_table_doc 表单数据表文档无对应 ObjectType |
| `notice.send` | 消息 | `NoticeSendCapability.java:16` | 无等价本体对象 + 无真实权限点 | 站内通知(fe_oa_notice)无对应 ObjectType（OaNotice 为 OA 公告，语义不同；ADR-003 已判定 notice.send 与 notice.publish 不可映射）；SysNoticeController 为登录级无权限码，D2NoticeGovernanceController 绑定的是公告策略 notice:options:* |
| `notice.unread.list` | 消息 | `NoticeListCapability.java:16` | 无等价本体对象 + 无真实权限点 | 站内通知未读列表(fe_oa_notice)无对应 ObjectType；无真实权限点（D2NoticeGovernanceController 的 notice:options:query 语义为公告策略而非站内通知） |
| `project.form.template.list` | 表单 | `OaFormProjectCapabilities.java:220` | 无等价本体对象 | fe_form_template 项目表单模板目录无对应 ObjectType（FormDesign 为 form_design 表单设计，语义不同） |
| `system.time.now` | 系统 | `CurrentTimeCapability.java:15` | 无等价本体对象 + 无真实权限点 | 服务器当前时间纯计算能力，无持久化对象与业务状态；无对应权限点；不属于「动作契约」范畴 |

**Top 原因分类统计**：

1. 无等价本体对象：6 条（全部不可映射条目）。其中站内通知 2 条（`notice.send`、`notice.unread.list`，fe_oa_notice 无 ObjectType，`OaNotice` 为公告；ADR-003 已判定 `notice.send` 与 `notice.publish` 不可映射）、表单模板/数据表文档 3 条（`project.form.template.list` 的 `fe_form_template`、`form.table.list`/`form.table.create` 的 `fe_form_table_doc`）、纯时钟计算 1 条（`system.time.now`）。
2. 无真实权限点（伴随原因）：3 条（`notice.send`、`notice.unread.list`、`system.time.now`；`SysNoticeController` 登录级无权限码，D2 公告治理码 `notice:options:*` 语义为公告策略而非站内通知/时钟）。
3. 与既有结论冲突风险：0 条（未推翻 ADR-003；未为 22 条暂缓契约新增或改动任何文件）。

## 6. 新增文件完整路径清单

### 6.1 动作契约（暂存，64 个）
```
spec/actions/pending/calendar.event.create.json
spec/actions/pending/calendar.event.list.json
spec/actions/pending/file.delete.json
spec/actions/pending/file.detail.json
spec/actions/pending/file.folder.create.json
spec/actions/pending/file.list.json
spec/actions/pending/file.move.json
spec/actions/pending/file.rename.json
spec/actions/pending/form.data.save.json
spec/actions/pending/form.design.create.json
spec/actions/pending/form.design.delete.json
spec/actions/pending/form.design.detail.json
spec/actions/pending/form.design.list.json
spec/actions/pending/form.design.update.json
spec/actions/pending/form.design.version.list.json
spec/actions/pending/form.field.version.create.json
spec/actions/pending/form.field.version.list.json
spec/actions/pending/form.instance.list.json
spec/actions/pending/im.message.send.json
spec/actions/pending/info.article.create.json
spec/actions/pending/info.article.detail.json
spec/actions/pending/info.article.list.json
spec/actions/pending/info.article.update.json
spec/actions/pending/meeting.cancel.json
spec/actions/pending/meeting.create.json
spec/actions/pending/meeting.detail.json
spec/actions/pending/meeting.list.json
spec/actions/pending/meeting.participant.list.json
spec/actions/pending/meeting.participant.reply.json
spec/actions/pending/org.dept.list.json
spec/actions/pending/org.form.template.list.json
spec/actions/pending/org.post.list.json
spec/actions/pending/org.user.detail.json
spec/actions/pending/org.user.search.json
spec/actions/pending/studio.asset.list.json
spec/actions/pending/studio.component.list.json
spec/actions/pending/studio.page.create.json
spec/actions/pending/studio.page.detail.json
spec/actions/pending/studio.page.list.json
spec/actions/pending/studio.project.create.json
spec/actions/pending/studio.project.detail.json
spec/actions/pending/studio.project.list.json
spec/actions/pending/studio.version.list.json
spec/actions/pending/collab-task.checklist.add.json
spec/actions/pending/collab-task.checklist.list.json
spec/actions/pending/collab-task.checklist.toggle.json
spec/actions/pending/collab-task.comment.add.json
spec/actions/pending/collab-task.comment.list.json
spec/actions/pending/collab-task.delete.json
spec/actions/pending/collab-task.detail.json
spec/actions/pending/collab-task.list.json
spec/actions/pending/collab-task.member.add.json
spec/actions/pending/collab-task.member.list.json
spec/actions/pending/collab-task.status.update.json
spec/actions/pending/collab-task.update.json
spec/actions/pending/workflow.done.list.json
spec/actions/pending/workflow.initiated.list.json
spec/actions/pending/workflow.inst.detail.json
spec/actions/pending/workflow.instance.start.json
spec/actions/pending/workflow.instance.withdraw.json
spec/actions/pending/workflow.task.approve.json
spec/actions/pending/workflow.task.reject.json
spec/actions/pending/workflow.task.transfer.json
spec/actions/pending/workflow.todo.list.json
```

### 6.2 input schema（64 个）
```
spec/schema/action/calendar.event.create.input.json
spec/schema/action/calendar.event.list.input.json
spec/schema/action/file.delete.input.json
spec/schema/action/file.detail.input.json
spec/schema/action/file.folder.create.input.json
spec/schema/action/file.list.input.json
spec/schema/action/file.move.input.json
spec/schema/action/file.rename.input.json
spec/schema/action/form.data.save.input.json
spec/schema/action/form.design.create.input.json
spec/schema/action/form.design.delete.input.json
spec/schema/action/form.design.detail.input.json
spec/schema/action/form.design.list.input.json
spec/schema/action/form.design.update.input.json
spec/schema/action/form.design.version.list.input.json
spec/schema/action/form.field.version.create.input.json
spec/schema/action/form.field.version.list.input.json
spec/schema/action/form.instance.list.input.json
spec/schema/action/im.message.send.input.json
spec/schema/action/info.article.create.input.json
spec/schema/action/info.article.detail.input.json
spec/schema/action/info.article.list.input.json
spec/schema/action/info.article.update.input.json
spec/schema/action/meeting.cancel.input.json
spec/schema/action/meeting.create.input.json
spec/schema/action/meeting.detail.input.json
spec/schema/action/meeting.list.input.json
spec/schema/action/meeting.participant.list.input.json
spec/schema/action/meeting.participant.reply.input.json
spec/schema/action/org.dept.list.input.json
spec/schema/action/org.form.template.list.input.json
spec/schema/action/org.post.list.input.json
spec/schema/action/org.user.detail.input.json
spec/schema/action/org.user.search.input.json
spec/schema/action/studio.asset.list.input.json
spec/schema/action/studio.component.list.input.json
spec/schema/action/studio.page.create.input.json
spec/schema/action/studio.page.detail.input.json
spec/schema/action/studio.page.list.input.json
spec/schema/action/studio.project.create.input.json
spec/schema/action/studio.project.detail.input.json
spec/schema/action/studio.project.list.input.json
spec/schema/action/studio.version.list.input.json
spec/schema/action/collab.task.checklist.add.input.json
spec/schema/action/collab.task.checklist.list.input.json
spec/schema/action/collab.task.checklist.toggle.input.json
spec/schema/action/collab.task.comment.add.input.json
spec/schema/action/collab.task.comment.list.input.json
spec/schema/action/collab.task.delete.input.json
spec/schema/action/collab.task.detail.input.json
spec/schema/action/collab.task.list.input.json
spec/schema/action/collab.task.member.add.input.json
spec/schema/action/collab.task.member.list.input.json
spec/schema/action/collab.task.status.update.input.json
spec/schema/action/collab.task.update.input.json
spec/schema/action/workflow.done.list.input.json
spec/schema/action/workflow.initiated.list.input.json
spec/schema/action/workflow.inst.detail.input.json
spec/schema/action/workflow.instance.start.input.json
spec/schema/action/workflow.instance.withdraw.input.json
spec/schema/action/workflow.task.approve.input.json
spec/schema/action/workflow.task.reject.input.json
spec/schema/action/workflow.task.transfer.input.json
spec/schema/action/workflow.todo.list.input.json
```

### 6.3 output schema（64 个）
```
spec/schema/action/calendar.event.create.output.json
spec/schema/action/calendar.event.list.output.json
spec/schema/action/file.delete.output.json
spec/schema/action/file.detail.output.json
spec/schema/action/file.folder.create.output.json
spec/schema/action/file.list.output.json
spec/schema/action/file.move.output.json
spec/schema/action/file.rename.output.json
spec/schema/action/form.data.save.output.json
spec/schema/action/form.design.create.output.json
spec/schema/action/form.design.delete.output.json
spec/schema/action/form.design.detail.output.json
spec/schema/action/form.design.list.output.json
spec/schema/action/form.design.update.output.json
spec/schema/action/form.design.version.list.output.json
spec/schema/action/form.field.version.create.output.json
spec/schema/action/form.field.version.list.output.json
spec/schema/action/form.instance.list.output.json
spec/schema/action/im.message.send.output.json
spec/schema/action/info.article.create.output.json
spec/schema/action/info.article.detail.output.json
spec/schema/action/info.article.list.output.json
spec/schema/action/info.article.update.output.json
spec/schema/action/meeting.cancel.output.json
spec/schema/action/meeting.create.output.json
spec/schema/action/meeting.detail.output.json
spec/schema/action/meeting.list.output.json
spec/schema/action/meeting.participant.list.output.json
spec/schema/action/meeting.participant.reply.output.json
spec/schema/action/org.dept.list.output.json
spec/schema/action/org.form.template.list.output.json
spec/schema/action/org.post.list.output.json
spec/schema/action/org.user.detail.output.json
spec/schema/action/org.user.search.output.json
spec/schema/action/studio.asset.list.output.json
spec/schema/action/studio.component.list.output.json
spec/schema/action/studio.page.create.output.json
spec/schema/action/studio.page.detail.output.json
spec/schema/action/studio.page.list.output.json
spec/schema/action/studio.project.create.output.json
spec/schema/action/studio.project.detail.output.json
spec/schema/action/studio.project.list.output.json
spec/schema/action/studio.version.list.output.json
spec/schema/action/collab.task.checklist.add.output.json
spec/schema/action/collab.task.checklist.list.output.json
spec/schema/action/collab.task.checklist.toggle.output.json
spec/schema/action/collab.task.comment.add.output.json
spec/schema/action/collab.task.comment.list.output.json
spec/schema/action/collab.task.delete.output.json
spec/schema/action/collab.task.detail.output.json
spec/schema/action/collab.task.list.output.json
spec/schema/action/collab.task.member.add.output.json
spec/schema/action/collab.task.member.list.output.json
spec/schema/action/collab.task.status.update.output.json
spec/schema/action/collab.task.update.output.json
spec/schema/action/workflow.done.list.output.json
spec/schema/action/workflow.initiated.list.output.json
spec/schema/action/workflow.inst.detail.output.json
spec/schema/action/workflow.instance.start.output.json
spec/schema/action/workflow.instance.withdraw.output.json
spec/schema/action/workflow.task.approve.output.json
spec/schema/action/workflow.task.reject.output.json
spec/schema/action/workflow.task.transfer.output.json
spec/schema/action/workflow.todo.list.output.json
```

### 6.4 策略（65 个 = 新增 64 + 补齐既有 mapped 缺策略 1）
```
spec/policies/calendar.event.create.json
spec/policies/calendar.event.list.json
spec/policies/collab-task.checklist.add.json
spec/policies/collab-task.checklist.list.json
spec/policies/collab-task.checklist.toggle.json
spec/policies/collab-task.comment.add.json
spec/policies/collab-task.comment.list.json
spec/policies/collab-task.delete.json
spec/policies/collab-task.detail.json
spec/policies/collab-task.list.json
spec/policies/collab-task.member.add.json
spec/policies/collab-task.member.list.json
spec/policies/collab-task.status.update.json
spec/policies/collab-task.update.json
spec/policies/file.delete.json
spec/policies/file.detail.json
spec/policies/file.folder.create.json
spec/policies/file.list.json
spec/policies/file.move.json
spec/policies/file.rename.json
spec/policies/form.data.save.json
spec/policies/form.design.create.json
spec/policies/form.design.delete.json
spec/policies/form.design.detail.json
spec/policies/form.design.list.json
spec/policies/form.design.publish.json
spec/policies/form.design.update.json
spec/policies/form.design.version.list.json
spec/policies/form.field.version.create.json
spec/policies/form.field.version.list.json
spec/policies/form.instance.list.json
spec/policies/im.message.send.json
spec/policies/info.article.create.json
spec/policies/info.article.detail.json
spec/policies/info.article.list.json
spec/policies/info.article.update.json
spec/policies/meeting.cancel.json
spec/policies/meeting.create.json
spec/policies/meeting.detail.json
spec/policies/meeting.list.json
spec/policies/meeting.participant.list.json
spec/policies/meeting.participant.reply.json
spec/policies/org.dept.list.json
spec/policies/org.form.template.list.json
spec/policies/org.post.list.json
spec/policies/org.user.detail.json
spec/policies/org.user.search.json
spec/policies/studio.asset.list.json
spec/policies/studio.component.list.json
spec/policies/studio.page.create.json
spec/policies/studio.page.detail.json
spec/policies/studio.page.list.json
spec/policies/studio.project.create.json
spec/policies/studio.project.detail.json
spec/policies/studio.project.list.json
spec/policies/studio.version.list.json
spec/policies/workflow.done.list.json
spec/policies/workflow.initiated.list.json
spec/policies/workflow.inst.detail.json
spec/policies/workflow.instance.start.json
spec/policies/workflow.instance.withdraw.json
spec/policies/workflow.task.approve.json
spec/policies/workflow.task.reject.json
spec/policies/workflow.task.transfer.json
spec/policies/workflow.todo.list.json
```

### 6.5 报告（2 个）
```
spec/reports/contract-mappability.md
spec/reports/contract-mappability.json
```

**修改的既有文件：无。** 临时分析脚本（`_extract_caps.py`、`_extract_all.py`、`_list.py`、`_keys.py`、`_keys2.py`、`_dump_in_scope.py`、`_perms.py`、`_audit_contracts.py`、`_gov.py`、`_ontology.py`、`_sim_runtime.py`、`_validate_gen.py`、`_gen_contracts.py`、`_decisions.py`、`_build_report.py` 及 `_caps_dump.txt`/`_in_scope.txt`/`_schemas_dump.json`/`_keys_dump.json`/`_keys2_dump.json`）在交付前已全部清理。

## 7. 暂存方案与主会话合并步骤（必须按序执行）

### 7.1 为什么暂存在 `spec/actions/pending/`

本轮禁止修改 `spec/mapping/action-capability.json`，而 G4 的 `contract_unmapped = [a for a in actions if a not in mapped and a not in planned]`（`scripts/ai-native/wave0_gate.py:301`）：任何新契约只要直接放入 `spec/actions/*.json` 根目录，映射表无对应 `mappings` 记录即产生 `契约未映射 > 0` → G4 RED。同时 `spec_lint.py:57`、`wave0_gate.py:265`、`ActionGatewayActionService.reloadSpecs`（`Files.list(spec/actions)`，第 700 行）均**非递归**扫描，所以暂存子目录既不破坏 lint/G4，也不被运行时加载（避免未接线执行器提前暴露）。代价：pending 契约不受 lint/G4/运行时校验，因此已另行自校验（见第 9 节）。

### 7.2 合并步骤

1. 在 `spec/mapping/action-capability.json` 的 `mappings` 追加 64 条（见 7.3 片段），并从 `unmapped_capabilities` 删除这 64 个 `code` 条目（保留 6 条不可映射：`form.table.create`, `form.table.list`, `notice.send`, `notice.unread.list`, `project.form.template.list`, `system.time.now`，建议把 reason 更新为第 5 节原因分类）。
2. 将 `spec/actions/pending/*.json` 移动到 `spec/actions/`（文件名不变；`spec/schema/action/*` 与 `spec/policies/*` 引用路径不依赖文件所在目录，无需改契约内 `input_schema`/`output_schema` 路径）。
3. 运行 `py scripts/ai-native/spec_lint.py`（预期 PASS，actions 110 → 174，policies 173）与 `py scripts/ai-native/wave0_gate.py --report-only`（预期 G4 维持 `契约未映射 0`、`有契约无实现 0`、`有实现无契约 0`、`暂缓契约 22（违规 0）`）。
4. 若要让新契约经 Action Mesh 真正可执行：需改 Java 执行器 `OaActionGatewayImpl.execute`（本轮禁改，当前 switch 仅 `collab.task.create/assign/complete`、`form.design.publish` 四个分支，其余抛 `[ACTION_EXECUTOR_NOT_WIRED]`，见第 8 节）。
5. 语义重叠评估（可选但建议）：以下新契约与既有规划态 D3 契约语义重叠，主会话需拍板「以新契约替换规划态占位」或「保留规划态、新契约作运行时映射目标」：`workflow.instance.start` ≈ `d30102.start`、`workflow.task.approve`/`workflow.task.reject` ≈ `d30102.decide`、`workflow.task.transfer` ≈ `d30102.transfer`、`form.design.create`/`form.design.update` ≈ `d30201.save`、`form.design.delete` ≈ `d30201.act`、`studio.project.create` ≈ `d30501.save`。

### 7.3 映射合并片段（`mappings` 追加项，64 条）

```json
[
  {
    "action": "calendar.event.create",
    "capability_code": "calendar.event.create"
  },
  {
    "action": "calendar.event.list",
    "capability_code": "calendar.event.list"
  },
  {
    "action": "file.delete",
    "capability_code": "file.delete"
  },
  {
    "action": "file.detail",
    "capability_code": "file.detail"
  },
  {
    "action": "file.folder.create",
    "capability_code": "file.folder.create"
  },
  {
    "action": "file.list",
    "capability_code": "file.list"
  },
  {
    "action": "file.move",
    "capability_code": "file.move"
  },
  {
    "action": "file.rename",
    "capability_code": "file.rename"
  },
  {
    "action": "form.data.save",
    "capability_code": "form.data.save"
  },
  {
    "action": "form.design.create",
    "capability_code": "form.design.create"
  },
  {
    "action": "form.design.delete",
    "capability_code": "form.design.delete"
  },
  {
    "action": "form.design.detail",
    "capability_code": "form.design.detail"
  },
  {
    "action": "form.design.list",
    "capability_code": "form.design.list"
  },
  {
    "action": "form.design.update",
    "capability_code": "form.design.update"
  },
  {
    "action": "form.design.version.list",
    "capability_code": "form.design.version.list"
  },
  {
    "action": "form.field.version.create",
    "capability_code": "form.field.version.create"
  },
  {
    "action": "form.field.version.list",
    "capability_code": "form.field.version.list"
  },
  {
    "action": "form.instance.list",
    "capability_code": "form.instance.list"
  },
  {
    "action": "im.message.send",
    "capability_code": "im.message.send"
  },
  {
    "action": "info.article.create",
    "capability_code": "info.article.create"
  },
  {
    "action": "info.article.detail",
    "capability_code": "info.article.detail"
  },
  {
    "action": "info.article.list",
    "capability_code": "info.article.list"
  },
  {
    "action": "info.article.update",
    "capability_code": "info.article.update"
  },
  {
    "action": "meeting.cancel",
    "capability_code": "meeting.cancel"
  },
  {
    "action": "meeting.create",
    "capability_code": "meeting.create"
  },
  {
    "action": "meeting.detail",
    "capability_code": "meeting.detail"
  },
  {
    "action": "meeting.list",
    "capability_code": "meeting.list"
  },
  {
    "action": "meeting.participant.list",
    "capability_code": "meeting.participant.list"
  },
  {
    "action": "meeting.participant.reply",
    "capability_code": "meeting.participant.reply"
  },
  {
    "action": "org.dept.list",
    "capability_code": "org.dept.list"
  },
  {
    "action": "org.form.template.list",
    "capability_code": "org.form.template.list"
  },
  {
    "action": "org.post.list",
    "capability_code": "org.post.list"
  },
  {
    "action": "org.user.detail",
    "capability_code": "org.user.detail"
  },
  {
    "action": "org.user.search",
    "capability_code": "org.user.search"
  },
  {
    "action": "studio.asset.list",
    "capability_code": "studio.asset.list"
  },
  {
    "action": "studio.component.list",
    "capability_code": "studio.component.list"
  },
  {
    "action": "studio.page.create",
    "capability_code": "studio.page.create"
  },
  {
    "action": "studio.page.detail",
    "capability_code": "studio.page.detail"
  },
  {
    "action": "studio.page.list",
    "capability_code": "studio.page.list"
  },
  {
    "action": "studio.project.create",
    "capability_code": "studio.project.create"
  },
  {
    "action": "studio.project.detail",
    "capability_code": "studio.project.detail"
  },
  {
    "action": "studio.project.list",
    "capability_code": "studio.project.list"
  },
  {
    "action": "studio.version.list",
    "capability_code": "studio.version.list"
  },
  {
    "action": "collab.task.checklist.add",
    "capability_code": "task.checklist.add"
  },
  {
    "action": "collab.task.checklist.list",
    "capability_code": "task.checklist.list"
  },
  {
    "action": "collab.task.checklist.toggle",
    "capability_code": "task.checklist.toggle"
  },
  {
    "action": "collab.task.comment.add",
    "capability_code": "task.comment.add"
  },
  {
    "action": "collab.task.comment.list",
    "capability_code": "task.comment.list"
  },
  {
    "action": "collab.task.delete",
    "capability_code": "task.delete"
  },
  {
    "action": "collab.task.detail",
    "capability_code": "task.detail"
  },
  {
    "action": "collab.task.list",
    "capability_code": "task.list"
  },
  {
    "action": "collab.task.member.add",
    "capability_code": "task.member.add"
  },
  {
    "action": "collab.task.member.list",
    "capability_code": "task.member.list"
  },
  {
    "action": "collab.task.status.update",
    "capability_code": "task.status.update"
  },
  {
    "action": "collab.task.update",
    "capability_code": "task.update"
  },
  {
    "action": "workflow.done.list",
    "capability_code": "workflow.done.list"
  },
  {
    "action": "workflow.initiated.list",
    "capability_code": "workflow.initiated.list"
  },
  {
    "action": "workflow.inst.detail",
    "capability_code": "workflow.inst.detail"
  },
  {
    "action": "workflow.instance.start",
    "capability_code": "workflow.instance.start"
  },
  {
    "action": "workflow.instance.withdraw",
    "capability_code": "workflow.instance.withdraw"
  },
  {
    "action": "workflow.task.approve",
    "capability_code": "workflow.task.approve"
  },
  {
    "action": "workflow.task.reject",
    "capability_code": "workflow.task.reject"
  },
  {
    "action": "workflow.task.transfer",
    "capability_code": "workflow.task.transfer"
  },
  {
    "action": "workflow.todo.list",
    "capability_code": "workflow.todo.list"
  }
]
```

`unmapped_capabilities` 删除的 64 个 code：`calendar.event.create`, `calendar.event.list`, `file.delete`, `file.detail`, `file.folder.create`, `file.list`, `file.move`, `file.rename`, `form.data.save`, `form.design.create`, `form.design.delete`, `form.design.detail`, `form.design.list`, `form.design.update`, `form.design.version.list`, `form.field.version.create`, `form.field.version.list`, `form.instance.list`, `im.message.send`, `info.article.create`, `info.article.detail`, `info.article.list`, `info.article.update`, `meeting.cancel`, `meeting.create`, `meeting.detail`, `meeting.list`, `meeting.participant.list`, `meeting.participant.reply`, `org.dept.list`, `org.form.template.list`, `org.post.list`, `org.user.detail`, `org.user.search`, `studio.asset.list`, `studio.component.list`, `studio.page.create`, `studio.page.detail`, `studio.page.list`, `studio.project.create`, `studio.project.detail`, `studio.project.list`, `studio.version.list`, `task.checklist.add`, `task.checklist.list`, `task.checklist.toggle`, `task.comment.add`, `task.comment.list`, `task.delete`, `task.detail`, `task.list`, `task.member.add`, `task.member.list`, `task.status.update`, `task.update`, `workflow.done.list`, `workflow.initiated.list`, `workflow.inst.detail`, `workflow.instance.start`, `workflow.instance.withdraw`, `workflow.task.approve`, `workflow.task.reject`, `workflow.task.transfer`, `workflow.todo.list`；保留 6 条：`form.table.create`, `form.table.list`, `notice.send`, `notice.unread.list`, `project.form.template.list`, `system.time.now`。

## 8. 发现的契约层结构性问题（本轮只报告，未越权修复）

### S1：Action Mesh 权限校验无登录级/通配语义，与能力真实权限现状冲突

- 证据：`ActionGatewayActionService.java:816-830`：`hasAnyPermission` 仅超管放行，否则 `required` 为空直接 false、必须命中 `user.getMenuPermission()` 真实码（无 `*`、无登录级通配）；而 122 个 workai 能力运行时 0 处权限校验，经典控制器大量仅 `@SaCheckLogin`。
- 影响/建议：本轮 64 条新契约只能绑定 D2/D3 治理控制器或经典控制器真实码，数十条存在语义偏差（表 3 备注逐条列明）。主会话需拍板：为登录级读/写能力补真实权限点，或确认治理权限码下发给普通员工角色，否则非超管调用会 `ACTION_FORBIDDEN`。

### S2：Action Mesh 执行器仅接线 4 个动作码，新契约入映射后仍无法执行

- 证据：`OaActionGatewayImpl.java:1112-1131`：`execute` switch 仅 `collab.task.create`、`collab.task.assign`、`collab.task.complete`、`form.design.publish` 四个分支；7 个只读动作抛 `[ACTION_READ_DIRECT]`；其余一律 `[ACTION_EXECUTOR_NOT_WIRED]`。
- 影响/建议：新增 64 条契约即使完成映射与晋级，经 `invoke()` 第 7 步仍会失败。需在允许改 Java 的迭代为执行器补分支（只分派到既有领域服务，保持 `ensureLoginMatches` 语义）。

### S3：既有 mapped `form.design.publish` 契约与执行器实现语义错位

- 证据：`OaActionGatewayImpl.java:1124-1126`：`form.design.publish` 分支实际调用 `saveFormData(formKey=args.formKey, version=args.version, args, ...)`，而契约 `spec/actions/form.design.publish.json` 声明的是发布表单设计（入参 `id`），且权限用 `system:config:edit`（`FormDesignController` publish 真实码为 `form:design:edit`，D3 治理为 `oa:formTemplate:publish`）。
- 影响/建议：执行器分支与契约语义不一致，且契约 input schema 允许多余 `tenantId`。建议后续迭代修正执行器分支或契约，本轮未改既有 mapped 文件。

### S4：既有 mapped 任务契约 schema 与能力 handler 不一致

- 证据：`spec/schema/action/collab.task.create.input.json` 用 integer `ownerId`/`projectId`，能力 handler（`OaTaskOkrCapabilities.java:51-66`）用 string；`collab.task.assign.input.json` 用 integer `taskId`/`executorId`，能力用 string；`collab.task.complete.input.json` 仅 required `taskId`（`confirmed` 可选），但能力在 `OaTaskOkrCapabilities.java:94-96` 强制 `confirmed=true` 否则抛异常。
- 影响/建议：经 Action Mesh 调用会因 integer/string 类型校验或缺少 `confirmed` 被 `ACTION_SCHEMA_INVALID` 或执行期异常拒绝。本轮未改既有 mapped 契约，新任务契约均按能力 schema 使用 string id。

### S5：23 条规划态/暂缓契约引用不存在的权限码

- 证据：`d2202.*`～`d2212.*`（除 `d2209.*`）共 20 条用 `workbench:task:list`/`workbench:schedule:save` 等，`workbench.layout.cards/pin/save` 3 条用 `workbench:layout:*`；`spec/permissions/registry.json` 均无这些码（与权限注册表逐条比对结果一致）。
- 影响/建议：一旦晋级或执行将永远 `ACTION_FORBIDDEN`（超管除外）；暂缓契约的 `agent_allowed=false` 与 `input_schema additionalProperties=true` 等也与真实 handler schema 不一致。本轮按约束未改这 22 条暂缓契约。

### S6：`spec/actions` 非递归加载/校验，子目录契约存在静默失效隐患

- 证据：`spec_lint.py:57`、`wave0_gate.py:265` 用 `glob("*.json")`；`ActionGatewayActionService.reloadSpecs()` 用 `Files.list`（第 700 行）；`common.iter_json_files`（`common.py:105-108`）虽支持递归但无调用方。
- 影响/建议：本轮借该特性暂存 `spec/actions/pending/`；但也意味着未来任何误放子目录的契约不会被 lint/G4 发现、不会被运行时加载。建议后续在 lint 增加「禁止 spec/actions 下存在非根目录 json」规则（属 scripts 变更，本轮禁改）。

### S7：`spec/schema/action-manifest.schema.json` 自身约束缺口

- 证据：`action-manifest.schema.json:39`：`rate_limit` 仅 `{"type":"object"}` 无 `additionalProperties:false`（`slo` 与 `idempotency` 有）；`audit` 的 `required` 只要求 `required`，未约束 `L3/L4` 与 `requires_confirmation/requires_human_approval/agent_allowed` 的组合关系（该组合由 `ActionGatewayActionService.validateManifest` 运行时兜底，schema 层无法提前 lint 出来）。
- 影响/建议：建议后续迭代为 schema 增加 `if/then`（L3/L4 → requires_confirmation=true；L4 → requires_human_approval=true & agent_allowed=false）与 `rate_limit` 结构约束；本轮未改 schema，避免影响既有 110 契约。

### S8：`spec/schema/action/*` 目录无 lint 覆盖，且 `spec/policies` 与 `spec/actions` 非 1:1

- 证据：`spec_lint.py:47-57` 只校验 `ontology/actions/events/policies/agents/ui/evals/perf` 目录，不校验 `spec/schema/**`；基线 actions=110 / policies=108（缺 `form.design.publish`、`notice.publish`）。
- 影响/建议：本轮补齐 `form.design.publish` 策略；`notice.publish` 为规划态未补。新 schema 文件由自校验脚本验证（第 9 节）。建议后续把 schema 目录纳入 lint（scripts 变更）。

### S9：新契约与既有规划态 D3 契约语义重叠（同一语义双契约）

- 证据：`workflow.instance.start`≈`d30102.start`、`workflow.task.approve`/`reject`≈`d30102.decide`、`workflow.task.transfer`≈`d30102.transfer`、`form.design.create`/`update`≈`d30201.save`、`form.design.delete`≈`d30201.act`、`studio.project.create`≈`d30501.save`；两套命名域不同（能力码 vs d3xxxx 治理码）。
- 影响/建议：主会话合并时需决定保留哪套为准，避免同一能力出现两条可映射契约与两套策略。

### S10：能力描述自带「需审批」文案与风险分级口径不一致

- 证据：多数写能力 description 写「（写操作，需审批）」，但按宪法 L1 低风险写（如 `task.comment.add`、`task.checklist.toggle`）可按 `requires_confirmation=false` + `agent_allowed=true` 建模；既有 mapped `collab.task.create` 为 L2 且 `requires_confirmation=false`（靠 risk=L2 触发 HITL，`ActionGatewayActionService.java:521-526`），`collab.task.complete` L3 却 `agent_allowed=true`。
- 影响/建议：本轮新契约统一按宪法分级（L2 显式 `requires_confirmation=true`、L3/L4 `agent_allowed=false`）；文案口径差异保留在 business_definition 原文未篡改。

## 9. 校验运行与原始输出

### 9.1 `py scripts/ai-native/spec_lint.py`（交付态）

```
[spec-lint] objects=41 actions=110 events=93 policies=173 agents=1 ui=32 features=33
[spec-lint] PASS
exit=0
```

### 9.2 `py scripts/ai-native/wave0_gate.py --report-only`（交付态）

```
[wave0-gate] mode=report-only registrations=122 distinct=122 red=0 warn=1 pass=7 skip=1
  G1   PASS 能力码唯一性（源码级） — 无重复能力码
  G2   PASS @Bean 方法名唯一性（静默覆盖风险） — 无同名 @Bean
  G3   PASS 写能力通道合规（AI 写操作须经领域应用服务） — 写能力 52 个：直写业务表 0（未豁免 0）、经网关 52、通道未识别 0
  G4   WARN 契约-运行时双向一致 — 有契约无实现 0、有实现无契约 0、契约未映射 0、已声明未映射 119、已声明规划态契约 106、暂缓契约 22（违规 0）
  G5   PASS 证据等级与生成方法（W0-02） — 证据目录 86 个：已标等级 86，缺等级/方法 0，E-A 无真实运行产物 0
  G6   PASS 状态单一来源一致性（W0-03） — completed.json 86 项 / evidence 目录 86 个；证据有但未登记 0，登记但无证据 0；feature 状态与任务不一致 否
  G7   PASS 指标分母一致性（W0-03） — 当前生成物权限分母 [1688]（1 个取值）
  G8   PASS 规范包必需目录（W0-03） — 必需目录齐备
  G9   SKIP 真实模型冒烟入口（W0-05） — 未指定 --with-model；本轮只做不依赖模型的落地
[wave0-gate] written evidence\W0-GATE\summary.json
gate_exit=0
```

说明：基线时（本轮开工前）G5 为 RED（E-A 无真实运行产物 12）、G4 亦为 WARN 且 `契约未映射 0`/`暂缓契约违规 0`；交付态 G5 已 PASS，属仓库并行会话的 evidence 改动，不是本任务所为（本任务未触碰 `evidence/**`）。运行 `wave0_gate.py --report-only` 自身会写 `evidence/W0-GATE/summary.json` 与 `mapping-draft.json`（脚本行为）。本任务未改动 `spec/actions/*.json` 根目录、`spec/mapping/**`、22 条暂缓契约，故 G4 计数与基线一致。

### 9.3 暂存契约自校验（因 lint/G4 不扫 pending 子目录）

```
pending_actions=64 inputs=64 outputs=64 new_policies=65 errors=0
VALIDATION PASS
```

覆盖：`validate_schema` 校验 action-manifest（64）与 policy（65）；object_type ∈ ontology（41）；events ∈ spec/events（93）；permissions ∈ registry（1688）；input/output schema 文件存在且 `type=object`、`properties` 存在、`required ⊆ properties`；运行时 `validateManifest` 规则复刻（L3/L4 `requires_confirmation=true`、L4 `requires_human_approval=true` 且 `agent_allowed=false`、COMMAND 必有 `preconditions`/`effects` 列表、非 QUERY 必有合法 `idempotency`）；每个新动作有且仅有 1 份策略且 condition 引用主权限码。

### 9.4 输入 schema 运行时子集模拟

```
simulated=64 errors=0
RUNTIME-SIM PASS
```

复刻 `ActionGatewayActionService.validateInput` 子集（`required`/`type`/`enum`/`minLength`/`minimum`/`additionalProperties:false`）：64 个输入 schema 用最小合法样本通过；追加多余字段被拒（64/64）；缺必填字段被拒（有 required 的全部）。

## 10. 假设与限制

- 判定依据为当前工作区源码与契约文件（含并行会话已产生的 evidence 变更，未触碰它们）。
- 输出 schema 仅描述真实返回键，不约束运行时可能出现的 null/类型漂移（`additionalProperties=true`）；`rs.getObject` 字段用 `{}` 不限定类型。
- 新契约未修改 `spec/mapping/**`，因此未真正进入 G4 覆盖；晋级后需按第 7 节重跑 lint/gate。
- 权限绑定为「可用真实码」的语义近似（详见 2.3 与表 3 备注）；最终权限治理决策（是否补登录级权限点、是否给角色下发治理码）属主会话/产品拍板。
- 6 条不可映射中，若后续新增 ontology 对象（如 `FormTemplate`/`FormTableDoc`/`NoticeMessage`）或 ADR 改变口径，可重新评估。

## 7. 2026-12-25 增补：3 个切片能力已补契约并转入映射

第 5 节里 orm.table.create / orm.table.list / 
otice.unread.list 三条「无等价本体对象」的结论已解除：

- 新增本体 spec/ontology/FormTableDoc.json（e_form_table_doc，列名取自 FormTableDocPO）与 spec/ontology/OaStationNotice.json（e_oa_notice，17 列取自 V20261210_02__schema_coverage_fe_domain.sql:1658-1677）。
- 新增动作契约 spec/actions/{form.table.create,form.table.list,notice.unread.list}.json 与对应 spec/policies/*.json、输入输出 schema；三条实现均不发事件，故未造事件契约。
- spec/mapping/action-capability.json 映射由 68 增至 **71**，unmapped_capabilities 由 54 降至 **52**；slice_check.py 告警由 3 降为 **0**。

仍需改业务代码才能闭环的偏差（不隐瞒）：

- 站内通知相关 Controller 全部只有类级 @SaCheckLogin（SysNoticeController.java:22），无专用权限码；契约暂绑同模块真实权限 
otice:options:query（语义为通知选项/公告策略查询），属**代理绑定**。
- e_form_table_doc 无 Controller 端点、无专用权限点；契约暂绑 ormdata:field:edit / ormdata:field:list（表单字段域真实权限码），同样是代理绑定。
- e_form_table_doc / e_form_table_content 全仓无 DDL 文件，列名以 PO 映射与能力 SQL 交叉核对；后续若补 DDL 需复核本体字段。
