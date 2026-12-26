#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""校验「任务声明的证据类型」与「实际证据等级」是否匹配（v5.2 W0-02）。

规则来源：v5.2 B.5 / 9.2 / B.11 W0-02
  - 声明为 E2E / 评测 / 压测 / 真机验收的任务，不接受 E-C（编译 + 自述）证据。
  - E-B（静态核对，未真实执行）按更严口径记 WARN（不触发非 0 退出码，避免超出当前规则）。
  - baseline 降级产物（GS-02 的 E-EVAL / E-PERF）记 WARN，不构成真达标，不得用于 F-04/F-06/F-07。

输入（全部只读，不连接数据库、不修改业务文件）：
  - spec/tasks/completed.json                已登记完成任务清单
  - evidence/<task>/summary.json             task / status / checks / evidenceGrade / method / baseline
  - evidence/<task>/e_*.json                 产物维度（e_e2e / e_eval / e_perf 等）
  - spec/tasks/declared-evidence.json        任务卡验收声明快照（优先，已被 git 跟踪）
  - doc/**/*v5.2*.md                         任务卡验收声明（仅当快照不存在时回退解析）

声明来源：
  - 优先 spec/tasks/declared-evidence.json；仅当该文件不存在时回退解析 v5.2 文档。
  - 两种来源都拿不到声明时默认判为失败（退出码 1），避免「没有声明就当没有违规」的静默空转；
    仅本地临时排查可用 --allow-missing-declarations 放行。

输出：
  - 终端表格（含 declarationSource）
  - evidence/W0-GATE/claim-check.json（只新增这一个文件，不改 summary.json / mapping-draft.json）

退出码：
  0 = 全部通过（无违规）；1 = 存在违规；--report-only 时恒 0（除非缺少声明硬失败）。

用法：
  py scripts/ai-native/evidence_claim_check.py
  py scripts/ai-native/evidence_claim_check.py --report-only
  py scripts/ai-native/evidence_claim_check.py --report-only --allow-missing-declarations
