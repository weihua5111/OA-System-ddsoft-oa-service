# F 包 G 修复回归验证总结（D1 / D1b + 4 步链式 run）

- 回归时间：2026-12-29 10:41–11:25（UTC+8）
- 回归实例：本机 `127.0.0.1:8096`，**自有 PID 6568**（10:56:05 启动，11:25 仅停止该 PID）
- 回归方式：只读 HTTP/SSE + 只读 SQL（`default_transaction_read_only=on`）；**未调用任何写 Action，未改业务代码/DDL/业务数据，未 git commit，未 mvn clean**
- 结论：**G 包修复验证通过**。`workflow.todo.list` / `workflow.done.list` 可见性并集与 hex `instId` 回填生效；`workflow.inst.detail` 用回填 hex 调用 200 且 `dataReady=true`；4 步链式 run `run-20261229-zw71nvg9og0` 终态 **completed**，3 条 `chain.resolved` 占位符全部解析成功，s2/s3/s4 均拿到正确的 hex instId / taskId，s3 诚实给出 INCOMPLETE（无假 PASS）。F 回归轮**未写任何业务表**（增量经时间戳与主键归因全部来自并行 8095 会话），治理三表仍为 0。

---

## 1. 关键结果速览

| 验证项 | 结果 | 关键证据 |
|---|---|---|
| `workflow.todo.list` limit=10 | ✅ HTTP 200，返回 10 条，**10/10 有数字 taskId 与 32 位 hex instId** | `F_regression_chain.json → todoCheck` |
| `workflow.done.list` limit=5 | ✅ HTTP 200，5 条，**5/5 有 hex instId**（输出键为 `items`） | `F_regression_chain.json → doneCheck` |
| `workflow.inst.detail`（todo 首条 instId） | ✅ HTTP 200，`dataReady=true`，实例真实存在 | `F_regression_chain.json → instCheck` |
| 4 步链式 run（mode=auto，指定原文 prompt） | ✅ **completed**，8878ms，无 error_code；4 步全部执行 | `F_regression_chain.json`、`F_regression_run_state.json` |
| `chain.resolved` 事件 | ✅ 3 条（s2/s3/s4 各一），路径与 G 修复字面量一致 | `F_regression_chain.json → chainResolvedEvents` |
| s1 待办 | ✅ 链内 limit=5 返回 5 条，每条带 `instId` | `state_json.stepResults.s1` |
| s2 inst.detail | ✅ 收到解析后 hex `474a9f6d…`，`dataReady=true` | `state_json.stepResults.s2`、SSE tool.completed |
| s3 precheck | ✅ 收到 formData 上下文；结论 **INCOMPLETE / 0 分 / UNKNOWN**，8 项 UNAVAILABLE，明确“不得作为通过依据”，**无假 PASS** | `state_json.stepResults.s3` |
| s4 task.brief | ✅ 收到解析后 taskId=`115056` 与 hex 实例；`dataReady=false`（无表单变量），建议 **REVIEW（置信度 0.6）**，明确不得 APPROVE | `state_json.stepResults.s4` |
| DB 业务表写入 | ✅ F 回归轮 0 写入；10:41→11:24 的 +4/+4/+4/+8 全部归因并行会话 10:50–10:55 写入 | `F_db_snapshot_reg_before/final.json` + 只读归因 SQL |
| 治理三表 | ✅ `fe_wf_auto_approve_record/policy`、`fe_wf_post_action` 全程 0 | 回归后只读 count |
| 进程边界 | ✅ 仅停自有 PID 6568，8096 释放；8084/PID 9700、8095/PID 22784 存活未碰 | 本总结 §2 |

### todo 前 3 条摘要（直连 Action，limit=10）

| taskId | instId（hex） | processInstanceId（数字号，语义不变） | taskName | createTime |
|---|---|---|---|---|
| 115056 | `474a9f6dc4134d7180868d2da9ecc482` | 115049 | 申请填单 | 2026-12-29 10:55 |
| 115048 | `294cfaad42ae4cbd8caea6e8d832df91` | 115041 | 申请填单 | 2026-12-29 10:55 |
| 115040 | `fc7a38c67ee342cf83e8dcb31521491f` | 115033 | 申请填单 | 2026-12-29 10:50 |

