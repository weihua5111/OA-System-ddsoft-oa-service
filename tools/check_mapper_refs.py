"""校验 MyBatis 映射 XML 引用的 Java 类型是否真实存在（提交门禁版）。

背景：搬迁实体/Mapper 后，XML 里的 namespace、resultMap type 仍指向旧包名，
      compile 阶段不解析 XML，只有启动时 MyBatis 才报 parse 失败——本脚本把这类问题提前抓出来。

用法：
  python tools/check_mapper_refs.py                          # 全量报告
  python tools/check_mapper_refs.py --baseline tools/mapper-refs-baseline.json
                                                              # 只报"新增"的问题（已入基线的不算），门禁用
  python tools/check_mapper_refs.py --write-baseline tools/mapper-refs-baseline.json
                                                              # 把当前问题冻结成基线（人工审核后执行）

退出码：0 干净 / 1 有新增问题。
"""
import argparse
import json
import os
import re
import sys

DEFAULT_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SKIP = ("\\target\\", "/target/", "\\node_modules\\", "/node_modules/", "\\dist\\", "/dist/")

NSP_RE = re.compile(r'<mapper\s+namespace="([^"]+)"')
# resultMap 的 type / 语句的 resultType、parameterType、javaType 都可能引用实体类
TYPE_RE = re.compile(r'(?:type|resultType|parameterType|javaType)="(org\.[A-Za-z0-9_.$]+)"')


def java_index(root):
    """按 src/main/java 相对路径推导全限定类名，精确匹配（能抓到"同名类换了包"这种情况）。"""
    index = {}
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if not any(s in os.path.join(base, d) + os.sep for s in SKIP)]
        for f in files:
            if not f.endswith(".java"):
                continue
            full = os.path.join(base, f)
            rel = os.path.relpath(full, root).replace("\\", "/")
            i = rel.find("/src/main/java/")
            if i < 0:
                continue
            fqn = rel[i + len("/src/main/java/"):-len(".java")].replace("/", ".")
            index[fqn] = rel
    return index


def mapper_xmls(root):
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if not any(s in os.path.join(base, d) + os.sep for s in SKIP)]
        if "mapper" not in base.lower():
            continue
        for f in files:
            if f.endswith(".xml"):
                yield os.path.join(base, f)


def scan(root):
    index = java_index(root)
    problems = []
    checked = 0
    for xml in mapper_xmls(root):
        checked += 1
        rel = os.path.relpath(xml, root).replace("\\", "/")
        try:
            text = open(xml, encoding="utf-8", errors="ignore").read()
        except OSError:
            continue
        nsp = NSP_RE.search(text)
        if nsp and nsp.group(1) not in index:
            problems.append({"file": rel, "kind": "namespace", "ref": nsp.group(1)})
        for m in TYPE_RE.finditer(text):
            fqn = m.group(1)
            if fqn.split("$")[0] not in index:
                problems.append({"file": rel, "kind": "type", "ref": fqn})
    return checked, problems


def key(p):
    return f"{p['file']}::{p['kind']}::{p['ref']}"


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--root", default=DEFAULT_ROOT)
    ap.add_argument("--baseline")
    ap.add_argument("--write-baseline")
    args = ap.parse_args()

    checked, problems = scan(args.root)
    print(f"扫描 mapper XML {checked} 个，发现缺失引用 {len(problems)} 处")

    if args.write_baseline:
        data = {"note": "已审核的历史遗留，不阻断提交；新增项必须为 0 才能通过",
                "entries": sorted(key(p) for p in problems)}
        open(args.write_baseline, "w", encoding="utf-8").write(
            json.dumps(data, ensure_ascii=False, indent=2) + "\n")
        print(f"基线已写入 {args.write_baseline}")
        return 0

    baseline = set()
    if args.baseline and os.path.exists(args.baseline):
        baseline = set(json.load(open(args.baseline, encoding="utf-8")).get("entries", []))
        print(f"基线内 {len(baseline)} 条历史遗留不计入阻断")
    elif args.baseline:
        print(f"基线文件不存在：{args.baseline}（视为无基线）")

    new = [p for p in problems if key(p) not in baseline]
    stale = sorted(baseline - {key(p) for p in problems})

    for p in new:
        print(f"[新增] {p['file']} :: {p['kind']}={p['ref']}")
    if stale:
        print(f"[提示] 基线里 {len(stale)} 条已被修复，可考虑重新生成基线：")
        for s in stale[:5]:
            print(f"   {s}")

    if new:
        print(f"\n新增缺失引用 {len(new)} 处 —— 提交被拒绝。")
        print("原因排查：搬迁实体/Mapper 时是否漏改 XML 的 namespace 或 resultMap type。")
        print("如确认是历史遗留需临时放行：python tools/check_mapper_refs.py --write-baseline <基线文件>")
        return 1
    print("OK：无新增缺失引用")
    return 0


if __name__ == "__main__":
    sys.exit(main())
