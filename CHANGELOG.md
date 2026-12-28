# Changelog

本文件记录 FlowEngine OA Service 的版本变更。版本口径遵循 SemVer，当前版本以根 `pom.xml` 为准（`6.0.0`，发布 tag 形如 `v6.0.0`）；Flyway 迁移只追加，回滚脚本位于 `script/ddl/postgresql/rollbacks/`。

## [Unreleased] - 2026-12-28

### Added

- **流程模块 AI 原生 4.0 契约（D3-WORKFLOW-MODEL / D3-WORKFLOW-INSTANCE / D3-WF-AI-ORCH / WORKFLOW-RUNTIME，任务 D3-01-01 ~ D3-01-04）**：新增/完善 10 个 `workflow.*` Action Manifest（`workflow.todo.list` / `workflow.done.list` / `workflow.initiated.list` / `workflow.inst.detail` 为 QUERY L0；`workflow.instance.start` 为 COMMAND L2；`workflow.task.approve` / `workflow.task.reject` / `workflow.task.transfer` / `workflow.instance.withdraw` 为 COMMAND L3；`workflow.ai.step` 为 COMMAND L1）及其 `spec/schema/action/*.input.json` / `output.json`、Policy、Event 契约；新增 `spec/ui/workflow-runtime.json`、`ui-parity/workflow/workflow-runtime.yaml`、`spec/policies/workflow.ai.step.json`，并在 `spec/features/registry.json` 登记 `WORKFLOW-RUNTIME`（domain D3 / P1 / high / owner d3-workflow-team / tasks D3-01-04）。
- **流程域验收工具与覆盖矩阵（W7）**：新增 `scripts/ai-native/backend_acceptance.py`（按 `--feature` 输出 `evidence/<FEATURE>/backend_acceptance.json`，逐条计算 §15.3 A-F 项与 `fail_count`/`p0_p1_open`）、`scripts/ai-native/coverage_matrix.py`（输出 `docs/ai-native/acceptance/coverage-matrix.json`，覆盖 功能↔Action↔Handler↔ObjectType/指标↔UI/Agent↔测试/证据 并列出未实现/未覆盖项）、`scripts/ai-native/live_d3_http_perf.py`（对运行中的 8083 执行真实 HTTP 读路径 + `POST /action/invoke` dryRun 写闸门压测，产出 `evidence/D3-RUNTIME/raw/D3-01-04-http-perf.json`）。
- **审计串联查询端点（D-03，§13.2）**：新增 `GET /workai/admin/ai-native/audit/{traceId}`（`AiNativeAuditController`，`@SaCheckPermission("system:config:list")`），服务层 `D3AuditTrailService.traceChain(traceId)` 经 `D3AuditTrailMapper` 按 traceId 串联 `fe_ai_run`/`fe_ai_run_step`/`fe_ai_approval`/`sys_action_invocation`/`sys_event_outbox`/`fe_ai_audit_log` 返回 `chain` 计数。
- **性能口径 ADR**：新增 `spec/adr/ADR-010-流程域性能口径与压测数据规模说明.md`（记录读/写 dryRun 实测数据规模与 SLO 对照、未覆盖项；未申请豁免）。
- **双渠道真库 parity 测试**：新增 `D3WorkflowParityRealDbTest`（`d30101.save`/`d30102.start`/`d30103.save`）与 `WorkflowRuntimeParityRealDbTest`（`workflow.instance.start`，经典 REST vs Action 网关 L2 HITL 确认），两测试按 action 合并输出 `evidence/D3-RUNTIME/raw/D3-01-04-parity.json`。

### Changed

