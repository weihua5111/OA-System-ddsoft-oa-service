# AI-Native Gates (Windows / CI)

Standard-library Python scripts for the executable spec pack:

| Script | Purpose |
|---|---|
| `spec_lint.py` | Validate contracts against JSON Schemas and cross-references |
| `inventory.py` | Discover controllers/endpoints/permissions/tables/frontend views |
| `coverage.py` | Compute feature and AI-native coverage; `--strict` gates full mapping |
| `half_done_scan.py` | Block TODO/FIXME/mock/placeholder/temporary/simplified signals |
| `new_feature.py` | Generate a complete schema-valid feature skeleton |
| `verify.py` | Run one task's acceptance profile and write `evidence/<TASK>/summary.json` |

Run from the repository root. On Windows use `python`; on Linux CI use `python3`.