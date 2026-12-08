#!/usr/bin/env python3
"""Source-level duplicate-type guard with a frozen baseline.

Two independent checks:

1. Duplicate fully-qualified type names (same package + same simple name in two
   files). Existing duplicates are frozen in ``duplicate-fqn-baseline.txt``;
   any new duplicate fails the build.

2. Same simple type name in two DIFFERENT packages, where every occurrence is
   a Spring-managed component. Spring derives the default bean name from the
   simple class name, so two components with the same simple name in different
   packages collide on bean name (``ConflictingBeanDefinitionException`` at
   startup) or silently shadow each other on injection.

   This check was missing: check #1 compares fully-qualified names, so it can
   never see ``org.flowengine.search.common.exception.SearchGlobalExceptionHandler``
   vs ``org.flowengine.search.config.SearchGlobalExceptionHandler`` — different
   FQNs, identical bean name. 36 such groups exist today, 22 of them
   @RestController / @RestControllerAdvice. Most of them live in modules that
   are not wired into ``flowengine-server`` yet; wiring those modules without
   renaming is exactly what turns this from a latent problem into a startup
   failure. Existing ones are frozen in ``duplicate-simple-name-baseline.txt``.

Self-test:  python3 scripts/arch/check_duplicate_fqns.py --self-test
"""

from __future__ import annotations

import re
import sys
from collections import defaultdict
from pathlib import Path

# 20261208-chenweihua：kkfileview/ 被 .gitignore 整体排除；本地副本里的 cn.keking.*
# 组件不应进入本仓 bean 名冲突基线，否则本地与干净 checkout 会得到两个不同结果。
SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}

PKG_RE = re.compile(
    r"^\s*package\s+([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*;"
)
TYPE_RE = re.compile(
    r"^(?:@(?!interface\b)[A-Za-z_$][\w$]*(?:\([^)]*\))?\s*)*"
    r"(?:(?:public|abstract|final|sealed|non-sealed|strictfp)\s+)*"
    r"(@interface|class|interface|enum|record)\s+([A-Za-z_$][\w$]*)"
)
ANNOTATION_RE = re.compile(r"^\s*@([A-Za-z_$][\w$]*)")

# Annotations that make Spring register the type as a bean.
COMPONENT_ANNOTATIONS = {
    "RestController",
    "Controller",
    "Service",
    "Component",
    "Repository",
    "Configuration",
    "RestControllerAdvice",
    "ControllerAdvice",
}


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


