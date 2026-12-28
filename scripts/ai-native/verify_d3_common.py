"""Shared verifier for D3 vertical slices: contracts, implementation, unit and bypass gates.

Parallel development lines share this worktree; global bypass_scan drift is recorded
under externalGateDrift without suppressing violations owned by D3.
"""
from __future__ import annotations

import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path
from typing import Any

from bypass_scan import build_scan
from common import dump_json, load_json
from spec_lint import lint_spec

SYSTEM = "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
TEST = "flowengine-modules/flowengine-system/src/test/java/org/flowengine/system/service/impl"
SUREFIRE = "flowengine-modules/flowengine-system/target/surefire-reports"

# 重跑校验时必须原样保留的「判级与复核注解」字段。
# 缺一个就会在重跑时把降级/解除/基线等可追溯记录冲掉（曾因此丢过 liveRun 与 regradeResolution）。
PRESERVED_KEYS = (
    "evidenceGrade", "evidenceConfidence", "gradedAt", "gradedBy",
    "baseline", "baselineDims", "baselineNote", "overclaim", "externalGateDrift",
    "runtimeLayer", "regrade", "regradeResolution", "regradeResolvedAt",
    "liveRun", "previousMethod",
    "downgradeReason", "downgradeResolution", "downgradeResolvedAt",
    # collector 补齐的 §15.2 上下文与运行层摘要，重跑静态 verify 时不得丢失
    "branch", "module", "gateStatus", "runtimeEvidence", "runtimeEvidenceUpdate", "commands",
)


def _unit_report(root: Path, test_class: str) -> tuple[bool, int, int, int, list[str]]:
    report = root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{test_class}.xml"
    if not report.exists():
        return False, 0, 0, 0, []
    suite = ET.parse(report).getroot()
    tests = int(suite.attrib.get("tests", 0))
    failures = int(suite.attrib.get("failures", 0))
    errors = int(suite.attrib.get("errors", 0))
    cases = sorted(tc.attrib.get("name", "") for tc in suite.iter("testcase"))
    return tests >= 3 and failures == 0 and errors == 0, tests, failures, errors, cases


def has_live_artifact(path: Path) -> bool:
    """判断已有证据文件是否为真实运行层测量产物（优先于离线静态核对）。
    真实 E2E 产物含 authenticated / unauthenticated 对照，真实压测产物含 throughput_rps；
    真实 PostgreSQL/MockMvc 运行层产物由 collect_d3_runtime_evidence.py 依据原始
    evidence/D3-RUNTIME/raw/*.json 与 surefire 报告生成，含 executionKind=
    "real-runtime-evidence" 且 runtimeVerified=true。
    本模块写出的离线静态产物三者都没有。真实运行层产物优先级更高：重跑本校验时
    离线结果改写为 <name>.offline.json 保留，绝不覆盖真实测量值（v5.2 B.5 只增补、不改写）。
    """
    if not path.exists():
        return False
    try:
        data = load_json(path)
    except (ValueError, OSError):
        return False
    if not isinstance(data, dict):
        return False
    if data.get("authenticated") or data.get("throughput_rps"):
        return True
    return data.get("executionKind") == "real-runtime-evidence" and data.get("runtimeVerified") is True


def write_lint_evidence(out: Path, task: str, lint: dict[str, Any]) -> dict[str, Any]:
    """把本次实时执行的 spec_lint 结果落盘为 e_lint.json（F-01 要求的 lint 证据）。"""
    out.mkdir(parents=True, exist_ok=True)
    payload = {
        "task": task,
        "check": "E_LINT",
        "status": "passed" if lint.get("ok") else "failed",
        "executed": True,
        "executionKind": "static-lint",
        "generatedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "ok": bool(lint.get("ok")),
        "counts": lint.get("counts"),
        "errors": lint.get("errors", []),
        "warnings": lint.get("warnings", []),
        "method": "scripts/ai-native/spec_lint.py lint_spec(spec/) 实时执行",
    }
    dump_json(out / "e_lint.json", payload)
    return payload


def tests_log_errors(out: Path) -> list[str]:
    """F-01 要求 evidence/<TASK>/e_tests.log 存在且非空（真实 Maven 测试输出日志）。"""
    p = out / "e_tests.log"
    if not p.is_file():
        return [f"missing real test log evidence/{out.name}/e_tests.log"]
    try:
        if p.stat().st_size == 0:
            return [f"empty test log evidence/{out.name}/e_tests.log"]
    except OSError as exc:
        return [f"unreadable test log evidence/{out.name}/e_tests.log: {exc}"]
    return []


