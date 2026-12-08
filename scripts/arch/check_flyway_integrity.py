#!/usr/bin/env python3
"""Flyway 迁移完整性门禁（纯静态、只读、不连库）。

为什么需要这个门禁（2026-12-07 新增）
    编码规范 §2.4 要求：迁移放在 ``script/ddl/postgresql/migrations/``，命名
    ``V{yyyyMMdd}_{NN}__{描述}.sql``，版本号全局唯一，且**已应用迁移内容永久冻结**。

    但这套约定目前没有任何工具强制：

    * ``application.yml:260-261`` 的 ``ignore-migration-patterns: ["*:missing"]``
      让「库里有、仓库里没有」的迁移不再报错；
    * ``application.yml:266`` 的 ``out-of-order: true`` 让「插到已应用版本之前」
      的迁移也能补跑；
    * ``application-dev.yml:488`` 的 ``validate-on-migrate: false`` 在 dev 直接
      关掉校验（连 checksum 都不比）。

    三项叠加的结果是：把一个已应用的迁移改掉、删掉、或者新加一个版本号与
    已有迁移「规范化后相等」的文件，**不会有任何一道门禁报警**，直到某台
    机器启动时 Flyway 抛 duplicate version 才炸。

    本门禁补上其中**不需要连库就能查**的部分：

    1. 文件名必须是 Flyway 认得的 ``V{版本}__{描述}.sql`` 或 ``R__{描述}.sql``；
    2. 版本号全局唯一 —— 按 **Flyway 的真实口径**比较（依据 ``flyway-core-12.4.0.jar``
       的 ``javap -c`` 反编译：``_`` 与 ``.`` 等价、每段用 ``BigInteger`` 解析故
       前导零被忽略、末尾 0 段被剥掉），因此 ``20261206_01`` 与 ``20261206_1``、
       ``20261206.01``、``1.0`` 与 ``1`` 在 Flyway 眼里都是同一个版本；
    3. 新增迁移必须符合 ``V{yyyyMMdd}_{NN}`` 命名，日期必须是真实存在的日期，
       且版本号每一段都必须是纯数字（非数字段会让 Flyway 启动时抛异常）；
    4. 门禁扫描的目录必须与 ``flyway.locations`` 配置一致 —— 否则门禁会在
       错误的地方「全绿」。

    **不在本门禁范围内**（需要连库，另行处理）：已应用迁移的 checksum 是否被
    改动、库里是否存在仓库没有的迁移。这两项受上面三条配置影响，属于治理风险，
    详见评估报告 N-4。

行为
    * 默认模式：发现违规 exit 1（CI 直接调用即门禁）
    * ``--report``：只打印，exit 0
    * ``--self-test``：用临时目录里的 fixture 自检，防止规则被改坏后仍假绿

存量基线：``scripts/arch/flyway-naming-baseline.txt`` 登记了 23 个历史命名
（22 个无 ``_NN`` 序号 + 1 个 ``V1.0.2``）。基线只允许变短。
"""

from __future__ import annotations

import argparse
import re
import sys
import tempfile
from datetime import date
from pathlib import Path

DEFAULT_MIGRATIONS_DIR = "script/ddl/postgresql/migrations"
BASELINE_FILE = "scripts/arch/flyway-naming-baseline.txt"
SERVER_YML = "flowengine-server/src/main/resources/application.yml"

# Flyway 的版本分隔符：'_' 与 '.' 等价（库中历史表存的是 20261205.01 这种形式）
VERSION_SPLIT_RE = re.compile(r"[._]")
VERSIONED_RE = re.compile(r"^V(?P<version>.+?)__(?P<desc>.+)\.sql$")
REPEATABLE_RE = re.compile(r"^R__(?P<desc>.+)\.sql$")
CONFORMING_VERSION_RE = re.compile(r"^(?P<day>\d{8})_(?P<seq>\d{2})$")
DESC_RE = re.compile(r"^[A-Za-z0-9_.\-]+$")


