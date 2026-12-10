#!/usr/bin/env python3
"""死代码删除前的引用闭包分析（FQN 级，不用简单名匹配）。

为什么需要它：本仓多次踩到「简单名同名不同包」的假阳性
（TransactionInterceptor / FormCategoryMapper），以及 glob 漏掉嵌套模块
导致活类被判成零引用。本脚本按 FQN 判定，并把 xml / .imports / yml 一并算作引用方。

算法：全仓只扫一遍，记下每个候选类型的引用方；再对「引用方是否仍在候选集内」
做不动点迭代——被集合外文件引用的成员剔除，剔除后它自己变成外部引用方。
剩下的才是可安全删除的闭包。

用法：
  py -3 scripts/arch/_dead_closure.py --seed-file <每行一个仓库相对路径>
"""
from __future__ import annotations

import argparse
import os
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SKIP = {"target", ".git", "node_modules", "logs", ".idea", "kkfileview", "third-party", "out", "dist"}
SRC_SUFFIX = {".java", ".xml", ".imports", ".yml", ".yaml", ".properties"}
PKG_RE = re.compile(r"^\s*package\s+([\w.]+)\s*;", re.M)


def iter_sources():
    for dirpath, dirnames, filenames in os.walk(ROOT):
        dirnames[:] = [d for d in dirnames if d not in SKIP]
        for name in filenames:
            p = Path(dirpath) / name
            if p.suffix in SRC_SUFFIX:
                yield p


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--seed-file", required=True)
    args = ap.parse_args()

    seeds = [
        (ROOT / line.strip()).resolve()
        for line in Path(args.seed_file).read_text(encoding="utf-8").splitlines()
        if line.strip()
    ]
    candidate = set(seeds)

    info: dict[Path, tuple[str, str]] = {}
    for p in candidate:
        if p.suffix != ".java":
            continue
        m = PKG_RE.search(p.read_text(encoding="utf-8", errors="ignore"))
        if m:
            info[p] = (m.group(1), p.stem)

    # 全仓一次读入
    texts: dict[Path, str] = {}
    for p in iter_sources():
        try:
            texts[p.resolve()] = p.read_text(encoding="utf-8", errors="ignore")
        except OSError:
            continue
    java_pkg = {
        p: (PKG_RE.search(t).group(1) if PKG_RE.search(t) else None)
        for p, t in texts.items()
        if p.suffix == ".java"
    }

    # 每个候选的引用方（含集合内的），只算一次
    all_refs: dict[Path, set[Path]] = {p: set() for p in info}
    matchers = {
        p: (
            re.compile(r"^\s*import\s+(?:static\s+)?" + re.escape(pkg + "." + simple) + r"\s*;", re.M),
            re.compile(r"^\s*import\s+(?:static\s+)?" + re.escape(pkg) + r"\.\*\s*;", re.M),
            re.compile(r"\b" + re.escape(simple) + r"\b"),
            pkg + "." + simple,
            pkg,
        )
        for p, (pkg, simple) in info.items()
    }
    for f, text in texts.items():
        fpkg = java_pkg.get(f)
        for p, (imp, wild, name_re, fqn, pkg) in matchers.items():
            if f == p:
                continue
            if fqn in text or imp.search(text):
                all_refs[p].add(f)
            elif wild.search(text) and name_re.search(text):
                # 通配 import 只有在本文件真的用到该简单名时才算引用，
                # 否则 `import a.b.*` 会把整个包都判成「被引用」。
                all_refs[p].add(f)
            elif fpkg == pkg and name_re.search(text):
                all_refs[p].add(f)

    kept: dict[Path, set[Path]] = {}
    # Spring DI 绑定：@Service 的实现类不会被调用方按名字引用，调用方注入的是接口。
    # 只按「谁引用我」判定会把活接口的唯一实现判成零引用，删掉即启动期缺 bean。
    # 故：候选类若 implements/extends 了某个被集合外引用的类型，则它也算被引用。
    stereotype = re.compile(r"@(?:Service|Component|Repository|RestController|Controller|Configuration)\b")
    supertypes = re.compile(r"\b(?:implements|extends)\s+([\w.,\s<>]+?)(?:\{|implements|extends)")
    impl_of: dict[Path, list[str]] = {}
    for p in candidate:
        if p.suffix != ".java":
            continue
        text = texts.get(p, "")
        if not stereotype.search(text):
            continue
        m = supertypes.search(text)
        if m:
            names = re.findall(r"\b([A-Z]\w*)\b", m.group(1))
            impl_of[p] = names
    if impl_of:
        wanted = {n for names in impl_of.values() for n in names}
        name_res = {n: re.compile(r"\b" + re.escape(n) + r"\b") for n in wanted}
        outside_hit: dict[str, set[Path]] = {n: set() for n in wanted}
        for f, text in texts.items():
            if f in candidate or f.suffix != ".java":
                continue
            for n, rx in name_res.items():
                if rx.search(text):
                    outside_hit[n].add(f)
        for p, names in impl_of.items():
            for n in names:
                if outside_hit[n]:
                    all_refs.setdefault(p, set()).update(outside_hit[n])

    # MyBatis 反向绑定：XML 的 namespace 指向 Mapper 接口，Java 侧不会文本引用 XML。
    # 只按「谁引用我」判定会把活 Mapper 的 XML 误判成零引用（FormTemplatePO 事故的同类）。
    # 故把 namespace 对应的 Java 文件记为该 XML 的引用方。
    by_fqn = {pkg + "." + simple: p for p, (pkg, simple) in info.items()}
    for p in list(candidate):
        if p.suffix != ".xml":
            continue
        m = re.search(r'namespace="([\w.]+)"', texts.get(p, ""))
        if not m:
            continue
        owner = by_fqn.get(m.group(1))
        if owner is None:
            for f, t in texts.items():
                if f.suffix == ".java" and java_pkg.get(f) and java_pkg[f] + "." + f.stem == m.group(1):
                    owner = f
                    break
        if owner is not None:
            all_refs.setdefault(p, set()).add(owner)

    while True:
        removed = False
        for p in sorted(all_refs):
            if p not in candidate:
                continue
            external = {r for r in all_refs[p] if r not in candidate}
            if external:
                candidate.discard(p)
                kept[p] = external
                removed = True
        if not removed:
            break

    print(f"seed={len(seeds)} deletable={len(candidate)} kept={len(kept)}")
    print("\n=== 可安全删除（集合外零引用） ===")
    for p in sorted(candidate):
        print("  " + p.relative_to(ROOT).as_posix())
    print("\n=== 必须保留（有集合外引用方） ===")
    for p in sorted(kept):
        print("  " + p.relative_to(ROOT).as_posix())
        for r in sorted(kept[p])[:6]:
            print(f"      <- {r.relative_to(ROOT).as_posix()}")
        if len(kept[p]) > 6:
            print(f"      ... 共 {len(kept[p])} 个引用方")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())