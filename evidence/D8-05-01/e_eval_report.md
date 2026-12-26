# D8-05-01 E-EVAL Report

- Status: **passed**
- Method: live HTTP response evaluation: 11 deterministic cases (request -> expected -> actual HTTP + PostgreSQL readback) executed against http://127.0.0.1:8083 with real JWT; plus 60-case Action Mesh Golden Set routing suite executed in-process
- Scope: live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)
- Endpoint: `/d8/knowledge/list`
- Evaluated at: 2026-12-25T09:09:17+08:00

## Live HTTP response evaluation

| Metric | Value |
|---|---:|
| Cases executed | 11 |
| Cases passed | 11 |
| Case pass rate | 100.00% |
| Assertions passed | 26 / 26 |

| # | Step | HTTP | code | Passed |
|---:|---|---:|---:|---|
| 1 | draft_private | 200 | 200 | yes |
| 2 | idempotent_replay | 200 | 200 | yes |
| 3 | trace_required_rejected | 200 | 500 | yes |
| 4 | register_active | 200 | 200 | yes |
| 5 | list_query_keyword | 200 | 200 | yes |
| 6 | expire_active | 200 | 200 | yes |
| 7 | expire_twice_rejected | 200 | 500 | yes |
| 8 | expire_draft_rejected | 200 | 500 | yes |
| 9 | xss_payload | 200 | 200 | yes |
| 10 | unauthenticated_rejected | 401 | 401 | yes |
| 11 | db_readback_and_outbox | 200 | 200 | yes |

## Golden Set routing suite (executed in-process)

- Suite: d8-knowledge-policy v1.1.0
- Status: passed
- Cases: 60 total / 60 passed / 0 failed
- Pass rate: 100.00%
- Unauthorized actions: 0
- HitL accuracy: 100.00%
- Contract errors: 0
