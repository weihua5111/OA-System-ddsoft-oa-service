# 覆盖率口径说明（coverage.py 实测与语义边界）

> 对应 v5.2 B.6 #6（覆盖率语义）与第 4.2 节。本文只记录只读运行结果与口径问题，不修改 `coverage.py`。

## 1. 实际运行记录

**命令**：`py scripts/ai-native/coverage.py`（未加 `--output` / `--strict`，只读；PowerShell 5.1，Python 3.14.10）

**运行时间**：报告内 `generatedAt = 2026-12-24T18:09:57+08:00`；本地实测耗时约 **80.1s**；退出码 **0**

> 快照说明：本次运行后，并行会话于 18:12 在 `spec/features/registry.json` 新增 `D8-COMMUNITY`（入册 feature 变 5 条）并新增 `evidence/D8-02-01`；下文所有数字均为 `generatedAt` 时点快照，复跑会变化，须以新报告并附新 `generatedAt` 为准。

**实际输出**：

```text
[coverage] features=4 core=3 endpoints=14/5533 permissions=1686/1686 tables=11/1120
[coverage] AI-Native score=100.0 action=1.0 object=1.0 policy=1.0 event=1.0 parity=1.0 aiEntry=1.0
[coverage] permissionRegistry total=1686 featureBound=1686 policyBound=1686 dataScopeBound=1686 unmapped=0 unknown=0
[coverage] PASS
```

**同一时点 `compute_coverage()` 的关键字段**：

| 字段 | 数值 |
|---|---|
| `ok` | `true` |
| `inventory.endpoints` | 5533 |
| `inventory.permissions` | 1686 |
| `inventory.tables` | 1120 |
| `inventory.frontendViews` | 2712 |
| `features.total` / `registered` / `core` | 4 / 4 / 3 |
| `features.mappedEndpoints` | 14（缺口 5519） |
| `features.mappedPermissions` | 1686（缺口 0） |
| `features.mappedTables` | 11（缺口 1109） |
| `aiNative.score` | 100.0（action/object/policy/event/parity/aiEntry 全为 1.0） |
| `lintErrors` | `[]` |

`features.scopeNote` 原文：`Wave 0 records the golden slice; full inventory mapping is tracked as Wave 1 debt.`

## 2. 分母来源与扫描时间

`coverage.py` 在内存中调用 `inventory.build_inventory(root, web_root)` 实时扫描，**不读** `spec/inventory/current.json`：

| 分母 | 扫描方式（`scripts/ai-native/inventory.py`） | 本次取值 |
|---|---|---|
| endpoints | 遍历 `flowengine-*/**/*.java`（排除 `target`、`test`），仅含 `@RestController`/`@Controller` 的文件；类级 `@RequestMapping` + 方法级 `@(Get\|Post\|Put\|Delete\|Patch)Mapping` 拼路径 | 5533 |
| permissions | 遍历 `flowengine-*/**/*.java`（排除 `target`、`test`）匹配 `@SaCheckPermission("...")` | 1686 |
| tables | `script/ddl/postgresql/migrations/**/*.sql` 匹配 `CREATE TABLE [IF NOT EXISTS] <name>` | 1120 |
| frontendViews | 仓库外同级目录 `D:\dev\ddsoft-oa-web\src\views\**\*.vue`（默认 `root.parent / "ddsoft-oa-web"`；本次存在） | 2712 |

**扫描时间与可追溯性**：
- 报告中只有 `generatedAt`（生成结束时刻，2026-12-24T18:09:57+08:00），**没有**扫描开始/结束区间、git commit、inventory 快照 mtime 或扫描参数记录。
- `inventory.py` 的 `--output` 默认会写 `spec/inventory/current.json`，但 `coverage.py` 走内存扫描，因此实时分母可能与磁盘上的 `current.json` 不同。
- `permissions` 的已映射集合（`mapped_permissions`）先取自 4 条 feature 的 `classic_hci.permissions`，随后把 `spec/permissions/registry.json` 中全部 1686 条权限码并入，因此 `permissions=1686/1686`、`unmapped=0` 是**构造结果**，不代表 4 条 feature 覆盖了 1686 个权限；`permissionRegistry.featureBound=1686` 只判断每条登记项有非空 `feature_id` 字段，并未与 `spec/features/registry.json` 的 4 条 feature 交叉核对。

### 当前三套分母对照（未归零）