def extract_component_types(path: Path, root: Path) -> list[tuple[str, str]]:
    """Return (simple_name, package) for types annotated as Spring components.

    Annotations are collected from the contiguous annotation block directly above
    the type declaration; any other statement resets the pending set so that a
    method-level annotation is never attributed to the next type.
    """
    package = None
    pending: set[str] = set()
    result: list[tuple[str, str]] = []
    for line in path.read_text(encoding="utf-8", errors="ignore").splitlines():
        stripped = line.strip()
        if not stripped:
            continue
        package_match = PKG_RE.match(line)
        if package_match:
            package = package_match.group(1)
            pending.clear()
            continue
        if stripped.startswith("//") or stripped.startswith("*") or stripped.startswith("/*"):
            continue
        annotation_match = ANNOTATION_RE.match(line)
        if annotation_match:
            pending.add(annotation_match.group(1))
            continue
        type_match = TYPE_RE.match(line)
        if type_match and package is not None:
            if pending & COMPONENT_ANNOTATIONS:
                result.append((type_match.group(2), package))
            pending.clear()
            continue
        pending.clear()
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


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        a = root / "a" / "src" / "main" / "java" / "p" / "Same.java"
        b = root / "b" / "src" / "main" / "java" / "q" / "Same.java"
        c = root / "c" / "src" / "main" / "java" / "r" / "Plain.java"
        for f in (a, b, c):
            f.parent.mkdir(parents=True, exist_ok=True)
        a.write_text("package p;\n@Service\npublic class Same {}\n", encoding="utf-8")
        b.write_text("package q;\n@Service\npublic class Same {}\n", encoding="utf-8")
        c.write_text("package r;\npublic class Plain {}\n", encoding="utf-8")

        components: dict[str, set[str]] = defaultdict(set)
        for path in iter_java_files(root):
            for simple, package in extract_component_types(path, root):
                components[simple].add(package)
        conflicts = {k: v for k, v in components.items() if len(v) > 1}
        assert "Same" in conflicts, f"self-test failed: cross-package component not detected -> {conflicts}"
        assert "Plain" not in conflicts, "self-test failed: plain class reported as component conflict"

        # A method-level annotation must not leak onto the next type declaration.
        d = root / "d" / "src" / "main" / "java" / "s" / "Leak.java"
        d.parent.mkdir(parents=True, exist_ok=True)
        d.write_text(
            "package s;\n@Service\npublic class Leak {\n  @Component\n  void m() {}\n}\n",
            encoding="utf-8",
        )
        for path in iter_java_files(root):
            if path == d:
                names = [n for n, _ in extract_component_types(path, root)]
                assert names == ["Leak"], f"self-test failed: annotation leaked -> {names}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    script_dir = Path(__file__).resolve().parent
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else script_dir.parent.parent
    baseline_path = script_dir / "duplicate-fqn-baseline.txt"
    simple_baseline_path = script_dir / "duplicate-simple-name-baseline.txt"

    try:
        baseline = load_baseline(baseline_path)
    except OSError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 2
    try:
        simple_baseline = load_baseline(simple_baseline_path)
    except OSError as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 2

    locations: dict[str, list[str]] = defaultdict(list)
    components: dict[str, set[str]] = defaultdict(set)
    scanned = 0
    for path in iter_java_files(root):
        scanned += 1
        relative = path.relative_to(root).as_posix()
        for fqn in extract_fqns(path, root):
            locations[fqn].append(relative)
        for simple, package in extract_component_types(path, root):
            components[simple].add(package)

    duplicates = {fqn: paths for fqn, paths in locations.items() if len(paths) > 1}
    new_duplicates = sorted(set(duplicates) - baseline)
    stale_baseline = sorted(baseline - set(duplicates))

    cross_package = {k: v for k, v in components.items() if len(v) > 1}
    new_cross_package = sorted(set(cross_package) - simple_baseline)
    stale_simple_baseline = sorted(simple_baseline - set(cross_package))

    print(
        f"scanned_java_files={scanned} "
        f"duplicate_fqns={len(duplicates)} "
        f"baseline={len(baseline)} "
        f"new_duplicates={len(new_duplicates)} "
        f"cross_package_component_names={len(cross_package)} "
        f"cross_package_baseline={len(simple_baseline)} "
        f"new_cross_package_component_names={len(new_cross_package)}"
    )

    if new_duplicates:
        print("ERROR: new duplicate FQN(s) not in baseline:", file=sys.stderr)
        for fqn in new_duplicates:
            print(f"  {fqn}", file=sys.stderr)
            for path in duplicates[fqn]:
                print(f"    - {path}", file=sys.stderr)
        return 1

    if new_cross_package:
        print(
            "ERROR: new cross-package Spring component name(s) not in baseline "
            "(same simple name in different packages -> bean name collision at startup):",
            file=sys.stderr,
        )
        for simple in new_cross_package:
            print(f"  {simple}", file=sys.stderr)
            for package in sorted(cross_package[simple]):
                print(f"    - {package}", file=sys.stderr)
        print(
            "  Fix: rename one of them, or move it to a package whose Spring bean "
            "name differs. Adding it to the baseline requires a written reason.",
            file=sys.stderr,
        )
        return 1

    if stale_baseline:
        print(
            f"WARNING: {len(stale_baseline)} baseline entr"
            f"{'y is' if len(stale_baseline) == 1 else 'ies are'} stale "
            "(duplicates already removed); please prune the baseline."
        )
        for fqn in stale_baseline:
            print(f"  {fqn}")

    if stale_simple_baseline:
        print(
            f"WARNING: {len(stale_simple_baseline)} cross-package baseline entr"
            f"{'y is' if len(stale_simple_baseline) == 1 else 'ies are'} stale; please prune the baseline."
        )
        for simple in stale_simple_baseline:
            print(f"  {simple}")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
