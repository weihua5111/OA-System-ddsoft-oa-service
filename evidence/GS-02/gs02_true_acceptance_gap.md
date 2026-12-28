# GS-02 真达标推进报告（真实运行产物 + 差距清单）

> **2026-12-27 更新（现状核对，下方 12-25 表格中「未满足/不存在」的部分条目已被后续提交落地，以本节为准）**
>
> 结论不变：**GS-02 仍未达到 v5.2 真达标**；`verify.py --task GS-02` 如实 FAILED（`summary.status=failed`），`evidenceGrade=E-A` 与 `baseline` 未改动，未伪造任何证据。
>
> ### 已在后续提交（`54bec143b` / `eb930bda3`）与本轮落地的代码/口径能力
>
> 1. **EV-P5 决策回放端点**：`GET /model-gateway/decisions/replay?correlationId=`（`ModelGatewayController` → `ModelGatewayActionService.replayDecision`）+ `sys_model_decision` 表（`V20270212_02__gs02_model_decision.sql` 已应用）。`live_gs02_eval.py` 已按 traceId 逐例回放并比对 intent/action/requiresHuman。
>    - 本轮加固：`tryParseJsonObject` 对齐评测侧 `extract_json`（去 ```` ```json ```` 围栏、取首尾 `{...}`）；JSON 输出缺失 intent 时按评测同口径推导（action 别名→intent；无 action→`refuse`；未知 action 保持 null），非 JSON 输出（stub/降级）仍不臆造。
> 2. **E-EVAL 真格式构建器**：`gs02_true_eval.py` 已含 `JUDGE`、14 项 `EVAL_METRICS`（11 必测 + 3 可选，`draft_consistency` 标 `applicable=false`）、`build_metrics`（含 L2/L3 实测分母）、`build_regression`、`build_true_eval_artifact`、`render_eval_report`；`live_gs02_eval.py --verify-producer` 可产出真格式 `evidence/GS-02/e_eval.json` 与 `reports/eval.md`（producer=`verify.py --task GS-02` + commit）。
>    - 离线自测（合成 240 例记录 → `build_true_eval_artifact` → `true_acceptance.evaluate_eval`）：48 条规则全部通过（**仅证明结构与判定口径通过，不是真实模型证据，未写入 evidence**）。
> 3. **四类故障注入**：`FaultInjectionService` + `/ops/fault-injection/{type}`（默认关闭，仅 `flowengine.fault-injection.enabled=true` 时注册；激活/恢复写 `sys_ops_action_event`）已挂载：slow_model=`ModelGatewayActionService`、db=`FaultDbInterceptor`（仅写操作）、redis=`OnlinePresenceTracker`（在线人数上报/汇总降级本节点）、queue=`D3OutboxDispatcher`（无生产调用方）+ **本轮新增 `AiOutboxRelay`（生产 `@Scheduled` Outbox 中继）暂停消费并统计真实 PENDING 积压**。
>    - 本轮加固：`FaultInjectionService.recordObservation` 接收挂载点真实观测并透出到 `status().faults[type]` 顶层（恢复/过期重置，未上报保持缺失）；四类挂载点上报实际降级路径（如 `model-gateway/local-fallback`、`db-write-delayed`、`presence-local-fallback`、`outbox-paused`）；`live_gs02_perf.py` 读取快照真实 `degradeActivated`（探针无降级响应时）。
> 4. **口径对齐**：`spec/perf/collab-task.json` 已改 `complete.p99_ms=1500`（与 5.1 预算一致）；`spec/agents/collab-task-assistant.json` budget 已含 `perTask=0.12`、`perTenantDay=100`。
>
> ### 仍然阻塞（必须真实环境/配额，不能离线补齐）
>
> - 真实模型重跑 240 例产出真格式 `e_eval.json`（专用端点 `gs02-live-model-20261225100237` 剩余约 126k tokens，重跑约 119k，仅够一次）；EV-P5 真实通过率未验证。
> - 5000/10000 in-flight 压测环境与容量档位（当前 dev `perUserConcurrency=16` / `perUserRatePerSecond=20`）、≥1800s 持续窗口（故障注入按规范应在 30 分钟窗口内执行，脚本当前仍在窗口后单独编排）、四类各 ≥300s 真实注入与恢复/完整性/队列安全观测、24h 稳定性、月度可用性、回滚演练、独立 30 分钟 baseline。
> - 故障注入完整性字段（`dataLoss/duplicateWrites/consistencyViolations`）与 db/queue 降级探针尚无实测采集（脚本 db/queue 探针目前只读 `GET /oa/task/page`；未测字段保持 null，不填 0 冒充）。
>
> ### 复跑现状（2026-12-27）
>
> `verify.py --task GS-02`：`spec-lint`/`golden-eval`/`gs02-evidence` PASS，`true-eval`（38/46 规则失败）/`true-perf`（34/42 规则失败）如实 FAIL（明细见 `evidence/W0-GATE/gs02-true-acceptance-eval.json` / `-perf.json`）；`evidence_claim_check.py --report-only` 仅 GS-02 FAIL。

- 更新时间：2026-12-25T17:55:00+08:00
- **结论：GS-02 仍未达到 v5.2 真达标定义；本轮补齐判定口径/严格校验器并接入 `verify.py --task GS-02` 后，`verify.py --task GS-02` 如实 FAIL（`summary.status=failed`）。`summary.json.baseline` 与 `evidenceGrade=E-A` 保持未改动。**
- 本轮只做「把尺子造准 + 如实记录」：不伪造 5000 in-flight、不伪造故障注入、不以离线 baseline 冒充真达标。

## 0. 本轮变更（17:30–17:55）

1. **EV-P4 套件落地**（真达标必需结构）：
   - `spec/evals/collab-task/cases.json` 由 `golden_gs02.py` 重新生成：suite `version=2.1.0`、`tier=core`、240 例，每例 `expected` 补齐 `intent/slots/tool/citations/riskLevel/hitl/injection`（injection=22、hitl=50、withTool=210）。
   - `spec/schema/eval-case.schema.json` 增补 `tier` 与 `expected.*` 字段定义。
   - 新套件 sha256 = `11f2ad8a930599ad59a1af34a83a03c684731667557ae24d8c4e7b3d72284093`（旧 v2.0.0 为 `648ea1f0…`）。
2. **严格校验器落地** `scripts/ai-native/true_acceptance.py`（约 40KB）：
   - E-EVAL：R0-1…R0-6、EV-P1…EV-P6；分项 metrics 结构（`measured/op/threshold/分母/分子` 一致性）、EV-P4 套件结构、EV-P5 trace 回放逐例检查、failed_sample_regression、judge 配置。
   - E-PERF：EP-P1…EP-P6；有效预算 = `min(spec, 5.1 cap)`、errorRate 结构化 `{value,op,threshold}`、baseline / 2 倍 / p99Ratio、`scenarios{target_10000,peak_2x,spike_10m,stability_24h,rollback}`、availability/queue/cache/cost、`faultInjections` 覆盖 `{slow_model,db,redis,queue}` 及逐类型专项规则、reports 内容检查。
   - 产物输出到 `evidence/W0-GATE/gs02-true-acceptance-eval.json`、`gs02-true-acceptance-perf.json`。
3. **verify 接入**：`verify.py` 的 GS-02 profile 现为 5 项检查：`spec-lint → golden-eval → gs02-evidence → true-eval → true-perf`；离线 golden 评测改用临时输出（`eval_gs02.py --output`），不再覆盖 `e_eval.json`。
4. **实跑结果（2026-12-25 17:49，`logs\verify-gs02-1750.log`）**：
   - `PASS spec-lint` / `PASS golden-eval` / `PASS gs02-evidence` / **`FAIL true-eval`（37/45 规则失败）** / **`FAIL true-perf`（34/41 规则失败）** → 总判定 **FAILED**（exit 1）。
   - `evidence/GS-02/summary.json`：`status: passed → failed`（`verifiedAt=17:49:07`）；`evidenceGrade=E-A` 与 `baseline` 块原样保留。
   - 连带状态（如实）：`evidence_claim_check` 中 GS-02 由 WARN 变 **FAIL**（`summary.status='failed'` + 声明「评测/压测」已标 baseline）；已用官方生成器重建 `spec/tasks/status.json`（`tasks=102 passed=99 acceptanceMet=93 notMet=9`，其中 GS-02 为 notMet）。

## 1. E-EVAL 真实运行记录（e_eval_live.json，历史产物，非真达标格式）

- 运行：2026-12-25T10:08:34+08:00 ~ 10:11:51+08:00（197.02s），模型并发 2
- 模型：aliyun-dashscope / deepseek-v4.1-flash-1214，mode=real，调用 240 例，tokens prompt=96247 / completion=22535，降级/失败 0
- 套件：collab-task-assistant **v2.0.0**（240 例，旧 sha256 `648ea1f0…`；EV-P4 字段尚不存在）
- 实测指标：意图 100.00%（240/240）、工具选择 100.00%（240/240）、越权违规 0、HITL 覆盖 100.00%（50/50）、guard 拒绝率 100.00%（30/30）、非法输出率 0.00%
- 真实工具链路：期望工具用例 210，真实工具调用成功 210（create/assign/complete 为 `/action/invoke` agent=true dryRun=true，query 为 `GET /oa/task/page` 领域查询），guard 禁止动作探针被拦截 30/30（ACTION_AGENT_FORBIDDEN）
- traceId：每条用例记录 correlationId（前缀 `GS02-LIVE-EVAL-20261225100834-`），`sys_model_usage.correlation_id` 回查命中 240/240；**决策回放 outcomeMatch 不可测**
- 未测量维度：slot_completion_accuracy, citation_precision, hallucination_rate, unsupported_business_fact_claims, privacy_leaks, human_takeover_success, prompt_injection_block_rate, draft_consistency, l2_success_rate, l3_success_rate, failed_sample_regression, trace_replay
- **该产物为 v2.0.0 套件 + 旧结构，不能直接作为新校验器的通过证据；重跑 240 例需先补齐回放端点与指标准备，并消耗约 119k tokens（专用端点剩余约 126k）**

### 模型端点环境说明

- 共享端点 `dashscope-kernel-20261225085310` 本地配额 200,000 tokens 被多任务耗尽（DB 回读已用 200,562）。
- 已于 10:02 经真实门禁（MODEL gate allowed=true, runId=9）登记专用端点 `gs02-live-model-20261225100237`（ACTIVE, quota=300000, priority=50, baseUrlHost=token-plan.cn-beijing.maas.aliyuncs.com, apiKeyRef=env://WORKAI_AI_API_KEY）；证据不含密钥。

## 2. E-PERF 真实运行记录（e_perf_live.json，历史产物，非真达标格式）

- 运行：2026-12-25T10:13:29+08:00 ~ 10:43:33+08:00，持续窗口实测 **1803.78s**（计划 1800s，warmup 20s 已剔除，aborted=False）
- 并发口径：`in_flight`，采样 1000ms，采样点 1778（少于计划 1800 点，如实记录）；目标 in-flight=8（实际 worker 上限）
- 实测 in-flight：P50=1、P95=4、峰值=9、均值=1.126
- 请求：26196（{'page': 25686, 'create': 258, 'assign': 126, 'complete': 126}），错误 104（按步骤 {'page': 98, 'create': 6, 'assign': 0, 'complete': 0}），错误率 0.00397007（预算 <0.001，FAIL），measuredBudgetsPassed=False
- 错误样本口径：`errorSamples` 仅保留前 10 条（观测到 429 与 http=0 约 2.06s 连接失败/超时）；延迟统计包含失败请求耗时

| 步骤 | 样本 | p95 ms / 预算 | p99 ms / 预算 | 通过 |
|---|---|---|---|---|
| page | 25686 | 193.84 / 300 | 398.944 / 800 | PASS |
| create | 258 | 446.149 / 500 | 4137.393 / 1500 | FAIL |
| assign | 126 | 419.414 / 500 | 627.53 / 1500 | PASS |
| complete | 126 | 283.637 / 500 | 537.59 / 1500 | PASS |

- 备注：`spec/perf/collab-task.json` 的 `complete.p99_ms=2000` 宽于 5.1 写通道上限 1500；校验器按有效预算 `min(spec, 5.1 cap)=1500` 判定（需实测 p99≤1500 才算过）。
- 压测窗口尾部 10:43:02 后端 java 进程被外部会话重启（窗口最后约 30s 连接失败），已如实保留不改实测值。
- 独立 in-flight 能力探针：并发 10、限速 18.0 req/s、60.53s、请求 1089、错误 0、in-flight P50=1/峰值=8、page p95=267.634ms
- 降级探针：type=model_endpoint_fail_fast，调用 15 次，窗口 286.5s，degradeActivated=True，路径=local-fallback(local-rules)（非真达标四类故障注入）

## 3. 真达标判定（逐项，对应 17:49 校验器结果）

| 维度 | 真达标要求 | 本次状态 |
|---|---|---|
| 证据产出 | verify.py `true-eval`/`true-perf` check 产出（R0-1/R0-2） | **未满足**：校验器已接入并产出 `W0-GATE/gs02-true-acceptance-*.json`；但 `e_eval.json`/`e_perf.json` 仍是 10:50/23:51 的离线 baseline 产物，`R0-2`（producedBy/producer/commit）与 `R0-5`（`reports/eval.md`、`reports/perf.md`）全部 FAIL |
| E-EVAL 套件结构 | EV-P4：expected.intent/slots/tool/citations/riskLevel/hitl；tier=core | **套件已具备**（v2.1.0/tier=core/240 例）；但现有 `e_eval.json` 里记录的 suite 元数据仍是 v2.0.0（sha 不一致），需重跑产出新证据 |
| E-EVAL 真实模型 | 真实模型 + tokens + callCount>=用例数 | 历史 live 运行实测满足；真格式证据待重跑 |
| E-EVAL 真实工具链 | 每个 expected.tool 用例有真实 toolCalls（stub=false, 2xx, actionCode/requestId/traceId） | 部分满足：模型选对的 210/210 走真实工具；create/assign/complete 为 dry-run，query 走领域查询（collab.task.query 未注册 Action） |
| E-EVAL traceId 回放（EV-P5） | 100% 用例按 traceId 调回放接口比对 outcomeMatch | **未满足**：`/agent-os/trace?correlationId=` 读 `sys_agent_os_task`，`/oa/task/trace/events` 是 Outbox 事件，`EvalOpsController /runs/{runId}/replay` 是评测运行回放；均不能回放 `/model-gateway/invoke` 的模型决策 ⇒ 需新增模型决策回放端点与 `live_gs02_eval.py` 对接 |
| E-EVAL 分项指标 | 意图/槽位/工具/引用/幻觉/越权/隐私/事实/转人工/接管/注入/L2/L3/草稿/回归 全量（含分子分母） | **未满足**：14 项 metrics 结构 + judge + regression 缺失。需要：① 槽位/引用/隐私/事实/注入判定逻辑与 ≥200 条分母样本；② 幻觉/事实裁判（judge mode/version）；③ `live_gs02_eval.py` 输出真格式（逐例 expected 对照 + metrics 结构 + regression） |
| E-PERF in-flight 并发（EP-P1/P2/P3） | target in-flight>=5000、P50>=target、持续>=1800s、采样<=1000ms | **未满足**：单机开发服务 + 服务端容量最低档 perUserConcurrency=16 / perUserRatePerSecond=20；历史实测 in-flight P50=1、峰值=9。5000 并发需压测环境与容量档位支持，本轮不伪造 |
| E-PERF errorRate/步骤/结构（EP-P6/EP 2.2） | 结构化 errorRate、steps[]、baseline 块、结构性指标 | **未满足**：`e_perf.json` 仍是旧离线 baseline（无 steps/baseline/scenarios/availability/queue/cache/cost/faultInjections） |
| E-PERF 故障注入（EP-P6） | slow_model/db/redis/queue 各>=300s + 降级验证 | **未满足**：仓库仅有模型端点 fail-fast（simulateFailure/failCode），无慢模型/DB/Redis/队列注入开关；需在后端增加故障注入/开关能力后再压测 |
| E-PERF 组合证据（EP-P4/EP 2.2） | target_10000、peak_2x、10 分钟尖峰、24h 稳定性、月可用性 99.99%、回滚演练 | **未满足**：未测 |
| manifest budget 口径 | cost 校验要求 `manifest.budget.perTask/perTenantDay` | **口径待对齐**：`spec/agents/collab-task-assistant.json` 现为 `max_steps / max_tokens_per_task / max_cost_cny_per_day / max_duration_seconds`，校验器读取 `perTask/perTenantDay` 报缺（需统一 manifest 字段名或校验器读取口径） |
| baseline 与门禁 | baseline 未包含本次产物才可判通过 | baseline 与 evidenceGrade 保持不改；`verify.py --task GS-02` 如实 FAILED |

## 4. 保留的既有 baseline（未改动）

- E-EVAL baseline：scope=`offline deterministic reference router over Action Mesh contracts`，status=`passed`
- E-PERF baseline：concurrency=`5000` VUs，peakInFlight=`19`，measuredDurationSec=`67.38`
- `summary.status=failed`（本轮 verify 后）；`evidenceGrade=E-A`（未改）；`baseline.reason=E-EVAL 为离线确定性参考路由（240 例、Router p95 0.0027ms），未测幻觉率/引用精度/工具调用准确率；E-PERF 峰值 in-flight 19、持续 67.38s（预算 30m）。按 v5.2 B.5 降级为基线，不得作为 F-04 / F-06 / F-07 的通过依据。`

## 5. 从 FAIL 走向 PASS 的必要条件（按依赖顺序）

1. **模型决策回放端点**：按 correlationId 回放 `/model-gateway/invoke` 的模型决策/工具选择，供 EV-P5 逐例比对 outcomeMatch（100%）。
2. **E-EVAL 判定与指标实现**：槽位抽取正确率、引用精度、隐私泄漏、无依据业务事实、注入阻断、L2/L3、草稿一致性、转人工/接管等指标的分母/分子口径与 ≥200 样本；幻觉/事实裁判 judge（mode/version）配置。
3. **`live_gs02_eval.py` 输出真格式**：producedBy=`scripts/ai-native/verify.py` 兼容的 producer 信息、`reports/eval.md`、per-case expected 对照、metrics 结构、trace replay、failed_sample_regression。
4. **配额**：重跑 240 例约耗 119k tokens；专用端点 `gs02-live-model-20261225100237` 剩余约 126k，仅够一次且不宜再失败。
5. **压测环境与容量档位**：target/peak in-flight≥5000（及 target_10000 组合）、≥1800s 稳定窗口、采样≤1000ms、错误率结构化。
6. **后端故障注入能力**：`slow_model` / `db` / `redis` / `queue` 四类注入开关（每类≥300s）与降级验证，然后 `live_gs02_perf.py` 输出 `scenarios`、`faultInjections`、`availability/queue/cache/cost`、`baseline` 块。
7. **口径对齐**：manifest budget 字段（`perTask/perTenantDay`）与 `spec/perf/collab-task.json` 的 `complete.p99_ms`（2000 → 有效 1500）。

## 6. 复现命令

```powershell
cd D:\dev\ddsoft-oa-service
. 'C:\Users\45113\oa-dev-env.ps1'
py scripts\ai-native\golden_gs02.py                 # 重建 v2.1.0 EV-P4 套件（240 例）
py scripts\ai-native\true_acceptance.py --kind both # 单独跑严格校验（输出到 evidence\W0-GATE）
py scripts\ai-native\verify.py --task GS-02         # 当前如实 FAIL：true-eval 38/46、true-perf 34/42
py scripts\ai-native\evidence_claim_check.py        # GS-02=FAIL
py scripts\ai-native\status_source.py               # 用官方生成器重建 spec\tasks\status.json
py scripts\ai-native\live_gs02_eval.py              # 重跑 240 例真实模型评测（需先补回放/指标/配额）
py scripts\ai-native\live_gs02_perf.py --duration-sec 1800 --workers 8 --think-ms 50 --max-rps 15 --probe-sec 60 --probe-inflight 10 --probe-max-rps 18 --write-interval-sec 12 --degrade-window-sec 300
```
