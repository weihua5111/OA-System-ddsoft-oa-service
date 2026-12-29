# B 包交付汇总：系统直通授权（T-01）+ 治理收口（T-07/T-08/T-09）

日期：2026-12-29 ｜ 仓库：`D:\dev\ddsoft-oa-service` ｜ 状态：**代码+测试完成，全量门禁 0 失败；迁移未本地应用（留 F 包 Flyway）**

## 0. 测试与门禁结果（原始日志均在本目录 `B_*.log`）

| 门禁 | 命令要点 | 结果 | 日志 |
|---|---|---|---|
| 全模块 test-compile（含测试代码） | `mvn -o -B -pl workai-infra,workflow-app,server,system -am test-compile` | BUILD SUCCESS | `B_compile.log` |
| infra 全量（排除 2 个缺 D3_IT_PASSWORD 的 IT 类，同派单命令） | `-pl flowengine-workai-infrastructure -am test -Dtest=!WorkflowRuntimeRealDbCapabilityTest,!WorkflowCompensationDrillTest` | **Tests run: 227, Failures: 0, Errors: 0, Skipped: 1**（基线 224，净 +3 新用例） | `B_infra.log` |
| workflow-app 旁路+既有 reject 回归 | `-Dtest=TaskExecutionServiceSystemBypassTest,TaskExecutionServiceRejectArgOrderTest` | **8/0/0/0** | `B_wfapp.log` |
| workflow-app approve/complete 既有回归（8 类） | 加跑 TaskApplicationServiceCompleteTest、ProcessTaskApplicationServiceBehaviorLockTest、FreeFlowApplicationServiceApproveBehaviorLockTest、TimingSubmit* 3 类等 | **90/0/0/0** | `B_wfapp_approve.log` |
| system 网关服务测试 | `ActionGatewayActionServiceTest`（含新增 2 个 403/422 分类用例） | **35/0/0/0** | `B_system.log` |
| workai-application（C 包 4 类，未改该模块，复核） | `AiRunPlannerTest,AiRunAppServiceTest,AiChainSupportTest,AiChainAdvancedTest` | **69/0/0/0**（与 C 包基线一致） | `B_aiapp.log` |
| server 6 扩展类 + 4 网关类（共 10 类 99 测试） | PLAN §3 六扩展 + OaActionGatewayImplExecute/RunAs/SystemBypass/CoverageExtension | 首跑 99 中 1 失败（`expiredTokenDenied`，已修，见 §1.6）；重跑 **99/0/0/0 BUILD SUCCESS** | `B_server.log`（首跑留痕）、`B_server_rerun.log`（最终绿） |
| spec lint | `python scripts/ai-native/spec_lint.py` | **PASS exit 0**（仅存量 WARN） | `B_spec_lint.log` |
| copilot 评测 | `python scripts/ai-native/eval_workflow_copilot.py --check` | **passed=264/264 failed=0**，exit 0 | `B_eval_copilot.log` |
| action 绑定 | `python scripts/ai-native/action_binding_check.py` | D3-01-01~04 **4/4 PASS**，exit 0 | `B_binding.log` |
| 构建产物（为单模块重跑 server 安装改动模块） | `mvn -o -B -pl workai-infra,workflow-app,system -am install -DskipTests` | INSTALL_EXIT=0（仅写本地 Maven 仓，非业务数据） | `B_install.log` |

> 未跑：`WorkflowRuntimeRealDbCapabilityTest`、`WorkflowCompensationDrillTest`、`WorkflowWriteCrossTenantRealDbTest`、`WorkflowRuntimeParityRealDbTest`（真实 PG/IT，基线即缺 `D3_IT_PASSWORD`，归 F 包真实环境）。未执行任何 DDL/Flyway。

---

## 1. T-01 系统直通授权（受审计旁路）——设计要点

### 1.1 为什么是两个分离 ThreadLocal
模块依赖方向：`flowengine-server` 依赖 `flowengine-workai-infrastructure` 与 `flowengine-workflow-application`；但 **workai-infrastructure 不依赖 workflow-application**。无法用一个共享持有者贯穿三层，故：
- **infra 侧** `WorkflowAutoApproveCapability.SystemBypass`（`WorkflowAutoApproveCapability.java:77-122`）：能力层唯一设置点；
- **workflow-app 侧** `TaskExecutionService.SystemApprovalBypass`（`TaskExecutionService.java:626` 起）：网关 DB 复核通过后、调 `completeTask` 前由网关设置，`finally` 清理。
两者均为进程内 ThreadLocal，**不接受任何 HTTP 入参/请求头开启**；外部伪造无入口。

