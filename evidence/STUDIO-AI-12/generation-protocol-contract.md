# STUDIO-AI-12 契约说明：数据、事件与交互生成（Generation Protocol + Managed DataSource Proxy）

- 任务：STUDIO-AI-12（WP1 生成协议扩展 + WP2 后端受管 DataSource 代理与四件套契约）
- 日期：2026-12-27
- 实施：STUDIO-AI-12 backend worker（chenweihua）
- 消费方：FE-08（前端数据/事件绑定与交互实现），本任务不含前端实现
- 唯一真源：
  - `spec/studio/generation-protocol/data-events-v1.json`（protocol `studio.generation.data-events/v1`）
  - `spec/studio/generation-protocol/data-events.schema.json`
  - Java 常量：`org.flowengine.studio.application.ai.generation.GenerationProtocolActions`（契约测试逐项按顺序校验一致）
  - 编译目标：`spec/studio/ui-document-v2.schema.json`（只读，未修改，sha256 `2C4D5810…C0CED`）

---

## 1. 生成协议扩展（WP1）

协议在既有生成输出（单页 `nodes` / 多页 `pages + 导航 events`）之上扩展六类字段：
`dataSources`、`variables`、`fieldValidation`、`events`、`condition`、`repeat`。
解析、校验、修复、草稿、编译整条链路贯通；**所有违规以结构化错误拒绝并进入修复轮，绝不静默剥离**。

### 1.1 产出形状

单页 payload：
```json
{
  "nodes": [ { "id": "n1", "type": "input", "fieldValidation": {...}, "condition": {...}, "repeat": {...}, "events": [...] } ],
  "dataSources": [ {...} ],
  "variables": [ {...} ],
  "events": [ { "id": "e1", "trigger": "pageLoad", "actions": [...] } ]
}
```
多页 payload：
```json
{
  "pages": [
    { "key": "list", "name": "列表", "role": "list", "nodes": [...],
      "dataSources": [...], "variables": [...], "events": [...] }
  ],
  "events": [ { "from": "list", "nodeId": "n1", "trigger": "click", "to": "detail" } ]
}
```
说明：多页根 `events` 保持 AI-09 既有的导航事件形状（`ParsedEvent`）；页面级 studioEvent 写在每个 page 的 `events` 中。

### 1.2 dataSources（页面数据源，上限 20）

| 字段 | 说明 |
|---|---|
| `id` | 必填，页面内唯一，≤64 字符 |
| `name` | 必填，≤64 字符 |
| `type` | `static` / `mock` / `action` |
| `staticData` | `type=static` 必填 |
| `mock` | `type=mock` 必填 |
| `actionCode` | `type=action` 必填，且必须属于白名单 `readOnly`（16 个） |
| `args` | 可选，标量值对象（string/number/boolean） |
| `auto` | 可选 boolean（是否自动加载） |

- 允许键白名单：`id, name, type, staticData, mock, actionCode, args, auto`。
- **禁用键**：`url, headers, body, endpoint, method, baseUrl`（一律拒绝，`DATA_SOURCE_URL_FORBIDDEN` / `DATA_SOURCE_FIELD_FORBIDDEN`）。
- `type=action` 只允许只读白名单 Action；写操作只能通过事件 `submitForm` 绑定 `controlledWrite`。

### 1.3 variables（页面变量，上限 50，对齐 UI Document v2 `variableDef`）

- 键：`id, name, type, scope, defaultValue`（全部必填）。
- `type`：`text | number | boolean | color`；`scope`：`global | page | local`。
- `defaultValue` 类型必须与 `type` 匹配（text/color → string，number → number，boolean → boolean），否则 `VARIABLE_DEFAULT_TYPE_MISMATCH`。
- `id` 唯一；`name` 同 scope 内唯一，≤64 字符。

### 1.4 fieldValidation（节点校验规则，对齐前端 `props.validation`）

- 来源：节点 `fieldValidation` 或 `props.validation`；编译后统一落入 `nodes[].props.validation`。
- 允许键：`required`（boolean）、`rules`（枚举数组）、`pattern`（合法正则字符串 ≤512）、`min`/`max`（有限数值且 `min <= max`）、`message`（≤500 字符）。
- `rules` 枚举：`email, phone, number, url, regex, length`。
- 规则实现：`FieldValidationRules`（`flowengine-studio-application/.../ai/validation/FieldValidationRules.java`），AI-11 的 `StudioAiOutputValidator` 复用同一套规则（`PROP_NAME = "validation"` 为保留 prop，归一化时保留）。
- 错误码：`FIELD_VALIDATION_INVALID`。

