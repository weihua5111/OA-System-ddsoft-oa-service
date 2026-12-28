"""管理模块新增功能离线验收 profile（20261228-ROOT-MERGE）。

覆盖 4 个本次新增的 FeatureRecord 任务：
  - PORTAL-CAROUSEL-01（轮播图，D8，high）
  - APP-ADMIN-01（应用管理，D0，high）
  - MENU-ADMIN-01（菜单管理，D0，high）
  - BASIC-SETTINGS-01（基础设置，D0，medium）

口径（如实，不冒充运行层证据）：
  - 重新执行 spec_lint（契约/交叉引用/门禁一致性）；
  - 核对 FeatureRecord 完整登记且 16 个门禁（N-01~N-16）声明 passed；
  - 逐个 Action 核对 Manifest/Policy/入出参 Schema/Event 负载 Schema 落盘与风险分级约束；
  - 核对 Golden Set 用例数达到风险档阈值、5 份证据文件存在且 status=passed；
  - 核对后端双轨同源实现类/控制器委托标记，以及前端模块配置与经典组件存在；
  - 运行层（HTTP/LLM/Outbox 投递/并发压测）不在本 profile 内伪造，由各证据 skipped 字段如实声明。
"""
from __future__ import annotations

import json
import os
import re
from pathlib import Path
from typing import Any

from spec_lint import lint_spec

TASKS: dict[str, dict[str, Any]] = {
    "PORTAL-CAROUSEL-01": {
        "feature": "PORTAL-CAROUSEL",
        "task": "PORTAL-CAROUSEL-01",
        "risk_tier": "high",
        "golden_min": 200,
        "eval_suite": "spec/evals/portal-carousel-ai-native/cases.json",
        "agent": "spec/agents/portal-carousel-assistant.json",
        "ui_schema": "spec/ui/portal-carousel.json",
        "parity": "ui-parity/d8/portal-carousel.yaml",
        "impl_files": [
            "flowengine-carousel-application/src/main/java/org/flowengine/application/carousel/port/CarouselActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/CarouselActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/CarouselActionExtension.java",
        ],
        "port_markers": [
            ("flowengine-carousel-api/src/main/java/org/flowengine/web/carousel/CarouselController.java", "CarouselActionPort"),
        ],
        "fe_module": "portalCarousel.ts",
        "fe_component": "src/views/_business/portal/portal/carousel/index.vue",
    },
    "APP-ADMIN-01": {
        "feature": "APP-ADMIN",
        "task": "APP-ADMIN-01",
        "risk_tier": "high",
        "golden_min": 200,
        "eval_suite": "spec/evals/app-admin-ai-native/cases.json",
        "agent": "spec/agents/app-admin-assistant.json",
        "ui_schema": "spec/ui/app-admin.json",
        "parity": "ui-parity/d0/app-admin.yaml",
        "impl_files": [
            "flowengine-domain/src/main/java/org/flowengine/domain/app/port/AppAdminActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/AppAdminActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/AppAdminActionExtension.java",
        ],
        "port_markers": [
            ("flowengine-form-api/src/main/java/org/flowengine/web/form/AppController.java", "AppAdminActionPort"),
            ("flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/business/AppAdminClassifyController.java", "AppAdminActionPort"),
        ],
        "fe_module": "appAdmin.ts",
        "fe_component": "src/views/_business/app-admin/index.vue",
    },
    "MENU-ADMIN-01": {
        "feature": "MENU-ADMIN",
        "task": "MENU-ADMIN-01",
        "risk_tier": "high",
        "golden_min": 200,
        "eval_suite": "spec/evals/menu-admin-ai-native/cases.json",
        "agent": "spec/agents/menu-admin-assistant.json",
        "ui_schema": "spec/ui/menu-admin.json",
        "parity": "ui-parity/d0/menu-admin.yaml",
        "impl_files": [
            "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/MenuAdminActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/MenuAdminActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/MenuAdminActionExtension.java",
        ],
        "port_markers": [
            ("flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/menu/controller/MenuCompatController.java", "MenuAdminActionPort"),
            ("flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/SysMenuTypeController.java", "MenuAdminActionPort"),
            ("flowengine-admin/flowengine-admin-api/src/main/java/org/flowengine/admin/web/admin/SysMenuController.java", "MenuAdminActionPort"),
        ],
        "fe_module": "menuAdmin.ts",
        "fe_component": "src/views/_common/menu-admin/Home/index.vue",
    },
    "BASIC-SETTINGS-01": {
        "feature": "BASIC-SETTINGS",
        "task": "BASIC-SETTINGS-01",
        "risk_tier": "medium",
        "golden_min": 50,
        "eval_suite": "spec/evals/basic-settings-ai-native/cases.json",
        "agent": "spec/agents/basic-settings-assistant.json",
        "ui_schema": "spec/ui/basic-settings.json",
        "parity": "ui-parity/d0/basic-settings.yaml",
        "impl_files": [
            "flowengine-app-admin/src/main/java/org/flowengine/app/web/service/SettingsActionPort.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionService.java",
            "flowengine-server/src/main/java/org/flowengine/web/service/SettingsActionExtension.java",
        ],
        "port_markers": [
            ("flowengine-app-admin/src/main/java/org/flowengine/app/web/controller/SystemUserConfigController.java", "SettingsActionPort"),
        ],
        "fe_module": "basicSettings.ts",
        "fe_component": "src/views/_common/basic-settings/index.vue",
    },
}


