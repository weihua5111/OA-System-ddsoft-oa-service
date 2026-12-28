# BE-APPADMIN 交付报告：应用管理（/app-admin）AI 原生对象化治理

任务：APP-ADMIN-01 ｜ 责任域：D0 ｜ 风险层：high ｜ Owner：app-platform-team ｜ 状态：in_progress
交付日期：2026-12-28 ｜ 工作目录：`D:\dev\ddsoft-oa-service`

---

## a) 审计结论

### 1. 前端页面与既有后端链路
- `/app-admin` 路由：`src/router/elegant/routes.ts`（name `app-admin`，component `src/views/_business/app-admin/index.vue`）。
- 前端调用两套既有 REST：
  - `/sys/form/app/*`（`flowengine-form-api/.../web/form/AppController.java`）：`list` / `page` / `get` / `findByIds` / `save` / `del` / `getBadge` / `recentlyUsed` / `initApp` / `findSubscriptAppList`，全量 `@SaCheckLogin`。
  - `/sys/appAdminClassify/*`（`flowengine-admin-api/.../web/business/AppAdminClassifyController.java`）：`list` / `getTree` / `get` / `getListByIds` / `save`（`@SaCheckPermission("sys:appClassify:add")`）/ `del`、`delBatch`（`@SaCheckPermission("sys:appClassify:remove")`）。
- 既有领域服务：`AppService`（bean `formAppService`，实现 `AppApplicationService`，操作 `fe_app` 全局应用目录，无 `tenant_id` 列，`appShowStatus` 1=上架 / 0=下架）；`AppAdminClassifyService`（操作 `sys_app_admin_classify`，含 `tenant_id`、`del_flag`、有子分类时删除抛异常）。
- 原有写守卫：`AppController.save/del` 内联 `LoginHelper.isAdmin()` 超管判断；分类写接口用 Sa-Token 权限注解。
- 既有权限码（`spec/permissions/registry.json`）：`sys:app:add`、`sys:app:edit`、`sys:app:import`、`sys:app:remove`、`sys:appClassify:add`、`sys:appClassify:remove`。**无新增权限码**。

### 2. 先例与网关口径（已按先例实现）
- 先例：`CarouselActionPort` / `CarouselActionService` / `CarouselActionExtension` + 控制器委托；`HelpDocsAction*` 同形态。
- `ActionGatewayActionService.invoke` 顺序：RBAC(manifest permissions) + PolicyKernel 一致性 → Agent L4/`agent_allowed=false` 拒绝 → governance → input schema 校验 → 幂等 `requestKey` → dry-run → HITL（L3/L4，L4 另需 `requires_human_approval=true` 且 `agent_allowed=false`）→ `ActionExecutorPort`（`OaActionGatewayImpl` 委派 `ActionExecutorExtension`）→ 按 manifest `events` 发布到 Outbox。
- `D2ActionSupport.requirePermission(perm)`：未登录 `[D2_UNAUTHENTICATED]`；非超管且 `menuPermission` 不含 perm `[D2_FORBIDDEN]`；返回 `TenantIsolationGuard.requireTenantId()`。
- Outbox 表：`ai_outbox_event`（列 id/event_id/event_type/aggregate_type/aggregate_id/tenant_id/partition_key/payload/status/retry_count/last_error/created_at/published_at；会话审计只读核验时 844 行），由 `JdbcAiEventOutbox` 在事务内 `INSERT ... status='PENDING'`。

### 3. 对象化设计（9 个固定 Action）
| Action | 类型 | 风险 | 确认/审批 | events | policies | 权限口径 |
|---|---|---|---|---|---|---|
| `app.list` | QUERY | L0 | 否 | `[]` | `sys:app:edit` | 登录+租户（经典读接口保持 `@SaCheckLogin`） |
| `app.detail` | QUERY | L0 | 否 | `[]` | `sys:app:edit` | 同上 |
| `app.create` | COMMAND | L2 | confirmation | `AppCreated` | `sys:app:add` | `D2ActionSupport.requirePermission` |
| `app.update` | COMMAND | L2 | confirmation | `AppUpdated` | `sys:app:edit` | 同上（库中现状+非空入参合并） |
| `app.delete` | COMMAND | L4 | confirmation + human_approval + `agent_allowed=false` | `AppDeleted` | `sys:app:remove` | 补偿 `runbook:spec/adr/ADR-009-应用管理删除补偿Runbook.md#app.delete` |
| `app.status` | COMMAND | L2 | confirmation | `AppStatusChanged` | `sys:app:edit` | 作用于 `appShowStatus`（0/1 校验，合并现值后保存） |
| `app.classify.list` | QUERY | L0 | 否 | `[]` | `sys:app:edit` | 登录+租户（支持 `tree` 参数，默认树） |
| `app.classify.save` | COMMAND | L2 | confirmation | `AppClassifySaved` | `sys:appClassify:add` | 库中现状+非空入参合并，`@NotBlank groupName` |
| `app.classify.delete` | COMMAND | L4 | confirmation + human_approval + `agent_allowed=false` | `AppClassifyDeleted` | `sys:appClassify:remove` | 补偿 `runbook:...#app.classify.delete`；有子分类时保留领域异常 |