### 1.2 令牌与生命周期
- 能力层在本次 apply 的 PENDING 记录落库（新插或崩溃重试复用）且策略/资格校验通过后，生成 32 位 nonce，构造不可变 `BypassToken(tenantId,taskId,recordId,policyVersion,nonce,issuedAt,expiresAt)`，TTL **5 分钟**（`BYPASS_TOKEN_TTL_MS` L65），仅围绕 `executor.approve(0L,...)` open/clear（L321-332）。
- 新插入 SQL 写 `created_by='0'`（系统标记）+ `confirmed_by`（HITL 管理员）+ `bypass_nonce`（L450-458）；复用 PENDING 时 `attachBypassNonce` 重新签发并 UPDATE，且 `WHERE status='PENDING'`（L462-472）。
- 审批意见固定格式：`系统自动审批：策略 <policyVersion> / 记录 <recordId>（[自动直通] ...）`（L314-318）。

### 1.3 网关第一道（快速匹配 + 严格复核）
`OaActionGatewayImpl.approveTask`（`OaActionGatewayImpl.java:335`）：
- `SystemBypass.matches(WHITELIST_ACTION, userId=0L, taskId)` 快速判定（白名单仅 `workflow.autoapprove.apply`，L339-343）；
- **无令牌普通请求**：`bypassAttempt=false`，原样走 `ensureLoginMatches`（L3377，零改动）与原 `guardWorkflowTask` 办理人 SQL；
- **令牌存在但快速匹配失败（过期/错绑）**：`bypassAttempt=true` 仍进入复核 fail-closed（首跑失败用例暴露的缺口，已修，见 §1.6）；
- 旁路分支 `guardWorkflowTask(...,true)`（重载 L427）跳过 assignee/签署人谓词，改走 `verifySystemAutoApproveBypass`（L463-533），任一不过抛 `[WORKFLOW_FORBIDDEN]`：
  1. 令牌存在、`uid="0"`、tenant 数字口径一致、taskId 一致、未过期（L464-475）；
  2. **记录严格查库**：`tenant+task+recordId` 命中且 `status='PENDING'`、`created_by='0'`、`bypass_nonce` 与令牌相等、`risk_level='LOW'`（L477-503）；
  3. **启用策略严格查库**（独立 SQL，不走能力层"缺表/无行默认策略"降级）：`tenant_id=? AND enabled=true AND (form_key='*' OR form_key=?)`，count=0 即拒（L506-516）；
  4. 任务仍属本租户且未删除（仅去掉办理人谓词，租户/删除谓词保留，L519-527）；
  5. 通过后打 `[WORKFLOW_SYSTEM_BYPASS]` WARN 审计日志（L530-532），拒绝打 `[WORKFLOW_SYSTEM_BYPASS_DENIED]`（各拒绝分支）。
- 复核通过后向领域 holder 传 Token，`completeTask` 调用结束 `finally clear()`（L354-368）。
- `rejectTask`/`transferTask`/`withdrawProcess` 等**不读令牌**，SYSTEM(0L) 仍被 `ensureLoginMatches` + 原守卫拒绝（L367-395；负向测试 `rejectTaskWithSystemUidStillDeniedEvenWhenTokenPresent`）。

### 1.4 领域第三道闸
`TaskExecutionService.verifyBeforeSubmit`（`TaskExecutionService.java:667` 起）：
- 令牌匹配本 taskId 时跳过 `isAuthorizedTaskHandler` 强校验（L703-708），但任务存在性（L685-688）、实例删除/冻结（L691-698）、操作人非空（L700-702）等校验全部保留；
- `completeTask` 中旁路强制 `userId="0"`，登录态不得覆盖（L156-160）；普通路径"登录态优先"逻辑原样保留。

