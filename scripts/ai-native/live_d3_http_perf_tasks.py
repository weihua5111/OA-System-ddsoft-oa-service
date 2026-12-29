#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3-01-01..04 真实 HTTP 层压测（D-08）。

针对运行中的后端（默认 8083，可用 --base-url 指定；绝不重启/停止/杀进程）按任务执行：
  - 读路径：任务自己的只读端点（01/02/03 为 /d3/... 治理查询 REST；04 为
    POST /action/invoke 的 workflow.todo.list 只读 Action）；
  - 写路径（dryRun 写闸门）：POST /action/invoke 的 dryRun=true 写闸门（任务自身声明的写 Action；
    dry_run=true 的动作期望 DRY_RUN + sideEffects=false + idempotencyRecorded=false；
    dry_run=false 的动作期望被 ACTION_DRY_RUN_UNSUPPORTED 拒绝，零副作用）；
  - 写路径（真实写事务，dryRun=false）：每个任务对该任务登记的真实写 Action 执行真实写事务
    （d30101.save/d30102.start/d30103.save/workflow.ai.step），全部参数与 requestKey 使用本次运行
    唯一前缀；压测后按前缀清理业务行/调用单/Outbox/审计行，并复核读接口条数恢复基线；
  - 并发/延迟分布（p50/p90/p95/p99/max）、错误率、吞吐；
  - 资源指标：目标进程 CPU/内存（win32 ctypes 周期采样）+ jcmd GC.heap_info；
  - 数据规模：接口返回条数 + 业务表真实行数（只读查询，凭据仅内存使用不落盘）。

登录凭据从 ddsoft-oa-web/.env.dev.local 读取并只在内存使用，**绝不写入脚本、
日志、证据或标准输出**。

用法：
    py -3 scripts/ai-native/live_d3_http_perf_tasks.py --task D3-01-01
    py -3 scripts/ai-native/live_d3_http_perf_tasks.py --task all --strict

输出：evidence/D3-RUNTIME/raw/<task>-http-perf.json
退出码：0 = 压测执行完成并落盘（SLO 结果如实记录）；--strict 且 status!=passed 返回 1；
        2 = 运行/登录/目标不可达等执行失败。
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
import time
import uuid
from datetime import datetime
from pathlib import Path
from typing import Any
from urllib.parse import urlsplit

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import live_d3_http_perf as H  # noqa: E402
from common import dump_json  # noqa: E402

DEFAULT_ENV_FILE = H.DEFAULT_ENV_FILE
DEFAULT_WEB_ENV_FILE = H.DEFAULT_WEB_ENV_FILE
RAW_DIR = "evidence/D3-RUNTIME/raw"

# 每个任务的读/写目标、SLO 与数据集表
TASKS: dict[str, dict[str, Any]] = {
    "D3-01-01": {
        "feature": "D3-WORKFLOW-MODEL",
        "read": {"kind": "GET", "paths": ["/d3/workflow-model/list"]},
        "write": {
            "action": "d30101.save",
            "args": {"modelJson": "{\"modelKey\":\"d3-perf-probe\",\"name\":\"d3-perf-probe\"}"},
            "expect": "DRY_RUN",
        },
        "secondaryWrite": None,
        "realWrite": {"action": "d30101.save",
                      "note": "真实写事务：sys_d3_workflow_model + D3WorkflowModelSaved Outbox + 调用单/审计"},
        "sloRead": {"p95_ms": 300.0, "p99_ms": 1000.0,
                    "source": "规范 §13.1 简单查询 API P95<=300ms/P99<=1000ms；本任务动作 manifest d30101.* 另声明 p95_ms=200/p99_ms=600"},
        "tables": ["sys_d3_workflow_model"],
    },
    "D3-01-02": {
        "feature": "D3-WORKFLOW-INSTANCE",
        "read": {"kind": "GET", "paths": ["/d3/workflow-instance/list"]},
        "write": {
            "action": "d30102.start",
            "args": {"instanceKey": "d3-perf-inst", "modelKey": "d3-perf-model", "assignee": 1},
            "expect": "ACTION_DRY_RUN_UNSUPPORTED",
        },
        "secondaryWrite": {
            "action": "workflow.instance.start",
            "args": {"title": "d3-perf-probe"},
            "expect": "DRY_RUN",
            "note": "关联 AI 原生写动作（L2，manifest dry_run=true），仅作写闸门延迟参考，不属于本任务 registry actions",
        },
        "realWrite": {"action": "d30102.start",
                      "note": "真实写事务：sys_d3_workflow_instance + D3WorkflowInstanceStarted Outbox + 调用单/审计"},
        "sloRead": {"p95_ms": 300.0, "p99_ms": 1000.0,
                    "source": "规范 §13.1 简单查询 API P95<=300ms/P99<=1000ms；本任务动作 manifest d30102.* 另声明 p95_ms=200/p99_ms=600"},
        "tables": ["sys_d3_workflow_instance", "fe_wf_inst_info", "fe_wf_task"],
    },
    "D3-01-03": {
        "feature": "D3-WF-AI-ORCH",
        "read": {"kind": "GET", "paths": ["/d3/wf-ai-orch/list"]},
        "write": {
            "action": "d30103.save",
            "args": {"bizKey": "d3-perf-ai"},
            "expect": "ACTION_DRY_RUN_UNSUPPORTED",
        },
        "secondaryWrite": {
            "action": "workflow.ai.step",
            "args": {"goal": "d3-perf-probe"},
            "expect": "DRY_RUN",
            "note": "关联 AI 原生 L1 委派动作（manifest dry_run=true），仅作写闸门延迟参考，不属于本任务 registry actions",
        },
        "realWrite": {"action": "d30103.save",
                      "note": "真实写事务：sys_d3_wf_ai_orch + D3WfAiDrafted Outbox + 调用单/审计"},
        "sloRead": {"p95_ms": 300.0, "p99_ms": 1000.0,
                    "source": "规范 §13.1 简单查询 API P95<=300ms/P99<=1000ms；本任务动作 manifest d30103.* 另声明 p95_ms=200/p99_ms=600"},
        "tables": ["sys_d3_wf_ai_orch"],
    },
    "D3-01-04": {
        "feature": "WORKFLOW-RUNTIME",
        "read": {"kind": "POST_ACTION", "action": "workflow.todo.list", "args": {"limit": 10}},
        "write": {
            "action": "workflow.task.approve",
            "args": {"taskId": "0"},
            "expect": "DRY_RUN",
        },
        "secondaryWrite": None,
        "realWrite": {"action": "workflow.ai.step",
                      "note": "真实写事务：Agent OS sys_agent_os_task/sys_agent_os_step（workflow.ai.step L1 委派）"},
        "sloRead": {"p95_ms": 300.0, "p99_ms": 1000.0,
                    "source": "规范 §13.1 简单查询 API；spec/actions/workflow.todo.list.json slo p95_ms=300/p99_ms=1000"},
        "tables": ["fe_wf_inst_info", "fe_wf_task", "fe_wf_opinion", "fe_wf_inst_step"],
    },
}
WRITE_SLO = {"p95_ms": 1500.0, "source": "规范 §13.1 写 Action（不含人工审批等待）P95<=1500ms；dryRun 写闸门响应不等价真实写事务"}
WRITE_REAL_SLO = {"p95_ms": 1500.0, "p99_ms": 3000.0,
                  "source": "规范 §13.1 写 Action（不含人工审批等待）P95<=1500ms；同时核对 Action 契约 slo.p95_ms/p99_ms 声明"}