### 1.5 condition / repeat（节点渲染条件与循环）

- `condition`（UI Document v2 `renderCondition`）：`{ "expression": "...", "fallback": "hide|placeholder|remove" }`，两键必填；嵌套深度上限 4 → `CONDITION_DEPTH_EXCEEDED`，形状非法 → `CONDITION_INVALID`。
- `repeat`（UI Document v2 `repeatConfig`）：`{ "source": "...", "itemName": "...", "indexName": "...", "limit": 1..1000 }`，前三键必填；非法 → `REPEAT_INVALID`。

### 1.6 events（事件与交互）

- 上限 100 个事件，单事件动作上限 20，动作嵌套深度上限 4。
- studioEvent 允许键：`id, trigger, triggerParam, actions, enabled`。
- eventAction 允许键：`id, type, targetId, newWindow, mode, params, variable, conditions, eventName, eventParams, transition, delayMs`。
- **禁用键**：`url`（`EVENT_URL_FORBIDDEN`）；**禁用动作**：`openUrl`（不在 actionType 枚举 → `EVENT_ACTION_FORBIDDEN`）。
- 触发：`triggerEnum` 36 项，与 `ui-document-v2.schema.json` `$defs.trigger.enum` 逐项一致；页面级事件仅允许 `pageTriggers`（`pageLoad, pageShow, pageReady, pageHide, pageUnload`），节点级事件不允许 `pageTriggers`。
- 动作类型（17 项，全部落入 schema `$defs.actionType.enum`，不含 `openUrl`）：
  `navigate, back, openDrawer, openOverlay, closeOverlay, toast, validateForm, submitForm, fetchData, setVariable, conditional, wait, showHide, focus, refreshComponent, scrollTo, setText`。
- 关键绑定规则：
  - `navigate` 必须提供 `targetId`（页面 key 或路由）。
  - `openDrawer / openOverlay / validateForm` 等带目标动作必须引用已存在节点（`EVENT_TARGET_INVALID`）。
  - `fetchData` 的 `targetId` 必须是已声明 dataSource id（`DANGLING_DATASOURCE_REF`）。
  - `setVariable` 的 `variable` 必须是已声明变量 id（`DANGLING_VARIABLE_REF`）。
  - `submitForm`：必须提供 `params.action` 且属于 `controlledWrite`（否则 `ACTION_NOT_ALLOWED`）；**编译时强制写入 `params.requiresConfirmation = "true"`**；若显式声明 `requiresConfirmation=false`（非 true）→ `HITL_REQUIRED` 拒绝。
  - 事件 id 在页面内（页面级 + 节点级）全局唯一（`DUPLICATE_EVENT_ID`）。
- 交互示例（协议层）：
  - click → navigate：`{ "type": "navigate", "targetId": "detail" }`
  - click → openDrawer：`{ "type": "openDrawer", "targetId": "<已存在节点 id>" }`
  - click → toast：`{ "type": "toast", "params": { "message": "已保存" } }`
  - submit → validateForm → submitForm：`[{ "type": "validateForm", "targetId": "<表单节点>" }, { "type": "submitForm", "params": { "action": "studio.page.patch", "requiresConfirmation": "true" } }]`
  - pageLoad → fetchData：`{ "id": "e1", "trigger": "pageLoad", "actions": [{ "type": "fetchData", "targetId": "<dataSource id>" }] }`

### 1.7 白名单 Action（唯一来源：`data-events-v1.json` actionWhitelist）

只读（16，仅用于 `dataSources[].type=action`）：

```
studio.page.list, studio.page.detail, studio.project.list, studio.project.detail,
studio.component.list, studio.component.detail, studio.template.list, studio.asset.list,
studio.variable.list, studio.event.list, studio.version.list, studio.release.list,
studio.release.detail, studio.canvas.list, studio.comment.list, studio.view.get
```

受治理写（7，仅用于事件 `submitForm`，HITL 默认 `requiresConfirmation=true`）：

```
studio.page.patch, studio.page.update, studio.page.create, studio.event.save,
studio.variable.save, studio.project.update, studio.release.create
```

契约测试 `GenerationDataEventsContractTest` 逐个核对：16 个只读均为 `QUERY/L0/requires_confirmation=false`，7 个写均为 `COMMAND/L2/requires_confirmation=true`，且均存在于 `spec/actions`、input/output schema 可解析、顶层 `type=object`。

### 1.8 编译映射（协议 → UI Document v2，受 schema 只读约束）