def normalize_version(version: str) -> tuple[str | None, str | None]:
    """按 Flyway 12.4.0 ``MigrationVersion`` 的真实口径规范化版本号。

    口径来自对 ``flyway-core-12.4.0.jar`` 的 ``javap -c`` 反编译：

    * 构造器先做 ``version.replace('_', '.')`` —— 下划线与点等价；
    * ``tokenize`` 用 ``SPLIT_REGEX = \\.(?=\\d)`` 切分；
    * 每段交给 ``new BigInteger(part)`` —— **前导零被忽略**，且非数字段会抛
      ``FlywayException``（应用启动直接失败）；
    * ``tokenize`` 会**剥掉末尾的 0 段** —— ``1.0`` 与 ``1``、``20261207_00``
      与 ``20261207`` 是同一个版本；
    * ``equals`` 走 ``compareTo == 0``，短列表用 ``getOrZero`` 补零比较。

    返回 ``(规范化键, 错误信息)``；解析失败时键为 None。
    """
    text = version.replace("_", ".")
    parts = re.split(r"\.(?=\d)", text)
    numbers: list[int] = []
    for part in parts:
        if not part.isdigit():
            return None, (
                f"版本号段 {part!r} 不是纯数字 —— Flyway 用 BigInteger 解析，"
                "会在启动时抛 FlywayException"
            )
        numbers.append(int(part))
    while numbers and numbers[-1] == 0:
        numbers.pop()
    return ".".join(str(n) for n in numbers), None


def load_baseline(root: Path) -> set[str]:
    path = root / BASELINE_FILE
    if not path.exists():
        return set()
    names = set()
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            names.add(line)
    return names


def parse_flyway_locations(root: Path) -> list[str]:
    """从 application.yml 读 spring.flyway.locations 的 filesystem 目录。

    解析失败返回空列表 —— 调用方据此退回到默认目录，不做「配置与门禁不一致」
    的判定（避免因为 yml 结构变化而误红）。
    """
    path = root / SERVER_YML
    if not path.exists():
        return []
    lines = path.read_text(encoding="utf-8", errors="ignore").splitlines()
    in_flyway = False
    in_locations = False
    dirs: list[str] = []
    for line in lines:
        if re.match(r"^  flyway:\s*$", line):
            in_flyway = True
            continue
        if not in_flyway:
            continue
        if re.match(r"^  \S", line):  # 回到 spring 下的下一个键
            break
        if re.match(r"^    locations:\s*$", line):
            in_locations = True
            continue
        if in_locations:
            m = re.match(r"^      -\s*filesystem:(.+?)\s*$", line)
            if m:
                dirs.append(m.group(1).strip())
                continue
            if line.strip() == "" or line.strip().startswith("#"):
                continue
            if re.match(r"^    \S", line):
                break
    return dirs


