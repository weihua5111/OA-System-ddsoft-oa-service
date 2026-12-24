"""Executable E2E / Parity / Security / Trace / Perf-smoke acceptance for D8.

E-E2E runs the D8 Java service tests (re-running them when surefire reports are
missing or stale) and maps each executed testcase to its contract scenario.
E-PARITY resolves classic routes against the real frontend route tables and
verifies the Agent and classic surfaces share one Action Port / Service.
"""
from __future__ import annotations

import os
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

from bypass_scan import build_scan
from common import dump_json, load_json, repo_root
from spec_lint import lint_spec

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"

TASKS = {
    "D8-01-01": {
        "feature": "D8-CONTENT-CENTER",
        "suite": "d8-content-center",
        "controller": "D8ContentGovernanceController.java",
        "port": "D8ContentActionPort.java",
        "service": "D8ContentActionService.java",
        "test_class": "D8ContentActionServiceTest",
        "ui_schema": "spec/ui/d8-content-center.json",
        "parity": "ui-parity/d8/d8-content-center/d8-content-center.yaml",
        "scope": "信息中心/新闻/公告/轮播/栏目",
        "scenarios": {
            "aiDraftShouldStayDraftAndEmitEvent": "AI 草稿不自动发布并发 D8ContentDrafted",
            "xssScriptShouldBeBlocked": "XSS 脚本内容被拦截",
            "aiPublishShouldBeRejected": "AI 直接发布被拒绝",
            "humanReviewShouldPublishAndEmitEvent": "人工审核发布并写 Outbox",
            "duplicateRequestKeyShouldReturnExisting": "request_key 幂等返回既有记录",
        },
    },
    "D8-02-01": {
        "feature": "D8-COMMUNITY",
        "suite": "d8-community-moderation",
        "controller": "D8CommunityGovernanceController.java",
        "port": "D8CommunityActionPort.java",
        "service": "D8CommunityActionService.java",
        "test_class": "D8CommunityActionServiceTest",
        "ui_schema": "spec/ui/d8-community-moderation.json",
        "parity": "ui-parity/d8/d8-community-moderation/d8-community-moderation.yaml",
        "scope": "社区/投票/活动/积分",
        "scenarios": {
            "sensitiveReasonShouldForceReject": "敏感内容强制驳回",
            "appealShouldRequireRejectedRecord": "驳回记录方可申诉",
            "pointsAdjustShouldBeBounded": "积分调整受边界约束",
            "duplicateRequestKeyShouldReturnExistingLedger": "积分流水 request_key 幂等",
        },
    },
    "D8-03-01": {
        "feature": "D8-QA-BOUNTY",
        "suite": "d8-qa-bounty",
        "controller": "D8QaGovernanceController.java",
        "port": "D8QaActionPort.java",
        "service": "D8QaActionService.java",
        "test_class": "D8QaActionServiceTest",
        "ui_schema": "spec/ui/d8-qa-bounty.json",
        "parity": "ui-parity/d8/d8-qa-bounty/d8-qa-bounty.yaml",
        "scope": "问答/悬赏/评论/邀请",
        "scenarios": {
            "aiDraftShouldBeLabeledAndScored": "AI 回答草稿带显式标识与重复度评分",
            "xssDraftShouldBeBlocked": "回答草稿 XSS 拦截",
            "settledQuestionShouldRejectSecondBounty": "悬赏单次结算拒绝重复发放",
            "adoptShouldEmitAdoptAndBountyEvents": "采纳与结算事件写入 Outbox",
        },
    },
    "D8-04-01": {
        "feature": "D8-EXAM-LEARNING",
        "suite": "d8-exam-learning",
        "controller": "D8ExamGovernanceController.java",
        "port": "D8ExamActionPort.java",
        "service": "D8ExamActionService.java",
        "test_class": "D8ExamActionServiceTest",
        "ui_schema": "spec/ui/d8-exam-learning.json",
        "parity": "ui-parity/d8/d8-exam-learning/d8-exam-learning.yaml",
        "scope": "学院/培训/考试/题库/阅卷",
        "scenarios": {
            "aiGradeShouldStaySuggestionOnly": "AI 评分仅作建议不发布成绩",
            "humanReviewShouldPublishWithDelta": "人工复核记录分差并发布",
            "flaggedSheetShouldBlockReview": "作弊标记冻结成绩复核",
            "scoreOutOfRangeShouldBeRejected": "越界分数被拒绝",
        },
    },
    "D8-05-01": {
        "feature": "D8-KNOWLEDGE-POLICY",
        "suite": "d8-knowledge-policy",
        "controller": "D8KnowledgeGovernanceController.java",
        "port": "D8KnowledgeActionPort.java",
        "service": "D8KnowledgeActionService.java",
        "test_class": "D8KnowledgeActionServiceTest",
        "ui_schema": "spec/ui/d8-knowledge-policy.json",
        "parity": "ui-parity/d8/d8-knowledge-policy/d8-knowledge-policy.yaml",
        "scope": "笔记/知识库/制度知识沉淀",
        "scenarios": {
            "draftShouldBePrivateAndRejectScript": "个人笔记隐私隔离并拦截脚本",
            "registerShouldRequireSourceTrace": "知识登记强制来源与版本可追溯",
            "registerShouldPersistTraceAndEvent": "来源追溯落库并写 Outbox",
            "expireShouldRejectNonOwner": "非所有者不得标记过期",
        },
    },
}