| 协议输入 | 编译产物 |
|---|---|
| `dataSources[].type=static` + `staticData` | `{ id, name, type: "static", staticData }`（+ 可选 `auto`） |
| `dataSources[].type=mock` + `mock` | `{ id, name, type: "static", mock }`（+ 可选 `auto`） |
| `dataSources[].type=action` + `actionCode/args` | `{ id, name, type: "http", method: "GET", params: { action: "<actionCode>", args: "<JSON 字符串>" } }`（**不写 url/headers**） |
| `fieldValidation` / `props.validation` | `nodes[].props.validation` |
| `condition` | `nodes[].condition`（renderCondition） |
| `repeat` | `nodes[].repeat`（repeatConfig） |
| 节点 `events` | `nodes[].events`（studioEvent[]） |
| 页面 `events` | 文档根 `events`（studioEvent[]） |

- schema 的 `dataSource.type` 仅 `static|http`；因此 mock 编译为 `static+mock`，action 编译为 `http+params.action`，不发明新 schema 字段，也禁止浏览器直连外部 URL。
- 严格适配器 `StrictGenerationValidatorAdapter.compileAndValidate(nodes, payload)` 顺序：
  `GenerationProtocolValidator.compile` → 构建 v1 文档 → `StudioAiOutputValidator.validate`（AI-11）→ 剥离保留 prop `validation` 后走 Catalog 归一化 → `GeneratedPageData.fromCompiledDocument` 重新注入节点 extras → `UiDocumentMapper.compile` → `UiDocumentValidator.validate`（v2 schema）。
- 兼容旧路径：无协议数据时仍走既有 `compileAndValidate(List)`，旧测试零破坏。

### 1.9 校验错误码表（协议校验器）

| 错误码 | 触发条件 |
|---|---|
| `UNSAFE_CONTENT` | 解析阶段扫描到脚本注入（`<script>`、`javascript:`、事件属性等） |
| `SCRIPT_INJECTION` | 绕过解析器直达严格适配器时的安全扫描命中 |
| `ACTION_NOT_ALLOWED` | 未知 Action、写 Action 用于 dataSource、只读 Action 用于 submitForm |
| `DATA_SOURCE_URL_FORBIDDEN` | 数据源出现 `url` 值或外链 URL |
| `DATA_SOURCE_FIELD_FORBIDDEN` | 数据源出现禁用键（headers/body/endpoint/method/baseUrl） |
| `DATA_SOURCE_TYPE_INVALID` / `DATA_SOURCE_INVALID` | type 不在 static/mock/action / 数据源形状非法（缺 id/name 等） |
| `DATA_SOURCE_ARGS_INVALID` | args 含非标量值 |
| `DUPLICATE_DATASOURCE_ID` | 数据源 id 重复 |
| `TOO_MANY_DATASOURCES` / `TOO_MANY_VARIABLES` / `TOO_MANY_EVENTS` | 超过上限（20/50/100） |
| `VARIABLE_INVALID` / `VARIABLE_DEFAULT_TYPE_MISMATCH` | 变量形状非法 / defaultValue 与 type 不匹配 |
| `DUPLICATE_VARIABLE_ID` / `DUPLICATE_VARIABLE_NAME` | 变量 id 重复 / 同 scope name 重复 |
| `FIELD_VALIDATION_INVALID` | fieldValidation/props.validation 任何规则违规 |
| `CONDITION_INVALID` / `CONDITION_DEPTH_EXCEEDED` | condition 形状非法 / 嵌套过深 |
| `REPEAT_INVALID` | repeat 缺少必填键或 limit 越界 |
| `EVENT_INVALID` | studioEvent 形状非法（缺 id/trigger/actions 等） |
| `EVENT_TRIGGER_INVALID` | trigger 不在 triggerEnum，或页面/节点级 trigger 错位 |
| `EVENT_ACTION_INVALID` / `EVENT_ACTION_FORBIDDEN` | 动作形状非法 / 动作类型不在枚举（含 openUrl） |
| `EVENT_URL_FORBIDDEN` | 事件动作出现 `url` 字段 |
| `EVENT_TARGET_INVALID` | 目标节点/页面不存在 |
| `DANGLING_DATASOURCE_REF` / `DANGLING_VARIABLE_REF` | fetchData/setVariable 引用未声明的数据源/变量 |
| `DUPLICATE_EVENT_ID` | 事件 id 重复 |
| `HITL_REQUIRED` | submitForm 显式把 `requiresConfirmation` 设为非 true |

### 1.10 编排链路（解析 → 校验 → 修复 → 草稿）

