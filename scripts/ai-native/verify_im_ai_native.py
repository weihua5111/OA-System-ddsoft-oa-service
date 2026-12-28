#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""IM AI 原生任务 D2-06-02～D2-06-06 的统一 verifier（真实契约+运行证据校验）。"""
from __future__ import annotations

import json
from pathlib import Path

from spec_lint import lint_spec


def _load(path: Path) -> dict | None:
    if not path.is_file():
        return None
    try:
        return json.loads(path.read_text(encoding="utf-8-sig"))
    except (ValueError, OSError):
        return None


def _feature(root: Path) -> dict:
    records = json.loads((root / "spec/features/registry.json").read_text(encoding="utf-8-sig"))
    return next((r for r in records if r.get("feature_id") == "D2-IM"), {})


def _evidence(root: Path, task: str, name: str) -> dict:
    return _load(root / "evidence" / task / f"{name}.json") or {}


def _checks(errors: list[str], pairs: list[tuple[bool, str]]) -> tuple[bool, str]:
    for cond, msg in pairs:
        if not cond:
            errors.append(msg)
    return (not errors, "; ".join(errors) if errors else "IM AI 原生契约与运行证据校验全部通过")


def verify_im_02(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    lint = lint_spec(root / "spec")
    if not lint.get("ok"):
        errors.append("spec-lint 未通过")
    obj = _load(root / "spec/ontology/D2ImMessage.json") or {}
    props = {p.get("name"): p for p in obj.get("properties", [])}
    feature = _feature(root)
    gates = feature.get("gates", {})
    pairs = [
        (bool(obj.get("transitions")), "D2ImMessage 缺少状态迁移"),
        (props.get("content", {}).get("pii") is True, "D2ImMessage.content 未标记 pii"),
        (obj.get("context_providers") == ["im.conversation.context"], "ContextProvider 未登记"),
        (all((root / "spec/constitution/im-memory-knowledge-governance.md").is_file()
             for _ in [0]), "N-07 治理声明缺失"),
        (all(gates.get(g, {}).get("status") == "passed" for g in ("N-06", "N-07", "N-16")),
         "N-06/N-07/N-16 未全部 passed"),
        (_evidence(root, "D2-06-02", "e_sec").get("status") == "passed", "E-SEC 证据缺失或失败"),
        (_evidence(root, "D2-06-02", "e_trace").get("status") == "passed", "E-TRACE 证据缺失或失败"),
    ]
    for metric in ("im.conversation.message_count", "im.reply.draft.count", "im.sensitive.intercept_count"):
        pairs.append(((root / f"spec/ontology/metrics/{metric}.json").is_file(), f"缺少指标 {metric}"))
    for glossary in ("im_conversation_summary", "im_reply_draft", "im_sensitive_intercept"):
        pairs.append(((root / f"spec/ontology/glossary/{glossary}.json").is_file(), f"缺少术语 {glossary}"))
    for rule in ("im.todo.extraction", "im.reply.no_auto_send", "im.sensitive.block"):
        pairs.append(((root / f"spec/ontology/rules/{rule}.json").is_file(), f"缺少规则 {rule}"))
    return _checks(errors, pairs)


def verify_im_03(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    actions = ("im.conversation.context", "im.conversation.summary", "im.message.todo.extract",
               "im.message.sensitive.check", "im.reply.draft")
    pairs: list[tuple[bool, str]] = []
    for action in actions:
        pairs.append(((root / f"spec/actions/{action}.json").is_file(), f"缺少 Action Manifest {action}"))
        pairs.append(((root / f"spec/policies/{action}.json").is_file(), f"缺少 Policy {action}"))
        pairs.append(((root / f"spec/schema/action/{action}.input.json").is_file(), f"缺少输入 Schema {action}"))
        pairs.append(((root / f"spec/schema/action/{action}.output.json").is_file(), f"缺少输出 Schema {action}"))
    for rel in (
        "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ImAiNativeActionService.java",
        "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/ImAiNativeGovernanceController.java",
        "flowengine-server/src/main/java/org/flowengine/web/service/ImAiNativeActionExtension.java",
    ):
        pairs.append(((root / rel).is_file(), f"缺少实现 {rel}"))
    for name in ("e_eval", "e_sec", "e_parity", "e_trace", "e_perf"):
        pairs.append((_evidence(root, "D2-06-03", name).get("status") == "passed", f"D2-06-03 {name} 未通过"))
    return _checks(errors, pairs)


def verify_im_04(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    web = root.parent / "ddsoft-oa-web"
    files = (
        "src/types/api/im-ai-native.ts",
        "src/service/api/im-ai-native.ts",
        "src/views/_business/im/im/components/ImAiNativeBar.vue",
    )
    pairs: list[tuple[bool, str]] = [((web / rel).is_file(), f"缺少前端文件 {rel}") for rel in files]
    chat = (web / "src/views/wecom/components/wecom-chat.vue").read_text(encoding="utf-8") \
        if (web / "src/views/wecom/components/wecom-chat.vue").is_file() else ""
    pairs.append(("ImAiNativeBar" in chat and "@handoff" in chat, "/wecom 未接入 ImAiNativeBar 与人工接手"))
    e2e = _load(web / "docs/ai-native/evidence/D2-06-04/e2e-im-ai-native.json") or {}
    pairs.append((e2e.get("total", 0) >= 10 and e2e.get("passed") == e2e.get("total"),
                  "前端浏览器 E2E 未全通过"))
    summary = _load(web / "docs/ai-native/evidence/D2-06-04/summary.json") or {}
    pairs.append((summary.get("status") == "PASS", "前端交付证据包 summary.json 未 PASS"))
    ok, detail = _checks(errors, pairs)
    out = root / "evidence" / "D2-06-04" / "e_e2e_frontend.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({
        "status": "passed" if ok else "failed",
        "source": "ddsoft-oa-web/docs/ai-native/evidence/D2-06-04/e2e-im-ai-native.json",
        "task": "D2-06-04",
        "total": e2e.get("total"),
        "passed": e2e.get("passed"),
        "failed": e2e.get("failed"),
        "deliverySummary": "ddsoft-oa-web/docs/ai-native/evidence/D2-06-04/summary.json",
        "deliveryStatus": summary.get("status"),
        "detail": detail,
        "measurement": "真实浏览器 E2E（/wecom + 真实 8083），由 verify_im_04 读取并登记"
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return ok, detail


def verify_im_05(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    report = _evidence(root, "D2-06-05", "eval-report")
    sec = _evidence(root, "D2-06-05", "e_sec")
    perf = _evidence(root, "D2-06-05", "e_perf")
    parity = _evidence(root, "D2-06-05", "e_parity")
    trace = _evidence(root, "D2-06-05", "e_trace")
    pairs = [
        (report.get("cases") == 60 and report.get("pass_rate") == 1.0, "Golden Set 未达 60/60"),
        (sec.get("bypassViolations") == 0, "E-SEC 存在越权/注入绕过"),
        (perf.get("status") == "passed", "E-PERF 未通过"),
        (parity.get("consistent") is True, "E-PARITY 双轨不一致"),
        (trace.get("passed") is True, "E-TRACE Outbox 校验未通过"),
        ((root / "ui-parity/d2/d2-im.yaml").is_file(), "UI Parity 用例缺失"),
    ]
    return _checks(errors, pairs)


def verify_im_06(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    drill = _evidence(root, "D2-06-06", "gate-drill")
    shadow = _evidence(root, "D2-06-06", "shadow-compare")
    gate = _evidence(root, "D2-06-06", "gate-state")
    cfg = (root / "flowengine-server/src/main/resources/application-dev.yml").read_text(encoding="utf-8")
    scenarios = drill.get("scenarios", [])
    pairs = [
        (drill.get("status") == "passed" and len(scenarios) == 2
         and all(s.get("passed") for s in scenarios), "G0/一键关闭真实启动演练未通过"),
        (drill.get("rolledBackWithinWindow") is True, "5 分钟回滚窗口未满足"),
        (shadow.get("shadow", {}).get("consistent") is True, "影子对比存在差异"),
        (gate.get("governance", {}).get("stage") == "G1", "当前门控不是 G1"),
        ("im.message.send" in gate.get("governance", {}).get("disabledActions", []),
         "im.message.send 未列入禁止动作"),
        ("im:\n  ai-native:" in cfg and "IM_AI_NATIVE_ENABLED" in cfg
         and "IM_AI_NATIVE_STAGE" in cfg and "disabled-actions:" in cfg,
         "分级开关配置缺失"),
    ]
    return _checks(errors, pairs)


def verify_im_07(root: Path) -> tuple[bool, str]:
    """N-10 自主智能体：Agent Manifest、真实大模型评测、安全、轨迹与前端 E2E。"""
    errors: list[str] = []
    web = root.parent / "ddsoft-oa-web"
    feature = _feature(root)
    agent = _load(root / "spec/agents/im-ai-assistant.json") or {}
    suite = _load(root / "spec/evals/im-ai-assistant/cases.json") or {}
    e_agent = _evidence(root, "D2-06-07", "e_agent")
    e_eval = _evidence(root, "D2-06-07", "e_eval")
    e_sec = _evidence(root, "D2-06-07", "e_sec")
    e_trace = _evidence(root, "D2-06-07", "e_trace")
    e_envelope = _evidence(root, "D2-06-07", "e_trace_envelope")
    g2 = _evidence(root, "D2-06-07", "g2-readiness")
    web_e2e = _load(web / "docs/ai-native/evidence/D2-06-07/e2e-im-agent.json") or {}
    type_gap = _load(web / "docs/ai-native/evidence/D2-06-07/type-baseline-gap.json") or {}
    web_pass = web_e2e.get("total", 0) >= 8 and web_e2e.get("passed") == web_e2e.get("total")
    pairs: list[tuple[bool, str]] = [
        (bool(agent.get("agent") or agent.get("agentId") or agent.get("code") or agent.get("id")),
         "Agent Manifest 缺少标识"),
        (len(suite.get("cases") or []) >= 12, "Agent Golden Set 少于 12 条"),
        ("agent" in feature.get("ai_native", {}).get("entry", []), "D2-IM.ai_native.entry 未登记 agent"),
        (feature.get("gates", {}).get("N-10", {}).get("status") == "passed", "N-10 未 passed"),
        ((root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ImAutonomousAgentService.java").is_file(),
         "缺少 ImAutonomousAgentService"),
        (e_agent.get("status") == "passed", "E-AGENT 证据缺失或失败"),
        (e_eval.get("pass_rate") == 1.0 and e_eval.get("liveModelCalls", 0) > 0, "Agent Golden Set 未达真实大模型全通过"),
        (e_sec.get("status") == "passed" and e_sec.get("bypassViolations") == 0, "E-SEC 智能体安全红队有绕过"),
        (e_trace.get("status") == "passed" and e_trace.get("maxToolCalls", 0) >= 1, "E-TRACE 自主工具调用轨迹证据不足"),
        (e_agent.get("g0", {}).get("status") == "passed", "G0 只读态智能体约束未验证"),
        (e_envelope.get("status") == "passed" and e_envelope.get("digestOnly") == 0
         and e_envelope.get("envelopeMatched", 0) > 0, "Outbox 新事件 envelope 修复未验证"),
        (g2.get("status") == "passed" and g2.get("g2OpenedByDefault") is False
         and all(c.get("passed") for c in (g2.get("scenario", {}).get("checks") or [])),
         "G2 准出演练未通过或默认开放了 G2"),
        (type_gap.get("status") == "known_baseline"
         and (type_gap.get("incrementalGate") or {}).get("status") == "PASS"
         and (type_gap.get("incrementalGate") or {}).get("targetErrors") == 0,
         "前端类型基线边界未如实登记或增量定点检查未通过"),
        (web_pass, "前端真实浏览器智能体 E2E 未全通过"),
    ]
    ok, detail = _checks(errors, pairs)
    out = root / "evidence" / "D2-06-07" / "e_e2e_frontend.json"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(json.dumps({
        "status": "passed" if web_pass else "failed",
        "source": "ddsoft-oa-web/docs/ai-native/evidence/D2-06-07/e2e-im-agent.json",
        "task": "D2-06-07",
        "total": web_e2e.get("total"),
        "passed": web_e2e.get("passed"),
        "failed": web_e2e.get("failed"),
        "measurement": "真实浏览器 E2E（/wecom + 真实 dashscope 模型），由 verify_im_07 读取并登记"
    }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return ok, detail
