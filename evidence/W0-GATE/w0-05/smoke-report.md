# W0-05 真机验收（能力冒烟）报告

- 生成时间：2026-12-26T09:25:23+08:00（runId=`20261226092310-5ff55cc1`）
- 目标服务：`127.0.0.1:8083`（真实 HTTP）
- 能力全集：`GET /workai/admin/capability` 实时返回 **333** 个能力码（规范 v5.2 旧数字 122 为历史口径，以实时计数为准）
- 结果：**pass 320 / fail 1 / skip 12**
- 证据等级：**E-A**（scripts/ai-native/w0_05_smoke.py）
- 模型环境变量覆盖（仅变量名）：`WORKAI_AI_BASE_URL`, `WORKAI_AI_API_KEY`, `WORKAI_AI_MODEL`, `WORKAI_AI_SECRET`

## 各执行模式统计

| 模式 | 总数 | pass | fail | skip | 说明 |
|---|---|---|---|---|---|
| action_dry_run | 178 | 174 | 0 | 4 | WRITE 能力不具备安全可清理对象时，经 `POST /action/invoke` + `dryRun=true` 做契约/权限/Schema 校验（不写库） |
| capability_test_confirm | 15 | 15 | 0 | 0 | WRITE 能力用临时对象真实执行（`confirm=true`），并执行清理步骤 |
| capability_test_read | 119 | 112 | 1 | 6 | READ 能力经 `POST /workai/admin/capability/test` 直接真实执行 |
| capability_test_read_after_temp_meeting | 2 | 2 | 0 | 0 | 先用临时会议取得真实 ID 后再真实读取 |
| capability_test_read_studio_chain | 19 | 17 | 0 | 2 |  |

## 失败清单（按原因分类）

| 优先级 | 分类 | 数量 | 涉及能力码 | 处理建议 |
|---|---|---|---|---|
| P1 | handler_error | 1 | audit.risk.detail | 逐条按真实错误文本定位入参/业务校验/内部异常，补用例后重跑冒烟。 |

### 失败明细（每条含真实错误文本，截断 300 字）

| 能力码 | 名称 | 模式 | 原因 |
|---|---|---|---|
| `audit.risk.detail` | 查询风险详情 | capability_test_read | 工具执行失败：工具执行失败：id 与 code 至少填写一个 |

## 跳过清单（无样例数据等，非静默跳过）

| 能力码 | 侧效应 | 模式 | 原因 |
|---|---|---|---|
| `d8.exam.query` | READ | capability_test_read | 缺少真实样例 ID（必填：examId），未发起无效 ID 调用 |
| `d8.qa.duplicate.check` | READ | capability_test_read | 缺少真实样例 ID（必填：questionId），未发起无效 ID 调用 |
| `info.article.detail` | READ | capability_test_read | article_info 表无样例数据（0 行），无法取得真实文章 ID |
| `audit.deficiency.action.verify` | WRITE | action_dry_run | 映射表未登记该能力码对应的 Action，未做契约 dryRun |
| `audit.deficiency.close` | WRITE | action_dry_run | 映射表未登记该能力码对应的 Action，未做契约 dryRun |
| `audit.risk.assess` | WRITE | action_dry_run | 映射表未登记该能力码对应的 Action，未做契约 dryRun |
| `audit.risk.status.change` | WRITE | action_dry_run | 映射表未登记该能力码对应的 Action，未做契约 dryRun |
| `studio.component.detail` | READ | capability_test_read_studio_chain | 前置真实 ID 未取得（componentId 为空；对应上游列表 0 行或未返回该 ID），未发起无效 ID 调用 |
| `studio.release.detail` | READ | capability_test_read_studio_chain | 前置真实 ID 未取得（releaseId 为空；对应上游列表 0 行或未返回该 ID），未发起无效 ID 调用 |
| `asset.detail` | READ | capability_test_read | fe_asset_info 表无样例数据（0 行），无法取得真实资产 ID |
| `asset.inventory_task.detail` | READ | capability_test_read | fe_asset_inventory_task 表无样例数据（0 行），无法取得真实盘点任务 ID |
| `asset.purchase_order.detail` | READ | capability_test_read | fe_asset_purchase_order 表无样例数据（0 行），无法取得真实采购单 ID |

## 修复计划

| 优先级 | 分类 | 整改项 | 影响能力数 | 验收方式 |
|---|---|---|---|---|
| P1 | handler_error | 逐条按真实错误文本定位入参/业务校验/内部异常，补用例后重跑冒烟。 | 1 | 修复后重跑 py scripts/ai-native/w0_05_smoke.py，确认对应能力转为 pass 且无回归 |
| P2 | missing_sample_data | 为无样例数据的业务表补充脱敏演示数据，或为详情读能力改为「临时写→读→清理」链路，使 100% 能力可实测 | 12 | 补齐数据后重跑冒烟，确认 skip 转为 pass/fail（均需真实调用） |

## 权限 / 非法入参 / 租户检查

### 未登录抽检（6 个，含写能力）
| 能力码 | HTTP | 业务码 | 拒绝 | 消息 |
|---|---|---|---|---|
| `task.list` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |
| `system.time.now` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |
| `okr.objective.list` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |
| `notice.unread.list` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |
| `meeting.list` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |
| `task.create` | 401 | 401 | 是 | 认证失败，无法访问系统资源 |

### 低权限探测账号（`w005_probe`）
| 能力码 | HTTP | 业务码 | 拒绝 | 消息 |
|---|---|---|---|---|
| `task.list` | 403 | 403 | 是 | 权限不足：无此权限：ai:capability:execute |
| `okr.objective.list` | 403 | 403 | 是 | 权限不足：无此权限：ai:capability:execute |
| `notice.send` | 403 | 403 | 是 | 权限不足：无此权限：ai:capability:execute |