- `GenerationOutputParser`：解析单页/多页 payload，提取协议字段到 `GenerationProtocolPayload`；对协议字段同样执行 `UNSAFE_CONTENT` 扫描。
- `StudioAiGenerationApplicationService`：`ValidatedPage` 携带编译后的 `GeneratedPageData`；任何协议错误作为结构化 `GenerationValidationIssue` 进入既有修复轮（`MAX_REPAIR_ROUNDS`），修复耗尽返回 `FAILED / VALIDATION_FAILED` 且不创建草稿。
- `StudioAiDraftApplicationService`：新增 `createDraftWithProtocol`（8 参）与 `createTargetDraftWithProtocol`（15 参）；草稿 `previewJson` 完整保留 `dataSources / variables / events` 及画布节点 `props.validation / condition / repeat / events`。
- **apply 阶段运行期持久化（R1 补齐）**：`applyOwned` 与 `applyNewTarget` 同一 `@Transactional(rollbackFor = Exception.class)` 事务内完成：
  - PAGE_PATCH：`patchOwned` 合并节点后，若草稿预览含页面级 `dataSources`，经既有 `StudioPageApplicationService.updateOwned` 把生成的数据源按 `id` 合并进页面 content 顶层 `dataSources`（保留既有项与其它顶层字段、同 id 以生成项覆盖；`StudioPageContentSanitizer.stripRuntimeEvents` 只剥离 `events/variables`，保留 `dataSources`）。仅存在生成数据源时追加这一次写；旧草稿（无协议字段）仍为单次 `patchOwned` 与 `revision+1`。
  - NEW_PAGE / NEW_PROJECT：`applyPreviewPages` 逐页把 `dataSources` 写入 content（既有行为），拿到 `pageId` 后把该页事件与变量写入运行期表；导航事件仍走既有 `saveNavigationEvents`。
  - 页面级 + 节点级 `events` → `studio_event`，映射器 `GeneratedRuntimeDataMapper` 复用 `UiDocumentDomainMapper` 口径：页面事件 `scope=page, nodeId=""`、节点事件 `scope=component, nodeId=节点 id`；`actions` 序列化为 JSON 文本；`enabled` boolean → `'1'/'0'`；`triggerParam` 文本化；`sortNo` 按「页面事件在前、节点事件在后」顺序。经 `StudioEventApplicationService.batchSaveOwned` 仅新增行。
  - `variables` → `studio_variable`：`scope global→global`、`page/local→page`（与 `UiDocumentDomainMapper` 同口径）；`value` 取 `defaultValue` 文本（boolean 写 `'true'/'false'`、数值按 JS 数字文本）；`valueType` 取变量 `type`。经 `StudioVariableApplicationService.batchSaveOwned` 仅新增行。
  - 空数组/缺字段时 no-op 不调用对应服务；apply 返回体保留既有键并补充 `appliedDataSources / appliedEvents / appliedVariables` 计数（NEW_* 为各页合计）。
  - 仍有限制：apply 追加写入的 `studio_event` / `studio_variable` 行不删除既有行（重复 apply 会追加新行）；`rollbackOwned` 仅恢复页面版本快照，不回删 apply 写入的事件/变量行（见 §6）。

---

## 2. 受管 DataSource 代理（WP2）

预览与发布时的取数统一经后端；**拒绝从任意外部 URL 直接取数**。

### 2.1 调用链路

```
FE-08 / 任意 Studio 端
  └─ POST /studio/data-source/proxy（@SaCheckLogin）
       └─ StudioDataSourceProxyController（仅转发，无业务判断）
            └─ StudioWriteActionPort.invoke("studio.data.source.resolve", args, requestKey, confirmCode)
                 └─ Action 网关（契约 / Policy / 风险 / 幂等 / 审计 / Outbox）
                      └─ StudioDataSourceActionExtension.execute(...)   [flowengine-server]
                           └─ StudioDataSourceProxyApplicationService.resolveOwned(tenantId, userId, admin, pageId, dataSourceId, argsJson, confirmCode, requestKey)
                                ├─ 按显式身份加载页面文档（StudioGenerationPagePort.loadPage）
                                ├─ 定位 dataSources[].id
                                ├─ type=static/mock → 直接返回文档数据（不发网络请求）
                                ├─ type=http（编译后 action）/ type=action（协议原始形状）
                                │     ├─ 白名单校验（GenerationProtocolActions.isProxyAllowedAction）
                                │     └─ GatewayStudioDataSourceActionInvoker → ActionGatewayActionPort.invoke(actionCode, null, payload, key, "studio-data-proxy", false, confirm, false)
                                │           └─ 业务 Action 网关（HITL / 审批 / Schema / 审计照常生效）
                                └─ 其它 → 拒绝
```

### 2.2 请求

`POST /studio/data-source/proxy`（需登录）