"""
from __future__ import annotations

import argparse
import datetime
import io
import json
import os
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
OUT_DIR = EVIDENCE / "W0-GATE"
OUT_FILE = OUT_DIR / "claim-check.json"
COMPLETED = ROOT / "spec" / "tasks" / "completed.json"
DECLARED_SNAPSHOT = ROOT / "spec" / "tasks" / "declared-evidence.json"

SKIP_DIRS = {"templates", "W0-GATE"}
VALID_GRADES = ("E-A", "E-B", "E-C")

# 需要“真跑”支撑的声明维度
TRUE_RUN_DIMS = ("E2E", "EVAL", "PERF", "REAL_ACCEPTANCE")
DIM_LABEL = {
    "E2E": "E2E",
    "EVAL": "评测",
    "PERF": "压测",
    "REAL_ACCEPTANCE": "真机验收",
}

CARD_RE = re.compile(r"^- \[([ xX])\] \*\*([A-Za-z0-9][A-Za-z0-9-]*)\b(.*)$")
ACCEPT_RE = re.compile(r"验收[：:]")

TASK_CARD_PATTERNS = {
    "E2E": re.compile(r"E-E2E|\bE2E\b|端到端", re.IGNORECASE),
    "EVAL": re.compile(r"E-EVAL|评测|Golden\s*Set|golden-eval", re.IGNORECASE),
    "PERF": re.compile(r"E-PERF|压测|并发", re.IGNORECASE),
    "REAL_ACCEPTANCE": re.compile(r"真机|真实模型|real[- ]model", re.IGNORECASE),
}
SUMMARY_PATTERNS = {
    "E2E": re.compile(r"E-E2E|\bE2E\b|端到端", re.IGNORECASE),
    "EVAL": re.compile(r"E-EVAL|golden[- ]eval|Golden\s*Set|评测", re.IGNORECASE),
    "PERF": re.compile(r"E-PERF|压测|并发|\bconcurrent\b", re.IGNORECASE),
    "REAL_ACCEPTANCE": re.compile(r"真机|真实模型|real[- ]model", re.IGNORECASE),
}


def load_json(path: Path):
    with io.open(str(path), "r", encoding="utf-8-sig") as f:
        return json.load(f)


def find_v52_doc() -> Path | None:
    doc_root = ROOT / "doc"
    if not doc_root.exists():
        return None
    hits = sorted(doc_root.rglob("*v5.2*.md"))
    return hits[0] if hits else None


def parse_task_cards(doc: Path | None) -> dict:
    """解析 v5.2 任务卡验收声明：task -> {"declared": set, "checked": bool}。"""

    if doc is None or not doc.exists():
        return {}
    text = io.open(str(doc), "r", encoding="utf-8", errors="replace").read()
    cards = {}
    cur = None
    buf = []

    def flush():
        if cur is None:
            return
        task, checked, block = cur
        m = ACCEPT_RE.search(block)
        if not m:
            return
        rest = block[m.end():]
        for stop in ("完成记录", "\n---"):
            idx = rest.find(stop)
            if idx >= 0:
                rest = rest[:idx]
        dims = {d for d, pat in TASK_CARD_PATTERNS.items() if pat.search(rest)}
        cards[task] = {"declared": dims, "checked": checked}

    for line in text.splitlines():
        if line.startswith("#") or line.startswith("---"):
            flush()
            cur = None
            buf = []
            continue
        m = CARD_RE.match(line)
        if m:
            flush()
            checked = m.group(1).lower() == "x"
            cur = (m.group(2), checked, line + "\n")
            buf = [line]
            continue
        if cur is not None:
            buf.append(line)
            # 任务卡通常 2~4 行，空行结束（验收行后紧跟空行/下一条）
            cur = (cur[0], cur[1], "\n".join(buf))
            if line.strip() == "" and len(buf) > 1:
                flush()
                cur = None
                buf = []
    flush()
    return cards


def load_declarations() -> tuple[dict, str | None, str | None]:
    """加载任务卡验收声明。

    优先读 git 跟踪的机器可读快照 spec/tasks/declared-evidence.json；
    仅当该文件不存在时才回退解析 doc/**/*v5.2*.md。
    返回 (cards, source, error)：source 为本次实际使用来源，error 非空表示拿不到声明。
    """
    if DECLARED_SNAPSHOT.exists():
        try:
            data = load_json(DECLARED_SNAPSHOT)
        except (ValueError, OSError) as exc:
            return {}, "spec/tasks/declared-evidence.json", (
                "快照 spec/tasks/declared-evidence.json 解析失败：%s" % exc)
        raw_tasks = data.get("tasks") if isinstance(data, dict) else None
        if not isinstance(raw_tasks, dict) or not raw_tasks:
            return {}, "spec/tasks/declared-evidence.json", (
                "快照 spec/tasks/declared-evidence.json 缺少非空 tasks 映射")
        cards = {}
        for task, entry in raw_tasks.items():
            if not isinstance(entry, dict):
                continue
            cards[str(task)] = {
                "declared": set(entry.get("declared") or []),
                "checked": bool(entry.get("checked")),
            }
        if not cards:
            return {}, "spec/tasks/declared-evidence.json", (
                "快照 spec/tasks/declared-evidence.json 未解析出任何任务声明")
        return cards, "spec/tasks/declared-evidence.json", None

    doc = find_v52_doc()
    if doc is None or not doc.exists():
        return {}, None, (
            "快照 spec/tasks/declared-evidence.json 不存在，且未找到 doc/**/*v5.2*.md 任务卡文档")
    cards = parse_task_cards(doc)
    if not cards:
        return {}, None, (
            "快照 spec/tasks/declared-evidence.json 不存在，且从 %s 未解析出任何任务卡声明"
            % os.path.relpath(str(doc), str(ROOT)).replace("\\", "/"))
    source = os.path.relpath(str(doc), str(ROOT)).replace("\\", "/")
    return cards, source, None


def artifact_dims(task_dir: Path) -> dict:
    """从 evidence/<task>/ 的文件名判断证据产物维度。"""
    found: dict[str, list[str]] = {}
    if not task_dir.exists():
        return found
    for p in sorted(task_dir.rglob("*")):
        if not p.is_file():
            continue
        name = p.name.lower()
        if name == "summary.json":
            continue
        rel = str(p.relative_to(EVIDENCE)).replace("\\", "/")
        if "e_e2e" in name or "classic_page_e2e" in name or name.endswith("_e2e.json"):
            found.setdefault("E2E", []).append(rel)
        if "e_eval" in name or "eval_report" in name:
            found.setdefault("EVAL", []).append(rel)
        if "e_perf" in name or "perf_report" in name:
            found.setdefault("PERF", []).append(rel)
    return found


def summary_dims(checks, task_field: str) -> dict:
    found: dict[str, list[str]] = {}
    for chk in checks or []:
        if not isinstance(chk, dict):
            continue
        blob = "%s %s" % (chk.get("name") or "", chk.get("output") or "")
        for dim, pat in SUMMARY_PATTERNS.items():
            if pat.search(blob):
                found.setdefault(dim, []).append("checks:%s" % (chk.get("name") or "?"))
    return found


def baseline_dims(baseline) -> set:
    dims = set()
    if not baseline:
        return dims
    txt = json.dumps(baseline, ensure_ascii=False).lower()
    if "e_eval" in txt or "e-eval" in txt or "eval" in txt:
        dims.add("EVAL")
    if "e_perf" in txt or "e-perf" in txt or "perf" in txt:
        dims.add("PERF")
    return dims


def label_dims(dims) -> str:
    if not dims:
        return "-"
    return "/".join(DIM_LABEL.get(d, d) for d in sorted(dims))


def check_one(task: str, entry_dir: Path, completed_set: set, cards: dict) -> dict:
    summary_path = entry_dir / "summary.json"
    warnings: list[str] = []
    violations: list[str] = []
    declared_sources: dict[str, list[str]] = {}

    # 1) 任务卡声明
    card = cards.get(task) or {}
    for d in sorted(card.get("declared") or []):
        declared_sources.setdefault(d, []).append("task-card")

    # 2) 产物文件声明
    for d, files in artifact_dims(entry_dir).items():
        for f in files:
            declared_sources.setdefault(d, []).append("artifact:%s" % f)

    if not summary_path.exists():
        if task in completed_set:
            violations.append("completed.json 已登记但缺少 evidence/%s/summary.json" % task)
        else:
            warnings.append("缺少 summary.json")
        return {
            "task": task,
            "dir": "evidence/%s" % entry_dir.name,
            "taskField": None,
            "inCompleted": task in completed_set,
            "status": None,
            "evidenceGrade": None,
            "method": None,
            "declaredTypes": sorted(declared_sources),
            "declaredBy": declared_sources,
            "baselineDims": [],
            "verdict": "FAIL" if violations else "WARN",
            "violations": violations,
            "warnings": warnings,
        }

    try:
        data = load_json(summary_path)
    except (ValueError, OSError) as exc:
        data = None
        violations.append("summary.json 解析失败：%s" % exc)

    if data is None:
        return {
            "task": task,
            "dir": "evidence/%s" % entry_dir.name,
            "taskField": None,
            "inCompleted": task in completed_set,
            "status": None,
            "evidenceGrade": None,
            "method": None,
            "declaredTypes": sorted(declared_sources),
            "declaredBy": declared_sources,
            "baselineDims": [],
            "verdict": "FAIL",
            "violations": violations,
            "warnings": warnings,
        }

    task_field = data.get("task")
    if task_field != task:
        violations.append("summary.task=%r 与目录名 %r 不一致" % (task_field, task))

    grade = data.get("evidenceGrade")
    method = data.get("method")
    status = data.get("status")
    checks = data.get("checks") or []
    baseline = data.get("baseline")

    for d, srcs in summary_dims(checks, task_field or "").items():
        for s in srcs:
            declared_sources.setdefault(d, []).append(s)

    base_dims = baseline_dims(baseline)

    # 3) 基础字段校验（与 G5 互补：这里从声明匹配角度判定）
    if grade not in VALID_GRADES or not method:
        violations.append("缺少/非法 evidenceGrade(%r) 或 method，无法证明声明匹配" % (grade,))
    if status != "passed":
        violations.append("summary.status=%r（非 passed）" % (status,))
    if task not in completed_set:
        warnings.append("evidence 存在但未登记 spec/tasks/completed.json")

    declared_true = sorted(d for d in declared_sources if d in TRUE_RUN_DIMS)

    # 4) 核心规则：声明 E2E/评测/压测/真机验收 不接受 E-C
    if declared_true:
        if grade == "E-C":
            violations.append(
                "声明 %s 但证据等级 E-C（编译+自述），按 v5.2 B.5/9.2 不接受"
                % label_dims(declared_true)
            )
        elif grade == "E-B":
            warnings.append(
                "声明 %s 但证据等级 E-B（静态核对，非真实执行）"
                % label_dims(declared_true)
            )
        elif grade == "E-A":
            hit = [d for d in declared_true if d in base_dims]
            if hit:
                warnings.append(
                    "声明 %s 已标 baseline，不构成真达标，不得用于 F-04/F-06/F-07"
                    % label_dims(hit)
                )
    elif base_dims:
        warnings.append("存在 baseline 降级标注：%s" % label_dims(base_dims))

    if violations:
        verdict = "FAIL"
    elif warnings:
        verdict = "WARN"
    else:
        verdict = "PASS"

    return {
        "task": task,
        "dir": "evidence/%s" % entry_dir.name,
        "taskField": task_field,
        "inCompleted": task in completed_set,
        "status": status,
        "evidenceGrade": grade,
        "method": method,
        "declaredTypes": declared_true,
        "declaredBy": {k: declared_sources[k] for k in sorted(declared_sources)},
        "baselineDims": sorted(base_dims),
        "verdict": verdict,
        "violations": violations,
        "warnings": warnings,
    }


def main() -> int:
    ap = argparse.ArgumentParser(description="校验任务声明的证据类型与实际证据等级是否匹配（W0-02）")
    ap.add_argument("--report-only", action="store_true",
                    help="只出报告，恒退出 0（拿不到任务声明时仍硬失败退出 1）")
    ap.add_argument("--allow-missing-declarations", action="store_true",
                    help="仅供本地临时排查：拿不到任务声明时允许继续（默认硬失败退出 1）")
    args = ap.parse_args()

    completed = []
    if COMPLETED.exists():
        try:
            loaded = load_json(COMPLETED)
            if isinstance(loaded, list):
                completed = [str(x) for x in loaded]
        except (ValueError, OSError):
            completed = []
    completed_set = set(completed)

    evidence_dirs = {}
    if EVIDENCE.exists():
        for d in sorted(EVIDENCE.iterdir()):
            if d.is_dir() and d.name not in SKIP_DIRS:
                evidence_dirs[d.name] = d

    cards, declaration_source, declaration_error = load_declarations()
    if declaration_error and not args.allow_missing_declarations:
        OUT_DIR.mkdir(parents=True, exist_ok=True)
        report = {
            "generatedBy": "scripts/ai-native/evidence_claim_check.py",
            "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
            "mode": "report-only" if args.report_only else "strict",
            "declarationSource": declaration_source,
            "declarationError": declaration_error,
            "counts": {
                "evidenceDirs": len(evidence_dirs),
                "completed": len(completed_set),
                "total": len(set(evidence_dirs) | completed_set),
                "pass": 0, "warn": 0, "fail": 0, "violations": 0,
            },
            "violations": [],
            "tasks": [],
        }
        with io.open(str(OUT_FILE), "w", encoding="utf-8", newline="\n") as f:
            json.dump(report, f, ensure_ascii=False, indent=2)
            f.write("\n")
        print("[claim-check] FAIL: 无法获取任务声明：%s" % declaration_error)
        print("[claim-check] declarationSource=%s" % (declaration_source or "NONE"))
        print("[claim-check] 缺少任务声明默认硬失败（退出码 1）；仅本地临时排查可用 --allow-missing-declarations")
        print("[claim-check] written %s" % os.path.relpath(str(OUT_FILE), str(ROOT)).replace("\\", "/"))
        return 1
    if declaration_error:
        print("[claim-check] WARN: --allow-missing-declarations 生效，%s" % declaration_error)

    tasks = sorted(set(evidence_dirs) | completed_set)
    entries = []
    for t in tasks:
        if t in evidence_dirs:
            entries.append(check_one(t, evidence_dirs[t], completed_set, cards))
        else:
            card_dims = sorted((cards.get(t) or {}).get("declared") or [])
            entries.append({
                "task": t,
                "dir": "evidence/%s" % t,
                "taskField": None,
                "inCompleted": t in completed_set,
                "status": None,
                "evidenceGrade": None,
                "method": None,
                "declaredTypes": card_dims,
                "declaredBy": {d: ["task-card"] for d in card_dims},
                "baselineDims": [],
                "verdict": "FAIL",
                "violations": ["completed.json 已登记但缺少 evidence/%s/summary.json" % t],
                "warnings": [],
            })

    fail_rows = [e for e in entries if e["verdict"] == "FAIL"]
    warn_rows = [e for e in entries if e["verdict"] == "WARN"]
    pass_rows = [e for e in entries if e["verdict"] == "PASS"]

    report = {
        "generatedBy": "scripts/ai-native/evidence_claim_check.py",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "mode": "report-only" if args.report_only else "strict",
        "declarationSource": declaration_source,
        "rule": "声明为 E2E / 评测 / 压测 / 真机验收的任务，不接受 E-C 证据（v5.2 B.5 / 9.2 / B.11 W0-02）",
        "sources": {
            "completed": "spec/tasks/completed.json",
            "summaries": "evidence/*/summary.json",
            "evidenceArtifacts": "evidence/<task>/e_*.json",
            "taskCards": declaration_source,
        },
        "counts": {
            "evidenceDirs": len(evidence_dirs),
            "completed": len(completed_set),
            "total": len(entries),
            "pass": len(pass_rows),
            "warn": len(warn_rows),
            "fail": len(fail_rows),
            "violations": sum(len(e["violations"]) for e in entries),
        },
        "violations": [
            {
                "task": e["task"],
                "evidenceGrade": e["evidenceGrade"],
                "declaredTypes": e["declaredTypes"],
                "reasons": e["violations"],
            }
            for e in fail_rows
        ],
        "tasks": entries,
    }

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with io.open(str(OUT_FILE), "w", encoding="utf-8", newline="\n") as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
        f.write("\n")

    print("[claim-check] evidence=%d completed=%d pass=%d warn=%d fail=%d violations=%d mode=%s"
          % (len(evidence_dirs), len(completed_set), len(pass_rows), len(warn_rows),
             len(fail_rows), report["counts"]["violations"], report["mode"]))
    print("[claim-check] declarationSource=%s" % (declaration_source or "NONE"))
    print("  %-10s %-5s %-16s %-7s %-5s %s"
          % ("TASK", "GRADE", "DECLARED", "DONE", "STATE", "DETAIL"))
    for e in entries:
        detail = "; ".join(e["violations"] + e["warnings"]) or "-"
        print("  %-10s %-5s %-16s %-7s %-5s %s"
              % (e["task"], e["evidenceGrade"] or "-", label_dims(e["declaredTypes"]),
                 "yes" if e["inCompleted"] else "no", e["verdict"], detail))
    print("[claim-check] written %s" % os.path.relpath(str(OUT_FILE), str(ROOT)).replace("\\", "/"))

    if fail_rows and not args.report_only:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
