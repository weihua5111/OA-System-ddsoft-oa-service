#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-05-01 / D1-05-02 / D1-06-01 / D1-06-02 / D1-06-03 真实运行证据公共辅助。

约束：
  - 只对 8083 在线服务发真实 HTTP 请求，只做 psql 只读 SELECT 回读；
  - 遵守单用户令牌桶限流（429 按 Retry-After:1 退避并留痕），不绕过配额；
  - 证据落盘前脱敏，不写入登录密码、access_token、完整 capabilityToken；
  - 不写库、不重启服务、不执行 mvn。
"""
from __future__ import annotations

import datetime
import json
import os
import re
import shutil
import subprocess
import time
import urllib.error
import urllib.request
import uuid
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
BASE = "http://127.0.0.1:8083"
CLIENT_ID = "428a8310cd442757ae699df5d894f051"
ADMIN_USER = "admin"
ADMIN_PASS = "admin123"
PROBE_PASS = "LiveProbe#2026"
PSQL_CANDIDATES = [
    r"D:\Program Files\PostgreSQL\18\bin\psql.exe",
    r"C:\Program Files\PostgreSQL\18\bin\psql.exe",
]

_LAST_REQ = [0.0]


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def new_suffix() -> str:
    return uuid.uuid4().hex[:8]


def new_run_id() -> str:
    return datetime.datetime.now().strftime("%Y%m%d%H%M%S") + "-" + uuid.uuid4().hex[:6]


def log(tag: str, msg: str) -> None:
    print("[%s] %s" % (tag, msg), flush=True)


# ---------------------------------------------------------------- HTTP

def _redact(value):
    if isinstance(value, dict):
        out = {}
        for k, v in value.items():
            kl = str(k).lower()
            if isinstance(v, str) and ("password" in kl or kl in ("access_token", "refresh_token", "client_secret")):
                out[k] = "***"
            elif kl == "capabilitytoken" and isinstance(v, str) and v.startswith("cap_"):
                out[k] = v[:8] + "***"
            else:
                out[k] = _redact(v)
        return out
    if isinstance(value, list):
        return [_redact(v) for v in value]
    return value


def _once(method: str, path: str, body=None, token: str | None = None,
          timeout: float = 25.0) -> dict:
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    hdrs = {"Content-Type": "application/json"}
    if token:
        hdrs["Authorization"] = "Bearer " + token
    req = urllib.request.Request(BASE + path, data=data, headers=hdrs, method=method)
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as resp:
            raw = resp.read().decode("utf-8", "replace")
            ms = round((time.perf_counter() - t0) * 1000, 3)
            try:
                j = json.loads(raw)
            except ValueError:
                j = {"_raw": raw[:500]}
            return {"http": resp.status, "code": j.get("code"), "msg": j.get("msg"),
                    "data": j.get("data"), "success": j.get("success"), "ms": ms}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        ms = round((time.perf_counter() - t0) * 1000, 3)
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"_raw": raw[:500]}
        return {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                "data": j.get("data"), "success": j.get("success"), "ms": ms}
    except Exception as e:  # noqa: BLE001
        ms = round((time.perf_counter() - t0) * 1000, 3)
        return {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                "data": None, "success": False, "ms": ms}


def call(method: str, path: str, body=None, token: str | None = None,
         timeout: float = 25.0, pace: float = 0.13, attempts: int = 10,
         retry_sleep: float = 1.0, track: dict | None = None) -> dict:
    """真实 HTTP 调用；请求间隔 pace 秒，429 退避重试并计数。"""
    wait = pace - (time.perf_counter() - _LAST_REQ[0])
    if wait > 0:
        time.sleep(wait)
    out = {}
    retries = 0
    attempts_used = 0
    for i in range(attempts):
        attempts_used = i + 1
        out = _once(method, path, body, token, timeout)
        _LAST_REQ[0] = time.perf_counter()
        if out.get("http") != 429:
            break
        retries += 1
        time.sleep(retry_sleep)
    out["attempts"] = attempts_used
    out["rateLimit429"] = retries
    if track is not None:
        track["calls"] = track.get("calls", 0) + 1
        track["rateLimit429"] = track.get("rateLimit429", 0) + retries
    return out


def post(path: str, body=None, token: str | None = None, **kw) -> dict:
    return call("POST", path, body, token, **kw)


def get(path: str, token: str | None = None, **kw) -> dict:
    return call("GET", path, None, token, **kw)


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def rejected(r: dict) -> bool:
    return not ok(r)


def slim(r: dict, max_chars: int = 2500) -> dict:
    out = {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"), "ms": r.get("ms")}
    if r.get("attempts") and r.get("attempts") != 1:
        out["attempts"] = r.get("attempts")
    if r.get("rateLimit429"):
        out["rateLimit429"] = r.get("rateLimit429")
    d = _redact(r.get("data"))
    if isinstance(d, (dict, list)):
        s = json.dumps(d, ensure_ascii=False)
        if len(s) <= max_chars:
            out["data"] = d
        else:
            out["data"] = {"_truncated": True, "bytes": len(s), "_preview": s[:max_chars]}
    else:
        out["data"] = d
    return out


def login_user(username: str, password: str) -> tuple[dict, str | None]:
    # 登录响应含 access_token，不能走 _redact，否则取到的 token 会被替换成 ***
    raw = _once("POST", "/auth/login", {
        "clientId": CLIENT_ID, "grantType": "password", "tenantId": "000000",
        "username": username, "password": password,
    }, token=None, timeout=25.0)
    tok = None
    if isinstance(raw.get("data"), dict):
        tok = raw["data"].get("access_token")
    return raw, tok


def login_summary(r: dict, tok: str | None) -> dict:
    return {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
            "tokenAcquired": bool(tok), "tokenLength": len(tok) if tok else 0}


def login_admin() -> str:
    r, tok = login_user(ADMIN_USER, ADMIN_PASS)
    if not tok:
        raise SystemExit("admin login failed: http=%s code=%s msg=%s" % (
            r.get("http"), r.get("code"), r.get("msg")))
    return tok


def ensure_probe_user(admin_token: str, username: str, role_ids: list[int] | None) -> tuple[dict, str | None]:
    lr, tok = login_user(username, PROBE_PASS)
    if tok:
        return {"username": username, "login": login_summary(lr, tok),
                "created": False, "roleIds": role_ids}, tok
    body = {"userName": username, "nickName": username, "deptId": 103,
            "password": PROBE_PASS, "status": "0"}
    if role_ids is not None:
        body["roleIds"] = role_ids
    cr = post("/system/user", body, token=admin_token)
    lr2, tok2 = login_user(username, PROBE_PASS)
    return {"username": username, "created": ok(cr), "createResponse": slim(cr),
            "login": login_summary(lr2, tok2), "roleIds": role_ids,
            "firstLoginTry": login_summary(lr, tok)}, tok2


# ---------------------------------------------------------------- psql 只读

def _load_db_config() -> dict | None:
    yml_path = ROOT / "flowengine-server/src/main/resources/application-dev.yml"
    if not yml_path.exists():
        return None
    text = yml_path.read_text(encoding="utf-8")
    m_user = re.search(r"SPRING_DATASOURCE_USERNAME:([^}]+)", text)
    m_pwd = re.search(r"SPRING_DATASOURCE_PASSWORD:([^}]+)", text)
    m_url = re.search(r"SPRING_DATASOURCE_URL:([^}]+)", text)
    if not (m_user and m_pwd and m_url):
        return None
    url = m_url.group(1).strip()
    m = re.search(r"jdbc:postgresql://([^:/?]+):?(\d*)/([^?]+)", url)
    host = m.group(1) if m else "localhost"
    port = (m.group(2) or "5432") if m else "5432"
    db = m.group(3) if m else "postgres"
    return {"host": host, "port": port, "db": db,
            "user": m_user.group(1).strip(), "password": m_pwd.group(1).strip()}


def psql_bin() -> str | None:
    for c in PSQL_CANDIDATES:
        if Path(c).exists():
            return c
    return shutil.which("psql")


def psql_json(sql: str) -> dict:
    """只读查询，返回 json 聚合结果；不向证据回显密码。"""
    cfg = _load_db_config()
    psql = psql_bin()
    if not cfg or not psql:
        return {"available": False, "ok": False, "reason": "psql 或数据源配置不可用"}
    env = dict(os.environ)
    env["PGPASSWORD"] = cfg["password"]
    try:
        r = subprocess.run(
            [psql, "-h", cfg["host"], "-p", cfg["port"], "-U", cfg["user"], "-d", cfg["db"],
             "-t", "-A", "-c", sql],
            capture_output=True, text=True, encoding="utf-8", errors="replace",
            timeout=25, env=env)
    except Exception as e:  # noqa: BLE001
        return {"available": True, "ok": False, "error": "%s: %s" % (type(e).__name__, e)}
    if r.returncode != 0:
        err = (r.stderr or "").strip().replace(cfg["password"], "***")
        return {"available": True, "ok": False, "error": err[:800]}
    text = (r.stdout or "").strip()
    try:
        rows = json.loads(text) if text else []
    except ValueError:
        rows = text[:800]
    return {"available": True, "ok": True, "rows": rows}


# ---------------------------------------------------------------- statistics

def percentiles(values: list[float]) -> dict:
    if not values:
        return {"count": 0, "p50": None, "p95": None, "p99": None, "min": None, "max": None}
    s = sorted(values)

    def pct(p: float) -> float:
        idx = min(len(s) - 1, int(len(s) * p))
        return round(s[idx], 3)

    return {"count": len(s), "p50": pct(0.50), "p95": pct(0.95), "p99": pct(0.99),
            "min": round(s[0], 3), "max": round(s[-1], 3)}


# ---------------------------------------------------------------- evidence IO & summary

def write_json(task: str, name: str, obj) -> str:
    p = EVIDENCE / task / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(_redact(obj), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return str(p.relative_to(ROOT)).replace("\\", "/")


def read_surefire(classes: list[str]) -> dict:
    base = ROOT / "flowengine-modules/flowengine-system/target/surefire-reports"
    out = {}
    for cls in classes:
        p = base / ("TEST-%s.xml" % cls)
        if not p.exists():
            out[cls] = {"found": False, "path": str(p.relative_to(ROOT)).replace("\\", "/")}
            continue
        suite = ET.parse(p).getroot()
        cases = []
        for tc in suite.iter("testcase"):
            cases.append({"name": tc.attrib.get("name"), "classname": tc.attrib.get("classname"),
                          "time": tc.attrib.get("time")})
        out[cls] = {
            "found": True,
            "path": str(p.relative_to(ROOT)).replace("\\", "/"),
            "modifiedAt": datetime.datetime.fromtimestamp(p.stat().st_mtime).astimezone().isoformat(timespec="seconds"),
            "tests": int(suite.attrib.get("tests", 0)),
            "failures": int(suite.attrib.get("failures", 0)),
            "errors": int(suite.attrib.get("errors", 0)),
            "skipped": int(suite.attrib.get("skipped", 0)),
            "time": suite.attrib.get("time"),
            "cases": cases,
        }
    return out


def update_summary(task: str, updates: dict) -> None:
    sp = EVIDENCE / task / "summary.json"
    s = json.loads(sp.read_text(encoding="utf-8"))
    for k, v in updates.items():
        if v is None:
            s.pop(k, None)
        else:
            s[k] = v
    sp.write_text(json.dumps(_redact(s), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
