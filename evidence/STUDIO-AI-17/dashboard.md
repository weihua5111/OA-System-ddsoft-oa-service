# Studio AI 生成链路指标看板（STUDIO-AI-17）

- 故障演练场景通过：7/7 ｜ 逐步 trace 条数：27 ｜ 累计 token（输入/输出）：30/40 ｜ 场景最大耗时：1234 ms
- 错误码分布：`{"CANCELLED": 1, "MODEL_RATE_LIMITED": 1, "MODEL_TIMEOUT": 1, "MODEL_UPSTREAM_ERROR": 2, "REVISION_CONFLICT": 1}`

## 故障注入演练场景

| 场景 | 状态 | 终态 | 错误码 | 落草稿 | trace 步数 | 耗时(ms) | token(输入/输出) |
| --- | --- | --- | --- | --- | --- | --- | --- |
| MODEL_TIMEOUT | passed | FAILED | MODEL_TIMEOUT | False | 4 | 1234 | 0/0 |
| MODEL_RATE_LIMITED | passed | FAILED | MODEL_RATE_LIMITED | False | 4 | 7 | 0/0 |
| MODEL_UPSTREAM_500 | passed | FAILED | MODEL_UPSTREAM_ERROR | False | 4 | 10 | 0/0 |
| PARTIAL_CHUNK_FAILURE | passed | FAILED | MODEL_UPSTREAM_ERROR | False | 4 | 13 | 0/0 |
| DB_REVISION_CONFLICT | passed | FAILED | REVISION_CONFLICT | False | 7 | 132 | 30/40 |
| EXPLICIT_CANCEL | passed | CANCELLED | CANCELLED | False | 4 | 10 | 0/0 |
| CONCURRENT_RUNS | passed | None | None | None | 8 | 0 | 0/0 |

## 告警规则触发演练

| 规则 | 指标 | 正常值 | 正常触发 | 越界值 | 越界触发 | 阈值可配置 |
| --- | --- | --- | --- | --- | --- | --- |
| STUDIO-AI-MODEL-TIMEOUT | studio.ai.generation.model_timeout.count | 2.0 | False | 3.0 | True | True |
| STUDIO-AI-FAILURE-RATE | studio.ai.generation.failure_rate | 0.0 | False | 0.2 | True | True |
| STUDIO-AI-COST-SPIKE | studio.ai.cost.estimated_usd.window | 2.0 | False | 5.0 | True | True |
| STUDIO-AI-QUEUE-BACKLOG | studio.ai.concurrency.queue_size | 63.0 | False | 64.0 | True | True |

隔离边界：in-memory repository + mock draft service (no database writes)；scripted model port (no external network / real model calls)；productionDataTouched=False；tenantDataTouched=False。