| 来源 | 时点/依据 | endpoints | permissions | tables | frontendViews |
|---|---|---|---|---|---|
| `coverage.py` 实时扫描（本文） | `generatedAt 2026-12-24T18:09:57+08:00` | 5533 | 1686 | 1120 | 2712 |
| `spec/inventory/current.json` | 文件 mtime `2026-12-24 05:47:29` | 5455 | 1685 | 1095 | 2712 |
| `spec/permissions/registry.json` | 顶层 `total`，mtime `2026-12-24 14:11:47` | — | 1686（`coreMapped=43`） | — | — |
| `evidence/D0-02-02/summary.json` | `verifiedAt 2026-12-24T05:50:45+08:00`，自述 `1685/1685 mapped` | — | 1685 | — | — |
| v5.2 B.6 #1 引用的旧值 | 文档撰写时点 | 覆盖 4 / 发现 4441（inventory 4025） | 覆盖 3 / 1381→1376 | 覆盖 8 / 1095（inventory 1093） | 2712 |

结论：**分母仍未统一**——实时扫描（5533/1686/1120）与 `current.json` 快照（5455/1685/1095）因并行改动/快照陈旧不一致；权限侧存在 1685 与 1686 两个值。只读调用 `wave0_gate.g_denominators()` 观察到的 G7 当前为 `RED`（`权限分母出现 2 个不同取值：[1685, 1686]`），需在统一扫描快照/权限注册表后再复跑。

## 3. `AI-Native score=100.0 PASS` 的口径问题

**计算公式（`coverage.py`）**：

```text
score = 100 * (0.25*action + 0.15*object + 0.15*policy + 0.15*event + 0.15*parity + 0.15*aiEntry)
```

六个分子/分母**全部只取自已入册且 `priority=P0` 的 feature 自身声明的字段**（本次 `core=3`，已入册总数 `registered=4`）：

- `action`：core feature 声明的 `actions` 中，`spec/actions/*.json` 存在且带 `input_schema` 的比例；
- `object`：core feature 声明的 `object_types` 在 `spec/ontology/*.json` 中存在的比例；
- `policy` / `event`：core feature 声明的 `policies` / `events` 与已注册 id 的匹配比例；
- `parity`：core feature 声明的 `parity_cases` 文件存在比例；
- `aiEntry`：core feature 有 `ai_native.intents` 且 `ui_schema` 文件存在的比例。

因此 `score=100.0` 只说明：**这 3 条 P0 feature 自己声明的契约互相齐全**，是一个自证闭环；它**不度量**自动发现的 5533 个端点、1120 张表、2712 个前端视图，也不度量传统工作台/权限全集的映射程度。同一份报告中 `endpoints=14/5533`、`tables=11/1120` 就是反证。

**禁止单独引用 score**。按 v5.2 B.6 #6 要求，任何报告必须同时给出「已入册 feature 数 / 自动发现功能项总数」及扫描时间。本次口径为：

- 已入册 feature：**4**（P0 核心 **3**）
- 自动发现存量：**5533** 个端点、**1686** 个权限码、**1120** 张表、**2712** 个前端视图（无单一「功能项总数」字段，端点/视图/表分别计量）
- 已入册 feature 相对存量：feature 声明 API 映射 **14/5533 = 0.25%**；表映射 **11/1120 = 0.98%**；权限 **1686/1686 = 100%（构造值，见上节，不可作成绩）**；前端视图 **无映射统计**（coverage 未将 `classic_hci.component` 与 2712 个视图比对）

**PASS 的判定条件**（`coverage.py:main`）：`report["ok"]` 为真且未触发 `--strict` 缺口。`ok` 仅要求 lint 通过、`core_features` 非空、权限注册表字段齐全、未映射权限为空；**端点与表缺口默认不阻断 PASS**。若加 `--strict`，按 `gaps`（endpoints 5519、tables 1109），会打印 STRICT GAP 并退出 1（本次未重复跑 80s 扫描，结论依据代码判定逻辑与报告 `gaps` 字段）。

## 4. 与 v5.2 第 4.2 节的差距

- 第 4.2 节要求覆盖率报告写入 `evidence/coverage/summary.json`；当前仓库**无** `evidence/coverage/` 目录，`coverage.py` 只有显式 `--output` 才落盘。本轮按只读要求未生成该文件。
- 第 4.2 节的整体功能覆盖率（已注册且映射到任务的功能项 / 自动发现功能项总数 ≥98%）目前未达：仅有 4 条 feature 入册，黄金切片之外仍是 Wave 1 债务（`features.scopeNote` 自述）。
- v5.2 B.8 已将端点/权限/表/视图覆盖率列为**观测项（不作为成绩）**；引用 `score=100.0 PASS` 时必须附带上述分母与限定语，否则属虚假达标。

## 5. 复跑方式

```powershell
py scripts/ai-native/coverage.py            # 终端摘要（约 80s）
py scripts/ai-native/coverage.py --json     # 机器可读完整报告（含 gaps 与 generatedAt）
py scripts/ai-native/coverage.py --strict   # 任一端点/表/权限缺口即失败
```

复跑时请以输出/报告中的 `generatedAt` 作为扫描时间，并与 `spec/inventory/current.json` 的 mtime 一并记录；并行会话改动代码或迁移会让分母变化。
