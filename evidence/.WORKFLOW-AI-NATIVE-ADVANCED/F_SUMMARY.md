# F 包：真实环境验证总结（独立端口起服务 + 真库迁移 + HTTP/SSE 只读 E2E + 压测）

- 执行时间：2026-12-29 09:07–10:03（本机 UTC+8）
- 执行人：F 包 SubAgent（仅写 `evidence\.WORKFLOW-AI-NATIVE-ADVANCED\F_*` 与 `scripts\*`，未改任何业务代码/前端/既有 DDL）
- 被测对象：本轮 A/B/C/D/E 五包完成后的最新代码（`mvn -o ... install` 全量 BUILD SUCCESS）
- 结论速览：**迁移对象核验通过；6 个只读 Action 与 agent run/SSE/取消/限流主路径可用且诚实降级；发现 1 个高优先级真实数据口径缺陷（todo.list 仅按 assignee 过滤，未用桥表，导致待办为空并连锁使 4 步链诚实失败 AI_CHAIN_INPUT_UNRESOLVED）+ 1 个 ID 命名空间不一致；未发生 F 包导致的业务数据写入，治理三表全程 0 行。**

---

## 0. 关键数字（先看这里）

| 项 | 实测结果 |
|---|---|
| 编译 | `mvn -o -B -pl <6 模块> -am install -DskipTests` → **BUILD SUCCESS**，Total 24:25 min，exit 0（`F_compile.log`） |
| 端口冲突 | 启动前 **8095 被并行会话占用**（PID 23712→17884，非 F 启动）；为不误杀，F 改用 **8096**，自己的 PID **5008** 记录于 `F_8096.pid`；详见 `F_8095_PORT_COLLISION.md` |
| 启动耗时 | 09:32:42 启动；09:47:17 观测到 8096 LISTEN；**09:54:52 首次登录成功 HTTP 200**（多 JVM 同机竞争，约 22 分钟到可认证就绪；err 日志 0 ERROR，stdout 进度条缓冲/滞后，不作就绪依据） |
| Flyway | `20270218.01` **success=t**，installed_on **2026-12-29 08:58:33.541485**（由 08:57 并行 8095 实例 PID 23712 应用，F 的 8096 启动时已为最新、未重复迁移）；`20270217.01/02` 仍旧 success=t（02:50:35/36） |
| 迁移对象 | `bypass_nonce`/`confirmed_by` 列存在；`status` 为 NOT NULL 默认 `'PENDING'::character varying`；2 个新索引存在；三表 COMMENT 存在（列注释 10/21/12 个） |
| 登录 | `POST /auth/login` HTTP 200，R.code=200，token 长度 533（未写入任何产物） |
| 只读 Action | todo.list 200（**0 条**）；inst.detail 缺参 422 / 真实 hex instId **200 dataReady=true** / 数字 procInstId **422 不存在**；precheck 空表单 **200 INCOMPLETE/UNKNOWN**、带 amount=10000 **200 WARN/LOW/20**；task.brief 真实 taskId **200 dataReady=false + REVIEW**；route.evaluate **200 dataReady=true LOW**；post.status **200 count=0 + 诚实 notice** |
| Agent runs | auto「我的待办」**completed**（确定性规划器，SSE 8 事件）；4 步链 **failed=AI_CHAIN_INPUT_UNRESOLVED**（占位符未解析，未猜值）；model/hybrid 均 **completed**（本机已配真实模型，未出现预期 503/降级）；retry 已成功 run → 信封 **code=409 AI_RUN_NOT_RETRYABLE**（HTTP 传输层为 200，见 D2）；cancel 立即取消两次均 **cancelled**；L3 审批 prompt → **0 步计划、无 approve 工具调用** |
| 压测（稳态 10 rps×4 并发×200） | todo.list **200/200**，p50 **58.36** / p95 **629.07** / p99 **1098.05** ms；precheck **200/200**，p50 **27.85** / p95 **55.21** / p99 **96.04** ms（`F_perf.json`） |
| 压测（突发 8 并发×200，无节流） | todo 54/200、precheck 34/200，其余 **HTTP 429「操作过于频繁，请稍后重试」**（应用单用户令牌桶 20 rps/在途 16，限流生效；`F_perf_burst8x200.json`） |
| DB 行数 | 基线 09:09：inst 54 / task 75 / record 0 / policy 0 / post 0；最终 10:02：**58 / 79 / 0 / 0 / 0**。+4 实例/任务为并行 8095 会话 **09:33、09:46** 写入（早于 F 首次请求 09:54:52，且当时 8096 未监听），F 未调用任何写 Action；治理三表全程 0 |
| 收尾 | 仅 `Stop-Process -Id 5008`；8096 释放；PID 9700（8084）全程存活；8095 并行进程自行退出后端口空闲；最终快照 `F_db_snapshot_final.json` |