| 字段 | 位置 | 必填 | 说明 |
|---|---|---|---|
| `pageId` | body | 是 | 页面 id（Long 字符串形式） |
| `dataSourceId` | body | 是 | 页面文档 `dataSources[].id` |
| `args` | body | 否 | 调用附加参数，JSON 对象字符串；覆盖数据源预置 args |
| `confirmCode` | body 或 header `X-Confirm-Code` / query `confirmCode` | 否 | 受治理写 Action 的 HITL 确认码（body 优先） |
| `requestKey` | body 或 header `X-Request-Key` / query `requestKey` | 否 | 幂等键（body 优先）；缺省由服务生成 `studio-ds:<userId>:<uuid>` |

### 2.3 响应

成功（`R.ok(...)`）时 `data` 为应用层返回对象：

- static/mock：
```json
{ "dataSourceId": "ds1", "type": "static", "kind": "static|mock", "status": "OK", "data": <文档定义数据> }
```
- action（只读或受治理写）：
```json
{ "dataSourceId": "ds2", "type": "action", "kind": "action", "actionCode": "studio.page.list",
  "status": "SUCCESS", "invocationId": "...", "data": <Action 网关 result> }
```
未确认（HITL）时，Action 网关回执为 `PENDING_CONFIRMATION`：服务端**不伪造数据**，透传 `hitlId / confirmCode / message`；因 `StudioRestActionSupport.isSuccess` 仅认 `SUCCESS`，Controller 返回 `R.fail(msg)`，`msg` 含 `hitlId`，`data` 保留完整回执（含 `hitlId/confirmCode`）供前端走确认流程后携 `confirmCode` 重放。失败（`FAILED`/拒绝）同理 `R.fail`，`data` 为回执。
> 注意：外层网关 `studio.data.source.resolve` 本身是 `QUERY / L0 / requires_confirmation=false`，因此代理入口不会拦截；真正的 HITL 由内层业务 Action 的契约与 Policy 强制，`confirmCode` 透传给内层网关。

### 2.4 拒绝条件与错误码

| 场景 | 行为 |
|---|---|
| 数据源含非空 `url` | `ServiceException("[DATASOURCE_FETCH_FORBIDDEN] 数据源禁止直连外部 URL: <id>")` |
| `type=http` 但缺 `params.action` | `ServiceException("[DATASOURCE_FETCH_FORBIDDEN] 数据源缺少受管 Action 绑定…")` |
| `params.action` 不在白名单 | `ServiceException("[DATASOURCE_ACTION_FORBIDDEN] 数据源 Action 不在白名单内: <action>")` |
| type 非 static/mock/action/http | `ServiceException("不支持的数据源类型: <type>（仅允许 static/mock/action）")` |
| 页面不存在/无权访问 | `ServiceException("页面不存在或无权访问")` |
| dataSourceId 未在页面文档声明 | `ServiceException("数据源不存在或未在页面文档中声明: <id>")` |
| `args` 非合法 JSON 对象字符串 | `ServiceException("数据源 args 不是合法 JSON 对象")` |
| Action 网关无返回 | 返回 `{status:"FAILED", message:"Action 网关无返回结果"}` |
| 缺 pageId/dataSourceId/空请求体（Controller） | `IllegalArgumentException`，不触发网关联调用 |

### 2.5 四件套 + ontology 契约文件

- `spec/ontology/StudioDataSource.json`（对象本体：页面数据源）
- `spec/actions/studio.data.source.resolve.json`（`QUERY / L0 / requires_confirmation=false / permissions: studio:template:list`，endpoint `POST /studio/data-source/proxy`）
- `spec/policies/studio.data.source.resolve.json`
- `spec/schema/action/studio.data.source.resolve.input.json`
- `spec/schema/action/studio.data.source.resolve.output.json`

未修改 `spec/features/registry.json` 与 `v2.json`（避免与并行 worker 冲突及破坏既有契约测试）。

---

## 3. FE-08 消费说明

1. **草稿预览**：`StudioAiDraft` 的 `previewJson` 中读取页面级 `dataSources / variables / events` 与节点级 `props.validation / condition / repeat / events`（与 UI Document v2 形状一致）。
2. **取数**：页面渲染/发布后统一 `POST /studio/data-source/proxy`，body `{pageId, dataSourceId, args?}`；仅 `status=OK`/`SUCCESS` 时把 `data` 渲染到绑定字段。
3. **写操作（submitForm）**：读到 `props/params.requiresConfirmation === "true"` 与 `action` 后调对应 Studio 既有 REST 写接口；若返回 `R.fail` 且 `data.status === "PENDING_CONFIRMATION"`，用 `data.hitlId / data.confirmCode` 走确认 UI，确认后携 `X-Confirm-Code`（或 body `confirmCode`）重放。
4. **事件执行**：`events[].trigger` 触发后按序执行 `actions[]`；`validateForm` 失败时中止后续动作；`fetchData` 的 `targetId` 即 `dataSourceId`。
5. **禁止**：前端不得把 `dataSources[].params` 拼成外部 URL 直接 `fetch`；`type=http` 的 `params.action` 只能经代理接口执行。

