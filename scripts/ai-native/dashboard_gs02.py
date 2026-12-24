"""Render the GS-02 Trace & Cost dashboard from live Outbox / AI run data."""
from __future__ import annotations

import argparse
import html
import json
import os
import subprocess
from datetime import datetime
from pathlib import Path

from common import dump_json, repo_root, write_text


SQL = r"""
SELECT json_build_object(
  'generatedAt', to_char(now(), 'YYYY-MM-DD"T"HH24:MI:SSOF'),
  'outboxTotal', (SELECT count(*) FROM ai_outbox_event),
  'outboxPending', (SELECT count(*) FROM ai_outbox_event WHERE status = 'PENDING'),
  'outboxFailed', (SELECT count(*) FROM ai_outbox_event WHERE status = 'FAILED'),
  'outboxByType', (SELECT COALESCE(json_agg(row_to_json(t)), '[]'::json) FROM (
      SELECT event_type, status, count(*)::int AS count,
             COALESCE(round(avg(extract(epoch FROM (published_at - created_at)))::numeric, 3), 0) AS avg_publish_lag_sec
      FROM ai_outbox_event GROUP BY event_type, status ORDER BY event_type, status) t),
  'recentEvents', (SELECT COALESCE(json_agg(row_to_json(t)), '[]'::json) FROM (
      SELECT event_id::text AS event_id, event_type, aggregate_type, aggregate_id, status,
             to_char(created_at, 'YYYY-MM-DD HH24:MI:SS') AS created_at,
             to_char(published_at, 'YYYY-MM-DD HH24:MI:SS') AS published_at
      FROM ai_outbox_event ORDER BY id DESC LIMIT 20) t),
  'aiCost', (SELECT row_to_json(c) FROM (
      SELECT count(*)::int AS runs,
             COALESCE(sum(prompt_tokens), 0)::bigint AS prompt_tokens,
             COALESCE(sum(completion_tokens), 0)::bigint AS completion_tokens,
             COALESCE(sum(total_tokens), 0)::bigint AS total_tokens,
             COALESCE(round(sum(cost)::numeric, 6), 0) AS total_cost,
             COALESCE(round(avg(duration_ms)::numeric, 2), 0) AS avg_duration_ms
      FROM fe_ai_run) c),
  'aiRunsByStatus', (SELECT COALESCE(json_agg(row_to_json(t)), '[]'::json) FROM (
      SELECT status, count(*)::int AS count,
             COALESCE(sum(total_tokens), 0)::bigint AS total_tokens,
             COALESCE(round(sum(cost)::numeric, 6), 0) AS cost
      FROM fe_ai_run GROUP BY status ORDER BY status) t),
  'modelPricing', (SELECT COALESCE(json_agg(row_to_json(t)), '[]'::json) FROM (
      SELECT model_key, input_price, output_price FROM fe_ai_model ORDER BY model_key) t)
)
"""


def query(container: str, db: str) -> dict:
    proc = subprocess.run(
        ["docker", "exec", container, "psql", "-U", "postgres", "-d", db, "-tAc", SQL],
        capture_output=True, text=True, encoding="utf-8", errors="replace",
    )
    if proc.returncode != 0:
        raise RuntimeError(proc.stderr.strip() or proc.stdout.strip())
    output = proc.stdout.strip()
    if not output:
        raise RuntimeError("empty dashboard query result")
    return json.loads(output)


