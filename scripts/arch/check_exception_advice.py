#!/usr/bin/env python3
"""异常处理器（@RestControllerAdvice）门禁。

为什么需要这个门禁：
  仓库曾按「每个模块必须有独立的全局异常处理器」的旧文档要求复制出 22 个 advice，
  其中 19 个自带 RuntimeException/Exception 兜底、13 个无 @Order。实测暴露三类问题：

  1. 死 advice：basePackages 指向的包下没有任何 Controller。
     OaprojectApiGlobalExceptionHandler 限定 org.flowengine.oaproject.api，
     而该域 Controller 实际在 org.flowengine.oaproject.controller.task —— 匹配 0 个，
     整份 advice 从不生效，却让人误以为该域有专属错误口径。
  2. 优先级不确定：无 @Order 的 advice 一律按最低优先级处理，同档位退化成 bean
     注册顺序。认证失败曾因此在 HTTP 200 与 401/403 之间摇摆，而前端依赖 401 续期。
  3. 兜底重复：多个 advice 都声明 RuntimeException/Exception，同一异常在不同域
     得到不同响应形状，违反 ADR-0007「统一处理所有异常」。

判据（与仓库既有门禁同纪律：冻结存量、新增即红、下降同步收紧基线）：
  A. 每个 advice 必须有 @Order，或有 basePackages/assignableTypes 限定且能匹配到 Controller。
  B. basePackages 必须能匹配到至少一个 Controller（否则是死 advice）。
  C. 声明 RuntimeException/Exception 兜底的 advice 数量不得超过基线。

用法：
  py -3 scripts/arch/check_exception_advice.py            # 校验
  py -3 scripts/arch/check_exception_advice.py --self-test # 判据自检
  py -3 scripts/arch/check_exception_advice.py --measure   # 只打印实测，供回填基线
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts" / "arch" / "exception-advice-baseline.txt"

ADVICE_RE = re.compile(r"@(?:Rest)?ControllerAdvice\b")
ORDER_RE = re.compile(r"@Order\(\s*([^)]+)\)")
BASE_PACKAGES_RE = re.compile(r"basePackages\s*=\s*(?:\{([^}]*)\}|\"([^\"]+)\")")
ASSIGNABLE_RE = re.compile(r"assignableTypes\s*=\s*(?:\{([^}]*)\}|([\w.]+)\.class)")
CONTROLLER_RE = re.compile(r"@(?:Rest)?Controller\b")
PACKAGE_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)
GENERIC_RE = re.compile(r"@ExceptionHandler\(\s*(?:\{[^}]*)?\b(RuntimeException|Exception)\.class")


def java_files() -> list[Path]:
    out = []
    for p in ROOT.glob("flowengine-*/**/*.java"):
        parts = p.parts
        if "target" in parts or "src" not in parts:
            continue
        if parts[parts.index("src") + 1 :][0] != "main":
            continue
        out.append(p)
    return out


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    return re.sub(r"//[^\n]*", "", text)


def collect() -> tuple[list[dict], list[str]]:
    controllers: list[str] = []
    advices: list[dict] = []
    for p in java_files():
        raw = p.read_text(encoding="utf-8", errors="replace")
        body = strip_comments(raw)
        pm = PACKAGE_RE.search(body)
        pkg = pm.group(1) if pm else ""
        if CONTROLLER_RE.search(body):
            controllers.append(pkg)
        if not ADVICE_RE.search(body):
            continue
        # 类声明之前的注解区
        ci = re.search(r"\n\s*(?:public\s+)?(?:final\s+)?class\s", body)
        head = body[: ci.start()] if ci else body
        order = ORDER_RE.search(head)
        bp = BASE_PACKAGES_RE.search(head)
        scopes: list[str] = []
        if bp:
            scopes = [s.strip().strip('"') for s in (bp.group(1) or bp.group(2) or "").split(",") if s.strip()]
        assignable = ASSIGNABLE_RE.search(head)
        advices.append(
            {
                "file": str(p.relative_to(ROOT)).replace("\\", "/"),
                "name": p.stem,
                "order": order.group(1).strip() if order else None,
                "scopes": scopes,
                "assignable": bool(assignable),
                "generic": bool(GENERIC_RE.search(body)),
            }
        )
    return advices, controllers


def matches(scope: str, controllers: list[str]) -> int:
    return sum(1 for c in controllers if c == scope or c.startswith(scope + "."))


def evaluate(advices: list[dict], controllers: list[str]) -> tuple[list[str], dict]:
    problems: list[str] = []
    dead: list[str] = []
    unordered_unscoped: list[str] = []
    generic: list[str] = []
    for a in advices:
        if a["scopes"]:
            hits = sum(matches(s, controllers) for s in a["scopes"])
            if hits == 0 and not a["assignable"]:
                dead.append(a["name"])
                problems.append(f"死 advice（basePackages 匹配 0 个 Controller）: {a['name']} -> {a['scopes']} :: {a['file']}")
        if a["order"] is None and not a["scopes"] and not a["assignable"]:
            unordered_unscoped.append(a["name"])
            problems.append(f"全局 advice 无 @Order（优先级由 bean 注册顺序决定）: {a['name']} :: {a['file']}")
        if a["generic"]:
            generic.append(a["name"])
    stats = {
        "advice_total": len(advices),
        "dead_advice": len(dead),
        "unordered_unscoped": len(unordered_unscoped),
        "generic_fallback": len(generic),
    }
    return problems, stats


def load_baseline() -> dict:
    if not BASELINE.exists():
        return {}
    out = {}
    for line in BASELINE.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        if "=" in line:
            k, v = line.split("=", 1)
            out[k.strip()] = v.strip()
    return out


def self_test() -> int:
    """判据自检：构造三类违规样本，确认都能被判出来。"""
    controllers = ["org.flowengine.demo.web", "org.flowengine.other.controller.task"]
    cases = [
        (
            "死 advice",
            [{"name": "DeadAdvice", "file": "x", "order": "100", "scopes": ["org.flowengine.demo.api"], "assignable": False, "generic": False}],
            1,
        ),
        (
            "全局无序",
            [{"name": "Unordered", "file": "x", "order": None, "scopes": [], "assignable": False, "generic": True}],
            1,
        ),
        (
            "正常域 advice",
            [{"name": "Ok", "file": "x", "order": "100", "scopes": ["org.flowengine.demo"], "assignable": False, "generic": False}],
            0,
        ),
        (
            "包前缀不误伤兄弟包",
            [{"name": "Sibling", "file": "x", "order": "100", "scopes": ["org.flowengine.demo"], "assignable": False, "generic": False}],
            0,
        ),
    ]
    failed = 0
    for label, advices, expect in cases:
        problems, _ = evaluate(advices, controllers)
        ok = len(problems) == expect
        print(f"[self-test] {label}: problems={len(problems)} expect={expect} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    # 前缀匹配必须是包边界，不能把 org.flowengine.demoX 当成 org.flowengine.demo 的子包
    assert matches("org.flowengine.demo", ["org.flowengine.demoX"]) == 0, "包前缀匹配越界"
    assert matches("org.flowengine.demo", ["org.flowengine.demo.web"]) == 1
    print(f"[self-test] 包边界匹配 OK")
    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--measure", action="store_true")
    args = ap.parse_args()

    if args.self_test:
        return self_test()

    advices, controllers = collect()
    problems, stats = evaluate(advices, controllers)
    baseline = load_baseline()

    print(
        f"advice_total={stats['advice_total']} dead_advice={stats['dead_advice']} "
        f"unordered_unscoped={stats['unordered_unscoped']} generic_fallback={stats['generic_fallback']} "
        f"controllers={len(controllers)}"
    )

    if args.measure:
        for a in advices:
            print(f"  {a['name']}: order={a['order']} scopes={a['scopes']} generic={a['generic']}")
        return 0

    # 死 advice 是硬失败：它让人误以为该域有专属错误口径，实际从不生效。
    hard = [p for p in problems if p.startswith("死 advice")]
    # 其余两项走棘轮基线：存量已取证冻结，新增即红，下降必须同步改小基线。
    # 不静默跳过 —— 无 @Order 的全局 advice 会让异常命中顺序由 bean 注册顺序决定，
    # 是真实缺陷，只是当前仍有刻意保留的休眠项，故按存量冻结而非直接归零。
    base_unordered = int(baseline.get("unordered_unscoped", "0"))
    base_generic = int(baseline.get("generic_fallback", "0"))
    over_unordered = stats["unordered_unscoped"] > base_unordered
    over_generic = stats["generic_fallback"] > base_generic

    for p in hard:
        print(f"[新增] {p}")
    if over_unordered:
        for p in problems:
            if p.startswith("全局 advice 无 @Order"):
                print(f"[新增] {p}")
    elif stats["unordered_unscoped"]:
        print(f"[基线内] unordered_unscoped={stats['unordered_unscoped']} baseline={base_unordered}"
              f"（豁免理由见 exception-advice-baseline.txt）")
    else:
        print("[无] unordered_unscoped=0")
    if over_generic:
        print(f"[超出基线] generic_fallback={stats['generic_fallback']} baseline={base_generic}")
    if stats["generic_fallback"] < base_generic:
        print(f"[提示] generic_fallback 已下降（{base_generic} -> {stats['generic_fallback']}），请同步收紧基线")
    if stats["unordered_unscoped"] < base_unordered:
        print(f"[提示] unordered_unscoped 已下降（{base_unordered} -> {stats['unordered_unscoped']}），请同步收紧基线")

    if hard or over_unordered or over_generic:
        print("ERROR: 异常处理器门禁未通过")
        return 1
    print("OK：无新增死 advice / 全局无序 advice，兜底数量未超基线")
    return 0


if __name__ == "__main__":
    sys.exit(main())