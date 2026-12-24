# Windows 等价命令入口一致性检查

> 对应 v5.2 B.6 #5：本机（Windows PowerShell，无 bash/WSL）需提供 `verify.cmd` / `py scripts/ai-native/verify.py`
> 等价入口，且两者结果一致。本轮**只检查、记录差异与建议，不修改任何 `.cmd` / `.py`**。

## 1. 环境事实（实测）

| 项 | 实测结果 |
|---|---|
| Shell | Windows PowerShell 5.1.26100.10248 |
| `py` | `C:\Users\45113\AppData\Local\Programs\Python\Launcher\py.exe` → `Python 3.14.10`，退出码 0 |
| `python` | `C:\Users\45113\AppData\Local\Microsoft\WindowsApps\python.exe`（Store 占位）→ 无输出，退出码 **9009** |
| `python3` | `C:\Users\45113\AppData\Local\Microsoft\WindowsApps\python3.exe`（Store 占位）→ 无输出，退出码 **9009** |
| `make` | 未安装（`Get-Command make` 为空） |
| `bash` | `C:\WINDOWS\system32\bash.exe`（WSL relay）→ `execvpe(/bin/bash) failed: No such file or directory`，退出码 1 |

因此本机可用的 Python 入口只有 `py`；Makefile（`PYTHON ?= python3`，且用 `test -n` 等 POSIX 语法）无法在本机直接执行。

## 2. 现有 `.cmd` 清单与内容

`scripts/ai-native/` 下共 3 个 `.cmd`：

| 文件 | 实际内容 | 对应 `.py` |
|---|---|---|
| `scripts/ai-native/spec-lint.cmd` | `python "%~dp0spec_lint.py" %*` | `spec_lint.py` |
| `scripts/ai-native/coverage.cmd` | `python "%~dp0coverage.py" %*` | `coverage.py` |
| `scripts/ai-native/verify.cmd` | 无参时打印 `Usage: verify.cmd TASK_ID` 并退出 1；有参时 `python "%~dp0verify.py" --task %1` | `verify.py` |

## 3. 实际执行结果

均从仓库根 `D:\dev\ddsoft-oa-service` 执行。

### 3.1 `.cmd` 入口（实测）

| 命令 | 输出 | 退出码 | 结论 |
|---|---|---|---|
| `.\scripts\ai-native\spec-lint.cmd` | （空） | **9009** | 失败：`python` 不可用 |
| `.\scripts\ai-native\coverage.cmd` | （空） | **9009** | 失败：`python` 不可用 |
| `.\scripts\ai-native\verify.cmd`（无参数） | `Usage: verify.cmd TASK_ID` | **1** | 用法守卫生效（但未触达 Python） |
| `.\scripts\ai-native\verify.cmd GS-03` | （空） | **9009** | 失败：`python` 不可用 |

### 3.2 对应 `.py` 入口（实测，只读 / 不写 evidence）

| 命令 | 关键输出 | 退出码 | 耗时 |
|---|---|---|---|
| `py scripts/ai-native/spec_lint.py` | `[spec-lint] objects=12 actions=43 events=35 policies=41 agents=1 ui=3 features=4` / `[spec-lint] PASS` | 0 | <1s |
| `py scripts/ai-native/coverage.py` | `[coverage] features=4 core=3 endpoints=14/5533 permissions=1686/1686 tables=11/1120` / `AI-Native score=100.0 …` / `PASS` | 0 | 约 80.1s |
| `py scripts/ai-native/verify.py --task GS-03 --no-evidence` | `PASS spec-lint` / `PASS coverage` / `PASS generator-smoke` / `[verify:GS-03] PASSED` | 0 | 约 80s |
| `py scripts/ai-native/verify.py --task __NOPE__ --no-evidence` | `no verifier profile for __NOPE__` | 2 | <1s |

说明：`verify.py` 默认会写 `evidence/<TASK>/summary.json`；为遵守「不改写任何 `evidence/*/summary.json`」红线，
本次用 `--no-evidence` 验证其检查链路可跑通，未覆盖 evidence。`verify.cmd` 本身不支持 `--no-evidence`。

## 4. 等价性差异

### A. 解释器不可用（阻断性，导致全部 `.cmd` 跑不通）
- 三个 `.cmd` 都硬编码 `python`；本机 `python` 是 WindowsApps 占位，退出码 9009，脚本体未执行。
- `Makefile` 与旧 `spec/README.md` 同样写 `python3` / `python`，本机均不可用（旧 README 已更新为 `py`；Makefile 未改）。
- CI（`.github/workflows/ai-native-gates.yml`，`ubuntu-latest`）用 `python3` 直接运行 `.py`，不受此问题影响。