ENVELOPE_FIELDS = ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"]
SEC_METHOD_TOKENS = ("xss", "blocked", "private", "owner", "bounded", "duplicate", "reject", "flag")


def _web_root(root: Path) -> Path:
    env = os.environ.get("DDSOFT_WEB_ROOT")
    return Path(env).resolve() if env else root.parent / "ddsoft-oa-web"


def _frontend_routes(web_root: Path) -> str:
    return "\n".join(
        p.read_text(encoding="utf-8", errors="replace")
        for p in (web_root / "src/router/elegant/routes.ts",
                  web_root / "src/router/routes/index.ts")
        if p.is_file()
    )


def _ensure_unit_reports(root: Path, class_names: list[str]) -> bool:
    reports = [root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{name}.xml" for name in class_names]
    sources = [root / TEST / f"{name}.java" for name in class_names]
    fresh = all(r.exists() and all(r.stat().st_mtime >= s.stat().st_mtime for s in sources)
                for r, s in zip(reports, sources))
    if fresh:
        return True
    cmd = ["mvn", "-o", "-q", "jacoco:prepare-agent", "surefire:test",
           "-pl", "flowengine-modules/flowengine-system",
           "-Dtest=" + ",".join(class_names), "-DfailIfNoTests=false"]
    proc = subprocess.run(cmd, cwd=str(root), capture_output=True, text=True,
                          encoding="utf-8", errors="replace")
    return proc.returncode == 0 and all(r.exists() for r in reports)


def _parse_suite(root: Path, test_class: str) -> dict:
    path = root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{test_class}.xml"
    if not path.exists():
        return {"exists": False, "tests": 0, "failures": 0, "errors": 0, "methods": []}
    node = ET.parse(path).getroot()
    return {
        "exists": True,
        "tests": int(node.attrib.get("tests", 0)),
        "failures": int(node.attrib.get("failures", 0)),
        "errors": int(node.attrib.get("errors", 0)),
        "methods": [tc.attrib.get("name", "") for tc in node.iter("testcase")],
    }


def _parse_yaml_cases(path: Path) -> list[dict]:
    """Minimal reader for the flat parity YAML format used under ui-parity/d8."""
    cases: list[dict] = []
    current: dict | None = None
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if line.startswith("- id:"):
            current = {"id": line.split(":", 1)[1].strip()}
            cases.append(current)
        elif current is not None and ":" in line and not line.startswith("#"):
            key, value = line.split(":", 1)
            key, value = key.strip(), value.strip().strip('"')
            if key in ("classic", "agentAction"):
                current[key] = value
            elif key == "assert":
                current["assert"] = [v.strip().strip('"') for v in value.strip("[]").split(",")]
    return cases


def _check_e2e(root: Path, task: str, cfg: dict, suite: dict) -> tuple[bool, dict]:
    errors: list[str] = []
    expected_scenarios = cfg["scenarios"]
    methods = set(suite["methods"])
    steps = []
    for method, description in expected_scenarios.items():
        ok = method in methods and suite["failures"] == 0 and suite["errors"] == 0
        if not ok:
            errors.append(f"scenario not executed or failed: {method}")
        steps.append({"method": method, "scenario": description, "ok": ok})
    ok = suite["exists"] and suite["tests"] >= len(expected_scenarios) and not errors
    return ok, {"check": "E-E2E", "scope": cfg["scope"], "executed": True,
                "testClass": cfg["test_class"], "tests": suite["tests"],
                "failures": suite["failures"], "errors": suite["errors"],
                "steps": steps, "errors": errors,
                "status": "passed" if ok else "failed"}


def _check_parity(root: Path, cfg: dict, actions: dict[str, dict], routes: str) -> tuple[bool, dict]:
    errors: list[str] = []
    ui = load_json(root / cfg["ui_schema"])
    fallback = (ui.get("fallback") or {}).get("classicRoute", "")
    if not fallback or f"path: '{fallback}'" not in routes and f'path: "{fallback}"' not in routes:
        errors.append(f"classicRoute not registered in frontend routes: {fallback}")
    if (ui.get("bindings") or {}).get("fallback") != fallback:
        errors.append("ui_schema bindings.fallback mismatch")
    for binding, action in (ui.get("bindings") or {}).items():
        if binding != "fallback" and action not in actions:
            errors.append(f"ui_schema binding {binding} -> unknown action {action}")
    for comp in ui.get("components", []):
        for ref in ([comp.get("source")] if comp.get("source") else []) + list(comp.get("actions", [])):
            if ref and ref not in actions:
                errors.append(f"ui_schema component references unknown action {ref}")

    parity_path = root / cfg["parity"]
    cases = _parse_yaml_cases(parity_path)
    if len(cases) < 3:
        errors.append(f"parity suite has fewer than 3 cases: {len(cases)}")
    for case in cases:
        classic = case.get("classic", "")
        if classic != fallback:
            errors.append(f"{case['id']} classic route {classic} != ui_schema fallback {fallback}")
        action = case.get("agentAction", "")
        if action not in actions:
            errors.append(f"{case['id']} unknown agentAction {action}")
        for item in case.get("assert", []):
            if item.startswith("event_") and item != "event_present":
                event = item[len("event_"):]
                if not (root / "spec/events" / f"{event}.json").exists():
                    errors.append(f"{case['id']} unknown event {event}")

    ctrl = (root / SYSTEM / "controller/system" / cfg["controller"]).read_text(encoding="utf-8")
    service = (root / SYSTEM / "service/impl" / cfg["service"]).read_text(encoding="utf-8")
    port_name = cfg["port"]
    port = (root / SYSTEM / "service" / port_name).read_text(encoding="utf-8")
    if f"private final {port_name[:-5]} port;" not in ctrl:
        errors.append("controller does not delegate to shared Action Port")
    if "org.springframework.web.bind.annotation" not in ctrl:
        errors.append("controller missing Spring bindings")
    if "support.appendEvent(" not in service:
        errors.append("service does not emit Outbox events")
    ok = not errors
    return ok, {"check": "E-PARITY", "classicRoute": fallback, "sharedPort": port_name,
                "parityCases": len(cases), "uiSchema": cfg["ui_schema"],
                "paritySuite": cfg["parity"], "errors": errors,
                "status": "passed" if ok else "failed"}


def _check_security(root: Path, cfg: dict, suite: dict, actions: dict[str, dict],
                    permissions: set[str], scan: dict, lint: dict) -> tuple[bool, dict]:
    errors: list[str] = []
    d8_violations = [v for v in scan["violations"] if "D8" in v or "d8" in v]
    external_drift = [v for v in scan["violations"] if v not in d8_violations]
    if d8_violations:
        errors.extend(d8_violations)
    if not lint["ok"]:
        errors.extend(lint["errors"])
    ctrl = (root / SYSTEM / "controller/system" / cfg["controller"]).read_text(encoding="utf-8")
    mappings = re.findall(r"@(?:Get|Post|Put|Delete)Mapping", ctrl)
    checks = re.findall(r"@SaCheckPermission", ctrl)
    if not mappings or len(checks) < len(mappings):
        errors.append(f"controller permission annotation coverage {len(checks)}/{len(mappings)}")
    for _, action in actions.items():
        if not action["action"].startswith("d8."):
            continue
        missing = [p for p in action.get("permissions", []) if p not in permissions]
        if missing:
            errors.append(f"{action['action']} unregistered permissions {missing}")
    sec_cases = [m for m in suite["methods"]
                 if any(tok in m.lower() for tok in SEC_METHOD_TOKENS)]
    if len(sec_cases) < 2:
        errors.append(f"only {len(sec_cases)} security-relevant testcases executed")
    ok = not errors
    return ok, {"check": "E-SEC", "bypassViolations": len(d8_violations),
                "externalBypassDrift": len(external_drift),
                "permissionAnnotations": f"{len(checks)}/{len(mappings)}",
                "securityTestcases": sec_cases, "errors": errors,
                "status": "passed" if ok else "failed"}


def _check_trace(root: Path, cfg: dict, event_ids: set[str]) -> tuple[bool, dict]:
    errors: list[str] = []
    service = (root / SYSTEM / "service/impl" / cfg["service"]).read_text(encoding="utf-8")
    support = (root / SYSTEM / "service/impl/D8ActionSupport.java").read_text(encoding="utf-8")
    emitted = sorted(set(re.findall(r'support\.appendEvent\("([A-Za-z0-9_]+)"', service)))
    if not emitted:
        errors.append("no Outbox event emitted by service")
    for event in emitted:
        if event not in event_ids:
            errors.append(f"emitted event not registered: {event}")
    for field in ENVELOPE_FIELDS:
        if field not in support:
            errors.append(f"Outbox envelope missing {field}")
    if "outboxMapper.insert(box)" not in support:
        errors.append("Outbox persistence call missing")
    ok = not errors
    return ok, {"check": "E-TRACE", "outboxTable": "sys_event_outbox",
                "events": emitted, "envelope": ENVELOPE_FIELDS, "errors": errors,
                "status": "passed" if ok else "failed"}


def _check_perf(root: Path, task: str, actions: dict[str, dict]) -> tuple[bool, dict]:
    from d8_eval_router import classify
    perf = load_json(root / "spec/perf" / f"{TASKS[task]['suite']}.json")
    local_actions = {a: m for a, m in actions.items()
                     if a.startswith("d8.") and task.split("-")[1] in a.replace(".", "-")}
    if not local_actions:
        prefix = {"D8-01-01": "d8.content.", "D8-02-01": "d8.community.",
                  "D8-03-01": "d8.qa.", "D8-04-01": "d8.exam.",
                  "D8-05-01": "d8.knowledge."}[task]
        local_actions = {a: m for a, m in actions.items() if a.startswith(prefix)}
    samples: list[float] = []
    start = time.perf_counter()
    for i in range(500):
        t0 = time.perf_counter_ns()
        classify("按栏目筛选并保留审计记录", local_actions)
        samples.append((time.perf_counter_ns() - t0) / 1_000_000)
    samples.sort()
    p95 = samples[int(round((len(samples) - 1) * 0.95))]
    p99 = samples[-1]
    budget_query = next((s for s in perf.get("steps", []) if s.get("name") == "query"), {})
    p95_budget = float(budget_query.get("p95_ms", 300))
    p99_budget = float(budget_query.get("p99_ms", 800))
    ok = p95 <= p95_budget and p99 <= p99_budget
    return ok, {
        "check": "E-PERF",
        "scope": "offline contract routing smoke; live 5000-concurrency load test not executed",
        "iterations": len(samples),
        "p95_ms": round(p95, 6), "p99_ms": round(p99, 6),
        "budget_p95_ms": p95_budget, "budget_p99_ms": p99_budget,
        "elapsed_ms": round((time.perf_counter() - start) * 1000, 3),
        "status": "passed" if ok else "failed",
    }


def run_task(root: Path, task: str, *, unit_ready: bool = False) -> dict[str, dict]:
    cfg = TASKS[task]
    if not unit_ready:
        _ensure_unit_reports(root, [cfg["test_class"]])
    suite = _parse_suite(root, cfg["test_class"])
    actions = {d["action"]: d for d in (load_json(p) for p in (root / "spec/actions").glob("*.json"))}
    permissions = {e["permission"] for e in load_json(root / "spec/permissions/registry.json")["permissions"]}
    event_ids = {load_json(p)["event"] for p in (root / "spec/events").glob("*.json")}
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    lint = lint_spec(root / "spec")
    routes = _frontend_routes(_web_root(root))

    checks = {
        "e_e2e": _check_e2e(root, task, cfg, suite),
        "e_parity": _check_parity(root, cfg, actions, routes),
        "e_sec": _check_security(root, cfg, suite, actions, permissions, scan, lint),
        "e_trace": _check_trace(root, cfg, event_ids),
        "e_perf": _check_perf(root, task, actions),
    }
    out = root / "evidence" / task
    results: dict[str, dict] = {}
    for name, (ok, payload) in checks.items():
        payload["task"] = task
        payload["verifiedAt"] = datetime.now().astimezone().isoformat(timespec="seconds")
        dump_json(out / f"{name}.json", payload)
        results[name] = payload
    return results


def main() -> int:
    import argparse
    parser = argparse.ArgumentParser(description="Run executable D8 E2E/Parity acceptance")
    parser.add_argument("--task", default=None, choices=list(TASKS))
    args = parser.parse_args()
    root = repo_root()
    tasks = [args.task] if args.task else list(TASKS)
    all_ok = True
    for task in tasks:
        results = run_task(root, task)
        ok = all(r["status"] == "passed" for r in results.values())
        all_ok = all_ok and ok
        print(f"[d8-e2e] {task}: {'PASS' if ok else 'FAIL'} " +
              " ".join(f"{k}={v['status']}" for k, v in results.items()))
        for name, payload in results.items():
            if payload.get("errors"):
                print(f"  {name} errors: {payload['errors']}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
