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


def strip_java_comments(text: str) -> str:
    """O(n) 剥掉注释与字符串/字符字面量：注释里写「不加 @SaCheckPermission」或字符串里的 "/*" 不能干扰判定。"""
    out: list[str] = []
    i, n = 0, len(text)
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            i = text.find("\n", i)
            if i < 0:
                break
        elif ch == "/" and nxt == "*":
            end = text.find("*/", i + 2)
            i = n if end < 0 else end + 2
        elif text.startswith('"""', i):
            end = text.find('"""', i + 3)
            i = n if end < 0 else end + 3
        elif ch in ('"', "'"):
            i += 1
            while i < n and text[i] != ch:
                i += 2 if text[i] == "\\" else 1
            i += 1
        else:
            out.append(ch)
            i += 1
    return "".join(out)


def find_unannotated(root: Path) -> list[str]:
    out: list[str] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        text = strip_java_comments(path.read_text(encoding="utf-8", errors="ignore"))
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
        src.write_text("@RestController class A {\n/** 这里只说明不加 @SaCheckPermission */\n}\n", encoding="utf-8")
        assert find_unannotated(root) != [], "self-test failed: comment mention bypassed gate"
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