### B. 参数透传不一致
- `spec-lint.cmd` / `coverage.cmd` 使用 `%*`，全量透传参数，修好解释器后与 `.py` 等价
  （如 `coverage.cmd --strict` 可透传）。
- `verify.cmd` 只取第一个参数并改写成 `--task %1`：
  - 不支持附加开关：`verify.cmd GS-03 --no-evidence` 会丢弃 `--no-evidence`（比 `py verify.py --task GS-03 --no-evidence` 语义窄）；顺序写成 `verify.cmd --no-evidence GS-03` 会被错拼成 `--task --no-evidence`，argparse 报错。
  - 多余位置参数被静默忽略（`verify.cmd GS-03 extra` 仍执行 GS-03）；直接跑 `verify.py` 会因未知参数退出 2。
  - 不支持 `--task GS-03` 写法（会拼成 `--task --task`）。
  - 无参时退出 1 并打印自定义 Usage；`py verify.py` 无参由 argparse 退出 2。属轻微行为差异。

### C. 与 Makefile 目标覆盖不一致
- Makefile 目标：`spec-lint`、`inventory`、`coverage`、`verify`、`new-feature`、`ai-native-tests`。
- `.cmd` 仅有 `spec-lint.cmd`、`coverage.cmd`、`verify.cmd`；缺 `inventory.cmd`、`new-feature.cmd`、`ai-native-tests.cmd`。
- Makefile 的 `inventory` 会写 `spec/inventory/current.json`，`.cmd` 无对应入口；`new-feature` 传 `$(ARGS)` 原样参数，`.cmd` 无对应入口；`ai-native-tests` 对应 `py -m unittest discover -s scripts/ai-native/tests -p "test_*.py" -v`，无 `.cmd` 包装。
- `make verify TASK=GS-03` 调 `verify.py --task GS-03`，与修好解释器后的 `verify.cmd GS-03` 等价（单参数场景）。

## 5. 建议（未实施，供后续任务或由 `scripts/ai-native` 所有者决定）

1. **统一解释器调用**：将 3 个 `.cmd` 的 `python` 改为 `py -3`（本机实测可用）；
   如需兼容装了 `python` 的机器，可在 `.cmd` 内探测：
   ```bat
   @echo off
   setlocal
   where py >nul 2>nul && (set "PY=py -3") || (set "PY=python")
   %PY% "%~dp0coverage.py" %*
   exit /b %ERRORLEVEL%
   ```
2. **修正 `verify.cmd` 参数透传**：保留无参用法提示，但把第一个参数后的其余参数继续透传，例如：
   ```bat
   @echo off
   setlocal
   if "%~1"=="" (
     echo Usage: verify.cmd TASK_ID [--no-evidence]
     exit /b 1
   )
   set "TASK=%~1"
   shift
   %PY% "%~dp0verify.py" --task "%TASK%" %*
   exit /b %ERRORLEVEL%
   ```
   使 `verify.cmd GS-03 --no-evidence` 与 `py scripts/ai-native/verify.py --task GS-03 --no-evidence` 退出码与输出一致。
3. **补齐缺失入口或明确只走 `py`**：为 `inventory` / `new-feature` / `ai-native-tests` 提供 `.cmd`，
   或在 `scripts/ai-native/README.md`（旧文档仍写 `python`）与 `spec/README.md` 统一规定 Windows 用 `py`；
   `Makefile` 可加 `PYTHON ?= py -3` 的 Windows 提示或保留 CI 用 `python3`。
4. **加一致性门禁**：在 CI 或本地自测中比对 `.cmd` 与 `.py` 对应命令的输出/退出码（至少对 `spec_lint.py`
   和 `coverage.py`），避免再次出现硬编码解释器漂移。

## 6. 复现命令

```powershell
# .cmd 实测（会复现 9009）
.\scripts\ai-native\spec-lint.cmd; $LASTEXITCODE
.\scripts\ai-native\coverage.cmd; $LASTEXITCODE
.\scripts\ai-native\verify.cmd; $LASTEXITCODE
.\scripts\ai-native\verify.cmd GS-03; $LASTEXITCODE

# 对应 .py 实测
py scripts/ai-native/spec_lint.py; $LASTEXITCODE
py scripts/ai-native/coverage.py; $LASTEXITCODE
py scripts/ai-native/verify.py --task GS-03 --no-evidence; $LASTEXITCODE
```
