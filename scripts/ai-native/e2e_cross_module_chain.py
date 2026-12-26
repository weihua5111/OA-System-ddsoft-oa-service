#!/usr/bin/env python3
"""真实跨模块业务主链路联调（一次性测试租户/库，不触碰现有业务库数据）。

链路：登录 -> 请假流程模型/实例/待办/审批 -> 公告通知+事件 -> IM 草稿 ->
个人日程 -> 会议创建/发布/完成/归档 -> 协同任务 -> 知识库来源登记 ->
运维诊断/Audit/Outbox 事件一致性。

用法：
  CHAIN_BASE_URL=http://localhost:18083 CHAIN_PSQL_CONTAINER=oa-postgres \
  CHAIN_DB=dd_chain_20261224 DOCKER_HOST=npipe:////./pipe/docker_engine_linux \
  python scripts/ai-native/e2e_cross_module_chain.py
"""
from __future__ import annotations

import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from datetime import datetime, timedelta
from pathlib import Path

BASE = os.environ.get("CHAIN_BASE_URL", "http://localhost:18083").rstrip("/")
CLIENT_ID = os.environ.get("CHAIN_CLIENT_ID", "428a8310cd442757ae699df5d894f051")
TENANT = os.environ.get("CHAIN_TENANT_ID", "000000")
USER = os.environ.get("CHAIN_USER", "admin")
PASSWORD = os.environ.get("CHAIN_PASSWORD", "admin123")
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "evidence" / "HARDENING" / "e_cross_module_chain.json"