- 对象类型：`App`（`fe_app`，`tenant_scoped=false`，全局应用目录但读写均要求租户上下文）、`AppClassify`（`sys_app_admin_classify`，`tenant_scoped=true`）；全部属性带 `pii`/`sensitive` 布尔标记，`context_providers` 已声明。
- Agent：`app-admin-assistant`（employee_id `DE-APP-001`，`max_risk=L2`，`allowed_actions` 7 个不含 L4，`denied_actions=["app.delete","app.classify.delete"]`，`eval_suite=spec/evals/app-admin-ai-native/cases.json`）。
- Golden Set：`spec/evals/app-admin-ai-native/cases.json` 共 **203** 条（tier `core`，≥200 high 阈值），覆盖 9 个动作的意图、L2 确认、L4 人工审批、Agent 拒绝 L4、越权、跨租户、非法参数、注入、幂等、子分类守卫、边界文案等。

### 4. 双轨同源实现
- 端口 `AppAdminActionPort` 放在 `flowengine-domain`（纯 JDK 类型：`Map`/`List`），`flowengine-form-api`（经 form-domain 传递）与 `flowengine-admin-api` 均可见，无需改 pom、无 api→api 依赖。
- 实现 `AppAdminActionService`（`flowengine-server/web/service`）统一：读路径 `LoginHelper.getLoginUser()` + `TenantIsolationGuard.requireTenantId()`；6 个写方法 `@Transactional(rollbackFor = Exception.class)`，内部 `support.requirePermission(...)` + 事务内 `appendOutbox(...)` 写 `ai_outbox_event`；带 `requestKey` 时幂等 replay/projection；`dryRun` 返回预览不落库。
- `AppAdminActionExtension` 实现 `ActionExecutorExtension`，`SUPPORTED` 覆盖全部 9 个 Action，仅做参数归一化并委派端口（`app.create` 拒绝带 id；`app.delete` 兼容 ids list/string；`app.classify.list` 支持 tree；`app.classify.delete` 取 `reqLong(id)`）。
- 控制器委托：`AppController` 的 list/page/get/findByIds/save/del 与 `AppAdminClassifyController` 全部 7 个端点改为经 `AppAdminActionPort`；**保留原 URL、Sa-Token 注解、DTO、返回体形态**；`AppController` 其余（getBadge/recentlyUsed/initApp/findSubscriptAppList）仍走既有 `AppService`/`AppQuicklyService`。
- 领域服务最小改动：
  - `AppApplicationService.save(...)` 返回 `R.ok("保存成功", app.getId())`（原 data 为字符串 "保存成功"），用于 Outbox `aggregateId` 与 AI 输出；`AppController.save` 经典响应体仍为 `R.ok()`（`R<Void>`），前端不受影响。
  - `AppAdminClassifyService.save(...)` 由 `void` 改为返回 `Long` id（唯一调用方 `AppAdminClassifyController` 已改为走端口）。

### 5. 基线
- 审计起点 `spec_lint`：`ok=true, errors=0`（counts: ontology=119, actions=390, events=165, policies=313, agents=5, ui=58, metrics=51, glossary=61, rules=54, features=58）。交付后再次运行仍为 `ok=true, errors=0`（当前 counts 已含其它并行线新增文件：ontology=125, actions=417, events=185, policies=340, agents=8, ui=61, metrics=58, glossary=69, rules=64, features=58）。

---

## b) 改动文件清单

### 后端 Java（8 个文件：3 新建 + 5 修改）
新建：
- `flowengine-domain/src/main/java/org/flowengine/domain/app/port/AppAdminActionPort.java`（端口接口，14 个方法）
- `flowengine-server/src/main/java/org/flowengine/web/service/AppAdminActionService.java`（端口实现：权限/租户 fail-closed、事务、Outbox、幂等、dryRun）
- `flowengine-server/src/main/java/org/flowengine/web/service/AppAdminActionExtension.java`（`ActionExecutorExtension`，覆盖 9 个 Action）

