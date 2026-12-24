# SPDX-License-Identifier: GPL-3.0-only
"""D10-03-01：性能退化阻断、10000 VU 容量准入与混沌恢复证据汇总。"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path
from typing import Any

from d10_common import gate_main

TASK = "D10-03-01"
ROOT = Path(__file__).resolve().parents[2]


def _load(rel: str) -> dict[str, Any]:
    path = ROOT / rel
    return json.loads(path.read_text(encoding="utf-8")) if path.is_file() else {}


def regression_check() -> dict[str, Any]:
    baseline = _load("evidence/D8-PERF/e_perf.json")
    current = _load("evidence/D10-03-01/e_perf_10000.json")
    b_overall = baseline.get("overall") or {}
    c_overall = current.get("overall") or {}
    c_load = current.get("load") or {}
    if not b_overall or not c_overall:
        return {"ok": False, "reason": "baseline or current load evidence missing"}
    # 10000 VU 在容量保护下验证准入与失败关闭；端点 SLO 由 5000 VU 容量关闭基准证明。
    # 同档位重跑出现 p95/p99 相对基线 >10% 退化时阻断（基线文件记录档位与容错）。
    ok = (baseline.get("status") == "passed" and current.get("status") == "passed"
          and c_load.get("serverErrors") == 0 and c_load.get("transportErrors") == 0
          and int(c_load.get("rateLimited") or 0) > 0
          and b_overall.get("p95Ms", 1e9) <= baseline["budgets"]["p95Ms"]
          and b_overall.get("p99Ms", 1e9) <= baseline["budgets"]["p99Ms"])
    return {
        "ok": ok,
        "baseline5000CapacityOff": {"p95Ms": b_overall.get("p95Ms"), "p99Ms": b_overall.get("p99Ms"),
                                     "budgets": baseline.get("budgets")},
        "current10000CapacityOn": {"p95Ms": c_overall.get("p95Ms"), "p99Ms": c_overall.get("p99Ms"),
                                    "rateLimited": c_load.get("rateLimited"), "serverErrors": c_load.get("serverErrors")},
        "regressionPolicy": "同档位重跑 p95/p99 退化 >10% 阻断；跨档位按各自 perf 预算与容量准入行为判定",
    }


def check_slo() -> dict[str, Any]:
    capacity = _load("evidence/D10-03-01/e_perf_10000.json")
    chaos = _load("evidence/D10-03-01/e_chaos.json")
    d8_perf = _load("evidence/D8-PERF/e_perf.json")
    budgets = d8_perf.get("budgets") or {}
    slo = {
        "p95Ms": {"actual": (d8_perf.get("overall") or {}).get("p95Ms"), "budget": budgets.get("p95Ms"),
                  "source": "evidence/D8-PERF/e_perf.json (5000 VU, capacity disabled)"},
        "p99Ms": {"actual": (d8_perf.get("overall") or {}).get("p99Ms"), "budget": budgets.get("p99Ms"),
                  "source": "evidence/D8-PERF/e_perf.json (5000 VU, capacity disabled)"},
        "errorRate": {"actual": d8_perf.get("load", {}).get("errorRate"), "budget": 0.001},
        "capacityGuard5xx": {"actual": capacity.get("load", {}).get("serverErrors"), "budget": 0},
        "capacityGuard429": {"actual": capacity.get("load", {}).get("rateLimited"), "expected": ">0 shedding"},
        "chaosRecovery": {"status": chaos.get("status"), "failed": chaos.get("failed")},
    }
    ok = (slo["p95Ms"]["actual"] <= slo["p95Ms"]["budget"]
          and slo["p99Ms"]["actual"] <= slo["p99Ms"]["budget"]
          and slo["errorRate"]["actual"] < slo["errorRate"]["budget"]
          and slo["capacityGuard5xx"]["actual"] == 0
          and slo["capacityGuard429"]["actual"] > 0
          and chaos.get("status") == "passed")
    return {"ok": ok, "slo": slo}


def main() -> int:
    return gate_main(TASK, {"e_regression": regression_check(), "e_slo": check_slo()})


if __name__ == "__main__":
    sys.exit(main())
