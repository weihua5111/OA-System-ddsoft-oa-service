# AI 运营三页「交互级」浏览器验收报告

- 验收日期：2026-12-26（UTC+8）
- 范围：`/ai/knowledge-ops`、`/ai/ui-schema-admin`、`/ai/policy-admin`
- 脚本：`D:\dev\ddsoft-oa-web\logs\ai-ops-ui-interaction.mjs`（可复现，干净模式，不设 `PATCH_SHARED_MODULES`）
- 结构化结果：`D:\dev\ddsoft-oa-service\evidence\W0-GATE\ai-ops-ui\interaction\interaction_result.json`
- 交互后截图：同目录 `knowledge-ops-interaction.png`、`ui-schema-admin-interaction.png`、`policy-admin-interaction.png`

> **状态说明（2026-12-26 09:37 更新）**：本报告正文为**缺陷修复前**的基线分析（基线副本保留为 `interaction_report_before_fix.md`、`interaction_result_before_fix.json`、`ui-schema-admin-interaction-before-fix.png`）。第 5 节第 1 项「分享 token 解析双 toast / 英文占位」缺陷的代码修复已写入 `src/views/_business/ai/shared.ts` 与 `src/service/api/ui-schema.ts`；`shared.ts` 经 ESLint `no-continue` 重构（`errorTextFromCandidate`，ESLint exit 0）后，本脚本于 **09:28 再次重跑通过**（56 步 / 执行 54 / 通过 54 / 失败 0 / 跳过 2；`interaction_result.json` 与 3 张 `*-interaction.png` 为该轮产物；三页 verdict：`knowledge-ops=pass`、`ui-schema-admin=pass`、`policy-admin=pass-with-unverified`；无效分享 token 单条中文 toast「分享链接不存在或已失效」）。§4 未验证项扩展验证于 **09:35（重构后）再次 48/48 PASS**（`UI-FIX-01`/`UI-09` 断言「恰好 1 条中文 toast」通过；`cleanup.pass=true`、残留全 0、敏感扫描 0 命中），详见同目录 `interaction_ext_report.md` 与 `interaction_ext_result.json`。

## 1. 环境

| 项 | 值 |
| --- | --- |
| 前端 | `http://localhost:9527`（`vite --mode dev`，dev 自动登录 `VITE_AUTO_LOGIN`，脚本不写死/不代填任何凭据） |
| 后端 | `http://localhost:8083`（通过前端 `/dev-api` 代理） |
| 浏览器 | Playwright + 本机 Chrome（`C:/Program Files/Google/Chrome/Application/chrome.exe`），headless，视口 1440×900，`locale=zh-CN` |
| 登录态 | 正常（无 `/login` 重定向，`needHuman=null`） |
| 模式 | 干净首屏模式（未启用任何共享模块修补） |
| 变更约束 | 未修改任何 `src/**`、`spec/**`；未提交 git；未触碰并行会话的 `src/views/audit/**`；未重启 dev server |

## 2. 方法

1. 复用 `logs/ai-ops-ui-smoke.mjs` 的约定：`page.goto(BASE + path)` 触发 dev 自动登录 → 等待 `.ai-page-title` 可见 → `networkidle` → 记录控制台错误、`pageerror`、失败请求与 `/dev-api/**` 响应（含 HTTP 状态与业务 `code/msg/success`）。
2. 每个动作前后对 API 响应做快照切片，按预期 `method + path` 匹配并等待响应体解析，断言：
   - HTTP 状态 2xx/3xx；
   - 业务成功（`code=200` 或 `success=true`），或对「故意无效输入」步骤断言「有明确界面反馈且非 5xx」；
   - 界面反馈（activeTab、弹窗标题、Popconfirm 文案、toast、`.result-box` 内容、表格渲染行数、面板标记）。
