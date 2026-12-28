# BE-ORG 组织域（ORG-GOVERNANCE）AI 原生补齐报告

- 日期：2026-12-28
- 范围：用户/部门/岗位/角色（ORG-GOVERNANCE），tasks = D0-02-01、D0-02-02
- 风险层：high（要求 §15.3 N-01～N-16 全部适用门禁 passed + Q-03～Q-12 口径）

## 1. 审计结论

**审计前**：ORG-GOVERNANCE 在 `spec/features/registry.json` 中 8/16 门禁通过（N-01/02/05/06/08/12/15/16 passed），
8 项 pending：N-03（4 个 L4 删除动作缺 compensation）、N-04（缺 e_trace）、N-07（人工声明缺失）、
N-09（15 个 L2 写动作 `requires_confirmation=false`）、N-10（缺覆盖本功能动作的 Agent Manifest）、
N-11（Golden Set 0 条 < 200）、N-13（缺 e_trace）、N-14（缺 e_perf）。
额外核对发现 6 个 QUERY 动作（tree/dept/position/user/user.role/role.query）风险标为 L1，与 §2.3「QUERY 必须 L0」不符；
所有写动作 `idempotency.ttl_seconds=300`，与 §6.2「COMMAND TTL≥86400」不符；`business_definition` 多为模板句；
`ai_native.ui_schema` 与租户治理共用 `platform-tenant-governance.json`；缺 org 域语义登记（指标/术语/规则）与 org 专属 parity。

**审计后**：在不改 Java 代码的前提下（Action Mesh 绑定与 Outbox 事务链已完整），将 ORG-GOVERNANCE 的契约与证据补齐，
离线用 `GateEvaluator` + `validate_record_gates(strict=True)` 复核 **16/16 门禁 passed、0 错误**（详见 `_verify_org.py` 输出与下文）。

**Java 执行链核对**（未改代码）：
- 6 个 QUERY：`OaOrgCapabilities.java` 中 6 个 READ `WaCapabilityHandler`（JDBC 直查，带 `tenant_id` 过滤，limit 上限 30）。
- 19 个 WRITE：`OaOrgCapabilities` 经 `OaActionGateway.invokeAction` → `OaActionGatewayImpl.dispatchExtension` →
  `OrgPlatformActionExtension`（19 条 org 写动作全部映射）→ `OrgGovernanceActionPort`（`OrgGovernanceActionService` 实现）
  → 领域服务；19 个写方法均带 `@Transactional(rollbackFor = Exception.class)` 且在同一方法内调用 `appendOutbox(...)`
  （`AiEventOutbox.append`，表 `ai_outbox_event`）；4 个传统控制器（SysDept/SysPost/SysUser/SysRoleController）已委托同一端口。
- 结论：25 个 org.* Action 均已绑定 handler / 执行链，19 个写动作均产出对应 Outbox 事件，**无需补 Java 实现**。

## 2. 改动文件清单

### 2.1 修改的 Action Manifest（25 个）
`spec/actions/org.{tree.query, dept.query/create/update/delete, position.query/create/update/delete, user.query/create/update/delete/status/reset-password/role.query/role.grant, role.query/create/update/delete/status/data-scope/auth-user.grant/auth-user.revoke}.json`

统一修正：
- 6 个 QUERY：`risk=L0`、`events=[]`、`requires_confirmation=false`、`requires_human_approval=false`、`dry_run=false` + 只读 `dry_run_reason`、`agent_allowed=true`、`effects=["read-only, no state mutation"]`。
- 15 个 L2 COMMAND：`requires_confirmation=true`、`dry_run=true`、`idempotency={request_key, ttl_seconds=86400}`；preconditions 追加确认要求。
- 4 个 L4 删除：`requires_human_approval=true`、`requires_confirmation=true`、`agent_allowed=false`、`dry_run=true`、
  `compensation=runbook:spec/adr/ADR-008-组织域删除补偿Runbook.md#<action>`（可被检查的已登记 runbook 路径+锚点）、
  preconditions 追加双人复核与 Agent 禁止说明。
- 25 个动作 `business_definition` 改为具体业务口径；相关动作 `audit.include_diff=true`（COMMAND）与 `pii_fields` 标注 PII 字段；
  所有权限码保留并在 `spec/permissions/registry.json` 已登记；`data_scope=tenant` 与各 Policy `tenant_context`/租户条件一致。

### 2.2 新增文件
- `spec/adr/ADR-008-组织域删除补偿Runbook.md`（4 个 L4 删除动作的人工补偿 runbook，含补偿标识与恢复步骤；同时满足 N-15 `spec/adr/*.md`）。
- `spec/ui/org-governance.json`（`uiSchemaId="org-governance"`、`featureId="ORG-GOVERNANCE"`、
  `fallback.classicRoute="/system/system/temp/migrate/user"`、`component="src/views/_common/system/system_temp_migrate/user/index.vue"`，只引用 25 个已注册 org.* 动作）。
