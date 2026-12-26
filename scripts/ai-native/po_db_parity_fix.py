#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""按 spec/reports/po-db-parity.json 的结论修复 PO：

1) jsonb 列对应的 String 字段补 `@TableField(typeHandler = JsonbTypeHandler.class)`；
2) PO 字段映射列名与实表不一致的补显式 `@TableField("真实列名")`；
3) 相关 @TableName 补 `autoResultMap = true`（否则 select 不会应用 typeHandler）。

幂等：已带对应注解的字段不重复插入。修完必须重跑 po_db_parity.py 复核。
"""
from __future__ import annotations

import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REPORT = ROOT / "spec/reports/po-db-parity.json"
IMPORT_TABLEFIELD = "import com.baomidou.mybatisplus.annotation.TableField;"
IMPORT_JSONB = "import org.flowengine.common.mybatis.handler.JsonbTypeHandler;"


def ensure_import(text: str, imp: str) -> str:
    if imp in text:
        return text
    lines = text.splitlines()
    idx = None
    for i, l in enumerate(lines):
        if l.startswith("import "):
            idx = i
    if idx is None:
        # 放在 package 之后
        for i, l in enumerate(lines):
            if l.startswith("package "):
                lines.insert(i + 1, "")
                lines.insert(i + 2, imp)
                return "\n".join(lines) + ("\n" if text.endswith("\n") else "")
        return text
    lines.insert(idx + 1, imp)
    return "\n".join(lines) + ("\n" if text.endswith("\n") else "")


def ensure_auto_result_map(text: str) -> str:
    m = re.search(r'@TableName\(([^)]*)\)', text)
    if not m:
        return text
    args = m.group(1)
    if "autoResultMap" in args:
        return text
    new_args = args.strip()
    if new_args.startswith("value"):
        new_args = new_args + ", autoResultMap = true"
    else:
        new_args = "value = " + new_args + ", autoResultMap = true"
    return text[:m.start(1)] + new_args + text[m.end(1):]


def annotate_field(text: str, field: str, annotation: str) -> tuple[str, bool]:
    """在 `private <type> <field>;` 声明前插入注解；若紧邻已有 @TableField 则合并参数。"""
    decl = re.compile(r'private\s+[\w.<>,\[\]\s]+?\s+' + re.escape(field) + r'\s*;')
    m = decl.search(text)
    if not m:
        return text, False
    inner = annotation[len("@TableField("):-1]
    head = text[:m.start()]
    # 紧邻的 @TableField 注解：注解右括号到声明之间只能是空白
    idx = head.rfind("@TableField(")
    if idx != -1:
        close = head.find(")", idx)
        if close != -1 and head[close + 1:].strip() == "":
            existing = head[idx + len("@TableField("):close].strip()
            if existing == "":
                merged = "@TableField(" + inner + ")"
            elif inner.split("=")[0].strip().strip('"') in existing:
                return text, False
            else:
                merged = "@TableField(" + existing + ", " + inner + ")"
            return head[:idx] + merged + text[m.start():], True
    return head + annotation + " " + text[m.start():], True


def main() -> int:
    report = json.loads(REPORT.read_text(encoding="utf-8"))
    by_file: dict[str, list[dict]] = {}
    for p in report["problems"]:
        if p["kind"] in ("jsonb_no_handler", "missing_column"):
            by_file.setdefault(p["file"], []).append(p)

    changed = []
    for rel, problems in sorted(by_file.items()):
        path = ROOT / rel
        text = path.read_text(encoding="utf-8")
        original = text
        for p in problems:
            if p["kind"] == "jsonb_no_handler":
                text, _ = annotate_field(
                    text, p["field"], "@TableField(typeHandler = JsonbTypeHandler.class)")
            else:
                cands = p.get("candidates") or []
                if not cands:
                    print("[fix] %s.%s 无候选列，跳过（需人工确认）" % (p["table"], p["field"]))
                    continue
                text, _ = annotate_field(text, p["field"], '@TableField("%s")' % cands[0])
        text = ensure_auto_result_map(text)
        text = ensure_import(text, IMPORT_TABLEFIELD)
        text = ensure_import(text, IMPORT_JSONB)
        if text != original:
            path.write_text(text, encoding="utf-8")
            changed.append(rel)
            print("[fix] %s (%d 处)" % (rel, len(problems)))
    print("[fix] changed=%d" % len(changed))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
