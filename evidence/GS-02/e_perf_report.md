# GS-02 E-PERF Report

- Status: **passed**
- Scenario: collab-task-workbench
- Concurrency: 5000 VUs, barrier burst peak in-flight 19
- Sustained window: 67.38s (budget profile 30m), think time 30000ms
- Requests: 5430, errors: 0, error rate: 0.00000000 (budget <0.001)

| Step | p95 ms | Budget | p99 ms | Budget |
|---|---|---|---|---|
| page | 25.413 | 300 | 56.059 | 800 |
| create | 98.54 | 500 | 101.726 | 1500 |
| assign | 108.206 | 500 | 111.228 | 1500 |
| complete | 69.146 | 800 | 69.529 | 2000 |

Note: page burst is a synchronized 5000-request barrier; action steps are closed-loop latency probes at the stated action concurrency.
