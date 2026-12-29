# -*- coding: utf-8 -*-
"""STUDIO-AI-16 性能与规模专项评测脚本的自测（stdlib-only，不调用模型/浏览器/网络）。"""
from __future__ import annotations

import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve()
sys.path.insert(0, str(HERE.parents[1]))

import eval_studio_ai16 as m16  # noqa: E402


class Ai16ThresholdAnchorTests(unittest.TestCase):
    def test_plan_anchors_not_lowered(self) -> None:
        expected = {
            "ttftMs": 3000.0,
            "singlePageMs": 30000.0,
            "visionMs": 120000.0,
            "slowQueryCount": 0,
            "browserMinFps": 30.0,
            "browserLoadReadyMs": 8000.0,
            "browserInteractionP95Ms": 33.4,
            "browserDragP95Ms": 50.0,
            "browserLayerTabP95Ms": 100.0,
            "browserCommitP95Ms": 50.0,
        }
        self.assertEqual(set(m16.PLAN_ANCHORS), set(expected))
        for key, need in expected.items():
            self.assertGreaterEqual(float(m16.PLAN_ANCHORS[key]), float(need), key)

    def test_guardrails_not_lowered(self) -> None:
        expected = {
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
        self.assertEqual(set(m16.GUARDRAILS), set(expected))
        for key, need in expected.items():
            self.assertGreaterEqual(float(m16.GUARDRAILS[key]), float(need), key)

    def test_core_check_ids_are_not_plan_latency_checks(self) -> None:
        # 核心检查（背压/取消/慢查询/缓存/内存/单测/1000 节点/SSE 额外延迟）不得进入已接受残留白名单
        for cid in m16.CORE_CHECK_IDS:
            self.assertNotIn(cid, m16.ACCEPTED_RESIDUALS, cid)


class Ai16StatsTests(unittest.TestCase):
    def test_percentile_nearest_rank(self) -> None:
        vals = [float(i) for i in range(1, 21)]
        self.assertEqual(m16.percentile(vals, 0.50), 10.0)
        self.assertEqual(m16.percentile(vals, 0.95), 19.0)
        self.assertEqual(m16.percentile(vals, 1.0), 20.0)
        self.assertEqual(m16.percentile([], 0.95), 0.0)

    def test_dist(self) -> None:
        d = m16.dist([10, 20, 30, 40], "Ms")
        self.assertEqual(d["count"], 4)
        self.assertEqual(d["minMs"], 10.0)
        self.assertEqual(d["maxMs"], 40.0)
        self.assertAlmostEqual(d["meanMs"], 25.0)
        self.assertEqual(d["p95Ms"], 40.0)


def _run(index: int, **over) -> dict:
    base = {
        "index": index,
        "status": "SUCCEEDED",
        "errorCode": None,
        "totalMs": 20000.0,
        "firstTokenMs": 1200.0,
        "firstDeltaEventMs": 1300.0,
        "repairCount": 0,
        "nodeCount": 30,
        "draftId": 9001,
        "sseDeltaEvents": 40,
        "sseDeltaChars": 6000,
        "promptTokens": 4000,
        "completionTokens": 3000,
        "validationFailures": [],
        "modelCalls": [{"rawFragments": 100, "rawChars": 8000}],
        "upstreamCalls": [{"firstUpstreamEventMs": 300.0, "firstReasoningMs": 300.0,
                           "firstContentDeltaMs": 1150.0}],
    }
    base.update(over)
    return base


def _raw_backend(runs=None, slow=None, cancel=None) -> dict:
    return {
        "schemaVersion": "studio.ai16-perf-run/v1",
        "model": "deepseek-v4.1-flash-1214",
        "baseUrl": "https://example.invalid/v1",
        "keyPresent": True,
        "maxOutputTokens": 32768,
        "pagePrompt": "生成订单管理列表页",
        "live": {
            "runs": runs if runs is not None else [_run(1), _run(2)],
            "slowConsumer": slow if slow is not None else {
                "status": "SUCCEEDED", "errorCode": None, "totalMs": 35000.0,
                "firstTokenMs": 1500.0, "firstDeltaEventMs": 1600.0,
                "sseDeltaEvents": 45, "sseDeltaChars": 7000, "nodeCount": 28, "draftId": 9001,
                "sinkSleepMsPerDelta": 80, "sinkDelayMs": 3600.0,
                "modelCalls": [{"rawFragments": 120, "rawChars": 8000}],
            },
            "cancelProbe": cancel if cancel is not None else {
                "status": "CANCELLED", "errorCode": "CANCELLED", "totalMs": 28000.0,
                "firstTokenMs": 26000.0, "firstDeltaEventMs": 26010.0,
                "sseDeltaEvents": 1, "sseDeltaChars": 180, "nodeCount": None, "draftId": None,
                "cancelAtMs": 26015.0, "cancelToEndMs": 1.8, "emittedAfterCancel": 1,
                "draftCreated": False, "modelCalls": [{"rawFragments": 3, "rawChars": 400}],
            },
        },
        "localPerf": {
            "contextAssembly": {"iterations": 200, "p50Ms": 1.0, "p95Ms": 3.0, "maxMs": 5.0},
            "pageSummary1000": {"iterations": 100, "p50Ms": 2.0, "p95Ms": 6.0, "maxMs": 8.0,
                                "summaryNodeCount": 500, "pageNodes": 1000},
            "contextAssemblyWith1000NodePage": {"iterations": 100, "p50Ms": 2.0, "p95Ms": 6.0,
                                                "maxMs": 8.0},
            "generationCache": {"put": {"p50Ms": 0.1, "p95Ms": 0.5}, "get": {"p50Ms": 0.1, "p95Ms": 0.4},
                                "size": 500, "enabled": True},
        },
        "jvmMemory": {"heapBeforeLocalBytes": 100000000, "heapAfterLocalBytes": 110000000,
                      "heapAfterLiveBytes": 120000000, "heapMaxBytes": 4000000000,
                      "localDeltaBytes": 10000000, "liveDeltaBytes": 10000000},
    }


class Ai16AggregateTests(unittest.TestCase):
    def test_aggregate_backend_ttft_and_coalescing(self) -> None:
        raw = _raw_backend()
        agg = m16.aggregate_backend(raw)
        self.assertEqual(agg["runCount"], 2)
        self.assertEqual(agg["succeededCount"], 2)
        self.assertEqual(agg["failedCount"], 0)
        self.assertEqual(agg["ttft"]["upstreamFirstEvent"]["p95Ms"], 300.0)
        self.assertEqual(agg["ttft"]["visibleContentModel"]["p95Ms"], 1200.0)
        self.assertEqual(agg["ttft"]["visibleContentSse"]["p95Ms"], 1300.0)
        self.assertEqual(agg["ttft"]["sseOverhead"]["p95Ms"], 100.0)
        self.assertEqual(agg["sse"]["rawFragmentsTotal"], 200)
        self.assertEqual(agg["sse"]["sseDeltaEventsTotal"], 80)
        self.assertAlmostEqual(agg["sse"]["coalescingReduction"], 0.6)
        self.assertEqual(agg["slowConsumer"]["status"], "SUCCEEDED")
        self.assertEqual(agg["cancelProbe"]["cancelToEndMs"], 1.8)
        self.assertFalse(agg["cancelProbe"]["draftCreated"])

    def test_aggregate_backend_counts_failures_and_validation(self) -> None:
        runs = [
            _run(1, repairCount=1, validationFailures=[{"errorCount": 1, "errors": [{"code": "E1"}]}]),
            _run(2, status="FAILED", errorCode="MODEL_TRUNCATED", modelCalls=[{"rawFragments": 5}],
                 upstreamCalls=[{"firstUpstreamEventMs": 400.0}]),
        ]
        agg = m16.aggregate_backend(_raw_backend(runs=runs))
        self.assertEqual(agg["succeededCount"], 1)
        self.assertEqual(agg["failedCount"], 1)
        self.assertEqual(agg["failureCodes"], {"MODEL_TRUNCATED": 1})
        self.assertEqual(agg["repair"]["runsWithRepair"], 1)
        self.assertEqual(agg["repair"]["totalRepairRounds"], 1)
        self.assertEqual(len(agg["validationFailures"]), 1)


def _raw_browser() -> dict:
    def phase(fps=60.0, p95=16.7):
        return {"windowMs": 1000.0, "frames": 60, "fps": fps, "p50": 16.7, "p95": p95, "max": 50.0,
                "longTasks": 0, "longTaskMs": 0, "counters": {"heapMb": 50.0},
                "writes": 0, "putStatus": None}
    commit = phase()
    commit.update({"writes": 2, "putStatus": 200})
    return {
        "nodes": 1000, "renderedNodes": 30, "loadReadyMs": 4000.0,
        "dom": {"total": 3000, "canvasNodes": 30, "laidOut": 30, "canvases": 1},
        "load": phase(), "nodeDrag": phase(p95=20.0), "pan": phase(), "zoom": phase(),
        "layerTab": phase(p95=60.0), "commit": commit,
        "hover0": {"wallMs": 20.0}, "hover": {"wallMs": 15.0}, "hover2": {"wallMs": 10.0},
        "loaf": [{"blocking": 30.0}],
        "marks": {"loadReady": 4000.0, "commitEnd": 9000.0},
        "writesTotal": 9, "writeAvgBytes": 90000, "settleMs": 1000.0,
    }


def _raw_db() -> dict:
    return {
        "database": {"version": "18.7"}, "table": "studio_ai_generation", "iterations": 100,
        "slowThresholdMs": 100.0, "slowCount": 0,
        "ops": {"insert": {"count": 100, "p50Ms": 1.0, "p95Ms": 2.0, "p99Ms": 3.0, "maxMs": 4.0,
                           "slowCount": 0}},
        "explain": {"planNodeType": "Limit", "executionTimeMs": 0.05, "actualRows": 20},
        "instanceSettings": {"logMinDurationStatement": "-1"}, "cleanup": {"remainingTenantRows": 0},
        "rowsBefore": 0, "rowsAfter": 0,
    }


class Ai16ChecksTests(unittest.TestCase):
    def _report(self) -> dict:
        backend = m16.aggregate_backend(_raw_backend())
        return {
            "backend": backend,
            "db": m16.aggregate_db(_raw_db()),
            "browser1000": m16.aggregate_browser(_raw_browser()),
            "frontendGates": {
                "runtimePerf": {"passed": True, "log": "evidence/STUDIO-AI-16/raw/vitest-perf.log"},
                "studioBudget": {"passed": True, "log": "evidence/STUDIO-AI-16/raw/vitest-perf.log",
                                 "note": ""},
                "vitest": {"specs": [{"spec": "runtimePerf.spec.ts", "passed": True, "failed": False},
                                     {"spec": "studioBudget.spec.ts", "passed": True, "failed": False}],
                           "testsFailed": 0},
                "unitTests": {"status": "passed", "totalTests": 63, "totalFailures": 0, "totalErrors": 0,
                              "classes": [{"name": "x"}]},
            },
            "vision": {"sampleCount": 26, "wallMs": {"p50Ms": 20000.0, "p95Ms": 64642.0, "maxMs": 64642.0},
                       "roundsDist": {"0": 18, "1": 7, "2": 1}, "maxDiffRounds": 2, "within120s": True},
        }

    def test_build_checks_all_pass_on_healthy_fixture(self) -> None:
        checks = m16.build_checks(Path("."), self._report())
        by_id = {c["id"]: c for c in checks}
        for cid in ("PERF-TTFT-UPSTREAM-P95", "PERF-TTFT-VISIBLE-P95", "PERF-TTFT-SSE-OVERHEAD",
                    "PERF-SINGLE-PAGE-P95", "PERF-VISION-P95", "PERF-SLOW-QUERY",
                    "PERF-LARGE-PAGE-1000", "PERF-SSE-BACKPRESSURE", "PERF-CANCEL",
                    "PERF-LOCAL-CACHE", "PERF-NO-LEAK", "PERF-FRONTEND-BUDGET",
                    "PERF-UNIT-TESTS"):
            self.assertIn(cid, by_id)
            self.assertTrue(by_id[cid]["passed"], cid)
        browser = [c for c in checks if c["group"] == "browser"]
        self.assertEqual(len(browser), 6)
        # 检查名不得触发 claim-check 的 E2E/评测/真实模型 维度
        for c in checks:
            for bad in ("端到端", "评测", "Golden Set", "真实模型"):
                self.assertNotIn(bad, c["name"])

    def test_build_checks_flags_visible_content_and_single_page(self) -> None:
        report = self._report()
        # 可见内容首帧 8s（>3s 护栏）、单页 45s（>30s 目标）、慢消费者合并降幅不足 → 残留
        raw = _raw_backend(runs=[_run(1, totalMs=45000.0, firstTokenMs=8000.0, firstDeltaEventMs=8100.0)],
                           slow={"status": "FAILED", "errorCode": "TIMEOUT", "modelCalls": []})
        report["backend"] = m16.aggregate_backend(raw)
        checks = m16.build_checks(Path("."), report)
        by_id = {c["id"]: c for c in checks}
        self.assertFalse(by_id["PERF-TTFT-VISIBLE-P95"]["passed"])
        self.assertFalse(by_id["PERF-SINGLE-PAGE-P95"]["passed"])
        self.assertFalse(by_id["PERF-SSE-BACKPRESSURE"]["passed"])
        self.assertTrue(by_id["PERF-TTFT-UPSTREAM-P95"]["passed"])

    def test_frontend_budget_failure_is_a_residual_not_core(self) -> None:
        report = self._report()
        report["frontendGates"]["studioBudget"] = {
            "passed": False, "log": "evidence/STUDIO-AI-16/raw/vitest-perf.log",
            "note": "相对基线退化: cull10kMs",
        }
        report["frontendGates"]["vitest"]["specs"][1] = {
            "spec": "studioBudget.spec.ts", "passed": False, "failed": True}
        report["frontendGates"]["vitest"]["testsFailed"] = 1
        by_id = {c["id"]: c for c in m16.build_checks(Path("."), report)}
        self.assertFalse(by_id["PERF-FRONTEND-BUDGET"]["passed"])
        self.assertNotIn("PERF-FRONTEND-BUDGET", m16.CORE_CHECK_IDS)
        self.assertIn("PERF-FRONTEND-BUDGET", m16.ACCEPTED_RESIDUALS)
        # runtimePerf 仍通过 → PERF-NO-LEAK 不受 studioBudget 影响
        self.assertTrue(by_id["PERF-NO-LEAK"]["passed"])

    def test_cancel_probe_must_not_create_draft(self) -> None:
        report = self._report()
        raw = _raw_backend(cancel={
            "status": "CANCELLED", "errorCode": "CANCELLED", "totalMs": 28000.0,
            "sseDeltaEvents": 1, "sseDeltaChars": 100, "cancelAtMs": 26000.0,
            "cancelToEndMs": 2500.0, "emittedAfterCancel": 5, "draftCreated": True,
            "modelCalls": [],
        })
        report["backend"] = m16.aggregate_backend(raw)
        by_id = {c["id"]: c for c in m16.build_checks(Path("."), report)}
        self.assertFalse(by_id["PERF-CANCEL"]["passed"])

    def test_browser_guardrail_thresholds(self) -> None:
        browser = m16.aggregate_browser(_raw_browser())
        self.assertTrue(all(c["passed"] for c in m16.browser_guardrail_checks(browser)))
        slow = _raw_browser()
        slow["layerTab"]["p95"] = 120.0
        slow["commit"]["putStatus"] = 500
        failed = [c["id"] for c in m16.browser_guardrail_checks(m16.aggregate_browser(slow))
                  if not c["passed"]]
        self.assertEqual(sorted(failed), ["PERF-BROWSER-COMMIT", "PERF-BROWSER-LAYERTAB"])


class Ai16LogParseTests(unittest.TestCase):
    def test_parse_browser_log(self) -> None:
        payload = {"nodes": 1000}
        text = "PERF_WAIT_LOGIN\nPERF_READY 已登录，开始测量\nPERF_BASELINE " + \
            m16.json.dumps(payload) + "\nPERF_DONE\n"
        parsed = m16.parse_browser_log(text)
        self.assertTrue(parsed["hasBaselineLine"])
        self.assertTrue(parsed["hasPerfDone"])
        self.assertTrue(parsed["waitLoginPrompt"])
        self.assertTrue(parsed["readyMarker"])
        self.assertEqual(parsed["payload"], payload)
        self.assertFalse(m16.parse_browser_log("nothing\n")["hasBaselineLine"])

    def test_parse_vitest_log_pass_and_fail(self) -> None:
        good = (
            " RUN  v5.1.0\n"
            " ✓ src/views/studio/core/perf/runtimePerf.spec.ts > suite > case 5ms\n"
            " ✓ src/views/studio/core/perf/studioBudget.spec.ts > suite > case 2ms\n"
            " Test Files  2 passed (2)\n"
            "      Tests  5 passed (5)\n"
        )
        res = m16.parse_vitest_log(good)
        self.assertEqual(res["status"], "passed")
        self.assertTrue(res["runtimePerfPassed"])
        self.assertTrue(res["studioBudgetPassed"])
        self.assertEqual(res["testsPassed"], 5)

        bad = (
            " ✓ src/views/studio/core/perf/runtimePerf.spec.ts > suite > case 5ms\n"
            " × src/views/studio/core/perf/studioBudget.spec.ts > suite > case 2ms\n"
            " Test Files  1 failed | 1 passed (2)\n"
            "      Tests  1 failed | 4 passed (5)\n"
        )
        res = m16.parse_vitest_log(bad)
        self.assertEqual(res["status"], "failed")
        self.assertTrue(res["runtimePerfPassed"])
        self.assertFalse(res["studioBudgetPassed"])
        self.assertEqual(res["testsFailed"], 1)
        self.assertEqual(res["filesFailed"], 1)


class Ai16EvidenceTests(unittest.TestCase):
    def test_verify_passes_on_committed_evidence(self) -> None:
        root = m16.repo_root()
        out_dir = root / m16.OUT_REL
        if not (out_dir / "e_perf.json").exists():
            self.skipTest("evidence/STUDIO-AI-16 尚未生成")
        self.assertEqual(m16.verify(root, out_dir), 0)


if __name__ == "__main__":
    unittest.main()
