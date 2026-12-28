#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Studio AI 草稿双轨（REST 兼容入口 + Action Gateway）真实运行与 Outbox 闭环取证（20261226-chenweihua）。

真实调用：
  - REST 兼容入口：POST /studio/ai/drafts/{id}/apply、/rollback（含 HITL 确认后凭 confirmCode 重放）
  - Action 入口：POST /action/invoke action=studio.ai.draft.apply / studio.ai.draft.rollback
  - HITL 确认：POST /action/hitl/{hitlId}/confirm
真实 PostgreSQL 校验：
  - studio_ai_draft.status（APPLIED / REVERTED）、studio_page.revision/content、studio_version 快照
  - sys_action_invocation 成功调用单、sys_event_outbox 的 event_id/correlation_id 与 payload 匹配
探针行（项目/页面/草稿/版本/Outbox/调用单/确认单）取证后全部清理，恢复数据库原状。

用法：
  先设置环境变量 OA_AI_BASE（或用 --base 传入），再运行：
  py scripts/ai-native/e2e_studio_ai_native.py --write
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from runtime_base import EVIDENCE_BASE_LABEL, resolve_base  # noqa: E402

BASE = (os.environ.get("OA_AI_BASE") or "").rstrip("/")


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _pg_password(host: str, port: int, user: str) -> str | None:
    p = os.path.join(os.environ.get("APPDATA", ""), "postgresql", "pgpass.conf")
    aliases = {host, "localhost"} if host in ("127.0.0.1", "localhost") else {host}
    if not os.path.isfile(p):
        return None
    for line in open(p, encoding="utf-8", errors="replace"):
        s = line.strip()
        if not s or s.startswith("#"):
            continue
        parts = s.split(":", 4)
        if (len(parts) == 5 and (parts[0] in aliases or parts[0] == "*")
                and parts[1] in ("*", str(port)) and parts[3] in ("*", user)):
            return parts[4]
    return None


def _db():
    import psycopg2

    host = os.environ.get("PGHOST", "127.0.0.1")
    port = int(os.environ.get("PGPORT", "5432"))
    db = os.environ.get("PGDATABASE", "postgres")
    user = os.environ.get("PGUSER", "postgres")
    pw = os.environ.get("PGPASSWORD") or os.environ.get("D2_PG_PASSWORD") or _pg_password(host, port, user)
    return psycopg2.connect(host=host, port=port, dbname=db, user=user, password=pw, connect_timeout=5)


def _http(method: str, path: str, token: str | None = None, body: dict | None = None,
          timeout: float = 30) -> dict[str, Any]:
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            j = json.loads(raw) if raw else {}
            return {"http": r.status, "code": j.get("code"), "body": j, "msg": j.get("msg")}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"raw": raw[:400]}
        return {"http": e.code, "code": j.get("code"), "body": j, "msg": j.get("msg") or j.get("message")}
    except Exception as e:  # noqa: BLE001
        return {"http": 0, "code": None, "body": {"error": f"{type(e).__name__}: {e}"}, "msg": str(e)}


def _login() -> str:
    from e2e_im_ai_native import LOGIN_BODY

    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def _data(res: dict[str, Any]) -> dict[str, Any]:
    value = (res.get("body") or {}).get("data")
    return value if isinstance(value, dict) else {}


def _confirm(token: str, hitl_id: Any) -> dict[str, Any]:
    return _http("POST", f"/action/hitl/{hitl_id}/confirm", token, {"decision": "APPROVE"})


def _pending_fields(res: dict[str, Any]) -> tuple[Any, Any]:
    d = _data(res)
    return d.get("hitlId"), d.get("confirmCode")


