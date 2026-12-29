#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""STUDIO-AI-17 可观测性、故障演练与运维手册（E-TRACE）聚合、报告与确定性门禁。

输入（全部为仓库内可复核产物，--live 只做聚合与校验，不调用模型/网络/数据库）：
  - evidence/STUDIO-AI-17/raw/surefire-summary.json
      后端观测/故障演练/生成链路回归用例（flowengine-studio-application + flowengine-studio-api，
      由 Maven surefire XML 解析得到，逐类逐方法状态与报告 sha256）。
  - evidence/STUDIO-AI-17/raw/backend-observability-tests.log
      Maven 测试输出日志（脱敏；不含明文密钥/令牌）。
  - evidence/STUDIO-AI-17/raw/fault-drill.json
      StudioAi17FaultDrillTest 产出的 7 类故障注入演练记录（隔离夹具：内存仓储 + 脚本化模型端口）。
  - evidence/STUDIO-AI-17/raw/alert-drill.json
      StudioAiObservabilityTest 产出的 4 类告警规则触发/阈值可配置演练记录。
  - spec/observability/studio-ai-alerts.json 与 spec/observability/alerts.json
      生成链路告警规则配置与既有 SLO 告警配置（后者保持不变）。
  - docs/ai-native/studio-ai-17-runbook.md 与 studio-ai-17-release-checklist.md
      运维手册/降级预案/回滚步骤与生产发布检查单。

产出（--live）：
  - evidence/STUDIO-AI-17/e_trace.json
  - evidence/STUDIO-AI-17/REPORT.md
  - evidence/STUDIO-AI-17/reports/observability.md
  - evidence/STUDIO-AI-17/summary.json
  - evidence/STUDIO-AI-17/dashboard.html / dashboard.md / dashboard.json

--verify 为 CI 确定性门禁：核对原始产物、代码、配置与文档 sha256 未变化；从原始产物独立复算聚合值、
指标看板数据与检查项一致；7 类故障演练全部通过且终态/错误码/不落草稿/逐步 trace 符合预期；
4 类告警规则可触发且阈值可配置；检查项名称不误声明其它维度；证据脱敏不含明文密钥/令牌/口令。
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import io
import json
import os
import re
from pathlib import Path
from typing import Any

TASK = "STUDIO-AI-17"
SCHEMA_VERSION = "studio.ai17-e-trace/v1"
SCRIPT_VERSION = "1.0.0"
SCRIPT_REL = "scripts/ai-native/eval_studio_ai17.py"
OUT_REL = "evidence/STUDIO-AI-17"
SUREFIRE_REL = OUT_REL + "/raw/surefire-summary.json"
BACKEND_LOG_REL = OUT_REL + "/raw/backend-observability-tests.log"
DRILL_REL = OUT_REL + "/raw/fault-drill.json"
ALERT_DRILL_REL = OUT_REL + "/raw/alert-drill.json"
ALERT_SPEC_REL = "spec/observability/studio-ai-alerts.json"
LEGACY_ALERTS_REL = "spec/observability/alerts.json"
RUNBOOK_REL = "docs/ai-native/studio-ai-17-runbook.md"
CHECKLIST_REL = "docs/ai-native/studio-ai-17-release-checklist.md"

RAW_SOURCES = [
    {"name": "surefire-summary", "path": SUREFIRE_REL},
    {"name": "backend-observability-tests-log", "path": BACKEND_LOG_REL},
    {"name": "fault-drill", "path": DRILL_REL},
    {"name": "alert-drill", "path": ALERT_DRILL_REL},
]

OBS_JAVA = "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/observability/"
GEN_JAVA = "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/"

CODE_FILES = [
    OBS_JAVA + "GenerationTraceStep.java",
    OBS_JAVA + "GenerationTracePort.java",
    OBS_JAVA + "StudioAiRuntimeMetrics.java",
    OBS_JAVA + "StudioAiQueueMetricsSource.java",
    OBS_JAVA + "StudioAiAlertProperties.java",
    OBS_JAVA + "StudioAiAlertEvaluator.java",
    OBS_JAVA + "LoggingGenerationTraceAdapter.java",
    GEN_JAVA + "StudioAiGenerationApplicationService.java",
    "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiConcurrencyGuard.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/observability/StudioAiObservabilityTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/StudioAi17FaultDrillTest.java",
    "flowengine-studio-api/src/test/java/org/flowengine/studio/api/StudioAiConcurrencyGuardTest.java",
    ALERT_SPEC_REL,
    LEGACY_ALERTS_REL,
    RUNBOOK_REL,
    CHECKLIST_REL,
]

POLICY = {
    "minSurefireClasses": 14,
    "minSurefireTests": 90,
    "requireZeroFailures": True,
    "requireZeroErrors": True,
    "requireZeroSkipped": True,
    "requireNonPassCasesZero": True,
    "requiredScenarios": [
        "MODEL_TIMEOUT",
        "MODEL_RATE_LIMITED",
        "MODEL_UPSTREAM_500",
        "PARTIAL_CHUNK_FAILURE",
        "DB_REVISION_CONFLICT",
        "EXPLICIT_CANCEL",
        "CONCURRENT_RUNS",
    ],
    "requiredAlertRules": [
        "STUDIO-AI-MODEL-TIMEOUT",
        "STUDIO-AI-FAILURE-RATE",
        "STUDIO-AI-COST-SPIKE",
        "STUDIO-AI-QUEUE-BACKLOG",
    ],
    "requiredTerminalTraceFields": [
        "traceId", "runId", "seq", "step", "status", "offsetMs", "durationMs",
        "promptTokens", "completionTokens", "errorCode",
    ],
    "requiredTraceLogFields": [
        "traceId=", "runId=", "seq=", "step=", "status=", "offsetMs=", "durationMs=",
        "promptTokens=", "completionTokens=", "errorCode=",
    ],
    "requiredAlertDefaults": {
        "enabled": True,
        "windowSeconds": 300,
        "modelTimeoutCount": 3,
        "failureRateThreshold": 0.2,
        "failureRateMinRuns": 5,
        "costSpikeMultiplier": 3.0,
        "costSpikeMinUsd": 0.5,
        "queueBacklogThreshold": 64,
        "cooldownSeconds": 60,
    },
    "requiredAlertRuleSpec": {
        "STUDIO-AI-MODEL-TIMEOUT": {"op": ">=", "threshold": 3, "property": "model-timeout-count"},
        "STUDIO-AI-FAILURE-RATE": {"op": ">=", "threshold": 0.2, "minSamples": 5,
                                   "property": "failure-rate-threshold"},
        "STUDIO-AI-COST-SPIKE": {"op": ">=", "threshold": 3.0, "multiplier": True, "minUsd": 0.5,
                                 "property": "cost-spike-multiplier"},
        "STUDIO-AI-QUEUE-BACKLOG": {"op": ">=", "threshold": 64, "property": "queue-backlog-threshold"},
    },
    "legacyAlertRuleIds": [
        "SLO-D8-P95", "SLO-D8-ERROR-RATE", "OUTBOX-PUBLISH-RATE", "AI-COST-RUN-AVERAGE",
    ],
    "runbookMustContain": [
        "[StudioAiGen][trace]", "StudioAiAlert", "降级预案", "回滚", "经典工作台", "故障注入",
        "flowengine.studio.ai.alerts", "STUDIO-AI-MODEL-TIMEOUT", "STUDIO-AI-FAILURE-RATE",
        "STUDIO-AI-COST-SPIKE", "STUDIO-AI-QUEUE-BACKLOG",
    ],
    "checklistMustContain": [
        "生产发布检查单", "eval_studio_ai17.py --verify", "经典工作台", "故障注入", "回滚",
        "告警", "trace",
    ],
    "minRunbookChars": 4000,
    "minChecklistChars": 1500,
}

SCENARIO_EXPECTATIONS = {
    "MODEL_TIMEOUT": {
        "runStatus": "FAILED", "errorCode": "MODEL_TIMEOUT", "draftCreated": False, "modelCalls": 1,
    },
    "MODEL_RATE_LIMITED": {
        "runStatus": "FAILED", "errorCode": "MODEL_RATE_LIMITED", "draftCreated": False,
    },
    "MODEL_UPSTREAM_500": {
        "runStatus": "FAILED", "errorCode": "MODEL_UPSTREAM_ERROR", "draftCreated": False,
    },
    "PARTIAL_CHUNK_FAILURE": {
        "runStatus": "FAILED", "errorCode": "MODEL_UPSTREAM_ERROR", "draftCreated": False, "modelCalls": 1,
    },
    "DB_REVISION_CONFLICT": {
        "runStatus": "FAILED", "errorCode": "REVISION_CONFLICT", "draftCreated": False,
        "pageLoads": 2, "baseRevision": 3, "latestRevision": 4, "modelCalls": 1,
    },
    "EXPLICIT_CANCEL": {
        "runStatus": "CANCELLED", "errorCode": "CANCELLED", "draftCreated": False,
        "workerAliveAfterJoin": False,
    },
    "CONCURRENT_RUNS": {
        "tasks": 8, "succeeded": 8, "uniqueRunIds": 8, "registryActiveAfter": 0, "traceTerminalPerRun": 8,
    },
}

