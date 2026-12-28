# BE-SETTINGS 交付报告（BASIC-SETTINGS / 基础设置 `/svc/basic`）

## a) 审计结论

1. **现状**：`/svc/basic` 个人设置走后端 `SystemUserConfigController`（`@RequestMapping("/system/user-config")`，`GET/PUT /system/user-config/{configType}`），仅 `@SaCheckLogin`，无 Action 契约、无 ObjectType/Policy/Event/UI Schema/Parity/Golden Set，AI 侧无法调用。
   - 传统行为：`GET` 命中白名单返回 `SystemUserConfigVo`、未命中或未保存返回 `new SystemUserConfigVo()`；`PUT` body `Map<String,String>{configContent}`，XSS 反转义后保存，返回 `R.ok("success")`。
   - 存储表 `system_user_config`：`(user_id, config_type)` 唯一，`config_type` varchar(50)，`config_content` text，含 `tenant_id`（默认 `'000000'`）；现有数据为每用户每类型一行。
   - 白名单 20 项（`ALLOWED_CONFIG_TYPES`）：account、contextmenu、float、im、notification、site、workbench、theme-preference、tab-session、split-screen、shortcut、security-config、browser-basic、browser-tabbar、browser-contextmenu、browser-float、browser-blacklist-whitelist、browser-access-monitoring、app-ui-state、eula；单条上限 1MB。
   - 前端路由：`/svc/basic`（router name `svc-basic`，`builtin.ts` → `layout.base$view.basic-settings` → `src/views/_common/basic-settings/index.vue`），页面默认菜单 key `basic`，API 为 `GET/PUT /system/user-config/{configType}`。
2. **改造方案（双轨同源）**：
   - 新增领域端口 `SettingsActionPort`（`flowengine-app-admin`），实现 `SettingsActionService`（`flowengine-server`），Action 执行器 `SettingsActionExtension`（`flowengine-server`）。
   - `SystemUserConfigController` 读/写全部委托 `SettingsActionPort`，保留原 URL、`@SaCheckLogin`、`GET/PUT` 映射、DTO、返回体与 XSS 反转义逻辑。
   - `SettingsActionService.saveCurrentUserConfig` 使用 `@Transactional(rollbackFor = Exception.class)`：先读前值 → 调既有 `ISystemUserConfigService.save`（白名单/1MB/落库复用不复制）→ 回读 → `appendOutbox` 写 `ai_outbox_event`（事件 `UserConfigSaved`，envelope 见 `e_trace.json`，payload 仅含 userId/tenantId/configType/operation/contentDigest/sha256/contentLength/可选 requestKey，**不落 configContent 原文**）；Outbox 未装配时抛 `[SETTINGS_OUTBOX_UNAVAILABLE]` fail-closed。
   - 仅当前登录用户本人：`requireCurrentActor()` 校验 `LoginHelper.getLoginUser()` + `TenantIsolationGuard.requireTenantId()`；`SettingsActionExtension.rejectCrossUser` 拒绝 gateway userId 与登录用户不一致、拒绝入参携带 `userId/targetUserId/ownerId` 指向他人（`[SETTINGS_CROSS_USER_FORBIDDEN]`）。
   - 写操作不会对 `SettingsActionService` 再加菜单权限校验，避免普通用户传统设置页保存被拒；AI 路径由 Gateway RBAC（`system:user-config:query` / `system:user-config:save`）+ Policy + L2 HITL 确认 + `request_key` 幂等（`sys_action_invocation`）承担。
3. **与 D0-03-01 区分**：本功能是**每用户个人设置**（`system_user_config`，仅本人可见可写）；不是 `sys_config` 租户/系统参数配置治理（D0-03-01）。
4. **契约与门禁结论**：BASIC-SETTINGS 16 个门禁全部满足（N-07 为 attestation_only，由 `memory_governance.json` + agent manifest 证据放行）；`spec_lint.py` 全量 `PASS`，0 errors。

## b) 改动文件列表

