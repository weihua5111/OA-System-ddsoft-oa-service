#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""动作绑定静态检查（AI 原生 4.0 §15.2，E-BINDING / W2-W7 工具）。

只针对流程域 4 个 FeatureRecord（D3-WORKFLOW-MODEL / D3-WORKFLOW-INSTANCE /
D3-WF-AI-ORCH / WORKFLOW-RUNTIME，可用 --feature 覆盖）声明的动作，以及流程命名空间
（动作名以 workflow. 开头或匹配 ^d3010\\d\\.）的处理器声明与 Action Manifest。

检查项：
  1. spec/actions/<action>.json 存在，且 manifest.action == action；
  2. 该动作在 main 源码 handlers 目录中恰有 1 处 WaCapabilityHandler 绑定声明
     （new SimpleCapability("...") 或 String code() { return "..."; }）；
     同一 code 在 main 源码中声明 >1 处（含同文件多次）视为重复绑定；
  3. handler sideEffect 与 manifest capability_type 一致性：
     QUERY -> READ，COMMAND -> WRITE，DRAFT -> WRITE。
     依据：WaCapabilityHandler#sideEffect() 约定取值为 READ/WRITE/DANGEROUS；
     ActionGatewayActionService 以「非 QUERY 即写动作」区分读写（DRAFT 属写侧）。
     若 sideEffect 无法静态解析（或 capability_type 无映射约定），sideEffectMatch=null 并写 detail，
     不强行判错；
  4. 孤儿绑定：流程命名空间 handler 声明未出现在任何流程 FeatureRecord.actions 中；
  5. 孤儿 Manifest：spec/actions 中名为 workflow.* 或匹配 ^d3010\\d\\. 的 manifest
     未被任何流程 FeatureRecord.actions 引用。

输出：每个选中 feature 写 evidence/<tasks[0]>/e_binding.json（status 为小写 "passed"/"failed"）。
退出码：0 = 全部 feature passed；1 = 存在失败或配置/文件错误。
"""
from __future__ import annotations

import argparse
import re
import sys
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

from common import dump_json, load_json  # noqa: E402

DEFAULT_FEATURES = [
    "D3-WORKFLOW-MODEL",
    "D3-WORKFLOW-INSTANCE",
    "D3-WF-AI-ORCH",
    "WORKFLOW-RUNTIME",
]
REGISTRY_REL = "spec/features/registry.json"
ACTIONS_DIR_REL = "spec/actions"
HANDLERS_DIR_REL = (
    "flowengine-workai-infrastructure/src/main/java/org/flowengine/workai/"
    "infrastructure/capability/handlers"
)

SIMPLE_CAP_RE = re.compile(r'new\s+SimpleCapability\s*\(\s*"((?:[^"\\]|\\.)*)"')
CODE_METHOD_RE = re.compile(
    r'String\s+code\s*\(\s*\)\s*\{\s*return\s+"((?:[^"\\]|\\.)*)"\s*;'
)
SIDE_EFFECT_METHOD_RE = re.compile(
    r'String\s+sideEffect\s*\(\s*\)\s*\{\s*return\s+"((?:[^"\\]|\\.)*)"\s*;'
)
CONSTANT_RE = re.compile(
    r'(?:static\s+final|final\s+static)\s+String\s+(\w+)\s*=\s*"((?:[^"\\]|\\.)*)"\s*;'
)
FLOW_NAMESPACE_RE = re.compile(r"^(?:workflow\.|d3010\d\.)")
CLASS_RE = re.compile(r"\b(?:class|record)\s+\w+")

# 仓库真实约定：manifest capability_type -> WaCapabilityHandler sideEffect。
CAPABILITY_TYPE_TO_SIDE_EFFECT = {
    "QUERY": "READ",
    "COMMAND": "WRITE",
    "DRAFT": "WRITE",
}

_SIMPLE_ESCAPES = {
    "n": "\n",
    "t": "\t",
    "r": "\r",
    "b": "\b",
    "f": "\f",
    '"': '"',
    "'": "'",
    "\\": "\\",
}


def decode_java_literal(raw: str) -> str:
    out: list[str] = []
    i = 0
    n = len(raw)
    while i < n:
        ch = raw[i]
        if ch == "\\" and i + 1 < n:
            nxt = raw[i + 1]
            if nxt == "u" and i + 5 < n:
                try:
                    out.append(chr(int(raw[i + 2:i + 6], 16)))
                    i += 6
                    continue
                except ValueError:
                    pass
            out.append(_SIMPLE_ESCAPES.get(nxt, nxt))
            i += 2
            continue
        out.append(ch)
        i += 1
    return "".join(out)


def strip_java_comments(text: str) -> str:
    """把 // 与 /* */ 注释替换为空格（保留换行与字符位置），字符串/字符字面量原样保留。"""
    out: list[str] = []
    i = 0
    n = len(text)
    state = "normal"
    while i < n:
        ch = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if state == "normal":
            if ch == "/" and nxt == "/":
                out.append("  ")
                i += 2
                state = "line"
            elif ch == "/" and nxt == "*":
                out.append("  ")
                i += 2
                state = "block"
            elif ch == '"':
                out.append(ch)
                i += 1
                state = "string"
            elif ch == "'":
                out.append(ch)
                i += 1
                state = "char"
            else:
                out.append(ch)
                i += 1
        elif state == "line":
            if ch == "\n":
                out.append("\n")
                state = "normal"
            else:
                out.append(" ")
            i += 1
        elif state == "block":
            if ch == "*" and nxt == "/":
                out.append("  ")
                i += 2
                state = "normal"
            else:
                out.append("\n" if ch == "\n" else " ")
                i += 1
        elif state == "string":
            out.append(ch)
            i += 1
            if ch == "\\" and i < n:
                out.append(text[i])
                i += 1
            elif ch == '"':
                state = "normal"
        else:  # char
            out.append(ch)
            i += 1
            if ch == "\\" and i < n:
                out.append(text[i])
                i += 1
            elif ch == "'":
                state = "normal"
    return "".join(out)


