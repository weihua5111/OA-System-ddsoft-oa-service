#!/usr/bin/env python3
"""批量 Controller 鉴权注解注入工具（一次性治理，支持 dry-run / 回滚）。

项目已有全局 SaInterceptor 对所有非白名单 URL 执行 StpUtil.checkLogin()，
因此给存量 Controller 加类级 @SaCheckLogin 只是把隐式鉴权显式化，幂等且不改变行为。

本工具只做两件事：
  1. 在 import 块追加 cn.dev33.satoken.annotation.SaCheckLogin / SaIgnore
  2. 在类声明上方（注解块末尾）插入 @SaCheckLogin / @SaIgnore

不改方法体、字段、业务逻辑、文件格式之外的内容。原文备份到
scripts/arch/.auth-inject-backup/<timestamp>/，可用 --rollback 完整恢复。

Usage:
  python3 scripts/arch/inject_controller_auth.py --dry-run
  python3 scripts/arch/inject_controller_auth.py --apply
  python3 scripts/arch/inject_controller_auth.py --rollback <backup-dir>
  python3 scripts/arch/inject_controller_auth.py --self-test
"""

from __future__ import annotations

import argparse
import fnmatch
import re
import shutil
import sys
import tempfile
from datetime import datetime, timezone
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts/arch/controller-auth-baseline.txt"
# 备份必须放在仓库外：放在 scripts/arch/ 下会被 Controller/FQN/类大小等门禁扫成新增源码。
BACKUP_ROOT = Path(tempfile.gettempdir()) / "oa-auth-inject-backup"
ANNOTATIONS = ("SaCheckLogin", "SaIgnore")
IMPORT_LINE = "import cn.dev33.satoken.annotation.{};\n"

# 与 flowengine-server application.yml 中 security.excludes 的非注释项一致。
# 类级路径命中这些模式时改加 @SaIgnore，避免把确实匿名的接口锁死。
EXCLUDE_PATTERNS = [
    "/*.html", "/**/*.html", "/**/*.css", "/**/*.js", "/favicon.ico", "/error",
    "/*/api-docs", "/*/api-docs/**", "/auth/code", "/auth/login", "/api/login",
    "/fe/im/transport/sse/connect", "/workflow/model/image/**",
    "/avatar/*/*.*", "/pdf/*/*.*", "/files/im/*/*.*", "/carousel/*/*.*",
    "/im/*/*.*", "/form/*/*.*", "/onlineform/*/*.*", "/community/*/*.*",
    "/personnel/*/*.*", "/app/*/*.*", "/wiki/*/*.*", "/meeting/*/*.*",
    "/oaproject/*/*.*", "/ebook/*/*.*", "/newscollect/*/*.*",
    "/questionnaire/*/*.*", "/vote/*/*.*", "/home/*/*.*", "/panel/*/*.*",
    "/report/*/*.*", "/library/*/*.*", "/cms/*/*.*", "/note/*/*.*",
    "/contract/*/*.*",
]

MAPPING_RE = re.compile(
    r'@(?:Request|Get|Post|Put|Delete|Patch)Mapping\s*\(([^)]*)\)'
)
VALUE_RE = re.compile(r'["\']([^"\']+)["\']')


def class_name_of(path: Path) -> str:
    return path.stem


def class_mapping(text: str) -> str:
    """Return the first mapping path that appears before the class declaration."""
    lines = text.splitlines()
    class_index = next(
        (i for i, line in enumerate(lines) if re.search(r"\bclass\s+\w+\b", line)), len(lines)
    )
    for line in lines[:class_index]:
        match = MAPPING_RE.search(line)
        if not match:
            continue
        value = VALUE_RE.search(match.group(1))
        if value:
            return value.group(1)
    return ""


def excluded_by(path: str) -> str | None:
    if not path:
        return None
    for pattern in EXCLUDE_PATTERNS:
        if fnmatch.fnmatch(path, pattern) or fnmatch.fnmatch(path.rstrip("/"), pattern):
            return pattern
    return None