- **D3 流程契约补全**：`spec/actions/{d30101.save,d30101.publish,d30102.start,d30102.decide,d30102.transfer,d30103.save,d30103.act,workflow.instance.withdraw,workflow.task.approve,workflow.task.reject,workflow.task.transfer}.json` 补齐/调整 `dry_run_reason`、`compensation`（L3/L4）、`requires_confirmation` / `requires_human_approval` 与风险等级；`spec/ontology/{D3WorkflowModel,D3WorkflowInstance,D3WfAiOrchestration,AgentOsTask}.json` 补 `context_providers`、属性 `pii`/`sensitive` 标记与 `D3WorkflowInstance.actions` 对 10 个 `workflow.*` 动作的引用；`spec/ui/{d3-workflow-model,d3-workflow-instance,d3-wf-ai-orch}.json` 同步组件/绑定。
- **流程写动作与事件映射**：`AbstractD3SliceService.actEventName(...)` 支持子类按契约映射领域事件名（`D3WfAiOrchestrationActionService` 将 `simulate`/`publish` 映射为 `D3WfAiSimulated`/`D3WfAiPublished`），避免 Outbox 出现未登记裸动作名。
- **流程运行层读能力跨租户隔离**：`OaWorkflowCapabilities`、`WorkflowTodoCapability`、`WorkflowDoneCapability` 的查询 SQL 增加 `tenant_id` 谓词（`fe_wf_inst_info` / `fe_wf_task` / `fe_wf_opinion` bigint 表映射上下文租户，`fe_wf_inst_step` varchar 原值比较）；`OaCapabilitySupport` 提供 `tenantIdNumeric`。
- **经典 REST 渠道与 Action 网关同账本/同事件语义（B-12）**：`ProcessInstanceController.start` 增加 `@Transactional(rollbackFor=Exception.class)`、成功审计（`D3ClassicRestAudit.recordSuccess`）与声明事件 `D3WorkflowInstanceStarted` 事务内 Outbox 发布（失败回滚）；`D3ClassicRestAudit` 新增 `currentTraceId`/`buildActionEventPayload`/`publishDeclaredEvent`。
- **网关领域事件统一发布（B-15）**：`ActionGatewayExecutionScope` 捕获网关执行中领域服务申报的事件，由 `ActionGatewayActionService` 经 Event Backbone 统一发布一次，消除领域 + 网关 Outbox 双写。

### Fixed

- **D3 确认令牌摘要不一致**：`D3SecuritySupport.confirmDigest` 对 payload 做规范化（剔除 `confirmToken`、对象键字典序排序）后再摘要，修复签发摘要与执行校验摘要永不匹配的问题，同时保持 payload 内容强绑定。
- **流程外键/租户越权读取**：`workflow.*` 四个读能力在真实 PostgreSQL 下按 `tenant_id` + 本人/参与人范围过滤，跨租户探针（`tenant_id=999/'999'`）对上下文租户不可见；`workflow.inst.detail` 跨租户返回流程实例不存在。
- **网关事件 aggregateId 绑定缺陷**：`ActionGatewayActionService.aggregateId(args,business)` 白名单缺少 `instId`，导致 `workflow.instance.start` 网关 Outbox `aggregateId` 回退命中 `args.procId` 而非新建实例 `instId`；已加入 `instId`，双渠道事件 `aggregateId==inst_id`、`eventTable.equal=true`。

### Tests

