#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""迁移漂移校验（只读）。

对比磁盘上的 Flyway 迁移文件与数据库 `flyway_schema_history` 表，
发现「手工执行过但未登记」「文件被篡改」「版本号冲突」等漂移。

硬性约束：
  * 只执行 SELECT，不做任何写操作；
  * 口令只从环境变量 PGPASSWORD 读取（或 application-dev.yml 里的默认值），不打印、不进命令行参数。

判定分类：
  阻断（exit 1）
    DRIFT_SKIPPED   文件在磁盘、历史无、且版本 <= 最大已应用版本  → 疑似手工执行未登记
    FAILED          历史里有 success = false 的记录              → 迁移执行失败过
    CHECKSUM        已应用文件的 checksum 与历史不一致           → 文件被改动
    DUP_ON_DISK     同一版本号在磁盘上有多个文件                 → 版本号冲突
  提示（exit 0）
    PENDING         文件在磁盘、历史无、且版本 > 最大已应用版本  → 尚未执行，正常
    MISSING_FILE    历史里有、磁盘上没有对应文件                 → Flyway 保留旧记录属正常
    DUP_IN_HISTORY  历史里同一版本号出现多行
    UNRECOGNIZED    目录里不符合 V{version}__{desc}.sql 命名规范的文件

用法：
  py scripts/arch/check_migration_drift.py [--migrations <dir>] [--json]
  py scripts/arch/check_migration_drift.py --self-test    # 纯函数自检，不连库

退出码：
  0  未发现阻断级漂移（或自检通过）
  1  发现阻断级漂移（DRIFT_SKIPPED / FAILED / CHECKSUM / DUP_ON_DISK）
  2  环境不可用：psql 不存在、连不上库、查询失败
     —— CI 里据此跳过，不得与「发现漂移」混为一谈
  3  仓库问题：迁移目录不存在（必须阻断，不能当环境问题跳过）
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import zlib
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[2]
DEFAULT_MIGRATIONS = REPO_ROOT / "script" / "ddl" / "postgresql" / "migrations"
DEV_YML = REPO_ROOT / "flowengine-server" / "src" / "main" / "resources" / "application-dev.yml"

FILENAME_RE = re.compile(r"^V(?P<version>[0-9]+(?:[_.][0-9A-Za-z]+)*)__(?P<desc>.+)\.sql$")

BLOCKING = ("DRIFT_SKIPPED", "FAILED", "CHECKSUM", "DUP_ON_DISK")


# --------------------------------------------------------------------------- #
# Flyway 兼容的 checksum
# --------------------------------------------------------------------------- #
def _java_read_lines(text: str) -> list[str]:
    """模拟 java.io.BufferedReader#readLine：\\n、\\r、\\r\\n 都是分隔符且被丢弃。"""
    lines: list[str] = []
    cur: list[str] = []
    i = 0
    n = len(text)
    while i < n:
        c = text[i]
        if c == "\r":
            lines.append("".join(cur))
            cur = []
            if i + 1 < n and text[i + 1] == "\n":
                i += 1
        elif c == "\n":
            lines.append("".join(cur))
            cur = []
        else:
            cur.append(c)
        i += 1
    if cur:
        lines.append("".join(cur))
    return lines


def flyway_checksum(path: Path) -> int:
    """与 Flyway ChecksumCalculator 一致：UTF-8 逐行 readLine（丢换行）后 CRC32，转有符号 32 位。"""
    text = path.read_bytes().decode("utf-8")
    crc = 0
    for line in _java_read_lines(text):
        crc = zlib.crc32(line.encode("utf-8"), crc)
    value = crc & 0xFFFFFFFF
    return value - 0x100000000 if value >= 0x80000000 else value


# --------------------------------------------------------------------------- #
# 版本号
# --------------------------------------------------------------------------- #
def normalize_version(raw: str) -> str:
    """Flyway 把版本号里的下划线视作点：V20261208_03 → 20261208.3"""
    return raw.replace("_", ".")


def version_key(version: str) -> tuple:
    """按点分段比较；数字段按数值，其余按字符串。"""
    parts: list = []
    for seg in version.split("."):
        parts.append((0, int(seg), "") if seg.isdigit() else (1, 0, seg))
    return tuple(parts)


