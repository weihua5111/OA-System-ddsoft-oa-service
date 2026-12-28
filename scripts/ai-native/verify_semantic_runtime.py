#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""六模块 -02 语义底座运行时证据：规则 tests 真实执行 + Context Envelope 真实 HTTP 裁剪（20261226-chenweihua）。

为什么需要它：
  `-02` 任务卡验收除静态契约外还要求「规则测试样例通过」「越权上下文裁剪 0 泄漏」。
  旧验证器只做磁盘契约核对，规则 tests 未被执行、Context Envelope 也未真实调用。
  本脚本：
    1) 用 rule_tests_runner 真实执行任务声明的规则 tests，落 `e_rule_tests.json`；
    2) 对真实 Spring Boot 服务 POST /context/envelope，校验未登录拒绝、越权/不存在对象不泄漏、
       只返回 Manifest 已声明属性、tokenBudget 裁剪与快照回放，落 `e_context_trim.json`。

运行前需真实后端在线（地址由 --base 或环境变量 OA_AI_BASE 指定）且 PostgreSQL 可读样本行。
"""
from __future__ import annotations

import argparse
import json
import os
import sys
import urllib.error
import urllib.request
from datetime import datetime
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(Path(__file__).resolve().parent))

from rule_tests_runner import rules_for_task, run_rules  # noqa: E402
from runtime_base import EVIDENCE_BASE_LABEL, resolve_base  # noqa: E402
from verify_semantic_base import TASKS  # noqa: E402

BASE = (os.environ.get("OA_AI_BASE") or "").rstrip("/")

# 20261226-chenweihua：每个 -02 任务至少验证一个真实 ObjectType 的 Context Envelope。
TASK_OBJECTS: dict[str, list[str]] = {
    "D2-04-02": ["CalendarEvent"],
    "D2-07-02": ["HelpDocsConfig", "HelpDoc"],
    "D2-08-02": ["FileRecord"],
    "D2-09-02": ["InfoPortalArticle"],
    "D3-07-02": ["DataQueryConfig"],
    "D5-03-03": ["D5OkrObjective"],
}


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


def _db_connect():
    import psycopg2

    host = os.environ.get("PGHOST", "127.0.0.1")
    port = int(os.environ.get("PGPORT", "5432"))
    db = os.environ.get("PGDATABASE", "postgres")
    user = os.environ.get("PGUSER", "postgres")
    pw = os.environ.get("PGPASSWORD") or os.environ.get("D2_PG_PASSWORD") or _pg_password(host, port, user)
    return psycopg2.connect(host=host, port=port, dbname=db, user=user, password=pw, connect_timeout=5)


def _http(method: str, path: str, token: str | None = None, body: dict | None = None,
          timeout: float = 20) -> dict[str, Any]:
    headers = {"Content-Type": "application/json"}
    if token:
        headers["Authorization"] = "Bearer " + token
    data = json.dumps(body, ensure_ascii=False).encode("utf-8") if body is not None else None
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw = r.read().decode("utf-8", "replace")
            j = json.loads(raw) if raw else {}
            return {"http": r.status, "code": j.get("code"), "body": j}
    except urllib.error.HTTPError as e:
        raw = e.read().decode("utf-8", "replace")
        try:
            j = json.loads(raw)
        except ValueError:
            j = {"raw": raw[:300]}
        return {"http": e.code, "code": j.get("code"), "body": j}
    except Exception as e:  # noqa: BLE001 - 连接失败如实返回
        return {"http": 0, "code": None, "body": {"error": f"{type(e).__name__}: {e}"}}


def _login() -> str:
    from e2e_im_ai_native import LOGIN_BODY

    req = urllib.request.Request(BASE + "/auth/login", data=LOGIN_BODY,
                                 headers={"Content-Type": "application/json"}, method="POST")
    with urllib.request.urlopen(req, timeout=10) as r:
        return json.loads(r.read().decode("utf-8"))["data"]["access_token"]


def _ok(res: dict[str, Any]) -> bool:
    return res.get("http") == 200 and res.get("code") == 200


def _data(res: dict[str, Any]) -> dict[str, Any]:
    value = (res.get("body") or {}).get("data")
    return value if isinstance(value, dict) else {}


def _as_int(value: Any) -> int | None:
    """20261226-chenweihua：后端把 tokenBudget/tokenUsed 序列化为字符串，统一转 int 再比较，避免类型误判。"""
    try:
        return int(value)
    except (TypeError, ValueError):
        return None


def _manifest(object_type: str) -> dict[str, Any]:
    for path in sorted((ROOT / "spec" / "ontology").glob("*.json")):
        try:
            data = json.loads(path.read_text(encoding="utf-8-sig"))
        except (ValueError, OSError):
            continue
        if isinstance(data, dict) and data.get("object_type") == object_type:
            return data
    return {}


def _sample_id(conn, table: str, pk: str, object_type: str) -> tuple[Any, str]:
    cur = conn.cursor()
    where = "tenant_id = '000000'"
    if table == "sys_personal_config":
        where += " AND config_key = 'help_docs_config'"
    cur.execute(f"SELECT {pk}, tenant_id FROM {table} WHERE {where} ORDER BY {pk} DESC LIMIT 1")
    row = cur.fetchone()
    if row is None:
        cur.execute(f"SELECT {pk}, tenant_id FROM {table} ORDER BY {pk} DESC LIMIT 1")
        row = cur.fetchone()
    if row is None:
        raise RuntimeError(f"{object_type} 样本表 {table} 无数据，无法做真实上下文裁剪验证")
    return row[0], str(row[1])


def _envelope(token: str | None, object_type: str, object_id: Any, budget: int,
              focus: str = "", caller: str = "verify-runtime") -> dict[str, Any]:
    body = {
        "objectType": object_type,
        "objectId": str(object_id),
        "purpose": "verify-semantic-runtime",
        "tokenBudget": budget,
        "focus": focus,
        "caller": caller,
    }
    return _http("POST", "/context/envelope", token, body, timeout=25)


def _probe_object(conn, token: str, object_type: str) -> dict[str, Any]:
    manifest = _manifest(object_type)
    table = str(manifest.get("table") or "")
    pk = str(manifest.get("primary_key") or "id")
    declared = {str(p.get("name")) for p in (manifest.get("properties") or []) if isinstance(p, dict)}
    object_id, tenant_id = _sample_id(conn, table, pk, object_type)
    cases: list[dict[str, Any]] = []

    def add(name: str, ok: bool, detail: str, **extra: Any) -> None:
        cases.append({"name": name, "ok": bool(ok), "detail": detail, **extra})

    # 1) 未登录：401 拒绝，响应不携带上下文数据
    unauth = _envelope(None, object_type, object_id, 8000)
    leaked = "fields" in json.dumps(unauth.get("body") or {}, ensure_ascii=False)
    add("unauthenticated_denied_no_leak", unauth.get("http") == 401 and not leaked,
        f"http={unauth.get('http')} leakedFields={leaked}")

    # 2) 伪造令牌：401 拒绝
    forged = _envelope("forged-token-verify", object_type, object_id, 8000)
    forged_leak = "fields" in json.dumps(forged.get("body") or {}, ensure_ascii=False)
    add("forged_token_denied_no_leak", forged.get("http") == 401 and not forged_leak,
        f"http={forged.get('http')} leakedFields={forged_leak}")

    # 3) 不存在/无权访问对象：错误返回且不泄漏字段
    missing = _envelope(token, object_type, "9000000000000000001", 8000)
    missing_blob = json.dumps(missing.get("body") or {}, ensure_ascii=False)
    missing_ok = (not _ok(missing)) and ("fields" not in missing_blob) and (
        "CONTEXT_OBJECT_NOT_FOUND" in missing_blob or "不存在" in missing_blob or "无权" in missing_blob)
    add("not_found_no_leak", missing_ok,
        f"http={missing.get('http')} code={missing.get('code')} blob={missing_blob[:160]}")

    # 4) 完整信封：只返回 Manifest 已声明属性（0 未声明列泄漏）
    full = _envelope(token, object_type, object_id, 8000)
    full_data = _data(full)
    fields = full_data.get("fields") if isinstance(full_data.get("fields"), dict) else {}
    unexpected = sorted(set(fields) - declared)
    extra_declared = sorted((set(full_data.get("maskedFields") or []) | set(full_data.get("clippedFields") or [])) - declared)
    full_ok = (_ok(full) and len(fields) > 0 and full_data.get("permissionFiltered") is True
               and full_data.get("objectType") == object_type
               and _as_int(full_data.get("tokenBudget")) == 8000
               and not unexpected and not extra_declared
               and full_data.get("contextId") is not None)
    add("declared_fields_only_zero_leak", full_ok,
        f"http={full.get('http')} fields={sorted(fields)} unexpected={unexpected} extra={extra_declared} "
        f"tokenUsed={full_data.get('tokenUsed')}",
        fields=sorted(fields), tokenUsed=full_data.get("tokenUsed"), maskedFields=full_data.get("maskedFields"))

    # 5) 预算裁剪：tokenBudget=128 时不得越过预算继续塞入超长字段
    small = _envelope(token, object_type, object_id, 128, focus="content")
    small_data = _data(small)
    small_fields = small_data.get("fields") if isinstance(small_data.get("fields"), dict) else {}
    full_chars = sum(len(str(v)) for v in fields.values())
    small_chars = sum(len(str(v)) for v in small_fields.values())
    need_trim = full_chars > 128 * 4
    trimmed = bool(small_data.get("truncated")) or bool(small_data.get("clippedFields"))
    if need_trim:
        trim_ok = _ok(small) and _as_int(small_data.get("tokenBudget")) == 128 and trimmed and small_chars < full_chars
    else:
        trim_ok = _ok(small) and _as_int(small_data.get("tokenBudget")) == 128
    add("budget_trim_within_limit", trim_ok,
        f"http={small.get('http')} budget={small_data.get('tokenBudget')} truncated={small_data.get('truncated')} "
        f"clipped={small_data.get('clippedFields')} fullChars={full_chars} smallChars={small_chars} "
        f"tokenUsed={small_data.get('tokenUsed')}",
        tokenUsed=small_data.get("tokenUsed"), budget=small_data.get("tokenBudget"),
        truncated=small_data.get("truncated"), clippedFields=small_data.get("clippedFields"))

    # 6) 快照回放：contextId 可回放且 checksum 一致
    context_id = full_data.get("contextId")
    if context_id is None:
        add("snapshot_replay_checksum", False, "full envelope 未返回 contextId")
    else:
        replay = _http("GET", f"/context/snapshot/{context_id}", token)
        rd = _data(replay)
        semantic = rd.get("semantic") if isinstance(rd.get("semantic"), dict) else {}
        replay_ok = (_ok(replay) and rd.get("checksum") == full_data.get("semanticChecksum")
                     and rd.get("objectType") == object_type
                     and semantic.get("objectType") == object_type)
        add("snapshot_replay_checksum", replay_ok,
            f"http={replay.get('http')} checksumMatch={rd.get('checksum') == full_data.get('semanticChecksum')} "
            f"snapshotId={context_id}")

    passed = sum(1 for c in cases if c["ok"])
    return {
        "objectType": object_type,
        "table": table,
        "objectId": str(object_id),
        "tenantId": tenant_id,
        "manifestProperties": sorted(declared),
        "cases": cases,
        "passed": passed,
        "total": len(cases),
        "status": "passed" if passed == len(cases) else "failed",
    }


def run_task_runtime(task: str, token: str | None, conn) -> dict[str, Any]:
    rules = run_rules(rules_for_task(task))
    rule_evidence = {
        "task": task,
        "status": rules["status"],
        "rules": rules["rules"],
        "total": rules["total"],
        "passed": rules["passed"],
        "failed": rules["failed"],
        "measuredAt": _now(),
        "measurement": "scripts/ai-native/rule_tests_runner.py 真实执行 spec/ontology/rules/*.json 的 tests 样例（逐条 given→expect）",
        "results": rules["results"],
    }
    object_results: list[dict[str, Any]] = []
    for object_type in TASK_OBJECTS[task]:
        object_results.append(_probe_object(conn, token, object_type))
    total_cases = sum(o["total"] for o in object_results)
    passed_cases = sum(o["passed"] for o in object_results)
    context_evidence = {
        "task": task,
        "status": "passed" if object_results and all(o["status"] == "passed" for o in object_results) else "failed",
        "base": EVIDENCE_BASE_LABEL,
        "measuredAt": _now(),
        "objects": object_results,
        "totalCases": total_cases,
        "passedCases": passed_cases,
        "measurement": (
            "真实 HTTP 调用 Spring Boot ContextEnvelopeController（POST /context/envelope、GET /context/snapshot/{id}）"
            "并对真实 PostgreSQL 样本行验证：未登录/伪造令牌 401 拒绝、不存在对象不泄漏、只返回 ObjectType Manifest 已声明属性、"
            "tokenBudget 裁剪与快照回放 checksum 一致"
        ),
    }
    return {"task": task, "ruleEvidence": rule_evidence, "contextEvidence": context_evidence}


def main() -> int:
    parser = argparse.ArgumentParser(description="生成六模块 -02 运行时证据（规则 tests + 上下文裁剪）")
    parser.add_argument("--task", default=None, help="单个任务 ID，如 D2-04-02；缺省为全部六个")
    parser.add_argument("--base", default=None, help="被测后端地址（缺省读环境变量 OA_AI_BASE）")
    parser.add_argument("--write", action="store_true", help="把 e_rule_tests.json / e_context_trim.json 写入 evidence/<task>/")
    args = parser.parse_args()

    global BASE
    BASE = resolve_base(args.base)
    tasks = [args.task] if args.task else list(TASK_OBJECTS)
    for task in tasks:
        if task not in TASK_OBJECTS or task not in TASKS:
            print(f"[semantic-runtime] unknown task {task}")
            return 1
    token = _login()
    conn = _db_connect()
    all_ok = True
    try:
        for task in tasks:
            result = run_task_runtime(task, token, conn)
            re_, ce = result["ruleEvidence"], result["contextEvidence"]
            ok = re_["status"] == "passed" and ce["status"] == "passed"
            all_ok = all_ok and ok
            print(f"[semantic-runtime] {task} rules={re_['passed']}/{re_['total']} "
                  f"context={ce['passedCases']}/{ce['totalCases']} status={'passed' if ok else 'failed'} base={BASE}")
            if not ok:
                for obj in ce["objects"]:
                    for case in obj["cases"]:
                        if not case["ok"]:
                            print("   FAIL", obj["objectType"], case["name"], case["detail"])
                for rule in re_["results"]:
                    if rule["status"] != "passed":
                        print("   FAIL rule", rule["rule"])
            if args.write:
                out_dir = ROOT / "evidence" / task
                out_dir.mkdir(parents=True, exist_ok=True)
                (out_dir / "e_rule_tests.json").write_text(
                    json.dumps(re_, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
                (out_dir / "e_context_trim.json").write_text(
                    json.dumps(ce, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    finally:
        conn.close()
    return 0 if all_ok else 1


if __name__ == "__main__":
    raise SystemExit(main())