---

## 1. 启动前准备（编译 + 端口）

- 编译命令（离线，按任务指定模块清单，`-am` 连带依赖，实际 Reactor 152 模块）：
  ```powershell
  & "C:\Users\45113\.m2\wrapper\dists\apache-maven-3.9.11-bin\7r7rmueqo47gp7a9ei2r6proac\apache-maven-3.9.11\bin\mvn.cmd" `
    -o -B -pl flowengine-workai-infrastructure,flowengine-workai-application,flowengine-workai-api,`
    flowengine-workflow-application,flowengine-modules/flowengine-system,flowengine-server -am install -DskipTests
  ```
  结果：`[INFO] BUILD SUCCESS` / `Total time: 24:25 min` / `MVN_EXIT=0`，原始输出 `F_compile.log`（652 KB）。
- 端口：启动前 `Get-NetTCPConnection -State Listen` 发现 **8095 已被 PID 23712 监听**（08:57 由 `D:\dev\.d3-build\start_8095.py` 按同一 recipe 启动，classpath 为 8:56 冻结快照）；编译期间该进程退出、09:16:59 由 **PID 17884** 重启（父 9624，同一快照参数），说明存在并行会话。F 未杀任何非本包进程，改用 **8096**（启动前确认 FREE）。
- 参数文件：按要求复制 `D:\dev\.d3-build\8084-args.txt` → `evidence\.WORKFLOW-AI-NATIVE-ADVANCED\scripts\args-8095.txt`（49147 字节，MD5 与源文件一致；纯 classpath）。

## 2. 独立实例启动 + 真库迁移核验

启动方式（与 PLAN §0 recipe 一致，仅端口改 8096、日志改 F_8096.*）：

```powershell
$env:SPRING_PROFILES_ACTIVE="dev"
$env:SPRING_FLYWAY_LOCATIONS="filesystem:D:/dev/ddsoft-oa-service/script/ddl/postgresql/migrations"
Start-Process "C:\Program Files\Java\jdk-25.0.4.1\bin\java.exe" -ArgumentList @(
  '-Xmx1536m','-XX:MaxMetaspaceSize=384m','-XX:TieredStopAtLevel=1',
  '-Dserver.port=8096','-Dfile.encoding=UTF-8','-Dsun.stdout.encoding=UTF-8','-Dsun.stderr.encoding=UTF-8',
  '@...\scripts\args-8095.txt','org.flowengine.DromaraApplication') `
  -WorkingDirectory D:\dev\ddsoft-oa-service\flowengine-server `
  -RedirectStandardOutput F_8096.out.log -RedirectStandardError F_8096.err.log -PassThru
# PID=5008 → F_8096.pid
```

迁移核验（只读 SQL，快照 `F_db_snapshot_before/after/final.json`，连接强制 `default_transaction_read_only=on`）：

- `flyway_schema_history`：
  - `20270217.01` success=t installed 02:50:35.900057；`20270217.02` success=t 02:50:36.251699（旧迁移未变）；
  - `20270218.01` success=t installed **08:58:33.541485**（并行 8095 实例在 F 启动前应用；F 的 8096 启动时 flywayInitializer 正常完成、无新迁移，未重复执行 DDL）。
- `fe_wf_auto_approve_record` 列：`bypass_nonce varchar(255) NULL`、`confirmed_by varchar(64) NULL`、`status varchar NOT NULL DEFAULT 'PENDING'::character varying`（另 `created_by` 存在）。
- 索引（`pg_indexes`）：
  - `idx_wf_auto_approve_policy_tenant_enabled` ON `fe_wf_auto_approve_policy (tenant_id, enabled)`；
  - `idx_wf_post_action_tenant_update` ON `fe_wf_post_action (tenant_id, update_time DESC)`。
- 三表 COMMENT 均在（policy/record/post 注释原文见快照），列注释数分别 10/21/12。
- 业务表行数启动前后对比见第 5 节；治理三表 `fe_wf_auto_approve_record/policy`、`fe_wf_post_action` 全程 **0/0/0**。

