"""Build / check the single task-status source (v5.2 B.6 #2, P-7 / W0-03).

Inputs (read-only):
  - evidence/<TASK>/summary.json  (task status, evidenceGrade, method, overclaim, verifiedAt)
  - evidence/ directory           (task ids with evidence)
  - spec/features/registry.json   (task -> feature ownership, registry status)
  - spec/tasks/completed.json     (登记口径 completed，只读，本脚本不改其成员)
  - spec/tasks/declared-evidence.json (任务卡验收声明，供 evidence_claim_check 判定)

口径（显式区分，不得混为一谈）：
  - evidenceRegistered：任务在 completed.json 且 evidence/<TASK>/summary.json 存在
    （现状登记口径，G6 依赖它）。
  - acceptanceMet：卡面验收是否达标，判据可复算：
      1) summary.evidenceGrade == "E-A"（缺等级/方法如实标 unset）；
      2) summary.json 无 overclaim；
      3) evidence_claim_check.check_one 对该卡判定不是 WARN/FAIL（即 PASS）。
    E-B / E-C / 带 overclaim / claim-check WARN 的卡一律不算达标。

Output (written only when not --check):
  - spec/tasks/status.json

Usage:
  py scripts/ai-native/status_source.py
  py scripts/ai-native/status_source.py --check
  py scripts/ai-native/status_source.py --output spec/tasks/status.json
"""
from __future__ import annotations

import argparse
import json
import sys
from datetime import datetime
from pathlib import Path
from typing import Any

from common import dump_json, repo_root
import evidence_claim_check as ecc


STATUS_PATH = "spec/tasks/status.json"
REGISTRY_PATH = "spec/features/registry.json"
COMPLETED_PATH = "spec/tasks/completed.json"
EVIDENCE_DIR = "evidence"
IGNORED_EVIDENCE_DIRS = {"templates", "W0-GATE"}
VALID_GRADES = ("E-A", "E-B", "E-C")


def _load(path: Path) -> Any:
    with path.open("r", encoding="utf-8-sig") as fh:
        return json.load(fh)


def _evidence_task_ids(root: Path) -> list[str]:
    ev = root / EVIDENCE_DIR
    if not ev.exists():
        return []
    return sorted(
        d.name for d in ev.iterdir()
        if d.is_dir() and d.name not in IGNORED_EVIDENCE_DIRS and not d.name.startswith(".")
    )


def _load_completed(root: Path) -> set[str]:
    path = root / COMPLETED_PATH
    if not path.exists():
        return set()
    try:
        data = _load(path)
    except (ValueError, OSError):
        return set()
    if not isinstance(data, list):
        return set()
    return {str(x) for x in data}


def _claim_check_verdicts(
    root: Path, task_ids: list[str], completed_set: set[str]
) -> tuple[dict[str, str], str | None, str | None]:
    """复用 evidence_claim_check.check_one 的判定，保证与 claim-check 脚本口径一致。"""
    if root.resolve() != Path(ecc.ROOT).resolve():
        # evidence_claim_check 的模块级路径绑定仓库根；换根时不能安全复用，保守判不可用。
        return {t: "UNAVAILABLE" for t in task_ids}, None, "alternate repo root"
    cards, source, error = ecc.load_declarations()
    if error:
        return {t: "UNKNOWN" for t in task_ids}, source, error
    ev_dir = root / EVIDENCE_DIR
    verdicts: dict[str, str] = {}
    for task_id in task_ids:
        task_dir = ev_dir / task_id
        if task_dir.is_dir():
            verdicts[task_id] = ecc.check_one(task_id, task_dir, completed_set, cards)["verdict"]
        else:
            verdicts[task_id] = "NO_EVIDENCE"
    return verdicts, source, None