修改（最小改动）：
- `flowengine-form-api/src/main/java/org/flowengine/web/form/AppController.java`（构造函数新增端口注入；CRUD 6 端点委托端口；移除 save/del 的 `LoginHelper.isAdmin()` 内联超管守卫；其余端点与注解不变）
- `flowengine-form-application/src/main/java/org/flowengine/form/application/form/service/AppApplicationService.java`（`save` 返回保存后的 id）
- `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/application/business/service/AppAdminClassifyService.java`（`Long save(...)`）
- `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/application/business/service/impl/AppAdminClassifyServiceImpl.java`（返回持久化 id）
- `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/business/AppAdminClassifyController.java`（7 端点委托端口，保留 URL/注解/返回体）

### spec 契约（新建）
- 对象：`spec/ontology/App.json`、`spec/ontology/AppClassify.json`
- 动作：`spec/actions/app.list.json`、`app.detail.json`、`app.create.json`、`app.update.json`、`app.delete.json`、`app.status.json`、`app.classify.list.json`、`app.classify.save.json`、`app.classify.delete.json`（9 个）
- 策略：`spec/policies/app.list.json`、`app.detail.json`、`app.create.json`、`app.update.json`、`app.delete.json`、`app.status.json`、`app.classify.list.json`、`app.classify.save.json`、`app.classify.delete.json`（9 个）
- 事件：`spec/events/AppCreated.json`、`AppUpdated.json`、`AppDeleted.json`、`AppStatusChanged.json`、`AppClassifySaved.json`、`AppClassifyDeleted.json`（6 个）
- 事件 payload schema：`spec/schema/event/appcreated.json`、`appupdated.json`、`appdeleted.json`、`appstatuschanged.json`、`appclassifysaved.json`、`appclassifydeleted.json`（6 个）
- 动作输入/输出 schema：`spec/schema/action/app.*.input.json` + `app.*.output.json`（9 动作 × 2 = 18 个）
- UI：`spec/ui/app-admin.json`（classicRoute `/app-admin`，component `src/views/_business/app-admin/index.vue`）
- Agent：`spec/agents/app-admin-assistant.json`
- Evals：`spec/evals/app-admin-ai-native/cases.json`（203 条）
- 语义登记：`spec/ontology/metrics/appadmin-app_count.json`、`appadmin-classify_count.json`；`spec/ontology/glossary/appadmin-app.json`、`appadmin-classify.json`；`spec/ontology/rules/appadmin-delete-requires-human-approval.json`、`appadmin-classify-delete-children-guard.json`、`appadmin-status-valid-values.json`
- UI Parity：`ui-parity/d0/app-admin.yaml`（9 条）
- ADR/Runbook：`spec/adr/ADR-009-应用管理删除补偿Runbook.md`（含 `#app.delete`、`#app.classify.delete` 补偿章节）

### 证据与交付
- `evidence/BE-APPADMIN/integration.json`（lane=BE-APPADMIN，FeatureRecord `APP-ADMIN`，`permissions=[]`，notes 说明）
- `evidence/BE-APPADMIN/REPORT.md`（本文件）
- `evidence/BE-APPADMIN/spec_lint.log`（`py scripts/ai-native/spec_lint.py --json` 实际输出，exit 0）
- `evidence/BE-APPADMIN/compile.log`（Maven 编译实际输出）
- `evidence/BE-APPADMIN/feature_gate_check.json`（FeatureRecord schema + GateEvaluator/validate_record_gates(strict) 结果）
- `evidence/BE-APPADMIN/tools/generate_eval_cases.py`、`evidence/BE-APPADMIN/tools/validate_app_admin.py`
- `evidence/APP-ADMIN-01/e_trace.json`、`e_sec.json`、`e_eval.json`、`e_perf.json`、`memory_governance.json`

未改共享文件（由主控合并）：`spec/features/registry.json`、`spec/tasks/status.json`、`spec/tasks/completed.json`、`spec/permissions/registry.json`、`scripts/ai-native/verify.py`、`spec/observability/alerts.json`。

---

## c) 运行命令与真实结果

### 1. spec_lint
```powershell
py scripts/ai-native/spec_lint.py --json
```
结果：exit 0，`"ok": true`，0 errors（见 `evidence/BE-APPADMIN/spec_lint.log`）。当前 counts：ontology=125, actions=417, events=185, policies=340, agents=8, ui=61, metrics=58, glossary=69, rules=64, features=58。

