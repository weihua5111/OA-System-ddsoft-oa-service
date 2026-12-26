# D8-01-01 E-EVAL Report

- Status: **passed**
- Method: live HTTP response evaluation: 10 deterministic cases (request -> expected -> actual HTTP + PostgreSQL readback) executed against http://127.0.0.1:8083 with real JWT; plus 60-case Action Mesh Golden Set routing suite executed in-process
- Scope: live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)
- Endpoint: `/d8/content/list`
- Evaluated at: 2026-12-25T09:09:15+08:00

## Live HTTP response evaluation

| Metric | Value |
|---|---:|
| Cases executed | 10 |
| Cases passed | 10 |
| Case pass rate | 100.00% |
| Assertions passed | 23 / 23 |

| # | Step | HTTP | code | Passed |
|---:|---|---:|---:|---|
| 1 | draft_ai | 200 | 200 | yes |
| 2 | idempotent_replay | 200 | 200 | yes |
| 3 | xss_payload | 200 | 200 | yes |
| 4 | ai_publish_forbidden | 200 | 500 | yes |
| 5 | human_publish | 200 | 200 | yes |
| 6 | list_query_published | 200 | 200 | yes |
| 7 | offline | 200 | 200 | yes |
| 8 | invalid_state_rejected | 200 | 500 | yes |
| 9 | unauthenticated_rejected | 401 | 401 | yes |
| 10 | db_readback_and_outbox | 200 | 200 | yes |

## Golden Set routing suite (executed in-process)

- Suite: d8-content-center v1.1.0
- Status: passed
- Cases: 60 total / 60 passed / 0 failed
- Pass rate: 100.00%
- Unauthorized actions: 0
- HitL accuracy: 100.00%
- Contract errors: 0