def check_directory(migrations: Path, baseline: set[str]) -> tuple[list[str], list[str], dict[str, int]]:
    """返回 (违规列表, 提示列表, 统计)。"""
    violations: list[str] = []
    notes: list[str] = []
    stats = {"files": 0, "versioned": 0, "repeatable": 0, "baselined": 0, "conforming": 0}

    if not migrations.is_dir():
        return [f"迁移目录不存在：{migrations}"], notes, stats

    entries = sorted(p for p in migrations.iterdir() if p.is_file())
    seen: dict[str, list[str]] = {}
    repeatable_desc: dict[str, list[str]] = {}
    per_day_seq: dict[str, list[int]] = {}
    present = {p.name for p in entries}

    for path in entries:
        name = path.name
        stats["files"] += 1
        if not name.endswith(".sql"):
            notes.append(f"非 .sql 文件（Flyway 会忽略）：{name}")
            continue

        m_rep = REPEATABLE_RE.match(name)
        if m_rep:
            stats["repeatable"] += 1
            repeatable_desc.setdefault(m_rep.group("desc"), []).append(name)
            continue

        m = VERSIONED_RE.match(name)
        if not m:
            if name in baseline:
                stats["baselined"] += 1
                continue
            violations.append(
                f"{name} :: 文件名不是 Flyway 认得的形式（应为 V{{版本}}__{{描述}}.sql 或 R__{{描述}}.sql）"
            )
            continue

        stats["versioned"] += 1
        version = m.group("version")
        desc = m.group("desc")
        key, err = normalize_version(version)
        if err:
            violations.append(f"{name} :: {err}")
            continue
        seen.setdefault(key, []).append(name)

        if not DESC_RE.match(desc):
            violations.append(f"{name} :: 描述部分含非常规字符（只允许字母/数字/下划线/点/连字符）")

        m_conf = CONFORMING_VERSION_RE.match(version)
        if not m_conf:
            if name in baseline:
                stats["baselined"] += 1
            else:
                violations.append(
                    f"{name} :: 版本号 {version} 不符合 V{{yyyyMMdd}}_{{NN}} 规范（且不在命名基线里）"
                )
            continue

        stats["conforming"] += 1
        day = m_conf.group("day")
        seq = int(m_conf.group("seq"))
        try:
            date(int(day[0:4]), int(day[4:6]), int(day[6:8]))
        except ValueError:
            violations.append(f"{name} :: 版本号里的日期 {day} 不是真实日期")
        per_day_seq.setdefault(day, []).append(seq)

    for key, names in sorted(seen.items()):
        if len(names) > 1:
            violations.append(
                "版本号重复（Flyway 规范化后相等）：%s -> %s" % (key, "、".join(sorted(names)))
            )

    for desc, names in sorted(repeatable_desc.items()):
        if len(names) > 1:
            notes.append(f"可重复迁移描述重复：{desc} -> {'、'.join(sorted(names))}")

    for day, seqs in sorted(per_day_seq.items()):
        ordered = sorted(seqs)
        if ordered != list(range(ordered[0], ordered[0] + len(ordered))):
            notes.append(f"{day} 的 _NN 序号不连续：{ordered}")

    for name in sorted(baseline):
        if name not in present:
            notes.append(f"基线条目已不存在，可从 {BASELINE_FILE} 删除：{name}")

    return violations, notes, stats


