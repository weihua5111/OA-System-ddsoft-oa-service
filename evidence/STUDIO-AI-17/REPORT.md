# STUDIO-AI-17 可观测性、故障演练与运维手册报告（E-TRACE）

- 任务：`STUDIO-AI-17` ｜ 阶段：P4 ｜ 生成时间：2026-12-29T01:15:53+08:00
- 结论：**PASS_WITH_LIMITATIONS**（PASS_WITH_DECLARED_LIMITATIONS）｜ 证据等级：E-A ｜ 检查通过：18/18
- 方法：生成链路逐步 trace（runId/step/token/耗时/错误码）+ 运行时指标与配置化告警规则（模型超时/失败率/成本突增/队列积压）+ 7 类故障注入演练（隔离夹具：超时/限流/上游 500/部分 chunk 失败/DB 版本冲突/取消/多任务同时运行）+ 运维手册与生产发布检查单核对

## 1. 生成链路可观测性交付

- 逐步 trace：`LoggingGenerationTraceAdapter` 输出 `[StudioAiGen][trace] traceId=... runId=... seq=... step=... status=... offsetMs=... durationMs=... promptTokens=... completionTokens=... errorCode=...`；步骤覆盖 `run/plan/context/generate/repair/validate/diff/draft/terminal`；只含结构/耗时/计数/错误码，不含 prompt 原文与密钥。
- 指标存储：`StudioAiRuntimeMetrics` 有界保留 5000 步 / 2000 条终态；`StudioAiConcurrencyGuard` 实现 `StudioAiQueueMetricsSource` 暴露 active/queue/capacity。
- 告警规则：`spec/observability/studio-ai-alerts.json`（schema=`studio-ai-alerts/v1`，配置前缀 `flowengine.studio.ai.alerts`）；四类规则 STUDIO-AI-MODEL-TIMEOUT, STUDIO-AI-FAILURE-RATE, STUDIO-AI-COST-SPIKE, STUDIO-AI-QUEUE-BACKLOG，阈值全部配置化（`@ConfigurationProperties`）。
- 运维手册/发布检查单：`docs/ai-native/studio-ai-17-runbook.md`、`docs/ai-native/studio-ai-17-release-checklist.md`（含降级预案、回滚步骤、发布门禁与配置核对）。

## 2. 故障注入演练结果（隔离夹具）

- 演练通过 7/7 场景；逐步 trace 合计 27 条；累计 token 输入/输出 30/40；场景最大耗时 1234 ms。
- 隔离声明：in-memory repository + mock draft service (no database writes)；scripted model port (no external network / real model calls)；productionDataTouched=False；tenantDataTouched=False。

| 场景 | 标题 | 状态 | 终态 | 错误码 | 落草稿 | trace 步数 | 耗时(ms) | token(输入/输出) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| MODEL_TIMEOUT | 模型超时（整 run 超时阈值 600ms 触发） | passed | FAILED | MODEL_TIMEOUT | False | 4 | 1234 | 0/0 |
| MODEL_RATE_LIMITED | 模型限流（HTTP 429 上游异常映射） | passed | FAILED | MODEL_RATE_LIMITED | False | 4 | 7 | 0/0 |
| MODEL_UPSTREAM_500 | 模型上游 500 异常映射为 MODEL_UPSTREAM_ERROR | passed | FAILED | MODEL_UPSTREAM_ERROR | False | 4 | 10 | 0/0 |
| PARTIAL_CHUNK_FAILURE | 模型流部分 chunk 后失败（不补发缓冲、不落草稿） | passed | FAILED | MODEL_UPSTREAM_ERROR | False | 4 | 13 | 0/0 |
| DB_REVISION_CONFLICT | DB 版本冲突（生成期间页面 revision 3→4，落草稿前拒绝） | passed | FAILED | REVISION_CONFLICT | False | 7 | 132 | 30/40 |
| EXPLICIT_CANCEL | 显式取消运行中的 run（传播到等待中的模型调用） | passed | CANCELLED | CANCELLED | False | 4 | 10 | 0/0 |
| CONCURRENT_RUNS | 多任务同时运行（8 个 run 并行执行，runId/草稿/trace 相互隔离） | passed | None | None | None | 8 | 0 | 0/0 |

## 3. 告警规则触发演练

| 规则 | 指标 | 正常值 | 正常触发 | 越界值 | 越界触发 | 阈值可配置 |
| --- | --- | --- | --- | --- | --- | --- |
| STUDIO-AI-MODEL-TIMEOUT | studio.ai.generation.model_timeout.count | 2.0 | False | 3.0 | True | True |
| STUDIO-AI-FAILURE-RATE | studio.ai.generation.failure_rate | 0.0 | False | 0.2 | True | True |
| STUDIO-AI-COST-SPIKE | studio.ai.cost.estimated_usd.window | 2.0 | False | 5.0 | True | True |
| STUDIO-AI-QUEUE-BACKLOG | studio.ai.concurrency.queue_size | 63.0 | False | 64.0 | True | True |