# --------------------------------------------------------------------------- #
# 连接信息
# --------------------------------------------------------------------------- #
def read_datasource() -> dict:
    """从 application-dev.yml 解析数据源 url / username / password 默认值。

    标准 libpq 环境变量（PGHOST / PGPORT / PGDATABASE / PGUSER）存在时优先，
    便于 CI 在挂了 PostgreSQL 服务时直接复用同一份脚本。
    """
    info = {"host": "localhost", "port": "5432", "database": "postgres", "user": "postgres", "password": ""}
    if DEV_YML.exists():
        text = DEV_YML.read_text(encoding="utf-8", errors="replace")

        m = re.search(r"jdbc:postgresql://([\w.\-]+):(\d+)/([\w\-]+)", text)
        if m:
            info["host"], info["port"], info["database"] = m.group(1), m.group(2), m.group(3)

        m = re.search(r"username:\s*\$\{[^:}]+:([^}]+)\}", text)
        if m:
            info["user"] = m.group(1).strip()

        m = re.search(r"password:\s*\$\{SPRING_DATASOURCE_PASSWORD:([^}]+)\}", text)
        if m:
            info["password"] = m.group(1).strip()

    for env_key, field in (
        ("PGHOST", "host"),
        ("PGPORT", "port"),
        ("PGDATABASE", "database"),
        ("PGUSER", "user"),
    ):
        value = os.environ.get(env_key)
        if value:
            info[field] = value.strip()

    return info


def query_history() -> list[dict]:
    ds = read_datasource()
    password = os.environ.get("PGPASSWORD") or ds["password"]
    psql = os.environ.get("PSQL_BIN") or "psql"

    env = dict(os.environ)
    env["PGPASSWORD"] = password
    env["PGCLIENTENCODING"] = "UTF8"

    sql = (
        "SELECT installed_rank, version, description, type, checksum, success "
        "FROM flyway_schema_history ORDER BY installed_rank;"
    )
    cmd = [
        psql, "-X", "-q", "-t", "-A", "-F", "\t",
        "-h", ds["host"], "-p", ds["port"], "-U", ds["user"], "-d", ds["database"],
        "-c", sql,
    ]
    proc = None
    try:
        proc = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", env=env)
    except FileNotFoundError:
        sys.stderr.write(
            f"环境不可用：找不到 psql 可执行文件（{psql}）。"
            "可用 PSQL_BIN 指定绝对路径；CI 无库环境应按 exit 2 跳过。\n"
        )
        sys.exit(2)
    if proc.returncode != 0:
        sys.stderr.write("环境不可用：查询 flyway_schema_history 失败：\n" + proc.stderr.strip() + "\n")
        sys.exit(2)

    rows: list[dict] = []
    for line in proc.stdout.splitlines():
        if not line.strip():
            continue
        cols = line.split("\t")
        if len(cols) < 6:
            continue
        rank, version, desc, typ, checksum, success = cols[:6]
        rows.append({
            "installed_rank": int(rank) if rank.strip().isdigit() else 0,
            "version": version.strip(),
            "description": desc.strip(),
            "type": typ.strip(),
            "checksum": int(checksum) if checksum.strip().lstrip("-").isdigit() else None,
            "success": success.strip().lower() in ("t", "true"),
        })
    return rows


# --------------------------------------------------------------------------- #
# 磁盘扫描
# --------------------------------------------------------------------------- #
def scan_disk(directory: Path) -> tuple[dict, list[str]]:
    """返回 (version -> [文件路径], 不符合命名规范的文件名)。"""
    by_version: dict[str, list[Path]] = {}
    unrecognized: list[str] = []
    if not directory.is_dir():
        sys.stderr.write(f"迁移目录不存在：{directory}\n")
        sys.exit(3)

    for path in sorted(directory.iterdir()):
        if not path.is_file():
            continue
        m = FILENAME_RE.match(path.name)
        if not m:
            unrecognized.append(path.name)
            continue
        version = normalize_version(m.group("version"))
        by_version.setdefault(version, []).append(path)
    return by_version, unrecognized