def _collect_tasks(
    root: Path,
    registry: list[dict[str, Any]],
    completed_set: set[str],
) -> tuple[list[dict[str, Any]], list[str], str | None]:
    feature_by_task: dict[str, str] = {}
    for feature in registry:
        fid = str(feature.get("feature_id", ""))
        for task_id in feature.get("tasks") or []:
            feature_by_task.setdefault(str(task_id), fid)

    evidence_ids = set(_evidence_task_ids(root))
    registry_task_ids = set(feature_by_task)
    all_ids = sorted(evidence_ids | registry_task_ids)
    claim_verdicts, declaration_source, _declaration_error = _claim_check_verdicts(
        root, all_ids, completed_set)

    tasks: list[dict[str, Any]] = []
    for task_id in all_ids:
        has_evidence_dir = task_id in evidence_ids
        summary = None
        if has_evidence_dir:
            summary_path = root / EVIDENCE_DIR / task_id / "summary.json"
            if summary_path.exists():
                try:
                    loaded = _load(summary_path)
                    if isinstance(loaded, dict):
                        summary = loaded
                except (ValueError, OSError):
                    summary = None

        method = None
        overclaim = False
        if summary is not None:
            status = str(summary.get("status") or "unknown")
            method = summary.get("method")
            raw_grade = summary.get("evidenceGrade")
            # 缺等级或缺方法：如实标 unset，并在 summary.unsetTasks 中列出。
            grade = raw_grade if raw_grade in VALID_GRADES and method else None
            overclaim = bool(summary.get("overclaim"))
            updated_at = summary.get("verifiedAt") or summary.get("gradedAt")
        elif has_evidence_dir:
            status = "missing_summary"
            grade = None
            updated_at = None
        else:
            status = "pending"
            grade = None
            updated_at = None

        verdict = claim_verdicts.get(task_id) or "UNKNOWN"
        evidence_registered = bool(task_id in completed_set and summary is not None)

        reasons: list[str] = []
        if not has_evidence_dir:
            reasons.append("no_evidence")
        elif summary is None:
            reasons.append("no_summary")
        if grade != "E-A":
            reasons.append("grade_not_E-A")
        if overclaim:
            reasons.append("overclaim")
        if verdict != "PASS":
            reasons.append(f"claim_check_{verdict}")
        acceptance_met = not reasons

        tasks.append({
            "id": task_id,
            "status": status,
            "evidenceDir": f"{EVIDENCE_DIR}/{task_id}" if has_evidence_dir else None,
            "evidenceGrade": grade,
            "evidenceRegistered": evidence_registered,
            "acceptanceMet": acceptance_met,
            "acceptanceReasons": reasons,
            "claimCheckVerdict": verdict,
            "overclaim": overclaim,
            "feature": feature_by_task.get(task_id),
            "updatedAt": updated_at,
        })
    return tasks, sorted(registry_task_ids - evidence_ids), declaration_source


def _feature_status(task_ids: list[str], status_by_id: dict[str, str]) -> str:
    if not task_ids:
        return "pending"
    statuses = [status_by_id.get(t, "pending") for t in task_ids]
    if all(s == "passed" for s in statuses):
        return "done"
    if any(s == "passed" for s in statuses):
        return "in_progress"
    return "pending"


def build_status(root: Path | None = None) -> dict[str, Any]:
    root = (root or repo_root()).resolve()
    registry_path = root / REGISTRY_PATH
    registry = _load(registry_path) if registry_path.exists() else []
    if not isinstance(registry, list):
        registry = []

    completed_set = _load_completed(root)
    tasks, registry_tasks_without_evidence, declaration_source = _collect_tasks(
        root, registry, completed_set)
    status_by_id = {t["id"]: t["status"] for t in tasks}

    features = []
    for feature in sorted(registry, key=lambda f: str(f.get("feature_id", ""))):
        fid = str(feature.get("feature_id", ""))
        task_ids = [str(t) for t in (feature.get("tasks") or [])]
        derived = _feature_status(task_ids, status_by_id)
        features.append({
            "feature_id": fid,
            "status": derived,
            "registryStatus": feature.get("status"),
            "tasks": task_ids,
        })

    grade_counts: dict[str, int] = {"E-A": 0, "E-B": 0, "E-C": 0, "unset": 0}
    unset_tasks: list[str] = []
    for task in tasks:
        grade = task["evidenceGrade"]
        if grade in grade_counts:
            grade_counts[grade] += 1
        else:
            grade_counts["unset"] += 1
            unset_tasks.append(task["id"])

    reason_counts: dict[str, int] = {}
    for task in tasks:
        for reason in task["acceptanceReasons"]:
            reason_counts[reason] = reason_counts.get(reason, 0) + 1
    acceptance_not_met = [t for t in tasks if not t["acceptanceMet"]]

    return {
        "schemaVersion": 1,
        "generatedBy": "scripts/ai-native/status_source.py",
        "generatedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "sources": {
            "evidence": EVIDENCE_DIR + "/",
            "summaries": EVIDENCE_DIR + "/*/summary.json",
            "features": REGISTRY_PATH,
            "completed": COMPLETED_PATH,
            "taskCards": declaration_source or "spec/tasks/declared-evidence.json",
        },
        "summary": {
            "total": len(tasks),
            "passed": sum(1 for t in tasks if t["status"] == "passed"),
            "pending": sum(1 for t in tasks if t["status"] == "pending"),
            "missingSummary": sum(1 for t in tasks if t["status"] == "missing_summary"),
            "byGrade": grade_counts,
            "unsetTasks": unset_tasks,
            "evidenceRegistered": sum(1 for t in tasks if t["evidenceRegistered"]),
            "acceptanceMet": sum(1 for t in tasks if t["acceptanceMet"]),
            "acceptanceNotMet": len(acceptance_not_met),
            "acceptanceNotMetReasons": {k: reason_counts[k] for k in sorted(reason_counts)},
            "registryTasksWithoutEvidence": registry_tasks_without_evidence,
        },
        "tasks": tasks,
        "features": features,
    }


