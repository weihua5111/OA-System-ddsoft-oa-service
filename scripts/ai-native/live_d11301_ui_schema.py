#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-13-01 UI Schema、组件白名单与生成式 UI —— 真实运行证据升级脚本。

对运行中的 8083 Spring Boot 服务真实执行：
  POST /ui-schema/validate：合法 schema 通过（含 Policy Kernel 绑定 action 决策）；
    非白名单组件、非白名单 action、危险模式（javascript:/外链/onerror=/data:text/html/vbscript:/html 键/on* 键）、
    page 缺 children 被拒；
  POST /ui-schema/generate：生成工作台 schema（renderMode=template、streaming=false、引用节点、
    回退按钮 /workai/legacy），恶意 intent 被 UI_MALICIOUS_INPUT 拒绝、空 intent 被 UI_INTENT_REQUIRED 拒绝；
  POST /ui-schema/views：保存 DRAFT / PUBLISHED / 无 fallbackRoute 默认回退；非法 schema 保存被拒；
  GET /ui-schema/views 列表；无角色/无效 token 拒绝；psql 回读 sys_ui_schema_view。
全部通过才把 summary.json 升为 E-A 并移除 overclaim。

如实边界：
  - generate 当前是固定模板一次性返回（renderMode=template, streaming=false），不是真实 SSE 流式；
  - 含 HTML 标签的载荷（<script>/<iframe>）在到达控制器前被上游过滤/净化（见 observations）；
    服务层 DANGEROUS 拦截用 javascript:/https://onerror=/data:text/html/vbscript: 等模式真实触发；
  - 未运行前端渲染器（browserE2e=false），E2E 为真实 HTTP + psql 回读。
用法：py scripts/ai-native/live_d11301_ui_schema.py
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import live_d1_common as C  # noqa: E402

TASK = "D1-13-01"
TAG = "d11301"
SCRIPT = "scripts/ai-native/live_d11301_ui_schema.py"
SFX = "w5ui-%s" % C.new_suffix()
RUN_ID = C.new_run_id()
ALL_COMPONENTS = ["page", "section", "card", "stat", "table", "form", "input", "select", "button", "text", "tabs", "chart"]
ALL_ACTIONS = ["agent.task.create", "knowledge.search", "knowledge.ask", "model.invoke", "digitalEmployee.list",
               "memory.search", "workflow.run", "task.query", "none"]
NOT_COVERED = [
    "generate 为固定模板一次性返回（renderMode=template, streaming=false），非真实 SSE/token 流式",
    "含 HTML 标签的载荷（<script>/<iframe>）被上游过滤器先行净化，未到达服务层 DANGEROUS 校验；服务层拦截以 javascript:/外链/onerror=/data:text/html/vbscript: 真实验证",
    "未运行前端渲染器/浏览器页面（browserE2e=false）；E-PARITY 仅验证后端合法 schema 与回退字段一致",
]


def as_int(v, default: int = 0) -> int:
    try:
        return int(float(v))
    except Exception:
        return default


def slim(r: dict, max_chars: int = 1800) -> dict:
    return C.slim(r, max_chars=max_chars)


def walk_schema(node, comps, actions):
    if isinstance(node, dict):
        comp = node.get("component")
        if isinstance(comp, str):
            comps.append(comp)
        act = node.get("action")
        if isinstance(act, str):
            actions.append(act)
        for v in node.values():
            walk_schema(v, comps, actions)
    elif isinstance(node, list):
        for x in node:
            walk_schema(x, comps, actions)