# --------------------------------------------------------------------------- #
# 自检（不连库）
# --------------------------------------------------------------------------- #
def self_test() -> int:
    """校验最容易改坏的三块：readLine 语义、Flyway 版本号规范化、文件名校验。"""
    failures: list[str] = []

    # 1) readLine：\n / \r\n / \r 都是分隔符且被丢弃，末尾无换行也要产出一行
    cases = {
        "a\nb\n": ["a", "b"],
        "a\r\nb": ["a", "b"],
        "a\rb\r": ["a", "b"],
        "abc": ["abc"],
        "": [],
    }
    for text, expected in cases.items():
        got = _java_read_lines(text)
        if got != expected:
            failures.append(f"_java_read_lines({text!r}) = {got!r}，期望 {expected!r}")

    # 2) checksum：单行 "abc" 的 CRC32 是公开已知值 0x352441C2（正数，不触发有符号转换）
    if flyway_checksum_bytes(b"abc") != 0x352441C2:
        failures.append("flyway_checksum_bytes(b'abc') 与已知 CRC32 0x352441C2 不符")
    # CRC32 是流式哈希：逐行丢弃换行后拼接，等价于直接对拼接串求 CRC。
    # 这条断言锁住「换行被 readLine 丢弃」的口径——若哪天改成按行分别求值再相加，这里会立刻失败。
    if flyway_checksum_bytes(b"a\nb") != flyway_checksum_bytes(b"ab"):
        failures.append("换行未按 readLine 语义丢弃：'a\\nb' 与 'ab' 的 checksum 应相同")
    if flyway_checksum_bytes(b"a\r\nb") != flyway_checksum_bytes(b"a\nb"):
        failures.append("CRLF 与 LF 的 checksum 应一致（readLine 两者都当分隔符）")

    # 3) 版本号规范化与比较
    # 库里的 flyway_schema_history.version 形如 20261208.01（保留前导零），
    # 磁盘 V20261208_01__x.sql 只需把下划线换成点即可字符串对齐；
    # 而带/不带前导零的两种写法必须按数值等价，否则 dict 查不到会误报 DRIFT_SKIPPED。
    if normalize_version("20261208_01") != "20261208.01":
        failures.append("normalize_version 未把下划线视作点")
    if version_key("20261208.03") != version_key("20261208.3"):
        failures.append("version_key 未按数值比较数字段（03 与 3 应等价）")
    if not version_key("20261208.3") < version_key("20261208.10"):
        failures.append("version_key 未按数值比较数字段（3 应小于 10）")
    if not version_key("20261207.99") < version_key("20261208.1"):
        failures.append("version_key 日期段比较错误")

    # 4) 文件名规范
    if not FILENAME_RE.match("V20261209_01__add_table.sql"):
        failures.append("合法迁移文件名被误判为不规范")
    for bad in ("20261209_01__x.sql", "V20261209_01_x.sql", "V20261209_01__x.txt", "R__x.sql"):
        if FILENAME_RE.match(bad):
            failures.append(f"非法文件名被误判为合法：{bad}")

    if failures:
        for f in failures:
            sys.stderr.write("[self-test FAIL] " + f + "\n")
        return 1
    print("[self-test OK] readLine 语义 / checksum / 版本号 / 文件名 全部通过")
    return 0


def flyway_checksum_bytes(data: bytes) -> int:
    """与 flyway_checksum 同口径，但直接吃字节（自检用）。"""
    crc = 0
    for line in _java_read_lines(data.decode("utf-8")):
        crc = zlib.crc32(line.encode("utf-8"), crc)
    value = crc & 0xFFFFFFFF
    return value - 0x100000000 if value >= 0x80000000 else value