---

## 4. 验证记录

| 项 | 命令/范围 | 结果 | 日志 |
|---|---|---|---|
| spec_lint | `py scripts/ai-native/spec_lint.py` | EXIT=0 `[spec-lint] PASS`（objects=112 actions=363 events=159 policies=283 agents=3 ui=55 features=56；仅既有 N-* WARN） | `spec-lint.log` |
| 四模块编译 | `mvn -o -f pom.xml -pl flowengine-studio-domain,flowengine-studio-infrastructure,flowengine-studio-application,flowengine-studio-api -DskipTests compile` | EXIT=0 | `mvn-compile5.log` |
| 定向测试（8 个新测试类） | `-Dtest=GenerationProtocolValidatorTest,GenerationDataEventsContractTest,StrictGenerationValidatorProtocolTest,GenerationProtocolOrchestrationTest,StudioDataSourceProxyApplicationServiceTest,GatewayStudioDataSourceActionInvokerTest,StudioAiDraftProtocolTest,StudioDataSourceProxyControllerTest test` | EXIT=0；application 37 + api 5 = 42 tests，0 failures/errors/skipped | `mvn-targeted-tests.log` |
| 四模块全量测试（原始） | 同上去掉 `-Dtest` | domain 43/43、infrastructure 103/103 通过；application 522 中 5 个失败/错误全部位于并发 AI-22 的 `ai.url.UrlCaptureNodeIntegrationTest`（URL 抓取集成测试）；api 因应用模块失败被跳过 | `mvn-four-modules-tests.log` |
| 四模块全量测试（排除并发失败类） | 同上加 `-Dtest=!UrlCaptureNodeIntegrationTest` | domain 43/43、infrastructure 103/103、application 513/513 通过；api 70 个用例中仅并发 AI-22 的 `StudioAiUrlControllerTest.configExposesPolicyLimitsAndNoticeWithoutInternalHosts` 1 个失败（`allowedSchemes[0]` 断言），本任务 `StudioDataSourceProxyControllerTest` 5/5 通过 | `mvn-four-modules-tests-excl-url.log` |
| server 编译（含 Action 扩展） | `mvn -o -f pom.xml -pl flowengine-server -am -DskipTests compile` | 首次尝试因并发全量测试重建 `flowengine-studio-domain/target/classes` 导致既有文件找不到 domain 包而失败（非本任务代码报错）；重跑 BUILD SUCCESS（152/152，`StudioDataSourceActionExtension.class` 4518 bytes 已生成） | `mvn-server-compile2.log` |
| **R1 定向测试（13 类 85 用例）** | `-Dtest=StudioAiApplyPersistenceTest,StudioAiTargetDraftApplicationServiceTest,StudioAiDraftApplicationServiceTest,StudioAiDraftProtocolTest,GenerationProtocolValidatorTest,GenerationDataEventsContractTest,StrictGenerationValidatorProtocolTest,GenerationProtocolOrchestrationTest,StudioDataSourceProxyApplicationServiceTest,GatewayStudioDataSourceActionInvokerTest,StudioDataSourceProxyControllerTest,StudioAiCatalogIntegrationTest,StudioS6PerformanceFaultTest test` | EXIT=0；application 80 + api 5 = 85，0 failures/errors/skipped，BUILD SUCCESS | `r1-targeted-tests.log` |
| **R1 四模块全量测试** | 同上去掉 `-Dtest` | attempt1 因并发 worker 重建 target/classes 出现 36 个无关 NoClassDefFoundError/Mockito 初始化错误（本任务测试全绿，`r1-four-modules-tests-attempt1-race.log`）；attempt2（`r1-four-modules-tests.log`）：domain 43/43、infrastructure 103/103、application **531/531** 全绿，api 69/70，唯一失败为既有 `StudioAiGenerationControllerTest.runStreamsV2SseFramesAndReleasesAdmission`（performSse 半帧竞态，非本任务文件/改动）；隔离重跑该类 7/7 通过（`r1-api-generation-controller-rerun.log`），api 模块全量重跑 70/70 通过（`r1-api-module-tests-rerun.log`） | `r1-four-modules-tests*.log`、`r1-api-*-rerun.log` |
| **R1 spec_lint** | `py scripts/ai-native/spec_lint.py` | EXIT=0 `[spec-lint] PASS`（objects=112 actions=366 events=159 policies=286 agents=3 ui=55 features=56） | `r1-spec-lint.log` |

