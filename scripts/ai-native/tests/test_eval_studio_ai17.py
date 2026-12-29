# -*- coding: utf-8 -*-
"""STUDIO-AI-17 可观测性、故障演练与运维手册（E-TRACE）脚本自测（stdlib-only，不调用模型/网络/数据库）。"""
from __future__ import annotations

import json
import sys
import tempfile
import unittest
from pathlib import Path

HERE = Path(__file__).resolve()
sys.path.insert(0, str(HERE.parents[1]))

import eval_studio_ai17 as m17  # noqa: E402


def _write(path: Path, text: str) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


class Ai17PolicyTests(unittest.TestCase):
    def test_policy_thresholds_not_lowered(self) -> None:
        p = m17.POLICY
        self.assertGreaterEqual(p["minSurefireClasses"], 14)
        self.assertGreaterEqual(p["minSurefireTests"], 80)
        self.assertEqual(p["requiredScenarios"], [
            "MODEL_TIMEOUT", "MODEL_RATE_LIMITED", "MODEL_UPSTREAM_500",
            "PARTIAL_CHUNK_FAILURE", "DB_REVISION_CONFLICT", "EXPLICIT_CANCEL",
            "CONCURRENT_RUNS",
        ])
        self.assertEqual(p["requiredAlertRules"], [
            "STUDIO-AI-MODEL-TIMEOUT", "STUDIO-AI-FAILURE-RATE",
            "STUDIO-AI-COST-SPIKE", "STUDIO-AI-QUEUE-BACKLOG",
        ])
        self.assertEqual(p["requiredAlertDefaults"], {
            "enabled": True,
            "windowSeconds": 300,
            "modelTimeoutCount": 3,
            "failureRateThreshold": 0.2,
            "failureRateMinRuns": 5,
            "costSpikeMultiplier": 3.0,
            "costSpikeMinUsd": 0.5,
            "queueBacklogThreshold": 64,
            "cooldownSeconds": 60,
        })
        self.assertEqual(len(p["legacyAlertRuleIds"]), 4)
        self.assertGreaterEqual(p["minRunbookChars"], 4000)
        self.assertGreaterEqual(p["minChecklistChars"], 1500)
        self.assertTrue(p["requireZeroFailures"])
        self.assertTrue(p["requireZeroErrors"])
        self.assertTrue(p["requireZeroSkipped"])
        self.assertTrue(p["requireNonPassCasesZero"])
        for field in ("traceId", "runId", "seq", "step", "status", "offsetMs",
                      "durationMs", "promptTokens", "completionTokens", "errorCode"):
            self.assertIn(field, p["requiredTerminalTraceFields"])

    def test_required_cases_and_scenarios_cover_all(self) -> None:
        self.assertEqual(len(m17.REQUIRED_TEST_CASES["StudioAiObservabilityTest"]), 8)
        self.assertEqual(len(m17.REQUIRED_TEST_CASES["StudioAi17FaultDrillTest"]), 7)
        self.assertEqual(m17.REQUIRED_TEST_CASES["StudioAiConcurrencyGuardTest"],
                         ["exposesQueueMetricsSourceForAlertEvaluation"])
        self.assertEqual(set(m17.SCENARIO_EXPECTATIONS), set(m17.POLICY["requiredScenarios"]))
        self.assertEqual(len(m17.REQUIRED_REGRESSION_CLASSES), 11)

    def test_code_and_doc_files_exist(self) -> None:
        root = m17.repo_root()
        for rel in m17.CODE_FILES:
            self.assertTrue((root / rel).exists(), rel)
        for item in m17.RAW_SOURCES:
            self.assertTrue((root / item["path"]).exists(), item["path"])