## 4. 检查项明细

| 检查 ID | 检查项 | 结果 | 证据 |
| --- | --- | --- | --- |
| TRACE-SUREFIRE-ALL-GREEN | 可观测性与故障演练后端用例全部通过（14 类 / 93 用例，失败、错误、跳过均为 0） | PASS | classes=14 tests=93 failures=0 errors=0 skipped=0 nonPassCases=0 |
| TRACE-SUREFIRE-MIN-COVERAGE | 观测与故障演练用例覆盖不低于归档基线（类数≥14、用例数≥90，含 trace/告警/七类故障场景与生成链路回归） | PASS | classes=14 (min 14), tests=93 (min 90) |
| TRACE-REQUIRED-CASES | 新增观测/告警/故障演练必需用例与生成链路回归类全部存在且通过 | PASS | requiredOk=True missing=[] failed=[] regressionBad=[] |
| TRACE-SPAN-FIELDS | 生成链路逐步 trace 字段齐全（runId/step/token/耗时/错误码/seq 连续且终态唯一） | PASS | traceProblems=[] codeTokens=True terminalFields=10 |
| TRACE-FAULT-MODEL-TIMEOUT | 故障演练：模型超时收敛为 FAILED/MODEL_TIMEOUT 且不落草稿并留终态 trace | PASS | status=passed runStatus=FAILED errorCode=MODEL_TIMEOUT draftCreated=False traceSteps=4 problems=[] |
| TRACE-FAULT-MODEL-RATE-LIMITED | 故障演练：模型限流收敛为 FAILED/MODEL_RATE_LIMITED 且不落草稿并留终态 trace | PASS | status=passed runStatus=FAILED errorCode=MODEL_RATE_LIMITED draftCreated=False traceSteps=4 problems=[] |
| TRACE-FAULT-MODEL-UPSTREAM-500 | 故障演练：上游 500 收敛为 FAILED/MODEL_UPSTREAM_ERROR 且不落草稿并留终态 trace | PASS | status=passed runStatus=FAILED errorCode=MODEL_UPSTREAM_ERROR draftCreated=False traceSteps=4 problems=[] |
| TRACE-FAULT-PARTIAL-CHUNK | 故障演练：流式部分 chunk 后失败不落草稿不进入修复轮并留终态 trace | PASS | status=passed runStatus=FAILED errorCode=MODEL_UPSTREAM_ERROR draftCreated=False traceSteps=4 problems=[] |
| TRACE-FAULT-DB-CONFLICT | 故障演练：页面版本冲突（revision 3→4）落草稿前拒绝且不落草稿并留终态 trace | PASS | status=passed runStatus=FAILED errorCode=REVISION_CONFLICT draftCreated=False traceSteps=7 problems=[] |
| TRACE-FAULT-CANCEL | 故障演练：显式取消传播到模型等待调用并收敛 CANCELLED 无草稿且留终态 trace | PASS | status=passed runStatus=CANCELLED errorCode=CANCELLED draftCreated=False traceSteps=4 problems=[] |
| TRACE-FAULT-PARALLEL | 故障演练：8 个生成任务同时运行相互隔离全部成功且逐 run 终态 trace 完整 | PASS | status=passed traceTerminalPerRun=8 problems=[] |
| TRACE-FAULT-ISOLATION | 故障演练隔离边界核对（内存仓储与脚本化模型端口，不写数据库与业务租户数据） | PASS | productionDataTouched=False tenantDataTouched=False persistence='in-memory repository + mock draft service (no database writes)' model='scripted model port (no external network / real model calls)' drillProblems=[] |
| TRACE-ALERT-RULES-CONFIG | 四类告警规则配置与默认阈值一致（模型超时、失败率、成本突增、队列积压；阈值可由配置覆盖） | PASS | schema=studio-ai-alerts/v1 configPrefix=flowengine.studio.ai.alerts ruleIds=['STUDIO-AI-MODEL-TIMEOUT', 'STUDIO-AI-FAILURE-RATE', 'STUDIO-AI-COST-SPIKE', 'STUDIO-AI-QUEUE-BACKLOG'] defaultsMatch=True legacyAlertsIntact=True problems=[] |
| TRACE-ALERT-TRIGGERABLE | 四类告警规则可触发核对（正常值不误报、越界值触发） | PASS | rules=4 triggerable=True fired=['STUDIO-AI-MODEL-TIMEOUT', 'STUDIO-AI-FAILURE-RATE', 'STUDIO-AI-COST-SPIKE', 'STUDIO-AI-QUEUE-BACKLOG'] |
| TRACE-ALERT-THRESHOLD-CONFIGURABLE | 告警阈值配置化核对（调整阈值后触发结果随配置变化且默认值开箱即用） | PASS | configurableRules=['STUDIO-AI-MODEL-TIMEOUT', 'STUDIO-AI-FAILURE-RATE', 'STUDIO-AI-COST-SPIKE', 'STUDIO-AI-QUEUE-BACKLOG'] defaultsMatch=True |
| TRACE-DASHBOARD | 指标看板已生成且与原始 trace/告警演练数据一致（场景、耗时、token、告警规则） | PASS | diff=[] missingMarkers=[] metrics={'scenarioCount': 7, 'passedScenarios': 7, 'failedScenarios': 0, 'traceStepsTotal': 27, 'errorCodeDistribution': {'CANCELLED': 1, 'MODEL_RATE_LIMITED': 1, 'MODEL_TIMEOUT': 1, 'MODEL_UPSTREAM_ERROR': 2, 'REVISION_CONFLICT': 1}, 'totalPromptTokens': 30, 'totalCompletionTokens': 40, 'maxScenarioDurationMs': 1234} |
| TRACE-OPS-DOCS | 运维手册与生产发布检查单可执行（trace 检索、降级预案、回滚步骤、发布门禁与配置核对齐全） | PASS | runbookChars=10378 runbookMissing=[] checklistChars=3973 checklistMissing=[] problems=[] |
| TRACE-EVIDENCE-REDACTION | 观测证据脱敏检查：证据与原始日志不含明文密钥、令牌与口令 | PASS | scanned=4 hits=0 |

