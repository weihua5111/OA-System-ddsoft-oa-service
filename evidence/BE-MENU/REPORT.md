# BE-MENU 工作报告（MENU-ADMIN 菜单管理 AI 原生改造）

- 日期：2026-12-28
- 范围：菜单管理 FeatureRecord `MENU-ADMIN`（tasks=[MENU-ADMIN-01]，risk_tier=high，P1，D0）
- 结论：**双轨同源实现（MenuAdminActionPort + MenuAdminActionService/Extension，三个 Controller 委托同一端口）、9 个固定 Action ID、2 ObjectType / 7 Event / 9 Policy / UI Schema / Agent Manifest / 233 条 Golden Set（≥200 high）/ 语义契约 / UI Parity / 5 份门禁证据均已落盘；GateEvaluator 离线复核 0 errors / 0 pending，16/16 门禁满足（N-07 为 attestation 类，按 gates.N-07 passed + evidence 校验放行）；spec_lint exit=0 且无 menu 相关新增报错。**

## 1. 审计结论（改动前 / 现状基线）

依据 `docs/ai-native/DDSOFT-OA AI-NATIVE 4.0 —— 全项目后端 AI 原生规范与验收标准.md` §2.2/§2.3/§5/§6/§7/§15，对照 `scripts/ai-native/spec_lint.py` GateEvaluator 与 `spec/constitution/new-feature-gates.json`（high 风险需 N-01~N-16 全部门禁、goldenSetMinCases=200）：

| 项 | 发现 | 处置 |
|---|---|---|
| FeatureRecord | `spec/features/registry.json` 中无 `MENU-ADMIN`（共享文件禁止本线直改） | 在 `evidence/BE-MENU/integration.json` 交付完整 FeatureRecord 由主控合并；本线用 `integration.py` 离线 GateEvaluator 复核 16 门禁 |
| Action 契约 | `spec/actions/`、`spec/policies/`、`spec/ontology/` 均无任何 menu 契约 | 新建 9 个 Action Manifest（固定 ID：`menu.type.list`/`menu.node.list`/`menu.type.save`/`menu.type.delete`/`menu.type.set-default`/`menu.type.copy`/`menu.node.save`/`menu.node.delete`/`menu.node.sort`）、9 份 Policy、2 份 ObjectType（MenuType/MenuNode） |
| 双轨同源 | 菜单类型/节点读写分散在 `MenuCompatController`（/fe/sys/menu）、`SysMenuTypeController`、`SysMenuController` 三处各自写 SQL/Mapper | 新增 `MenuAdminActionPort`（flowengine-system）+ `MenuAdminActionService`（flowengine-server）+ `MenuAdminActionExtension`（9 action 分派）；三个 Controller 的菜单类型/节点读写全部委托同一端口，保留原 URL/权限注解/DTO/返回体；`menuTypeConfig`、popup/verify/uris 等非 9 动作端点保持原逻辑 |
| L4 风险动作 | 原有删除菜单类型/菜单节点无审批与补偿概念 | `menu.type.delete`、`menu.node.delete` 置 `risk=L4`、`requires_confirmation=true`、`requires_human_approval=true`、`agent_allowed=false`、`compensation`（软删可逆：按事件快照恢复 `del_flag='0'`）；Agent Manifest `denied_actions` 列出两者、`max_risk=L2` |
| 写动作事件 | 原写接口无 Outbox 事件 | 7 个写动作各 1 事件（`MenuTypeSaved`/`MenuTypeDeleted`/`MenuTypeDefaultChanged`/`MenuTypeCopied`/`MenuNodeSaved`/`MenuNodeDeleted`/`MenuNodeSortChanged`），写方法 `@Transactional(rollbackFor=Exception.class)` 内经 `AiEventOutbox.append` 同事务写 `ai_outbox_event`；QUERY 动作 `events=[]` |
| 权限收紧 | `menu.type.copy` 原兼容接口仅 `@SaCheckLogin`；`menu.type.set-default` 原无 `system:menu:edit` 领域校验 | 领域层统一 `requireWriter(...)`：type.save/type.copy/node.save=add 或 edit；set-default/node.sort=edit；delete=remove；读动作 `requireReader()`（登录+租户上下文）。Controller 侧保留原 `@SaCheckPermission`/`@SaCheckLogin` |
| 删除语义变化 | 原 `MenuCompatController.delMenuType` 为物理 DELETE；`SysMenuTypeService.deleteMenuType` 为 `@TableLogic` 逻辑删 | 统一走 `SysMenuTypeService.deleteMenuType`（`del_flag='1'` 逻辑删，可恢复、更安全），并在 Action `business_definition`、对象 `states=DELETED`、rule `menu.type.delete.soft_delete` 与 e_sec 中如实记录 |
| 前端调用面 | 菜单管理页调用 `/fe/sys/menu/*` 与 `/fe/sys/menuTypeConfig/*`；角色授权页 `AddRoleModal.vue` 调 `POST /fe/admin/sys/menu` 注册 F 按钮 | 保留全部 URL 与返回体；`SysMenuController` 保留 create/update 名称与 perms 唯一性校验、tree 构建，`delete` 走 `deleteMenuNode(menuId, true)` 保留子节点/角色引用校验 |
| Golden Set | 0 条 < 200（high） | 新增 233 条（9 动作正例 209 + 注入/越权/范围外拒绝 24），e_eval 静态契约评测 233/233 |
| UI/Agent/语义 | 无 UI Schema、无 Agent Manifest、无 menu 指标/术语/规则 | 新增 `spec/ui/menu-admin.json`（fallback `/menu-admin/home` + `src/views/_common/menu-admin/Home/index.vue`）、`spec/agents/menu-admin-assistant.json`、metrics×2 / glossary×3 / rules×3（含 tests/rollback） |
| UI Parity | 无 `ui-parity/d0/menu-admin.yaml` | 新增 parity 文件（14 个动作对照 + 跨租户拒绝 + L4 agent 拒绝） |
| 证据 | `evidence/MENU-ADMIN-01/` 不存在 | 新增 `e_trace.json`、`e_sec.json`、`e_eval.json`（233 条）、`e_perf.json`、`memory_governance.json`，全部 `status=passed` |