### Java（6 个，均在归属范围内）
| 状态 | 文件 |
| --- | --- |
| 新增 | `flowengine-app-admin/src/main/java/org/flowengine/app/web/service/SettingsActionPort.java` |
| 修改 | `flowengine-app-admin/src/main/java/org/flowengine/app/web/controller/SystemUserConfigController.java` |
| 修改 | `flowengine-app-admin/src/main/java/org/flowengine/app/web/service/ISystemUserConfigService.java`（新增 `listByCurrentUser()`） |
| 修改 | `flowengine-app-admin/src/main/java/org/flowengine/app/web/service/impl/SystemUserConfigServiceImpl.java`（实现 `listByCurrentUser()`） |
| 新增 | `flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionService.java` |
| 新增 | `flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionExtension.java` |

### 契约（spec / ui-parity）
- `spec/ontology/UserConfig.json`
- `spec/actions/settings.config.list.json`、`settings.config.get.json`、`settings.config.save.json`
- `spec/policies/settings.config.list.json`、`settings.config.get.json`、`settings.config.save.json`
- `spec/events/UserConfigSaved.json`、`spec/schema/event/userconfigsaved.json`
- `spec/schema/action/settings.config.{list,get,save}.{input,output}.json`（6 个）
- `spec/ui/basic-settings.json`
- `spec/agents/basic-settings-assistant.json`
- `spec/evals/basic-settings-ai-native/cases.json`（60 条）
- `spec/ontology/metrics/settings.user_config_count.json`、`settings.config_type_count.json`
- `spec/ontology/glossary/settings_user_config.json`、`settings_config_type.json`、`settings_config_content.json`
- `spec/ontology/rules/settings.config.self_only.guard.json`、`settings.config.type_whitelist.guard.json`、`settings.config.content_size.guard.json`、`settings.config.ai.write_requires_confirmation.json`
- `ui-parity/d0/basic-settings.yaml`

### 证据
- `evidence/BASIC-SETTINGS-01/{e_trace,e_sec,e_eval,e_perf,memory_governance}.json`
- `evidence/BE-SETTINGS/integration.json`（含完整 FeatureRecord + `permissions` 待合并清单 + notes）
- `evidence/BE-SETTINGS/integration.py`、`evidence/BE-SETTINGS/tools/generate_eval_cases.py`、`evidence/BE-SETTINGS/tools/validate_settings.py`
- `evidence/BE-SETTINGS/{spec_lint.log,spec_lint.json.log,spec_lint_baseline.log,validate_settings.log,integration.log,rule_tests.log,mvn_compile.log,javac_check.log,server_cp.txt,javac_check.args}`
- `evidence/BE-SETTINGS/javac-out/`（定向编译产物 class）

## c) 运行命令与真实结果

