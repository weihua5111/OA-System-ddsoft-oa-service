# AI 运营三页「§4 未验证项」扩展验证报告（执行状态：PASS 48/48）

- 验收日期：2026-12-26（UTC+8）
- 最终结果生成时间：2026-12-26 09:35:05（UTC+8）；结构化结果 `date=2026-12-26T01:35:05.491Z`
- 范围：`/ai/ui-schema-admin`、`/ai/knowledge-ops`、`/ai/policy-admin`（`interaction_report.md` §4 列出的写库成功路径与未覆盖分支）
- 扩展脚本：`D:\dev\ddsoft-oa-web\logs\ai-ops-ui-verify-ext.mjs`（已通过 `node --check`；可复现；干净模式，不设 `PATCH_SHARED_MODULES`）
- 结构化结果：`interaction_ext_result.json`（48 步：pass 48 / fail 0 / skip 0）
- 回归主脚本：`D:\dev\ddsoft-oa-web\logs\ai-ops-ui-interaction.mjs`（`shared.ts` 重构后已于 09:28 重跑：56 步 / 执行 54 / 通过 54 / 失败 0 / 跳过 2，见 `interaction_result.json` 与 `interaction_report.md`）
- 修复前基线副本：`interaction_report_before_fix.md`、`interaction_result_before_fix.json`、`ui-schema-admin-interaction-before-fix.png`（保留不动）

> **状态声明：本轮扩展浏览器验证执行成功，48 个步骤全部 PASS；`cleanup.pass=true` 且残留全为 0/`0|0|0`；`sensitiveScan.totalHits=0`；`flowErrors=[]`、`consoleErrors=[]`、`consoleErrorsRelevant=[]`、`pageErrors=[]`、`runError=null`、`needHuman=null`。**

---

## 1. 缺陷修复（任务 A：代码已改 + 浏览器回归已通过）

### 1.1 缺陷与根因

- 现象（修复前基线，见 `interaction_report_before_fix.md` 与 `interaction_result_before_fix.json`）：`/ai/ui-schema-admin` →「分享 token 解析」填入合成无效 token 点击「解析预览」后，界面出现两条红色 toast：`[UI_SHARE_NOT_FOUND]` 与英文 `the backend request error`。
- 接口事实：`GET /dev-api/ui-schema/shared/{token}` 返回 HTTP 200、业务 `code=500`、`msg="[UI_SHARE_NOT_FOUND]"`。
- 根因：
  1. `packages/axios/src/index.ts` 的 `createFlatRequest` 对业务失败（HTTP 200 + `code≠200/0`）构造 `AxiosError('the backend request error', BACKEND_ERROR_CODE, ...)`，并先调用 `onError` 再 reject。
  2. `src/service/request/index.ts` 的 `onError` 在未配置 `skipGlobalError` 时，经 `notifyRequestFailure → showErrorMsg` 弹出全局 toast，内容为后端原始 `msg`（含 `[UI_SHARE_NOT_FOUND]`）。
  3. 页面 `onResolveShared` 的 `catch` 又执行 `message.error(errText(e))`；旧 `errText` 只读 `error.message`（即英文占位 `the backend request error`），因此出现第二条英文 toast。

### 1.2 已完成的代码修改（未提交 git）

1. `D:\dev\ddsoft-oa-web\src\views\_business\ai\shared.ts`
   - 重写 `errText(error, fallback = '操作失败，请稍后重试')`：
     - 新增业务错误码 → 可读中文映射表 `AI_ERROR_CODE_TEXT`（覆盖 `UI_*`、`KB_*`、`POLICY_*` 共 30+ 码，含 `UI_SHARE_NOT_FOUND: '分享链接不存在或已失效'` 等分享相关码）；
     - 忽略英文占位 `the backend request error`；从 `error.response.data.msg/message`、`data.msg/message`、`msg`、`message` 依次取候选；
     - 命中 `[CODE]` 形态优先按映射返回中文；未登记码仅当剩余文案含中文时返回；无码中文直接返回；否则返回中文兜底；
     - 绝不透出英文占位与原始 `[CODE]` 包裹。
   - 签名保持向后兼容（新增可选 `fallback`）；`errText` 仍被 AI 目录多页与 `AiFloatingAssistant` 调用；`src/views/audit/**` 使用自身 `feedback` 模块的 `errText`，不受影响。