### 2. 校验与证据生成脚本
```powershell
py evidence/BE-APPADMIN/tools/validate_app_admin.py
```
真实输出（exit 0）：
- `spec_lint_ok=true, spec_lint_errors=0`
- `record_schema_errors=[]`, `cross_ref_errors=[]`, `gate_errors=[]`
- `gates_not_passed`: 仅 `N-07 auto=pending`（人工声明门禁，已提供 `memory_governance.json` 且 `validate_record_gates(strict)` 通过）
- `eval: cases=203, passed=203, schema_errors=[]`
- `sec: total=18, passed=18`
- `perf_ms: avg≈1.0–1.4, p95≈2.8–4.2`（离线契约校验吞吐，20 轮 × 203 条）
- `feature_gate_check.json`: `status=passed`，N-01..N-16 除 N-07 auto=pending（人工声明 passed）外全 passed。

### 3. Golden Set 生成
```powershell
py evidence/BE-APPADMIN/tools/generate_eval_cases.py
```
输出：`spec/evals/app-admin-ai-native/cases.json`，203 条（ID `APPADMIN-001..203`）。

### 4. Maven 编译验证（最终成功命令）
```powershell
& 'D:\apache-maven-3.9.14\bin\mvn.cmd' -f 'D:\dev\ddsoft-oa-service\pom.xml' `
  -pl flowengine-domain,flowengine-form-application,flowengine-form-api,flowengine-admin/flowengine-admin-api,flowengine-app-admin,flowengine-server `
  -DskipTests -o compile
```
结果：**exit 0，BUILD SUCCESS**，Reactor 6 模块（domain → form-application → form-api → admin-api → app-admin → server），Total time 01:04 min，编译 152 + 54 + 20 + 763 + 117 个源文件（app-admin 无需重编），本线改动类 .class 全部产出（01:07:50–01:08:39）。完整日志：`evidence/BE-APPADMIN/compile.log`（34,725 字节）。

> 过程说明（诚实记录）：此前曾按原任务书写法用 `-am -DskipTests -o compile` 在同一命令中编译这 5 个改动模块，连续 5 次因**其它并行 AI 清空公共依赖模块 target/classes** 而失败（失败点分别是 `flowengine-workflow-application`、`flowengine-form-api`、`flowengine-domain`、`flowengine-common-mybatis`，均为依赖类瞬时缺失，非本线源码错误；本线改动类在并行构建中已多次被成功编译出 .class）。后按主控修正指示改为「不带 `-am`、把改动模块放进同一 reactor」的定向编译（依赖模块从本地 Maven 仓库 `D:\repositoryRuoYi` 的既有构件解析，本线改动模块之间用 reactor 内新产物），一次通过（exit 0）。

---

## d) 未完成项与风险（诚实声明）

1. **在线运行时验证未执行（SKIPPED）**：本任务为离线 compile 级验证，未启动后端服务、未对现有数据库发起真实写请求，以下均未执行并已在各证据 `skipped` 字段中如实标注：
   - 在线 HTTP 安全矩阵实测（无 token/伪造 token、跨租户、HITL 拒绝不可执行）——`e_sec.json`；
   - 写入后按 `correlationId` 查询 `ai_outbox_event` 真实行、Outbox 中继投递观测——`e_trace.json`；
   - HTTP `/action/invoke` 并发压测与慢 SQL/EXPLAIN——`e_perf.json`（仅执行了离线契约校验吞吐微基准，不冒充在线压测）；
   - 逐条调用模型执行 203 条 Golden Set 的在线 LLM 评测——`e_eval.json`（记录的是 203 条用例契约级校验）。
2. **N-07 为人工声明门禁**：`memory_governance.json` 已给出 memory_scope/knowledge_scopes/TTL/隔离/删除策略，`validate_record_gates(strict)` 通过，但**语义负责人人工签字仍待评审确认**。
3. **行为口径变化（需评审知悉）**：`AppController.save/del` 原内联 `LoginHelper.isAdmin()` 超管守卫已替换为端口内 `D2ActionSupport.requirePermission("sys:app:add"/"sys:app:edit"/"sys:app:remove")`（与 Carousel/HelpDocs 先例一致）。超管仍可操作；**仅有 `@SaCheckLogin` 而无上述权限码的普通用户从"原先被 isAdmin 拒绝"到"仍被端口拒绝"，行为等价 fail-closed；拥有权限码的管理员从"原先被 isAdmin 拒绝"变为"可用"**（与既有权限码设计一致）。
4. **`app.status` 语义**：作用于 `fe_app.app_show_status`（1 上架 / 0 下架），走 `findOne` 取现值合并后保存，不清空其它字段。
5. **`AppApplicationService.save` 返回 data 变更**：从 `"保存成功"` 改为持久化 id；`AppController.save` 仍返回 `R.ok()`（`R<Void>`）给前端，前端响应体不变；其余直接依赖该 `R<String>` data 的内部调用方（如有）需知悉。
6. **未直接改共享文件**：FeatureRecord 写于 `evidence/BE-APPADMIN/integration.json`（`features[0]`），需主控合并至 `spec/features/registry.json`；无新增权限码，`permissions=[]`。
7. **`evidence/baseline_spec_lint_be_appadmin.json`**：会话早期重定向产生（UTF-16 不可解析），未纳入交付清单，无功能影响（本线未执行删除命令）。
8. **并行占用注意**：本仓库同时有大量其它 AI 未提交 WIP 与并行 Maven 编译，`target/classes` 会被其它线 `clean` 清除，导致 `-am` 编译若引用依赖模块的 `target/classes` 出现间歇性缺类报错（非本线源码错误）。

