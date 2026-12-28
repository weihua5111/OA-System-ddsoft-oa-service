"""Studio 任务验收 profile（20261227-chenweihua）。

为 `STUDIO-BE-01`（Studio 真实对象语义底座）与 `STUDIO-BE-03`（Studio 契约投影、Agent 与评测登记）
提供可复跑的 verifier profile：真实执行 spec_lint 并逐项核对磁盘契约，不采信子代理自述。
证据由 verify.py 写入 evidence/<task>/e_verify.json 与 summary.json。
"""
from __future__ import annotations

import json
import re
import subprocess
import sys
from pathlib import Path
from typing import Any

from common import load_json
from spec_lint import lint_spec

STUDIO_TABLES = {
    "StudioProject": "studio_project",
    "StudioPage": "studio_page",
    "StudioRelease": "studio_release",
}
STUDIO_ACTION_DIST = {"StudioProject": 33, "StudioPage": 16, "StudioRelease": 4, "StudioAiDraft": 4}
STUDIO_RULES = [
    "studio.project.create.guard",
    "studio.page.patch.guard",
    "studio.release.create.guard",
    "studio.release.rollback.guard",
]
STUDIO_METRICS = [
    "studio.project.count",
    "studio.page.count",
    "studio.page.recycled_count",
    "studio.release.count",
    "studio.release.active_count",
]
STUDIO_GLOSSARY = ["studio_project", "studio_page", "studio_release"]
STUDIO_FEATURES = ["STUDIO-PROJECT", "STUDIO-PAGE", "STUDIO-RELEASE", "STUDIO-AI-ASSISTANT"]


def _load_optional(path: Path) -> Any:
    try:
        if not path.is_file():
            return None
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (ValueError, OSError):
        return None


def _load_entities(root: Path) -> tuple[dict[str, dict], dict[str, dict], dict[str, dict], dict[str, dict]]:
    objects: dict[str, dict] = {}
    for f in sorted((root / "spec" / "ontology").glob("*.json")):
        d = _load_optional(f)
        if isinstance(d, dict) and d.get("object_type"):
            objects[d["object_type"]] = d
    actions: dict[str, dict] = {}
    for f in sorted((root / "spec" / "actions").glob("*.json")):
        d = _load_optional(f)
        if isinstance(d, dict) and d.get("action"):
            actions[d["action"]] = d
    policies: dict[str, dict] = {}
    for f in sorted((root / "spec" / "policies").glob("*.json")):
        d = _load_optional(f)
        if isinstance(d, dict) and d.get("policy"):
            policies[d["policy"]] = d
    events: dict[str, dict] = {}
    for f in sorted((root / "spec" / "events").glob("*.json")):
        d = _load_optional(f)
        if isinstance(d, dict) and d.get("event"):
            events[d["event"]] = d
    return objects, actions, policies, events