def _load(path: Path) -> Any:
    if not path.is_file():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (ValueError, OSError):
        return None


def _fe_root(root: Path) -> Path | None:
    candidates = [root.parent / "ddsoft-oa-web"]
    env = os.environ.get("DDSOFT_OA_WEB_ROOT")
    if env:
        candidates.insert(0, Path(env))
    for c in candidates:
        if (c / "src" / "views" / "_business" / "ai-native-shell").is_dir():
            return c
    return None


def _verify_task(root: Path, spec: dict[str, Any]) -> tuple[bool, str]:
    errors: list[str] = []
    details: list[str] = []
    spec_root = root / "spec"
    task = spec["task"]
    fid = spec["feature"]

    # 1) spec_lint 实时复跑
    lint = lint_spec(spec_root)
    if not lint.get("ok"):
        errors.append(f"spec_lint not ok ({len(lint.get('errors', []))} errors)")
    else:
        details.append(f"spec_lint ok counts={lint.get('counts')}")

    # 2) FeatureRecord 与 16 门禁
    registry = _load(spec_root / "features" / "registry.json")
    records = registry if isinstance(registry, list) else []
    record = next((r for r in records if isinstance(r, dict) and r.get("feature_id") == fid), None)
    if record is None:
        return False, f"feature record missing: {fid}"
    if task not in (record.get("tasks") or []):
        errors.append(f"{fid}: task {task} not in record.tasks")
    if record.get("risk_tier") != spec["risk_tier"]:
        errors.append(f"{fid}: risk_tier={record.get('risk_tier')} != {spec['risk_tier']}")
    gates = record.get("gates") if isinstance(record.get("gates"), dict) else {}
    missing_gates = [f"N-{i:02d}" for i in range(1, 17) if f"N-{i:02d}" not in gates]
    if missing_gates:
        errors.append(f"{fid}: gates missing {missing_gates}")
    not_passed = [g for g in gates if isinstance(gates[g], dict) and gates[g].get("status") != "passed"]
    if not_passed:
        errors.append(f"{fid}: gates not passed {sorted(not_passed)}")
    gate_pending = [str(p.get("feature")) for items in (lint.get("gatePending") or {}).values() for p in items]
    if fid in gate_pending:
        errors.append(f"{fid}: still appears in spec_lint gatePending")
    details.append(f"record gates={sum(1 for g in gates.values() if isinstance(g, dict) and g.get('status') == 'passed')}/16")

    # 3) Action 契约逐个核对
    actions = record.get("actions") or []
    if not actions:
        errors.append(f"{fid}: record.actions empty")
    for aid in actions:
        manifest = _load(spec_root / "actions" / f"{aid}.json")
        if not isinstance(manifest, dict):
            errors.append(f"{aid}: action manifest missing")
            continue
        if not str(manifest.get("business_definition") or "").strip():
            errors.append(f"{aid}: empty business_definition")
        if not (spec_root / "policies" / f"{aid}.json").is_file():
            errors.append(f"{aid}: policy missing")
        for key in ("input_schema", "output_schema"):
            ref = manifest.get(key)
            if not ref or not (root / ref).is_file():
                errors.append(f"{aid}: {key} missing ({ref})")
        cap = str(manifest.get("capability_type") or "")
        risk = str(manifest.get("risk") or "")
        if cap == "QUERY":
            if risk != "L0":
                errors.append(f"{aid}: QUERY action risk={risk} != L0")
            if manifest.get("requires_confirmation") is not False:
                errors.append(f"{aid}: QUERY action must requires_confirmation=false")
            if manifest.get("events"):
                errors.append(f"{aid}: QUERY action should have empty events")
        elif cap == "COMMAND":
            if risk not in ("L2", "L3", "L4"):
                errors.append(f"{aid}: COMMAND action risk={risk} not in L2/L3/L4")
            if manifest.get("requires_confirmation") is not True:
                errors.append(f"{aid}: COMMAND action must requires_confirmation=true")
            if not manifest.get("events"):
                errors.append(f"{aid}: COMMAND action must emit events")
            idem = manifest.get("idempotency") or {}
            if idem.get("strategy") != "request_key":
                errors.append(f"{aid}: COMMAND action idempotency.strategy={idem.get('strategy')} != request_key")
            if risk == "L4":
                if manifest.get("requires_human_approval") is not True:
                    errors.append(f"{aid}: L4 action must requires_human_approval=true")
                if manifest.get("agent_allowed") is not False:
                    errors.append(f"{aid}: L4 action must agent_allowed=false")
                if not manifest.get("compensation"):
                    errors.append(f"{aid}: L4 action must declare compensation")
        else:
            errors.append(f"{aid}: unknown capability_type={cap}")
        for ev in manifest.get("events") or []:
            ev_doc = _load(spec_root / "events" / f"{ev}.json")
            if not isinstance(ev_doc, dict):
                errors.append(f"{aid}: event {ev} not registered")
                continue
            sc = ev_doc.get("schema")
            if not sc or not (root / sc).is_file():
                errors.append(f"{aid}: event {ev} payload schema missing ({sc})")
    details.append(f"actions={len(actions)}")

    # 4) 对象/UI/Agent/Parity 与 Golden Set
    for obj in record.get("object_types") or []:
        if not (spec_root / "ontology" / f"{obj}.json").is_file():
            errors.append(f"ontology missing: {obj}")
    if not (root / spec["ui_schema"]).is_file():
        errors.append(f"ui schema missing: {spec['ui_schema']}")
    if not (root / spec["agent"]).is_file():
        errors.append(f"agent manifest missing: {spec['agent']}")
    parity = spec.get("parity")
    if not parity or not (root / parity).is_file():
        errors.append(f"ui parity missing: {parity}")
    suite_path = root / spec["eval_suite"]
    suite = _load(suite_path)
    cases = None
    if isinstance(suite, dict):
        cases = suite.get("cases")
    elif isinstance(suite, list):
        cases = suite
    if not isinstance(cases, list):
        errors.append(f"eval suite missing/invalid: {spec['eval_suite']}")
        case_count = 0
    else:
        case_count = len(cases)
        if case_count < int(spec["golden_min"]):
            errors.append(f"golden set cases={case_count} < {spec['golden_min']}")
    details.append(f"goldenSetCases={case_count} (min {spec['golden_min']})")

    # 5) 5 份证据存在且 passed（不核验在线执行，运行层 skipped 字段由证据自身声明）
    for name in ("e_trace", "e_sec", "e_eval", "e_perf", "memory_governance"):
        ev = _load(root / "evidence" / task / f"{name}.json")
        if not isinstance(ev, dict):
            errors.append(f"evidence missing: evidence/{task}/{name}.json")
            continue
        if ev.get("status") != "passed":
            errors.append(f"evidence {name} status={ev.get('status')} != passed")
        ev_task = ev.get("task")
        if ev_task and ev_task != task:
            errors.append(f"evidence {name} task={ev_task} != {task}")
    details.append("evidence 5/5 checked")

    # 6) 后端双轨同源实现与控制器委托
    for rel in spec["impl_files"]:
        p = root / rel
        if not p.is_file() or p.stat().st_size == 0:
            errors.append(f"impl missing: {rel}")
    for rel, marker in spec["port_markers"]:
        p = root / rel
        if not p.is_file():
            errors.append(f"controller missing: {rel}")
        elif marker not in p.read_text(encoding="utf-8", errors="ignore"):
            errors.append(f"controller {rel} does not reference {marker}")
    details.append("impl+controller delegation checked")

    # 7) 前端模块配置与经典组件
    fe = _fe_root(root)
    if fe is None:
        errors.append("frontend repo not found (expected sibling ddsoft-oa-web or DDSOFT_OA_WEB_ROOT)")
    else:
        mod_file = fe / "src" / "views" / "_business" / "ai-native-shell" / "modules" / spec["fe_module"]
        if not mod_file.is_file():
            errors.append(f"frontend module config missing: modules/{spec['fe_module']}")
        elif f"featureId: '{fid}'" not in mod_file.read_text(encoding="utf-8", errors="ignore"):
            errors.append(f"frontend module modules/{spec['fe_module']} featureId != {fid}")
        if not (fe / spec["fe_component"]).is_file():
            errors.append(f"frontend classic component missing: {spec['fe_component']}")
        details.append("frontend config+component checked")

    if errors:
        return False, "; ".join(errors[:20])
    return True, "; ".join(details)


def make_verify(task: str):
    cfg = TASKS[task]

    def _run(root: Path) -> tuple[bool, str]:
        return _verify_task(root, cfg)

    return _run


TASK_PROFILES: dict[str, list[tuple[str, Any]]] = {
    task: [(f"{task.lower()}-contract-evidence", make_verify(task))]
    for task in TASKS
}