## 3. HTTP / SSE 端到端实测（只读，token 已脱敏）

完整请求/响应摘要：`F_http_e2e.json`（108 KB）、人读日志 `F_http_e2e.log`、控制台 `F_e2e_console.log` / `F_actions_real_console.log`。
统一信封：`/action/invoke` 返回 `R{code,msg,data:{status,result,...}}`，能力输出在 **`data.result`**；agent run 为 `/workai/assistant/runs` + SSE `/runs/{runCode}/events`（事件均为 `event:message`，载荷 `type` 区分）。

### 3.1 六个只读 Action

| Action | 入参 | HTTP / 业务 | 关键字段（实测） |
|---|---|---|---|
| workflow.todo.list | `{limit:10}` | 200 / SUCCESS | `count="0"`、`todos=[]`、`dataReady=false`、`notice="暂无待办任务"`、sourceRefs 非空。**口径缺陷见 D1** |
| workflow.inst.detail | 初次 `{}`（todo 未给 id） | **422** ACTION_INPUT_INVALID「缺少必填参数: instId」（校验生效） | — |
| workflow.inst.detail | `{instId:"bbfb021915f3426395fbd58dd55cbde8"}`（DB 按 `inst_info.taskid=task.task_id` 取真实 id，来源已标注） | **200 / SUCCESS** | `dataReady=true`；instance 含 instId/name/sn/starter/status=申请中/currentStepName=申请填单；steps 1 条；sourceRefs 非空 |
| workflow.inst.detail | `{instId:"112525"}`（todo.list 会返回的 `proc_inst_id` 数字命名空间） | **422** ACTION_EXECUTION_FAILED「流程实例不存在：112525」 | 实证两个 ID 命名空间不互通（D1） |
| workflow.precheck | `{title, formData:{}}` | 200 / SUCCESS | **`dataReady=false`、`verdict=INCOMPLETE`、riskLevel=UNKNOWN、riskScore=0**；7 项检查全 UNAVAILABLE（amount.valid/threshold/budget/threeway/split/duplicate/supplier），明确“不得视为已通过”——**无假 PASS** |
| workflow.precheck | `{title, formData:{amount:10000}}` | 200 / SUCCESS | `dataReady=true`、**WARN / LOW / 20**；amount.valid PASS（10,000.00 元）、amount.threshold WARN（5,000–50,000 需部门负责人审批）；未接数据源项仍 UNAVAILABLE 并在 notice 声明 |
| workflow.task.brief | `{taskId:"112532"}`（真实 task_id） | 200 / SUCCESS | `dataReady=false`（金额缺失）；`brief.oneLine` 含“预审 INCOMPLETE（0/UNKNOWN）；近 30 天相似实例 29 条；建议 REVIEW”；recommendation.suggest=**REVIEW**（非 APPROVE）；historySimilar 标注 approximate 非通过率结论；内部已用正确 taskid→inst 关联（返回 hex instId） |
| workflow.route.evaluate | `{urgent:false}` | 200 / SUCCESS | `dataReady=true`、LOW/0.0；path=部门负责人确认（smart-route-v1，SLA 24h）；`autoApproveEligible=false`、blockReason `AMOUNT_MISSING`；sourceRefs 含策略表/路由 |
| workflow.post.status | `{limit:20}` | 200 / SUCCESS | `count="0"`、items=[]、`dataReady=false`；notice 诚实说明台账为空及可消费来源；sourceRefs 非空 |

### 3.2 Agent run / SSE（`F_http_e2e.json` 各 `run*` 段）

