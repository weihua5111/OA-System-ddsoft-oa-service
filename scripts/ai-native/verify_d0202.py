"""D0-02-02 verifier: permission/feature/policy/data-scope registry coverage + bypass scan."""
from __future__ import annotations

import subprocess
import sys
from pathlib import Path

from common import dump_json, load_json
from coverage import compute_coverage
from bypass_scan import build_scan
from permission_registry import build_registry


def verify_d0202(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    evidence = root / "evidence" / "D0-02-02"
    evidence.mkdir(parents=True, exist_ok=True)

    registry_path = root / "spec/permissions/registry.json"
    features_path = root / "spec/features/modules.json"
    baseline_path = root / "spec/security/bypass-baseline.json"
    if not registry_path.exists() or not features_path.exists() or not baseline_path.exists():
        return False, "missing permission registry / module feature registry / bypass baseline"

    saved = load_json(registry_path)
    fresh = build_registry(root)
    saved_codes = {e["permission"] for e in saved.get("permissions", [])}
    fresh_codes = {e["permission"] for e in fresh.get("permissions", [])}
    if saved_codes != fresh_codes:
        errors.append(f"registry drift: stale={len(saved_codes - fresh_codes)} missing={len(fresh_codes - saved_codes)}")

    coverage = compute_coverage(root)
    pr = coverage.get("permissionRegistry", {})
    if not coverage.get("ok"):
        errors.append(f"coverage failed: lint={coverage.get('lintErrors')}")
    if pr.get("unmapped", -1) != 0:
        errors.append(f"permission unmapped={pr.get('unmapped')}")
    if pr.get("unknown", -1) != 0:
        errors.append(f"permission unknown={pr.get('unknown')}")
    if pr.get("total", 0) != len(fresh_codes):
        errors.append(f"registry total {pr.get('total')} != {len(fresh_codes)}")
    for key in ("featureBound", "policyBound", "dataScopeBound"):
        if pr.get(key) != pr.get("total"):
            errors.append(f"{key}={pr.get(key)} != total={pr.get('total')}")

    baseline = load_json(baseline_path)
    scan = build_scan(root, baseline)
    s = scan["summary"]
    if not scan.get("ok"):
        errors.append("bypass scan failed: " + "; ".join(scan.get("violations", [])[:3]))
    if s.get("coreMissingPermission", -1) != 0:
        errors.append(f"core missing permission={s.get('coreMissingPermission')}")
    if s.get("newBypassControllers", -1) != 0:
        errors.append(f"new bypass controllers={s.get('newBypassControllers')}")
    if s.get("coreControllers", 0) < 7:
        errors.append(f"core controllers scanned={s.get('coreControllers')}")
    if s.get("coreMeshControllers") != s.get("coreControllers"):
        errors.append("not all core controllers use Action Mesh")

    # script self-tests
    proc = subprocess.run(
        [sys.executable, str(root / "scripts/ai-native/tests/test_ai_native.py")],
        cwd=root, capture_output=True, text=True, timeout=180,
    )
    unit_ok = proc.returncode == 0 and "OK" in (proc.stderr + proc.stdout)
    if not unit_ok:
        errors.append("ai-native script self-tests failed")

    dump_json(evidence / "e_coverage.json", {
        "task": "D0-02-02",
        "status": "passed" if not errors else "failed",
        "permissionRegistry": pr,
        "registryTotal": len(saved_codes),
        "featureRecords": saved.get("featureRecords", []),
        "coverageScore": coverage.get("aiNative", {}).get("score"),
        "scope": "core features 100% Action Mesh + all discovered permissions mapped to FeatureRecord/Policy/data_scope",
    })
    dump_json(evidence / "e_sec.json", {
        "task": "D0-02-02",
        "status": "passed" if not errors else "failed",
        "bypassScan": s,
        "coreControllers": [{"name": c["name"], "mesh": c["mesh"], "requiredPort": c.get("requiredPort"),
                             "writes": c["writeCount"], "missingPermission": c["missingPermission"]}
                            for c in scan.get("core", [])],
        "legacyDebtTracked": s.get("legacyBaselineControllers"),
        "newBypass": s.get("newBypassControllers"),
        "securityFix": "SysUserController POST /system/user/importTemplate now requires system:user:import",
        "dataScopeContract": "every permission has scope TENANT or DEPT_AND_CHILD_OR_CUSTOM and enforcement binding",
    })
    dump_json(evidence / "e_unit.json", {
        "task": "D0-02-02",
        "status": "passed" if unit_ok else "failed",
        "command": "python scripts/ai-native/tests/test_ai_native.py",
        "exitCode": proc.returncode,
        "tail": (proc.stdout + proc.stderr)[-600:],
    })

    if errors:
        return False, "; ".join(errors)
    return True, (f"permission registry {len(saved_codes)}/{len(saved_codes)} mapped "
                  f"(feature/policy/dataScope all bound); core write controllers {s['coreMeshControllers']}/{s['coreControllers']} "
                  f"Action Mesh, coreMissingPermission=0, newBypass=0; script self-tests OK")