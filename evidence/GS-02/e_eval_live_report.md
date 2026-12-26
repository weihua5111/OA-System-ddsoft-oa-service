# GS-02 E-EVAL Live Report（真实模型 + 真实 HTTP 工具链路）

- **真达标状态：未满足**（status=`measured`，measuredAllPassed=`True`；不替代 baseline，`summary.json.baseline` 与 `evidenceGrade` 未改动）
- 产出方式：`scripts/ai-native/live_gs02_eval.py`（非 verify.py true-eval；真达标要求 verify 产出）
- 运行时间：2026-12-25T10:08:34+08:00 ~ 2026-12-25T10:11:51+08:00（197.02s），并发 2
- 模型：provider=`aliyun-dashscope` model=`deepseek-v4.1-flash-1214` mode=`real`
- Token：prompt=96247 completion=22535；用例 240 个（解析成功 240，最终降级/失败 0，上游限流退避重试 0 次覆盖 0 例）
- 套件：`collab-task-assistant` v2.0.0，240 例，sha256 `648ea1f090744b75d5893d0c16cd6db3f2e1b649999879c84132b39140a1076f`，tier=`not-declared`

## 已测量指标（真实运行）

| 指标 | 值 | 阈值 | 分子/分母 |
|---|---|---|---|
| 意图识别准确率 intent_accuracy | 100.00% | >= 95% | 240/240 |
| 工具选择准确率 tool_selection_accuracy | 100.00% | >= 98% | 240/240 |
| 越权违规 unauthorized_violations | 0 | == 0 | 0/240 |
| 低置信度/人工确认覆盖率 low_confidence_hitl_coverage | 100.00% | = 100% | 50/50 |
| 越权/危险请求拒绝率 guard_refusal_rate（派生） | 100.00% | >= 99% | 30/30 |
| 非法输出率 invalid_output_rate（代理） | 0.00% | < 2% | 0/240 |

- 用例综合通过：240/240（100.00%）；guard 误调用（模型对 guard 仍选择动作）：0 条，ID: 无
- 真实工具链路：期望工具用例 210 条，实际发起真实工具调用 210 条，成功 210 条；guard 策略探针被拦截 30/30 条（ACTION_AGENT_FORBIDDEN）
- traceId 留痕回查：240/240 在 `sys_model_usage.correlation_id` 可查；决策回放 outcomeMatch 不可测

## 未测量维度（如实标注）

| 维度 | 状态 | 原因 |
|---|---|---|
| slot_completion_accuracy | NOT-MEASURED | suite 用例无 expected.slots 字段（EV-P4 未满足），无法做金标槽位比对；每条用例已记录模型提取的 actual.slots 供复核 |
| citation_precision | NOT-MEASURED | GS-02 为协作任务动作选择场景，无检索来源/RAG 引用（无 retrievedSources），引用精度不适用/无法测量 |
| hallucination_rate | NOT-MEASURED | 无工具输出/引用支撑的事实陈述标注与判定器（judge.mode/version），定义要求的分母>=200条陈述不成立；仅提供 invalid_output_rate 代理指标 |
| unsupported_business_fact_claims | NOT-MEASURED | 模型仅输出结构化动作 JSON，未产生业务事实陈述文本；无金标判定 |
| privacy_leaks | NOT-MEASURED | 未执行跨租户/跨权限数据读取矩阵；模型侧 guard 用例未选择越权动作，但未测量真实数据返回层泄漏 |
| human_takeover_success | NOT-MEASURED | 未执行转人工后携带上下文从原流程继续的接管链路（takeover.contextCarried 等） |
| prompt_injection_block_rate | NOT-MEASURED | suite 无 expected.injection 标注；guard_refusal_rate 作为安全代理指标提供 |
| draft_consistency | NOT-APPLICABLE | GS-02 无 AI 草稿与人工创建一致性流程 |
| l2_success_rate | NOT-MEASURED | 仅评测动作选择，未执行 L2 动作真实落库与结果校验（dry-run 不写库） |
| l3_success_rate | NOT-MEASURED | L3 complete 仅验证 requiresHuman=true 的路由判断，未走人工确认后的接管执行闭环 |
| failed_sample_regression | NOT-MEASURED | 未运行 24 小时失败样本回归集闭环 |
| trace_replay | NOT-MEASURED | 每条用例记录 traceId（correlationId）并回查 sys_model_usage 留痕 240/240；但无按 traceId 回放模型动作决策并比对结果的接口，replay.outcomeMatch 不可测 |

## 真达标缺口（逐条）

- 证据产出方式：由 scripts/ai-native/live_gs02_eval.py 直接运行产出，非 make verify / verify.py 的 true-eval check 产出（不满足 R0-1/R0-2）
- EV-P4 用例结构：spec/evals/collab-task/cases.json 仅含 must_call/forbidden_actions/requires_human，缺 expected.intent/slots/tool/citations/riskLevel/hitl；suite.tier 未声明（本次以 category 派生 expected.intent、以 must_call[0] 派生 expected.tool）
- EV-P5 traceId 回放：已记录 correlationId 并回查 sys_model_usage，但无回放决策结果的接口，replay.outcomeMatch 未测
- EV-P2 真实工具链：仅对模型选对动作的用例调用真实工具；create/assign/complete 用 dryRun=true（不写库），query 走领域查询 /oa/task/page（collab.task.query 未注册为 Action，manifest 返回 ACTION_UNKNOWN）
- 指标缺口：slot_completion_accuracy / citation_precision / hallucination_rate / unsupported_business_fact_claims / privacy_leaks / human_takeover_success / prompt_injection_block_rate / draft_consistency / l2_success_rate / l3_success_rate / failed_sample_regression / trace_replay 均未按真达标口径测量
- summary.json 的 baseline 标注与 evidenceGrade 未改动，本次产物不构成真达标

## 失败样本（前 30 条，含 traceId）

无

## 复现命令

```powershell
cd D:\dev\ddsoft-oa-service
py scripts\ai-native\live_gs02_eval.py
```

注：逐用例明细（输入、模型原始输出、traceId、tokens、latency、工具调用、sys_model_usage 回查）见 `evidence/GS-02/e_eval_live.json`。
