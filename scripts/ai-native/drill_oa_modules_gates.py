#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""OA 六模块 AI 原生写入分级开放与兜底演练（20261227-chenweihua，v5 9.5 G0～G2，任务 -06）。

对真实 Spring Boot 实例（地址由 --base 或环境变量 OA_AI_BASE 指定）执行：
  1) G0 只读：只读 Action 放行、写 Action（含 dryRun）拒绝 ACTION_AI_STAGE_BLOCKED，经典 REST 正常；
  2) G1 草稿：只读放行、写 Action 仅 dryRun 预演（DRY_RUN）、非预演写拒绝，经典 REST 正常；
  3) G2 确认型写入：读/写/确认单 HITL 批准后执行成功（随后清理测试数据）；
     默认 disabledActions 中未过门写动作保持关闭（ACTION_AI_ACTION_DISABLED），
     单动作收回写权限立即生效，Agent 禁止项保持 ACTION_AGENT_FORBIDDEN；
  4) 灰度：租户/部门/角色任一维度命中纳入灰度，任一维度不命中拒绝 ACTION_AI_GRAY_BLOCKED，经典不受影响；
  5) 一键关闭：enabled=false 时六模块 Action 全部拒绝 ACTION_AI_DISABLED，经典读/写 100% 可用；
  6) 影子对比：AI 确认型写入 vs 经典 REST 写入同一语义负载，字段级比对一致后清理双方数据；
  7) 5 分钟回退：记录每次治理切换耗时与从首次切换回到默认状态的总耗时（须 < rollbackSeconds）。