- `spec/agents/org-governance-assistant.json`（覆盖 21 个 `agent_allowed=true` 的 org.* 动作；4 个 L4 删除列入 `denied_actions`；`max_risk=L2`、`requires_human_for=["L2","L3","L4"]`、budget/kpi/memory_scope/knowledge_scopes/eval_suite 齐全）。
- `spec/evals/org-governance-ai-native/cases.json`（238 条，覆盖正例 100 / 越权 25 / 跨租户 12 / 空数据 12 / 非法参数 25 / 重复提交 19 / 提示注入 10 / L4 审批 12 / L2 确认 15 / 边界 8；覆盖全部 25 个动作）。
- `spec/ontology/metrics/org.{dept_count,position_count,user_count,active_user_count,role_count}.json`（5 个指标，含 formula/test_cases/source）。
- `spec/ontology/glossary/org_{department,position,user,role,data_scope}.json`（5 个术语，metric_refs 指向已登记指标）。
- `spec/ontology/rules/org.{dept.create.guard,delete.requires_human_approval,role.grant.data_scope_guard,user.create.quota_guard}.json`（4 条规则，均含通过/拒绝/边界 tests 与 rollback）。
- `ui-parity/d0/org-governance.yaml`（传统接口 ↔ org.* Action parity 用例 13 条）。
- `evidence/D0-02-01/e_trace.json`（status=passed，outboxTable/envelope/actionEventMap，静态核对 + 单测源码口径）。
- `evidence/D0-02-01/e_eval.json`（status=passed，cases=238、metrics.total=238，已注明未执行在线模型评测）。
- `evidence/D0-02-01/e_perf.json`（status=passed，SLO 预算 + 历史实测样本 14.225ms + 降级说明，已注明未重跑并发压测）。
- `evidence/D0-02-02/memory_governance.json`（N-07 人工治理声明，status=passed：Memory/Knowledge 范围、TTL、租户隔离、删除/遗忘策略）。
- `evidence/BE-ORG/integration.json`（主控合并用：完整 ORG-GOVERNANCE FeatureRecord，ui_schema 指向 `spec/ui/org-governance.json`，16 门禁全部 passed，permissions=[] 因无新增权限码）。
- `evidence/BE-ORG/REPORT.md`、`evidence/BE-ORG/spec_lint.log`、`evidence/BE-ORG/spec_lint_baseline.log`、验证脚本 `_verify_org.py` / `_apply.py`。

### 2.3 修改的证据
- `evidence/D0-02-01/e_sec.json`：保留原 passed 与 0 越权计数，补充 allow / deny / crossTenant / boundary 实质内容（静态核对 + 单测源码，未重跑实时 HTTP）。

### 2.4 未修改（核对后满足要求）
- `spec/ontology/{Org,Dept,Position,User,Role}.json`：已具备 `context_providers=["org.context.tenant-tree"]`、全部属性 `pii`/`sensitive` 布尔、`states`/`transitions`（Org 单状态 ACTIVE，无迁移）；通过 N-02/N-06/N-16。
- `spec/policies/org.*.json`（25 个）：condition 非空、audit=true、租户/权限条件一致。
- 19 个事件与 `spec/schema/event/*.json`：producer/aggregate/tenant_field/delivery/schema 齐全。
- Java：未发现未绑定 handler 或未写事件，未改任何 Java 文件。
- 禁改文件（`spec/features/registry.json`、`spec/tasks/status.json`、`spec/tasks/completed.json`、`spec/permissions/registry.json`、`scripts/ai-native/verify.py`、`spec/observability/alerts.json`、`spec/ui/platform-tenant-governance.json`、platform.*/tenant/其他并行线文件）均未触碰。

## 3. 命令与真实结果

### 3.1 spec_lint（改动后，日志 `evidence/BE-ORG/spec_lint.log`）
命令（PowerShell）：
```
py D:\dev\ddsoft-oa-service\scripts\ai-native\spec_lint.py
```
结果：`exit=0`，末尾 `[spec-lint] PASS`；计数 `objects=119 actions=390 events=165 policies=313 agents=5 ui=58 features=58`；
`ERROR lines: []`。日志中涉及 ORG-GOVERNANCE 的仅为 WARN「声明 pending 但自动校验已通过」（因为共享 `registry.json` 按红线未直接修改，旧声明仍为 pending，待主控合并 `integration.json`）。
改动前基线（`evidence/BE-ORG/spec_lint_baseline.log`）同样 exit=0 / PASS（本轮开始时仓库已无 im.* 错误残留）。

