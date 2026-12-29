# F 包端口 8095 占用情况说明（2026-12-29）

## 结论

F 包**未使用 8095 端口起自己的实例**，原因是启动前发现 8095 已被非本包启动的 Java 进程占用，且该进程在测试期间持续活跃（并行会话）。为遵守“只停自己起的进程、不得误杀其他 java 进程（含 9700/8084）”的边界，F 包改用空闲的 **8096** 端口启动独立实例，证据文件统一使用 `F_8096.*` 前缀；任务要求复制的 classpath 参数文件仍按要求落为 `scripts/args-8095.txt`（与 `D:\dev\.d3-build\8084-args.txt` MD5 完全相同，纯 `-classpath` 参数，端口由 `-Dserver.port` 决定）。

## 时间线（本机时间，均为 2026-12-29）

| 时间 | 事件 | 证据 |
|---|---|---|
| 08:57:00 | 并行/前序会话用 `D:\dev\.d3-build\start_8095.py` 复制 8084 args 并以 `-Dserver.port=8095` 启动 java，PID **23712**，classpath 用 `classes-snapshot-args.txt`（8:56 冻结的 target/classes 快照） | `D:\dev\.d3-build\8095.pid`、`8095.out.log`、进程命令行（jstack 时已取证） |
| 08:58:33 | 该实例对真库应用 `V20270218_01__workflow_ai_native_governance.sql`，`flyway_schema_history.success=t` | `F_db_snapshot_before.json.flywayRecent` |
| 09:09:57 | F 包完成启动前 DB 快照（此时迁移已由前序实例应用；业务行数 54/75/0/0/0，与 PLAN 基线一致） | `F_db_snapshot_before.json` |
| 09:16:59 | 8095 占用者变为新 PID **17884**（父进程 9624，同样使用 classes-snapshot-args.txt），表明并行会话重启了 8095 | `Get-CimInstance Win32_Process` 取证 |
| 09:32:42 | F 包启动自己的实例 PID **5008**，端口 **8096**（启动前确认 8096 FREE），日志 `F_8096.out.log`/`F_8096.err.log`，pid 写入 `F_8096.pid` | `F_8096.pid`、`F_8096.out.log` |
| 09:33:28–09:46:27 | 并行 8095 会话向业务表写入 4 个请假实例/任务（进程名含“AI运行并发审批-094607”），**早于 F 包首次 HTTP 请求 09:54:52**；当时 F 的 8096 仍在 Bean 初始化（09:37 轮询未监听） | DB `create_time` 取证、`F_db_snapshot_*.json` |
| 09:54:52 | F 包 8096 登录成功（HTTP 200），随后全部 E2E/压测仅走只读 Action 与 agent run（写 fe_ai_* 运行表） | `F_http_e2e.log` |
| 10:02 前后 | 并行会话自行停止 PID 17884，8095 释放；F 包随后仅 `Stop-Process -Id 5008`，8096 释放；PID 9700（8084）全程存活未受影响 | 停服前后端口/进程核查 |

## 边界声明

- F 包**没有 kill 过 23712 / 17884 / 9700 / 26508 中任何进程**；23712、17884 均为其所属会话自行退出。
- F 包唯一停止的进程是 `F_8096.pid` 记录的 5008（启动命令行含 `-Dserver.port=8096`，停前二次核验）。
- 若主 Agent 认为必须在 8095 端口复跑，建议先与并行会话确认 8095 已无主后，再按 PLAN §0 recipe 启动；当前 8095 已空闲。
