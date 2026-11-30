#!/usr/bin/env python3
"""Source-level duplicate FQN guard with a frozen baseline.

Scans Java sources for duplicate top-level fully-qualified type names.
Existing duplicates listed in duplicate-fqn-baseline.txt are tolerated;
any new duplicate fails the build.
"""

from __future__ import annotations

import re
import sys
from collections import defaultdict
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode"}

PKG_RE = re.compile(
    r"^\s*package\s+([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*;"
)
TYPE_RE = re.compile(
    r"^(?:@(?!interface\b)[A-Za-z_$][\w$]*(?:\([^)]*\))?\s*)*"
    r"(?:(?:public|abstract|final|sealed|non-sealed|strictfp)\s+)*"
    r"(@interface|class|interface|enum|record)\s+([A-Za-z_$][\w$]*)"
)


def iter_java_files(root: Path):
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        yield path


def extract_fqns(path: Path, root: Path) -> list[str]:
    package = None
    result: list[str] = []
    for line in path.read_text(encoding="utf-8", errors="ignore").splitlines():
        package_match = PKG_RE.match(line)
        if package_match:
            package = package_match.group(1)
            continue
        if package is None or not line or line[0].isspace():
            continue
        type_match = TYPE_RE.match(line)
        if type_match:
            result.append(f"{package}.{type_match.group(2)}")
    return result


def load_baseline(path: Path) -> set[str]:
    if not path.exists():
        raise FileNotFoundError(f"baseline file not found: {path}")
    baseline = set()
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line and not line.startswith("#"):
            baseline.add(line)
    return baseline


def main() -> int:
    script_dir = Path(__file__).resolve().parent
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else script_dir.parent.parent
    baseline_path = script_dir / "duplicate-fqn-baseline.txt"

    try:
        baseline = load_baseline(baseline_path)
    except OSError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 2

    locations: dict[str, list[str]] = defaultdict(list)
    scanned = 0
    for path in iter_java_files(root):
        scanned += 1
        relative = path.relative_to(root).as_posix()
        for fqn in extract_fqns(path, root):
            locations[fqn].append(relative)

    duplicates = {fqn: paths for fqn, paths in locations.items() if len(paths) > 1}
    new_duplicates = sorted(set(duplicates) - baseline)
    stale_baseline = sorted(baseline - set(duplicates))

    print(
        f"scanned_java_files={scanned} "
        f"duplicate_fqns={len(duplicates)} "
        f"baseline={len(baseline)} "
        f"new_duplicates={len(new_duplicates)}"
    )

    if new_duplicates:
        print("ERROR: new duplicate FQN(s) not in baseline:", file=sys.stderr)
        for fqn in new_duplicates:
            print(f"  {fqn}", file=sys.stderr)
            for path in duplicates[fqn]:
                print(f"    - {path}", file=sys.stderr)
        return 1

    if stale_baseline:
        print(
            f"WARNING: {len(stale_baseline)} baseline entr"
            f"{'y is' if len(stale_baseline) == 1 else 'ies are'} stale "
            "(duplicates already removed); please prune the baseline."
        )
        for fqn in stale_baseline:
            print(f"  {fqn}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