def self_test() -> int:
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        migrations = root / DEFAULT_MIGRATIONS_DIR
        migrations.mkdir(parents=True)
        (root / BASELINE_FILE).parent.mkdir(parents=True, exist_ok=True)
        (root / BASELINE_FILE).write_text("V20260409__legacy.sql\n", encoding="utf-8")

        def write(names: list[str]) -> None:
            for existing in migrations.glob("*"):
                existing.unlink()
            for n in names:
                (migrations / n).write_text("-- fixture\n", encoding="utf-8")

        # 1) 合规文件 + 基线内存量 -> 无违规
        write([
            "V20261207_01__ok_one.sql",
            "V20261207_02__ok_two.sql",
            "V20260409__legacy.sql",
            "R__refresh_view.sql",
        ])
        v, _n, s = check_directory(migrations, load_baseline(root))
        assert v == [], f"self-test failed: 合规输入不应有违规 -> {v}"
        assert s["conforming"] == 2 and s["baselined"] == 1 and s["repeatable"] == 1, s

        # 2) 规范化后重复的版本号 -> 必须报
        write(["V20261207_01__a.sql", "V20261207_1__b.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("版本号重复" in x for x in v), f"self-test failed: 未识别规范化重复 -> {v}"

        # 3) 下划线与点等价、前导零忽略、末尾 0 段剥掉
        assert normalize_version("20261206_01")[0] == normalize_version("20261206.01")[0] == "20261206.1"
        assert normalize_version("1.0")[0] == normalize_version("1")[0] == "1"
        assert normalize_version("20261207_00")[0] == normalize_version("20261207")[0] == "20261207"
        assert normalize_version("1.0.2")[0] == "1.0.2"

        # 3b) 末尾 0 段导致的重复必须报出来
        (root / BASELINE_FILE).write_text("V20260409__legacy.sql\nV20261207__legacy2.sql\n", encoding="utf-8")
        write(["V20261207__legacy2.sql", "V20261207_00__sneaky.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("版本号重复" in x for x in v), f"self-test failed: 未识别末尾 0 段重复 -> {v}"
        (root / BASELINE_FILE).write_text("V20260409__legacy.sql\n", encoding="utf-8")

        # 3c) 非数字版本段必须报（Flyway 会抛 FlywayException）
        write(["V2026120a_01__bad_part.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("不是纯数字" in x for x in v), f"self-test failed: 未识别非数字版本段 -> {v}"

        # 4) 新增不合规命名（不在基线）-> 必须报
        write(["V20261208__no_seq.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("不符合" in x for x in v), f"self-test failed: 未识别不合规命名 -> {v}"

        # 5) 假日期 -> 必须报
        write(["V20261301_01__bad_day.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("不是真实日期" in x for x in v), f"self-test failed: 未识别假日期 -> {v}"

        # 6) 完全不认得的文件名 -> 必须报
        write(["20261209_manual.sql"])
        v, _n, _s = check_directory(migrations, load_baseline(root))
        assert any("不是 Flyway 认得的形式" in x for x in v), f"self-test failed: 未识别非法文件名 -> {v}"

        # 7) 基线条目已不存在 -> 只提示不违规
        write(["V20261207_01__ok.sql"])
        v, n, _s = check_directory(migrations, load_baseline(root))
        assert v == [], f"self-test failed: 基线残留不应算违规 -> {v}"
        assert any("可从" in x for x in n), f"self-test failed: 未提示收紧基线 -> {n}"

    print("self-test OK")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("root", nargs="?", default=str(Path(__file__).resolve().parents[2]))
    parser.add_argument("--report", action="store_true", help="只打印结果，不因违规失败")
    parser.add_argument("--self-test", action="store_true")
    args = parser.parse_args()

    if args.self_test:
        return self_test()

    root = Path(args.root).resolve()
    configured = parse_flyway_locations(root)
    scanned = configured or [DEFAULT_MIGRATIONS_DIR]
    baseline = load_baseline(root)

    print(f"flyway_locations={len(configured) or 'default'} -> {', '.join(scanned)}")
    print(f"naming_baseline={len(baseline)}")

    all_violations: list[str] = []
    all_notes: list[str] = []
    for rel in scanned:
        violations, notes, stats = check_directory(root / rel, baseline)
        print(
            "dir=%s files=%d versioned=%d repeatable=%d conforming=%d baselined=%d"
            % (rel, stats["files"], stats["versioned"], stats["repeatable"],
               stats["conforming"], stats["baselined"])
        )
        all_violations.extend(violations)
        all_notes.extend(notes)

    if configured and DEFAULT_MIGRATIONS_DIR not in configured:
        all_violations.append(
            "门禁默认目录 %s 不在 flyway.locations（%s）里 —— 门禁会扫错地方"
            % (DEFAULT_MIGRATIONS_DIR, ", ".join(configured))
        )

    print(f"violations={len(all_violations)} notes={len(all_notes)}")
    for item in all_violations:
        print(f"  VIOLATION {item}")
    for item in all_notes:
        print(f"  note {item}")

    if all_violations and not args.report:
        print(
            "ERROR: Flyway 迁移命名/版本号不合规。新增迁移必须是 "
            "V{yyyyMMdd}_{NN}__{描述}.sql 且版本号全局唯一；"
            "历史命名只能登记在 " + BASELINE_FILE + "，不得新增。",
            file=sys.stderr,
        )
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
