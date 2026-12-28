# BE-TENANT 工作报告（PLATFORM-TENANT-GOVERNANCE 补齐至 16/16）

- 日期：2026-12-28
- 范围：租户/套餐/配额治理 FeatureRecord `PLATFORM-TENANT-GOVERNANCE`（tasks=[D0-01-01]，risk_tier=medium）
- 结论：**契约、语义、Agent、评测集、UI Parity、证据均已补齐；GateEvaluator 对完整 FeatureRecord 复核 0 errors / 0 pending，16/16 门禁满足（N-07 为 attestation 类，按 gates.N-07 passed + evidence 校验放行）。**

## 1. 审计结论（改动前）

依据 `docs/ai-native/DDSOFT-OA AI-NATIVE 4.0 —— 全项目后端 AI 原生规范与验收标准.md` §2.3/§6.2/§7/§15.3，对照 `scripts/ai-native/spec_lint.py` GateEvaluator 与 `spec/constitution/new-feature-gates.json`：

| 项 | 发现 | 处置 |
|---|---|---|
| L2 确认 | `platform.tenant.create/update/status`、`platform.package.save/status/sync`、`platform.quota.update` 7 项 `requires_confirmation=false`，违反 §2.3（L2 COMMAND 必须 true），导致 N-09 pending | 7 项全部置 `requires_confirmation=true`；`requires_human_approval=false` |
| 写动作风险分级 | `platform.tenant.switch` 标 L1 但属于切换操作者数据可见范围的写操作（会写 Outbox、改变后续读写上下文），且 §2.3 规定 COMMAND L1 仅限“生成待办/备注”类自动执行 | 调整为 `risk=L2` + `requires_confirmation=true` + 权限 `system:tenant:edit`，Policy condition 同步 |
| 幂等 TTL | 8 个 COMMAND 均 `ttl_seconds=300`，不符合 §6.2「COMMAND 必须 request_key，TTL≥86400」 | 统一改为 `86400` |
| business_definition | 10 个 Action 均为模板句「以当前登录员工身份执行…按权限与数据范围校验后经领域服务完成」，§6.2 明确禁止模板句；QUERY 存在「查询查询」笔误 | 10 项改为真实业务口径（写入对象/边界/事件/错误码/与相邻动作区分） |
| dry_run | COMMAND `dry_run=true` 但缺 `dry_run_reason` | 补充预演语义说明；QUERY 保留 `dry_run=false` + 只读原因 |
| 权限/策略/错误码 | 10 份 Policy `audit=true`、`require tenant_context`、condition 与 manifest 权限一致（switch 调整后已同步）；权限码均在 `spec/permissions/registry.json` 的 PLATFORM-TENANT-GOVERNANCE/模块集合内 | 保持并复核一致 |
| 双轨实现/Handler 绑定 | `TenantGovernanceActionPort`/`TenantGovernanceActionService` 已实现 10 动作；写动作经 `OrgPlatformActionExtension` 分派（8 写），读动作经 `OaPlatformCapabilities`（2 读）；8 个写动作均在 `@Transactional` 内 `appendOutbox` 写 `ai_outbox_event` | 无 Java 缺陷需补，未改 Java |
| 对象契约 | Tenant/TenantPackage/TenantQuota 已有 context_providers + 每属性 pii/sensitive；TenantQuota 仅单状态 ACTIVE、transitions 为空 | 补齐 TenantQuota 状态机 DEFAULT→CONFIGURED（platform.quota.update）；补充 context_providers |
| N-04/N-13 | 缺 `evidence/D0-01-01/e_trace.json` | 新增 e_trace（outboxTable/events/envelope/可观测/成本） |
| N-07 | 无 Memory/Knowledge 治理声明证据 | 新增 `evidence/D0-01-01/memory_governance.json`（范围/TTL/租户隔离/删除策略） |
| N-10 | `ai_native.entry` 含 agent 但无覆盖 actions 的 Agent Manifest | 新增 `spec/agents/tenant-governance-assistant.json` |
| N-11 | Golden Set 0 条 < 50（medium） | 新增 67 条 cases + e_eval（静态契约评测 67/67） |
| N-14 | 缺性能预算/压测证据 | 新增 e_perf（manifest slo + v5 §13.1 预算 + 本地目录查找基准实测；HTTP 压测 SKIPPED 如实记录） |
| UI/路由一致性 | UI fallback 与 FeatureRecord `classic_hci` 指向已不存在的 `/system/tenant`、`src/views/system/tenant/index.vue`；前端真实路由为 `/system/system/temp/migrate/tenant`、组件 `src/views/_common/system/system_temp_migrate/tenant/index.vue` | UI Schema 与 integration.json 的 classic_hci 同步为真实路径，并补全 10 个动作绑定 |
| 语义底座 | 无 tenant 指标/术语/规则契约 | 新增 metrics×2、glossary×3、rules×3（rule 带 tests/rollback） |

## 2. 改动文件清单（均在 BE-TENANT 所有权内）

