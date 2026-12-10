#!/usr/bin/env python3
"""API 契约兼容性门禁（T6.4）。

为什么需要它：
  既有 export_api_contract.py --check 只拦「契约产物陈旧」（源码改了但没重导），
  **不拦破坏性变更**。删一个端点、删一个响应字段、把字段改成必填，
  都能通过 --check，但前端会在运行期炸。info.version 还硬编码 1.0.0，
  契约没有版本演进语义，消费方无从判断兼容性。

判据（对 base commit 的契约做差分）：
  破坏性（默认即红，除非显式升 major 版本并登记）：
    · path 被删除
    · path 下某个 HTTP method 被删除
    · 响应 schema 的字段被删除
    · schema 字段类型变更
  非破坏性（只报告）：
    · 新增 path / method / 字段

  为什么不做「required 新增」判据：本仓静态契约的 schema 只有 properties/type/description，
  不产出 required 列表（实测 846 个 schema 均无 required 键），无据可判，不臆造判据。

用法：
  py -3 scripts/quality/check_contract_compat.py --base HEAD~1
  py -3 scripts/quality/check_contract_compat.py --self-test
  py -3 scripts/quality/check_contract_compat.py --base origin/main --allow-major
"""
from __future__ import annotations

import argparse
import json
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
CONTRACT = "contracts/openapi-static.json"


def load_current() -> dict:
    p = ROOT / CONTRACT
    if not p.exists():
        return {}
    return json.loads(p.read_text(encoding="utf-8"))


def load_base(ref: str) -> dict | None:
    try:
        out = subprocess.run(["git", "show", f"{ref}:{CONTRACT}"],
                             cwd=ROOT, capture_output=True, text=True, encoding="utf-8")
    except OSError:
        return None
    if out.returncode != 0:
        return None
    try:
        return json.loads(out.stdout)
    except json.JSONDecodeError:
        return None


def diff(base: dict, cur: dict) -> tuple[list[str], list[str]]:
    breaking: list[str] = []
    additive: list[str] = []
    bp, cp = base.get("paths", {}), cur.get("paths", {})
    for path in sorted(set(bp) - set(cp)):
        breaking.append(f"删除端点 {path}")
    for path in sorted(set(cp) - set(bp)):
        additive.append(f"新增端点 {path}")
    for path in sorted(set(bp) & set(cp)):
        bm, cm = bp[path], cp[path]
        for meth in sorted(set(bm) - set(cm)):
            breaking.append(f"删除方法 {meth.upper()} {path}")
        for meth in sorted(set(cm) - set(bm)):
            additive.append(f"新增方法 {meth.upper()} {path}")

    bs = base.get("components", {}).get("schemas", {})
    cs = cur.get("components", {}).get("schemas", {})
    for name in sorted(set(bs) - set(cs)):
        breaking.append(f"删除 schema {name}")
    for name in sorted(set(bs) & set(cs)):
        bprop = bs[name].get("properties", {}) or {}
        cprop = cs[name].get("properties", {}) or {}
        for f in sorted(set(bprop) - set(cprop)):
            breaking.append(f"删除字段 {name}.{f}")
        for f in sorted(set(cprop) - set(bprop)):
            additive.append(f"新增字段 {name}.{f}")
        for f in sorted(set(bprop) & set(cprop)):
            bt = (bprop[f] or {}).get("type")
            ct = (cprop[f] or {}).get("type")
            if bt and ct and bt != ct:
                breaking.append(f"字段类型变更 {name}.{f}: {bt} -> {ct}")
    return breaking, additive


def major(version: str) -> int:
    try:
        return int(str(version).split(".")[0])
    except (ValueError, IndexError):
        return 0


def self_test() -> int:
    failed = 0
    base = {"paths": {"/a": {"get": {}}, "/b": {"post": {}}},
            "components": {"schemas": {"S": {"properties": {"x": {"type": "string"}, "y": {"type": "integer"}}}}}}
    cases = [
        ("无变化", base, 0, 0),
        ("删端点", {"paths": {"/a": {"get": {}}}, "components": base["components"]}, 1, 0),
        ("删方法", {"paths": {"/a": {}, "/b": {"post": {}}}, "components": base["components"]}, 1, 0),
        ("删字段", {"paths": base["paths"],
                   "components": {"schemas": {"S": {"properties": {"x": {"type": "string"}}}}}}, 1, 0),
        ("改类型", {"paths": base["paths"],
                   "components": {"schemas": {"S": {"properties": {"x": {"type": "integer"}, "y": {"type": "integer"}}}}}}, 1, 0),
        ("纯新增", {"paths": {**base["paths"], "/c": {"get": {}}},
                   "components": {"schemas": {"S": {"properties": {**base["components"]["schemas"]["S"]["properties"],
                                                                     "z": {"type": "string"}}}}}}, 0, 2),
    ]
    for label, cur, exp_b, exp_a in cases:
        b, a = diff(base, cur)
        ok = len(b) == exp_b and len(a) == exp_a
        print(f"[self-test] {label}: breaking={len(b)} additive={len(a)} expect={exp_b}/{exp_a} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    assert major("6.0.0") == 6 and major("1.0.0") == 1
    print("[self-test] major 解析 OK")
    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="HEAD~1")
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--allow-major", action="store_true",
                    help="已升 major 版本时放行破坏性变更（仍需打印清单供评审）")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    cur = load_current()
    base = load_base(args.base)
    if base is None:
        print(f"base 契约不可得（ref={args.base}），跳过比较")
        return 0
    if not cur:
        print("当前契约不存在，请先运行 export_api_contract.py")
        return 1

    breaking, additive = diff(base, cur)
    bv = base.get("info", {}).get("version", "0")
    cv = cur.get("info", {}).get("version", "0")
    bumped = major(cv) > major(bv)
    print(f"base_version={bv} current_version={cv} major_bumped={bumped} "
          f"breaking={len(breaking)} additive={len(additive)}")
    for b in breaking[:40]:
        print("  [破坏性] " + b)
    if len(breaking) > 40:
        print(f"  ... 另有 {len(breaking) - 40} 条")
    for a in additive[:10]:
        print("  [新增] " + a)

    if breaking and not (bumped and args.allow_major):
        print("ERROR: 契约存在破坏性变更。请恢复被删端点/字段，或升 major 版本并加 --allow-major 显式放行。",
              file=sys.stderr)
        return 1
    if breaking and bumped and args.allow_major:
        print("已升 major 且显式放行，破坏性清单如上，需评审记录")
    print("OK：契约无未放行的破坏性变更")
    return 0


if __name__ == "__main__":
    sys.exit(main())
