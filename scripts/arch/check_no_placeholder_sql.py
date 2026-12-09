#!/usr/bin/env python3
"""占位 SQL 门禁：禁止用「恒假条件 / 恒空结果」把未实现的查询伪装成可用接口。

为什么需要这个门禁：
  flowengine-form-api 的 FormDataReportMapper.xml 曾有 6 处
  `SELECT CAST(NULL AS ...) ... WHERE FALSE`，接口返回 200 + 空数据，
  前端与调用方都以为「查询成功、只是没数据」，实际是功能从未实现。
  同文件的 FormDesignMapper.xml 还残留 MySQL 专有函数（在 PG 上直接报错）。
  这类写法的危害不是报错，而是**静默假成功** —— 与「删了 0 行也返回成功」同类。

判据（只扫 SQL 载体，不扫 Java 逻辑）：
  A. mapper XML 与 @Select/@Update 等注解里出现恒假谓词：WHERE FALSE / WHERE 1=0 /
     WHERE 1 = 0 / AND FALSE 单独成句。
  B. 出现「只选常量 NULL 且无 FROM」的占位投影：SELECT CAST(NULL AS ...) 无 FROM。
  C. MySQL 专有函数出现在 SQL 载体里（本仓数据库是 PostgreSQL，实测这些函数全部
     function ... does not exist）：DATABASE() / CURDATE() / IFNULL( / DATE_FORMAT( /
     YEAR( / QUARTER( / MONTH( / WEEK( / DAY( / GROUP_CONCAT(，以及反引号标识符。

纪律：冻结存量、新增即红、下降同步收紧基线。C 类按文件登记，因为同一文件里
可能既有历史残留也有新写的正确 SQL，逐行登记噪声太大。

用法：
  py -3 scripts/arch/check_no_placeholder_sql.py
  py -3 scripts/arch/check_no_placeholder_sql.py --self-test
  py -3 scripts/arch/check_no_placeholder_sql.py --measure
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts" / "arch" / "placeholder-sql-baseline.txt"
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}

FALSE_PREDICATE_RE = re.compile(
    r"\bWHERE\s+(?:FALSE|1\s*=\s*0|0\s*=\s*1)\b|\bAND\s+FALSE\s*(?:$|--|</)",
    re.IGNORECASE,
)
MYSQL_FUNC_RE = re.compile(
    r"\b(?:DATABASE|CURDATE|IFNULL|DATE_FORMAT|GROUP_CONCAT|QUARTER)\s*\("
    r"|\b(?:YEAR|MONTH|WEEK|DAY)\s*\(\s*[A-Za-z_]",
    re.IGNORECASE,
)
BACKTICK_RE = re.compile(r"`")


def strip_sql_comments(text: str) -> str:
    text = re.sub(r"<!--.*?-->", "", text, flags=re.S)   # XML 注释
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)     # 块注释
    text = re.sub(r"--[^\n]*", "", text)                  # SQL 行注释
    text = re.sub(r"//[^\n]*", "", text)                  # Java 行注释
    return text


def sql_carriers() -> list[Path]:
    out: list[Path] = []
    for p in ROOT.rglob("*"):
        if not p.is_file() or any(part in SKIP_DIRS for part in p.parts):
            continue
        if p.suffix == ".xml" and "mapper" in p.as_posix().lower():
            out.append(p)
        elif p.suffix == ".java":
            # 只收主源码里带 MyBatis 注解的 Java 文件
            if "src" in p.parts and "main" in p.parts:
                try:
                    head = p.read_text(encoding="utf-8", errors="ignore")
                except OSError:
                    continue
                if re.search(r"@(Select|Update|Insert|Delete)\s*\(", head):
                    out.append(p)
    return out


def scan() -> tuple[list[str], dict]:
    findings: list[str] = []
    counts = {"false_predicate": 0, "null_projection": 0, "mysql_dialect": 0}
    for p in sql_carriers():
        raw = p.read_text(encoding="utf-8", errors="ignore")
        code = strip_sql_comments(raw)
        rel = p.relative_to(ROOT).as_posix()
        n_false = len(FALSE_PREDICATE_RE.findall(code))
        if n_false:
            counts["false_predicate"] += n_false
            findings.append(f"{rel}:false_predicate:{n_false}")
        # 恒空投影：SELECT CAST(NULL AS ...) 且该语句没有 FROM
        for stmt in re.split(r";|</select>|</update>", code, flags=re.IGNORECASE):
            if re.search(r"\bSELECT\s+CAST\s*\(\s*NULL\s+AS\b", stmt, re.IGNORECASE) \
                    and not re.search(r"\bFROM\b", stmt, re.IGNORECASE):
                counts["null_projection"] += 1
                findings.append(f"{rel}:null_projection")
        mysql_hits = len(MYSQL_FUNC_RE.findall(code)) + len(BACKTICK_RE.findall(code))
        if mysql_hits:
            counts["mysql_dialect"] += mysql_hits
            findings.append(f"{rel}:mysql_dialect:{mysql_hits}")
    return sorted(set(findings)), counts


def load_baseline() -> set[str]:
    if not BASELINE.exists():
        return set()
    return {ln.strip() for ln in BASELINE.read_text(encoding="utf-8").splitlines()
            if ln.strip() and not ln.startswith("#")}


def self_test() -> int:
    import tempfile
    failed = 0
    with tempfile.TemporaryDirectory() as tmp:
        root = Path(tmp)
        d = root / "mod" / "src" / "main" / "resources" / "mapper"
        d.mkdir(parents=True)
        cases = [
            ("Bad.xml", '<select id="a">SELECT CAST(NULL AS VARCHAR) AS v WHERE FALSE</select>', True),
            ("NullOnly.xml", '<select id="a">SELECT CAST(NULL AS INTEGER) AS n</select>', True),
            ("Mysql.xml", '<select id="a">SELECT * FROM t WHERE YEAR(c) = YEAR(CURDATE())</select>', True),
            ("Backtick.xml", '<select id="a">SELECT `f` FROM `t`</select>', True),
            ("Good.xml", '<select id="a">SELECT id FROM t WHERE id = #{id}</select>', False),
            ("GoodNull.xml", '<select id="a">SELECT CAST(NULL AS VARCHAR) AS v FROM t</select>', False),
            ("Comment.xml", '<!-- WHERE FALSE -->\n<select id="a">SELECT 1 FROM t</select>', False),
            ("PgOk.xml", '<select id="a">SELECT EXTRACT(YEAR FROM c) FROM t</select>', False),
        ]
        for name, body, should_hit in cases:
            (d / name).write_text(body, encoding="utf-8")
        # 用本模块的判据函数直接判，避免依赖 ROOT
        for name, body, should_hit in cases:
            code = strip_sql_comments(body)
            hit = bool(FALSE_PREDICATE_RE.search(code)) or bool(MYSQL_FUNC_RE.search(code)) \
                or bool(BACKTICK_RE.search(code))
            if not hit:
                for stmt in re.split(r";|</select>", code, flags=re.IGNORECASE):
                    if re.search(r"\bSELECT\s+CAST\s*\(\s*NULL\s+AS\b", stmt, re.IGNORECASE) \
                            and not re.search(r"\bFROM\b", stmt, re.IGNORECASE):
                        hit = True
            ok = hit == should_hit
            print(f"[self-test] {name}: hit={hit} expect={should_hit} {'OK' if ok else 'FAIL'}")
            if not ok:
                failed += 1
    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--measure", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    findings, counts = scan()
    baseline = load_baseline()
    fresh = [f for f in findings if f not in baseline]
    stale = [b for b in baseline if b not in findings]

    print(f"placeholder_sql_findings={len(findings)} baseline={len(baseline)} "
          f"new={len(fresh)} stale={len(stale)} "
          f"false_predicate={counts['false_predicate']} null_projection={counts['null_projection']} "
          f"mysql_dialect={counts['mysql_dialect']}")
    if args.measure:
        for f in findings:
            print("  " + f)
        return 0
    for f in fresh:
        print(f"[新增] {f}")
    if stale:
        print(f"[提示] {len(stale)} 条基线已失效，请同步收紧：")
        for s in stale[:8]:
            print("  " + s)
    if fresh:
        print("ERROR: 新增占位 SQL 或 MySQL 方言残留。占位查询会让接口返回「成功的空数据」，"
              "属静默假成功；MySQL 函数在本仓 PostgreSQL 上直接报错。", file=sys.stderr)
        return 1
    print("OK：无新增占位 SQL / MySQL 方言残留")
    return 0


if __name__ == "__main__":
    sys.exit(main())
