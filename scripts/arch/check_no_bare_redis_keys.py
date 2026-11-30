#!/usr/bin/env python3
"""Fail if a bare Redis KEYS call reappears in Java sources.

RedisUtils.keys() is the approved SCAN-based wrapper. Direct calls such as
redisTemplate.keys(...) are blocked because they can stall Redis.
"""

from __future__ import annotations

import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode"}
BARE_KEYS_RE = re.compile(r"\b\w*[Rr]edisTemplate\s*\.\s*keys\s*\(")


def is_comment(line: str) -> bool:
    stripped = line.strip()
    return stripped.startswith(("//", "/*", "*", "*/"))


def main() -> int:
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    violations: list[str] = []
    scanned = 0

    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        scanned += 1
        for number, line in enumerate(
            path.read_text(encoding="utf-8", errors="ignore").splitlines(), start=1
        ):
            if is_comment(line):
                continue
            if BARE_KEYS_RE.search(line):
                relative = path.relative_to(root).as_posix()
                violations.append(f"{relative}:{number}: {line.strip()}")

    print(f"scanned_java_files={scanned} bare_redis_keys={len(violations)}")
    if violations:
        print("ERROR: bare Redis KEYS calls are not allowed:", file=sys.stderr)
        for item in violations:
            print(f"  {item}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
