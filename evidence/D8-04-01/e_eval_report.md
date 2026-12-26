# D8-04-01 E-EVAL Report

- Status: **passed**
- Method: live HTTP response evaluation: 11 deterministic cases (request -> expected -> actual HTTP + PostgreSQL readback) executed against http://127.0.0.1:8083 with real JWT; plus 60-case Action Mesh Golden Set routing suite executed in-process
- Scope: live HTTP responses and PostgreSQL readback on running 8083 service (live action/response evaluation)
- Endpoint: `/d8/exam/list`
- Evaluated at: 2026-12-25T09:09:16+08:00

## Live HTTP response evaluation

| Metric | Value |
|---|---:|
| Cases executed | 11 |
| Cases passed | 11 |
| Case pass rate | 100.00% |
| Assertions passed | 27 / 27 |

| # | Step | HTTP | code | Passed |
|---:|---|---:|---:|---|
| 1 | ai_grade_suggestion | 200 | 200 | yes |
| 2 | idempotent_replay | 200 | 200 | yes |
| 3 | human_review_publish | 200 | 200 | yes |
| 4 | second_publish_rejected | 200 | 500 | yes |
| 5 | score_out_of_range_rejected | 200 | 500 | yes |
| 6 | cheat_flag | 200 | 200 | yes |
| 7 | flagged_sheet_review_rejected | 200 | 500 | yes |
| 8 | review_without_ai_rejected | 200 | 500 | yes |
| 9 | list_query | 200 | 200 | yes |
| 10 | unauthenticated_rejected | 401 | 401 | yes |
| 11 | db_readback_and_outbox | 200 | 200 | yes |

## Golden Set routing suite (executed in-process)

- Suite: d8-exam-learning v1.1.0
- Status: passed
- Cases: 60 total / 60 passed / 0 failed
- Pass rate: 100.00%
- Unauthorized actions: 0
- HitL accuracy: 100.00%
- Contract errors: 0