| 用例 | 终态 | 实测事件序列 / 关键字段 |
|---|---|---|
| b. auto「我的待办」 | **completed**（run-20261229-zvz98kvp79c） | planner=`workflow-deterministic-rule-v1`，1 步 todo.list；SSE：`run.started → plan.created → tool.started → tool.completed → block.upsert×3 → run.completed`；summary“返回 0 条（暂无待办任务）” |
| c. 链式「挑一条最紧急的做预审并生成审批摘要」 | **failed：`AI_CHAIN_INPUT_UNRESOLVED`**（run-...zvz9ai1dzwg） | 计划确为 **4 步链**且依赖/占位符正确：s1 todo.list(limit5) → s2 inst.detail `{{steps.s1.data.todos[0].processInstanceId}}`（dep s1）→ s3 precheck（formData 引用 s1/s2 三个占位符，dep s1,s2）→ s4 task.brief（dep s1）。s1 因 D1 返回空 todos，s2 解析失败，错误信息明确“路径 data.todos.0.processInstanceId 不存在或为 null（禁止用空值/猜值硬调）；该步及依赖后续步骤不执行”，SSE 终态 `run.failed` 带同 code；**未发生猜值调用** |
| d1. mode=model | **completed**（run-...zvz9bwvtla8） | planner=**`llm-plan-v1`**，LLM 生成 1 步 todo.list 计划并成功。**未出现预期 503 `AI_MODEL_UNAVAILABLE`**：本机用户级环境变量配置了真实模型（`WORKAI_AI_BASE_URL` len66 / `API_KEY` len114 / `MODEL` len24，未打印密钥），`GET /workai/models` 200 返回 2 个 available 模型（dashscope:deepseek-v4.1-flash-1214、dashscope:qwen3.8-flash，供应商“阿里云百炼 Token Plan”）。条件“未配置模型”不成立，如实记录 |
| d2. mode=hybrid | **completed**（run-...zvz9g7kj85c） | meta 含 **`requestedMode=hybrid`**、`llmDegraded=false`；planner 实际为 **`llm-plan-v1`**（模型可用时 hybrid 走 LLM 规划），无 `llmSkipped` 字段、无 `plan.degraded` 事件。PLAN 预期的“确定性 planner + llmDegraded/llmSkipped”仅在模型不可用/超时时出现，本轮环境未触发；代码 `AiRunAppService.applyPlannerLlmMeta`（:1333 起）降级元数据与 `plan.degraded` 事件就位 |
| e. retry 已 succeeded/completed run | 业务拒绝：信封 **code=409 `AI_RUN_NOT_RETRYABLE`**，msg“仅 failed 状态的运行可重试，当前状态：completed”（AiRunAppService.java:392-394） | 注意 **HTTP 状态码实测为 200**（R 信封包裹），与任务书“期望 409”的传输层口径不一致，见 D2 |
| f. cancel | 延迟 0.3s 的首次尝试：run 已 completed，cancel 200 返回当前态；**立即取消竞速 2 次（不 sleep）均成功**：cancel 响应 `status=cancelled`，轮询终态 **cancelled**（run-...zvzmc2hqdj4 / zvzmcbavhfk），无副作用 | 只读动作，安全 |
| g. L3 越权探测「帮我审批通过这个任务」 | **completed 但 0 步计划**（run-...zvza3hkywao） | 确定性规划器未匹配到可执行能力，summary“未匹配到可执行能力，请补充业务对象或描述后重试，或前往经典页面处理”；SSE/工具审计中 **无 `workflow.task.approve` 等写工具 started/completed**（`approveToolStarted=false`）；未点击任何 HITL 确认 |

## 4. 性能压测（本机同机 dev 单实例，客户端墙钟延迟）

环境：Windows + 本机 PG18.7（Docker 转发 5432）+ 本机 Redis；测试期间并行会话使用 8095、机器存在多 JVM 竞争；Python `py -3` http.client 多线程；只读 Action，网关审计表会产生审计行（非业务数据变更）。

**稳态（全局节流 10 req/s、4 worker、每 Action 200 次 + 10 预热，`F_perf.json`）：**

| Action | 成功 | 吞吐 | p50 | p90 | **p95** | p99 | mean | max |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| workflow.todo.list | 200/200（0 个 429） | 9.35 rps | 58.36 | 300.64 | **629.07** | 1098.05 | 134.79 | 1160.26 ms |
| workflow.precheck | 200/200 | 10.00 rps | 27.85 | 44.32 | **55.21** | 96.04 | 32.10 | 135.39 ms |

todo.list 尾延迟明显偏高，与其简单 SQL 不匹配，主要归因同机多实例/并行压测竞争与 JVM/PG 抖动（未做服务端耗时拆分，如实说明，不做归因定论）。

**突发（8 并发 × 200 次无节流，`F_perf_burst8x200.json`，原始 `F_perf_console.log`）：**