def extract_call_args(text: str, open_paren_index: int) -> list[str] | None:
    """从 '(' 起按顶层逗号切分构造调用参数，正确处理字符串与嵌套括号。"""
    if open_paren_index < 0 or open_paren_index >= len(text) or text[open_paren_index] != "(":
        return None
    args: list[str] = []
    depth = 0
    in_string = False
    in_char = False
    start = open_paren_index + 1
    i = open_paren_index + 1
    n = len(text)
    while i < n:
        ch = text[i]
        if in_string:
            if ch == "\\":
                i += 2
                continue
            if ch == '"':
                in_string = False
            i += 1
            continue
        if in_char:
            if ch == "\\":
                i += 2
                continue
            if ch == "'":
                in_char = False
            i += 1
            continue
        if ch == '"':
            in_string = True
            i += 1
            continue
        if ch == "'":
            in_char = True
            i += 1
            continue
        if ch in "([{":
            depth += 1
            i += 1
            continue
        if ch in ")]}":
            if depth == 0:
                if ch != ")":
                    return None
                args.append(text[start:i])
                return args
            depth -= 1
            i += 1
            continue
        if ch == "," and depth == 0:
            args.append(text[start:i])
            start = i + 1
            i += 1
            continue
        i += 1
    return None


def resolve_string_expr(expr: str, constants: dict[str, str]) -> str | None:
    """解析 Java 字符串常量表达式（字面量、字面量 +、已知同文件 static final 常量）。"""
    s = expr.strip()
    if not s:
        return None
    if re.fullmatch(r"[A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*", s):
        return constants.get(s)
    parts: list[str] = []
    i = 0
    n = len(s)
    while i < n:
        while i < n and s[i].isspace():
            i += 1
        if i >= n:
            break
        if s[i] != '"':
            return None
        j = i + 1
        buf: list[str] = []
        closed = False
        while j < n:
            ch = s[j]
            if ch == "\\" and j + 1 < n:
                buf.append(s[j:j + 2])
                j += 2
                continue
            if ch == '"':
                closed = True
                j += 1
                break
            buf.append(ch)
            j += 1
        if not closed:
            return None
        parts.append(decode_java_literal("".join(buf)))
        i = j
        while i < n and s[i].isspace():
            i += 1
        if i < n:
            if s[i] != "+":
                return None
            i += 1
    return "".join(parts) if parts else None


def is_flow_namespace(action: str) -> bool:
    return bool(FLOW_NAMESPACE_RE.match(action or ""))


def class_span(text: str, pos: int) -> tuple[int, int]:
    span_start = 0
    span_end = len(text)
    for match in CLASS_RE.finditer(text):
        if match.start() <= pos:
            span_start = match.start()
        else:
            span_end = match.start()
            break
    return span_start, span_end


