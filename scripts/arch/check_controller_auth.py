#!/usr/bin/env python3
"""Fail if a new @RestController lacks any @SaCheck* / @SaIgnore annotation.

The project relies on a global Sa-Token checkLogin interceptor, so unannotated
controllers are reachable by any logged-in user. 241 existing ones are frozen
in a baseline; new controllers must declare their auth intent explicitly.

Self-test:  python3 scripts/arch/check_controller_auth.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
AUTH_RE = re.compile(r"@Sa(Check\w+|Ignore)")
CTRL_RE = re.compile(r"@(RestController|Controller)\b")


def find_unannotated(root: Path) -> list[str]:
    out: list[str] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        if not CTRL_RE.search(text):
            continue
        if AUTH_RE.search(text):
            continue
        out.append(path.relative_to(root).as_posix())
    return sorted(out)


def load_baseline(root: Path) -> set[str]:
    f = root / "scripts/arch/controller-auth-baseline.txt"
    if not f.exists():
        return set()
    return {line.strip() for line in f.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        src = root / "mod" / "src" / "main" / "java" / "web" / "A.java"
        src.parent.mkdir(parents=True)
        src.write_text("@RestController class A {}\n", encoding="utf-8")
        found = find_unannotated(root)
        assert found == ["mod/src/main/java/web/A.java"], f"self-test failed: {found}"
        src.write_text("@RestController @SaCheckLogin class A {}\n", encoding="utf-8")
        assert find_unannotated(root) == [], "self-test failed: annotated controller flagged"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    found = find_unannotated(root)
    baseline = load_baseline(root)
    fresh = [p for p in found if p not in baseline]
    stale = [p for p in baseline if p not in found]
    print(f"unannotated_controllers={len(found)} baseline={len(baseline)} new={len(fresh)} stale={len(stale)}")
    if fresh:
        print("ERROR: new controller without explicit auth annotation:", file=sys.stderr)
        for item in fresh:
            print(f"  {item}", file=sys.stderr)
        print("  Add @SaCheck* or @SaIgnore (and register in ANONYMOUS-ENDPOINTS.md).", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