def describe_method(out: Path, unit_tests: int) -> str:
    """按磁盘上实际存在的证据动态生成 summary.method，禁止写死与实际矛盾的静态自述。"""
    real_dims: list[str] = []
    other_dims: list[str] = []
    for name in ("e_contract", "e_e2e", "e_parity", "e_sec", "e_trace", "e_perf"):
        p = out / f"{name}.json"
        if not p.is_file():
            continue
        try:
            data = load_json(p)
        except (ValueError, OSError):
            continue
        if not isinstance(data, dict):
            continue
        if data.get("executionKind") == "real-runtime-evidence" and data.get("runtimeVerified") is True:
            real_dims.append(name)
        elif "authenticated" in data and "unauthenticated" in data:
            real_dims.append(name + "(live-http)")
        elif data.get("executed") is True:
            real_dims.append(name + "(executed)")
        else:
            other_dims.append(name)
    parts = [
        "spec_lint 实时校验 + 源码/契约核对",
        f"JUnit5 surefire 单测 {unit_tests} 例（真实执行）",
    ]
    if real_dims:
        parts.append("真实运行层证据：" + ", ".join(real_dims) + "（由 raw PostgreSQL/HTTP 产物与 collect_d3_runtime_evidence 回填）")
    if other_dims:
        parts.append("未执行真实运行验证(executed=false)：" + ", ".join(other_dims))
    return "；".join(parts)