- 独立只读 SQL 复核 admin（user_id='1', tenant=0）可见性并集（`assignee='1'` OR 桥表 EXISTS，status∈(0,1)、del_flag 有效）当前为 **58 个在途任务**（G 包统计时约 54，系并行会话持续造数）；其中 57 个桥表任务可经 `fe_wf_inst_info.taskid` 指针关联，其余由桥表 `inst_id` 兜底，本次抽样 10/10 与 done 5/5 均解析出 hex。
- done 示例：task 40016→`0f54628d6ff949a0b1ab1b34c94c2b5d`；87508→`b13474a016a146039703cb968394c0f1`；85006 与 80032 同属实例 `90ccc1260d734b879b5bc639aa5f6c63`（一实例多任务，符合预期）。
- inst.detail 首条：`474a9f6d…` → 实例名「请假申请行政管理WF20261229-474a9f6dc4134d7180868d2da9ecc48220261229管理员」，processName=`AI运行并发审批-105518`，status=申请中，当前步骤=申请填单，starter=1，sourceRefs 1 条。

---

## 2. 启动过程、端口与进程边界（如实记录）

- 10:41 检查：8096 **空闲**；8095 被并行会话 PID 22784（10:08:40 启动）占用，8084=PID 9700（03:29 启动）；按边界均不接触，回归仍使用 8096。
- **Attempt 1（PID 5688，10:41:52 启动）失败**：10:47:31 `BeanDefinitionStoreException: I/O failure while processing configuration class [org.flowengine.DromaraApplication]`，根因
  `java.io.FileNotFoundException: class path resource [org/flowengine/common/satoken/handler/SaTokenExceptionHandler.class] cannot be opened because it does not exist`。
  时间线归因：并行会话于 10:43:57 启动 `mvn -o -B -pl flowengine-workai-infrastructure,flowengine-workai-application -am test -Dtest=!WorkflowRuntimeRealDbCapabilityTest,!WorkflowCompensationDrillTest ...`（cmd PID 27556 / java PID 29412，10:55:32 结束），`-am` 反应堆在 10:47:35 重写 `flowengine-common-satoken/target/classes/.../SaTokenExceptionHandler.class`（晚于我方失败 4 秒），与我方 JVM 类扫描窗口竞争。**属环境/构建竞争，非 G 代码缺陷**。原始日志已保留：`F_reg_8096.attempt1_race_fail.out.log` / `.err.log`。
- 待该构建结束、确认 class 就位后 **Attempt 2（PID 6568，10:56:05 启动）**：
  - 就绪标准沿用 F 包：`POST /auth/login` 返回 200 且有 access_token；**11:21:48 登录成功，启动耗时约 25 分 43 秒**（整机 CPU 100%，并行 8095/8084 及其他 JVM 争抢；启动日志 err 0 ERROR、out 无 Application run failed）。轮询记录 `F_reg_8096_wait2.log`。
  - args classpath 仍用 `scripts/args-8095.txt`，workai 四模块指向各自 `target\classes`；G 修复 class 时间戳新于源码（`WorkflowTodoCapability.class` 10:50:43、`AiRunPlanner.class` 10:54:02，均为本次并行构建重新编译，源码分别为 10:18:49 / 10:12:52），加载的是最新代码。
- 收尾：11:25 左右仅 `Stop-Process -Id 6568`（pid 存于 `F_reg_8096.pid`），8096 立即释放；复核 PID 9700、22784 均存活，8084/8095 仍在监听。

---

## 3. 链式 run 实测明细（任务书指定 prompt 原文）

- 请求：`POST /workai/assistant/runs`，`mode=auto`，prompt=`我待办里挑一条最紧急的做预审并生成审批摘要`，client=`workflow-web-4.0`；runCode=`run-20261229-zw71nvg9og0`，DB id=`131235342116880384`。
- 终态：**completed**（`fe_ai_run.status=completed`，`error_code/error_message=NULL`，duration 8878ms，meta：planner=`workflow-deterministic-rule-v1`、stepCount=4、repairedPlan=false）。
- 计划（`fe_ai_run.plan_json`，4 步，占位符与 G 修复一致）：
  1. `s1 workflow.todo.list` args `{limit:5}`；
  2. `s2 workflow.inst.detail` args `{"instId":"{{steps.s1.data.todos[0].instId}}"}`，dependsOn s1；
  3. `s3 workflow.precheck` args.formData = `instanceId={{steps.s1.data.todos[0].instId}}`、`taskId={{steps.s1.data.todos[0].taskId}}`、`instId={{steps.s2.data.instance.instId}}`，dependsOn s1,s2；
  4. `s4 workflow.task.brief` args `{"taskId":"{{steps.s1.data.todos[0].taskId}}"}`，dependsOn s1。
- SSE 事件名序列（`F_regression_chain.json → chainSse.sequence`）：

```
run.started → plan.created
→ tool.started → tool.completed → block.upsert ×2 → chain.resolved
→ tool.started → tool.completed → block.upsert ×2 → chain.resolved
→ tool.started → tool.completed → block.upsert ×3 → chain.resolved
→ tool.started → tool.completed → block.upsert ×4
→ run.completed
```

