# BE-CAROUSEL 门户轮播图（PORTAL-CAROUSEL）AI 原生补齐报告

- 日期：2026-12-28
- 车道：BE-CAROUSEL（并行子代理，仅改动本线拥有文件；共享 registry/tasks/permissions/verify.py/alerts 均未改）
- 范围：后端轮播图模块（`flowengine-carousel-*`，Controller `/carousel/**`，前端 `/portal/portal/carousel`）
- 风险层：high（N-01～N-16 全部适用门禁要求 passed）

## 1. 审计结论

### 1.1 现状核对（改动前）

- 真实表：`sys_carousel`（7 行）、`sys_carousel_image`（7 行）。两表均有 `del_flag char(1)`（`@TableLogic(value="0", delval="1")`）、`tenant_code`、以及额外 `tenant_id` 列（NOT NULL，样本全部 `'000000'`）；PO 中租户字段为 `tenantCode`，租户过滤由 MyBatis-Plus 租户插件按 `tenant_id` 完成。
- 变更后 DB 实况（只读查询）：`sys_carousel` 总计 7 行，未逻辑删除（`del_flag='0'`）1 行（id=4），`status=1`（启用）7 行；`sys_carousel_image` 总计 7 行，未逻辑删除 0 行。该差异是库中既有数据状态，本轮未修改任何业务数据，并如实写入 `e_perf.json`。
- 权限：`sys_menu` 中 `menu_id=9980, menu_name='轮播管理', perms='carousel:manage', status='0'`；`spec/permissions/registry.json` 已含 `MODULE:carousel` / `carousel:manage`，无需新增权限码或迁移。当前库中 `carousel:manage` 授给 role_id=1/3/4，role_id=5（FDE 团队）未授。
- 现有接口：`CarouselController` 原读写直接调用 `CarouselApplicationService`；写端点均 `@SaCheckPermission("carousel:manage")`，读写权限口径、返回体与错误文案在改动中保持兼容。
- Action 数量说明：任务描述写“固定 10 个 Action ID”，但实际仅枚举 9 个（list/detail/create/update/delete/image.add/image.update/image.delete/image.sort）。本轮严格按枚举与实现一致的 **9 个** 落地契约；经典 `PUT /carousel/status` 委托同一端口 `updateStatus` 并归入 `carousel.update` 事件，`POST /carousel/image/upload` 保留为经典 fileHref 登记端点（未包装为 Action）。

### 1.2 本轮完成内容

1. **双轨同源**
   - 新增 `CarouselActionPort`（carousel-application）封装读写能力；
   - 新增 `CarouselActionService`（flowengine-server）实现端口：读写全部委派既有 `CarouselApplicationService`；写方法 `@Transactional(rollbackFor=Exception.class)`，同事务写 `ai_outbox_event`（EventEnvelope）；写权限经 `D2ActionSupport.requirePermission("carousel:manage")` fail-closed；读方法校验登录 + `TenantIsolationGuard.requireTenantId()`；显式 `requestKey` 时走 `findReplay/record` 幂等；支持 dry-run 预览；
   - 新增 `CarouselActionExtension` 注册 9 个 `carousel.*` Action 执行器；
   - `CarouselController` 改写为注入 `CarouselActionPort`，保留原 URL/权限注解/DTO/`R` 包装/错误文案；`uploadImage` 原逻辑保留。
2. **契约补齐**
   - 2 个 ObjectType、9 个 Action Manifest、9 个 Policy、7 个 Event + payload schema、18 个 Action 输入输出 schema、UI Schema、Agent Manifest、242 条 Golden Set 用例、10 条 UI Parity、4 条本体规则、3 个指标、3 个术语、ADR-009 L4 删除补偿 Runbook。
3. **证据补齐**
   - `evidence/PORTAL-CAROUSEL-01/{e_trace,e_sec,e_eval,e_perf,memory_governance,e_rule_tests}.json`；
   - `evidence/BE-CAROUSEL/integration.json`（完整 PORTAL-CAROUSEL FeatureRecord，16 门禁 passed，供主控合并）；
   - 本报告与 `spec_lint.log`、离线复核日志、编译/规则/DB 校验日志。

## 2. 改动文件清单

### 2.1 Java（4 个文件）