def verify_d3_task(
    root: Path,
    *,
    task: str,
    feature_id: str,
    migration: str,
    entity: str,
    mapper: str,
    port: str,
    service: str,
    controller: str,
    test_class: str,
    service_tokens: list[str],
    controller_tokens: list[str],
    migration_tokens: list[str],
    invariant: str,
    events: list[str],
    route: str,
) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence" / task
    out.mkdir(parents=True, exist_ok=True)
    paths = {
        "migration": root / "script/ddl/postgresql/migrations" / migration,
        "entity": root / SYSTEM / "domain" / entity,
        "mapper": root / SYSTEM / "mapper" / mapper,
        "port": root / SYSTEM / "service" / port,
        "service": root / SYSTEM / "service/impl" / service,
        "controller": root / SYSTEM / "controller/system" / controller,
        "support": root / SYSTEM / "service/impl/D3ActionSupport.java",
        "test": root / TEST / f"{test_class}.java",
    }
    for label, path in paths.items():
        if not path.exists():
            errors.append(f"missing {label}: {path}")
    for label, names in (("service", service_tokens), ("controller", controller_tokens),
                         ("migration", migration_tokens)):
        text = paths[label].read_text(encoding="utf-8") if paths[label].exists() else ""
        for name in names:
            if name not in text:
                errors.append(f"{label} missing {name}")

    lint = lint_spec(root / "spec")
    write_lint_evidence(out, task, lint)
    errors.extend(tests_log_errors(out))
    if not lint["ok"]:
        errors.append("spec-lint failed: " + "; ".join(lint["errors"][:5]))
    registry = load_json(root / "spec/features/registry.json")
    if not any(f.get("feature_id") == feature_id and task in f.get("tasks", []) for f in registry):
        errors.append(f"feature registry missing {feature_id} for {task}")
    if task not in load_json(root / "spec/tasks/completed.json"):
        errors.append(f"task {task} not in completed.json")

    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    d3_violations = [v for v in scan["violations"] if "D3" in v or "d3" in v]
    external_drift = [v for v in scan["violations"] if v not in d3_violations]
    if d3_violations:
        errors.append("D3 bypass scan failed: " + "; ".join(d3_violations[:5]))

    unit_ok, tests, failures, errs, cases = _unit_report(root, test_class)
    unit_report = root / SUREFIRE / f"TEST-org.flowengine.system.service.impl.{test_class}.xml"
    unit_executed = unit_report.exists() and tests > 0
    if not unit_ok:
        errors.append(f"unit not clean: tests={tests} failures={failures} errors={errs}")

    status = "passed" if not errors else "failed"
    try:
        unit_artifact = unit_report.relative_to(root).as_posix()
    except ValueError:
        unit_artifact = str(unit_report)
    dump_json(out / "e_unit.json", {
        "task": task, "status": "passed" if unit_ok else "failed",
        "executed": unit_executed,
        "executionKind": "JUnit5 Mockito 单元测试（非真实 HTTP/DB E2E）",
        "tests": tests, "failures": failures, "errors": errs, "cases": cases,
        "surefireReport": unit_artifact if unit_report.exists() else None,
        "notExecutedReason": None if unit_executed else f"缺少 surefire 报告 {unit_artifact} 或未执行任何用例",
        "method": "JUnit Platform Console Standalone 真实执行 Mockito 单测" if unit_executed else "未执行",
    })
    # 以下六个维度均来自静态源码/契约核对，没有真实 HTTP/DB/压测运行产物：
    # 如实标记 executed=false 并写明未执行原因，不得把静态字面量当作真跑证据。
    static_reason = "仅静态源码/契约核对，未执行真实 HTTP/DB 契约测试"
    evidence: dict[str, dict[str, Any]] = {
        "e_contract": {"executed": False, "notExecutedReason": static_reason,
                       "invariant": invariant, "events": events,
                       "method": "静态契约与源码校验（未执行真实 HTTP/DB 契约测试）"},
        "e_e2e": {"executed": False,
                  "notExecutedReason": "仅 Mockito 单测 + 端点静态核对，未执行真实 HTTP/浏览器 E2E",
                  "governanceEndpoints": [f"GET {route}/list", f"POST {route}/save", f"POST {route}/act"],
                  "unitScenarios": cases,
                  "method": "Mockito 单测 + 端点静态核对；未执行真实 HTTP/浏览器 E2E"},
        "e_parity": {"executed": False,
                     "notExecutedReason": "仅源码与契约静态核对，未执行真机浏览器/经典页 Parity 回归",
                     "sharedPort": f"{controller} -> {port} -> {service}",
                     "compatibility": "经典 HCI 与 Agent 共用同一 ActionPort，意图与审计一致",
                     "method": "源码与契约静态核对；未执行真机浏览器 Parity"},
        "e_sec": {"executed": False,
                  "notExecutedReason": "仅源码与 Mockito 单测断言核对，未执行真实 HTTP 越权/租户隔离探测",
                  "tenantIsolation": "TenantIsolationGuard.requireTenantId() + 所有查询按 tenant_id 过滤",
                  "invariant": invariant, "method": "源码与单测断言核对"},
        "e_trace": {"executed": False,
                    "notExecutedReason": "仅源码与契约静态核对，未执行真实 Outbox 投递/重放追踪",
                    "outboxTable": "sys_event_outbox", "events": events,
                    "idempotency": "(tenant_id, request_key)", "method": "源码与契约静态核对"},
        "e_perf": {"executed": False,
                   "notExecutedReason": "仅索引设计与契约 SLO 静态核对，未执行压测",
                   "indexes": [f"uk_{migration.split('__')[0].split('_')[-1]}_req".lower()],
                   "slo": {"p95_ms": 200, "p99_ms": 600},
                   "method": "索引设计与契约 SLO 静态核对；未执行压测"},
    }
    for name, payload in evidence.items():
        body = {"task": task, "status": "not-executed", **payload}
        target = out / f"{name}.json"
        if has_live_artifact(target):
            # 已有真实 HTTP 测量（e2e_claim_live.py）时，离线静态结果另存，不覆盖真实值。
            dump_json(out / f"{name}.offline.json", body)
        else:
            dump_json(target, body)

    summary_path = out / "summary.json"
    preserved: dict[str, Any] = {}
    # 本函数只做静态源码/契约核对 + 单测报告核对，不自行写入 evidenceGrade；
    # 已存在摘要里的判级字段由主会话/evidence_grade 持有，重跑时原样保留，绝不在此无条件写 E-A。
    if summary_path.exists():
        try:
            old = load_json(summary_path)
            if isinstance(old, dict):
                # 注意：method 不在保留之列——旧 method 可能是虚高描述（如「真实 PostgreSQL
                # 集成测试」），保留会让它跨重跑永久存活。改记为 previousMethod 供追溯。
                if "method" in old:
                    preserved["previousMethod"] = old["method"]
                for key in PRESERVED_KEYS:
                    if key in old:
                        preserved[key] = old[key]
        except (ValueError, OSError):
            preserved = {}
    summary = {
        "task": task, "status": status, "passed": status == "passed", "featureId": feature_id,
        "checks": [
            {"name": "contract", "ok": lint["ok"]},
            {"name": "implementation", "ok": all(p.exists() for p in paths.values())},
            {"name": "unit", "ok": unit_ok, "tests": tests},
            {"name": "bypass-scan", "ok": not d3_violations},
        ],
        "errors": errors,
        "method": describe_method(out, tests),
        **preserved,
    }
    if external_drift:
        summary["externalGateDrift"] = {
            "bypassViolations": external_drift,
            "note": "parallel development line WIP; D3 verifier does not suppress repo-wide bypass_scan.py",
        }
    dump_json(summary_path, summary)
    if errors:
        return False, "; ".join(errors)
    return True, (f"{task} verified: unit {tests}/{tests} PASS; spec-lint PASS; "
                  f"D3 bypass violations=0; evidence {len(evidence) + 1} files")
