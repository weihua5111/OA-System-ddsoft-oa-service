#!/usr/bin/env python3
"""包根一致性门禁（T6.5）。

为什么需要这个门禁：
  主规范 §2.1 写「分层靠 Maven 模块边界判定，不靠包名」，并承认
  「infrastructure 内部包根历史分裂为两套，沿用所属模块既有包根，不新造第四套」。
  但 scripts/arch 下 20 个门禁脚本无一检查包根，于是「不新造第四套」没有任何约束力。

  实测代价（2026-12-09 本轮踩到）：三个 @RestControllerAdvice 的 basePackages
  写成 org.flowengine.carousel / org.flowengine.form.web / org.flowengine.oaproject.api，
  而 Controller 实际在 org.flowengine.web.carousel / org.flowengine.web.form /
  org.flowengine.oaproject.controller.task —— 包根倒置导致 basePackages 匹配 0 个
  Controller，三份 advice 从不生效却让人误以为该域有专属错误口径。
  包根分裂不是整洁度问题，它会让「按包名定位」的配置静默失效。

判据：
  以模块为单位冻结「允许的包根前缀」（package 的前 3 段，如 org.flowengine.form）。
  新增一个不在白名单里的根即红；**既有根下新增子包不算违规**
  （否则正常的业务增长会被误拦，门禁会失去可用性）。

  为什么取 3 段：本仓的根模式差异正好体现在第 3 段——
  域优先 org.flowengine.<domain>、层优先 org.flowengine.application / .infrastructure /
  .domain、web 优先 org.flowengine.web。取 4 段会把正常子包当成新根（实测虚高到 50 个模块）。

纪律：与 M1/M4 一致——冻结存量、新增即红、下降同步收紧基线。
存量不是许可：19 个多根模块是待归位的技术债，归位路径见工作清单 P5 / T6.5。

用法：
  py -3 scripts/arch/check_package_roots.py
  py -3 scripts/arch/check_package_roots.py --self-test
  py -3 scripts/arch/check_package_roots.py --measure
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts" / "arch" / "package-roots-baseline.json"
PACKAGE_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}
ROOT_SEGMENTS = 3


def module_of(p: Path) -> str:
    """聚合父模块下的子模块要单独算，否则 common/modules/admin 会被合成一个巨模块。"""
    parts = p.relative_to(ROOT).parts
    if parts[0] in ("flowengine-common", "flowengine-modules", "flowengine-admin"):
        return "/".join(parts[:2])
    return parts[0]


def root_of(package: str) -> str:
    return ".".join(package.split(".")[:ROOT_SEGMENTS])


def scan() -> dict[str, dict[str, int]]:
    out: dict[str, dict[str, int]] = {}
    for p in ROOT.glob("flowengine-*/src/main/java/**/*.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        try:
            s = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        m = PACKAGE_RE.search(s)
        if not m:
            continue
        mod = module_of(p)
        r = root_of(m.group(1))
        out.setdefault(mod, {}).setdefault(r, 0)
        out[mod][r] += 1
    return out


def load_baseline() -> dict[str, list[str]]:
    if not BASELINE.exists():
        return {}
    data = json.loads(BASELINE.read_text(encoding="utf-8"))
    return {k: list(v) for k, v in data.get("modules", {}).items()}


def evaluate(measured: dict, baseline: dict) -> tuple[list[str], list[str], dict]:
    new_roots: list[str] = []
    stale: list[str] = []
    for mod, roots in sorted(measured.items()):
        allowed = set(baseline.get(mod, []))
        for r in sorted(roots):
            if r not in allowed:
                new_roots.append(f"{mod}: 新包根 {r}（{roots[r]} 个类）")
    for mod, allowed in sorted(baseline.items()):
        actual = set(measured.get(mod, {}))
        for r in allowed:
            if r not in actual:
                stale.append(f"{mod}: 基线根 {r} 已无类，请收紧")
        if mod not in measured:
            stale.append(f"{mod}: 模块已无主源码，请从基线移除")
    stats = {
        "modules": len(measured),
        "multi_root_modules": sum(1 for v in measured.values() if len(v) > 1),
        "total_roots": sum(len(v) for v in measured.values()),
        "new_roots": len(new_roots),
        "stale": len(stale),
    }
    return new_roots, stale, stats


def self_test() -> int:
    failed = 0
    measured = {
        "m-api": {"org.flowengine.demo": 3},
        "m-app": {"org.flowengine.demo": 5, "org.flowengine.application": 2},
    }
    baseline = {"m-api": ["org.flowengine.demo"],
                "m-app": ["org.flowengine.demo", "org.flowengine.application"]}
    # 每个夹具都必须覆盖 baseline 里的全部模块，否则缺失模块的根会被判 stale，
    # 污染本用例要测的判据（第一版就是这么写错的，被自检抓出来）。
    base_all = {"m-api": {"org.flowengine.demo": 3},
                "m-app": {"org.flowengine.demo": 5, "org.flowengine.application": 2}}
    cases = [
        ("现状应通过", base_all, baseline, 0, 0),
        ("既有根下新增子包不算违规",
         {**base_all, "m-api": {"org.flowengine.demo": 9}}, baseline, 0, 0),
        ("新增第三套根应报红",
         {**base_all, "m-api": {"org.flowengine.demo": 3, "org.flowengine.web": 1}},
         baseline, 1, 0),
        ("新模块无基线应报红",
         {**base_all, "m-new": {"org.flowengine.other": 1}}, baseline, 1, 0),
        ("基线根已消失应提示收紧",
         {"m-api": {"org.flowengine.demo": 3}, "m-app": {"org.flowengine.demo": 5}},
         baseline, 0, 1),
        ("整模块消失应提示移除",
         {"m-api": {"org.flowengine.demo": 3}}, baseline, 0, 3),
    ]
    for label, m, b, exp_new, exp_stale in cases:
        new, stale, _ = evaluate(m, b)
        ok = len(new) == exp_new and len(stale) == exp_stale
        print(f"[self-test] {label}: new={len(new)} stale={len(stale)} "
              f"expect={exp_new}/{exp_stale} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    # 根粒度自检：子包不得被当成新根
    assert root_of("org.flowengine.form.application.formdata") == "org.flowengine.form"
    assert root_of("org.flowengine.web.form") == "org.flowengine.web"
    assert root_of("org.flowengine.infrastructure.im.config") == "org.flowengine.infrastructure"
    print("[self-test] 根粒度（3 段）OK")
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

    measured = scan()
    if args.write_baseline:
        payload = {
            "_comment": "包根白名单（T6.5）。只减不增；新增根即红，既有根下新增子包不算违规。"
                        "存量多根模块是待归位技术债，不是许可。",
            "root_segments": ROOT_SEGMENTS,
            "modules": {k: sorted(v) for k, v in sorted(measured.items())},
        }
        BASELINE.write_text(json.dumps(payload, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        print(f"基线已写入 {BASELINE.relative_to(ROOT)}：{len(measured)} 个模块")
        return 0

    baseline = load_baseline()
    new, stale, stats = evaluate(measured, baseline)
    print(f"modules={stats['modules']} multi_root_modules={stats['multi_root_modules']} "
          f"total_roots={stats['total_roots']} new_roots={stats['new_roots']} stale={stats['stale']}")

    if args.measure:
        for mod, roots in sorted(measured.items()):
            if len(roots) > 1:
                print(f"  {mod}: " + ", ".join(f"{r}({n})" for r, n in sorted(roots.items(), key=lambda x: -x[1])))
        return 0

    for n in new:
        print(f"[新增] {n}")
    if stale:
        print(f"[提示] {len(stale)} 条基线已失效，请收紧：")
        for s in stale[:8]:
            print("  " + s)
    if new:
        print("ERROR: 出现未登记的包根。主规范 §2.1「沿用所属模块既有包根，不新造第四套」。"
              "包根倒置会让按包名定位的配置（如 @RestControllerAdvice 的 basePackages）静默失效。",
              file=sys.stderr)
        return 1
    print("OK：无新增包根")
    return 0


if __name__ == "__main__":
    sys.exit(main())
