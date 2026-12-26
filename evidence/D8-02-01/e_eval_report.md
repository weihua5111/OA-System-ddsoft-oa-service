# D8-02-01 E-EVAL Report

- Status: **passed**
- Method: live HTTP response evaluation: 12 deterministic cases (request -> expected -> actual HTTP + PostgreSQL readback) executed against http://127.0.0.1:8083 with real JWT; plus 60-case Action Mesh Golden Set routing suite executed in-process
- Scope: live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)
- Endpoint: `/d8/community/list`
- Evaluated at: 2026-12-25T09:09:16+08:00

## Live HTTP response evaluation

| Metric | Value |
|---|---:|
| Cases executed | 12 |
| Cases passed | 12 |
| Case pass rate | 100.00% |
| Assertions passed | 27 / 27 |

| # | Step | HTTP | code | Passed |
|---:|---|---:|---:|---|
| 1 | moderate_sensitive_force_reject | 200 | 200 | yes |
| 2 | idempotent_replay | 200 | 200 | yes |
| 3 | appeal_accepted | 200 | 200 | yes |
| 4 | moderate_publish_approved | 200 | 200 | yes |
| 5 | appeal_target_missing_rejected | 200 | 500 | yes |
| 6 | points_adjust | 200 | 200 | yes |
| 7 | points_idempotent | 200 | 200 | yes |
| 8 | points_bounds_rejected | 200 | 500 | yes |
| 9 | invalid_decision_rejected | 200 | 500 | yes |
| 10 | list_query | 200 | 200 | yes |
| 11 | unauthenticated_rejected | 401 | 401 | yes |
| 12 | db_readback_and_outbox | 200 | 200 | yes |

## Golden Set routing suite (executed in-process)

- Suite: d8-community-moderation v1.1.0
- Status: passed
- Cases: 60 total / 60 passed / 0 failed
- Pass rate: 100.00%
- Unauthorized actions: 0
- HitL accuracy: 100.00%
- Contract errors: 0
