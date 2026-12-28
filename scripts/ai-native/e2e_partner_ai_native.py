#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""伙伴域 PARTNER-INFO（D4-05-01）真实运行取证（20261226-chenweihua）。

真实调用（指向用 --base / OA_AI_BASE 指定的被测实例，管理员 + 探针普通用户）：
  - 4 个 L0 QUERY：partner.info.list / partner.info.detail / partner.info.stats / partner.admission.list
  - 2 个 L3 COMMAND：partner.admission.review / partner.info.status.transit
      首次 invoke → PENDING_CONFIRMATION（不落业务变更）→ POST /action/hitl/{id}/confirm APPROVE
      → 凭 confirmCode 重放 → SUCCESS；重复调用同 requestKey 走幂等重放（不重复写库/事件）
  - 经典 REST 对照：GET /partner/info/list、/partner/info/{id}、/partner/info/stats、
      /partner/admission/list 与 Action 结果逐项比对（E-PARITY）
  - 安全/权限边界：未登录/伪造令牌 401、agent=true 拒绝写动作、Schema 非法拒绝、
      L3 无确认码不得执行、非超管用户跨伙伴读/写被 PartnerScopeGuard 拒绝且库不变（E-SEC）
  - 真实 PostgreSQL 校验：fe_partner.status/roles、fe_partner_admission.status、fe_partner_change_log、
      sys_action_invocation、sys_event_outbox（业务事件 + 网关事件 event_id/correlation_id/payload，E-TRACE）
  - 并发生读压测冒烟（E-PERF）

探针行（伙伴/准入/变更流水/探针用户+角色/调用单/确认单/Outbox）取证后全部清理。

用法：
  先设置环境变量 OA_AI_BASE（或用 --base 传入），再运行：
  py scripts/ai-native/e2e_partner_ai_native.py --write
