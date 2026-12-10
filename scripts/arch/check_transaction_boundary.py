#!/usr/bin/env python3
"""事务边界门禁（T6.6）。

为什么需要它：
  主规范 §1.3 规定 @Transactional 只放应用层 public 方法，docs/20260410-事务规范.md
  另有约定，但**没有任何门禁检查事务体内做了什么**。实测已定位三类危险形态：
    · 事务内执行 DDL —— PostgreSQL 的 DDL 虽可回滚，但会持 ACCESS EXCLUSIVE 锁
      直到事务结束；若 DDL 走异步线程/独立事务（如 form 的建表钩子原实现），
      主事务回滚后表已建好，schema 与业务数据漂移。
    · 事务内取分布式锁 —— 锁的生命周期与事务不对齐：事务回滚了锁还持有，
      或锁释放了事务还没提交，别的线程读到未提交状态。
    · 事务内写缓存 —— 事务回滚后缓存已是新值，读到脏数据。

  正确做法是 TransactionSynchronizationManager.registerSynchronization 的 afterCommit，
  仓内已有模板：flowengine-answer-application 的 NoticeSender。

判据（方法级，不是文件级）：
  文件级共现会误报——@Transactional 在 A 方法、DDL 在 B 方法并不构成违规。
  本门禁定位每个 @Transactional 标注的方法，取其方法体（括号配平），
  只在**体内**匹配危险调用。

纪律：冻结存量、新增即红、下降同步收紧基线。存量是待修技术债，不是许可。

用法：
  py -3 scripts/arch/check_transaction_boundary.py
  py -3 scripts/arch/check_transaction_boundary.py --self-test
  py -3 scripts/arch/check_transaction_boundary.py --measure
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
BASELINE = ROOT / "scripts" / "arch" / "transaction-boundary-baseline.txt"
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}

TX_RE = re.compile(r"@Transactional\b")
# 方法签名：注解之后、以 { 结束的声明行（允许跨行参数）
SIG_RE = re.compile(r"(?:public|protected|private)\s+[\w<>\[\],.?\s]+?\s+(\w+)\s*\([^)]*\)\s*(?:throws [\w,\s.]+)?\{")

DDL_RE = re.compile(r'"[^"]*\b(?:CREATE|ALTER|DROP)\s+TABLE\b|ensurePhysicalTable\s*\(|ensureTable\s*\(|\.executeDdl\s*\(', re.I)
LOCK_RE = re.compile(r"\bsetIfAbsent\s*\(|\btryLock\s*\(|\bgetLock\s*\(|\block\s*\(\s*\)|RLock\b")
CACHE_RE = re.compile(r"\bCacheUtils\.\w+\s*\(|\bRedisUtils\.set\w*\s*\(|redisTemplate\.opsFor\w+\s*\(\s*\)\s*\.\s*(?:set|add|put|delete)\s*\(")

CATEGORIES = [("ddl_in_tx", DDL_RE), ("lock_in_tx", LOCK_RE), ("cache_write_in_tx", CACHE_RE)]


def strip_comments(s: str) -> str:
    s = re.sub(r"/\*[\s\S]*?\*/", "", s)
    return re.sub(r"//[^\n]*", "", s)


def body_end(src: str, open_idx: int) -> int:
    """从方法体的 { 起做括号配平，跳过字符串/字符/注释。"""
    depth = 0
    i = open_idx
    in_str = in_chr = in_line = in_block = esc = False
    while i < len(src):
        c = src[i]
        nx = src[i + 1] if i + 1 < len(src) else ""
        if in_line:
            if c == "\n":
                in_line = False
        elif in_block:
            if c == "*" and nx == "/":
                in_block = False
                i += 1
        elif esc:
            esc = False
        elif in_str:
            if c == "\\":
                esc = True
            elif c == '"':
                in_str = False
        elif in_chr:
            if c == "\\":
                esc = True
            elif c == "'":
                in_chr = False
        elif c == "/" and nx == "/":
            in_line = True
            i += 1
        elif c == "/" and nx == "*":
            in_block = True
            i += 1
        elif c == '"':
            in_str = True
        elif c == "'":
            in_chr = True
        elif c == "{":
            depth += 1
        elif c == "}":
            depth -= 1
            if depth == 0:
                return i + 1
        i += 1
    return -1


def scan() -> list[str]:
    findings: list[str] = []
    for p in ROOT.glob("flowengine-*/src/main/java/**/*.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        try:
            raw = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
        src = strip_comments(raw)
        rel = p.relative_to(ROOT).as_posix()
        for m in TX_RE.finditer(src):
            # 从注解位置向后找最近的方法签名
            sig = SIG_RE.search(src, m.end())
            if not sig or sig.start() - m.end() > 400:
                continue
            open_idx = sig.end() - 1
            end = body_end(src, open_idx)
            if end < 0:
                continue
            body = src[open_idx:end]
            for cat, rx in CATEGORIES:
                if rx.search(body):
                    findings.append(f"{rel}::{sig.group(1)}::{cat}")
    return sorted(set(findings))


def load_baseline() -> set[str]:
    if not BASELINE.exists():
        return set()
    return {ln.strip() for ln in BASELINE.read_text(encoding="utf-8").splitlines()
            if ln.strip() and not ln.startswith("#")}


def self_test() -> int:
    failed = 0
    good = '''
class A {
    @Transactional(rollbackFor = Exception.class)
    public void save(Order o) { repo.insert(o); }
    public void other() { jdbcTemplate.execute("CREATE TABLE t (id int)"); }
}
'''
    bad_ddl = '''
class B {
    @Transactional
    public void save(Order o) { repo.insert(o); jdbcTemplate.execute("CREATE TABLE t (id int)"); }
}
'''
    bad_lock = '''
class C {
    @Transactional
    public void read(Long id) { Boolean ok = redis.opsForValue().setIfAbsent("k", "v"); repo.select(id); }
}
'''
    bad_cache = '''
class D {
    @Transactional
    public void save(Order o) { repo.insert(o); CacheUtils.put("k", o); }
}
'''
    after_commit_ok = '''
class E {
    @Transactional
    public void save(Order o) {
        repo.insert(o);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            public void afterCommit() { CacheUtils.put("k", o); }
        });
    }
}
'''
    cases = [
        ("事务外 DDL 不算违规", good, 0),
        ("事务内 DDL 应报", bad_ddl, 1),
        ("事务内分布式锁应报", bad_lock, 1),
        ("事务内写缓存应报", bad_cache, 1),
        # afterCommit 回调里的缓存写仍在本方法体内，静态判据会命中；
        # 这是已知局限，登记基线时需人工确认是否已走 afterCommit。
        ("afterCommit 回调（已知局限：静态仍命中）", after_commit_ok, 1),
    ]
    import tempfile
    for label, code, expect in cases:
        with tempfile.TemporaryDirectory() as tmp:
            mod = Path(tmp) / "flowengine-x" / "src" / "main" / "java"
            mod.mkdir(parents=True)
            (mod / "T.java").write_text(code, encoding="utf-8")
            global ROOT
            old = ROOT
            ROOT = Path(tmp)
            try:
                got = len(scan())
            finally:
                ROOT = old
            ok = got == expect
            print(f"[self-test] {label}: findings={got} expect={expect} {'OK' if ok else 'FAIL'}")
            if not ok:
                failed += 1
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

    findings = scan()
    baseline = load_baseline()
    new = [f for f in findings if f not in baseline]
    stale = sorted(baseline - set(findings))
    counts = {cat: sum(1 for f in findings if f.endswith("::" + cat)) for cat, _ in CATEGORIES}

    print(f"findings={len(findings)} baseline={len(baseline)} new={len(new)} stale={len(stale)} "
          + " ".join(f"{k}={v}" for k, v in counts.items()))

    if args.write_baseline:
        BASELINE.write_text(
            "# 事务边界基线（T6.6）。只减不增，新增即红，下降同步收紧。\n"
            "# 存量是待修技术债：正确做法是 afterCommit（模板见 answer 域 NoticeSender）。\n"
            "# 已知局限：afterCommit 回调体内的调用仍在本方法体内，静态判据会命中，\n"
            "# 登记时需人工确认是否已走 afterCommit；确认后在行尾注明。\n"
            + "\n".join(findings) + "\n", encoding="utf-8")
        print(f"基线已写入：{len(findings)} 条")
        return 0

    if args.measure:
        for f in findings:
            print("  " + f)
        return 0

    for f in new:
        print(f"[新增] {f}")
    if stale:
        print(f"[提示] {len(stale)} 条基线已修复，请收紧")
    if new:
        print("ERROR: 事务体内出现 DDL / 分布式锁 / 缓存写。请改走 "
              "TransactionSynchronizationManager 的 afterCommit（模板：answer 域 NoticeSender）。",
              file=sys.stderr)
        return 1
    print("OK：无新增事务边界违规")
    return 0


if __name__ == "__main__":
    sys.exit(main())
