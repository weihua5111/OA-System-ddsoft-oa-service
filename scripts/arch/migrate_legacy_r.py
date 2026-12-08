#!/usr/bin/env python3
"""把历史 org.flowengine.common.result.R 迁移到统一 R（可回滚、行为等价）。

改写规则（只改 import 和语义等价的调用点，不动其他代码）：
  import org.flowengine.common.result.R;  ->  import org.flowengine.common.core.domain.R;
  R.ok()                                  ->  R.ok("success")      历史默认文案
  R.fail()                                ->  R.fail("operation failed")
  R.SUCCESS_CODE                          ->  R.SUCCESS
  R.FAIL_CODE                             ->  R.FAIL

不处理：
  - 纯注释行里的 R.ok()/R.fail()（语义无关，避免污染文档）；
  - 显式泛型调用 R.<T>ok()（基线中不存在）；
  - 业务对象的 isSuccess()（误匹配，不是 R 的方法）。

Usage:
  python3 scripts/arch/migrate_legacy_r.py --dry-run
  python3 scripts/arch/migrate_legacy_r.py --apply
  python3 scripts/arch/migrate_legacy_r.py --self-test
"""

from __future__ import annotations

import argparse
import re
import shutil
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts/arch/legacy-r-baseline.txt"
# 备份放在仓库外，避免被门禁/静态扫描误判为新增 legacy import。
BACKUP = Path(tempfile.gettempdir()) / "legacy-r-backup"

IMPORT_RE = re.compile(r"^(\s*)import\s+org\.flowengine\.common\.result\.R\s*;", re.M)
NOARG_OK = re.compile(r"\bR\s*\.\s*ok\s*\(\s*\)")
NOARG_FAIL = re.compile(r"\bR\s*\.\s*fail\s*\(\s*\)")
SUCCESS_CONST = re.compile(r"\bR\s*\.\s*SUCCESS_CODE\b")
FAIL_CONST = re.compile(r"\bR\s*\.\s*FAIL_CODE\b")
COMMENT_LINE = re.compile(r"^\s*(?://|/\*|\*|\*/)")


def is_comment(line: str) -> bool:
    return bool(COMMENT_LINE.match(line))


def rewrite_line(line: str) -> str:
    if is_comment(line):
        return line
    line = NOARG_OK.sub('R.ok("success")', line)
    line = NOARG_FAIL.sub('R.fail("operation failed")', line)
    line = SUCCESS_CONST.sub("R.SUCCESS", line)
    line = FAIL_CONST.sub("R.FAIL", line)
    return line


def rewrite(text: str) -> tuple[str, dict[str, int]]:
    counts = {
        "import": len(IMPORT_RE.findall(text)),
        "ok": 0,
        "fail": 0,
        "success_code": 0,
        "fail_code": 0,
    }
    new_text, count = IMPORT_RE.subn(
        r"\1import org.flowengine.common.core.domain.R;", text
    )
    counts["import"] = count

    lines = new_text.splitlines(keepends=True)
    output = []
    for line in lines:
        original = line
        if not is_comment(line):
            line = NOARG_OK.sub('R.ok("success")', line)
            line = NOARG_FAIL.sub('R.fail("operation failed")', line)
            line = SUCCESS_CONST.sub("R.SUCCESS", line)
            line = FAIL_CONST.sub("R.FAIL", line)
        counts["ok"] += len(NOARG_OK.findall(original)) - len(NOARG_OK.findall(line))
        counts["fail"] += len(NOARG_FAIL.findall(original)) - len(NOARG_FAIL.findall(line))
        counts["success_code"] += len(SUCCESS_CONST.findall(original)) - len(SUCCESS_CONST.findall(line))
        counts["fail_code"] += len(FAIL_CONST.findall(original)) - len(FAIL_CONST.findall(line))
        output.append(line)
    return "".join(output), counts


def load_baseline() -> list[str]:
    return [
        line.strip()
        for line in BASELINE.read_text(encoding="utf-8").splitlines()
        if line.strip() and not line.startswith("#")
    ]


def self_test() -> int:
    sample = (
        "package x;\n"
        "import org.flowengine.common.result.R;\n"
        "class A {\n"
        "  // R.ok() in comment\n"
        "  R<String> a() { return R.ok(); }\n"
        "  R<String> b() { return R.fail(); }\n"
        "  int c() { return R.SUCCESS_CODE + R.FAIL_CODE; }\n"
        "}\n"
    )
    result, counts = rewrite(sample)
    assert counts == {"import": 1, "ok": 1, "fail": 1, "success_code": 1, "fail_code": 1}, counts
    assert "import org.flowengine.common.core.domain.R;" in result, result
    assert 'return R.ok("success");' in result, result
    assert 'return R.fail("operation failed");' in result, result
    assert "R.SUCCESS + R.FAIL" in result, result
    assert "// R.ok() in comment" in result, result
    print("self-test ok")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dry-run", action="store_true")
    parser.add_argument("--apply", action="store_true")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.self_test:
        return self_test()
    if not (args.dry_run or args.apply):
        parser.error("specify --dry-run or --apply")

    files = load_baseline()
    total = {"import": 0, "ok": 0, "fail": 0, "success_code": 0, "fail_code": 0}
    changed_files = 0
    if args.apply:
        BACKUP.mkdir(parents=True, exist_ok=True)

    for relative in files:
        path = ROOT / relative
        if not path.exists():
            print(f"MISSING {relative}", file=sys.stderr)
            continue
        # 以 newline='' 读写，保持仓库 LF 换行不被脚本改写。
        with path.open("r", encoding="utf-8", newline="") as handle:
            original = handle.read()
        rewritten, counts = rewrite(original)
        if rewritten == original:
            continue
        changed_files += 1
        for key in total:
            total[key] += counts[key]
        if args.apply:
            backup_path = BACKUP / relative
            backup_path.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(path, backup_path)
            with path.open("w", encoding="utf-8", newline="") as handle:
                handle.write(rewritten)

    mode = "DRY-RUN" if args.dry_run else "APPLIED"
    print(f"{mode} files={changed_files} edits={total}")
    if args.apply:
        print(f"backup={BACKUP.as_posix()}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