REQUIRED_TEST_CASES = {
    "StudioAiObservabilityTest": [
        "traceAdapterLogsCompleteStructuredFieldsWithoutSecrets",
        "resolveTraceIdPrefersMdcAndFallsBackToRunId",
        "terminalTraceTriggersAlertEvaluatorAndAlertLog",
        "modelTimeoutRuleFiresWhenWindowCountReachesThresholdAndIsConfigurable",
        "failureRateRuleRespectsMinSamplesAndConfigurableThreshold",
        "costSpikeRuleFiresOnConfiguredPriceJumpAndStaysSilentWhenPricesUnset",
        "queueBacklogRuleFiresFromQueueMetricsSourceAndIsConfigurable",
        "disabledAlertSwitchSuppressesAllRules",
    ],
    "StudioAi17FaultDrillTest": [
        "modelTimeoutFailsWithModelTimeoutAndTerminalTrace",
        "modelRateLimitedFailsWithRateLimitedCodeAndTerminalTrace",
        "modelUpstream500MapsToUpstreamErrorAndTerminalTrace",
        "partialChunkFailureFailsWithoutDraftAndTerminalTrace",
        "revisionConflictDuringGenerationRejectsDraftWithTerminalTrace",
        "explicitCancelDuringModelCallMarksCancelledWithTerminalTrace",
        "concurrentRunsAreIsolatedAndAllSucceedWithTraces",
    ],
    "StudioAiConcurrencyGuardTest": [
        "exposesQueueMetricsSourceForAlertEvaluation",
    ],
}

REQUIRED_REGRESSION_CLASSES = [
    "StudioAiGenerationApplicationServiceTest",
    "StudioAiGenerationMultiTurnTest",
    "StudioAiGenerationTargetTest",
    "StudioAiGenerationContextWiringTest",
    "GenerationProtocolOrchestrationTest",
    "LoggingGenerationAuditAdapterTest",
    "GenerationPromptSecurityTest",
    "CostBudgetGuardTest",
    "GenerationCostTrackerTest",
    "StudioAiValidationMetricsTest",
    "StudioAiGenerationControllerTest",
]

CODE_TOKEN_REQUIREMENTS = {
    OBS_JAVA + "LoggingGenerationTraceAdapter.java": [
        "[StudioAiGen][trace]", "traceId={}", "runId={}", "seq={}", "step={}", "status={}",
        "offsetMs={}", "durationMs={}", "promptTokens={}", "completionTokens={}", "errorCode={}",
        "evaluateAndLog",
    ],
    OBS_JAVA + "GenerationTracePort.java": ["resolveTraceId", "MDC.get(\"traceId\")"],
    OBS_JAVA + "GenerationTraceStep.java": ["TERMINAL_STEP = \"terminal\"", "toMap()"],
    OBS_JAVA + "StudioAiAlertEvaluator.java": [
        "STUDIO-AI-MODEL-TIMEOUT", "STUDIO-AI-FAILURE-RATE", "STUDIO-AI-COST-SPIKE",
        "STUDIO-AI-QUEUE-BACKLOG", "[StudioAiAlert] fired ruleId={}", "evaluateAndLog",
    ],
    OBS_JAVA + "StudioAiAlertProperties.java": [
        "@ConfigurationProperties(prefix = \"flowengine.studio.ai.alerts\")",
        "enabled = true", "windowSeconds = 300", "modelTimeoutCount = 3",
        "failureRateThreshold = 0.2d", "failureRateMinRuns = 5", "costSpikeMultiplier = 3.0d",
        "costSpikeMinUsd = 0.5d", "queueBacklogThreshold = 64", "cooldownSeconds = 60",
    ],
    OBS_JAVA + "StudioAiRuntimeMetrics.java": [
        "MAX_STEPS = 5_000", "MAX_OUTCOMES = 2_000", "outcomesBetween",
    ],
    OBS_JAVA + "StudioAiQueueMetricsSource.java": ["activeCount()", "queueSize()", "queueCapacity()"],
    GEN_JAVA + "StudioAiGenerationApplicationService.java": [
        "GenerationTracePort", "GenerationTraceStep.TERMINAL_STEP", "traceStep(", "bindTracePort",
        "state.startedNanos",
    ],
    "flowengine-studio-api/src/main/java/org/flowengine/studio/api/StudioAiConcurrencyGuard.java": [
        "implements StudioAiQueueMetricsSource", "public int queueCapacity()",
    ],
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/observability/StudioAiObservabilityTest.java": [
        "alert-drill.json", "thresholdConfigurable",
    ],
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/StudioAi17FaultDrillTest.java": [
        "fault-drill.json", "productionDataTouched", "tenantDataTouched",
    ],
    "flowengine-studio-api/src/test/java/org/flowengine/studio/api/StudioAiConcurrencyGuardTest.java": [
        "exposesQueueMetricsSourceForAlertEvaluation",
    ],
}

CLAIM_SENSITIVE_NAMES = re.compile(
    r"E-E2E|\bE2E\b|端到端|E-EVAL|评测|Golden\s*Set|golden-eval|E-PERF|压测|并发|\bconcurrent\b|"
    r"真机|真实模型|real[- ]model",
    re.IGNORECASE,
)