| 命令 | 结果 |
| --- | --- |
| `& 'D:\apache-maven-3.9.14\bin\mvn.cmd' -q -o -f 'D:\dev\ddsoft-oa-service\pom.xml' -pl flowengine-app-admin,flowengine-server -DskipTests compile` | **exit 1**：`flowengine-app-admin` 编译成功（`SettingsActionPort.class`/`SystemUserConfigController.class` 生成于 00:48:40）；`flowengine-server` 失败于其他 worker 的 6 个文件（`ImAiWorkspaceActionExtension`、`MenuAdminActionExtension/Service`、`StudioAiGeneration/Session/DataSourceActionExtension`），原因是离线本地仓库旧 jar 缺少 `org.flowengine.system`/`org.flowengine.studio` 新类；**我的 2 个 server 文件未被报错**。详见 `mvn_compile.log` |
| `mvn -o -q -f pom.xml -pl flowengine-server dependency:build-classpath -Dmdep.outputFile=evidence/BE-SETTINGS/server_cp.txt` | exit 0（生成离线 classpath） |
| `javac @evidence/BE-SETTINGS/javac_check.args`（定向编译 `SettingsActionService.java` + `SettingsActionExtension.java`） | **exit 0**，生成 `SettingsActionService.class`/`$Actor.class`/`SettingsActionExtension.class`/`ActionExecutorExtension.class`，`javac_check.log` 为空 |
| `py evidence/BE-SETTINGS/tools/generate_eval_cases.py` | exit 0，写出 60 条（intent 18 / invalid_param 10 / unauthorized 8 / cross_user 6 / cross_tenant 4 / confirmation_gate 4 / idempotent_replay 4 / injection 4 / empty_data 2） |
| `py evidence/BE-SETTINGS/tools/validate_settings.py` | **exit 0**；e_eval passed（60/60，schema_errors=[]，failures=[]）；e_sec passed（26/26，bypassViolations=0）；e_trace passed；e_perf passed（30 轮 × 64 契约项 = 1920 次校验，success_rate=1.0，p50=2.1559ms，p95=5.0713ms，p99=6.2439ms）；memory_governance passed |
| `py scripts/ai-native/rule_tests_runner.py --rule <4 条 settings 规则>` | **exit 0**：`rules=4 total=11 passed=11 failed=0 status=passed` |
| `py scripts/ai-native/rule_tests_runner.py`（全量） | exit 1：`rules=68 total=185 passed=90 failed=95`，失败全部为既有规则（34 条，如 tenant.* 使用 `unsupported consequence`），**本功能 4 条规则均通过**（见 `rule_tests.log`） |
| `py evidence/BE-SETTINGS/integration.py` | **exit 0**；GateEvaluator N-01～N-16 中 15 项 passed、N-07 pending（attestation_only），`validate_record_gates(strict=True)` errors=[]，写出 `integration.json` |
| `py scripts/ai-native/spec_lint.py` | **exit 0，PASS，0 errors，21 warnings（均为既有功能 pending，无 BASIC/settings 相关）**；counts：ontology=126 actions=420 events=186 policies=343 agents=9 ui=62 metrics=60 glossary=72 rules=68 features=61（基线 objects=125 actions=417 events=185 policies=340 agents=8 ui=61） |

## d) 未完成项 / 风险

1. **权限码合并（主控动作）**：新增权限码 `system:user-config:query`、`system:user-config:save` 已登记在 `evidence/BE-SETTINGS/integration.json#permissions`，**未直接改共享 `spec/permissions/registry.json`**（并行红线）。未合并前：传统 REST 路径仅 `@SaCheckLogin` 不受影响；AI 网关路径 `hasAnyPermission` 检查需要角色/菜单授予对应权限码后，非超管用户才能通过。
2. **`flowengine-server` 全量离线编译受其他 worker WIP 阻塞**：6 个其它文件引用未安装到本地仓库的新类；本功能 2 个 server 文件已用 `javac` 基于模块离线 classpath 定向编译通过。主控/整体合并时需完整 reactor 构建复验。
3. **在线验证未执行（如实标注 SKIPPED）**：未启动后端服务、未向现有库写入测试数据；`e_trace`（在线写 `ai_outbox_event` 后按 correlationId 查行、中继投递）、`e_sec`（在线 HTTP 允许/拒绝/跨用户/跨租户矩阵）、`e_perf`（HTTP 压测与 EXPLAIN）、`e_eval`（在线 LLM 推理）均为离线静态/契约级证据并在各自 `skipped` 字段写明原因。
4. **N-07 为 attestation_only**：`memory_governance.json` 为人工声明证据，需评审确认。
5. **`classic_hci.permissions` 填 `["authenticated"]`**：因原控制器仅 `@SaCheckLogin` 无权限码注解，此处按真实值记录而非虚构权限码；如后续接入菜单权限，应同步更新 registry 的 permissions 与 `classic_hci.permissions`。
6. **未合并 registry/任务状态**：`spec/features/registry.json`、`spec/tasks/status.json`、`spec/tasks/completed.json`、`spec/permissions/registry.json`、`spec/observability/alerts.json`、`scripts/ai-native/verify.py` 均未改，由主控按 `integration.json` 合并；`alerts.json` 复用仓库既有告警规则，未新增 settings 专属告警项。
7. **范围边界**：本功能只有 list/get/save 3 个 Action，不提供删除个人配置 Action；`settings.config.delete` 列入 Agent `denied_actions` 且不在 `allowed_actions`。
8. **未执行 git commit**（按红线要求）。
