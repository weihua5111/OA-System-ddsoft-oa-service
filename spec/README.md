# spec/ 规范包说明（契约格式、Schema 与门禁前置条件）

> 对应 v5.2 B.6（W0-03 口径与状态统一）与 B.13（P-1 / P-7）。
> 本目录是 DDSOFT OA AI-Native 契约的机器可读事实来源；本文只记录决定、现状与验证结果，不改动契约内容。

## 1. 契约格式：统一为 JSON（不迁移 YAML）

**决定**：按 v5.2 B.13 **P-1 建议默认**，保持 **JSON**，不向 YAML 全量迁移。

- 仓库现状：`spec/` 下所有契约文件均为 `*.json`（`ontology/`、`actions/`、`events/`、`policies/`、`agents/`、`ui/`、`evals/`、`perf/`、`features/registry.json`、`schema/*.schema.json`）。
- v5.0 / v5.2 正文中的 YAML 示例（`registry.yaml`、`ontology/*.yaml`、`cases.yaml`、`perf/*.yaml`）只作语义示意；实际落盘以 JSON 为准。
- 现有工具链（`scripts/ai-native/spec_lint.py`、`coverage.py`、`verify.py`、`new_feature.py`、`common.py`）均按 JSON 加载，全量迁移到 YAML 无业务收益且会破坏引用与门禁。
- 编码：UTF-8（无 BOM）；缩进 2 空格；换行 LF（由 `common.dump_json` 写出）。

### 目录约定

| 路径 | 内容 | 校验入口 |
|---|---|---|
| `spec/schema/` | 12 个 JSON Schema（见下节） | `spec_lint.py` |
| `spec/ontology/` | ObjectType 契约；`metrics/`、`glossary/`、`rules/` 语义契约 | `spec_lint.py` |
| `spec/actions/` | Action Manifest | `spec_lint.py` |
| `spec/events/` | Event Contract | `spec_lint.py` |
| `spec/policies/` | Policy-as-Code | `spec_lint.py` |
| `spec/agents/` | Agent Manifest | `spec_lint.py` |
| `spec/ui/` | UI Schema | `spec_lint.py` |
| `spec/evals/`、`spec/perf/` | 评测套件 / 性能预算 | `spec_lint.py`（可选目录，存在即校验） |
| `spec/features/registry.json` | 功能注册表（FeatureRecord 数组；本轮快照 5 条） | `spec_lint.py` |
| `spec/tasks/status.json` | **单一任务状态源**，由 `scripts/ai-native/status_source.py` 生成 | `status_source.py --check` |
| `spec/tasks/completed.json` | 过渡期旧状态文件；`spec_lint.py` / `wave0_gate.py` 仍只读它 | — |
| `spec/constitution/` | 架构宪法 | — |
| `spec/adr/` | 架构决策记录 | — |
| `spec/tasks/locks/` | 多 Agent 任务锁 | — |
| `spec/inventory/`、`spec/permissions/`、`spec/mapping/`、`spec/security/` | 扫描基线、权限注册表、映射、安全基线 | 各脚本只读 |

## 2. JSON Schema 位于 `spec/schema/`

共 12 个 Schema，与 `spec_lint.py` 的 `DIR_SCHEMAS` / 语义契约映射如下：

| Schema 文件 | 校验对象 |
|---|---|
| `object-type.schema.json` | `spec/ontology/*.json`（`object_type`） |
| `metric.schema.json` | `spec/ontology/metrics/*.json`（`metric`） |
| `glossary.schema.json` | `spec/ontology/glossary/*.json`（`term`） |
| `rule.schema.json` | `spec/ontology/rules/*.json`（`rule`） |
| `action-manifest.schema.json` | `spec/actions/*.json`（`action`） |
| `event.schema.json` | `spec/events/*.json`（`event`） |
| `policy.schema.json` | `spec/policies/*.json`（`policy`） |
| `agent-manifest.schema.json` | `spec/agents/*.json`（`agent`） |
| `ui-schema.schema.json` | `spec/ui/*.json`（`uiSchemaId`） |
| `eval-case.schema.json` | `spec/evals/**/*.json`（`suite`） |
| `perf-budget.schema.json` | `spec/perf/*.json`（`scenario`） |
| `feature-record.schema.json` | `spec/features/registry.json` 的每一项 |