### 1.5 失败回滚与假成功防护（未放松既有逻辑）
- 审批异常直接抛出：无外层事务时 PENDING 记录留痕待补偿，**不写 AUTO_APPROVED**（能力层 L327-329 注释与既有 catch 语义）；
- approve 返回后**二次核验** `fe_wf_task.status`（L341-344 一带）：null/0/1（未推进，含会签仅记意见）即抛错，不执行 `markApproved`；既有 3 个测试（返回仍 PENDING / status 缺失 / status=1）锁定；
- 成功且二次核验已办后才 `markApproved`；记录翻转后旧 nonce 随状态失效，崩溃重试仅能复用 PENDING 并重签 nonce。

### 1.6 本轮修复的测试缺陷
首跑 server 99 中 `OaActionGatewaySystemBypassTest.expiredTokenDenied` 失败：过期令牌被 `matches()` 判 false 后落入普通路径，先被 `ensureLoginMatches` 以 IllegalStateException 拦截，未进入带审计的 DB 复核。修复（`OaActionGatewayImpl.java:339-347`）：区分"无令牌"与"令牌存在但失配"，后者一律进 `verifySystemAutoApproveBypass` 以 `[WORKFLOW_FORBIDDEN]` 拒绝；无令牌外部伪造路径行为不变（仍由登录守卫抛 IllegalStateException，测试 `forgedMarkerWithoutDbRowDeniedByLoginGuard` 锁定）。重跑 99 全绿。

### 1.7 新增/增强测试
- 新建 `flowengine-server/src/test/.../OaActionGatewaySystemBypassTest.java`（**12** 用例）：成功放行（策略+记录+nonce+任务齐备，验证 completeTask 与审计）、普通用户不变、缺策略/缺记录/nonce 错/非 PENDING/created_by≠0/非 LOW/过期/无令牌伪造/reject 持令牌仍拒/跨租户任务。
- 新建 `flowengine-workflow-application/src/test/.../TaskExecutionServiceSystemBypassTest.java`（**3** 用例）：旁路跳过办理人校验且强制 0、无令牌仍拒、他任务令牌不旁路。
- 增强 `WorkflowAutoApproveCapabilityTest`（13）：成功落库 `created_by='0'`+`confirmed_by`+nonce 与令牌一致、意见格式、审批后清理；PENDING 复用重签 nonce；新旧回滚状态拦截；二次核验失败不 markApproved。
- 增强 `WorkflowAutoApproveRollbackCapabilityTest`（5）：ArgumentCaptor 断言写库 `ROLLED_BACK_RECORDED` + 新字面量幂等。
- `ActionGatewayActionServiceTest`（35，+2）：403 透传与普通失败仍 422。

---

## 2. T-07 命名统一 + DDL 迁移

### 2.1 状态命名
- DB 写库与 API 输出统一为 **`ROLLED_BACK_RECORDED`**（21 字符，`status varchar(24)` 可容纳）：
  - `WorkflowAutoApproveRollbackCapability.java:31` 常量、写库参数 L118-125、输出 L140、文案 L144；
  - `spec/schema/action/workflow.autoapprove.rollback.output.json:57-65` enum 新值在前并补描述，**保留旧 `ROLLED_BACK`**；
  - 兼容读：`WorkflowAutoApproveCapability.isRolledBackStatus()`（`WorkflowAutoApproveCapability.java:124-127`）新旧字面量均识别；旧常量 `@Deprecated STATUS_ROLLED_BACK`（L54-56）；apply 拦截与 rollback 幂等均走该方法（L279、L305；Rollback L95）。