3. 只做非破坏性交互：
   - tab 切换；
   - 弹窗只打开检查后点「取消 / 关闭」（footer 按钮）；
   - Popconfirm 只点开确认框后点「取消」，不点「确认」；
   - 只读接口：`/knowledge/search`、`/knowledge/ask`、`/knowledge/injection/check`、`/ui-schema/generate`、`/ui-schema/validate`、`/ui-schema/shared/{token}`（仅合成无效 token）、`/policy/kernel/conflicts`、`/policy/kernel/decisions`、`/policy/kernel/decide`、`/policy/kernel/tokens/verify`、`/policy/kernel/rbac/check`、`/policy/kernel/rbac/mask`、`/policy/kernel/policies/{code}/{version}/test`。
4. 写库操作（新建/编辑保存/审核/发布/回滚/固定/分享/撤销分享/保存视图/创建策略/提交审批/审批/回滚激活）一律未提交，在 `steps[]` 中标注「未提交 / 未验证」；页面「保存为视图」在名称为空时验证了客户端拦截且未发起请求。
5. 脱敏：`capabilityToken` / `shareToken` / `token` / `password` / `ticket` 参数、`/ui-schema/shared/{token}` 路径、长 hex/JWT 形态统一脱敏为 `***`；产物 JSON 复扫 6 类敏感模式均 0 命中。

> 脚本适配说明（对复现者）：预览弹窗内渲染的 Schema 内容本身含一个名为「关闭」的按钮，自动化点击弹窗底部按钮需限定 `.n-modal:visible .n-card__footer`，否则会点到预览内容里的按钮。

## 3. 逐页结果

### 总计

| 页面 | 交互步骤 | 已执行 | 通过 | 失败 | 未提交/跳过 | tab 切换（生效/尝试） | 结论 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| knowledge-ops | 18 | 18 | 18 | 0 | 0 | 5 / 5 | pass |
| ui-schema-admin | 16 | 16 | 16 | 0 | 0 | 5 / 5 | pass |
| policy-admin | 22 | 20 | 20 | 0 | 2 | 12 / 12 | pass-with-unverified |
| 合计 | 56 | 54 | 54 | 0 | 2 | 22 / 22 | — |

三页均：`consoleErrors=[]`、`consoleErrorsRelevant=[]`、`pageErrors=[]`、`failedRequestsRelevant=[]`。

### 3.1 `/ai/knowledge-ops` 知识 RAG 运营（18/18 通过，pass）

首屏：标题「知识 RAG 运营」，3 个 tab（文档管理 / 检索与问答 / 缓存与注入检测），文档表格 41 条数据行（含表头共 42 行）。