## 5. 指标看板

- 看板文件：`evidence/STUDIO-AI-17/dashboard.html`（可视化）、`evidence/STUDIO-AI-17/dashboard.md`（文本）、`evidence/STUDIO-AI-17/dashboard.json`（数据快照）。
- 看板数据与 `e_trace.json.dashboardData`、原始 `fault-drill.json` / `alert-drill.json` 一致（`--verify` 复算）。

## 6. 已知局限

- trace/指标/告警为进程内轻量实现（结构化日志 [StudioAiGen][trace]、有界内存指标 StudioAiRuntimeMetrics、告警日志 [StudioAiAlert]），未接入外部 TSDB/链路系统/值班通道；外部采集需替换 GenerationTracePort 或采集日志。
- 告警评估在终态 trace 到达时触发并按 cooldown-seconds 冷却日志，不是外部监控系统的持续评估；evaluate() 返回值可供看板/门禁调用，触发与阈值配置化由 alert-drill 证据核对。
- 成本突增告警依赖运营配置模型价格表（flowengine.studio.ai.context.model-prices.* / default-*-price-per-1k）；价格默认 0（不臆造单价）时估算成本恒 0，STUDIO-AI-COST-SPIKE 不触发，与既有 CostBudgetGuard 口径一致；token 预算与调用限制仍生效。
- SSE 生成在异步工作线程执行，不继承 HTTP 请求线程的 MDC；traceId 优先取 MDC，缺失时回退 runId（与审计 traceId 回退口径一致），HTTP 请求日志与逐步 trace 可通过 runId 关联。
- trace 内存存储有界（5000 步 / 2000 条终态），超限丢弃最旧记录；长期统计以 studio_ai_generation 行与成本事件为准；未新增 Prometheus MeterRegistry 埋点（未改动 pom 依赖），指标看板由证据脚本从演练原始产物生成而非在线实时看板。
- 故障注入演练使用内存仓储 + 脚本化模型端口 + mock 草稿服务（隔离夹具），不连接数据库、不写业务租户数据、不调用真实模型/外网；未对共享运行中后端实例执行故障注入；真实模型故障行为以上线后告警/日志观测与 AI-16 记录为准。
- 本次仅交付后端生成链路可观测性、文档与证据；前端与经典工作台零改动（保留人工操作兜底），未新增前端可观测面板。
- 告警默认阈值开箱即用，运营按检查单核对配置覆盖；spec/observability/studio-ai-alerts.json 与 Java 默认值一致性、阈值调整后触发变化由确定性检查核对，运行期 Spring 配置绑定覆盖沿用标准机制。

## 7. 复现命令与证据文件

- `mvnw.cmd -o -q -pl flowengine-studio-application,flowengine-studio-api -am -Dtest=<AI-17 classes + regression> -Dsurefire.failIfNoSpecifiedTests=false test（cwd=ddsoft-oa-service）`
- `解析 surefire XML 与 target/ai17-evidence/{fault-drill.json,alert-drill.json} → evidence/STUDIO-AI-17/raw/`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai17.py --live`
- `py -3 -X utf8 scripts/ai-native/eval_studio_ai17.py --verify`

证据文件：
- `evidence/STUDIO-AI-17/e_trace.json`
- `evidence/STUDIO-AI-17/REPORT.md`
- `evidence/STUDIO-AI-17/reports/observability.md`
- `evidence/STUDIO-AI-17/summary.json`
- `evidence/STUDIO-AI-17/dashboard.html`
- `evidence/STUDIO-AI-17/dashboard.md`
- `evidence/STUDIO-AI-17/dashboard.json`
- `evidence/STUDIO-AI-17/raw/surefire-summary.json`
- `evidence/STUDIO-AI-17/raw/backend-observability-tests.log`
- `evidence/STUDIO-AI-17/raw/fault-drill.json`
- `evidence/STUDIO-AI-17/raw/alert-drill.json`