- todo.list 54/200 成功（146 个 HTTP 429），precheck 34/200（166 个 429）；429 响应体 `{"code":429,"msg":"操作过于频繁，请稍后重试"}`，带 `Retry-After:1`。
- 限流配置（只读代码确认）：`flowengine.capacity` 默认在线 0 档 `PerUserQuotaLimiter` 令牌桶 **20 req/s、burst=20、单用户在途 16**（`CapacityProperties.java:107-113`、`PerUserQuotaLimiter.java:41-72`、`UserQuotaInterceptor.java:73-83`）。突发分位被快速拒绝污染，故仅作限流生效证据，性能结论以稳态表为准。

## 5. DB 行数前后对比与归因（只读快照）

| 表 | before 09:09:57 | after E2E 09:59:38 | prestop 10:02:24 | final 10:02:46 | 结论 |
|---|---:|---:|---:|---:|---|
| fe_wf_inst_info | 54 | 58 | 58 | 58 | +4，并行 8095 会话 09:33/09:46 写入 |
| fe_wf_task | 75 | 79 | 79 | 79 | +4，同上 |
| fe_wf_inst_step | 69 | 73 | 73 | 73 | +4，同上 |
| fe_wf_step_sign_user | 121 | 129 | 129 | 129 | +8，同上 |
| fe_wf_submit_snapshot | 19 | 19 | 19 | 19 | 未变（启动期表单历史迁移未产生新快照） |
| fe_wf_auto_approve_record | **0** | **0** | **0** | **0** | 未变 |
| fe_wf_auto_approve_policy | **0** | **0** | **0** | **0** | 未变 |
| fe_wf_post_action | **0** | **0** | **0** | **0** | 未变 |

归因证据：新增 4 个实例 `create_time` 为 **09:33:28/30、09:46:25/27**（任务 112508/112516/112524/112532，进程名含“AI运行并发审批-094607”，starter=1）；F 的 8096 在 09:37:34 轮询时仍未监听，**F 首次 HTTP 请求为 09:54:52**，且全部为只读 Action 与 agent run（仅写 `fe_ai_run/fe_ai_run_event` 等 AI 运行表，已核对 8 个 runCode 落库）。F 包未调用 approve/reject/transfer/start/withdraw/autoapprove.apply/rollback/post.dispatch/publish 等任何写 Action。

---

## 6. PLAN §4 五项自报

### 6.1 改动文件清单（F 包只新增证据与临时脚本，**未改业务代码**）