def scan_handlers() -> tuple[dict[str, list[dict]], list[str]]:
    """扫描 main 源码 handlers 目录，返回 code -> 声明列表 与扫描错误。"""
    bindings: dict[str, list[dict]] = {}
    errors: list[str] = []
    handlers_dir = ROOT / HANDLERS_DIR_REL
    if not handlers_dir.is_dir():
        return bindings, [f"handlers 目录不存在：{HANDLERS_DIR_REL}"]
    java_files = sorted(handlers_dir.rglob("*.java"))
    if not java_files:
        return bindings, [f"handlers 目录下未找到任何 *.java：{HANDLERS_DIR_REL}"]

    for path in java_files:
        rel_file = path.relative_to(ROOT).as_posix()
        try:
            raw_text = path.read_text(encoding="utf-8", errors="replace")
        except OSError as exc:
            errors.append(f"无法读取 handler 源文件 {rel_file}: {exc}")
            continue
        text = strip_java_comments(raw_text)
        constants = {
            m.group(1): decode_java_literal(m.group(2)) for m in CONSTANT_RE.finditer(text)
        }

        # 正则 1：new SimpleCapability("<code>", ...)，第 5 参为 sideEffect
        for match in SIMPLE_CAP_RE.finditer(text):
            code = decode_java_literal(match.group(1))
            line = text.count("\n", 0, match.start()) + 1
            side_effect: str | None = None
            detail: str | None = None
            open_paren = text.find("(", match.start())
            args = extract_call_args(text, open_paren) if open_paren != -1 else None
            if args is None or len(args) < 5:
                detail = "无法解析 SimpleCapability 构造参数（第 5 参 sideEffect）"
            else:
                resolved = resolve_string_expr(args[4], constants)
                if resolved is None:
                    detail = (
                        "第 5 参 sideEffect 非字符串字面量/已知常量，无法静态解析："
                        + args[4].strip()[:80]
                    )
                else:
                    side_effect = resolved.strip().upper()
            bindings.setdefault(code, []).append({
                "code": code,
                "file": rel_file,
                "line": line,
                "kind": "SimpleCapability",
                "sideEffect": side_effect,
                "detail": detail,
            })

        # 正则 2：String code() { return "<code>"; }，sideEffect 取所在类的 sideEffect() 字面量
        for match in CODE_METHOD_RE.finditer(text):
            code = decode_java_literal(match.group(1))
            line = text.count("\n", 0, match.start()) + 1
            side_effect = None
            detail = None
            span_start, span_end = class_span(text, match.start())
            se_match = SIDE_EFFECT_METHOD_RE.search(text, span_start, span_end)
            if se_match is None:
                detail = "未能从同类的 sideEffect() 方法解析字面量"
            else:
                side_effect = decode_java_literal(se_match.group(1)).strip().upper()
            bindings.setdefault(code, []).append({
                "code": code,
                "file": rel_file,
                "line": line,
                "kind": "code()",
                "sideEffect": side_effect,
                "detail": detail,
            })

    return bindings, errors


def load_feature_records() -> tuple[dict[str, dict], list[str]]:
    registry_path = ROOT / REGISTRY_REL
    if not registry_path.is_file():
        return {}, [f"registry 不存在：{REGISTRY_REL}"]
    try:
        data = load_json(registry_path)
    except Exception as exc:  # noqa: BLE001 - 坏 JSON 要转成错误而不是抛栈
        return {}, [f"registry 解析失败 {REGISTRY_REL}: {exc}"]
    if isinstance(data, list):
        items = data
    elif isinstance(data, dict):
        items = data.get("features") or data.get("records") or []
    else:
        items = []
    if not isinstance(items, list):
        return {}, [f"registry 结构无法识别（期望 feature 列表）：{REGISTRY_REL}"]
    records: dict[str, dict] = {}
    for item in items:
        if isinstance(item, dict) and isinstance(item.get("feature_id"), str):
            records[item["feature_id"]] = item
    return records, []


