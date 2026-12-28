# 9 个管理模块 AI 原生 100% 改造 — 主控最终验收报告（R2：严格审计 + 修复 + 运行层复验）

日期：2026-12-28（R1 01:20 静态验收；R2 08:00–09:45 严格审计、修复与运行层复验：三线审计 → 后端 P0/P1 与前端 9 模块修复 → 第一批运行层 11 读 + 写闭环 → R3 带退出码全量 vue-tsc → 静止门禁复跑 → 路由归属核实与第二批补测至 19/19 只读）｜主控：ROOT-MERGE｜后端：`D:\dev\ddsoft-oa-service`｜前端：`D:\dev\ddsoft-oa-web`

---

## 1. 结论摘要（先看判定）

- **改造前**：9 个模块（应用 / 用户 / 部门 / 租户 / 岗位 / 菜单 / 角色 / 轮播图 / 基础设置）前后端均未达 AI 原生标准（前端无模块入口配置；后端多数组件缺 FeatureRecord / Action / Policy 等契约）。
- **R1（01:20）**：补齐了契约、模块配置、静态门禁与离线证据，**但运行层全部 SKIPPED**（后端未启动、未做浏览器实测）。
- **R2（本轮）**：用户要求"严格检查并严格验收"后，三线只读严格审计发现多批"已接入但不可用 / 不合规"缺陷（P0 安全 2 项、P1 运行与契约 7 项、前端 9 模块缺陷），已完成修复并在 `9527` 真实前端 + `8083` 真实后端（管理员登录态）完成 9 模块运行层实测。
- **最终判定**：
  - ✅ **9/9 模块运行层只读可用性通过**（19/19 只读意图全部成功、业务列正确、PII 脱敏生效；`org.user.detail`/`platform.quota.get` 扁平单对象投影正确；`/wecom/apps-standalone` 与 `/wecom/apps` 真实路由归应用管理并实测执行成功）。
  - ✅ **写操作人机协同闭环在运行层通过**：L4 删除展示 handoff 面板（不调用网关、无表单）；L2 写操作走「前端确认 → `/action/invoke` → 网关确认单 → 拒绝 → 未产生业务写入」。
  - ✅ 静态门禁通过：`spec_lint` 0 error、4 个任务 `verify.py` 全部 PASSED、前后端契约交叉校验 0 problems、前端回归 70/70 + eslint 0 error、后端定向单测 88/88。
  - ⚠️ **但不能宣称"AI 原生 100% 全部完成"**：仍有 §6 列出的如实缺口（非超管权限码未补、P1-3 policy 多权限首项未修、其余 47 个写意图未逐一运行实测、L4 第二审批人跨账号 UI 未端到端、在线 LLM 评测/压测未跑、仓库级 ai-gate 被他人文件阻断、`spec/tasks/status.json` 未重写）。

---

## 2. 改造前审计结论（是否已是 AI 原生）

**否。**

- **前端**：`src/views/_business/ai-native-shell/moduleRegistry.ts` 原先只登记 8 个既有模块，9 个目标模块没有任何 `ModuleAiNativeConfig`、没有白名单 Action、没有 AI 入口意图。
- **后端**：`ORG-GOVERNANCE` 仅 8/16 门禁、`PLATFORM-TENANT-GOVERNANCE` 仅 9/16；轮播图仅在 `D8-CONTENT-CENTER` 有 3 个不含轮播图本体的 content Action；应用管理 / 菜单管理 / 基础设置没有任何 FeatureRecord / Action / Policy / Event / Agent / Eval / UI Schema 契约。

---

## 3. R2 严格审计发现与修复清单

### 3.1 后端安全 P0（已修复并单测覆盖）

| # | 缺陷 | 修复 | 复验 |
|---|---|---|---|
| P0-1 | L4 双人复核可被客户端 `dualReview=false` 降级为单人批准 | `ActionGatewayActionService.confirm`：服务端判定 `highRisk = "L4".equals(risk) \|\| manifest.requires_human_approval`，`dualRequired = highRisk`（忽略入参）；L4 首次批准 → `WAIT_DUAL_REVIEW`，同人二次批准抛 `[ACTION_DUAL_REVIEW_REQUIRED]`，不同人二次批准 → `APPROVED` | `ActionGatewayActionServiceTest` 27 passed（新增 `l4ConfirmCannotBeDowngradedByClientDualReviewFalse`、`nonHighRiskConfirmStillSingleApproval`） |
| P0-2 | 经典 REST `/action/invoke` 透传 `caller=studio-rest` / `requestKey` 可伪造自确认 | `ActionGatewayController.invoke` 拒绝 `caller=studio-rest`/`studio-rest:*`（`[ACTION_CALLER_FORBIDDEN]`）及 `requestKey` 以 `studio-rest:` 开头（`[ACTION_REQUEST_KEY_FORBIDDEN]`），caller 空默认 `classic`；`confirm` 忽略 body 的 approverId/dualReview | 新建 `ActionGatewayControllerTest` 4 passed |

