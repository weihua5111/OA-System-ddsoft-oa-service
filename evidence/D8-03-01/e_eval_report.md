# D8-03-01 E-EVAL Report

- Status: **passed**
- Method: live HTTP response evaluation: 10 deterministic cases (request -> expected -> actual HTTP + PostgreSQL readback) executed against http://127.0.0.1:8083 with real JWT; plus 60-case Action Mesh Golden Set routing suite executed in-process
- Scope: live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)
- Endpoint: `/d8/qa/list`
- Evaluated at: 2026-12-25T09:09:16+08:00

## Live HTTP response evaluation

| Metric | Value |
|---|---:|
| Cases executed | 10 |
| Cases passed | 10 |
| Case pass rate | 100.00% |
| Assertions passed | 25 / 25 |

| # | Step | HTTP | code | Passed |
|---:|---|---:|---:|---|
| 1 | draft_ai_answer | 200 | 200 | yes |
| 2 | idempotent_replay | 200 | 200 | yes |
| 3 | duplicate_check_same_content | 200 | 200 | yes |
| 4 | xss_payload | 200 | 200 | yes |
| 5 | adopt_settle_bounty | 200 | 200 | yes |
| 6 | second_bounty_rejected | 200 | 500 | yes |
| 7 | bounty_range_rejected | 200 | 500 | yes |
| 8 | list_query | 200 | 200 | yes |
| 9 | unauthenticated_rejected | 401 | 401 | yes |
| 10 | db_readback_and_outbox | 200 | 200 | yes |

## Golden Set routing suite (executed in-process)

- Suite: d8-qa-bounty v1.1.0
- Status: passed
- Cases: 60 total / 60 passed / 0 failed
- Pass rate: 100.00%
- Unauthorized actions: 0
- HitL accuracy: 100.00%
- Contract errors: 0