def check_action(action: str, bindings: dict[str, list[dict]]) -> tuple[dict, list[str]]:
    errors: list[str] = []
    manifest_rel = f"{ACTIONS_DIR_REL}/{action}.json"
    manifest_abs = ROOT / manifest_rel
    manifest_ok = False
    capability_type: str | None = None

    if not manifest_abs.is_file():
        errors.append(f"{action}: 缺少 Action Manifest {manifest_rel}")
    else:
        try:
            manifest = load_json(manifest_abs)
        except Exception as exc:  # noqa: BLE001
            errors.append(f"{action}: Manifest 解析失败 {manifest_rel}: {exc}")
            manifest = None
        if manifest is not None and not isinstance(manifest, dict):
            errors.append(f"{action}: Manifest 不是 JSON 对象 {manifest_rel}")
        elif isinstance(manifest, dict):
            raw_cap = manifest.get("capability_type")
            capability_type = raw_cap if isinstance(raw_cap, str) else None
            if manifest.get("action") != action:
                errors.append(
                    f"{action}: Manifest action 字段不一致（{manifest.get('action')!r} != {action!r}）"
                )
            else:
                manifest_ok = True

    entries = bindings.get(action, [])
    handler_count = len(entries)
    if handler_count == 0:
        errors.append(f"{action}: main 源码中未找到 WaCapabilityHandler 绑定声明")
    elif handler_count > 1:
        where = ", ".join(f"{e['file']}:{e['line']}({e['kind']})" for e in entries)
        errors.append(f"{action}: 重复绑定 {handler_count} 处：{where}")

    side_effect: str | None = None
    handler_file: str | None = None
    binding_kind: str | None = None
    detail: str | None = None
    if handler_count == 1:
        entry = entries[0]
        handler_file = entry["file"]
        binding_kind = entry["kind"]
        side_effect = entry.get("sideEffect")
        detail = entry.get("detail")
    elif handler_count > 1:
        sides = {e.get("sideEffect") for e in entries if e.get("sideEffect")}
        if len(sides) == 1:
            side_effect = next(iter(sides))
        details = [e["detail"] for e in entries if e.get("detail")]
        if details:
            detail = "; ".join(dict.fromkeys(details))

    side_effect_match: bool | None
    cap_key = capability_type.strip().upper() if isinstance(capability_type, str) else None
    expected = CAPABILITY_TYPE_TO_SIDE_EFFECT.get(cap_key) if cap_key else None
    if cap_key is None:
        side_effect_match = None
        detail = _join_detail(detail, "manifest 缺少 capability_type，未做侧效对照")
    elif expected is None:
        side_effect_match = None
        detail = _join_detail(
            detail,
            f"capability_type={capability_type!r} 无 sideEffect 映射约定，未做侧效对照",
        )
    elif side_effect is None:
        side_effect_match = None
        detail = _join_detail(detail, "handler sideEffect 未解析，未做侧效对照")
    else:
        side_effect_match = side_effect.strip().upper() == expected
        if not side_effect_match:
            errors.append(
                f"{action}: sideEffect 与 capability_type 不一致"
                f"（handler={side_effect} / manifest capability_type={capability_type}，期望 {expected}）"
            )

    item: dict = {
        "action": action,
        "manifest": manifest_rel,
        "manifestOk": manifest_ok,
        "handlerCount": handler_count,
        "handlerFile": handler_file,
        "bindingKind": binding_kind,
        "sideEffect": side_effect,
        "capabilityType": capability_type,
        "sideEffectMatch": side_effect_match,
    }
    if detail:
        item["detail"] = detail
    return item, errors


def _join_detail(existing: str | None, extra: str) -> str:
    return f"{existing}; {extra}" if existing else extra