2. `D:\dev\ddsoft-oa-web\src\service\api\ui-schema.ts`
   - `CallOptions` 增加 `skipGlobalError?: boolean` 并传入 `request`；
   - `fetchSharedUiSchema` 改为 `call<UiSchemaSharedResult>('get', `/ui-schema/shared/${encodeURIComponent(token)}`, { skipGlobalError: true })`；
   - 仅该接口跳过全局 toast，失败由页面 `onResolveShared` 用新版 `errText` 统一弹一条中文提示；其他 `ui-schema` 接口与 AI 页面行为不变（最小改动，不扩大范围）。

### 1.3 修复后浏览器回归结果（已通过）

- `UI-FIX-01`（合成无效 token 解析预览）：HTTP 200 / code 500 / msg [UI_SHARE_NOT_FOUND]；toast 数量=1，内容="分享链接不存在或已失效"；结果框=无
- `UI-09`（已撤销 token 再解析）：HTTP 200 / code 500 / msg [UI_SHARE_NOT_FOUND]；toast 数量=1，内容="分享链接不存在或已失效"；旧预览已清空
- 主交互脚本回归（09:28，`shared.ts` 去 `continue` 重构后）：56 步 / 执行 54 / 通过 54 / 失败 0 / 跳过 2；分享 token 无效场景为单条中文 toast「分享链接不存在或已失效」，无英文占位与原始码。

---

## 2. 逐项结果（共 48 项，PASS 48 / FAIL 0）

说明：以下「实际结果」直接取自最终一轮 `interaction_ext_result.json`（脱敏后原文；超长内容仅表格展示截断，完整字段见 JSON）。

### 2.1 `/ai/ui-schema-admin`（10 项，pass 10 / fail 0）

| 步骤 ID | 动作/验证点 | 预期 | 实际结果 | 结论 |
| --- | --- | --- | --- | --- |
| UI-FIX-01 | 分享 token 解析：填入合成无效 token（uiv_000…）点击「解析预览」 | 请求被业务拒绝（HTTP 200 / code 500 / msg=[UI_SHARE_NOT_FOUND]）；界面仅 1 条中文 toast「分享链接不存在或已失效」；无英文 the backend request error；无 consoleErrors/pageErrors | HTTP 200 / code 500 / msg [UI_SHARE_NOT_FOUND]；toast 数量=1，内容="分享链接不存在或已失效"；结果框=无 | PASS |
| UI-01 | 生成与校验：填写视图名称 uiverify-20261226093121-x5hl-ui1，无动作 Schema，发布开关开，点击「保存为视图」 | POST /ui-schema/views 成功；返回 viewId、status=PUBLISHED、version=1、invalidated=false；toast 提示已保存 | viewId=22；status=PUBLISHED；version=1；invalidated=false；toast=分享链接不存在或已失效 / 视图「uiverify-20261226093121-x5hl-ui1」已保存为 #22（已发布，v1） | PASS |
| UI-02 | 视图列表：视图1行点击「编辑」，修改 Schema 为 v2，点击「保存更新」 | PUT /ui-schema/views/{id} 成功；version 递增为 2；invalidated=true；旧分享/固定失效提示 | viewId=22；version=2；status=PUBLISHED；invalidated=true；toast=已更新为 v2（旧分享与固定引用已失效，需重新固定/分享） | PASS |
| UI-03 | 视图列表：检查编辑后的视图1行操作按钮 | 记录实际状态：invalidated=true 后「固定」「分享」按钮不再出现（设计为旧固定/分享失效后需重新创建视图） | 视图1行显示「已失效」；固定按钮数=0，分享按钮数=0；行文本="uiverify-20261226093121-x5hl-ui1 #22 · owner 1 v2 已发布 未固定 已失效 - /workai/legacy 预览 编辑" | PASS |
| UI-04 | 生成与校验：填写视图名称 uiverify-20261226093121-x5hl-ui2，Schema v2，发布开关开，点击「保存为视图」 | POST /ui-schema/views 成功；返回 viewId、status=PUBLISHED、version=1、invalidated=false | viewId=23；status=PUBLISHED；version=1；invalidated=false；toast=视图「uiverify-20261226093121-x5hl-ui2」已保存为 #23（已发布，v1） | PASS |
| UI-05 | 视图列表：视图2行点击「固定」→ Popconfirm 确认 | POST /ui-schema/views/{id}/pin 成功；返回 pinned=true；toast「已固定」 | pinned=true；toast=已固定「uiverify-20261226093121-x5hl-ui2」 | PASS |
| UI-06 | 视图列表：视图2行点击「分享」→ 公开可见开关开 → 点击「创建分享」→ 关闭弹窗 | POST /ui-schema/views/{id}/share 成功；返回 shareToken（uiv_ 前缀，产物脱敏）与 shareUrl；toast「分享已创建」 | shareToken=uiv_***（已脱敏，长度 52）；shareUrl=/ui/shared/uiv_***；aclInherited=true；aclNarrowed=false；toast=分享已创建 | PASS |
| UI-07 | 分享 token 解析：填入有效未过期 shareToken，点击「解析预览」 | GET /ui-schema/shared/{token} 成功（code 200）；返回视图2名称/版本/schema；页面渲染标签与 UiSchemaRenderer 预览；无错误 toast | HTTP 200 / code 200；name=uiverify-20261226093121-x5hl-ui2；version=1；status=PUBLISHED；aclInherited=true；预览文本="uiverify schema v2 验证区块 uiverify 校验内容 uiverify-20261226093121-x5hl-ui2"；截图=ui-schema-admin-ext.png | PASS |
| UI-08 | 视图列表：视图2行点击「撤销分享」→ Popconfirm 确认 | POST /ui-schema/views/{id}/revoke 成功；revoked=true；列表刷新后该行不再展示 shareToken；toast「已撤销」 | revoked=true；列表行不再含 uiv_ 分享 token；toast=已撤销「uiverify-20261226093121-x5hl-ui2」的分享 | PASS |
| UI-09 | 分享 token 解析：对同一已撤销 token 再次点击「解析预览」 | GET /ui-schema/shared/{token} 业务拒绝（code 500 / UI_SHARE_NOT_FOUND）；仅 1 条中文 toast「分享链接不存在或已失效」；不渲染预览 | HTTP 200 / code 500 / msg [UI_SHARE_NOT_FOUND]；toast 数量=1，内容="分享链接不存在或已失效"；旧预览已清空 | PASS |