### 2.2 新迁移（**未本地应用**）
`script/ddl/postgresql/migrations/V20270218_01__workflow_ai_native_governance.sql`（98 行，新建）：
- 版本号核查：`flyway_schema_history` 最高 `20270217.02`（V20270217_01/02 success），migrations 目录无 V20270218 撞号；
- L15 `ALTER TABLE fe_wf_auto_approve_record ALTER COLUMN status SET DEFAULT 'PENDING'`（原 V20270217_01 L30 默认 `'AUTO_APPROVED'` 与"先 PENDING 后审批"语义相反；SET DEFAULT 不重写存量行）；
- L22-23 `ADD COLUMN IF NOT EXISTS bypass_nonce/confirmed_by varchar(64)`；
- L28-75 三张新表（policy/record/post_action）表级+主要列中文 `COMMENT ON`（已逐列对照 V20270217_01/02 真实列名，无不存在列）；
- L93-97 索引：`idx_wf_auto_approve_policy_tenant_enabled(tenant_id, enabled)`、`idx_wf_post_action_tenant_update(tenant_id, update_time DESC)`，均 `CREATE INDEX IF NOT EXISTS`；
- 注释说明 record 的 `(tenant_id,task_id)` UNIQUE（uk_wf_auto_approve_task）与 `(tenant_id,status)` 索引已覆盖守卫/台账谓词，不重复建；
- 纪律：纯 ADD/COMMENT/SET DEFAULT/CREATE INDEX，**无 UPDATE/DELETE/回填**；本轮未对真库执行 DDL/Flyway，**由 F 包起服务时 Flyway 应用**，应用后需核对 `flyway_schema_history` success 与索引/默认值。

---

## 3. T-08 网关错误码 / mission 文案 / G-11 审计

### 3.1 错误码透传（G-03）
`ActionGatewayActionService.java`：
- 执行 catch 改为 `throw new ServiceException(classifyExecutionFailure(e, msg))`（L625-627）；
- `classifyExecutionFailure` L2003-2008 与 `isForbiddenFailure` L2010-2033：遍历异常链识别 `AccessDeniedException` 类名（flowengine-system 不直接依赖 spring-security-access，**未新增依赖**）、`ServiceException code=403`、消息标记 `[WORKFLOW_FORBIDDEN]/[ACTION_FORBIDDEN]/FORBIDDEN/无权/权限不足/没有权限/越权/访问被拒绝` → 包 `[ACTION_FORBIDDEN]`（`ActionGatewayController` 既有映射 HTTP 403，无需改控制器）；其余仍 `[ACTION_EXECUTION_FAILED]`→422。
- 测试：权限异常→403 语义保留；普通 `[EVENT_NOT_FOUND]` 仍 422（`ActionGatewayActionServiceTest` 两个新用例，35 绿）。

### 3.2 copilot mission 文案
`spec/agents/workflow-copilot.json:6` 仅重写 `mission` 字符串，与实际 allowed 对齐：4 个 L1 写动作（`d30101.save/d30102.start/d30103.save/workflow.ai.step`，agent_allowed=true、无需额外确认）+ L2 `workflow.instance.start` 必须 HITL + denied 11 项清单 + L3+ 人工动作保持 agent_allowed=false。**`allowed_actions`/`denied_actions`/`requires_human_for` 未改一字**；`eval_workflow_copilot.py --check` 264/264 全绿（该脚本强校验集合与 manifest 一致，反证未破坏契约）。

### 3.3 G-11 Outbox/审计（部分收口，余项见 §4）
- 既有 `/action/invoke` 成功审计 `recordOutcomeAudit`（L423、L443）与失败审计 `recordFailedInvocation`（L623、L637、L663、L672、L687、L702）已覆盖 `workflow.autoapprove.apply` 调用（成功/失败均落审计）；
- 新增系统旁路专用 WARN 审计日志 `[WORKFLOW_SYSTEM_BYPASS]`（通过，OaActionGatewayImpl L530）与 `[WORKFLOW_SYSTEM_BYPASS_DENIED]`（各拒绝分支）。
- **未做**：5 个新 manifest 的 `events:[]` 事件声明与 Outbox 发布（原因见 §4）。

---

## 4. T-09 性能项

- **消除重复任务查询**：`WorkflowRuntimeReadStore.findInstanceByTaskId(tenantNum,taskId,procInstId,processInstanceId)`（`WorkflowRuntimeReadStore.java:341`，`findInstanceByTask` L333 委托它）；能力层 `resolveInstance` 改为直接用已 load 的 task 行调用（`WorkflowAutoApproveCapability.java:396-400`），消除"能力层 loadTask + reader.findTask"对 `fe_wf_task` 的两次 SELECT。
- **合并聚合往返**：similar/history 统计由 `count(*)` + `GROUP BY status` 两次查询合并为一条聚合 SQL：real 表 `CASE WHEN status IN (4,5,9)`（ReadStore L590-596）、canonical 表 `LOWER(status) IN ('4','5','9','cancelled','rejected','terminated')`（L627-631），各少一次 DB 往返；`WorkflowRuntimeReadStoreTest` 10 绿。
- **未改（如实说明）**：标题模糊查询为前导通配 `name ILIKE '%kw%'`（`likePattern` L1092-1096，调用 L588），普通 btree 索引无效；未擅自 `CREATE EXTENSION pg_trgm`（扩展权限与 F 包迁移评审未确认），建议后续单独迁移建 GIN 索引（见 §6）。
- 索引侧见 §2.2 两个新索引；评估后不重复建 record `(tenant_id,task_id)` 索引。