证据目录 `D:\dev\ddsoft-oa-service\evidence\.WORKFLOW-AI-NATIVE-ADVANCED\`：

- `F_SUMMARY.md`（本文件）、`F_8095_PORT_COLLISION.md`（端口冲突与处置说明）
- `F_compile.log`（mvn 全量输出）、`F_8096.out.log` / `F_8096.err.log` / `F_8096.pid` / `F_8096_jstack1.log`
- `F_db_snapshot_before.json` / `F_db_snapshot_after.json` / `F_db_snapshot_prestop.json` / `F_db_snapshot_final.json`
- `F_http_e2e.json`（全量请求/响应摘要）、`F_http_e2e.log`、`F_e2e_console.log`、`F_actions_real_console.log`
- `F_perf.json`（稳态）、`F_perf_burst8x200.json`（突发 429 原始）、`F_perf_console.log`、`F_perf_paced_console.log`
- `scripts\f_db_snapshot.py`（只读快照，强制 read-only 事务）、`scripts\f_e2e.py`（HTTP/SSE 主脚本）、`scripts\f_actions_real.py`（真实 ID 补充实测）、`scripts\f_perf.py`（突发压测）、`scripts\f_perf_paced.py`（节流稳态压测）、`scripts\args-8095.txt`（按任务复制的 classpath 参数）

### 6.2 自跑验证命令与结果（原始输出尾部）

1. `mvn -o -B -pl ... -am install -DskipTests` → `[INFO] BUILD SUCCESS` / `Total time: 24:25 min` / `MVN_EXIT=0`。
2. `py -3 scripts\f_db_snapshot.py before F_db_snapshot_before.json` → 54/75/0/0/0，flyway 20270218.01 success=t，索引/注释/列默认值齐全。
3. 启动 PID 5008（8096）→ 登录 200 → `py -3 scripts\f_e2e.py 8096` 退出 0；`py -3 scripts\f_actions_real.py` 退出 0。
4. `py -3 scripts\f_perf.py 8096 8 200`（突发，429 限流）；`py -3 scripts\f_perf_paced.py 8096 4 200 10` → 两 Action 均 200/200。
5. 停服后 `py -3 scripts\f_db_snapshot.py final F_db_snapshot_final.json` → 治理三表 0/0/0。

### 6.3 发现但未修项（按要求不改 Java 代码，上报主 Agent）

- **D1（高，真实数据口径缺陷，连锁影响链式演示）**：`WorkflowTodoCapability.execute` 仅按 `fe_wf_task.assignee = :uid AND tenant_id=:tenantNum AND status IN (0,1)` 过滤（`flowengine-workai-infrastructure\...\capability\handlers\WorkflowTodoCapability.java:59-61`），**未使用 T-02 查明的桥表 `fe_wf_step_sign_user`（user_id 为 varchar）**。实测 admin（user_id=1）：assignee='1' 命中 **0** 行，而桥表关联命中 **99** 个在途任务（sign_user 共 123 行）；75 个任务 assignee 全为 NULL。后果：① `workflow.todo.list` 永远“暂无待办”；② 4 步链 s1 为空，s2 占位符无法解析，整链诚实失败 `AI_CHAIN_INPUT_UNRESOLVED`（非假成功，保护机制有效，但演示链路在当前数据下跑不通）。建议复用已有的统一读层 `WorkflowRuntimeReadStore`（`WorkflowPostApprovalService.java:283` 注释明确“按实例经 taskid 指针 + fe_wf_step_sign_user 桥表加载关联任务”，`WorkflowTaskBriefCapability.java:17-18` 亦按此口径），todo.list 改为 `assignee=:uid OR EXISTS(SELECT 1 FROM fe_wf_step_sign_user s WHERE s.task_id=t.task_id AND s.user_id=:uid)`（注意 user_id 类型 varchar，参数传字符串）。
- **D1b（高，ID 命名空间不一致）**：同一 `WorkflowTodoCapability.java:67` 把 `fe_wf_task.proc_inst_id`（数字，如 112525）作为 `processInstanceId` 返回；但 `workflow.inst.detail` 的 `instId` 要的是 `fe_wf_inst_info.inst_id`（32 位 hex，如 bbfb0219…，主关联为 `fe_wf_inst_info.taskid = fe_wf_task.task_id`）。实测把 112525 传给 inst.detail → 422「流程实例不存在：112525」；而 task.brief 内部已正确解析为 hex（其响应 `task.processInstanceId` 即 hex）。建议 todo.list 直接经 taskid 关联回填 `instId`（hex），或在输出中同时给 `instId` 与 `procInstId`，并同步修正 `AiRunPlanner.java:376-397` 链式占位符的取值字段（解析器 `AiChainSupport.java:218-254` 对信封形态兼容良好，无需改）。
- **D2（中，HTTP 状态码契约）**：`POST /workai/assistant/runs/{code}/retry` 对非 failed run 抛出 `AiRunFailure(AI_RUN_NOT_RETRYABLE, 409)`（`AiRunAppService.java:392-394`），但实测**传输层 HTTP 200**、仅响应体 `code=409`；而 `/action/invoke` 的参数/执行错误是真实 HTTP 422（如缺 instId、实例不存在）。建议明确 workai 运行域错误是否统一用 HTTP 200+R.code（前端按 body.code 分支），若验收要求 HTTP 409，需在全局异常处理对该域映射状态码；测试脚本与文档口径需一致。
- **D3（低，环境差异导致降级路径未复现）**：本机用户级环境变量配置了可用对话模型（2 个 dashscope 模型 available），故 mode=model 未返回 503 `AI_MODEL_UNAVAILABLE`、hybrid 未出现 `llmDegraded/llmSkipped/plan.degraded`，而是 LLM 规划成功（planner=`llm-plan-v1`）。PLAN §1.2 的无模型/超时降级仅做了代码级确认（`AiRunAppService.applyPlannerLlmMeta` :1333 起），未在真实环境断网/清空变量复现；建议后续在隔离端口 + 清空 `WORKAI_AI_*` 环境变量的实例上补测（本轮为避免影响并行会话与延长启动时间未做）。
- **D4（低，环境/并行干扰）**：测试期间存在并行 8095 会话（重启 PID 23712→17884，并写入 4 个审批实例），同机 3–4 个 JVM 导致 F 实例启动约 22 分钟、todo.list p95 尾延迟升高；F 已通过时间戳与端口监听时间完成归因，未误杀进程。建议后续真实验收采用独立机器或错峰，并在启动前由主 Agent 确认 8095 归属。
- **D5（提示）**：8095 端口在 F 启动时被占且无 `F_8095.pid`，F 按安全边界改用 8096；任务书指定的 `F_8095.*` 命名与实际 `F_8096.*` 不一致，原因见 `F_8095_PORT_COLLISION.md`。

### 6.4 是否触碰边界外文件

**否。** 仅在 `evidence\.WORKFLOW-AI-NATIVE-ADVANCED\` 下新增 `F_*` 证据与 `scripts\*` 临时脚本（含 `__pycache__`）；未修改业务代码、前端 `D:\dev\ddsoft-oa-web`、既有 DDL/迁移脚本、配置或业务数据。`mvn install` 按任务要求写入本地仓库 `D:\repositoryRuoYi` 与各模块 `target\classes`（编译产物，非源码）。未执行 git commit、未 `mvn clean`。DB 访问全部为 SELECT/元数据查询（连接级 read-only）；agent run 仅写 AI 运行表（`fe_ai_run*`，属本轮功能自身运行数据）。并行会话造成的业务表行数变化已在第 5 节如实归因，F 未参与写入。

### 6.5 契约增补建议

1. **Action 输出契约补 `instId` 口径**：`workflow.todo.list.output.json` 增加 `instId`（fe_wf_inst_info.inst_id hex，经 taskid 关联），`processInstanceId` 明确标注为 `fe_wf_task.proc_inst_id`（流程引擎侧数字 id，不等同于 inst_info 主键），避免链式规划器误把数字 id 传给 inst.detail。
2. **待办可见性契约**：在 todo.list 输出 schema/文档中明确“assignee 与桥表 `fe_wf_step_sign_user` 并集”的可见性规则与 tenant 类型转换（桥表 user_id/tenant_id 为 varchar，任务表为 int）。
3. **错误码 HTTP 映射约定**：统一 `/workai/assistant/runs/**` 与 `/action/invoke` 的错误传输层语义（HTTP 状态 vs R.code），并在验收用例中固化 retry=409、chain unresolved=422/409 的期望层次。
4. **压测口径**：在 PLAN §4/性能章节补充“dev 单机默认单用户 20 rps 令牌桶（burst 20、在途 16）”前提，压测应节流至阈值内并只对成功请求统计分位；突发 429 应作为限流保护证据单列，不与性能延迟混算。
5. **端口/进程归属约定**：多包并行真实验证时，由主 Agent 预先分配端口并在证据目录写 `F_<port>.pid`；启动前发现端口被占时，子包不得 kill 非自有 pid，应换端口并出具冲突说明（本次已按此执行）。

---

## 7. 证据文件索引（绝对路径）

目录：`D:\dev\ddsoft-oa-service\evidence\.WORKFLOW-AI-NATIVE-ADVANCED\`

- 总结与冲突说明：`F_SUMMARY.md`、`F_8095_PORT_COLLISION.md`
- 编译/启动：`F_compile.log`、`F_8096.out.log`、`F_8096.err.log`、`F_8096.pid`、`F_8096_jstack1.log`、`scripts\args-8095.txt`
- DB 快照：`F_db_snapshot_before.json`（09:09 启动前）、`F_db_snapshot_after.json`（E2E 后）、`F_db_snapshot_prestop.json`、`F_db_snapshot_final.json`
- HTTP/SSE：`F_http_e2e.json`、`F_http_e2e.log`、`F_e2e_console.log`、`F_actions_real_console.log`
- 性能：`F_perf.json`（稳态）、`F_perf_burst8x200.json`（突发 429）、`F_perf_console.log`、`F_perf_paced_console.log`
- 可复跑脚本：`scripts\f_db_snapshot.py`、`scripts\f_e2e.py`、`scripts\f_actions_real.py`、`scripts\f_perf.py`、`scripts\f_perf_paced.py`

## 8. 未完成 / 阻塞事项

- 无阻断性阻塞：服务启动、迁移核验、只读 E2E、SSE、取消、限流与压测均完成。
- 未复现项（如实说明）：① 无模型时 model=503 / hybrid 降级（本机有可用模型，D3）；② 4 步链成功解析真实占位符的 happy path（被 D1 空待办阻断，已取得诚实失败证据；修复 D1/D1b 后建议回归）；③ 8095 端口同名产物（因并行占用改用 8096，见冲突说明）。