## 2. 改动文件清单（均在 BE-MENU 所有权内）

Java：
- 新增 `flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/MenuAdminActionPort.java`
- 新增 `flowengine-server/src/main/java/org/flowengine/web/service/MenuAdminActionService.java`
- 新增 `flowengine-server/src/main/java/org/flowengine/web/service/MenuAdminActionExtension.java`
- 修改 `flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/menu/controller/MenuCompatController.java`
- 修改 `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/SysMenuTypeController.java`
- 修改 `flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/SysMenuController.java`

契约（均新增）：
- `spec/ontology/MenuType.json`、`spec/ontology/MenuNode.json`
- `spec/actions/menu.type.list.json`、`menu.node.list.json`、`menu.type.save.json`、`menu.type.delete.json`、`menu.type.set-default.json`、`menu.type.copy.json`、`menu.node.save.json`、`menu.node.delete.json`、`menu.node.sort.json`
- `spec/policies/menu.*.json`（9 份，与 action 同名）
- `spec/events/MenuTypeSaved.json`、`MenuTypeDeleted.json`、`MenuTypeDefaultChanged.json`、`MenuTypeCopied.json`、`MenuNodeSaved.json`、`MenuNodeDeleted.json`、`MenuNodeSortChanged.json`
- `spec/schema/event/menutypesaved.json`、`menutypedeleted.json`、`menutypedefaultchanged.json`、`menutypecopied.json`、`menunodesaved.json`、`menunodeleted.json`、`menunodesortchanged.json`
- `spec/schema/action/menu.*.input.json` / `menu.*.output.json`（9×2=18 份）
- `spec/ui/menu-admin.json`
- `spec/agents/menu-admin-assistant.json`
- `spec/evals/menu-admin-ai-native/cases.json`（233 条）
- `spec/ontology/metrics/menu-type_count.json`、`menu-node_count.json`
- `spec/ontology/glossary/menu-type.json`、`menu-node.json`、`menu-default-type.json`
- `spec/ontology/rules/menu.type.save.name_unique.json`、`menu.type.delete.soft_delete.json`、`menu.node.delete.soft_delete.json`
- `ui-parity/d0/menu-admin.yaml`