新增测试类（全部 `@Tag("local")`，不使用真实 LLM）：

- `ai/generation/GenerationProtocolValidatorTest`（8）：六类字段编译、mock→static+mock、action→http GET params.action、未知/写 Action 拒绝、外链 URL/headers/未知字段/http 类型拒绝、非法事件类型/url/trigger/悬空引用拒绝、submitForm 仅 controlledWrite 且强制 HITL（false→`HITL_REQUIRED`）、非法 fieldValidation/condition/repeat/variables、重复 id、解析器 `UNSAFE_CONTENT` 与 payload 提取。
- `ai/generation/GenerationDataEventsContractTest`（4）：`data-events-v1.json` ↔ `GenerationProtocolActions` 逐项按顺序一致；triggerEnum 与 ui-document-v2 `$defs.trigger.enum` 一致；17 种 eventActionTypes 均落入 `$defs.actionType.enum` 且不含 `openUrl`；16 只读 / 7 受治理写白名单与 `spec/actions` 属性一致；DataProxy 四件套齐全。
- `ai/generation/StrictGenerationValidatorProtocolTest`（6）：完整协议样本经严格适配器编译通过 `UiDocumentValidator.validate`；旧默认适配器协议路径通过；未知 Action→`ACTION_NOT_ALLOWED`；外链 URL→`DATA_SOURCE_URL_FORBIDDEN`；脚本注入（解析阶段 `UNSAFE_CONTENT` / 直达严格适配器 `SCRIPT_INJECTION`）；`openUrl`/url→`EVENT_ACTION_FORBIDDEN`/`EVENT_URL_FORBIDDEN`；submitForm 只读 Action→`ACTION_NOT_ALLOWED`。
- `ai/generation/GenerationProtocolOrchestrationTest`（5）：协议内容经 `createDraftWithProtocol` 写入草稿（旧 7 参未调用）；首轮 `ACTION_NOT_ALLOWED` 进入修复轮且第二轮成功；外链 URL 修复耗尽（`1 + MAX_REPAIR_ROUNDS` 次模型调用）返回 `FAILED/VALIDATION_FAILED` 且不建草稿；NEW_PAGE 走 `createTargetDraftWithProtocol`；多页 NEW_PROJECT 每页 pageData 均写入。
- `ai/generation/StudioAiDraftProtocolTest`（4）：`createDraftWithProtocol` 预览含协议字段 + upsert 节点 extras；旧 `createDraft` 预览不含协议字段；`createTargetDraftWithProtocol` 每页预览含协议字段且画布节点含 extras；无 pageData 时不写协议字段。
- `ai/dataproxy/StudioDataSourceProxyApplicationServiceTest`（8）：static/mock 直接返回不调 invoker；action 经 invoker 委派、参数合并、requestKey `studio-ds:<userId>:<key>`、超长 key 哈希≤128、空 key 生成；controlledWrite 返回 `PENDING_CONFIRMATION` 回执（hitlId/confirmCode 透传不伪造 data），带 confirmCode 重放 `SUCCESS`；拒绝 url/http 无 action/未知类型/非白名单/缺 page/缺 dataSource/缺参/非法 args JSON/网关 null。
- `ai/dataproxy/GatewayStudioDataSourceActionInvokerTest`（2）：`actionGateway.invoke(code, null, payload, key, "studio-data-proxy", false, confirm, false)`；空 requestKey 生成 `studio-data-proxy:` 前缀、超长哈希≤128。
- `api/StudioDataSourceProxyControllerTest`（5）：委派 `StudioWriteActionPort.invoke("studio.data.source.resolve", args, requestKey, confirmCode)`；body 的 confirmCode/requestKey 优先于请求头；`PENDING_CONFIRMATION` → `R.fail` 带回执（msg 含 hitlId）；`FAILED` 拒绝；缺 pageId/dataSourceId/null body 抛 `IllegalArgumentException` 且不委派。
- `ai/StudioAiApplyPersistenceTest`（9，R1 新增）：PAGE_PATCH apply 将页面级 dataSources 按 id 合并进 content（保留既有 dataSources 与 view 等顶层字段）并经 mock `StudioEventApplicationService`/`StudioVariableApplicationService` 校验 `projectId/pageId/upserts` 字段映射（页面事件 scope=page/nodeId=""、节点事件 scope=component、triggerParam 文本化、enabled 0/1、sortNo；变量 global→global、page/local→page、value 文本化、valueType）；无协议字段保持单次 patchOwned 且运行期服务 no-op；事件服务异常不 CAS 不回填、应用后快照不执行；CAS=0 传播；事件/变量服务未装配或事件形状损坏在任何写入前拒绝；NEW_PROJECT 两页逐页事件/变量 + dataSources 写入 + 导航事件不回归；NEW_PAGE 单页；`applyOwned/rollbackOwned` 的 `@Transactional(rollbackFor=Exception.class)` 声明校验。
- `ai/StudioAiTargetDraftApplicationServiceTest`（6，R1 更新）：`bindTargetDependencies` 改为 3 参（project/event/variable）；无协议字段时 `variableService` no-op 且 `appliedDataSources/appliedEvents/appliedVariables` 为 0；导航事件断言保持。