- 新增/扩展真实 PostgreSQL 集成与能力测试：`D3WorkflowRealDbIntegrationTest`（6 用例，覆盖 D3-01-01~03 真实 PG 写/回滚/安全/Outbox）、`D3SliceAGatewayRemediationTest`（5 用例：真实网关+真实 PG 审计/Outbox/并发同 key/dryRun/治理 Controller MockMvc）、`D3WorkflowRuntimeRemediationTest`（6 用例：B-06 并发同 key、B-07 dryRun、B-09 故障注入、B-15 workflow.ai.step Outbox、D-03 审计串联、越权拒绝）、`D3WorkflowActionMeshOutboxTest`（2 用例，经 Action Mesh 全链路验证 PENDING_CONFIRMATION → APPROVED → SUCCESS 与声明事件 Outbox）、`WorkflowRuntimeRealDbCapabilityTest`（3 用例，读能力真实 PG 越权/租户隔离 + 写能力参数护栏与网关分派）、`WorkflowRuntimePerfSmokeTest`（能力层 8 并发/1600 次直连 JDBC 冒烟）、`D3ControllerMockMvcTest`（11 用例路由/契约/权限）、`AiKernelCapabilitiesTest`（3 用例）、`D3ActionSupportTest`（8 用例）、`D3WorkflowSliceAActionExtensionTest`（扩展边界用例）；`D3WorkflowModelActionServiceTest`（7）、`D3WorkflowInstanceActionServiceTest`（11）、`D3WfAiOrchestrationActionServiceTest`（9）、`OaD3WorkflowSliceACapabilitiesTest`（4）。
- Golden Set 确定性评测 4 套 ×200 例全部通过（`evidence/D3-01-0{1..4}/e_eval.json`，2026-12-28 10:41 刷新）；`action_binding_check.py` 17 个流程动作全部唯一绑定（`evidence/D3-01-0{1..4}/e_binding.json`）。
- 本轮补充/修正测试与证据工具：新增 `D3WorkflowIdempotencyConflictTest`（同 key 不同参数 `ACTION_IDEMPOTENCY_CONFLICT`/HTTP 409，raw `D3-01-04-idempotency-conflict.json`）、`ActionGatewayIdempotencyHttpTest`（MockMvc 409）、`D3ClassicRestAuditTest`（7 用例）及共享核心类覆盖率测试（`EventBackboneActionServiceCoverageTest`、`D3SecuritySupportTest`、`AbstractD3SliceServiceCoverageTest`、`OaCapabilitySupportTest` 等）；重写 `AiNativeAuditControllerTest`（3 用例：真实 `SaInterceptor` 匿名 401、已登录缺权限 403、授权 200 与响应脱敏，raw `D3-01-04-audit-security.json`）；新增 `WorkflowReadActionExtensionTest`（4 用例）、`OaActionGatewayImplCoverageExtensionTest`（6 用例）、`ProcessInstanceControllerStartAuditTest`（4 用例）；新增 `scripts/ai-native/run_d3_workflow_tests.py` 真实跑 4 阶段 Maven 并生成 `evidence/<TASK>/e_tests.log`/`e_lint.json` 与 `evidence/D3-RUNTIME/raw/d3-test-run.json`（surefire 仅统计本阶段选中类且本阶段新生成报告）。2026-12-28 11:32~11:37 实跑：system 23 类 228 tests / 0 failures / 0 errors / 0 skipped，workai 6 类 25 tests / 0/0/0，workflow-api 1 类 4 tests / 0/0/0，server 7 类 81 tests / 0/0/0。
- 覆盖率（2026-12-28 11:33~11:37 JaCoCo 报告，csv 均晚于 exec 且晚于最后测试源 11:17:56）：新增/小类整类行覆盖 `WorkflowReadActionExtension` 22/22=100%、`AiNativeAuditController` 1/1=100%、`D3AuditTrailService` 141/150=94.00%、`D3WorkflowModelActionService` 224/227=98.68%、`ActionGatewayActionService` 1087/1157=93.95%、`D3ClassicRestAudit` 56/58=96.55% 等；本轮修改的既有大文件 `OaActionGatewayImpl` 与 `ProcessInstanceController` 按 §13.1/§15.3 字面改动行口径校验：改动行覆盖 117/120=97.5%（未覆盖 425/451/452）与 34/34=100%，**整类行覆盖仅 1012/1774=57.05% 与 48/271=17.71%**（如实披露，口径是否被独立验收人接受待裁决）。
- 真实 HTTP 层压测（最新：`evidence/D3-RUNTIME/raw/D3-01-0{1..4}-http-perf.json`，2026-12-28 11:30:27~11:31:46，8083 运行中 pid 29356 旧构建，未重启；客户端匀速节流读 18 rps / 写 15 rps 以遵守 tier0 单用户 20 req/s 配额）：4 任务读路径各 4 并发/180 次、p95 分别 **316.459（failed，>300ms）** / 83.123（passed） / **332.629（failed）** / **305.231（failed）** ms、p99 565.054 / 103.163 / 571.530 / 480.055ms（≤1000ms）、错误率 0；写路径 `POST /action/invoke` `dryRun=true` 各 4 并发/60 次 p95 分别 121.917 / 284.640 / 327.241 / 412.616ms（≤1500ms）、错误率 0；并发仅 4（§13.1 要求 5000）、写路径均 dryRun 不等价真实写事务、`ADR-010` 未申请豁免 → D-08 FAIL。旧 09:xx（pid 16276）passing 数据已被本轮结果取代，不再作为通过依据；数据规模（治理表真实行数 0，流程运行表 31/52/15/46 行）、进程 CPU/工作集与 `jcmd GC.heap_info` 采样仍在 raw 中记录。
- 新增 `scripts/ai-native/refresh_d3_e2e.py`（真实 8083 登录 + 各任务读路径 + 无效 token 401 对照，刷新 `e_e2e.json`；凭据仅从 `ddsoft-oa-web/.env.dev.local` 内存读取不落盘）；本轮 11:37 因 8083 与 9527 均已不在运行（原 pid 29356 已退出，非本轮操作，未擅自重启），`refresh_d3_e2e.py` 连接被拒，`e_e2e.json` 仍为 10:43 旧文件，早于最后测试源改动 11:17:56 → F-01 新鲜度 FAIL。

### Documentation