def inject(text: str, annotation: str, class_name: str) -> str:
    """Insert import and annotation; idempotent when already present."""
    lines = text.splitlines(keepends=True)
    if f"@{annotation}" in text:
        return text  # already annotated, do not duplicate

    import_line = IMPORT_LINE.format(annotation)
    if not any(line.strip() == import_line.strip() for line in lines):
        imports = [i for i, line in enumerate(lines) if line.lstrip().startswith("import ")]
        if imports:
            insert_at = imports[-1] + 1
        else:
            packages = [i for i, line in enumerate(lines) if line.startswith("package ")]
            insert_at = packages[-1] + 1 if packages else 0
            if insert_at and not lines[insert_at - 1].endswith("\n\n"):
                lines.insert(insert_at, "\n")
                insert_at += 1
        lines.insert(insert_at, import_line)

    class_index = next(
        (i for i, line in enumerate(lines)
         if re.search(r"\bclass\s+" + re.escape(class_name) + r"\b", line)), -1
    )
    if class_index < 0:
        raise ValueError(f"class declaration not found: {class_name}")

    # Insert immediately above the class declaration: after the whole annotation
    # block (including multi-line annotations) and before the class keyword.
    lines.insert(class_index, f"@{annotation}\n")
    return "".join(lines)


def targets() -> list[Path]:
    paths = []
    for line in BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            paths.append(ROOT / line)
    return paths


def plan() -> tuple[list[tuple[Path, str, str]], list[tuple[Path, str]]]:
    actions: list[tuple[Path, str, str]] = []
    ignored: list[tuple[Path, str]] = []
    for path in targets():
        if not path.exists():
            print(f"[warn] missing target: {path.relative_to(ROOT).as_posix()}", file=sys.stderr)
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        mapping = class_mapping(text)
        pattern = excluded_by(mapping)
        if pattern:
            annotation = "SaIgnore"
            ignored.append((path, f"{mapping} matches {pattern}"))
        else:
            annotation = "SaCheckLogin"
        actions.append((path, annotation, mapping))
    return actions, ignored


def dry_run() -> int:
    actions, ignored = plan()
    counts: dict[str, int] = {}
    for _, annotation, _ in actions:
        counts[annotation] = counts.get(annotation, 0) + 1
    print(f"dry-run: {len(actions)} controllers -> {counts}")
    for path, annotation, mapping in actions:
        print(f"  {annotation:<13} {path.relative_to(ROOT).as_posix()}  [{mapping}]")
    if ignored:
        print(f"\n需要匿名白名单复核（{len(ignored)}）：")
        for path, reason in ignored:
            print(f"  {path.relative_to(ROOT).as_posix()}  {reason}")
    return 0


def apply_changes() -> int:
    actions, ignored = plan()
    stamp = datetime.now(timezone.utc).strftime("%Y%m%dT%H%M%SZ")
    backup = BACKUP_ROOT / stamp
    for path, annotation, _ in actions:
        text = path.read_text(encoding="utf-8")
        updated = inject(text, annotation, class_name_of(path))
        if updated == text:
            continue
        target = backup / path.relative_to(ROOT)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)
        path.write_text(updated, encoding="utf-8")
    print(f"applied {len(actions)} controllers; backup: {backup}")
    if ignored:
        print(f"其中 {len(ignored)} 个按白名单加了 @SaIgnore，需同步 ANONYMOUS-ENDPOINTS.md")
    return 0


def rollback(backup_dir: str) -> int:
    backup = Path(backup_dir)
    if not backup.is_absolute():
        backup = ROOT / backup
    if not backup.is_dir():
        print(f"backup directory not found: {backup}", file=sys.stderr)
        return 1
    restored = 0
    for file in backup.rglob("*.java"):
        target = ROOT / file.relative_to(backup)
        shutil.copy2(file, target)
        restored += 1
    print(f"restored {restored} files from {backup}")
    return 0


def self_test() -> int:
    source = """package demo;

import org.springframework.web.bind.annotation.RestController;

/**
 * Sample controller.
 */
@RestController
@RequestMapping("/demo")
public class DemoController {
    public String get() { return "ok"; }
}
"""
    result = inject(source, "SaCheckLogin", "DemoController")
    assert "@SaCheckLogin" in result, result
    assert "import cn.dev33.satoken.annotation.SaCheckLogin;" in result, result
    assert result.index("@SaCheckLogin") > result.index("@RequestMapping"), result
    assert "public String get() { return \"ok\"; }" in result, "method body changed"
    assert inject(result, "SaCheckLogin", "DemoController") == result, "not idempotent"
    assert excluded_by("/auth/login") == "/auth/login"
    assert excluded_by("/demo/list") is None
    assert class_mapping(source) == "/demo"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    parser = argparse.ArgumentParser()
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--dry-run", action="store_true")
    group.add_argument("--apply", action="store_true")
    group.add_argument("--rollback", metavar="BACKUP_DIR")
    args = parser.parse_args()
    if args.dry_run:
        return dry_run()
    if args.apply:
        return apply_changes()
    return rollback(args.rollback)


if __name__ == "__main__":
    raise SystemExit(main())