class Ai17ParserTests(unittest.TestCase):
    def _surefire_raw(self, cases: list[dict]) -> dict:
        return {"classes": [{
            "module": "flowengine-studio-application",
            "class": "org.flowengine.studio.application.ai.DemoTest",
            "tests": len(cases),
            "failures": sum(1 for c in cases if c["status"] == "failed"),
            "errors": 0,
            "skipped": 0,
            "timeElapsedSec": 0.1,
            "reportSha256": "0" * 64,
            "cases": cases,
        }]}

    def test_aggregate_surefire_green_and_failed(self) -> None:
        raw = self._surefire_raw([
            {"name": "a", "status": "passed", "timeSec": 0.1},
            {"name": "b", "status": "passed", "timeSec": 0.2},
        ])
        res = m17.aggregate_surefire(raw)
        self.assertEqual(res["totals"]["status"], "passed")
        self.assertEqual(res["totals"]["tests"], 2)
        self.assertEqual(res["totals"]["nonPassCases"], 0)
        self.assertTrue(all(not r["passed"] for r in res["requiredCases"]),
                        "缺少必需用例时应判定未通过")
        self.assertTrue(all(not r["passed"] for r in res["regressionClasses"]))

        bad = self._surefire_raw([
            {"name": "a", "status": "failed", "timeSec": 0.1},
            {"name": "b", "status": "skipped", "timeSec": 0.0},
        ])
        res_bad = m17.aggregate_surefire(bad)
        self.assertEqual(res_bad["totals"]["status"], "failed")
        self.assertEqual(res_bad["totals"]["failures"], 1)
        self.assertEqual(res_bad["totals"]["nonPassCases"], 2)

    def test_analyze_drill_flags_missing_and_isolation(self) -> None:
        raw = {
            "isolation": {
                "persistence": "in-memory repository + mock draft service (no database writes)",
                "model": "scripted model port (no external network / real model calls)",
                "productionDataTouched": True,
                "tenantDataTouched": False,
            },
            "scenarios": [{"id": "MODEL_TIMEOUT", "title": "t", "status": "failed",
                           "observed": {"runStatus": "FAILED", "draftCreated": True}}],
        }
        res = m17.analyze_drill(raw)
        self.assertTrue(res["problems"])
        self.assertEqual(res["metrics"]["passedScenarios"], 0)
        self.assertEqual(res["metrics"]["scenarioCount"], 7)
        self.assertTrue(any("productionDataTouched" in p for p in res["problems"]))
        self.assertTrue(any("缺少故障演练场景" in p for p in res["problems"]))

    def test_analyze_alert_drill_flags_non_triggered(self) -> None:
        rules = [{
            "ruleId": rid, "metric": "m", "thresholdProperty": "p",
            "normalValue": 0, "normalFired": True,
            "breachValue": 99, "breachFired": False,
            "thresholdConfigurable": False,
        } for rid in m17.POLICY["requiredAlertRules"]]
        res = m17.analyze_alert_drill({"rules": rules, "allRulesTriggerable": False})
        self.assertTrue(res["problems"])
        self.assertFalse(res["allRulesTriggerable"])
        self.assertFalse(res["allRulesConfigurable"])
        self.assertEqual(len(res["rules"]), 4)

    def test_analyze_alert_spec_on_repo_and_tampered(self) -> None:
        root = m17.repo_root()
        res = m17.analyze_alert_spec(root)
        self.assertTrue(res["present"])
        self.assertTrue(res["defaultsMatch"])
        self.assertTrue(res["rulesMatch"])
        self.assertTrue(res["legacyAlertsIntact"])
        self.assertEqual(res["problems"], [])
        with tempfile.TemporaryDirectory() as tmp:
            troot = Path(tmp)
            spec = json.loads((root / m17.ALERT_SPEC_REL).read_text(encoding="utf-8"))
            spec["defaults"]["modelTimeoutCount"] = 999
            _write(troot / m17.ALERT_SPEC_REL, json.dumps(spec, ensure_ascii=False))
            legacy = json.loads((root / m17.LEGACY_ALERTS_REL).read_text(encoding="utf-8"))
            legacy["rules"] = legacy["rules"][:2]
            _write(troot / m17.LEGACY_ALERTS_REL, json.dumps(legacy, ensure_ascii=False))
            bad = m17.analyze_alert_spec(troot)
            self.assertFalse(bad["defaultsMatch"])
            self.assertFalse(bad["legacyAlertsIntact"])
            self.assertTrue(any("defaults" in p for p in bad["problems"]))
            self.assertTrue(any("alerts.json" in p for p in bad["problems"]))

    def test_check_docs_requires_tokens_and_length(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            troot = Path(tmp)
            res = m17.check_docs(troot)
            self.assertFalse(res["passed"])
            self.assertTrue(res["problems"])
            _write(troot / m17.RUNBOOK_REL, "短文档")
            _write(troot / m17.CHECKLIST_REL, "短文档")
            res2 = m17.check_docs(troot)
            self.assertFalse(res2["passed"])
            self.assertTrue(res2["runbook"]["missingTokens"])

    def test_redaction_scan_flags_secret_and_allows_masked(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            leak = root / "leak.log"
            _write(leak, "Authorization: Bearer sk-abcdefghijklmnop\npassword=hunter2secret\n")
            res = m17.scan_secrets([leak])
            self.assertFalse(res["passed"])
            self.assertGreaterEqual(res["hitCount"], 1)
            for hit in res["hits"]:
                self.assertNotIn("hunter2secret", hit["excerpt"])
                self.assertNotIn("sk-abcdefghijklmnop", hit["excerpt"])

            masked = root / "masked.log"
            _write(masked, "Authorization: Bearer *** sk-*** password=*** token=***\n")
            res2 = m17.scan_secrets([masked])
            self.assertTrue(res2["passed"])

    def test_claim_sensitive_names_regex(self) -> None:
        for bad in ("端到端通过", "E2E", "评测集", "Golden Set", "压测达标", "并发稳定", "真实模型"):
            self.assertIsNotNone(m17.CLAIM_SENSITIVE_NAMES.search(bad), bad)
        for ok in ("8 个生成任务同时运行相互隔离", "故障演练", "生成链路回归", "指标看板"):
            self.assertIsNone(m17.CLAIM_SENSITIVE_NAMES.search(ok), ok)


class Ai17EvidenceTests(unittest.TestCase):
    def test_verify_passes_on_committed_evidence(self) -> None:
        root = m17.repo_root()
        out_dir = root / m17.OUT_REL
        if not (out_dir / "e_trace.json").exists():
            self.skipTest("evidence/STUDIO-AI-17 尚未生成")
        self.assertEqual(m17.verify(root, out_dir), 0, "committed 证据应通过 --verify")

    def test_committed_checks_do_not_declare_other_dimensions(self) -> None:
        root = m17.repo_root()
        path = root / m17.OUT_REL / "e_trace.json"
        if not path.exists():
            self.skipTest("evidence/STUDIO-AI-17 尚未生成")
        e_trace = json.loads(path.read_text(encoding="utf-8"))
        checks = e_trace.get("thresholdChecks") or []
        self.assertGreaterEqual(len(checks), 18)
        self.assertTrue(all(c.get("passed") for c in checks), "committed 检查项应全部通过")
        for c in checks:
            self.assertIsNone(m17.CLAIM_SENSITIVE_NAMES.search(c["name"]), c["name"])

    def test_committed_dashboard_contains_scenarios_and_rules(self) -> None:
        root = m17.repo_root()
        dash = root / m17.OUT_REL / "dashboard.json"
        if not dash.exists():
            self.skipTest("evidence/STUDIO-AI-17 尚未生成")
        data = json.loads(dash.read_text(encoding="utf-8"))
        html = (root / m17.OUT_REL / "dashboard.html").read_text(encoding="utf-8")
        for sid in m17.POLICY["requiredScenarios"]:
            self.assertIn(sid, html)
        for rid in m17.POLICY["requiredAlertRules"]:
            self.assertIn(rid, html)
        self.assertEqual(len(data.get("scenarios") or []), 7)
        self.assertEqual(len(data.get("alertRules") or []), 4)


if __name__ == "__main__":
    unittest.main()