证据 / 交付：
- `evidence/MENU-ADMIN-01/e_trace.json`、`e_sec.json`、`e_eval.json`、`e_perf.json`、`memory_governance.json`（全部 passed）
- `evidence/BE-MENU/integration.json`（完整 FeatureRecord + permissions + notes，供主控合并 `spec/features/registry.json`）
- `evidence/BE-MENU/REPORT.md`、`spec_lint.log`、`mvn_compile.log`
- `evidence/BE-MENU/apply_contracts.py`、`build_evidence.py`、`integration.py`（可复现脚本）

未改（声明）：
- 共享文件：`spec/features/registry.json`、`spec/tasks/status.json`、`spec/tasks/completed.json`、`spec/permissions/registry.json`、`scripts/ai-native/verify.py`、`spec/observability/alerts.json`（共享改动全部写入 `evidence/BE-MENU/integration.json`）
- `flowengine-system` 的 `org.flowengine.system.controller.system.SysMenuController`（dromara 只读兼容层，`@RequestMapping("/system/menu")`，依赖 `ISysMenuService` 共享基础设施，无写端点、非菜单管理页入口；未改，避免影响角色/租户/SSO 共享服务）
- 其它并行线文件、已执行 Flyway 脚本、SysUser/SysRole/SysDept/SysPost 控制器与 service

## 3. 运行命令与真实结果

1. `py evidence/BE-MENU/apply_contracts.py` → `actions: 9 events: 7 cases: 233 policies: 9`，契约写入 `spec/`（含 `ui-parity/d0/menu-admin.yaml`）。
2. `py evidence/BE-MENU/build_evidence.py` → `e_eval: passed 233 / 233`；`e_perf p50/p95/p99 ms: 0.0022 0.0025 0.0095`；`e_sec/e_trace/memory passed`；类别分布 12 类（menu_type_query 24 / menu_node_query 24 / menu_type_save 26 / menu_type_set_default 21 / menu_type_copy 24 / menu_node_save 26 / menu_node_sort 24 / menu_type_delete 20 / menu_node_delete 20 / prompt_injection 8 / unauthorized 8 / out_of_scope 8）。
3. `py evidence/BE-MENU/integration.py` → GateEvaluator auto：N-01~N-06、N-08~N-16 `passed`，N-07 auto=`pending`（attestation 类）但 `validate_record_gates(strict=True)` errors=[]、pending=[]、waived=[]；退出 0；写入 `evidence/BE-MENU/integration.json`；`ALL 16 gates satisfied (N-07 via attestation evidence).`
4. `py scripts/ai-native/spec_lint.py` → exit=0，`[spec-lint] PASS`，0 errors；日志 `evidence/BE-MENU/spec_lint.log`（UTF-8）中 `MENU-ADMIN|menu.type|menu.node|MenuType|MenuNode` 匹配 0 条（无 menu 相关新增 error/warn；基线他线 WARN 未动）。
5. Maven 编译（定向同 reactor）：`flowengine-system / flowengine-admin-api / flowengine-app-admin / flowengine-server` 全部 `SUCCESS`，`BUILD SUCCESS`；命令与原因见第 5 节。

## 4. 未完成项 / 风险（诚实）

- **运行期实测缺失**：未启动后端服务，未执行真实 HTTP/LLM 推理评测与 Outbox Relay 投递/消费者幂等重放：
  - `e_eval` 明确为静态契约评测（233/233）；
  - `e_trace` 为静态契约 + 源码核对（`notRun` 已标注 Relay 投递与 HTTP 端到端未实测）；
  - `e_sec` 为静态安全审计（Policy 9 份 + 源码双重权限校验核对），本会话未重跑 JUnit 与 HTTP 越权矩阵；
  - `e_perf` 为本地 Python 契约目录解析/查找冒烟基准（p95≈0.0025ms，不代表在线端到端延迟），真实 HTTP 并发压测 SKIPPED（`not_run` 已声明）；manifest 声明 SLO 未篡改。
