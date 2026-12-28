#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""IM AI 工作台任务 IM-AI-NATIVE-4.0 的统一 verifier（契约 + Java 实现 + 证据校验）。"""
from __future__ import annotations

import json
from pathlib import Path
from typing import Any

from spec_lint import lint_spec

ACTIONS = (
    "im.unread.aggregate",
    "im.todo.list",
    "im.digest.generate",
    "im.digest.sub.get",
    "im.digest.history",
    "im.takeover.rule.list",
    "im.ai.audit.list",
    "im.faq.list",
    "im.reply.recommend",
    "im.faq.draft",
    "im.faq.hit",
    "im.digest.check",
    "im.todo.persist",
    "im.todo.complete",
    "im.todo.remove",
    "im.todo.schedule",
    "im.digest.sub.save",
    "im.takeover.rule.save",
    "im.takeover.rule.delete",
    "im.faq.save",
    "im.faq.delete",
)
OBJECT_TYPES = ("ImAiTodo", "ImAiFaq", "ImAiTakeoverRule", "ImAiDigestSub", "ImAiDigest", "ImAiAuditLog")
EVENTS = (
    ("ImAiTodoChanged", "imiaitodochanged"),
    ("ImAiFaqChanged", "imaifaqchanged"),
    ("ImAiTakeoverRuleChanged", "imiaitakeoverrulechanged"),
    ("ImAiDigestChanged", "imiaidigestchanged"),
    ("ImAiDigestSubChanged", "imiaidigestsubchanged"),
)
METRICS = ("im.ai.todo.count", "im.ai.faq.hit_count", "im.ai.digest.count")
GLOSSARIES = ("im_ai_todo", "im_ai_faq", "im_ai_digest")
RULES = ("im.ai.todo.confirm_required", "im.ai.takeover.remind_only", "im.ai.faq.draft_needs_review")
EVIDENCE = ("e_eval", "e_sec", "e_trace", "e_perf", "e_parity")
JAVA_FILES = (
    "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/ImAiWorkspaceActionPort.java",
    "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ImAiWorkspaceActionService.java",
    "flowengine-server/src/main/java/org/flowengine/web/service/ImAiWorkspaceActionExtension.java",
)
CONTROLLER_FILE = (
    "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/ImAiWorkspaceController.java"
)
JAVA_TESTS = (
    "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl/ImAiWorkspaceActionServiceTest.java",
    "flowengine-server/src/test/java/org/flowengine/web/service/ImAiWorkspaceActionExtensionTest.java",
    "flowengine-server/src/test/java/org/flowengine/web/service/ImAiWorkspaceSpecConsistencyTest.java",
)
FEATURE_ID = "D2-IM-AI-WORKSPACE"


def _load_json(path: Path) -> dict[str, Any] | None:
    data = _load_json_any(path)
    return data if isinstance(data, dict) else None


def _load_json_any(path: Path) -> Any:
    if not path.is_file():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (ValueError, OSError):
        return None


def verify_im_workspace(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    spec = root / "spec"
    lint = lint_spec(spec)
    if not lint.get("ok"):
        errors.append("spec-lint 未通过: " + "; ".join((lint.get("errors") or [])[:5]))

    for action in ACTIONS:
        for rel, label in (
            (f"spec/actions/{action}.json", "Action Manifest"),
            (f"spec/policies/{action}.json", "Policy"),
            (f"spec/schema/action/{action}.input.json", "输入 Schema"),
            (f"spec/schema/action/{action}.output.json", "输出 Schema"),
        ):
            if not (root / rel).is_file():
                errors.append(f"缺少 {label}: {rel}")

    for name in OBJECT_TYPES:
        if not (spec / "ontology" / f"{name}.json").is_file():
            errors.append(f"缺少 ObjectType: spec/ontology/{name}.json")
    for event, schema in EVENTS:
        if not (spec / "events" / f"{event}.json").is_file():
            errors.append(f"缺少 Event: spec/events/{event}.json")
        if not (spec / "schema" / "event" / f"{schema}.json").is_file():
            errors.append(f"缺少 Event Schema: spec/schema/event/{schema}.json")
    for metric in METRICS:
        if not (spec / "ontology" / "metrics" / f"{metric}.json").is_file():
            errors.append(f"缺少指标: spec/ontology/metrics/{metric}.json")
    for glossary in GLOSSARIES:
        if not (spec / "ontology" / "glossary" / f"{glossary}.json").is_file():
            errors.append(f"缺少术语: spec/ontology/glossary/{glossary}.json")
    for rule in RULES:
        if not (spec / "ontology" / "rules" / f"{rule}.json").is_file():
            errors.append(f"缺少规则: spec/ontology/rules/{rule}.json")

    registry = _load_json_any(spec / "features" / "registry.json")
    records = registry if isinstance(registry, list) else (registry or {}).get("features") or []
    feature = next((r for r in records if isinstance(r, dict) and r.get("feature_id") == FEATURE_ID), None)
    if feature is None:
        errors.append(f"FeatureRecord 缺少 {FEATURE_ID}")
    else:
        if feature.get("status") != "done":
            errors.append(f"FeatureRecord {FEATURE_ID} status={feature.get('status')}，应为 done")
        gates = feature.get("gates") or {}
        if not isinstance(gates, dict) or not gates:
            errors.append(f"FeatureRecord {FEATURE_ID} 缺少 gates")
        else:
            bad = [gid for gid, gate in gates.items()
                   if not isinstance(gate, dict) or gate.get("status") != "passed"]
            if bad:
                errors.append(f"FeatureRecord {FEATURE_ID} gates 未全部 passed: {','.join(sorted(bad))}")

    for rel in JAVA_FILES:
        path = root / rel
        if not path.is_file():
            errors.append(f"缺少 Java 实现: {rel}")
            continue
        text = path.read_text(encoding="utf-8", errors="ignore")
        missing = [action for action in ACTIONS if action not in text]
        if missing:
            errors.append(f"{rel} 缺少 action code: {','.join(missing)}")

    controller = root / CONTROLLER_FILE
    if not controller.is_file():
        errors.append(f"缺少 Controller: {CONTROLLER_FILE}")
    else:
        ctext = controller.read_text(encoding="utf-8", errors="ignore")
        if "ImAiWorkspaceActionPort" not in ctext:
            errors.append(f"{CONTROLLER_FILE} 未通过 ImAiWorkspaceActionPort 走 Action Mesh")
        for forbidden in ("ImAiWorkspaceService", "ImAiReplyRecommendService"):
            if forbidden in ctext:
                errors.append(f"{CONTROLLER_FILE} 仍直接依赖 {forbidden}，应仅依赖 ImAiWorkspaceActionPort")

    for rel in JAVA_TESTS:
        if not (root / rel).is_file():
            errors.append(f"缺少 Java 单测: {rel}")

    for name in EVIDENCE:
        data = _load_json(root / "evidence" / "IM-AI-NATIVE-4.0" / f"{name}.json")
        if not data or data.get("status") != "passed":
            errors.append(f"evidence/IM-AI-NATIVE-4.0/{name}.json 缺失或 status!=passed")

    if errors:
        return False, "; ".join(errors)
    return True, (f"IM-AI-NATIVE-4.0 校验通过：{len(ACTIONS)} actions / {len(OBJECT_TYPES)} object types / "
                  f"{len(EVENTS)} events / FeatureRecord {FEATURE_ID} done / Java 实现齐全 / "
                  f"evidence {','.join(EVIDENCE)} passed")
