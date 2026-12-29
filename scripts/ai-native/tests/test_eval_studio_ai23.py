# -*- coding: utf-8 -*-
"""STUDIO-AI-23 视觉保真评测脚本的自测（stdlib-only；numpy 相关用例自动跳过）。"""
from __future__ import annotations

import sys
import unittest
from pathlib import Path

HERE = Path(__file__).resolve()
sys.path.insert(0, str(HERE.parents[1]))

import eval_studio_ai23 as m23  # noqa: E402


class Ai23ThresholdTests(unittest.TestCase):
    def test_plan_anchor_matches_vision_protocol(self) -> None:
        root = m23.repo_root()
        protocol = m23.load_json(root / m23.PROTOCOL_REL)
        th = protocol["fidelity"]["thresholds"]
        for kind, anchor in m23.PLAN_THRESHOLDS.items():
            for key, need in anchor.items():
                self.assertIn(key, th[kind])
                self.assertGreaterEqual(float(th[kind][key]), float(need) - 1e-12)

    def test_section311_thresholds_not_lower_than_plan(self) -> None:
        img = m23.SECTION311["imageInputs"]["thresholds"]
        for key, need in img.items():
            self.assertEqual(float(need), float(m23.PLAN_THRESHOLDS["prototype"][key]))
        url = m23.SECTION311["urlInputs"]["thresholds"]
        for key, need in url.items():
            if key == "interactiveElementMapping":
                continue
            self.assertEqual(float(need), float(m23.PLAN_THRESHOLDS["url"][key]))


class Ai23SuiteTests(unittest.TestCase):
    def test_repository_sample_set_validates(self) -> None:
        vs = m23.validate_suite(m23.repo_root())
        self.assertEqual(vs["errors"], [])
        self.assertGreaterEqual(vs["suite"]["sampleCount"], 20)
        self.assertEqual(vs["suite"]["byKind"].get("prototype"), 12)
        self.assertGreaterEqual(vs["suite"]["byKind"].get("url", 0), 10)


class Ai23AggregateTests(unittest.TestCase):
    @staticmethod
    def _row(sid: str, kind: str, value: float, converged: bool, failed: list[str]) -> dict:
        return {
            "id": sid,
            "kind": kind,
            "runnerMetrics": {
                "componentMappingCoverage": value,
                "textAccuracy": value,
                "chartRecognition": 1.0,
                "blockStructureConsistency": value,
                "ssim": value,
                "pixelDiffRatio": 0.05,
                "meanAbsLumaDiff": 5.0,
                "diffRounds": 0,
                "converged": converged,
                "interactiveMappingCoverage": 1.0 if kind == "url" else None,
            },
            "checks": {k: (k not in failed) for k in m23.METRIC_KEYS},
            "failedChecks": failed,
            "artifactRecomputed": {"available": True, "ssim": value, "reproducible": True},
        }

    def test_aggregate_and_checks(self) -> None:
        rows = [
            self._row("a", "prototype", 0.9, True, []),
            self._row("b", "prototype", 0.7, False, ["textAccuracy", "diffConvergence"]),
            self._row("c", "chart", 0.95, True, []),
            self._row("d", "url", 0.95, True, []),
        ]
        agg = m23.aggregate_samples(rows)
        self.assertEqual(agg["prototype"]["total"], 2)
        self.assertAlmostEqual(agg["prototype"]["means"]["ssim"], 0.8)
        self.assertAlmostEqual(agg["prototype"]["convergedRate"], 0.5)
        self.assertEqual(agg["prototype"]["allPassCount"], 1)
        checks, artifact_checks = m23.build_threshold_checks(agg)
        by_id = {c["id"]: c for c in checks}
        self.assertFalse(by_id["prototype.diffConvergence"]["passed"])
        self.assertTrue(by_id["prototype.ssim"]["passed"])
        self.assertEqual(len(artifact_checks), 3)

    def test_artifact_tolerance_flags_mismatch(self) -> None:
        rows = [
            {"id": "x", "kind": "url", "runnerMetrics": {"componentMappingCoverage": 1.0, "textAccuracy": 1.0,
             "chartRecognition": 1.0, "blockStructureConsistency": 1.0, "ssim": 0.80, "pixelDiffRatio": 0.05,
             "meanAbsLumaDiff": 5.0, "diffRounds": 1, "converged": False, "interactiveMappingCoverage": 1.0},
             "checks": {k: True for k in m23.METRIC_KEYS}, "failedChecks": [],
             "artifactRecomputed": {"available": True, "ssim": 0.76, "pixelDiffRatio": 0.05,
                                    "meanAbsLumaDiff": 5.0, "deltaSsim": -0.04, "reproducible": False,
                                    "round0Ssim": 0.79, "round0Accepted": False},
             "artifactStateNote": "mismatch"},
        ]
        integ = m23.build_artifact_integrity(rows)
        self.assertEqual(integ["mismatchSamples"], ["x"])
        self.assertEqual(integ["reproducibleSamples"], 0)


class Ai23EvidenceTests(unittest.TestCase):
    def test_verify_passes_on_committed_evidence(self) -> None:
        root = m23.repo_root()
        out_dir = root / m23.OUT_REL
        if not (out_dir / "e_eval.json").exists():
            self.skipTest("evidence/STUDIO-AI-23 尚未生成")
        self.assertEqual(m23.verify(root, out_dir), 0)


if __name__ == "__main__":
    unittest.main()