校验器为 `scripts/ai-native/common.py` 的 `validate_schema()`（纯标准库，支持
`type`、`const`、`enum`、`minLength`、`pattern`、`minimum`、`maximum`、`minItems`、
`items`、`required`、`properties`、`additionalProperties`）。当前 12 个 Schema 未使用
`$ref` / `allOf` / `oneOf` / `anyOf` / `patternProperties` 等未实现关键字。

## 3. 「3.10 未知字段直接失败」生效前需要做什么

v5.2 §3.10 要求：`spec/schema/` 提供 JSON Schema，CI 校验全部契约，**任何未知字段直接失败**。
当前状态与差距（2026-12-24 扫描 `spec/schema/*.schema.json`）：

**已具备**
- 12 个 Schema 的**顶层**都已声明 `"additionalProperties": false`，`validate_schema()` 能拒绝顶层未知字段
  （`scripts/ai-native/tests/test_ai_native.py` 的 `test_validator_rejects_missing_and_extra_fields` 覆盖）。
- 当前全量契约跑 `spec_lint.py` 为 PASS（顶层无未知字段）。

**仍缺（嵌套对象未闭合，未知字段会被静默放行）**
- 缺 `additionalProperties` 的嵌套对象（11 处）：
  - `action-manifest`：`rate_limit`
  - `agent-manifest`：`kpi`
  - `eval-case`：`cases[].expected`、`cases[].thresholds`
  - `metric`：`source`、`test_cases[]`
  - `perf-budget`：`dataset`
  - `rule`：`scope`、`tests[]`、`rollback`
  - `ui-schema`：`components[]`
- 显式放开（1 处）：`perf-budget.steps[]` 为 `"additionalProperties": true`，与 3.10 冲突。
- 动态键映射（1 处，需显式约定）：`ui-schema.bindings` 为 `"additionalProperties": {"type": "string"}`，
  键名不固定但值受约束；应保留并在文档中声明为受控字典，而非视为未知字段漏洞。

**生效前 checklist（按顺序）**
1. **补齐嵌套 Schema**：为上述 11 处补 `"additionalProperties": false`；`perf-budget.steps[]` 改为 `false`
   （或把允许的扩展键写进 `properties`）；为 `ui-schema.components[]` 定义组件白名单字段。
2. **补校验器回归用例**：现有自测只验证顶层未知字段；增加嵌套未知字段必须失败的用例，并对 12 类
   Schema 各构造一例。
3. **扩大校验覆盖面**：`spec_lint.py` 已覆盖 ontology（含 metrics/glossary/rules）/actions/events/
   policies/agents/ui/evals/perf/features；尚未纳管的机器可读文件包括 `spec/tasks/status.json`、
   `spec/tasks/completed.json`、`spec/permissions/registry.json`、`spec/inventory/current.json`、
   `spec/tasks/locks/*.lock`。3.10 生效前需为其补 Schema 并纳入 lint，或明确标注为「非契约运行产物、不受 3.10 约束」。
4. **同步文档与生成器**：v5.0/v5.2 的 YAML 示例按 P-1 默认加注「以 JSON 为准 / 改写为 JSON」；
   生成类脚本（`new_feature.py`、`d8_contracts.py`、`generate_d002_contracts.py`）继续只产出 JSON。
5. **CI 顺序**：先补齐 1～3 并让 `spec_lint.py` 与 `tests/` 全绿，再在 CI（`.github/workflows/ai-native-gates.yml`）
   打开「未知字段即失败」；开关生效前用现有全部契约全量复跑一次，确认无历史未知字段。

## 4. 单一状态源（B.6 #2 / P-7）

`spec/tasks/status.json` 由 `scripts/ai-native/status_source.py` 生成，输入只读：

- `evidence/` 目录（排除 `templates/`、`W0-GATE/`）
- `evidence/<TASK>/summary.json`（`status`、`evidenceGrade`、`verifiedAt` / `gradedAt`）
- `spec/features/registry.json`（`tasks` → feature 归属、`status` 对照）

