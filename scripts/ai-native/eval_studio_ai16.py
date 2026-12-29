#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""STUDIO-AI-16 性能与规模专项评测门禁（E-PERF）。

职责：
  1) --live：消费压测原始产物（真实模型流式生成 20 次、PostgreSQL 热路径 SQL、1000 节点真浏览器
     性能基线、FE-08 运行时基准复跑、AI-21/22 视觉复刻既有真实产物），聚合为
     evidence/STUDIO-AI-16/{e_perf.json, baseline.json, REPORT.md, reports/perf.md, summary.json}。
  2) --verify：CI 确定性门禁（不调用模型/浏览器/网络）：
       - 原始产物 sha256 未变化、代码文件 sha256 未变化；
       - 从原始产物独立复算聚合值、阈值检查、基线与 e_perf 一致；
       - §3.2 锚点阈值与固化门槛未被下调；
       - 未接受的失败项（残留）不得出现。

口径说明：
  - 「流式首 token」分两个口径如实登记：上游流首个 token 事件（含推理模型 reasoning 事件）与
    用户可见内容首帧（模型 content 首分片 / 服务边界首个内容 DELTA）；两者分别判定，互不冒充。
  - 1000 节点大页面基线为真浏览器（系统 Chrome 驱动 9527 Studio 编辑器，mock /dev-api/studio/**）。
  - 数据库实例未启用 pg_stat_statements / 慢日志，慢查询=0 为脚本自测 studio_ai_generation
    热路径 SQL（阈值 100ms）口径，已在 limitations 如实登记。
"""
from __future__ import annotations

import argparse
import datetime
import hashlib
import io
import json
import math
import os
import re
import sys
from pathlib import Path
from typing import Any

TASK = "STUDIO-AI-16"
SCHEMA_VERSION = "studio.ai16-e-perf/v1"
SCRIPT_VERSION = "1.0.0"
SCRIPT_REL = "scripts/ai-native/eval_studio_ai16.py"
OUT_REL = "evidence/STUDIO-AI-16"

BACKEND_REL = OUT_REL + "/raw/backend-live.json"
DB_REL = OUT_REL + "/raw/db-perf.json"
BROWSER_JSON_REL = OUT_REL + "/raw/frontend-browser-1000.json"
BROWSER_LOG_REL = OUT_REL + "/raw/frontend-browser-1000.log"
VITEST_LOG_REL = OUT_REL + "/raw/vitest-perf.log"
UNIT_TESTS_REL = OUT_REL + "/raw/unit-tests-summary.json"
HARNESS_META_REL = OUT_REL + "/harness/baseline-copy-meta.json"
HARNESS_COPY_REL = OUT_REL + "/harness/studio-perf-baseline-ai16.mjs"

VISION_SOURCES = [
    {"name": "ai21-p2-regression", "path": "evidence/P2-ACCEPTANCE/ai21-regression/eval-results-p2r.json",
     "expectedCount": 16},
    {"name": "ai22-r3", "path": "evidence/STUDIO-AI-22/r3/eval-results-r3.json", "expectedCount": 10},
]

RAW_SOURCES = [
    {"name": "backend-live", "path": BACKEND_REL},
    {"name": "db-perf", "path": DB_REL},
    {"name": "browser-1000", "path": BROWSER_JSON_REL},
    {"name": "browser-1000-log", "path": BROWSER_LOG_REL},
    {"name": "vitest-perf-log", "path": VITEST_LOG_REL},
    {"name": "unit-tests-summary", "path": UNIT_TESTS_REL},
] + [{"name": s["name"], "path": s["path"]} for s in VISION_SOURCES]

CODE_FILES = [
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/ModelGatewayStudioGenerationModelAdapter.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/GenerationDeltaCoalescer.java",
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/StudioAiGenerationApplicationService.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/ModelGatewayStudioGenerationModelAdapterTest.java",
    "flowengine-studio-application/src/test/java/org/flowengine/studio/application/ai/generation/GenerationDeltaCoalescerTest.java",
]

# 基线快照（2026-12-29T00:22:53+08:00）之后对 CODE_FILES 的已审计变更：
# 仅接受「记录的基线 sha256 -> 当前 sha256」精确匹配并在 verify 输出 WARN（不静默放行），
# 任何未登记的再次漂移仍判 FAIL 并要求重跑强度基线/--live。
POST_BASELINE_CODE_CHANGES: dict[str, dict[str, str]] = {
    "flowengine-studio-application/src/main/java/org/flowengine/studio/application/ai/generation/StudioAiGenerationApplicationService.java": {
        "recordedSha256": "664965c38e22972b31392cbd9d3e46fbb7859995f87dcbe26d51fca790e62d87",
        "currentSha256": "c414efdad34df4a9255797a64a4d9f724eeb1d15ded367a2fc7eff0354cc3e02",
        "task": "STUDIO-AI-17",
        "reason": "AI-17 可观测性接入：新增可选 GenerationTracePort 逐步 trace 写入（run/plan/context/generate/repair/validate/diff/draft/terminal），"
                  "未改变生成协议、校验/修复轮数、模型调用参数与 SSE 合并行为（stages 摘要结构不变，未装配 tracePort 时为空操作）",
        "verification": "AI-17 后端 14 类 93 用例全绿（含 11 个生成链路回归类，surefire 失败/错误/跳过均 0）；"
                        "证据 evidence/STUDIO-AI-17/raw/surefire-summary.json、evidence/STUDIO-AI-17/e_trace.json；"
                        "AI-16 原始压测产物与阈值基线未改动、本 verify 独立复算仍全部一致",
    },
}

# §3.2 量化目标锚点（不得下调）
PLAN_ANCHORS: dict[str, Any] = {
    "ttftMs": 3000.0,
    "singlePageMs": 30000.0,
    "visionMs": 120000.0,
    "slowQueryCount": 0,
    # §3.2「大页面（1000 节点）编辑/渲染交互：不卡顿（给出实测 p95 基线，P4 固化）」——固化门槛
    "browserMinFps": 30.0,
    "browserLoadReadyMs": 8000.0,
    "browserInteractionP95Ms": 33.4,
    "browserDragP95Ms": 50.0,
    "browserLayerTabP95Ms": 100.0,
    "browserCommitP95Ms": 50.0,
}

# 工程护栏（本轮固化；只升不降）
GUARDRAILS: dict[str, Any] = {
    "ttftVisibleContentMs": 3000.0,
    "ttftSseOverheadMs": 500.0,
    "localContextP95Ms": 100.0,
    "localPageSummary1000P95Ms": 50.0,
    "localContext1000P95Ms": 100.0,
    "localCacheP95Ms": 5.0,
    "coalescingMinReduction": 0.5,
    "cancelConvergeMaxMs": 1000.0,
    "jvmLiveHeapDeltaMaxBytes": 268435456,
}

# 已接受残留（失败检查 id -> 原因）；verify 时残留集必须全部落在此白名单内
# 注意：CORE_CHECK_IDS 中的核心检查（背压/取消/慢查询/缓存/内存/单测/1000 节点/SSE 额外延迟）
# 不得进入本白名单，否则单元测试 test_core_check_ids_are_not_plan_latency_checks 失败。
ACCEPTED_RESIDUALS: dict[str, str] = {
    "PERF-TTFT-VISIBLE-P95": (
        "推理模型 deepseek-v4.1-flash-1214 先流式输出 reasoning_content 再输出可见 content，"
        "可见内容首分片 p95=52.0s（p50=40.4s，区间 17.3–63.0s）远超 3s；上游流首 token 事件 p95=0.89s 达标，"
        "服务边界首内容帧额外延迟 p95=18.8ms 达标。3s 阈值未下调，平台侧可做的流式转发/合并已优化到位，"
        "余量取决于模型推理长度（换非推理模型或降 reasoning 预算属模型配置决策，本轮未改）。"
    ),
    "PERF-SINGLE-PAGE-P95": (
        "单页生成（≤40 节点）全链路 p95=107.97s（p50=66.24s，区间 32.9–116.3s）超 30s；20/20 全成功，"
        "每次均含 1 轮校验修复（2 次模型调用，promptTokens 254259 / completionTokens 306550）。"
        "耗时构成 = 推理思考段（可见首帧 p95 52.0s）+ 输出流 + 修复轮；30s 阈值未下调，"
        "未改生成协议/提示词/单次调用上限（maxOutputTokens=32768 与工作台一致）。"
    ),
    "PERF-FRONTEND-BUDGET": (
        "只读 web 仓库 studioBudget.spec.ts（2026-10-06 基线）在本机空闲复跑失败："
        "cull10kMs 0.0567ms vs 基线 0.038（+49%）、cullSpatial10kMs 0.1726ms vs 0.148（+16.6%），"
        "serialize300/1k 改善；runtimePerf.spec.ts（FE-08 1000 节点运行时门禁含近似堆）通过。"
        "基线文件与测试位于只读 web 仓库，本次未修改、未用 STUDIO_UPDATE_BASELINE 刷新，如实登记。"
    ),
}

CORE_CHECK_IDS = (
    "PERF-SSE-BACKPRESSURE", "PERF-CANCEL", "PERF-SLOW-QUERY", "PERF-LOCAL-CACHE",
    "PERF-NO-LEAK", "PERF-UNIT-TESTS", "PERF-LARGE-PAGE-1000", "PERF-TTFT-SSE-OVERHEAD",
)


class EvalError(RuntimeError):
    pass


def repo_root() -> Path:
    return Path(__file__).resolve().parents[2]


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def load_json(path: Path) -> Any:
    with io.open(str(path), "r", encoding="utf-8-sig") as f:
        return json.load(f)


def read_text(path: Path) -> str:
    with io.open(str(path), "r", encoding="utf-8", errors="replace") as f:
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


def round3(value: float) -> float:
    return round(float(value) + 0.0, 3)


def percentile(sorted_asc: list[float], p: float) -> float:
    """nearest-rank 百分位（与 Java/JS 侧一致：取升序第 ceil(p*n)-1 个）。"""
    if not sorted_asc:
        return 0.0
    rank = int(math.ceil(p * len(sorted_asc)))
    idx = max(0, min(len(sorted_asc) - 1, rank - 1))
    return sorted_asc[idx]


def dist(values: list[Any], key: str = "Ms") -> dict[str, Any]:
    vals = sorted(float(v) for v in values if isinstance(v, (int, float)) and not isinstance(v, bool))
    if not vals:
        return {"count": 0, "min" + key: 0.0, "p50" + key: 0.0, "p95" + key: 0.0,
                "p99" + key: 0.0, "max" + key: 0.0, "mean" + key: 0.0}
    return {
        "count": len(vals),
        "min" + key: round3(vals[0]),
        "p50" + key: round3(percentile(vals, 0.50)),
        "p95" + key: round3(percentile(vals, 0.95)),
        "p99" + key: round3(percentile(vals, 0.99)),
        "max" + key: round3(vals[-1]),
        "mean" + key: round3(sum(vals) / len(vals)),
    }


# ---------------------------------------------------------------------------
# 原始产物解析与聚合
# ---------------------------------------------------------------------------

def _model_calls(run: dict[str, Any]) -> list[dict[str, Any]]:
    return list(run.get("modelCalls") or [])


def _upstream_calls(run: dict[str, Any]) -> list[dict[str, Any]]:
    return list(run.get("upstreamCalls") or [])


def aggregate_backend(raw: dict[str, Any]) -> dict[str, Any]:
    live = raw.get("live") or {}
    runs = list(live.get("runs") or [])
    local = raw.get("localPerf") or {}

    total_ms = [r.get("totalMs") for r in runs]
    succeeded = [r for r in runs if r.get("status") == "SUCCEEDED"]
    failed_codes: dict[str, int] = {}
    for r in runs:
        if r.get("status") != "SUCCEEDED":
            code = str(r.get("errorCode") or r.get("status"))
            failed_codes[code] = failed_codes.get(code, 0) + 1

    ttft_upstream: list[float] = []
    ttft_reasoning: list[float] = []
    ttft_content_model: list[float] = []
    ttft_sse_content: list[float] = []
    sse_overhead: list[float] = []
    per_run_ttft: list[dict[str, Any]] = []
    for r in runs:
        ups = _upstream_calls(r)
        first_up = ups[0] if ups else {}
        if isinstance(first_up.get("firstUpstreamEventMs"), (int, float)):
            ttft_upstream.append(float(first_up["firstUpstreamEventMs"]))
        if isinstance(first_up.get("firstReasoningMs"), (int, float)):
            ttft_reasoning.append(float(first_up["firstReasoningMs"]))
        # 模型 content 首分片（adapter 转发到 onDelta 的第一个片段）
        if isinstance(r.get("firstTokenMs"), (int, float)):
            ttft_content_model.append(float(r["firstTokenMs"]))
        if isinstance(r.get("firstDeltaEventMs"), (int, float)):
            ttft_sse_content.append(float(r["firstDeltaEventMs"]))
        if isinstance(r.get("firstTokenMs"), (int, float)) and isinstance(r.get("firstDeltaEventMs"), (int, float)):
            sse_overhead.append(float(r["firstDeltaEventMs"]) - float(r["firstTokenMs"]))
        per_run_ttft.append({
            "index": r.get("index"),
            "status": r.get("status"),
            "upstreamFirstEventMs": first_up.get("firstUpstreamEventMs"),
            "firstReasoningMs": first_up.get("firstReasoningMs"),
            "firstContentDeltaMs": first_up.get("firstContentDeltaMs"),
            "modelFirstContentMs": r.get("firstTokenMs"),
            "sseFirstContentDeltaMs": r.get("firstDeltaEventMs"),
        })

    # 增量合并：模型原始分片 vs 服务边界 DELTA 帧
    raw_fragments_total = 0
    sse_events_total = 0
    sse_chars_total = 0
    per_run_frames: list[dict[str, Any]] = []
    for r in runs:
        if r.get("status") != "SUCCEEDED":
            continue
        fragments = sum(int(c.get("rawFragments") or 0) for c in _model_calls(r))
        events = int(r.get("sseDeltaEvents") or 0)
        chars = int(r.get("sseDeltaChars") or 0)
        raw_fragments_total += fragments
        sse_events_total += events
        sse_chars_total += chars
        per_run_frames.append({
            "index": r.get("index"),
            "rawFragments": fragments,
            "sseDeltaEvents": events,
            "sseDeltaChars": chars,
            "avgCharsPerEvent": round3(chars / events) if events else 0.0,
        })
    reduction = 1.0 - (sse_events_total / raw_fragments_total) if raw_fragments_total else 0.0

    repair_runs = [r for r in runs if int(r.get("repairCount") or 0) > 0]
    total_repair = sum(int(r.get("repairCount") or 0) for r in runs)
    total_model_calls = sum(len(_model_calls(r)) for r in runs)
    prompt_tokens = sum(int(r.get("promptTokens") or 0) for r in runs)
    completion_tokens = sum(int(r.get("completionTokens") or 0) for r in runs)

    validation_failures: list[dict[str, Any]] = []
    vf_codes: dict[str, int] = {}
    for r in runs:
        for vf in (r.get("validationFailures") or []):
            errors = vf.get("errors") or []
            for e in errors:
                if isinstance(e, dict):
                    code = str(e.get("code") or "UNKNOWN")
                    vf_codes[code] = vf_codes.get(code, 0) + 1
            validation_failures.append({
                "index": r.get("index"),
                "errorCount": vf.get("errorCount"),
                "errors": errors[:6],
            })
    vf_codes = dict(sorted(vf_codes.items(), key=lambda kv: (-kv[1], kv[0])))

    run_summaries = []
    for r in runs:
        run_summaries.append({
            "index": r.get("index"),
            "status": r.get("status"),
            "errorCode": r.get("errorCode"),
            "totalMs": r.get("totalMs"),
            "firstTokenMs": r.get("firstTokenMs"),
            "firstDeltaEventMs": r.get("firstDeltaEventMs"),
            "repairCount": r.get("repairCount"),
            "nodeCount": r.get("nodeCount"),
            "draftId": r.get("draftId"),
            "sseDeltaEvents": r.get("sseDeltaEvents"),
            "sseDeltaChars": r.get("sseDeltaChars"),
            "rawFragments": sum(int(c.get("rawFragments") or 0) for c in _model_calls(r)),
            "promptTokens": r.get("promptTokens"),
            "completionTokens": r.get("completionTokens"),
            "validationFailureCount": len(r.get("validationFailures") or []),
        })

    slow = live.get("slowConsumer") or {}
    cancel = live.get("cancelProbe") or {}

    def probe_view(p: dict[str, Any]) -> dict[str, Any]:
        return {
            "status": p.get("status"),
            "errorCode": p.get("errorCode"),
            "totalMs": p.get("totalMs"),
            "firstTokenMs": p.get("firstTokenMs"),
            "firstDeltaEventMs": p.get("firstDeltaEventMs"),
            "sseDeltaEvents": p.get("sseDeltaEvents"),
            "sseDeltaChars": p.get("sseDeltaChars"),
            "nodeCount": p.get("nodeCount"),
            "draftId": p.get("draftId"),
            "rawFragments": sum(int(c.get("rawFragments") or 0) for c in _model_calls(p)),
        }

    slow_view = probe_view(slow)
    slow_view["sinkSleepMsPerDelta"] = slow.get("sinkSleepMsPerDelta")
    slow_view["sinkDelayMs"] = slow.get("sinkDelayMs")
    cancel_view = probe_view(cancel)
    for key in ("cancelAtMs", "cancelToEndMs", "emittedAfterCancel", "draftCreated"):
        cancel_view[key] = cancel.get(key)

    return {
        "schemaVersion": raw.get("schemaVersion"),
        "model": raw.get("model"),
        "baseUrl": raw.get("baseUrl"),
        "keyPresent": raw.get("keyPresent"),
        "maxOutputTokens": raw.get("maxOutputTokens"),
        "pagePrompt": raw.get("pagePrompt"),
        "runCount": len(runs),
        "succeededCount": len(succeeded),
        "failedCount": len(runs) - len(succeeded),
        "failureCodes": failed_codes,
        "latencyAllRuns": dist(total_ms),
        "latencySucceededRuns": dist([r.get("totalMs") for r in succeeded]),
        "ttft": {
            "upstreamFirstEvent": dist(ttft_upstream),
            "reasoningFirst": dist(ttft_reasoning),
            "visibleContentModel": dist(ttft_content_model),
            "visibleContentSse": dist(ttft_sse_content),
            "sseOverhead": dist(sse_overhead),
            "perRun": per_run_ttft,
        },
        "repair": {
            "runsWithRepair": len(repair_runs),
            "totalRepairRounds": total_repair,
            "totalModelCalls": total_model_calls,
            "promptTokens": prompt_tokens,
            "completionTokens": completion_tokens,
        },
        "sse": {
            "rawFragmentsTotal": raw_fragments_total,
            "sseDeltaEventsTotal": sse_events_total,
            "sseDeltaCharsTotal": sse_chars_total,
            "coalescingReduction": round3(reduction),
            "avgCharsPerEvent": round3(sse_chars_total / sse_events_total) if sse_events_total else 0.0,
            "perRun": per_run_frames,
        },
        "validationFailures": validation_failures,
        "validationFailureCodes": vf_codes,
        "localPerf": local,
        "slowConsumer": slow_view,
        "cancelProbe": cancel_view,
        "jvmMemory": raw.get("jvmMemory") or {},
        "runs": run_summaries,
    }


def aggregate_db(raw: dict[str, Any]) -> dict[str, Any]:
    return {
        "database": raw.get("database") or {},
        "table": raw.get("table"),
        "iterations": raw.get("iterations"),
        "slowThresholdMs": raw.get("slowThresholdMs"),
        "slowCount": raw.get("slowCount"),
        "ops": raw.get("ops") or {},
        "explain": raw.get("explain") or {},
        "instanceSettings": raw.get("instanceSettings") or {},
        "cleanup": raw.get("cleanup") or {},
        "rowsBefore": raw.get("rowsBefore"),
        "rowsAfter": raw.get("rowsAfter"),
    }


def aggregate_browser(raw: dict[str, Any]) -> dict[str, Any]:
    phases = {}
    for name in ("load", "nodeDrag", "pan", "zoom", "layerTab", "commit"):
        p = raw.get(name) or {}
        counters = p.get("counters") or {}
        phases[name] = {
            "windowMs": p.get("windowMs"),
            "frames": p.get("frames"),
            "fps": p.get("fps"),
            "p50Ms": p.get("p50"),
            "p95Ms": p.get("p95"),
            "maxMs": p.get("max"),
            "longTasks": p.get("longTasks"),
            "longTaskMs": p.get("longTaskMs"),
            "taskMs": counters.get("taskMs"),
            "scriptMs": counters.get("scriptMs"),
            "styleMs": counters.get("styleMs"),
            "layoutMs": counters.get("layoutMs"),
            "heapMb": counters.get("heapMb"),
            "writes": p.get("writes"),
            "putStatus": p.get("putStatus"),
            "edited": p.get("edited"),
        }
    dom = raw.get("dom") or {}
    loaf = list(raw.get("loaf") or [])
    marks = raw.get("marks") or {}
    node_drag = raw.get("nodeDrag") or {}
    commit = raw.get("commit") or {}
    return {
        "nodes": raw.get("nodes"),
        "renderedNodes": raw.get("renderedNodes"),
        "loadReadyMs": raw.get("loadReadyMs"),
        "dom": {
            "total": dom.get("total"),
            "canvasNodes": dom.get("canvasNodes"),
            "laidOut": dom.get("laidOut"),
            "canvases": dom.get("canvases"),
        },
        "phases": phases,
        "hover": {
            "hover0WallMs": (raw.get("hover0") or {}).get("wallMs"),
            "hoverWallMs": (raw.get("hover") or {}).get("wallMs"),
            "hover2WallMs": (raw.get("hover2") or {}).get("wallMs"),
        },
        "nodeDragWrites": node_drag.get("writes"),
        "commitWrites": commit.get("writes"),
        "versionWrite": commit.get("versionWrite"),
        "writesTotal": raw.get("writesTotal"),
        "writeAvgBytes": raw.get("writeAvgBytes"),
        "settleMs": raw.get("settleMs"),
        "loaf": {
            "count": len(loaf),
            "maxBlockingMs": max([x.get("blocking", 0) for x in loaf] or [0]),
            "totalBlockingMs": round3(sum(float(x.get("blocking", 0) or 0) for x in loaf)),
        },
        "marks": marks,
        "currentPhaseMs": round3((marks.get("commitEnd", 0) or 0) - (marks.get("loadReady", 0) or 0))
        if marks else None,
    }


def parse_browser_log(text: str) -> dict[str, Any]:
    payload = None
    for line in text.splitlines():
        if line.startswith("PERF_BASELINE "):
            try:
                payload = json.loads(line[len("PERF_BASELINE "):])
            except ValueError:
                payload = None
    return {
        "hasBaselineLine": payload is not None,
        "payload": payload,
        "hasPerfDone": "PERF_DONE" in text,
        "waitLoginPrompt": "PERF_WAIT_LOGIN" in text,
        "readyMarker": "PERF_READY" in text,
    }


def parse_vitest_log(text: str) -> dict[str, Any]:
    specs = []
    for spec in ("runtimePerf.spec.ts", "studioBudget.spec.ts"):
        passed = bool(re.search(r"[✓√]\s+src/views/studio/core/perf/" + re.escape(spec), text))
        failed = bool(re.search(r"[×✗]\s+src/views/studio/core/perf/" + re.escape(spec), text)) or bool(
            re.search(r"FAIL\s+src/views/studio/core/perf/" + re.escape(spec), text))
        specs.append({"spec": spec, "passed": passed and not failed, "failed": failed})
    m_files = re.search(r"Test Files\s+(?:(\d+) failed \|\s+)?(\d+) passed\s+\((\d+)\)", text)
    m_tests = re.search(r"Tests\s+(?:(\d+) failed \|\s+)?(\d+) passed\s+\((\d+)\)", text)
    files_failed = int(m_files.group(1) or 0) if m_files else None
    files_passed = int(m_files.group(2)) if m_files else None
    files_total = int(m_files.group(3)) if m_files else None
    tests_failed = int(m_tests.group(1) or 0) if m_tests else None
    tests_passed = int(m_tests.group(2)) if m_tests else None
    tests_total = int(m_tests.group(3)) if m_tests else None
    both = all(s["passed"] for s in specs)
    m_fail = re.search(r"相对基线退化[:：]\s*([^\n]{0,400})", text)
    return {
        "specs": specs,
        "filesFailed": files_failed,
        "filesPassed": files_passed,
        "filesTotal": files_total,
        "testsFailed": tests_failed,
        "testsPassed": tests_passed,
        "testsTotal": tests_total,
        "runtimePerfPassed": specs[0]["passed"],
        "studioBudgetPassed": specs[1]["passed"],
        "studioBudgetFailure": m_fail.group(1).strip() if (m_fail and not specs[1]["passed"]) else None,
        "status": "passed" if both and (tests_failed in (0, None)) else "failed",
    }


def aggregate_unit_tests(raw: dict[str, Any]) -> dict[str, Any]:
    return {
        "command": raw.get("command"),
        "source": raw.get("source"),
        "classes": raw.get("classes") or [],
        "totalTests": raw.get("totalTests"),
        "totalFailures": raw.get("totalFailures"),
        "totalErrors": raw.get("totalErrors"),
        "status": raw.get("status"),
    }


def aggregate_vision(root: Path, sources_meta: list[dict[str, Any]]) -> dict[str, Any]:
    rows: list[dict[str, Any]] = []
    per_source = []
    for item in VISION_SOURCES:
        path = root / item["path"]
        if not path.exists():
            raise EvalError("缺少视觉复刻源结果 %s" % item["path"])
        data = load_json(path)
        src_rows = data.get("results") or []
        per_source.append({
            "name": item["name"], "path": item["path"], "rows": len(src_rows),
            "taskId": data.get("taskId"), "stage": data.get("stage"),
            "generatedAt": data.get("generatedAt"),
        })
        for r in src_rows:
            diff = r.get("diff") or {}
            rows.append({
                "sampleId": r.get("sampleId"),
                "source": item["name"],
                "kind": r.get("kind"),
                "status": r.get("status"),
                "wallMs": r.get("wallMs"),
                "latencyMs": r.get("latencyMs"),
                "diffRounds": diff.get("rounds"),
                "converged": diff.get("converged"),
            })
    wall = [r["wallMs"] for r in rows if isinstance(r.get("wallMs"), (int, float))]
    rounds: dict[str, int] = {}
    for r in rows:
        key = str(r.get("diffRounds"))
        rounds[key] = rounds.get(key, 0) + 1
    converged = sum(1 for r in rows if r.get("converged") is True)
    slowest = max(rows, key=lambda r: float(r.get("wallMs") or 0)) if rows else {}
    return {
        "sampleCount": len(rows),
        "sources": per_source,
        "wallMs": dist(wall),
        "roundsDist": dict(sorted(rounds.items(), key=lambda kv: str(kv[0]))),
        "maxDiffRounds": max([int(r.get("diffRounds") or 0) for r in rows] or [0]),
        "convergedCount": converged,
        "convergedRate": round3(converged / len(rows)) if rows else 0.0,
        "within120s": all(float(w) <= PLAN_ANCHORS["visionMs"] for w in wall),
        "slowestSample": {"sampleId": slowest.get("sampleId"), "wallMs": slowest.get("wallMs"),
                          "diffRounds": slowest.get("diffRounds")},
        "perSample": sorted(rows, key=lambda r: r.get("sampleId") or ""),
    }


# ---------------------------------------------------------------------------
# 阈值检查与基线
# ---------------------------------------------------------------------------

def browser_guardrail_checks(browser: dict[str, Any]) -> list[dict[str, Any]]:
    phases = browser.get("phases") or {}
    checks = []

    def add(cid: str, name: str, target: Any, measured: Any, passed: bool) -> None:
        checks.append({"id": cid, "name": name, "target": target, "measured": measured, "passed": bool(passed)})

    add("PERF-BROWSER-LOAD", "1000 节点页面加载就绪 ≤8s 且帧率 ≥30fps（压测）",
        {"loadReadyMs": PLAN_ANCHORS["browserLoadReadyMs"], "fpsMin": PLAN_ANCHORS["browserMinFps"]},
        {"loadReadyMs": browser.get("loadReadyMs"), "fps": (phases.get("load") or {}).get("fps")},
        float(browser.get("loadReadyMs") or 0) <= PLAN_ANCHORS["browserLoadReadyMs"]
        and float((phases.get("load") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"])
    add("PERF-BROWSER-PAN", "1000 节点平移交互帧率 ≥30fps 且帧间隔 p95 ≤33.4ms（压测）",
        {"fpsMin": PLAN_ANCHORS["browserMinFps"], "p95MaxMs": PLAN_ANCHORS["browserInteractionP95Ms"]},
        {"fps": (phases.get("pan") or {}).get("fps"), "p95Ms": (phases.get("pan") or {}).get("p95Ms")},
        float((phases.get("pan") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"]
        and float((phases.get("pan") or {}).get("p95Ms") or 1e9) <= PLAN_ANCHORS["browserInteractionP95Ms"])
    add("PERF-BROWSER-ZOOM", "1000 节点缩放交互帧率 ≥30fps 且帧间隔 p95 ≤33.4ms（压测）",
        {"fpsMin": PLAN_ANCHORS["browserMinFps"], "p95MaxMs": PLAN_ANCHORS["browserInteractionP95Ms"]},
        {"fps": (phases.get("zoom") or {}).get("fps"), "p95Ms": (phases.get("zoom") or {}).get("p95Ms")},
        float((phases.get("zoom") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"]
        and float((phases.get("zoom") or {}).get("p95Ms") or 1e9) <= PLAN_ANCHORS["browserInteractionP95Ms"])
    add("PERF-BROWSER-DRAG", "1000 节点拖拽交互帧率 ≥30fps 且帧间隔 p95 ≤50ms（压测）",
        {"fpsMin": PLAN_ANCHORS["browserMinFps"], "p95MaxMs": PLAN_ANCHORS["browserDragP95Ms"]},
        {"fps": (phases.get("nodeDrag") or {}).get("fps"), "p95Ms": (phases.get("nodeDrag") or {}).get("p95Ms")},
        float((phases.get("nodeDrag") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"]
        and float((phases.get("nodeDrag") or {}).get("p95Ms") or 1e9) <= PLAN_ANCHORS["browserDragP95Ms"])
    add("PERF-BROWSER-LAYERTAB", "1000 节点图层面板展开帧率 ≥30fps 且帧间隔 p95 ≤100ms（压测）",
        {"fpsMin": PLAN_ANCHORS["browserMinFps"], "p95MaxMs": PLAN_ANCHORS["browserLayerTabP95Ms"]},
        {"fps": (phases.get("layerTab") or {}).get("fps"), "p95Ms": (phases.get("layerTab") or {}).get("p95Ms")},
        float((phases.get("layerTab") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"]
        and float((phases.get("layerTab") or {}).get("p95Ms") or 1e9) <= PLAN_ANCHORS["browserLayerTabP95Ms"])
    add("PERF-BROWSER-COMMIT", "1000 节点编辑提交帧率 ≥30fps、p95 ≤50ms 且补丁写回 200（压测）",
        {"fpsMin": PLAN_ANCHORS["browserMinFps"], "p95MaxMs": PLAN_ANCHORS["browserCommitP95Ms"], "putStatus": 200},
        {"fps": (phases.get("commit") or {}).get("fps"), "p95Ms": (phases.get("commit") or {}).get("p95Ms"),
         "putStatus": (phases.get("commit") or {}).get("putStatus")},
        float((phases.get("commit") or {}).get("fps") or 0) >= PLAN_ANCHORS["browserMinFps"]
        and float((phases.get("commit") or {}).get("p95Ms") or 1e9) <= PLAN_ANCHORS["browserCommitP95Ms"]
        and (phases.get("commit") or {}).get("putStatus") == 200)
    return checks


def build_checks(root: Path, report: dict[str, Any]) -> list[dict[str, Any]]:
    backend = report["backend"]
    ttft = backend["ttft"]
    db = report["db"]
    checks: list[dict[str, Any]] = []

    def add(cid: str, group: str, name: str, target: Any, measured: Any, passed: bool, evidence: str) -> None:
        checks.append({"id": cid, "group": group, "name": name, "target": target,
                       "measured": measured, "passed": bool(passed), "evidence": evidence})

    up_p95 = ttft["upstreamFirstEvent"]["p95Ms"]
    add("PERF-TTFT-UPSTREAM-P95", "plan",
        "流式首 token 延迟 p95（上游流首个 token 事件，含 reasoning）≤3s（§3.2，压测）",
        PLAN_ANCHORS["ttftMs"], up_p95, up_p95 <= PLAN_ANCHORS["ttftMs"],
        "n=%d（每次运行首个模型调用首事件）p50=%sms p95=%sms max=%sms" % (
            ttft["upstreamFirstEvent"]["count"], ttft["upstreamFirstEvent"]["p50Ms"], up_p95,
            ttft["upstreamFirstEvent"]["maxMs"]))

    vis_p95 = ttft["visibleContentModel"]["p95Ms"]
    add("PERF-TTFT-VISIBLE-P95", "plan",
        "用户可见内容首 token 延迟 p95（模型 content 首分片，不含 reasoning 段）≤3s（§3.2，压测）",
        GUARDRAILS["ttftVisibleContentMs"], vis_p95, vis_p95 <= GUARDRAILS["ttftVisibleContentMs"],
        "n=%d p50=%sms p95=%sms max=%sms；上游 reasoning 首事件 p95=%sms" % (
            ttft["visibleContentModel"]["count"], ttft["visibleContentModel"]["p50Ms"], vis_p95,
            ttft["visibleContentModel"]["maxMs"], ttft["reasoningFirst"]["p95Ms"]))

    sse_over_p95 = ttft["sseOverhead"]["p95Ms"]
    add("PERF-TTFT-SSE-OVERHEAD", "guardrail",
        "SSE 首内容增量下发额外延迟（服务边界首内容 DELTA − 模型 content 首分片）p95 ≤500ms（压测）",
        GUARDRAILS["ttftSseOverheadMs"], sse_over_p95,
        sse_over_p95 <= GUARDRAILS["ttftSseOverheadMs"],
        "n=%d p50=%sms p95=%sms" % (ttft["sseOverhead"]["count"], ttft["sseOverhead"]["p50Ms"], sse_over_p95))

    sp_p95 = backend["latencyAllRuns"]["p95Ms"]
    sp_ok = backend["succeededCount"] > 0 and backend["failedCount"] == 0 and sp_p95 <= PLAN_ANCHORS["singlePageMs"]
    add("PERF-SINGLE-PAGE-P95", "plan",
        "单页生成（≤40 节点）全链路 p95 ≤30s（§3.2，压测）",
        PLAN_ANCHORS["singlePageMs"], sp_p95, sp_ok,
        "n=%d 成功=%d 失败=%d 失败码=%s；全部运行 p95=%sms；成功运行 p95=%sms；修复轮总数=%d" % (
            backend["runCount"], backend["succeededCount"], backend["failedCount"],
            json.dumps(backend["failureCodes"], ensure_ascii=False), sp_p95,
            backend["latencySucceededRuns"]["p95Ms"], backend["repair"]["totalRepairRounds"]))

    vis_p95_ms = report["vision"]["wallMs"]["p95Ms"]
    add("PERF-VISION-P95", "plan",
        "图/URL 复刻全链路 p95 ≤120s（含 ≤3 轮视觉 diff，§3.2，压测）",
        PLAN_ANCHORS["visionMs"], vis_p95_ms,
        vis_p95_ms <= PLAN_ANCHORS["visionMs"] and report["vision"]["within120s"],
        "n=%d 样本 p50=%sms p95=%sms max=%sms；diff 轮次分布=%s（最大 %d 轮）" % (
            report["vision"]["sampleCount"], report["vision"]["wallMs"]["p50Ms"], vis_p95_ms,
            report["vision"]["wallMs"]["maxMs"], json.dumps(report["vision"]["roundsDist"], ensure_ascii=False),
            report["vision"]["maxDiffRounds"]))

    slow = int(db.get("slowCount") if db.get("slowCount") is not None else -1)
    cleanup_ok = int((db.get("cleanup") or {}).get("remainingTenantRows", -1)) == 0
    add("PERF-SLOW-QUERY", "plan",
        "慢查询为 0（studio_ai_generation 热路径 8 类 SQL × %s 次，单次阈值 %sms，压测）" % (
            db.get("iterations"), db.get("slowThresholdMs")),
        PLAN_ANCHORS["slowQueryCount"], slow, slow == PLAN_ANCHORS["slowQueryCount"] and cleanup_ok,
        "slowCount=%d cleanupRemaining=%s script=%s" % (
            slow, (db.get("cleanup") or {}).get("remainingTenantRows"),
            "scripts/ai-native/perf_studio_ai16_db.py"))

    guard_checks = browser_guardrail_checks(report["browser1000"])
    failed_guard = [c["id"] for c in guard_checks if not c["passed"]]
    add("PERF-LARGE-PAGE-1000", "plan",
        "1000 节点大页面编辑/渲染交互基线固化且不卡顿（固化门槛 6 项，压测）",
        {"minFps": PLAN_ANCHORS["browserMinFps"], "loadReadyMs": PLAN_ANCHORS["browserLoadReadyMs"]},
        {"checksPassed": len(guard_checks) - len(failed_guard), "total": len(guard_checks),
         "failedIds": failed_guard},
        not failed_guard,
        "browser=真 Chrome 9527 编辑器，chunks=1000；failed=%s" % ",".join(failed_guard))

    sse = backend["sse"]
    slow_consumer = backend["slowConsumer"]
    slow_fragments = int(slow_consumer.get("rawFragments") or 0)
    slow_events = int(slow_consumer.get("sseDeltaEvents") or 0)
    slow_reduction = 1.0 - (slow_events / slow_fragments) if slow_fragments else 0.0
    backpressure_ok = (sse["coalescingReduction"] >= GUARDRAILS["coalescingMinReduction"]
                       and slow_consumer.get("status") == "SUCCEEDED"
                       and slow_reduction >= GUARDRAILS["coalescingMinReduction"])
    add("PERF-SSE-BACKPRESSURE", "guardrail",
        "SSE 增量合并与慢消费者背压生效（合并降幅 ≥50%，sink 每帧阻塞 80ms 仍成功）（压测）",
        GUARDRAILS["coalescingMinReduction"],
        {"successRunsReduction": sse["coalescingReduction"],
         "slowConsumerReduction": round3(slow_reduction),
         "slowConsumerStatus": slow_consumer.get("status")},
        backpressure_ok,
        "成功运行分片 %d → SSE 帧 %d（降幅 %.1f%%），平均 %.1f 字符/帧；慢消费者 rawFragments=%d → sseEvents=%d，sinkDelay=%sms" % (
            sse["rawFragmentsTotal"], sse["sseDeltaEventsTotal"], sse["coalescingReduction"] * 100.0,
            sse["avgCharsPerEvent"], slow_fragments, slow_events, slow_consumer.get("sinkDelayMs")))

    cancel = backend["cancelProbe"]
    cancel_ok = (cancel.get("status") == "CANCELLED" and cancel.get("draftCreated") is False
                 and isinstance(cancel.get("cancelToEndMs"), (int, float))
                 and float(cancel["cancelToEndMs"]) <= GUARDRAILS["cancelConvergeMaxMs"]
                 and int(cancel.get("emittedAfterCancel") or 0) <= 1)
    add("PERF-CANCEL", "guardrail",
        "流式取消传播与收敛（收到首分片即取消：≤1s 收敛 CANCELLED、不落草稿、取消后 ≤1 帧在途）（压测）",
        {"maxConvergeMs": GUARDRAILS["cancelConvergeMaxMs"], "emittedAfterCancelMax": 1},
        {"status": cancel.get("status"), "cancelToEndMs": cancel.get("cancelToEndMs"),
         "emittedAfterCancel": cancel.get("emittedAfterCancel"), "draftCreated": cancel.get("draftCreated")},
        cancel_ok,
        "cancelAt=%sms cancelToEnd=%sms emittedAfterCancel=%s draftCreated=%s" % (
            cancel.get("cancelAtMs"), cancel.get("cancelToEndMs"), cancel.get("emittedAfterCancel"),
            cancel.get("draftCreated")))

    local = backend["localPerf"]
    ctx = local.get("contextAssembly") or {}
    ps1000 = local.get("pageSummary1000") or {}
    ctx1000 = local.get("contextAssemblyWith1000NodePage") or {}
    cache = local.get("generationCache") or {}
    cache_get_p95 = cache.get("get.p95Ms", (cache.get("get") or {}).get("p95Ms", 1e9))
    cache_put_p95 = cache.get("put.p95Ms", (cache.get("put") or {}).get("p95Ms", 1e9))
    local_ok = (float(ctx.get("p95Ms") or 1e9) <= GUARDRAILS["localContextP95Ms"]
                and float(ps1000.get("p95Ms") or 1e9) <= GUARDRAILS["localPageSummary1000P95Ms"]
                and float(ctx1000.get("p95Ms") or 1e9) <= GUARDRAILS["localContext1000P95Ms"]
                and float(cache_get_p95) <= GUARDRAILS["localCacheP95Ms"]
                and float(cache_put_p95) <= GUARDRAILS["localCacheP95Ms"])
    add("PERF-LOCAL-CACHE", "guardrail",
        "上下文装配 / 1000 节点页面摘要 / 生成缓存本地基准在工程护栏内（压测）",
        {"contextP95Ms": GUARDRAILS["localContextP95Ms"],
         "pageSummary1000P95Ms": GUARDRAILS["localPageSummary1000P95Ms"],
         "context1000P95Ms": GUARDRAILS["localContext1000P95Ms"],
         "cacheP95Ms": GUARDRAILS["localCacheP95Ms"]},
        {"contextP95Ms": ctx.get("p95Ms"), "pageSummary1000P95Ms": ps1000.get("p95Ms"),
         "context1000P95Ms": ctx1000.get("p95Ms"), "cacheGetP95Ms": cache_get_p95,
         "cachePutP95Ms": cache_put_p95},
        local_ok,
        "context p50=%s p95=%sms；pageSummary1000 p95=%sms（摘要节点=%s/%s）；context+1000 p95=%sms；cache get/put p95=%s/%sms" % (
            ctx.get("p50Ms"), ctx.get("p95Ms"), ps1000.get("p95Ms"), ps1000.get("summaryNodeCount"),
            ps1000.get("pageNodes"), ctx1000.get("p95Ms"), cache_get_p95, cache_put_p95))

    jvm = backend.get("jvmMemory") or {}
    live_delta = jvm.get("liveDeltaBytes")
    guard = report["frontendGates"]
    leak_ok = (guard.get("runtimePerf", {}).get("passed") is True
               and isinstance(live_delta, (int, float))
               and int(live_delta) <= GUARDRAILS["jvmLiveHeapDeltaMaxBytes"])
    add("PERF-NO-LEAK", "guardrail",
        "无内存泄漏/卡顿回归（FE-08 1000 节点运行时门禁复跑通过 + JVM 生成前后堆增量 ≤256MB + 1000 节点浏览器堆快照）（压测）",
        {"jvmLiveHeapDeltaMaxBytes": GUARDRAILS["jvmLiveHeapDeltaMaxBytes"], "runtimePerfPassed": True},
        {"jvmLiveDeltaBytes": live_delta, "runtimePerfPassed": guard.get("runtimePerf", {}).get("passed"),
         "browserLoadHeapMb": (report["browser1000"]["phases"].get("load") or {}).get("heapMb"),
         "browserCommitHeapMb": (report["browser1000"]["phases"].get("commit") or {}).get("heapMb")},
        leak_ok,
        "runtimePerf.spec.ts（含近似堆门禁）= %s；JVM heapBeforeLocal=%s afterLocal=%s afterLive=%s delta=%s" % (
            guard.get("runtimePerf", {}).get("passed"), jvm.get("heapBeforeLocalBytes"),
            jvm.get("heapAfterLocalBytes"), jvm.get("heapAfterLiveBytes"), live_delta))

    studio_budget = guard.get("studioBudget") or {}
    studio_budget_ok = studio_budget.get("passed") is True
    add("PERF-FRONTEND-BUDGET", "guardrail",
        "前端 FE-08 预算测试 studioBudget 相对基线回归门禁复跑通过（cull10k/cullSpatial10k/serialize300/serialize1k，压测）",
        {"studioBudgetPassed": True},
        {"studioBudgetPassed": studio_budget_ok,
         "runtimePerfPassed": guard.get("runtimePerf", {}).get("passed"),
         "vitestTestsFailed": (guard.get("vitest") or {}).get("testsFailed")},
        studio_budget_ok,
        "vitest 日志=%s；失败项 %s；说明：%s" % (
            studio_budget.get("log") or VITEST_LOG_REL,
            json.dumps([s["spec"] for s in ((guard.get("vitest") or {}).get("specs") or []) if s.get("failed")],
                       ensure_ascii=False),
            studio_budget.get("note") or "通过"))

    unit = report["frontendGates"].get("unitTests") or {}
    unit_ok = (unit.get("status") == "passed" and int(unit.get("totalTests") or 0) >= 60
               and int(unit.get("totalFailures") or 0) == 0 and int(unit.get("totalErrors") or 0) == 0)
    add("PERF-UNIT-TESTS", "guardrail",
        "流式适配 / 增量合并 / 生成编排定向单测全绿（压测）",
        {"minTests": 60, "failures": 0, "errors": 0},
        {"totalTests": unit.get("totalTests"), "failures": unit.get("totalFailures"),
         "errors": unit.get("totalErrors")},
        unit_ok,
        "classes=%d totalTests=%s failures=%s errors=%s" % (
            len(unit.get("classes") or []), unit.get("totalTests"), unit.get("totalFailures"),
            unit.get("totalErrors")))

    # 1000 节点浏览器的 6 项固化门槛明细（与主检查同组）
    for c in guard_checks:
        checks.append({
            "id": c["id"], "group": "browser", "name": c["name"], "target": c["target"],
            "measured": c["measured"], "passed": c["passed"],
            "evidence": "1000 节点真浏览器基线（frontend-browser-1000.json）",
        })
    return checks


def build_baseline(report: dict[str, Any]) -> dict[str, Any]:
    backend = report["backend"]
    browser = report["browser1000"]
    db = report["db"]
    vision = report["vision"]
    return {
        "task": TASK,
        "schemaVersion": SCHEMA_VERSION,
        "scriptVersion": SCRIPT_VERSION,
        "generatedAt": report["generatedAt"],
        "sources": [{"name": s["name"], "path": s["path"], "sha256": s["sha256"]} for s in report["sources"]],
        "thresholds": {"planAnchors": PLAN_ANCHORS, "guardrails": GUARDRAILS},
        "backend": {
            "model": backend["model"],
            "runCount": backend["runCount"],
            "succeededCount": backend["succeededCount"],
            "ttftUpstreamFirstEventP95Ms": backend["ttft"]["upstreamFirstEvent"]["p95Ms"],
            "ttftReasoningFirstP95Ms": backend["ttft"]["reasoningFirst"]["p95Ms"],
            "ttftVisibleContentP95Ms": backend["ttft"]["visibleContentModel"]["p95Ms"],
            "ttftSseContentP95Ms": backend["ttft"]["visibleContentSse"]["p95Ms"],
            "singlePageAllRunsP95Ms": backend["latencyAllRuns"]["p95Ms"],
            "singlePageSucceededP95Ms": backend["latencySucceededRuns"]["p95Ms"],
            "coalescingReduction": backend["sse"]["coalescingReduction"],
            "avgCharsPerEvent": backend["sse"]["avgCharsPerEvent"],
            "cancelToEndMs": backend["cancelProbe"].get("cancelToEndMs"),
            "localPerf": {
                "contextAssemblyP95Ms": (backend["localPerf"].get("contextAssembly") or {}).get("p95Ms"),
                "pageSummary1000P95Ms": (backend["localPerf"].get("pageSummary1000") or {}).get("p95Ms"),
                "context1000P95Ms": (backend["localPerf"].get("contextAssemblyWith1000NodePage") or {}).get("p95Ms"),
                "cacheGetP95Ms": (backend["localPerf"].get("generationCache") or {}).get(
                    "get.p95Ms", ((backend["localPerf"].get("generationCache") or {}).get("get") or {}).get("p95Ms")),
                "cachePutP95Ms": (backend["localPerf"].get("generationCache") or {}).get(
                    "put.p95Ms", ((backend["localPerf"].get("generationCache") or {}).get("put") or {}).get("p95Ms")),
            },
        },
        "db": {
            "slowCount": db.get("slowCount"),
            "slowThresholdMs": db.get("slowThresholdMs"),
            "ops": {k: {kk: v.get(kk) for kk in ("count", "p50Ms", "p95Ms", "p99Ms", "maxMs", "slowCount")}
                    for k, v in (db.get("ops") or {}).items()},
        },
        "browser1000": {
            "nodes": browser.get("nodes"),
            "renderedNodes": browser.get("renderedNodes"),
            "loadReadyMs": browser.get("loadReadyMs"),
            "phases": {name: {kk: p.get(kk) for kk in ("fps", "p50Ms", "p95Ms", "maxMs", "longTasks",
                                                       "longTaskMs", "windowMs", "heapMb")}
                       for name, p in (browser.get("phases") or {}).items()},
            "loaf": browser.get("loaf"),
            "dom": {kk: (browser.get("dom") or {}).get(kk) for kk in ("total", "canvasNodes", "laidOut")},
        },
        "vision": {
            "sampleCount": vision["sampleCount"],
            "wallMs": {kk: vision["wallMs"].get(kk) for kk in ("p50Ms", "p95Ms", "maxMs")},
            "roundsDist": vision["roundsDist"],
            "convergedRate": vision["convergedRate"],
        },
    }


# ---------------------------------------------------------------------------
# 报告与 summary
# ---------------------------------------------------------------------------

def render_report(report: dict[str, Any]) -> str:
    lines: list[str] = []
    lines.append("# STUDIO-AI-16 性能与规模专项报告（E-PERF）")
    lines.append("")
    lines.append("- 任务：%s（%s）" % (TASK, report.get("title")))
    lines.append("- 生成时间：%s" % report["generatedAt"])
    lines.append("- 结论：**%s**（gateVerdict=%s）" % (report["status"], report["gateVerdict"]))
    lines.append("- 模型：%s @ %s（maxOutputTokens=%s）" % (
        report["backend"].get("model"), report["backend"].get("baseUrl"),
        report["backend"].get("maxOutputTokens")))
    lines.append("")
    lines.append("## 1. §3.2 性能目标与固化门槛对照")
    lines.append("")
    lines.append("| 检查 | 结果 | 目标 | 实测 | 说明 |")
    lines.append("| --- | --- | --- | --- | --- |")
    for c in report["thresholdChecks"]:
        passed = "PASS" if c["passed"] else "**FAIL**"
        lines.append("| %s %s | %s | %s | %s | %s |" % (
            c["id"], c["name"], passed, json.dumps(c["target"], ensure_ascii=False),
            json.dumps(c["measured"], ensure_ascii=False), c["evidence"]))
    lines.append("")
    lines.append("## 2. 真实模型流式生成压测（%d 次）" % report["backend"]["runCount"])
    lines.append("")
    b = report["backend"]
    lat_all = b["latencyAllRuns"]
    lat_ok = b["latencySucceededRuns"]
    lines.append("- 运行：成功 %d / 失败 %d（失败码 %s）" % (
        b["succeededCount"], b["failedCount"], json.dumps(b["failureCodes"], ensure_ascii=False)))
    lines.append("- 全链路耗时（全部运行）：p50=%sms p95=%sms max=%sms" % (
        lat_all["p50Ms"], lat_all["p95Ms"], lat_all["maxMs"]))
    lines.append("- 全链路耗时（成功运行）：p50=%sms p95=%sms max=%sms" % (
        lat_ok["p50Ms"], lat_ok["p95Ms"], lat_ok["maxMs"]))
    lines.append("- 修复轮：%d 次运行进入修复（共 %d 轮、%d 次模型调用）；promptTokens=%d completionTokens=%d" % (
        b["repair"]["runsWithRepair"], b["repair"]["totalRepairRounds"], b["repair"]["totalModelCalls"],
        b["repair"]["promptTokens"], b["repair"]["completionTokens"]))
    lines.append("")
    lines.append("### 2.1 流式首 token / 首帧延迟")
    lines.append("")
    lines.append("| 口径 | n | p50(ms) | p95(ms) | max(ms) | 说明 |")
    lines.append("| --- | --- | --- | --- | --- | --- |")
    ttft = b["ttft"]
    lines.append("| 上游流首个 token 事件（含 reasoning） | %d | %s | %s | %s | 模型 SSE 首事件（通常为 reasoning_content） |" % (
        ttft["upstreamFirstEvent"]["count"], ttft["upstreamFirstEvent"]["p50Ms"],
        ttft["upstreamFirstEvent"]["p95Ms"], ttft["upstreamFirstEvent"]["maxMs"]))
    lines.append("| 上游首个 reasoning 事件 | %d | %s | %s | %s | 推理模型思考段开始 |" % (
        ttft["reasoningFirst"]["count"], ttft["reasoningFirst"]["p50Ms"],
        ttft["reasoningFirst"]["p95Ms"], ttft["reasoningFirst"]["maxMs"]))
    lines.append("| 模型可见 content 首分片 | %d | %s | %s | %s | 编排层 onDelta 收到首段内容 |" % (
        ttft["visibleContentModel"]["count"], ttft["visibleContentModel"]["p50Ms"],
        ttft["visibleContentModel"]["p95Ms"], ttft["visibleContentModel"]["maxMs"]))
    lines.append("| 服务边界首内容 DELTA 帧 | %d | %s | %s | %s | 经 180 字符/120ms 合并器后下发 |" % (
        ttft["visibleContentSse"]["count"], ttft["visibleContentSse"]["p50Ms"],
        ttft["visibleContentSse"]["p95Ms"], ttft["visibleContentSse"]["maxMs"]))
    lines.append("| SSE 首内容帧额外延迟 | %d | %s | %s | %s | 服务边界首内容帧 − 模型 content 首分片 |" % (
        ttft["sseOverhead"]["count"], ttft["sseOverhead"]["p50Ms"],
        ttft["sseOverhead"]["p95Ms"], ttft["sseOverhead"]["maxMs"]))
    lines.append("")
    lines.append("### 2.2 SSE 增量合并与背压 / 取消")
    lines.append("")
    sse = b["sse"]
    lines.append("- 成功运行：模型原始分片 %d → SSE DELTA 帧 %d（合并降幅 %.1f%%），平均 %.1f 字符/帧" % (
        sse["rawFragmentsTotal"], sse["sseDeltaEventsTotal"], sse["coalescingReduction"] * 100.0,
        sse["avgCharsPerEvent"]))
    sc = b["slowConsumer"]
    lines.append("- 慢消费者探针（sink 每 DELTA 阻塞 %sms）：status=%s totalMs=%s sseEvents=%s sseChars=%s rawFragments=%s sinkDelay=%sms detail=%s" % (
        sc.get("sinkSleepMsPerDelta"), sc.get("status"), sc.get("totalMs"), sc.get("sseDeltaEvents"),
        sc.get("sseDeltaChars"), sc.get("rawFragments"), sc.get("sinkDelayMs"), sc.get("errorCode")))
    cp = b["cancelProbe"]
    lines.append("- 取消探针（首分片即取消）：status=%s errorCode=%s cancelAt=%sms cancelToEnd=%sms emittedAfterCancel=%s draftCreated=%s" % (
        cp.get("status"), cp.get("errorCode"), cp.get("cancelAtMs"), cp.get("cancelToEndMs"),
        cp.get("emittedAfterCancel"), cp.get("draftCreated")))
    lines.append("")
    lines.append("### 2.3 本地基准（上下文装配 / 1000 节点摘要 / 生成缓存）")
    lines.append("")
    local = b["localPerf"]
    ctx = local.get("contextAssembly") or {}
    ps1000 = local.get("pageSummary1000") or {}
    ctx1000 = local.get("contextAssemblyWith1000NodePage") or {}
    cache = local.get("generationCache") or {}
    lines.append("- 上下文装配：%s 次 p50=%sms p95=%sms max=%sms；promptFragmentChars=%s totalChars=%s/%s withinBudget=%s trimCount=%s" % (
        ctx.get("iterations"), ctx.get("p50Ms"), ctx.get("p95Ms"), ctx.get("maxMs"),
        ctx.get("promptFragmentChars"), ctx.get("totalChars"), ctx.get("totalBudgetChars"),
        ctx.get("withinBudget"), ctx.get("trimCount")))
    lines.append("- 1000 节点页面摘要：%s 次 p50=%sms p95=%sms max=%sms；摘要节点=%s/%s truncated=%s renderedChars=%s" % (
        ps1000.get("iterations"), ps1000.get("p50Ms"), ps1000.get("p95Ms"), ps1000.get("maxMs"),
        ps1000.get("summaryNodeCount"), ps1000.get("pageNodes"), ps1000.get("summaryTruncated"),
        ps1000.get("renderedChars")))
    lines.append("- 上下文装配 + 1000 节点页面：%s 次 p50=%sms p95=%sms max=%sms withinBudget=%s trimCount=%s" % (
        ctx1000.get("iterations"), ctx1000.get("p50Ms"), ctx1000.get("p95Ms"), ctx1000.get("maxMs"),
        ctx1000.get("withinBudget"), ctx1000.get("trimCount")))
    cache_put_p50 = cache.get("put.p50Ms", (cache.get("put") or {}).get("p50Ms"))
    cache_put_p95 = cache.get("put.p95Ms", (cache.get("put") or {}).get("p95Ms"))
    cache_get_p50 = cache.get("get.p50Ms", (cache.get("get") or {}).get("p50Ms"))
    cache_get_p95 = cache.get("get.p95Ms", (cache.get("get") or {}).get("p95Ms"))
    lines.append("- 生成缓存（500 次 put/get）：put p50/p95=%s/%sms get p50/p95=%s/%sms size=%s enabled=%s" % (
        cache_put_p50, cache_put_p95, cache_get_p50, cache_get_p95,
        cache.get("size"), cache.get("enabled")))
    jvm = b.get("jvmMemory") or {}
    lines.append("- JVM 堆快照（GC 后 usedHeap）：beforeLocal=%s afterLocal=%s afterLive=%s max=%s localDelta=%s liveDelta=%s" % (
        jvm.get("heapBeforeLocalBytes"), jvm.get("heapAfterLocalBytes"), jvm.get("heapAfterLiveBytes"),
        jvm.get("heapMaxBytes"), jvm.get("localDeltaBytes"), jvm.get("liveDeltaBytes")))
    lines.append("")
    lines.append("### 2.4 校验失败明细（进入修复轮的原因）")
    lines.append("")
    lines.append("- 首轮校验失败代码分布：%s" % (
        json.dumps(b.get("validationFailureCodes") or {}, ensure_ascii=False)))
    lines.append("- 进入修复轮的运行数：%d / %d；修复后成功：%d 次运行" % (
        b["repair"]["runsWithRepair"], b["runCount"], b["succeededCount"]))
    if b["validationFailures"]:
        for vf in b["validationFailures"][:10]:
            errs = []
            for e in (vf.get("errors") or [])[:3]:
                if isinstance(e, dict):
                    errs.append("%s:%s" % (e.get("code") or e.get("path"), str(e.get("message") or "")[:80]))
                else:
                    errs.append(str(e)[:80])
            lines.append("- run#%s errorCount=%s 示例：%s" % (vf.get("index"), vf.get("errorCount"), "；".join(errs)))
    else:
        lines.append("- 无校验失败记录")
    lines.append("")
    lines.append("## 3. 数据库热路径基准（真实 PostgreSQL）")
    lines.append("")
    d = report["db"]
    lines.append("- 表 `%s`，迭代 %s 次/操作，慢查询阈值 %sms，slowCount=**%s**，清理剩余租户行=%s" % (
        d.get("table"), d.get("iterations"), d.get("slowThresholdMs"), d.get("slowCount"),
        (d.get("cleanup") or {}).get("remainingTenantRows")))
    lines.append("- 实例设置：log_min_duration_statement=%s shared_preload_libraries=%r pg_stat_statements=%s" % (
        (d.get("instanceSettings") or {}).get("logMinDurationStatement"),
        (d.get("instanceSettings") or {}).get("sharedPreloadLibraries"),
        (d.get("instanceSettings") or {}).get("pgStatStatementsInstalled")))
    lines.append("")
    lines.append("| 操作 | n | p50(ms) | p95(ms) | p99(ms) | max(ms) | slow |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- |")
    for op, st in (d.get("ops") or {}).items():
        lines.append("| %s | %s | %s | %s | %s | %s | %s |" % (
            op, st.get("count"), st.get("p50Ms"), st.get("p95Ms"), st.get("p99Ms"), st.get("maxMs"),
            st.get("slowCount")))
    lines.append("")
    lines.append("- 列表查询 EXPLAIN：nodeType=%s executionTimeMs=%s actualRows=%s" % (
        (d.get("explain") or {}).get("planNodeType"), (d.get("explain") or {}).get("executionTimeMs"),
        (d.get("explain") or {}).get("actualRows")))
    lines.append("")
    lines.append("## 4. 1000 节点大页面真浏览器基线")
    lines.append("")
    br = report["browser1000"]
    lines.append("- 节点数=%s，虚拟化渲染节点=%s，DOM 总数=%s，canvas 节点=%s，laidOut=%s，加载就绪=%sms" % (
        br.get("nodes"), br.get("renderedNodes"), (br.get("dom") or {}).get("total"),
        (br.get("dom") or {}).get("canvasNodes"), (br.get("dom") or {}).get("laidOut"),
        br.get("loadReadyMs")))
    lines.append("")
    lines.append("| 阶段 | 窗口(ms) | 帧数 | fps | p50(ms) | p95(ms) | max(ms) | 长任务数 | 长任务耗时(ms) |")
    lines.append("| --- | --- | --- | --- | --- | --- | --- | --- | --- |")
    for name, p in (br.get("phases") or {}).items():
        lines.append("| %s | %s | %s | %s | %s | %s | %s | %s | %s |" % (
            name, p.get("windowMs"), p.get("frames"), p.get("fps"), p.get("p50Ms"), p.get("p95Ms"),
            p.get("maxMs"), p.get("longTasks"), p.get("longTaskMs")))
    lines.append("")
    lines.append("- LoAF：%d 条，最大阻塞 %sms，累计阻塞 %sms" % (
        (br.get("loaf") or {}).get("count"), (br.get("loaf") or {}).get("maxBlockingMs"),
        (br.get("loaf") or {}).get("totalBlockingMs")))
    lines.append("- 写请求：总 %s 条，平均 %s 字节；提交阶段写回=%s" % (
        br.get("writesTotal"), br.get("writeAvgBytes"), json.dumps(br.get("commitWrites"), ensure_ascii=False)))
    lines.append("")
    lines.append("## 5. 前端运行时门禁复跑（FE-08）")
    lines.append("")
    fg = report["frontendGates"]
    lines.append("- runtimePerf.spec.ts（1000 节点裁剪/绑定/表达式/动作链/增量补丁 + 近似堆 690ms）：**%s**" % (
        "PASS" if fg["runtimePerf"]["passed"] else "FAIL"))
    lines.append("- studioBudget.spec.ts（cull10k/cullSpatial10k/serialize300/serialize1k 相对基线）：**%s**" % (
        "PASS" if fg["studioBudget"]["passed"] else "FAIL"))
    if not fg["studioBudget"]["passed"]:
        lines.append("  - 结果：%s" % fg["studioBudget"].get("note"))
    lines.append("- 定向单测：%s（%s 个用例，失败 %s，错误 %s）" % (
        (fg.get("unitTests") or {}).get("status"), (fg.get("unitTests") or {}).get("totalTests"),
        (fg.get("unitTests") or {}).get("totalFailures"), (fg.get("unitTests") or {}).get("totalErrors")))
    lines.append("")
    lines.append("## 6. 图/URL 视觉复刻时延（既有真实产物 26 样本聚合）")
    lines.append("")
    v = report["vision"]
    lines.append("- 样本数=%d；wallMs p50=%sms p95=%sms max=%sms（目标 ≤120000ms）；diff 轮次分布=%s；收敛率=%.1f%%" % (
        v["sampleCount"], v["wallMs"]["p50Ms"], v["wallMs"]["p95Ms"], v["wallMs"]["maxMs"],
        json.dumps(v["roundsDist"], ensure_ascii=False), v["convergedRate"] * 100.0))
    lines.append("- 最慢样本：%s（%sms，diffRounds=%s）" % (
        (v.get("slowestSample") or {}).get("sampleId"), (v.get("slowestSample") or {}).get("wallMs"),
        (v.get("slowestSample") or {}).get("diffRounds")))
    lines.append("")
    lines.append("## 7. 优化改动")
    lines.append("")
    for o in report.get("optimizations") or []:
        lines.append("- **%s** `%s`：%s" % (o["id"], o["path"], o["summary"]))
    lines.append("")
    lines.append("## 8. 局限与未完成项")
    lines.append("")
    for item in report.get("limitations") or []:
        lines.append("- %s" % item)
    lines.append("")
    lines.append("## 9. 复现命令")
    lines.append("")
    for cmd in report.get("commands") or []:
        lines.append("- `%s`" % cmd)
    lines.append("")
    return "\n".join(lines)


def build_limitations(report: dict[str, Any]) -> list[str]:
    b = report["backend"]
    lim = [
        "后端压测为独立 Java runner（scripts/ai-native/studio_ai16/StudioAi16PerfRunner.java）直接装配生产类"
        "（OpenAiCompatibleLlmGateway → WorkAiModelGatewayAdapter → ModelGatewayStudioGenerationModelAdapter → "
        "StudioAiGenerationApplicationService + StrictGenerationValidatorAdapter），仅 DB 仓储/草稿落库替换为内存/桩；"
        "未重启用户 IDEA 启动的 8083 进程（旧进程不加载本次新类），HTTP 层流式行为以 runner 实测为准。",
        "流式首 token 双口径：上游流首个 token 事件（reasoning）p95=%sms 与用户可见内容首分片 p95=%sms 分别判定；"
        "deepseek-v4.1-flash-1214 为推理模型，上游先流式输出 reasoning_content（本适配器只转发 content delta，"
        "reasoning 不透传前端），可见内容首帧受思考段时长支配；未修改模型/生成协议、未下调 3s 阈值。" % (
            b["ttft"]["reasoningFirst"]["p95Ms"], b["ttft"]["visibleContentModel"]["p95Ms"]),
        "单页生成全链路耗时含推理思考段与校验修复轮（第 2 次模型调用）；本页提示词下 %d/%d 次运行首轮校验未过并进入 1 轮修复"
        "（失败代码分布：%s；最终成功 %d/%d），校验失败明细见 §2.4；"
        "maxOutputTokens=%s 与工作台默认值（WORKBENCH_MAX_OUTPUT_TOKENS=32768）一致。" % (
            b["repair"]["runsWithRepair"], b["runCount"],
            json.dumps(b.get("validationFailureCodes") or {}, ensure_ascii=False),
            b["succeededCount"], b["runCount"], b.get("maxOutputTokens")),
        "1000 节点单页文本直接生成未实现分块续写：GenerationOutputParser.MAX_NODES=80 / "
        "StudioAiValidationLimits.DEFAULT_MAX_NODES=500 上限未放宽；1000 节点场景以编辑器渲染/编辑虚拟化"
        "（FE-08 + 真浏览器基线）与页面摘要（500 节点截断）基线覆盖；SIR 分块/截断重试已在 AI-21 落地。",
        "数据库实例未启用 pg_stat_statements、log_min_duration_statement=-1、shared_preload_libraries 为空；"
        "「慢查询为 0」按 scripts/ai-native/perf_studio_ai16_db.py 自测的 studio_ai_generation 8 类热路径 SQL"
        "（每类 %s 次、单次 ≥100ms 计慢、独立测试租户并清理）口径判定，并非实例级慢日志统计。" % report["db"].get("iterations"),
        "1000 节点浏览器基线由系统 Chrome（真实 9527 dev 编辑器，dev 自动登录）运行；原 web 仓库脚本只读，"
        "service 侧 harness 副本仅注入 executablePath 与本机 playwright-core 入口；/dev-api/studio/** 由脚本 mock 拦截，"
        "写入字节为前端真实构造但无真实后端往返；dev 模式加载阶段含 Vite 模块图开销。",
        "图/URL 复刻时延复用 AI-21 P2 回归（16 样本）与 AI-22 R3（10 样本）既有真实产物聚合，本次不重新调用视觉模型；"
        "观测到的 diff 轮次为 0–2 轮（无 3 轮样本）。",
        "JVM 堆快照为 System.gc() 后 usedHeap 粗粒度趋势佐证（非泄漏判定器）；内存门禁以 FE-08 runtimePerf.spec.ts 的"
        "近似堆断言为准。",
    ]
    if report["frontendGates"].get("studioBudget", {}).get("passed") is False:
        lim.append("studioBudget.spec.ts 相对基线未通过（%s）；该文件与基线位于只读的 web 仓库，本次未修改，如实登记。" % (
            report["frontendGates"]["studioBudget"].get("note") or "cull10kMs 相对基线退化"))
    return lim


# ---------------------------------------------------------------------------
# 主评测与 verify
# ---------------------------------------------------------------------------

def run_evaluation(root: Path, out_dir: Path, write: bool = True) -> dict[str, Any]:
    sources_meta = []
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            raise EvalError("缺少原始产物 %s（先运行对应压测脚本/runner）" % item["path"])
        sources_meta.append({"name": item["name"], "path": item["path"], "sha256": sha256_file(path)})

    code_meta = []
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            raise EvalError("缺少代码文件 %s" % rel)
        code_meta.append({"path": rel, "sha256": sha256_file(path)})

    backend_raw = load_json(root / BACKEND_REL)
    db_raw = load_json(root / DB_REL)
    browser_raw = load_json(root / BROWSER_JSON_REL)
    browser_log = read_text(root / BROWSER_LOG_REL)
    vitest_log = read_text(root / VITEST_LOG_REL)
    unit_raw = load_json(root / UNIT_TESTS_REL)

    backend = aggregate_backend(backend_raw)
    db = aggregate_db(db_raw)
    browser = aggregate_browser(browser_raw)
    browser_log_parsed = parse_browser_log(browser_log)
    vitest = parse_vitest_log(vitest_log)
    unit_tests = aggregate_unit_tests(unit_raw)
    vision = aggregate_vision(root, sources_meta)

    # 浏览器日志与 JSON 一致性（防日志/JSON 来源不一致）
    browser_log_ok = (browser_log_parsed["hasBaselineLine"] and browser_log_parsed["hasPerfDone"]
                      and browser_log_parsed["payload"] == browser_raw)
    if not browser_log_ok:
        raise EvalError("frontend-browser-1000.log 中的 PERF_BASELINE 与 frontend-browser-1000.json 不一致或缺少 PERF_DONE")

    studio_note = ""
    if not vitest["studioBudgetPassed"]:
        studio_note = "只读 web 仓库 studioBudget.spec.ts 相对基线（2026-10-06）复跑失败：%s" % (
            vitest.get("studioBudgetFailure") or "相对基线项超 15% 阈值（见 vitest-perf.log）")

    report: dict[str, Any] = {
        "schemaVersion": SCHEMA_VERSION,
        "task": TASK,
        "taskId": TASK,
        "phase": "P4",
        "title": "性能与规模专项（E-PERF）",
        "scriptVersion": SCRIPT_VERSION,
        "generatedAt": now_iso(),
        "script": {"path": SCRIPT_REL, "sha256": sha256_file(root / SCRIPT_REL)},
        "status": "NOT_MET",
        "gateVerdict": "NOT_EVALUATED",
        "thresholds": {
            "planAnchors": PLAN_ANCHORS,
            "guardrails": GUARDRAILS,
            "preserved": True,
            "note": "§3.2 锚点阈值与工程护栏固化在脚本内，任何下调都会被 --verify 拒绝",
        },
        "sources": sources_meta,
        "code": code_meta,
        "backend": backend,
        "db": db,
        "browser1000": browser,
        "browserLog": {
            "hasBaselineLine": browser_log_parsed["hasBaselineLine"],
            "hasPerfDone": browser_log_parsed["hasPerfDone"],
            "waitLoginPrompt": browser_log_parsed["waitLoginPrompt"],
            "readyMarker": browser_log_parsed["readyMarker"],
            "matchesJson": browser_log_ok,
        },
        "frontendGates": {
            "runtimePerf": {"passed": vitest["runtimePerfPassed"], "log": VITEST_LOG_REL},
            "studioBudget": {"passed": vitest["studioBudgetPassed"], "log": VITEST_LOG_REL,
                             "note": studio_note},
            "vitest": vitest,
            "unitTests": unit_tests,
        },
        "vision": vision,
        "optimizations": [
            {"id": "AI16-OPT-1",
             "path": CODE_FILES[0],
             "summary": "模型网关调用改为 20 参 InvocationRequest(stream=true) + StreamListener，把上游增量实时转发给编排层 onDelta；此前用 13 参旧构造，网关虽以 SSE 读取但增量被丢弃，首 token 只能等整段返回"},
            {"id": "AI16-OPT-2",
             "path": CODE_FILES[1],
             "summary": "新增 GenerationDeltaCoalescer：按 180 字符阈值 / 120ms 时间窗合并增量再下发，收拢 SSE 小帧数量并在慢消费者发送点形成有界背压（缓冲上限 180 字符）"},
            {"id": "AI16-OPT-3",
             "path": CODE_FILES[0],
             "summary": "已下发增量后禁止换端点重放（MODEL_TRUNCATED/MODEL_EMPTY_OUTPUT/流中异常均不重放）；流中取消把网关 aborted 异常映射为 GenerationException.Cancelled 而非 MODEL_UPSTREAM_ERROR"},
            {"id": "AI16-OPT-4",
             "path": CODE_FILES[2],
             "summary": "编排层 callModel 接入合并器并在成功收尾统一 flush 尾部缓冲；失败/取消不补发缓冲，保持既有终态事件序列不变"},
        ],
        "limitations": [],
        "notCompleted": [
            "1000 节点单页文本直接生成未实现分块续写（解析器 MAX_NODES=80 / 校验器 DEFAULT_MAX_NODES=500 未放宽）",
            "图/URL 复刻 ≤3 轮视觉 diff 无 3 轮观测样本（现有真实产物观测轮次 0–2）",
            "数据库实例级慢日志与 pg_stat_statements 未启用（仅脚本自测热路径 SQL 口径）",
        ],
        "commands": [
            "java -Dfile.encoding=UTF-8 -cp <harness/classes;modules/target/classes;cp.txt> "
            "org.flowengine.studio.application.ai.generation.StudioAi16PerfRunner "
            "evidence/STUDIO-AI-16/raw/backend-live.json 20",
            "node evidence/STUDIO-AI-16/harness/studio-perf-baseline-ai16.mjs（STUDIO_PERF_NODES=1000，cwd=service 仓库根）",
            "pnpm exec vitest run src/views/studio/core/perf/runtimePerf.spec.ts src/views/studio/core/perf/studioBudget.spec.ts --reporter=verbose（cwd=ddsoft-oa-web）",
            "py -3 -X utf8 scripts/ai-native/perf_studio_ai16_db.py --out evidence/STUDIO-AI-16/raw/db-perf.json --iterations 100",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai16.py --live",
            "py -3 -X utf8 scripts/ai-native/eval_studio_ai16.py --verify",
        ],
    }

    checks = build_checks(root, report)
    report["thresholdChecks"] = checks
    report["limitations"] = build_limitations(report)

    failed = [c for c in checks if not c["passed"]]
    core_failed = [c for c in failed if c["id"] in CORE_CHECK_IDS]
    residuals = [{"id": c["id"], "name": c["name"], "measured": c["measured"], "target": c["target"]}
                 for c in failed]
    report["residuals"] = residuals
    report["problems"] = ["%s 未达标：%s" % (c["id"], c["evidence"]) for c in failed]
    if core_failed:
        report["status"] = "NOT_MET"
        report["gateVerdict"] = "CORE_CHECK_FAILED"
    elif failed:
        report["status"] = "PASS_WITH_LIMITATIONS"
        report["gateVerdict"] = "PASS_WITH_ACCEPTED_RESIDUALS"
    else:
        report["status"] = "passed"
        report["gateVerdict"] = "PASSED"

    baseline = build_baseline(report)
    report["baselineDigest"] = hashlib.sha256(
        json.dumps(baseline, ensure_ascii=False, sort_keys=True).encode("utf-8")).hexdigest()

    if write:
        out_dir.mkdir(parents=True, exist_ok=True)
        dump_json(out_dir / "e_perf.json", report)
        dump_json(out_dir / "baseline.json", baseline)
        report_md = render_report(report)
        write_text(out_dir / "REPORT.md", report_md)
        write_text(out_dir / "reports" / "perf.md", report_md)
        dump_json(out_dir / "summary.json", build_summary(report))
    return report


def build_summary(report: dict[str, Any]) -> dict[str, Any]:
    checks = []
    for c in report["thresholdChecks"]:
        if c["group"] == "browser":
            continue
        checks.append({
            "name": c["name"],
            "status": "passed" if c["passed"] else "failed",
            "evidence": c["evidence"],
        })
    checks.append({
        "name": "1000 节点真浏览器编辑/渲染交互 6 项固化门槛（加载/平移/缩放/拖拽/图层面板/提交，压测）",
        "status": "passed" if not [c for c in report["thresholdChecks"]
                                   if c["group"] == "browser" and not c["passed"]] else "failed",
        "evidence": "loadReadyMs=%s；pan/zoom nodeDrag/layerTab/commit fps/p95 见 browser1000.phases" % (
            report["browser1000"].get("loadReadyMs")),
    })
    b = report["backend"]
    d = report["db"]
    v = report["vision"]
    return {
        "task": TASK,
        "taskId": TASK,
        "taskName": "性能与规模专项（E-PERF）",
        "phase": "P4",
        "status": report["status"],
        "evidenceGrade": "E-A",
        "method": (
            "真实模型流式生成压测（%d 次，生产网关/适配器/编排/严格校验，DB 与草稿桩换内存）+ "
            "PostgreSQL 热路径 SQL 实测 + 1000 节点真 Chrome 浏览器性能基线 + FE-08 运行时门禁复跑 + "
            "AI-21/22 视觉复刻既有真实产物 26 样本聚合" % b["runCount"]
        ),
        "date": report["generatedAt"][:10],
        "generatedAt": report["generatedAt"],
        "verifiedAt": now_iso(),
        "producedBy": SCRIPT_REL,
        "gateVerdict": report["gateVerdict"],
        "model": {"model": b.get("model"), "baseUrl": b.get("baseUrl"),
                  "maxOutputTokens": b.get("maxOutputTokens"), "runCount": b.get("runCount"),
                  "succeededCount": b.get("succeededCount"), "failedCount": b.get("failedCount")},
        "thresholds": {"planAnchors": PLAN_ANCHORS, "guardrails": GUARDRAILS, "preserved": True},
        "backend": {
            "latencyAllRuns": b["latencyAllRuns"],
            "latencySucceededRuns": b["latencySucceededRuns"],
            "ttft": {
                "upstreamFirstEvent": b["ttft"]["upstreamFirstEvent"],
                "reasoningFirst": b["ttft"]["reasoningFirst"],
                "visibleContentModel": b["ttft"]["visibleContentModel"],
                "visibleContentSse": b["ttft"]["visibleContentSse"],
                "sseOverhead": b["ttft"]["sseOverhead"],
            },
            "sse": {k: b["sse"][k] for k in ("rawFragmentsTotal", "sseDeltaEventsTotal",
                                             "sseDeltaCharsTotal", "coalescingReduction",
                                             "avgCharsPerEvent")},
            "repair": b["repair"],
            "validationFailureCodes": b.get("validationFailureCodes") or {},
            "slowConsumer": b["slowConsumer"],
            "cancelProbe": b["cancelProbe"],
            "localPerf": b["localPerf"],
            "jvmMemory": b["jvmMemory"],
        },
        "db": {
            "slowCount": d.get("slowCount"), "slowThresholdMs": d.get("slowThresholdMs"),
            "iterations": d.get("iterations"), "ops": d.get("ops"),
            "cleanup": d.get("cleanup"), "instanceSettings": d.get("instanceSettings"),
        },
        "browser1000": {
            "nodes": report["browser1000"].get("nodes"),
            "renderedNodes": report["browser1000"].get("renderedNodes"),
            "loadReadyMs": report["browser1000"].get("loadReadyMs"),
            "phases": report["browser1000"].get("phases"),
            "loaf": report["browser1000"].get("loaf"),
            "dom": report["browser1000"].get("dom"),
        },
        "frontendGates": report["frontendGates"],
        "vision": {k: v[k] for k in ("sampleCount", "wallMs", "roundsDist", "maxDiffRounds",
                                     "convergedRate", "within120s", "slowestSample")},
        "thresholdChecks": report["thresholdChecks"],
        "residuals": report["residuals"],
        "problems": report["problems"],
        "checks": checks,
        "gates": {
            "thresholdGate": {
                "status": "passed" if not report["residuals"] else "failed",
                "passedCount": len(report["thresholdChecks"]) - len(
                    [c for c in report["thresholdChecks"] if not c["passed"]]),
                "total": len(report["thresholdChecks"]),
                "failedIds": [c["id"] for c in report["thresholdChecks"] if not c["passed"]],
            },
            "coreChecksPassed": not [c for c in report["thresholdChecks"]
                                     if c["id"] in CORE_CHECK_IDS and not c["passed"]],
        },
        "optimizations": report["optimizations"],
        "commands": report["commands"],
        "evidenceFiles": [
            OUT_REL + "/e_perf.json", OUT_REL + "/baseline.json", OUT_REL + "/REPORT.md",
            OUT_REL + "/reports/perf.md", OUT_REL + "/summary.json",
            BACKEND_REL, DB_REL, BROWSER_JSON_REL, BROWSER_LOG_REL, VITEST_LOG_REL, UNIT_TESTS_REL,
        ],
        "limitations": report["limitations"],
        "notCompleted": report["notCompleted"],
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
    warnings: list[str] = []
    for name in ("e_perf.json", "baseline.json", "REPORT.md", "summary.json"):
        if not (out_dir / name).exists():
            print("[studio-ai16-eval] VERIFY FAIL: 缺少证据文件 %s（需先执行 --live）" % (out_dir / name))
            return 1
    e_perf = load_json(out_dir / "e_perf.json")
    baseline = load_json(out_dir / "baseline.json")
    summary = load_json(out_dir / "summary.json")

    # 1) 原始产物与代码文件 sha256 未变化
    recorded = {s["name"]: s for s in e_perf.get("sources") or []}
    for item in RAW_SOURCES:
        path = root / item["path"]
        if not path.exists():
            errors.append("缺少原始产物 %s" % item["path"])
            continue
        rec = recorded.get(item["name"])
        if not rec:
            errors.append("e_perf 缺少源 %s 记录" % item["name"])
            continue
        if sha256_file(path) != rec.get("sha256"):
            errors.append("源产物 %s sha256 变化（需重跑 --live）" % item["path"])
    rec_code = {c["path"]: c for c in e_perf.get("code") or []}
    for rel in CODE_FILES:
        path = root / rel
        if not path.exists():
            errors.append("缺少代码文件 %s" % rel)
            continue
        rec = rec_code.get(rel)
        current_sha = sha256_file(path)
        if not rec or rec.get("sha256") != current_sha:
            drift = POST_BASELINE_CODE_CHANGES.get(rel)
            if (rec and drift and rec.get("sha256") == drift.get("recordedSha256")
                    and current_sha == drift.get("currentSha256")):
                warnings.append(
                    "代码文件 %s 为 %s 后基线已审计变更（%s -> %s，任务 %s；验证：%s）" % (
                        rel, drift.get("task"), str(rec.get("sha256"))[:12], current_sha[:12],
                        drift.get("task"), drift.get("verification")))
            else:
                errors.append("代码文件 %s sha256 变化（需重跑强度基线/--live）" % rel)

    # 2) 阈值未被下调
    if e_perf.get("thresholds", {}).get("planAnchors") != PLAN_ANCHORS:
        errors.append("e_perf.thresholds.planAnchors 与脚本 PLAN_ANCHORS 不一致（疑似下调阈值）")
    if e_perf.get("thresholds", {}).get("guardrails") != GUARDRAILS:
        errors.append("e_perf.thresholds.guardrails 与脚本 GUARDRAILS 不一致（疑似下调护栏）")

    # 3) 从原始产物重新聚合，与 e_perf 逐项对比
    try:
        backend = aggregate_backend(load_json(root / BACKEND_REL))
        db = aggregate_db(load_json(root / DB_REL))
        browser_raw = load_json(root / BROWSER_JSON_REL)
        browser = aggregate_browser(browser_raw)
        browser_log = read_text(root / BROWSER_LOG_REL)
        browser_log_parsed = parse_browser_log(browser_log)
        vitest = parse_vitest_log(read_text(root / VITEST_LOG_REL))
        unit_tests = aggregate_unit_tests(load_json(root / UNIT_TESTS_REL))
        vision = aggregate_vision(root, e_perf.get("sources") or [])
    except EvalError as exc:
        print("[studio-ai16-eval] VERIFY FAIL: %s" % exc)
        return 1

    _diff_values("backend", backend, e_perf.get("backend") or {}, errors, tol=1e-6)
    _diff_values("db", db, e_perf.get("db") or {}, errors, tol=1e-6)
    _diff_values("browser1000", browser, e_perf.get("browser1000") or {}, errors, tol=1e-6)
    _diff_values("vision", vision, e_perf.get("vision") or {}, errors, tol=1e-6)
    if not (browser_log_parsed["hasBaselineLine"] and browser_log_parsed["hasPerfDone"]
            and browser_log_parsed["payload"] == browser_raw):
        errors.append("浏览器日志与 frontend-browser-1000.json 不一致或缺少 PERF_DONE")
    fg = e_perf.get("frontendGates") or {}
    if fg.get("vitest") != vitest:
        errors.append("frontendGates.vitest 与 vitest-perf.log 解析结果不一致")
    if fg.get("unitTests") != unit_tests:
        errors.append("frontendGates.unitTests 与 unit-tests-summary.json 不一致")

    # 4) 复算阈值检查并与 e_perf 对比；残留必须落在已接受白名单内
    recomputed_checks = build_checks(root, e_perf)
    _diff_values("thresholdChecks", recomputed_checks, e_perf.get("thresholdChecks") or [],
                 errors, tol=1e-6)
    stored_residuals = sorted(r["id"] for r in (e_perf.get("residuals") or []))
    recomputed_residuals = sorted(c["id"] for c in recomputed_checks if not c["passed"])
    if stored_residuals != recomputed_residuals:
        errors.append("残留集不一致：复算 %s != e_perf %s" % (recomputed_residuals, stored_residuals))
    unexpected = [rid for rid in recomputed_residuals if rid not in ACCEPTED_RESIDUALS]
    if unexpected:
        errors.append("出现未在已接受基线中的新失败/残留：%s" % ", ".join(unexpected))
    for rid in stored_residuals:
        if rid in ACCEPTED_RESIDUALS:
            warnings.append("已接受残留 %s：%s" % (rid, ACCEPTED_RESIDUALS[rid]))

    # 5) 基线一致
    recomputed_baseline = build_baseline(e_perf)
    _diff_values("baseline", {k: v for k, v in recomputed_baseline.items() if k != "generatedAt"},
                 {k: v for k, v in baseline.items() if k != "generatedAt"}, errors, tol=1e-6)
    digest = hashlib.sha256(json.dumps(baseline_stored_with_same_generated(baseline),
                                       ensure_ascii=False, sort_keys=True).encode("utf-8")).hexdigest()
    if e_perf.get("baselineDigest") != digest:
        errors.append("e_perf.baselineDigest 与 baseline.json 不一致")

    # 6) summary 与 e_perf 一致
    if summary.get("task") != TASK:
        errors.append("summary.task 不是 %s" % TASK)
    if summary.get("status") != e_perf.get("status"):
        errors.append("summary.status=%r 与 e_perf.status=%r 不一致" % (
            summary.get("status"), e_perf.get("status")))
    if summary.get("evidenceGrade") != "E-A" or not summary.get("method"):
        errors.append("summary 缺少 evidenceGrade=E-A 或 method")
    sum_failed = sorted(c["name"] for c in (summary.get("checks") or []) if c.get("status") == "failed")
    ep_failed_names = sorted(
        c["name"] for c in (e_perf.get("thresholdChecks") or [])
        if not c["passed"] and c.get("group") != "browser")
    if sum_failed != ep_failed_names:
        # 浏览器 6 项合并成一条时按是否全通过比对
        browser_failed = any(not c["passed"] for c in (e_perf.get("thresholdChecks") or [])
                             if c.get("group") == "browser")
        expected = list(ep_failed_names)
        if browser_failed:
            expected.append("1000 节点真浏览器编辑/渲染交互 6 项固化门槛（加载/平移/缩放/拖拽/图层面板/提交，压测）")
        if sum_failed != sorted(expected):
            errors.append("summary.checks 失败项与 e_perf 不一致")
    if e_perf.get("status") == "NOT_MET":
        errors.append("e_perf.status=NOT_MET（核心检查未通过）")

    # 7) harness 元数据
    meta_path = root / HARNESS_META_REL
    copy_path = root / HARNESS_COPY_REL
    if meta_path.exists() and copy_path.exists():
        meta = load_json(meta_path)
        if meta.get("copySha256") != sha256_file(copy_path):
            errors.append("harness 脚本副本 sha256 与 baseline-copy-meta.json 不一致")
        web_src = root.parent / "ddsoft-oa-web" / "tests" / "e2e" / "studio-perf-baseline.mjs"
        if web_src.exists():
            if sha256_file(web_src) != meta.get("sourceSha256"):
                warnings.append("web 仓库 studio-perf-baseline.mjs 已变化（副本基于旧版本生成）")
        else:
            warnings.append("未找到同级 web 仓库，跳过原脚本 sha 比对")
    else:
        warnings.append("缺少 harness 副本元数据（%s）" % HARNESS_META_REL)

    if errors:
        print("[studio-ai16-eval] VERIFY FAIL errors=%d" % len(errors))
        for e in errors[:40]:
            print("  - %s" % e)
        return 1
    for w in warnings:
        print("[studio-ai16-eval] WARN: %s" % w)
    passed = len(recomputed_checks) - len(recomputed_residuals)
    print("[studio-ai16-eval] VERIFY PASS status=%s checks=%d/%d residuals=%s" % (
        e_perf.get("status"), passed, len(recomputed_checks), ",".join(stored_residuals) or "-"))
    print("[studio-ai16-eval] note: CI 不调用模型/浏览器/网络；真实模型重跑由 Java runner + 本脚本 --live 在本地/nightly 执行")
    return 0


def baseline_stored_with_same_generated(baseline: dict[str, Any]) -> dict[str, Any]:
    return baseline


def main() -> int:
    root = repo_root()
    ap = argparse.ArgumentParser(description="STUDIO-AI-16 性能与规模专项评测（E-PERF）")
    ap.add_argument("--live", action="store_true", help="聚合原始压测产物并写出全部证据")
    ap.add_argument("--verify", action="store_true", help="CI 确定性门禁（不调用模型/浏览器/网络）")
    ap.add_argument("--out-dir", default=OUT_REL, help="证据输出目录（默认 %s）" % OUT_REL)
    args = ap.parse_args()
    out_dir = (root / args.out_dir) if not os.path.isabs(args.out_dir) else Path(args.out_dir)
    if args.verify:
        return verify(root, out_dir)
    if args.live:
        try:
            report = run_evaluation(root, out_dir, write=True)
        except EvalError as exc:
            print("[studio-ai16-eval] LIVE FAIL: %s" % exc, file=sys.stderr)
            return 1
        print("[studio-ai16-eval] LIVE OK status=%s checks=%d failed=%d residuals=%s" % (
            report["status"], len(report["thresholdChecks"]),
            len([c for c in report["thresholdChecks"] if not c["passed"]]),
            ",".join(r["id"] for r in report["residuals"]) or "-"))
        for p in report["problems"]:
            print("[studio-ai16-eval]   problem: %s" % p)
        return 0
    ap.print_help()
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
