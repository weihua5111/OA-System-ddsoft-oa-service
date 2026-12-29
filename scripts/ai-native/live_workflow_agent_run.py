#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""workflow-copilot Agent Runtime 真机运行层证据采集（C-01~C-12 / P2-3）。

对运行中的后端（默认隔离端口 8084；不重启/不杀进程）执行真实 HTTP + SSE + PostgreSQL 观测：
  A. 运行接口契约：入参校验（空 prompt / 非法 mode / 未登记 agent / 越权 conversationId）、
     clientRequestId 幂等、RunView 字段与状态枚举；
  B. SSE：Content-Type / 响应头 / 事件顺序与字段 / Last-Event-ID 重放 / 15s 心跳注释；
  C. Planner：真实 model 模式（已配置模型）与无匹配时的诚实降级；
  D. 写链路（workflow.instance.start，L2）：确认前零写入 → 确认 → 审批前零写入 →
     审批通过以申请人身份真实写入一次 → Outbox/审计一致 → 重放幂等；
  E. 语义分支：confirm REJECT / 审批驳回 / 等待审批时取消运行（pending 审批 CANCELLED）；
     并发 approve 仅执行一次；
  F. 单测证据：解析 surefire XML（AiRunAppServiceTest / AiRunPlannerTest /
     LoginHelperRunAsTest / ActionGatewayRunConfirmedTest）。

登录凭据只从 ddsoft-oa-web/.env.dev.local 读取并只在内存使用，绝不写入证据/日志/标准输出；
数据库密码从 application-dev.yml 内存解析，同样不落盘。

输出：
  evidence/D3-01-04/e_run.json（并镜像到 --mirror-tasks 指定的任务证据目录）
  evidence/D3-RUNTIME/raw/D3-01-04-agent-run-live.json（完整原始观测）