class Probe:
    def __init__(self, conn, tag: str):
        self.conn = conn
        self.tag = tag
        # 20261226-chenweihua：bigint 上限 9223372036854775807，探针 ID 基址不能取 9.8e18（会 NumericValueOutOfRange）。
        self.project_id = 8100000000000000100 + (int(time.time()) % 1000) * 10
        self.page_rest = self.project_id + 1
        self.page_action = self.project_id + 2
        self.draft_rest = self.project_id + 3
        self.draft_action = self.project_id + 4
        self.keys: list[str] = []

    def create(self) -> None:
        cur = self.conn.cursor()
        now = datetime.now()
        content = json.dumps({"nodes": []}, ensure_ascii=False)
        cur.execute(
            "INSERT INTO studio_project (id, project_name, project_type, status, revision, create_by, create_time, "
            "update_by, update_time, del_flag, tenant_id) VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s)",
            (self.project_id, f"studio-probe-{self.tag}", 0, "0", 0, "1", now, "1", now, "0", "000000"))
        for kind, page_id in (("rest", self.page_rest), ("action", self.page_action)):
            cur.execute(
                "INSERT INTO studio_page (id, project_id, page_name, sort_order, revision, content, create_by, "
                "create_time, update_by, update_time, del_flag, tenant_id) VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s)",
                (page_id, self.project_id, f"probe-page-{self.tag}", 0, 1, content, "1", now, "1", now, "0", "000000"))
            preview = json.dumps({
                "pageId": page_id, "projectId": self.project_id, "baseRevision": 1, "mode": "merge",
                "upserts": [{
                    "id": f"probe_node_{self.tag}", "type": "rect", "left": 10, "top": 10, "width": 100,
                    "height": 60, "rotate": 0, "name": "探针节点", "zIndex": 0, "locked": False,
                    "hidden": False, "parentId": None, "groupId": None, "style": {"fill": "#bbf7d0"},
                    "props": {}, "radius": 0, "opacity": 1,
                }],
                "deletes": [],
            }, ensure_ascii=False)
            result = json.dumps({"taskType": "UI_GENERATION", "uiMode": "PAGE", "nodes": []}, ensure_ascii=False)
            cur.execute(
                "INSERT INTO studio_ai_draft (tenant_id, project_id, page_id, task_type, ui_mode, provider_id, prompt, "
                "base_revision, status, result_json, preview_json, version, created_by, created_at, updated_at) "
                "VALUES (%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s) RETURNING id",
                ("000000", self.project_id, page_id, "UI_GENERATION", "PAGE", "probe", f"studio probe {self.tag}",
                 1, "DRAFT", result, preview, 1, "1", now, now))
            inserted_id = cur.fetchone()[0]
            if kind == "rest":
                self.draft_rest = int(inserted_id)
            else:
                self.draft_action = int(inserted_id)
        self.conn.commit()

    def cleanup(self) -> dict[str, int]:
        # 20261226-chenweihua：create 失败时事务可能处于 aborted 状态，先回滚再清理，避免清理本身也抛错。
        try:
            self.conn.rollback()
        except Exception:  # noqa: BLE001
            pass
        cur = self.conn.cursor()
        deleted: dict[str, int] = {}
        if self.keys:
            cur.execute("SELECT invocation_id FROM sys_action_invocation WHERE request_key = ANY(%s)", (self.keys,))
            inv_ids = [r[0] for r in cur.fetchall()]
            if inv_ids:
                cur.execute("DELETE FROM sys_action_hitl WHERE invocation_id = ANY(%s)", (inv_ids,))
                deleted["sys_action_hitl"] = cur.rowcount
            cur.execute("DELETE FROM sys_event_outbox WHERE correlation_id = ANY(%s)", (self.keys,))
            deleted["sys_event_outbox"] = cur.rowcount
            cur.execute("DELETE FROM sys_action_invocation WHERE request_key = ANY(%s)", (self.keys,))
            deleted["sys_action_invocation"] = cur.rowcount
        page_ids = [self.page_rest, self.page_action]
        cur.execute("DELETE FROM studio_version WHERE page_id = ANY(%s)", (page_ids,))
        deleted["studio_version"] = cur.rowcount
        cur.execute("DELETE FROM studio_ai_draft WHERE id = ANY(%s)", ([self.draft_rest, self.draft_action],))
        deleted["studio_ai_draft"] = cur.rowcount
        cur.execute("DELETE FROM studio_page WHERE id = ANY(%s)", (page_ids,))
        deleted["studio_page"] = cur.rowcount
        cur.execute("DELETE FROM studio_project WHERE id = %s", (self.project_id,))
        deleted["studio_project"] = cur.rowcount
        self.conn.commit()
        return deleted


