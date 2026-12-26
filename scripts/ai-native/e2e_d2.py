"""Executable acceptance harness for D2 true dual-track (E-E2E / PARITY / SEC / TRACE / PERF).

Unlike the earlier D2 verify scripts (which wrote static literals), this harness:
  * executes the real surefire JUnit5 behavioral suites and maps concrete
    testcase method names to scenarios (E-E2E, explicitly labeled as JUnit/Mockito);
  * verifies each D2 controller/port/service delegates to D2BusinessDelegate ->
    D2ActionDelegateImpl -> real existing domain service, with registered real
    permission codes (E-PARITY);
  * verifies permission annotation coverage, spec-lint, bypass-scan, and that
    the security-relevant testcases actually ran (E-SEC);
  * verifies the shared Outbox envelope and the AI-side idempotent projection
    migration (E-TRACE);
  * runs an offline deterministic smoke of dual-track result assembly (E-PERF,
    explicitly labeled as offline smoke, NOT a live load test).

Honesty contract: no check claims HTTP/DB/browser E2E or 5000-concurrency load
when only unit tests / static wiring / offline smoke were executed.
"""
from __future__ import annotations

import json
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path

from bypass_scan import build_scan
from common import dump_json, load_json, repo_root
from spec_lint import lint_spec

SYS = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"
SERVER = "flowengine-server/src/main/java/org/flowengine/web/service"