---

## 5. PLAN §4 五项交付

### 5.1 改动文件清单（绝对路径 + 关键行号）
**主代码（9）**
1. `D:\dev\ddsoft-oa-service\flowengine-server\src\main\java\org\flowengine\web\service\OaActionGatewayImpl.java`（改：approveTask L335-368；旁路判定 L339-347；guard 重载 L421-449；verifySystemAutoApproveBypass L463-533；ensureLoginMatches 未改 L3377）
2. `D:\dev\ddsoft-oa-service\flowengine-workflow-application\src\main\java\org\flowengine\workflow\application\workflow\service\TaskExecutionService.java`（改：completeTask 强制 0 L156-160；SystemApprovalBypass L626 起；verifyBeforeSubmit 旁路 L671-708）
3. `D:\dev\ddsoft-oa-service\flowengine-modules\flowengine-system\src\main\java\org\flowengine\system\service\impl\ActionGatewayActionService.java`（改：catch 分类 L625-627；classify L2003；isForbidden L2010-2033）
4. `D:\dev\ddsoft-oa-service\flowengine-workai-infrastructure\src\main\java\org\flowengine\workai\infrastructure\capability\handlers\WorkflowAutoApproveCapability.java`（改：状态常量 L52-58；SystemBypass L77-122；兼容读 L124-127；审批意见 L314-318；令牌包裹 L321-332；resolveInstance L396-417；INSERT L429-459；nonce 重签 L462-472）
5. `D:\dev\ddsoft-oa-service\flowengine-workai-infrastructure\src\main\java\org\flowengine\workai\infrastructure\capability\handlers\WorkflowAutoApproveRollbackCapability.java`（改：L31、L95-98、L118-125、L140-146）
6. `D:\dev\ddsoft-oa-service\flowengine-workai-infrastructure\src\main\java\org\flowengine\workai\infrastructure\capability\handlers\WorkflowRuntimeReadStore.java`（改：L333/L341-344；聚合 L590-596、L627-631；ILIKE 现状 L1092-1096）
7. `D:\dev\ddsoft-oa-service\spec\agents\workflow-copilot.json`（仅 mission L6）
8. `D:\dev\ddsoft-oa-service\spec\schema\action\workflow.autoapprove.rollback.output.json`（enum/描述 L4、L57-65）
9. `D:\dev\ddsoft-oa-service\script\ddl\postgresql\migrations\V20270218_01__workflow_ai_native_governance.sql`（新建，98 行，未应用）

**测试（5，其中 2 新建）**
10. `...\flowengine-server\src\test\java\org\flowengine\web\service\OaActionGatewaySystemBypassTest.java`（新建，12 用例）
11. `...\flowengine-workflow-application\src\test\java\org\flowengine\workflow\application\workflow\service\TaskExecutionServiceSystemBypassTest.java`（新建，3 用例）
12. `...\flowengine-workai-infrastructure\src\test\java\org\flowengine\workai\infrastructure\capability\handlers\WorkflowAutoApproveCapabilityTest.java`（增强，13 绿）
13. `...\flowengine-workai-infrastructure\src\test\java\org\flowengine\workai\infrastructure\capability\handlers\WorkflowAutoApproveRollbackCapabilityTest.java`（增强，5 绿）
14. `...\flowengine-modules\flowengine-system\src\test\java\org\flowengine\system\service\impl\ActionGatewayActionServiceTest.java`（+2，35 绿）

### 5.2 自跑命令与通过数
见 §0 表格（原始输出尾部均在 `B_*.log`；最终：infra 227、wfapp 8+90、system 35、aiapp 69、server 99，全部 0 Failure/Error；3 个 Python 门禁 exit 0，eval 264/264）。

