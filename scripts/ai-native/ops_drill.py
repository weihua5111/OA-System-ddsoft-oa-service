"""D0-10-01 backup/upgrade/rollback preflight (read-only, no business data mutation)."""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def preflight() -> dict:
    migrations = sorted((ROOT / "script/ddl/postgresql/migrations").glob("V*__*.sql"))
    rollbacks = {p.name.replace("__down.sql", "") for p in
                 (ROOT / "script/ddl/postgresql/rollbacks").glob("V*__down.sql")}
    versions = [p.name.split("__", 1)[0] for p in migrations]
    duplicates = sorted({v for v in versions if versions.count(v) > 1})
    missing_rollback_recent = [p.name for p in migrations[-5:]
                               if p.name.split("__", 1)[0] not in rollbacks]
    backup_tools = all((ROOT / p).exists() for p in
                       ["scripts/backup/DbBackup.java", "scripts/backup/VerifyRestore.java",
                        "scripts/backup/README.md"])
    checks = {
        "migrationCount": len(migrations),
        "duplicateVersions": duplicates,
        "missingRollbackForRecent5": missing_rollback_recent,
        "backupToolsPresent": backup_tools,
        "backupRunbook": "scripts/backup/README.md",
        "restoreIsolationSchema": "zz_restore_verify",
        "rpoTargetMinutes": 15,
        "rtoTargetMinutes": 60,
    }
    checks["ok"] = not duplicates and not missing_rollback_recent and backup_tools
    return checks


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--mode", choices=["preflight", "dry-run"], default="preflight")
    args = parser.parse_args()
    result = preflight()
    result["mode"] = args.mode
    result["mutatesBusinessData"] = False
    print(json.dumps(result, ensure_ascii=False, indent=2))
    return 0 if result["ok"] else 1


if __name__ == "__main__":
    sys.exit(main())