- `chain.resolved`（AiRunAppService.java:797-799 发射；解析失败会在 AiRunAppService.java:801-805 直接 failRun 终止，本 run 未触发）：
  - 准备 s2：`data.todos.0.instId` ← `{{steps.s1.data.todos[0].instId}}`
  - 准备 s3：`data.todos.0.instId`、`data.todos.0.taskId`、`data.instance.instId`（s2）三个引用全部解析
  - 准备 s4：`data.todos.0.taskId` ← `{{steps.s1.data.todos[0].taskId}}`
- 各步结果（权威来源 `fe_ai_run.state_json.stepResults`，已导出 `F_regression_run_state.json`；SSE 明细在 `F_regression_chain.json`）：

| 步骤 | 能力 | 解析后入参/关键标识 | 结果 |
|---|---|---|---|
| s1 | workflow.todo.list | limit=5，取 todos[0] | `dataReady=true`，5 条待办均带 hex instId；todos[0]=taskId 115056 / instId `474a9f6d…` |
| s2 | workflow.inst.detail | instId=`474a9f6dc4134d7180868d2da9ecc482`（hex，非数字 115049） | `dataReady=true`，返回 instance（申请中/申请填单）与步骤时间线；sourceRef id 同为 hex |
| s3 | workflow.precheck | formData 携带 instanceId/taskId/instId（chain.resolved 证实替换成功） | **verdict=INCOMPLETE，riskScore=0，riskLevel=UNKNOWN，dataReady=false**；8 项检查全部 UNAVAILABLE（amount.valid、amount.threshold、budget.limit、threeway.match、split.suspicion、duplicate.recent、supplier.blacklist、relatedParty），notice 明示“本次结论不得作为通过依据”，无假 PASS |
| s4 | workflow.task.brief | taskId=`115056`（数字，正确）；关联 hex `474a9f6d…` | `dataReady=false`（实例无表单变量，step_form_info/动态分表均空）；oneLine“金额缺失；预审 INCOMPLETE（0/UNKNOWN）；近 30 天相似实例 36 条；建议 REVIEW”；recommendation=**REVIEW，confidence=0.6**，理由“不得据此给出 APPROVE”；evidenceRefs 正确分列数字候选号 `fe_wf_task.proc_inst_id=115049` 与 hex `fe_wf_inst_info.inst_id` |

> 说明：s4 输出中的 `historySimilar.count=36` 为基于 `fe_wf_inst_info` 的近似统计（带 approximate/notice），与 s3 中 split/duplicate 检查因金额/formKey 门控而 UNAVAILABLE 口径不同，不构成矛盾。

---

## 4. DB 前后对比与写入归因（只读快照）

快照：`F_db_snapshot_reg_before.json`（10:41:36）→ `F_db_snapshot_reg_final.json`（11:24:59）。

| 表 | 回归前 | 回归后 | delta | 归因 |
|---|---:|---:|---:|---|
| fe_wf_inst_info | 61 | 65 | +4 | 全部为 10:50:05/10:50:54/10:55:46/10:55:50 并行会话创建（早于我方 JVM 启动 10:56:05 与首次 HTTP 11:22:11）；`create_time >= 11:21` 计数 **0** |
| fe_wf_task | 82 | 86 | +4 | 对应 task 115032/115040/115048/115056，同样 10:50–10:55；`create_time >= 11:21` 计数 **0** |
| fe_wf_inst_step | 76 | 80 | +4 | 4 个新实例各 1 行（按 inst_id 精确匹配 =4；该表无 create_time 列） |
| fe_wf_step_sign_user | 135 | 143 | +8 | 4 个新 task 各 2 行（按 task_id 匹配 =8），与 delta 完全一致 |
| fe_wf_submit_snapshot | 19 | 19 | 0 | 无变化 |
| fe_wf_auto_approve_record | 0 | 0 | 0 | 治理表全程为空 |
| fe_wf_auto_approve_policy | 0 | 0 | 0 | 同上 |
| fe_wf_post_action | 0 | 0 | 0 | 同上 |

- AI 运行表：`fe_ai_run` 11:20 后仅新增我方 1 行 `run-20261229-zw71nvg9og0`（completed/auto/8878ms，属预期）；链步骤结果落在 `fe_ai_run.state_json.stepResults`，`fe_ai_run_step` 对该 run 为 0 行（见观察 O1）。
- 结论：**F/G 回归轮（11:21 登录后）未写任何业务表**；10:41–11:24 的业务增量是并行 8095 会话在我方实例启动前/启动期间的造数，已按时间戳与主键归因，未误记为回归写入。

---