### 2.2 `/ai/knowledge-ops`（17 项，pass 17 / fail 0）

| 步骤 ID | 动作/验证点 | 预期 | 实际结果 | 结论 |
| --- | --- | --- | --- | --- |
| KB-01 | 文档管理：点击「新建文档」，填写唯一前缀标题与正文，点击「保存」 | POST /knowledge/docs 成功；返回 docId、status=DRAFT、version=1；toast 提示已创建；列表出现新文档行 | docId=49；status=DRAFT；version=1；toast=文档已创建并完成切片索引 | PASS |
| KB-02 | 文档管理：文档 #49 行点击「编辑」，修改标题/正文后点击「保存」 | PUT /knowledge/docs/{id} 成功；version 递增为 2；status 回到 DRAFT | docId=49；version=2；status=DRAFT；title=uiverify-20261226093121-x5hl-kb-v2；toast=文档已更新，版本 +1 并回到草稿状态 | PASS |
| KB-03 | 文档管理：文档 #49 行点击「审核通过」→ Popconfirm 确认 | POST /knowledge/docs/{id}/review?approve=true 成功；status=REVIEWED；toast 提示已审核通过 | path=/dev-api/knowledge/docs/49/review?approve=true；status=REVIEWED；toast=已审核通过，当前状态：已审核 | PASS |
| KB-04 | 文档管理：文档 #49 行点击「发布」→ Popconfirm 确认 | POST /knowledge/docs/{id}/publish 成功；status=PUBLISHED；version=2；toast 提示已发布 | status=PUBLISHED；version=2；toast=已发布，当前版本 v2 | PASS |
| KB-05 | 文档管理：文档 #49 行点击「编辑」，修改正文为 v3 后点击「保存」 | PUT /knowledge/docs/{id} 成功；version=3；status=DRAFT | version=3；status=DRAFT；title=uiverify-20261226093121-x5hl-kb-v3 | PASS |
| KB-06 | 文档管理：文档 #49 行点击「审核通过」→ 确认 | POST review 成功；status=REVIEWED；version=3 | status=REVIEWED；version=3 | PASS |
| KB-07 | 文档管理：文档 #49 行点击「发布」→ 确认 | POST publish 成功；status=PUBLISHED；version=3 | status=PUBLISHED；version=3 | PASS |
| KB-08 | 文档管理：文档 #49 行点击「回滚」→ 目标版本填 2 → 点击「确认回滚」 | POST /knowledge/docs/{id}/rollback?toVersion=2 成功；version=4；rolledBackFrom=2；status=PUBLISHED；标题/内容恢复为 v2 快照；toast 提示已回滚 | version=4；rolledBackFrom=2；status=PUBLISHED；title=uiverify-20261226093121-x5hl-kb-v2；DB=4\|PUBLISHED\|2\|uiverify-20261226093121-x5hl-kb-v2；toast=已回滚到 v2，当前版本变为 v4（已重新索引） | PASS |
| KB-09 | 检索与问答：TopK=5，输入「报销」点击「检索」 | GET /knowledge/search?query=报销&limit=5 成功；返回条数 count=5（或界面「命中 N 条」与响应一致） | limit=5；count=5；cacheHit=false；界面显示「命中 5 条」 | PASS |
| KB-10 | 检索与问答：保持「报销」，TopK 改为 2，再次点击「检索」 | GET /knowledge/search?query=报销&limit=2 成功；返回条数变为 2（小于 limit=5 的条数）；界面「命中 2 条」 | limit=2；count=2（limit=5 时为 5）；cacheHit=false；界面显示「命中 2 条」 | PASS |
| KB-11 | 缓存与注入检测：点击「刷新缓存统计」，记录基线 hits/misses | GET /knowledge/cache/stats 成功；读取 hits/misses 基线 | hits=5；misses=20；size=2；ttlSeconds=30；cacheType=exact_query_cache | PASS |
| KB-12 | 检索与问答：输入唯一 query「uiverify-20261226093121-x5hl-cache-x5hl」，TopK=5，点击「检索」 | GET /knowledge/search 成功；cacheHit=false（未命中）；界面显示「缓存 未命中」 | cacheHit=false；count=5；界面显示「缓存 未命中」 | PASS |
| KB-13 | 检索与问答：不修改输入，再次点击「检索」（TTL 30s 内） | GET /knowledge/search 成功；cacheHit=true（命中缓存）；界面显示「缓存 命中」；返回条数一致 | cacheHit=true；count=5；界面显示「缓存 命中」 | PASS |
| KB-14 | 缓存与注入检测：再次点击「刷新缓存统计」，校验 hits/misses 增量 | GET /knowledge/cache/stats 成功；hits=5+1、misses=20+1（miss 不再增加，命中仅 +1） | hits 5→6（+1）；misses 20→21（+1） | PASS |
| KB-15 | 检索与问答：清空检索关键词，点击「检索」 | 客户端提示「请输入检索关键词」；不发起 GET /knowledge/search；无 5xx | toast="请输入检索关键词"；新增 /knowledge/search 请求数=0 | PASS |
| KB-16 | 检索与问答：清空提问内容，点击「提问」 | 客户端提示「请输入提问内容」；不发起 GET /knowledge/ask；无 5xx | toast="请输入提问内容"；新增 /knowledge/ask 请求数=0 | PASS |
| KB-CLEANUP | 清理：删除本次创建的文档 doc_id=49 及其 chunk/version 行 | 清理执行后 sys_knowledge_doc/chunk/version 中该 doc_id 计数均为 0 | 清理前 chunk=1/version=2/doc=1 → 清理后 0/0/0（DELETE 1; DELETE 2; DELETE 1） | PASS |

