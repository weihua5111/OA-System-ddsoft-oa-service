"""Scan the repository for menus/routes/APIs/tables/permissions as coverage input."""
from __future__ import annotations

import argparse
import json
import re
from pathlib import Path
from typing import Any

from common import dump_json, repo_root, write_text


CLASS_MAPPING = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?(?:\{\s*)?"([^"]*)"')
METHOD_MAPPING = re.compile(
    r'@(Get|Post|Put|Delete|Patch)Mapping\(\s*(?:value\s*=\s*|path\s*=\s*)?(?:\{\s*)?"?([^"\)]*)'
)
PERMISSION = re.compile(r'@SaCheckPermission\(\s*(?:value\s*=\s*)?(?:\{\s*)?"([^"]+)"')
# 与 permission_registry.py 同口径：领域服务 requirePermission("...") 亦属代码级权限契约
REQUIRE_PERMISSION = re.compile(r'requirePermission\(\s*"([^"]+)"')
CREATE_TABLE = re.compile(r'CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([a-zA-Z0-9_."]+)', re.IGNORECASE)


def _normalize_path(base: str, path: str) -> str:
    joined = "/" + "/".join(part.strip("/") for part in (base, path) if part and part.strip("/"))
    return joined


def scan_backend(root: Path) -> tuple[list[str], list[str], list[str]]:
    endpoints: set[str] = set()
    permissions: set[str] = set()
    tables: set[str] = set()

    for base in sorted(root.glob("flowengine-*")):
        if not base.is_dir():
            continue
        for file in base.rglob("*.java"):
            if "target" in file.parts or "src" not in file.parts:
                continue
            if "test" in file.parts:
                continue
            text = file.read_text(encoding="utf-8", errors="ignore")
            for match in PERMISSION.finditer(text):
                permissions.add(match.group(1))
            for match in REQUIRE_PERMISSION.finditer(text):
                permissions.add(match.group(1))
            if "@RestController" not in text and "@Controller" not in text:
                continue
            base_match = CLASS_MAPPING.search(text)
            path_base = base_match.group(1) if base_match else ""
            for match in METHOD_MAPPING.finditer(text):
                method = match.group(1).upper()
                path = _normalize_path(path_base, match.group(2))
                endpoints.add(f"{method} {path}")

    migrations = root / "script" / "ddl" / "postgresql" / "migrations"
    if migrations.exists():
        for file in migrations.rglob("*.sql"):
            text = file.read_text(encoding="utf-8", errors="ignore")
            for match in CREATE_TABLE.finditer(text):
                tables.add(match.group(1).replace('"', "").lower())

    return sorted(endpoints), sorted(permissions), sorted(tables)


def scan_frontend(web_root: Path) -> list[str]:
    views = web_root / "src" / "views"
    if not views.exists():
        return []
    result = []
    for file in views.rglob("*.vue"):
        result.append(file.relative_to(web_root).as_posix())
    return sorted(result)


def build_inventory(root: Path | None = None, web_root: Path | None = None) -> dict[str, Any]:
    root = (root or repo_root()).resolve()
    web_root = (web_root or root.parent / "ddsoft-oa-web").resolve()
    endpoints, permissions, tables = scan_backend(root)
    views = scan_frontend(web_root)
    return {
        "generatedBy": "scripts/ai-native/inventory.py",
        "counts": {
            "endpoints": len(endpoints),
            "permissions": len(permissions),
            "tables": len(tables),
            "frontendViews": len(views),
        },
        "endpoints": endpoints,
        "permissions": permissions,
        "tables": tables,
        "frontendViews": views,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Build repository capability inventory")
    parser.add_argument("--repo-root", default=None)
    parser.add_argument("--web-root", default=None)
    parser.add_argument("--output", default="spec/inventory/current.json")
    args = parser.parse_args()
    root = Path(args.repo_root).resolve() if args.repo_root else repo_root()
    web_root = Path(args.web_root).resolve() if args.web_root else None
    inventory = build_inventory(root, web_root)
    out = Path(args.output)
    if not out.is_absolute():
        out = root / out
    dump_json(out, inventory)
    c = inventory["counts"]
    print(f"[inventory] endpoints={c['endpoints']} permissions={c['permissions']} tables={c['tables']} "
          f"frontendViews={c['frontendViews']} -> {out}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())