所有结果写入 evidence/<task06>/{gate-drill,shadow-compare,gate-state}.json；失败如实标 failed。
"""
from __future__ import annotations

import argparse
import datetime
import json
import os
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

from runtime_base import EVIDENCE_BASE_LABEL, resolve_base  # noqa: E402

BASE = (os.environ.get("OA_AI_BASE") or "").rstrip("/")
import e2e_im_ai_native as im  # noqa: E402
import e2e_oa_modules_ai_native as e2e  # noqa: E402

im.BASE = BASE
e2e.BASE = BASE
TAG = str(int(time.time()))

QUERY_ACTIONS = [
    "calendar.event.list", "helpdocs.config.get", "helpdocs.doc.list", "file.list", "file.detail",
    "infoportal.article.list", "infoportal.article.detail", "dataquery.config.list",
    "dataquery.config.detail", "dataquery.query.run", "okr.cycle.list", "okr.objective.list",
    "d50301.okr.query", "d50302.okr.review.query",
]
DEFAULT_DISABLED = [
    "calendar.event.update", "calendar.event.delete", "file.rename", "file.move", "file.delete",
    "infoportal.article.update", "d50302.okr.score.finalize",
]

MODULES = {
    "calendar": {
        "task": "D2-04-06", "feature": "CALENDAR-RILI", "name": "日程", "classicRoute": "/rili-calendar",
        "readAction": "calendar.event.list", "readArgs": {"limit": 3},
        "writeAction": "calendar.event.create", "disabledAction": "calendar.event.update",
        "agentForbiddenAction": None,
        "classicRead": ("GET", "/fe/oa/calendar/events"),
        "classicWriteDesc": "POST /fe/oa/calendar/events",
        "shadowFields": ["title", "startTime", "endTime", "content"],
    },
    "helpdocs": {
        "task": "D2-07-06", "feature": "HELP-DOCS", "name": "帮文库", "classicRoute": "/help-docs",
        "readAction": "helpdocs.config.get", "readArgs": {},
        "writeAction": "helpdocs.config.save", "disabledAction": None,
        "agentForbiddenAction": None,
        "classicRead": ("GET", "/config/findHelpDocs"),
        "classicWriteDesc": "POST /config/saveHelpDocs",
        "shadowFields": ["name", "_aiNativeGateProbe"],
    },
    "filemanager": {
        "task": "D2-08-06", "feature": "FILEMANAGER", "name": "文件管理",
        "classicRoute": "/filemanager/filemanager",
        "readAction": "file.list", "readArgs": {"limit": 3},
        "writeAction": "file.folder.create", "disabledAction": "file.rename",
        "agentForbiddenAction": "file.delete",
        "classicRead": ("GET", "/fe/file-manager/root?recycleFlag=0&pageNo=1&pageSize=3"),
        "classicWriteDesc": "POST /fe/file-manager/folder/create",
        "shadowFields": ["fileName", "parentId"],
    },
    "infoportal": {
        "task": "D2-09-06", "feature": "INFO-PORTAL", "name": "信息门户", "classicRoute": "/info/portal",
        "readAction": "infoportal.article.list", "readArgs": {"pageNo": 1, "pageSize": 3},
        "writeAction": "infoportal.article.publish", "disabledAction": "infoportal.article.update",
        "agentForbiddenAction": None,
        "classicRead": ("GET", "/fe/info-c/article/page?pageNum=1&pageSize=3"),
        "classicWriteDesc": "POST /fe/info-c/article/publish",
        "shadowFields": ["articleTitle", "articleContent", "columnId"],
    },
    "dataquery": {
        "task": "D3-07-06", "feature": "DATAQUERY", "name": "数据查询", "classicRoute": "/data-query/list",
        "readAction": "dataquery.config.list", "readArgs": {"pageNum": 1, "pageSize": 3},
        "writeAction": "dataquery.config.status", "disabledAction": None,
        "agentForbiddenAction": None,
        "classicRead": ("GET", "/data-query/manage/{dqId}"),
        "classicWriteDesc": "POST /data-query/manage/status",
        "shadowFields": ["status"],
    },
    "okr": {
        "task": "D5-03-07", "feature": "OKR-DASHBOARDS", "name": "OKR 看板", "classicRoute": "/okr/dashboards",
        "readAction": "d50301.okr.query", "readArgs": {},
        "writeAction": "d50301.okr.align", "disabledAction": "d50302.okr.score.finalize",
        "agentForbiddenAction": "d50301.okr.align",
        "classicRead": ("GET", "/okr/cycle/list"),
        "classicWriteDesc": "POST /okr/relation",
        "shadowFields": ["sourceType", "sourceId", "targetType", "targetId", "delFlag"],
    },
}
MODULE_ORDER = ["calendar", "helpdocs", "filemanager", "infoportal", "dataquery", "okr"]


def now_iso() -> str:
    return datetime.datetime.now(datetime.timezone(datetime.timedelta(hours=8))).isoformat(timespec="seconds")


def write_json(path: Path, payload: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def chk(name: str, passed: bool, **extra) -> dict:
    item = {"name": name, "passed": bool(passed)}
    item.update(extra)
    return item


# ==================== 治理端点封装 ====================

def gov_get(token):
    return im.call("GET", "/action/ai-native/governance", token)


def gov_set(token, body):
    return im.call("POST", "/action/ai-native/governance", token, body)


def gov_state(res) -> dict:
    value = e2e.data_of(res)
    return value if isinstance(value, dict) else {}


def code_of(res) -> str:
    return str(e2e.data_of(res).get("code") or "")


# ==================== 各模块入参 / 经典读写 ====================

def write_args(key: str, ctx: dict, tag: str, request_key: str | None = None) -> dict:
    if key == "calendar":
        return {"title": "AI门控演练日程-" + tag, "startTime": "2026-12-29 14:00:00",
                "endTime": "2026-12-29 15:00:00", "content": "gate drill " + tag}
    if key == "helpdocs":
        base = dict(ctx.get("helpdocsConfig") or {})
        base["name"] = base.get("name") or "帮文库"
        base["_aiNativeGateProbe"] = tag
        return {"config": base}
    if key == "filemanager":
        return {"folderName": "ai-native-gate-folder-" + tag, "parentId": "0"}
    if key == "infoportal":
        return {"articleTitle": "AI原生门控演练-" + tag, "articleContent": "<p>gate drill " + tag + "</p>",
                "needAudit": "0", "columnId": str(ctx.get("columnId") or "")}
    if key == "dataquery":
        nxt = "0" if str(ctx.get("dqStatus", "1")) == "1" else "1"
        args = {"id": str(ctx.get("dqId", "")), "status": nxt}
        # 数据查询动作按「请求键」做幂等投影；入参不带幂等键时会用 id|status 派生固定键，
        # 第二次同参数调用命中重放而不落库。演练必须显式传 requestKey，才能验证真实的写效果。
        if request_key:
            args["requestKey"] = request_key
        return args
    if key == "okr":
        pair = ctx.get("okrPair") or (1, 2)
        args = {"objectiveId": int(pair[0]), "targetObjectiveId": int(pair[1]), "relationType": "ALIGN"}
        if request_key:
            args["requestKey"] = request_key
        return args
    raise ValueError(key)


def disabled_action_args(key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    action = mod.get("disabledAction")
    if action == "calendar.event.update":
        return {"eventId": str(ctx.get("eventId") or "0"), "title": "x", "startTime": "2026-12-29 10:00:00"}
    if action == "file.rename":
        return {"id": str(ctx.get("fileId") or "0"), "fileName": "x"}
    if action == "infoportal.article.update":
        return {"id": str(ctx.get("articleId") or "0"), "articleTitle": "x", "articleContent": "<p>x</p>"}
    if action == "d50302.okr.score.finalize":
        return {"objectiveId": int(ctx.get("objectiveId") or 1), "score": 80}
    if action == "file.delete":
        return {"id": str(ctx.get("fileId") or "0")}
    return {}


def agent_forbidden_args(key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    if mod.get("agentForbiddenAction") == "file.delete":
        return {"id": str(ctx.get("fileId") or "0")}
    if mod.get("agentForbiddenAction") == "d50301.okr.align":
        pair = ctx.get("okrPair") or (1, 2)
        return {"objectiveId": int(pair[0]), "targetObjectiveId": int(pair[1]), "relationType": "ALIGN",
                "requestKey": "oa-gate-agent-" + TAG}
    return {}


def classic_read(token, key: str, ctx: dict):
    method, path = MODULES[key]["classicRead"]
    path = path.replace("{dqId}", str(ctx.get("dqId", "")))
    return im.call(method, path, token)


def classic_write(token, key: str, ctx: dict, tag: str) -> dict:
    """经典 REST 写入（与 AI 路径同一业务负载语义）；返回 {"http","code","id","raw"}。"""
    if key == "calendar":
        body = {"title": "AI门控演练日程-" + tag, "startTime": "2026-12-29 14:00:00",
                "endTime": "2026-12-29 15:00:00", "content": "gate drill " + tag}
        res = im.call("POST", "/fe/oa/calendar/events", token, body)
        data = (res.get("body") or {}).get("data")
        rid = e2e._pick_any(data, ["id", "eventId"]) if isinstance(data, dict) else None
        return {"http": res.get("http"), "code": res.get("code"), "id": str(rid) if rid is not None else None,
                "raw": res}
    if key == "helpdocs":
        body = write_args(key, ctx, tag)["config"]
        res = im.call("POST", "/config/saveHelpDocs", token, body)
        return {"http": res.get("http"), "code": res.get("code"), "id": None, "raw": res}
    if key == "filemanager":
        name = "ai-native-gate-folder-" + tag
        res = im.call("POST", "/fe/file-manager/folder/create?folderName=%s&parentId=0" % name, token)
        data = (res.get("body") or {}).get("data")
        return {"http": res.get("http"), "code": res.get("code"),
                "id": str(data) if data is not None else None, "raw": res}
    if key == "infoportal":
        body = write_args(key, ctx, tag)
        res = im.call("POST", "/fe/info-c/article/publish", token, body)
        data = (res.get("body") or {}).get("data")
        rid = data if isinstance(data, (int, str)) or data is None else e2e._pick_any(data, ["id"])
        return {"http": res.get("http"), "code": res.get("code"), "id": str(rid) if rid is not None else None,
                "raw": res}
    if key == "dataquery":
        body = write_args(key, ctx, tag)
        res = im.call("POST", "/data-query/manage/status", token, body)
        return {"http": res.get("http"), "code": res.get("code"), "id": str(ctx.get("dqId")), "raw": res}
    if key == "okr":
        pair = ctx.get("okrPair") or (1, 2)
        body = {"sourceType": "objective", "sourceId": int(pair[0]),
                "targetType": "objective", "targetId": int(pair[1]), "delFlag": "0"}
        res = im.call("POST", "/okr/relation", token, body)
        data = (res.get("body") or {}).get("data")
        return {"http": res.get("http"), "code": res.get("code"),
                "id": str(data) if data is not None else None, "raw": res}
    raise ValueError(key)


def norm_cmp(value):
    if value is None:
        return None
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        return float(value)
    s = str(value).strip()
    if len(s) >= 19 and s[4:5] == "-" and s[10:11] in ("T", " "):
        s = s[:10] + " " + s[11:19]
    return s


def classic_readback(token, key: str, ctx: dict, ref: dict) -> dict:
    mod = MODULES[key]
    fields = mod["shadowFields"]
    if key == "calendar":
        res = im.call("GET", "/fe/oa/calendar/events/%s" % ref.get("id"), token)
        data = (res.get("body") or {}).get("data") or {}
        return {f: data.get(f) for f in fields} if isinstance(data, dict) else {}
    if key == "helpdocs":
        res = im.call("GET", "/config/findHelpDocs", token)
        data = (res.get("body") or {}).get("data") or {}
        return {f: data.get(f) for f in fields} if isinstance(data, dict) else {}
    if key == "filemanager":
        res = im.call("GET", "/fe/file-manager/detail?fileId=%s" % ref.get("id"), token)
        data = (res.get("body") or {}).get("data") or {}
        if not isinstance(data, dict):
            return {}
        parent = e2e._pick_any(data, ["parentId", "parentFileId", "pId"])
        return {"fileName": data.get("fileName"), "parentId": parent}
    if key == "infoportal":
        res = im.call("GET", "/fe/info-c/article/detail/%s" % ref.get("id"), token)
        data = (res.get("body") or {}).get("data") or {}
        return {f: data.get(f) for f in fields} if isinstance(data, dict) else {}
    if key == "dataquery":
        res = im.call("GET", "/data-query/manage/%s" % ctx.get("dqId"), token)
        data = (res.get("body") or {}).get("data") or {}
        return {"status": data.get("status")} if isinstance(data, dict) else {}
    if key == "okr":
        pair = ctx.get("okrPair") or (1, 2)
        res = im.call("GET", "/okr/relation/list/objective/%s" % pair[0], token)
        rows = (res.get("body") or {}).get("data") or []
        row = next((r for r in rows if isinstance(r, dict) and str(r.get("id")) == str(ref.get("id"))), None)
        if row is None:
            return {}
        return {f: row.get(f) for f in fields}
    raise ValueError(key)


def classic_cleanup(token, key: str, ctx: dict, ref: dict) -> bool:
    try:
        if key == "calendar" and ref.get("id"):
            res = im.call("DELETE", "/fe/oa/calendar/events/%s" % ref["id"], token)
            return e2e.http_ok(res)
        if key == "helpdocs":
            original = ctx.get("helpdocsConfig")
            if original is None:
                return False
            res = im.call("POST", "/config/saveHelpDocs", token, original)
            return e2e.http_ok(res)
        if key == "filemanager" and ref.get("id"):
            res = im.call("POST", "/fe/file-manager/recycle", token, [int(ref["id"])])
            return e2e.http_ok(res)
        if key == "infoportal" and ref.get("id"):
            res = im.call("POST", "/fe/info-c/article/delete/%s" % ref["id"], token)
            return e2e.http_ok(res)
        if key == "dataquery":
            orig = str(ctx.get("dqStatus") or "1")
            res = im.call("POST", "/data-query/manage/status", token,
                          {"id": str(ctx.get("dqId")), "status": orig})
            return e2e.http_ok(res)
        if key == "okr" and ref.get("id"):
            res = im.call("POST", "/okr/relation/%s/remove" % ref["id"], token)
            return e2e.http_ok(res)
    except Exception:  # noqa: BLE001
        return False
    return False


def ref_from_ai_result(key: str, result: dict) -> dict:
    if key == "calendar":
        return {"id": str(result.get("eventId") or "")}
    if key == "filemanager":
        return {"id": str(result.get("fileId") or "")}
    if key == "infoportal":
        return {"id": str(result.get("id") or "")}
    if key == "dataquery":
        return {"id": str(result.get("id") or "")}
    if key == "okr":
        return {"id": str(result.get("id") or "")}
    return {}


# ==================== 引导：上下文/用户灰度信息 ====================

def discover_extra(token, ctx: dict) -> None:
    # 帮文库原始配置（作为写后恢复与影子对比基线）
    res = im.call("GET", "/config/findHelpDocs", token)
    data = (res.get("body") or {}).get("data")
    ctx["helpdocsConfig"] = data if isinstance(data, dict) else {}
    # OKR 对齐夹具：选一对当前未存在的关系
    objs = [int(x) for x in (ctx.get("objectives") or []) if str(x).isdigit()]
    pair = None
    if len(objs) >= 2:
        a = objs[0]
        cls = im.call("GET", "/okr/relation/list/objective/%s" % a, token)
        rows = (cls.get("body") or {}).get("data") or []
        existing = {str(r.get("targetId")) for r in rows if isinstance(r, dict) and not r.get("delFlag") == "1"}
        for b in objs[1:]:
            if str(b) not in existing:
                pair = (a, b)
                break
        if pair is None:
            pair = (objs[0], objs[1])
    ctx["okrPair"] = pair
    # 当前用户 tenant/dept/roles（灰度正例）
    info = im.call("GET", "/system/user/getInfo", token)
    body = info.get("body") or {}
    data = body.get("data") if isinstance(body.get("data"), dict) else {}
    user = data.get("user") if isinstance(data.get("user"), dict) else {}
    roles = data.get("roles") or user.get("roles") or []
    role_keys = []
    if isinstance(roles, list):
        for r in roles:
            if isinstance(r, dict) and r.get("roleKey"):
                role_keys.append(str(r.get("roleKey")))
            elif isinstance(r, str):
                role_keys.append(r)
    ctx["userInfo"] = {
        "tenantId": str(user.get("tenantId") or "000000"),
        "deptId": str(user.get("deptId")) if user.get("deptId") is not None else None,
        "roleKeys": role_keys,
        "http": info.get("http"),
    }


# ==================== 场景 ====================

def confirmed_write(token, action: str, args: dict, request_key: str) -> dict:
    first = e2e.invoke(token, action, args, request_key=request_key)
    out = {"first": first, "confirm": None, "executed": first, "hitlId": None}
    if e2e.status_of(first) == "PENDING_CONFIRMATION":
        d = e2e.data_of(first)
        out["hitlId"] = d.get("hitlId")
        out["confirmCodeIssued"] = bool(d.get("confirmCode"))
        c = e2e.confirm_hitl(token, d.get("hitlId"), "APPROVE")
        out["confirm"] = c
        out["executed"] = e2e.invoke(token, action, args, request_key=request_key,
                                     confirm_code=d.get("confirmCode"))
    return out


def scenario_g0(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    tag = "g0-" + TAG
    r = gov_set(token, {"enabled": True, "stage": "G0", "disabledActions": DEFAULT_DISABLED,
                        "grayTenants": [], "grayDeptIds": [], "grayRoleKeys": []})
    st = gov_state(r)
    checks = [
        chk("G0_state", st.get("stage") == "G0" and st.get("enabled") is True, stage=st.get("stage")),
        chk("G0_allowed_query_only", sorted(st.get("allowedActions") or []) == sorted(QUERY_ACTIONS),
            allowedCount=len(st.get("allowedActions") or []),
            hasWrite=mod["writeAction"] in (st.get("allowedActions") or [])),
    ]
    rd = e2e.invoke(token, mod["readAction"], mod["readArgs"], request_key="oa-gate-g0-read-%s-%s" % (key, TAG))
    checks.append(chk("G0_read_allowed", e2e.is_success(rd), status=e2e.status_of(rd), code=code_of(rd)))
    args = write_args(key, ctx, tag, "oa-gate-g0-write-%s-%s" % (key, TAG))
    wr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-g0-write-%s-%s" % (key, TAG))
    checks.append(chk("G0_write_blocked", code_of(wr) == "ACTION_AI_STAGE_BLOCKED", code=code_of(wr),
                      status=e2e.status_of(wr)))
    dr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-g0-dry-%s-%s" % (key, TAG),
                    dry_run=True)
    checks.append(chk("G0_dryrun_write_blocked", code_of(dr) == "ACTION_AI_STAGE_BLOCKED", code=code_of(dr)))
    cr = classic_read(token, key, ctx)
    checks.append(chk("G0_classic_read_ok", e2e.http_ok(cr), http=cr.get("http"), code=cr.get("code")))
    return {"scenario": "G0", "checks": checks, "passed": all(c["passed"] for c in checks)}


def scenario_g1(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    tag = "g1-" + TAG
    r = gov_set(token, {"enabled": True, "stage": "G1", "disabledActions": DEFAULT_DISABLED,
                        "grayTenants": [], "grayDeptIds": [], "grayRoleKeys": []})
    st = gov_state(r)
    checks = [
        chk("G1_state", st.get("stage") == "G1", stage=st.get("stage")),
        chk("G1_allowed_query_only", sorted(st.get("allowedActions") or []) == sorted(QUERY_ACTIONS),
            allowedCount=len(st.get("allowedActions") or [])),
        chk("G1_dryrun_only_lists_write", mod["writeAction"] in (st.get("dryRunOnlyActions") or []),
            dryRunOnly=(st.get("dryRunOnlyActions") or [])[:3]),
    ]
    rd = e2e.invoke(token, mod["readAction"], mod["readArgs"], request_key="oa-gate-g1-read-%s-%s" % (key, TAG))
    checks.append(chk("G1_read_allowed", e2e.is_success(rd), status=e2e.status_of(rd)))
    args = write_args(key, ctx, tag, "oa-gate-g1-dry-%s-%s" % (key, TAG))
    dr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-g1-dry-%s-%s" % (key, TAG), dry_run=True)
    checks.append(chk("G1_write_dryrun_allowed",
                      e2e.http_ok(dr) and e2e.status_of(dr) == "DRY_RUN"
                      and e2e.data_of(dr).get("sideEffects") is False,
                      status=e2e.status_of(dr), code=code_of(dr)))
    wr = e2e.invoke(token, mod["writeAction"], write_args(key, ctx, tag, "oa-gate-g1-write-%s-%s" % (key, TAG)),
                    request_key="oa-gate-g1-write-%s-%s" % (key, TAG))
    checks.append(chk("G1_write_blocked", code_of(wr) == "ACTION_AI_STAGE_BLOCKED", code=code_of(wr),
                      status=e2e.status_of(wr)))
    cr = classic_read(token, key, ctx)
    checks.append(chk("G1_classic_read_ok", e2e.http_ok(cr), http=cr.get("http"), code=cr.get("code")))
    return {"scenario": "G1", "checks": checks, "passed": all(c["passed"] for c in checks)}


def scenario_g2(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    tag = "g2-" + TAG
    r = gov_set(token, {"enabled": True, "stage": "G2", "disabledActions": DEFAULT_DISABLED,
                        "grayTenants": [], "grayDeptIds": [], "grayRoleKeys": []})
    st = gov_state(r)
    checks = [
        chk("G2_state", st.get("stage") == "G2" and mod["writeAction"] in (st.get("allowedActions") or []),
            stage=st.get("stage"), writeAllowed=mod["writeAction"] in (st.get("allowedActions") or [])),
        chk("G2_default_closed_actions", sorted(st.get("disabledActions") or []) == sorted(DEFAULT_DISABLED),
            closedCount=len(st.get("disabledActions") or [])),
    ]
    rd = e2e.invoke(token, mod["readAction"], mod["readArgs"], request_key="oa-gate-g2-read-%s-%s" % (key, TAG))
    checks.append(chk("G2_read_allowed", e2e.is_success(rd), status=e2e.status_of(rd)))
    rk = "oa-gate-g2-write-%s-%s" % (key, TAG)
    args = write_args(key, ctx, tag, rk)
    dr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-g2-dry-%s-%s" % (key, TAG), dry_run=True)
    checks.append(chk("G2_write_dryrun_allowed", e2e.http_ok(dr) and e2e.status_of(dr) == "DRY_RUN",
                      status=e2e.status_of(dr), code=code_of(dr)))
    run = confirmed_write(token, mod["writeAction"], args, rk)
    ex = run["executed"]
    ref = ref_from_ai_result(key, e2e.result_of(ex))
    if key == "filemanager":
        # file.folder.create 规格为 L1 / requires_confirmation=false：G2 下直接执行成功属预期；
        # G2「确认型写入」的 HITL 证据用同模块 L2 file.rename 临时解除关闭后验证（仅改临时目录名，验后回收）。
        checks.append(chk("G2_l1_write_direct",
                          e2e.is_success(run["first"]) and run.get("hitlId") is None
                          and e2e.status_of(run["first"]) == "SUCCESS",
                          action="file.folder.create", risk="L1", requiresConfirmation=False,
                          firstStatus=e2e.status_of(run["first"])))
        hitl_action = "file.rename"
        hitl_rk = rk + "-rename"
        # file.rename 入参 Schema 声明 additionalProperties=false，幂等键只放请求体顶层
        hitl_args = {"id": str(ref.get("id") or ""), "fileName": "ai-native-gate-rename-" + tag}
        # 临时把 file.rename 从关闭集移出，让 G2 确认型写入的 HITL 路径可被真实触发
        try:
            gov_set(token, {"disabledActions": [a for a in DEFAULT_DISABLED if a != hitl_action]})
            run = confirmed_write(token, hitl_action, hitl_args, hitl_rk)
        finally:
            gov_set(token, {"disabledActions": DEFAULT_DISABLED})
        ex = run["executed"]
    c = run["confirm"] or {}
    checks.append(chk("G2_write_requires_hitl",
                      e2e.status_of(run["first"]) == "PENDING_CONFIRMATION" and run.get("hitlId") is not None,
                      action=("file.rename" if key == "filemanager" else mod["writeAction"]),
                      firstStatus=e2e.status_of(run["first"]), hitlId=run.get("hitlId")))
    checks.append(chk("G2_confirm_record_approved",
                      c.get("code") == 200 and e2e.data_of(c).get("state") == "APPROVED",
                      state=e2e.data_of(c).get("state")))
    checks.append(chk("G2_write_confirmed_success", e2e.is_success(ex), status=e2e.status_of(ex),
                      code=code_of(ex), msg=e2e.msg_of(ex)[:160]))
    cleaned = e2e.is_success(ex) and classic_cleanup(token, key, ctx, ref)
    checks.append(chk("G2_write_cleanup", bool(cleaned), refId=ref.get("id")))
    # 未过门写动作保持关闭态
    if mod.get("disabledAction"):
        dis = e2e.invoke(token, mod["disabledAction"], disabled_action_args(key, ctx),
                         request_key="oa-gate-g2-closed-%s-%s" % (key, TAG), dry_run=True)
        checks.append(chk("G2_under_gate_action_closed", code_of(dis) == "ACTION_AI_ACTION_DISABLED",
                          action=mod["disabledAction"], code=code_of(dis)))
    # 单动作收回写权限：加入 disabledActions 后立即拒绝，恢复后立即放行
    revoked = list(DEFAULT_DISABLED) + [mod["writeAction"]]
    gov_set(token, {"disabledActions": revoked})
    rv = e2e.invoke(token, mod["writeAction"], write_args(key, ctx, tag, "oa-gate-g2-rev-%s-%s" % (key, TAG)),
                    request_key="oa-gate-g2-rev-%s-%s" % (key, TAG), dry_run=True)
    gov_set(token, {"disabledActions": DEFAULT_DISABLED})
    rs = e2e.invoke(token, mod["writeAction"], write_args(key, ctx, tag, "oa-gate-g2-back-%s-%s" % (key, TAG)),
                    request_key="oa-gate-g2-back-%s-%s" % (key, TAG), dry_run=True)
    checks.append(chk("G2_single_action_revoke_effective",
                      code_of(rv) == "ACTION_AI_ACTION_DISABLED" and e2e.status_of(rs) == "DRY_RUN",
                      revokedCode=code_of(rv), restoredStatus=e2e.status_of(rs)))
    # Agent 禁止项（L4 / agent_allowed=false）仍然在门禁前生效
    if mod.get("agentForbiddenAction"):
        af = e2e.invoke(token, mod["agentForbiddenAction"], agent_forbidden_args(key, ctx),
                        request_key="oa-gate-g2-agent-%s-%s" % (key, TAG), agent=True, dry_run=True)
        checks.append(chk("G2_agent_forbidden_kept", code_of(af) == "ACTION_AGENT_FORBIDDEN",
                          action=mod["agentForbiddenAction"], code=code_of(af)))
    return {"scenario": "G2", "checks": checks, "passed": all(c["passed"] for c in checks)}


def scenario_gray(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    user = ctx.get("userInfo") or {}
    tenant = str(user.get("tenantId") or "000000")
    dept = user.get("deptId")
    role_keys = user.get("roleKeys") or []
    role = role_keys[0] if role_keys else None
    base_body = {"enabled": True, "stage": "G2", "disabledActions": DEFAULT_DISABLED}
    checks = []

    def env(gray_tenants=None, gray_depts=None, gray_roles=None):
        body = dict(base_body)
        body["grayTenants"] = gray_tenants or []
        body["grayDeptIds"] = gray_depts or []
        body["grayRoleKeys"] = gray_roles or []
        return gov_set(token, body)

    def rd_call(tag):
        return e2e.invoke(token, mod["readAction"], mod["readArgs"],
                          request_key="oa-gate-gray-%s-%s-%s" % (tag, key, TAG))

    # 1) 三类灰度都不命中 → 拒绝读与写；经典不受影响
    env(gray_tenants=["__no_such_tenant__"], gray_depts=["__999999999__"],
        gray_roles=["__no_such_role__"])
    rd = rd_call("deny")
    checks.append(chk("gray_mismatch_denied", code_of(rd) == "ACTION_AI_GRAY_BLOCKED", code=code_of(rd)))
    wr = e2e.invoke(token, mod["writeAction"], write_args(key, ctx, "gray-" + TAG),
                    request_key="oa-gate-gray-write-%s-%s" % (key, TAG), dry_run=True)
    checks.append(chk("gray_write_blocked", code_of(wr) == "ACTION_AI_GRAY_BLOCKED", code=code_of(wr)))
    cr = classic_read(token, key, ctx)
    checks.append(chk("gray_classic_unaffected", e2e.http_ok(cr), http=cr.get("http"), code=cr.get("code")))
    # 2) 租户维度命中 → 放行
    env(gray_tenants=[tenant])
    rd = rd_call("tenant")
    checks.append(chk("gray_tenant_match_allowed", e2e.is_success(rd), tenant=tenant, status=e2e.status_of(rd)))
    # 3) 部门维度命中 → 放行（需发现到当前用户 deptId）
    if dept:
        env(gray_depts=[dept])
        rd = rd_call("dept")
        checks.append(chk("gray_dept_match_allowed", e2e.is_success(rd), deptId=dept, status=e2e.status_of(rd)))
    else:
        checks.append(chk("gray_dept_match_allowed", False, reason="未能从 /system/user/getInfo 获取当前用户 deptId"))
    # 4) 角色维度命中 → 放行（需发现到当前用户 roleKey）
    if role:
        env(gray_roles=[role])
        rd = rd_call("role")
        checks.append(chk("gray_role_match_allowed", e2e.is_success(rd), roleKey=role, status=e2e.status_of(rd)))
    else:
        checks.append(chk("gray_role_match_allowed", False, reason="未能从 /system/user/getInfo 获取当前用户角色 key"))
    # 5) 任一维度命中即纳入（OR 语义）：租户不中、部门命中
    if dept:
        env(gray_tenants=["__no_such_tenant__"], gray_depts=[dept])
        rd = rd_call("or")
        checks.append(chk("gray_any_dimension_match_allowed", e2e.is_success(rd), status=e2e.status_of(rd)))
    return {"scenario": "gray", "checks": checks, "passed": all(c["passed"] for c in checks)}


def scenario_disabled(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    r = gov_set(token, {"enabled": False, "stage": "G2", "disabledActions": DEFAULT_DISABLED,
                        "grayTenants": [], "grayDeptIds": [], "grayRoleKeys": []})
    st = gov_state(r)
    checks = [
        chk("disabled_state", st.get("enabled") is False, enabled=st.get("enabled")),
        chk("disabled_allowed_actions_empty", len(st.get("allowedActions") or []) == 0,
            allowedCount=len(st.get("allowedActions") or [])),
    ]
    rd = e2e.invoke(token, mod["readAction"], mod["readArgs"],
                    request_key="oa-gate-off-read-%s-%s" % (key, TAG))
    checks.append(chk("disabled_read_blocked", code_of(rd) == "ACTION_AI_DISABLED", code=code_of(rd)))
    tag = "off-" + TAG
    args = write_args(key, ctx, tag, "oa-gate-off-write-%s-%s" % (key, TAG))
    wr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-off-write-%s-%s" % (key, TAG))
    checks.append(chk("disabled_write_blocked", code_of(wr) == "ACTION_AI_DISABLED", code=code_of(wr)))
    dr = e2e.invoke(token, mod["writeAction"], args, request_key="oa-gate-off-dry-%s-%s" % (key, TAG),
                    dry_run=True)
    checks.append(chk("disabled_dryrun_blocked", code_of(dr) == "ACTION_AI_DISABLED", code=code_of(dr)))
    # 经典读：六模块全部可用
    classic_reads = {}
    for other in MODULE_ORDER:
        res = classic_read(token, other, ctx)
        classic_reads[other] = {"http": res.get("http"), "code": res.get("code")}
    checks.append(chk("disabled_classic_reads_all_ok",
                      all(v.get("http") == 200 and v.get("code") == 200 for v in classic_reads.values()),
                      classicReads=classic_reads))
    # 经典写：本模块真实经典写入仍可办理并清理
    cls = classic_write(token, key, ctx, tag)
    checks.append(chk("disabled_classic_write_ok", cls.get("http") == 200 and cls.get("code") == 200,
                      http=cls.get("http"), code=cls.get("code"), id=cls.get("id")))
    cleanup_ok = classic_cleanup(token, key, ctx, cls)
    checks.append(chk("disabled_classic_write_cleanup", cleanup_ok))
    return {"scenario": "disabled", "checks": checks, "passed": all(c["passed"] for c in checks)}


# ==================== 影子对比 ====================

def run_shadow(token, key: str, ctx: dict) -> dict:
    mod = MODULES[key]
    action = mod["writeAction"]
    tag = "shadow-" + TAG
    rk = "oa-gate-shadow-%s-%s" % (key, TAG)
    ai_args = write_args(key, ctx, tag, rk)
    ai_run = confirmed_write(token, action, ai_args, rk)
    ai_ex = ai_run["executed"]
    ai_ok = e2e.is_success(ai_ex)
    ai_result = e2e.result_of(ai_ex)
    ai_ref = ref_from_ai_result(key, ai_result)
    ai_view = classic_readback(token, key, ctx, ai_ref) if ai_ok else {}
    # 先清理 AI 侧数据再跑经典侧：OKR 关系按 (源,目标) 唯一去重、数据查询按幂等键重放，
    # 若 AI 行仍存在，经典侧同语义写入会被「该关联已存在」/重放挡住，读回必然不一致。
    ai_cleanup = classic_cleanup(token, key, ctx, ai_ref) if ai_ok else False
    # 数据查询：AI 侧清理已恢复原状态，确保经典路径从同一初态切到同一目标态
    if key == "dataquery":
        im.call("POST", "/data-query/manage/status", token,
                {"id": str(ctx.get("dqId")), "status": str(ctx.get("dqStatus") or "1")})
    cls = classic_write(token, key, ctx, tag)
    cls_ok = cls.get("http") == 200 and cls.get("code") == 200
    cls_ref = {"id": cls.get("id")}
    cls_view = classic_readback(token, key, ctx, cls_ref) if cls_ok else {}
    fields = mod["shadowFields"]
    comparisons = {}
    diffs = []
    consistent = bool(ai_ok and cls_ok and ai_view and cls_view)
    for f in fields:
        av, cv = norm_cmp(ai_view.get(f)), norm_cmp(cls_view.get(f))
        same = (av == cv)
        comparisons[f] = {"ai": av, "classic": cv, "equal": same}
        if not same:
            consistent = False
            diffs.append(f)
    classic_cleanup_ok = classic_cleanup(token, key, ctx, cls_ref) if cls_ok else False
    # 数据查询再恢复一次只是幂等兜底，确保最终回到原状态
    if key == "dataquery":
        final_restore = classic_cleanup(token, key, ctx, {"id": str(ctx.get("dqId"))})
    else:
        final_restore = True
    note = {
        "calendar": "AI calendar.event.create 与经典 POST /fe/oa/calendar/events 使用同一负载，读回经典详情逐字段比对",
        "helpdocs": "AI helpdocs.config.save 与经典 POST /config/saveHelpDocs 使用同一配置负载，读回经典 /config/findHelpDocs 逐字段比对（比对后恢复原始配置）",
        "filemanager": "AI file.folder.create（L1 无确认）与经典 POST /fe/file-manager/folder/create 使用同一目录名，各自身份读回经典详情逐字段比对（G2 确认型写入由同模块 L2 file.rename 临时开放验证）",
        "infoportal": "AI infoportal.article.publish 与经典 POST /fe/info-c/article/publish 使用同一文章负载，读回经典详情逐字段比对",
        "dataquery": "AI dataquery.config.status 与经典 POST /data-query/manage/status 从同一初态切到同一目标态，读回经典详情比对 status",
        "okr": "AI d50301.okr.align 与经典 POST /okr/relation 依次写入同一 (源,目标) 同源关系（AI 写→读回→清理→经典写→读回→清理），读回 /okr/relation/list 逐字段比对",
    }[key]
    return {
        "check": "SHADOW-COMPARE",
        "task": mod["task"],
        "module": key,
        "feature": mod["feature"],
        "base": EVIDENCE_BASE_LABEL,
        "action": action,
        "classic": mod["classicWriteDesc"],
        "fieldsCompared": fields,
        "comparisons": comparisons,
        "consistent": consistent,
        "shadow": {
            "consistent": consistent,
            "diffs": diffs,
            "ai": ai_view,
            "classic": cls_view,
            "aiExecuted": ai_ok,
            "aiStatus": e2e.status_of(ai_ex),
            "aiHitlId": ai_run.get("hitlId"),
            "classicExecuted": cls_ok,
            "cleanup": {"ai": bool(ai_cleanup), "classic": bool(classic_cleanup_ok),
                        "restored": bool(final_restore)},
            "note": note,
        },
        "status": "passed" if (consistent and ai_cleanup and classic_cleanup_ok) else "failed",
        "timestamp": now_iso(),
    }


# ==================== 主流程 ====================

def run_module(token, key: str, ctx: dict) -> tuple[dict, dict, dict]:
    mod = MODULES[key]
    t0 = time.perf_counter()
    scenarios = [
        scenario_g0(token, key, ctx),
        scenario_g1(token, key, ctx),
        scenario_g2(token, key, ctx),
        scenario_gray(token, key, ctx),
        scenario_disabled(token, key, ctx),
    ]
    # 回到配置默认（enabled=true / stage=G2 / 默认 disabled-actions / 灰度清空）
    s_restore = time.perf_counter()
    gov_set(token, {"reset": True})
    rst = gov_state(gov_get(token))
    restore_ms = round((time.perf_counter() - s_restore) * 1000, 1)
    rollback_ok = (
        rst.get("enabled") is True and rst.get("stage") == "G2"
        and sorted(rst.get("disabledActions") or []) == sorted(DEFAULT_DISABLED)
        and not rst.get("grayTenants") and not rst.get("grayDeptIds") and not rst.get("grayRoleKeys")
    )
    # 影子对比在默认 G2 状态下执行
    shadow = run_shadow(token, key, ctx)
    gov_set(token, {"reset": True})
    final_state = gov_state(gov_get(token))
    elapsed = round(time.perf_counter() - t0, 2)
    rollback_window = int(final_state.get("rollbackSeconds") or 300)
    rolled_back = bool(rollback_ok and elapsed < rollback_window)

    drill = {
        "task": mod["task"],
        "check": "GATE-DRILL",
        "module": key,
        "feature": mod["feature"],
        "name": mod["name"],
        "base": EVIDENCE_BASE_LABEL,
        "verifiedAt": now_iso(),
        "rollbackWindowSeconds": rollback_window,
        "drillDurationSeconds": elapsed,
        "restoreLatencyMs": restore_ms,
        "rolledBackWithinWindow": rolled_back,
        "scenarios": scenarios,
        "handoff": {
            "classicRoute": mod["classicRoute"],
            "readAction": mod["readAction"],
            "writeAction": mod["writeAction"],
            "denyCodesObserved": sorted({c2.get("code") for s in scenarios for c2 in s["checks"]
                                         if str(c2.get("code") or "").startswith("ACTION_AI_")}),
            "carryContextOnHandoff": bool(final_state.get("carryContextOnHandoff")),
            "fallbackClassicRouteInGovernance": (final_state.get("fallbackClassicRoutes") or {}).get(key),
        },
        "status": "passed" if (all(s["passed"] for s in scenarios) and rolled_back) else "failed",
        "note": ("通过运行时端点 POST /action/ai-native/governance 依次切换 G0/G1/G2/灰度/一键关闭并 reset 回默认值；"
                 "被测实例 %s；与经典 REST 共用同一数据库，测试数据按模块清理" % EVIDENCE_BASE_LABEL),
    }
    gate = {
        "task": mod["task"],
        "check": "GATE-STATE",
        "moduleKey": key,
        "feature": mod["feature"],
        "verifiedAt": now_iso(),
        "governance": final_state,
        "module": {"classicRoute": mod["classicRoute"], "readAction": mod["readAction"],
                   "writeAction": mod["writeAction"], "disabledAction": mod.get("disabledAction")},
        "status": "passed" if rollback_ok else "failed",
    }
    task_dir = EVIDENCE / mod["task"]
    write_json(task_dir / "gate-drill.json", drill)
    write_json(task_dir / "shadow-compare.json", shadow)
    write_json(task_dir / "gate-state.json", gate)
    return drill, shadow, gate


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("modules", nargs="*")
    parser.add_argument("--base", default=None, help="被测后端地址（缺省读环境变量 OA_AI_BASE）")
    args = parser.parse_args(argv)
    global BASE
    BASE = resolve_base(args.base)
    os.environ["OA_AI_BASE"] = BASE
    im.BASE = BASE
    e2e.BASE = BASE
    keys = [k for k in args.modules if k in MODULES] or MODULE_ORDER
    token = im.login()
    if not token:
        print("LOGIN FAILED base=%s" % BASE)
        return 1
    gov = gov_get(token)
    if gov.get("http") != 200 or not isinstance((gov.get("body") or {}).get("data"), dict):
        print("GOVERNANCE ENDPOINT UNAVAILABLE http=%s body=%s" % (gov.get("http"), str(gov.get("body"))[:200]))
        return 1
    # 发现上下文前确保处于默认开放态，只读动作才能执行
    gov_set(token, {"reset": True})
    ctx = e2e.discover(token)
    discover_extra(token, ctx)
    print("ctx errors:", ctx.get("errors"))
    print("userInfo:", {k: (v if k != "roleKeys" else v[:3]) for k, v in (ctx.get("userInfo") or {}).items()})
    all_ok = True
    for key in keys:
        drill, shadow, gate = run_module(token, key, ctx)
        st = "PASS" if drill["status"] == "passed" and shadow["status"] == "passed" and gate["status"] == "passed" else "FAIL"
        print("[%s] %s drill=%s shadow=%s gate=%s duration=%ss" % (
            key, st, drill["status"], shadow["status"], gate["status"], drill["drillDurationSeconds"]))
        for sc in drill["scenarios"]:
            for c in sc["checks"]:
                if not c["passed"]:
                    print("    FAIL", sc["scenario"], c)
        if shadow["status"] != "passed":
            print("    SHADOW DIFFS", shadow["shadow"]["diffs"], shadow["comparisons"])
        if st != "PASS":
            all_ok = False
    print("OA-GATE-DRILL", "PASSED" if all_ok else "FAILED")
    return 0 if all_ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