# --------------------------------------------------------------------------- #
# 主流程
# --------------------------------------------------------------------------- #
def main() -> int:
    ap = argparse.ArgumentParser(description="Flyway 迁移漂移校验（只读）")
    ap.add_argument("--migrations", default=str(DEFAULT_MIGRATIONS), help="迁移目录")
    ap.add_argument("--json", action="store_true", help="输出 JSON")
    ap.add_argument("--self-test", action="store_true", help="纯函数自检，不连库")
    args = ap.parse_args()

    if args.self_test:
        return self_test()

    directory = Path(args.migrations)
    disk, unrecognized = scan_disk(directory)
    history = query_history()

    applied = [r for r in history if r["type"] != "BASELINE"]
    hist_by_version: dict[str, list[dict]] = {}
    for row in applied:
        hist_by_version.setdefault(row["version"], []).append(row)

    max_applied = max((version_key(r["version"]) for r in applied), default=None)

    findings: dict[str, list[str]] = {k: [] for k in (
        "DRIFT_SKIPPED", "FAILED", "CHECKSUM", "DUP_ON_DISK",
        "PENDING", "MISSING_FILE", "DUP_IN_HISTORY", "UNRECOGNIZED",
    )}

    # FAILED
    for row in applied:
        if not row["success"]:
            findings["FAILED"].append(f"version={row['version']} rank={row['installed_rank']}")

    # DUP_IN_HISTORY
    for version, rows in hist_by_version.items():
        if len(rows) > 1:
            findings["DUP_IN_HISTORY"].append(f"version={version} 行数={len(rows)}")

    # DUP_ON_DISK
    for version, paths in disk.items():
        if len(paths) > 1:
            findings["DUP_ON_DISK"].append(
                f"version={version} 文件=" + ", ".join(p.name for p in paths)
            )

    # CHECKSUM / PENDING / DRIFT_SKIPPED
    checksum_checked = 0
    for version, paths in disk.items():
        if len(paths) != 1:
            continue
        path = paths[0]
        rows = hist_by_version.get(version)
        if rows:
            recorded = rows[0]["checksum"]
            if recorded is not None:
                checksum_checked += 1
                actual = flyway_checksum(path)
                if actual != recorded:
                    findings["CHECKSUM"].append(
                        f"version={version} 文件={path.name} 历史={recorded} 磁盘={actual}"
                    )
            continue
        # 历史无记录
        if max_applied is None or version_key(version) <= max_applied:
            findings["DRIFT_SKIPPED"].append(f"version={version} 文件={path.name}")
        else:
            findings["PENDING"].append(f"version={version} 文件={path.name}")

    # MISSING_FILE
    for version, rows in hist_by_version.items():
        if version not in disk:
            findings["MISSING_FILE"].append(f"version={version} 历史描述={rows[0]['description']}")

    # UNRECOGNIZED
    for name in unrecognized:
        findings["UNRECOGNIZED"].append(name)

    blocking_hits = sum(len(findings[k]) for k in BLOCKING)
    summary = {
        "migrations_dir": str(directory),
        "disk_files": sum(len(v) for v in disk.values()),
        "disk_versions": len(disk),
        "history_rows": len(history),
        "history_versions": len(hist_by_version),
        "max_applied_version": max(
            (r["version"] for r in applied), key=version_key, default=None
        ),
        "checksum_compared": checksum_checked,
        "blocking": blocking_hits,
    }

    if args.json:
        print(json.dumps({"summary": summary, "findings": findings}, ensure_ascii=False, indent=2))
    else:
        print("=== 迁移漂移校验（只读）===")
        print(f"迁移目录      : {summary['migrations_dir']}")
        print(f"磁盘          : {summary['disk_files']} 个文件 / {summary['disk_versions']} 个版本")
        print(f"历史          : {summary['history_rows']} 行 / {summary['history_versions']} 个版本"
              f"（已排除 BASELINE）")
        print(f"最大已应用版本: {summary['max_applied_version']}")
        print(f"checksum 比对 : {summary['checksum_compared']} 个已应用文件")
        print()
        for key in ("DRIFT_SKIPPED", "FAILED", "CHECKSUM", "DUP_ON_DISK",
                    "PENDING", "MISSING_FILE", "DUP_IN_HISTORY", "UNRECOGNIZED"):
            items = findings[key]
            if not items:
                continue
            tag = "阻断" if key in BLOCKING else "提示"
            print(f"[{tag}] {key}（{len(items)}）")
            for item in items:
                print(f"    {item}")
        print()
        if blocking_hits:
            print(f"结论：发现 {blocking_hits} 处漂移，校验失败。")
        else:
            print("结论：未发现漂移。")

    return 1 if blocking_hits else 0


if __name__ == "__main__":
    sys.exit(main())
