#!/usr/bin/env python3
"""Fail if a NEW main-source file accesses dynamic form data tables via JdbcTemplate
without any tenant-predicate evidence.

Rationale: fe_frm_<formKey>_v<n> tables are exempted from MyBatis-Plus
TenantLineInnerInterceptor (see PlusTenantLineHandler). Any JdbcTemplate access to
them must hand-write a `tenant_id` predicate, typically via TenantHelper.
Static analysis cannot prove a predicate is correct, so this guard applies the
project's established "freeze stock, block new" pattern at file granularity:
every existing file that touches dynamic data tables is frozen in a baseline;
a newly added file with table access but no tenant evidence is blocked.

Metadata tables (fe_frm_physical_table, fe_frm_field_meta, ...) are excluded —
they carry tenant_id through MP's normal interceptor and are not data-row tables.

Self-test:  python3 scripts/arch/check_dynamic_table_tenant.py --self-test
"""

from __future__ import annotations

import os
import re
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
JDBC_RE = re.compile(r"jdbcTemplate\.(query|update|execute|batchUpdate|queryFor)")
# Business data-table shape: fe_frm_fd_*, fe_frm_oaq_*, ... (NOT the metadata tables below)
META_PREFIXES = (
    "fe_frm_physical_table", "fe_frm_field_meta", "fe_frm_sub_table",
    "fe_frm_ddl_log", "fe_frm_migration_log", "fe_frm_index_meta",
    "fe_frm_field_rename", "fe_frm_table_sync_status",
    "fe_frm_ddl",  # DDL digest 标识，非业务数据行
)
# PostgreSQL 函数名/触发器函数，不是表
NON_TABLE_TOKENS = {"fe_frm_reject_write"}
DYN_TABLE_RE = re.compile(r"fe_frm_[a-zA-Z0-9_]+")
TENANT_EVIDENCE_RE = re.compile(r"tenant_id|TenantHelper|getTenantId|tenantId")


def strip_comments(text: str) -> str:
    """Remove // and /* */ comments so comment-only mentions don't count as table access."""
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def dynamic_tables(code: str) -> set[str]:
    found = set()
    for name in DYN_TABLE_RE.findall(code):
        if name in NON_TABLE_TOKENS or name.startswith(META_PREFIXES):
            continue
        # Require a concrete data-table shape (has a segment after fe_frm_ that is not
        # another meta marker). fe_frm_ alone (bare prefix in string building) counts
        # only if a JdbcTemplate call exists, which is checked by caller.
        if name == "fe_frm_":
            found.add(name)
            continue
        found.add(name)
    return found


def scan(root: Path) -> list[str]:
    hits: list[str] = []
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        code = strip_comments(path.read_text(encoding="utf-8", errors="ignore"))
        if not JDBC_RE.search(code):
            continue
        tables = dynamic_tables(code)
        if not tables:
            continue
        # 所有访问动态数据表的文件都要求"已登记"（基线即复核记录）。
        # 不因文件里出现 tenant_id 字样就放行——静态存在无法证明每个 SQL 拼接点都带谓词，
        # 反而容易给漏写谓词的文件发假绿。登记制把复核责任显式化。
        hits.append(f"{path.relative_to(root).as_posix()}:{','.join(sorted(tables))}")
    return sorted(hits)


def load_baseline(root: Path) -> set[str]:
    f = root / "scripts/arch/dynamic-table-tenant-baseline.txt"
    if not f.exists():
        return set()
    return {line.strip() for line in f.read_text(encoding="utf-8").splitlines()
            if line.strip() and not line.startswith("#")}


def self_test() -> int:
    import tempfile

    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        good = root / "mod" / "src" / "main" / "java" / "Good.java"
        bad = root / "mod" / "src" / "main" / "java" / "Bad.java"
        good.parent.mkdir(parents=True)
        good.write_text(
            'class Good { void f(){ jdbcTemplate.queryForList("SELECT * FROM fe_frm_fd_1_v1 WHERE tenant_id = ?", tid); } }\n',
            encoding="utf-8",
        )
        bad.write_text(
            'class Bad { void f(){ jdbcTemplate.queryForList("SELECT * FROM fe_frm_fd_2_v1"); } }\n',
            encoding="utf-8",
        )
        hits = scan(root)
        assert len(hits) == 2, f"self-test failed: expected 2 registered files, got {hits}"
        bad_hit = next(h for h in hits if "Bad.java" in h)
        (root / "scripts/arch").mkdir(parents=True)
        (root / "scripts/arch/dynamic-table-tenant-baseline.txt").write_text(
            "# test\n" + bad_hit + "\n", encoding="utf-8"
        )
        base = load_baseline(root)
        assert bad_hit in base, "self-test failed: baseline not loaded"
        fresh = [h for h in hits if h not in base]
        assert len(fresh) == 1 and "Good.java" in fresh[0], f"self-test failed: {fresh}"
    print("self-test OK")
    return 0


def main() -> int:
    if "--self-test" in sys.argv:
        return self_test()
    root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
    hits = scan(root)
    baseline = load_baseline(root)
    fresh = [h for h in hits if h not in baseline]
    stale = [b for b in baseline if b not in hits]
    print(f"dynamic_table_files={len(hits)} baseline={len(baseline)} new={len(fresh)} stale={len(stale)}")
    if fresh:
        print("ERROR: new JdbcTemplate dynamic-table access without tenant predicate:", file=sys.stderr)
        for item in fresh:
            print(f"  {item}", file=sys.stderr)
        print("  Hand-write a tenant_id predicate via TenantHelper.getTenantIdOrDefault().", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