- 新增 `flowengine-carousel-application/src/main/java/org/flowengine/application/carousel/port/CarouselActionPort.java`
- 新增 `flowengine-server/src/main/java/org/flowengine/web/service/CarouselActionService.java`
- 新增 `flowengine-server/src/main/java/org/flowengine/web/service/CarouselActionExtension.java`
- 修改 `flowengine-carousel-api/src/main/java/org/flowengine/web/carousel/CarouselController.java`（读写委托 `CarouselActionPort`）

### 2.2 Spec 契约（新增，共 67 个文件）

- Ontology：`spec/ontology/Carousel.json`、`spec/ontology/CarouselImage.json`
- Metrics：`spec/ontology/metrics/carousel.{total_count,enabled_count,image_count}.json`
- Glossary：`spec/ontology/glossary/carousel_{portal,image,style}.json`
- Rules：`spec/ontology/rules/carousel.{manage.guard,image.media_guard,image.sort.guard,ai.no_auto_delete}.json`
- Actions（9）：`spec/actions/carousel.{list,detail,create,update,delete,image.add,image.update,image.delete,image.sort}.json`
- Policies（9）：`spec/policies/carousel.*.json`（与 Action 同名）
- Events（7）+ schema（7）：`spec/events/Carousel{Created,Updated,Deleted,ImageAdded,ImageUpdated,ImageDeleted,ImageSorted}.json` 与 `spec/schema/event/carousel*.json`
- Action schema（18）：`spec/schema/action/carousel.*.input.json` 与 `.output.json`
- UI：`spec/ui/portal-carousel.json`
- Agent：`spec/agents/portal-carousel-assistant.json`（allowed 7 个 L0/L2 动作，denied 2 个 L4 删除）
- Golden Set：`spec/evals/portal-carousel-ai-native/cases.json`（242 条）
- UI Parity：`ui-parity/d8/portal-carousel.yaml`（10 条）
- Runbook：`spec/adr/ADR-009-轮播图删除补偿Runbook.md`（锚点 `carousel.delete` / `carousel.image.delete`）

### 2.3 证据与交付物

- `evidence/PORTAL-CAROUSEL-01/e_trace.json`、`e_sec.json`、`e_eval.json`、`e_perf.json`、`memory_governance.json`、`e_rule_tests.json`
- `evidence/BE-CAROUSEL/integration.json`
- `evidence/BE-CAROUSEL/REPORT.md`
- 生成/校验脚本与日志：`gen_contracts.py`、`gen_integration.py`、`_verify_carousel.py`、`verify_carousel.log`、`spec_lint_baseline.log`、`spec_lint.log`、`mvn_compile_carousel.log`、`javac_server*.log`、`mvn_compile.log`、`mvn_compile_server.log`

### 2.4 未修改的共享/禁改文件

`spec/features/registry.json`、`spec/tasks/status.json`、`spec/tasks/completed.json`、`spec/permissions/registry.json`、`scripts/ai-native/verify.py`、`spec/observability/alerts.json` 及其他并行线文件均未触碰（主控通过 `merge_integration.py` 合并 `integration.json`）。

## 3. 命令与真实结果

### 3.1 轮播图模块离线编译（成功）

```
D:\apache-maven-3.9.14\bin\mvn.cmd -q -f D:\dev\ddsoft-oa-service\pom.xml -pl flowengine-carousel-application,flowengine-carousel-api -DskipTests -o compile
```
结果：`MAVEN_EXIT=0`（日志 `evidence/BE-CAROUSEL/mvn_compile_carousel.log`）。

### 3.2 server 模块完整离线编译（被无关代码阻断）与定向 javac（成功）

- `... -pl flowengine-carousel-application,flowengine-carousel-api,flowengine-server -am ... compile`：`EXIT=1`，失败在无关模块 `flowengine-common-social`（找不到 `org.flowengine.common.core.utils/constant`），日志 `evidence/BE-CAROUSEL/mvn_compile.log`。
- `... -pl flowengine-carousel-application,flowengine-carousel-api,flowengine-server ... compile`（不带 `-am`）：`EXIT=1`，仅见无关既有文件 `ImAiWorkspaceActionExtension.java` / `StudioAiGenerationActionExtension.java` / `StudioAiSessionActionExtension.java` / `StudioDataSourceActionExtension.java` 报找不到类（本地 m2/target 依赖陈旧或并行 WIP），日志 `evidence/BE-CAROUSEL/mvn_compile_server.log`，其中 **无 Carousel 相关编译错误**。
- 为真正确认新增 server 类可编译，构建 `flowengine-server` 离线 classpath 并对 3 个源文件做定向 javac：
```
py/mvn 生成 evidence/BE-CAROUSEL/server_cp.txt（mvn dependency:build-classpath EXIT=0）
javac @evidence/BE-CAROUSEL/javac_server.args
  源文件：ActionExecutorExtension.java + CarouselActionService.java + CarouselActionExtension.java
```
结果：`JAVAC_EXIT=0`，产出 `evidence/BE-CAROUSEL/javac_server_out/org/flowengine/web/service/{ActionExecutorExtension,CarouselActionService,CarouselActionExtension}.class`；仅有 JDK 的 Lombok `sun.misc.Unsafe` 告警，无错误（日志 `javac_server_stdout.log` / `javac_server_stderr.log`）。

