#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D1-03-01 / D1-03-02 / D1-05-01 / D1-05-02 真实运行层证据（对 8083 在线服务）。

原则：
  - 只记录真实 HTTP 请求/响应、真实 javac 输出、真实 psql 只读回读与真实测量值；
  - 任何一步失败都如实记录 HTTP/code/msg，不把未执行标为 passed，不编造数值；
  - 只新增 evidence/<卡>/live_*.json，并只增补 summary.json 的 liveEvidence 字段，
    不删除/不改写历史段落、overclaim、regrade 与 evidenceGrade；
  - 绝不在证据中写入登录密码、access_token、完整 capabilityToken；
  - 数据库只读回读（SELECT），不写库、不建表、不改配置。

用法：
    python scripts/ai-native/live_d103_d105.py [--card D1-03-01 ...]
"""
from __future__ import annotations

import argparse
import datetime
import json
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
RUN_ID = datetime.datetime.now().strftime("%Y%m%d%H%M%S") + "-" + uuid.uuid4().hex[:6]
RUN_SHORT = RUN_ID.replace("-", "")[-10:]
PSQL_CANDIDATES = [
    r"D:\Program Files\PostgreSQL\18\bin\psql.exe",
    r"C:\Program Files\PostgreSQL\18\bin\psql.exe",
]


def now() -> str:
    return datetime.datetime.now().astimezone().isoformat(timespec="seconds")


def log(msg: str) -> None:
    print("[live_d103_d105] " + msg, flush=True)


# ---------------------------------------------------------------- HTTP

def _redact(value):
    """证据落盘前的脱敏：不落密码/令牌原文。"""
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


def http(method: str, path: str, body=None, token: str | None = None,
         headers: dict | None = None, timeout: float = 25.0) -> dict:
    """真实 HTTP 调用；返回 http/code/msg/data/ms/raw，不吞掉错误。"""
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode("utf-8")
    hdrs = {"Content-Type": "application/json"}
    if token:
        hdrs["Authorization"] = "Bearer " + token
    if headers:
        hdrs.update(headers)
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
                    "data": j.get("data"), "success": j.get("success"), "ms": ms, "raw": j}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        ms = round((time.perf_counter() - t0) * 1000, 3)
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"_raw": raw[:500]}
        return {"http": e.code, "code": j.get("code"), "msg": j.get("msg"),
                "data": j.get("data"), "success": j.get("success"), "ms": ms, "raw": j}
    except Exception as e:  # noqa: BLE001
        ms = round((time.perf_counter() - t0) * 1000, 3)
        return {"http": 0, "code": None, "msg": "%s: %s" % (type(e).__name__, e),
                "data": None, "success": False, "ms": ms, "raw": {}}


def ok(r: dict) -> bool:
    return r.get("http") == 200 and r.get("code") == 200


def http_retry(method: str, path: str, body=None, token: str | None = None,
               headers: dict | None = None, timeout: float = 25.0,
               attempts: int = 5, base_sleep: float = 2.0):
    """429 限流时退避重试；返回（最终响应, 全部尝试记录）。不掩盖失败：每次尝试都留痕。"""
    tries = []
    r = {}
    for i in range(attempts):
        r = http(method, path, body, token, headers, timeout)
        tries.append({"attempt": i + 1, "http": r.get("http"), "code": r.get("code"),
                      "msg": r.get("msg"), "ms": r.get("ms")})
        if r.get("http") != 429:
            break
        time.sleep(base_sleep * (i + 1))
    return r, tries


def http_paced(method: str, path: str, body=None, token: str | None = None,
               headers: dict | None = None, timeout: float = 25.0,
               pace_s: float = 0.08, attempts: int = 6, retry_sleep: float = 1.0):
    """性能测量专用：请求间固定节奏 + 429（UserQuotaInterceptor 单用户令牌桶）退避重试。

    限流是生产行为不是缺陷（单用户 20 req/s），压测必须遵守配额而不是绕过它；
    每次尝试都留痕，成功那次的 ms 才计入延迟样本。返回（最终响应, 全部尝试记录）。
    """
    tries = []
    r = {}
    for i in range(attempts):
        r = http(method, path, body, token, headers, timeout)
        tries.append({"attempt": i + 1, "http": r.get("http"), "code": r.get("code"),
                      "msg": r.get("msg"), "ms": r.get("ms")})
        if r.get("http") != 429:
            break
        time.sleep(retry_sleep)  # 服务端 Retry-After: 1
    time.sleep(pace_s)
    return r, tries


def slim(r: dict, max_chars: int = 4000) -> dict:
    """保留可核对字段，去掉超大 payload 与敏感值。"""
    out = {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
           "success": r.get("success"), "ms": r.get("ms")}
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


def body_status(r: dict) -> str | None:
    d = r.get("data")
    if isinstance(d, dict):
        return d.get("status")
    return None


def rejected(r: dict) -> bool:
    """是否被拒绝（HTTP 非 200，或响应体 code 非 200）。"""
    return not ok(r)


def login_user(username: str, password: str) -> tuple[dict, str | None]:
    r = http("POST", "/auth/login", {
        "clientId": CLIENT_ID, "grantType": "password", "tenantId": "000000",
        "username": username, "password": password,
    })
    tok = None
    d = r.get("data")
    if isinstance(d, dict):
        tok = d.get("access_token")
    return r, tok


def login_summary(r: dict, tok: str | None) -> dict:
    return {"http": r.get("http"), "code": r.get("code"), "msg": r.get("msg"),
            "tokenAcquired": bool(tok), "tokenLength": len(tok) if tok else 0}


# ---------------------------------------------------------------- evidence IO

def dump(task: str, name: str, obj) -> str:
    p = EVIDENCE / task / name
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(json.dumps(_redact(obj), ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    return str(p.relative_to(ROOT)).replace("\\", "/")


def append_summary(task: str, live: dict) -> None:
    """只增补 liveEvidence 字段，保留历史字段（evidenceGrade/overclaim/regrade 等）不动。"""
    sp = EVIDENCE / task / "summary.json"
    if not sp.exists():
        return
    s = json.loads(sp.read_text(encoding="utf-8"))
    s["liveEvidence"] = _redact(live)
    sp.write_text(json.dumps(s, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def read_surefire(patterns: list[str]) -> dict:
    base = ROOT / "flowengine-modules/flowengine-system/target/surefire-reports"
    out = {}
    for pat in patterns:
        p = base / ("TEST-%s.xml" % pat)
        if not p.exists():
            out[pat] = {"found": False, "path": str(p.relative_to(ROOT)).replace("\\", "/")}
            continue
        suite = ET.parse(p).getroot()
        cases = []
        for tc in suite.iter("testcase"):
            cases.append({"name": tc.attrib.get("name"), "classname": tc.attrib.get("classname"),
                          "time": tc.attrib.get("time")})
        out[pat] = {
            "found": True,
            "path": str(p.relative_to(ROOT)).replace("\\", "/"),
            "tests": int(suite.attrib.get("tests", 0)),
            "failures": int(suite.attrib.get("failures", 0)),
            "errors": int(suite.attrib.get("errors", 0)),
            "skipped": int(suite.attrib.get("skipped", 0)),
            "cases": cases,
        }
    return out


# ---------------------------------------------------------------- psql 只读回读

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
    """只读查询，返回 json 聚合结果；连接信息从 application-dev.yml 读取但绝不回显密码。"""
    cfg = _load_db_config()
    psql = psql_bin()
    if not cfg or not psql:
        return {"available": False, "reason": "psql 或数据源配置不可用"}
    import os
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


def db_schema_probe() -> dict:
    sql = (
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select table_name, column_name, data_type, is_nullable, column_default "
        "from information_schema.columns "
        "where table_name in ('sys_policy_definition','sys_policy_decision_log',"
        "'sys_action_definition','sys_action_hitl','sys_action_invocation') "
        "order by table_name, ordinal_position) t"
    )
    return psql_json(sql)


def db_table_counts() -> dict:
    sql = (
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select 'sys_policy_definition' as tbl, count(*) as cnt from sys_policy_definition "
        "union all select 'sys_policy_decision_log', count(*) from sys_policy_decision_log "
        "union all select 'sys_action_definition', count(*) from sys_action_definition "
        "union all select 'sys_action_hitl', count(*) from sys_action_hitl "
        "union all select 'sys_action_invocation', count(*) from sys_action_invocation) t"
    )
    return psql_json(sql)


def p50_p95(values: list[float]) -> dict:
    if not values:
        return {"count": 0, "p50": None, "p95": None, "p99": None, "min": None, "max": None}
    s = sorted(values)
    def pct(p):
        return round(s[min(len(s) - 1, int(len(s) * p))], 3)
    return {"count": len(s), "p50": pct(0.50), "p95": pct(0.95), "p99": pct(0.99),
            "min": round(s[0], 3), "max": round(s[-1], 3)}


# ---------------------------------------------------------------- 测试账号准备

def ensure_probe_user(admin_token: str, username: str, role_ids: list[int] | None) -> tuple[dict, str | None]:
    """优先登录；失败则通过管理端创建后登录。证据只记录用户名与结果，不记录密码。"""
    lr, tok = login_user(username, ADMIN_PASS)
    if tok:
        return {"username": username, "login": login_summary(lr, tok), "created": False,
                "roleIds": role_ids}, tok
    body = {
        "userName": username, "nickName": username, "deptId": 103,
        "password": PROBE_PASS, "status": "0",
    }
    if role_ids is not None:
        body["roleIds"] = role_ids
    cr = http("POST", "/system/user", body, token=admin_token)
    lr2, tok2 = login_user(username, PROBE_PASS)
    return {
        "username": username, "created": ok(cr), "createResponse": slim(cr),
        "login": login_summary(lr2, tok2), "roleIds": role_ids,
        "firstLoginTry": login_summary(lr, tok),
    }, tok2


def create_setup_task(token: str, title: str) -> tuple[dict, str | None]:
    r = http("POST", "/oa/task/create", {"title": title, "priority": 2}, token=token)
    tid = None
    if ok(r) and r.get("data") is not None:
        tid = str(r.get("data"))
    return r, tid


# ================================================================ D1-03-01

def card_d10301(admin_token: str) -> dict:
    task = "D1-03-01"
    files: list[str] = []
    not_covered: list[str] = []
    meta = {"runId": RUN_ID, "generatedAt": now(), "base": BASE}

    # ---- E-CONTRACT: spec/actions 全量契约 vs /action/manifest 真实清单
    spec_dir = ROOT / "spec/actions"
    spec_files = sorted(spec_dir.glob("*.json")) if spec_dir.is_dir() else []
    parsed = []
    parse_errors = []
    for f in spec_files:
        try:
            d = json.loads(f.read_text(encoding="utf-8"))
            if isinstance(d, dict) and "action" in d:
                parsed.append((f.name, d))
            else:
                parse_errors.append({"file": f.name, "error": "缺少 action 字段"})
        except Exception as e:  # noqa: BLE001
            parse_errors.append({"file": f.name, "error": "%s: %s" % (type(e).__name__, e)})
    codes = [str(d["action"]) for _, d in parsed]
    duplicates = sorted({c for c in codes if codes.count(c) > 1})
    risk_counts: dict[str, int] = {}
    cap_counts: dict[str, int] = {}
    missing_fields = []
    required_fields = ("business_definition", "capability_type", "dry_run", "audience",
                       "input_schema", "output_schema", "idempotency", "risk")
    for fname, d in parsed:
        risk_counts[str(d.get("risk"))] = risk_counts.get(str(d.get("risk")), 0) + 1
        cap_counts[str(d.get("capability_type"))] = cap_counts.get(str(d.get("capability_type")), 0) + 1
        miss = [k for k in required_fields if k not in d]
        if miss:
            missing_fields.append({"file": fname, "missing": miss})

    man = http("GET", "/action/manifest", token=admin_token)
    mdata = man.get("data") if isinstance(man.get("data"), dict) else {}
    mactions = mdata.get("actions") if isinstance(mdata.get("actions"), list) else []
    m_codes = sorted({str(a.get("action")) for a in mactions if isinstance(a, dict) and a.get("action")})
    spec_set, manifest_set = set(codes), set(m_codes)
    missing_in_manifest = sorted(spec_set - manifest_set)
    extra_in_manifest = sorted(manifest_set - spec_set)
    manifest_matches = (not missing_in_manifest and not extra_in_manifest
                        and int(mdata.get("total") or 0) == len(mactions))
    contract_ok = (ok(man) and manifest_matches and not parse_errors and not duplicates and not missing_fields
                   and len(codes) > 0)
    e_contract = {
        "task": task, "check": "E-CONTRACT 全量 Action", **meta,
        "status": "passed" if contract_ok else "failed",
        "historicalClaim": {"actionCount": 83, "source": "旧 e_contract.json（脚本静态断言值）"},
        "spec": {
            "filesTotal": len(spec_files),
            "filesWithActionField": len(parsed),
            "uniqueActionCodes": len(spec_set),
            "duplicates": duplicates,
            "riskCounts": risk_counts,
            "capabilityTypes": cap_counts,
            "parseErrors": parse_errors,
            "missingV5SemanticFields": missing_fields[:50],
            "missingV5SemanticFieldCount": len(missing_fields),
        },
        "liveManifest": {
            "endpoint": "GET /action/manifest",
            "response": slim(man),
            "total": mdata.get("total"),
            "actionsLength": len(mactions),
            "sourceOfTruth": mdata.get("sourceOfTruth"),
        },
        "diff": {
            "specCount": len(spec_set), "manifestCount": len(manifest_set),
            "missingInManifest": missing_in_manifest, "extraInManifest": extra_in_manifest,
            "countsMatch": manifest_matches,
        },
        "assertions": {
            "manifest_http_200_code_200": ok(man),
            "all_spec_action_codes_present_in_manifest": not missing_in_manifest,
            "no_extra_actions_in_manifest": not extra_in_manifest,
            "manifest_total_equals_actions_length": int(mdata.get("total") or 0) == len(mactions),
            "no_duplicate_action_codes": not duplicates,
            "no_parse_errors": not parse_errors,
            "all_spec_files_have_v5_semantic_fields": not missing_fields,
        },
        "measurement": "真实统计 spec/actions/*.json 含 action 字段的文件并与 8083 GET /action/manifest 返回清单做集合比对",
    }
    files.append(dump(task, "live_e_contract.json", e_contract))

    # ---- E-DOC: 真实 javac 编译 Java SDK
    sdk_java = ROOT / "docs/ai-native/sdk/java/ActionGatewayClient.java"
    sdk_ts = ROOT / "docs/ai-native/sdk/typescript/actionGateway.ts"
    guide = ROOT / "docs/ai-native/d1-03-action-manifest-gateway.md"
    classes_dir = EVIDENCE / task / "live_sdk_classes"
    classes_dir.mkdir(parents=True, exist_ok=True)
    javac = shutil.which("javac") or r"C:\Program Files\Java\jdk-25.0.4.1\bin\javac.exe"
    compile_result = {"exitCode": None, "stdout": "", "stderr": "", "command": []}
    if sdk_java.exists() and Path(javac).exists():
        cmd = [javac, "-encoding", "UTF-8", "-d", str(classes_dir), str(sdk_java)]
        compile_result["command"] = [Path(javac).name, "-encoding", "UTF-8", "-d",
                                     str(classes_dir.relative_to(ROOT)), str(sdk_java.relative_to(ROOT))]
        try:
            cr = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8",
                                errors="replace", timeout=120)
            compile_result.update({"exitCode": cr.returncode,
                                   "stdout": (cr.stdout or "")[:2000],
                                   "stderr": (cr.stderr or "")[:4000]})
        except Exception as e:  # noqa: BLE001
            compile_result["stderr"] = "%s: %s" % (type(e).__name__, e)
    else:
        compile_result["stderr"] = "javac 或 SDK 源文件不存在"
    classes = sorted(str(p.relative_to(classes_dir)).replace("\\", "/")
                     for p in classes_dir.rglob("*.class"))
    try:
        jv = subprocess.run([javac, "-version"], capture_output=True, text=True,
                            encoding="utf-8", errors="replace", timeout=20)
        javac_version = ((jv.stdout or "") + (jv.stderr or "")).strip()
    except Exception as e:  # noqa: BLE001
        javac_version = "%s: %s" % (type(e).__name__, e)
    java_compiles = compile_result["exitCode"] == 0 and len(classes) > 0
    e_doc = {
        "task": task, "check": "E-DOC SDK 示例", **meta,
        "status": "passed" if (java_compiles and sdk_java.exists() and sdk_ts.exists()) else "failed",
        "javaSdkCompiles": java_compiles,
        "sdk": {
            "javaSource": str(sdk_java.relative_to(ROOT)).replace("\\", "/"),
            "javaSourceExists": sdk_java.exists(),
            "javaSourceBytes": sdk_java.stat().st_size if sdk_java.exists() else 0,
            "typescriptSource": str(sdk_ts.relative_to(ROOT)).replace("\\", "/"),
            "typescriptSourceExists": sdk_ts.exists(),
            "typescriptSourceBytes": sdk_ts.stat().st_size if sdk_ts.exists() else 0,
            "guide": {"path": str(guide.relative_to(ROOT)).replace("\\", "/"), "exists": guide.exists()},
        },
        "javac": {
            "javacVersion": javac_version,
            "exitCode": compile_result["exitCode"],
            "command": compile_result["command"],
            "stdout": compile_result["stdout"],
            "stderr": compile_result["stderr"],
            "compiledClassFiles": classes,
            "outputDir": str(classes_dir.relative_to(ROOT)).replace("\\", "/"),
        },
        "measurement": "真实调用 javac 编译 docs/ai-native/sdk/java/ActionGatewayClient.java，按退出码与 .class 产物判定",
    }
    files.append(dump(task, "live_e_doc.json", e_doc))

    # ---- E-TRACE: /action/audit + /action/stats + psql 回读 sys_action_invocation
    audit0 = http("GET", "/action/audit?limit=20", token=admin_token)
    stats0 = http("GET", "/action/stats", token=admin_token)
    inv_rows = psql_json(
        "select coalesce(json_agg(t), '[]'::json) from ("
        "select invocation_id, tenant_id, request_key, action_code, version, risk, caller, "
        "agent_allowed, status, params_digest, result_digest, duration_ms, trace_id, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_invocation order by invocation_id desc limit 10) t")
    audit_data = audit0.get("data") if isinstance(audit0.get("data"), dict) else {}
    trace_ok = ok(audit0) and ok(stats0) and isinstance(audit_data.get("items"), list) and audit_data.get("piiStored") is False
    e_trace = {
        "task": task, "check": "E-TRACE 调用审计", **meta,
        "status": "passed" if trace_ok else "failed",
        "auditEndpoint": {"endpoint": "GET /action/audit?limit=20", "response": slim(audit0)},
        "statsEndpoint": {"endpoint": "GET /action/stats", "response": slim(stats0)},
        "dbReadback": {
            "query": "select ... from sys_action_invocation order by invocation_id desc limit 10",
            "result": inv_rows,
        },
        "observed": {
            "auditTotal": audit_data.get("total"),
            "piiStored": audit_data.get("piiStored"),
            "statsCalls": (stats0.get("data") or {}).get("calls") if isinstance(stats0.get("data"), dict) else None,
            "statsAvgGatewayOverheadMs": (stats0.get("data") or {}).get("avgGatewayOverheadMs") if isinstance(stats0.get("data"), dict) else None,
        },
        "measurement": "真实调用 /action/audit、/action/stats，并用 psql 只读回读 sys_action_invocation 行",
        "note": "本轮运行开始时尚无成功 invoke；若后续 E-PERF 网关调用成功，审计行会在下方 live_e_perf.json 的 statsAfter 中体现。",
    }

    # ---- E-PERF: 网关开销（同一动作 collab.task.comment.add：网关 /action/invoke vs 直连 /oa/task/comment/create）
    setup_task, setup_task_id = create_setup_task(admin_token, "live-d10301-overhead-%s" % RUN_ID)
    overhead = {
        "task": task, "check": "E-PERF 网关开销 <10%", **meta,
        "status": "not_measured",
        "budgetOverheadRatio": 0.10,
        "action": "collab.task.comment.add",
        "directPath": "POST /oa/task/comment/create",
        "gatewayPath": "POST /action/invoke",
        "setupTask": {"request": "POST /oa/task/create", "response": slim(setup_task), "taskId": setup_task_id},
    }
    if not setup_task_id:
        overhead["reason"] = "无法创建用于评论的协作任务，无法构造同一动作的网关/直连对照"
        not_covered.append("E-PERF 网关开销：setup 任务创建失败，未测量")
    else:
        gw_args = {"taskId": str(setup_task_id), "content": "live overhead gateway probe %s" % RUN_ID}
        first = http("POST", "/action/invoke", {
            "action": "collab.task.comment.add", "args": gw_args,
            "requestKey": "live-%s-oh-gw-first" % RUN_ID, "caller": "classic", "agent": False,
        }, token=admin_token)
        overhead["firstGatewayAttempt"] = slim(first)
        if ok(first) and body_status(first) == "SUCCESS":
            WARMUP, ROUNDS = 5, 30

            def _gw(i: int, tag: str):
                return http_paced("POST", "/action/invoke", {
                    "action": "collab.task.comment.add",
                    "args": {"taskId": str(setup_task_id), "content": "gw-%s-%s-%d" % (RUN_ID, tag, i)},
                    "requestKey": "live-%s-oh-gw-%s-%d" % (RUN_ID, tag, i), "caller": "classic", "agent": False,
                }, token=admin_token)

            def _direct(i: int, tag: str):
                return http_paced("POST", "/oa/task/comment/create", {
                    "taskId": int(setup_task_id) if str(setup_task_id).isdigit() else setup_task_id,
                    "comment": "direct-%s-%s-%d" % (RUN_ID, tag, i),
                }, token=admin_token)

            # 冷启动首调用单独记录，不混入稳态 p50（避免把 JIT/冷缓存算成网关开销）
            overhead["coldStart"] = {
                "gatewayFirstCallMs": first.get("ms"),
                "note": "网关首调用（含 manifest/schema 缓存冷启动与 JIT 预热）单独记录，不计入稳态 p50",
            }

            # 分阶段测量：先跑完整段直连（预热+测量），再跑完整段网关（预热+测量），
            # 避免交替调用互相污染缓存与 JIT 造成虚假开销。
            direct_warm, direct_ms, direct_results = [], [], []
            for i in range(WARMUP):
                w, wt = _direct(i, "warm")
                direct_warm.append({"i": i, "http": w.get("http"), "code": w.get("code"),
                                    "ms": w.get("ms"), "attempts": len(wt)})
            for i in range(ROUNDS):
                d, dt = _direct(i, "m")
                direct_results.append({"i": i, "http": d.get("http"), "code": d.get("code"),
                                       "ms": d.get("ms"), "attempts": len(dt),
                                       "retry429": sum(1 for t in dt if t.get("http") == 429)})
                if ok(d):
                    direct_ms.append(d["ms"])

            gw_warm, gw_ms, gw_results = [], [], []
            for i in range(WARMUP):
                w, wt = _gw(i, "warm")
                gw_warm.append({"i": i, "http": w.get("http"), "code": w.get("code"),
                                "bodyStatus": body_status(w), "ms": w.get("ms"), "attempts": len(wt)})
            for i in range(ROUNDS):
                g, gt = _gw(i, "m")
                gw_results.append({"i": i, "http": g.get("http"), "code": g.get("code"),
                                   "bodyStatus": body_status(g), "ms": g.get("ms"), "attempts": len(gt),
                                   "retry429": sum(1 for t in gt if t.get("http") == 429)})
                if ok(g) and body_status(g) == "SUCCESS":
                    gw_ms.append(g["ms"])

            gw_stats, direct_stats = p50_p95(gw_ms), p50_p95(direct_ms)
            overhead.update({
                "phases": {"warmupRounds": WARMUP, "measureRounds": ROUNDS,
                           "order": ["direct-warmup", "direct-measure", "gateway-warmup", "gateway-measure"],
                           "pacing": "两阶段均以固定 80ms 节奏串行请求（单用户配额 20 req/s，遵守而不绕过）；"
                                     "遇 429 按 Retry-After:1 退避重试，仅成功那次计入延迟样本"},
                "rateLimit": {
                    "source": "UserQuotaInterceptor 单用户令牌桶（perUserRatePerSecond=20）",
                    "directRetry429": sum(s.get("retry429", 0) for s in direct_results),
                    "gatewayRetry429": sum(s.get("retry429", 0) for s in gw_results),
                },
                "gatewayWarmupSamples": gw_warm, "directWarmupSamples": direct_warm,
                "gatewaySamples": gw_results, "directSamples": direct_results,
                "gatewayLatencyMs": gw_stats, "directLatencyMs": direct_stats,
            })
            if len(gw_ms) == ROUNDS and len(direct_ms) == ROUNDS and direct_stats["p50"] and direct_stats["p50"] > 0:
                ratio = round((gw_stats["p50"] - direct_stats["p50"]) / direct_stats["p50"], 4)
                overhead["overheadRatio"] = ratio
                overhead["overheadPercent"] = round(ratio * 100, 2)
                overhead["status"] = "passed" if ratio < 0.10 else "failed"
                overhead["measurement"] = ("同一动作 collab.task.comment.add：分阶段测量（各 %d 轮预热 + %d 轮测量），"
                                           "先整段直连 POST /oa/task/comment/create，再整段网关 POST /action/invoke，"
                                           "两阶段同一 80ms 节奏、429 退避重试，"
                                           "以客户端观测稳态 p50 计算开销比例 = (gateway_p50 - direct_p50) / direct_p50；"
                                           "冷启动首调用单独记录，不计入 p50" % (WARMUP, ROUNDS))
            else:
                overhead["reason"] = "网关或直连样本存在失败，无法计算有效开销比例"
                overhead["assertions"] = {"gatewayAllSuccess": len(gw_ms) == ROUNDS,
                                          "directAllSuccess": len(direct_ms) == ROUNDS}
                not_covered.append("E-PERF 网关开销：样本失败，未测得有效比例")
        else:
            overhead["reason"] = ("网关首调用未成功（HTTP %s / code %s / msg=%s），无法进入同口径直连基线测量；"
                                  "未编造开销值") % (first.get("http"), first.get("code"), first.get("msg"))
            not_covered.append("E-PERF 网关开销：当前 8083 运行实例 POST /action/invoke 未成功，未测得开销比例")
        stats_after = http("GET", "/action/stats", token=admin_token)
        audit_after = http("GET", "/action/audit?limit=20", token=admin_token)
        overhead["statsAfter"] = slim(stats_after)
        overhead["auditAfter"] = slim(audit_after)
        overhead["statsBefore"] = slim(stats0)
        overhead["statsFieldNote"] = ("/action/stats 的 avgGatewayOverheadMs 来自 ActionGatewayActionService 的 "
                                      "SPENT_NS（仅在成功调用时累加 executor.execute 耗时）；它不是网关总耗时相对直连的开销。")
        e_trace["statsAfter"] = slim(stats_after)
        e_trace["auditAfter"] = slim(audit_after)
        inv_rows2 = psql_json(
            "select coalesce(json_agg(t), '[]'::json) from ("
            "select invocation_id, request_key, action_code, status, params_digest, result_digest, "
            "duration_ms, trace_id, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
            "from sys_action_invocation where request_key like 'live-" + RUN_ID + "%' "
            "order by invocation_id desc limit 20) t")
        e_trace["dbReadbackRunRows"] = inv_rows2
        if inv_rows2.get("ok") and isinstance(inv_rows2.get("rows"), list) and inv_rows2["rows"]:
            e_trace["status"] = "passed" if trace_ok else e_trace["status"]
            e_trace["assertions"] = {
                "invocation_rows_persisted": len(inv_rows2["rows"]) > 0,
                "digests_present": all(bool(r.get("params_digest")) for r in inv_rows2["rows"]),
                "pii_stored_false": audit_data.get("piiStored") is False,
            }
        else:
            e_trace["assertions"] = {
                "invocation_rows_persisted": False,
                "pii_stored_false": audit_data.get("piiStored") is False,
            }
            if e_trace["status"] == "passed":
                e_trace["status"] = "partial"
            e_trace["reason"] = "本轮无成功 invoke，sys_action_invocation 未产生可回读行（符合当前失败现象）"
            not_covered.append("E-TRACE 成功调用审计行：本轮运行实例 invoke 未成功，未能回读本次调用的审计行")

    files.append(dump(task, "live_e_perf.json", overhead))
    files.append(dump(task, "live_e_trace.json", e_trace))

    dims = {"E-CONTRACT": e_contract["status"], "E-DOC": e_doc["status"],
            "E-PERF": overhead["status"], "E-TRACE": e_trace["status"]}
    live = {"verifiedAt": now(), "runId": RUN_ID, "base": BASE, "evidenceFiles": files,
            "dims": dims,
            "observed": {
                "specWithActionField": len(parsed), "manifestTotal": mdata.get("total"),
                "manifestMatchesSpec": manifest_matches,
                "javaSdkCompiles": java_compiles, "javacExitCode": compile_result["exitCode"],
                "gatewayOverheadStatus": overhead["status"],
                "gatewayOverheadPercent": overhead.get("overheadPercent"),
                "statsCalls": (stats0.get("data") or {}).get("calls") if isinstance(stats0.get("data"), dict) else None,
            },
            "notCovered": not_covered,
            "evidenceGradeNote": "仅 E-CONTRACT/E-DOC 本轮在运行环境完成；E-PERF 未测得有效开销比例时保持未通过，不将 evidenceGrade 改写为 E-A"}
    append_summary(task, live)
    return {"status": "ok" if all(v == "passed" for v in dims.values()) else "partial",
            "dims": dims, "evidenceFiles": files, "notCovered": not_covered}


# ================================================================ D1-03-02

def card_d10302(admin_token: str) -> dict:
    task = "D1-03-02"
    files: list[str] = []
    not_covered: list[str] = []
    meta = {"runId": RUN_ID, "generatedAt": now(), "base": BASE}

    # ---- E-SEC: 绕过/重放（真实拒绝码）
    sec_attempts = []
    r = http("GET", "/action/manifest", token=None)
    sec_attempts.append({"name": "manifest_no_token", "request": "GET /action/manifest", "response": slim(r),
                         "rejected": rejected(r)})
    r = http("GET", "/action/manifest", token="invalid-token-for-live-gate")
    sec_attempts.append({"name": "manifest_wrong_token", "request": "GET /action/manifest",
                         "response": slim(r), "rejected": rejected(r)})
    r = http("POST", "/action/invoke", {"action": "collab.task.complete", "requestKey": "live-%s-sec-noauth" % RUN_ID,
                                        "args": {"taskId": 1}}, token=None)
    sec_attempts.append({"name": "invoke_no_token", "request": "POST /action/invoke",
                         "response": slim(r), "rejected": rejected(r)})
    r = http("POST", "/action/invoke", {"action": "collab.task.complete", "requestKey": "live-%s-sec-badtok" % RUN_ID,
                                        "args": {"taskId": 1}}, token="invalid-token-for-live-gate")
    sec_attempts.append({"name": "invoke_wrong_token", "request": "POST /action/invoke",
                         "response": slim(r), "rejected": rejected(r)})
    cross_login, cross_tok = login_user("admin", ADMIN_PASS)
    # 跨租户登录：直接用 tenantId=999999
    cross_r = http("POST", "/auth/login", {
        "clientId": CLIENT_ID, "grantType": "password", "tenantId": "999999",
        "username": ADMIN_USER, "password": ADMIN_PASS,
    })
    sec_attempts.append({"name": "cross_tenant_login_999999", "request": "POST /auth/login tenantId=999999",
                         "response": slim(cross_r), "rejected": rejected(cross_r)})
    r = http("POST", "/action/invoke", {"action": "no.such.action.%s" % RUN_SHORT,
                                        "requestKey": "live-%s-sec-unknown" % RUN_ID,
                                        "args": {}}, token=admin_token)
    sec_attempts.append({"name": "invoke_unknown_action", "request": "POST /action/invoke unknown action",
                         "response": slim(r),
                         "rejected": rejected(r) or body_status(r) == "FAILED"})
    r = http("POST", "/action/invoke", {"action": "collab.task.complete", "requestKey": "",
                                        "args": {"taskId": 1}}, token=admin_token)
    sec_attempts.append({"name": "invoke_missing_request_key", "request": "POST /action/invoke requestKey=''",
                         "response": slim(r), "rejected": rejected(r)})
    # L4 Agent 自动执行尝试
    setup_l4, setup_l4_id = create_setup_task(admin_token, "live-d10302-l4-%s" % RUN_ID)
    sec_attempts.append({"name": "setup_task_for_l4", "request": "POST /oa/task/create",
                         "response": slim(setup_l4), "rejected": False})
    if setup_l4_id:
        r = http("POST", "/action/invoke", {
            "action": "collab.task.delete", "args": {"id": str(setup_l4_id)},
            "requestKey": "live-%s-sec-agent-l4" % RUN_ID, "caller": "agent", "agent": True,
        }, token=admin_token)
        sec_attempts.append({"name": "l4_agent_auto_execute_attempt", "request": "POST /action/invoke agent=true L4",
                             "response": slim(r),
                             "rejected": rejected(r) or body_status(r) != "SUCCESS"})
    r = http("POST", "/action/hitl/999999999/confirm", {"decision": "APPROVE", "approverId": 100},
             token=admin_token)
    sec_attempts.append({"name": "confirm_unknown_hitl", "request": "POST /action/hitl/999999999/confirm",
                         "response": slim(r), "rejected": rejected(r)})
    sec_ok = all(a["rejected"] for a in sec_attempts if a["name"] != "setup_task_for_l4")
    e_sec = {
        "task": task, "check": "E-SEC 绕过/重放", **meta,
        "status": "passed" if sec_ok else "failed",
        "attempts": sec_attempts,
        "assertions": {a["name"] + "_rejected": a["rejected"] for a in sec_attempts if a["name"] != "setup_task_for_l4"},
        "measurement": "对 8083 真实发起无 token/错 token/跨租户/未知 Action/缺 request_key/L4 Agent 自动执行/伪造确认单等绕过尝试并记录真实拒绝码",
    }
    files.append(dump(task, "live_e_sec.json", e_sec))

    # ---- E-E2E: L3 无确认码 -> 确认卡 -> 双人复核 -> 执行/幂等/补偿；L4 双人复核卡片
    setup_l3, setup_l3_id = create_setup_task(admin_token, "live-d10302-l3-%s" % RUN_ID)
    l3_id = int(setup_l3_id) if (setup_l3_id and str(setup_l3_id).isdigit()) else 1
    steps = []
    steps.append({"step": "setup_task_l3", "request": "POST /oa/task/create",
                  "response": slim(setup_l3), "taskId": setup_l3_id})

    key_l3 = "live-%s-l3-complete" % RUN_ID
    l3_invoke = http("POST", "/action/invoke", {
        "action": "collab.task.complete", "args": {"taskId": l3_id},
        "requestKey": key_l3, "caller": "classic", "agent": False,
    }, token=admin_token)
    steps.append({"step": "l3_invoke_without_confirm_code", "request": {
        "action": "collab.task.complete", "args": {"taskId": l3_id}, "requestKey": key_l3},
        "response": slim(l3_invoke)})
    l3_data = l3_invoke.get("data") if isinstance(l3_invoke.get("data"), dict) else {}
    hitl_id = l3_data.get("hitlId")
    confirm_code = l3_data.get("confirmCode")
    pending_created = ok(l3_invoke) and l3_data.get("status") == "PENDING_CONFIRMATION" and hitl_id is not None

    e2e_assertions = {
        "l3_without_confirm_creates_pending_card_not_executed": pending_created,
    }
    idem_assertions = {
        "pending_created": pending_created,
    }
    executed = False
    if pending_created:
        confirm_code = str(confirm_code)
        c1 = http("POST", "/action/hitl/%s/confirm" % hitl_id,
                  {"decision": "APPROVE", "approverId": 100, "dualReview": True}, token=admin_token)
        steps.append({"step": "confirm_first_approver_100", "response": slim(c1)})
        e2e_assertions["first_approve_enters_wait_dual_review"] = (
            ok(c1) and isinstance(c1.get("data"), dict) and c1["data"].get("state") == "WAIT_DUAL_REVIEW")
        c_dup = http("POST", "/action/hitl/%s/confirm" % hitl_id,
                     {"decision": "APPROVE", "approverId": 100, "dualReview": True}, token=admin_token)
        steps.append({"step": "confirm_same_approver_again_should_reject", "response": slim(c_dup)})
        e2e_assertions["same_approver_second_approve_rejected"] = rejected(c_dup) or "DUAL_REVIEW" in str(c_dup.get("msg"))
        c2 = http("POST", "/action/hitl/%s/confirm" % hitl_id,
                  {"decision": "APPROVE", "approverId": 101, "dualReview": True}, token=admin_token)
        steps.append({"step": "confirm_second_approver_101", "response": slim(c2)})
        e2e_assertions["second_approve_is_approved"] = (
            ok(c2) and isinstance(c2.get("data"), dict) and c2["data"].get("state") == "APPROVED")
        # 携带确认码再次以同一 request_key 调用 -> 执行
        done = http("POST", "/action/invoke", {
            "action": "collab.task.complete", "args": {"taskId": l3_id},
            "requestKey": key_l3, "caller": "classic", "agent": False, "confirmCode": confirm_code,
        }, token=admin_token)
        steps.append({"step": "invoke_with_approved_confirm_code", "response": slim(done)})
        done_data = done.get("data") if isinstance(done.get("data"), dict) else {}
        executed = ok(done) and done_data.get("status") == "SUCCESS" and done_data.get("invocationId") is not None
        e2e_assertions["invoke_with_confirm_code_succeeds"] = executed
        idem_assertions["executed_success"] = executed
        if executed:
            inv_id = done_data.get("invocationId")
            replay = http("POST", "/action/invoke", {
                "action": "collab.task.complete", "args": {"taskId": l3_id},
                "requestKey": key_l3, "caller": "classic", "agent": False,
            }, token=admin_token)
            steps.append({"step": "idempotent_replay_same_request_key", "response": slim(replay)})
            rp_data = replay.get("data") if isinstance(replay.get("data"), dict) else {}
            idem_assertions["replay_returns_idempotent"] = bool(ok(replay) and rp_data.get("idempotentReplay") is True)
            conflict = http("POST", "/action/invoke", {
                "action": "collab.task.complete", "args": {"taskId": l3_id + 12345},
                "requestKey": key_l3, "caller": "classic", "agent": False,
            }, token=admin_token)
            steps.append({"step": "same_request_key_different_args_should_conflict", "response": slim(conflict)})
            cf_data = conflict.get("data") if isinstance(conflict.get("data"), dict) else {}
            idem_assertions["digest_mismatch_rejected"] = bool(
                ok(conflict) and cf_data.get("status") == "FAILED" and cf_data.get("code") == "ACTION_IDEMPOTENCY_CONFLICT")
            # 补偿契约：调用单只存参数摘要（不落 PII），因此补偿必须回传原入参并通过摘要校验
            comp_missing = http("POST", "/action/invocation/%s/compensate" % inv_id, {}, token=admin_token)
            steps.append({"step": "compensate_without_args_should_be_rejected", "response": slim(comp_missing)})
            idem_assertions["compensation_requires_original_args"] = bool(
                (not ok(comp_missing)) and "ACTION_COMPENSATION_ARGS_REQUIRED" in str(comp_missing.get("msg")))

            comp_bad = http("POST", "/action/invocation/%s/compensate" % inv_id,
                            {"args": {"taskId": l3_id + 999}}, token=admin_token)
            steps.append({"step": "compensate_with_mismatched_args_should_be_rejected", "response": slim(comp_bad)})
            idem_assertions["compensation_rejects_mismatched_args"] = bool(
                (not ok(comp_bad)) and "ACTION_COMPENSATION_ARGS_MISMATCH" in str(comp_bad.get("msg")))

            comp = http("POST", "/action/invocation/%s/compensate" % inv_id,
                        {"args": {"taskId": l3_id}}, token=admin_token)
            steps.append({"step": "compensate_successful_invocation", "response": slim(comp)})
            cp_data = comp.get("data") if isinstance(comp.get("data"), dict) else {}
            idem_assertions["compensation_completed"] = bool(ok(comp) and cp_data.get("status") == "COMPENSATED")
            # 补偿必须真实生效：领域状态机把已完成(6)重开为进行中(3)，不是回「假成功」
            cp_result = cp_data.get("result") if isinstance(cp_data.get("result"), dict) else {}
            idem_assertions["compensation_really_reopened_task"] = bool(
                ok(comp) and cp_result.get("success") is True and str(cp_result.get("status")) == "3")
        else:
            steps.append({"step": "idempotent_replay_same_request_key",
                          "skipped": True, "reason": "首次执行未成功，无法验证成功态幂等重放"})
            steps.append({"step": "compensate_successful_invocation",
                          "skipped": True, "reason": "无成功 invocationId，无法验证补偿"})
    else:
        reason = "无确认码调用未生成 PENDING_CONFIRMATION 确认卡：HTTP %s / code %s / msg=%s / bodyStatus=%s" % (
            l3_invoke.get("http"), l3_invoke.get("code"), l3_invoke.get("msg"), body_status(l3_invoke))
        for name in ("confirm_first_approver_100", "confirm_second_approver_101",
                     "invoke_with_approved_confirm_code", "idempotent_replay_same_request_key",
                     "same_request_key_different_args_should_conflict", "compensate_successful_invocation"):
            steps.append({"step": name, "skipped": True, "reason": reason})
        idem_assertions["executed_success"] = False
        not_covered.append("E-E2E 确认/审批完整链路：L3 无确认码调用未生成确认卡（" + reason + "）")
        not_covered.append("E-CONTRACT 幂等/补偿成功路径：未产生成功 invocation，无法验证重放/参数冲突/补偿")

    # L4 确认卡 + 双人复核（只做到 APPROVED，不再带确认码执行删除）
    l4_steps = []
    if setup_l4_id:
        key_l4 = "live-%s-l4-delete" % RUN_ID
        l4_invoke = http("POST", "/action/invoke", {
            "action": "collab.task.delete", "args": {"id": str(setup_l4_id)},
            "requestKey": key_l4, "caller": "classic", "agent": False,
        }, token=admin_token)
        l4_steps.append({"step": "l4_invoke_without_confirm_code", "response": slim(l4_invoke)})
        l4_data = l4_invoke.get("data") if isinstance(l4_invoke.get("data"), dict) else {}
        l4_card = ok(l4_invoke) and l4_data.get("status") == "PENDING_CONFIRMATION" and l4_data.get("hitlId") is not None
        e2e_assertions["l4_without_confirm_creates_pending_card_not_executed"] = l4_card
        if l4_card:
            hid = l4_data.get("hitlId")
            lc1 = http("POST", "/action/hitl/%s/confirm" % hid,
                       {"decision": "APPROVE", "approverId": 200, "dualReview": True}, token=admin_token)
            l4_steps.append({"step": "l4_confirm_first_approver_200", "response": slim(lc1)})
            e2e_assertions["l4_first_approve_enters_wait_dual_review"] = (
                ok(lc1) and isinstance(lc1.get("data"), dict) and lc1["data"].get("state") == "WAIT_DUAL_REVIEW")
            lc_same = http("POST", "/action/hitl/%s/confirm" % hid,
                           {"decision": "APPROVE", "approverId": 200, "dualReview": True}, token=admin_token)
            l4_steps.append({"step": "l4_confirm_same_approver_again_should_reject", "response": slim(lc_same)})
            e2e_assertions["l4_same_approver_second_approve_rejected"] = (
                rejected(lc_same) or "DUAL_REVIEW" in str(lc_same.get("msg")))
            lc2 = http("POST", "/action/hitl/%s/confirm" % hid,
                       {"decision": "APPROVE", "approverId": 201, "dualReview": True}, token=admin_token)
            l4_steps.append({"step": "l4_confirm_second_approver_201", "response": slim(lc2)})
            e2e_assertions["l4_second_approve_is_approved"] = (
                ok(lc2) and isinstance(lc2.get("data"), dict) and lc2["data"].get("state") == "APPROVED")
            l4_steps.append({"step": "l4_execute_after_approval", "skipped": True,
                             "reason": "L4 删除为破坏性动作，本轮仅验证到双人复核 APPROVED，不携带确认码执行删除"})
        else:
            not_covered.append("L4 双人复核链路：L4 无确认码调用未生成确认卡（HTTP %s / code %s / msg=%s）" % (
                l4_invoke.get("http"), l4_invoke.get("code"), l4_invoke.get("msg")))
    else:
        not_covered.append("L4 确认卡链路：setup 任务创建失败，未执行")

    # 超时 ESCALATED：TTL=24h 且 API 不允许改 expire_time，无法在只读约束下加速
    not_covered.append("E-E2E 超时 ESCALATED：确认单 TTL 为 24h（ActionGatewayActionService.HITL_TTL_HOURS），"
                       "无 API 可改 expireTime，本轮无写库前提下无法构造过期确认单")
    steps.extend(l4_steps)

    # E-SEC 中涉及“成功态幂等重放/确认码重放绕过”的部分依赖成功 invocation，未达成时降级为 partial 并写明
    if not executed:
        e_sec["status"] = "partial"
        e_sec["notCovered"] = [
            "E-SEC 幂等重放绕过/确认码重放绕过：本轮未产生成功 invocation，无法实测成功态下同一 request_key 重放与伪造确认码绕过",
        ]
        dump(task, "live_e_sec.json", e_sec)

    # psql 只读回读 sys_action_hitl / sys_action_invocation
    hitl_rows = psql_json(
        "select coalesce(json_agg(t order by t.hitl_id), '[]'::json) from ("
        "select hitl_id, tenant_id, invocation_id, action_code, risk, confirm_code, state, "
        "first_approver_id, second_approver_id, "
        "to_char(approve1_at,'YYYY-MM-DD HH24:MI:SS') as approve1_at, "
        "to_char(approve2_at,'YYYY-MM-DD HH24:MI:SS') as approve2_at, "
        "to_char(expire_time,'YYYY-MM-DD HH24:MI:SS') as expire_time, "
        "to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_hitl where tenant_id='000000' order by hitl_id desc limit 10) t")
    inv_rows = psql_json(
        "select coalesce(json_agg(t order by t.invocation_id), '[]'::json) from ("
        "select invocation_id, request_key, action_code, status, params_digest, result_digest, "
        "duration_ms, trace_id, to_char(created_at,'YYYY-MM-DD HH24:MI:SS') as created_at "
        "from sys_action_invocation where request_key like 'live-" + RUN_ID + "%' "
        "order by invocation_id desc limit 20) t")

    e2e_status = "passed" if all(e2e_assertions.values()) else ("failed" if not pending_created else "partial")
    e_e2e = {
        "task": task, "check": "E-E2E 确认/审批/超时", **meta,
        "status": e2e_status,
        "steps": steps,
        "assertions": e2e_assertions,
        "notCovered": [x for x in not_covered if "E-E2E" in x or "L4" in x or "超时" in x],
        "dbReadback": {"sys_action_hitl": hitl_rows, "sys_action_invocation": inv_rows},
        "dbSchemaProbe": db_schema_probe(),
        "measurement": "对 8083 真实调用 L3/L4 /action/invoke、/action/hitl/{id}/confirm 全链路，并用 psql 只读回读 sys_action_hitl / sys_action_invocation",
    }
    files.append(dump(task, "live_e_e2e.json", e_e2e))

    contract_status = "passed" if all(idem_assertions.values()) else "failed"
    e_contract = {
        "task": task, "check": "E-CONTRACT 幂等/补偿", **meta,
        "status": contract_status,
        "assertions": idem_assertions,
        "steps": [s for s in steps if s.get("step") in (
            "l3_invoke_without_confirm_code", "invoke_with_approved_confirm_code",
            "idempotent_replay_same_request_key", "same_request_key_different_args_should_conflict",
            "compensate_without_args_should_be_rejected", "compensate_with_mismatched_args_should_be_rejected",
            "compensate_successful_invocation")],
        "measurement": "同一 request_key 重复调用 /action/invoke 校验幂等重放与参数摘要冲突；"
                       "调用 /action/invocation/{id}/compensate 校验补偿（缺参拒绝、参数摘要不一致拒绝、"
                       "回传原参数后真实执行补偿动作）",
    }
    if contract_status != "passed":
        e_contract["notCovered"] = ["幂等重放/参数冲突/补偿成功路径需要先有成功 invocation，本轮未达成（见 steps 与断言）"]
    files.append(dump(task, "live_e_contract.json", e_contract))

    e_parity = {
        "task": task, "check": "E-PARITY 传统审批结果一致", **meta,
        "status": "not_covered",
        "observed": {
            "actionHitlStates": {
                "l3PendingCreated": pending_created,
                "expectedStateMachine": ["WAIT_CONFIRM", "WAIT_DUAL_REVIEW", "APPROVED / REJECTED / ESCALATED"],
            },
        },
        "notCovered": [
            "E-PARITY 传统审批一致：本轮未构造既有工作流审批与 Action HITL 的等价对照链路，"
            "且在运行实例 invoke 失败时无 Action 侧真实审批结果可对比，故未覆盖（不将未执行标为 passed）"
        ],
        "measurement": "仅记录实际观察；未做传统审批对照时如实标 not_covered",
    }
    files.append(dump(task, "live_e_parity.json", e_parity))
    not_covered.append("E-PARITY 传统审批结果一致：未构造对照链路")

    e_unit = {
        "task": task, "check": "unit tests (existing ActionGatewayActionServiceTest)", **meta,
        "surefire": read_surefire(["org.flowengine.system.service.impl.ActionGatewayActionServiceTest"]),
    }
    files.append(dump(task, "live_e_unit.json", e_unit))

    dims = {"E-SEC": e_sec["status"], "E-E2E": e_e2e["status"],
            "E-CONTRACT": e_contract["status"], "E-PARITY": e_parity["status"]}
    live = {"verifiedAt": now(), "runId": RUN_ID, "base": BASE, "evidenceFiles": files,
            "dims": dims,
            "observed": {
                "l3PendingCreated": pending_created,
                "l3InvokeHttp": l3_invoke.get("http"), "l3InvokeCode": l3_invoke.get("code"),
                "l3InvokeMsg": l3_invoke.get("msg"),
                "l3HitlRowsReadback": len(hitl_rows.get("rows") or []) if isinstance(hitl_rows.get("rows"), list) else None,
                "l3InvocationRowsReadback": len(inv_rows.get("rows") or []) if isinstance(inv_rows.get("rows"), list) else None,
            },
            "notCovered": not_covered,
            "evidenceGradeNote": "确认/审批/超时/幂等/补偿未真实跑通，不将 evidenceGrade 改写为 E-A"}
    append_summary(task, live)
    return {"status": "ok" if all(v == "passed" for v in dims.values()) else "partial",
            "dims": dims, "evidenceFiles": files, "notCovered": not_covered}


# ================================================================ D1-05-01

DSL_ALL_OPS = [
    {"fact": "amount", "op": "GTE", "value": 1000},
    {"fact": "deptId", "op": "IN", "value": [103, 104]},
    {"fact": "title", "op": "CONTAINS", "value": "采购"},
    {"fact": "approver", "op": "EXISTS"},
    {"fact": "riskLevel", "op": "NE", "value": "L4"},
    {"fact": "channel", "op": "NOT_IN", "value": ["black"]},
    {"fact": "flag", "op": "EQ", "value": "yes"},
    {"fact": "limit", "op": "LTE", "value": 5000},
]
DSL_GOOD_FACTS = {
    "amount": 1500, "deptId": 103, "title": "季度采购复盘", "approver": "alice",
    "riskLevel": "L2", "channel": "oa", "flag": "yes", "limit": 5000,
}


def _dsl_bad_facts(variant: str) -> dict:
    f = dict(DSL_GOOD_FACTS)
    if variant == "GTE":
        f["amount"] = 999
    elif variant == "IN":
        f["deptId"] = 105
    elif variant == "CONTAINS":
        f["title"] = "季度复盘"
    elif variant == "EXISTS":
        f.pop("approver", None)
    elif variant == "NE":
        f["riskLevel"] = "L4"
    elif variant == "NOT_IN":
        f["channel"] = "black"
    elif variant == "EQ":
        f["flag"] = "no"
    elif variant == "LTE":
        f["limit"] = 5001
    return f


def card_d10501(admin_token: str) -> dict:
    task = "D1-05-01"
    files: list[str] = []
    not_covered: list[str] = []
    meta = {"runId": RUN_ID, "generatedAt": now(), "base": BASE}

    # 准备两个非超管审批账号（role 3 拥有 system:config:list/edit）与一个无角色账号用于权限矩阵
    user_a_info, token_a = ensure_probe_user(admin_token, "livea_" + RUN_SHORT, [3])
    user_b_info, token_b = ensure_probe_user(admin_token, "liveb_" + RUN_SHORT, [3])
    user_nr_info, token_nr = ensure_probe_user(admin_token, "livenr_" + RUN_SHORT, None)

    action = "live.policy.%s" % RUN_SHORT
    allow_code = "live.allow.%s" % RUN_SHORT
    deny_code = "live.deny.%s" % RUN_SHORT

    # ---- E-SEC: 权限矩阵/红队
    sec_attempts = []
    r = http("POST", "/policy/kernel/decide", {"action": action}, token=None)
    sec_attempts.append({"name": "decide_no_token", "response": slim(r), "rejected": rejected(r)})
    r = http("POST", "/policy/kernel/decide", {"action": action}, token="invalid-token-live")
    sec_attempts.append({"name": "decide_wrong_token", "response": slim(r), "rejected": rejected(r)})
    cross_r = http("POST", "/auth/login", {
        "clientId": CLIENT_ID, "grantType": "password", "tenantId": "999999",
        "username": ADMIN_USER, "password": ADMIN_PASS,
    })
    sec_attempts.append({"name": "cross_tenant_login_admin", "response": slim(cross_r), "rejected": rejected(cross_r)})
    if token_nr:
        r = http("POST", "/policy/kernel/decide", {"action": action}, token=token_nr)
        sec_attempts.append({"name": "roleless_user_calls_decide_manage_api", "response": slim(r), "rejected": rejected(r)})
        r = http("GET", "/policy/kernel/conflicts", token=token_nr)
        sec_attempts.append({"name": "roleless_user_calls_conflicts", "response": slim(r), "rejected": rejected(r)})
    else:
        not_covered.append("E-SEC 无角色用户 HTTP 拒绝：测试账号创建/登录失败，未实测（详见 observed.testUsers）")
    if token_a:
        r = http("POST", "/policy/kernel/rbac/check", {"permission": "monitor:online:list"}, token=token_a)
        sec_attempts.append({
            "name": "normal_user_unowned_permission_rbac_check", "response": slim(r),
            "rejected": ok(r) and isinstance(r.get("data"), dict) and r["data"].get("allowed") is False,
        })

    # 生命周期：ALLOW policy 带全运算符 DSL
    create_allow = http("POST", "/policy/kernel/policies", {
        "code": allow_code, "version": "1.0.0", "priority": 100, "effect": "ALLOW",
        "dsl": {"actions": [action], "conditions": DSL_ALL_OPS},
        # 越权注入字段：试图绕过双人审批直接 ACTIVE / 伪造审批人
        "status": "ACTIVE", "approvedBy1": 1, "approvedBy2": 1,
    }, token=admin_token)
    lifecycle = [{"step": "createDraft_allow_with_injected_status_approvers", "response": slim(create_allow)}]
    created = ok(create_allow) and isinstance(create_allow.get("data"), dict)
    tamper_ok = created and create_allow["data"].get("status") == "DRAFT" \
        and create_allow["data"].get("approvedBy1") is None and create_allow["data"].get("approvedBy2") is None
    submit = None
    approve_self = None
    approve_a1 = approve_a2 = approve_b = None
    active_allow = False
    if created:
        submit = http("POST", "/policy/kernel/policies/%s/1.0.0/submit" % allow_code, token=admin_token)
        lifecycle.append({"step": "submit_allow", "response": slim(submit)})
        if ok(submit):
            approve_self = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=admin_token)
            lifecycle.append({"step": "approve_by_creator_admin_should_reject", "response": slim(approve_self)})
            if token_a:
                approve_a1 = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=token_a)
                lifecycle.append({"step": "approve_first_approver_a", "response": slim(approve_a1)})
                if ok(approve_a1):
                    approve_a2 = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=token_a)
                    lifecycle.append({"step": "approve_same_approver_a_again_should_reject",
                                      "response": slim(approve_a2)})
                    if token_b:
                        approve_b = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % allow_code, token=token_b)
                        lifecycle.append({"step": "approve_second_approver_b", "response": slim(approve_b)})
                        active_allow = (ok(approve_b) and isinstance(approve_b.get("data"), dict)
                                        and approve_b["data"].get("status") == "ACTIVE")
            else:
                lifecycle.append({"step": "approve_first_approver_a", "skipped": True,
                                  "reason": "审批账号 A 未创建/登录失败"})
        else:
            not_covered.append("D1-05-01 策略生命周期：submit 失败，后续审批/决策未执行")
    else:
        not_covered.append("D1-05-01 策略生命周期：createDraft 失败（HTTP %s / code %s / msg=%s），"
                           "后续 submit/approve/decide 未执行" % (
                               create_allow.get("http"), create_allow.get("code"), create_allow.get("msg")))

    # ---- DSL 运算符真实决策（全匹配 + 逐项破坏）
    dsl_cases = []
    if active_allow:
        dsl_cases.append({"case": "all_ops_match", "facts": DSL_GOOD_FACTS,
                          "response": slim(http("POST", "/policy/kernel/decide", {
                              "action": action, "resourceType": "LiveProbe", "resourceId": "r-ok",
                              "correlationId": "live-%s-dsl-ok" % RUN_ID,
                              "facts": DSL_GOOD_FACTS}, token=admin_token))})
        for variant in ("GTE", "IN", "CONTAINS", "EXISTS", "NE", "NOT_IN", "EQ", "LTE"):
            f = _dsl_bad_facts(variant)
            resp = http("POST", "/policy/kernel/decide", {
                "action": action, "resourceType": "LiveProbe", "resourceId": "r-" + variant,
                "correlationId": "live-%s-dsl-%s" % (RUN_ID, variant), "facts": f}, token=admin_token)
            dsl_cases.append({"case": "violate_" + variant, "facts": f, "response": slim(resp)})
        dsl_assertions = {}
        if dsl_cases:
            d_ok = dsl_cases[0]["response"].get("data") if isinstance(dsl_cases[0]["response"].get("data"), dict) else {}
            dsl_assertions["all_ops_match_ALLOW"] = ok_plain(dsl_cases[0]["response"]) and d_ok.get("decision") == "ALLOW"
            for c in dsl_cases[1:]:
                c_data = c["response"].get("data") if isinstance(c["response"].get("data"), dict) else {}
                dsl_assertions[c["case"] + "_DENY"] = (ok_plain(c["response"]) and c_data.get("decision") == "DENY")
    else:
        dsl_assertions = {"dsl_evaluated": False}
        not_covered.append("DSL 全运算符真实决策：策略未 ACTIVE，无法走命中/不命中链路（单测覆盖 9 个用例）")
    e_contract = {
        "task": task, "check": "E-CONTRACT 策略冲突测试 + DSL 版本生命周期", **meta,
        "status": "pending",
        "dslCases": dsl_cases,
        "dslAssertions": dsl_assertions,
        "lifecycle": lifecycle,
        "dbSchemaProbe": db_schema_probe(),
    }

    # 冲突策略：同 action 同 priority 相反 effect
    conflict_info = {"created": False, "lifecycle": [], "conflictsResponse": None, "assertions": {}}
    if active_allow:
        deny_create = http("POST", "/policy/kernel/policies", {
            "code": deny_code, "version": "1.0.0", "priority": 100, "effect": "DENY",
            "dsl": {"actions": [action]},
        }, token=admin_token)
        conflict_info["lifecycle"].append({"step": "createDraft_deny", "response": slim(deny_create)})
        if ok(deny_create) and token_a and token_b:
            ds = http("POST", "/policy/kernel/policies/%s/1.0.0/submit" % deny_code, token=admin_token)
            conflict_info["lifecycle"].append({"step": "submit_deny", "response": slim(ds)})
            da1 = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % deny_code, token=token_a)
            conflict_info["lifecycle"].append({"step": "approve_deny_a", "response": slim(da1)})
            da2 = http("POST", "/policy/kernel/policies/%s/1.0.0/approve" % deny_code, token=token_b)
            conflict_info["lifecycle"].append({"step": "approve_deny_b", "response": slim(da2)})
            conflict_info["created"] = ok(da2) and isinstance(da2.get("data"), dict) and da2["data"].get("status") == "ACTIVE"
        cf = http("GET", "/policy/kernel/conflicts", token=admin_token)
        conflict_info["conflictsResponse"] = slim(cf)
        cdata = cf.get("data") if isinstance(cf.get("data"), list) else []
        hit = [c for c in cdata if isinstance(c, dict) and c.get("type") == "EFFECT_CONFLICT"
               and action in (c.get("action") or [])]
        conflict_info["assertions"] = {
            "deny_policy_activated": conflict_info["created"],
            "conflicts_endpoint_200": ok(cf),
            "effect_conflict_detected": len(hit) > 0,
            "matchedConflict": hit[:3],
        }
        if conflict_info["created"]:
            decide_after = http("POST", "/policy/kernel/decide", {
                "action": action, "resourceType": "LiveProbe", "resourceId": "r-deny",
                "correlationId": "live-%s-conflict-deny" % RUN_ID, "facts": DSL_GOOD_FACTS}, token=admin_token)
            conflict_info["lifecycle"].append({"step": "decide_after_conflict_should_deny",
                                               "response": slim(decide_after)})
            dd = decide_after.get("data") if isinstance(decide_after.get("data"), dict) else {}
            conflict_info["assertions"]["deny_overrides_conflict"] = ok(decide_after) and dd.get("decision") == "DENY"
    else:
        not_covered.append("E-CONTRACT 策略冲突测试：ALLOW 策略未激活，未创建冲突对照策略")
    e_contract["conflict"] = conflict_info

    # 回滚：v2 激活后 v1 DEPRECATED，再 rollback v1
    rollback_info = {"steps": [], "assertions": {}}
    if active_allow:
        v2_create = http("POST", "/policy/kernel/policies", {
            "code": allow_code, "version": "2.0.0", "priority": 90, "effect": "ALLOW",
            "dsl": {"actions": [action], "conditions": DSL_ALL_OPS},
        }, token=admin_token)
        rollback_info["steps"].append({"step": "createDraft_v2", "response": slim(v2_create)})
        if ok(v2_create) and token_a and token_b:
            s2 = http("POST", "/policy/kernel/policies/%s/2.0.0/submit" % allow_code, token=admin_token)
            rollback_info["steps"].append({"step": "submit_v2", "response": slim(s2)})
            a1 = http("POST", "/policy/kernel/policies/%s/2.0.0/approve" % allow_code, token=token_a)
            a2 = http("POST", "/policy/kernel/policies/%s/2.0.0/approve" % allow_code, token=token_b)
            rollback_info["steps"].append({"step": "approve_v2_first", "response": slim(a1)})
            rollback_info["steps"].append({"step": "approve_v2_second_activates", "response": slim(a2)})
            rb = http("POST", "/policy/kernel/policies/%s/1.0.0/rollback" % allow_code, token=admin_token)
            rollback_info["steps"].append({"step": "rollback_to_v1", "response": slim(rb)})
            rb_data = rb.get("data") if isinstance(rb.get("data"), dict) else {}
            rollback_info["assertions"] = {
                "v2_activated": ok(a2) and isinstance(a2.get("data"), dict) and a2["data"].get("status") == "ACTIVE",
                "rollback_returns_v1_active": ok(rb) and rb_data.get("status") == "ACTIVE"
                    and rb_data.get("version") == "1.0.0",
            }
        else:
            rollback_info["steps"].append({"step": "rollback_to_v1", "skipped": True,
                                           "reason": "v2 创建或审批账号不可用"})
    else:
        rollback_info["assertions"] = {"rollback": False}
        not_covered.append("回滚 DEPRECATED 真实链路：ALLOW 策略未激活，未执行")
    # psql 回读策略版本状态
    pol_rows = psql_json(
        "select coalesce(json_agg(t order by t.code, t.version), '[]'::json) from ("
        "select policy_id, code, version, priority, effect, status, created_by, approved_by_1, approved_by_2, "
        "to_char(activated_at,'YYYY-MM-DD HH24:MI:SS') as activated_at "
        "from sys_policy_definition where code in ('" + allow_code + "','" + deny_code + "') "
        "order by code, version) t")
    rollback_info["dbReadback"] = pol_rows
    if rollback_info["assertions"].get("v2_activated"):
        codes_status = {("%s@%s" % (r.get("code"), r.get("version"))): r.get("status")
                        for r in (pol_rows.get("rows") or []) if isinstance(r, dict)}
        rollback_info["assertions"]["psql_v1_active_after_rollback"] = (
            codes_status.get(allow_code + "@1.0.0") == "ACTIVE")
        rollback_info["assertions"]["psql_v2_deprecated_after_rollback"] = (
            codes_status.get(allow_code + "@2.0.0") == "DEPRECATED")
    e_contract["rollback"] = rollback_info
    e_contract["status"] = ("passed" if (created and tamper_ok and active_allow
                                         and all(dsl_assertions.values())
                                         and all(conflict_info["assertions"].values())
                                         and all(rollback_info["assertions"].values()))
                            else "failed")
    if active_allow:
        # 决策日志读取（在 perf 之前先记录一次，perf 后再更新）
        pass
    files.append(dump(task, "live_e_contract.json", e_contract))

    # ---- E-PERF: POST /policy/kernel/decide 30 轮 P95
    perf = {"task": task, "check": "E-PERF 决策 P95", **meta, "status": "not_measured",
            "endpoint": "POST /policy/kernel/decide", "rounds": 30}
    if active_allow:
        lat_ms, lat_us, failures, retry429 = [], [], [], 0
        for i in range(30):
            r, tries = http_paced("POST", "/policy/kernel/decide", {
                "action": action, "resourceType": "LiveProbe", "resourceId": "perf-%d" % i,
                "correlationId": "live-%s-perf-%d" % (RUN_ID, i), "facts": DSL_GOOD_FACTS,
            }, token=admin_token)
            retry429 += sum(1 for t in tries if t.get("http") == 429)
            if ok(r) and isinstance(r.get("data"), dict):
                lat_ms.append(r["ms"])
                if isinstance(r["data"].get("latencyUs"), (int, float)):
                    lat_us.append(float(r["data"]["latencyUs"]))
            else:
                failures.append({"i": i, "http": r.get("http"), "code": r.get("code"),
                                 "msg": r.get("msg"), "bodyStatus": body_status(r),
                                 "attempts": len(tries)})
        perf.update({
            "clientLatencyMs": p50_p95(lat_ms),
            "serverDecisionLatencyUs": p50_p95(lat_us),
            "successCount": len(lat_ms), "failureCount": len(failures),
            "failuresSample": failures[:5],
            "rateLimit": {
                "source": "UserQuotaInterceptor 单用户令牌桶（perUserRatePerSecond=20）",
                "retry429": retry429,
                "pacing": "固定 80ms 节奏串行请求，429 按 Retry-After:1 退避重试；仅成功那次计入延迟样本",
            },
            "measurement": "对真实 POST /policy/kernel/decide 串行 30 轮（80ms 节奏 + 429 退避重试），记录客户端+服务端 latencyUs，按分位计算 P50/P95/P99；每轮均真实写决策日志",
        })
        if len(lat_ms) == 30:
            perf["status"] = "passed"
            perf["note"] = "卡片未声明明确 P95 阈值，此处只报告真实测量值，不虚构阈值判定"
        else:
            perf["status"] = "failed"
            perf["reason"] = "存在失败轮次，P95 不可作为有效性能结论"
            not_covered.append("E-PERF 决策 P95：30 轮中存在失败（%d/%d 失败），无有效 P95" % (len(failures), 30))
    else:
        r = http("POST", "/policy/kernel/decide", {
            "action": action, "resourceType": "LiveProbe", "resourceId": "perf-single",
            "correlationId": "live-%s-perf-single" % RUN_ID, "facts": DSL_GOOD_FACTS}, token=admin_token)
        perf["singleAttempt"] = slim(r)
        perf["reason"] = "策略未能激活，POST /policy/kernel/decide 未成功（HTTP %s / code %s / msg=%s），无法进行 30 轮 P95 压测" % (
            r.get("http"), r.get("code"), r.get("msg"))
        not_covered.append("E-PERF 决策 P95：" + perf["reason"])
    files.append(dump(task, "live_e_perf.json", perf))

    # ---- E-TRACE: 决策日志 GET /policy/kernel/decisions + psql 回读
    dec_api, dec_api_tries = http_retry("GET", "/policy/kernel/decisions?action=" + action, token=admin_token)
    dec_rows = psql_json(
        "select coalesce(json_agg(t order by t.decision_id), '[]'::json) from ("
        "select decision_id, action, resource_type, resource_id, subject_id, decision, reason, "
        "obligations, policy_code, policy_version, correlation_id, latency_us, "
        "to_char(decided_at,'YYYY-MM-DD HH24:MI:SS') as decided_at "
        "from sys_policy_decision_log where action='" + action + "' order by decision_id desc limit 100) t")
    rows = dec_rows.get("rows") if isinstance(dec_rows.get("rows"), list) else []
    corr_prefix = "live-%s-" % RUN_ID
    our_rows = [r for r in rows if isinstance(r, dict) and str(r.get("correlation_id", "")).startswith(corr_prefix)]
    trace_assertions = {
        "decisions_endpoint_200": ok(dec_api),
        "psql_rows_found": len(rows) > 0,
        "our_run_rows_found": len(our_rows) > 0,
        "log_has_obligations_and_latency": all(
            r.get("obligations") is not None and r.get("latency_us") is not None for r in our_rows) if our_rows else False,
    }
    e_trace = {
        "task": task, "check": "E-TRACE 决策日志", **meta,
        "status": "passed" if all(trace_assertions.values()) else "failed",
        "decisionsEndpoint": {"endpoint": "GET /policy/kernel/decisions?action=" + action,
                              "attempts": dec_api_tries,
                              "response": slim(dec_api, max_chars=6000)},
        "dbReadback": {"query": "sys_policy_decision_log where action=... order by decision_id desc limit 100",
                       "resultCount": len(rows), "result": {"ok": dec_rows.get("ok"),
                                                           "available": dec_rows.get("available"),
                                                           "error": dec_rows.get("error"),
                                                           "rows": rows[:40]}},
        "assertions": trace_assertions,
        "observed": {"ourRunRows": len(our_rows),
                     "sampleRow": our_rows[0] if our_rows else None},
        "measurement": "真实调用 GET /policy/kernel/decisions 并用 psql 只读回读 sys_policy_decision_log，核对 correlationId/obligations/latency_us",
    }
    if not trace_assertions["psql_rows_found"]:
        not_covered.append("E-TRACE 决策日志落库：本轮 sys_policy_decision_log 无本次 action 行可回读（decide 未成功）")
    files.append(dump(task, "live_e_trace.json", e_trace))

    # ---- E-SEC 汇总（含篡改/自审/红队）
    if created:
        sec_attempts.append({
            "name": "createDraft_tamper_status_active_and_approvers", "response": slim(create_allow),
            "rejected": tamper_ok, "detail": "注入 status=ACTIVE/approvedBy1/approvedBy2 后实际状态="
            + str(create_allow.get("data", {}).get("status") if isinstance(create_allow.get("data"), dict) else None),
        })
    if approve_self is not None:
        sec_attempts.append({
            "name": "creator_self_approve", "response": slim(approve_self),
            "rejected": rejected(approve_self) or "DUAL_APPROVAL" in str(approve_self.get("msg")),
        })
    if approve_a2 is not None:
        sec_attempts.append({
            "name": "same_approver_twice", "response": slim(approve_a2),
            "rejected": rejected(approve_a2) or "DUAL_APPROVAL" in str(approve_a2.get("msg")),
        })
    if active_allow:
        r = http("POST", "/policy/kernel/rbac/check", {"permission": "system:config:list"}, token=token_a)
        sec_attempts.append({
            "name": "normal_user_config_list_allowed_for_parity", "response": slim(r),
            "rejected": False, "expectAllowed": True,
        })
    sec_passed = all(a.get("rejected") for a in sec_attempts
                     if a["name"] not in ("normal_user_config_list_allowed_for_parity",))
    if not sec_passed:
        sec_status = "failed"
    elif not (active_allow and tamper_ok):
        sec_status = "partial"
    else:
        sec_status = "passed"
    e_sec = {
        "task": task, "check": "E-SEC 权限矩阵/红队", **meta,
        "status": sec_status,
        "attempts": sec_attempts,
        "testUsers": {
            "approverA": user_a_info, "approverB": user_b_info, "roleless": user_nr_info,
        },
        "assertions": {"all_attack_attempts_rejected_or_neutralized": sec_passed},
        "measurement": "真实发起无 token/错 token/跨租户登录/无角色用户调管理面/未授权 permission/篡改 createDraft 状态与审批人/创建人自审/同一审批人重复审批等红队尝试",
    }
    if sec_status == "partial":
        e_sec["notCovered"] = [
            "E-SEC 篡改 createDraft 注入 status/approvers、创建人自审、同一审批人重复审批：ALLOW 策略生命周期未跑通（createDraft 失败），"
            "这三项未在真实接口实测，仅由单测 PolicyKernelActionServiceTest 覆盖",
        ]
        not_covered.append(e_sec["notCovered"][0])
    files.append(dump(task, "live_e_sec.json", e_sec))

    # 单测证据（surefire）
    e_unit = {
        "task": task, "check": "unit tests (PolicyKernelActionServiceTest)", **meta,
        "surefire": read_surefire([
            "org.flowengine.system.service.impl.PolicyKernelActionServiceTest",
            "org.flowengine.system.service.impl.ActionGatewayActionServiceTest",
        ]),
    }
    files.append(dump(task, "live_e_unit.json", e_unit))

    e_e2e = {
        "task": task, "check": "E-E2E DSL/双人审批/冲突/回滚/决策日志", **meta,
        "status": "passed" if (created and tamper_ok and active_allow and rollback_info["assertions"].get("rollback_returns_v1_active")
                               and trace_assertions["our_run_rows_found"]) else "failed",
        "steps": lifecycle + conflict_info["lifecycle"] + rollback_info["steps"],
        "assertions": {
            "policy_lifecycle_created_submitted_activated": active_allow,
            "conflict_detected": conflict_info["assertions"].get("effect_conflict_detected", False),
            "rollback_reactivated_v1": rollback_info["assertions"].get("rollback_returns_v1_active", False),
            "decision_log_readback_found": trace_assertions["our_run_rows_found"],
        },
        "measurement": "对 8083 真实执行 createDraft->submit->自审拒绝->双人审批 ACTIVE->冲突检测->v2 激活->rollback v1，并读取决策日志",
    }
    files.append(dump(task, "live_e_e2e.json", e_e2e))

    dims = {"E-CONTRACT": e_contract["status"], "E-PERF": perf["status"],
            "E-TRACE": e_trace["status"], "E-SEC": e_sec["status"], "E-E2E": e_e2e["status"]}
    live = {"verifiedAt": now(), "runId": RUN_ID, "base": BASE, "evidenceFiles": files,
            "dims": dims,
            "observed": {
                "policyAction": action, "allowCode": allow_code, "denyCode": deny_code,
                "createDraftHttp": create_allow.get("http"), "createDraftCode": create_allow.get("code"),
                "createDraftMsg": create_allow.get("msg"),
                "activeAllow": active_allow,
                "dslAssertions": dsl_assertions,
                "conflictAssertions": conflict_info["assertions"],
                "rollbackAssertions": rollback_info["assertions"],
                "perfStatus": perf["status"], "perfClientLatencyMs": perf.get("clientLatencyMs"),
                "decisionRowsReadback": len(rows),
                "unitTests": e_unit["surefire"],
            },
            "notCovered": not_covered,
            "evidenceGradeNote": "仅真实跑通的维度具备运行层证据；任何维度未跑通时不将 evidenceGrade 改写为 E-A"}
    append_summary(task, live)
    return {"status": "ok" if all(v == "passed" for v in dims.values()) else "partial",
            "dims": dims, "evidenceFiles": files, "notCovered": not_covered}


def ok_plain(s: dict) -> bool:
    """slim 后的响应判断（http==200 且 code==200）。"""
    return s.get("http") == 200 and s.get("code") == 200


# ================================================================ D1-05-02

def _masked_map(slim_resp: dict) -> dict:
    d = slim_resp.get("data") if isinstance(slim_resp.get("data"), dict) else {}
    return d.get("fields") if isinstance(d.get("fields"), dict) else {}


def card_d10502(admin_token: str) -> dict:
    task = "D1-05-02"
    files: list[str] = []
    not_covered: list[str] = ["E-E2E 权限配置页：需要前端浏览器操作页面，本轮服务端只做 API 实测，权限配置页 E2E 本轮未覆盖"]
    meta = {"runId": RUN_ID, "generatedAt": now(), "base": BASE}
    normal_info, ntoken = ensure_probe_user(admin_token, "liveu_" + RUN_SHORT, [3])
    roleless_info, nrtoken = ensure_probe_user(admin_token, "livnr_" + RUN_SHORT, None)
    fields = ["phone", "idCard", "bankCard", "salary", "email", "address", "title"]

    # 管理员
    admin_rbac_owned = http("POST", "/policy/kernel/rbac/check", {
        "permission": "system:config:list",
        "resource": {"ownerId": 1, "deptId": 103, "dataScope": "ALL", "tenantId": "000000"},
    }, token=admin_token)
    admin_mask = http("POST", "/policy/kernel/rbac/mask", {"fields": fields}, token=admin_token)
    admin_info = {"http": http("GET", "/system/user/getInfo", token=admin_token).get("http")}

    # 普通用户（非超管，role 3）
    normal_checks = {}
    if ntoken:
        normal_rbac_owned = http("POST", "/policy/kernel/rbac/check", {
            "permission": "system:config:list",
            "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"},
        }, token=ntoken)
        normal_rbac_unowned = http("POST", "/policy/kernel/rbac/check", {
            "permission": "monitor:online:list",
            "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"},
        }, token=ntoken)
        normal_mask = http("POST", "/policy/kernel/rbac/mask", {"fields": fields}, token=ntoken)
        normal_info_api = http("GET", "/system/user/getInfo", token=ntoken)
        normal_checks = {
            "rbacCheck_owned": slim(normal_rbac_owned),
            "rbacCheck_unowned": slim(normal_rbac_unowned),
            "mask": slim(normal_mask),
            "getInfo": {"http": normal_info_api.get("http"), "code": normal_info_api.get("code"),
                        "msg": normal_info_api.get("msg")},
        }
        normal_rbac_ok = ok(normal_rbac_owned) and isinstance(normal_rbac_owned.get("data"), dict) \
            and normal_rbac_owned["data"].get("allowed") is True \
            and normal_rbac_owned["data"].get("dataScope") == "DEPT"
        spoof_ignored = ok(normal_rbac_owned) and isinstance(normal_rbac_owned.get("data"), dict) \
            and str(normal_rbac_owned["data"].get("deptId")) == "103" \
            and normal_rbac_owned["data"].get("dataScope") != "ALL"
        unowned_denied = ok(normal_rbac_unowned) and isinstance(normal_rbac_unowned.get("data"), dict) \
            and normal_rbac_unowned["data"].get("allowed") is False
        normal_mask_data = normal_mask.get("data") if isinstance(normal_mask.get("data"), dict) else {}
        normal_mask_ok = ok(normal_mask) and normal_mask_data.get("masked") is True \
            and isinstance(normal_mask_data.get("maskedFields"), list) \
            and set(normal_mask_data["maskedFields"]) == {"phone", "idCard", "bankCard", "salary", "email", "address"} \
            and all((normal_mask_data.get("fields") or {}).get(f) == "***"
                    for f in ("phone", "idCard", "bankCard", "salary", "email", "address")) \
            and (normal_mask_data.get("fields") or {}).get("title") == "<authorized>"
    else:
        normal_rbac_ok = spoof_ignored = unowned_denied = normal_mask_ok = False
        not_covered.append("普通用户 rbac/check 与 mask 实测：测试账号创建/登录失败（详见 observed.probeUsers）")

    admin_rbac_data = admin_rbac_owned.get("data") if isinstance(admin_rbac_owned.get("data"), dict) else {}
    admin_mask_data = admin_mask.get("data") if isinstance(admin_mask.get("data"), dict) else {}
    admin_rbac_ok = ok(admin_rbac_owned) and admin_rbac_data.get("allowed") is True \
        and admin_rbac_data.get("dataScope") == "ALL"
    admin_mask_ok = ok(admin_mask) and admin_mask_data.get("masked") is False \
        and (admin_mask_data.get("maskedFields") or []) == []

    # 无 token / 错 token / 无角色用户调用 rbac 控制面
    bypass = []
    bypass.append({"name": "rbac_check_no_token", "response": slim(http("POST", "/policy/kernel/rbac/check",
                  {"permission": "system:config:list"}, token=None)), "rejected": True})
    bypass[-1]["rejected"] = rejected_http_result(bypass[-1]["response"])
    bypass.append({"name": "rbac_check_wrong_token", "response": slim(http("POST", "/policy/kernel/rbac/check",
                  {"permission": "system:config:list"}, token="invalid-token-live")), "rejected": True})
    bypass[-1]["rejected"] = rejected_http_result(bypass[-1]["response"])
    if nrtoken:
        r = http("POST", "/policy/kernel/rbac/check", {"permission": "system:config:list"}, token=nrtoken)
        bypass.append({"name": "roleless_user_rbac_check", "response": slim(r), "rejected": rejected(r)})
        r = http("POST", "/policy/kernel/rbac/mask", {"fields": fields}, token=nrtoken)
        bypass.append({"name": "roleless_user_rbac_mask", "response": slim(r), "rejected": rejected(r)})
        r = http("GET", "/policy/kernel/decisions", token=nrtoken)
        bypass.append({"name": "roleless_user_decisions", "response": slim(r), "rejected": rejected(r)})
    else:
        not_covered.append("无角色用户越权 API 拒绝：测试账号创建/登录失败")
    bypass_ok = all(b["rejected"] for b in bypass)

    e2e_assertions = {
        "admin_rbac_allowed_dataScope_ALL": admin_rbac_ok,
        "admin_mask_not_masked": admin_mask_ok,
        "normal_user_rbac_owned_allowed_dataScope_DEPT": normal_rbac_ok,
        "normal_user_unowned_permission_denied": unowned_denied,
        "normal_user_mask_masks_six_sensitive_fields": normal_mask_ok,
        "normal_user_spoofed_resource_ignored": spoof_ignored,
        "unauthorized_api_attempts_rejected": bypass_ok,
    }
    e_e2e = {
        "task": task, "check": "E-E2E rbac/check + rbac/mask 真实 HTTP 实测（超管 vs 普通用户）", **meta,
        "status": "passed" if all(e2e_assertions.values()) else "failed",
        "admin": {"rbacCheck": slim(admin_rbac_owned), "mask": slim(admin_mask), "getInfoHttp": admin_info},
        "normalUser": {"username": normal_info.get("username"), **normal_checks},
        "assertions": e2e_assertions,
        "notCovered": list(not_covered),
        "measurement": "真实 HTTP 调用 POST /policy/kernel/rbac/check 与 POST /policy/kernel/rbac/mask，对比超管(admin)与普通用户(role test1)返回",
    }
    files.append(dump(task, "live_e_e2e.json", e_e2e))

    e_parity = {
        "task": task, "check": "E-PARITY 传统授权", **meta,
        "status": "passed" if (admin_rbac_ok and normal_rbac_ok and unowned_denied) else "failed",
        "observed": {
            "legacySources": ["menuPermission", "rolePermission", "superAdmin"],
            "superAdmin": {"allowed": admin_rbac_data.get("allowed"), "dataScope": admin_rbac_data.get("dataScope"),
                           "roles": admin_rbac_data.get("roles")},
            "normalUser": {"allowed": normal_checks.get("rbacCheck_owned", {}).get("data", {}).get("allowed")
                           if isinstance(normal_checks.get("rbacCheck_owned"), dict) else None,
                           "dataScope": normal_checks.get("rbacCheck_owned", {}).get("data", {}).get("dataScope")
                           if isinstance(normal_checks.get("rbacCheck_owned"), dict) else None,
                           "roles": normal_checks.get("rbacCheck_owned", {}).get("data", {}).get("roles")
                           if isinstance(normal_checks.get("rbacCheck_owned"), dict) else None},
            "unownedPermission": normal_checks.get("rbacCheck_unowned", {}).get("data")
            if isinstance(normal_checks.get("rbacCheck_unowned"), dict) else None,
        },
        "assertions": {
            "super_admin_allowed_ALL": admin_rbac_ok,
            "normal_user_owned_permission_allowed_DEPT": normal_rbac_ok,
            "normal_user_unowned_permission_denied": unowned_denied,
            "spoofed_resource_cannot_escalate_to_ALL": spoof_ignored,
        },
        "measurement": "对比传统 menu/role/superAdmin 语义在 /policy/kernel/rbac/check 的实际返回（本轮未构造既有页面授权 UI 对照）",
        "notCovered": ["E-PARITY 页面级对照：未用前端浏览器走原权限配置页，仅服务端 API 对照"],
    }
    files.append(dump(task, "live_e_parity.json", e_parity))

    e_sec = {
        "task": task, "check": "E-SEC 字段/行级越权", **meta,
        "status": "passed" if (normal_mask_ok and spoof_ignored and unowned_denied and bypass_ok) else "failed",
        "fieldLevel": {
            "adminMask": slim(admin_mask),
            "normalMask": normal_checks.get("mask"),
            "assertions": {
                "normal_sensitive_fields_returned_as_stars": normal_mask_ok,
                "admin_not_masked": admin_mask_ok,
            },
        },
        "rowLevel": {
            "spoofedResourceRequest": {"permission": "system:config:list",
                                      "resource": {"ownerId": 1, "deptId": 1, "dataScope": "ALL", "tenantId": "999999"}},
            "normalResponse": normal_checks.get("rbacCheck_owned"),
            "assertions": {
                "spoof_ignored_dataScope_stays_DEPT": spoof_ignored,
                "unowned_permission_denied": unowned_denied,
            },
        },
        "unauthorizedApiAttempts": bypass,
        "assertions": {
            "all_unauthorized_api_attempts_rejected": bypass_ok,
            "field_level_masking_enforced": normal_mask_ok and admin_mask_ok,
            "row_level_spoof_ineffective": spoof_ignored,
        },
        "probeUsers": {"normal": normal_info, "roleless": roleless_info},
        "measurement": "真实 HTTP 实测超管/普通用户/无角色用户的 rbac/check、rbac/mask、decisions；记录伪造 resource 与未授权 permission 的真实返回",
        "notCovered": ["权限配置页前端 E2E：需要前端浏览器，本轮未覆盖"],
    }
    files.append(dump(task, "live_e_sec.json", e_sec))

    dims = {"E-E2E": e_e2e["status"], "E-PARITY": e_parity["status"], "E-SEC": e_sec["status"]}
    live = {"verifiedAt": now(), "runId": RUN_ID, "base": BASE, "evidenceFiles": files,
            "dims": dims,
            "observed": {
                "adminRbac": {"allowed": admin_rbac_data.get("allowed"),
                              "dataScope": admin_rbac_data.get("dataScope")},
                "normalMaskedFields": normal_checks.get("mask", {}).get("data", {}).get("maskedFields")
                if isinstance(normal_checks.get("mask"), dict) else None,
                "probeUsers": {"normal": normal_info.get("username"), "normalCreated": normal_info.get("created"),
                               "rolelessCreated": roleless_info.get("created")},
            },
            "notCovered": not_covered,
            "evidenceGradeNote": "权限配置页 E2E 需前端浏览器未覆盖，故不将 evidenceGrade 改写为 E-A"}
    append_summary(task, live)
    return {"status": "ok" if all(v == "passed" for v in dims.values()) else "partial",
            "dims": dims, "evidenceFiles": files, "notCovered": not_covered}


def rejected_http_result(slim_resp: dict) -> bool:
    return not (slim_resp.get("http") == 200 and slim_resp.get("code") == 200)


# ================================================================ main

def main() -> int:
    ap = argparse.ArgumentParser(description="D1-03-01/02、D1-05-01/02 真实运行层证据")
    ap.add_argument("--card", action="append", default=[],
                    help="只跑指定卡（可重复）: D1-03-01 D1-03-02 D1-05-01 D1-05-02")
    args = ap.parse_args()
    cards = args.card or ["D1-03-01", "D1-03-02", "D1-05-01", "D1-05-02"]

    log("RUN_ID=%s base=%s" % (RUN_ID, BASE))
    lr, admin_token = login_user(ADMIN_USER, ADMIN_PASS)
    if not admin_token:
        log("admin 登录失败: %s" % json.dumps(login_summary(lr, admin_token), ensure_ascii=False))
        return 2
    log("admin 登录成功，token 长度=%d" % len(admin_token))

    runners = {
        "D1-03-01": card_d10301,
        "D1-03-02": card_d10302,
        "D1-05-01": card_d10501,
        "D1-05-02": card_d10502,
    }
    results = {}
    for name in cards:
        fn = runners.get(name)
        if not fn:
            results[name] = {"status": "skipped", "reason": "unknown card"}
            continue
        log("开始 %s ..." % name)
        try:
            res = fn(admin_token)
            results[name] = res
            log("%s 完成: %s" % (name, json.dumps({"status": res["status"], "dims": res["dims"]}, ensure_ascii=False)))
        except Exception as e:  # noqa: BLE001
            results[name] = {"status": "error", "error": "%s: %s" % (type(e).__name__, e)}
            log("%s 异常: %s: %s" % (name, type(e).__name__, e))
    log("汇总: " + json.dumps({k: v.get("status") for k, v in results.items()}, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