| # | 步骤 | 动作 | API（method path → HTTP / 业务码） | 结果 | 备注 |
| --- | --- | --- | --- | --- | --- |
| 1-3 | tab 切换 ×3 | 检索与问答 / 缓存与注入检测 / 文档管理 | — | 通过 | 3 次 activeTab 与内容标记均生效；文档管理渲染 41 行 |
| 4 | 刷新文档列表 | 点击「刷新」 | `GET /knowledge/docs` → 200/200 | 通过 | 渲染 41 行 |
| 5 | 状态筛选：已发布 | 下拉选择「已发布 PUBLISHED」 | `GET /knowledge/docs?status=PUBLISHED` → 200/200 | 通过 | 渲染 18 行且全部为已发布 |
| 6 | 状态筛选：全部状态 | 下拉选择「全部状态」 | `GET /knowledge/docs` → 200/200 | 通过 | 恢复 41 行 |
| 7 | 新建文档弹窗（打开→取消） | 点击「新建文档」→「取消」 | 无（未提交） | 通过 | 弹窗标题「新建知识文档」，表单项 9 个 |
| 8 | 编辑文档弹窗（打开→取消） | 首行「编辑」→「取消」 | 无（未提交） | 通过 | 弹窗标题「编辑文档 #42」，表单项 6 个 |
| 9 | 回滚文档弹窗（打开→取消） | 首行「回滚」→「取消」 | 无（未提交） | 通过 | 弹窗含「目标版本」，未点「确认回滚」 |
| 10 | 审核通过 Popconfirm（展开→取消） | 点击「审核通过」→「取消」 | 无（未提交） | 通过 | 文案含「确认审核通过『性能上传-w5gov-87bd1cc9-10』？」；未调用 `POST /knowledge/docs/{id}/review` |
| 11 | 驳回 Popconfirm（展开→取消） | 点击「驳回」→「取消」 | 无（未提交） | 通过 | 未调用 `POST /knowledge/docs/{id}/review` |
| 12 | 发布 Popconfirm（展开→取消） | 点击「发布」→「取消」 | 无（未提交） | 通过 | 文案含注入检测/版本快照提示；未调用 `POST /knowledge/docs/{id}/publish` |
| 13 | tab 切换：检索与问答 | 点击 tab | — | 通过 | 第二次切入该 tab |
| 14 | 混合检索 | 输入「报销」→「检索」 | `GET /knowledge/search?query=报销&limit=5` → 200/200 | 通过 | 界面显示「命中 5 条」 |
| 15 | 知识问答（带引用） | 输入「差旅报销标准是什么」→「提问」 | `GET /knowledge/ask?query=差旅报销标准是什么` → 200/200 | 通过 | 结果框：grounded=是、引用覆盖 100%、已引用 5/5、缓存未命中 |
| 16 | tab 切换：缓存与注入检测 | 点击 tab | — | 通过 | 第二次切入该 tab |
| 17 | 刷新缓存统计 | 点击「刷新缓存统计」 | `GET /knowledge/cache/stats` → 200/200 | 通过 | 命中率/缓存条目/TTL/缓存类型面板可见（hits=0, misses=7, size=3, TTL=30, exact_query_cache） |
| 18 | 提示词注入检测 | 输入诱导文本 →「检测」 | `POST /knowledge/injection/check` → 200/200 | 通过 | 结果：已阻断、风险 HIGH、规则数 12、命中规则 `ignore_previous` |

截图 `knowledge-ops-interaction.png`：停在「缓存与注入检测」tab，展示缓存统计面板 + 注入检测结果。

### 3.2 `/ai/ui-schema-admin` UI Schema 管理与分享（16/16 通过，pass）

首屏：标题「UI Schema 管理与分享」，3 个 tab（视图列表 / 生成与校验 / 分享 token 解析），视图表格 9 条数据行（含表头共 10 行）。

| # | 步骤 | 动作 | API（method path → HTTP / 业务码） | 结果 | 备注 |
| --- | --- | --- | --- | --- | --- |
| 1-3 | tab 切换 ×3 | 生成与校验 / 分享 token 解析 / 视图列表 | — | 通过 | 3 次 activeTab 与内容标记均生效；视图列表渲染 9 行 |
| 4 | 刷新视图列表 | 点击「刷新」 | `GET /ui-schema/views` → 200/200 | 通过 | 渲染 9 行 |
| 5 | 预览弹窗（打开→关闭） | 首行「预览」→ footer「关闭」 | 无 | 通过 | 标题「预览：w5-revoke-w5uis-ecbc4cdb · v1」，预览内容由 `UiSchemaRenderer` 渲染 |
| 6 | 编辑弹窗（打开→取消） | 首行「编辑」→「取消」 | 无（未提交） | 通过 | 标题「编辑视图：…（当前 v1）」，表单项 3、输入控件 1（Schema JSON） |
| 7 | 分享弹窗（打开→关闭，不提交） | 首行「分享」→「关闭」 | 无（未提交） | 通过 | 标题「分享视图：…（v1）」，表单项 5；未调用 `POST /ui-schema/views/{id}/share` |
| 8 | 固定 Popconfirm（展开→取消） | 点击「固定」→「取消」 | 无（未提交） | 通过 | 未调用 `POST /ui-schema/views/{id}/pin` |
| 9 | 撤销分享 Popconfirm（展开→取消） | 点击「撤销分享」→「取消」 | 无（未提交） | 通过 | 未调用 `POST /ui-schema/views/{id}/revoke` |
| 10 | 工具栏「生成 / 校验」切 tab | 点击「生成 / 校验」 | 无 | 通过 | activeTab 变为「生成与校验」 |
| 11 | 生成 Schema 预览 | 输入生成意图 →「生成 Schema」 | `POST /ui-schema/generate` → 200/200 | 通过 | renderMode=template，whitelistBound=是，actionBound=是 |
| 12 | 校验 Schema | 点击「校验 Schema」 | `POST /ui-schema/validate` → 200/200 | 通过 | 结果「校验通过」，动作策略来源 `policy-kernel`，渲染预览正常 |
| 13 | 保存为视图（空名称客户端拦截） | 名称留空点击「保存为视图」 | 无（未发起请求） | 通过 | toast「请填写视图名称…」；写库路径未提交未验证 |
| 14 | tab 切换：分享 token 解析 | 点击 tab | — | 通过 | 第二次切入该 tab |
| 15 | 分享 token 解析（合成无效 token） | 填入 `uiv_000…` →「解析预览」 | `GET /ui-schema/shared/***` → 200 / 业务 code=500，msg=`[UI_SHARE_NOT_FOUND]` | 通过（拒绝路径） | 界面出现错误 toast（见第 5 节观察项）；有效 token 成功路径未验证 |
| 16 | tab 切换：生成与校验（截图态） | 点击 tab | — | 通过 | 校验结果与渲染预览状态保留 |