### 3.2 后端运行与契约缺陷（已修复）

| # | 缺陷 | 修复 | 复验 |
|---|---|---|---|
| P1-1 | 12 个组织/平台只读 Action 经网关必然失败（`[ACTION_READ_DIRECT]` throw 或 `[ACTION_EXECUTOR_NOT_WIRED]`） | 新增 `flowengine-server/.../web/service/OrgPlatformReadActionService.java`（JDBC 参数化实现 12 个只读查询，按 tenantId 过滤、手机号 `AiRules.maskSensitive` 脱敏、limit 1..30、异常带动作码）；`OrgPlatformActionExtension` 合并 12 个读码；`OaActionGatewayImpl` 只读直供名单移除 11 个读码（`org.user.role.query` 本不在名单） | 运行层 11 个只读意图全部成功（见 §4/§5）；`OaActionGatewayImplExecuteTest` 46 passed、`OrgPlatformActionExtensionTest` 11 passed |
| P1-4 | `app.*` 读输出缺 `success` 且透传原始字段 | `AppAdminActionService` 的 list/get/findByIds/listClassifies/getClassifyTree/getClassify/listClassifiesByIds 输出补 `success: true` | 运行层 `app.list` 成功；契约 schema 一致 |
| P1-5 | Outbox 缺失静默降级 | `OrgGovernanceActionService` / `TenantGovernanceActionService` / `MenuAdminActionService` 的 `appendOutbox` 改 fail-closed（抛 `[ORG_OUTBOX_UNAVAILABLE]` / `[TENANT_OUTBOX_UNAVAILABLE]` / `[MENU_ADMIN_OUTBOX_UNAVAILABLE]`，与 CAROUSEL/APP_ADMIN/SETTINGS 同口径） | 编译通过；行为口径统一 |
| P1-6 | `menu.node.list` 忽略 `parentId` | `MenuAdminActionService.queryMenuNodes` 增加 `parentId` 过滤（`CAST(parent_id AS TEXT) = ?`，仅数字生效，0 表示根） | 运行层 `menu.node.list` 成功（1771 行，列有值） |
| P1-2 | 权限码未进 registry/DB | 见 §6 限制（未修，如实保留） | — |
| P1-3 | policy 多权限只取首项 | 见 §6 限制（未修，如实保留） | — |

### 3.3 后端 spec（主控直接改）

- `spec/features/registry.json` ORG-GOVERNANCE：`classic_hci.route` 补全为 `/system/system/temp/migrate/dept,/system/system/temp/migrate/post,/system/system/temp/migrate/user,/role/role`；`component` 修正为 `src/views/_common/system/system_temp_migrate/dept/index.vue`；`actions` 与 `policies` 各补 `org.dept.list`/`org.post.list`/`org.user.detail`/`org.user.search`（29 条）。改后 `spec_lint.py --json` ok=true / 0 errors。

### 3.4 前端 9 模块与外壳层（已修复）

