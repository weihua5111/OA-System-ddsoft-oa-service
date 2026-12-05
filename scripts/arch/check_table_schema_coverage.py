#!/usr/bin/env python3
"""Check that every table mapped by a @TableName PO actually exists in the database.

Why this gate exists (added 2026-12-05): 95 tables are mapped by POs in modules
that ARE wired into flowengine-server, referenced by live mappers/services, but
do not exist in the database and have no CREATE TABLE in any migration. The
first one to be hit in production was ``fe_wf_step_operation_config`` — the
task list logged 180 ``relation does not exist`` errors before the exception was
swallowed into a WARN. A table that no migration creates and no baseline dump
contains is invisible to every other gate: compilation succeeds, Flyway
succeeds, and the failure only appears at runtime.

The gate is READ-ONLY: it only reads the code and queries information_schema.
It never writes to the database.

Connection: standard libpq environment variables are used
(PGHOST / PGPORT / PGDATABASE / PGUSER / PGPASSWORD). The psql binary is taken
from PATH, or from FLOWENGINE_PG_BIN / PG_BIN.

Behaviour:
  * no database reachable -> report "skipped" and exit 0 (CI has no PostgreSQL
    service, see .github/workflows/ci.yml; the check must not break the build)
  * default mode           -> report only, exit 0
  * --check                -> exit 1 when a mapped table is missing

Self-test:  python3 scripts/arch/check_table_schema_coverage.py --self-test
"""

from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
from pathlib import Path

SKIP_DIRS = {"target", ".git", "build", "node_modules", ".idea", ".vscode", "kkfileview"}
TABLE_NAME_RE = re.compile(r'@TableName\(\s*(?:value\s*=\s*)?"([^"]+)"')
PG_CONNECT_TIMEOUT_SECONDS = 30
REPORT_SQL = (
    "SELECT table_name FROM information_schema.tables "
    "WHERE table_type = 'BASE TABLE' "
    "AND table_schema NOT IN ('pg_catalog', 'information_schema') "
    "ORDER BY 1"
)


def find_psql() -> str | None:
    for env in ("FLOWENGINE_PG_BIN", "PG_BIN"):
        candidate = os.environ.get(env)
        if candidate and Path(candidate).exists():
            return candidate
    return shutil.which("psql")


def fetch_database_tables(psql: str) -> set[str]:
    # -w (--no-password): psql must never prompt. A prompt in a non-tty parent
    # either hangs forever (stdin stays open) or blocks on a TTY that nobody
    # is there to type into. The gate has to fail fast, not wait.
    cmd = [psql, "-w", "-At", "-v", "ON_ERROR_STOP=1", "-c", REPORT_SQL]
    env = dict(os.environ)
    # PGCONNECT_TIMEOUT caps the TCP handshake. Without it libpq can sit on
    # an unreachable host (e.g. the IPv6 half of "localhost") for the OS
    # default, which is minutes.
    env.setdefault("PGCONNECT_TIMEOUT", str(PG_CONNECT_TIMEOUT_SECONDS))
    # stdin=DEVNULL is the second layer: if anything still tries to read a
    # secret, it gets EOF immediately instead of blocking.
    result = subprocess.run(
        cmd,
        capture_output=True,
        text=True,
        encoding="utf-8",
        stdin=subprocess.DEVNULL,
        env=env,
        timeout=PG_CONNECT_TIMEOUT_SECONDS + 10,
    )
    if result.returncode != 0:
        raise RuntimeError(result.stderr.strip() or "psql failed")
    return {line.strip() for line in result.stdout.splitlines() if line.strip()}


def scan_code_tables(root: Path) -> dict[str, list[str]]:
    """Map table name -> list of "module/Class" that map it."""
    locations: dict[str, list[str]] = {}
    for path in root.rglob("*.java"):
        if any(part in SKIP_DIRS for part in path.parts):
            continue
        if f"{os.sep}main{os.sep}" not in str(path):
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        names = TABLE_NAME_RE.findall(text)
        if not names:
            continue
        relative = path.relative_to(root).as_posix()
        module = relative.split("/")[0]
        class_name = path.stem
        for name in names:
            locations.setdefault(name, []).append(f"{module}/{class_name}")
    return locations


def compare(code_tables: dict[str, list[str]], db_tables: set[str]) -> list[tuple[str, list[str]]]:
    return sorted(
        ((name, sorted(set(owners))) for name, owners in code_tables.items() if name not in db_tables),
        key=lambda item: item[0],
    )


def self_test() -> int:
    code = {
        "fe_existing": ["mod/ExistingPO"],
        "fe_missing": ["mod/MissingPO"],
    }
    db = {"fe_existing"}
    missing = compare(code, db)
    assert [name for name, _ in missing] == ["fe_missing"], f"self-test failed: {missing}"
    assert missing[0][1] == ["mod/MissingPO"], f"self-test failed: owners -> {missing[0][1]}"
    assert compare({"a": ["x"]}, {"a"}) == [], "self-test failed: no false positive"
    assert compare({}, set()) == [], "self-test failed: empty input"
    print("self-test OK")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", nargs="?", default=str(Path(__file__).resolve().parents[2]))
    parser.add_argument("--check", action="store_true", help="exit 1 when a mapped table is missing")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    root = Path(args.root).resolve()
    code_tables = scan_code_tables(root)
    print(f"code_mapped_tables={len(code_tables)}")

    psql = find_psql()
    if not psql:
        print("skipped: psql binary not found (set FLOWENGINE_PG_BIN or PG_BIN)")
        return 0

    try:
        db_tables = fetch_database_tables(psql)
    except Exception as exc:  # noqa: BLE001 - any failure means "no database", not a crash
        print(f"skipped: database not reachable ({exc})")
        return 0

    print(f"database_tables={len(db_tables)}")
    missing = compare(code_tables, db_tables)
    print(f"missing_tables={len(missing)}")
    for name, owners in missing:
        print(f"  {name} :: {', '.join(owners)}")

    if missing and args.check:
        print(
            "ERROR: tables mapped by @TableName do not exist in the database. "
            "Create them via a Flyway migration (do not hand-edit the dump).",
            file=sys.stderr,
        )
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