截图 `ui-schema-admin-interaction.png`：停在「生成与校验」tab，展示生成结果标签、渲染预览与错误提示 toast（真实分享 token 不在画面中）。

### 3.3 `/ai/policy-admin` 策略内核与权限治理（20/20 通过 + 2 项写库跳过，pass-with-unverified）

首屏：标题「策略内核与权限治理」，6 个 tab（策略管理 / 冲突检测 / 决策日志 / 决策模拟 / 能力令牌验证 / RBAC 与脱敏），创建草稿表单 5 个表单项。

| # | 步骤 | 动作 | API（method path → HTTP / 业务码） | 结果 | 备注 |
| --- | --- | --- | --- | --- | --- |
| 1-6 | tab 切换 ×6 | 冲突检测 / 决策日志 / 决策模拟 / 能力令牌验证 / RBAC 与脱敏 / 策略管理 | — | 通过 | 6 次 activeTab 与内容标记均生效 |
| 7 | 创建策略草稿（写库） | **未点击**，仅确认「创建草稿」按钮存在 | 无（未提交） | 跳过（未验证） | 会调用 `POST /policy/kernel/policies` 写库，按约束未提交 |
| 8 | 提交审批 / 审批 / 回滚激活（写库） | **未点击**，仅确认按钮存在 | 无（未提交） | 跳过（未验证） | submit / approve / rollback 均写库改状态，按约束未提交 |
| 9 | tab 切换：冲突检测 | 点击 tab | — | 通过 | 第二次切入 |
| 10 | 刷新冲突检测 | 点击「刷新」 | `GET /policy/kernel/conflicts` → 200/200 | 通过 | 渲染行数（含空态行）=8 |
| 11 | tab 切换：决策日志 | 点击 tab | — | 通过 | 第二次切入 |
| 12 | 按 action 过滤查询决策日志 | 输入 `knowledge.search` →「查询」 | `GET /policy/kernel/decisions?action=knowledge.search` → 200/200 | 通过 | 渲染行数（含空态行）=46 |
| 13 | 刷新决策日志 | 点击「刷新」 | `GET /policy/kernel/decisions?action=knowledge.search` → 200/200 | 通过 | 保持过滤条件 |
| 14 | tab 切换：决策模拟 | 点击 tab | — | 通过 | 第二次切入 |
| 15 | 决策模拟执行 | 默认 `action=knowledge.search`、`facts={}` →「执行决策」 | `POST /policy/kernel/decide` → 200/200 | 通过 | 结果 ALLOW（原因 `legacy_rbac_allow`，命中策略 `legacy.rbac@1.0.0`），签发能力令牌（值未记录） |
| 16 | 填入决策令牌并验证 | 点击「填入令牌验证」自动切到能力令牌验证 tab →「验证令牌」 | `POST /policy/kernel/tokens/verify` → 200/200 | 通过 | 结果「令牌有效」，reason=ok，action=knowledge.search |
| 17 | tab 切换：RBAC 与脱敏 | 点击 tab | — | 通过 | 第二次切入 |
| 18 | RBAC 兼容检查 | 默认 `permission=system:config:list`、`resource={}` →「检查权限」 | `POST /policy/kernel/rbac/check` → 200/200 | 通过 | 结果：允许、dataScope=ALL、deptId=103、角色 superadmin、前端隐藏不作为安全边界=是 |
| 19 | 字段脱敏预览 | 默认字段 `phone,email,salary` →「预览脱敏」 | `POST /policy/kernel/rbac/mask` → 200/200 | 通过 | 当前账号为超级管理员：未触发脱敏，字段显示 `<authorized>`（与页面提示一致） |
| 20 | tab 切换：策略管理 | 点击 tab | — | 通过 | 第三次切入 |
| 21 | 条件试算弹窗（打开→执行试算→关闭） | 输入真实候选 `live.allow.164893b3c0` / `1.0.0` →「测试」→「执行试算」→「关闭」 | `POST /policy/kernel/policies/live.allow.164893b3c0/1.0.0/test` → 200/200 | 通过 | 弹窗标题「条件试算：live.allow.164893b3c0@1.0.0」；默认 facts `{"tenantId":1}` 输出 matched=否、effect=ALLOW、decision=NO_MATCH；该接口不写决策日志。code@version 取自决策/冲突列表中的真实候选 |
| 22 | tab 切换：RBAC 与脱敏（截图态） | 点击 tab | — | 通过 | RBAC 与脱敏结果状态保留 |