- 三轮独立 verifier 复核（只读）结论 **REJECT**（MUST FAIL：D-08、A-07、F-01、F-02、F-03、F-04；D-07 PASS；D-11 按改动行口径 PASS 并保留整类覆盖率 57.05%/17.71% 争议；F-06 脚本判 PASS 但独立复核指出 `spec/features/registry.json` 4 个 feature 仍为 `status=done`、`N-14=passed`（note 仍写 2026-12-25 压测）与实际 e_perf=failed/spec_lint N-14 矛盾，未发现伪造证据或弱化验收脚本；文档已按其意见同步复核结论与 registry 矛盾披露）。
- 新增/刷新验收与覆盖产物（2026-12-28 11:42 最终复跑）：`docs/ai-native/acceptance/coverage-matrix.json`（4 Feature / 17 Action 全部绑定；unimplementedOrUncovered=86：无指标登记 22、无 Agent Manifest 21（N-10 N/A）、未验证范围 26、**evidence_not_passed 17**（本轮证据未通过，如实单列））；`evidence/<FEATURE>/backend_acceptance.json` 4 个 feature 均为 **FAIL**：D3-WORKFLOW-MODEL（38 PASS/6 FAIL/21 N/A，fails=A-07,D-08,F-01,F-02,F-03,F-04）、D3-WORKFLOW-INSTANCE（39/5/21，fails=D-08,F-01,F-02,F-03,F-04）、D3-WF-AI-ORCH（38/6/21，fails=A-07,D-08,F-01,F-02,F-03,F-04）、WORKFLOW-RUNTIME（39/6/20，fails=A-07,D-08,F-01,F-02,F-03,F-04）；p0_p1_open=2（REM-03/REM-04 OPEN）；`docs/ai-native/acceptance/WORKFLOW-AI-NATIVE-4.0-ACCEPTANCE.md` 全量重写为结论 **REJECT**；`remediation-WORKFLOW-REM-03.md`/`REM-04.md` 改为 OPEN，`REM-01.md`/`REM-02.md` 条款在最新验收中仍 PASS 维持 VERIFIED（测试计数与 raw 刷新时间已同步）。
- 同步 `spec/features/registry.json` 中 4 个流程 Feature 的 N 门禁状态与任务映射；旧 REST 接口路径/字段未做破坏性变更（`/d3/workflow-*` 与 `/process/*` 保留）。

### Migration & Rollback

- 流程模块迁移脚本沿用既有 `script/ddl/postgresql/migrations/V20270131_01__d3_workflow_model_governance.sql`、`V20270131_02__d3_workflow_instance_governance.sql`、`V20270131_03__d3_wf_ai_orch.sql`（已在测试库执行通过：`evidence/D3-RUNTIME/summary.json` `realPostgres.allMigrationsApplied=true`）；**2026-12-28 本轮流程模块改造未新增/修改表结构，无新迁移脚本**。
- 回滚：对应回滚脚本 `script/ddl/postgresql/rollbacks/V20270131_01__down.sql`、`V20270131_02__down.sql`、`V20270131_03__down.sql` 已存在，按迁移逆序执行；本轮代码/契约变更回退只需回退对应文件，不涉及数据迁移。L3 写动作的 `compensation` 指向已注册 Action / `spec/adr/ADR-009-流程域补偿Runbook.md`（含 `## d30102.decide`），8 个动作的补偿演练见 `evidence/D3-RUNTIME/raw/D3-01-0{1..4}-compensation-drill.json`（11:34 重跑）；整改单 `remediation-WORKFLOW-REM-01.md`/`REM-02.md` 条款在最新验收中仍 PASS 维持 VERIFIED；`remediation-WORKFLOW-REM-03.md`（D-08/D-11/F-01/F-02/F-03/A-07）与 `remediation-WORKFLOW-REM-04.md` 为 OPEN，整体验收结论为 REJECT（D-08 性能未达标、e_perf/spec_lint/verify 级联、8083/9527 停止导致 e_e2e 无法刷新、F-01 新鲜度失败）。

## [6.0.0] - 2026-12-25

### Fixed

- **D2-07-01 公告/制度发布链路错接**：`D2NoticeActionService` 现在通过 `SysD2NoticePolicyMapper` 真正读写 `sys_d2_notice_policy`，按 `docCode`（`biz_key`）+ `tenant_id` 维度保存受控记录，以 `request_key` 和唯一索引 `uk_notice_req` 做幂等（含并发冲突回读），状态流转支持 `DRAFT` / `PENDING_REVIEW` / `ACTIVE` / `ARCHIVED`，发布新版本时自动归档同 `docCode` 旧 `ACTIVE` 记录，跨租户访问拒绝。
- **`notice.publish` 语义纠正**：`D2ActionDelegateImpl` 的 `notice.publish` 不再调用 `InfoArticleService.publish` 写资讯文章，改为委派公告策略链路 `D2NoticeActionPort.applyPolicy`；资讯文章发布保留为独立动作码 `info.article.publish`；移除未使用的 `SysNoticeApplicationService` 注入。

### Added

- 新增 `script/ddl/postgresql/rollbacks/V20270131_01..16__down.sql` 共 16 份回滚脚本，覆盖同期建表迁移（`V20270131_01..13`、`15`）、列与索引变更（`V20270131_14`）以及 jsonb→text 对齐与唯一键调整（`V20270131_16`）。

### Tests

- `D2NoticeActionServiceTest` 保留双轨六项行为不变量并补充真实断言：正常保存落库（`DRAFT`）、`request_key` 重复提交幂等、唯一键并发冲突回读、发布新版本归档旧生效版本、状态流转与非法流转拦截、跨租户流转拒绝、非法 JSON 载荷拦截。
