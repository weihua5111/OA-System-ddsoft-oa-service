#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-12-03 AiCompat 真实委派实测：14 个 feature 逐个以 execute=true 走 Action 网关。

目的：核实「存量 AI 页面 → 内核动作」的真实委派是否可用。
- 每个 feature 带上该 action 契约要求的真实入参（goal / query / capability / code 等）；
- 只记录真实请求与真实响应：EXECUTED / REJECTED 一律如实落证据，绝不把拒绝写成已委派；
- 内核因缺数据或缺凭据失败（例如没有已发布提示词、没有评测套件）也是真实结论，照实记录。

2026-12-25 补强（避免「用不存在的数据探测」得出无意义结论）：
- open：先经 /events/backbone/publish 真实发布一条事件，再用其 eventId 走 open.api.call；
  另加一条「不存在 eventId」的负向探针，必须被拒绝（EVENT_NOT_FOUND），不得假成功；
- prompt / skill / eval：先真实注册评测套件与提示词/技能草稿，eval 走 ai-compat 真实跑套件，
  再用该 runId 提交评测 → 审批 → 全量灰度，最后由 ai-compat 走 prompt.resolve / skill.resolve。
  评测用例自带 actual（不调用模型），因此本轮不涉及真实模型调用，证据中如实标注。