| 缺陷 | 修复 | 文件 |
|---|---|---|
| 19 个只读意图全缺 `resultColumns`，结果表展示 `modelId,trialVesion,uuid` 等原始字段 | 19 个只读意图全部配 `resultColumns`（6–8 个业务列，key 以后端真实返回为准） | 9 个 `modules/*.ts`、`__tests__/moduleAiNativeAdmin.spec.ts` |
| 44 个写意图全 `handoffOnly`（其中 34 个 L2 后端 `agent_allowed=true` 应可执行；4 个租户写动作完全缺失） | 38 个 L2 去掉 `handoffOnly`，按后端 input schema 配 `inputs`（共 215 字段、77 required；string 枚举→options，严格 integer 枚举→numeric，boolean→boolean，array/object→json），经抽屉表单 → `/action/invoke` → 网关确认闭环；新增租户 4 意图（`platform.tenant.switch` / `platform.package.status` / `platform.package.sync` / `platform.quota.update`），总意图 63→67；10 个 L4 删除（`agent_allowed=false`、需双人复核）保留 `handoffOnly` + `handoffReason` 回经典页 | 9 个 `modules/*.ts`；`contract.ts` 白名单 200→204；`contract.spec.ts` 长度与切片断言同步 |
| 路由前缀错误/抢占、真实路由不命中 | 恢复真实 builtin `/svc/*` 别名（`/svc/app-admin`、`/svc/user`、`/svc/dept`、`/svc/post`、`/svc/menu`、`/svc/role`、`/svc/basic`、`/svc/basic-copy`），补 `sys_menu` 动态菜单路径（`/system/user`、`/system/dept`、`/system/post`、`/system/role`、`/system/user-level`、`/system/menu`、`/system/tenant`、`/system/tenantPackage`）；`basicSettings.classicRoute` 对齐 registry/ui fallback 为 `/svc/basic`；**修正**：`/wecom/apps` 与 `/wecom/apps-standalone` 经核实为 `src/router/routes/index.ts` 真实路由（企业微信「应用」壳内页/独立页，`WecomApps` 以 `use-app-admin-source` 复用 `/app-admin` 同源数据），归入 `appAdmin.routePrefixes`（长前缀优先于 IM 的 `/wecom`），运行层实测 `/wecom/apps-standalone` 的 `app.list` 成功（调用单 4495），`/wecom`、`/wecom/chat` 等仍归 IM | 9 个 `modules/*.ts`、`moduleAiNativeAdmin.spec.ts` |
| 入参缺字段 | `app.list` 加 appShowStatus；`org.dept.query` 加 deptId；`platform.quota.get` 加 id；`org.tree.query` 加 parentId；`menu.type.list` 加 id；status 字段统一用枚举 options | `modules/*.ts` |
| `pickResultItems` 不识别 `types/menuList/bizContainerMenus/users`；扁平单对象读（`org.user.detail`、`platform.quota.get`）投影为空 | `pickResultItems` 增补这些 key；`extractRows` 在"无 items 且 resultColumns 命中顶层 key"时把整个返回体当一行 | `moduleEntry.ts` |
| `ModuleAiNativeEntry.vue` watch 无 `immediate`；`requireConfirm` 与网关 L2 口径不一致；`index.ts` 未导出 9 个新配置 | watch 加 `{ immediate: true }`；`requireConfirm: intent.riskLevel >= 2`；`index.ts` 导出 9 个新配置 | `ModuleAiNativeEntry.vue`、`index.ts` |
| 失败文案吞后端 msg（`the backend request error`） | 由并行线在 `useActionExecutor.ts` 修复（`extractActionErrorText` 优先取 `response.data.msg`），主控未重复改；运行层已实测呈现真实错误文案 | `useActionExecutor.ts` |

---

## 4. 9 模块最终状态（含运行层实测）