退出码：0 = 采集完成且全部断言通过；1 = 采集完成但存在失败断言；2 = 执行失败（登录/目标不可达）。
"""
from __future__ import annotations

import argparse
import hashlib
import http.client
import json
import re
import socket
import sys
import threading
import time
import urllib.error
import urllib.request
import xml.etree.ElementTree as ET
from datetime import datetime
from pathlib import Path
from typing import Any

import psycopg2

ROOT = Path(__file__).resolve().parents[2]
DEFAULT_ENV_FILE = r"D:\dev\ddsoft-oa-web\.env.dev.local"
DEFAULT_WEB_ENV_FILE = r"D:\dev\ddsoft-oa-web\.env"
DEFAULT_DEV_YML = str(ROOT / "flowengine-server/src/main/resources/application-dev.yml")
DEFAULT_CLIENT_ID = "e5cd7e4891bf95d1d19206ce24a7b32e"
MANIFEST_REL = "spec/agents/workflow-copilot.json"
EVAL_REL = "evidence/workflow-copilot/e_agent_eval.json"
DEFAULT_OUT = "evidence/D3-01-04/e_run.json"
DEFAULT_RAW_OUT = "evidence/D3-RUNTIME/raw/D3-01-04-agent-run-live.json"
DEFAULT_MIRROR = "D3-01-01,D3-01-02,D3-01-03,D3-01-04"
UNT_TEST_REPORTS = {
    "AiRunAppServiceTest": (
        "flowengine-workai-application/target/surefire-reports/"
        "TEST-org.flowengine.workai.application.AiRunAppServiceTest.xml"
    ),
    "AiRunPlannerTest": (
        "flowengine-workai-application/target/surefire-reports/"
        "TEST-org.flowengine.workai.application.AiRunPlannerTest.xml"
    ),
    "LoginHelperRunAsTest": (
        "flowengine-common/flowengine-common-satoken/target/surefire-reports/"
        "TEST-org.flowengine.common.satoken.utils.LoginHelperRunAsTest.xml"
    ),
    "ActionGatewayRunConfirmedTest": (
        "flowengine-modules/flowengine-system/target/surefire-reports/"
        "TEST-org.flowengine.system.service.impl.ActionGatewayRunConfirmedTest.xml"
    ),
}


def now_iso() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def sha256_file(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def parse_env_file(path: Path) -> dict[str, str]:
    env: dict[str, str] = {}
    if not path.is_file():
        return env
    for line in path.read_text(encoding="utf-8-sig", errors="replace").splitlines():
        s = line.strip()
        if not s or s.startswith("#") or "=" not in s:
            continue
        k, v = s.split("=", 1)
        v = v.strip()
        if len(v) >= 2 and v[0] == v[-1] and v[0] in ("'", '"'):
            v = v[1:-1]
        env[k.strip()] = v
    return env


class Runtime:
    def __init__(self, base_url: str, env_file: str, web_env_file: str, dev_yml: str) -> None:
        self.base_url = base_url.rstrip("/")
        parts = re.match(r"^(https?)://([^:/]+)(?::(\d+))?", self.base_url)
        if not parts:
            raise ValueError(f"非法 baseUrl: {base_url}")
        self.scheme = parts.group(1)
        self.host = parts.group(2)
        self.port = int(parts.group(3) or (443 if self.scheme == "https" else 80))
        env = parse_env_file(Path(env_file))
        web_env = parse_env_file(Path(web_env_file))
        self.tenant = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
        self.client_id = web_env.get("VITE_APP_CLIENT_ID") or DEFAULT_CLIENT_ID
        self._username = env.get("VITE_AUTO_LOGIN_USERNAME")
        self._password = env.get("VITE_AUTO_LOGIN_PASSWORD")
        yml_text = Path(dev_yml).read_text(encoding="utf-8-sig", errors="replace")
        m = re.search(r"\$\{SPRING_DATASOURCE_PASSWORD(?::([^}]*))?\}", yml_text)
        self._db_password = m.group(1) if m else ""
        self.token: str | None = None
        self.http_raw: dict[str, Any] = {}

    # ---------- HTTP ----------
    def http_json(self, method: str, path: str, body: Any = None, timeout: float = 30.0,
                  auth: bool = True, extra_headers: dict[str, str] | None = None) -> tuple[int, Any, float]:
        headers = {"Content-Type": "application/json", "Connection": "close"}
        if auth and self.token:
            headers["Authorization"] = "Bearer " + self.token
            headers["clientid"] = self.client_id
        if extra_headers:
            headers.update(extra_headers)
        data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
        req = urllib.request.Request(self.base_url + path, data=data, headers=headers, method=method)
        start = time.time()
        try:
            with urllib.request.urlopen(req, timeout=timeout) as resp:
                raw = resp.read().decode("utf-8", "replace")
                status = resp.status
        except urllib.error.HTTPError as e:
            raw = e.read().decode("utf-8", "replace")
            status = e.code
        elapsed = round((time.time() - start) * 1000.0, 1)
        try:
            payload = json.loads(raw)
        except Exception:
            payload = {"_raw": raw[:2000]}
        return status, payload, elapsed

    def login(self) -> dict[str, Any]:
        body = {
            "tenantId": self.tenant, "clientId": self.client_id, "grantType": "password",
            "username": self._username, "password": self._password,
            "browser": "Chrome", "os": "Windows",
        }
        status, payload, elapsed = self.http_json("POST", "/auth/login", body, auth=False,
                                                  extra_headers={"clientid": self.client_id})
        data = payload.get("data") if isinstance(payload, dict) else None
        token = None
        if isinstance(data, dict):
            token = data.get("access_token") or data.get("accessToken") or data.get("token")
        self.token = token
        return {
            "http": status,
            "code": payload.get("code") if isinstance(payload, dict) else None,
            "tenantId": self.tenant,
            "clientId": self.client_id,
            "tokenObtained": bool(token),
            "elapsedMs": elapsed,
        }

    # ---------- SSE ----------
    def sse_collect(self, path: str, last_event_id: Any = None, timeout: float = 20.0,
                    stop_after_comment: bool = False) -> dict[str, Any]:
        conn = http.client.HTTPConnection(self.host, self.port, timeout=timeout)
        headers = {
            "Authorization": "Bearer " + (self.token or ""), "clientid": self.client_id,
            "Accept": "text/event-stream", "Connection": "close",
        }
        if last_event_id is not None:
            headers["Last-Event-ID"] = str(last_event_id)
        conn.request("GET", path, headers=headers)
        resp = conn.getresponse()
        status = resp.status
        ctype = resp.getheader("Content-Type")
        hdrs = {
            "cacheControl": resp.getheader("Cache-Control"),
            "xAccelBuffering": resp.getheader("X-Accel-Buffering"),
            "connection": resp.getheader("Connection"),
        }
        events: list[dict[str, Any]] = []
        comments: list[dict[str, Any]] = []
        cur_id, cur_event, cur_data = None, None, []
        raw_lines = 0
        started = time.time()
        ended_by = "eof"
        if status == 200:
            try:
                while True:
                    raw = resp.readline()
                    if not raw:
                        break
                    text = raw.decode("utf-8", "replace").rstrip("\r\n")
                    raw_lines += 1
                    if text.startswith(":"):
                        comments.append({"text": text, "elapsedMs": round((time.time() - started) * 1000.0, 1)})
                        if stop_after_comment:
                            ended_by = "comment-observed"
                            break
                        continue
                    if text == "":
                        if cur_data:
                            payload = "\n".join(cur_data)
                            try:
                                obj = json.loads(payload)
                            except Exception:
                                obj = {"_raw": payload[:500]}
                            events.append({"id": cur_id, "event": cur_event, "data": obj})
                        cur_id, cur_event, cur_data = None, None, []
                        continue
                    if text.startswith("id:"):
                        cur_id = text[3:].strip()
                    elif text.startswith("event:"):
                        cur_event = text[6:].strip()
                    elif text.startswith("data:"):
                        cur_data.append(text[5:].lstrip())
                else:
                    ended_by = "eof"
            except (socket.timeout, TimeoutError, ConnectionError, OSError) as e:
                ended_by = f"closed:{type(e).__name__}"
        conn.close()
        return {
            "status": status, "contentType": ctype, "headers": hdrs, "events": events,
            "comments": comments, "rawLinesCount": raw_lines,
            "elapsedMs": round((time.time() - started) * 1000.0, 1), "endedBy": ended_by,
        }

    # ---------- run helpers ----------
    def create_run(self, body: dict[str, Any]) -> tuple[int, Any, float]:
        return self.http_json("POST", "/workai/assistant/runs", body)

    def get_run(self, run_code: str) -> dict[str, Any]:
        _, payload, _ = self.http_json("GET", f"/workai/assistant/runs/{run_code}")
        return payload.get("data") if isinstance(payload, dict) else {}

    def poll_run(self, run_code: str, statuses: set[str], timeout: float = 25.0) -> dict[str, Any]:
        deadline = time.time() + timeout
        view: dict[str, Any] = {}
        while time.time() < deadline:
            view = self.get_run(run_code)
            if isinstance(view, dict) and view.get("status") in statuses:
                return view
            time.sleep(0.2)
        return view

    def confirm(self, run_code: str, step_id: str, proposal_id: str, decision: str,
                idem_key: str, comment: str | None = None) -> tuple[int, Any, float]:
        body: dict[str, Any] = {
            "stepId": step_id, "proposalId": proposal_id, "decision": decision, "idempotencyKey": idem_key,
        }
        if comment:
            body["comment"] = comment
        return self.http_json("POST", f"/workai/assistant/runs/{run_code}/confirm", body)

    def cancel_run(self, run_code: str, reason: str) -> tuple[int, Any, float]:
        return self.http_json("POST", f"/workai/assistant/runs/{run_code}/cancel", {"reason": reason})

    def approve(self, approval_id: Any, comment: str | None = None) -> tuple[int, Any, float]:
        body = {"comment": comment} if comment else {}
        return self.http_json("POST", f"/workai/my/approvals/{approval_id}/approve", body)

    def reject(self, approval_id: Any, reason: str) -> tuple[int, Any, float]:
        return self.http_json("POST", f"/workai/my/approvals/{approval_id}/reject", {"reason": reason})

    # ---------- DB ----------
    def db(self):
        conn = psycopg2.connect(host="127.0.0.1", port=5432, user="postgres",
                                password=self._db_password, dbname="postgres")
        conn.autocommit = True
        return conn


class Collector:
    def __init__(self, rt: Runtime, proc_key: str) -> None:
        self.rt = rt
        self.proc_key = proc_key
        self.ev: dict[str, Any] = {}
        self.assertions: dict[str, bool] = {}

    # ---------- DB helpers ----------
    def q(self, sql: str, params: tuple[Any, ...] = ()) -> list[dict[str, Any]]:
        cur = self.conn.cursor()
        cur.execute(sql, params)
        cols = [d[0] for d in cur.description] if cur.description else []
        rows = [dict(zip(cols, r)) for r in cur.fetchall()] if cur.description else []
        cur.close()
        return rows

    def scalar(self, sql: str, params: tuple[Any, ...] = ()) -> Any:
        rows = self.q(sql, params)
        if not rows:
            return None
        return list(rows[0].values())[0]

    def inst_count(self) -> int:
        return int(self.scalar("select count(*) from fe_wf_inst_info where proc_key = %s", (self.proc_key,)))

    def approval_row(self, approval_id: Any) -> dict[str, Any]:
        rows = self.q(
            "select id::text as id, run_code, step_id, proposal_id, idempotency_key, tool_code, status, risk, "
            "required_approvals, review_round, approver_ids, approver_id, user_id, confirmed_by, "
            "confirmed_at::text as confirmed_at, expire_time::text as expire_time, "
            "result_text, result_action_trace_id, reject_reason, error_message "
            "from fe_ai_approval where id = %s",
            (int(approval_id),),
        )
        return rows[0] if rows else {}

    def run_row(self, run_code: str) -> dict[str, Any]:
        rows = self.q(
            "select run_code, status, error_code, next_seq, meta_json from fe_ai_run where run_code = %s",
            (run_code,),
        )
        if not rows:
            return {}
        row = rows[0]
        try:
            row["meta"] = json.loads(row.get("meta_json") or "{}")
        except Exception:
            row["meta"] = {}
        row.pop("meta_json", None)
        return row

    def outbox_rows(self, correlation_id: str) -> list[dict[str, Any]]:
        return self.q(
            "select event_type, aggregate_type, aggregate_id, correlation_id from sys_event_outbox "
            "where correlation_id = %s",
            (correlation_id,),
        )

    def outbox_like(self, pattern: str) -> int:
        return int(self.scalar("select count(*) from sys_event_outbox where correlation_id like %s", (pattern,)))

    def db_now(self):
        return self.scalar("select now()")

    def audit_rows_since(self, since, tool_code: str) -> list[dict[str, Any]]:
        # 注意：fe_ai_audit_log 的 id 混用不同位数的生成器，不能按 id 大小判断先后；按 create_time 窗口取。
        return self.q(
            "select id::text as id, tool_code, success, duration_ms from fe_ai_audit_log "
            "where tool_code = %s and create_time >= %s order by create_time", (tool_code, since),
        )

    def events_from_sse(self, sse: dict[str, Any]) -> list[dict[str, Any]]:
        return [e.get("data") or {} for e in sse.get("events") or []]

    def wait_confirmable(self, run_code: str, status: str) -> dict[str, Any]:
        return self.rt.poll_run(run_code, {status, "failed", "completed", "cancelled"}, 25.0)

    def write_prompt(self, title: str) -> str:
        return f"发起流程 标题：{title} procKey：{self.proc_key}"

    # ---------- scenarios ----------
    def collect(self) -> None:
        rt = self.rt
        self.conn = rt.db()
        ts = time.strftime("%H%M%S")
        live: dict[str, Any] = {"auth": self.ev.get("auth")}
        self.ev["live"] = live

        # ---- 1) 输入校验与创建契约 ----
        contract: dict[str, Any] = {}
        live["contract"] = contract
        st, pl, _ = rt.create_run({})
        contract["emptyPrompt"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg")}
        st, pl, _ = rt.create_run({"prompt": "查看我的待办", "mode": "invalid-mode"})
        contract["invalidMode"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg")}
        st, pl, _ = rt.create_run({"prompt": "查看我的待办", "agent": "not-registered-agent"})
        contract["unknownAgent"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg")}
        st, pl, _ = rt.create_run({"prompt": "查看我的待办", "conversationId": 999999999999})
        contract["forbiddenConversation"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg")}

        # ---- 2) 读链路（auto 确定性规划） ----
        read_body = {
            "prompt": "查看我的待办 3 条", "mode": "auto", "client": "workflow-web-4.0",
            "clientRequestId": f"erun-read-{ts}",
        }
        st, pl, el = rt.create_run(read_body)
        rdata = pl.get("data") or {}
        read_code = rdata.get("runId")
        contract["create"] = {"http": st, "code": pl.get("code"), "data": rdata, "elapsedMs": el}
        st2, pl2, _ = rt.create_run(read_body)
        contract["createReplay"] = {
            "http": st2, "code": pl2.get("code"), "runId": (pl2.get("data") or {}).get("runId"),
            "sameRunId": (pl2.get("data") or {}).get("runId") == read_code,
        }
        read_view = rt.poll_run(read_code, {"completed", "failed", "cancelled"}, 25.0)
        contract["view"] = read_view
        read_sse = rt.sse_collect(f"/workai/assistant/runs/{read_code}/events", None, 20.0)
        replay_sse = rt.sse_collect(f"/workai/assistant/runs/{read_code}/events", 1, 20.0)
        live["read"] = {"runId": read_code, "view": read_view, "sse": read_sse, "sseReplayAfter1": replay_sse}

        # ---- 3) model 模式（真实模型）与诚实无匹配 ----
        st, pl, _ = rt.create_run({
            "prompt": "查看我的待办", "mode": "model", "client": "workflow-web-4.0",
            "clientRequestId": f"erun-model-{ts}",
        })
        model_code = (pl.get("data") or {}).get("runId")
        model_view = rt.poll_run(model_code, {"completed", "failed", "cancelled"}, 40.0)
        model_sse = rt.sse_collect(f"/workai/assistant/runs/{model_code}/events", None, 20.0)
        live["model"] = {
            "create": {"http": st, "code": pl.get("code"), "runId": model_code},
            "view": model_view,
            "sse": {"status": model_sse["status"], "contentType": model_sse["contentType"],
                    "ids": [e.get("id") for e in model_sse["events"]],
                    "types": [(e.get("data") or {}).get("type") for e in model_sse["events"]],
                    "plan": next(((e.get("data") or {}).get("plan") for e in model_sse["events"]
                                  if (e.get("data") or {}).get("type") == "plan.created"), None)},
        }
        st, pl, _ = rt.create_run({
            "prompt": "今天天气怎么样请随便聊聊", "mode": "auto", "client": "workflow-web-4.0",
            "clientRequestId": f"erun-nomatch-{ts}",
        })
        nm_code = (pl.get("data") or {}).get("runId")
        nm_view = rt.poll_run(nm_code, {"completed", "failed", "cancelled"}, 20.0)
        nm_sse = rt.sse_collect(f"/workai/assistant/runs/{nm_code}/events", None, 20.0)
        live["noMatch"] = {"create": {"http": st, "code": pl.get("code"), "runId": nm_code},
                           "view": nm_view,
                           "sseTypes": [(e.get("data") or {}).get("type") for e in nm_sse["events"]]}
        # L3 人工动作（denied）：提示审批通过待办，确定性规划器不得命中 agent_allowed=false 的动作
        st, pl, _ = rt.create_run({
            "prompt": "审批任务转办给张三", "mode": "auto", "client": "workflow-web-4.0",
            "clientRequestId": f"erun-denied-{ts}",
        })
        den_code = (pl.get("data") or {}).get("runId")
        den_view = rt.poll_run(den_code, {"completed", "failed", "cancelled"}, 20.0)
        den_sse = rt.sse_collect(f"/workai/assistant/runs/{den_code}/events", None, 20.0)
        live["deniedPrompt"] = {
            "create": {"http": st, "code": pl.get("code"), "runId": den_code},
            "view": den_view,
            "sseTypes": [(e.get("data") or {}).get("type") for e in den_sse["events"]],
            "eventTypesCount": len(den_sse["events"]),
        }

        # ---- 4) 写链路：确认前零写入 → 确认 → 审批前零写入 → 审批通过执行一次 ----
        write: dict[str, Any] = {}
        live["write"] = write
        title = f"AI运行验证-{ts}"
        write["procKey"] = self.proc_key
        write["title"] = title
        before = self.inst_count()
        st, pl, _ = rt.create_run({"prompt": self.write_prompt(title), "mode": "auto",
                                   "client": "workflow-web-4.0",
                                   "clientRequestId": f"erun-write-{ts}"})
        wcode = (pl.get("data") or {}).get("runId")
        write["create"] = {"http": st, "code": pl.get("code"), "runId": wcode}
        wview = self.wait_confirmable(wcode, "awaiting_confirm") or {}
        write["awaitingConfirm"] = wview
        write["countBefore"] = before
        write["countAtAwaitingConfirm"] = self.inst_count()

        # SSE 心跳：awaiting_confirm 非终态，连接保持 ≥15s 应收到 ": ping" 注释
        hb_sse = rt.sse_collect(f"/workai/assistant/runs/{wcode}/events", None, 18.0, stop_after_comment=True)
        write["heartbeat"] = {
            "status": hb_sse["status"], "contentType": hb_sse["contentType"],
            "comments": hb_sse["comments"], "endedBy": hb_sse["endedBy"],
            "eventsReplayed": [(e.get("data") or {}).get("type") for e in hb_sse["events"]],
        }

        approval_id = None
        confirm_body_used: dict[str, Any] = {}
        if isinstance(wview, dict) and wview.get("status") == "awaiting_confirm":
            pp = wview.get("pendingProposal") or {}
            step_id, prop_id = pp.get("stepId"), pp.get("id")
            confirm_key = f"confirm:{wcode}:{step_id}"
            confirm_body_used = {"stepId": step_id, "proposalId": prop_id, "idempotencyKey": confirm_key}
            st, pl, _ = rt.confirm(wcode, step_id, prop_id, "CONFIRM", confirm_key, "e_run confirm")
            cdata = pl.get("data") or {}
            for a in cdata.get("approvals") or []:
                approval_id = a.get("approvalId") or a.get("id")
            write["confirm"] = {"http": st, "code": pl.get("code"), "status": cdata.get("status"),
                                "pendingProposal": cdata.get("pendingProposal"),
                                "approvals": cdata.get("approvals")}
            write["countAtAwaitingApproval"] = self.inst_count()
            write["approvalAtAwaiting"] = self.approval_row(approval_id) if approval_id else {}
            trace_key = pp.get("idempotencyKey")
            write["approvalId"] = approval_id
            write["traceKey"] = trace_key
            write["outboxBeforeApprove"] = self.outbox_rows(trace_key) if trace_key else []
            # confirm 重放（同 key）
            st, pl, _ = rt.confirm(wcode, step_id, prop_id, "CONFIRM", confirm_key, "e_run confirm")
            cdata2 = pl.get("data") or {}
            repl_ids = [a.get("approvalId") or a.get("id") for a in cdata2.get("approvals") or []]
            write["confirmReplay"] = {"http": st, "code": pl.get("code"), "status": cdata2.get("status"),
                                      "approvalCount": len(repl_ids), "sameApprovalId": repl_ids == [approval_id]}

        if approval_id:
            audit_since = self.db_now()
            st, pl, _ = rt.approve(approval_id, "e_run approve")
            write["approve"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg"),
                                "status": (pl.get("data") or {}).get("status")}
            fview = rt.poll_run(wcode, {"completed", "failed", "cancelled"}, 25.0)
            write["finalView"] = fview
            write["countAfterApprove"] = self.inst_count()
            write["auditRowsOnApprove"] = self.audit_rows_since(audit_since, "workflow.instance.start")
            inst_id = None
            for a in fview.get("approvals") or []:
                if a.get("resultText"):
                    try:
                        inst_id = (json.loads(a["resultText"]) or {}).get("instId")
                    except Exception:
                        inst_id = None
                    break
            write["instId"] = inst_id
            write["instRows"] = self.q(
                "select inst_id, name, proc_key, status, starter from fe_wf_inst_info where inst_id = %s",
                (inst_id,),
            ) if inst_id else []
            write["approvalAfter"] = self.approval_row(approval_id)
            write["runRow"] = self.run_row(wcode)
            write["outboxRows"] = self.outbox_rows(write.get("traceKey") or "")
            write["sse"] = rt.sse_collect(f"/workai/assistant/runs/{wcode}/events", None, 20.0)
            # approve 重放：不应再执行
            st, pl, _ = rt.approve(approval_id, "e_run approve replay")
            write["approveReplay"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg"),
                                      "status": (pl.get("data") or {}).get("status")}
            write["countAfterApproveReplay"] = self.inst_count()
            write["sameInstAfterReplay"] = len(self.q(
                "select 1 from fe_wf_inst_info where inst_id = %s", (inst_id,))) if inst_id else 0
            write["outboxAfterReplay"] = len(self.outbox_rows(write.get("traceKey") or ""))

        # ---- 5) confirm REJECT ----
        rej: dict[str, Any] = {}
        live["reject"] = rej
        c_before = self.inst_count()
        t_rej = f"AI运行拒绝-{ts}"
        st, pl, _ = rt.create_run({"prompt": self.write_prompt(t_rej), "mode": "auto",
                                   "client": "workflow-web-4.0",
                                   "clientRequestId": f"erun-rej-{ts}"})
        rcode = (pl.get("data") or {}).get("runId")
        rv = self.wait_confirmable(rcode, "awaiting_confirm") or {}
        rej["awaiting"] = {"status": rv.get("status"), "runId": rcode}
        if rv.get("status") == "awaiting_confirm":
            pp = rv.get("pendingProposal") or {}
            st, pl, _ = rt.confirm(rcode, pp.get("stepId"), pp.get("id"), "REJECT",
                                   f"confirm:{rcode}:{pp.get('stepId')}", "e_run reject")
            d = pl.get("data") or {}
            rsse = rt.sse_collect(f"/workai/assistant/runs/{rcode}/events", None, 20.0)
            rej["confirm"] = {"http": st, "code": pl.get("code"), "status": d.get("status"),
                              "summary": d.get("summary"),
                              "approvalCount": len(d.get("approvals") or []),
                              "pendingProposal": d.get("pendingProposal")}
            rej["dbDelta"] = self.inst_count() - c_before
            rej["runApprovalRows"] = int(self.scalar(
                "select count(*) from fe_ai_approval where run_code = %s", (rcode,)))
            rej["outboxForRun"] = self.outbox_like(f"%{rcode}%")
            rej["sseTypes"] = [(e.get("data") or {}).get("type") for e in rsse["events"]]
            rej["terminalEvent"] = (rsse["events"][-1].get("data") if rsse["events"] else {})

        # ---- 6) 审批驳回 ----
        arej: dict[str, Any] = {}
        live["approvalReject"] = arej
        c_before = self.inst_count()
        t_arej = f"AI运行审批驳回-{ts}"
        st, pl, _ = rt.create_run({"prompt": self.write_prompt(t_arej), "mode": "auto",
                                   "client": "workflow-web-4.0",
                                   "clientRequestId": f"erun-arej-{ts}"})
        acode = (pl.get("data") or {}).get("runId")
        av = self.wait_confirmable(acode, "awaiting_confirm") or {}
        if av.get("status") == "awaiting_confirm":
            pp = av.get("pendingProposal") or {}
            st, pl, _ = rt.confirm(acode, pp.get("stepId"), pp.get("id"), "CONFIRM",
                                   f"confirm:{acode}:{pp.get('stepId')}", "e_run arej confirm")
            d = pl.get("data") or {}
            aid = None
            for a in d.get("approvals") or []:
                aid = a.get("approvalId") or a.get("id")
            arej["confirm"] = {"http": st, "code": pl.get("code"), "status": d.get("status"), "approvalId": aid}
            if aid:
                st, pl, _ = rt.reject(aid, "e_run approval reject")
                arej["reject"] = {"http": st, "code": pl.get("code"), "msg": pl.get("msg"),
                                  "status": (pl.get("data") or {}).get("status")}
                fv = rt.poll_run(acode, {"completed", "failed", "cancelled"}, 20.0)
                as_sse = rt.sse_collect(f"/workai/assistant/runs/{acode}/events", None, 20.0)
                arej["finalView"] = {"status": fv.get("status"), "summary": fv.get("summary")}
                arej["dbDelta"] = self.inst_count() - c_before
                arej["approvalAfter"] = self.approval_row(aid)
                arej["outboxForRun"] = self.outbox_like(f"%{acode}%")
                arej["sseTypes"] = [(e.get("data") or {}).get("type") for e in as_sse["events"]]
                arej["terminalEvent"] = (as_sse["events"][-1].get("data") if as_sse["events"] else {})

        # ---- 7) 等待审批时取消运行（pending 审批 CANCELLED） ----
        can: dict[str, Any] = {}
        live["cancelDuringApproval"] = can
        c_before = self.inst_count()
        t_can = f"AI运行取消-{ts}"
        st, pl, _ = rt.create_run({"prompt": self.write_prompt(t_can), "mode": "auto",
                                   "client": "workflow-web-4.0",
                                   "clientRequestId": f"erun-cancel-{ts}"})
        ccode = (pl.get("data") or {}).get("runId")
        cv = self.wait_confirmable(ccode, "awaiting_confirm") or {}
        if cv.get("status") == "awaiting_confirm":
            pp = cv.get("pendingProposal") or {}
            st, pl, _ = rt.confirm(ccode, pp.get("stepId"), pp.get("id"), "CONFIRM",
                                   f"confirm:{ccode}:{pp.get('stepId')}", "e_run cancel confirm")
            d = pl.get("data") or {}
            aid = None
            for a in d.get("approvals") or []:
                aid = a.get("approvalId") or a.get("id")
            can["confirm"] = {"status": d.get("status"), "approvalId": aid}
            st, pl, _ = rt.cancel_run(ccode, "e_run cancel")
            d = pl.get("data") or {}
            can["cancel"] = {"http": st, "code": pl.get("code"), "status": d.get("status"),
                             "summary": d.get("summary"), "pendingProposal": d.get("pendingProposal")}
            can["approvalAfter"] = self.approval_row(aid) if aid else {}
            can["dbDelta"] = self.inst_count() - c_before
            can["outboxForRun"] = self.outbox_like(f"%{ccode}%")
            cs_sse = rt.sse_collect(f"/workai/assistant/runs/{ccode}/events", None, 20.0)
            can["sseTypes"] = [(e.get("data") or {}).get("type") for e in cs_sse["events"]]
            can["terminalEvent"] = (cs_sse["events"][-1].get("data") if cs_sse["events"] else {})
            st, pl, _ = rt.cancel_run(ccode, "e_run cancel replay")
            d2 = pl.get("data") or {}
            can["cancelReplay"] = {"http": st, "code": pl.get("code"), "status": d2.get("status")}

        # ---- 8) 并发 approve 仅执行一次 ----
        conc: dict[str, Any] = {}
        live["concurrentApprove"] = conc
        c_before = self.inst_count()
        t_conc = f"AI运行并发审批-{ts}"
        st, pl, _ = rt.create_run({"prompt": self.write_prompt(t_conc), "mode": "auto",
                                   "client": "workflow-web-4.0",
                                   "clientRequestId": f"erun-conc-{ts}"})
        xcode = (pl.get("data") or {}).get("runId")
        xv = self.wait_confirmable(xcode, "awaiting_confirm") or {}
        if xv.get("status") == "awaiting_confirm":
            pp = xv.get("pendingProposal") or {}
            st, pl, _ = rt.confirm(xcode, pp.get("stepId"), pp.get("id"), "CONFIRM",
                                   f"confirm:{xcode}:{pp.get('stepId')}", "e_run conc confirm")
            d = pl.get("data") or {}
            aid = None
            for a in d.get("approvals") or []:
                aid = a.get("approvalId") or a.get("id")
            conc["confirm"] = {"status": d.get("status"), "approvalId": aid}
            if aid:
                results: list[dict[str, Any]] = []
                barrier = threading.Barrier(2)

                def worker(n: int) -> None:
                    try:
                        barrier.wait(timeout=5)
                    except Exception:
                        pass
                    s, p, e = rt.approve(aid, f"e_run concurrent approve {n}")
                    results.append({"n": n, "http": s, "code": p.get("code"), "msg": p.get("msg"),
                                    "status": (p.get("data") or {}).get("status")})

                threads = [threading.Thread(target=worker, args=(i,)) for i in range(2)]
                for t in threads:
                    t.start()
                for t in threads:
                    t.join(timeout=30)
                conc["responses"] = sorted(results, key=lambda r: r["n"])
                fv = rt.poll_run(xcode, {"completed", "failed", "cancelled"}, 25.0)
                conc["finalView"] = {"status": fv.get("status"), "summary": fv.get("summary")}
                conc["dbDelta"] = self.inst_count() - c_before
                conc["approvalAfter"] = self.approval_row(aid)
                rsse = rt.sse_collect(f"/workai/assistant/runs/{xcode}/events", None, 20.0)
                conc["sseTypes"] = [(e.get("data") or {}).get("type") for e in rsse["events"]]
                trace = next(((a.get("resultActionTraceId") for a in fv.get("approvals") or [])), None)
                conc["outboxRows"] = self.outbox_rows(trace) if trace else []

        # ---- 9) 传统接口不受影响（仅测通） ----
        st, pl, el = rt.http_json("GET", "/process/tasks?pageNum=1&pageSize=1")
        live["classicCompat"] = {"path": "/process/tasks?pageNum=1&pageSize=1", "http": st,
                                 "code": pl.get("code") if isinstance(pl, dict) else None, "elapsedMs": el}

        # ---- 10) 单测 surefire 证据 ----
        self.ev["unit"] = self.collect_unit()

        # ---- 11) eval 证据引用 ----
        eval_path = ROOT / EVAL_REL
        eval_data = json.loads(eval_path.read_text(encoding="utf-8-sig")) if eval_path.is_file() else {}
        self.ev["eval"] = {
            "path": EVAL_REL,
            "exists": eval_path.is_file(),
            "status": eval_data.get("status"),
            "cases": eval_data.get("cases"),
            "passed": eval_data.get("passed"),
            "failed": eval_data.get("failed"),
            "passRate": eval_data.get("passRate"),
            "agentSha256": (eval_data.get("agent") or {}).get("sha256"),
            "suiteSha256": (eval_data.get("suite") or {}).get("sha256"),
        }

        manifest_path = ROOT / MANIFEST_REL
        self.ev["agent"] = {
            "code": "workflow-copilot",
            "manifest": MANIFEST_REL,
            "sha256": sha256_file(manifest_path) if manifest_path.is_file() else None,
        }
        self.evaluate_assertions()
        self.conn.close()

    def collect_unit(self) -> dict[str, Any]:
        suites: dict[str, Any] = {}
        for name, rel in UNT_TEST_REPORTS.items():
            path = ROOT / rel
            entry: dict[str, Any] = {"report": rel, "exists": path.is_file()}
            if path.is_file():
                try:
                    tree = ET.parse(path)
                    root = tree.getroot()
                    cases = [tc.get("name") for tc in root.iter("testcase")]
                    failures = sum(1 for tc in root.iter("testcase") if tc.find("failure") is not None)
                    errors = sum(1 for tc in root.iter("testcase") if tc.find("error") is not None)
                    skipped = sum(1 for tc in root.iter("testcase") if tc.find("skipped") is not None)
                    entry.update({
                        "class": root.get("name"),
                        "tests": int(root.get("tests") or 0),
                        "failures": int(root.get("failures") or failures),
                        "errors": int(root.get("errors") or errors),
                        "skipped": int(root.get("skipped") or skipped),
                        "cases": cases,
                        "timestamp": root.get("timestamp"),
                        "mtime": datetime.fromtimestamp(path.stat().st_mtime).astimezone().isoformat(timespec="seconds"),
                    })
                except Exception as e:
                    entry["parseError"] = str(e)
            suites[name] = entry
        return {"suites": suites}

    # ---------- assertions（由 backend_acceptance 独立复算；此处用于 status） ----------
    def evaluate_assertions(self) -> None:
        live = self.ev["live"]
        read = live.get("read") or {}
        contract = live.get("contract") or {}
        write = live.get("write") or {}
        rej = live.get("reject") or {}
        arej = live.get("approvalReject") or {}
        can = live.get("cancelDuringApproval") or {}
        conc = live.get("concurrentApprove") or {}
        model = live.get("model") or {}
        nm = live.get("noMatch") or {}
        unit = (self.ev.get("unit") or {}).get("suites") or {}
        evl = self.ev.get("eval") or {}

        def suite_ok(name: str, needed: list[str] | None = None) -> bool:
            s = unit.get(name) or {}
            ok = s.get("exists") and s.get("tests", 0) > 0 and s.get("failures") == 0 \
                and s.get("errors") == 0 and s.get("skipped") == 0
            if ok and needed:
                ok = all(c in (s.get("cases") or []) for c in needed)
            return bool(ok)

        a = self.assertions
        # C-01
        a["C01.validation"] = (
            (contract.get("emptyPrompt") or {}).get("code") == 422
            and "AI_RUN_INPUT_INVALID" in str((contract.get("emptyPrompt") or {}).get("msg") or "")
            and (contract.get("invalidMode") or {}).get("code") == 422
            and (contract.get("unknownAgent") or {}).get("code") == 422
            and (contract.get("forbiddenConversation") or {}).get("code") == 403
            and "AI_RUN_FORBIDDEN" in str((contract.get("forbiddenConversation") or {}).get("msg") or "")
        )
        cd = ((contract.get("create") or {}).get("data") or {})
        a["C01.createView"] = (
            (contract.get("create") or {}).get("http") == 200
            and (contract.get("create") or {}).get("code") == 200
            and cd.get("status") in ("idle", "planning", "calling", "streaming", "awaiting_confirm",
                                     "awaiting_approval", "executing", "completed", "failed", "cancelled")
            and bool(cd.get("runId")) and str(cd.get("eventsUrl") or "").endswith("/events")
            and bool(cd.get("createdAt")) and cd.get("demo") is False
        )
        a["C01.replaySameRun"] = (contract.get("createReplay") or {}).get("sameRunId") is True
        rv = contract.get("view") or {}
        meta = rv.get("meta") or {}
        a["C01.runViewFields"] = (
            all(k in rv for k in ("runId", "conversationId", "agent", "status", "prompt", "plan", "summary",
                                  "error", "pendingProposal", "approvals", "meta", "createdAt", "updatedAt"))
            and all(k in meta for k in ("mode", "planner", "provider", "model", "promptVersion", "startedAt",
                                        "completedAt", "elapsedMs", "stepCount", "repairedPlan"))
        )
        # C-02
        rs = read.get("sse") or {}
        rtypes = [(e.get("data") or {}).get("type") for e in rs.get("events") or []]
        rids = [int(e.get("id")) for e in rs.get("events") or [] if str(e.get("id") or "").isdigit()]
        a["C02.contentType"] = str(rs.get("contentType") or "").lower().startswith("text/event-stream") \
            and (rs.get("headers") or {}).get("cacheControl") == "no-cache" \
            and (rs.get("headers") or {}).get("xAccelBuffering") == "no"
        a["C02.seqMonotonic"] = bool(rids) and rids == list(range(rids[0], rids[0] + len(rids)))
        a["C02.eventFields"] = bool(rs.get("events")) and all(
            isinstance(e.get("data"), dict) and e["data"].get("type") and e["data"].get("runId") == read.get("runId")
            and bool(e["data"].get("at")) for e in rs.get("events") or [])
        a["C02.readOrder"] = (
            rtypes[:4] == ["run.started", "plan.created", "tool.started", "tool.completed"]
            and rtypes[-1] == "run.completed" and len(rtypes) >= 6
            and all(t == "block.upsert" for t in rtypes[4:-1])
            and rtypes.count("run.completed") == 1
        )
        rp = read.get("sseReplayAfter1") or {}
        full_ids = [e.get("id") for e in rs.get("events") or []]
        rp_ids = [e.get("id") for e in rp.get("events") or []]
        a["C02.lastEventIdReplay"] = rp.get("status") == 200 and rp_ids == full_ids[1:] and len(rp_ids) > 0
        wss = write.get("sse") or {}
        wev = [(e.get("data") or {}) for e in wss.get("events") or []]
        wtypes = [d.get("type") for d in wev]
        tool_completed = [d for d in wev if d.get("type") == "tool.completed"]
        first_tc = (tool_completed[0].get("result") if len(tool_completed) >= 2 else {}) or {}
        second_tc = (tool_completed[1].get("result") if len(tool_completed) >= 2 else {}) or {}
        approval_req = [d for d in wev if d.get("type") == "approval.required"]
        a["C02.writeToolCompletedContract"] = (
            len(tool_completed) == 2
            and isinstance(first_tc.get("actionProposal"), dict) and first_tc.get("dataReady") is False
            and first_tc.get("data") is None and bool(str(first_tc.get("notice") or "").strip())
            and second_tc.get("actionProposal") is None and second_tc.get("dataReady") is True
            and second_tc.get("data") is not None and bool(str(second_tc.get("traceId") or "").strip())
        )
        req_fields = ("id", "capabilityId", "actionLabel", "params", "paramsPreview", "riskLevel",
                      "approvalRoute", "idempotencyKey", "sourceRefs", "state")
        a["C02.approvalRequiredContract"] = (
            len(approval_req) == 2
            and all(all(k in (d.get("proposal") or {}) for k in req_fields) for d in approval_req)
            and (approval_req[0].get("proposal") or {}).get("state") == "pending_confirmation"
            and (approval_req[1].get("proposal") or {}).get("state") == "pending_approval"
            and bool((approval_req[1].get("proposal") or {}).get("approvalId"))
        )
        write_order_ok = (
            wtypes[:4] == ["run.started", "plan.created", "tool.started", "tool.completed"]
            and wtypes[-1] == "run.completed" and wtypes.count("run.completed") == 1
            and wtypes.count("tool.completed") == 2 and wtypes.count("approval.required") == 2
        )
        if write_order_ok:
            first_tc_idx = wtypes.index("tool.completed")
            second_tc_idx = wtypes.index("tool.completed", first_tc_idx + 1)
            first_req_idx = wtypes.index("approval.required")
            second_req_idx = wtypes.index("approval.required", first_req_idx + 1)
            write_order_ok = (
                first_req_idx > first_tc_idx and second_req_idx > first_req_idx
                and second_tc_idx > second_req_idx
                and wtypes.index("run.completed") > second_tc_idx
            )
        a["C02.writeOrder"] = write_order_ok
        hb = write.get("heartbeat") or {}
        a["C02.heartbeat"] = (
            hb.get("status") == 200 and str(hb.get("contentType") or "").lower().startswith("text/event-stream")
            and any(c.get("text", "").startswith(":") for c in hb.get("comments") or [])
            and float((hb.get("comments") or [{}])[0].get("elapsedMs") or 0) >= 14000.0
            and bool(hb.get("eventsReplayed"))
        )
        # C-03
        mv = model.get("view") or {}
        mmeta = mv.get("meta") or {}
        mplan = mv.get("plan") or []
        a["C03.modelPlanValid"] = (
            mv.get("status") == "completed" and mmeta.get("mode") == "model"
            and mmeta.get("planner") == "llm-plan-v1" and bool(mmeta.get("provider")) and bool(mmeta.get("model"))
            and str(mmeta.get("promptVersion") or "").strip() != "" and bool(mplan)
            and all(all(k in step for k in ("stepId", "capabilityId", "args", "reason")) for step in mplan)
        )
        cast = str(mmeta.get("repairedPlan")).lower() == "true" or mmeta.get("repairedPlan") is True
        a["C03.repairedPlanField"] = "repairedPlan" in mmeta and cast in (True, False)
        a["C03.plannerUnitTests"] = suite_ok("AiRunPlannerTest", [
            "modelModeFailsFastWhenNoModelConfigured", "modelTimeoutMapsToAiModelTimeout",
            "modelInvalidPlanIsRepairedOnce", "modelInvalidPlanTwiceFailsWithAiPlanInvalid",
            "modelPlanOutsideAllowListRejectedWithoutRetry", "modelTokenBudgetExceeded",
            "deterministicPlannerMatchesKeywordsAndExtractsArgs",
        ])
        a["C03.noMatchHonest"] = (
            (nm.get("view") or {}).get("status") == "completed"
            and not (nm.get("view") or {}).get("plan")
            and "tool.started" not in (nm.get("sseTypes") or [])
        )
        # C-04
        manifest = json.loads((ROOT / MANIFEST_REL).read_text(encoding="utf-8-sig"))
        allowed = manifest.get("allowed_actions") or []
        denied = manifest.get("denied_actions") or []
        a["C04.manifestAllowList"] = (
            len(allowed) > 0 and not (set(allowed) & set(denied))
            and all(str(x).startswith(("workflow.", "d3010")) for x in allowed + denied)
            and manifest.get("max_risk") in ("L0", "L1", "L2", "L3")
        )
        budget = manifest.get("budget") or {}
        a["C04.budgetFields"] = all(k in budget for k in
                                    ("max_steps", "max_tokens_per_task", "max_cost_cny_per_day", "max_duration_seconds"))
        a["C04.unitPolicyTests"] = suite_ok("AiRunPlannerTest", [
            "modelPlanOutsideAllowListRejectedWithoutRetry", "modelTokenBudgetExceeded",
            "allowListExcludesDeniedAndL4",
        ])
        dp = live.get("deniedPrompt") or {}
        dp_events = json.dumps(dp, ensure_ascii=False)
        a["C04.deniedActionNotInvoked"] = (
            (dp.get("view") or {}).get("status") == "completed"
            and not (dp.get("view") or {}).get("plan")
            and "tool.started" not in (dp.get("sseTypes") or [])
            and "workflow.task.approve" not in json.dumps((dp.get("view") or {}).get("plan") or [])
            and "workflow.task.approve\":" not in dp_events
            and "idempotencyKey\":\"workflow.task.approve" not in dp_events
        )
        # C-05
        wc = (write.get("confirm") or {})
        a["C05.confirmNoWriteBefore"] = (
            write.get("countBefore") == write.get("countAtAwaitingConfirm")
            and (write.get("awaitingConfirm") or {}).get("status") == "awaiting_confirm"
        )
        rej_c = rej.get("confirm") or {}
        rej_term = rej.get("terminalEvent") or {}
        a["C05.rejectZeroWrite"] = (
            rej_c.get("status") == "completed" and rej.get("dbDelta") == 0
            and rej_c.get("approvalCount") == 0 and rej.get("runApprovalRows") == 0
            and rej.get("outboxForRun") == 0 and rej_term.get("type") == "run.completed"
            and rej_term.get("outcome") == "REJECTED"
        )
        a["C05.unitConfirmRejectTest"] = suite_ok("AiRunAppServiceTest", [
            "confirmRejectDecisionCreatesNoApprovalAndWritesNothing", "engineWritePlanStopsAtAwaitingConfirmWithZeroWrites",
        ])
        # C-06
        aa = write.get("approvalAtAwaiting") or {}
        pp_after = (write.get("confirm") or {}).get("pendingProposal") or {}
        a["C06.approvalPendingNoWrite"] = (
            wc.get("status") == "awaiting_approval"
            and write.get("countAtAwaitingApproval") == write.get("countBefore")
            and aa.get("status") == "PENDING" and aa.get("confirmed_by") is not None
            and aa.get("confirmed_at") is not None
            and len(write.get("approvals") or (wc.get("approvals") or [])) == 1
            and pp_after.get("state") == "pending_approval" and bool(pp_after.get("approvalId"))
            and str(pp_after.get("approvalId")) == str(aa.get("id"))
        )
        # C-07
        wview = write.get("finalView") or {}
        wa = write.get("approvalAfter") or {}
        wr = write.get("runRow") or {}
        inst_rows = write.get("instRows") or []
        outbox = write.get("outboxRows") or []
        a["C07.executedOnce"] = (
            (write.get("approve") or {}).get("http") == 200
            and wview.get("status") == "completed" and wview.get("error") is None
            and wa.get("status") == "EXECUTED"
            and write.get("countAfterApprove") == (write.get("countBefore") or 0) + 1
            and len(inst_rows) == 1
        )
        a["C07.identityApplicant"] = (
            wa.get("user_id") is not None and str(wa.get("user_id")) == str(wa.get("confirmed_by"))
            and len(inst_rows) == 1 and str(inst_rows[0].get("starter")) == str(wa.get("user_id"))
            and wa.get("approver_id") is not None
        )
        a["C07.outboxAuditConsistent"] = (
            len(outbox) == 1 and outbox[0].get("event_type") == "D3WorkflowInstanceStarted"
            and outbox[0].get("aggregate_id") == write.get("instId")
            and outbox[0].get("correlation_id") == write.get("traceKey")
            and str(wa.get("result_action_trace_id")) == str(write.get("traceKey"))
            and len(write.get("auditRowsOnApprove") or []) == 1
            and str((write.get("auditRowsOnApprove") or [{}])[0].get("success")) in ("1", "True", "true")
            and len(write.get("outboxBeforeApprove") or []) == 0
            and write.get("outboxAfterReplay") == 1
            and wr.get("status") == "completed" and wr.get("error_code") is None
        )
        a["C07.unitApplicantIdentity"] = suite_ok("AiRunAppServiceTest", [
            "l2WriteStopsForConfirmationThenSelfApprovalExecutesOnceAsApplicant",
        ]) and suite_ok("LoginHelperRunAsTest", None) and suite_ok("ActionGatewayRunConfirmedTest", None)
        # C-08
        a["C08.unitL3L4"] = suite_ok("AiRunAppServiceTest", [
            "l3ApprovalRejectsApplicantEvenWhenAdminAndExecutesOnlyAfterOtherApprover",
            "l4ApprovalRequiresTwoDifferentApproversAndCountsSameApproverOnce",
            "l2ApprovalForbidsUnrelatedNonAdminApprover",
        ])
        # C-09
        arej_final = arej.get("finalView") or {}
        arej_term = arej.get("terminalEvent") or {}
        a["C09.approvalReject"] = (
            (arej.get("reject") or {}).get("status") == "REJECTED"
            and arej_final.get("status") == "completed" and arej.get("dbDelta") == 0
            and (arej.get("approvalAfter") or {}).get("status") == "REJECTED"
            and arej.get("outboxForRun") == 0 and arej_term.get("type") == "run.completed"
            and arej_term.get("outcome") == "REJECTED"
        )
        can_c = can.get("cancel") or {}
        can_term = can.get("terminalEvent") or {}
        a["C09.cancelPendingApproval"] = (
            can_c.get("status") == "cancelled" and can.get("dbDelta") == 0
            and can.get("outboxForRun") == 0
            and (can.get("approvalAfter") or {}).get("status") == "CANCELLED"
            and can_term.get("type") == "run.cancelled"
            and (can.get("sseTypes") or []).count("tool.completed") == 1
            and (can.get("sseTypes") or [None])[-1] == "run.cancelled"
        )
        a["C09.cancelReplayIdempotent"] = (can.get("cancelReplay") or {}).get("status") == "cancelled"
        a["C09.unitRejectCancelExpire"] = suite_ok("AiRunAppServiceTest", [
            "rejectedApprovalCompletesRunAsRejectedWithoutExecuting",
            "cancelRunCancelsPendingApprovalsAndIsIdempotent",
            "expiredApprovalReturns409FailsRunAndNeverExecutes",
        ])
        # C-10
        a["C10.confirmReplayIdempotent"] = (
            (write.get("confirmReplay") or {}).get("approvalCount") == 1
            and (write.get("confirmReplay") or {}).get("sameApprovalId") is True
        )
        a["C10.approveReplayIdempotent"] = (
            (write.get("approveReplay") or {}).get("http") == 200
            and write.get("countAfterApproveReplay") == (write.get("countBefore") or 0) + 1
            and write.get("sameInstAfterReplay") == 1 and write.get("outboxAfterReplay") == 1
        )
        a["C10.concurrentApproveOnce"] = (
            conc.get("dbDelta") == 1
            and len(conc.get("outboxRows") or []) == 1
            and (conc.get("approvalAfter") or {}).get("status") == "EXECUTED"
            and (conc.get("finalView") or {}).get("status") == "completed"
            and len(conc.get("responses") or []) == 2
        )
        a["C10.unitIdempotencyConcurrency"] = suite_ok("AiRunAppServiceTest", [
            "concurrentApproveExecutesExactlyOnce", "directExecutionForL1WriteClaimsOnceAndIsIdempotentOnConfirm",
            "createRunsEmptyPlanAsyncCompletesAndClientRequestIdIsIdempotent",
        ])
        # C-11
        a["C11.modelFailureHonestUnit"] = suite_ok("AiRunPlannerTest", [
            "modelModeFailsFastWhenNoModelConfigured", "modelTimeoutMapsToAiModelTimeout",
            "modelInvalidPlanTwiceFailsWithAiPlanInvalid",
        ])
        a["C11.classicUnaffected"] = (live.get("classicCompat") or {}).get("http") in (200, 0)
        # C-12
        a["C12.evalPassed"] = (
            evl.get("exists") is True and evl.get("status") == "passed"
            and (evl.get("cases") or 0) >= 200 and evl.get("failed") == 0
            and float(evl.get("passRate") or 0) >= 0.95
            and evl.get("agentSha256") == (self.ev.get("agent") or {}).get("sha256")
        )


def resolve_proc_key(conn) -> str:
    """优先选择已验证可发起且数据可用的流程定义；否则取实例最多的 model_* 定义。

    注意：model_1ae5c15f6d494001 的发起路径会触发既有定义/表单字段问题（dept_sort 不存在），
    不作为真机写链路默认目标；可通过 --proc-key 显式覆盖。
    """
    preferred = "model_7fcc0acc336e4fbd"
    cur = conn.cursor()
    cur.execute("select 1 from act_re_procdef where key_ = %s limit 1", (preferred,))
    exists = cur.fetchone() is not None
    if exists:
        cur.close()
        return preferred
    cur.execute("select key_ from act_re_procdef where key_ like 'model_%' group by key_ "
                "order by count(*) desc limit 1")
    row = cur.fetchone()
    cur.close()
    return row[0] if row else preferred


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="采集 workflow-copilot Agent Runtime 真机证据")
    parser.add_argument("--base-url", default="http://127.0.0.1:8084")
    parser.add_argument("--env-file", default=DEFAULT_ENV_FILE)
    parser.add_argument("--web-env-file", default=DEFAULT_WEB_ENV_FILE)
    parser.add_argument("--dev-yml", default=DEFAULT_DEV_YML)
    parser.add_argument("--out", default=DEFAULT_OUT)
    parser.add_argument("--raw-out", default=DEFAULT_RAW_OUT)
    parser.add_argument("--mirror-tasks", default=DEFAULT_MIRROR)
    parser.add_argument("--proc-key", default="")
    args = parser.parse_args(argv)

    rt = Runtime(args.base_url, args.env_file, args.web_env_file, args.dev_yml)
    auth = rt.login()
    if not auth.get("tokenObtained"):
        print("[workflow-agent-run] login failed:", json.dumps(auth, ensure_ascii=False))
        return 2
    conn = rt.db()
    proc_key = args.proc_key or resolve_proc_key(conn)
    conn.close()
    col = Collector(rt, proc_key)
    col.ev["auth"] = auth
    try:
        col.collect()
    except Exception as e:
        print(f"[workflow-agent-run] collect failed: {type(e).__name__}: {e}")
        raise
    passed = all(col.assertions.values()) and bool(col.assertions)
    evidence = {
        "task": "D3-01-04",
        "tasks": [t.strip() for t in args.mirror_tasks.split(",") if t.strip()],
        "check": "E-RUN",
        "status": "passed" if passed else "failed",
        "scope": "workflow-copilot Agent Runtime live HTTP/SSE + real PostgreSQL write path "
                 "(workflow.instance.start) on isolated port",
        "generatedAt": now_iso(),
        "baseUrl": args.base_url,
        "port": rt.port,
        "agent": col.ev.get("agent"),
        "eval": col.ev.get("eval"),
        "unit": col.ev.get("unit"),
        "live": col.ev.get("live"),
        "assertions": col.assertions,
        "failedAssertions": [k for k, v in col.assertions.items() if not v],
        "rawSources": [args.raw_out],
    }
    out_path = Path(args.out)
    if not out_path.is_absolute():
        out_path = ROOT / out_path
    raw_path = Path(args.raw_out)
    if not raw_path.is_absolute():
        raw_path = ROOT / raw_path
    out_path.parent.mkdir(parents=True, exist_ok=True)
    raw_path.parent.mkdir(parents=True, exist_ok=True)
    payload = json.dumps(evidence, ensure_ascii=False, indent=2)
    raw_payload = json.dumps({"status": evidence["status"], "generatedAt": evidence["generatedAt"],
                              "baseUrl": args.base_url, "live": evidence["live"],
                              "unit": evidence["unit"], "eval": evidence["eval"],
                              "assertions": evidence["assertions"]}, ensure_ascii=False, indent=2)
    out_path.write_text(payload, encoding="utf-8")
    raw_path.write_text(raw_payload, encoding="utf-8")
    for task in evidence["tasks"]:
        if task == "D3-01-04":
            continue
        mirror = ROOT / "evidence" / task / "e_run.json"
        mirror.parent.mkdir(parents=True, exist_ok=True)
        mirror_payload = dict(evidence)
        mirror_payload["task"] = task
        mirror_payload["rawSources"] = [args.raw_out]
        mirror.write_text(json.dumps(mirror_payload, ensure_ascii=False, indent=2), encoding="utf-8")
    print("[workflow-agent-run] status=%s assertions=%d/%d failed=%s"
          % (evidence["status"], sum(1 for v in col.assertions.values() if v), len(col.assertions),
             evidence["failedAssertions"]))
    print("[workflow-agent-run] evidence=%s raw=%s" % (args.out, args.raw_out))
    return 0 if passed else 1


if __name__ == "__main__":
    sys.exit(main())