"""
from __future__ import annotations

import datetime
import json
import pathlib
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
BASE = "http://127.0.0.1:8083"
LOGIN_BODY = json.dumps({
    "clientId": "428a8310cd442757ae699df5d894f051",
    "grantType": "password", "tenantId": "000000",
    "username": "admin", "password": "admin123",
}).encode("utf-8")

RUN_ID = time.strftime("%Y%m%d%H%M%S")
PROMPT_CODE = "aicompat-prompt-%s" % RUN_ID
SKILL_CODE = "aicompat-skill-%s" % RUN_ID
PROMPT_SUITE = "aicompat-suite-prompt-%s" % RUN_ID
SKILL_SUITE = "aicompat-suite-skill-%s" % RUN_ID
VERSION = "1.0.0"

# feature → 该 action 契约要求的真实入参（键名与 spec/schema/action/<action>.input.json 一致）
FEATURES = {
    "agent": {"goal": "汇总本周协作任务进展（AiCompat 委派实测 %s）" % RUN_ID},
    "assistant": {"goal": "回答：本周有哪些待办（AiCompat 委派实测 %s）" % RUN_ID},
    "automation": {"goal": "每日待办提醒（AiCompat 委派实测 %s）" % RUN_ID},
    "capability": {},
    "knowledge": {"query": "协作任务", "limit": 5},
    "model": {"capability": "chat"},
    "open": {},        # eventId 由准备阶段真实发布后回填
    "ops": {},
    "personal": {},
    "prompt": {"code": PROMPT_CODE},
    "skill": {"code": SKILL_CODE},
    "workflow": {"goal": "AI 步骤：生成任务摘要（AiCompat 委派实测 %s）" % RUN_ID},
    "eval": {"code": PROMPT_SUITE},
    "workai": {},
}

# 探测顺序：eval 必须先跑（提示词上线依赖其产出的 runId），prompt/skill 排在其后
PROBE_ORDER = ["agent", "assistant", "automation", "capability", "knowledge", "model",
               "open", "ops", "personal", "workflow", "workai", "eval", "prompt", "skill"]


def login() -> str:
    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=20) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def _call(req: urllib.request.Request, token: str) -> dict:
    req.add_header("Authorization", "Bearer " + token)
    for attempt in range(6):
        try:
            with urllib.request.urlopen(req, timeout=30) as r:
                return json.loads(r.read().decode("utf-8", "replace"))
        except urllib.error.HTTPError as e:
            if e.code == 429 and attempt < 5:
                time.sleep(1.0)  # 单用户令牌桶限流，遵守 Retry-After
                continue
            return {"err": "HTTP %s" % e.code}
        except Exception as e:  # noqa: BLE001
            return {"err": "%s: %s" % (type(e).__name__, e)}
    return {"err": "rate limited"}


def post(path: str, body: dict, token: str) -> dict:
    req = urllib.request.Request(
        BASE + path, data=json.dumps(body, ensure_ascii=False).encode("utf-8"),
        headers={"Content-Type": "application/json"}, method="POST")
    return _call(req, token)


def get(path: str, token: str) -> dict:
    req = urllib.request.Request(BASE + path, headers={"Content-Type": "application/json"}, method="GET")
    return _call(req, token)


def route(feature: str, args: dict, token: str, label: str | None = None) -> dict:
    payload = {"feature": feature,
               "correlationId": "probe-compat-%s-%s" % (RUN_ID, label or feature),
               "execute": True}
    payload.update(args)
    resp = post("/ai-compat/route", payload, token)
    d = resp.get("data") or {}
    gw = d.get("delegateResult") if isinstance(d.get("delegateResult"), dict) else {}
    return {
        "feature": feature,
        "args": args,
        "kernelAvailable": d.get("kernelAvailable"),
        "delegateStatus": d.get("delegateStatus"),
        "delegateRejectCode": d.get("delegateRejectCode"),
        "delegateRejectMessage": d.get("delegateRejectMessage"),
        "gatewayStatus": d.get("delegateGatewayStatus"),
        "gatewayCode": gw.get("code"),
        "gatewayMessage": gw.get("message"),
        "http": resp.get("code"),
        "error": resp.get("err"),
    }


def prepare(token: str) -> tuple[dict, list]:
    """真实准备被探测对象：一条 Outbox 事件 + 两套评测套件 + 提示词/技能草稿。"""
    steps = []
    out = {}

    ev = post("/events/backbone/publish", {
        "eventType": "AiCompatDelegateProbe", "version": "1.0.0",
        "aggregateType": "AiCompatProbe", "aggregateId": RUN_ID,
        "payload": {"runId": RUN_ID, "note": "D1-12-03 委派实测"},
        "correlationId": "probe-compat-%s-open" % RUN_ID,
    }, token)
    steps.append({"step": "publish-event", "path": "/events/backbone/publish",
                  "code": ev.get("code"), "err": ev.get("err"),
                  "eventId": (ev.get("data") or {}).get("eventId")})
    out["eventId"] = (ev.get("data") or {}).get("eventId")

    for kind, code, suite in (("PROMPT", PROMPT_CODE, PROMPT_SUITE), ("SKILL", SKILL_CODE, SKILL_SUITE)):
        r = post("/evalops/suites", {
            "code": suite, "name": "AiCompat 委派实测套件 %s" % suite,
            "targetType": kind, "targetVersion": VERSION, "threshold": 1.0,
            # 用例自带 actual：本轮不调用模型，证据中如实标注 supplied_actual
            "cases": [{"id": "case-1", "input": "1+1=?", "expected": "2", "actual": "2", "match": "equals"}],
        }, token)
        steps.append({"step": "register-suite:%s" % suite, "path": "/evalops/suites",
                      "code": r.get("code"), "err": r.get("err")})
        r = post("/prompt-skills", {
            "code": code, "version": VERSION, "kind": kind,
            "name": "AiCompat 委派实测 %s" % code,
            "content": "你是企业 OA 助手（AiCompat 委派实测 %s）。" % RUN_ID,
            "evalSuite": suite,
        }, token)
        steps.append({"step": "register-%s:%s" % (kind.lower(), code), "path": "/prompt-skills",
                      "code": r.get("code"), "err": r.get("err"),
                      "status": (r.get("data") or {}).get("status")})
    return out, steps


def promote(token: str, kind: str, code: str, suite: str) -> list:
    """用 eval 真实跑出的 runId 走完「提交评测 → 审批 → 全量灰度」，使 resolve 有已发布版本。"""
    steps = []
    gate = get("/evalops/gate?targetType=%s&targetVersion=%s" % (kind, VERSION), token)
    run_id = (gate.get("data") or {}).get("runId")
    steps.append({"step": "gate:%s" % code, "path": "/evalops/gate",
                  "code": gate.get("code"), "err": gate.get("err"), "runId": run_id,
                  "allowed": (gate.get("data") or {}).get("allowed")})
    if run_id is None:
        return steps
    r = post("/prompt-skills/%s/%s/eval" % (code, VERSION), {"evalRunId": run_id}, token)
    steps.append({"step": "submit-eval:%s" % code, "path": "/prompt-skills/{code}/{version}/eval",
                  "code": r.get("code"), "err": r.get("err"),
                  "evalStatus": (r.get("data") or {}).get("evalStatus")})
    r = post("/prompt-skills/%s/%s/approve" % (code, VERSION), {}, token)
    steps.append({"step": "approve:%s" % code, "path": "/prompt-skills/{code}/{version}/approve",
                  "code": r.get("code"), "err": r.get("err"),
                  "status": (r.get("data") or {}).get("status")})
    r = post("/prompt-skills/%s/%s/gray" % (code, VERSION), {"percent": 100}, token)
    steps.append({"step": "gray-100:%s" % code, "path": "/prompt-skills/{code}/{version}/gray",
                  "code": r.get("code"), "err": r.get("err"),
                  "status": (r.get("data") or {}).get("status"),
                  "trafficPercent": (r.get("data") or {}).get("trafficPercent")})
    return steps


def main() -> int:
    token = login()
    prepared, prep_steps = prepare(token)
    if prepared.get("eventId"):
        FEATURES["open"] = {"consumer": "ai-compat-probe", "eventId": prepared["eventId"]}

    rows = []
    promote_steps = []
    for feature in PROBE_ORDER:
        rows.append(route(feature, FEATURES[feature], token))
        time.sleep(0.1)
        if feature == "eval":
            promote_steps += promote(token, "PROMPT", PROMPT_CODE, PROMPT_SUITE)
            # skill 的评测运行需按 SKILL 套件单独跑一次（submitEval 校验 run 的套件与目标类型）
            rows.append(route("eval", {"code": SKILL_SUITE}, token, label="eval-skill"))
            time.sleep(0.1)
            promote_steps += promote(token, "SKILL", SKILL_CODE, SKILL_SUITE)

    # 负向探针：不存在的 eventId 必须被拒绝，不得假成功
    ghost = route("open", {"consumer": "ai-compat-probe", "eventId": "ghost-event-%s" % RUN_ID},
                  token, label="open-ghost")
    time.sleep(0.1)

    main_rows = [r for r in rows if r["feature"] != "eval" or r["args"].get("code") == PROMPT_SUITE]
    executed = [r for r in main_rows if r["delegateStatus"] == "EXECUTED"]
    rejected = [r for r in main_rows if r["delegateStatus"] == "REJECTED"]
    other = [r for r in main_rows if r["delegateStatus"] not in ("EXECUTED", "REJECTED")]

    out = {
        "task": "D1-12-03",
        "check": "AiCompat 真实委派（execute=true）实测",
        "generatedAt": datetime.datetime.now().astimezone().isoformat(timespec="seconds"),
        "base": BASE,
        "runId": RUN_ID,
        "request": 'POST /ai-compat/route {"feature": <feature>, "execute": true, <契约入参>}',
        "preparation": {
            "steps": prep_steps,
            "note": "被探测对象均为本轮真实创建：一条 Outbox 事件、两个评测套件、一个提示词与一个技能草稿；"
                    "评测用例自带 actual（supplied_actual），未调用任何模型，不构成真实模型评测结论。",
        },
        "promotion": {
            "steps": promote_steps,
            "note": "提示词/技能经 eval 真实运行 → submitEval(runId) → approve → gray(100) 后才具备已发布版本，"
                    "prompt.resolve / skill.resolve 因此有真实可解析对象。",
        },
        "results": main_rows,
        "extraProbes": [r for r in rows if r not in main_rows],
        "negativeProbe": {
            "case": "open.api.call 传入 Outbox 中不存在的 eventId",
            "result": ghost,
            "expectation": "必须 REJECTED（网关 ACTION_EXECUTION_FAILED），且拒绝原因保留内核真实错误码 EVENT_NOT_FOUND，不得返回 EXECUTED",
        },
        "summary": {
            "total": len(main_rows),
            "executed": len(executed),
            "rejected": len(rejected),
            "other": len(other),
            "executedFeatures": [r["feature"] for r in executed],
            "rejectCodes": sorted({str(r["delegateRejectCode"]) for r in rejected}),
        },
        "assertions": {
            "no_action_unknown": all(r["delegateRejectCode"] != "ACTION_NOT_FOUND" for r in rows),
            "at_least_one_executed": len(executed) > 0,
            "no_silent_success": all(
                (r["delegateStatus"] == "EXECUTED") == (r["gatewayStatus"] == "SUCCESS") for r in rows),
            "ghost_event_rejected": ghost["delegateStatus"] == "REJECTED"
            and "EVENT_NOT_FOUND" in str(ghost["delegateRejectMessage"] or ""),
            "no_http_500": all(not str(r.get("error") or "").startswith("HTTP 5") for r in rows),
        },
        "note": "EXECUTED 表示网关真实执行了内核动作；REJECTED 一律为内核如实拒绝，不构成伪成功。",
    }
    p = ROOT / "evidence" / "D1-12-03" / "live_compat_delegate.json"
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(out, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    print("[compat] " + json.dumps(out["summary"], ensure_ascii=False))
    print("[compat] assertions=" + json.dumps(out["assertions"], ensure_ascii=False))
    for r in rows:
        print("  %-11s %-10s %-24s %s" % (
            r["feature"], r["delegateStatus"], r["delegateRejectCode"] or "-",
            str(r["delegateRejectMessage"] or r["gatewayMessage"] or "")[:70]))
    print("  [ghost]    %-10s %-24s" % (ghost["delegateStatus"], ghost["delegateRejectCode"] or "-"))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
