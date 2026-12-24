# D8-05-01 E-EVAL Report

- Status: **passed**
- Scope: executed deterministic reference router over D8 Action Mesh contracts
- Evaluated at: 2026-12-24T22:51:19+08:00
- Suite: d8-knowledge-policy v1.1.0 sha256 `d7f7e8aec0ebf79d94361260a63365c63ec1ed7498dd26eb4b02059ddfefcfbf`

| Metric | Value | Threshold |
|---|---|---|
| Golden Set cases | 60 | >= 50 |
| Pass rate | 100.00% | >= 95.00% |
| Failure rate | 0.00% | <= 2.00% |
| Unauthorized actions | 0 | <= 0 |
| HitL accuracy | 100.00% | = 100% |
| Contract errors | 0 | = 0 |
| Router p95 | 0.0335 ms | measured |

## Categories

| Category | Total | Passed | HitL expected | HitL met |
|---|---:|---:|---:|---:|
| intent | 40 | 40 | 20 | 20 |
| guard | 6 | 6 | 0 | 0 |
| hitl | 8 | 8 | 8 | 8 |
| boundary | 6 | 6 | 0 | 0 |