用法：

```powershell
py scripts/ai-native/status_source.py            # 生成/刷新 spec/tasks/status.json
py scripts/ai-native/status_source.py --check    # 校验现有文件是否与输入一致，漂移退出码 1
```

字段：顶层 `schemaVersion`、`generatedBy`、`generatedAt`、`sources`、`summary`、`tasks`、`features`；
每个任务含 `id`、`status`、`evidenceDir`、`evidenceGrade`、`feature`、`updatedAt`。
生成结果除 `generatedAt` 外幂等。`--check` 忽略 `generatedAt`。

本轮生成结果（`generatedAt=2026-12-24T18:12:32+08:00`，已含并行会话新增的 `D8-02-01`）：
`tasks=31`、`passed=31`、`pending=0`、`missingSummary=0`、`byGrade={E-A:4, E-B:14, E-C:4, unset:9}`、
`registryTasksWithoutEvidence=[]`。
说明：`unset=9`（D1-03-01/02/03、D1-05-01/02、D1-06-01/02、D8-01-01、D8-02-01）是输入 `summary.json`
当前尚未写入 `evidenceGrade`（另一会话正在更新 `evidence/`），生成器如实反映，不代填。
另：`COLLAB-TASK-WORKBENCH` 在 `registry.json` 中 `status=in_progress`，但 `GS-01`、`GS-02`
证据均为 `passed`，状态源派生为 `done`（`features[].status=done` / `registryStatus=in_progress`）；
按 P-7 后续应由 `status.json` 回写 `registry.status` 与文档勾选（本轮未改 `registry.json` 与文档）。

## 5. 命令入口（Windows / CI）

Windows 本机只有 `py`（Python Launcher），没有可用的 `python` / `python3` / `make` / bash；
`scripts/ai-native/*.cmd` 当前硬编码 `python`，实测退出码 9009（详见 `spec/cmd-entrypoints.md`）。
以下命令均可用：

```powershell
py scripts\ai-native\spec_lint.py
py scripts\ai-native\inventory.py
py scripts\ai-native\coverage.py
py scripts\ai-native\half_done_scan.py --paths spec scripts\ai-native
py -m unittest discover -s scripts\ai-native\tests -p "test_*.py"
py scripts\ai-native\verify.py --task GS-03
py scripts\ai-native\verify.py --task D10-09-01
py scripts\ai-native\status_source.py --check
```

Linux CI / Make（需 bash 与 `python3`）：

```bash
make spec-lint
make inventory
make coverage
make verify TASK=GS-03
make verify TASK=D10-09-01
```

## 6. 新功能骨架

```powershell
py scripts\ai-native\new_feature.py `
  --feature-id CRM-DEMO `
  --domain D4 `
  --name "演示功能" `
  --object-type DemoFeature `
  --route /crm/demo `
  --component src/views/crm/demo/index.vue `
  --permissions "crm:demo:add" `
  --owner crm-team
```

Generated skeletons must pass `spec_lint.py` before implementation starts.

## 7. 验证（实际运行）

**命令**：`py scripts/ai-native/spec_lint.py`（只读，运行于 2026-12-24 18:12，PowerShell 5.1）

**退出码**：0

**实际输出**：

```text
[spec-lint] objects=13 actions=47 events=38 policies=45 agents=1 ui=4 features=5
[spec-lint] PASS
```

**补充验证**
- `py scripts/ai-native/status_source.py --check`：`CHECK PASS: tasks=31 passed=31 grades=4/14/4 unset=9 (generatedAt ignored)`，退出码 0。
- 漂移检测实测：并行会话在 18:12 新增 `D8-02-01` 后，旧 `status.json` 运行 `--check` 退出 1 并列出 7 处差异；重新生成后恢复 PASS。
- `py scripts/ai-native/coverage.py`：PASS，退出码 0（约 80s），口径见 `spec/coverage-semantics.md`。
- `.cmd` 入口实测与差异见 `spec/cmd-entrypoints.md`。

> 注：仓库存在并行会话改动 `spec/` 与 `evidence/`，上述计数与 `status.json` 为运行时点快照；复跑即可刷新。