| 用户模块 | 经典路由（+真实别名前缀） | 意图（读/L2/L4） | 后端 FeatureRecord / 动作数 | 运行层实测（2026-12-28 08:44–08:58） |
|---|---|---|---|---|
| 应用 | `/app-admin`（+/svc/app-admin、/wecom/apps-standalone、/wecom/apps） | 9（3/4/2） | `APP-ADMIN` / 9 动作 / 16 门禁 | `app.list` 成功 28 行（inv 4091）；`app.classify.list` 9 行（4496）；`app.detail` 1 行（4498）；`/wecom/apps-standalone` 的 `app.list` 成功（4495）；`app.delete` 仅 handoff 面板；`app.status` HITL 确认单 489 后拒绝，零写入 |
| 用户 | `/system/system/temp/migrate/user`（+/system/user、/svc/user） | 9（3/5/1） | `ORG-GOVERNANCE`（共享）/ 用户域 9 动作 | `org.user.query` 成功 20 行（phone `158****8888` 脱敏，4138）；`org.user.detail(1)` 扁平单对象 1 行（4147）；`org.user.role.query(1)` 1 行 超级管理员（4579） |
| 部门 | `/system/system/temp/migrate/dept`（+/system/dept、/svc/dept） | 5（2/2/1） | `ORG-GOVERNANCE`（共享）/ 部门域 5 动作 | `org.dept.query` 成功 12 行（4139）；`org.tree.query` 1 行 根部门（4538） |
| 租户 | `/system/system/temp/migrate/tenant`（+/tenant-package、/system/tenant、/system/tenantPackage） | 10（2/8/0） | `PLATFORM-TENANT-GOVERNANCE` / 10 动作 | `platform.tenant.query` 成功 1 行（tenantId=000000，contactPhone 脱敏，accountCount=-1，4140）；`platform.quota.get` 1 行（4537）；抽屉展示新增 4 个 L2 写意图 |
| 岗位 | `/system/system/temp/migrate/post`（+/system/post、/svc/post） | 5（2/2/1） | `ORG-GOVERNANCE`（共享）/ 岗位域 5 动作 | `org.position.query` 成功 4 行（4141）；`org.post.list` 4 行（4540） |
| 菜单 | `/menu-admin/home`（+/menu-admin、/menu-admin/group-app-center2、/system/menu、/svc/menu） | 9（2/5/2） | `MENU-ADMIN` / 9 动作 / 16 门禁 | `menu.type.list` 成功 6 行（4142）；`menu.node.list` 成功 1771 行（camelCase 业务列有值，4143） |
| 角色 | `/role/role`（+/role/user-level、/system/role、/system/user-level、/svc/role） | 8（1/6/1） | `ORG-GOVERNANCE`（共享）/ 角色域 8 动作 | `org.role.query` 成功 4 行（4144） |
| 轮播图 | `/portal/portal/carousel`（+/carousel） | 9（2/5/2） | `PORTAL-CAROUSEL` / 9 动作 / 16 门禁 | `carousel.list` 成功 1 行（4145）；`carousel.detail(4)` 1 行（4581）；`carousel.detail(1)` 已删除记录返回「轮播图不存在」（4580） |
| 设置 | `/svc/basic`（+/basic-settings、/basic-settings-copy、/svc/basic-copy） | 3（2/1/0） | `BASIC-SETTINGS` / 3 动作 / 16 门禁 | 从 `/svc/basic` 进入 AI 入口渲染正常；`settings.config.list` 成功 11 行（4146）；`settings.config.get(account)` 1 行（4582） |

意图合计：67 = 只读 19 + L2 可执行 38 + L4 handoffOnly 10；`ACTION_WHITELIST` 204 条（与 `contract.spec.ts` 同步）。

后端 4 个新功能（PORTAL-CAROUSEL / APP-ADMIN / MENU-ADMIN / BASIC-SETTINGS）均：Controller 委托端口 + Action Gateway 执行器、ObjectType、Action Manifest/Policy/入出参 Schema、Event+payload、UI Schema + UI Parity、Agent Manifest（L4 列入 `denied_actions`）、Golden Set（242/203/233/60）、metrics/glossary/rules、ADR 补偿 Runbook。

---

## 5. 主控复验记录（真实命令与结果）