### 3.3 规则样例测试（真实执行）

```
py D:\dev\ddsoft-oa-service\scripts\ai-native\rule_tests_runner.py --rule carousel.manage.guard --rule carousel.image.media_guard --rule carousel.image.sort.guard --rule carousel.ai.no_auto_delete --output evidence/PORTAL-CAROUSEL-01/e_rule_tests.json
```
结果：`[rule-tests] rules=4 total=14 passed=14 failed=0 status=passed`，`EXIT=0`。

### 3.4 PostgreSQL 只读核查与性能测量

- 表结构：`information_schema.columns` 核查 `sys_carousel`（17 列）与 `sys_carousel_image`（18 列）均与 PO/契约一致（含 `del_flag`、`tenant_code`、`tenant_id` NOT NULL）。
- 数据：`sys_carousel` 总 7 行 / `del_flag='0'` 1 行 / `status=1` 7 行；`sys_carousel_image` 总 7 行 / `del_flag='0'` 0 行；`tenant_id` 全为 `'000000'`。
- Outbox 表：`ai_outbox_event` 存在，列为 `id,event_id,event_type,aggregate_type,aggregate_id,tenant_id,partition_key,payload,status,retry_count,last_error,created_at,published_at`，现有 844 行。
- 权限：`sys_menu` 查询到 `9980|轮播管理|carousel:manage|0`；`sys_role_menu` 核查 role_id=1/3/4 有 `carousel:manage`，role_id=5 无。
- `EXPLAIN (ANALYZE, BUFFERS, FORMAT JSON)` 只读实测（复刻 mapper 查询并加 `tenant_id='000000'`）：
  - list（含 image_count 子查询）：Execution Time **0.232 ms**，Planning 4.325 ms，actual rows 1，shared hit 8；
  - detail 图片列表：Execution Time **0.086 ms**，Planning 0.565 ms，actual rows 0，shared hit 7；
  - 索引：`sys_carousel_pkey`、`idx_sys_carousel_tenant_id`、`sys_carousel_image_pkey`、`idx_sys_carousel_image_carousel_id`、`idx_sys_carousel_image_tenant_id`。
  - 说明：真实样本仅 7 行/7 行，计划走 Seq Scan 属正常；结果远低于 300ms P95 预算，但不代表大表压测。8083 端口未监听（`Test-NetConnection` False），未执行在线 HTTP 并发压测。

### 3.5 spec_lint（最终日志 `evidence/BE-CAROUSEL/spec_lint.log`）

```
py D:\dev\ddsoft-oa-service\scripts\ai-native\spec_lint.py
```
结果：`EXIT=0`，首行 `[spec-lint] objects=125 actions=417 events=185 policies=340 agents=8 ui=61 features=58`，末尾 `[spec-lint] PASS`；日志中无任何 `carousel`/`PORTAL-CAROUSEL` 相关 ERROR/WARN。改动前基线 `spec_lint_baseline.log` 同为 `EXIT=0 / PASS`（计数 `objects=119 actions=390 events=165 policies=313 agents=4 ui=57 features=58`；期间并行线也在追加契约，故计数增长不完全等于本线）。共享 `registry.json` 未改，因此 `PORTAL-CAROUSEL` 尚未进入 lint 的 features 列表，待主控合并后由主控复跑。

### 3.6 离线门禁严格复核（`_verify_carousel.py`，日志 `verify_carousel.log`）