def _now() -> str:
    return datetime.now().astimezone().isoformat(timespec="seconds")


def _rel(path: Path) -> str:
    try:
        return path.resolve().relative_to(ROOT.resolve()).as_posix()
    except ValueError:
        return path.as_posix()


def _db_row_counts(tables: list[str]) -> tuple[dict[str, Any], str | None]:
    """Read-only DB row counts. Password read from application-dev.yml in memory only."""
    try:
        import psycopg2  # type: ignore
    except Exception as exc:  # noqa: BLE001
        return {}, f"psycopg2 unavailable: {type(exc).__name__}"
    try:
        yml_path = ROOT / "flowengine-server/src/main/resources/application-dev.yml"
        yml = yml_path.read_text(encoding="utf-8", errors="replace")
        m = re.search(r"SPRING_DATASOURCE_PASSWORD:([^}]+)\}", yml)
        if not m:
            return {}, "db password placeholder not found"
        conn = psycopg2.connect(
            host="127.0.0.1", port=5432, user="postgres", password=m.group(1), dbname="postgres",
            connect_timeout=5,
        )
        counts: dict[str, Any] = {}
        cur = conn.cursor()
        for t in tables:
            try:
                cur.execute(f"select count(*) from {t}")
                counts[t] = int(cur.fetchone()[0])
            except Exception:  # noqa: BLE001
                conn.rollback()
                counts[t] = None
        conn.close()
        return counts, None
    except Exception as exc:  # noqa: BLE001
        return {}, f"db count failed: {type(exc).__name__}"


def _db_connect() -> Any:
    import psycopg2  # type: ignore

    yml_path = ROOT / "flowengine-server/src/main/resources/application-dev.yml"
    yml = yml_path.read_text(encoding="utf-8", errors="replace")
    m = re.search(r"SPRING_DATASOURCE_PASSWORD:([^}]+)\}", yml)
    if not m:
        raise RuntimeError("db password placeholder not found")
    return psycopg2.connect(
        host="127.0.0.1", port=5432, user="postgres", password=m.group(1), dbname="postgres",
        connect_timeout=5,
    )


def _action_slo(action: str) -> dict[str, Any]:
    """从 Action 契约读取声明 SLO；写压测须同时满足 §13.1 与 Action 契约声明。"""
    p = ROOT / "spec" / "actions" / f"{action}.json"
    try:
        d = json.loads(p.read_text(encoding="utf-8"))
        slo = d.get("slo") if isinstance(d.get("slo"), dict) else {}
        p95 = slo.get("p95_ms")
        p99 = slo.get("p99_ms")
        if isinstance(p95, (int, float)) and not isinstance(p95, bool):
            return {
                "p95_ms": float(p95),
                "p99_ms": float(p99) if isinstance(p99, (int, float)) and not isinstance(p99, bool) else None,
                "source": f"spec/actions/{action}.json slo 声明",
            }
    except Exception:  # noqa: BLE001
        pass
    return {"p95_ms": 1500.0, "p99_ms": None,
            "source": "fallback §13.1 写 Action P95<=1500ms（未读取到 Action 契约 slo）"}


def _real_write_args(task: str, write_prefix: str, token: str, request_key: str) -> dict[str, Any]:
    """按任务构造真实写参数；业务键与 requestKey 全部带本次运行唯一前缀，压测后可精确清理。"""
    if task == "D3-01-01":
        model_json = json.dumps({
            "modelKey": f"{write_prefix}-m{token}",
            "modelName": "d3-perf-real-write",
            "steps": [{"key": "start", "type": "START"}, {"key": "end", "type": "END"}],
            "formKey": "d3-perf-form",
        }, ensure_ascii=False)
        return {"modelJson": model_json, "requestKey": request_key}
    if task == "D3-01-02":
        return {"instanceKey": f"{write_prefix}-i{token}", "modelKey": "d3-perf-model",
                "assignee": 1, "requestKey": request_key}
    if task == "D3-01-03":
        payload = json.dumps({"nodes": [{"id": "n1", "type": "approval"}]}, ensure_ascii=False)
        return {"bizKey": f"{write_prefix}-a{token}", "payloadJson": payload, "requestKey": request_key}
    if task == "D3-01-04":
        return {"goal": f"{write_prefix} g {token}"}
    raise ValueError("unknown task for real write: " + task)