def main() -> int:
    parser = argparse.ArgumentParser(description="动作绑定静态检查（E-BINDING）")
    parser.add_argument(
        "--feature",
        action="append",
        default=None,
        help="只检查指定 feature_id（可重复）；默认检查 4 个流程 FeatureRecord",
    )
    args = parser.parse_args()

    selected = list(dict.fromkeys(args.feature)) if args.feature else list(DEFAULT_FEATURES)
    if not selected:
        print("[binding] ERROR 未指定任何 feature")
        return 1

    records, registry_errors = load_feature_records()
    if registry_errors:
        for err in registry_errors:
            print(f"[binding] ERROR {err}")
        return 1

    bindings, scan_errors = scan_handlers()

    # 孤儿判定范围：全部流程域 FeatureRecord（默认 4 个 + 本次选中的）声明的动作。
    scope_features = list(dict.fromkeys([*DEFAULT_FEATURES, *selected]))
    referenced_actions: set[str] = set()
    for fid in scope_features:
        record = records.get(fid)
        if isinstance(record, dict):
            for act in record.get("actions") or []:
                if isinstance(act, str):
                    referenced_actions.add(act)

    # 孤儿绑定：流程命名空间 handler 声明未出现在任何流程 FeatureRecord.actions 中。
    orphans: list[dict] = []
    for code in sorted(bindings):
        if not is_flow_namespace(code):
            continue
        if code in referenced_actions:
            continue
        for entry in bindings[code]:
            orphans.append({
                "action": code,
                "file": entry["file"],
                "line": entry["line"],
                "kind": entry["kind"],
            })

    # 孤儿 Manifest：spec/actions 中流程命名空间 manifest 未被任何流程 FeatureRecord.actions 引用。
    orphan_manifests: list[str] = []
    actions_dir = ROOT / ACTIONS_DIR_REL
    if not actions_dir.is_dir():
        scan_errors.append(f"actions 目录不存在：{ACTIONS_DIR_REL}")
    else:
        for path in sorted(actions_dir.glob("*.json")):
            if is_flow_namespace(path.stem) and path.stem not in referenced_actions:
                orphan_manifests.append(path.relative_to(ROOT).as_posix())

    generated_at = datetime.now().astimezone().isoformat(timespec="seconds")
    all_passed = True

    for fid in selected:
        record = records.get(fid)
        feature_errors: list[str] = list(scan_errors)
        actions: list[str] = []
        task = fid
        if record is None:
            all_passed = False
            msg = f"FeatureRecord 不存在：{fid}（{REGISTRY_REL}）"
            print(f"[binding:{fid}] FAIL actions=0 bound=0 orphans={len(orphans)}")
            print(f"  - {msg}")
            continue

        tasks = record.get("tasks") or []
        if isinstance(tasks, list) and tasks and isinstance(tasks[0], str):
            task = tasks[0]
        else:
            feature_errors.append(f"{fid}: Registry 缺少 tasks[0]，无法定位 evidence 任务号")
        raw_actions = record.get("actions") or []
        actions = [a for a in raw_actions if isinstance(a, str)]
        if not raw_actions:
            feature_errors.append(f"{fid}: FeatureRecord 未声明 actions")
        elif len(actions) != len(raw_actions):
            feature_errors.append(f"{fid}: actions 中存在非字符串条目")

        action_items: list[dict] = []
        duplicate_handlers: list[dict] = []
        for action in actions:
            item, action_errors = check_action(action, bindings)
            action_items.append(item)
            feature_errors.extend(action_errors)
            if item["handlerCount"] > 1:
                duplicate_handlers.append({
                    "action": action,
                    "handlers": [
                        {"file": e["file"], "line": e["line"], "kind": e["kind"]}
                        for e in bindings.get(action, [])
                    ],
                })

        for orphan in orphans:
            feature_errors.append(
                f"孤儿绑定：{orphan['action']} 声明于 {orphan['file']}:{orphan['line']}"
                f"（{orphan['kind']}）但未在任何流程 FeatureRecord.actions 中"
            )
        for manifest_rel in orphan_manifests:
            feature_errors.append(
                f"孤儿 Manifest：{manifest_rel} 未被任何流程 FeatureRecord.actions 引用"
            )

        bound = sum(
            1 for item in action_items if item["manifestOk"] and item["handlerCount"] == 1
        )
        passed = (
            not feature_errors
            and not orphans
            and not orphan_manifests
            and not duplicate_handlers
        )
        status = "passed" if passed else "failed"
        if not passed:
            all_passed = False

        evidence = {
            "task": task,
            "featureId": fid,
            "check": "E-BINDING",
            "status": status,
            "executionKind": "static binding check: spec manifest vs WaCapabilityHandler declarations",
            "generatedAt": generated_at,
            "actions": action_items,
            "orphans": orphans,
            "orphanManifests": orphan_manifests,
            "duplicateHandlers": duplicate_handlers,
            "errors": feature_errors,
            "method": (
                "scripts/ai-native/action_binding_check.py 静态扫描 manifest 与 main 源码中的 "
                "WaCapabilityHandler 声明（未执行运行时调用）"
            ),
            "counts": {
                "actions": len(actions),
                "bound": bound,
                "orphans": len(orphans),
                "duplicates": len(duplicate_handlers),
            },
        }
        evidence_path = ROOT / "evidence" / task / "e_binding.json"
        try:
            dump_json(evidence_path, evidence)
        except OSError as exc:
            all_passed = False
            print(f"[binding:{task}] FAIL actions={len(actions)} bound={bound} orphans={len(orphans)}")
            print(f"  - 写入证据失败 {evidence_path}: {exc}")
            continue

        print(
            f"[binding:{task}] {'PASS' if passed else 'FAIL'} "
            f"actions={len(actions)} bound={bound} orphans={len(orphans)}"
        )
        if not passed:
            for err in feature_errors:
                print(f"  - {err}")

    return 0 if all_passed else 1


if __name__ == "__main__":
    raise SystemExit(main())
