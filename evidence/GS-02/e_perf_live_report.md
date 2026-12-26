# GS-02 E-PERF Live Report（真实 in-flight 持续压测）

- **真达标状态：未满足**（status=`measured`，measuredBudgetsPassed=`False`；不替代 baseline，`summary.json.baseline` 与 `evidenceGrade` 未改动）
- 产出方式：`scripts/ai-native/live_gs02_perf.py`（非 verify.py true-perf；真达标要求 verify 产出）
- 持续窗口：2026-12-25T10:13:29+08:00 ~ 2026-12-25T10:43:33+08:00，实测 **1803.78s**（计划 1800s，warmup 20s 已剔除）
- 并发口径：`in_flight`（已发出 HTTP 请求但尚未读取到完整响应的请求数，客户端在请求前 +1、响应读取/异常后 -1；采样线程每 samplingIntervalMs 读取一次瞬时值），采样间隔 1000ms
- in-flight：目标 8（未压 5000）；采样 1778 点，P50=1，P95=4，峰值=9，均值=1.126
- 请求：26196（{'page': 25686, 'create': 258, 'assign': 126, 'complete': 126}），错误 104，错误率 0.00397007（预算 <0.001）
- 写链路低频探针：129 轮 create→assign / create→finish（间隔 12s，单 worker，非写并发压测）

## 步骤延迟（持续窗口全量样本）

| 步骤 | 类型 | 样本数 | avg ms | p50 ms | p95 ms | 预算 | p99 ms | 预算 | 通过 |
|---|---|---|---|---|---|---|---|---|---|
| page | read | 25686 | 75.666 | 36.402 | 193.84 | 300 | 398.944 | 800 | PASS |
| create | write | 258 | 216.589 | 88.921 | 446.149 | 500 | 4137.393 | 1500 | FAIL |
| assign | write | 126 | 148.154 | 99.498 | 419.414 | 500 | 627.53 | 1500 | PASS |
| complete | write | 126 | 105.507 | 64.062 | 283.637 | 500 | 537.59 | 1500 | PASS |

注：有效预算 = min(spec/perf/collab-task.json, v5.2 5.1 上限)；`complete` 场景文件 p99=2000ms 被 5.1 上限 1500ms 收紧。

## in-flight 能力探针（独立 60s 连续 in-flight，不计入持续窗口）

- 配置连续并发 10，持续 60.53s，请求 1089，错误 0
- 采样 59 点：P50=1，P95=5，峰值=8
- page 延迟：{"count": 1089, "avgMs": 95.96, "p50Ms": 72.199, "p95Ms": 267.634, "p99Ms": 378.037, "maxMs": 474.844}

## 模型端点降级探针

- 类型：`model_endpoint_fail_fast`（非真达标要求的慢模型）；手段：POST /model-gateway/invoke body.simulateFailure=true（模型端点强制失败，验证确定性本地降级）
- 调用 15 次，窗口时长 286.5s，降级激活=True，降级路径=local-fallback(local-rules)

## 未覆盖 / 真达标缺口

### notCovered

- 并发目标 5000 in-flight：本轮真实测量目标为 8 in-flight（实测 p50=1, peak=9），未压 5000（单机开发服务，避免拖垮）
- 慢模型 slow_model 注入：仓库仅提供 /model-gateway/invoke simulateFailure/failCode 快速失败与本地降级，无慢延迟/限速注入开关；本轮降级探针为快速失败不是慢模型
- DB 故障注入：仓库未发现 DB 故障注入开关；禁止重启/停止服务或断开数据库，未覆盖
- Redis 故障注入：仓库未发现 Redis 阻断/停止开关；未覆盖
- 队列故障注入：未发现队列暂停/积压注入开关；未覆盖
- 10000 in-flight 目标、24h 稳定性、10 分钟尖峰、月可用性 99.99%、回滚演练：未测
- 所有四种必需故障注入 durationSec>=300、integrity/queue/缓存/成本等真达标字段：未测

### trueAcceptance.gaps

- 证据产出方式：由 scripts/ai-native/live_gs02_perf.py 直接运行产出，非 make verify / verify.py 的 true-perf check（R0-1/R0-2 不满足）
- EP-P1/EP-P3：采样间隔 1s 与 in-flight 定义已记录，但目标 in-flight=8 远低于 5000，inFlightP50=1 < 5000
- EP-P2：持续窗口实测 1803.78s（1800 秒计划），满足 1800s 门槛
- EP-P4/EP-P5：无 30 分钟可比基线、无 2 倍峰值与 10000 in-flight 场景
- §2.3：慢模型/DB/Redis/队列四类故障注入均未执行，faultInjections=[]
- summary.json baseline 与 evidenceGrade 未改动，本次产物不构成真达标

## 复现命令

```powershell
cd D:\dev\ddsoft-oa-service
py scripts/ai-native/live_gs02_perf.py --duration-sec 1800 --workers 8 --think-ms 50
```

注：1Hz in-flight 采样序列、错误样本、分步延迟、降级探针明细见 `evidence/GS-02/e_perf_live.json`。