### 5.3 发现但未修项
1. **G-11 Outbox/事件声明（未做，边界外）**：`spec/actions/workflow.ai.step.json:43`、`workflow.autoapprove.apply.json:43`、`workflow.autoapprove.rollback.json:43`、`workflow.post.dispatch.json:43`、`workflow.post.status.json:39` 仍为 `"events": []`，且无对应 Outbox 发布；`spec/actions/**` 与 `scripts/ai-native/**` 不在 B 可改文件清单，E 包以 manifest 为唯一事实源，本轮未越界修改。已最小补齐：/action/invoke 成功/失败审计覆盖 + 旁路 WARN 审计日志（§3.3）。**建议**：由 E/契约包补 5 个 manifest 的 events 声明（如 `workflow.autoapprove.applied`、`workflow.autoapprove.denied`、`workflow.post.dispatched`），并由 Outbox 发布器落 `fe_wf_post_action`/事件表；旁路拒绝事件建议同步进审计表而非仅日志。
2. **T-09 ILIKE 前导通配**：`%title%` 无法用普通 btree 索引；未擅自加 `pg_trgm` 扩展（需 F 包确认云 PG 扩展权限与迁移评审）。建议后续 `CREATE EXTENSION IF NOT EXISTS pg_trgm` + `CREATE INDEX ... USING gin (name gin_trgm_ops)` 单独迁移并在真实库验证。
3. **迁移未本地应用**：按派单约束未跑 DDL/Flyway；`V20270218_01` 由 F 包启动时应用，需核对 success、`status` 默认值、两新列与两索引。
4. **真实 DB IT 未跑**：4 个 RealDb/跨租户 IT 缺 `D3_IT_PASSWORD` 等环境，归 F 包（基线同口径排除）。
5. **策略数字主键未进审批意见**：能力层 `LoadedPolicy` 仅透出 `policyVersion` 字符串，守卫与意见使用版本号；见 §6 建议。

### 5.4 是否触碰边界外文件
**否（本会话编辑均在派单 B 清单内）**。说明：
- `action_binding_check.py` 按脚本自身设计刷新了 `evidence/D3-01-0*/e_binding.json`（门禁产物，非业务数据）；
- `mvn install -DskipTests` 仅向本地 Maven 仓 `D:\repositoryRuoYi` 写入构建产物，未改仓库源码；
- 未 `git commit`、未 `mvn clean`、未杀任何进程（8081/8083/8084 与 PID 9700 未动）、未对真库执行写操作；
- `git status` 中其余 `M/??`（workai-application、studio、scripts、spec/evals、evidence 历史文件等）为并行 A/C/E/D 包与历史基线既有改动，非 B 会话产生；B 未改 `flowengine-workai-application/**`、前端、`scripts/ai-native/**`、`spec/evals/**`、既有 `V20270217_*.sql`、存量业务数据。

### 5.5 契约增补建议
1. **策略标识**：建议 `WorkflowAutoApproveCapability.LoadedPolicy` 透出 `fe_wf_auto_approve_policy.id`（数字主键），审批意见升级为 `系统自动审批：策略 <id>（version=<policyVersion>） / 记录 <recordId>`，网关守卫可增加 `policy_id` 复核列，避免版本号字符串重名/变更歧义。
2. **旁路审计事件化**：建议把 `[WORKFLOW_SYSTEM_BYPASS]` 通过/拒绝日志固化为正式审计事件与 manifest `events` 契约（含 tenant/task/record/policy/nonce 摘要，nonce 不落明文），并接入 Outbox，满足 G-11。
3. **`ROLLED_BACK` 兼容读下线**：建议在 schema description 与代码注释中写明旧字面量兼容截止版本（如 `V202703xx` 迁移后移除 `isRolledBackStatus` 旧值分支与 enum 旧值），避免永久双口径。
4. **pg_trgm 索引**：随 F 包确认扩展权限后以独立迁移交付（§5.3-2）。
5. **旁路令牌跨线程**：当前 ThreadLocal 仅覆盖同线程委派（能力层→网关→领域同步调用）；若未来 `executor.approve` 改为异步/线程池，需改为显式 token 对象透传（方法参数）而非 ThreadLocal，建议在契约中注明"禁止跨线程复用"。