def _run_path(token: str, kind: str, draft_id: int, page_id: int, request_key: str,
              label: str) -> dict[str, Any]:
    """执行一条路径（rest/action）：首次调用 → PENDING → 确认 → 凭确认码重放 → SUCCESS。"""
    cases: list[dict[str, Any]] = []
    if kind == "rest":
        first = _http("POST", f"/studio/ai/drafts/{draft_id}/apply", token,
                      {"requestKey": request_key, "versionLabel": label})
    else:
        first = _http("POST", "/action/invoke", token, {
            "action": "studio.ai.draft.apply",
            "args": {"draftId": str(draft_id)},
            "requestKey": request_key, "caller": "ai-assistant", "agent": False, "dryRun": False,
        })
    fd = _data(first)
    hitl_id, confirm_code = _pending_fields(first)
    # 20261226-chenweihua：REST 兼容入口待确认时返回失败码（不伪造成功）并透传确认单；
    # Action Gateway 走统一 R 包装（code=200，data.status=PENDING_CONFIRMATION），两者语义一致即可。
    if kind == "rest":
        pending_ok = first.get("code") != 200
    else:
        pending_ok = first.get("http") == 200 and first.get("code") == 200
    pending_ok = pending_ok and fd.get("status") == "PENDING_CONFIRMATION" and bool(hitl_id) and bool(confirm_code)
    cases.append({
        "name": f"{kind}_apply_pending_hitl",
        "ok": pending_ok,
        "detail": f"http={first.get('http')} code={first.get('code')} status={fd.get('status')} "
                  f"hitlId={hitl_id} confirmCodePresent={bool(confirm_code)}",
    })
    conf = _confirm(token, hitl_id)
    cd = _data(conf)
    cases.append({
        "name": f"{kind}_apply_hitl_approved",
        "ok": conf.get("code") == 200 and cd.get("state") == "APPROVED",
        "detail": f"code={conf.get('code')} state={cd.get('state')} hitlId={hitl_id}",
    })
    if kind == "rest":
        final = _http("POST", f"/studio/ai/drafts/{draft_id}/apply", token,
                      {"requestKey": request_key, "confirmCode": confirm_code, "versionLabel": label})
    else:
        final = _http("POST", "/action/invoke", token, {
            "action": "studio.ai.draft.apply",
            "args": {"draftId": str(draft_id)},
            "requestKey": request_key, "caller": "ai-assistant", "agent": False,
            "confirmCode": confirm_code, "dryRun": False,
        })
    res_data = _data(final)
    result = res_data.get("result") if isinstance(res_data.get("result"), dict) else res_data
    if kind == "rest":
        # REST 兼容入口成功时直接返回业务结果（status=APPLIED），不套 Action 网关的 status=SUCCESS 包装。
        applied_ok = (final.get("code") == 200 and res_data.get("status") == "APPLIED"
                      and "StudioAiDraftApplied" in (res_data.get("eventsPublished") or []))
    else:
        applied_ok = (final.get("code") == 200 and res_data.get("status") == "SUCCESS"
                      and result.get("status") == "APPLIED"
                      and "StudioAiDraftApplied" in (res_data.get("eventsPublished") or []))
    cases.append({
        "name": f"{kind}_apply_success",
        "ok": applied_ok,
        "detail": f"code={final.get('code')} status={res_data.get('status')} events={res_data.get('eventsPublished')} "
                  f"invocationId={res_data.get('invocationId')} revision={result.get('revision')}",
    })
    await_apply = {"revision": result.get("revision")}

    # rollback 同流程
    rb_key = request_key + "-rollback"
    if kind == "rest":
        rb_first = _http("POST", f"/studio/ai/drafts/{draft_id}/rollback", token, {"requestKey": rb_key})
    else:
        rb_first = _http("POST", "/action/invoke", token, {
            "action": "studio.ai.draft.rollback",
            "args": {"draftId": str(draft_id)},
            "requestKey": rb_key, "caller": "ai-assistant", "agent": False, "dryRun": False,
        })
    rbd = _data(rb_first)
    rb_hitl, rb_code = _pending_fields(rb_first)
    if kind == "rest":
        rb_pending_ok = rb_first.get("code") != 200
    else:
        rb_pending_ok = rb_first.get("http") == 200 and rb_first.get("code") == 200
    rb_pending_ok = rb_pending_ok and rbd.get("status") == "PENDING_CONFIRMATION" and bool(rb_hitl) and bool(rb_code)
    cases.append({
        "name": f"{kind}_rollback_pending_hitl",
        "ok": rb_pending_ok,
        "detail": f"code={rb_first.get('code')} status={rbd.get('status')} hitlId={rb_hitl} "
                  f"confirmCodePresent={bool(rb_code)}",
    })
    rb_conf = _confirm(token, rb_hitl)
    cases.append({
        "name": f"{kind}_rollback_hitl_approved",
        "ok": rb_conf.get("code") == 200 and _data(rb_conf).get("state") == "APPROVED",
        "detail": f"code={rb_conf.get('code')} state={_data(rb_conf).get('state')}",
    })
    if kind == "rest":
        rb_final = _http("POST", f"/studio/ai/drafts/{draft_id}/rollback", token,
                         {"requestKey": rb_key, "confirmCode": rb_code})
    else:
        rb_final = _http("POST", "/action/invoke", token, {
            "action": "studio.ai.draft.rollback",
            "args": {"draftId": str(draft_id)},
            "requestKey": rb_key, "caller": "ai-assistant", "agent": False,
            "confirmCode": rb_code, "dryRun": False,
        })
    rbf = _data(rb_final)
    rb_result = rbf.get("result") if isinstance(rbf.get("result"), dict) else rbf
    if kind == "rest":
        rb_ok = (rb_final.get("code") == 200 and rbf.get("status") == "REVERTED"
                 and list(rbf.get("eventsPublished") or []) == ["StudioAiDraftReverted"])
    else:
        rb_ok = (rb_final.get("code") == 200 and rbf.get("status") == "SUCCESS"
                 and rb_result.get("status") == "REVERTED"
                 and list(rbf.get("eventsPublished") or []) == ["StudioAiDraftReverted"])
    cases.append({
        "name": f"{kind}_rollback_success",
        "ok": rb_ok,
        "detail": f"code={rb_final.get('code')} status={rbf.get('status')} events={rbf.get('eventsPublished')} "
                  f"invocationId={rbf.get('invocationId')} revision={rb_result.get('revision')}",
    })
    return {
        "kind": kind, "draftId": str(draft_id), "pageId": str(page_id),
        "requestKey": request_key, "rollbackRequestKey": rb_key,
        "cases": cases, "status": "passed" if all(c["ok"] for c in cases) else "failed",
        "revisionAfterApply": await_apply.get("revision"),
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="Studio AI 草稿 REST/Action 双轨与 Outbox 真实闭环取证")
    parser.add_argument("--base", default=None, help="被测后端地址（缺省读环境变量 OA_AI_BASE）")
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    global BASE
    BASE = resolve_base(args.base)

    tag = datetime.now().strftime("%m%d%H%M%S")
    token = _login()
    conn = _db()
    probe = Probe(conn, tag)
    result: dict[str, Any] = {"task": "STUDIO-BE-02", "base": EVIDENCE_BASE_LABEL, "measuredAt": _now(), "tag": tag}
    try:
        probe.create()
        rest_key = f"studio-rest-apply-{tag}"
        action_key = f"studio-action-apply-{tag}"
        probe.keys = [rest_key, rest_key + "-rollback", action_key, action_key + "-rollback"]
        rest_path = _run_path(token, "rest", probe.draft_rest, probe.page_rest, rest_key, f"rest-probe-{tag}")
        action_path = _run_path(token, "action", probe.draft_action, probe.page_action, action_key,
                                f"action-probe-{tag}")
        result["paths"] = [rest_path, action_path]

        # ---------- 真实 PostgreSQL 校验 ----------
        cur = conn.cursor()
        db_checks: list[dict[str, Any]] = []

        def db_check(name: str, ok: bool, detail: str, **extra: Any) -> None:
            db_checks.append({"name": name, "ok": bool(ok), "detail": detail, **extra})

        for kind, draft_id, page_id in (("rest", probe.draft_rest, probe.page_rest),
                                        ("action", probe.draft_action, probe.page_action)):
            cur.execute("SELECT status, applied_revision FROM studio_ai_draft WHERE id=%s", (draft_id,))
            row = cur.fetchone()
            cur.execute("SELECT revision, content FROM studio_page WHERE id=%s", (page_id,))
            page = cur.fetchone()
            cur.execute("SELECT count(*) FROM studio_version WHERE page_id=%s", (page_id,))
            versions = cur.fetchone()[0]
            db_check(f"{kind}_draft_reverted_and_page_restored",
                     bool(row and row[0] == "REVERTED" and page and page[1] is not None
                          and "probe_node_" not in str(page[1]) and versions >= 2),
                     f"draft.status={row[0] if row else None} page.revision={page[0] if page else None} "
                     f"versions={versions} nodeRemoved={'probe_node_' not in str(page[1]) if page else False}")

        cur.execute(
            "SELECT request_key, action_code, status, caller, invocation_id FROM sys_action_invocation "
            "WHERE request_key = ANY(%s) ORDER BY invocation_id", (probe.keys,))
        inv_rows = cur.fetchall()
        inv_success = {r[0]: r for r in inv_rows if r[2] == "SUCCESS"}
        db_check("four_successful_invocations",
                 len(inv_success) == 4 and all(k in inv_success for k in probe.keys),
                 f"keys={list(inv_success.keys())} rows={[(r[0], r[1], r[2], r[3]) for r in inv_rows]}")

        cur.execute(
            "SELECT event_id, event_type, correlation_id, payload, aggregate_type, aggregate_id "
            "FROM sys_event_outbox WHERE correlation_id = ANY(%s) ORDER BY outbox_id", (probe.keys,))
        outbox = cur.fetchall()
        events = []
        for ev_id, ev_type, corr, payload, agg_type, agg_id in outbox:
            try:
                p = json.loads(payload)
            except Exception:  # noqa: BLE001
                p = {}
            events.append({
                "eventId": ev_id, "eventType": ev_type, "correlationId": corr,
                "aggregateType": agg_type, "aggregateId": agg_id,
                "payloadAction": p.get("action"), "payloadRequestKey": p.get("requestKey"),
                "payloadCaller": p.get("caller"), "payloadAgent": p.get("agent"),
            })
        expected_type = {
            probe.keys[0]: "StudioAiDraftApplied", probe.keys[1]: "StudioAiDraftReverted",
            probe.keys[2]: "StudioAiDraftApplied", probe.keys[3]: "StudioAiDraftReverted",
        }
        matched = 0
        for key in probe.keys:
            hit = [e for e in events if e["correlationId"] == key
                   and e["eventType"] == expected_type[key]
                   and e["eventId"] and e["payloadRequestKey"] == key
                   and e["payloadAction"] == ("studio.ai.draft.apply" if "rollback" not in key
                                              else "studio.ai.draft.rollback")]
            if hit:
                matched += 1
        event_ids = [e["eventId"] for e in events]
        match_rate = matched / len(probe.keys) if probe.keys else 0.0
        db_check("outbox_eventid_correlationid_match_100pct",
                 len(probe.keys) == 4 and matched == len(probe.keys) and len(set(event_ids)) == len(event_ids)
                 and all(event_ids),
                 f"matched={matched}/{len(probe.keys)} uniqueEventIds={len(set(event_ids))}/{len(event_ids)}")
        result["dbChecks"] = db_checks
        result["outbox"] = {
            "table": "sys_event_outbox",
            "total": len(events),
            "matched": matched,
            "matchRate": match_rate,
            "events": events,
        }
        all_cases = [c for p in result["paths"] for c in p["cases"]] + db_checks
        result["cases"] = all_cases
        result["totalCases"] = len(all_cases)
        result["passedCases"] = sum(1 for c in all_cases if c["ok"])
        result["status"] = "passed" if result["passedCases"] == result["totalCases"] else "failed"
        result["measurement"] = (
            "真实 HTTP 调用 Studio REST 兼容入口与 /action/invoke 两条写路径（经 HITL 确认后凭 confirmCode 重放），"
            "并对真实 PostgreSQL 校验草稿状态、页面恢复、版本快照、调用单与 sys_event_outbox 的 event_id/correlation_id/payload 匹配"
        )
    finally:
        try:
            result["cleanup"] = probe.cleanup()
        finally:
            conn.close()
    if args.write:
        out = ROOT / "evidence" / "STUDIO-BE-02" / "e_studio_dual_track.json"
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        legacy = ROOT / "evidence" / "HARDENING" / "e_studio_dual_track.json"
        legacy.parent.mkdir(parents=True, exist_ok=True)
        legacy.write_text(json.dumps(result, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print(f"[studio-e2e] status={result.get('status')} passed={result.get('passedCases')}/{result.get('totalCases')} "
          f"outbox match={result.get('outbox', {}).get('matched')}/{len(probe.keys)} cleanup={result.get('cleanup')}")
    for c in result.get("cases") or []:
        if not c["ok"]:
            print("  FAIL", c["name"], c.get("detail"))
    return 0 if result.get("status") == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
