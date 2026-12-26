#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""PO 与真实库表结构一致性核对（只读）。

背景：2026-12-25 实测 /agent-os/tasks、/digital-employees、/policy/kernel/conflicts 写操作
全部 500「数据访问异常」，根因是两类：
  1) PO 字段按 MyBatis-Plus 默认驼峰转下划线后与实表列名不一致（如 approvedBy1 -> approved_by1，实表为 approved_by_1）；
  2) 实表 jsonb 列在 PO 中是 String 且未声明 JsonbTypeHandler，写入时 PG 拒绝 character varying。

本脚本扫描指定模块的 PO/实体类，读取真实库列结构，输出三类问题：
  missing_column  —— PO 字段映射出的列在实表不存在
  jsonb_no_handler —— 实表 jsonb 列对应的 PO 字段未声明 JsonbTypeHandler
  unused_column   —— 实表有列但 PO 无对应字段（仅提示，可能是有意忽略）
不修改任何业务文件，不回显任何凭据。
"""
from __future__ import annotations

import json
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
PSQL = os.environ.get("PSQL_BIN", r"D:\Program Files\PostgreSQL\18\bin\psql.exe")
YML = ROOT / "flowengine-server/src/main/resources/application-dev.yml"

TABLE_NAME_RE = re.compile(r'@TableName\(\s*(?:value\s*=\s*)?"([^"]+)"')
FIELD_RE = re.compile(r'^\s*private\s+([\w.<>,\s\[\]]+?)\s+(\w+)\s*;')
TABLE_FIELD_RE = re.compile(r'@TableField\(([^)]*)\)')
TABLE_ID_RE = re.compile(r'@TableId\(([^)]*)\)')
QUOTED_RE = re.compile(r'"([^"]+)"')


def db_config() -> dict:
    text = YML.read_text(encoding="utf-8")
    cfg = {}
    m = re.search(r'jdbc:postgresql://([^:/]+):(\d+)/([^?}"\s]+)', text)
    if m:
        cfg["host"], cfg["port"], cfg["db"] = m.group(1), m.group(2), m.group(3)
    m = re.search(r'SPRING_DATASOURCE_USERNAME:([^}]*)\}', text)
    if m:
        cfg["user"] = m.group(1).strip()
    m = re.search(r'SPRING_DATASOURCE_PASSWORD:([^}]*)\}', text)
    if m:
        cfg["password"] = m.group(1).strip()
    return cfg


def camel_to_underline(name: str) -> str:
    out = []
    for ch in name:
        if ch.isupper():
            out.append("_")
            out.append(ch.lower())
        else:
            out.append(ch)
    return "".join(out)


def strip_comments(text: str) -> str:
    text = re.sub(r"/\*.*?\*/", "", text, flags=re.S)
    text = re.sub(r"//[^\n]*", "", text)
    return text


def parse_po(path: Path) -> dict | None:
    text = strip_comments(path.read_text(encoding="utf-8", errors="replace"))
    m = TABLE_NAME_RE.search(text)
    if not m:
        return None
    table = m.group(1)
    auto_result_map = "autoResultMap" in text.split("public class")[0]
    fields = []
    pending_col = None
    pending_handler = False
    pending_exist = True
    combined = re.compile(
        r'@TableField\(([^)]*)\)|@TableId\(([^)]*)\)|private\s+([\w.<>,\[\]\s]+?)\s+(\w+)\s*;')
    for mm in combined.finditer(text):
        if mm.group(1) is not None:
            args = mm.group(1)
            q = QUOTED_RE.search(args)
            pending_col = q.group(1) if q else None
            pending_handler = "JsonbTypeHandler" in args
            pending_exist = "exist = false" not in args.replace("exist=false", "exist = false")
            continue
        if mm.group(2) is not None:
            q = QUOTED_RE.search(mm.group(2))
            pending_col = q.group(1) if q else None
            pending_handler = False
            pending_exist = True
            continue
        name = mm.group(4)
        if name == "serialVersionUID":
            pending_col, pending_handler, pending_exist = None, False, True
            continue
        if pending_exist:
            fields.append({
                "field": name,
                "column": pending_col or camel_to_underline(name),
                "explicitColumn": pending_col is not None,
                "jsonbHandler": pending_handler,
            })
        pending_col, pending_handler, pending_exist = None, False, True
    return {"table": table, "file": str(path.relative_to(ROOT)).replace("\\", "/"),
            "autoResultMap": auto_result_map, "fields": fields}


def query_columns(cfg: dict, tables: list[str]) -> dict:
    if not tables:
        return {}
    in_list = ",".join("'%s'" % t for t in tables)
    sql = ("select table_name, column_name, data_type from information_schema.columns "
           "where table_schema='public' and table_name in (%s) order by table_name, ordinal_position;" % in_list)
    env = dict(os.environ)
    env["PGPASSWORD"] = cfg.get("password", "")
    p = subprocess.run([PSQL, "-h", cfg["host"], "-p", cfg["port"], "-U", cfg["user"],
                        "-d", cfg["db"], "-t", "-A", "-F", "|", "-c", sql],
                       capture_output=True, text=True, env=env, timeout=180)
    if p.returncode != 0:
        raise SystemExit("psql failed: %s" % p.stderr.strip()[:400])
    out: dict[str, dict[str, str]] = {}
    for line in p.stdout.splitlines():
        if not line.strip():
            continue
        parts = line.split("|")
        if len(parts) != 3:
            continue
        out.setdefault(parts[0], {})[parts[1]] = parts[2]
    return out


def main() -> int:
    module = sys.argv[1] if len(sys.argv) > 1 else "flowengine-modules/flowengine-system"
    base = ROOT / module / "src/main/java"
    pos = []
    for p in base.rglob("*.java"):
        if "/domain/" not in str(p).replace("\\", "/") and "/persistence/" not in str(p).replace("\\", "/"):
            continue
        po = parse_po(p)
        if po:
            pos.append(po)
    cfg = db_config()
    cols = query_columns(cfg, sorted({p["table"] for p in pos}))

    problems = []
    for po in pos:
        table_cols = cols.get(po["table"])
        if table_cols is None:
            problems.append({"kind": "table_missing", "table": po["table"], "file": po["file"]})
            continue
        mapped = set()
        for f in po["fields"]:
            col = f["column"]
            mapped.add(col)
            if col not in table_cols:
                problems.append({"kind": "missing_column", "table": po["table"], "file": po["file"],
                                 "field": f["field"], "expectedColumn": col,
                                 "candidates": [c for c in table_cols if c.replace("_", "") == col.replace("_", "")]})
                continue
            if table_cols[col] == "jsonb" and not f["jsonbHandler"]:
                problems.append({"kind": "jsonb_no_handler", "table": po["table"], "file": po["file"],
                                 "field": f["field"], "column": col})
        for c in table_cols:
            if c not in mapped:
                problems.append({"kind": "unused_column", "table": po["table"], "file": po["file"], "column": c})

    by_kind: dict[str, int] = {}
    for x in problems:
        by_kind[x["kind"]] = by_kind.get(x["kind"], 0) + 1
    report = {"module": module, "poCount": len(pos), "tablesChecked": len(cols),
              "summary": by_kind, "problems": problems}
    out = ROOT / "spec/reports/po-db-parity.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[po-parity] po=%d tables=%d %s" % (len(pos), len(cols), json.dumps(by_kind, ensure_ascii=False)))
    for x in problems:
        if x["kind"] in ("missing_column", "jsonb_no_handler", "table_missing"):
            print("  %-18s %s %s.%s %s" % (x["kind"], x["file"], x.get("table"), x.get("field", ""),
                                            x.get("expectedColumn") or x.get("column") or ""))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
