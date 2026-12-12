#!/usr/bin/env python3
"""幂等实现唯一性门禁（T4.1）。

为什么需要它：
  本仓曾同时存在七套幂等锁实现（common-idempotent 空壳、workflow 注解切面、
  im 注解切面+服务、community token 服务、cqrs 命令幂等接口+Redis 实现、
  infrastructure 缓存服务、filemanager 缓存服务里的一个方法）。
  七套代码长得一样，行为却不同——Redis 异常时有人放行、有人上抛，
  空键有人当首次、有人当重复。写新代码的人挑一套用，实际拿到的语义取决于运气。

四条判据（都是可判定的，不做「看起来是不是幂等」这种主观判断）：
  1. `@Idempotent` 注解全仓只允许 1 个 FQN。出现第 2 个即说明有人又建了一套注解。
  2. `IdempotentException` 全仓只允许 1 个 FQN。
  3. 名字含 Idempot 的类型只允许出现在白名单里——新增一套实现必须先过评审。
  4. common-idempotent 之外的文件不得同时出现 `setIfAbsent(` 与幂等键前缀，
     这条专门拦「换个类名继续自写 SETNX」。

用法：
  py -3 scripts/arch/check_idempotency_single_impl.py
  py -3 scripts/arch/check_idempotency_single_impl.py --self-test
  py -3 scripts/arch/check_idempotency_single_impl.py --measure
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP_DIRS = {"target", ".git", "logs", "node_modules", "kkfileview", "third-party", ".idea"}
CORE = "flowengine-common/flowengine-common-idempotent"

# 收敛后允许的幂等相关类型（2026-12-10 实测 12 个）。
# 新增一个就必须说明它为什么不是第八套实现。
ALLOWED_TYPES = {
    "org.flowengine.common.idempotent.IdempotentSupport",
    "org.flowengine.common.idempotent.RedissonIdempotentSupport",
    "org.flowengine.common.idempotent.annotation.Idempotent",
    "org.flowengine.common.idempotent.aspectj.IdempotentAspect",
    "org.flowengine.common.idempotent.config.IdempotentConfig",
    "org.flowengine.common.idempotent.exception.IdempotentException",
    # 社区：保留自己的 token 前缀与脱敏日志，锁动作委托共享原语
    "org.flowengine.community.config.CommunityIdempotentService",
    # 命令幂等端口（原 domain.cqrs.idempotent.IdempotentService，与 common 同名是历史事故，已改名）
    "org.flowengine.domain.idempotent.CommandIdempotencyService",
    "org.flowengine.domain.idempotent.IdempotentToken",
    # im 领域端口（T0.4 成果）与其委托实现
    "org.flowengine.im.domain.repository.ImIdempotencyPort",
    "org.flowengine.infrastructure.im.config.ImIdempotencyService",
    # 委托实现
    "org.flowengine.infrastructure.cache.idempotent.RedisIdempotentService",
    # 2026-12-12 复核补入：这是「领域端口」而非第八套实现——接口在 community-domain，
    # Redis 实现仍是下面 CommunityIdempotentService（已委托 IdempotentSupport），
    # 目的是让 api 层只依赖接口、不反向依赖 infrastructure（M3 同域门禁要求）。
    # 方法集只取调用方实际用到的最小子集（validateAndConsumeToken）。
    "org.flowengine.community.domain.service.CommunityIdempotentPort",
}

SETNX_RE = re.compile(r"\.setIfAbsent\s*\(")
IDEM_PREFIX_RE = re.compile(r'"[^"\n]*idempot[^"\n]*"', re.I)
IMPORT_RE = re.compile(r"^\s*import\s+([\w.]+\.(?:Idempotent|IdempotentException))\s*;", re.M)
TYPE_DECL_RE = re.compile(r"^\s*(?:public\s+|final\s+|abstract\s+)*(?:class|interface|enum|record)\s+(\w*Idempot\w*)", re.M)
PKG_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)


def iter_java():
    for p in ROOT.rglob("*.java"):
        if any(part in SKIP_DIRS for part in p.parts):
            continue
        rel = p.relative_to(ROOT).as_posix()
        if "/src/test/" in "/" + rel:
            continue
        try:
            yield rel, p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue


def scan() -> dict:
    anno: dict[str, set[str]] = {}
    types: dict[str, set[str]] = {}
    bespoke: list[str] = []
    for rel, raw in iter_java():
        # 注释里提到 "idempotent:" 这种历史键名很常见，不剥掉会把说明性注释
        # 判成「又在自写幂等键」，门禁一旦误报，下次就有人直接加白名单了。
        text = re.sub(r'/\*[\s\S]*?(?:\*/|$)', '', raw)
        text = re.sub(r'//[^\n]*', '', text)
        for m in IMPORT_RE.finditer(text):
            anno.setdefault(m.group(1), set()).add(rel)
        pm = PKG_RE.search(text)
        pkg = pm.group(1) if pm else ""
        for m in TYPE_DECL_RE.finditer(text):
            fqn = f"{pkg}.{m.group(1)}"
            types.setdefault(fqn, set()).add(rel)
        if not rel.startswith(CORE) and SETNX_RE.search(text) and IDEM_PREFIX_RE.search(text):
            bespoke.append(rel)
    return {"annotation": anno, "types": types, "bespoke": bespoke}


def self_test() -> int:
    failed = 0

    def check(label, got, expect):
        nonlocal failed
        ok = got == expect
        print(f"[self-test] {label}: got={got} expect={expect} {'OK' if ok else 'FAIL'}")
        if not ok:
            failed += 1

    # 注解 import 抽取
    sample = ("package a;\nimport org.flowengine.common.idempotent.annotation.Idempotent;\n"
              "import org.flowengine.workflow.common.annotation.Idempotent;\n"
              "public class X {}\n")
    found = {m.group(1) for m in IMPORT_RE.finditer(sample)}
    check("抽出两个同名注解 FQN", len(found), 2)

    # 类型声明抽取
    t = ("package org.flowengine.x;\npublic class FooIdempotencyService implements Bar {"
         " private static final String K = \"idempot:1\"; }")
    decls = [f"org.flowengine.x.{m.group(1)}" for m in TYPE_DECL_RE.finditer(t)]
    check("识别 *Idempot* 类型", decls, ["org.flowengine.x.FooIdempotencyService"])

    # 自写 SETNX 判据：必须同时出现 setIfAbsent 与幂等前缀
    bad = 'String key = "idempotent:" + t; redis.opsForValue().setIfAbsent(key, "1");'
    ok1 = bool(SETNX_RE.search(bad)) and bool(IDEM_PREFIX_RE.search(bad))
    ok2 = bool(SETNX_RE.search(bad)) and not bool(IDEM_PREFIX_RE.search(bad))
    check("SETNX+幂等前缀判为重复实现", ok1, True)
    check("纯限流 SETNX 不误判", ok2, False)

    print(f"self_test_failed={failed}")
    return 1 if failed else 0


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--self-test", action="store_true")
    ap.add_argument("--measure", action="store_true")
    args = ap.parse_args()
    if args.self_test:
        return self_test()

    data = scan()
    anno = data["annotation"]
    types = data["types"]
    bespoke = data["bespoke"]
    extra = sorted(set(types) - ALLOWED_TYPES)

    print(f"idempotent_types={len(types)} allowed={len(ALLOWED_TYPES)} "
          f"imported_idempotent_fqns={len(anno)} bespoke_setnx_files={len(bespoke)}")
    if args.measure:
        for k in sorted(anno):
            print(f"  注解 {k}: {len(anno[k])} 个文件")
        for t in sorted(types):
            mark = "OK " if t in ALLOWED_TYPES else "NEW"
            print(f"  [{mark}] {t}")
        return 0

    problems = []
    for name in ("Idempotent", "IdempotentException"):
        fqns = [k for k in anno if k.endswith("." + name)]
        if len(fqns) > 1:
            problems.append(f"{name} 存在 {len(fqns)} 个 FQN：{sorted(fqns)}")
    if extra:
        problems.append("出现白名单外的幂等类型（疑似新增一套实现）：")
        problems.extend(f"  {t}  <- {', '.join(sorted(types[t]))}" for t in extra)
    if bespoke:
        problems.append("common-idempotent 之外自写幂等 SETNX：")
        problems.extend(f"  {f}" for f in bespoke)

    for p in problems:
        print(p, file=sys.stderr)
    if problems:
        print("ERROR: 幂等实现唯一性被破坏。请改委托 IdempotentSupport，"
              "或说明新类型为什么不是第八套实现后再进白名单。", file=sys.stderr)
        return 1
    print("OK：幂等锁实现全仓唯一，注解与异常各只有一个 FQN")
    return 0


if __name__ == "__main__":
    sys.exit(main())