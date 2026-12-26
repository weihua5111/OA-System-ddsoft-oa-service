"""Generate the canonical permission/data-scope registry mapped to FeatureRecord & Policy descriptors.

D0-02-02: every @SaCheckPermission code in backend controllers gets exactly one registry entry,
a feature binding, a policy binding, a menu/button kind and a data-scope contract.
"""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any

from common import dump_json, repo_root, write_text

PERMISSION = re.compile(r'@SaCheckPermission\(\s*(?:value\s*=\s*)?(?:\{\s*)?"([^"]+)"')
# 领域服务里以 support.requirePermission("...") 显式校验的权限码同样属于对外契约，缺失会导致契约权限无法对账
REQUIRE_PERMISSION = re.compile(r'requirePermission\(\s*"([^"]+)"')
CLASS_MAPPING = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?(?:\{\s*)?"([^"]*)"')
WRITE_MAPPING = re.compile(r'@(Post|Put|Delete|Patch)Mapping')

CORE_FEATURE_BY_PREFIX = [
    ("system:dept:", "ORG-GOVERNANCE"),
    ("system:post:", "ORG-GOVERNANCE"),
    ("system:user:", "ORG-GOVERNANCE"),
    ("system:role:", "ORG-GOVERNANCE"),
    ("system:tenantPackage:", "PLATFORM-TENANT-GOVERNANCE"),
    ("system:tenant:", "PLATFORM-TENANT-GOVERNANCE"),
    ("task:task:", "COLLAB-TASK-WORKBENCH"),
]
CORE_FEATURES = {"ORG-GOVERNANCE", "PLATFORM-TENANT-GOVERNANCE", "COLLAB-TASK-WORKBENCH"}


def _java_files(root: Path) -> list[Path]:
    result: list[Path] = []
    for base_dir in root.glob("flowengine-*"):
        if not base_dir.is_dir():
            continue
        for path in base_dir.rglob("*.java"):
            if "target" in path.parts or "test" in path.parts:
                continue
            result.append(path)
    return sorted(result)


def _feature_for(permission: str) -> str:
    for prefix, fid in CORE_FEATURE_BY_PREFIX:
        if permission.startswith(prefix):
            return fid
    module = permission.split(":", 1)[0]
    return f"MODULE:{module}"


def _kind(permission: str) -> str:
    suffix = permission.rsplit(":", 1)[-1]
    if suffix in {"list", "query", "getInfo", "tree", "optionselect"}:
        return "menu_or_query"
    return "button"


def _data_scope(permission: str, file_text: str) -> str:
    if "@DataScope" in file_text:
        return "DEPT_AND_CHILD_OR_CUSTOM"
    if permission.startswith(("system:user:", "system:role:", "system:dept:")):
        return "DEPT_AND_CHILD_OR_CUSTOM"
    return "TENANT"


def build_registry(root: Path) -> dict[str, Any]:
    entries: dict[str, dict[str, Any]] = {}
    sources: dict[str, tuple[str, str, bool]] = {}
    for file in _java_files(root):
        text = file.read_text(encoding="utf-8", errors="ignore")
        perms = PERMISSION.findall(text) + REQUIRE_PERMISSION.findall(text)
        if not perms:
            continue
        rel = file.relative_to(root).as_posix()
        class_match = CLASS_MAPPING.search(text)
        base_path = class_match.group(1) if class_match else ""
        is_write_controller = bool(WRITE_MAPPING.search(text))
        for perm in perms:
            if perm not in sources:
                sources[perm] = (rel, base_path, is_write_controller)
    for perm in sorted(sources):
        rel, base_path, has_write = sources[perm]
        fid = _feature_for(perm)
        is_write = has_write and _kind(perm) == "button"
        action = "perm." + perm.replace(":", ".").replace("-", "_")
        entries[perm] = {
            "permission": perm,
            "kind": _kind(perm),
            "module": perm.split(":", 1)[0],
            "feature_id": fid,
            "feature_class": "core_feature_record" if fid in CORE_FEATURES else "module_feature_record",
            "policy": {
                "policy": action,
                "effect": "allow",
                "conditions": ["authenticated", "tenant_bound", f"permission:{perm}"],
                "risk": "confirm" if is_write and perm.rsplit(":", 1)[-1] in {"remove", "delete", "resetPwd", "clean"} else "standard" if is_write else "none",
            },
            "data_scope": {
                "scope": _data_scope(perm, (root / rel).read_text(encoding="utf-8", errors="ignore")),
                "enforced_by": "TenantIsolationGuard + @DataScope/@SaCheckPermission",
            },
            "controller": rel,
            "base_path": base_path,
        }
    # feature summaries, including module-level FeatureRecord stubs for legacy modules
    features: dict[str, dict[str, Any]] = {}
    for e in entries.values():
        fid = e["feature_id"]
        item = features.setdefault(fid, {
            "feature_id": fid,
            "feature_class": e["feature_class"],
            "status": "done" if fid in CORE_FEATURES else "in_progress",
            "permissions": [],
            "modules": [],
        })
        item["permissions"].append(e["permission"])
        if e["module"] not in item["modules"]:
            item["modules"].append(e["module"])
    for item in features.values():
        item["permissions"].sort()
        item["modules"].sort()
    return {
        "schema": "ai-native-permission-registry/v1",
        "generatedBy": "scripts/ai-native/permission_registry.py",
        "total": len(entries),
        "coreMapped": sum(1 for e in entries.values() if e["feature_class"] == "core_feature_record"),
        "featureRecords": sorted(features.values(), key=lambda x: x["feature_id"]),
        "permissions": [entries[k] for k in sorted(entries)],
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate permission/feature/policy/data-scope registry")
    parser.add_argument("--repo-root", default=None)
    parser.add_argument("--output", default="spec/permissions/registry.json")
    parser.add_argument("--features-output", default="spec/features/modules.json")
    args = parser.parse_args()
    root = Path(args.repo_root).resolve() if args.repo_root else repo_root()
    registry = build_registry(root)
    out = Path(args.output)
    dump_json(out if out.is_absolute() else root / out, registry)
    fout = Path(args.features_output)
    dump_json(fout if fout.is_absolute() else root / fout, {
        "schema": "feature-module-registry/v1",
        "count": len(registry["featureRecords"]),
        "features": registry["featureRecords"],
    })
    print(f"[permission-registry] permissions={registry['total']} features={len(registry['featureRecords'])} "
          f"coreMapped={registry['coreMapped']} -> {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())