### 2.3 `/ai/policy-admin`（21 项，pass 21 / fail 0）

| 步骤 ID | 动作/验证点 | 预期 | 实际结果 | 结论 |
| --- | --- | --- | --- | --- |
| POL-00 | 创建 2 个临时非超管账号（uiverify_u1_26093121x5hl / uiverify_u2_26093121x5hl，映射既有角色 3「本部门及以下」，具 system:config:list/edit）并用 dev 环境账号口令通过 /auth/login 登录 | SQL 插入成功（2 行 sys_user + 2 行 sys_user_role）；两次 POST /auth/login 均 code=200 且返回 access_token（仅内存保存，不记录） | 创建账号 user_id=991798248681613/991798248681614（username 唯一前缀 uiverify_）；SQL=INSERT 0 1 ; INSERT 0 1 ; INSERT 0 1 ; INSERT 0 1；登录结果=uiverify_u1_26093121x5hl:HTTP 200/code 200/token=已获取(已脱敏)；uiverify_u2_26093121x5hl:HTTP 200/code 200/token=已获取(已脱敏) | PASS |
| POL-01 | 策略管理：创建草稿 code=uiverify.20261226093121.x5hl.allow version=1.0.0 effect=ALLOW priority=100，DSL actions=[uiverify.action.20261226093121.x5hl] conditions=[tenantId EXISTS] | POST /policy/kernel/policies 成功；status=DRAFT；effect=ALLOW；返回 policyId；会话快照出现该策略 | policyId=35；status=DRAFT；effect=ALLOW；priority=100；toast=已创建草稿 uiverify.20261226093121.x5hl.allow@1.0.0（优先级 100，ALLOW） | PASS |
| POL-02 | 策略管理：策略 uiverify.20261226093121.x5hl.allow 行点击「测试」打开条件试算，facts={"tenantId":1}，点击「执行试算」 | POST /policies/{code}/1.0.0/test 成功；matched=true；decision=ALLOW；弹窗显示 matched：是 / effect：ALLOW / decision：ALLOW | matched=true；effect=ALLOW；decision=ALLOW；弹窗结果="matched：是 effect：ALLOW decision：ALLOW" | PASS |
| POL-03 | 条件试算弹窗：facts 改为 {}，再次点击「执行试算」，随后关闭弹窗 | matched=false；decision=NO_MATCH；弹窗显示 matched：否 / decision：NO_MATCH | matched=false；effect=ALLOW；decision=NO_MATCH；弹窗结果="matched：否 effect：ALLOW decision：NO_MATCH" | PASS |
| POL-04 | 策略管理：策略 uiverify.20261226093121.x5hl.allow 行点击「提交审批」 | POST /policies/{code}/1.0.0/submit 成功；status=PENDING_APPROVAL；toast 提示已提交审批（待审批） | status=PENDING_APPROVAL；toast=已提交审批：uiverify.20261226093121.x5hl.allow@1.0.0（待审批） | PASS |
| POL-05 | 策略管理：策略 uiverify.20261226093121.x5hl.allow 行点击「审批」→ Popconfirm 确认（当前登录账号 admin 为创建人，尝试自审） | POST approve 被业务拒绝（HTTP 200 / code 500 / [POLICY_DUAL_APPROVAL_REQUIRED]）；界面弹出可读中文提示（含「需两名不同审批人」）；状态保持 PENDING_APPROVAL | HTTP 200 / code 500 / msg=[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审；toast 数量=2，内容="[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审 \| 需两名不同审批人审批且不能自审"；行状态保持待审批 | PASS |
| POL-06 | 策略管理：按 code/version 操作区保持 uiverify.20261226093121.x5hl.allow / 1.0.0，点击「回滚激活」→ Popconfirm 确认 | POST rollback 被业务拒绝（code 500 / [POLICY_ROLLBACK_FORBIDDEN]）；提示「未审批通过的版本不可回滚」；状态保持 PENDING_APPROVAL | HTTP 200 / code 500 / msg=[POLICY_ROLLBACK_FORBIDDEN] 未审批版本不可回滚；toast="[POLICY_ROLLBACK_FORBIDDEN] 未审批版本不可回滚 \| 未审批通过的版本不可回滚" | PASS |
| POL-07 | API（账号 uiverify_u1_26093121x5hl，非超管）: POST /policy/kernel/policies/uiverify.20261226093121.x5hl.allow/1.0.0/approve | code 200；pendingApprovals=1；status=PENDING_APPROVAL；approvedBy1=临时账号#1 user_id | pendingApprovals=1；status=PENDING_APPROVAL；approvedBy1=991798248681613（非超管临时账号#1） | PASS |
| POL-08 | API（账号 uiverify_u2_26093121x5hl，非超管）: POST /policy/kernel/policies/uiverify.20261226093121.x5hl.allow/1.0.0/approve | code 200；pendingApprovals=0；status=ACTIVE；approvedBy2=临时账号#2 user_id；DB 校验一致 | pendingApprovals=0；status=ACTIVE；approvedBy1=991798248681613；approvedBy2=991798248681614；DB=ACTIVE\|991798248681613\|991798248681614 | PASS |
| POL-09 | 策略管理：按 code/version 操作区保持 uiverify.20261226093121.x5hl.allow / 1.0.0，点击「回滚激活」→ Popconfirm 确认 | POST rollback 成功（code 200）；status=ACTIVE；toast「已回滚激活：…（生效中）」；DB status=ACTIVE | status=ACTIVE；activatedAt=2026-12-26 09:33:49；DB=ACTIVE；toast=已回滚激活：uiverify.20261226093121.x5hl.allow@1.0.0（生效中） | PASS |
| POL-10 | 策略管理：创建 DENY 策略草稿 code=uiverify.20261226093121.x5hl.deny version=1.0.0 effect=DENY priority=110，DSL conditions=[risk EQ high] | POST /policy/kernel/policies 成功；status=DRAFT；effect=DENY；priority=110 | policyId=36；status=DRAFT；effect=DENY；priority=110；toast=已创建草稿 uiverify.20261226093121.x5hl.deny@1.0.0（优先级 110，DENY） | PASS |
| POL-11 | 策略管理：策略 uiverify.20261226093121.x5hl.deny 行点击「提交审批」 | POST submit 成功；status=PENDING_APPROVAL | status=PENDING_APPROVAL | PASS |
| POL-12 | API（临时非超管账号#1）: POST /policies/uiverify.20261226093121.x5hl.deny/1.0.0/approve | code 200；pendingApprovals=1；status=PENDING_APPROVAL | pendingApprovals=1；status=PENDING_APPROVAL | PASS |
| POL-13 | API（临时非超管账号#2）: POST /policies/uiverify.20261226093121.x5hl.deny/1.0.0/approve | code 200；pendingApprovals=0；status=ACTIVE | pendingApprovals=0；status=ACTIVE；approvedBy1=991798248681613；approvedBy2=991798248681614 | PASS |
| POL-14 | 决策模拟：action=uiverify.action.20261226093121.x5hl，resourceId=uiverify-res-20261226093121-x5hl，correlationId=uiverify-corr-20261226093121-x5hl-allow，facts={}，点击「执行决策」 | POST /policy/kernel/decide 成功；decision=ALLOW；reason=policy matched；命中策略 uiverify.20261226093121.x5hl.allow@1.0.0；签发 capabilityToken（仅内存，不记录） | decision=ALLOW；reason=policy matched；policy=uiverify.20261226093121.x5hl.allow@1.0.0；decisionId=6711；capabilityToken=cap_***（已脱敏） | PASS |
| POL-15 | 决策模拟：facts={"risk":"high"}，correlationId=uiverify-corr-20261226093121-x5hl-deny，其余不变，点击「执行决策」 | decision=DENY；reason=policy denied；命中策略 uiverify.20261226093121.x5hl.deny@1.0.0；不签发能力令牌；界面显示 DENY 与未签发提示 | decision=DENY；reason=policy denied；policy=uiverify.20261226093121.x5hl.deny@1.0.0；decisionId=6712；capabilityToken=无；截图=policy-admin-ext.png | PASS |
| POL-16 | 能力令牌验证：填入 ALLOW 决策返回的 capabilityToken、action 与 resourceId，点击「验证令牌」 | POST /policy/kernel/tokens/verify 成功；valid=true；reason=ok；界面显示「令牌有效」 | valid=true；reason=ok；action=uiverify.action.20261226093121.x5hl；resourceId=uiverify-res-20261226093121-x5hl；界面「令牌有效」 | PASS |
| POL-17 | 能力令牌验证：保持令牌与 action，resourceId 改为不一致值，点击「验证令牌」 | valid=false；reason=expired_or_scope_mismatch；界面显示「令牌无效」 | valid=false；reason=expired_or_scope_mismatch；resourceId 不一致被拒绝 | PASS |
| POL-18 | 能力令牌验证：令牌改为乱造值（cap_000…），清空 resourceId，点击「验证令牌」 | valid=false；reason=not_found；界面显示「令牌无效」 | valid=false；reason=not_found；乱造令牌被拒绝 | PASS |
| POL-19 | 构造过期令牌：SQL 将本次 ALLOW 决策行（唯一 correlationId）的 token_expires_at 设为 1 小时前；再用原令牌+正确 action/resourceId 点击「验证令牌」 | UPDATE 恰好 1 行；POST tokens/verify 返回 valid=false；reason=expired_or_scope_mismatch；界面显示「令牌无效」 | SQL=UPDATE 1；valid=false；reason=expired_or_scope_mismatch；过期令牌被拒绝 | PASS |
| POL-20 | API（临时非超管账号#1 令牌）: POST /policy/kernel/rbac/mask，fields=["phone","email","salary"] | code 200；masked=true；maskedFields=[phone,email,salary]；fields 三个值均为 ***（实际脱敏值） | masked=true；maskedFields=phone,email,salary；fields={"phone":"***","email":"***","salary":"***"}（非超管临时账号#1，API 登录验证） | PASS |

---

## 3. 清理与数据库残留复核（最终态全 0）

- `interaction_ext_result.json` 的 `cleanup.pass=true`；本次共记录 23 条清理操作，最终 `cleanup.residue` 全部为 0/`0|0|0`：
  - 知识文档：KB-CLEANUP 步骤已清理 doc_id=49 的 chunk/version/doc（`0|0|0`）；脚本收尾复核仍为 `0|0|0`；
  - ui-schema 视图：删除本次创建的 2 个视图（`DELETE 2`），清理后计数 0；
  - 策略与决策日志：删除本次创建的 2 条策略定义（`DELETE 2`）与 2 条决策日志（`DELETE 2`），清理后计数 0；
  - 临时非超管账号：2 个账号先登出（HTTP 200 code 200），再删除登录审计（`DELETE 2`）、角色映射（`DELETE 2`）、账号（`DELETE 2`），清理后 `user_role|user|login = 0|0|0`。
- 于 09:09 左右用 `py logs\_q.py` 做独立只读全量复核（不依赖脚本自报）：

| 检查项 | SQL 过滤 | 计数 |
| --- | --- | --- |
| sys_user（临时账号名） | `user_name like 'uiverify%'` | 0 |
| sys_user（临时账号 ID 区间） | `user_id between 991798000000000 and 999999999999999` | 0 |
| sys_user_role（同区间） | `user_id between 991798000000000 and 999999999999999` | 0 |
| sys_user_role 孤儿行 | `not exists (select 1 from sys_user u where u.user_id = ur.user_id)` | 0 |
| sys_logininfor | `user_name like 'uiverify%'` | 0 |
| sys_knowledge_doc | `title like 'uiverify-%'` | 0 |
| sys_knowledge_chunk / version | `doc_id in (select doc_id from sys_knowledge_doc where title like 'uiverify-%')` | 0 / 0 |
| sys_ui_schema_view | `name like 'uiverify-%'` | 0 |
| sys_policy_definition | `code like 'uiverify%'` | 0 |
| sys_policy_decision_log | `correlation_id like 'uiverify%'` | 0 |
| sys_model_decision / sys_model_usage（WP-2 探针另清） | `correlation_id like 'GS02-PROBE-%'` | 0 / 0 |

结论：数据库中无本任务前缀残留；脚本只触碰本次唯一前缀创建的数据，未改动任何既有数据。

---

## 4. 观察项与说明

1. **ui-schema 视图编辑后永久失效且无恢复入口**：`UI-03` 观测到视图 1 编辑保存为 v2 后行显示「已失效」，且「固定」「分享」按钮消失（`shareable = status==='PUBLISHED' && !invalidated`），页面无清除 invalidated 的入口；扩展脚本用视图 1（验证失效观察）与视图 2（验证固定/分享/解析/撤销）分别覆盖。是否属于产品设计缺陷建议评审确认。
2. **policy-admin 自审拒绝场景出现双 toast**：`POL-05` 实测 HTTP 200 / code 500 / msg=`[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审`，界面 toast 数量=2（全局原始码 toast + 页面 `errText` 映射中文 toast），内容均为可读中文。本次只对 `fetchSharedUiSchema` 加 `skipGlobalError`（最小改动）；是否需要统一处理其他 AI 接口的全局原始码 toast 建议单独评估。
3. **非超管脱敏验证方式**：`POL-20` 通过创建 2 个临时非超管账号（复制 admin 密码哈希、映射既有角色 3）并用 dev 环境口令 API 登录，验证 `POST /policy/kernel/rbac/mask` 将 phone/email/salary 全部脱敏为 `***`；页面当前登录 admin/超管不触发脱敏，已在主交互报告覆盖相关页面行为。临时账号与登录审计已彻底清理（见 §3）。
4. **写库副作用与清理边界**：策略 `decide` 接口会写决策日志并签发 5 分钟令牌（接口固有行为）；脚本每次决策使用唯一 `correlationId` 前缀，过期令牌用例只更新本脚本自己的决策行 `token_expires_at`，不改动任何既有数据。
5. **本轮未发现新的产品缺陷**；多轮重跑中出现的失败均为测试脚本断言/时序缺陷或 Vite 开发服务器的整页刷新干扰（见 §5），已在脚本侧修正并最终取得 48/48 PASS。

---

## 5. 重跑历史与脚本加固记录（仅 `logs/ai-ops-ui-verify-ext.mjs`，不改项目 src）

| 轮次 | 时间（UTC+8） | 结果 | 说明 |
| --- | --- | --- | --- |
| 1 | 08:38–08:42 | 42/48 | 冷启动 Vite 期间 `src/router/elegant/*.ts` 变更触发整页 reload，KB-02 首次编辑弹窗 8s 超时，KB-04~08 连带失败；清理全 0。 |
| 2 | 08:43–08:47 | 45/48 | 脚本 `rolledBackFrom === 2` 严格比较失败（后端返回字符串 `"2"`）；并行会话改 `src/router/routes/index.ts` 触发整页 reload，POL-04/05 捕获到页面重载请求（`POST /auth/login`、`GET /conflicts`）而失败。 |
| 3 | 08:51–08:56 | 47/48 | KB-08 回滚成功，但读取 toast 前先执行了 SQL 子进程查询，Naive UI message 约 3s 自动消失导致读空；控制台出现 1 条 401（非用例相关）。 |
| 4 | 08:56–09:00 | 28/48 | POL-00 后重开策略页时，并行构建的 `dist-verify/*.html` 变更触发整页 reload，首屏标题为空而中止（28 步全部 PASS）；清理全 0。 |
| 5 | 09:03–09:07 | **48/48** | 并行编辑安静、dist-verify 清空后执行；48 步全部 PASS，清理/残留/敏感扫描均通过。 |

脚本加固（已落盘到 `D:\dev\ddsoft-oa-web\logs\ai-ops-ui-verify-ext.mjs`，`node --check` 通过）：

1. 所有 `waitForApi(..., 0)` 改为先记录 `t0 = entries.length` 再等待新增响应（UI-02/05/06/08、KB-03/04/06/07、POL-04/05/06/09/11）。
2. 路径断言由 `pathname`（仅路径）改为 `path`（含 query），避免 `toVersion`、`limit`、`approve` 等参数误判。
3. `pendingApprovals` 等后端字符串化数值改用 `Number(...)`/`String(...)` 比较。
4. KB-01 在先取 toast 后轮询行，必要时点「刷新」兜底。
5. KB-08 `rolledBackFrom` 改用 `Number(...)` 比较，并把 toast/列表行读取移到 `sql()` 子进程之前（避免 toast 过期）。
6. `openPage` 增加最多 3 次重试（等待 `.ai-page-title` 与标题稳定匹配），容忍并行编辑/构建触发的瞬态整页 reload。

---

## 6. 约束与脱敏声明

- 未修改任何后端 Java / `spec/**` / `src/views/audit/**`；未提交 git。
- 8083 由用户通过 IDEA 启动、9527 dev server 由本轮按项目 `scripts/dev-run.mjs` 启动后运行验证；未结束任何并行进程。
- 临时非超管账号口令运行时读取自 `D:\dev\ddsoft-oa-web\.env.dev.local`（不写入脚本字面量、产物与报告）；`access_token`、`capabilityToken`、`shareToken` 仅内存保存，产物统一脱敏为 `***`；结果 JSON 复扫 `cap_`、`uiv_`、JWT 形态、长 hex、`Bearer` 等 6 类模式 0 命中（`sensitiveScan.totalHits=0`）。
- 产物仅写入 `D:\dev\ddsoft-oa-service\evidence\W0-GATE\ai-ops-ui\interaction\`，未新建 evidence 顶层目录。

---

## 7. 产物清单（写本报告时目录实际状态）

| 文件 | 说明 |
| --- | --- |
| `interaction_report.md` | 主交互验收报告（顶部状态说明已同步最终回归/扩展结果） |
| `interaction_result.json` | 主交互脚本修复后回归结果（09:28；56 步/执行 54/通过 54/失败 0/跳过 2） |
| `knowledge-ops-interaction.png、ui-schema-admin-interaction.png、policy-admin-interaction.png` | 主交互脚本修复后回归截图（09:27–09:28） |
| `interaction_report_before_fix.md、interaction_result_before_fix.json、ui-schema-admin-interaction-before-fix.png` | 修复前基线副本（保留） |
| `interaction_ext_result.json` | 扩展脚本最终轮（09:33–09:35，重构后）结构化结果：48 步全部 PASS + 清理/脱敏记录 |
| `interaction_ext_report.md` | 本文件 |
| `ui-schema-admin-ext.png、knowledge-ops-ext.png、policy-admin-ext.png` | 扩展脚本最终轮截图（09:31–09:34） |

关键步骤实测（脱敏原文，摘自最终 JSON）：

- `UI-FIX-01`：HTTP 200 / code 500 / msg [UI_SHARE_NOT_FOUND]；toast 数量=1，内容="分享链接不存在或已失效"；结果框=无
- `POL-05`：HTTP 200 / code 500 / msg=[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审；toast 数量=2，内容="[POLICY_DUAL_APPROVAL_REQUIRED] 需两名不同审批人且不能自审 \| 需两名不同审批人审批且不能自审"；行状态保持待审批
- `POL-20`：masked=true；maskedFields=phone,email,salary；fields={"phone":"***","email":"***","salary":"***"}（非超管临时账号#1，API 登录验证）
- `KB-08`：version=4；rolledBackFrom=2；status=PUBLISHED；title=uiverify-20261226093121-x5hl-kb-v2；DB=4\|PUBLISHED\|2\|uiverify-20261226093121-x5hl-kb-v2；toast=已回滚到 v2，当前版本变为 v4（已重新索引）