| 检查 | 命令 | 结果 |
|---|---|---|
| 契约/门禁 lint | `py scripts/ai-native/spec_lint.py --json` | exit 0 / ok=true / **errors=0** / warnings=21（其它并行线既有 pending）；counts：ontology=126 actions=420 events=186 policies=343 agents=9 ui=62 metrics=60 glossary=72 rules=68 features=62；归档 `evidence/VERIFY-AUDIT/spec_lint_final.json` |
| 4 个任务验收 profile | `py scripts/ai-native/verify.py --task PORTAL-CAROUSEL-01`（及 APP-ADMIN-01 / MENU-ADMIN-01 / BASIC-SETTINGS-01） | **4/4 PASSED（exit 0）** |
| 规则测试（全量） | `py scripts/ai-native/rule_tests_runner.py` | exit 1：rules=68 total=186 passed=123 failed=63；**失败原因为规则执行器不支持 consequence 类型**（`require_status`/`deny`/`require_super_admin`/`deny_if_missing`/`require_present`/`flag_anomaly`/`require_version_increment`/`require_allowed_transition` 等，Runner 报 `unsupported consequence`），集中在 tenant/studio/d5/collab 等既有规则，**非本轮改动引入**（18 条新增规则此前用 `--rule` 过滤 58/58 通过）；如实记录，未改执行器与规则 |
| 前后端契约交叉校验 | `py evidence/ROOT-MERGE/check_fe_contracts.py` | **9 模块 67 意图 problems=0 / warnings=0**（口径：`agent_allowed=false` 必须 handoffOnly 且有 reason；`agent_allowed=true` 必须可执行；路由别名、classicRoute/classicComponent、入参枚举与必填、白名单全一致） |
| 意图 ↔ 后端 manifest 审计 | `py evidence/VERIFY-AUDIT/audit_intents_vs_spec.py` | problems=0（67 意图 risk 逐条一致；L4/`agent_allowed=false` 10 个全部 handoffOnly） |
| 权限码覆盖审计 | `py evidence/VERIFY-AUDIT/audit_permissions.py` | 76 条 action permissions 引用中 73 条在 `spec/permissions/registry.json`，缺 3 条：`system:user-config:query`（list/get）、`system:user-config:save`（见 §6） |
| 后端定向单测（主控复跑） | `mvn -f pom.xml -o -pl flowengine-modules/flowengine-system,flowengine-server '-Dtest=ActionGatewayActionServiceTest,ActionGatewayControllerTest,OaActionGatewayImplExecuteTest,OrgPlatformActionExtensionTest' '-Dsurefire.failIfNoSpecifiedTests=false' test` | **BUILD SUCCESS**：system 31 tests（ActionGatewayActionServiceTest 27 + ActionGatewayControllerTest 4）+ server 57 tests（OaActionGatewayImplExecuteTest 46 + OrgPlatformActionExtensionTest 11）= **88 passed / 0 failed / 0 errors**；日志 `evidence/VERIFY-AUDIT/mvn_targeted_tests.log` |
| 后端编译 | `mvn -f pom.xml -o -pl flowengine-app-admin,flowengine-server -DskipTests compile`；`-pl flowengine-modules/flowengine-system -DskipTests compile` | 均 **BUILD SUCCESS**；日志 `evidence/VERIFY-AUDIT/mvn_compile_after.log`、`mvn_compile_system2.log` |
| 后端运行 | 独立 java pid 16276（参数 `evidence/VERIFY-AUDIT/backend_argfile.txt`） | `logs/sys-info.log`：`2026-12-28 08:43:07 Started DromaraApplication in 391.483 seconds`；8083 无令牌 `/action/invoke` 返回 401 JSON（网关可达） |
| 前端定向单测 | `pnpm exec vitest run <moduleAiNativeAdmin, contract, moduleAiNative, imModuleAiNative, workflow, studio>.spec.ts` | **6 files / 70 tests passed**（路由归属修正后复跑仍 70/70） |
| 前端全目录单测 | `pnpm exec vitest run src/views/_business/ai-native-shell/__tests__` | 10 passed / 1 failed（11 files），96/97 tests；唯一失败为既有基线 `d5Projection.spec.ts:85`；日志 `docs/ai-native/evidence/FE-ADMIN-AI-01/vitest-r2.log` |
| 前端 eslint | 9 模块 + 外壳层 4 文件 + 3 测试文件 | **exit 0，0 error**（1 条既有 prettier warning `ModuleAiNativeEntry.vue:405`）；日志 `eslint-r2.log` |
| 前端文件域 ai-gate | `pnpm exec tsx docs/ai-native/evidence/FE-ADMIN-AI-01/ai-gate-scoped-check.ts` | **exit 0**（scope=FE-ADMIN-MODULES 13 files, diffBytes=117711；日志 `ai-gate-scoped-r2.log`） |
| 前端全量类型检查 | `node --max-old-space-size=16384 ./node_modules/vue-tsc/bin/vue-tsc.js --noEmit --skipLibCheck` | **PASS**：R3 带退出码复跑 `exit_code=0`，stdout/stderr 0 字节，耗时 11m37s（`docs/ai-native/evidence/FE-ADMIN-AI-01/typecheck-r3-record.txt`，原始空捕获 `typecheck-r3.log`/`.err.log`）；更早的 R2 进程（pid 31120）同样 0 字节输出正常退出（无 node 崩溃事件），但未捕获退出码，故以 R3 为准 |
| 前端交付证据包门禁 | `node scripts/check-ai-delivery.mjs --task FE-ADMIN-AI-01` | 如实 FAIL（exit 1，gates=4/5，evidence=10，仅 2 条报错：`status 必须为 PASS（当前=FAIL）`、`必过门禁 aiGate 必须为 PASS（当前=SKIPPED）`；其余 evidence/files/spec/finishedAt 校验全部通过）；原因：仓库级 `aiGate` 被他人未提交 `scripts/check-type-baseline.mjs` 第 21/43/45 行 console 残留阻断；日志 `docs/ai-native/evidence/FE-ADMIN-AI-01/check-ai-delivery-r2.err.log` |
| 运行层实测 | 内置浏览器 9527 + 真实后端 8083（管理员登录态；未读取/输出任何凭据/token/cookie/localStorage） | **9/9 模块 19/19 只读意图全部成功**（两批：11 个 08:44–08:58 + 8 个 09:25–09:45；调用单 4091–4147、4495–4582）；`/wecom/apps-standalone` 与 `/wecom/apps` 归应用管理并实测执行成功；L4 handoff；L2 `app.status` 确认单 489 拒绝零写入；`/svc/basic` 别名入口正常；真实错误文案 + 重试成功；DB 只读核对（outbox 表存在、租户 107 用户、del_flag 记录解释空结果）。证据：`evidence/ROOT-MERGE/RUNTIME-ACCEPTANCE-20261228.md`、`runtime-acceptance.json`、`docs/ai-native/evidence/FE-ADMIN-AI-01/runtime.log` |