截图 `policy-admin-interaction.png`：停在「RBAC 与脱敏」tab，展示 RBAC 检查结果与脱敏预览结果（不含令牌）。

> 说明：`POST /policy/kernel/decide` 按任务约定作为「决策模拟」只读测试执行，但后端该接口本身会写入一条决策日志（本次 decisionId=5709）并签发 5 分钟能力令牌，属接口固有行为；令牌值未写入产物。

## 4. 未覆盖 / 未验证项

1. **写库操作（按要求未提交，全部未验证成功路径）**：
   - knowledge-ops：新建文档保存（`POST /knowledge/docs`）、编辑保存（`PUT /knowledge/docs/{id}`）、审核通过/驳回（`POST /knowledge/docs/{id}/review`）、发布（`POST /knowledge/docs/{id}/publish`）、回滚确认（`POST /knowledge/docs/{id}/rollback`）。仅验证了弹窗/Popconfirm 打开与取消、无接口调用。
   - ui-schema-admin：保存视图（`POST /ui-schema/views`，仅验证空名称客户端拦截）、编辑保存（`PUT /ui-schema/views/{id}`）、固定（`POST /ui-schema/views/{id}/pin`）、创建分享（`POST /ui-schema/views/{id}/share`）、撤销分享（`POST /ui-schema/views/{id}/revoke`）。仅验证打开后取消/关闭、无接口调用。
   - policy-admin：创建策略草稿（`POST /policy/kernel/policies`）、提交审批（`.../submit`）、审批（`.../approve`，含双人审批与不能自审校验）、回滚激活（`.../rollback`）。仅确认按钮存在，未点击。
2. **ui-schema-admin**：分享 token 解析仅验证了合成无效 token 的拒绝路径（`UI_SHARE_NOT_FOUND`）；**有效且未过期的分享 token 成功解析路径未验证**（需先创建分享写库，按要求避免）。
3. **policy-admin**：
   - 条件试算仅覆盖 `matched=false / NO_MATCH` 分支（默认 facts 不满足条件）；`matched=true` 分支未覆盖。
   - 决策模拟仅覆盖 ALLOW 路径（命中 legacy RBAC 回退并签发令牌）；DENY 路径未覆盖。
   - 能力令牌验证仅覆盖有效令牌（决策返回的令牌）；无效/过期令牌、resourceId 作用域不一致分支未覆盖。
   - 脱敏预览在当前 superadmin 账号下为「未触发脱敏」；非超级管理员的实际脱敏值未覆盖。
   - 审批/回滚相关的状态流转、自审拦截等写库路径未覆盖。