def http(method: str, path: str, token: str | None = None, body: dict | None = None, timeout: int = 40) -> dict:
    url = BASE + path
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    headers = {"Accept": "application/json"}
    if body is not None:
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    req = urllib.request.Request(url, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", errors="replace")
            text = raw if len(raw) < 4000 else raw[:4000] + "...(truncated)"
            try:
                parsed = json.loads(raw)
            except json.JSONDecodeError:
                raise RuntimeError(f"{method} {path} -> HTTP {resp.status} non-JSON: {text}")
            return {"status": resp.status, "body": parsed, "rawLen": len(raw)}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", errors="replace")
        raise RuntimeError(f"{method} {path} -> HTTP {e.code}: {raw[:1200]}")


def ok_data(resp: dict, label: str):
    body = resp["body"]
    if not isinstance(body, dict) or body.get("code") != 200 or body.get("success") is False:
        raise RuntimeError(f"{label} 业务响应失败: {json.dumps(body, ensure_ascii=False)[:1200]}")
    return body.get("data")


def psql(sql: str) -> str:
    container = os.environ.get("CHAIN_PSQL_CONTAINER")
    db = os.environ.get("CHAIN_DB")
    if not container or not db:
        return ""
    docker = os.environ.get("CHAIN_DOCKER_EXE", r"C:\Program Files\Docker\Docker\resources\bin\docker.exe")
    env = os.environ.copy()
    env.setdefault("DOCKER_HOST", "npipe:////./pipe/docker_engine_linux")
    proc = subprocess.run([docker, "exec", "-u", "postgres", container, "psql", "-d", db, "-t", "-A", "-c", sql],
                          capture_output=True, text=True, encoding="utf-8", errors="replace", env=env)
    if proc.returncode != 0:
        raise RuntimeError(f"psql failed: {proc.stderr[:800]}")
    return proc.stdout.strip()


def main() -> int:
    stamp = datetime.now().strftime("%Y%m%d%H%M%S")
    run = f"CHAIN-{stamp}"
    started_at = datetime.now()
    steps: list[dict] = []

    def step(name: str, detail: dict):
        steps.append({"step": name, "ok": True, "at": datetime.now().isoformat(timespec="seconds"), **detail})
        print(f"[PASS] {name}: {json.dumps(detail, ensure_ascii=False)[:300]}")

    # 1. 登录
    login = http("POST", "/auth/login", body={
        "clientId": CLIENT_ID, "grantType": "password", "tenantId": TENANT,
        "username": USER, "password": PASSWORD,
    })
    data = ok_data(login, "login")
    token = data.get("accessToken") or data.get("access_token")
    if not token:
        raise RuntimeError(f"登录未返回 accessToken: {data}")
    step("login", {"tenantId": data.get("tenantId") or data.get("tenant_id"),
                   "expireIn": data.get("expireIn") or data.get("expire_in")})

    # 2. 请假/审批：模型保存 -> 发布 -> 发起 -> 待办 -> 审批通过
    model = {
        "modelKey": "chain_leave", "modelName": f"主链路请假流程-{stamp}", "formKey": "chain_leave_form",
        "steps": [{"key": "start", "type": "START"}, {"key": "approve", "type": "APPROVAL"},
                  {"key": "end", "type": "END"}],
        "variables": [{"key": "days", "type": "number"}],
        "conditions": [{"stepKey": "approve", "variableKey": "days", "expr": "days > 0"}],
    }
    save = ok_data(http("POST", "/d3/workflow-model/save", token, {
        "modelJson": json.dumps(model, ensure_ascii=False), "requestKey": run + "-model", "aiOriginated": False,
    }), "workflow-model save")
    model_id = save.get("id")
    if model_id is None:
        raise RuntimeError(f"模型保存未返回 id: {save}")
    pub = ok_data(http("POST", "/d3/workflow-model/publish", token,
                       {"id": model_id, "aiOriginated": False}), "workflow-model publish")
    if pub.get("status") != "ACTIVE":
        raise RuntimeError(f"模型发布后状态非 ACTIVE: {pub}")
    inst = ok_data(http("POST", "/d3/workflow-instance/start", token, {
        "instanceKey": run + "-LEAVE", "modelKey": "chain_leave", "title": f"年假申请-{stamp}",
        "assignee": 1, "requestKey": run + "-instance",
    }), "workflow-instance start")
    inst_id = inst.get("id")
    todo = ok_data(http("GET", "/d3/workflow-instance/todo", token), "workflow todo")
    if not any(int(x.get("id", -1)) == int(inst_id) for x in (todo or [])):
        raise RuntimeError(f"待办列表未出现新实例 {inst_id}: {todo}")
    approved = ok_data(http("POST", "/d3/workflow-instance/approve", token,
                            {"id": inst_id, "comment": "同意，主链路联调"}), "workflow approve")
    if approved.get("status") != "APPROVED":
        raise RuntimeError(f"审批后状态非 APPROVED: {approved}")
    step("leave_approval_todo", {"modelId": model_id, "instanceId": inst_id, "todoVisible": True,
                                 "finalStatus": approved.get("status")})

    # 3. 通知公告 + 事件
    notice_title = f"主链路通知-{stamp}"
    ok_data(http("POST", "/system/notice", token, {
        "noticeTitle": notice_title, "noticeType": "1", "noticeContent": "跨模块主链路联调公告", "status": "0",
    }), "notice add")
    q = urllib.parse.urlencode({"pageNum": 1, "pageSize": 20, "noticeTitle": notice_title})
    page_resp = http("GET", "/system/notice/list?" + q, token)
    if page_resp["body"].get("code") != 200:
        raise RuntimeError(f"notice list 业务响应失败: {json.dumps(page_resp['body'], ensure_ascii=False)[:800]}")
    rows = page_resp["body"].get("rows")
    if not rows:
        raise RuntimeError(f"公告列表未查到新公告: {page_resp['body']}")
    notice_id = rows[0].get("noticeId") or rows[0].get("notice_id")
    events = ok_data(http("GET", f"/system/notice/events/{notice_id}", token), "notice events")
    if not events:
        raise RuntimeError(f"公告事件流为空: noticeId={notice_id}")
    step("notice_event", {"noticeId": notice_id, "eventCount": len(events), "eventType": events[0].get("eventType")})

    # 4. IM 回复草稿（委派既有 IM 服务，读历史会话）
    im = ok_data(http("POST", "/d2/im/draft-reply", token, {
        "sessionId": run + "-IM", "content": "已收到您的请假申请，审批进行中。", "requestKey": run + "-im",
    }), "d2 im draft")
    step("im_draft", {"success": im.get("success"), "projectionId": im.get("projectionId")})

    # 5. 日程 + 会议（创建 -> 发布 -> 开始 -> 完成 -> D2 归档）
    date_day = (started_at + timedelta(days=1)).strftime("%Y-%m-%d")
    start_at = f"{date_day} 10:00:00"
    end_at = f"{date_day} 11:00:00"
    cal = ok_data(http("POST", "/d2/schedule/create-schedule", token, {
        "title": f"主链路日程-{stamp}", "startAt": start_at, "endAt": end_at, "requestKey": run + "-schedule",
    }), "d2 schedule create")
    step("schedule", {"success": cal.get("success"), "projectionId": cal.get("projectionId")})

    meeting = ok_data(http("POST", "/api/meeting/save", token, {
        "title": f"主链路会议-{stamp}", "type": "PROJECT", "date": date_day, "start": "14:00", "end": "15:00",
        "host": "admin", "content": "跨模块主链路联调会议",
    }), "meeting save")
    meeting_id = meeting.get("id")
    ok_data(http("POST", f"/api/meeting/{meeting_id}/publish", token), "meeting publish")
    ok_data(http("POST", f"/api/meeting/{meeting_id}/start", token), "meeting start")
    ok_data(http("POST", f"/api/meeting/{meeting_id}/finish", token), "meeting finish")
    archived = ok_data(http("POST", "/d2/meeting/archive-meeting", token, {
        "meetingId": meeting_id, "minutes": "会议纪要已归档", "requestKey": run + "-meeting-archive",
    }), "d2 meeting archive")
    step("meeting", {"meetingId": meeting_id, "archived": archived.get("status"), "projectionId": archived.get("projectionId")})

    # 6. 协同任务 + 任务审计追踪
    task_resp = ok_data(http("POST", "/d2/collabtasklifecycle/create-task", token, {
        "title": f"主链路任务-{stamp}", "description": "跟进请假审批后的工作交接", "requestKey": run + "-task",
    }), "d2 task create")
    task_id = task_resp.get("taskId")
    if task_id is None:
        raise RuntimeError(f"任务创建未返回 taskId: {task_resp}")
    trace = ok_data(http("GET", f"/oa/task/trace/events?aggregateType=CollabTask&aggregateId={task_id}&limit=20", token),
                    "task trace")
    if not trace:
        raise RuntimeError(f"任务审计追踪为空: taskId={task_id}")
    step("collab_task_trace", {"taskId": task_id, "projectionId": task_resp.get("projectionId"),
                               "traceEvents": len(trace)})

    # 7. 知识库来源登记并引用前面链路对象
    source_id = f"{run}-KB"
    trace_ref = f"sourceId:{source_id};sourceVersion:v1;workflow:{inst_id};notice:{notice_id};task:{task_id};meeting:{meeting_id}"
    knowledge = ok_data(http("POST", "/d8/knowledge/register", token, {
        "knowledgeType": "POLICY", "sourceId": source_id, "sourceVersion": "v1", "visibility": "TENANT",
        "sourceTrace": trace_ref, "requestKey": run + "-knowledge",
    }), "d8 knowledge register")
    klist = ok_data(http("GET", "/d8/knowledge/list?knowledgeType=POLICY&keyword=" + urllib.parse.quote(run), token),
                    "d8 knowledge list")
    if not klist:
        raise RuntimeError("知识库登记后列表未查到记录")
    step("knowledge", {"knowledgeId": knowledge.get("id"), "sourceTrace": trace_ref, "listed": len(klist)})

    # 8. 运维诊断 + 审计事件 + Outbox 一致性
    diag = ok_data(http("GET", "/monitor/ops/diagnose", token), "ops diagnose")
    ops_events = ok_data(http("GET", "/monitor/ops/events", token), "ops events")
    if not ops_events:
        raise RuntimeError("运维审计事件为空")
    step("ops_audit", {"diagnoseKeys": sorted(diag.keys())[:8], "opsEventCount": len(ops_events)})

    db_checks = {}
    if os.environ.get("CHAIN_PSQL_CONTAINER") and os.environ.get("CHAIN_DB"):
        since = started_at.strftime("%Y-%m-%d %H:%M:%S")
        outbox_sql = (
            "select event_type || '|' || count(*) || '|' || "
            "coalesce(sum(case when (payload::jsonb->>'eventId') = event_id then 1 else 0 end),0) "
            "from sys_event_outbox where tenant_id='" + TENANT + "' and created_at >= '" + since + "' "
            "group by event_type order by event_type;"
        )
        raw = psql(outbox_sql)
        parsed = []
        for line in [x for x in raw.splitlines() if x.strip()]:
            parts = line.split("|")
            if len(parts) == 3:
                parsed.append({"eventType": parts[0], "rows": int(parts[1]), "eventIdMatched": int(parts[2])})
        required_events = {"D3WorkflowModelSaved", "D3WorkflowModelPublished", "D3WorkflowInstanceStarted",
                           "D3WorkflowInstanceApproved", "D2ImReplyDrafted", "D2ScheduleCreated",
                           "D2CollabTaskTransitioned", "D2MeetingArchived", "D8KnowledgeRegistered"}
        got = {x["eventType"] for x in parsed}
        missing = sorted(required_events - got)
        mismatched = [x for x in parsed if x["eventIdMatched"] != x["rows"]]
        db_checks = {
            "outbox": parsed,
            "requiredEvents": sorted(required_events),
            "missingEvents": missing,
            "eventIdMismatched": mismatched,
            "noticeEventRows": int(psql(f"select count(*) from sys_notice_event where aggregate_id={int(notice_id)}") or "0"),
            "workflowStatus": psql(f"select status from sys_d3_workflow_instance where id={int(inst_id)}"),
            "knowledgeRows": int(psql(f"select count(*) from sys_d8_knowledge_governance where source_id='{source_id}'") or "0"),
        }
        if missing:
            raise RuntimeError(f"Outbox 缺少跨模块事件: {missing}; got={sorted(got)}")
        if mismatched:
            raise RuntimeError(f"Outbox eventId 与信封不一致: {mismatched}")
        if db_checks["noticeEventRows"] < 1:
            raise RuntimeError("sys_notice_event 未落库")

    evidence = {
        "check": "CROSS-MODULE-E2E",
        "run": run,
        "baseUrl": BASE,
        "tenantId": TENANT,
        "startedAt": started_at.isoformat(timespec="seconds"),
        "finishedAt": datetime.now().isoformat(timespec="seconds"),
        "status": "passed",
        "steps": steps,
        "dbChecks": db_checks,
        "notes": "一次性克隆库执行；未写入现有业务库 postgres。",
    }
    OUT.parent.mkdir(parents=True, exist_ok=True)
    OUT.write_text(json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8")
    print(f"\nCROSS_MODULE_E2E=PASS steps={len(steps)} evidence={OUT}")
    return 0


if __name__ == "__main__":
    try:
        sys.exit(main())
    except Exception as e:
        err = {"check": "CROSS-MODULE-E2E", "status": "failed", "error": str(e),
               "finishedAt": datetime.now().isoformat(timespec="seconds")}
        OUT.parent.mkdir(parents=True, exist_ok=True)
        OUT.write_text(json.dumps(err, ensure_ascii=False, indent=2), encoding="utf-8")
        print("CROSS_MODULE_E2E=FAIL: " + str(e), file=sys.stderr)
        sys.exit(1)