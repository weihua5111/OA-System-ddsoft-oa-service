# 流程超级智能化（W0–W5）· 验证证据包

- 日期：2026-12-29（本机 UTC+8）
- 仓库：`D:\dev\ddsoft-oa-service`、`D:\dev\ddsoft-oa-web`
- 说明：本目录以 `.` 前缀命名，`scripts/ai-native/status_source.py` 的 `_evidence_task_ids` 会跳过 `.` 开头目录，因此不会被当作任务证据目录纳入 status 校验（不破坏既有 status-check）。
- 对外说明文档：`docs/ai-native/WORKFLOW-SUPER-SMART-ACCEPTANCE.md`、契约源 `docs/ai-native/WORKFLOW-SUPER-SMART-CONTRACT.md`

## 日志清单（均为本轮真实执行输出）

| 文件 | 内容 | 结论 |
|---|---|---|
| `wf_ss_compile.log` | `mvn -o -B -pl flowengine-workai-infrastructure,flowengine-workai-application -am compile -DskipTests` | BUILD SUCCESS |
| `wf_ss_test.log` | 同上模块 + `test -Dtest=…workflow 新增用例…` | 103 tests，0 失败（infra 88 + application 15） |
| `wf_ss_server_compile.log` | `mvn -o -B -pl flowengine-server -am -DskipTests compile`（152 模块） | BUILD SUCCESS（含 flowengine-server 23.998s） |
| `wf_ss_server_test.log` | `mvn -o -B -pl flowengine-server test -Dtest=Workflow{FormPrefill,Precheck,TaskBrief,Risk,Post}ActionExtensionTest` | 25 tests，0 失败（4+4+4+9+4），BUILD SUCCESS |
| `wf_ss_fe_vitest.log` | `pnpm vitest run src/views/_business/workflow/ai-native/__tests__` | 5 files / 88 tests 通过 |
| `wf_ss_install.log` / `wf_ss_sys_install.log` / `wf_ss_api_install.log` | 为让 `-pl flowengine-server` 脱离 reactor 能编译/测试，刷新本地 Maven 仓库中的 workai-domain/infrastructure/application、flowengine-system、flowengine-workflow-api、flowengine-workai-api 的 jar（只 install，不改源码） | BUILD SUCCESS |

## 未纳入证据（未执行或未通过）

- 真实 PostgreSQL 迁移执行与 8083 HTTP 全链路调用：未执行（无可用库/环境），不对应“已通过”。
- `vue-tsc` 全量类型检查：因项目脚本需 24GB 堆未取得结果；以 eslint 0 error + 临时 strict `tsc --noEmit` 子集 exit 0 替代。
- 5000 并发压测、C-01~C-12 真实核验：属 WORKFLOW-AI-NATIVE-4.0 的 Phase 3 验收范围，本轮未做，原验收结论不自动转 ACCEPT。
- 前端全量 vitest / `pnpm build`：未运行（仅跑 ai-native 定点套件与 shell workflow 回归）。

## 已知限制（详见 ACCEPTANCE.md §5）

1. `workflow.autoapprove.apply` 在真实 HTTP 下经 `OaActionGateway.approveTask(0L 系统账号, …)` 委派，受既有 `ensureLoginMatches`/`guardWorkflowTask` 守卫拦截并整体回滚（不假成功）；打通需在共享领域守卫层加受审计的系统直通，超出本轮文件边界。
2. `workflow.autoapprove.rollback` 无真撤销服务 → 仅登记 `ROLLED_BACK`（`rolledBack=false`）。
3. 预算/黑名单/关联方数据源未接入 → 预审相应 check 返回 `UNAVAILABLE`。
4. `workflow.post.dispatch` 只登记待投递/草稿产物，不声称已送达/已签署。

---

## 独立验收审计（2026-12-29）与整改后证据

- 报告：`docs/ai-native/WORKFLOW-SUPER-SMART-AUDIT.md`
- `audit/` 子目录：`audit_*`（整改前基线门禁日志：spec_lint/binding/workai_test/server_test/fe_vitest）与 `audit2_*`（整改后最终门禁日志，含 `audit2_eval.log`：`passed=208/208 agentChecks=all-true`）。
- 整改后关键数字：后端 167 通过（infra 101 + application 37 + server 29）；前端 6 文件 120 通过；spec_lint PASS；binding PASS；eval 208/208。