4. **knowledge-ops**：检索/问答仅用单一关键词与问题验证；未覆盖 TopK 调整、缓存命中分支（本次缓存未命中）、空输入校验提示。

## 5. 发现的缺陷与观察项

本次在 3 个页面已覆盖的非破坏性交互路径中，**未发现功能性缺陷**（请求均 HTTP 200 + 业务 code 200，界面反馈正确，无 pageerror、无相关 console error、无相关 failed request）。以下为记录项：

1. **【体验/轻度】ui-schema-admin：分享 token 解析失败时错误文案直接透出后端原始英文信息**
   - 现象：在「分享 token 解析」填入无效 token 点击「解析预览」后，页面弹出两条红色 toast：`[UI_SHARE_NOT_FOUND]` 与 `the backend request error`（见截图 `ui-schema-admin-interaction.png` 顶部）。
   - 对应接口：`GET /dev-api/ui-schema/shared/***` 返回 HTTP 200，业务 `code=500, msg="[UI_SHARE_NOT_FOUND] the backend request error"`；前端 `onResolveShared` 的 `catch` 通过 `errText(e)` 原样提示。
   - 影响：功能上已正确拒绝并给出反馈，但运营人员看到英文「the backend request error」难以理解；建议后续由页面/服务层将 `UI_SHARE_NOT_FOUND` 映射为中文业务提示（如「分享链接不存在或已失效」）。按要求本次未修改任何 `src` 代码。
2. **【观察/非代码缺陷】knowledge-ops：问答返回正文含大量重复「制」字符**
   - 现象：提问「差旅报销标准是什么」返回 grounded=是、引用覆盖 100%，但答案正文尾部为 `…并履行审批流程。制制制制…`，疑为测试造数内容。
   - 影响：仅数据内容观感问题，接口与页面渲染正常。
3. **【观察/UX】ui-schema-admin：预览弹窗内有两个「关闭」按钮**
   - 现象：预览弹窗底部有「关闭」按钮；被预览的 Schema 内容自身也渲染出一个名为「关闭」的按钮（来自视图 `w5-revoke-w5uis-ecbc4cdb` 的 schema 数据）。点击内容区按钮只触发 `onRendererAction` 提示（none 未绑定可执行动作），不会关闭弹窗。
   - 说明：符合「管理页预览不执行真实动作」的设计；仅记录供预览数据/运营文案参考，自动化点击弹窗底部按钮需限定 `.n-card__footer`。
4. **【说明】policy-admin：决策模拟会写入决策日志并签发令牌**
   - `POST /policy/kernel/decide` 在返回结果的同时写入一条决策日志并签发 5 分钟能力令牌（页面说明已注明）。本次运行新增一条 decisionId=5709 的记录，属该接口固有行为，非缺陷；令牌值未记录。
5. **环境噪声（非页面缺陷）**：导航期间存在外壳请求 `POST /dev-api/auth/refresh/establish`、`GET /dev-api/fe/im/transport/sse/connect?ticket=***` 的 `net::ERR_ABORTED`，已归入 `failedRequests` 并在 `failedRequestsRelevant` 中排除；本次运行三页均未出现 429/Too Many Requests 控制台报错。

## 6. 复现方式

```powershell
# 前置：后端 8083、前端 dev server 9527（vite --mode dev 自动登录）保持运行；不要设置 PATCH_SHARED_MODULES
cd D:\dev\ddsoft-oa-web
node logs\ai-ops-ui-interaction.mjs
```

产物固定写到 `D:\dev\ddsoft-oa-service\evidence\W0-GATE\ai-ops-ui\interaction\`（仅该子目录，未新建 evidence 顶层目录）：
- `interaction_result.json`
- `knowledge-ops-interaction.png`
- `ui-schema-admin-interaction.png`
- `policy-admin-interaction.png`
- `interaction_report.md`（本文件）

若运行中出现 `/login` 重定向，脚本会停止并在结果 JSON 写入 `needHuman`（不代填凭据），需人工登录后重跑。