能力目录访问（`GET /workai/admin/capability`）：HTTP 403 / code 403 / 拒绝=是（权限不足：无此权限：ai:capability:list）

### 非法入参检查（验证结构化错误）

| 能力码 | 用例 | HTTP | 业务码 | success | 结构化 | 错误文本 |
|---|---|---|---|---|---|---|
| `task.create` | 缺少必填 title | 200 | 200 | False | 是 | 工具执行失败：title 不能为空 |
| `okr.objective.create` | 缺少必填 title | 200 | 200 | False | 是 | 工具执行失败：title 不能为空 |
| `org.user.detail` | userId 非数字 | 200 | 200 | False | 是 | 工具执行失败：For input string: "not-a-number" |
| `workflow.instance.start` | 缺少必填 title / 流程定义 | 200 | 200 | False | 是 | 工具执行失败：procId 与 procKey 至少填写一个 |
| `task.status.update` | status 非整数 | 200 | 200 | False | 是 | 工具执行失败：非法状态流转: 进行中 → 草稿 |

### 租户检查（psql 只读回读）

- 说明：按 7 张业务表统计 tenant_id 分布（只读 SELECT）
- 跨租户负向实测：NOT-COVERED：仅验证到本租户（000000）内记录 tenant_id 一致，缺少第二个租户的登录账号，未做跨租户越权实测

| 表 | 总行 | tenant_id=000000 | distinct tenant |
|---|---|---|---|
| collab_task | 1327 | 1327 | 1 |
| fe_okr_objective | 18 | 18 | 1 |
| pm_project | 25 | 25 | 1 |
| form_design | 26 | 26 | 1 |
| fe_crm_customer | 65 | 65 | 1 |
| fe_file_manager | 431 | 431 | 1 |
| fe_oa_calendar_event | 33 | 33 | 1 |

- 临时任务回读：`{"code": "task.create", "tempId": "455", "sql": "select count(*) from collab_task where id=<tempId> and tenant_id='000000'", "ok": true, "rows": [{"c": 1}]}`

## 真实模型意图端到端（>= 3 条）

- 链路：`POST /workai/assistant/chat/stream`（临时发布智能体 → 真实模型 → 工具调用循环 → 结果回到回复）；产物 `w0_05_intents.json`
- 模型（仅展示名）：[{"providerKey": "dashscope", "label": "deepseek-v4.1-flash-1214", "modelKey": null}]

| 意图 | 期望能力 | 已调用能力 | 耗时ms | 通过 | traceId | 原因/回复摘要 |
|---|---|---|---|---|---|---|
| time_query | `system.time.now` | `system.time.now` | 1931.2 | 是 | b8dc826a19444367afda4020361a25d4 | 模型调用工具 system.time.now 成功并基于结果回复 / 现在是 **2026年12月26日（星期六）09:25:11**，时区为 Asia/Shanghai。 |
| workflow_todo_query | `workflow.todo.list` | `workflow.todo.list` | 3414.0 | 是 | 93ff828f73f54e2ab65810837298db32 | 模型调用工具 workflow.todo.list 成功并基于结果回复 / 查询结果：你当前**没有待办流程**，待办数量为 **0**。 - 数据来源：流程中心「我的待办」查询，返回 0 条未办理任务 如需核对历史已办或已被撤回的流程，可以再告诉我，我帮你进一步查看。 |
| org_user_search | `org.user.search` | `org.user.search` | 1989.3 | 是 | 2b3dd0ee162149b691dcf48f57dfa4cf | 模型调用工具 org.user.search 成功并基于结果回复 / 我查询了通讯录，结果如下： - **姓名**：admin（昵称：管理员） - **部门**：部门 ID 是 103；本次查询没有返回该部门的名称 - 其他：用户 ID 是 1，手机号是 158\*\*\*\*8888 我还需要确认部门名称。 |
| task_list_query | `task.list` | `task.list` | 2114.5 | 是 | 2e156c1c8406475ca4c2ba806c0d5add | 模型调用工具 task.list 成功并基于结果回复 / 第一条协作任务是 **《项目复盘与知识沉淀》**（编号 XC-37）。 - 状态为进行中，进度为 41%，优先级为 2 - 截止时间：2027-04-28 - 创建时间：2027-04-22 数据来源：我的任务列表（task.list，返回 |
| notice_unread_query | `notice.unread.list` | `notice.unread.list` | 2380.8 | 是 | fb87094457104b938208d479d64c9062 | 模型调用工具 notice.unread.list 成功并基于结果回复 / 查询结果：未读站内通知返回 **30 条**；这是我这次查询的上限（limit=30），所以实际未读数可能更多。 - 数据来源：我的未读通知（当前员工） - 内容主要是 `pm` 模块的逾期与自动升级提醒（如「生产环境偶发登录超时」、「施工 |

## 断言

```json
{
  "capabilities_fetched": true,
  "all_runtime_capabilities_covered": true,
  "every_capability_has_status_and_reason": true,
  "read_real_http_call_coverage": true,
  "write_real_or_dryrun_call_coverage": true,
  "real_write_cleanup_chains_executed": true,
  "every_failure_explained_in_fixplan": true,
  "permission_unauthenticated_all_denied": true,
  "permission_low_privilege_denied": true,
  "invalid_args_structured_ge_3": true,
  "tenant_readback_ok": true,
  "model_env_complete": true,
  "model_intents_passed_ge_3": true,
  "model_intents_all_tool_success": true
}
```

## 复现命令

```powershell
. 'C:\Users\45113\oa-dev-env.ps1'
py scripts\ai-native\w0_05_smoke.py
py scripts\ai-native\wave0_gate.py --with-model --report-only
```
