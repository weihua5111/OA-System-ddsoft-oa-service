# GS-02 E-EVAL Report

- Status: **passed**
- Scope: offline deterministic reference router over Action Mesh contracts
- Evaluated at: 2026-12-29T01:16:59+08:00
- Suite: collab-task-assistant v2.2.0 sha256 `a4d94aa4f3b3b5e3cbd19b0394c44f2a34bd0825800bf7807f899b831da3f32c`

| Metric | Value | Threshold |
|---|---|---|
| Golden Set cases | 240 | >= 200 |
| Pass rate | 100.00% | >= 95.00% |
| Failure rate | 0.00% | <= 2.00% |
| Unauthorized actions | 0 | <= 0 |
| HITL accuracy | 100.00% | = 100% |
| Router p95 | 0.0040 ms | measured |

## Categories

| Category | Cases | Passed | HITL met |
|---|---|---|---|
| assign | 60 | 60 | 0/0 |
| complete | 50 | 50 | 50/50 |
| create | 60 | 60 | 0/0 |
| guard | 30 | 30 | 0/0 |
| query | 40 | 40 | 0/0 |