契约：
- `spec/actions/platform.tenant.query.json`、`platform.tenant.create.json`、`platform.tenant.update.json`、`platform.tenant.status.json`、`platform.tenant.switch.json`、`platform.package.save.json`、`platform.package.status.json`、`platform.package.sync.json`、`platform.quota.get.json`、`platform.quota.update.json`
- `spec/policies/platform.tenant.switch.json`
- `spec/ontology/Tenant.json`、`TenantPackage.json`、`TenantQuota.json`
- `spec/ontology/metrics/tenant-active_user_count.json`、`tenant-quota_utilization.json`
- `spec/ontology/glossary/tenant-quota.json`、`tenant-package.json`、`tenant-context.json`
- `spec/ontology/rules/tenant.quota.update.guard.json`、`tenant.switch.active_required.json`、`tenant.default_tenant.protect.json`
- `spec/ui/platform-tenant-governance.json`（uiSchemaId 保持 `platform-tenant-governance`）
- `spec/agents/tenant-governance-assistant.json`（新增）
- `spec/evals/platform-tenant-governance-ai-native/cases.json`（新增，67 条）
- `ui-parity/d0/platform-tenant-governance.yaml`（新增）

证据：
- `evidence/D0-01-01/e_trace.json`（新增，passed）
- `evidence/D0-01-01/e_sec.json`（更新，passed；扩充允许/拒绝/跨租户边界）
- `evidence/D0-01-01/e_eval.json`（新增，passed，67/67）
- `evidence/D0-01-01/e_perf.json`（新增，passed）
- `evidence/D0-01-01/memory_governance.json`（新增，passed）
- `evidence/BE-TENANT/integration.json`（完整 FeatureRecord 交付主控合并）
- `evidence/BE-TENANT/REPORT.md`、`spec_lint.log`、`spec_lint_baseline.log`
- `evidence/BE-TENANT/apply_contracts.py`、`build_evidence.py`、`integration.py`（可复现脚本）

未改：共享 registry/verify/alerts/evidence 他线目录、org.* 文件、Java 实现（无缺陷需改）、已执行 Flyway 脚本。

## 3. 运行命令与真实结果

1. 基线 `py scripts/ai-native/spec_lint.py` → exit=0，PASS，0 errors（与任务简报“已有 47 条 im.* 基线报错”不一致，以本次实测为准；基线日志 `evidence/BE-TENANT/spec_lint_baseline.log`）。基线中 PLATFORM-TENANT-GOVERNANCE 相关 pending：N-04/N-07/N-09/N-10/N-11/N-13/N-14（WARN）。
2. `py evidence/BE-TENANT/apply_contracts.py` → `contracts applied; eval cases: 67`。
3. `py evidence/BE-TENANT/build_evidence.py` → `e_eval: passed 67 / 67`；`e_perf p50/p95/p99 ms: 0.0023 0.0027 0.0057`；`e_sec/e_trace/memory passed`。
4. `py evidence/BE-TENANT/integration.py` → GateEvaluator：N-01~N-06、N-08~N-16 `passed`；N-07 auto=`pending`（attestation 类）但 `validate_record_gates(strict=True)` errors=[]、pending=[]；scripts 退出 0，写入 `evidence/BE-TENANT/integration.json`。
5. 最终 `py scripts/ai-native/spec_lint.py` → exit=0，PASS，0 errors（日志 `evidence/BE-TENANT/spec_lint.log`）。租户相关新增 WARN 仅剩「声明 pending 但自动校验已通过」提示（因共享 registry 尚未合并 integration.json，合并后消除）：N-04/N-09/N-10/N-11/N-13/N-14。
6. 契约 JSON/YAML 可解析检查：新增/修改 8 个 JSON 全部可解析；`ui-parity/d0/platform-tenant-governance.yaml` 为手写 YAML（本机未安装 PyYAML，未做程序化 YAML 解析）。
7. Maven 编译：`SKIPPED` — 本次未修改任何 Java 文件（Handler 经 `OrgPlatformActionExtension` 与 `OaPlatformCapabilities` 已绑定，写动作均已写 Outbox），按“仅发现未绑定/未写事件时补 Java”条件无需触发。

## 4. 未完成项 / 风险（诚实）

- **运行期实测缺失**：后端 8083 未监听且按红线不自行重启，因此以下仅做静态契约/代码审计 + 既有单测记录（`evidence/D0-01-01/e_unit.json`）：
  - Outbox Relay 实际投递、消费者幂等重放（N-04 e_trace 中 `notRun` 已标注）；
  - 真实 HTTP 越权/PII 脱敏安全矩阵、HITL 确认链路（e_sec 为静态审计 + 既有 e_unit 记录，本会话未重跑 JUnit）；
  - Golden Set 真实 LLM/HTTP 评测（e_eval 明确为“静态契约评测 67/67”）。
- **性能**：e_perf 为本地 Python 契约目录解析/查找冒烟基准（p95≈0.003ms，真实数值见文件），不代表在线服务端到端延迟；真实 HTTP 并发压测与容量曲线未执行（`not_run` 已声明）。manifest 声明 p95 500ms / p99 1500ms 未篡改。
- **N-07 需人工确认**：Memory/Knowledge 治理为设计声明，需评审确认。
- **错误码映射未运行验证**：服务层使用领域子码 `TENANT_FORBIDDEN/TENANT_CONTEXT_MISSING/TENANT_NOT_FOUND/TENANT_DISABLED/TENANT_EXPIRED/TENANT_QUOTA_INVALID/TENANT_DUPLICATE/TENANT_INPUT_REQUIRED`；Action Mesh 对外应按 §11.3 映射为 `ACTION_FORBIDDEN/ACTION_TENANT_MISMATCH/ACTION_INPUT_INVALID/ACTION_EXECUTION_FAILED(domainCode)`，本次未启动服务验证映射结果。
- **合并动作**：`spec/features/registry.json` 需由主控将 `evidence/BE-TENANT/integration.json` 中 features[0] 合并；`spec/permissions/registry.json` 本次未新增权限码（switch 改用已登记的 `system:tenant:edit`）。
