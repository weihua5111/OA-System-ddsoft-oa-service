#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""只读校验：v5.2 文档任务卡勾选 ⇄ status.json 的 acceptanceMet 差异清单。

W0-03 口径边界：
  - 文档勾选是卡面人工确认口径；status.json 的 acceptanceMet 是可复算的验收口径
    （证据等级 E-A、无 overclaim、evidence_claim_check 判定为 PASS）。
  - 本脚本只读文档与 status.json，只报告差异，不修改任何文档/证据/状态文件。

用法：
  py scripts/ai-native/status_doc_drift.py
  py scripts/ai-native/status_doc_drift.py --json
  py scripts/ai-native/status_doc_drift.py --strict   # 有差异时退出 1
"""
from __future__ import annotations

import argparse
import io
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
STATUS_PATH = ROOT / "spec" / "tasks" / "status.json"
CARD_RE = re.compile(r"^- \[([ xX])\] \*\*([A-Za-z0-9][A-Za-z0-9-]*)\b")


def find_v52_doc() -> Path | None:
    doc_root = ROOT / "doc"
    if not doc_root.exists():
        return None
    hits = sorted(doc_root.rglob("*v5.2*.md"))
    return hits[0] if hits else None


def parse_doc_cards(doc: Path) -> tuple[dict[str, dict], list[dict]]:
    """返回 (task -> {checked, line}, duplicates)。"""
    text = io.open(str(doc), "r", encoding="utf-8", errors="replace").read()
    cards: dict[str, dict] = {}
    duplicates: list[dict] = []
    for line_no, line in enumerate(text.splitlines(), 1):
        m = CARD_RE.match(line)
        if not m:
            continue
        task_id = m.group(2)
        checked = m.group(1).lower() == "x"
        if task_id in cards:
            duplicates.append({
                "task": task_id,
                "line": line_no,
                "firstLine": cards[task_id]["line"],
                "checked": checked,
            })
            continue
        cards[task_id] = {"checked": checked, "line": line_no}
    return cards, duplicates


def load_status() -> dict:
    with io.open(str(STATUS_PATH), "r", encoding="utf-8-sig") as fh:
        data = json.load(fh)
    if not isinstance(data, dict):
        raise ValueError("status.json is not a JSON object")
    return data


def build_report(root: Path = ROOT) -> dict:
    doc = find_v52_doc()
    if doc is None:
        raise FileNotFoundError("未找到 doc/**/*v5.2*.md 文档")
    if not STATUS_PATH.exists():
        raise FileNotFoundError("缺少 spec/tasks/status.json（先运行 status_source.py）")

    cards, duplicates = parse_doc_cards(doc)
    status = load_status()
    tasks = {
        str(t.get("id")): t
        for t in (status.get("tasks") or [])
        if isinstance(t, dict) and t.get("id")
    }

    drift: list[dict] = []
    consistent = 0
    for task_id in sorted(tasks):
        task = tasks[task_id]
        accepted = bool(task.get("acceptanceMet"))
        card = cards.get(task_id)
        if card is None:
            doc_state, doc_line = "absent", None
        else:
            doc_state = "checked" if card["checked"] else "unchecked"
            doc_line = card["line"]

        if accepted and doc_state != "checked":
            kind = f"acceptance_met_but_doc_{doc_state}"
        elif (not accepted) and doc_state == "checked":
            kind = "doc_checked_but_acceptance_not_met"
        else:
            consistent += 1
            continue

        drift.append({
            "task": task_id,
            "kind": kind,
            "docState": doc_state,
            "docLine": doc_line,
            "acceptanceMet": accepted,
            "evidenceGrade": task.get("evidenceGrade"),
            "claimCheckVerdict": task.get("claimCheckVerdict"),
            "evidenceRegistered": task.get("evidenceRegistered"),
            "acceptanceReasons": task.get("acceptanceReasons") or [],
        })

    doc_checked_outside = [
        {"task": task_id, "line": card["line"]}
        for task_id, card in sorted(cards.items())
        if card["checked"] and task_id not in tasks
    ]

    return {
        "generatedBy": "scripts/ai-native/status_doc_drift.py",
        "readOnly": True,
        "doc": str(doc.relative_to(root)).replace("\\", "/"),
        "status": str(STATUS_PATH.relative_to(root)).replace("\\", "/"),
        "summary": {
            "docCards": len(cards),
            "docChecked": sum(1 for c in cards.values() if c["checked"]),
            "docUnchecked": sum(1 for c in cards.values() if not c["checked"]),
            "statusTasks": len(tasks),
            "acceptanceMet": sum(1 for t in tasks.values() if t.get("acceptanceMet")),
            "acceptanceNotMet": sum(1 for t in tasks.values() if not t.get("acceptanceMet")),
            "consistent": consistent,
            "drift": len(drift),
            "docCheckedOutsideStatus": len(doc_checked_outside),
            "duplicateDocCards": len(duplicates),
        },
        "drift": drift,
        "docCheckedOutsideStatus": doc_checked_outside,
        "duplicates": duplicates,
    }


def main() -> int:
    ap = argparse.ArgumentParser(
        description="只读比对 v5.2 文档勾选与 status.json acceptanceMet 差异")
    ap.add_argument("--json", action="store_true", help="输出 JSON 报告到 stdout")
    ap.add_argument("--strict", action="store_true", help="存在差异时退出 1（默认恒 0，只报告）")
    args = ap.parse_args()

    try:
        report = build_report()
    except (FileNotFoundError, ValueError, OSError) as exc:
        print(f"[status-doc-drift] ERROR: {exc}", file=sys.stderr)
        return 1

    s = report["summary"]
    if args.json:
        print(json.dumps(report, ensure_ascii=False, indent=2))
    else:
        print(f"[status-doc-drift] doc={report['doc']} docCards={s['docCards']} "
              f"checked={s['docChecked']} unchecked={s['docUnchecked']}")
        print(f"[status-doc-drift] statusTasks={s['statusTasks']} acceptanceMet={s['acceptanceMet']} "
              f"notMet={s['acceptanceNotMet']} consistent={s['consistent']} "
              f"drift={s['drift']} checkedOutsideStatus={s['docCheckedOutsideStatus']}")
        print("[status-doc-drift] 差异（只报告，不改文档）：")
        for row in report["drift"]:
            reasons = ",".join(row["acceptanceReasons"]) or "-"
            print(f"  - {row['task']}: doc={row['docState']}"
                  f"{'(line %d)' % row['docLine'] if row['docLine'] else ''} "
                  f"acceptanceMet={str(row['acceptanceMet']).lower()} "
                  f"grade={row['evidenceGrade'] or 'unset'} "
                  f"claim={row['claimCheckVerdict']} reasons={reasons} "
                  f"[{row['kind']}]")
        if not report["drift"]:
            print("  (none)")
        if report["docCheckedOutsideStatus"]:
            print("[status-doc-drift] 文档已勾选但不在 status.json 任务集合内：")
            for row in report["docCheckedOutsideStatus"]:
                print(f"  - {row['task']} (line {row['line']})")
        if report["duplicates"]:
            print("[status-doc-drift] 文档内重复任务卡：")
            for row in report["duplicates"]:
                print(f"  - {row['task']} line {row['line']} (first line {row['firstLine']})")

    if args.strict and (report["drift"] or report["docCheckedOutsideStatus"] or report["duplicates"]):
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