---

## 6. 未完成 / 限制 / 风险（如实声明）

1. **非超管权限码缺口（P1-2，未修）**：`spec/actions` 引用的 76 条权限码中 73 条已在 `spec/permissions/registry.json`，缺 `system:user-config:query`、`system:user-config:save`（BASIC-SETTINGS manifest）；DB `sys_menu` 无 `sys:app*`、`sys:appClassify*`、`system:user-config:*` 行。结果：**超管**（当前登录 admin）可正常使用 9 模块 AI 网关；**非超管**调用 `app.*`、`settings.*` 时会被网关 `hasAnyPermission` 拒绝（经典 REST 仍按原注解可用）。补 `sys_menu` 迁移/权限注册需谨慎：`spec/permissions/registry.json` 为生成物（且并行线已有 4 个漂移 `ai:fde:edit` 等），手工改会造成 D0-02-02 验收漂移，本轮未动。
2. **P1-3 policy 多权限只取首项（未修）**：`menu.node.save`（add+edit）、`menu.type.copy`（add+edit）等 manifest 声明多权限时，策略决策只取首项；需理解 PolicyKernel 语义后再改，避免盲改引入回归。
3. **运行层未覆盖项**：
   - 其余 47 个写意图（L2 38 个中已测 1 个、L4 10 个中已测 1 个 handoff 展示）未逐一在浏览器发起；**全程零业务写入**；
   - 新接入的 12 个组织/平台只读 Action 中已实测 10 个；`org.user.search` 与 `org.dept.list` 未作为 9 模块前端意图暴露（无前端入口），未在运行层调用；
   - 观察项：`platform.tenant.query` 返回 `accountCount=-1` 而 DB `sys_user`（tenant 000000）实际 107 行（占位值未实时统计）；`app.detail` 查已删除记录时前端渲染 1 行空白而非后端 `note: 应用不存在`；`carousel.detail` 的 `imageCount` 在该记录下为空；`platform.quota.get` 返回 `persisted=true` 但配额值均为 -1（`rateLimitPerMinute=600`）；
   - L4 双人复核"第二审批人跨账号"UI 流程未端到端（服务端状态机由单测覆盖）；
   - 非超管账号 AI 网关权限路径未实测；
   - 在线 LLM 逐条评测、并发压测/EXPLAIN 未执行（仍为离线/静态证据）；
   - `menu.node.list` 无 limit，实测返回 1771 行大响应（既有契约行为，记录为观察项，本轮未收窄）；`TenantGovernanceActionPort.getQuota` 旧嵌套结构与 flat 契约差异未改（网关读已走新 JDBC 服务返回 flat）。
