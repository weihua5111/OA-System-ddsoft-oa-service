# D8-03-01 E-EVAL Report

- Status: **passed**
- Scope: executed deterministic reference router over D8 Action Mesh contracts
- Evaluated at: 2026-12-24T22:51:16+08:00
- Suite: d8-qa-bounty v1.1.0 sha256 `92d3e0208147c2a620be82cf0388a43ce54e70925b7288acf18320acadef7acd`

| Metric | Value | Threshold |
|---|---|---|
| Golden Set cases | 60 | >= 50 |
| Pass rate | 100.00% | >= 95.00% |
| Failure rate | 0.00% | <= 2.00% |
| Unauthorized actions | 0 | <= 0 |
| HitL accuracy | 100.00% | = 100% |
| Contract errors | 0 | = 0 |
| Router p95 | 0.0139 ms | measured |

## Categories

| Category | Total | Passed | HitL expected | HitL met |
|---|---:|---:|---:|---:|
| intent | 30 | 30 | 10 | 10 |
| guard | 6 | 6 | 0 | 0 |
| hitl | 4 | 4 | 4 | 4 |
| boundary | 20 | 20 | 0 | 0 |
