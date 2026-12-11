#!/usr/bin/env python3
"""fe_oa_notice 写入方收敛门禁（T4.9）。

为什么需要它：
  站内信表 fe_oa_notice 是「用户看到哪些通知」的唯一来源。
  谁都能直写它，就意味着通知的落库口径、渠道选择、幂等都各写一套，
  排查「用户为什么没收到 / 为什么收到两条」时要翻遍全仓。

判据（纯源码，CI 无库也能跑）：
  找出对 SysNoticeRepository 类型字段调用 insert/save/insertBatch 的位置。
  只认「插入」，不认 markFlowNoticesReadBySender 这类改已读态的调用——
  后者是跨域同步已读，语义正当，不该被这条门禁拦。

已知的两个写入方（2026-12-11 实测，各有理由，不是遗漏）：
  1. notice 域自己的 SysNoticeApplicationService —— 权威写入方。
  2. im 域 ImWorkflowNoticeBridgeService —— **有意只落库不推送**。
     其源码注释写明「内部消息（铃铛 + 通知页）：纯落库，
     实时弹窗由 workflow 既有 WS 推送负责」。
     若机械地把它改走 notice 应用服务，会额外触发一次 WS + 一次 SSE，
     用户收到重复弹窗 —— 那正是 T4.9 要消除的问题的反向案例。
     所以这里冻结现状而不是判它违规；真要收敛，得先让网关能表达
     「只落库 / 只推指定通道 / 两者都做」三种意图。

用法：
  py -3 scripts/arch/check_notice_writer.py
  py -3 scripts/arch/check_notice_writer.py --measure
  py -3 scripts/arch/check_notice_writer.py --self-test
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {"target", ".git", "node_modules", "logs", ".idea", "kkfileview", "third-party"}

# 允许的插入方 -> 理由（新增写入方必须先说明为什么不能走已有两个）
ALLOWED = {
    "flowengine-notice-application/src/main/java/org/flowengine/notice/application/SysNoticeApplicationService.java":
        "notice 域权威写入方",
    "flowengine-im-application/src/main/java/org/flowengine/application/im/service/ImWorkflowNoticeBridgeService.java":
        "有意只落库不推送：实时弹窗由 workflow 既有 WS 负责，改走应用服务会重复推送",
}

# 允许字段带初始化（`= null` / `= xxx`）：只认「名字后紧跟分号」会让
# `private final SysNoticeRepository r = null;` 这类写法整个绕过门禁。
FIELD_RE = re.compile(r"private\s+(?:final\s+)?SysNoticeRepository\s+(\w+)\s*(?:=[^;]*)?;")
INSERT_RE_TMPL = r"\b{name}\s*\.\s*(insert|insertBatch|save|saveBatch)\s*\("


def scan() -> list[tuple[str, int, str]]:
    hits = []
    for p in ROOT.rglob("*.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        rel = p.relative_to(ROOT).as_posix()
        if "/src/test/" in "/" + rel:
            continue
        try:
            text = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        fields = FIELD_RE.findall(text)
        if not fields:
            continue
        for name in fields:
            rx = re.compile(INSERT_RE_TMPL.format(name=re.escape(name)))
            for m in rx.finditer(text):
                line = text[:m.start()].count("\n") + 1
                hits.append((rel, line, m.group(1)))
    return sorted(hits)


def self_test() -> int:
    failed = 0

    def check(label, got, expect):
        nonlocal failed
        ok = got == expect
        print(f"[self-test] {label}: got={got} expect={expect} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1

    sample = """
public class X {
    private final SysNoticeRepository sysNoticeRepository;
    void a() { sysNoticeRepository.insert(n); }
    void b() { sysNoticeRepository.markFlowNoticesReadBySender(u, p); }
    void c() { sysNoticeRepository.insertBatch(list); }
}
"""
    fields = FIELD_RE.findall(sample)
    check("识别注入字段", fields, ["sysNoticeRepository"])
    rx = re.compile(INSERT_RE_TMPL.format(name="sysNoticeRepository"))
    calls = [m.group(1) for m in rx.finditer(sample)]
    check("只认插入不认改已读态", calls, ["insert", "insertBatch"])

    other = "private final FeTenderNoticeRepository noticeRepository; void a(){ noticeRepository.insert(e); }"
    check("别的表的 noticeRepository 不误判", FIELD_RE.findall(other), [])

    # 带初始化的字段也必须识别：曾因正则要求名字后紧跟分号而整个绕过门禁
    inited = "private final SysNoticeRepository r = null; void a(){ r.insert(n); }"
    check("带初始化的字段仍识别", FIELD_RE.findall(inited), ["r"])
    non_final = "private SysNoticeRepository r; void a(){ r.insert(n); }"
    check("非 final 字段也识别", FIELD_RE.findall(non_final), ["r"])

    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--measure", action="store_true")
    ap.add_argument("--self-test", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    hits = scan()
    new = [h for h in hits if h[0] not in ALLOWED]
    stale = [k for k in ALLOWED if k not in {h[0] for h in hits}]

    print(f"notice_insert_sites={len(hits)} allowed={len(ALLOWED)} new={len(new)} stale={len(stale)}")
    if args.measure:
        for rel, line, kind in hits:
            mark = "OK " if rel in ALLOWED else "NEW"
            print(f"  [{mark}] {rel}:{line}  {kind}")
        for k, why in ALLOWED.items():
            print(f"  豁免理由 {Path(k).name}: {why}")
        return 0

    for rel, line, kind in new:
        print(f"[新增写入方] {rel}:{line} {kind}", file=sys.stderr)
    if stale:
        print("[提示] 以下允许项已无插入调用，可从 ALLOWED 移除：", file=sys.stderr)
        for k in stale:
            print(f"  {k}", file=sys.stderr)
    if new:
        print("ERROR: fe_oa_notice 出现新的直写方。请走 notice 应用服务，"
              "或说明为何必须直写（并像 im 流程桥那样把理由写进代码注释与本门禁）。",
              file=sys.stderr)
        return 1
    print("OK：fe_oa_notice 写入方未新增")
    return 0


if __name__ == "__main__":
    sys.exit(main())