```
py D:\dev\ddsoft-oa-service\evidence\BE-CAROUSEL\_verify_carousel.py
```
真实输出摘要：
- `VERIFY_EXIT=0`；`strict gate errors: 0`；`pending: 0 waived: 0`；
- N-01～N-16：自动判定均 passed（N-07 为 attestation_only 人工声明，自动 pending、声明 passed 且证据文件存在且 status=passed，strict 复核 0 错误）；
- `schema checks: 30 files ALL OK`（9 action + 9 policy + 7 event + 2 object + ui + agent + eval）；metric/glossary/rule 共 10 个语义契约 schema 全部 OK；
- `action constraint violations: NONE`（QUERY L0/events=[]/dry_run=false；L2 requires_confirmation+dry_run；L4 approval/agent_allowed=false/ADR-009 compensation 锚点；COMMAND ttl≥86400；policy audit=true）；
- `agent_allowed actions missing from agent manifest: NONE`；`ui unknown action refs: NONE`；`eval cases: 242 unique ids: 242 actions covered: 9 missing: []`；
- `feature-record schema: OK`；`missing evidence files: NONE`；`non-passed evidence status: NONE`；runbook 两个动作锚点均存在。

### 3.7 主控合并 dry-run（只读）

```
py D:\dev\ddsoft-oa-service\evidence\ROOT-MERGE\merge_integration.py
```
输出包含 `[insert] PORTAL-CAROUSEL <- BE-CAROUSEL`，`[dry-run] pass --write to apply`（未执行 `--write`，未修改共享 registry）。

## 4. 未完成项 / 风险（如实）

1. **server 全模块离线构建未通过**：不是本轮代码问题——`-am` 卡在无关模块 `flowengine-common-social`，不带 `-am` 被无关 `ImAi*`/`Studio*` 扩展的陈旧依赖阻断；新增 server 两个类和 `ActionExecutorExtension` 已用定向 javac 编译通过（`JAVAC_EXIT=0`），Controller 与 carousel 模块用 Maven 编译通过。建议主控在完整依赖环境下再跑一次 `flowengine-server` 模块编译确认。
2. **未启动服务（8083 未监听）**：未执行真实 HTTP 端到端、运行时 Outbox 写库抽样、在线越权红队、在线模型评测与并发压测；`e_trace/e_sec/e_eval/e_perf` 均如实写明是“编译 + 规则样例真实执行 + DB 只读/EXPLAIN 实测 + 静态核对”，并在各自 `skipped` 字段列出未执行项，不声称在线通过。
3. **Action 数量口径**：任务写“10 个 Action ID”但仅枚举 9 个；本轮按 9 个枚举项与执行器实现一致落地。若主控期望第 10 个（例如 `carousel.status` 或 `carousel.image.upload` 也暴露为 Action），需补充实现与契约口径后再扩。
4. **读动作网关 RBAC 与经典 GET 的细微差异**：经典 `GET /carousel/list|detail` 任一登录用户可读；网关按 `manifest.permissions=['carousel:manage']` 做 RBAC，因此未授该权限的角色（当前库 role_id=5 FDE 团队）经网关读会被拒绝，而域服务读方法本身只校验登录+租户。root cause 是模块只有一个权限码 `carousel:manage` 且权限注册表禁改；如需完全一致，后续需引入只读权限码或调整网关策略。
5. **双 Outbox**：域服务 `CarouselActionService` 写 `ai_outbox_event`；Action Gateway 在写 Action 成功后又按 manifest `events` 写 `sys_event_outbox`（共享网关既有行为，本线未改网关）。两条事件流均已写入 `e_trace.json`，端到端消费方需知悉。
6. **URL 安全边界**：`imageUrl` / `linkUrl` 仅做非空与 `openMode` 枚举校验，未新增 URL scheme 白名单（保持存量行为，避免破坏既有相对路径数据）；`remark/description/linkUrl` 标记 sensitive、`createBy/updateBy` 标记 pii。安全评审仍建议后续补 `javascript:` 等危险协议拒绝。
7. **L4 补偿 Runbook 未演练**：`ADR-009-轮播图删除补偿Runbook.md` 为人工恢复步骤，需要 DB 备份/PITR 环境，本轮未做实际恢复演练。
8. **共享 registry/任务状态未合并**：`integration.json` 中 FeatureRecord `status="in_progress"`，`tasks=["PORTAL-CAROUSEL-01"]`；因禁改 `spec/tasks/completed.json`，主控合并时若将状态改 `done` 需同步登记 completed。
9. **生成/校验脚本提示**：`gen_contracts.py`/`gen_integration.py`/`_verify_carousel.py` 与中间日志保存在 `evidence/BE-CAROUSEL/`，仅用于复现与复核，不属于运行时产物。
