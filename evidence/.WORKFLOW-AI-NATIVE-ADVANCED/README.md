# evidence/.WORKFLOW-AI-NATIVE-ADVANCED — 本轮（v1.1）证据索引

汇总文档：`docs/ai-native/WORKFLOW-AI-NATIVE-ADVANCED-SUMMARY.md`；契约增补与边界：`docs/ai-native/WORKFLOW-AI-NATIVE-ADVANCED-PLAN.md`。

| 前缀 | 内容 | 关键文件 |
|---|---|---|
| `FINAL_*` | 本轮结束态门禁（主 Agent 实跑） | `FINAL_py_spec_lint.log`、`FINAL_py_workflow_copilot_cases.log`、`FINAL_py_eval_workflow_copilot.log`、`FINAL_py_action_binding_check.log`、`FINAL_backend_workai.log`、`FINAL_backend_server.log`、`FINAL_frontend_vitest.log` |
| `A_*` | T-02 读层同源 / T-04 formKey 归一 / T-03 独立事务 / G-12 schema；只读 DB 调查 | `A_01~A_28` 日志（见 A_28 汇总） |
| `B_*` | T-01 系统直通授权 / T-07 命名与迁移 V20270218_01 / T-08 错误码与 mission / T-09 后端性能 | `B_DELIVERY.md` + `B_*.log` |
| `C_*` | T-10 Java：多步链 + 占位符 + retry + hybrid 降级 + LLM 抽取/评审 advisory | `C_01~C_06_*.log` |
| `D_*` | 前端：T-06 芯片中文、链式/重试/advisory 渲染、AbortSignal、G-16 标志、hybrid | `D_frontend-workflow-ai-native.log`、`D_vitest-final.log`、`D_eslint.log` |
| `E_*` | 确定性评测 264 条（含链式）+ 真实模型离线评测 39 条 + LLM-as-judge（v1 / v2 / SKIPPED / mock） | `E_eval_llm.json`(v2 真实)、`E_eval_llm_real_v1_prompt.json`、`E_eval_llm_v1_v2_comparison.json`、`E_eval_llm_unconfigured.json`、`E_cases_WFCP208_backup.json` |
| `F_*` | 真实环境：编译、独立端口 8096 服务、Flyway 迁移核验、只读 HTTP/SSE 端到端、压测 p95、DB 前后快照；G 修复后链式回归 | `F_SUMMARY.md`、`F_REGRESSION_SUMMARY.md`、`F_http_e2e.json`、`F_perf.json`、`F_db_snapshot_*.json`、`scripts/f_*.py` |
| `G_*` | D1/D1b 修复（todo/done 桥表可见性 + instId 口径 + 链模板占位符对齐）与回归 | `G_infra_tests.log`、`G_app_tests2.log`、`G_server_tests.log`、`G_spec_lint.log`、`G_db_count.py` |
| `R3_*` | **R3 个人视角口径缺陷修复**（「我的待办」查不到 / 待办-已办-我发起-详情/摘要口径 / 前端 instId 详情动作 / run 线程身份透传）：只读真库对照、单测、门禁、真库只读 capability harness、隔离端口 8096 只读 HTTP 复验 | `R3_db_counts.json`、`R3_real_db_scope_check.log`、`R3_http_verify.json/.log`、`R3_mvn_workai_tests.log`、`R3_mvn_server_tests.log`、`R3_vitest_ai_native.log`、`R3_eslint_frontend.log`、`R3_py_*.log`、`R3_8096.out.log`/`R3_8096.run1.out.log`/`R3_8096.attempt2_too_many_clients.out.log`/`R3_8096.pid`、`scripts/r3_db_counts.py`、`scripts/r3_verify.py`、`scripts/R3RealDbScopeCheck.java`、`scripts/r3_update_initiated_schema.py`、`args-8096.txt`、`args-r3-harness.txt`；缺陷与修复记录见 SUMMARY §8 |

注意：`F_*` 的 HTTP/压测为**只读**调用；`workflow.autoapprove.apply` 仅在单测/负向用例中验证，未对真实库执行（遵守「不改存量业务数据」）。