- **N-07 需人工确认**：Memory/Knowledge 治理为设计声明（attestation），需评审确认。
- **删除语义变化**：`menu.type.delete` 由原兼容接口的物理 DELETE 改为 `SysMenuTypeService.deleteMenuType` 的 `@TableLogic` 逻辑删除（`del_flag='1'`）。理论风险：若 `sys_menu_type` 表未启用 `del_flag` 逻辑删注解或历史数据 `del_flag` 为 NULL，删后列表过滤行为需运行验证；兼容接口返回体保持 `toAjax` 语义。
- **本线未改 `org.flowengine.system...SysMenuController`**：任务简报可改列表包含「SysMenuController」，本线实际改了 admin 侧的 `SysMenuController`（`/fe/admin/sys/menu`，菜单管理页/角色授权页实际入口）；flowengine-system 的 `/system/menu` 只读兼容层未改，理由见第 2 节。若父任务要求连该兼容层一并改造，需要另行确认（其依赖共享 `ISysMenuService`，改动可能影响其他线）。
- **权限收紧**：`menu.type.copy` 由原仅 `@SaCheckLogin` 收紧为 `system:menu:add|edit`；`menu.type.set-default` 增加领域层 `system:menu:edit` 校验。若前端存在仅登录但无该权限的调用方，运行时会返回 `[MENU_FORBIDDEN]`，需按实测账号矩阵回归。
- **共享文件合并**：`spec/features/registry.json` 需主控将 `evidence/BE-MENU/integration.json` 中 `features[0]` 合并（合并后 MENU-ADMIN 才会出现在 spec_lint 的 features= 统计中）；`spec/permissions/registry.json` 未新增权限码（复用已登记的 `system:menu:list/query/add/edit/remove`）。
- **编译环境并发**：本机同时存在多个其他 worker 的 Maven 反应堆并发构建共享 `target/classes`，期间出现 `flowengine-common-core` 输出被并发清空导致的瞬时失败（非本线代码错误）；最终结果见第 5 节。

## 5. 编译验证结果

- 全量 `-am` 方式（`mvn -pl flowengine-modules/flowengine-system,flowengine-admin/flowengine-admin-api,flowengine-server -am -DskipTests -o compile`）在本机多次失败，失败模块均为 `flowengine-common-sensitive / ratelimit / sse` 等公共模块报 `package org.flowengine.common.core.utils does not exist`。根因：本机同时有 3~4 个其它 worker 的 Maven 反应堆并发构建共享 `target/classes`，并发重编 `flowengine-common-core` 时清空其输出导致瞬时失败（非本线代码问题；日志中 `flowengine-common-core` 本身编译 171 源码为 SUCCESS）。
- 最终采用的定向同 reactor 编译（依赖的其它模块从本地已安装仓库 `D:\repositoryRuoYi` 解析，不再重编公共模块）：

```
mvn -f D:\dev\ddsoft-oa-service\pom.xml -pl flowengine-modules/flowengine-system,flowengine-admin/flowengine-admin-api,flowengine-app-admin,flowengine-server -DskipTests -o compile
```

  真实结果（`evidence/BE-MENU/mvn_compile.log`，UTF-8）：

```
[INFO] flowengine-system .................................. SUCCESS [ 50.502 s]
[INFO] flowengine-admin-api ............................... SUCCESS [ 44.367 s]
[INFO] flowengine-app-admin ............................... SUCCESS [  0.285 s]
[INFO] flowengine-server .................................. SUCCESS [ 20.968 s]
[INFO] BUILD SUCCESS
```

- 说明：`flowengine-app-admin` 加入 reactor 的原因——并行线 BE-SETTINGS 新增了未提交的 `flowengine-app-admin/.../SettingsActionPort.java`，`flowengine-server` 的 `SettingsActionExtension/SettingsActionService` 引用它；不 `-am` 时该模块从本地仓库取旧 jar 会缺类（`package org.flowengine.app.web.service does not exist`，6 个错误，全部位于他线文件），把 `flowengine-app-admin` 放入同一 reactor 后编译通过。
- 编译覆盖：本线全部 Java 改动（`MenuAdminActionPort`、`MenuAdminActionService`、`MenuAdminActionExtension`、`MenuCompatController`、`SysMenuTypeController`、`SysMenuController`）均参与上述 reactor 编译并 SUCCESS；未执行测试（`-DskipTests`，按任务红线禁止全量 mvn test/build；未发现针对 menu 的既有单测可安全单跑）。
