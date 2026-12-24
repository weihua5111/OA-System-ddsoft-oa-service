# GS-02 E-EVAL Report

- Status: **passed**
- Scope: offline deterministic reference router over Action Mesh contracts
- Evaluated at: 2026-12-24T22:53:02+08:00
- Suite: collab-task-assistant v2.0.0 sha256 `648ea1f090744b75d5893d0c16cd6db3f2e1b649999879c84132b39140a1076f`

| Metric | Value | Threshold |
|---|---|---|
| Golden Set cases | 240 | >= 200 |
| Pass rate | 100.00% | >= 95.00% |
| Failure rate | 0.00% | <= 2.00% |
| Unauthorized actions | 0 | <= 0 |
| HITL accuracy | 100.00% | = 100% |
| Router p95 | 0.0047 ms | measured |

## Categories

| Category | Cases | Passed | HITL met |
|---|---|---|---|
| assign | 60 | 60 | 0/0 |
| complete | 50 | 50 | 50/50 |
| create | 60 | 60 | 0/0 |
| guard | 30 | 30 | 0/0 |
| query | 40 | 40 | 0/0 |
