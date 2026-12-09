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

# 运行期 DDL 构造：字符串字面量以 CREATE / ALTER / DROP TABLE 开头。
# 收紧到「字面量起始」而不是任意位置出现关键字，否则会误判两类写法：
#   s.startsWith("CREATE TABLE")  —— 分类判断，不建表（JdbcTemplateDdlExecutor）
#   "SHOW CREATE TABLE `x`"       —— MySQL 的元数据查询，也不建表（SqlEditorServiceImpl）
DDL_BUILD_RE = re.compile(r'"\s*(?:CREATE|ALTER|DROP)\s+TABLE\b', re.IGNORECASE)
# 明确排除的非建表形态：关键字判断、MySQL 元数据查询。
DDL_NEGATIVE_RE = re.compile(r"\.startsWith\s*\(|\.equals\s*\(|\bcase\s+\"|SHOW\s+CREATE\s+TABLE",
                             re.IGNORECASE)
# 执行迹象：JdbcTemplate / Statement 的 DDL 入口，或本模块自封装的 execute(...)。
# 与 DDL_BUILD_RE 同时命中才算数，单独的 .execute( 不会误报。
DDL_EXEC_RE = re.compile(
    r"(?:jdbcTemplate|statement|stmt|ps|preparedStatement)\s*\.\s*"
    r"(?:execute|update|executeUpdate)\s*\(|\bexecute\s*\("
)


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
        rel = path.relative_to(root).as_posix()
        # ① 原有判据：通过 JdbcTemplate 读写动态数据表
        if JDBC_RE.search(code):
            tables = dynamic_tables(code)
            if tables:
                # 所有访问动态数据表的文件都要求"已登记"（基线即复核记录）。
                # 不因文件里出现 tenant_id 字样就放行——静态存在无法证明每个 SQL 拼接点都带谓词，
                # 反而容易给漏写谓词的文件发假绿。登记制把复核责任显式化。
                hits.append(f"{rel}:{','.join(sorted(tables))}")
        # ② 新增判据：运行期拼 CREATE TABLE 的 DDL 构造点。
        # 为什么原来的判据看不见 flowengine-database：它既不出现 fe_frm_ 前缀
        # （表名由用户任意指定），也不直接写 jdbcTemplate.execute
        # （走本类的私有 execute(connectionId, sql, ...)），两个条件都躲过了①，
        # 于是该模块建的表既无租户列也从不进基线 —— 是结构性盲区，不是漏登记。
        if DDL_BUILD_RE.search(code) and not only_negative_ddl_mentions(code) and DDL_EXEC_RE.search(code):
            hits.append(f"{rel}:<runtime-create-table>")
    return sorted(set(hits))


def only_negative_ddl_mentions(code: str) -> bool:
    """判断文件里所有 CREATE/ALTER/DROP TABLE 字面量是否都属于非建表形态。

    逐行看：命中 DDL_BUILD_RE 但同一行又含 startsWith/equals/case/SHOW CREATE TABLE
    的，属于分类判断或元数据查询，不是在建表。全部候选行都被排除时返回 True。
    """
    candidates = [ln for ln in code.splitlines() if DDL_BUILD_RE.search(ln)]
    if not candidates:
        return True
    return all(DDL_NEGATIVE_RE.search(ln) for ln in candidates)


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

        # ② 新判据自检：运行期拼 CREATE TABLE 且执行，表名不含 fe_frm_、也不走 jdbcTemplate.
        #    这正是 flowengine-database 躲过原判据的形态，必须能被登记制拦住。
        ddl = root / "ddlmod" / "src" / "main" / "java" / "MakeTable.java"
        ddl.parent.mkdir(parents=True)
        ddl.write_text(
            'class MakeTable { void f(Long cid, String t){ '
            'StringBuilder s = new StringBuilder("CREATE TABLE "); s.append(t); '
            'execute(cid, s.toString()); } void execute(Long a, String b){} }\n',
            encoding="utf-8",
        )
        hits2 = scan(root)
        assert any("MakeTable.java" in h and "<runtime-create-table>" in h for h in hits2), \
            f"self-test failed: 运行期建表未被登记制捕获 {hits2}"

        # 假阳性防护 1：只在注释里提到 CREATE TABLE 不算（注释已剥离）
        cmt = root / "cmtmod" / "src" / "main" / "java" / "JustComment.java"
        cmt.parent.mkdir(parents=True)
        cmt.write_text('class JustComment { /* CREATE TABLE foo */ void f(){} }\n', encoding="utf-8")
        # 假阳性防护 2：有 .execute( 但没有 DDL 关键字，不算
        plain = root / "plainmod" / "src" / "main" / "java" / "PlainExec.java"
        plain.parent.mkdir(parents=True)
        plain.write_text('class PlainExec { void f(){ jdbcTemplate.execute("SELECT 1"); } }\n',
                         encoding="utf-8")
        hits3 = scan(root)
        assert not any("JustComment.java" in h for h in hits3), \
            f"self-test failed: 注释里的 DDL 字样被误判 {[h for h in hits3 if 'Comment' in h]}"
        assert not any("PlainExec.java" in h for h in hits3), \
            f"self-test failed: 无 DDL 的 execute 被误判 {[h for h in hits3 if 'Plain' in h]}"

        # 假阳性防护 3：startsWith("CREATE TABLE") 是分类判断，不建表
        cls = root / "clsmod" / "src" / "main" / "java" / "Classifier.java"
        cls.parent.mkdir(parents=True)
        cls.write_text(
            'class Classifier { String k(String s){ if (s.startsWith("CREATE TABLE")) return "T"; '
            'execute(s); return null; } void execute(String a){} }\n', encoding="utf-8")
        # 假阳性防护 4：SHOW CREATE TABLE 是 MySQL 元数据查询，不建表
        show = root / "showmod" / "src" / "main" / "java" / "ShowDdl.java"
        show.parent.mkdir(parents=True)
        show.write_text(
            'class ShowDdl { void f(){ jdbcTemplate.query("SHOW CREATE TABLE `" + t + "`", rs -> true); } }\n',
            encoding="utf-8")
        hits4 = scan(root)
        assert not any("Classifier.java" in h for h in hits4), \
            f"self-test failed: startsWith 分类判断被误判 {[h for h in hits4 if 'Classifier' in h]}"
        assert not any("ShowDdl.java" in h for h in hits4), \
            f"self-test failed: SHOW CREATE TABLE 被误判 {[h for h in hits4 if 'ShowDdl' in h]}"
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