def render_html(data: dict, db: str) -> str:
    by_type = data.get("outboxByType") or []
    recent = data.get("recentEvents") or []
    cost = data.get("aiCost") or {}
    total = max(1, int(data.get("outboxTotal") or 0))
    published = sum(int(r.get("count", 0)) for r in by_type if r.get("status") == "PUBLISHED")
    publish_rate = published / total
    lag_rows = [float(r.get("avg_publish_lag_sec") or 0) for r in by_type if float(r.get("avg_publish_lag_sec") or 0) > 0]
    max_lag = max(lag_rows) if lag_rows else 0.0
    type_rows = "\n".join(
        f"<tr><td>{html.escape(str(r.get('event_type')))}</td><td>{html.escape(str(r.get('status')))}</td>"
        f"<td>{int(r.get('count', 0))}</td><td>{float(r.get('avg_publish_lag_sec') or 0):.3f}s</td></tr>"
        for r in by_type
    )
    recent_rows = "\n".join(
        f"<tr><td class='mono'>{html.escape(str(r.get('event_id')))}</td><td>{html.escape(str(r.get('event_type')))}</td>"
        f"<td>{html.escape(str(r.get('aggregate_type')))}#{html.escape(str(r.get('aggregate_id')))}</td>"
        f"<td><span class='badge {html.escape(str(r.get('status')).lower())}'>{html.escape(str(r.get('status')))}</span></td>"
        f"<td>{html.escape(str(r.get('created_at') or ''))}</td><td>{html.escape(str(r.get('published_at') or ''))}</td></tr>"
        for r in recent
    )
    status_rows = "\n".join(
        f"<tr><td>{html.escape(str(r.get('status')))}</td><td>{int(r.get('count', 0))}</td>"
        f"<td>{int(r.get('total_tokens', 0))}</td><td>{float(r.get('cost') or 0):.6f}</td></tr>"
        for r in (data.get("aiRunsByStatus") or [])
    )
    return f"""<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>DDSOFT OA · Trace & Cost Dashboard (GS-02)</title>
<style>
body{{margin:0;background:#0f172a;color:#e2e8f0;font:14px/1.6 -apple-system,"Segoe UI","Microsoft YaHei",sans-serif}}
header{{padding:24px 32px;border-bottom:1px solid #1e293b}} h1{{margin:0;font-size:20px}} .sub{{color:#94a3b8;font-size:12px}}
main{{padding:24px 32px;max-width:1280px}} .grid{{display:grid;grid-template-columns:repeat(4,1fr);gap:16px;margin-bottom:24px}}
.card{{background:#172033;border:1px solid #26334d;border-radius:12px;padding:16px 18px}} .label{{color:#94a3b8;font-size:12px}}
.value{{font-size:26px;font-weight:600;margin-top:4px}} .ok{{color:#4ade80}} .warn{{color:#fbbf24}} .bad{{color:#f87171}}
section{{background:#172033;border:1px solid #26334d;border-radius:12px;padding:18px;margin-bottom:20px}}
h2{{font-size:15px;margin:0 0 12px}} table{{width:100%;border-collapse:collapse}} th,td{{text-align:left;padding:8px 10px;border-bottom:1px solid #26334d}}
th{{color:#94a3b8;font-weight:500;font-size:12px}} .mono{{font-family:ui-monospace,Consolas,monospace;font-size:12px}}
.badge{{display:inline-block;padding:2px 8px;border-radius:999px;font-size:11px;background:#334155}} .badge.published{{background:#14532d;color:#86efac}}
.badge.failed{{background:#7f1d1d;color:#fecaca}} .badge.pending{{background:#78350f;color:#fde68a}}
.notice{{color:#94a3b8;font-size:12px;margin-top:8px}}
</style></head><body>
<header><h1>DDSOFT OA · Trace &amp; Cost Dashboard</h1>
<div class="sub">GS-02 Golden Slice · DB {html.escape(db)} · generated {html.escape(str(data.get("generatedAt") or ""))}</div></header>
<main>
<div class="grid">
  <div class="card"><div class="label">Outbox 事件总量</div><div class="value">{int(data.get("outboxTotal") or 0)}</div></div>
  <div class="card"><div class="label">投递成功率</div><div class="value {'ok' if publish_rate >= 0.999 else 'warn'}">{publish_rate:.2%}</div></div>
  <div class="card"><div class="label">PENDING / FAILED</div><div class="value">{int(data.get("outboxPending") or 0)} / {int(data.get("outboxFailed") or 0)}</div></div>
  <div class="card"><div class="label">平均最大投递延迟</div><div class="value">{max_lag:.3f}s</div></div>
  <div class="card"><div class="label">AI 运行次数</div><div class="value">{int(cost.get("runs") or 0)}</div></div>
  <div class="card"><div class="label">Token 总量</div><div class="value">{int(cost.get("total_tokens") or 0)}</div></div>
  <div class="card"><div class="label">累计成本（元）</div><div class="value">{float(cost.get("total_cost") or 0):.6f}</div></div>
  <div class="card"><div class="label">平均耗时</div><div class="value">{float(cost.get("avg_duration_ms") or 0):.2f}ms</div></div>
</div>
<section><h2>Outbox 事件类型 / 状态</h2><table><thead><tr><th>Event Type</th><th>Status</th><th>Count</th><th>Avg Publish Lag</th></tr></thead><tbody>{type_rows or '<tr><td colspan="4">暂无数据</td></tr>'}</tbody></table></section>
<section><h2>AI 运行成本（按状态）</h2><table><thead><tr><th>Status</th><th>Runs</th><th>Tokens</th><th>Cost (CNY)</th></tr></thead><tbody>{status_rows or '<tr><td colspan="4">暂无 AI 运行记录；Golden Slice 当前为确定性 Action Mesh 路径，成本为 0。</td></tr>'}</tbody></table>
<div class="notice">成本口径：fe_ai_run.cost（CNY），Token 来自 prompt_tokens / completion_tokens；无模型调用的事件驱动路径记为 0。</div></section>
<section><h2>最近 20 条 Trace 事件</h2><table><thead><tr><th>Event ID</th><th>Type</th><th>Aggregate</th><th>Status</th><th>Created</th><th>Published</th></tr></thead><tbody>{recent_rows}</tbody></table></section>
<div class="notice">数据来源：ai_outbox_event / fe_ai_run / fe_ai_model；API 追踪入口 GET /oa/task/trace/events。</div>
</main></body></html>"""


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--container", default=os.environ.get("GS02_DB_CONTAINER", "oa-postgres"))
    parser.add_argument("--db", default=os.environ.get("GS02_DB", "oa_e2e_gs01_20261223"))
    args = parser.parse_args()
    root = repo_root()
    data = query(args.container, args.db)
    out_dir = root / "evidence" / "GS-02"
    dump_json(out_dir / "dashboard_data.json", data)
    write_text(out_dir / "dashboard.html", render_html(data, args.db))
    by_type = data.get("outboxByType") or []
    published = sum(int(r.get("count", 0)) for r in by_type if r.get("status") == "PUBLISHED")
    total = int(data.get("outboxTotal") or 0)
    trace_ok = total > 0 and published / total >= 0.999 and int(data.get("outboxFailed") or 0) == 0
    trace_report = {
        "task": "GS-02",
        "check": "E-TRACE",
        "status": "passed" if trace_ok else "failed",
        "checkedAt": datetime.now().astimezone().isoformat(timespec="seconds"),
        "dashboard": "evidence/GS-02/dashboard.html",
        "traceApi": "GET /oa/task/trace/events",
        "outboxTotal": total,
        "published": published,
        "publishRate": round(published / total, 6) if total else 0.0,
        "pending": int(data.get("outboxPending") or 0),
        "failed": int(data.get("outboxFailed") or 0),
        "recentEventsSampled": len(data.get("recentEvents") or []),
        "aiCost": data.get("aiCost") or {},
    }
    dump_json(out_dir / "e_trace_cost.json", trace_report)
    lines = [
        "# GS-02 Trace & Cost Dashboard Snapshot", "",
        f"- Generated: {data.get('generatedAt')}",
        f"- Outbox total: {data.get('outboxTotal')} (PENDING {data.get('outboxPending')}, FAILED {data.get('outboxFailed')})",
        f"- AI runs: {(data.get('aiCost') or {}).get('runs')}, tokens: {(data.get('aiCost') or {}).get('total_tokens')}, cost: {(data.get('aiCost') or {}).get('total_cost')}",
        "", "| Event Type | Status | Count | Avg Publish Lag (s) |", "|---|---|---|---|",
    ]
    for row in by_type:
        lines.append(f"| {row.get('event_type')} | {row.get('status')} | {row.get('count')} | {row.get('avg_publish_lag_sec')} |")
    lines += ["", "Interactive view: `evidence/GS-02/dashboard.html`", ""]
    write_text(out_dir / "trace_cost_dashboard.md", "\n".join(lines))
    print(json.dumps({"status": "generated", "outboxTotal": data.get("outboxTotal"), "dashboard": "evidence/GS-02/dashboard.html"}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())