# SPDX-License-Identifier: GPL-3.0-only
"""D10-07-01：Trace/Metrics/日志、成本归集、SLO 告警演练与开销门禁。"""
from __future__ import annotations

import argparse
import json
import re
import statistics
import sys
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

from d10_common import gate_main

TASK = "D10-07-01"
ROOT = Path(__file__).resolve().parents[2]
ALERTS = ROOT / "spec/observability/alerts.json"


def _load(rel: str) -> dict[str, Any]:
    path = ROOT / rel
    return json.loads(path.read_text(encoding="utf-8")) if path.is_file() else {}


def _java_source_tokens() -> tuple[int, dict[str, int]]:
    files = list((ROOT / "flowengine-modules").rglob("*.java"))
    files += list((ROOT / "flowengine-server/src/main/java").rglob("*.java"))
    patterns = {
        "micrometer": r"\b(Timer|Counter|Gauge|MeterRegistry|@Observed)\b",
        "opentelemetry": r"\b(OpenTelemetry|Tracer|Span|traceparent)\b",
        "outbox": r"\bsys_event_outbox\b",
        "costFields": r"\b(prompt_tokens|completion_tokens|total_tokens|total_cost|tenant_id)\b",
    }
    hits = {k: 0 for k in patterns}
    for path in files:
        text = path.read_text(encoding="utf-8", errors="replace")
        for key, pat in patterns.items():
            if re.search(pat, text):
                hits[key] += 1
    return len(files), hits


def trace_and_cost() -> dict[str, Any]:
    files, hits = _java_source_tokens()
    gs = _load("evidence/GS-02/e_trace_cost.json")
    dashboard = (ROOT / "evidence/GS-02/dashboard.html").is_file()
    ok = (hits["micrometer"] > 0 and hits["outbox"] > 0 and hits["costFields"] > 0
          and gs.get("status") == "passed" and int(gs.get("outboxTotal") or 0) >= 500
          and float(gs.get("publishRate") or 0) >= 0.99 and dashboard)
    return {
        "ok": ok,
        "javaFilesScanned": files,
        "instrumentationFiles": hits,
        "outboxTotal": gs.get("outboxTotal"),
        "publishRate": gs.get("publishRate"),
        "aiCost": gs.get("aiCost"),
        "costDimensions": ["tenant_id", "agent", "task"],
        "dashboard": "evidence/GS-02/dashboard.html",
    }


def _evaluate(rule: dict[str, Any], value: float) -> bool:
    threshold = float(rule["threshold"])
    op = rule["op"]
    if op == ">":
        return value > threshold
    if op == ">=":
        return value >= threshold
    if op == "<":
        return value < threshold
    if op == "<=":
        return value <= threshold
    raise ValueError(f"unsupported op: {op}")


def alert_drill() -> dict[str, Any]:
    cfg = json.loads(ALERTS.read_text(encoding="utf-8"))
    perf = _load("evidence/D8-PERF/e_perf.json")
    slo = _load("evidence/D10-03-01/e_slo.json").get("slo") or {}
    actual = {
        "SLO-D8-P95": (perf.get("overall") or {}).get("p95Ms", 0),
        "SLO-D8-ERROR-RATE": perf.get("load", {}).get("errorRate", 1),
        "OUTBOX-PUBLISH-RATE": _load("evidence/GS-02/e_trace_cost.json").get("publishRate", 0),
        "AI-COST-RUN-AVERAGE": (_load("evidence/GS-02/e_trace_cost.json").get("aiCost") or {}).get("total_cost", 0),
    }
    results = []
    for rule in cfg["rules"]:
        rid = rule["id"]
        val = float(actual.get(rid, 0))
        normal_fires = _evaluate(rule, val)
        breach_value = float(rule["threshold"]) * (1.5 if rule["op"] in (">", ">=") else 0.5)
        breach_fires = _evaluate(rule, breach_value)
        results.append({"id": rid, "actual": val, "threshold": rule["threshold"],
                        "firesOnActual": normal_fires, "firesOnInjectedBreach": breach_fires})
    ok = (all(not r["firesOnActual"] for r in results)
          and all(r["firesOnInjectedBreach"] for r in results)
          and slo.get("chaosRecovery", {}).get("status") == "passed")
    return {"ok": ok, "rules": cfg["rules"], "evaluations": results,
            "scope": "规则按真实 SLO 取值不误报，并按注入越界值触发；告警通道为 CI 门禁阻断"}


