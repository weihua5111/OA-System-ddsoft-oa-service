#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""排查「未应用的迁移里，有哪些 CREATE TABLE IF NOT EXISTS 撞上库里已存在的表」。

为什么需要：Flyway 开了 out-of-order 补跑，`CREATE TABLE IF NOT EXISTS <已存在的表>` 会静默跳过，
随后同一条迁移里的建索引 / 改列就会因列不存在而失败，直接让应用启动不了
（V20270122_08__notice.sql 就是这样炸的）。逐个试错成本太高，这里一次性扫出来。

输入（由调用方用 psql 导出）：
  - $TEMP/flyway_hist.txt   每行 `version|success`
  - $TEMP/pg_tables.txt     每行一个 public 表名
"""
from __future__ import annotations

import io
import os
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MIGRATIONS = ROOT / "script" / "ddl" / "postgresql" / "migrations"

CREATE_RE = re.compile(r"CREATE\s+TABLE\s+(?:IF\s+NOT\s+EXISTS\s+)?([a-zA-Z_][a-zA-Z0-9_]*)",
                       re.IGNORECASE)
VERSION_RE = re.compile(r"^V(\d+)_(\d+)__")


def main() -> int:
    tmp = Path(os.environ.get("TEMP", "."))
    hist_raw = io.open(str(tmp / "flyway_hist.txt"), encoding="utf-8-sig", errors="replace").read()
    tables_raw = io.open(str(tmp / "pg_tables.txt"), encoding="utf-8-sig", errors="replace").read()

    applied = set()
    for line in hist_raw.splitlines():
        line = line.strip()
        if not line or "|" not in line:
            continue
        version, success = line.split("|", 1)
        applied.add(version.strip())
    tables = {t.strip() for t in tables_raw.splitlines() if t.strip()}

    print("[migration-scan] appliedVersions=%d existingTables=%d" % (len(applied), len(tables)))

    pending = []
    for path in sorted(MIGRATIONS.glob("*.sql")):
        m = VERSION_RE.match(path.name)
        if not m:
            continue
        version = "%s.%s" % (m.group(1), m.group(2))
        if version in applied:
            continue
        text = io.open(str(path), encoding="utf-8", errors="replace").read()
        created = [t.lower() for t in CREATE_RE.findall(text)]
        pending.append((path.name, version, created))

    print("[migration-scan] 未应用的迁移 %d 个" % len(pending))
    collisions = []
    for name, version, created in pending:
        hits = [t for t in created if t in {x.lower() for x in tables}]
        if hits:
            collisions.append((name, version, hits))

    if not collisions:
        print("[migration-scan] 无表名冲突")
    for name, version, hits in collisions:
        print("  冲突 %s (version=%s) -> 已存在的表：%s" % (name, version, ", ".join(hits)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