"""
from __future__ import annotations

import argparse
import json
import os
import statistics
import sys
import threading
import time
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import Any, Callable

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))
from runtime_base import EVIDENCE_BASE_LABEL, resolve_base  # noqa: E402

BASE = (os.environ.get("OA_AI_BASE") or "").rstrip("/")

CLIENT_ID = "428a8310cd442757ae699df5d894f051"
TENANT = "000000"
MENUS = [1992000000000009001, 1033, 12000, 12001, 12005, 12018, 12023]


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
            return {"http": r.status, "code": j.get("code"), "body": j,
                    "msg": j.get("msg") or j.get("message") or j.get("error")}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"raw": raw[:400]}
        return {"http": e.code, "code": j.get("code"), "body": j,
                "msg": j.get("msg") or j.get("message") or j.get("error") or raw[:200]}
    except Exception as e:  # noqa: BLE001
        return {"http": 0, "code": None, "body": {"error": f"{type(e).__name__}: {e}"}, "msg": str(e)}


def _login(username: str = "admin", password: str = "admin123") -> tuple[str | None, dict[str, Any]]:
    body = {"clientId": CLIENT_ID, "grantType": "password", "tenantId": TENANT,
            "username": username, "password": password}
    data = json.dumps(body).encode("utf-8")
    req = urllib.request.Request(BASE + "/auth/login", data=data,
                                 headers={"Content-Type": "application/json"}, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=10) as r:
            j = json.loads(r.read().decode("utf-8"))
            return (j.get("data") or {}).get("access_token"), j
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        return None, {"http": e.code, "raw": raw[:300]}


def _data(res: dict[str, Any]) -> dict[str, Any]:
    value = (res.get("body") or {}).get("data")
    return value if isinstance(value, dict) else {}


def _outcome(res: dict[str, Any]) -> dict[str, Any]:
    """Action Gateway 统一返回 R.ok(网关结果)：data 即网关结果对象。"""
    return _data(res)


def _invoke(token: str, action: str, args: dict, request_key: str,
            agent: bool = False, confirm_code: str | None = None,
            caller: str = "partner-e2e") -> dict[str, Any]:
    body: dict[str, Any] = {
        "action": action, "args": args, "requestKey": request_key,
        "caller": caller, "agent": agent, "dryRun": False,
    }
    if confirm_code:
        body["confirmCode"] = confirm_code
    return _http("POST", "/action/invoke", token, body)


def _confirm(token: str, hitl_id: Any) -> dict[str, Any]:
    return _http("POST", f"/action/hitl/{hitl_id}/confirm", token, {"decision": "APPROVE"})


def _norm(value: Any) -> Any:
    """把数值统一转字符串再比较：全局 Jackson 配置把 Long/数值序列化为字符串，两侧可能类型不同。"""
    if isinstance(value, dict):
        return {str(k): _norm(v) for k, v in value.items()}
    if isinstance(value, list):
        return [_norm(v) for v in value]
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)) and not isinstance(value, bool):
        return str(value)
    return value


class Probe:
    def __init__(self, conn, tag: str):
        self.conn = conn
        self.tag = tag
        base = 8200000000000000100 + (int(time.time()) % 1000) * 30
        self.p1 = base + 1           # 审核通过链路（auditing → qualified）
        self.adm1 = base + 2         # 准入申请（submitted，关联 p1）
        self.p2 = base + 3           # 审核驳回链路
        self.adm2 = base + 4
        self.p3 = base + 5           # 状态流转 auditing → qualified
        self.p_other = base + 6      # 探针用户不可见的伙伴（admin 归属）
        self.adm_other = base + 7    # 探针用户越权审核对象
        self.p_own = base + 8        # 探针用户自己的伙伴
        self.p_exited = base + 9     # exited 终态 → 非法流转测试
        self.user_id = base + 20     # 探针普通用户（非超管）
        self.role_id = base + 21     # 探针角色（仅授伙伴 6 权限 + action invoke + hitl confirm）
        self.keys: list[str] = []
        self.partner_ids: list[int] = []
        self.admission_ids: list[int] = []
        self.partner_nos: list[str] = []

    def _insert_partner(self, cur, pid: int, suffix: str, status: str, roles: list[dict],
                        owner_id: int, dept_id: int, now) -> None:
        no = f"PT-{self.tag}-{suffix}"
        self.partner_nos.append(no)
        cur.execute(
            "INSERT INTO fe_partner (id, partner_no, name, status, source, owner_id, owner_name, dept_id, dept_name, "
            "roles, tag_ids, category_ids, annual_amount, risk_score, del_flag, tenant_id, version, create_by, "
            "create_time, update_by, update_time) VALUES (%s,%s,%s,%s,'manual',%s,%s,%s,%s,%s,'[]','[]',0,0,'0',%s,0,"
            "'1',%s,'1',%s)",
            (pid, no, f"伙伴探针-{suffix}-{self.tag}", status, owner_id, f"owner-{owner_id}",
             dept_id, f"dept-{dept_id}", json.dumps(roles, ensure_ascii=False), TENANT, now, now))

    def _insert_admission(self, cur, aid: int, partner_id: int, partner_name: str, suffix: str, now) -> None:
        cur.execute(
            "INSERT INTO fe_partner_admission (id, admission_no, partner_id, partner_name, role_type, source, status, "
            "del_flag, tenant_id, version, create_by, create_time, update_by, update_time) "
            "VALUES (%s,%s,%s,%s,'supplier','manual','submitted','0',%s,0,'1',%s,'1',%s)",
            (aid, f"ADM-{self.tag}-{suffix}", partner_id, partner_name, TENANT, now, now))
        self.admission_ids.append(aid)

    def create(self) -> None:
        cur = self.conn.cursor()
        now = datetime.now()
        cur.execute("SELECT password FROM sys_user WHERE user_id = 1")
        row = cur.fetchone()
        admin_hash = row[0] if row else None
        if not admin_hash:
            raise RuntimeError("未找到 admin 用户密码哈希，无法创建探针用户")

        self._insert_partner(cur, self.p1, "p1", "auditing",
                             [{"type": "supplier", "grade": "B", "status": "suspended"}], 1, 103, now)
        self._insert_partner(cur, self.p2, "p2", "auditing",
                             [{"type": "supplier", "grade": "B", "status": "suspended"}], 1, 103, now)
        self._insert_partner(cur, self.p3, "p3", "auditing",
                             [{"type": "dealer", "grade": "B", "status": "suspended"}], 1, 103, now)
        self._insert_partner(cur, self.p_other, "other", "qualified",
                             [{"type": "supplier", "grade": "A", "status": "active"}], 1, 103, now)
        self._insert_partner(cur, self.p_own, "own", "qualified",
                             [{"type": "supplier", "grade": "B", "status": "active"}], self.user_id, 100, now)
        self._insert_partner(cur, self.p_exited, "exited", "exited",
                             [{"type": "supplier", "grade": "B", "status": "suspended"}], 1, 103, now)
        self.partner_ids = [self.p1, self.p2, self.p3, self.p_other, self.p_own, self.p_exited]

        self._insert_admission(cur, self.adm1, self.p1, f"伙伴探针-p1-{self.tag}", "a1", now)
        self._insert_admission(cur, self.adm2, self.p2, f"伙伴探针-p2-{self.tag}", "a2", now)
        self._insert_admission(cur, self.adm_other, self.p_other, f"伙伴探针-other-{self.tag}", "ao", now)

        cur.execute(
            "INSERT INTO sys_role (role_id, role_name, role_key, role_sort, status, data_scope, del_flag, "
            "create_time, update_time, remark) VALUES (%s,%s,%s,1,'0','5','0',%s,%s,%s)",
            (self.role_id, f"伙伴探针角色-{self.tag}", f"partner_probe_{self.tag}", now, now, "E2E 探针"))
        for menu_id in MENUS:
            cur.execute("INSERT INTO sys_role_menu (role_id, menu_id) VALUES (%s,%s)", (self.role_id, menu_id))
        cur.execute(
            "INSERT INTO sys_user (user_id, tenant_id, dept_id, user_name, nick_name, password, status, del_flag, "
            "create_dept, create_by, create_time, update_by, update_time, remark) "
            "VALUES (%s,%s,100,%s,%s,%s,'0','0',100,'1',%s,'1',%s,%s)",
            (self.user_id, TENANT, f"partner_probe_{self.tag}", f"伙伴探针用户{self.tag}", admin_hash,
             now, now, "D4-05-01 e2e 探针"))
        cur.execute("INSERT INTO sys_user_role (user_id, role_id) VALUES (%s,%s)", (self.user_id, self.role_id))
        self.conn.commit()

    def cleanup(self) -> dict[str, int]:
        try:
            self.conn.rollback()
        except Exception:  # noqa: BLE001
            pass
        cur = self.conn.cursor()
        deleted: dict[str, int] = {}
        keys = list(dict.fromkeys(self.keys))
        if keys:
            cur.execute("SELECT invocation_id FROM sys_action_invocation WHERE request_key = ANY(%s)", (keys,))
            inv_ids = [r[0] for r in cur.fetchall()]
            if inv_ids:
                cur.execute("DELETE FROM sys_action_hitl WHERE invocation_id = ANY(%s)", (inv_ids,))
                deleted["sys_action_hitl"] = cur.rowcount
            patterns = [f"%{k}%" for k in keys]
            cur.execute(
                "DELETE FROM sys_event_outbox WHERE correlation_id = ANY(%s) OR payload LIKE ANY(%s)",
                (keys, patterns))
            deleted["sys_event_outbox"] = cur.rowcount
            cur.execute("DELETE FROM sys_action_invocation WHERE request_key = ANY(%s)", (keys,))
            deleted["sys_action_invocation"] = cur.rowcount
        cur.execute("DELETE FROM fe_partner_change_log WHERE partner_id = ANY(%s)", (self.partner_ids,))
        deleted["fe_partner_change_log"] = cur.rowcount
        cur.execute("DELETE FROM fe_partner_admission WHERE id = ANY(%s)", (self.admission_ids,))
        deleted["fe_partner_admission"] = cur.rowcount
        cur.execute("DELETE FROM fe_partner WHERE id = ANY(%s)", (self.partner_ids,))
        deleted["fe_partner"] = cur.rowcount
        cur.execute("DELETE FROM sys_user_role WHERE user_id = %s", (self.user_id,))
        deleted["sys_user_role"] = cur.rowcount
        cur.execute("DELETE FROM sys_user WHERE user_id = %s", (self.user_id,))
        deleted["sys_user"] = cur.rowcount
        cur.execute("DELETE FROM sys_role_menu WHERE role_id = %s", (self.role_id,))
        deleted["sys_role_menu"] = cur.rowcount
        cur.execute("DELETE FROM sys_role WHERE role_id = %s", (self.role_id,))
        deleted["sys_role"] = cur.rowcount
        self.conn.commit()
        return deleted


def _row(conn, sql: str, params: tuple) -> Any:
    cur = conn.cursor()
    cur.execute(sql, params)
    return cur.fetchone()


def _partner_state(conn, pid: int) -> tuple[str | None, list[dict]]:
    r = _row(conn, "SELECT status, roles FROM fe_partner WHERE id = %s", (pid,))
    if not r:
        return None, []
    try:
        roles = json.loads(r[1] or "[]")
    except Exception:  # noqa: BLE001
        roles = []
    return r[0], roles if isinstance(roles, list) else []


def _role_status(roles: list[dict], role_type: str | None = None) -> str | None:
    for item in roles:
        if isinstance(item, dict) and (role_type is None or item.get("type") == role_type):
            return item.get("status")
    return None


def _change_log_count(conn, pid: int) -> int:
    r = _row(conn, "SELECT count(*) FROM fe_partner_change_log WHERE partner_id = %s", (pid,))
    return int(r[0]) if r else 0


def _write_flow(token: str, action: str, args: dict, key: str, conn,
                before_check: Callable[[], tuple[bool, str]],
                success_check: Callable[[dict[str, Any]], tuple[bool, str]]) -> dict[str, Any]:
    """一次 L3 写动作闭环：PENDING → 库不变 → APPROVE → 重放 → SUCCESS → 库校验。"""
    cases: list[dict[str, Any]] = []
    pending = _invoke(token, action, args, key)
    pd = _outcome(pending)
    hitl_id, confirm_code = pd.get("hitlId"), pd.get("confirmCode")
    cases.append({
        "name": f"{action}:pending_confirmation",
        "ok": pending.get("http") == 200 and pd.get("status") == "PENDING_CONFIRMATION"
              and bool(hitl_id) and bool(confirm_code) and pd.get("requiresHumanApproval") is True,
        "detail": f"http={pending.get('http')} code={pending.get('code')} status={pd.get('status')} "
                  f"hitlId={hitl_id} confirmCodePresent={bool(confirm_code)} "
                  f"requiresHumanApproval={pd.get('requiresHumanApproval')}",
    })
    pre_ok, pre_detail = before_check()
    cases.append({
        "name": f"{action}:no_mutation_before_confirm",
        "ok": pre_ok,
        "detail": pre_detail,
    })
    conf = _confirm(token, hitl_id)
    cd = _outcome(conf)
    cases.append({
        "name": f"{action}:hitl_approved",
        "ok": conf.get("code") == 200 and cd.get("state") == "APPROVED",
        "detail": f"code={conf.get('code')} state={cd.get('state')} hitlId={hitl_id}",
    })
    final = _invoke(token, action, args, key, confirm_code=confirm_code)
    fd = _outcome(final)
    success_ok, success_detail = success_check(fd)
    cases.append({
        "name": f"{action}:success_after_confirm",
        "ok": final.get("code") == 200 and fd.get("status") == "SUCCESS" and success_ok,
        "detail": f"code={final.get('code')} status={fd.get('status')} {success_detail}",
        "response": {"status": fd.get("status"), "invocationId": fd.get("invocationId"),
                     "eventsPublished": fd.get("eventsPublished"), "result": fd.get("result"),
                     "idempotentReplay": fd.get("idempotentReplay")},
    })
    return {"action": action, "requestKey": key, "args": args, "cases": cases,
            "pending": pd, "final": fd}


def _replay_check(token: str, action: str, args: dict, key: str, conn,
                  partner_ids: list[int], admission_ids: list[int]) -> list[dict[str, Any]]:
    """同 requestKey 重放：网关返回 idempotentReplay=true，库内不重复落流水/业务变更/事件。"""
    cases: list[dict[str, Any]] = []
    cl_before = sum(_change_log_count(conn, pid) for pid in partner_ids)
    out_before = _row(conn, "SELECT count(*) FROM sys_event_outbox WHERE payload LIKE %s",
                      (f"%{key}%",))[0]
    inv_before = _row(conn, "SELECT count(*) FROM sys_action_invocation WHERE request_key = %s", (key,))[0]
    res = _invoke(token, action, args, key)
    d = _outcome(res)
    cases.append({
        "name": f"{action}:idempotent_replay",
        "ok": res.get("code") == 200 and d.get("status") == "SUCCESS" and d.get("idempotentReplay") is True,
        "detail": f"code={res.get('code')} status={d.get('status')} idempotentReplay={d.get('idempotentReplay')} "
                  f"message={d.get('message')}",
    })
    cl_after = sum(_change_log_count(conn, pid) for pid in partner_ids)
    out_after = _row(conn, "SELECT count(*) FROM sys_event_outbox WHERE payload LIKE %s",
                     (f"%{key}%",))[0]
    inv_after = _row(conn, "SELECT count(*) FROM sys_action_invocation WHERE request_key = %s", (key,))[0]
    cases.append({
        "name": f"{action}:replay_no_duplicate_side_effects",
        "ok": cl_before == cl_after and out_before == out_after and inv_before == inv_after == 1,
        "detail": f"changeLog {cl_before}->{cl_after} outbox {out_before}->{out_after} "
                  f"invocation {inv_before}->{inv_after}",
    })
    return cases


def _perf_smoke(token: str, perf_keys: list[str], tag: str, total: int = 40, workers: int = 4) -> dict[str, Any]:
    """并发生读压测冒烟：走 /action/invoke 的 partner.info.list（L0 QUERY）。

    应用自带防刷限流（突发 >~20rps 会返回 429「操作过于频繁」），因此用全局节流把总速率
    控制在限流阈值内的 4 并发，测量真实接口延迟；429 说明限流保护生效而非性能缺陷。
    """
    args = {"scope": "all", "pageNum": 1, "pageSize": 20}
    for i in range(6):
        key = f"partner-perf-warm-{tag}-{i}"
        perf_keys.append(key)
        _invoke(token, "partner.info.list", args, key, caller="partner-perf")
        time.sleep(0.08)
    lat: list[float] = []
    errors: list[str] = []
    lock = threading.Lock()
    pace = threading.Lock()
    last = [0.0]
    min_interval = 0.07  # 全局 ~14rps，低于应用防刷限流阈值

    def worker(wid: int) -> None:
        base_idx = wid * (total // workers)
        for i in range(total // workers):
            idx = base_idx + i
            key = f"partner-perf-{tag}-{idx}"
            perf_keys.append(key)
            with pace:
                wait = min_interval - (time.perf_counter() - last[0])
                if wait > 0:
                    time.sleep(wait)
                last[0] = time.perf_counter()
            t0 = time.perf_counter()
            res = _invoke(token, "partner.info.list", args, key, caller="partner-perf")
            elapsed = (time.perf_counter() - t0) * 1000
            d = _outcome(res)
            ok = res.get("http") == 200 and res.get("code") == 200 and d.get("status") == "SUCCESS"
            with lock:
                lat.append(elapsed)
                if not ok:
                    errors.append(f"key={key} http={res.get('http')} code={res.get('code')} "
                                  f"status={d.get('status')} msg={res.get('msg')}")

    threads = [threading.Thread(target=worker, args=(w,)) for w in range(workers)]
    started = time.perf_counter()
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    wall_ms = (time.perf_counter() - started) * 1000
    lat_sorted = sorted(lat)

    def pct(p: float) -> float:
        if not lat_sorted:
            return 0.0
        idx = min(len(lat_sorted) - 1, int(round((len(lat_sorted) - 1) * p)))
        return round(lat_sorted[idx], 2)

    threshold_p95 = 1500.0
    stats = {
        "action": "partner.info.list",
        "concurrency": workers,
        "pacedIntervalMs": min_interval * 1000,
        "requests": total,
        "completed": len(lat),
        "errors": len(errors),
        "errorSamples": errors[:5],
        "wallMs": round(wall_ms, 2),
        "latencyMs": {
            "min": round(min(lat_sorted), 2) if lat_sorted else None,
            "avg": round(statistics.mean(lat_sorted), 2) if lat_sorted else None,
            "p50": pct(0.5),
            "p95": pct(0.95),
            "p99": pct(0.99),
            "max": round(max(lat_sorted), 2) if lat_sorted else None,
        },
        "thresholds": {"p95Ms": threshold_p95, "maxErrors": 0},
    }
    stats["status"] = "passed" if (len(errors) == 0 and len(lat) == total and pct(0.95) <= threshold_p95) else "failed"
    return stats


def main() -> int:
    parser = argparse.ArgumentParser(description="伙伴域 D4-05-01 真实运行取证")
    parser.add_argument("--base", default=None, help="被测后端地址（缺省读环境变量 OA_AI_BASE）")
    parser.add_argument("--write", action="store_true")
    args = parser.parse_args()
    global BASE
    BASE = resolve_base(args.base)

    tag = datetime.now().strftime("%m%d%H%M%S")
    admin_token, admin_login = _login()
    if not admin_token:
        print(f"[partner-e2e] admin 登录失败: {admin_login}")
        return 1
    conn = _db()
    probe = Probe(conn, tag)
    out: dict[str, Any] = {"task": "D4-05-01", "base": EVIDENCE_BASE_LABEL, "measuredAt": _now(), "tag": tag}
    try:
        probe.create()
        keys = probe.keys
        # ---------- 安全：未登录 / 伪造令牌（HTTP 401） ----------
        sec_cases: list[dict[str, Any]] = []
        args_list = {"scope": "all", "pageNum": 1, "pageSize": 20}
        no_token = _http("POST", "/action/invoke", None,
                         {"action": "partner.info.list", "args": args_list,
                          "requestKey": f"partner-sec-notoken-{tag}", "caller": "partner-e2e"})
        sec_cases.append({
            "name": "unauthenticated_invoke_401",
            "ok": no_token.get("http") == 401,
            "detail": f"http={no_token.get('http')} code={no_token.get('code')}",
        })
        forged = _invoke("forged-token-d4", "partner.info.list", args_list, f"partner-sec-forged-{tag}")
        sec_cases.append({
            "name": "forged_token_invoke_401",
            "ok": forged.get("http") == 401,
            "detail": f"http={forged.get('http')} code={forged.get('code')}",
        })

        # ---------- 4 个 L0 读动作（真实 HTTP）+ 经典 REST parity ----------
        read_keys = {
            "list": f"partner-read-list-{tag}",
            "detail": f"partner-read-detail-{tag}",
            "stats": f"partner-read-stats-{tag}",
            "admission": f"partner-read-admission-{tag}",
        }
        keys.extend(read_keys.values())
        parity_cases: list[dict[str, Any]] = []
        parity_details: dict[str, Any] = {}

        classic_list = _http("GET", "/partner/info/list?pageNum=1&pageSize=200&scope=all", admin_token)
        action_list = _invoke(admin_token, "partner.info.list",
                              {"scope": "all", "pageNum": 1, "pageSize": 200}, read_keys["list"])
        cl_rows = (classic_list.get("body") or {}).get("rows") or []
        al_result = _outcome(action_list).get("result") or {}
        al_items = al_result.get("items") or []
        cl_ids = sorted(str(r.get("id")) for r in cl_rows if isinstance(r, dict))
        al_ids = sorted(str(r.get("id")) for r in al_items if isinstance(r, dict))
        parity_cases.append({
            "name": "partner.info.list:classic_vs_action",
            "ok": classic_list.get("code") == 200 and _outcome(action_list).get("status") == "SUCCESS"
                  and cl_ids == al_ids and str((classic_list.get("body") or {}).get("total")) == str(al_result.get("count")),
            "detail": f"classicTotal={((classic_list.get('body') or {}).get('total'))} actionCount={al_result.get('count')} "
                      f"classicIds={len(cl_ids)} actionIds={len(al_ids)} sameIds={cl_ids == al_ids}",
        })
        parity_details["list"] = {"classicCount": len(cl_ids), "actionCount": len(al_ids),
                                  "sampleIds": cl_ids[:3]}

        classic_detail = _http("GET", f"/partner/info/{probe.p1}", admin_token)
        action_detail = _invoke(admin_token, "partner.info.detail", {"id": probe.p1}, read_keys["detail"])
        cd = (classic_detail.get("body") or {}).get("data") or {}
        ad = ((_outcome(action_detail).get("result") or {}).get("partner") or {})
        parity_cases.append({
            "name": "partner.info.detail:classic_vs_action",
            "ok": classic_detail.get("code") == 200 and _outcome(action_detail).get("status") == "SUCCESS"
                  and _norm(cd) == _norm(ad),
            "detail": f"id={probe.p1} classicName={cd.get('name')} actionName={ad.get('name')} "
                      f"classicStatus={cd.get('status')} actionStatus={ad.get('status')} exactEqual={_norm(cd) == _norm(ad)}",
        })

        classic_stats = _http("GET", "/partner/info/stats?scope=all", admin_token)
        action_stats = _invoke(admin_token, "partner.info.stats", {"scope": "all"}, read_keys["stats"])
        cs = (classic_stats.get("body") or {}).get("data") or {}
        as_ = ((_outcome(action_stats).get("result") or {}).get("data") or {})
        parity_cases.append({
            "name": "partner.info.stats:classic_vs_action",
            "ok": classic_stats.get("code") == 200 and _outcome(action_stats).get("status") == "SUCCESS"
                  and _norm(cs) == _norm(as_),
            "detail": f"classic={json.dumps(_norm(cs), ensure_ascii=False)[:200]} "
                      f"action={json.dumps(_norm(as_), ensure_ascii=False)[:200]} exactEqual={_norm(cs) == _norm(as_)}",
        })

        classic_adm = _http("GET", "/partner/admission/list?pageNum=1&pageSize=200&scope=all", admin_token)
        action_adm = _invoke(admin_token, "partner.admission.list",
                             {"scope": "all", "pageNum": 1, "pageSize": 200}, read_keys["admission"])
        cadm_rows = (classic_adm.get("body") or {}).get("rows") or []
        aadm_result = _outcome(action_adm).get("result") or {}
        aadm_items = aadm_result.get("items") or []
        cadm_ids = sorted(str(r.get("id")) for r in cadm_rows if isinstance(r, dict))
        aadm_ids = sorted(str(r.get("id")) for r in aadm_items if isinstance(r, dict))
        parity_cases.append({
            "name": "partner.admission.list:classic_vs_action",
            "ok": classic_adm.get("code") == 200 and _outcome(action_adm).get("status") == "SUCCESS"
                  and cadm_ids == aadm_ids and str((classic_adm.get("body") or {}).get("total")) == str(aadm_result.get("count")),
            "detail": f"classicTotal={((classic_adm.get('body') or {}).get('total'))} actionCount={aadm_result.get('count')} "
                      f"sameIds={cadm_ids == aadm_ids}",
        })
        parity_details["admission"] = {"classicCount": len(cadm_ids), "actionCount": len(aadm_ids)}
        out["parity"] = {
            "task": "D4-05-01", "check": "E-PARITY", "status": "passed" if all(c["ok"] for c in parity_cases) else "failed",
            "measuredAt": _now(), "base": EVIDENCE_BASE_LABEL, "cases": parity_cases,
            "totalCases": len(parity_cases), "passedCases": sum(1 for c in parity_cases if c["ok"]),
            "details": parity_details,
            "measurement": "经典 REST（/partner/info/list、/partner/info/{id}、/partner/info/stats、/partner/admission/list）"
                           "与 Action Gateway 同参调用结果逐项比对（id 集、total/count、详情与统计字段归一化后完全相等）",
        }

        # ---------- agent=true：读动作允许（agent_allowed=true）；写动作拒绝 ----------
        agent_read_key = f"partner-sec-agent-read-{tag}"
        keys.append(agent_read_key)
        agent_read = _invoke(admin_token, "partner.info.list", args_list, agent_read_key, agent=True)
        ad_rd = _outcome(agent_read)
        sec_cases.append({
            "name": "agent_allowed_read_query",
            "ok": agent_read.get("code") == 200 and ad_rd.get("status") == "SUCCESS",
            "detail": f"code={agent_read.get('code')} status={ad_rd.get('status')} action=partner.info.list",
        })
        agent_write_key = f"partner-sec-agent-write-{tag}"
        keys.append(agent_write_key)
        agent_write = _invoke(admin_token, "partner.admission.review",
                              {"id": probe.adm1, "approved": True, "opinion": "agent 不应自动执行",
                               "requestKey": agent_write_key},
                              agent_write_key, agent=True)
        aw = _outcome(agent_write)
        sec_cases.append({
            "name": "agent_forbidden_write_command",
            "ok": aw.get("status") == "FAILED" and aw.get("code") == "ACTION_AGENT_FORBIDDEN",
            "detail": f"code={agent_write.get('code')} status={aw.get('status')} denyCode={aw.get('code')} "
                      f"message={aw.get('message')}",
        })

        # ---------- Schema 非法：缺 opinion / status 非法枚举 ----------
        schema_missing_key = f"partner-sec-schema-missing-{tag}"
        keys.append(schema_missing_key)
        schema_missing = _invoke(admin_token, "partner.admission.review",
                                 {"id": probe.adm1, "approved": True, "requestKey": schema_missing_key},
                                 schema_missing_key)
        sm = _outcome(schema_missing)
        sec_cases.append({
            "name": "schema_reject_missing_required_opinion",
            "ok": sm.get("status") == "FAILED" and sm.get("code") in ("ACTION_INPUT_INVALID", "ACTION_SCHEMA_INVALID"),
            "detail": f"status={sm.get('status')} denyCode={sm.get('code')} message={str(sm.get('message'))[:160]}",
        })
        schema_enum_key = f"partner-sec-schema-enum-{tag}"
        keys.append(schema_enum_key)
        schema_enum = _invoke(admin_token, "partner.info.status.transit",
                              {"id": probe.p3, "status": "not_a_status", "reason": "非法枚举探针",
                               "requestKey": schema_enum_key},
                              schema_enum_key)
        se = _outcome(schema_enum)
        sec_cases.append({
            "name": "schema_reject_invalid_status_enum",
            "ok": se.get("status") == "FAILED" and se.get("code") in ("ACTION_INPUT_INVALID", "ACTION_SCHEMA_INVALID"),
            "detail": f"status={se.get('status')} denyCode={se.get('code')} message={str(se.get('message'))[:160]}",
        })

        # ---------- 探针普通用户登录 + 跨伙伴隔离（E-SEC） ----------
        probe_user_token, probe_login = _login(f"partner_probe_{tag}", "admin123")
        sec_cases.append({
            "name": "probe_non_admin_login",
            "ok": bool(probe_user_token),
            "detail": f"userId={probe.user_id} loginCode={(probe_login or {}).get('code')} "
                      f"msg={(probe_login or {}).get('msg')}",
        })
        pu = probe_user_token or "invalid"
        own_key = f"partner-sec-own-detail-{tag}"
        other_key = f"partner-sec-other-detail-{tag}"
        keys.extend([own_key, other_key])
        own_res = _invoke(pu, "partner.info.detail", {"id": probe.p_own}, own_key, caller="partner-probe-user")
        od = _outcome(own_res)
        own_partner = (od.get("result") or {}).get("partner") or {}
        sec_cases.append({
            "name": "scope_own_partner_detail_allowed",
            "ok": own_res.get("code") == 200 and od.get("status") == "SUCCESS"
                  and str(own_partner.get("id")) == str(probe.p_own),
            "detail": f"status={od.get('status')} partnerId={own_partner.get('id')}",
        })
        other_res = _invoke(pu, "partner.info.detail", {"id": probe.p_other}, other_key, caller="partner-probe-user")
        other_data = _data(other_res)
        other_msg = str(other_res.get("msg") or other_data.get("message") or "")
        other_denied = other_res.get("http") != 200 or other_res.get("code") != 200 or (
            isinstance(other_data, dict) and other_data.get("status") == "FAILED")
        sec_cases.append({
            "name": "cross_partner_detail_denied",
            "ok": other_denied and ("没有权限" in other_msg or "伙伴" in other_msg) and not other_data.get("result"),
            "detail": f"http={other_res.get('http')} code={other_res.get('code')} msg={other_msg[:120]} leakedResult={bool(other_data.get('result'))}",
        })
        # 探针用户 scope=all 被降级为 mine，只能看到自己的伙伴
        list_key = f"partner-sec-probe-list-{tag}"
        keys.append(list_key)
        probe_list = _invoke(pu, "partner.info.list", {"scope": "all", "pageNum": 1, "pageSize": 200},
                             list_key, caller="partner-probe-user")
        pl = _outcome(probe_list)
        pl_items = (pl.get("result") or {}).get("items") or []
        pl_ids = {str(x.get("id")) for x in pl_items if isinstance(x, dict)}
        sec_cases.append({
            "name": "scope_all_downgraded_to_mine_for_non_admin",
            "ok": pl.get("status") == "SUCCESS" and str(probe.p_own) in pl_ids and str(probe.p_other) not in pl_ids,
            "detail": f"items={len(pl_ids)} ownVisible={str(probe.p_own) in pl_ids} otherVisible={str(probe.p_other) in pl_ids}",
        })
        # 探针用户跨伙伴写（审核他人伙伴的准入）→ 确认后领域守卫拒绝且库不变
        cross_key = f"partner-sec-cross-review-{tag}"
        keys.append(cross_key)
        cross_args = {"id": probe.adm_other, "approved": True, "opinion": "越权审核探针", "requestKey": cross_key}
        cross_pending = _invoke(pu, "partner.admission.review", cross_args, cross_key, caller="partner-probe-user")
        cpd = _outcome(cross_pending)
        cross_hitl, cross_code = cpd.get("hitlId"), cpd.get("confirmCode")
        cross_conf = _confirm(pu, cross_hitl) if cross_hitl else {}
        cross_final = _invoke(pu, "partner.admission.review", cross_args, cross_key,
                              confirm_code=cross_code, caller="partner-probe-user")
        cf_data = _data(cross_final)
        cf_msg = str(cross_final.get("msg") or cf_data.get("message") or "")
        adm_state = _row(conn, "SELECT status FROM fe_partner_admission WHERE id = %s", (probe.adm_other,))[0]
        p_other_state, _ = _partner_state(conn, probe.p_other)
        sec_cases.append({
            "name": "cross_partner_write_denied_and_no_mutation",
            "ok": bool(cross_hitl) and (cross_conf or {}).get("code") == 200
                  and cross_final.get("code") != 200
                  and "没有权限" in cf_msg
                  and adm_state == "submitted" and p_other_state == "qualified",
            "detail": f"pendingHitl={bool(cross_hitl)} confirmCode={(cross_conf or {}).get('code')} "
                      f"finalCode={cross_final.get('code')} msg={cf_msg[:100]} "
                      f"admissionStatus={adm_state} partnerStatus={p_other_state}",
        })

        # ---------- 写动作闭环（L3 HITL + 幂等 + 真实库状态） ----------
        write_flows: list[dict[str, Any]] = []

        # 1) 准入审核通过：adm1 submitted → approved；p1 auditing → qualified + supplier active + change_log
        k1 = f"partner-review-approve-{tag}"
        keys.append(k1)
        args1 = {"id": probe.adm1, "approved": True, "opinion": "资料齐全，同意准入（E2E 探针）", "requestKey": k1}

        def before1() -> tuple[bool, str]:
            a = _row(conn, "SELECT status FROM fe_partner_admission WHERE id = %s", (probe.adm1,))[0]
            st, roles = _partner_state(conn, probe.p1)
            return a == "submitted" and st == "auditing" and _role_status(roles) == "suspended", \
                f"admission={a} partner={st} role={_role_status(roles)}"

        def after1(fd: dict[str, Any]) -> tuple[bool, str]:
            r = fd.get("result") or {}
            a = _row(conn, "SELECT status FROM fe_partner_admission WHERE id = %s", (probe.adm1,))[0]
            st, roles = _partner_state(conn, probe.p1)
            return (r.get("decision") == "approved" and a == "approved" and st == "qualified"
                    and _role_status(roles, "supplier") == "active",
                    f"decision={r.get('decision')} admission={a} partner={st} role={_role_status(roles, 'supplier')}")

        flow1 = _write_flow(admin_token, "partner.admission.review", args1, k1, conn, before1, after1)
        flow1["cases"].extend(_replay_check(admin_token, "partner.admission.review", args1, k1, conn,
                                            [probe.p1], [probe.adm1]))
        write_flows.append(flow1)

        # 2) 准入审核驳回：adm2 submitted → rejected；p2 保持 auditing，不写 change_log
        k2 = f"partner-review-reject-{tag}"
        keys.append(k2)
        args2 = {"id": probe.adm2, "approved": False, "opinion": "资质材料不足，驳回（E2E 探针）", "requestKey": k2}

        def before2() -> tuple[bool, str]:
            a = _row(conn, "SELECT status FROM fe_partner_admission WHERE id = %s", (probe.adm2,))[0]
            st, _ = _partner_state(conn, probe.p2)
            return a == "submitted" and st == "auditing", f"admission={a} partner={st}"

        def after2(fd: dict[str, Any]) -> tuple[bool, str]:
            r = fd.get("result") or {}
            a = _row(conn, "SELECT status FROM fe_partner_admission WHERE id = %s", (probe.adm2,))[0]
            st, _ = _partner_state(conn, probe.p2)
            logs = _change_log_count(conn, probe.p2)
            return r.get("decision") == "rejected" and a == "rejected" and st == "auditing" and logs == 0, \
                f"decision={r.get('decision')} admission={a} partner={st} changeLogs={logs}"

        flow2 = _write_flow(admin_token, "partner.admission.review", args2, k2, conn, before2, after2)
        write_flows.append(flow2)

        # 3) 状态流转 auditing → qualified：p3 角色 dealer 由 suspended → active + change_log
        k3 = f"partner-transit-qualified-{tag}"
        keys.append(k3)
        args3 = {"id": probe.p3, "status": "qualified", "reason": "准入资质复核通过（E2E 探针）", "requestKey": k3}

        def before3() -> tuple[bool, str]:
            st, roles = _partner_state(conn, probe.p3)
            return st == "auditing" and _role_status(roles) == "suspended", \
                f"partner={st} role={_role_status(roles)}"

        def after3(fd: dict[str, Any]) -> tuple[bool, str]:
            r = fd.get("result") or {}
            st, roles = _partner_state(conn, probe.p3)
            return r.get("status") == "qualified" and st == "qualified" and _role_status(roles, "dealer") == "active", \
                f"partner={st} role={_role_status(roles, 'dealer')}"

        flow3 = _write_flow(admin_token, "partner.info.status.transit", args3, k3, conn, before3, after3)
        write_flows.append(flow3)

        # 4) 状态流转 qualified → frozen（p1，必须带 reasonCode）：角色 supplier active → suspended
        k4 = f"partner-transit-frozen-{tag}"
        keys.append(k4)
        args4 = {"id": probe.p1, "status": "frozen", "reason": "合规复核临时冻结（E2E 探针）",
                 "reasonCode": "compliance_frozen", "requestKey": k4}

        def before4() -> tuple[bool, str]:
            st, roles = _partner_state(conn, probe.p1)
            return st == "qualified" and _role_status(roles) == "active", \
                f"partner={st} role={_role_status(roles)}"

        def after4(fd: dict[str, Any]) -> tuple[bool, str]:
            r = fd.get("result") or {}
            st, roles = _partner_state(conn, probe.p1)
            return (r.get("status") == "frozen" and r.get("reasonCode") == "compliance_frozen"
                    and st == "frozen" and _role_status(roles, "supplier") == "suspended"), \
                f"partner={st} role={_role_status(roles, 'supplier')} reasonCode={r.get('reasonCode')}"

        flow4 = _write_flow(admin_token, "partner.info.status.transit", args4, k4, conn, before4, after4)
        write_flows.append(flow4)

        # 5) 非法状态流转：p_exited（exited 终态）→ qualified 必须被领域状态机拒绝，库不变
        k5 = f"partner-transit-invalid-{tag}"
        keys.append(k5)
        args5 = {"id": probe.p_exited, "status": "qualified", "reason": "非法流转探针", "requestKey": k5}
        pending5 = _invoke(admin_token, "partner.info.status.transit", args5, k5)
        p5d = _outcome(pending5)
        hitl5, code5 = p5d.get("hitlId"), p5d.get("confirmCode")
        conf5 = _confirm(admin_token, hitl5) if hitl5 else {}
        final5 = _invoke(admin_token, "partner.info.status.transit", args5, k5, confirm_code=code5)
        st5, _ = _partner_state(conn, probe.p_exited)
        final5_msg = str(final5.get("msg") or _data(final5).get("message") or "")
        write_flows.append({
            "action": "partner.info.status.transit", "requestKey": k5, "args": args5, "expect": "domain_reject",
            "cases": [
                {"name": "invalid_transition:pending_confirmation",
                 "ok": pending5.get("http") == 200 and p5d.get("status") == "PENDING_CONFIRMATION" and bool(hitl5) and bool(code5),
                 "detail": f"status={p5d.get('status')} hitlId={hitl5} confirmCodePresent={bool(code5)}"},
                {"name": "invalid_transition:hitl_approved",
                 "ok": (conf5 or {}).get("code") == 200 and _outcome(conf5 or {}).get("state") == "APPROVED",
                 "detail": f"state={_outcome(conf5 or {}).get('state')}"},
                {"name": "invalid_transition:domain_rule_rejected",
                 "ok": final5.get("code") != 200 and "不允许从" in final5_msg and st5 == "exited",
                 "detail": f"code={final5.get('code')} msg={final5_msg[:120]} partnerStatus={st5}"},
            ],
            "final": _data(final5),
        })

        # ---------- 真实 PostgreSQL 汇总校验 ----------
        db_checks: list[dict[str, Any]] = []
        # 变更流水：p1 计 2 条（审核通过 + 冻结），p2 0 条，p3 1 条
        p1_logs = _change_log_count(conn, probe.p1)
        p2_logs = _change_log_count(conn, probe.p2)
        p3_logs = _change_log_count(conn, probe.p3)
        db_checks.append({
            "name": "change_log_rows_by_partner",
            "ok": p1_logs == 2 and p2_logs == 0 and p3_logs == 1,
            "detail": f"p1={p1_logs} (审核通过1+冻结1) p2={p2_logs} p3={p3_logs}",
        })
        inv_rows = []
        cur = conn.cursor()
        cur.execute(
            "SELECT request_key, action_code, status, caller FROM sys_action_invocation "
            "WHERE request_key = ANY(%s) ORDER BY invocation_id", (keys,))
        inv_rows = cur.fetchall()
        inv_success = {r[0] for r in inv_rows if r[2] == "SUCCESS"}
        success_keys = [k1, k2, k3, k4, read_keys["list"], read_keys["detail"], read_keys["stats"],
                        read_keys["admission"]]
        db_checks.append({
            "name": "invocation_records_success",
            "ok": all(k in inv_success for k in success_keys),
            "detail": f"successKeys={len(inv_success)} totalRows={len(inv_rows)} "
                      f"missing={[k for k in success_keys if k not in inv_success]}",
        })
        # 校验失败请求的调用单被如实记为 FAILED（不伪造 SUCCESS）
        failed_keys = {r[0] for r in inv_rows if r[2] == "FAILED"}
        db_checks.append({
            "name": "failed_invocations_recorded_as_failed",
            "ok": k5 in failed_keys,
            "detail": f"failedKeys={sorted(failed_keys)[:8]} invalidTransitFailed={k5 in failed_keys}",
        })

        # ---------- Outbox 事件（E-TRACE） ----------
        cur.execute(
            "SELECT outbox_id, event_id, event_type, correlation_id, payload, aggregate_type, aggregate_id "
            "FROM sys_event_outbox WHERE tenant_id = %s AND (correlation_id = ANY(%s) OR payload LIKE ANY(%s)) "
            "ORDER BY outbox_id", (TENANT, keys, [f"%{k}%" for k in (k1, k2, k3, k4)]))
        outbox_rows = cur.fetchall()
        outbox_events: list[dict[str, Any]] = []
        for oid, ev_id, ev_type, corr, payload, agg_type, agg_id in outbox_rows:
            try:
                p = json.loads(payload) if isinstance(payload, str) else payload
            except Exception:  # noqa: BLE001
                p = {}
            body = p.get("body") if isinstance(p, dict) and isinstance(p.get("body"), dict) else {}
            outbox_events.append({
                "outboxId": oid, "eventId": ev_id, "eventType": ev_type, "correlationId": corr,
                "aggregateType": agg_type, "aggregateId": agg_id,
                "kind": "business" if body else "gateway",
                "payloadRequestKey": (body.get("requestKey") if body else p.get("requestKey")),
                "payloadAction": p.get("action"),
                "payloadCaller": p.get("caller"),
                "payloadTenantId": p.get("tenantId"),
            })
        expected_events = [
            (k1, "PartnerAdmissionReviewed"),
            (k2, "PartnerAdmissionReviewed"),
            (k3, "PartnerStatusTransited"),
            (k4, "PartnerStatusTransited"),
        ]
        event_match: list[dict[str, Any]] = []
        for key, ev_type in expected_events:
            gw = [e for e in outbox_events if e["correlationId"] == key and e["eventType"] == ev_type
                  and e["kind"] == "gateway" and e["payloadRequestKey"] == key and e["eventId"]]
            biz = [e for e in outbox_events if e["kind"] == "business" and e["eventType"] == ev_type
                   and e["payloadRequestKey"] == key and e["correlationId"] != key]
            event_match.append({
                "requestKey": key, "eventType": ev_type,
                "gatewayEvent": gw[0] if gw else None,
                "businessEvent": biz[0] if biz else None,
                "ok": len(gw) == 1 and len(biz) == 1,
            })
        event_ids = [e["eventId"] for e in outbox_events if e["eventId"]]
        trace_ok = all(m["ok"] for m in event_match) and len(event_ids) == len(set(event_ids))
        out["trace"] = {
            "task": "D4-05-01", "check": "E-TRACE", "status": "passed" if trace_ok else "failed",
            "measuredAt": _now(), "base": EVIDENCE_BASE_LABEL,
            "outboxTable": "sys_event_outbox",
            "events": outbox_events,
            "eventMatch": event_match,
            "matchedKeys": sum(1 for m in event_match if m["ok"]),
            "totalKeys": len(event_match),
            "uniqueEventIds": len(set(event_ids)) == len(event_ids),
            "measurement": "每个 L3 写动作核实两条 sys_event_outbox 记录：业务事件（PartnerActionService.appendEvent，"
                           "payload.body.requestKey 匹配）与网关事件（event_id、correlation_id=requestKey、eventType 匹配）",
        }
        db_checks.append({
            "name": "outbox_gateway_and_business_events_matched",
            "ok": trace_ok,
            "detail": f"matched={out['trace']['matchedKeys']}/{out['trace']['totalKeys']} "
                      f"uniqueEventIds={len(set(event_ids))}/{len(event_ids)} totalOutboxRows={len(outbox_events)}",
        })

        all_write_cases = [c for wf in write_flows for c in wf["cases"]]
        e2e_ok = all(c["ok"] for c in all_write_cases) and all(c["ok"] for c in db_checks)
        out["e2e"] = {
            "task": "D4-05-01", "check": "E2E", "status": "passed" if e2e_ok else "failed",
            "measuredAt": _now(), "base": EVIDENCE_BASE_LABEL,
            "probe": {"p1": probe.p1, "adm1": probe.adm1, "p2": probe.p2, "adm2": probe.adm2,
                      "p3": probe.p3, "p_exited": probe.p_exited, "p_other": probe.p_other,
                      "adm_other": probe.adm_other, "p_own": probe.p_own,
                      "probeUserId": probe.user_id, "probeRoleId": probe.role_id},
            "writeFlows": write_flows,
            "dbChecks": db_checks,
            "cases": all_write_cases + db_checks,
            "totalCases": len(all_write_cases) + len(db_checks),
            "passedCases": sum(1 for c in all_write_cases + db_checks if c["ok"]),
            "measurement": "真实 HTTP 调用 6 个伙伴 Action（4 读 + 2 写，写动作经 HITL 确认后凭 confirmCode 重放），"
                           "并对真实 PostgreSQL 校验准入状态、伙伴主档状态与角色启停、变更流水、调用单与 Outbox 业务/网关事件",
        }

        # ---------- E-SEC ----------
        out["sec"] = {
            "task": "D4-05-01", "check": "E-SEC", "status": "passed" if all(c["ok"] for c in sec_cases) else "failed",
            "measuredAt": _now(), "base": EVIDENCE_BASE_LABEL, "cases": sec_cases,
            "totalCases": len(sec_cases), "passedCases": sum(1 for c in sec_cases if c["ok"]),
            "measurement": "真实 HTTP 安全边界用例：未登录/伪造令牌 401、agent=true 禁止写动作、Schema 缺必填/非法枚举拒绝、"
                           "非超管探针用户跨伙伴读/写被 PartnerScopeGuard 拒绝且库不变、scope=all 对非超管降级为 mine",
        }

        # ---------- E-PERF（并发读压测冒烟） ----------
        perf_keys: list[str] = []
        perf = _perf_smoke(admin_token, perf_keys, tag)
        keys.extend(perf_keys)
        perf["task"] = "D4-05-01"
        perf["check"] = "E-PERF"
        perf["measuredAt"] = _now()
        perf["base"] = EVIDENCE_BASE_LABEL
        perf["measurement"] = "4 并发 × 10 次 /action/invoke partner.info.list（L0 QUERY）真实 HTTP 延迟测量；" \
                              "预热 6 次不计入；按 70ms 间隔全局节流（~14rps，低于应用防刷限流阈值，避免 429）；" \
                              "阈值 p95 ≤ 1500ms 且 0 错误"
        out["perf"] = perf

        # ---------- 汇总 ----------
        sections = [out["e2e"], out["parity"], out["sec"], out["trace"], out["perf"]]
        out["sections"] = {s["check"]: {"status": s["status"]} for s in sections}
        out["status"] = "passed" if all(s["status"] == "passed" for s in sections) else "failed"
        out["measurement"] = ("D4-05-01 伙伴域 PARTNER-INFO 真实运行取证：6 个 Action 真实调用（4 读 + 2 L3 写走 HITL 确认重放）、"
                              "经典 REST 对照、安全边界、Outbox 业务/网关事件与并发读压测冒烟")
    except Exception as e:  # noqa: BLE001
        import traceback
        out["error"] = f"{type(e).__name__}: {e}"
        out["traceback"] = traceback.format_exc()[-1500:]
        out["status"] = "failed"
    finally:
        try:
            out["cleanup"] = probe.cleanup()
        except Exception as ce:  # noqa: BLE001
            out["cleanupError"] = f"{type(ce).__name__}: {ce}"
        conn.close()

    if args.write:
        ev = ROOT / "evidence" / "D4-05-01"
        ev.mkdir(parents=True, exist_ok=True)
        files = {"e_e2e.json": out.get("e2e"), "e_parity.json": out.get("parity"),
                 "e_sec.json": out.get("sec"), "e_trace.json": out.get("trace"), "e_perf.json": out.get("perf")}
        for name, payload in files.items():
            if isinstance(payload, dict):
                payload["cleanup"] = out.get("cleanup")
                payload["probeTag"] = tag
                (ev / name).write_text(json.dumps(payload, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        (ev / "e_partner_runtime.json").write_text(
            json.dumps({k: v for k, v in out.items() if k not in ("e2e", "parity", "sec", "trace", "perf")},
                       ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    print(f"[partner-e2e] status={out.get('status')} sections={out.get('sections')} cleanup={out.get('cleanup')}")
    if out.get("error"):
        print("  ERROR:", out["error"])
        print(out.get("traceback", "")[-800:])
    for sec_name in ("e2e", "parity", "sec", "perf"):
        sec_obj = out.get(sec_name) or {}
        for c in (sec_obj.get("cases") or []):
            if not c.get("ok"):
                print(f"  FAIL[{sec_name}]", c.get("name"), c.get("detail"))
        if sec_name == "perf" and sec_obj.get("status") != "passed":
            print("  FAIL[perf]", sec_obj.get("latencyMs"), "errors=", sec_obj.get("errors"))
    return 0 if out.get("status") == "passed" else 1


if __name__ == "__main__":
    raise SystemExit(main())
