#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""提取 workai 运行时能力清单（权威来源：Java 源码）。

输出 spec/inventory/capabilities.json，供 wave0_gate.py / 冒烟使用。
只读，不修改任何业务文件。

注意：唯一性必须做源码级校验。application.yml 允许 bean 覆盖
(allow-bean-definition-overriding: true)，同名 @Bean 会静默覆盖，
CapabilityRegistry 的运行期重复码检查因此永不触发。
"""
import io
import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
CAP_DIR = os.path.join(
    ROOT, "flowengine-workai-infrastructure", "src", "main", "java",
    "org", "flowengine", "workai", "infrastructure", "capability")
OUT = os.path.join(ROOT, "spec", "inventory", "capabilities.json")

NEW_CAP = re.compile(r"new\s+SimpleCapability\s*\(")
# 自定义能力实现类：@Bean 方法里 return new XxxCapability(...)（如 AuditCapability）。
# 既不是 SimpleCapability，也没有 @AiCapability，实现类是私有 record 而非 @Component 类，
# 只按前三种写法扫描会整体漏项（运行时能力清单少掉这些码，门禁 G9 会误报不一致）。
CUSTOM_CAP = re.compile(r"new\s+(?!SimpleCapability\b)([A-Z]\w*Capability)\s*\(")
STR = re.compile(r'"((?:[^"\\]|\\.)*)"')
ANNO = re.compile(r"@AiCapability\s*\(([^)]*)\)", re.S)
BEAN_METHOD = re.compile(r"WaCapabilityHandler\s+(\w+)\s*\(")
METHOD_AHEAD = re.compile(r"(?:public|protected|private|static)\s+[\w<>\[\],.\s]+?\s+(\w+)\s*\(")

SKIP_DIRS = (".git", "target", "node_modules", "evidence", "__pycache__")


BEAN_DECL = re.compile(
    r"@Bean\s*(?:\([^)]*\))?\s*(?:(?:public|protected|private|static|final)\s+)*"
    r"[\w<>\[\],.]+\s+(\w+)\s*\(")
CLASS_HANDLER = re.compile(r"class\s+(\w+)\s+implements\s+WaCapabilityHandler\b")
# SimpleCapability / AnnotatedCapabilityHandler 是基础设施，不是能力注册本身
INFRA_CLASSES = {"SimpleCapability", "AnnotatedCapabilityHandler"}


def _method_return(text, method):
    m = re.search(
        r'public\s+String\s+%s\s*\(\s*\)\s*\{\s*return\s+"((?:[^"\\]|\\.)*)"' % method, text)
    return m.group(1) if m else ""


def parse_class_handlers(text, path):
    """类实现型能力：@Component class X implements WaCapabilityHandler。

    这类实现不走 new SimpleCapability(...)，只按 SimpleCapability 扫描会漏掉
    （CapabilityRegistry 收集的是全部 WaCapabilityHandler bean）。
    """
    out = []
    for m in CLASS_HANDLER.finditer(text):
        cls = m.group(1)
        if cls in INFRA_CLASSES:
            continue
        body = text[m.start():]
        code = _method_return(body, "code")
        if not code:
            continue
        out.append({
            "code": code,
            "name": _method_return(body, "name"),
            "description": _method_return(body, "description"),
            "domain": _method_return(body, "category"),
            "sideEffect": _method_return(body, "sideEffect").upper() or "READ",
            "source": os.path.relpath(path, ROOT).replace("\\", "/"),
            "absPath": path,
            "line": text.count("\n", 0, m.start()) + 1,
            "pos": m.start(),
            # @Component 的默认 bean 名 = 类名首字母小写
            "beanMethod": cls[0].lower() + cls[1:],
            "kind": "ClassHandler",
        })
    return out


def _bean_method(text, pos):
    """向前查找包住该注册点的 @Bean 方法名（用于检测同名 bean 覆盖）。

    以最近的 @Bean 为准，而不是固定窗口：schema 字符串可能长达上千字符。
    """
    head = text[:pos]
    found = BEAN_DECL.findall(head)
    return found[-1] if found else ""


def _method_ahead(text, pos):
    """注解式能力：向后查找其修饰的方法名。"""
    tail = text[pos:pos + 400]
    m = METHOD_AHEAD.search(tail)
    return m.group(1) if m else ""


def parse_simple(text, path):
    out = []
    for m in NEW_CAP.finditer(text):
        tail = text[m.end():m.end() + 1200]
        # 只取到 lambda 起始，避免把后续代码的字符串算进来
        cut = tail.find("(ctx")
        if cut == -1:
            cut = tail.find("->")
        seg = tail[:cut] if cut != -1 else tail
        lits = STR.findall(seg)
        if len(lits) < 5:
            continue
        # description 可能由多段字符串拼接（如 "A" + "B"），固定下标 lits[4] 会落到 domain 上，
        # 导致该注册被静默跳过（运行时能力清单漏项）。这里按 READ/WRITE 字面量定位 sideEffect，
        # 再以前一项为 domain、中间若干段为 description。
        rw_idx = next((i for i in range(2, len(lits)) if lits[i] in ("READ", "WRITE")), None)
        if rw_idx is None or rw_idx < 3:
            continue
        code, name = lits[0], lits[1]
        desc = "".join(lits[2:rw_idx - 1])
        domain = lits[rw_idx - 1]
        rw = lits[rw_idx]
        out.append({
            "code": code,
            "name": name,
            "description": desc,
            "domain": domain,
            "sideEffect": rw,
            "source": os.path.relpath(path, ROOT).replace("\\", "/"),
            "absPath": path,
            "line": text.count("\n", 0, m.start()) + 1,
            "pos": m.start(),
            "beanMethod": _bean_method(text, m.start()),
            "kind": "SimpleCapability",
        })
    return out


def _custom_domain(text):
    """自定义能力记录未把 category 作为构造参数：尝试取同文件的 CATEGORY 静态常量。"""
    m = re.search(r'static\s+final\s+String\s+CATEGORY\s*=\s*"((?:[^"\\]|\\.)*)"', text)
    return m.group(1) if m else ""


def parse_custom_capability(text, path):
    """自定义能力构造式注册：@Bean 返回 new XxxCapability(code, name, description..., sideEffect, ...)。

    构造参数约定（无 category 入参）：code、name、description（可多段字符串拼接）、
    sideEffect（READ/WRITE 字面量），其后的 schema(...) 与 handler 里的字符串不参与解析。
    """
    out = []
    for m in CUSTOM_CAP.finditer(text):
        cls = m.group(1)
        tail = text[m.end():m.end() + 2000]
        # 与 parse_simple 一致：只取到 lambda 起始，避免把 schema 选项等后续字符串算进来
        cut = tail.find("(ctx")
        if cut == -1:
            cut = tail.find("->")
        seg = tail[:cut] if cut != -1 else tail
        lits = STR.findall(seg)
        if len(lits) < 4:
            continue
        rw_idx = next((i for i in range(3, len(lits)) if lits[i] in ("READ", "WRITE")), None)
        if rw_idx is None:
            continue
        out.append({
            "code": lits[0],
            "name": lits[1],
            "description": "".join(lits[2:rw_idx]),
            "domain": _custom_domain(text),
            "sideEffect": lits[rw_idx],
            "source": os.path.relpath(path, ROOT).replace("\\", "/"),
            "absPath": path,
            "line": text.count("\n", 0, m.start()) + 1,
            "pos": m.start(),
            "beanMethod": _bean_method(text, m.start()),
            "kind": cls,
        })
    return out


def parse_annotated(text, path):
    out = []
    for m in ANNO.finditer(text):
        body = m.group(1)
        kv = dict(re.findall(r'(\w+)\s*=\s*"((?:[^"\\]|\\.)*)"', body))
        code = kv.get("code") or kv.get("value")
        if not code:
            continue
        out.append({
            "code": code,
            "name": kv.get("name", ""),
            "description": kv.get("description", ""),
            "domain": kv.get("domain", ""),
            "sideEffect": (kv.get("sideEffect") or kv.get("type") or "READ").upper(),
            "source": os.path.relpath(path, ROOT).replace("\\", "/"),
            "absPath": path,
            "line": text.count("\n", 0, m.start()) + 1,
            "pos": m.start(),
            # 注册器用 "aiCapabilityAnnotation_" + code 作为 bean 定义名；
            # 同名已存在时它直接 return，重复的 @AiCapability 会被静默丢弃（不报错）
            "beanMethod": "aiCapabilityAnnotation_" + code,
            "methodName": _method_ahead(text, m.end()),
            "kind": "AiCapability",
        })
    return out


def collect():
    """扫描全仓，返回能力注册列表（每项含 pos / absPath / beanMethod）。"""
    caps = []
    scanned = 0
    for base, _dirs, files in os.walk(CAP_DIR):
        for fn in files:
            if not fn.endswith(".java"):
                continue
            p = os.path.join(base, fn)
            with io.open(p, "r", encoding="utf-8", errors="replace") as f:
                text = f.read()
            scanned += 1
            caps.extend(parse_simple(text, p))
            caps.extend(parse_annotated(text, p))
            caps.extend(parse_class_handlers(text, p))
            caps.extend(parse_custom_capability(text, p))

    # 其它模块也可能注册能力：@AiCapability 注解、implements WaCapabilityHandler 的类、
    # 以及 @Bean 返回 new XxxCapability(...) 的自定义实现类（如 audit 模块），补扫一次全仓
    for base, dirs, files in os.walk(ROOT):
        dirs[:] = [d for d in dirs if d not in SKIP_DIRS]
        if CAP_DIR in base:
            continue
        for fn in files:
            if not fn.endswith(".java"):
                continue
            p = os.path.join(base, fn)
            # 只扫描运行时源码：测试源码里构造的 new XxxCapability(...) / 实现类不是运行时注册，
            # 混入会污染能力清单并制造假重复码（如 "000000"）。
            if os.sep + "src" + os.sep + "test" + os.sep in p:
                continue
            try:
                with io.open(p, "r", encoding="utf-8", errors="replace") as f:
                    text = f.read()
            except OSError:
                continue
            if ("@AiCapability" not in text and "implements WaCapabilityHandler" not in text
                    and not CUSTOM_CAP.search(text)):
                continue
            caps.extend(parse_annotated(text, p))
            caps.extend(parse_class_handlers(text, p))
            caps.extend(parse_custom_capability(text, p))

    caps.sort(key=lambda x: (x["code"], x["source"], x["line"]))
    return caps, scanned


def _group_dups(items, key):
    by = {}
    for c in items:
        by.setdefault(c[key], []).append(c)
    return {k: v for k, v in by.items() if k and len(v) > 1}


def build_payload(caps, scanned):
    by_code = {}
    for c in caps:
        by_code.setdefault(c["code"], []).append(c)
    dups = {k: v for k, v in by_code.items() if len(v) > 1}
    bean_dups = _group_dups(caps, "beanMethod")

    def _ref(x):
        return {"source": x["source"], "line": x["line"], "beanMethod": x["beanMethod"]}

    public = [{k: v for k, v in c.items() if k not in ("absPath", "pos")} for c in caps]
    return {
        "generatedBy": "scripts/ai-native/capability_inventory.py",
        "scannedJavaFiles": scanned,
        "totalRegistrations": len(caps),
        "distinctCodes": len(by_code),
        "duplicates": {k: [_ref(x) for x in v] for k, v in dups.items()},
        "duplicateBeanMethods": {k: [_ref(x) for x in v] for k, v in bean_dups.items()},
        "readCount": sum(1 for c in caps if c["sideEffect"] == "READ"),
        "writeCount": sum(1 for c in caps if c["sideEffect"] == "WRITE"),
        "capabilities": public,
    }


def main():
    caps, scanned = collect()
    payload = build_payload(caps, scanned)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        json.dump(payload, f, ensure_ascii=False, indent=2)

    print("[capability-inventory] files=%d registrations=%d distinct=%d read=%d write=%d"
          % (scanned, len(caps), payload["distinctCodes"], payload["readCount"], payload["writeCount"]))
    dups = payload["duplicates"]
    if dups:
        print("[capability-inventory] DUPLICATE CODES: %d" % len(dups))
        for k, v in sorted(dups.items()):
            print("  %s -> %s" % (k, ", ".join("%s:%d(bean=%s)" % (x["source"], x["line"], x["beanMethod"]) for x in v)))
    else:
        print("[capability-inventory] no duplicate codes")
    bd = payload["duplicateBeanMethods"]
    if bd:
        print("[capability-inventory] DUPLICATE BEAN METHODS: %d" % len(bd))
        for k, v in sorted(bd.items()):
            print("  %s -> %s" % (k, ", ".join("%s:%d" % (x["source"], x["line"]) for x in v)))
    print("[capability-inventory] written %s" % os.path.relpath(OUT, ROOT))
    return 0


if __name__ == "__main__":
    sys.exit(main())