---

## 编译结果（补记）
- 最终命令：`& 'D:\apache-maven-3.9.14\bin\mvn.cmd' -f 'D:\dev\ddsoft-oa-service\pom.xml' -pl flowengine-domain,flowengine-form-application,flowengine-form-api,flowengine-admin/flowengine-admin-api,flowengine-app-admin,flowengine-server -DskipTests -o compile`
- 退出码：**0**；日志末行：`[INFO] BUILD SUCCESS` / `[INFO] Total time:  01:04 min`（完整日志见 `evidence/BE-APPADMIN/compile.log`）。
- Reactor 顺序与编译量：
  1. `flowengine-domain` [1/6]：Compiling 152 source files with javac [forked debug release 25]
  2. `flowengine-form-application` [2/6]：Compiling 54 source files
  3. `flowengine-form-api` [3/6]：Compiling 20 source files
  4. `flowengine-admin-api` [4/6]：Compiling 763 source files
  5. `flowengine-app-admin` [5/6]：已是最新，无编译
  6. `flowengine-server` [6/6]：Compiling 117 source files
- 本线改动类 .class 产出观测（均在本次编译后存在）：
  - `flowengine-domain/target/classes/org/flowengine/domain/app/port/AppAdminActionPort.class`（01:07:50）
  - `flowengine-form-application/target/classes/org/flowengine/form/application/form/service/AppApplicationService.class`（01:08:01）
  - `flowengine-form-api/target/classes/org/flowengine/web/form/AppController.class`（01:08:07）
  - `flowengine-admin/flowengine-admin-api/target/classes/org/flowengine/admin/web/business/AppAdminClassifyController.class`（01:08:29）
  - `flowengine-admin/flowengine-admin-api/target/classes/org/flowengine/admin/application/business/service/impl/AppAdminClassifyServiceImpl.class`（01:08:25）
  - `flowengine-server/target/classes/org/flowengine/web/service/AppAdminActionService.class`（01:08:39）
  - `flowengine-server/target/classes/org/flowengine/web/service/AppAdminActionExtension.class`（01:08:39）
- 曾失败的 `-am` 尝试（已由定向编译替代，失败原因均为并行构建清空依赖 target/classes，非本线源码问题）：
  1. 失败于 `flowengine-workflow-application`（`flowengine-common-core/target/classes` 的 `ErrorCode`/`LoginUser`/`SpringUtils` 缺失）
  2. 失败于 `flowengine-form-api`（`common-security` 的 `SecurityContext` 类缺失；另伴随 Lombok 多轮处理报 `Field 'log' already exists`，根因同为前置缺类）
  3. 失败于 `flowengine-domain`（`org.flowengine.common.result.PageResult` 缺失）
  4. 失败于 `flowengine-common-mybatis`（`org.flowengine.common.core.*` 缺失）
  5. 第 5 次 `-am` 在推进中被主控要求停止，改用定向编译成功。

---

## 给主控的合并清单
1. 将 `evidence/BE-APPADMIN/integration.json` 的 `features[0]`（APP-ADMIN）合并进 `spec/features/registry.json`。
2. 将任务 `APP-ADMIN-01` 登记进 `spec/tasks/status.json` / `spec/tasks/completed.json`（按主控流程）。
3. `permissions` 为空（复用既有权限码），`spec/permissions/registry.json` 无需新增。
4. 评审时请重点关注：`AppController.save/del` 守卫口径变化（风险 3）、`AppApplicationService.save` data 变更（风险 5）、N-07 人工签字（风险 2）、在线项待运行态补做（风险 1）。
