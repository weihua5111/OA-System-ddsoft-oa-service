#!/usr/bin/env python3
"""业务域数据权限接线覆盖率棘轮门禁（T2.2 前置计量）。

为什么需要它：
  数据权限的真实机制是 @DataPermission + PlusDataPermissionHandler，
  拦截器注册在 common-mybatis 的全局链上（不限包），所以业务域接线没有技术障碍。
  实测现状是：flowengine-modules/flowengine-system 有 7 个文件接了，业务域 0 个。
  也就是说「谁能看到哪些部门的单据」这件事，在业务模块里完全由调用方自己写 where 决定，
  漏写就是跨部门可见 —— 而漏写不会有任何信号。

  本门禁不要求现在就去接（接一个域要逐个端点验证过滤结果，是独立工作量），
  它做两件马上有意义的事：把暴露面变成可比对的数字，并保证这个数字只减不增。
  新增一个带归属列的 Mapper 而不接线，即红。

判据（纯源码，CI 无库也能跑）：
  业务域 *Mapper 接口 extends BaseMapper<XxxPO>，
  且该 PO 声明了 deptId 或 ownerId（DataScopeType 的 DEPT / DEPT_AND_CHILD /
  DEPT_AND_CHILD_OR_SELF 模板能过滤的列），
  则该 Mapper 应带 @DataPermission。未带即计入覆盖缺口。

  刻意不把 createBy 单独算进来：全仓 create_by 出现在 842 张表上，
  而多数是审计列、不代表「按人隔离」的业务语义，混进来会让数字失去可比性。
  接线时按表逐个判断即可，门禁盯的是部门维度。

用法：
  py -3 scripts/arch/check_data_permission_coverage.py
  py -3 scripts/arch/check_data_permission_coverage.py --measure
  py -3 scripts/arch/check_data_permission_coverage.py --write-baseline
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {"target", ".git", "node_modules", "logs", ".idea", "kkfileview", "third-party"}
BASELINE = ROOT / "scripts/arch/data-permission-baseline.txt"

MAPPER_RE = re.compile(r"interface\s+(\w*Mapper)\s+extends\s+BaseMapper\s*<\s*([A-Za-z0-9_]+)\s*>")
OWNERSHIP_FIELD_RE = re.compile(r"^\s*(?:private|protected)\s+(?:Long|String|Integer)\s+(deptId|ownerId)\s*[;=]", re.M)
DATA_PERMISSION_RE = re.compile(r"@DataPermission\b")
PO_RE = re.compile(r"^\s*(?:@\w+[^\n]*\s*)*public\s+class\s+(\w+PO)\b", re.M)


def iter_files(suffix: str):
    for p in ROOT.rglob(f"*{suffix}"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        rel = p.relative_to(ROOT).as_posix()
        # 若依原始模块不在本次整改范围（用户口径：若依原来的不管）
        if rel.startswith("flowengine-modules/"):
            continue
        yield rel, p


def collect_po_index() -> dict[str, Path]:
    idx: dict[str, Path] = {}
    for _, p in iter_files(".java"):
        if p.name.endswith("PO.java"):
            idx.setdefault(p.stem, p)
    return idx


def scan() -> list[dict]:
    po_index = collect_po_index()
    findings = []
    for rel, p in iter_files(".java"):
        if not p.name.endswith("Mapper.java"):
            continue
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        m = MAPPER_RE.search(text)
        if not m:
            continue
        po = po_index.get(m.group(2))
        if po is None:
            continue
        po_text = po.read_text(encoding="utf-8", errors="ignore")
        cols = sorted(set(OWNERSHIP_FIELD_RE.findall(po_text)))
        if not cols:
            continue
        if DATA_PERMISSION_RE.search(text):
            continue
        findings.append({
            "mapper": rel,
            "po": po.relative_to(ROOT).as_posix(),
            "cols": cols,
        })
    return sorted(findings, key=lambda f: f["mapper"])


def load_baseline() -> set[str]:
    if not BASELINE.exists():
        return set()
    out = set()
    for line in BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line and not line.startswith("#"):
            out.add(line)
    return out


def self_test() -> int:
    cases = [
        ("interface FooMapper extends BaseMapper<FooPO>", "FooMapper", "FooPO", True),
        ("public interface BarMapper { }", None, None, False),
        ("interface QMapper extends BaseMapper < QPO >", "QMapper", "QPO", True),
    ]
    failed = 0
    for text, want_name, want_po, want_hit in cases:
        m = MAPPER_RE.search(text)
        got_hit = bool(m)
        got_name = m.group(1) if m else None
        got_po = m.group(2) if m else None
        ok = got_hit == want_hit and (not m or (got_name == want_name and got_po == want_po))
        print(f"[self-test] {text[:44]!r}: hit={got_hit} po={got_po} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    own_cases = [
        ("private Long deptId;", ["deptId"]),
        ("private String ownerId;", ["ownerId"]),
        ("private Long tenantId;", []),
        ("private Long deptId = 1L;", ["deptId"]),
        ("private static final long serialVersionUID = 1L;", []),
    ]
    for text, want in own_cases:
        got = sorted(set(OWNERSHIP_FIELD_RE.findall(text)))
        ok = got == want
        print(f"[self-test] 归属列 {text[:34]!r}: got={got} expect={want} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--measure", action="store_true")
    ap.add_argument("--write-baseline", action="store_true")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    findings = scan()
    keys = [f["mapper"] for f in findings]

    if args.write_baseline:
        header = (
            "# 业务域数据权限接线缺口基线（scripts/arch/check_data_permission_coverage.py）\n"
            "#\n"
            "# 纪律：只减不增。每接好一个域就把它从本文件删掉；\n"
            "# 新增一个带 dept_id / owner_id 的 Mapper 而不接数据权限，即红。\n"
            "# 重算：py -3 scripts/arch/check_data_permission_coverage.py --write-baseline\n"
            "#\n"
            "# 判据是源码级的（CI 无库也能跑）：Mapper extends BaseMapper<XxxPO>\n"
            "# 且 XxxPO 声明了 deptId / ownerId，而该 Mapper 没有 @DataPermission。\n"
            "# 不把 createBy 计入：全仓 842 张表有 create_by，多数是审计列而非\n"
            "# 「按人隔离」的业务语义，混进来会让这个数字失去可比性。\n"
            "#\n"
            "# 接线方式见 flowengine-modules/flowengine-system 的 SysDeptMapper：\n"
            "#   @DataPermission({@DataColumn(key = \"deptName\", value = \"dept_id\")})\n"
            "# 拦截器已注册在 common-mybatis 全局链上，业务域可直接用，不需要额外装配。\n"
            "# 每接一个域必须实测：同接口在普通用户与跨部门用户下返回行数确实不同。\n"
        )
        BASELINE.write_text(header + "\n".join(keys) + "\n", encoding="utf-8")
        print(f"baseline_written={len(keys)}")
        return 0

    baseline = load_baseline()
    new = [k for k in keys if k not in baseline]
    fixed = [b for b in baseline if b not in set(keys)]

    print(f"gaps={len(keys)} baseline={len(baseline)} new={len(new)} fixed={len(fixed)}")
    if args.measure:
        for f in findings:
            print(f"  {f['mapper']}  <- {','.join(f['cols'])}")
        return 0

    for k in new:
        print(f"[新增缺口] {k}", file=sys.stderr)
    if fixed:
        print("[提示] 以下已接线，请从基线删除（收紧后复跑）：", file=sys.stderr)
        for k in fixed[:15]:
            print(f"  {k}", file=sys.stderr)
    if new:
        print("ERROR: 业务域新增了带部门归属列却没接数据权限的 Mapper。"
              "请补 @DataPermission，或说明该表为何不需要部门隔离。", file=sys.stderr)
        return 1
    print("OK：数据权限接线缺口未增长")
    return 0


if __name__ == "__main__":
    sys.exit(main())