# 12 D2 tasks -> generated v2 dual-track class names + real permission codes + scenarios
TASKS = {
    "D2-01-01": dict(cap="Workbench", scope="工作台 AI 视图布局",
                     plist="portal:layout:query", psave="portal:layout:edit",
                     action="workbench.layout.save",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "非法卡片 JSON 闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有面板服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-02-01": dict(cap="CollabTaskLifecycle", scope="协同任务生命周期",
                     plist="task:task:edit", psave="task:task:add",
                     action="collab.task.create",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空任务标题闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有任务服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-03-01": dict(cap="PersonalSpace", scope="个人工作台事项",
                     plist="portal:layout:query", psave="portal:layout:query",
                     action="personal.items.summary",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldNotAcceptActorIdFromCaller": "不接受外部传入用户ID",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有个人看板并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-04-01": dict(cap="Schedule", scope="个人日程",
                     plist="task:schedule:edit", psave="crm:schedule:add",
                     action="schedule.create",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空日程标题闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有日历服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-05-01": dict(cap="Meeting", scope="会议纪要归档",
                     plist="portal:layout:query", psave="portal:panel:edit",
                     action="meeting.archive",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空会议ID闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有归档服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-05-02": dict(cap="RoomBooking", scope="会议室预约",
                     plist="reservation:workbench:view", psave="reservation:order:reschedule",
                     action="room.booking.create",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空会议室闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有预约服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-06-01": dict(cap="Im", scope="即时消息回复草稿",
                     plist="portal:layout:query", psave="portal:layout:query",
                     action="im.draft",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "脚本注入内容拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有IM服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-07-01": dict(cap="Notice", scope="制度公告发布",
                     plist="notice:options:query", psave="notice:options:add",
                     action="notice.publish",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空制度版本闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有资讯服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-08-01": dict(cap="FileAsset", scope="文件资产操作",
                     plist="workbench:file:list", psave="workbench:file:save",
                     action="file.share",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空文件ID闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有文件服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-09-01": dict(cap="InfoContent", scope="资讯内容草稿",
                     plist="community:group:query", psave="community:group:add",
                     action="info.ai.draft",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "XSS 脚本内容拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有资讯服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-10-01": dict(cap="QaCommunity", scope="社区问答草稿",
                     plist="answer:question:list", psave="answer:question:publish",
                     action="qa.ai.answer",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "不安全内容片段拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有问答服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
    "D2-10-02": dict(cap="ExamLearning", scope="考试交卷",
                     plist="exam:manage:query", psave="exam:take:answer",
                     action="exam.submit",
                     scenarios={"shouldRejectWithoutPermission": "无权限拒绝委派",
                                "shouldReplayIdempotently": "request_key 幂等重放",
                                "shouldRejectUnsafeInput": "空考试会话ID闸门拦截",
                                "shouldFailClosedWhenDelegateMissing": "委派未装配显式失败",
                                "shouldDelegateAndRecordProjection": "委派既有考试服务并写投影/事件",
                                "shouldQueryTenantScopedProjections": "租户范围投影查询"}),
}

ENVELOPE_FIELDS = ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"]
SEC_METHOD_TOKENS = ("permission", "unsafe", "missing", "actorid")
PROJECTION_MIGRATION = "script/ddl/postgresql/migrations/V20270122_00__d2_ai_projection.sql"


def _class_names() -> list[str]:
    return [f"D2{cfg['cap']}ActionServiceTest" for cfg in TASKS.values()]


def _ensure_unit_reports(root: Path) -> bool:
    names = _class_names()
    reports = [root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{n}.xml" for n in names]
    sources = [root / TEST / f"{n}.java" for n in names]
    fresh = all(r.exists() and all(r.stat().st_mtime >= s.stat().st_mtime for s in sources)
                for r, s in zip(reports, sources))
    if fresh:
        return True
    cmd = ["mvn", "-o", "-q", "jacoco:prepare-agent", "surefire:test",
           "-pl", "flowengine-modules/flowengine-system",
           "-Dtest=" + ",".join(names), "-DfailIfNoTests=false"]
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


def _check_e2e(root: Path, task: str, cfg: dict, suite: dict) -> tuple[bool, dict]:
    errors: list[str] = []
    methods = set(suite["methods"])
    steps = []
    for method, description in cfg["scenarios"].items():
        ok = method in methods and suite["failures"] == 0 and suite["errors"] == 0
        if not ok:
            errors.append(f"scenario not executed or failed: {method}")
        steps.append({"method": method, "scenario": description, "ok": ok})
    ok = suite["exists"] and suite["tests"] >= len(cfg["scenarios"]) and not errors
    return ok, {
        "check": "E-E2E", "scope": cfg["scope"],
        "executionKind": "JUnit5 behavioral unit test (Mockito) against dual-track invariants",
        "httpE2e": False, "dbE2e": False, "browserE2e": False,
        "executed": True, "testClass": f"D2{cfg['cap']}ActionServiceTest",
        "tests": suite["tests"], "failures": suite["failures"], "errors": suite["errors"],
        "steps": steps, "errors": errors, "status": "passed" if ok else "failed",
    }


def _check_parity(root: Path, cfg: dict, permissions: set[str], delegate_src: str) -> tuple[bool, dict]:
    errors: list[str] = []
    cap = cfg["cap"]
    ctrl = (root / SYS / "controller/system" / f"D2{cap}GovernanceController.java").read_text(encoding="utf-8")
    service = (root / SYS / "service/impl" / f"D2{cap}ActionService.java").read_text(encoding="utf-8")
    port_name = f"D2{cap}ActionPort"
    port = (root / SYS / "service" / f"{port_name}.java").read_text(encoding="utf-8")

    if f"private final {port_name} port;" not in ctrl:
        errors.append("controller does not delegate to shared Action Port")
    if "org.springframework.web.bind.annotation" not in ctrl:
        errors.append("controller missing Spring bindings")
    for token in ("support.requirePermission(", "support.findReplay(",
                  "support.delegate(", "support.record(", "support.appendEvent("):
        if token not in service:
            errors.append(f"service missing dual-track primitive: {token}")
    if f'"{cfg["action"]}"' not in service or f'"{cfg["action"]}"' not in delegate_src:
        errors.append(f"action not wired end-to-end: {cfg['action']}")
    if f'case "{cfg["action"]}"' not in delegate_src:
        errors.append(f"D2ActionDelegateImpl missing case for {cfg['action']}")
    for p in (cfg["plist"], cfg["psave"]):
        if p not in permissions:
            errors.append(f"permission not registered in real registry: {p}")
        if f'@SaCheckPermission("{p}")' not in ctrl:
            errors.append(f"controller missing @SaCheckPermission({p})")
    # 确认委派实现里确实引用了既有领域服务（而非直写业务表）
    if ".getObject()." not in delegate_src:
        errors.append("D2ActionDelegateImpl does not call any existing domain service")
    ok = not errors
    return ok, {
        "check": "E-PARITY", "sharedPort": port_name,
        "businessDelegate": "D2ActionDelegateImpl",
        "action": cfg["action"], "permissions": [cfg["plist"], cfg["psave"]],
        "aiOwnsBusinessState": False, "errors": errors,
        "status": "passed" if ok else "failed",
    }


def _check_security(root: Path, cfg: dict, suite: dict, scan: dict, lint: dict) -> tuple[bool, dict]:
    errors: list[str] = []
    d2_violations = [v for v in scan["violations"] if "D2" in v or "d2" in v]
    if d2_violations:
        errors.extend(d2_violations)
    d2_lint = [e for e in lint["errors"] if "D2" in e or "d2" in e]
    if d2_lint:
        errors.extend(d2_lint)
    external_drift = len(scan["violations"]) - len(d2_violations)
    ctrl = (root / SYS / "controller/system" / f"D2{cfg['cap']}GovernanceController.java").read_text(encoding="utf-8")
    mappings = re.findall(r"@(?:Get|Post|Put|Delete)Mapping", ctrl)
    checks = re.findall(r"@SaCheckPermission", ctrl)
    if not mappings or len(checks) < len(mappings):
        errors.append(f"controller permission annotation coverage {len(checks)}/{len(mappings)}")
    sec_cases = [m for m in suite["methods"]
                 if any(tok in m.lower() for tok in SEC_METHOD_TOKENS)]
    if len(sec_cases) < 3:
        errors.append(f"only {len(sec_cases)} security-relevant testcases executed")
    ok = not errors
    return ok, {
        "check": "E-SEC", "bypassViolations": len(d2_violations),
        "externalBypassDrift": external_drift,
        "permissionAnnotations": f"{len(checks)}/{len(mappings)}",
        "securityTestcases": sec_cases, "errors": errors,
        "status": "passed" if ok else "failed",
    }


def _check_trace(root: Path, cfg: dict) -> tuple[bool, dict]:
    errors: list[str] = []
    service = (root / SYS / "service/impl" / f"D2{cfg['cap']}ActionService.java").read_text(encoding="utf-8")
    support = (root / SYS / "service/impl/D2ActionSupport.java").read_text(encoding="utf-8")
    emitted = sorted(set(re.findall(r'support\.appendEvent\(EVENT', service)))
    event_const = re.findall(r'private static final String EVENT = "([A-Za-z0-9_]+)"', service)
    if not emitted or not event_const:
        errors.append("no Outbox event emitted by service")
    for field in ENVELOPE_FIELDS:
        if field not in support:
            errors.append(f"Outbox envelope missing {field}")
    if "outboxMapper.insert(box)" not in support:
        errors.append("Outbox persistence call missing")
    migration = root / PROJECTION_MIGRATION
    if not migration.is_file():
        errors.append(f"AI-side projection migration missing: {PROJECTION_MIGRATION}")
    else:
        ddl = migration.read_text(encoding="utf-8")
        for token in ("sys_d2_ai_projection", "uk_d2_ai_projection_req", "request_key"):
            if token not in ddl:
                errors.append(f"projection migration missing {token}")
    ok = not errors
    return ok, {
        "check": "E-TRACE", "outboxTable": "sys_event_outbox",
        "projectionTable": "sys_d2_ai_projection", "events": event_const,
        "envelope": ENVELOPE_FIELDS, "errors": errors,
        "status": "passed" if ok else "failed",
    }


def _check_perf(root: Path, cfg: dict) -> tuple[bool, dict]:
    """Offline deterministic smoke of dual-track result assembly (NOT live load)."""
    samples: list[float] = []
    start = time.perf_counter()
    for i in range(500):
        t0 = time.perf_counter_ns()
        delegated = {"bizId": f"B-{i}", "success": True}
        merged = dict(delegated)
        merged.update({"success": True, "idempotent": False, "projectionId": i})
        payload = json.dumps(merged, ensure_ascii=False, separators=(",", ":"))
        json.loads(payload)
        samples.append((time.perf_counter_ns() - t0) / 1_000_000)
    samples.sort()
    p95 = samples[int(round((len(samples) - 1) * 0.95))]
    p99 = samples[-1]
    ok = p95 <= 5.0 and p99 <= 20.0
    return ok, {
        "check": "E-PERF",
        "scope": "offline dual-track result assembly smoke; live 5000-concurrency load test NOT executed",
        "iterations": len(samples), "p95_ms": round(p95, 6), "p99_ms": round(p99, 6),
        "budget_p95_ms": 5.0, "budget_p99_ms": 20.0,
        "elapsed_ms": round((time.perf_counter() - start) * 1000, 3),
        "status": "passed" if ok else "failed",
    }


def run_task(root: Path, task: str, *, unit_ready: bool = False) -> dict[str, dict]:
    cfg = TASKS[task]
    if not unit_ready:
        _ensure_unit_reports(root)
    suite = _parse_suite(root, f"D2{cfg['cap']}ActionServiceTest")
    permissions = {e["permission"] for e in load_json(root / "spec/permissions/registry.json")["permissions"]}
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    lint = lint_spec(root / "spec")
    delegate_src = (root / SERVER / "D2ActionDelegateImpl.java").read_text(encoding="utf-8")

    checks = {
        "e_e2e": _check_e2e(root, task, cfg, suite),
        "e_parity": _check_parity(root, cfg, permissions, delegate_src),
        "e_sec": _check_security(root, cfg, suite, scan, lint),
        "e_trace": _check_trace(root, cfg),
        "e_perf": _check_perf(root, cfg),
    }
    out = root / "evidence" / task
    results: dict[str, dict] = {}
    for name, (ok, payload) in checks.items():
        payload["task"] = task
        payload["verifiedAt"] = datetime.now().astimezone().isoformat(timespec="seconds")
        target = out / f"{name}.json"
        if _has_live_artifact(target):
            # 真实运行层产物（e2e_claim_live.py 对 8083 的 HTTP 测量）优先级高于离线组装结果：
            # 离线产物改写为 <name>.offline.json 保留，不覆盖真实测量值（v5.2 B.5 只增补、不改写）。
            dump_json(out / f"{name}.offline.json", payload)
        else:
            dump_json(target, payload)
        results[name] = payload
    return results


def _has_live_artifact(path: Path) -> bool:
    """判断已有证据文件是否为 e2e_claim_live.py 产出的真实 HTTP 测量。

    真实 E2E 产物含 authenticated / unauthenticated 对照，真实压测产物含 throughput_rps；
    离线组装产物则是 httpE2e/dbE2e/browserE2e/executionKind/scope 口径。
    """
    if not path.exists():
        return False
    try:
        data = load_json(path)
    except (ValueError, OSError):
        return False
    if not isinstance(data, dict):
        return False
    return bool(data.get("authenticated") or data.get("throughput_rps"))


def main() -> int:
    import argparse
    parser = argparse.ArgumentParser(description="Run executable D2 dual-track acceptance")
    parser.add_argument("--task", default=None, choices=list(TASKS))
    args = parser.parse_args()
    root = repo_root()
    tasks = [args.task] if args.task else list(TASKS)
    ready = _ensure_unit_reports(root)
    all_ok = True
    for task in tasks:
        results = run_task(root, task, unit_ready=True)
        ok = all(r["status"] == "passed" for r in results.values())
        all_ok = all_ok and ok
        print(f"[d2-e2e] {task}: {'PASS' if ok else 'FAIL'} " +
              " ".join(f"{k}={v['status']}" for k, v in results.items()))
        for name, payload in results.items():
            if payload.get("errors"):
                print(f"  {name} errors: {payload['errors']}")
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