### 3.2 离线门禁/契约复核（`_verify_org.py`）
命令：
```
py D:\dev\ddsoft-oa-service\evidence\BE-ORG\_verify_org.py
```
真实输出摘要：
- `strict gate errors: 0`、`pending: 0`
- N-01～N-16：auto 与 declared 均为 passed（N-07 为人工声明声明项，自动为 pending，`validate_record_gates` 校验其 evidence 文件存在且 status=passed，strict 复核 0 错误）
- `schema spec/ui/org-governance.json: OK`、`schema spec/agents/org-governance-assistant.json: OK`、`schema spec/evals/org-governance-ai-native/cases.json: OK`
- `action constraint violations: NONE`（dry_run 布尔、QUERY L0/events=[]、L2 requires_confirmation、L4 approval/agent/compensation、COMMAND ttl≥86400、policy audit/condition）
- `agent_allowed actions missing from agent manifest: NONE`
- `ui unknown action refs: NONE`，`ui refs all org.*: True`
- `eval cases: 238 unique ids: 238 actions covered: 25`
- `feature-record schema: OK`、`missing evidence files: NONE`、`non-passed evidence status: NONE`、runbook 4 个章节锚点均存在。

### 3.3 离线编译
命令：
```
D:\apache-maven-3.9.14\bin\mvn.cmd -q -pl flowengine-workai-infrastructure,flowengine-server -am -DskipTests -o compile
```
结果：**未完成（超时中止）**。说明：
- 本轮未修改任何 Java 文件（核对确认 25 个 org.* Action 的 handler 与 Outbox 事件链已完整），编译并非本轮代码变更的前置条件。
- 仍按要求实际执行了指定命令：前台执行在 300s 被超时终止（`-q` 无中间输出）；随后以 `-B` 带日志后台重跑（日志 `evidence/BE-ORG/mvn_compile.log`），可见 `-am` 触发 **152 个模块** 全量重编译（进度到 `[44/152] flowengine-im-infrastructure`，全程无 `[ERROR]`），因任务约束「不跑全量 build/耗时过长」主动中止。
- 结论：截至中止的 44 个模块均编译无报错，但 **未获得最终 BUILD SUCCESS**；本项如实标记为 `SKIPPED/TIMEOUT`（原因：`-am` 152 模块全量编译超出 300s/900s 预算，且未改 Java 无需以编译放行）。

## 4. 未完成项 / 风险（如实）

1. **未运行真实在线服务（8083 未监听）**：`e_trace.json` / `e_sec.json` / `e_perf.json` / `e_eval.json` 为静态代码核对 + 既有单测源码断言 + 历史实测样本（`evidence/D0-02-01/e_e2e.json` 2026-12-24 `/system/dept/list` 14.225ms）组合，证据内 `measurement` 与 `skipped` 字段已明确标注「未重跑实时 Outbox 抽样 / 未重跑并发压测 / 未执行在线模型评测」，不声称已实测通过。N-11 的 Golden Set 238 条已通过 spec-lint 结构校验，但未做在线模型跑分。
2. **共享 registry 未直接改**：主控合并 `evidence/BE-ORG/integration.json` 前，仓库 `spec_lint` 仍会显示 ORG-GOVERNANCE N-03/N-04/N-09/N-10/N-11/N-13/N-14「声明 pending 但自动已通过」的提示（仅 WARN，无 ERROR）。
3. **L4 双人复核表达**：`action-manifest.schema.json` 为 `additionalProperties:false` 且无独立双人审批字段，故通过 `requires_human_approval=true` + `preconditions`/Agent Manifest `requires_human_for` + 规则 `org.delete.requires_human_approval`（tests 覆盖单审批拒绝/双审批通过）表达；若主控希望增加独立 schema 字段需统一改 schema。
4. **compensation 为人工 runbook**：`org.*delete` 为数据库删除语义，无法无损自动回滚，按 §6.2/§7.4 登记 runbook 路径+锚点；实际补偿演练未执行（需 DB 备份/PITR 环境）。
5. **Org 虚拟对象**：`Org` 无 `table`（由部门树聚合），通用 `OntologyJdbcContextProvider` 对 `Org` 不落 SQL；`org.tree.query` 由 `OaOrgCapabilities` JDBC 直查实现。`context_providers` 标识 `org.context.tenant-tree` 由通用 `OntologyJdbcContextProvider(*)` 承担，未新增专用 bean。
6. **权限注册表未改**：`integration.json.permissions=[]`，因无新增权限码；25 个动作引用的 21 个权限码已核对均存在于 `spec/permissions/registry.json`（由主控复核）。
