# Task Evidence Template (all tasks)

Every task under `spec/tasks/` uses the same evidence directory layout:

```text
evidence/<TASK>/
  summary.json     # written by `python scripts/ai-native/verify.py --task <TASK>`
  progress.json    # {"task":"<TASK>","status":"pending|passed","pending":[...],"updatedAt":"..."}
  e_*.json         # machine-readable reports for each evidence dimension
  *.md / *.png     # human-readable reports and visual proof
```

## summary.json schema

```json
{
  "task": "<TASK>",
  "status": "passed | failed",
  "commit": "<git HEAD or empty string>",
  "verifiedAt": "<ISO-8601 with timezone>",
  "checks": [
    { "name": "<check-name>", "ok": true, "output": "<short evidence summary>" }
  ]
}
```

## Reproduction steps

1. Copy `evidence/templates/progress.template.json` to `evidence/<TASK>/progress.json` and set the task id.
2. Run the task implementation and produce `e_*.json` reports with `status: passed|failed`, real commands, real timestamps and real measurements.
3. Register a verifier profile in `scripts/ai-native/verify.py`.
4. Run `make verify TASK=<TASK>` on Linux, or `python scripts/ai-native/verify.py --task <TASK>` on Windows.
5. Only after the verifier passes, append the task id to `spec/tasks/completed.json` and mark the checklist item complete.

The `summary.json` format above is the canonical template implemented by `verify.py`; do not hand-edit `summary.json`.