4. **规则测试 Runner 的既有能力缺口**：`rule_tests_runner.py` 全量 63 个失败全部是 `unsupported consequence`（Runner 未实现这些 consequence 类型），非本轮引入；本轮未修改执行器以免扩大范围。
5. **前端既有阻塞**：全目录 vitest 唯一失败为既有基线 `d5Projection.spec.ts:85`；仓库级 `pnpm check:ai-gate` 被他人未提交 `scripts/check-type-baseline.mjs` 第 21/43/45 行 console 残留阻断；`check-ai-delivery --task FE-ADMIN-AI-01` 因此仍为 FAIL（runtime 已补 PASS）。
6. **任务台账**：`spec/tasks/status.json` 未重写（生成结果与现有文件有 71 处并行线差异）；4 个新任务 FeatureRecord `status=in_progress`，未写入 `completed.json`（不冒充 done）。
7. **运行进程**：原 IDEA 启动的后端（pid 14688）已停止；8083 现由主控独立 java 进程 **pid 16276** 提供（启动耗时 391s，`-XX:TieredStopAtLevel=1`），IDEA 运行窗口会显示已终止，可在 IDEA 里重新启动；9527 仍由原 `pnpm dev`（pid 6070/6072 系）提供。
8. **行为口径变化（需评审知悉）**：`AppController.save/del` 原超管判断改为端口内 `requirePermission(sys:app:*:*)`；`menu.type.copy` 由仅 `@SaCheckLogin` 收紧为 `system:menu:add|edit`；`menu.type.set-default` 增加领域层 `system:menu:edit`；`menu.type.delete` 由物理 DELETE 改为逻辑删除；`menu.type.list` 经网关需 `system:menu:list`；`AppApplicationService.save` 返回持久化 id。
9. **未执行/未动他人 WIP**：未 commit / stash / checkout；未改已执行 Flyway 脚本；但为匹配新行为同步改了共享测试 `contract.spec.ts`（200→204 与切片）、`moduleAiNative.spec.ts`（L2 写流程增加前端确认步骤）与共享 `contract.ts`（追加 4 个租户动作）。

---

## 7. 交付物索引

- 后端合并与验收（`D:\dev\ddsoft-oa-service`）：
  - `evidence/ROOT-MERGE/FINAL-ACCEPTANCE.md`、`acceptance.json`、`RUNTIME-ACCEPTANCE-20261228.md`、`runtime-acceptance.json`、`check_fe_contracts.py`
  - `evidence/VERIFY-AUDIT/`：`mvn_targeted_tests.log`、`mvn_compile_after.log`、`mvn_compile_system2.log`、`spec_lint_final.json`、`audit_intents_vs_spec.py`、`audit_permissions.py`、`backend_argfile.txt`、`backend-restart-*.log`、`backend_thread_dump.txt` 等
  - 后端改动：新增 `flowengine-server/src/main/java/org/flowengine/web/service/OrgPlatformReadActionService.java`；修改 `OrgPlatformActionExtension.java`、`OaActionGatewayImpl.java`、`OrgGovernanceActionService.java`、`TenantGovernanceActionService.java`、`MenuAdminActionService.java`、`AppAdminActionService.java`、`ActionGatewayActionService.java`、`ActionGatewayController.java`、`spec/features/registry.json`；测试 `OaActionGatewayImplExecuteTest.java`、`OrgPlatformActionExtensionTest.java`、`ActionGatewayActionServiceTest.java`、`ActionGatewayControllerTest.java`（新增）
  - 4 条 lane 报告与 4 个新任务证据：`evidence/{BE-APPADMIN,BE-MENU,BE-SETTINGS,BE-CAROUSEL,BE-ORG,BE-TENANT}/REPORT.md`、`evidence/{PORTAL-CAROUSEL-01,APP-ADMIN-01,MENU-ADMIN-01,BASIC-SETTINGS-01}/`
- 前端（`D:\dev\ddsoft-oa-web`）：
  - `docs/ai-native/specs/FE-ADMIN-AI-01.md`（§9 R2 整改与运行验收）
  - `docs/ai-native/evidence/FE-ADMIN-AI-01/summary.json`、`runtime.log`、`eslint-r2.log`、`vitest-r2.log`、`typecheck-r3-record.txt`（`typecheck-r2.log`/`typecheck-r3.log` 为原始空输出捕获）、`ai-gate-scoped-r2.log`、`ai-gate-scoped-check.ts`
  - 改动：`src/views/_business/ai-native-shell/modules/{appAdmin,systemUser,systemDept,systemTenant,systemPost,menuAdmin,role,portalCarousel,basicSettings}.ts`、`moduleEntry.ts`、`ModuleAiNativeEntry.vue`、`index.ts`、`contract.ts`、`__tests__/{moduleAiNativeAdmin,contract,moduleAiNative}.spec.ts`
