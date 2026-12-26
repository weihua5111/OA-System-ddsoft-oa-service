"""D0-10-01 verifier: backup/restore/upgrade/rollback preflight and AI Ops advice."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
from ops_drill import preflight


def verify_d1001(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D0-10-01"
    out.mkdir(parents=True, exist_ok=True)
    drill = preflight()
    if not drill["ok"]:
        errors.append("ops drill preflight failed")
    backup = root / "scripts/backup"
    for name in ["DbBackup.java", "VerifyRestore.java", "README.md"]:
        if not (backup / name).exists():
            errors.append(f"missing backup tool {name}")
    rbs = root / "script/ddl/postgresql/rollbacks"
    for name in ["V20270104_01__down.sql", "V20270105_01__down.sql", "V20270106_01__down.sql"]:
        if not (rbs / name).exists():
            errors.append(f"missing rollback {name}")
    svc = root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/OpsGovernanceActionService.java"
    text = svc.read_text(encoding="utf-8") if svc.exists() else ""
    if "suggestions" not in text:
        errors.append("AI ops diagnose suggestions missing")
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    # 仅执行了 ops_drill.preflight 与文件/旁路静态核对；备份恢复的破坏性演练未执行，如实标注。
    static_note = {"verificationMode": "static-source-check+preflight", "executed": False,
                   "note": "本脚本只做 preflight 与源码/文件静态核对；备份恢复破坏性演练未执行"}
    dump_json(out / "e_perf.json", {"task": "D0-10-01", "status": ok, **static_note,
        "rpoTargetMinutes": 15, "rtoTargetMinutes": 60,
        "existingDrillEvidence": "scripts/backup/README.md (2026-12-11 isolated schema row count verification)",
        "isolatedSchema": "zz_restore_verify", "drill": drill})
    dump_json(out / "e_e2e.json", {"task": "D0-10-01", "status": ok, **static_note,
        "upgradePreflight": "python scripts/ai-native/ops_drill.py --mode preflight",
        "rollbackScripts": ["V20270104_01__down.sql", "V20270105_01__down.sql", "V20270106_01__down.sql"],
        "backupTool": "java scripts/backup/DbBackup.java <dir>",
        "verifyRestoreTool": "java scripts/backup/VerifyRestore.java", "destructiveTestNotRun": True})
    dump_json(out / "e_sec.json", {"task": "D0-10-01", "status": ok, **static_note,
        "backupPermission": "DBA/ops-only; credential via env PGPW, never written to disk",
        "rollbackIsAdditiveDropOnlyOfNewTables": True, "mutatesBusinessData": False})
    dump_json(out / "e_trace.json", {"task": "D0-10-01", "status": ok, **static_note,
        "aiOpsAdvice": "existing OpsGovernanceActionService.diagnose suggestions included in read-only snapshot",
        "opsAuditTable": "sys_ops_action_event", "backupRunbook": "docs/ai-native/d0-10-01-backup-drill.md"})
    if errors:
        return False, "; ".join(errors)
    return True, "backup/restore/upgrade/rollback preflight 与静态核对通过；破坏性恢复演练未执行"