def _diff(expected: Any, actual: Any, path: str = "$") -> list[str]:
    diffs: list[str] = []
    if type(expected) is not type(actual):
        return [f"{path}: expected {expected!r}, found {actual!r}"]
    if isinstance(expected, dict):
        for key in sorted(set(expected) | set(actual)):
            child = f"{path}.{key}"
            if key not in expected:
                diffs.append(f"{child}: unexpected in existing status.json ({actual[key]!r})")
            elif key not in actual:
                diffs.append(f"{child}: missing in existing status.json (expected {expected[key]!r})")
            else:
                diffs.extend(_diff(expected[key], actual[key], child))
        return diffs
    if isinstance(expected, list):
        if expected and actual and all(isinstance(x, dict) for x in expected + actual):
            key_name = None
            for candidate in ("id", "feature_id"):
                if all(candidate in x for x in expected) and all(candidate in x for x in actual):
                    key_name = candidate
                    break
            if key_name:
                exp_map = {str(x[key_name]): x for x in expected}
                act_map = {str(x[key_name]): x for x in actual}
                for key in sorted(set(exp_map) | set(act_map)):
                    child = f"{path}[{key}]"
                    if key not in exp_map:
                        diffs.append(f"{child}: unexpected in existing status.json")
                    elif key not in act_map:
                        diffs.append(f"{child}: missing in existing status.json")
                    else:
                        diffs.extend(_diff(exp_map[key], act_map[key], child))
                exp_order = [str(x[key_name]) for x in expected]
                act_order = [str(x[key_name]) for x in actual]
                if exp_order != act_order:
                    diffs.append(f"{path}: order differs (expected {exp_order}, found {act_order})")
                return diffs
        if expected != actual:
            diffs.append(f"{path}: expected {expected!r}, found {actual!r}")
        return diffs
    if expected != actual:
        diffs.append(f"{path}: expected {expected!r}, found {actual!r}")
    return diffs


def _strip_generated_at(data: dict[str, Any]) -> dict[str, Any]:
    return {k: v for k, v in data.items() if k != "generatedAt"}


def check_status(root: Path, status_path: Path) -> int:
    expected = build_status(root)
    if not status_path.exists():
        print(f"[status-source] CHECK FAIL: missing {status_path.relative_to(root).as_posix()}")
        print("[status-source] run: py scripts/ai-native/status_source.py")
        return 1
    try:
        existing = _load(status_path)
    except (ValueError, OSError) as exc:
        print(f"[status-source] CHECK FAIL: cannot parse {status_path}: {exc}")
        return 1
    if not isinstance(existing, dict):
        print("[status-source] CHECK FAIL: existing status.json is not a JSON object")
        return 1
    diffs = _diff(_strip_generated_at(expected), _strip_generated_at(existing))
    if not diffs:
        s = expected["summary"]
        print(f"[status-source] CHECK PASS: tasks={s['total']} passed={s['passed']} "
              f"grades={s['byGrade']['E-A']}/{s['byGrade']['E-B']}/{s['byGrade']['E-C']} "
              f"unset={s['byGrade']['unset']} registered={s['evidenceRegistered']} "
              f"acceptanceMet={s['acceptanceMet']} notMet={s['acceptanceNotMet']} "
              f"(generatedAt ignored)")
        return 0
    print(f"[status-source] CHECK FAIL: {len(diffs)} difference(s) between inputs and "
          f"{status_path.relative_to(root).as_posix()}")
    for line in diffs[:200]:
        print(f"  - {line}")
    if len(diffs) > 200:
        print(f"  ... {len(diffs) - 200} more")
    print("[status-source] run: py scripts/ai-native/status_source.py")
    return 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Generate or check spec/tasks/status.json")
    parser.add_argument("--repo-root", default=None)
    parser.add_argument("--output", default=STATUS_PATH)
    parser.add_argument("--check", action="store_true", help="compare existing status.json with inputs; exit 1 on drift")
    args = parser.parse_args()

    root = Path(args.repo_root).resolve() if args.repo_root else repo_root()
    out = Path(args.output)
    status_path = out if out.is_absolute() else root / out

    if args.check:
        return check_status(root, status_path)

    data = build_status(root)
    dump_json(status_path, data)
    s = data["summary"]
    print(f"[status-source] wrote {status_path.relative_to(root).as_posix()} tasks={s['total']} "
          f"passed={s['passed']} pending={s['pending']} missingSummary={s['missingSummary']} "
          f"grades={s['byGrade']['E-A']}/{s['byGrade']['E-B']}/{s['byGrade']['E-C']} "
          f"unset={s['byGrade']['unset']} registered={s['evidenceRegistered']} "
          f"acceptanceMet={s['acceptanceMet']} notMet={s['acceptanceNotMet']} "
          f"notMetReasons={s['acceptanceNotMetReasons']}")
    if s["unsetTasks"]:
        print(f"[status-source] unset tasks (missing grade/method): {s['unsetTasks']}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