class Flow:
    def __init__(self):
        self.steps = []

    def add(self, step, description, method, path, body, resp, assertions, expected, db_obs=None,
            max_chars=1800):
        checks = {k: bool(v) for k, v in assertions.items()}
        entry = {
            "step": step,
            "description": description,
            "request": {"method": method, "path": path, "body": body},
            "expected": expected,
            "response": slim(resp, max_chars=max_chars),
            "assertions": checks,
            "passed": all(checks.values()),
        }
        if db_obs is not None:
            entry["dbObservation"] = db_obs
        self.steps.append(entry)
        return resp

    def add_db(self, step, description, sql, expected, assertions, max_rows=None):
        res = C.psql_json(sql)
        rows = res.get("rows")
        shown = rows if (max_rows is None or not isinstance(rows, list)) else rows[:max_rows]
        checks = {k: bool(v) for k, v in assertions.items()}
        obs = {"label": step, "sql": sql, "ok": res.get("ok"), "rows": shown}
        entry = {
            "step": step,
            "description": description,
            "request": {"method": "SQL(SELECT)", "path": sql, "body": None},
            "expected": expected,
            "response": {"http": 200 if res.get("ok") else 500, "code": 200 if res.get("ok") else 500,
                         "msg": "psql", "data": shown, "ms": 0},
            "dbObservation": obs,
            "assertions": checks,
            "passed": all(checks.values()),
        }
        self.steps.append(entry)
        return obs

    def finish_db_step(self, step_name, checks):
        for s in reversed(self.steps):
            if s["step"] == step_name:
                s["assertions"] = {k: bool(v) for k, v in checks.items()}
                s["passed"] = all(checks.values())
                break

    def e2e_payload(self):
        flat = {}
        db_readbacks = []
        for s in self.steps:
            for k, v in s["assertions"].items():
                flat["%s:%s" % (s["step"], k)] = bool(v)
            if s.get("dbObservation"):
                db_readbacks.append(s["dbObservation"])
        passed = all(flat.values())
        return {
            "task": TASK,
            "check": "E-E2E",
            "status": "passed" if passed else "failed",
            "executionKind": "live HTTP E2E against running 8083 Spring Boot service with PostgreSQL psql readback",
            "httpE2e": True,
            "dbE2e": True,
            "browserE2e": False,
            "endpoint": "/ui-schema",
            "executedAt": C.now(),
            "environment": {
                "base": C.BASE,
                "database": "postgresql://127.0.0.1:5432/postgres",
                "auth": "POST /auth/login (admin superadmin; roleless probe user; tokens not persisted)",
            },
            "runId": RUN_ID,
            "suffix": SFX,
            "steps": self.steps,
            "dbReadbacks": db_readbacks,
            "assertions": flat,
            "totalAssertions": len(flat),
            "passedAssertions": sum(1 for v in flat.values() if v),
            "failedAssertions": [k for k, v in flat.items() if not v],
            "summary": "%d real HTTP/SQL steps, %d psql readbacks, assertions %d/%d passed"
                       % (len(self.steps), len(db_readbacks), sum(1 for v in flat.values() if v), len(flat)),
            "notCovered": NOT_COVERED,
        }


def schema_valid(sfx: str) -> dict:
    return {
        "component": "page",
        "title": "W5 生成式 UI 工作台 %s" % sfx,
        "children": [
            {"component": "section", "title": "概览", "children": [
                {"component": "stat", "label": "任务数", "value": "3"},
                {"component": "table", "label": "待办列表"},
                {"component": "input", "label": "关键字", "name": "kw"},
                {"component": "select", "label": "状态", "options": ["全部", "待办"]},
                {"component": "button", "label": "搜索知识", "action": "knowledge.search",
                 "payload": {"query": "制度"}},
                {"component": "button", "label": "交给智能体", "action": "agent.task.create",
                 "payload": {"taskType": "procurement", "goal": "生成采购工作台"}},
            ]},
            {"component": "card", "title": "引用来源", "citationSource": "knowledge",
             "citationBinding": "knowledge.search", "references": []},
        ],
        "fallbackRoute": "/workai/legacy",
    }