---

## 5. 产物文件清单

契约与 spec（新增，未改既有 spec）：
- `spec/studio/generation-protocol/data-events-v1.json`
- `spec/studio/generation-protocol/data-events.schema.json`
- `spec/ontology/StudioDataSource.json`
- `spec/actions/studio.data.source.resolve.json`
- `spec/policies/studio.data.source.resolve.json`
- `spec/schema/action/studio.data.source.resolve.input.json`
- `spec/schema/action/studio.data.source.resolve.output.json`

生产代码（新增）：
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/validation/FieldValidationRules.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationProtocolActions.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationProtocolPayload.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GeneratedPageData.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationProtocolValidator.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GeneratedRuntimeDataMapper.java`（R1 新增：生成 events/variables → studio_event/studio_variable 批量 upsert 映射）
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/dataproxy/StudioDataSourceActionInvoker.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/dataproxy/GatewayStudioDataSourceActionInvoker.java`
- `flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/dataproxy/StudioDataSourceProxyApplicationService.java`
- `flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioDataSourceProxyController.java`
- `flowengine-server/src/main/java/org/flowengine/web/service/StudioDataSourceActionExtension.java`

生产代码（修改）：
- `flowengine-studio-application/.../ai/generation/GenerationDocumentBuilder.java`
- `flowengine-studio-application/.../ai/generation/GenerationOutputParser.java`
- `flowengine-studio-application/.../ai/generation/GenerationValidatorPort.java`
- `flowengine-studio-application/.../ai/generation/DefaultGenerationValidatorAdapter.java`
- `flowengine-studio-application/.../ai/generation/StrictGenerationValidatorAdapter.java`
- `flowengine-studio-application/.../ai/generation/StudioAiGenerationApplicationService.java`
- `flowengine-studio-application/.../ai/StudioAiDraftApplicationService.java`
- `flowengine-studio-application/.../ai/validation/StudioAiOutputValidator.java`

---

## 6. 已知局限与未完成项

- **apply 阶段持久化边界（R1 已补齐协议数据落库）**：PAGE_PATCH（`applyOwned`）把生成 `dataSources` 按 id 合并进页面 content 顶层 `dataSources`（存在生成数据源时经 `updateOwned` 追加一次写，最终 revision 可能 +2），并把页面级/节点级 `events`、`variables` 写入 `studio_event`/`studio_variable`；NEW_PAGE/NEW_PROJECT（`applyPreviewPages`）逐页写入 `dataSources` 到 content、并在拿到 `pageId` 后逐页写事件/变量。仍存在如下语义边界：① 仅新增行不删除既有行，重复 apply 同一草稿内容会产生重复的事件/变量行；② `rollbackOwned` 只恢复页面版本快照，不回删 apply 新增的事件/变量行；③ 事件/变量行主键由运行期表生成，协议内文档级事件 id/变量 id 不写入 `tempId`（与导航事件写入一致，`tempId` 留空），回读时由 `studio_variable`/`studio_event` 行重新映射为 UI Document v2；④ 未做真实数据库事务回滚实测（单测以 mock 服务 + 异常传播 + 草稿 CAS 未回填 + `@Transactional(rollbackFor=Exception.class)` 声明校验覆盖）。
- 未做真实 LLM 端到端调用；评测夹具与单测全部使用脚本化假模型/静态 JSON，不依赖真实 LLM。
- 未做前端实现与联调（属 FE-08）。
- 未做端到端启动/数据库联调；`flowengine-server` 的 `StudioDataSourceActionExtension` 仅编译验证，未新增 server 单测。
- 不需要新数据库迁移；未运行 DDL 验证。
- 证据日志中的既有对外契约告警（N-*）为 `spec_lint` 既有 WARN，非本任务引入。