## 5. 新发现 / 遗留问题（均不阻断 G 验收）

1. **D6（低，字段命名/语义一致性，非 G 引入）**：`WorkflowTaskBriefCapability.java:237` 将解析后的 **hex instId** 写入 `task.processInstanceId`（`taskOut.put("processInstanceId", instId)`）；而 `WorkflowTodoCapability.java:146` 的同名字段保留数字 `proc_inst_id`、hex 另放 `instId`（`:164`），且 `spec/schema/action/workflow.todo.list.output.json:26-33` 已明确两字段语义。同一字段名在不同能力间命名空间不一致（brief 输出 schema `workflow.task.brief.output.json:62-67` 未写描述、additionalProperties=true，不构成契约违规），易误导下游消费方。建议 brief 的 `task` 增加 `instId` 字段并把 `processInstanceId` 还原为数字候选号，或在 schema 中写明该字段实际承载 hex。本次链中 s4 文本与 evidenceRefs 取值正确，未造成错误动作。
2. **D7（低，展示层，D1b 数据未上屏）**：`AiRunBlockComposer.java:571-585` 中 todo/done 表格列定义只有 taskId/taskName/processInstanceId（数字号）等，**未包含 G 新增的 `instId` 列**（对比 `:586-588` initiated.list 已含 instId）。SSE 机器数据与链式解析均正常，但前端 dataTable 不展示 hex 实例号，用户无法在卡片上直接复制。建议补列。
3. **D8（低，展示语义）**：`AiRunBlockComposer.java:459-467` `verdictTone()` 仅对 BLOCK→danger、WARN→warn 特判，其余（含 **INCOMPLETE/UNKNOWN**）一律回落 `success`（绿色）。本次 s3 预审卡 `verdict=INCOMPLETE` 的 KPI tone 实际为 `success`，与“未完成、不得作为通过依据”的警示语义不符，建议 INCOMPLETE/UNKNOWN 映射 `warn`/`default`。
4. **O1（观察）**：4 步链 run 在 `fe_ai_run_step` 无行（0），权威步骤输入/输出仅存于 `fe_ai_run.state_json`（本次已导出 `F_regression_run_state.json`）。若审计/监控/报表依赖 `fe_ai_run_step` 表，需确认链模式是否应补写。
5. **O2（环境/流程）**：并行会话的 `mvn -am test` 重编译与应用启动竞争会导致瞬时 `FileNotFoundException`（本次 Attempt 1）。建议后续回归启动前确认无活跃 Maven 反应堆，或在启动失败时先排查 `target/classes` 重编译窗口，再原样重启。
6. **O3（数据口径，非缺陷）**：当前 admin 并集在途任务约 58 个（G 包统计时约 54，并行造数所致）；待办按 `create_time DESC LIMIT` 取最新，链 s1 取 `todos[0]` 即最新任务（本次 115056）。多实例并发造数时“最紧急”仅由时间序近似，规划器未做紧急度排序（与 F 包已知设计一致，prompt 中“最紧急”未被规则化），后续可评估。

---

## 6. 证据文件索引（均在 `evidence/.WORKFLOW-AI-NATIVE-ADVANCED/`）

- `F_regression_chain.json`（207KB，login/4 Action/run/SSE 全量摘要，token 未落盘）、`F_regression_chain.log`（控制台时间线）、`F_regression_chain.console.log`
- `F_regression_run_state.json`：我方 run 的 `fe_ai_run` 行 + `plan_json/state_json/meta_json` 权威导出（含 s1–s4 完整结果）
- `F_db_snapshot_reg_before.json`（10:41）、`F_db_snapshot_reg_final.json`（11:24:59，只读快照）
- `F_reg_8096.pid`（6568，已停）、`F_reg_8096.out.log` / `.err.log`（Attempt 2，0 ERROR）、`F_reg_8096_wait2.log`（就绪轮询）
- `F_reg_8096.attempt1_race_fail.out.log` / `.err.log`（Attempt 1 构建竞争失败证据）
- 脚本（`scripts/`，可复跑）：`f_regression.py`（回归套件，import 复用 `f_e2e.py`）、`f_wait_login.py`（就绪轮询）、`f_db_snapshot.py`（快照）

## 7. 边界声明

本次回归仅对 `evidence/.WORKFLOW-AI-NATIVE-ADVANCED/F_*` 与 `scripts/f_regression.py`、`scripts/f_wait_login.py` 进行新建/写入；未修改任何业务代码、前端、DDL 与业务数据；未调用 approve/reject/transfer/start/withdraw/autoapprove/post.dispatch/d30101.publish 等写 Action；未停止非自有进程（9700、22784 等均存活）；未执行 git commit 或 mvn clean。