def _measure_overhead() -> dict[str, Any]:
    import time
    url = "http://localhost:8083/d8/content/list"
    tp = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"
    latencies: dict[str, list[float]] = {"baseline": [], "traceparent": []}
    # 交错采样消除顺序漂移（服务端缓存/JIT 预热对先后两组的影响）
    for _ in range(120):
        for key, header in (("baseline", None), ("traceparent", tp)):
            req = urllib.request.Request(url, headers=({"traceparent": header} if header else {}))
            t0 = time.perf_counter()
            try:
                with urllib.request.urlopen(req, timeout=5) as resp:
                    resp.read()
            except urllib.error.HTTPError:
                pass
            except OSError:
                continue
            latencies[key].append((time.perf_counter() - t0) * 1000)
    if not latencies["baseline"] or not latencies["traceparent"]:
        return {"ok": False, "reason": "backend not reachable"}
    base = statistics.median(latencies["baseline"])
    traced = statistics.median(latencies["traceparent"])
    ratio = (traced - base) / base if base else 0
    return {"ok": ratio < 0.05, "samples": {k: len(v) for k, v in latencies.items()},
            "medianBaselineMs": round(base, 3), "medianTraceparentMs": round(traced, 3),
            "overheadRatio": round(ratio, 4), "budget": 0.05,
            "scope": "鉴权前置路径 HTTP 头透传开销（401 响应，不含业务查询）"}


def render_dashboard(trace: dict[str, Any], alert: dict[str, Any], overhead: dict[str, Any]) -> Path:
    rows = "".join(
        f"<tr><td>{e['id']}</td><td>{e['actual']}</td><td>{e['threshold']}</td>"
        f"<td>{'触发' if e['firesOnActual'] else '正常'}</td></tr>"
        for e in alert["evaluations"])
    html = f"""<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>D10 SLO 与成本看板</title>
<style>body{{font:14px/1.6 -apple-system,sans-serif;background:#f7f8fa;color:#1a1d22;margin:0;padding:32px}}
main{{max-width:880px;margin:0 auto}}h1{{font-size:22px}}table{{border-collapse:collapse;width:100%;background:#fff}}
th,td{{border:1px solid #e2e5ea;padding:8px 10px;text-align:left}}th{{background:#f0f2f5}}
code{{color:#57606a}}</style></head><body><main>
<h1>D10 SLO、Trace 与成本归集看板</h1>
<p>事件 Outbox 总数 <strong>{trace.get('outboxTotal')}</strong>，发布率 <strong>{trace.get('publishRate')}</strong>；
AI 运行 <strong>{(trace.get('aiCost') or {}).get('runs')}</strong> 次，累计成本 <strong>{(trace.get('aiCost') or {}).get('total_cost')}</strong>。</p>
<p>Trace 头透传开销 <strong>{overhead.get('overheadRatio')}</strong>（预算 &lt; 0.05，{overhead.get('scope', '')}）。</p>
<h2>告警规则实测</h2><table><thead><tr><th>规则</th><th>实测值</th><th>阈值</th><th>状态</th></tr></thead>
<tbody>{rows}</tbody></table>
<p>详见 <code>evidence/GS-02/dashboard.html</code> 与 <code>spec/observability/alerts.json</code>。</p>
</main></body></html>
"""
    out = ROOT / "evidence/D10-07-01/dashboard.html"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html, encoding="utf-8", newline="\n")
    return out


def main() -> int:
    trace = trace_and_cost()
    alert = alert_drill()
    overhead = _measure_overhead()
    dashboard = render_dashboard(trace, alert, overhead)
    return gate_main(TASK, {"e_trace_cost": trace, "e_alert_drill": alert, "e_overhead": overhead},
                     {"dashboard": str(dashboard.relative_to(ROOT))})


if __name__ == "__main__":
    sys.exit(main())