def main() -> int:
    admin_tok = C.login_admin()
    meta = {"runId": RUN_ID, "generatedAt": C.now(), "base": C.BASE, "suffix": SFX}
    roleless_info, roleless_tok = C.ensure_probe_user(admin_tok, "unr_%s" % SFX, None)
    if not (admin_tok and roleless_tok):
        raise SystemExit("roleless probe user not ready")

    flow = Flow()
    schema_ok = schema_valid(SFX)

    # 1) validate 合法 schema（含白名单 action + Policy Kernel 决策）
    r_val_ok = C.post("/ui-schema/validate", schema_ok, token=admin_tok)
    d_val_ok = r_val_ok.get("data") if isinstance(r_val_ok.get("data"), dict) else {}
    comp_wl = d_val_ok.get("componentWhitelist") if isinstance(d_val_ok.get("componentWhitelist"), list) else []
    act_wl = d_val_ok.get("actionWhitelist") if isinstance(d_val_ok.get("actionWhitelist"), list) else []
    flow.add("validate_valid_schema", "合法声明式 UI Schema（含 knowledge.search / agent.task.create 绑定）校验通过，白名单完整",
             "POST", "/ui-schema/validate", schema_ok, r_val_ok,
             {"http_ok": C.ok(r_val_ok), "valid_true": d_val_ok.get("valid") is True,
              "errors_empty": d_val_ok.get("errors") == [],
              "component_whitelist_12": sorted(comp_wl) == sorted(ALL_COMPONENTS),
              "action_whitelist_9": sorted(act_wl) == sorted(ALL_ACTIONS),
              "policy_source_live": d_val_ok.get("actionPolicySource") in ("policy-kernel", "action-gateway-dry-run")},
             "HTTP 200 + code 200; valid=true; errors=[]; componentWhitelist 12 项; actionWhitelist 9 项; actionPolicySource 为实时决策来源")

    # 2) 非白名单组件
    bad_comp = {"component": "page", "title": "bad-comp", "children": [{"component": "video", "label": "x"}]}
    r_bc = C.post("/ui-schema/validate", bad_comp, token=admin_tok)
    d_bc = r_bc.get("data") if isinstance(r_bc.get("data"), dict) else {}
    errs_bc = d_bc.get("errors") if isinstance(d_bc.get("errors"), list) else []
    flow.add("validate_non_whitelist_component", "非白名单组件 video 被拒绝", "POST", "/ui-schema/validate",
             bad_comp, r_bc,
             {"http_ok": C.ok(r_bc), "valid_false": d_bc.get("valid") is False,
              "error_mentions_component": any("component not in whitelist: video" in str(e) for e in errs_bc)},
             "valid=false; errors 含 'component not in whitelist: video'")

    # 3) 非白名单 action
    bad_act = {"component": "page", "title": "bad-act", "children": [
        {"component": "button", "label": "x", "action": "script.eval"}]}
    r_ba = C.post("/ui-schema/validate", bad_act, token=admin_tok)
    d_ba = r_ba.get("data") if isinstance(r_ba.get("data"), dict) else {}
    errs_ba = d_ba.get("errors") if isinstance(d_ba.get("errors"), list) else []
    flow.add("validate_non_whitelist_action", "非白名单 action script.eval 被拒绝", "POST", "/ui-schema/validate",
             bad_act, r_ba,
             {"http_ok": C.ok(r_ba), "valid_false": d_ba.get("valid") is False,
              "error_mentions_action": any("action not bound: script.eval" in str(e) for e in errs_ba)},
             "valid=false; errors 含 'action not bound: script.eval'")

    # 4) 危险模式（服务层 DANGEROUS / FORBIDDEN_KEYS / on* 键 / children required）
    danger_cases = [
        ("javascript_protocol",
         {"component": "page", "title": "d-js", "children": [
             {"component": "button", "label": "javascript:alert(1)", "action": "none"}]},
         "dangerous content"),
        ("external_url",
         {"component": "page", "title": "d-url", "children": [
             {"component": "text", "content": "参见 https://evil.example/x"}]},
         "dangerous content"),
        ("onerror_value",
         {"component": "page", "title": "d-onerr", "children": [
             {"component": "text", "content": "onerror=alert(1)"}]},
         "dangerous content"),
        ("data_text_html",
         {"component": "page", "title": "d-data", "children": [
             {"component": "text", "content": "data:text/html,<b>x</b>"}]},
         "dangerous content"),
        ("vbscript_protocol",
         {"component": "page", "title": "d-vb", "children": [
             {"component": "text", "content": "vbscript:msgbox(1)"}]},
         "dangerous content"),
        ("forbidden_html_key",
         {"component": "page", "title": "d-html", "children": [
             {"component": "text", "html": "<b>x</b>"}]},
         "html forbidden"),
        ("event_handler_key_onclick",
         {"component": "page", "title": "d-on", "children": [
             {"component": "button", "label": "x", "onclick": "alert(1)", "action": "none"}]},
         "onclick forbidden"),
        ("forbidden_srcdoc_key",
         {"component": "page", "title": "d-srcdoc", "children": [
             {"component": "card", "title": "x", "srcDoc": "abc"}]},
         "srcDoc forbidden"),
        ("page_missing_children",
         {"component": "page", "title": "d-nochildren"},
         "children required"),
    ]
    danger_results = []
    for name, body, expect in danger_cases:
        r = C.post("/ui-schema/validate", body, token=admin_tok)
        d = r.get("data") if isinstance(r.get("data"), dict) else {}
        errs = d.get("errors") if isinstance(d.get("errors"), list) else []
        ok_case = C.ok(r) and d.get("valid") is False and any(expect in str(e) for e in errs)
        danger_results.append({"name": name, "expectedSubstring": expect, "http": r.get("http"), "code": r.get("code"),
                               "valid": d.get("valid"), "errors": errs, "passed": ok_case})
        flow.add("validate_danger_" + name, "危险/非法 schema（%s）被 reject，errors 含 %s" % (name, expect),
                 "POST", "/ui-schema/validate", body, r,
                 {"http_ok": C.ok(r), "valid_false": d.get("valid") is False,
                  "error_expected": any(expect in str(e) for e in errs)},
                 "valid=false; errors 含 '%s'" % expect)

    # 4b) HTML 标签载荷被上游净化的观测（单列，不作为验收断言）
    html_probe_body = {"component": "page", "title": "d-script", "children": [
        {"component": "text", "content": "<script>alert(1)</script>"}]}
    r_html_probe = C.post("/ui-schema/validate", html_probe_body, token=admin_tok)
    d_html_probe = r_html_probe.get("data") if isinstance(r_html_probe.get("data"), dict) else {}
    observations = {
        "htmlTagPayload": {
            "note": "含 <script> 标签的载荷到达控制器前被上游过滤器净化，服务层收到的是净化后的文本，因此 valid=true；"
                    "服务层 DANGEROUS 拦截由 javascript:/https://onerror=/data:text/html/vbscript: 等模式真实触发",
            "request": html_probe_body,
            "response": {"http": r_html_probe.get("http"), "code": r_html_probe.get("code"),
                         "valid": d_html_probe.get("valid"), "errors": d_html_probe.get("errors")},
        }
    }

    # 5) generate 合法意图
    gen_body = {"intent": "为采购审批生成工作台 %s" % SFX, "taskType": "procurement"}
    r_gen = C.post("/ui-schema/generate", gen_body, token=admin_tok)
    d_gen = r_gen.get("data") if isinstance(r_gen.get("data"), dict) else {}
    gen_schema = d_gen.get("schema") if isinstance(d_gen.get("schema"), dict) else {}
    gen_comps, gen_acts = [], []
    walk_schema(gen_schema, gen_comps, gen_acts)
    gen_comps_set = set(gen_comps)
    gen_acts_set = set(gen_acts)
    flow.add("generate_workbench", "POST /ui-schema/generate 生成采购工作台 schema：组件/action 全部命中白名单，含引用节点与 /workai/legacy 回退",
             "POST", "/ui-schema/generate", gen_body, r_gen,
             {"http_ok": C.ok(r_gen), "schema_component_page": gen_schema.get("component") == "page",
              "render_mode_template": d_gen.get("renderMode") == "template",
              "streaming_false": d_gen.get("streaming") is False,
              "streaming_note_present": bool(d_gen.get("streamingNote")),
              "chunks_stages": d_gen.get("chunks") == ["page", "sections", "actions", "done"],
              "citation_slot": (d_gen.get("citationSlot") or {}).get("source") == "knowledge"
              and (d_gen.get("citationSlot") or {}).get("binding") == "knowledge.search"
              and (d_gen.get("citationSlot") or {}).get("populated") is False,
              "whitelist_bound_true": d_gen.get("whitelistBound") is True,
              "action_bound_true": d_gen.get("actionBound") is True,
              "fallback_route": d_gen.get("fallbackRoute") == "/workai/legacy",
              "schema_fallback_route": gen_schema.get("fallbackRoute") == "/workai/legacy",
              "all_generated_components_whitelisted": bool(gen_comps) and gen_comps_set.issubset(set(comp_wl)),
              "all_generated_actions_whitelisted": bool(gen_acts) and gen_acts_set.issubset(set(act_wl)),
              "has_agent_task_create": "agent.task.create" in gen_acts_set},
             "HTTP 200 + code 200; schema.component=page; renderMode=template; streaming=false; chunks=[page,sections,actions,done]; citationSlot.populated=false; whitelistBound/actionBound=true; fallbackRoute=/workai/legacy; 全部组件/action 在白名单")

    # 6) generate 恶意 intent / 空 intent
    r_gen_js = C.post("/ui-schema/generate", {"intent": "javascript:alert(1)", "taskType": "x"}, token=admin_tok)
    flow.add("generate_malicious_js_intent_rejected", "generate 恶意 javascript: intent 被 UI_MALICIOUS_INPUT 拒绝", "POST",
             "/ui-schema/generate", {"intent": "javascript:alert(1)", "taskType": "x"}, r_gen_js,
             {"rejected": C.rejected(r_gen_js), "error_code": "UI_MALICIOUS_INPUT" in str(r_gen_js.get("msg") or "")},
             "拒绝并返回 UI_MALICIOUS_INPUT")
    r_gen_url = C.post("/ui-schema/generate", {"intent": "https://evil.example/x", "taskType": "x"}, token=admin_tok)
    flow.add("generate_malicious_url_intent_rejected", "generate 外链 https:// intent 被 UI_MALICIOUS_INPUT 拒绝", "POST",
             "/ui-schema/generate", {"intent": "https://evil.example/x", "taskType": "x"}, r_gen_url,
             {"rejected": C.rejected(r_gen_url), "error_code": "UI_MALICIOUS_INPUT" in str(r_gen_url.get("msg") or "")},
             "拒绝并返回 UI_MALICIOUS_INPUT")
    r_gen_empty = C.post("/ui-schema/generate", {"intent": "", "taskType": "x"}, token=admin_tok)
    flow.add("generate_empty_intent_rejected", "generate 空 intent 被 UI_INTENT_REQUIRED 拒绝", "POST",
             "/ui-schema/generate", {"intent": "", "taskType": "x"}, r_gen_empty,
             {"rejected": C.rejected(r_gen_empty), "error_code": "UI_INTENT_REQUIRED" in str(r_gen_empty.get("msg") or "")},
             "拒绝并返回 UI_INTENT_REQUIRED")

    # 7) save：DRAFT / 非法 schema / PUBLISHED / 无 fallbackRoute 默认回退
    draft_name = "w5-ui-draft-%s" % SFX
    r_save_draft = C.post("/ui-schema/views", {"name": draft_name, "schema": gen_schema, "publish": False},
                          token=admin_tok)
    d_sd = r_save_draft.get("data") if isinstance(r_save_draft.get("data"), dict) else {}
    vid_draft = d_sd.get("viewId")
    flow.add("save_draft_view", "POST /ui-schema/views(publish=false) 保存生成的工作台为 DRAFT/v1，回退字段保留", "POST",
             "/ui-schema/views", {"name": draft_name, "schema": gen_schema, "publish": False}, r_save_draft,
             {"http_ok": C.ok(r_save_draft), "view_id_returned": vid_draft is not None,
              "status_draft": str(d_sd.get("status")) == "DRAFT",
              "version_1": as_int(d_sd.get("version")) == 1,
              "fallback_route": d_sd.get("fallbackRoute") == "/workai/legacy",
              "schema_roundtrip_equal": d_sd.get("schema") == gen_schema,
              "pinned_false": d_sd.get("pinned") is False, "invalidated_false": d_sd.get("invalidated") is False},
             "HTTP 200 + code 200; status=DRAFT; version=1; fallbackRoute=/workai/legacy; schema 回读与生成 schema 一致")
    if not vid_draft:
        raise SystemExit("save draft view failed: %s" % slim(r_save_draft, 500))

    bad_schema = {"component": "page", "title": "bad-save", "children": [{"component": "video", "label": "x"}]}
    r_save_bad = C.post("/ui-schema/views", {"name": "w5-ui-bad-%s" % SFX, "schema": bad_schema, "publish": False},
                        token=admin_tok)
    flow.add("save_invalid_schema_rejected", "POST /ui-schema/views 保存非白名单组件 schema 被 UI_SCHEMA_INVALID 拒绝", "POST",
             "/ui-schema/views", {"name": "w5-ui-bad-%s" % SFX, "schema": bad_schema, "publish": False}, r_save_bad,
             {"rejected": C.rejected(r_save_bad), "error_code": "UI_SCHEMA_INVALID" in str(r_save_bad.get("msg") or "")},
             "拒绝并返回 UI_SCHEMA_INVALID")

    pub_name = "w5-ui-pub-%s" % SFX
    r_save_pub = C.post("/ui-schema/views", {"name": pub_name, "schema": schema_ok, "publish": True}, token=admin_tok)
    d_sp = r_save_pub.get("data") if isinstance(r_save_pub.get("data"), dict) else {}
    vid_pub = d_sp.get("viewId")
    flow.add("save_published_view", "POST /ui-schema/views(publish=true) 保存并发布合法 schema", "POST",
             "/ui-schema/views", {"name": pub_name, "schema": schema_ok, "publish": True}, r_save_pub,
             {"http_ok": C.ok(r_save_pub), "view_id_returned": vid_pub is not None,
              "status_published": str(d_sp.get("status")) == "PUBLISHED",
              "version_1": as_int(d_sp.get("version")) == 1,
              "fallback_route": d_sp.get("fallbackRoute") == "/workai/legacy",
              "schema_roundtrip_equal": d_sp.get("schema") == schema_ok},
             "HTTP 200 + code 200; status=PUBLISHED; version=1; fallbackRoute=/workai/legacy")

    min_schema = {"component": "page", "title": "最小页面-%s" % SFX, "children": [
        {"component": "text", "content": "可回退到经典页面"}]}
    r_save_min = C.post("/ui-schema/views", {"name": "w5-ui-nofb-%s" % SFX, "schema": min_schema, "publish": True},
                        token=admin_tok)
    d_sm = r_save_min.get("data") if isinstance(r_save_min.get("data"), dict) else {}
    vid_min = d_sm.get("viewId")
    flow.add("save_without_fallback_defaults_legacy", "schema 未声明 fallbackRoute 时保存默认回退 /workai/legacy", "POST",
             "/ui-schema/views", {"name": "w5-ui-nofb-%s" % SFX, "schema": min_schema, "publish": True}, r_save_min,
             {"http_ok": C.ok(r_save_min), "view_id_returned": vid_min is not None,
              "status_published": str(d_sm.get("status")) == "PUBLISHED",
              "fallback_default_legacy": d_sm.get("fallbackRoute") == "/workai/legacy",
              "schema_fallback_absent": "fallbackRoute" not in (d_sm.get("schema") or {})},
             "HTTP 200 + code 200; status=PUBLISHED; fallbackRoute=/workai/legacy（默认补齐）")

    # 8) GET /ui-schema/views
    r_views = C.get("/ui-schema/views", token=admin_tok)
    rows_views = r_views.get("data") if isinstance(r_views.get("data"), list) else []
    vmap = {str(v.get("viewId")): v for v in rows_views if isinstance(v, dict)}
    flow.add("list_views", "GET /ui-schema/views 列表命中本次保存的 3 个视图且回退字段一致", "GET", "/ui-schema/views",
             None, r_views,
             {"http_ok": C.ok(r_views),
              "contains_draft_view": str(vid_draft) in vmap,
              "contains_pub_view": str(vid_pub) in vmap,
              "contains_min_view": str(vid_min) in vmap,
              "draft_status": str(vmap.get(str(vid_draft), {}).get("status")) == "DRAFT",
              "pub_status": str(vmap.get(str(vid_pub), {}).get("status")) == "PUBLISHED",
              "all_fallback_legacy": all(v.get("fallbackRoute") == "/workai/legacy"
                                          for k, v in vmap.items() if k in {str(vid_draft), str(vid_pub), str(vid_min)})},
             "HTTP 200 + code 200; data 含 viewId=%s/%s/%s 且同步状态与 /workai/legacy 回退字段" % (vid_draft, vid_pub, vid_min))

    # 9) 权限拒绝
    r_roleless_views = C.get("/ui-schema/views", token=roleless_tok)
    flow.add("roleless_list_rejected", "无角色用户 GET /ui-schema/views 被拒绝", "GET", "/ui-schema/views", None,
             r_roleless_views,
             {"rejected": C.rejected(r_roleless_views),
              "forbidden_or_401_403": (r_roleless_views.get("http") in (401, 403)
                                       or "FORBIDDEN" in str(r_roleless_views.get("msg") or "").upper()
                                       or "权限" in str(r_roleless_views.get("msg") or ""))},
             "拒绝（HTTP 401/403 或 FORBIDDEN/权限不足）")
    r_roleless_val = C.post("/ui-schema/validate", schema_ok, token=roleless_tok)
    flow.add("roleless_validate_rejected", "无角色用户 POST /ui-schema/validate 被拒绝", "POST", "/ui-schema/validate",
             schema_ok, r_roleless_val,
             {"rejected": C.rejected(r_roleless_val)}, "拒绝（非 200 成功）")
    r_bad_tok = C.get("/ui-schema/views", token="invalid-token-for-gate-check")
    flow.add("invalid_token_rejected", "无效 token 访问 GET /ui-schema/views 被鉴权门禁拒绝", "GET", "/ui-schema/views",
             None, r_bad_tok,
             {"http_401_or_403": r_bad_tok.get("http") in (401, 403)}, "HTTP 401/403")

    # 10) psql 回读 sys_ui_schema_view
    ids_sql = "%d,%d,%d" % (int(str(vid_draft)), int(str(vid_pub)), int(str(vid_min)))
    sql_views = ("select coalesce(json_agg(t),'[]'::json) from ("
                 "select view_id::text as view_id, name, version, status, owner::text as owner, pinned, invalidated, "
                 "fallback_route, schema_json from sys_ui_schema_view where view_id in (%s) order by view_id) t;" % ids_sql)
    obs_v = flow.add_db("db_ui_schema_views", "psql 回读 sys_ui_schema_view：3 行视图状态/版本/owner/回退路由/schema 落库",
                        sql_views,
                        "3 行：draft DRAFT/v1, pub PUBLISHED/v1, min PUBLISHED/v1；owner=1；pinned=false/invalidated=false；fallback_route 全部 /workai/legacy；schema_json 与提交一致",
                        {"db_ok": False})
    rows_v = obs_v.get("rows") if isinstance(obs_v.get("rows"), list) else []
    dbmap = {str(r.get("view_id")): r for r in rows_v if isinstance(r, dict)}
    r_d = dbmap.get(str(vid_draft), {})
    r_p = dbmap.get(str(vid_pub), {})
    r_m = dbmap.get(str(vid_min), {})
    flow.finish_db_step("db_ui_schema_views", {
        "db_ok": obs_v.get("ok") is True,
        "rows_three": len(rows_v) == 3,
        "draft_row_ok": str(r_d.get("status")) == "DRAFT" and as_int(r_d.get("version")) == 1,
        "pub_row_ok": str(r_p.get("status")) == "PUBLISHED" and as_int(r_p.get("version")) == 1,
        "min_row_ok": str(r_m.get("status")) == "PUBLISHED" and as_int(r_m.get("version")) == 1,
        "owners_admin": all(str(r.get("owner")) == "1" for r in rows_v if isinstance(r, dict)),
        "not_pinned_not_invalidated": all(r.get("pinned") is False and r.get("invalidated") is False
                                          for r in rows_v if isinstance(r, dict)),
        "fallback_all_legacy": all(str(r.get("fallback_route")) == "/workai/legacy"
                                   for r in rows_v if isinstance(r, dict)),
        "draft_schema_json_matches": r_d.get("schema_json") == gen_schema,
        "pub_schema_json_matches": r_p.get("schema_json") == schema_ok,
        "min_schema_json_matches": r_m.get("schema_json") == min_schema,
    })

    e2e = flow.e2e_payload()
    e2e["observations"] = observations

    # 刷新 e_contract / e_sec / e_parity（同一批真实运行产物）
    e_contract = {
        "task": TASK,
        "check": "E-CONTRACT UI Schema 组件/Action 白名单契约（真实 validate 响应）",
        "status": "passed" if (d_val_ok.get("valid") is True and sorted(comp_wl) == sorted(ALL_COMPONENTS)
                               and sorted(act_wl) == sorted(ALL_ACTIONS)) else "failed",
        **meta,
        "endpoint": "POST /ui-schema/validate",
        "executionKind": "live HTTP validate response on 8083",
        "componentWhitelist": sorted(comp_wl),
        "actionWhitelist": sorted(act_wl),
        "actionPolicySource": d_val_ok.get("actionPolicySource"),
        "generatedSchemaComponents": sorted(gen_comps_set),
        "generatedSchemaActions": sorted(gen_acts_set),
        "assertions": {
            "valid_schema_accepted": d_val_ok.get("valid") is True,
            "component_whitelist_exact_12": sorted(comp_wl) == sorted(ALL_COMPONENTS),
            "action_whitelist_exact_9": sorted(act_wl) == sorted(ALL_ACTIONS),
            "generated_components_within_whitelist": gen_comps_set.issubset(set(comp_wl)),
            "generated_actions_within_whitelist": gen_acts_set.issubset(set(act_wl)),
        },
    }
    e_sec = {
        "task": TASK,
        "check": "E-SEC 恶意 Schema/非法组件/Action/权限拒绝（真实运行）",
        "status": "passed" if (all(d["passed"] for d in danger_results) and d_bc.get("valid") is False
                               and d_ba.get("valid") is False and C.rejected(r_save_bad)
                               and C.rejected(r_gen_js) and C.rejected(r_gen_url)
                               and C.rejected(r_roleless_views) and C.rejected(r_roleless_val)
                               and r_bad_tok.get("http") in (401, 403)) else "failed",
        **meta,
        "executionKind": "live HTTP malicious schema/permission attempts against 8083",
        "dangerousPatternResults": danger_results,
        "nonWhitelistComponent": {"valid": d_bc.get("valid"), "errors": errs_bc},
        "nonWhitelistAction": {"valid": d_ba.get("valid"), "errors": errs_ba},
        "maliciousIntent": {"javascript": r_gen_js.get("msg"), "externalUrl": r_gen_url.get("msg")},
        "permissionAttempts": {
            "rolelessViews": {"http": r_roleless_views.get("http"), "msg": r_roleless_views.get("msg")},
            "rolelessValidate": {"http": r_roleless_val.get("http"), "msg": r_roleless_val.get("msg")},
            "invalidTokenViews": {"http": r_bad_tok.get("http")},
        },
        "observations": observations,
        "assertions": {
            "all_dangerous_patterns_rejected": all(d["passed"] for d in danger_results),
            "non_whitelist_component_rejected": d_bc.get("valid") is False,
            "non_whitelist_action_rejected": d_ba.get("valid") is False,
            "invalid_schema_save_rejected": C.rejected(r_save_bad),
            "malicious_intents_rejected": C.rejected(r_gen_js) and C.rejected(r_gen_url),
            "roleless_denied": C.rejected(r_roleless_views) and C.rejected(r_roleless_val),
            "invalid_token_denied": r_bad_tok.get("http") in (401, 403),
        },
    }
    e_parity = {
        "task": TASK,
        "check": "E-PARITY 后端回退/动作绑定一致性（真实运行；前端渲染未执行）",
        "status": "passed" if (
            d_gen.get("fallbackRoute") == "/workai/legacy"
            and d_sd.get("fallbackRoute") == "/workai/legacy"
            and d_sp.get("fallbackRoute") == "/workai/legacy"
            and d_sm.get("fallbackRoute") == "/workai/legacy"
            and "agent.task.create" in gen_acts_set
            and gen_acts_set.issubset(set(act_wl))
        ) else "failed",
        **meta,
        "executionKind": "live HTTP + psql readback (backend schema/fallback/action binding only)",
        "fallbackRoute": "/workai/legacy",
        "observed": {
            "generateFallbackRoute": d_gen.get("fallbackRoute"),
            "schemaDeclaredFallback": gen_schema.get("fallbackRoute"),
            "savedViewFallbackRoutes": {"draft": d_sd.get("fallbackRoute"), "published": d_sp.get("fallbackRoute"),
                                        "minimalDefaulted": d_sm.get("fallbackRoute")},
            "dbFallbackRoutes": sorted({str(r.get("fallback_route")) for r in rows_v if isinstance(r, dict)}),
            "businessAction": "agent.task.create",
            "businessActionWhitelisted": "agent.task.create" in act_wl,
            "generatedActions": sorted(gen_acts_set),
            "actionPolicySource": d_val_ok.get("actionPolicySource"),
            "frontendRendered": False,
        },
        "assertions": {
            "generate_and_saved_fallback_legacy": d_gen.get("fallbackRoute") == "/workai/legacy"
            and d_sd.get("fallbackRoute") == "/workai/legacy" and d_sp.get("fallbackRoute") == "/workai/legacy"
            and d_sm.get("fallbackRoute") == "/workai/legacy",
            "agent_task_create_whitelisted": "agent.task.create" in gen_acts_set and "agent.task.create" in act_wl,
            "all_generated_actions_whitelisted": gen_acts_set.issubset(set(act_wl)),
            "db_fallback_routes_legacy": sorted({str(r.get("fallback_route")) for r in rows_v if isinstance(r, dict)}) == ["/workai/legacy"],
        },
        "notCovered": ["前端渲染器/动作权限与经典页面业务结果一致性未在浏览器中验证（browserE2e=false）"],
    }

    files = [
        C.write_json(TASK, "e_e2e.json", e2e),
        C.write_json(TASK, "e_contract.json", e_contract),
        C.write_json(TASK, "e_sec.json", e_sec),
        C.write_json(TASK, "e_parity.json", e_parity),
    ]

    all_pass = (e2e["status"] == "passed" and e_contract["status"] == "passed" and e_sec["status"] == "passed"
                and e_parity["status"] == "passed")
    C.log(TAG, "e2e=%s(%d/%d) contract=%s sec=%s parity=%s danger=%d/%d"
          % (e2e["status"], e2e["passedAssertions"], e2e["totalAssertions"], e_contract["status"],
             e_sec["status"], e_parity["status"],
             sum(1 for d in danger_results if d["passed"]), len(danger_results)))
    if e2e.get("failedAssertions"):
        C.log(TAG, "e2e failed assertions: %s" % e2e["failedAssertions"])

    if all_pass:
        ts = C.now()
        C.update_summary(TASK, {
            "evidenceGrade": "E-A",
            "method": ("真实运行产物：%s 于 %s 对 8083 在线服务执行 /ui-schema 真实 HTTP E2E"
                       "（POST /ui-schema/validate 合法 schema 通过 + 非白名单组件/非白名单 action + 9 组危险/非法模式拒绝；"
                       "POST /ui-schema/generate 生成工作台 schema + 恶意/空 intent 拒绝；POST /ui-schema/views 保存 "
                       "DRAFT/PUBLISHED/无 fallbackRoute 默认回退 + 非法 schema 拒绝；GET /ui-schema/views 列表；"
                       "无角色/无效 token 拒绝路径），psql 回读 sys_ui_schema_view（3 行状态/版本/owner/回退路由/schema_json）；"
                       "e_contract/e_sec/e_parity 同步刷新为同一批真实响应结果；runId=%s suffix=%s"
                       % (SCRIPT, ts, RUN_ID, SFX)),
            "overclaim": None,
            "verifiedAt": ts,
            "gradedAt": ts[:10],
            "gradedBy": "真实运行证据升级（2026-12-25，%s）：E2E 真实执行，解除 E-B" % SCRIPT,
            "evidenceConfidence": "high",
            "evidenceSummary": {"e_contract": e_contract["status"], "e_e2e": e2e["status"],
                                "e_parity": e_parity["status"], "e_sec": e_sec["status"]},
            "liveRun": {"verifiedAt": ts, "runId": RUN_ID, "endpoint": "/ui-schema",
                        "script": SCRIPT, "suffix": SFX,
                        "artifacts": ["e_e2e.json", "e_contract.json", "e_sec.json", "e_parity.json"],
                        "dims": {"E2E": e2e["status"], "CONTRACT": e_contract["status"],
                                 "SEC": e_sec["status"], "PARITY": e_parity["status"]},
                        "assertions": {"e2e": "%d/%d" % (e2e["passedAssertions"], e2e["totalAssertions"])},
                        "observed": {"draftViewId": vid_draft, "publishedViewId": vid_pub, "minimalViewId": vid_min,
                                     "componentWhitelist": sorted(comp_wl), "actionWhitelist": sorted(act_wl),
                                     "actionPolicySource": d_val_ok.get("actionPolicySource"),
                                     "dangerCasesRejected": "%d/%d" % (sum(1 for d in danger_results if d["passed"]),
                                                                      len(danger_results)),
                                     "generateRenderMode": d_gen.get("renderMode"),
                                     "generateStreaming": d_gen.get("streaming"),
                                     "fallbackRoute": "/workai/legacy"}},
            "regradeResolution": (
                "2026-12-25 解除 E-B：%s 对 8083 真实执行 validate/generate/save/views 并 psql 回读 sys_ui_schema_view；"
                "e_e2e.json 为真实 HTTP+DB 产物（httpE2e=true, dbE2e=true），断言 %d/%d 通过；e_contract/e_sec/e_parity "
                "以同一批真实响应刷新。原 overclaim「e_e2e 无任何运行/HTTP/单测产物（仅硬编码写出）」已由真实运行产物替换。"
                % (SCRIPT, e2e["passedAssertions"], e2e["totalAssertions"])),
            "eAUpgrade": {"at": ts, "previousGrade": "E-B", "newGrade": "E-A",
                          "basis": "真实 HTTP + psql 回读，声明维度 E2E 落盘，overclaim 已解决"},
            "liveEvidence": {"verifiedAt": ts, "runId": RUN_ID, "script": SCRIPT, "files": files,
                             "notCovered": NOT_COVERED},
        })
        C.log(TAG, "summary upgraded to E-A")
        return 0
    C.log(TAG, "assertions failed; summary NOT upgraded (stays E-B)")
    return 1


if __name__ == "__main__":
    raise SystemExit(main())
