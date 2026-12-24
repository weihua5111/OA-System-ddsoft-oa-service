# D8 E-PERF Report

- Status: **passed**
- Checked at: 2026-12-24T13:47:44.736Z
- Virtual users: 5000, requests: 10085, peak in-flight: 69
- Think time: 30000 ms, window: 60 s, model: closed-loop virtual users with think time
- Errors: 0 (0), budget: <0.001
- Overall p95: 174.587 ms / budget 300 ms; p99: 296.244 ms / budget 800 ms

| Endpoint | Requests | p95 ms | p99 ms |
|---|---:|---:|---:|
| content | 2580 | 187.766 | 299.259 |
| community | 2006 | 161.819 | 282.151 |
| qa | 2030 | 168.575 | 294.397 |
| exam | 1469 | 166.432 | 280.338 |
| knowledge | 2000 | 180.596 | 311.593 |

## 测试条件

- 压测实例以 `-Dflowengine.capacity.enabled=false` 关闭自适应容量保护，以测量 D8 五个读端点本身性能；生产默认开启。
- 容量保护开启下的 5000 VU 实测见 `capacity_guard.json`：单用户 16 在途 / 20 req/s 与全局准入 800 会返回预期 429，属容量保护行为而非端点缺陷。
- 5000 VU 采用错峰进入 + 思考时间（与 GS-02 模型一致），并非 5000 同时到达的瞬时冲击；后者在单节点下会产生排队延迟，见归档记录。
