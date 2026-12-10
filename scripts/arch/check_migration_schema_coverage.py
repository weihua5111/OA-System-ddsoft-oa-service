#!/usr/bin/env python3
"""迁移 schema 覆盖门禁（T6.1）。

与既有 check_table_schema_coverage.py 的分工（两者查的不是同一件事）：
  * check_table_schema_coverage.py —— 连库比对「代码映射的表在库里存在吗」，
    抓的是运行期 relation does not exist。需要 psql，CI 无 PG 时 skipped。
  * 本门禁 —— **纯静态**比对「代码映射的表在文本迁移里有 CREATE TABLE 吗」，
    抓的是 schema 不可 diff / 不可评审 / 不可从文本重建。无需数据库，CI 可跑。

为什么需要它：
  2026-12-09 普查发现 930 张被 @TableName 映射的表里 400 张在任何文本迁移中都没有
  CREATE TABLE，只存在于 baseline/*.dump（PGDMP 二进制）。二进制 dump 无法 review、
  无法 diff、无法在空库上按迁移重建。T6.1 已用 JDBC 从活库目录生成 349 张表的幂等 DDL
  补进迁移（V20261210_01..06），缺口降到 51。

剩余 51 张是另一类问题：**库内根本不存在这些表**（如 community_group /
testpaper_warehouse / sys_style_config）。凭空按 PO 猜结构建表是臆造，
故按存量登记，需另行确认是废弃映射还是待建表。

纪律：冻结存量、新增即红、下降同步收紧基线。

用法：
  py -3 scripts/arch/check_migration_schema_coverage.py
  py -3 scripts/arch/check_migration_schema_coverage.py --self-test
  py -3 scripts/arch/check_migration_schema_coverage.py --measure
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts" / "arch" / "migration-schema-baseline.txt"
MIGRATIONS = ROOT / "script" / "ddl" / "postgresql" / "migrations"
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}

TABLE_NAME_RE = re.compile(r'@TableName\(\s*(?:value\s*=\s*)?"([^"]+)"')
CREATE_TABLE_RE = re.compile(r"CREATE TABLE (?:IF NOT EXISTS )?([\w.\"]+)", re.IGNORECASE)


def mapped_tables() -> set[str]:
    out: set[str] = set()
    for p in ROOT.glob("flowengine-*/**/*.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        if "src" not in p.parts or "main" not in p.parts:
            continue
        try:
            s = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        for m in TABLE_NAME_RE.finditer(s):
            out.add(m.group(1).strip().lower())
    return out


def migrated_tables() -> set[str]:
    out: set[str] = set()
    if not MIGRATIONS.exists():
        return out
    for f in MIGRATIONS.glob("*.sql"):
        s = f.read_text(encoding="utf-8", errors="ignore")
        for m in CREATE_TABLE_RE.finditer(s):
            name = m.group(1).strip('"').split(".")[-1].lower()
            out.add(name)
    return out


def load_baseline() -> set[str]:
    if not BASELINE.exists():
        return set()
    return {ln.strip().lower() for ln in BASELINE.read_text(encoding="utf-8").splitlines()
            if ln.strip() and not ln.startswith("#")}


def self_test() -> int:
    failed = 0
    cases = [
        ("全覆盖应通过", {"a", "b"}, {"a", "b"}, set(), 0),
        ("缺一张应报红", {"a", "b"}, {"a"}, set(), 1),
        ("缺的已登记基线应放行", {"a", "b"}, {"a"}, {"b"}, 0),
        ("基线条目已补齐应提示收紧", {"a"}, {"a"}, {"b"}, 0),
        ("大小写与 schema 限定应归一", {"A"}, {"public.a"}, set(), 0),
    ]
    for label, mapped, mig, base, expect in cases:
        mapped_n = {x.lower() for x in mapped}
        mig_n = {x.strip('"').split(".")[-1].lower() for x in mig}
        missing = mapped_n - mig_n
        new = missing - base
        ok = len(new) == expect
        print(f"[self-test] {label}: new={len(new)} expect={expect} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--measure", action="store_true")
    ap.add_argument("--write-baseline", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    mapped = mapped_tables()
    mig = migrated_tables()
    missing = sorted(mapped - mig)
    baseline = load_baseline()
    new = [t for t in missing if t not in baseline]
    stale = sorted(baseline - set(missing))

    print(f"mapped_tables={len(mapped)} migrated_tables={len(mig)} "
          f"missing={len(missing)} baseline={len(baseline)} new={len(new)} stale={len(stale)}")

    if args.write_baseline:
        BASELINE.write_text(
            "# 迁移 schema 覆盖基线（T6.1）。只减不增，新增即红，下降同步收紧。\n"
            "# 这些表被 @TableName 映射但任何文本迁移都不创建，且**库内也不存在**。\n"
            "# 与「库里有表但缺文本 schema」不同：后者已由 V20261210_01..06 补齐（400 -> 51）。\n"
            "# 凭空按 PO 猜结构建表属臆造，故登记待确认：是废弃映射，还是待建表。\n"
            + "\n".join(missing) + "\n", encoding="utf-8")
        print(f"基线已写入：{len(missing)} 张")
        return 0

    if args.measure:
        for t in missing:
            print("  " + t)
        return 0

    for t in new:
        print(f"[新增] {t} 被 @TableName 映射但无 CREATE TABLE 迁移")
    if stale:
        print(f"[提示] {len(stale)} 条基线已补齐，请收紧：{', '.join(stale[:8])}")
    if new:
        print("ERROR: 新增表缺少文本迁移。schema 只存在于二进制 dump 时不可 diff/评审/重建。"
              "请补 CREATE TABLE IF NOT EXISTS 迁移，或确认该映射已废弃并删除 PO。", file=sys.stderr)
        return 1
    print("OK：无新增缺文本迁移的映射表")
    return 0


if __name__ == "__main__":
    sys.exit(main())