def _write_real_task(task: str, action: str, write_prefix: str, base_headers: dict[str, str]) -> Any:
    """真实写事务任务：dryRun=false，期望 SUCCESS 且非幂等重放；唯一 key 保证每次真实落库。"""

    def _task(session: Any, idx: int) -> dict[str, Any]:
        token = f"r{idx}"
        rk = f"{write_prefix}-{token}"
        args = _real_write_args(task, write_prefix, token, rk)
        payload = {
            "action": action, "args": args, "requestKey": rk,
            "caller": "d3-http-perf-realwrite", "agent": False, "dryRun": False,
        }
        body = json.dumps(payload).encode("utf-8")
        status, data, elapsed_ms, err = session.request("POST", "/action/invoke", headers=base_headers, body=body)
        row: dict[str, Any] = {
            "path": "/action/invoke:" + action, "httpStatus": status,
            "latencyMs": round(elapsed_ms, 3), "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            outer = json.loads(data.decode("utf-8", "replace"))
        except Exception:  # noqa: BLE001
            row["errorCode"] = "NON_JSON_RESPONSE"
            return row
        inner = outer.get("data") if isinstance(outer, dict) else None
        row["businessCode"] = outer.get("code") if isinstance(outer, dict) else None
        row["status"] = inner.get("status") if isinstance(inner, dict) else None
        row["code"] = inner.get("code") if isinstance(inner, dict) else None
        row["ok"] = bool(
            status == 200 and outer.get("code") == 200 and outer.get("success") is True
            and isinstance(inner, dict) and inner.get("status") == "SUCCESS"
            and inner.get("idempotentReplay") is not True
        )
        if not row["ok"]:
            row["errorCode"] = row.get("code") or "REAL_WRITE_FAILED"
        return row

    return _task


def _db_real_write_counts(task: str, prefix: str) -> tuple[dict[str, Any], str | None]:
    """统计本次真实写前缀关联的业务行/调用单/Outbox/审计行数（用于证明真实落库与清理结果）。"""
    try:
        conn = _db_connect()
        cur = conn.cursor()
        like = prefix + "%"
        out: dict[str, Any] = {}
        if task == "D3-01-01":
            cur.execute("select count(*) from sys_d3_workflow_model where model_key like %s", (like,))
            out["sys_d3_workflow_model"] = int(cur.fetchone()[0])
        elif task == "D3-01-02":
            cur.execute("select count(*) from sys_d3_workflow_instance where instance_key like %s", (like,))
            out["sys_d3_workflow_instance"] = int(cur.fetchone()[0])
        elif task == "D3-01-03":
            cur.execute("select count(*) from sys_d3_wf_ai_orch where biz_key like %s", (like,))
            out["sys_d3_wf_ai_orch"] = int(cur.fetchone()[0])
        elif task == "D3-01-04":
            cur.execute("select count(*) from sys_agent_os_task where goal like %s", (like,))
            out["sys_agent_os_task"] = int(cur.fetchone()[0])
            cur.execute(
                "select count(*) from sys_agent_os_step s join sys_agent_os_task t on s.task_id=t.task_id "
                "where t.goal like %s", (like,))
            out["sys_agent_os_step"] = int(cur.fetchone()[0])
        cur.execute("select count(*) from sys_action_invocation where request_key like %s", (like,))
        out["sys_action_invocation"] = int(cur.fetchone()[0])
        cur.execute("select count(*) from sys_event_outbox where correlation_id like %s", (like,))
        out["sys_event_outbox"] = int(cur.fetchone()[0])
        cur.execute("select count(*) from audit_operation_log where biz_code like %s", (like,))
        out["audit_operation_log"] = int(cur.fetchone()[0])
        conn.close()
        return out, None
    except Exception as exc:  # noqa: BLE001
        return {}, f"db real-write count failed: {type(exc).__name__}"


def _cleanup_real_write(task: str, prefix: str) -> dict[str, Any]:
    """按本次运行唯一前缀清理真实写产生的业务行/调用单/Outbox/审计行，并复核归零。"""
    result: dict[str, Any] = {"prefix": prefix, "deleted": {}, "remaining": {}, "ok": False}
    try:
        conn = _db_connect()
        cur = conn.cursor()
        like = prefix + "%"
        cur.execute("select detail_json from audit_operation_log where biz_code like %s", (like,))
        fe_ids: list[int] = []
        for (detail,) in cur.fetchall():
            try:
                obj = json.loads(detail) if isinstance(detail, str) else detail
                if isinstance(obj, dict) and obj.get("feAiAuditLogId") is not None:
                    fe_ids.append(int(obj["feAiAuditLogId"]))
            except Exception:  # noqa: BLE001
                pass
        deletes: list[tuple[str, str, tuple[Any, ...]]] = []
        if task == "D3-01-01":
            deletes.append(("sys_d3_workflow_model",
                            "delete from sys_d3_workflow_model where model_key like %s", (like,)))
        elif task == "D3-01-02":
            deletes.append(("sys_d3_workflow_instance",
                            "delete from sys_d3_workflow_instance where instance_key like %s", (like,)))
        elif task == "D3-01-03":
            deletes.append(("sys_d3_wf_ai_orch",
                            "delete from sys_d3_wf_ai_orch where biz_key like %s", (like,)))
        elif task == "D3-01-04":
            deletes.append(("sys_agent_os_step",
                            "delete from sys_agent_os_step where task_id in "
                            "(select task_id from sys_agent_os_task where goal like %s)", (like,)))
            deletes.append(("sys_agent_os_task",
                            "delete from sys_agent_os_task where goal like %s", (like,)))
        deletes.extend([
            ("sys_event_outbox", "delete from sys_event_outbox where correlation_id like %s", (like,)),
            ("audit_operation_log", "delete from audit_operation_log where biz_code like %s", (like,)),
            ("fe_ai_audit_log", "delete from fe_ai_audit_log where id = any(%s)", (fe_ids,)),
            ("sys_action_invocation", "delete from sys_action_invocation where request_key like %s", (like,)),
        ])
        for name, sql, params in deletes:
            if name == "fe_ai_audit_log" and not fe_ids:
                result["deleted"][name] = 0
                continue
            cur.execute(sql, params)
            result["deleted"][name] = cur.rowcount
        conn.commit()
        conn.close()
        remaining, rerr = _db_real_write_counts(task, prefix)
        result["remaining"] = remaining
        if rerr:
            result["remainingError"] = rerr
        result["ok"] = rerr is None and all(v == 0 for v in remaining.values())
    except Exception as exc:  # noqa: BLE001
        result["error"] = f"{type(exc).__name__}: {str(exc)[:160]}"
        result["ok"] = False
    return result


def _read_get_task(paths: list[str], auth_headers: dict[str, str]) -> Any:
    def task(session: Any, idx: int) -> dict[str, Any]:
        path = paths[idx % len(paths)]
        status, data, elapsed_ms, err = session.request("GET", path, headers=auth_headers)
        row: dict[str, Any] = {
            "path": path, "httpStatus": status, "latencyMs": round(elapsed_ms, 3), "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            payload = json.loads(data.decode("utf-8", "replace"))
        except Exception:  # noqa: BLE001
            row["errorCode"] = "NON_JSON_RESPONSE"
            return row
        row["businessCode"] = payload.get("code") if isinstance(payload, dict) else None
        row["ok"] = status == 200 and payload.get("code") == 200 and payload.get("success") is True
        if not row["ok"]:
            row["errorCode"] = "BUSINESS_CODE_NON_200"
        return row

    return task


def _read_action_task(action: str, args: dict[str, Any], base_headers: dict[str, str], run_prefix: str) -> Any:
    def task(session: Any, idx: int) -> dict[str, Any]:
        payload = {
            "action": action, "args": args, "requestKey": f"{run_prefix}-r-{idx}",
            "caller": "d3-http-perf-read", "agent": False,
        }
        body = json.dumps(payload).encode("utf-8")
        status, data, elapsed_ms, err = session.request("POST", "/action/invoke", headers=base_headers, body=body)
        row: dict[str, Any] = {
            "path": "/action/invoke:" + action, "httpStatus": status,
            "latencyMs": round(elapsed_ms, 3), "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            outer = json.loads(data.decode("utf-8", "replace"))
        except Exception:  # noqa: BLE001
            row["errorCode"] = "NON_JSON_RESPONSE"
            return row
        inner = outer.get("data") if isinstance(outer, dict) else None
        row["businessCode"] = outer.get("code") if isinstance(outer, dict) else None
        row["status"] = inner.get("status") if isinstance(inner, dict) else None
        row["ok"] = bool(
            status == 200 and outer.get("code") == 200 and outer.get("success") is True
            and isinstance(inner, dict) and inner.get("status") == "SUCCESS"
        )
        if not row["ok"]:
            row["errorCode"] = inner.get("code") if isinstance(inner, dict) else "INVALID_READ_RESPONSE"
        return row

    return task


class Pacer:
    """客户端匀速节流：保证单用户请求速率不超过平台单用户配额（tier0 20 req/s）。"""

    def __init__(self, rate_per_second: float) -> None:
        self.interval = 1.0 / rate_per_second if rate_per_second > 0 else 0.0
        self.next = time.perf_counter()
        self.lock = __import__("threading").Lock()

    def wait(self) -> None:
        if self.interval <= 0:
            return
        with self.lock:
            now = time.perf_counter()
            slot = max(self.next, now)
            self.next = slot + self.interval
        delay = slot - time.perf_counter()
        if delay > 0:
            time.sleep(delay)


def _run_paced_load(
    host: str, port: int, timeout: float, concurrency: int, requests_total: int,
    rate_per_second: float, task_fn: Any,
) -> list[dict[str, Any]]:
    results: list[dict[str, Any]] = []
    lock = __import__("threading").Lock()
    pacer = Pacer(rate_per_second)
    base, extra = divmod(requests_total, concurrency)
    counts = [base + (1 if i < extra else 0) for i in range(concurrency)]

    def worker(worker_idx: int, count: int) -> None:
        session = H.HttpSession(host, port, timeout)
        local: list[dict[str, Any]] = []
        try:
            for i in range(count):
                pacer.wait()
                local.append(task_fn(session, worker_idx * 100_000 + i))
        finally:
            session.close()
        with lock:
            results.extend(local)

    threads = [__import__("threading").Thread(target=worker, args=(i, counts[i]), daemon=True)
               for i in range(concurrency)]
    start = time.perf_counter()
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    duration = time.perf_counter() - start
    results.append({"__durationSeconds": duration})
    return results


def _write_dry_run_task(
    action: str, args: dict[str, Any], expect: str, base_headers: dict[str, str], run_prefix: str,
) -> Any:
    def task(session: Any, idx: int) -> dict[str, Any]:
        payload = {
            "action": action, "args": args, "requestKey": f"{run_prefix}-w-{idx}",
            "caller": "d3-http-perf-dryrun", "agent": False, "dryRun": True,
        }
        body = json.dumps(payload).encode("utf-8")
        status, data, elapsed_ms, err = session.request("POST", "/action/invoke", headers=base_headers, body=body)
        row: dict[str, Any] = {
            "path": "/action/invoke:" + action, "httpStatus": status,
            "latencyMs": round(elapsed_ms, 3), "ok": False,
        }
        if err:
            row["error"] = err
            return row
        try:
            outer = json.loads(data.decode("utf-8", "replace"))
        except Exception:  # noqa: BLE001
            row["errorCode"] = "NON_JSON_RESPONSE"
            return row
        inner = outer.get("data") if isinstance(outer, dict) else None
        row["businessCode"] = outer.get("code") if isinstance(outer, dict) else None
        row["status"] = inner.get("status") if isinstance(inner, dict) else None
        row["code"] = inner.get("code") if isinstance(inner, dict) else None
        row["sideEffects"] = inner.get("sideEffects") if isinstance(inner, dict) else None
        row["idempotencyRecorded"] = inner.get("idempotencyRecorded") if isinstance(inner, dict) else None
        if isinstance(inner, dict) and inner.get("traceId"):
            row["traceId"] = inner.get("traceId")
        if isinstance(inner, dict) and inner.get("auditId"):
            row["auditId"] = inner.get("auditId")
        if expect == "DRY_RUN":
            row["ok"] = bool(
                status == 200 and outer.get("code") == 200 and outer.get("success") is True
                and isinstance(inner, dict) and inner.get("status") == "DRY_RUN"
                and inner.get("sideEffects") is False and inner.get("idempotencyRecorded") is False
            )
        elif expect == "ACTION_DRY_RUN_UNSUPPORTED":
            # 规范 §11.3 / §16.6：ACTION_DRY_RUN_UNSUPPORTED 映射 HTTP 422 + 外层 code 非 200
            # （同时兼容历史 HTTP 200 + code=200 旧信封）；业务拒绝是预期结果而非错误。
            row["ok"] = bool(
                isinstance(outer, dict) and status in (422, 200)
                and outer.get("code") == status
                and isinstance(inner, dict) and inner.get("status") == "FAILED"
                and inner.get("code") == "ACTION_DRY_RUN_UNSUPPORTED"
            )
        elif expect == "SUCCESS":
            row["ok"] = bool(
                status == 200 and outer.get("code") == 200 and outer.get("success") is True
                and isinstance(inner, dict) and inner.get("status") == "SUCCESS"
            )
        if not row["ok"]:
            row["errorCode"] = row.get("code") or "DRY_RUN_GATE_INVALID"
        return row

    return task


def _slo(read_summary: dict[str, Any], write_summary: dict[str, Any],
         real_summary: dict[str, Any], real_action: str, real_slo: dict[str, Any],
         cfg: dict[str, Any]) -> dict[str, Any]:
    r_slo = cfg["sloRead"]
    rp95 = read_summary["latencyMs"]["p95"]
    rp99 = read_summary["latencyMs"]["p99"]
    wp95 = write_summary["latencyMs"]["p95"]
    rw95 = real_summary["latencyMs"]["p95"]
    rw99 = real_summary["latencyMs"]["p99"]
    checks = {
        "readP95": rp95 is not None and rp95 <= r_slo["p95_ms"],
        "readP99": rp99 is not None and rp99 <= r_slo["p99_ms"],
        "readErrorRateZero": read_summary["errorCount"] == 0,
        "writeDryRunP95_1500ms": wp95 is not None and wp95 <= WRITE_SLO["p95_ms"],
        "writeDryRunErrorRateZero": write_summary["errorCount"] == 0,
        "writeRealP95_1500ms": rw95 is not None and rw95 <= WRITE_REAL_SLO["p95_ms"],
        "writeRealP95_actionSlo": rw95 is not None and rw95 <= real_slo["p95_ms"],
        "writeRealErrorRateZero": real_summary["errorCount"] == 0,
    }
    if real_slo.get("p99_ms") is not None:
        checks["writeRealP99_actionSlo"] = rw99 is not None and rw99 <= real_slo["p99_ms"]
    return {
        "targets": {
            "read": {"p95_ms": r_slo["p95_ms"], "p99_ms": r_slo["p99_ms"], "source": r_slo["source"],
                     "sampleRequests": read_summary["requests"]},
            "writeDryRun": {"p95_ms": WRITE_SLO["p95_ms"], "source": WRITE_SLO["source"],
                            "sampleRequests": write_summary["requests"]},
            "writeReal": {
                "action": real_action,
                "p95_ms": real_slo["p95_ms"],
                "p99_ms": real_slo.get("p99_ms"),
                "section131P95_ms": WRITE_REAL_SLO["p95_ms"],
                "source": real_slo["source"] + "；§13.1 写 Action P95<=1500ms",
                "sampleRequests": real_summary["requests"],
            },
        },
        "observed": {
            "readP95ms": rp95, "readP99ms": rp99, "readErrorRate": read_summary["errorRate"],
            "writeDryRunP95ms": wp95, "writeDryRunP99ms": write_summary["latencyMs"]["p99"],
            "writeDryRunErrorRate": write_summary["errorRate"],
            "writeRealAction": real_action,
            "writeRealP95ms": rw95, "writeRealP99ms": rw99,
            "writeRealErrorRate": real_summary["errorRate"],
        },
        "checks": checks,
        "sloMet": all(checks.values()),
        "note": "真实 HTTP 局部并发压测（读路径 + dryRun 写闸门 + 真实写事务 dryRun=false 且执行后清理）；未做 5000 并发/长稳（见 ADR-010 与 k6 脚本）",
    }


def _run_task(args: argparse.Namespace, task: str, host: str, port: int, pid: int,
              token: str, auth_meta: dict[str, Any]) -> tuple[int, dict[str, Any] | None]:
    cfg = TASKS[task]
    client_id = auth_meta["clientId"]
    auth_headers = {"Authorization": "Bearer " + token, "clientid": client_id, "Connection": "keep-alive"}
    json_headers = dict(auth_headers)
    json_headers["Content-Type"] = "application/json"
    started_at = _now()
    rprefix = f"d3-{task.lower()}-{uuid.uuid4().hex[:6]}"
    write_prefix = f"{rprefix}-wr"
    real_cfg = cfg["realWrite"]
    real_action = real_cfg["action"]
    real_slo = _action_slo(real_action)

    # Preflight read probe(s)
    probe_session = H.HttpSession(host, port, args.timeout)
    read_paths = cfg["read"].get("paths") or ["/action/invoke:" + cfg["read"].get("action", "")]
    if cfg["read"]["kind"] == "GET":
        read_probes = [H._probe(probe_session, "GET", p, auth_headers) for p in cfg["read"]["paths"]]
        valid_paths = [p["path"] for p in read_probes if p.get("ok")]
        read_probe_meta = {"readEndpoints": read_probes, "validReadPaths": valid_paths}
    else:
        a_probe = cfg["read"]
        body = json.dumps({"action": a_probe["action"], "args": a_probe["args"],
                           "requestKey": f"d3-perf-probe-{uuid.uuid4().hex[:8]}",
                           "caller": "d3-http-perf-probe", "agent": False}).encode("utf-8")
        probe = H._probe(probe_session, "POST", "/action/invoke", json_headers, body=body)
        valid_paths = [a_probe["action"]] if probe.get("ok") else []
        read_probe_meta = {"readActionProbe": probe, "validReadAction": a_probe["action"] if probe.get("ok") else None}
    if not valid_paths:
        probe_session.close()
        print(f"[http-perf:{task}] error: no readable endpoint responded ok", file=sys.stderr)
        return 2, None

    # Preflight write dry-run probe
    wcfg = cfg["write"]
    w_probe = _write_dry_run_task(wcfg["action"], wcfg["args"], wcfg["expect"], json_headers,
                                  f"d3-perf-wprobe-{uuid.uuid4().hex[:6]}")(probe_session, 0)
    counts_before: dict[str, Any] = {}
    if cfg["read"]["kind"] == "GET":
        for p in cfg["read"]["paths"]:
            pr = H._probe(probe_session, "GET", p, auth_headers)
            counts_before[p] = {"ok": pr.get("ok"), "itemCount": pr.get("itemCount"), "total": pr.get("total")}
    else:
        body = json.dumps({"action": cfg["read"]["action"], "args": cfg["read"]["args"],
                           "requestKey": f"d3-perf-cnt-{uuid.uuid4().hex[:6]}",
                           "caller": "d3-http-perf-probe", "agent": False}).encode("utf-8")
        status, data, _, _ = probe_session.request("POST", "/action/invoke", headers=json_headers, body=body)
        item_count = None
        try:
            inner = json.loads(data.decode("utf-8", "replace")).get("data", {}).get("result", {})
            item_count = len(inner.get("todos", [])) if isinstance(inner, dict) else None
        except Exception:  # noqa: BLE001
            pass
        counts_before["workflow.todo.list.todos"] = {"ok": status == 200, "itemCount": item_count, "total": None}
    audit_before = H._probe(probe_session, "GET", "/action/audit?actionCode=" + wcfg["action"] + "&limit=1", auth_headers)
    actuator_probe = H._probe(probe_session, "GET", "/actuator/metrics", {"Connection": "close"})
    db_counts_before, db_err = _db_row_counts(cfg["tables"])
    # Preflight real write probe (dryRun=false; 唯一前缀，随后统一清理)：在基线快照之后执行，
    # 避免探测行污染 countsBefore / dataScale。
    rw_probe = _write_real_task(task, real_action, write_prefix + "-p", json_headers)(probe_session, 0)
    probe_session.close()

    # Sampling
    sampler = H.ProcessSampler(pid, interval=0.25)
    jvm_before = H._jcmd(pid, "GC.heap_info")
    sampler.start()

    # Warmup
    warm = H.HttpSession(host, port, args.timeout)
    if cfg["read"]["kind"] == "GET":
        for i in range(max(0, args.warmup_read)):
            warm.request("GET", valid_paths[i % len(valid_paths)], headers=auth_headers)
    else:
        rt = _read_action_task(cfg["read"]["action"], cfg["read"]["args"], json_headers, "d3-perf-warm")
        for i in range(max(0, args.warmup_read)):
            rt(warm, i)
    wt = _write_dry_run_task(wcfg["action"], wcfg["args"], wcfg["expect"], json_headers,
                             f"d3-perf-wwarm-{uuid.uuid4().hex[:6]}")
    for i in range(max(0, args.warmup_write)):
        wt(warm, i)
    rwt = _write_real_task(task, real_action, write_prefix + "-w", json_headers)
    for i in range(max(0, args.warmup_write)):
        rwt(warm, i)
    warm.close()
    # 预热请求（共 warmup_read + warmup_write + warmup_write 次）会瞬间消耗单用户令牌桶；
    # 立即开始 measured 时桶内令牌可能尚未回填，导致首秒被容量配额 429 干扰压测结果。
    # 这里等待 2 秒让令牌桶回满（不改变压测请求数/并发/SLO 判定）。
    time.sleep(2.0)

    # Measured read load
    if cfg["read"]["kind"] == "GET":
        rtask = _read_get_task(valid_paths, auth_headers)
    else:
        rtask = _read_action_task(cfg["read"]["action"], cfg["read"]["args"], json_headers, rprefix)
    rres = _run_paced_load(host, port, args.timeout, args.read_concurrency, args.read_requests,
                           args.read_rate, rtask)
    rdur = next((r["__durationSeconds"] for r in rres if "__durationSeconds" in r), 0.0)
    rsum = H._summarize_load(rres, rdur)

    # Measured primary write dry-run load
    wres = _run_paced_load(host, port, args.timeout, args.write_concurrency, args.write_requests,
                           args.write_rate,
                           _write_dry_run_task(wcfg["action"], wcfg["args"], wcfg["expect"], json_headers,
                                               f"d3-perf-dry-{rprefix}"))
    wdur = next((r["__durationSeconds"] for r in wres if "__durationSeconds" in r), 0.0)
    wsum = H._summarize_load(wres, wdur)

    # Measured real write-transaction load (dryRun=false; isolated unique prefix; cleaned up after run)
    rwres = _run_paced_load(host, port, args.timeout, args.write_concurrency, args.write_requests,
                            args.write_rate,
                            _write_real_task(task, real_action, write_prefix + "-m", json_headers))
    rwdur = next((r["__durationSeconds"] for r in rwres if "__durationSeconds" in r), 0.0)
    rwsum = H._summarize_load(rwres, rwdur)

    # Optional secondary dry-run (DRY_RUN supported AI-native action, reference only)
    sec_summary = None
    sec_dur = 0.0
    if cfg.get("secondaryWrite"):
        sc = cfg["secondaryWrite"]
        sres = _run_paced_load(host, port, args.timeout, args.write_concurrency, args.write_requests,
                               args.write_rate,
                               _write_dry_run_task(sc["action"], sc["args"], sc["expect"], json_headers,
                                                   f"d3-perf-dry2-{rprefix}"))
        sec_dur = next((r["__durationSeconds"] for r in sres if "__durationSeconds" in r), 0.0)
        sec_summary = H._summarize_load(sres, sec_dur)

    # Optional saturation (burst above single-user quota; documents 429 capacity guard)
    sat_read = None
    sat_dur = 0.0
    if args.saturation:
        srr = H._run_load(host, port, args.timeout, args.saturation_read_concurrency,
                          args.saturation_read_requests, rtask)
        sd = next((r["__durationSeconds"] for r in srr if "__durationSeconds" in r), 0.0)
        sat_dur += sd
        sat_read = H._summarize_load(srr, sd)

    sampler.stop()
    wall = rdur + wdur + rwdur + sec_dur + sat_dur
    resource = sampler.summary(max(wall, 0.001))
    sampler.close()
    jvm_after = H._jcmd(pid, "GC.heap_info")

    # Real-write proof + cleanup: count rows created by this run's unique prefix, then delete them,
    # and verify nothing remains before postflight read-count comparison.
    created_counts, created_err = _db_real_write_counts(task, write_prefix)
    cleanup = _cleanup_real_write(task, write_prefix)

    # Postflight: verify read counts restored to baseline (dryRun zero side effects + real-write cleanup)
    post = H.HttpSession(host, port, args.timeout)
    counts_after: dict[str, Any] = {}
    if cfg["read"]["kind"] == "GET":
        for p in cfg["read"]["paths"]:
            pr = H._probe(post, "GET", p, auth_headers)
            counts_after[p] = {"ok": pr.get("ok"), "itemCount": pr.get("itemCount"), "total": pr.get("total")}
    else:
        body = json.dumps({"action": cfg["read"]["action"], "args": cfg["read"]["args"],
                           "requestKey": f"d3-perf-cnt2-{uuid.uuid4().hex[:6]}",
                           "caller": "d3-http-perf-probe", "agent": False}).encode("utf-8")
        status, data, _, _ = post.request("POST", "/action/invoke", headers=json_headers, body=body)
        item_count = None
        try:
            inner = json.loads(data.decode("utf-8", "replace")).get("data", {}).get("result", {})
            item_count = len(inner.get("todos", [])) if isinstance(inner, dict) else None
        except Exception:  # noqa: BLE001
            pass
        counts_after["workflow.todo.list.todos"] = {"ok": status == 200, "itemCount": item_count, "total": None}
    audit_after = H._probe(post, "GET", "/action/audit?actionCode=" + wcfg["action"] + "&limit=1", auth_headers)
    post.close()

    counts_unchanged = all(
        counts_before.get(p, {}).get("itemCount") == counts_after.get(p, {}).get("itemCount")
        and counts_before.get(p, {}).get("total") == counts_after.get(p, {}).get("total")
        and counts_before.get(p, {}).get("ok")
        for p in counts_before
    )

    expected_writes = int(rwsum.get("successCount") or 0)
    business_created: int | None = None
    if task == "D3-01-01":
        business_created = created_counts.get("sys_d3_workflow_model")
    elif task == "D3-01-02":
        business_created = created_counts.get("sys_d3_workflow_instance")
    elif task == "D3-01-03":
        business_created = created_counts.get("sys_d3_wf_ai_orch")
    elif task == "D3-01-04":
        business_created = created_counts.get("sys_agent_os_task")
    real_written_ok = bool(
        created_err is None and expected_writes > 0 and business_created is not None
        and business_created >= expected_writes
        and (created_counts.get("sys_action_invocation") or 0) >= expected_writes
        and (task != "D3-01-04" or (created_counts.get("sys_agent_os_step") or 0) >= expected_writes)
    )

    slo = _slo(rsum, wsum, rwsum, real_action, real_slo, cfg)
    status = "passed" if (
        rsum["requests"] > 0 and wsum["requests"] > 0 and rwsum["requests"] > 0
        and rsum["errorCount"] == 0 and wsum["errorCount"] == 0 and rwsum["errorCount"] == 0
        and counts_unchanged and slo["sloMet"] and w_probe.get("ok") and rw_probe.get("ok")
        and real_written_ok and cleanup.get("ok")
    ) else "failed"

    scenarios: dict[str, Any] = {
        "read": {
            "mode": "GET" if cfg["read"]["kind"] == "GET" else "POST /action/invoke (read action)",
            "endpoints": valid_paths if cfg["read"]["kind"] == "GET" else ["POST /action/invoke:" + cfg["read"]["action"]],
            "action": cfg["read"].get("action"),
            "argsShape": json.dumps(cfg["read"].get("args", {}), ensure_ascii=False) if cfg["read"]["kind"] != "GET" else None,
            "concurrency": args.read_concurrency,
            "threads": args.read_concurrency,
            "pacingRatePerSecond": args.read_rate,
            "warmupRequests": max(0, args.warmup_read),
            **rsum,
        },
        "writeDryRun": {
            "endpoint": "POST /action/invoke",
            "action": wcfg["action"],
            "mode": "dry-run" if wcfg["expect"] == "DRY_RUN" else "dry-run-unsupported-rejection",
            "dryRun": True,
            "expect": wcfg["expect"],
            "writesExecuted": 0,
            "requestKeyPrefix": f"d3-perf-dry-{rprefix}",
            "concurrency": args.write_concurrency,
            "threads": args.write_concurrency,
            "pacingRatePerSecond": args.write_rate,
            "warmupRequests": max(0, args.warmup_write),
            "cleanupRequired": False,
            "cleanupNote": "dryRun 写闸门不落业务/幂等记录；写后已通过读接口条数前后比对验证零副作用",
            **wsum,
        },
        "writeReal": {
            "endpoint": "POST /action/invoke",
            "action": real_action,
            "mode": "real-write-transaction",
            "dryRun": False,
            "expect": "SUCCESS",
            "writesExecuted": expected_writes,
            "writePrefix": write_prefix,
            "actionSlo": {"p95_ms": real_slo["p95_ms"], "p99_ms": real_slo.get("p99_ms"),
                          "source": real_slo["source"]},
            "createdRowsBeforeCleanup": created_counts,
            "createdCountError": created_err,
            "cleanupRequired": True,
            "cleanup": cleanup,
            "cleanupNote": "真实写事务按本次运行唯一前缀落库，压测结束后删除业务行/调用单/Outbox/审计行，并复核该前缀剩余行数=0",
            "concurrency": args.write_concurrency,
            "threads": args.write_concurrency,
            "pacingRatePerSecond": args.write_rate,
            "warmupRequests": max(0, args.warmup_write),
            "note": real_cfg.get("note"),
            **rwsum,
        },
    }
    if sec_summary is not None:
        sc = cfg["secondaryWrite"]
        scenarios["aiNativeDryRun"] = {
            "endpoint": "POST /action/invoke", "action": sc["action"], "mode": "dry-run", "dryRun": True,
            "expect": sc["expect"], "writesExecuted": 0, "note": sc.get("note"),
            "concurrency": args.write_concurrency, "threads": args.write_concurrency,
            "warmupRequests": max(0, args.warmup_write), **sec_summary,
        }
    if sat_read is not None:
        scenarios["readSaturation"] = {
            "endpoints": valid_paths, "concurrency": args.saturation_read_concurrency,
            "threads": args.saturation_read_concurrency, "note": "较高并发容量保护探测，429 单独计入 capacityGuard429Count",
            **sat_read,
        }

    data_scale = {
        "readEndpoints": len(valid_paths),
        "readRequests": rsum["requests"],
        "readPerPathCounts": {p: v.get("itemCount") for p, v in counts_before.items()},
        "readPerPathTotals": {p: v.get("total") for p, v in counts_before.items()},
        "writeRequests": wsum["requests"],
        "writeRealRequests": rwsum["requests"],
        "dbTableRows": db_counts_before,
        "dbRowCountError": db_err,
        "realWriteCreatedRows": created_counts,
        "dataset": {
            "dbTables": {t: db_counts_before.get(t) for t in cfg["tables"]},
            "note": "dataScale 为压测时接口响应条数与业务表真实行数只读快照；真实写压测数据按唯一前缀创建并在结束前清理，未向业务库保留压测数据",
        },
        "note": "dataScale 为压测时数据库与接口真实数据规模快照；真实写事务按唯一前缀创建并在压测结束后清理",
    }

    evidence = {
        "task": task,
        "feature": cfg["feature"],
        "check": "D08_HTTP_PERF",
        "status": status,
        "executed": True,
        "executionKind": "real-http-measurement",
        "generatedAt": _now(),
        "startedAt": started_at,
        "target": {
            "baseUrl": args.base_url, "host": host, "port": port, "pid": pid,
            "serviceRestartedOrStopped": False,
            "note": f"仅对运行中的目标实例（{args.base_url}，pid={pid}）发起 HTTP 请求与进程采样；未重启/停止/杀进程",
        },
        "auth": auth_meta,
        "method": (
            "真实 HTTP 并发压测（线程内持久连接 + Bearer 鉴权，客户端匀速节流保证不超过平台 tier0 单用户配额 20 req/s）：读路径走 "
            + ("GET " + ",".join(cfg["read"].get("paths", [])) if cfg["read"]["kind"] == "GET"
               else "POST /action/invoke " + cfg["read"]["action"])
            + "；写路径包含 POST /action/invoke dryRun=true 写闸门（" + wcfg["action"] + "，expect=" + wcfg["expect"]
            + "）与真实写事务 dryRun=false（" + real_action + "，唯一前缀 " + write_prefix + "，压测后按前缀清理并复核读接口条数恢复基线）；"
            "资源由 win32 ctypes 周期采样进程 CPU/内存 + jcmd GC.heap_info"
        ),
        "preflight": {
            **read_probe_meta,
            "writeDryRunProbe": w_probe,
            "writeRealProbe": rw_probe,
            "countsBefore": counts_before,
            "countsAfter": counts_after,
            "readCountsUnchanged": counts_unchanged,
            "auditBefore": audit_before,
            "auditAfter": audit_after,
            "actuatorProbe": actuator_probe,
        },
        "dataScale": data_scale,
        # 顶层镜像（便于 collector / 验收器直接消费）
        "concurrency": args.read_concurrency,
        "requests": rsum["requests"],
        "errorCount": rsum["errorCount"],
        "errorRate": rsum["errorRate"],
        "successRate": round(1.0 - rsum["errorRate"], 6),
        "latencyMs": rsum["latencyMs"],
        "scenarios": scenarios,
        "resource": {
            **resource,
            "jvm": {
                "jcmdAvailable": "error" not in jvm_before,
                "heapInfoBefore": jvm_before,
                "heapInfoAfter": jvm_after,
            },
            "actuator": {
                "endpoint": "/actuator/metrics", "httpStatus": actuator_probe.get("httpStatus"),
                "available": bool(actuator_probe.get("ok")),
                "note": "actuator 受 basic auth 保护（401），未尝试绕过；资源指标使用本机进程采样 + jcmd",
            },
        },
        "slo": slo,
        "environment": {
            "os": os.name, "cpuCount": os.cpu_count(), "python": sys.version.split()[0],
            "httpClient": "http.client.HTTPConnection（线程内持久连接复用）", "latencyUnit": "ms",
        },
        "unverifiedScopes": [
            "未做 §13.1 要求的 5000 并发/长稳容量压测；本测量为局部并发（读 %d 线程 @ %.0f req/s / 写 %d 线程 @ %.0f req/s）真实 HTTP 压测；"
            "平台 L1/L2 容量保护按在线阶梯限制单用户 20 req/s 与 16 在途（tier0），超过会返回 429（已在 run 中如实计入 errorCount）"
            % (args.read_concurrency, args.read_rate, args.write_concurrency, args.write_rate),
            "真实写事务（dryRun=false，action=%s）使用本次运行唯一前缀执行并清理；覆盖真实落库/Outbox/调用单/审计，"
            "但不等价生产数据量/多租户并发下的写事务延迟；5000 并发方案见 ADR-010 与 scripts/ai-native/k6-d3-workflow-5000.js（需可控压测环境）"
            % real_action,
            "未采集数据库连接池/慢 SQL/缓存命中率；/actuator/metrics 鉴权不可用，JVM 仅采集 jcmd GC.heap_info 摘要",
            "数据规模快照见 dataScale.dbTableRows（真实写数据已清理）；若目标表为空则读延迟反映空结果路径",
        ],
        "notes": [
            "凭据仅在内存中读取使用，未写入脚本/日志/证据；证据仅记录 tokenLength 与登录状态",
            "写路径 dryRun 使用唯一 requestKey 前缀 %s，未创建业务/幂等记录" % rprefix,
            "真实写事务使用唯一前缀 %s（probe/warmup/measured 均带此前缀），压测后清理 deleted=%s，清理后 remaining=%s，读接口条数恢复基线=%s"
            % (write_prefix, cleanup.get("deleted"), cleanup.get("remaining"), counts_unchanged),
        ],
    }

    # Credential leak self-check
    serialized = json.dumps(evidence, ensure_ascii=False)
    env = H._parse_env_file(Path(args.env_file))
    secrets = [env.get("VITE_AUTO_LOGIN_PASSWORD"), env.get("VITE_AUTO_LOGIN_USERNAME"), token]
    for sec in secrets:
        if isinstance(sec, str) and len(sec) >= 3 and sec in serialized:
            print(f"[http-perf:{task}] error: credential leaked; aborting write", file=sys.stderr)
            return 2, None

    out_path = Path(args.out_dir) / f"{task}-http-perf.json"
    if not out_path.is_absolute():
        out_path = ROOT / out_path
    dump_json(out_path, evidence)

    print(
        "[http-perf:%s] status=%s read(n=%d,rps=%.1f,p50=%.1f,p95=%.1f,p99=%.1f,err=%d) "
        "writeDryRun(%s,expect=%s,n=%d,p95=%.1f,err=%d) writeReal(%s,n=%d,p95=%.1f,p99=%.1f,err=%d,created=%s,cleanup=%s) "
        "cpuAvg=%.1f%% wsAvg=%.0fMB sloMet=%s output=%s"
        % (
            task, status,
            rsum["requests"], rsum["throughputRps"] or 0.0, rsum["latencyMs"]["p50"] or 0.0,
            rsum["latencyMs"]["p95"] or 0.0, rsum["latencyMs"]["p99"] or 0.0, rsum["errorCount"],
            wcfg["action"], wcfg["expect"], wsum["requests"], wsum["latencyMs"]["p95"] or 0.0,
            wsum["errorCount"],
            real_action, rwsum["requests"], rwsum["latencyMs"]["p95"] or 0.0,
            rwsum["latencyMs"]["p99"] or 0.0, rwsum["errorCount"], business_created, cleanup.get("ok"),
            resource.get("processCpuPercentAvg") or 0.0,
            (resource.get("workingSetMB") or {}).get("avg") or 0.0,
            slo["sloMet"], _rel(out_path),
        )
    )
    return 0, evidence


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description="D3-01-01..04 真实 HTTP 层压测（8083）")
    parser.add_argument("--task", default="D3-01-04", help="D3-01-01|D3-01-02|D3-01-03|D3-01-04|all")
    parser.add_argument("--base-url", default="http://127.0.0.1:8083")
    parser.add_argument("--env-file", default=DEFAULT_ENV_FILE)
    parser.add_argument("--web-env-file", default=DEFAULT_WEB_ENV_FILE)
    parser.add_argument("--client-id", default=None)
    parser.add_argument("--pid", type=int, default=None)
    parser.add_argument("--out-dir", default=RAW_DIR)
    parser.add_argument("--read-concurrency", type=int, default=4)
    parser.add_argument("--read-requests", type=int, default=180)
    parser.add_argument("--read-rate", type=float, default=18.0,
                        help="客户端匀速节流 req/s；平台 tier0 单用户配额 20 req/s（burst=20）")
    parser.add_argument("--write-concurrency", type=int, default=4)
    parser.add_argument("--write-requests", type=int, default=60)
    parser.add_argument("--write-rate", type=float, default=15.0,
                        help="写 dryRun 客户端匀速节流 req/s；低于单用户配额 20 req/s")
    parser.add_argument("--saturation", action="store_true", help="额外做较高并发的容量保护探测")
    parser.add_argument("--saturation-read-concurrency", type=int, default=16)
    parser.add_argument("--saturation-read-requests", type=int, default=160)
    parser.add_argument("--warmup-read", type=int, default=16)
    parser.add_argument("--warmup-write", type=int, default=4)
    parser.add_argument("--timeout", type=float, default=15.0)
    parser.add_argument("--strict", action="store_true")
    args = parser.parse_args(argv)

    parsed = urlsplit(args.base_url)
    host = parsed.hostname or "127.0.0.1"
    port = parsed.port or 8083
    pid = args.pid or H._detect_pid(port)
    if pid is None or pid <= 0:
        print(f"[http-perf] error: no listening process on port {port}", file=sys.stderr)
        return 2
    token, auth_meta, login_err = H._login(
        host, port, Path(args.env_file), Path(args.web_env_file), args.timeout, args.client_id,
    )
    if login_err or not token:
        print(f"[http-perf] error: login failed: {login_err}", file=sys.stderr)
        return 2

    tasks = list(TASKS.keys()) if args.task == "all" else [args.task]
    if any(t not in TASKS for t in tasks):
        print("[http-perf] error: unknown task", file=sys.stderr)
        return 2
    failed = 0
    for task in tasks:
        rc, ev = _run_task(args, task, host, port, pid, token, auth_meta)
        if rc != 0 or ev is None:
            return rc or 2
        if ev.get("status") != "passed":
            failed += 1
    if args.strict and failed:
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
