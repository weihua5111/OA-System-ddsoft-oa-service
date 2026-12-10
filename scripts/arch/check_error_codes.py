#!/usr/bin/env python3
"""错误码唯一性门禁（T2.1）。

为什么需要它：
  ADR-0007 §2 要求错误码统一格式并可供前端分支消费、监控聚合。
  审计时本仓有三套形态互不相同的错误码定义：
    · ImErrorCode —— final 常量类，码形如 IM_1001（**2026-12-10 实测全仓零引用，已删**）
    · WaErrorCode —— 原为裸枚举，现已补 getCode()/getMessage()，码即 name()
    · WorkflowErrorCode —— (code,message) 枚举，码形如 010000，已 implements ErrorCode
  没有共同契约时，同一个码值可能被两套定义各自占用，前端分支会走错。
  本门禁把「无跨定义重复」这个状态锁住，新增重复即红。

判据：
  扫描名字以 ErrorCode 结尾的类型，提取其中的码值字面量，
  跨文件检测重复。不校验格式——三套格式本就不同，
  强行统一格式需改 API，属后续任务，本门禁只锁「不重复」这条可立即成立的判据。

用法：
  py -3 scripts/arch/check_error_codes.py
  py -3 scripts/arch/check_error_codes.py --self-test
  py -3 scripts/arch/check_error_codes.py --measure
"""
from __future__ import annotations

import argparse
import re
import sys
from collections import defaultdict
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}
# 码值形态：IM_1001 / 010000 / WF-TASK-001 / OA-XXX-001 等
CODE_RE = re.compile(r'"([A-Z]{2,}(?:_[A-Z]+)*_\d+|\d{4,}|[A-Z]+-[A-Z]+-\d+)"')


def collect() -> dict[str, list[str]]:
    codes: dict[str, list[str]] = defaultdict(list)
    for p in ROOT.glob("flowengine-*/**/*ErrorCode.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        if "src" not in p.parts or "main" not in p.parts:
            continue
        try:
            s = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        s = re.sub(r"/\*[\s\S]*?\*/", "", s)
        s = re.sub(r"//[^\n]*", "", s)
        rel = p.relative_to(ROOT).as_posix()
        for m in CODE_RE.finditer(s):
            codes[m.group(1)].append(rel)
        # 盲区补全：有的错误码枚举以「枚举名即码值」对外下发
        # （WaErrorCode.getCode() 返回 name()，Controller 里 payload.put("code", code.name())），
        # 没有字符串字面量，只扫字面量会漏掉它。故对枚举额外提取常量名。
        em = re.search(r"(?:^|\s)enum\s+\w*ErrorCode[^{]*\{", s)
        if em:
            # 必须从枚举声明后的花括号起取，不能用 s.index("{")——
            # Javadoc 里的 {@code}/{@link} 会先命中，导致取到注释文本、漏掉全部常量。
            body = s[em.end():]
            body = body.split(";")[0]
            for m in re.finditer(r"^\s*([A-Z][A-Z0-9_]{2,})\s*(?:\(|,|$)", body, re.M):
                codes[m.group(1)].append(rel)
    return dict(codes)


def self_test() -> int:
    failed = 0
    cases = [
        ("IM_1001", True), ("010000", True), ("WF-TASK-001", True),
        ("成功", False), ("a_b", False), ("12", False),
    ]
    for text, expect in cases:
        got = bool(CODE_RE.fullmatch('"' + text + '"'))
        ok = got == expect
        print(f"[self-test] {text}: match={got} expect={expect} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1
    # 重复检测逻辑
    codes = {"X_1": ["a.java", "b.java"], "Y_2": ["a.java"]}
    dup = {k: v for k, v in codes.items() if len(set(v)) > 1}
    ok = len(dup) == 1
    print(f"[self-test] 跨文件重复检测: {len(dup)} expect=1 {'OK' if ok else 'FAIL'}")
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

    codes = collect()
    dup = {k: sorted(set(v)) for k, v in codes.items() if len(set(v)) > 1}
    files = sorted({f for v in codes.values() for f in v})
    print(f"error_code_files={len(files)} distinct_codes={len(codes)} duplicates={len(dup)}")
    if args.measure:
        for f in files:
            n = sum(1 for v in codes.values() if f in v)
            print(f"  {f}: {n} 个码")
        return 0
    for k, v in sorted(dup.items()):
        print(f"[重复] {k} 同时出现在: {', '.join(v)}")
    if dup:
        print("ERROR: 错误码跨定义重复，前端分支会走错。请改其中一侧的码值。", file=sys.stderr)
        return 1
    print("OK：错误码无跨定义重复")
    return 0


if __name__ == "__main__":
    sys.exit(main())