def verify_studio_be01(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.append(f"spec_lint not ok ({len(lint.get('errors', []))} errors)")
    objects, actions, policies, events = _load_entities(root)

    for name, table in STUDIO_TABLES.items():
        obj = objects.get(name)
        if obj is None:
            errors.append(f"ontology missing {name}")
            continue
        if obj.get("table") != table:
            errors.append(f"{name} table={obj.get('table')} != {table}")
        props = obj.get("properties") or []
        if len(props) < 10:
            errors.append(f"{name} properties={len(props)} too few")
        for p in props:
            if not isinstance(p.get("pii"), bool) or not isinstance(p.get("sensitive"), bool):
                errors.append(f"{name}.{p.get('name')} missing pii/sensitive boolean")
                break
        if not obj.get("context_providers"):
            errors.append(f"{name} context_providers empty")
        if not obj.get("events"):
            errors.append(f"{name} events empty")
        for ev in obj.get("events", []):
            if ev not in events:
                errors.append(f"{name} references unknown event {ev}")
            elif events[ev].get("aggregate") != name:
                errors.append(f"{name} event {ev} aggregate mismatch")
        declared = sorted(e for e, v in events.items() if v.get("aggregate") == name)
        if sorted(obj.get("events", [])) != declared:
            errors.append(f"{name} events != events with aggregate=={name}")

    studio_actions = {a: d for a, d in actions.items() if a.startswith("studio.")}
    studio_policies = {p: d for p, d in policies.items() if p.startswith("studio.")}
    if len(studio_actions) != 57:
        errors.append(f"studio actions={len(studio_actions)} != 57")
    if len(studio_policies) != 57:
        errors.append(f"studio policies={len(studio_policies)} != 57")
    dist: dict[str, int] = {}
    for a, d in studio_actions.items():
        ot = d.get("object_type")
        dist[ot] = dist.get(ot, 0) + 1
        if ot not in STUDIO_ACTION_DIST:
            errors.append(f"action {a} object_type {ot} not a real Studio object")
        emits = set()
        for e in d.get("effects") or []:
            m = re.search(r"emit\s+([A-Za-z0-9_]+)", str(e))
            if m:
                emits.add(m.group(1))
        if emits != set(d.get("events") or []):
            errors.append(f"action {a} emit/events mismatch")
        for ev in d.get("events") or []:
            if ev not in events:
                errors.append(f"action {a} event {ev} unregistered")
            elif events[ev].get("aggregate") != ot:
                errors.append(f"action {a} event {ev} aggregate != {ot}")
    if dist != STUDIO_ACTION_DIST:
        errors.append(f"action object_type dist {dist} != {STUDIO_ACTION_DIST}")
    for p, d in studio_policies.items():
        a = studio_actions.get(p)
        if a is None:
            errors.append(f"policy {p} has no action")
        elif d.get("resources") != [a.get("object_type")]:
            errors.append(f"policy {p} resources != action object_type")
    for ev, d in events.items():
        if str(ev).startswith("Studio"):
            sc = d.get("schema")
            if not sc or not (root / sc).is_file():
                errors.append(f"event {ev} schema missing")

    for kind, names in (("metrics", STUDIO_METRICS), ("glossary", STUDIO_GLOSSARY), ("rules", STUDIO_RULES)):
        for n in names:
            f = root / "spec" / "ontology" / kind / f"{n}.json"
            if not f.is_file():
                errors.append(f"{kind} missing {n}")
    for r in STUDIO_RULES:
        d = _load_optional(root / "spec" / "ontology" / "rules" / f"{r}.json") or {}
        if not d.get("tests"):
            errors.append(f"rule {r} has no tests")

    # 规则样例真实执行（不读旧日志）
    runner = root / "scripts" / "ai-native" / "rule_tests_runner.py"
    cmd = [sys.executable, str(runner)]
    for r in STUDIO_RULES:
        cmd.extend(["--rule", r])
    try:
        proc = subprocess.run(cmd, cwd=str(root), capture_output=True, text=True, timeout=120)
        out = (proc.stdout or "") + (proc.stderr or "")
        if proc.returncode != 0 or "status=passed" not in out:
            errors.append(f"rule_tests_runner failed rc={proc.returncode}")
        else:
            m = re.search(r"rules=(\d+)\s+total=(\d+)\s+passed=(\d+)\s+failed=(\d+)", out)
            if not m or m.group(1) != "4" or m.group(3) != m.group(2):
                errors.append(f"rule_tests_runner unexpected summary: {out.strip()[-120:]}")
    except Exception as exc:  # noqa: BLE001
        errors.append(f"rule_tests_runner exception: {exc}")

    ev_file = _load_optional(root / "evidence" / "HARDENING" / "e_studio_semantic.json")
    if not isinstance(ev_file, dict):
        errors.append("evidence/HARDENING/e_studio_semantic.json missing")
    elif str(ev_file.get("status", "")).lower() != "pass":
        errors.append(f"e_studio_semantic status={ev_file.get('status')}")

    if errors:
        return False, "; ".join(errors[:10])
    return True, (
        f"STUDIO-BE-01 verified: spec_lint PASS; objects=3 (StudioProject/StudioPage/StudioRelease) aligned; "
        f"studio actions=57 policies=57 dist={dist}; events={len([e for e in events if str(e).startswith('Studio')])} "
        f"with schema; metrics=5 glossary=3 rules=4; rule_tests passed; evidence e_studio_semantic present"
    )


def verify_studio_be03(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.append(f"spec_lint not ok ({len(lint.get('errors', []))} errors)")
    _, actions, _, _ = _load_entities(root)
    registry = _load_optional(root / "spec" / "features" / "registry.json") or []
    if not isinstance(registry, list):
        registry = []
    by_id = {f.get("feature_id"): f for f in registry if isinstance(f, dict)}

    expected_obj = {
        "STUDIO-PROJECT": "StudioProject",
        "STUDIO-PAGE": "StudioPage",
        "STUDIO-RELEASE": "StudioRelease",
        "STUDIO-AI-ASSISTANT": "StudioAiDraft",
    }
    for fid in STUDIO_FEATURES:
        rec = by_id.get(fid)
        if rec is None:
            errors.append(f"registry missing {fid}")
            continue
        if rec.get("object_types") != [expected_obj[fid]]:
            errors.append(f"{fid} object_types={rec.get('object_types')} != [{expected_obj[fid]}]")
        acts = rec.get("actions") or []
        if not acts:
            errors.append(f"{fid} actions empty")
        for a in acts:
            if a not in actions:
                errors.append(f"{fid} unknown action {a}")
        gates = rec.get("gates") or {}
        for g in ("N-06", "N-07", "N-09"):
            if (gates.get(g) or {}).get("status") != "passed":
                errors.append(f"{fid} gate {g} status={(gates.get(g) or {}).get('status')} != passed")
        n10 = (gates.get("N-10") or {}).get("status")
        if fid == "STUDIO-AI-ASSISTANT":
            if n10 != "passed":
                errors.append(f"{fid} gate N-10 status={n10} != passed")
        elif n10 not in ("not_applicable", "passed"):
            errors.append(f"{fid} gate N-10 status={n10} invalid")
        n11 = gates.get("N-11") or {}
        if n11.get("status") not in ("passed", "pending"):
            errors.append(f"{fid} gate N-11 not registered")
        elif n11.get("status") == "pending" and not n11.get("note"):
            errors.append(f"{fid} gate N-11 pending without honest note")

        ui = (rec.get("ai_native") or {}).get("ui_schema")
        ui_file = root / str(ui or "")
        if not ui or not ui_file.is_file():
            errors.append(f"{fid} ui_schema missing {ui}")
            continue
        schema = _load_optional(ui_file) or {}
        fb = schema.get("fallback") or {}
        if not fb.get("classicRoute") or not fb.get("component"):
            errors.append(f"{ui} fallback incomplete")
        for comp in schema.get("components") or []:
            for a in comp.get("actions") or []:
                if a not in actions:
                    errors.append(f"{ui} component action unregistered {a}")
        for k, v in (schema.get("bindings") or {}).items():
            if isinstance(v, str) and v.startswith("studio.") and v not in actions:
                errors.append(f"{ui} binding {k}={v} unregistered")

    agent = _load_optional(root / "spec" / "agents" / "studio-design-assistant.json")
    if not isinstance(agent, dict):
        errors.append("agent manifest missing")
    else:
        allowed = agent.get("allowed_actions") or []
        denied = agent.get("denied_actions") or []
        if not allowed:
            errors.append("agent allowed_actions empty")
        for a in allowed:
            if a not in actions:
                errors.append(f"agent allowed action unregistered {a}")
            elif (actions[a].get("risk") or "") in ("L3", "L4"):
                errors.append(f"agent allowed action {a} risk >= L3")
        if set(allowed) & set(denied):
            errors.append("agent allowed_actions overlaps denied_actions")
        if not agent.get("eval_suite") or not (root / str(agent.get("eval_suite"))).is_file():
            errors.append("agent eval_suite missing")

    cases = _load_optional(root / "spec" / "evals" / "studio-design-assistant" / "cases.json") or {}
    items = cases.get("cases") or []
    ids = [c.get("id") for c in items if isinstance(c, dict)]
    if len(items) < 50:
        errors.append(f"eval cases={len(items)} < 50")
    if len(ids) != len(set(ids)):
        errors.append("eval case ids duplicated")

    summary = _load_optional(root / "evidence" / "STUDIO-BE-03" / "summary.json")
    if not isinstance(summary, dict):
        errors.append("evidence/STUDIO-BE-03/summary.json missing")
    elif str(summary.get("status", "")).lower() not in ("pass", "passed"):
        errors.append(f"STUDIO-BE-03 summary status={summary.get('status')}")

    if errors:
        return False, "; ".join(errors[:10])
    return True, (
        f"STUDIO-BE-03 verified: spec_lint PASS; features=4 (STUDIO-PROJECT/PAGE/RELEASE/AI-ASSISTANT) "
        f"with ui_schema/fallback/bindings; agent allowed/denied consistent; eval cases={len(items)}; "
        f"gates N-06/N-07/N-09/N-10 passed; N-11 registered (pending until STUDIO-AI-14 eval executor); evidence present"
    )


def verify_studio_be02(root: Path) -> tuple[bool, str]:
    """STUDIO-BE-02 验收 profile（20261227-chenweihua）。

    核对：spec_lint；写路径委派适配器/自确认分支/4 个契约扩展与控制器委派标记；
    4 份 Action input/output Schema 新字段；双轨证据与 summary 状态。
    """
    errors: list[str] = []
    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.append(f"spec_lint not ok ({len(lint.get('errors', []))} errors)")

    def _text(rel: str) -> str:
        p = root / rel
        return p.read_text(encoding="utf-8", errors="replace") if p.is_file() else ""

    code_markers = {
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/action/StudioWriteActionGatewayAdapter.java": "confirmAsCurrentUserAndReplay",
        "flowengine-studio-application/src/main/java/org/flowengine/studio/application/action/StudioWriteActionPort.java": "invoke",
        "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioRestActionSupport.java": "requestKey",
        "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ActionGatewayActionService.java": "classicRestSelfConfirmEligible",
        "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioProjectController.java": "studio.project.create",
        "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioPageController.java": "studio.page.create",
        "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioVersionController.java": "studio.version.create",
        "flowengine-studio-application/src/test/java/org/flowengine/studio/application/StudioS6DualTrackTest.java": "classicRestSelfConfirm",
    }
    for rel, marker in code_markers.items():
        if marker not in _text(rel):
            errors.append(f"missing marker {marker} in {rel}")

    schema_expect = {
        "spec/schema/action/studio.project.create.input.json": (("libraryJson", "canvasWidth", "canvasHeight", "status"), ()),
        "spec/schema/action/studio.project.update.input.json": (("libraryJson", "canvasWidth", "canvasHeight", "status"), ()),
        "spec/schema/action/studio.page.create.input.json": (("canvasId", "sortOrder", "content"), ()),
        "spec/schema/action/studio.page.create.output.json": (("canvasId",), ()),
        "spec/schema/action/studio.version.create.input.json": (("snapshot", "nodeCount"), ("pageId",)),
    }
    for rel, (props, not_required) in schema_expect.items():
        sch = _load_optional(root / rel)
        if not isinstance(sch, dict):
            errors.append(f"schema missing {rel}")
            continue
        p = sch.get("properties") or {}
        for k in props:
            if k not in p:
                errors.append(f"{rel} missing prop {k}")
        req = sch.get("required") or []
        for k in not_required:
            if k in req:
                errors.append(f"{rel} still requires {k}")

    dual = _load_optional(root / "evidence" / "HARDENING" / "e_studio_dual_track.json")
    if not isinstance(dual, dict) or str(dual.get("status", "")).lower() not in ("pass", "passed"):
        errors.append(f"e_studio_dual_track status={(dual or {}).get('status')}")
    summary = _load_optional(root / "evidence" / "STUDIO-BE-02" / "summary.json")
    if not isinstance(summary, dict):
        errors.append("evidence/STUDIO-BE-02/summary.json missing")
    elif str(summary.get("status", "")).lower() not in ("pass", "passed"):
        errors.append(f"STUDIO-BE-02 summary status={summary.get('status')}")

    if errors:
        return False, "; ".join(errors[:10])
    return True, (
        "STUDIO-BE-02 verified: spec_lint PASS; REST write delegation adapter + owner-scoped classic self-confirm present; "
        "studio.project.create/update, studio.page.create, studio.version.create schemas extended and controllers delegated; "
        "e_studio_dual_track present; evidence summary passed"
    )