SECRET_PATTERNS = [
    ("sk-token", re.compile(r"sk-[A-Za-z0-9_-]{8,}")),
    ("bearer-token", re.compile(r"(?i)bearer\s+(?!\*\*\*)[A-Za-z0-9._~+/=-]{16,}")),
    ("secret-assignment", re.compile(
        r"(?i)(?:password|passwd|pwd|secret|api[_-]?key)\s*[:=]\s*(?!\*\*\*)[A-Za-z0-9_@!.\-]{8,}")),
    ("private-key", re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----")),
    ("api-key-env", re.compile(r"WORKAI_AI_API_KEY\s*[:=]\s*(?!presence)(?!len)\S{8,}")),
]


class EvalError(RuntimeError):
    pass


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with io.open(str(path), "rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def load_json(path: Path) -> Any:
    with io.open(str(path), encoding="utf-8") as f:
        return json.load(f)


def read_text(path: Path) -> str:
    with io.open(str(path), encoding="utf-8", errors="replace") as f:
        return f.read()


def dump_json(path: Path, data: Any) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
        f.write("\n")


def write_text(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with io.open(str(path), "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def now_iso() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def _simple(fqcn: str) -> str:
    return str(fqcn or "").rsplit(".", 1)[-1]


def aggregate_surefire(raw: dict[str, Any]) -> dict[str, Any]:
    classes = raw.get("classes") or []
    index: dict[tuple[str, str], str] = {}
    class_rows = []
    simple_index: dict[str, dict[str, Any]] = {}
    for item in classes:
        simple = _simple(item.get("class"))
        cases = item.get("cases") or []
        for case in cases:
            index[(simple, str(case.get("name")))] = str(case.get("status"))
        row = {
            "module": item.get("module"),
            "class": item.get("class"),
            "tests": int(item.get("tests") or 0),
            "failures": int(item.get("failures") or 0),
            "errors": int(item.get("errors") or 0),
            "skipped": int(item.get("skipped") or 0),
            "timeElapsedSec": round(float(item.get("timeElapsedSec") or 0), 3),
            "reportSha256": item.get("reportSha256"),
        }
        class_rows.append(row)
        simple_index[simple] = row
    totals = {
        "classes": len(classes),
        "tests": sum(r["tests"] for r in class_rows),
        "failures": sum(r["failures"] for r in class_rows),
        "errors": sum(r["errors"] for r in class_rows),
        "skipped": sum(r["skipped"] for r in class_rows),
        "nonPassCases": sum(1 for v in index.values() if v != "passed"),
    }
    totals["status"] = "passed" if (
        totals["failures"] == 0 and totals["errors"] == 0
        and totals["skipped"] == 0 and totals["nonPassCases"] == 0
    ) else "failed"
    required = []
    for simple, methods in REQUIRED_TEST_CASES.items():
        missing = []
        failed = []
        for method in methods:
            status = index.get((simple, method))
            if status is None:
                missing.append("%s::%s" % (simple, method))
            elif status != "passed":
                failed.append("%s::%s=%s" % (simple, method, status))
        required.append({
            "class": simple,
            "required": ["%s::%s" % (simple, m) for m in methods],
            "missing": missing,
            "failed": failed,
            "passed": not missing and not failed,
        })
    regression = []
    for simple in REQUIRED_REGRESSION_CLASSES:
        row = simple_index.get(simple)
        if row is None:
            regression.append({"class": simple, "present": False, "passed": False,
                               "failures": 0, "errors": 0, "skipped": 0})
        else:
            ok = row["failures"] == 0 and row["errors"] == 0 and row["skipped"] == 0 and row["tests"] > 0
            regression.append({"class": simple, "present": True, "passed": ok,
                               "failures": row["failures"], "errors": row["errors"],
                               "skipped": row["skipped"], "tests": row["tests"]})
    return {
        "classes": class_rows,
        "totals": totals,
        "requiredCases": required,
        "regressionClasses": regression,
    }


def _check_trace_steps(steps: Any, run_id: str, expected_status: str,
                       expected_error: str | None) -> list[str]:
    problems: list[str] = []
    if not isinstance(steps, list) or not steps:
        return ["trace.steps 缺失或为空"]
    needed = POLICY["requiredTerminalTraceFields"]
    for i, step in enumerate(steps):
        if not isinstance(step, dict):
            problems.append("trace.steps[%d] 非对象" % i)
            continue
        missing = [k for k in needed if k not in step]
        if missing:
            problems.append("trace.steps[%d] 缺少字段 %s" % (i, missing))
            continue
        if step.get("seq") != i:
            problems.append("trace.steps[%d].seq=%r 应为 %d" % (i, step.get("seq"), i))
        if step.get("runId") != run_id:
            problems.append("trace.steps[%d].runId=%r 应为 %r" % (i, step.get("runId"), run_id))
    if problems:
        return problems
    first = steps[0]
    if first.get("step") != "run" or first.get("status") != "RUNNING":
        problems.append("trace 首步应为 run/RUNNING，实际 %s/%s" % (first.get("step"), first.get("status")))
    terminal = steps[-1]
    if terminal.get("step") != "terminal":
        problems.append("trace 末步应为 terminal，实际 %s" % terminal.get("step"))
    if terminal.get("status") != expected_status:
        problems.append("terminal.status=%r 应为 %r" % (terminal.get("status"), expected_status))
    if terminal.get("errorCode") != expected_error:
        problems.append("terminal.errorCode=%r 应为 %r" % (terminal.get("errorCode"), expected_error))
    if int(terminal.get("promptTokens") or 0) < 0 or int(terminal.get("completionTokens") or 0) < 0:
        problems.append("terminal token 为负")
    if int(terminal.get("offsetMs") or 0) < 0 or int(terminal.get("durationMs") or 0) < 0:
        problems.append("terminal 耗时为负")
    return problems


def analyze_drill(raw: dict[str, Any]) -> dict[str, Any]:
    problems: list[str] = []
    isolation = raw.get("isolation") if isinstance(raw.get("isolation"), dict) else {}
    if isolation.get("productionDataTouched") is not False:
        problems.append("fault-drill.isolation.productionDataTouched 必须为 false")
    if isolation.get("tenantDataTouched") is not False:
        problems.append("fault-drill.isolation.tenantDataTouched 必须为 false")
    if "in-memory" not in str(isolation.get("persistence") or ""):
        problems.append("fault-drill.isolation.persistence 未声明内存仓储隔离")
    if "scripted" not in str(isolation.get("model") or ""):
        problems.append("fault-drill.isolation.model 未声明脚本化模型端口隔离")

    rows = raw.get("scenarios") if isinstance(raw.get("scenarios"), list) else []
    by_id: dict[str, dict[str, Any]] = {}
    for row in rows:
        if isinstance(row, dict) and row.get("id"):
            if row["id"] in by_id:
                problems.append("fault-drill.scenarios 重复 id=%s" % row["id"])
            by_id[row["id"]] = row

    scenario_rows = []
    error_dist: dict[str, int] = {}
    trace_steps_total = 0
    total_prompt = 0
    total_completion = 0
    max_duration = 0
    for sid in POLICY["requiredScenarios"]:
        row = by_id.get(sid)
        expect = SCENARIO_EXPECTATIONS[sid]
        entry: dict[str, Any] = {
            "id": sid,
            "title": row.get("title") if isinstance(row, dict) else None,
            "status": row.get("status") if isinstance(row, dict) else "missing",
            "runStatus": None, "errorCode": None, "draftCreated": None,
            "traceStepCount": 0, "durationMs": 0, "promptTokens": 0, "completionTokens": 0,
            "problems": [],
        }
        if not isinstance(row, dict):
            entry["problems"].append("缺少场景 %s" % sid)
            problems.append("缺少故障演练场景 %s" % sid)
            scenario_rows.append(entry)
            continue
        if row.get("status") != "passed":
            entry["problems"].append("场景状态非 passed: %r" % row.get("status"))
        observed = row.get("observed") if isinstance(row.get("observed"), dict) else {}
        sp: list[str] = []
        for key, want in expect.items():
            if observed.get(key) != want:
                sp.append("observed.%s=%r 应为 %r" % (key, observed.get(key), want))
        entry["runStatus"] = observed.get("runStatus")
        entry["errorCode"] = observed.get("errorCode")
        entry["draftCreated"] = observed.get("draftCreated")

        if sid == "CONCURRENT_RUNS":
            entry["traceStepCount"] = int(observed.get("traceTerminalPerRun") or 0)
            entry["perRunTokens"] = observed.get("perRunTokens")
        else:
            trace = observed.get("trace") if isinstance(observed.get("trace"), dict) else {}
            steps = trace.get("steps")
            terminal = trace.get("terminalTrace")
            run_status = expected_status = expect["runStatus"]
            expected_error = expect.get("errorCode")
            sp.extend(_check_trace_steps(steps, str((steps or [{}])[0].get("runId") if steps else ""),
                                         run_status, expected_error))
            if not isinstance(terminal, dict):
                sp.append("observed.trace.terminalTrace 缺失")
            elif steps:
                if terminal != steps[-1]:
                    sp.append("terminalTrace 与 steps 末步不一致")
            if isinstance(steps, list):
                if trace.get("stepCount") != len(steps):
                    sp.append("trace.stepCount=%r 与 steps 数量 %d 不一致" % (trace.get("stepCount"), len(steps)))
                entry["traceStepCount"] = len(steps)
                trace_steps_total += len(steps)
            if isinstance(terminal, dict):
                entry["durationMs"] = int(terminal.get("durationMs") or 0)
                entry["promptTokens"] = int(terminal.get("promptTokens") or 0)
                entry["completionTokens"] = int(terminal.get("completionTokens") or 0)
                total_prompt += entry["promptTokens"]
                total_completion += entry["completionTokens"]
                max_duration = max(max_duration, entry["durationMs"])
            if sid == "MODEL_TIMEOUT":
                if observed.get("draftCreated") is not False:
                    sp.append("超时场景不得落草稿")
            if sid == "PARTIAL_CHUNK_FAILURE":
                if observed.get("modelCalls") != 1:
                    sp.append("部分 chunk 失败不应进入修复轮（modelCalls 应为 1）")
                if observed.get("chunksSentToCoalescer") != 2:
                    sp.append("chunksSentToCoalescer 应为 2")
        if observed.get("errorCode"):
            error_dist[str(observed.get("errorCode"))] = error_dist.get(str(observed.get("errorCode")), 0) + 1

        entry["problems"] = sp
        if sp:
            problems.append("%s: %s" % (sid, "; ".join(sp)))
        scenario_rows.append(entry)

    if len(by_id) != len(POLICY["requiredScenarios"]):
        problems.append("fault-drill.scenarios 数量=%d 应为 %d" % (
            len(by_id), len(POLICY["requiredScenarios"])))

    metrics = {
        "scenarioCount": len(POLICY["requiredScenarios"]),
        "passedScenarios": sum(1 for r in scenario_rows if r["status"] == "passed" and not r["problems"]),
        "failedScenarios": sum(1 for r in scenario_rows if r["status"] != "passed" or r["problems"]),
        "traceStepsTotal": trace_steps_total,
        "errorCodeDistribution": dict(sorted(error_dist.items())),
        "totalPromptTokens": total_prompt,
        "totalCompletionTokens": total_completion,
        "maxScenarioDurationMs": max_duration,
    }
    return {
        "isolation": isolation,
        "scenarios": scenario_rows,
        "metrics": metrics,
        "problems": problems,
    }


def analyze_alert_drill(raw: dict[str, Any]) -> dict[str, Any]:
    problems: list[str] = []
    rows = raw.get("rules") if isinstance(raw.get("rules"), list) else []
    by_id: dict[str, dict[str, Any]] = {}
    for row in rows:
        if isinstance(row, dict) and row.get("ruleId"):
            by_id[row["ruleId"]] = row
    out_rows = []
    for rid in POLICY["requiredAlertRules"]:
        row = by_id.get(rid)
        if not isinstance(row, dict):
            problems.append("缺少告警演练规则 %s" % rid)
            out_rows.append({"ruleId": rid, "present": False})
            continue
        normal_fired = row.get("normalFired")
        breach_fired = row.get("breachFired")
        configurable = row.get("thresholdConfigurable")
        if normal_fired is not False:
            problems.append("%s 正常值不应触发（normalFired=%r）" % (rid, normal_fired))
        if breach_fired is not True:
            problems.append("%s 越界值应触发（breachFired=%r）" % (rid, breach_fired))
        if configurable is not True:
            problems.append("%s 阈值调整后触发应随配置变化（thresholdConfigurable=%r）" % (rid, configurable))
        out_rows.append({
            "ruleId": rid,
            "metric": row.get("metric"),
            "thresholdProperty": row.get("thresholdProperty"),
            "normalValue": row.get("normalValue"),
            "normalFired": normal_fired,
            "breachValue": row.get("breachValue"),
            "breachFired": breach_fired,
            "thresholdConfigurable": configurable,
            "passed": normal_fired is False and breach_fired is True and configurable is True,
        })
    if raw.get("allRulesTriggerable") is not True:
        problems.append("alert-drill.allRulesTriggerable 应为 true")
    if len(by_id) != len(POLICY["requiredAlertRules"]):
        problems.append("alert-drill.rules 数量=%d 应为 %d" % (
            len(by_id), len(POLICY["requiredAlertRules"])))
    return {
        "rules": out_rows,
        "allRulesTriggerable": all(r.get("breachFired") is True and r.get("normalFired") is False
                                   for r in out_rows if r.get("present") is not False) and not problems,
        "allRulesConfigurable": all(r.get("thresholdConfigurable") is True for r in out_rows),
        "problems": problems,
    }


def analyze_alert_spec(root: Path) -> dict[str, Any]:
    problems: list[str] = []
    path = root / ALERT_SPEC_REL
    if not path.exists():
        return {"present": False, "problems": ["缺少告警规则配置 %s" % ALERT_SPEC_REL]}
    spec = load_json(path)
    if spec.get("schema") != "studio-ai-alerts/v1":
        problems.append("schema 应为 studio-ai-alerts/v1")
    if spec.get("task") != TASK:
        problems.append("task 应为 %s" % TASK)
    if spec.get("configPrefix") != "flowengine.studio.ai.alerts":
        problems.append("configPrefix 应为 flowengine.studio.ai.alerts")
    defaults = spec.get("defaults") if isinstance(spec.get("defaults"), dict) else {}
    defaults_match = defaults == POLICY["requiredAlertDefaults"]
    if not defaults_match:
        problems.append("defaults 与脚本固化阈值不一致（疑似下调/篡改）")
    rules = spec.get("rules") if isinstance(spec.get("rules"), list) else []
    rule_ids = [r.get("id") for r in rules if isinstance(r, dict)]
    if rule_ids != POLICY["requiredAlertRules"]:
        problems.append("rules id 序列应为 %s，实际 %s" % (POLICY["requiredAlertRules"], rule_ids))
    rules_match = True
    for rule in rules:
        if not isinstance(rule, dict):
            continue
        expect = POLICY["requiredAlertRuleSpec"].get(rule.get("id"))
        if not expect:
            continue
        for key, want in expect.items():
            if rule.get(key) != want:
                rules_match = False
                problems.append("规则 %s.%s=%r 应为 %r" % (rule.get("id"), key, rule.get(key), want))
        if not rule.get("source"):
            problems.append("规则 %s 缺少 source" % rule.get("id"))
        if not rule.get("action"):
            problems.append("规则 %s 缺少 action" % rule.get("id"))
    legacy_path = root / LEGACY_ALERTS_REL
    legacy_ids: list[str] = []
    legacy_ok = False
    if legacy_path.exists():
        legacy = load_json(legacy_path)
        legacy_ids = [r.get("id") for r in (legacy.get("rules") or []) if isinstance(r, dict)]
        legacy_ok = legacy_ids == POLICY["legacyAlertRuleIds"]
    if not legacy_ok:
        problems.append("既有 spec/observability/alerts.json 规则集发生变化（应保持不变）")
    return {
        "present": True,
        "sha256": sha256_file(path),
        "schema": spec.get("schema"),
        "task": spec.get("task"),
        "configPrefix": spec.get("configPrefix"),
        "defaults": defaults,
        "defaultsMatch": defaults_match,
        "ruleIds": rule_ids,
        "rulesMatch": rules_match,
        "legacyAlertsIntact": legacy_ok,
        "legacyRuleIds": legacy_ids,
        "problems": problems,
    }


def check_code_tokens(root: Path) -> dict[str, Any]:
    files = []
    problems: list[str] = []
    for rel, tokens in CODE_TOKEN_REQUIREMENTS.items():
        path = root / rel
        if not path.exists():
            files.append({"path": rel, "present": False, "missingTokens": tokens})
            problems.append("缺少代码文件 %s" % rel)
            continue
        text = read_text(path)
        missing = [t for t in tokens if t not in text]
        files.append({"path": rel, "present": True, "missingTokens": missing})
        if missing:
            problems.append("%s 缺少关键实现标记 %s" % (rel, missing))
    return {"files": files, "passed": not problems, "problems": problems}


def check_docs(root: Path) -> dict[str, Any]:
    problems: list[str] = []
    out: dict[str, Any] = {}
    for key, rel, tokens, min_chars in (
            ("runbook", RUNBOOK_REL, POLICY["runbookMustContain"], POLICY["minRunbookChars"]),
            ("checklist", CHECKLIST_REL, POLICY["checklistMustContain"], POLICY["minChecklistChars"])):
        path = root / rel
        if not path.exists():
            out[key] = {"path": rel, "present": False, "chars": 0, "missingTokens": tokens}
            problems.append("缺少文档 %s" % rel)
            continue
        text = read_text(path)
        missing = [t for t in tokens if t not in text]
        out[key] = {
            "path": rel,
            "present": True,
            "chars": len(text),
            "missingTokens": missing,
            "minChars": min_chars,
            "passed": not missing and len(text) >= min_chars,
        }
        if missing:
            problems.append("%s 缺少关键章节/标记 %s" % (rel, missing))
        if len(text) < min_chars:
            problems.append("%s 内容长度 %d 低于基线 %d" % (rel, len(text), min_chars))
    out["passed"] = not problems
    out["problems"] = problems
    return out


def _redact_hit(value: str) -> str:
    if len(value) <= 10:
        return value[:2] + "***"
    return value[:6] + "***"


def scan_secrets(paths: list[Path]) -> dict[str, Any]:
    hits = []
    for path in paths:
        if not path.exists():
            continue
        text = read_text(path)
        for name, pattern in SECRET_PATTERNS:
            for m in pattern.finditer(text):
                token = m.group(0)
                if token.endswith("***") or "***" in token:
                    continue
                hits.append({"file": str(path.name), "pattern": name, "excerpt": _redact_hit(token)})
    return {"scannedFiles": [p.name for p in paths if p.exists()], "hits": hits[:20],
            "hitCount": len(hits), "passed": len(hits) == 0}


def build_dashboard_data(report: dict[str, Any]) -> dict[str, Any]:
    drill = report["drill"]
    alert = report["alertDrill"]
    return {
        "title": "Studio AI 生成链路指标看板（STUDIO-AI-17）",
        "metrics": drill["metrics"],
        "scenarios": [{
            "id": s["id"], "title": s["title"], "status": s["status"],
            "runStatus": s["runStatus"], "errorCode": s["errorCode"],
            "draftCreated": s["draftCreated"], "traceStepCount": s["traceStepCount"],
            "durationMs": s["durationMs"], "promptTokens": s["promptTokens"],
            "completionTokens": s["completionTokens"],
        } for s in drill["scenarios"]],
        "alertRules": alert["rules"],
        "isolation": drill["isolation"],
    }


def build_checks(root: Path, report: dict[str, Any]) -> list[dict[str, Any]]:
    checks: list[dict[str, Any]] = []
    sf = report["surefire"]
    totals = sf["totals"]
    pol = POLICY

    def add(cid: str, name: str, passed: bool, evidence: str) -> None:
        checks.append({"id": cid, "name": name, "passed": bool(passed), "evidence": evidence})

    add(
        "TRACE-SUREFIRE-ALL-GREEN",
        "可观测性与故障演练后端用例全部通过（%d 类 / %d 用例，失败、错误、跳过均为 0）" % (
            totals["classes"], totals["tests"]),
        totals["status"] == "passed",
        "classes=%d tests=%d failures=%d errors=%d skipped=%d nonPassCases=%d" % (
            totals["classes"], totals["tests"], totals["failures"], totals["errors"],
            totals["skipped"], totals["nonPassCases"]),
    )
    add(
        "TRACE-SUREFIRE-MIN-COVERAGE",
        "观测与故障演练用例覆盖不低于归档基线（类数≥%d、用例数≥%d，含 trace/告警/七类故障场景与生成链路回归）" % (
            pol["minSurefireClasses"], pol["minSurefireTests"]),
        totals["classes"] >= pol["minSurefireClasses"] and totals["tests"] >= pol["minSurefireTests"],
        "classes=%d (min %d), tests=%d (min %d)" % (
            totals["classes"], pol["minSurefireClasses"], totals["tests"], pol["minSurefireTests"]),
    )

    required_ok = all(r["passed"] for r in sf["requiredCases"])
    regression_ok = all(r["passed"] for r in sf["regressionClasses"])
    req_missing = [m for r in sf["requiredCases"] for m in r["missing"]]
    req_failed = [m for r in sf["requiredCases"] for m in r["failed"]]
    reg_bad = [r["class"] for r in sf["regressionClasses"] if not r["passed"]]
    add(
        "TRACE-REQUIRED-CASES",
        "新增观测/告警/故障演练必需用例与生成链路回归类全部存在且通过",
        required_ok and regression_ok,
        "requiredOk=%s missing=%s failed=%s regressionBad=%s" % (
            required_ok, req_missing or "[]", req_failed or "[]", reg_bad or "[]"),
    )

    drill = report["drill"]
    by_id = {s["id"]: s for s in drill["scenarios"]}
    trace_field_problems: list[str] = []
    for sid in pol["requiredScenarios"]:
        if sid == "CONCURRENT_RUNS":
            continue
        row = by_id.get(sid) or {}
        if not row.get("traceStepCount"):
            trace_field_problems.append("%s 缺少 trace 步骤" % sid)
    source_ok = report["codeTokens"]["passed"]
    add(
        "TRACE-SPAN-FIELDS",
        "生成链路逐步 trace 字段齐全（runId/step/token/耗时/错误码/seq 连续且终态唯一）",
        not trace_field_problems and source_ok,
        "traceProblems=%s codeTokens=%s terminalFields=%s" % (
            trace_field_problems or "[]", source_ok, len(pol["requiredTerminalTraceFields"])),
    )

    fault_specs = [
        ("MODEL_TIMEOUT", "TRACE-FAULT-MODEL-TIMEOUT",
         "故障演练：模型超时收敛为 FAILED/MODEL_TIMEOUT 且不落草稿并留终态 trace"),
        ("MODEL_RATE_LIMITED", "TRACE-FAULT-MODEL-RATE-LIMITED",
         "故障演练：模型限流收敛为 FAILED/MODEL_RATE_LIMITED 且不落草稿并留终态 trace"),
        ("MODEL_UPSTREAM_500", "TRACE-FAULT-MODEL-UPSTREAM-500",
         "故障演练：上游 500 收敛为 FAILED/MODEL_UPSTREAM_ERROR 且不落草稿并留终态 trace"),
        ("PARTIAL_CHUNK_FAILURE", "TRACE-FAULT-PARTIAL-CHUNK",
         "故障演练：流式部分 chunk 后失败不落草稿不进入修复轮并留终态 trace"),
        ("DB_REVISION_CONFLICT", "TRACE-FAULT-DB-CONFLICT",
         "故障演练：页面版本冲突（revision 3→4）落草稿前拒绝且不落草稿并留终态 trace"),
        ("EXPLICIT_CANCEL", "TRACE-FAULT-CANCEL",
         "故障演练：显式取消传播到模型等待调用并收敛 CANCELLED 无草稿且留终态 trace"),
        ("CONCURRENT_RUNS", "TRACE-FAULT-PARALLEL",
         "故障演练：8 个生成任务同时运行相互隔离全部成功且逐 run 终态 trace 完整"),
    ]
    for sid, cid, cname in fault_specs:
        row = by_id.get(sid) or {}
        ok = row.get("status") == "passed" and not row.get("problems")
        ev = "status=%s runStatus=%s errorCode=%s draftCreated=%s traceSteps=%d problems=%s" % (
            row.get("status"), row.get("runStatus"), row.get("errorCode"), row.get("draftCreated"),
            int(row.get("traceStepCount") or 0), row.get("problems") or "[]")
        if sid == "CONCURRENT_RUNS":
            ev = "status=%s traceTerminalPerRun=%s problems=%s" % (
                row.get("status"), row.get("traceStepCount"), row.get("problems") or "[]")
        add(cid, cname, ok, ev)

    iso = drill["isolation"]
    iso_ok = (iso.get("productionDataTouched") is False and iso.get("tenantDataTouched") is False
              and "in-memory" in str(iso.get("persistence") or "")
              and "scripted" in str(iso.get("model") or ""))
    add(
        "TRACE-FAULT-ISOLATION",
        "故障演练隔离边界核对（内存仓储与脚本化模型端口，不写数据库与业务租户数据）",
        iso_ok and not drill["problems"],
        "productionDataTouched=%r tenantDataTouched=%r persistence=%r model=%r drillProblems=%s" % (
            iso.get("productionDataTouched"), iso.get("tenantDataTouched"),
            iso.get("persistence"), iso.get("model"), drill["problems"] or "[]"),
    )

    spec = report["alertSpec"]
    add(
        "TRACE-ALERT-RULES-CONFIG",
        "四类告警规则配置与默认阈值一致（模型超时、失败率、成本突增、队列积压；阈值可由配置覆盖）",
        bool(spec.get("present")) and not spec.get("problems", []),
        "schema=%s configPrefix=%s ruleIds=%s defaultsMatch=%s legacyAlertsIntact=%s problems=%s" % (
            spec.get("schema"), spec.get("configPrefix"), spec.get("ruleIds"),
            spec.get("defaultsMatch"), spec.get("legacyAlertsIntact"), spec.get("problems", []) or "[]"),
    )
    alert_drill = report["alertDrill"]
    add(
        "TRACE-ALERT-TRIGGERABLE",
        "四类告警规则可触发核对（正常值不误报、越界值触发）",
        bool(alert_drill.get("allRulesTriggerable")) and not alert_drill.get("problems", []),
        "rules=%d triggerable=%s fired=%s" % (
            len([r for r in alert_drill["rules"] if r.get("present") is not False]),
            alert_drill.get("allRulesTriggerable"),
            [r.get("ruleId") for r in alert_drill["rules"] if r.get("breachFired") is True]),
    )
    add(
        "TRACE-ALERT-THRESHOLD-CONFIGURABLE",
        "告警阈值配置化核对（调整阈值后触发结果随配置变化且默认值开箱即用）",
        bool(alert_drill.get("allRulesConfigurable"))
        and "ConfigurationProperties(prefix = \"flowengine.studio.ai.alerts\")" in read_text(
            root / (OBS_JAVA + "StudioAiAlertProperties.java"))
        if (root / (OBS_JAVA + "StudioAiAlertProperties.java")).exists() else False,
        "configurableRules=%s defaultsMatch=%s" % (
            [r.get("ruleId") for r in alert_drill["rules"] if r.get("thresholdConfigurable") is True],
            spec.get("defaultsMatch")),
    )

    dashboard_ok, dashboard_ev = check_dashboard(root, report)
    add(
        "TRACE-DASHBOARD",
        "指标看板已生成且与原始 trace/告警演练数据一致（场景、耗时、token、告警规则）",
        dashboard_ok, dashboard_ev,
    )

    docs = report["docs"]
    add(
        "TRACE-OPS-DOCS",
        "运维手册与生产发布检查单可执行（trace 检索、降级预案、回滚步骤、发布门禁与配置核对齐全）",
        bool(docs.get("passed")),
        "runbookChars=%s runbookMissing=%s checklistChars=%s checklistMissing=%s problems=%s" % (
            docs.get("runbook", {}).get("chars"), docs.get("runbook", {}).get("missingTokens"),
            docs.get("checklist", {}).get("chars"), docs.get("checklist", {}).get("missingTokens"),
            docs.get("problems", []) or "[]"),
    )

    red = report["redaction"]
    add(
        "TRACE-EVIDENCE-REDACTION",
        "观测证据脱敏检查：证据与原始日志不含明文密钥、令牌与口令",
        bool(red.get("passed")),
        "scanned=%d hits=%d" % (len(red.get("scannedFiles") or []), red.get("hitCount", 0)),
    )
    return checks


def check_dashboard(root: Path, report: dict[str, Any]) -> tuple[bool, str]:
    html_path = root / OUT_REL / "dashboard.html"
    md_path = root / OUT_REL / "dashboard.md"
    json_path = root / OUT_REL / "dashboard.json"
    missing = [str(p.name) for p in (html_path, md_path, json_path) if not p.exists()]
    if missing:
        return False, "缺少看板文件 %s（需先执行 --live）" % missing
    data = report["dashboardData"]
    saved = load_json(json_path)
    diff: list[str] = []
    _diff_values("dashboardJson", data, saved, diff)
    html = read_text(html_path)
    md = read_text(md_path)
    missing_markers = []
    for sid in POLICY["requiredScenarios"]:
        if sid not in html or sid not in md:
            missing_markers.append("scenario:" + sid)
    for rid in POLICY["requiredAlertRules"]:
        if rid not in html or rid not in md:
            missing_markers.append("rule:" + rid)
    if "指标看板" not in html or "指标看板" not in md:
        missing_markers.append("title")
    ok = not diff and not missing_markers
    ev = "diff=%s missingMarkers=%s metrics=%s" % (
        diff[:3] or "[]", missing_markers or "[]", data.get("metrics"))
    return ok, ev


def build_dashboard_html(data: dict[str, Any]) -> str:
    m = data["metrics"]
    rows = "".join(
        "<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>" % (
            s["id"], s["status"], s["runStatus"], s["errorCode"], s["draftCreated"],
            s["traceStepCount"], s["durationMs"], "%s/%s" % (s["promptTokens"], s["completionTokens"]))
        for s in data["scenarios"])
    alert_rows = "".join(
        "<tr><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td><td>%s</td></tr>" % (
            a.get("ruleId"), a.get("metric"), a.get("normalValue"), a.get("normalFired"),
            a.get("breachValue"), a.get("breachFired"), a.get("thresholdConfigurable"))
        for a in data["alertRules"])
    isolation = data["isolation"]
    return (
        "<!doctype html>\n<html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
        "<title>Studio AI 生成链路指标看板（STUDIO-AI-17）</title>"
        "<style>body{font:14px/1.6 -apple-system,sans-serif;background:#f7f8fa;color:#1a1d22;margin:0;padding:32px}"
        "main{max-width:1080px;margin:0 auto}h1{font-size:22px}h2{font-size:17px;margin-top:28px}"
        "table{border-collapse:collapse;width:100%%;background:#fff;margin-top:10px}"
        "th,td{border:1px solid #e2e5ea;padding:7px 9px;text-align:left;font-size:13px}"
        "th{background:#f0f2f5}code{color:#57606a}.cards{display:flex;gap:12px;flex-wrap:wrap;margin-top:12px}"
        ".card{background:#fff;border:1px solid #e2e5ea;border-radius:6px;padding:10px 14px;min-width:150px}"
        ".card b{display:block;font-size:20px}</style></head><body><main>\n"
        "<h1>Studio AI 生成链路指标看板（STUDIO-AI-17）</h1>\n"
        "<p>可观测性、故障演练与运维手册（E-TRACE）｜数据来源：隔离夹具故障注入演练与告警规则触发演练。</p>\n"
        "<div class=\"cards\">\n"
        "<div class=\"card\"><b>%d/%d</b>故障演练场景通过</div>\n"
        "<div class=\"card\"><b>%d</b>逐步 trace 条数</div>\n"
        "<div class=\"card\"><b>%d</b>累计输入 token</div>\n"
        "<div class=\"card\"><b>%d</b>累计输出 token</div>\n"
        "<div class=\"card\"><b>%d ms</b>场景最大耗时</div>\n"
        "<div class=\"card\"><b>%d</b>告警规则数</div>\n"
        "</div>\n"
        "<h2>故障注入演练场景</h2>\n"
        "<table><thead><tr><th>场景</th><th>状态</th><th>终态</th><th>错误码</th><th>落草稿</th>"
        "<th>trace 步数</th><th>耗时(ms)</th><th>token(输入/输出)</th></tr></thead>"
        "<tbody>%s</tbody></table>\n"
        "<p>错误码分布：%s</p>\n"
        "<p>隔离边界：%s；%s；productionDataTouched=%s；tenantDataTouched=%s。</p>\n"
        "<h2>告警规则触发演练</h2>\n"
        "<table><thead><tr><th>规则</th><th>指标</th><th>正常值</th><th>正常触发</th>"
        "<th>越界值</th><th>越界触发</th><th>阈值可配置</th></tr></thead>"
        "<tbody>%s</tbody></table>\n"
        "<p>详见 <code>evidence/STUDIO-AI-17/REPORT.md</code>、<code>spec/observability/studio-ai-alerts.json</code>、"
        "<code>docs/ai-native/studio-ai-17-runbook.md</code>、<code>docs/ai-native/studio-ai-17-release-checklist.md</code>。</p>\n"
        "</main></body></html>\n"
    ) % (
        m["passedScenarios"], m["scenarioCount"], m["traceStepsTotal"], m["totalPromptTokens"],
        m["totalCompletionTokens"], m["maxScenarioDurationMs"], len(data["alertRules"]),
        rows, m["errorCodeDistribution"], isolation.get("persistence"), isolation.get("model"),
        isolation.get("productionDataTouched"), isolation.get("tenantDataTouched"), alert_rows)


def build_dashboard_md(data: dict[str, Any]) -> str:
    m = data["metrics"]
    lines = ["# Studio AI 生成链路指标看板（STUDIO-AI-17）", ""]
    lines.append("- 故障演练场景通过：%d/%d ｜ 逐步 trace 条数：%d ｜ 累计 token（输入/输出）：%d/%d ｜ 场景最大耗时：%d ms" % (
        m["passedScenarios"], m["scenarioCount"], m["traceStepsTotal"],
        m["totalPromptTokens"], m["totalCompletionTokens"], m["maxScenarioDurationMs"]))
    lines.append("- 错误码分布：`%s`" % json.dumps(m["errorCodeDistribution"], ensure_ascii=False))
    lines.append("")
    lines.append("## 故障注入演练场景")
    lines.append("")
    lines.append("| 场景 | 状态 | 终态 | 错误码 | 落草稿 | trace 步数 | 耗时(ms) | token(输入/输出) |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- | --- |")
    for s in data["scenarios"]:
        lines.append("| %s | %s | %s | %s | %s | %d | %d | %d/%d |" % (
            s["id"], s["status"], s["runStatus"], s["errorCode"], s["draftCreated"],
            s["traceStepCount"], s["durationMs"], s["promptTokens"], s["completionTokens"]))
    lines.append("")
    lines.append("## 告警规则触发演练")
    lines.append("")
    lines.append("| 规则 | 指标 | 正常值 | 正常触发 | 越界值 | 越界触发 | 阈值可配置 |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- |")
    for a in data["alertRules"]:
        lines.append("| %s | %s | %s | %s | %s | %s | %s |" % (
            a.get("ruleId"), a.get("metric"), a.get("normalValue"), a.get("normalFired"),
            a.get("breachValue"), a.get("breachFired"), a.get("thresholdConfigurable")))
    lines.append("")
    lines.append("隔离边界：%s；%s；productionDataTouched=%s；tenantDataTouched=%s。" % (
        data["isolation"].get("persistence"), data["isolation"].get("model"),
        data["isolation"].get("productionDataTouched"), data["isolation"].get("tenantDataTouched")))
    lines.append("")
    return "\n".join(lines)


def build_limitations(report: dict[str, Any]) -> list[str]:
    return [
        "trace/指标/告警为进程内轻量实现（结构化日志 [StudioAiGen][trace]、有界内存指标 StudioAiRuntimeMetrics、"
        "告警日志 [StudioAiAlert]），未接入外部 TSDB/链路系统/值班通道；外部采集需替换 GenerationTracePort 或采集日志。",
        "告警评估在终态 trace 到达时触发并按 cooldown-seconds 冷却日志，不是外部监控系统的持续评估；"
        "evaluate() 返回值可供看板/门禁调用，触发与阈值配置化由 alert-drill 证据核对。",
        "成本突增告警依赖运营配置模型价格表（flowengine.studio.ai.context.model-prices.* / default-*-price-per-1k）；"
        "价格默认 0（不臆造单价）时估算成本恒 0，STUDIO-AI-COST-SPIKE 不触发，与既有 CostBudgetGuard 口径一致；"
        "token 预算与调用限制仍生效。",
        "SSE 生成在异步工作线程执行，不继承 HTTP 请求线程的 MDC；traceId 优先取 MDC，缺失时回退 runId（与审计 traceId 回退口径一致），"
        "HTTP 请求日志与逐步 trace 可通过 runId 关联。",
        "trace 内存存储有界（5000 步 / 2000 条终态），超限丢弃最旧记录；长期统计以 studio_ai_generation 行与成本事件为准；"
        "未新增 Prometheus MeterRegistry 埋点（未改动 pom 依赖），指标看板由证据脚本从演练原始产物生成而非在线实时看板。",
        "故障注入演练使用内存仓储 + 脚本化模型端口 + mock 草稿服务（隔离夹具），不连接数据库、不写业务租户数据、"
        "不调用真实模型/外网；未对共享运行中后端实例执行故障注入；真实模型故障行为以上线后告警/日志观测与 AI-16 记录为准。",
        "本次仅交付后端生成链路可观测性、文档与证据；前端与经典工作台零改动（保留人工操作兜底），未新增前端可观测面板。",
        "告警默认阈值开箱即用，运营按检查单核对配置覆盖；spec/observability/studio-ai-alerts.json 与 Java 默认值一致性、"
        "阈值调整后触发变化由确定性检查核对，运行期 Spring 配置绑定覆盖沿用标准机制。",
    ]


def render_report(report: dict[str, Any]) -> str:
    sf = report["surefire"]
    t = sf["totals"]
    drill = report["drill"]
    m = drill["metrics"]
    lines: list[str] = []
    lines.append("# STUDIO-AI-17 可观测性、故障演练与运维手册报告（E-TRACE）")
    lines.append("")
    lines.append("- 任务：`%s` ｜ 阶段：P4 ｜ 生成时间：%s" % (TASK, report["generatedAt"]))
    lines.append("- 结论：**%s**（%s）｜ 证据等级：E-A ｜ 检查通过：%d/%d" % (
        report["status"], report["gateVerdict"],
        sum(1 for c in report["thresholdChecks"] if c["passed"]), len(report["thresholdChecks"])))
    lines.append("- 方法：%s" % report["method"])
    lines.append("")
    lines.append("## 1. 生成链路可观测性交付")
    lines.append("")
    lines.append("- 逐步 trace：`LoggingGenerationTraceAdapter` 输出 `[StudioAiGen][trace] traceId=... runId=... seq=... step=... status=... offsetMs=... durationMs=... promptTokens=... completionTokens=... errorCode=...`；"
                 "步骤覆盖 `run/plan/context/generate/repair/validate/diff/draft/terminal`；只含结构/耗时/计数/错误码，不含 prompt 原文与密钥。")
    lines.append("- 指标存储：`StudioAiRuntimeMetrics` 有界保留 %d 步 / %d 条终态；`StudioAiConcurrencyGuard` 实现 `StudioAiQueueMetricsSource` 暴露 active/queue/capacity。" % (5000, 2000))
    lines.append("- 告警规则：`spec/observability/studio-ai-alerts.json`（schema=`studio-ai-alerts/v1`，配置前缀 `flowengine.studio.ai.alerts`）；"
                 "四类规则 %s，阈值全部配置化（`@ConfigurationProperties`）。" % ", ".join(POLICY["requiredAlertRules"]))
    lines.append("- 运维手册/发布检查单：`%s`、`%s`（含降级预案、回滚步骤、发布门禁与配置核对）。" % (
        RUNBOOK_REL, CHECKLIST_REL))
    lines.append("")
    lines.append("## 2. 故障注入演练结果（隔离夹具）")
    lines.append("")
    lines.append("- 演练通过 %d/%d 场景；逐步 trace 合计 %d 条；累计 token 输入/输出 %d/%d；场景最大耗时 %d ms。" % (
        m["passedScenarios"], m["scenarioCount"], m["traceStepsTotal"],
        m["totalPromptTokens"], m["totalCompletionTokens"], m["maxScenarioDurationMs"]))
    lines.append("- 隔离声明：%s；%s；productionDataTouched=%s；tenantDataTouched=%s。" % (
        drill["isolation"].get("persistence"), drill["isolation"].get("model"),
        drill["isolation"].get("productionDataTouched"), drill["isolation"].get("tenantDataTouched")))
    lines.append("")
    lines.append("| 场景 | 标题 | 状态 | 终态 | 错误码 | 落草稿 | trace 步数 | 耗时(ms) | token(输入/输出) |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for s in drill["scenarios"]:
        lines.append("| %s | %s | %s | %s | %s | %s | %d | %d | %d/%d |" % (
            s["id"], s["title"], s["status"], s["runStatus"], s["errorCode"], s["draftCreated"],
            s["traceStepCount"], s["durationMs"], s["promptTokens"], s["completionTokens"]))
    lines.append("")
    lines.append("## 3. 告警规则触发演练")
    lines.append("")
    lines.append("| 规则 | 指标 | 正常值 | 正常触发 | 越界值 | 越界触发 | 阈值可配置 |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- |")
    for a in report["alertDrill"]["rules"]:
        lines.append("| %s | %s | %s | %s | %s | %s | %s |" % (
            a.get("ruleId"), a.get("metric"), a.get("normalValue"), a.get("normalFired"),
            a.get("breachValue"), a.get("breachFired"), a.get("thresholdConfigurable")))
    lines.append("")
    lines.append("## 4. 检查项明细")
    lines.append("")
    lines.append("| 检查 ID | 检查项 | 结果 | 证据 |")
    lines.append("| --- | --- | --- | --- |")
    for c in report["thresholdChecks"]:
        lines.append("| %s | %s | %s | %s |" % (
            c["id"], c["name"], "PASS" if c["passed"] else "FAIL", c["evidence"]))
    lines.append("")
    lines.append("## 5. 指标看板")
    lines.append("")
    lines.append("- 看板文件：`%s/dashboard.html`（可视化）、`%s/dashboard.md`（文本）、`%s/dashboard.json`（数据快照）。" % (
        OUT_REL, OUT_REL, OUT_REL))
    lines.append("- 看板数据与 `e_trace.json.dashboardData`、原始 `fault-drill.json` / `alert-drill.json` 一致（`--verify` 复算）。")
    lines.append("")
    lines.append("## 6. 已知局限")
    lines.append("")
    for item in report["limitations"]:
        lines.append("- %s" % item)
    lines.append("")
    lines.append("## 7. 复现命令与证据文件")
    lines.append("")
    for cmd in report["commands"]:
        lines.append("- `%s`" % cmd)
    lines.append("")
    lines.append("证据文件：")
    for f in report["evidenceFiles"]:
        lines.append("- `%s`" % f)
    lines.append("")
    return "\n".join(lines) + "\n"


def compute_report(root: Path, dashboard_out_dir: Path | None = None) -> dict[str, Any]:
    sources_meta = []
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            raise EvalError("缺少原始产物 %s（先运行 AI-17 后端测试并归档日志/演练结果）" % item["path"])
        sources_meta.append({"name": item["name"], "path": item["path"], "sha256": sha256_file(path)})

    code_meta = []
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            raise EvalError("缺少代码/配置/文档文件 %s" % rel)
        code_meta.append({"path": rel, "sha256": sha256_file(path)})

    surefire = aggregate_surefire(load_json(root / SUREFIRE_REL))
    drill = analyze_drill(load_json(root / DRILL_REL))
    alert_drill = analyze_alert_drill(load_json(root / ALERT_DRILL_REL))
    alert_spec = analyze_alert_spec(root)
    code_tokens = check_code_tokens(root)
    docs = check_docs(root)

    red_paths = [root / item["path"] for item in RAW_SOURCES]
    redaction = scan_secrets(red_paths)

    report: dict[str, Any] = {
        "schemaVersion": SCHEMA_VERSION,
        "task": TASK,
        "taskId": TASK,
        "phase": "P4",
        "title": "可观测性、故障演练与运维手册（E-TRACE）",
        "scriptVersion": SCRIPT_VERSION,
        "generatedAt": now_iso(),
        "script": {"path": SCRIPT_REL, "sha256": sha256_file(root / SCRIPT_REL)},
        "method": (
            "生成链路逐步 trace（runId/step/token/耗时/错误码）+ 运行时指标与配置化告警规则（模型超时/失败率/成本突增/队列积压）"
            "+ 7 类故障注入演练（隔离夹具：超时/限流/上游 500/部分 chunk 失败/DB 版本冲突/取消/多任务同时运行）"
            "+ 运维手册与生产发布检查单核对"
        ),
        "policy": {**POLICY, "preserved": True,
                   "note": "演练场景、告警规则、字段与阈值基线固化在脚本内，任何降低覆盖/阈值的改动都会被 --verify 拒绝"},
        "sources": sources_meta,
        "code": code_meta,
        "surefire": surefire,
        "drill": drill,
        "alertDrill": alert_drill,
        "alertSpec": alert_spec,
        "codeTokens": code_tokens,
        "docs": docs,
        "redaction": redaction,
        "limitations": [],
        "commands": [
            "mvnw.cmd -o -q -pl flowengine-studio-application,flowengine-studio-api -am "
            "-Dtest=<AI-17 classes + regression> -Dsurefire.failIfNoSpecifiedTests=false test（cwd=ddsoft-oa-service）",
            "解析 surefire XML 与 target/ai17-evidence/{fault-drill.json,alert-drill.json} → evidence/STUDIO-AI-17/raw/",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai17.py --live",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai17.py --verify",
        ],
        "evidenceFiles": [
            OUT_REL + "/e_trace.json", OUT_REL + "/REPORT.md", OUT_REL + "/reports/observability.md",
            OUT_REL + "/summary.json", OUT_REL + "/dashboard.html", OUT_REL + "/dashboard.md",
            OUT_REL + "/dashboard.json", SUREFIRE_REL, BACKEND_LOG_REL, DRILL_REL, ALERT_DRILL_REL,
        ],
    }
    report["dashboardData"] = build_dashboard_data(report)
    if dashboard_out_dir is not None:
        dashboard_out_dir.mkdir(parents=True, exist_ok=True)
        dump_json(dashboard_out_dir / "dashboard.json", report["dashboardData"])
        write_text(dashboard_out_dir / "dashboard.html", build_dashboard_html(report["dashboardData"]))
        write_text(dashboard_out_dir / "dashboard.md", build_dashboard_md(report["dashboardData"]))
    checks = build_checks(root, report)
    report["thresholdChecks"] = checks
    report["limitations"] = build_limitations(report)
    failed = [c for c in checks if not c["passed"]]
    report["residuals"] = []
    report["problems"] = ["%s 未通过：%s" % (c["id"], c["evidence"]) for c in failed]
    if failed:
        report["status"] = "NOT_MET"
        report["gateVerdict"] = "OBSERVABILITY_CHECK_FAILED"
    else:
        report["status"] = "PASS_WITH_LIMITATIONS"
        report["gateVerdict"] = "PASS_WITH_DECLARED_LIMITATIONS"
    return report


def run_evaluation(root: Path, out_dir: Path, write: bool = True) -> dict[str, Any]:
    report = compute_report(root, dashboard_out_dir=out_dir if write else None)
    if write:
        out_dir.mkdir(parents=True, exist_ok=True)
        dump_json(out_dir / "e_trace.json", report)
        report_md = render_report(report)
        write_text(out_dir / "REPORT.md", report_md)
        write_text(out_dir / "reports" / "observability.md", report_md)
        dump_json(out_dir / "summary.json", build_summary(report))
        dump_json(out_dir / "dashboard.json", report["dashboardData"])
        write_text(out_dir / "dashboard.html", build_dashboard_html(report["dashboardData"]))
        write_text(out_dir / "dashboard.md", build_dashboard_md(report["dashboardData"]))
    return report


def build_summary(report: dict[str, Any]) -> dict[str, Any]:
    checks = [{
        "name": c["name"],
        "status": "passed" if c["passed"] else "failed",
        "evidence": c["evidence"],
    } for c in report["thresholdChecks"]]
    sf = report["surefire"]
    passed_count = sum(1 for c in report["thresholdChecks"] if c["passed"])
    return {
        "task": TASK,
        "taskId": TASK,
        "taskName": "可观测性、故障演练与运维手册（E-TRACE）",
        "phase": "P4",
        "status": report["status"],
        "evidenceGrade": "E-A",
        "method": report["method"],
        "date": report["generatedAt"][:10],
        "generatedAt": report["generatedAt"],
        "verifiedAt": now_iso(),
        "producedBy": SCRIPT_REL,
        "gateVerdict": report["gateVerdict"],
        "policy": report["policy"],
        "surefire": {
            "totals": sf["totals"],
            "classes": sf["classes"],
            "requiredCases": sf["requiredCases"],
            "regressionClasses": sf["regressionClasses"],
        },
        "drill": {
            "isolation": report["drill"]["isolation"],
            "scenarios": report["drill"]["scenarios"],
            "metrics": report["drill"]["metrics"],
        },
        "alertDrill": report["alertDrill"],
        "alertSpec": report["alertSpec"],
        "codeTokens": report["codeTokens"],
        "docs": report["docs"],
        "redaction": report["redaction"],
        "thresholdChecks": report["thresholdChecks"],
        "residuals": report["residuals"],
        "problems": report["problems"],
        "checks": checks,
        "gates": {
            "observabilityGate": {
                "status": "passed" if not report["problems"] else "failed",
                "passedCount": passed_count,
                "total": len(report["thresholdChecks"]),
                "failedIds": [c["id"] for c in report["thresholdChecks"] if not c["passed"]],
            },
        },
        "commands": report["commands"],
        "evidenceFiles": report["evidenceFiles"],
        "limitations": report["limitations"],
    }


def _diff_values(prefix: str, a: Any, b: Any, out: list[str], tol: float = 1e-6) -> None:
    if isinstance(a, bool) or isinstance(b, bool):
        if bool(a) != bool(b):
            out.append("%s 不一致：%r != %r" % (prefix, a, b))
        return
    if isinstance(a, (int, float)) and isinstance(b, (int, float)):
        if abs(float(a) - float(b)) > tol:
            out.append("%s 不一致：%r != %r" % (prefix, a, b))
        return
    if isinstance(a, dict) and isinstance(b, dict):
        for key in sorted(set(a) | set(b)):
            _diff_values("%s.%s" % (prefix, key), a.get(key), b.get(key), out, tol)
        return
    if isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b):
            out.append("%s 长度不一致：%d != %d" % (prefix, len(a), len(b)))
            return
        for i, (x, y) in enumerate(zip(a, b)):
            _diff_values("%s[%d]" % (prefix, i), x, y, out, tol)
        return
    if a != b:
        out.append("%s 不一致：%r != %r" % (prefix, a, b))


def verify(root: Path, out_dir: Path) -> int:
    errors: list[str] = []
    required_files = ("e_trace.json", "REPORT.md", "reports/observability.md", "summary.json",
                      "dashboard.html", "dashboard.md", "dashboard.json")
    for name in required_files:
        if not (out_dir / name).exists():
            print("[studio-ai17-trace] VERIFY FAIL: 缺少证据文件 %s（需先执行 --live）" % (out_dir / name))
            return 1
    e_trace = load_json(out_dir / "e_trace.json")
    summary = load_json(out_dir / "summary.json")

    # 1) 原始产物、代码、配置、文档 sha256 未变化
    recorded = {s["name"]: s for s in e_trace.get("sources") or []}
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            errors.append("缺少原始产物 %s" % item["path"])
            continue
        rec = recorded.get(item["name"])
        if not rec:
            errors.append("e_trace 缺少源 %s 记录" % item["name"])
        elif sha256_file(path) != rec.get("sha256"):
            errors.append("源产物 %s sha256 变化（需重跑测试与 --live）" % item["path"])
    rec_code = {c["path"]: c for c in e_trace.get("code") or []}
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            errors.append("缺少代码/配置/文档文件 %s" % rel)
            continue
        rec = rec_code.get(rel)
        if not rec or rec.get("sha256") != sha256_file(path):
            errors.append("代码/配置/文档 %s sha256 变化（需重跑并 --live）" % rel)
    rec_script = (e_trace.get("script") or {}).get("sha256")
    if rec_script != sha256_file(root / SCRIPT_REL):
        errors.append("脚本 %s 与 e_trace.script.sha256 不一致（需重跑 --live）" % SCRIPT_REL)

    # 2) 策略/阈值未被下调
    rec_policy = {k: v for k, v in (e_trace.get("policy") or {}).items() if k not in ("preserved", "note")}
    if rec_policy != POLICY:
        errors.append("e_trace.policy 与脚本 POLICY 不一致（疑似下调覆盖/阈值基线）")

    # 3) 从原始产物独立复算并比对
    try:
        surefire = aggregate_surefire(load_json(root / SUREFIRE_REL))
        drill = analyze_drill(load_json(root / DRILL_REL))
        alert_drill = analyze_alert_drill(load_json(root / ALERT_DRILL_REL))
        alert_spec = analyze_alert_spec(root)
        code_tokens = check_code_tokens(root)
        docs = check_docs(root)
    except EvalError as exc:
        print("[studio-ai17-trace] VERIFY FAIL: %s" % exc)
        return 1

    for name, value in (("surefire", surefire), ("drill", drill), ("alertDrill", alert_drill),
                        ("alertSpec", alert_spec), ("codeTokens", code_tokens), ("docs", docs)):
        _diff_values(name, value, e_trace.get(name) or {}, errors, tol=1e-6)

    recomputed_data = build_dashboard_data({
        "drill": drill, "alertDrill": alert_drill,
    })
    _diff_values("dashboardData", recomputed_data, e_trace.get("dashboardData") or {}, errors, tol=1e-6)
    saved_dashboard = load_json(out_dir / "dashboard.json")
    _diff_values("dashboardJson", recomputed_data, saved_dashboard, errors, tol=1e-6)
    html_text = read_text(out_dir / "dashboard.html")
    md_text = read_text(out_dir / "dashboard.md")
    for sid in POLICY["requiredScenarios"]:
        if sid not in html_text or sid not in md_text:
            errors.append("看板缺少场景标记 %s" % sid)
    for rid in POLICY["requiredAlertRules"]:
        if rid not in html_text or rid not in md_text:
            errors.append("看板缺少告警规则标记 %s" % rid)

    # 4) 复算检查项：全部必须通过且无残留
    recomputed_report = dict(e_trace)
    recomputed_report["surefire"] = surefire
    recomputed_report["drill"] = drill
    recomputed_report["alertDrill"] = alert_drill
    recomputed_report["alertSpec"] = alert_spec
    recomputed_report["codeTokens"] = code_tokens
    recomputed_report["docs"] = docs
    recomputed_report["dashboardData"] = recomputed_data
    recomputed_checks = build_checks(root, recomputed_report)
    _diff_values("thresholdChecks", recomputed_checks, e_trace.get("thresholdChecks") or [], errors, tol=1e-6)
    failed = [c["id"] for c in recomputed_checks if not c["passed"]]
    if failed:
        errors.append("存在未通过的观测/演练检查：%s" % ", ".join(failed))
    if e_trace.get("status") not in ("passed", "PASS_WITH_LIMITATIONS"):
        errors.append("e_trace.status=%r 不是 passed/PASS_WITH_LIMITATIONS" % e_trace.get("status"))
    if e_trace.get("problems"):
        errors.append("e_trace.problems 非空：%s" % e_trace.get("problems"))
    if e_trace.get("residuals"):
        errors.append("e_trace.residuals 必须为空：%s" % e_trace.get("residuals"))
    if not (e_trace.get("limitations") or []):
        errors.append("e_trace.limitations 为空（PASS_WITH_LIMITATIONS 必须声明局限）")

    # 5) 检查项名称不得误声明其它维度
    for c in recomputed_checks:
        if CLAIM_SENSITIVE_NAMES.search(str(c.get("name") or "")):
            errors.append("检查项名称含其它维度敏感词：%s" % c.get("name"))

    # 6) summary 与 e_trace 一致
    if summary.get("task") != TASK:
        errors.append("summary.task 不是 %s" % TASK)
    if summary.get("status") != e_trace.get("status"):
        errors.append("summary.status=%r 与 e_trace.status=%r 不一致" % (
            summary.get("status"), e_trace.get("status")))
    if summary.get("evidenceGrade") != "E-A" or not summary.get("method"):
        errors.append("summary 缺少 evidenceGrade=E-A 或 method")
    sum_checks = summary.get("checks") or []
    if len(sum_checks) != len(recomputed_checks):
        errors.append("summary.checks 数量与 e_trace 检查项不一致")
    else:
        for sc, ec in zip(sum_checks, recomputed_checks):
            want = "passed" if ec["passed"] else "failed"
            if sc.get("name") != ec["name"] or sc.get("status") != want:
                errors.append("summary.checks 与 e_trace 检查项不一致：%s" % sc.get("name"))
    if summary.get("redaction", {}).get("passed") is not True:
        errors.append("summary.redaction 未通过")

    # 7) 证据脱敏复检（raw + 全部生成产物）
    evidence_paths = [root / item["path"] for item in RAW_SOURCES]
    evidence_paths.extend(out_dir / name for name in required_files)
    red = scan_secrets(evidence_paths)
    if not red["passed"]:
        errors.append("证据/日志检出疑似明文密钥或令牌 %d 处（已脱敏摘录）：%s" % (
            red["hitCount"], red["hits"][:3]))

    if errors:
        print("[studio-ai17-trace] VERIFY FAIL errors=%d" % len(errors))
        for e in errors[:40]:
            print("  - %s" % e)
        return 1
    print("[studio-ai17-trace] VERIFY PASS status=%s checks=%d/%d surefire=%d/%d scenarios=%d/%d alerts=%d/%d" % (
        e_trace.get("status"), len(recomputed_checks), len(recomputed_checks),
        surefire.get("totals", {}).get("tests"), surefire.get("totals", {}).get("tests"),
        drill["metrics"]["passedScenarios"], drill["metrics"]["scenarioCount"],
        len([r for r in alert_drill["rules"] if r.get("breachFired") is True]), len(POLICY["requiredAlertRules"])))
    print("[studio-ai17-trace] note: CI 确定性门禁不调用模型/网络/数据库；重跑测试见 commands")
    return 0


def main() -> int:
    root = repo_root()
    ap = argparse.ArgumentParser(description="STUDIO-AI-17 可观测性、故障演练与运维手册（E-TRACE）聚合与门禁")
    ap.add_argument("--live", action="store_true", help="聚合原始测试/演练产物并写出全部证据")
    ap.add_argument("--verify", action="store_true", help="CI 确定性门禁（不调用模型/网络/数据库）")
    ap.add_argument("--out-dir", default=OUT_REL, help="证据输出目录（默认 %s）" % OUT_REL)
    args = ap.parse_args()
    out_dir = (root / args.out_dir) if not os.path.isabs(args.out_dir) else Path(args.out_dir)
    if args.verify:
        return verify(root, out_dir)
    if args.live:
        try:
            report = run_evaluation(root, out_dir, write=True)
        except EvalError as exc:
            print("[studio-ai17-trace] LIVE FAIL: %s" % exc)
            return 1
        passed = sum(1 for c in report["thresholdChecks"] if c["passed"])
        print("[studio-ai17-trace] LIVE %s checks=%d/%d problems=%d" % (
            report["status"], passed, len(report["thresholdChecks"]), len(report["problems"])))
        for c in report["thresholdChecks"]:
            print("  %-4s %-34s %s" % ("PASS" if c["passed"] else "FAIL", c["id"], c["evidence"]))
        for p in report["problems"]:
            print("  - %s" % p)
        return 0 if not report["problems"] else 1
    ap.print_help()
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
