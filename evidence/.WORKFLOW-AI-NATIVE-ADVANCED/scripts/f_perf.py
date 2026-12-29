# -*- coding: utf-8 -*-
"""F 包：只读 Action 小规模稳态压测（本机同机 dev 单实例）。

用法: py -3 f_perf.py [port=8096] [concurrency=8] [total=200]
对 workflow.todo.list / workflow.precheck 各发 total 次（concurrency 并发），
记录客户端延迟 p50/p95/p99、成功率与业务状态；不调用任何写 Action。
产物: F_perf.json
"""
import http.client
import json
import statistics
import sys
import threading
import time
import uuid
from pathlib import Path

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
CONCURRENCY = int(sys.argv[2]) if len(sys.argv) > 2 else 8
TOTAL = int(sys.argv[3]) if len(sys.argv) > 3 else 200
HOST = "127.0.0.1"
ROOT = Path(r"D:\dev\ddsoft-oa-service")
EVID = ROOT / "evidence" / ".WORKFLOW-AI-NATIVE-ADVANCED"
ENV_FILE = Path(r"D:\dev\ddsoft-oa-web\.env.dev.local")
WEB_ENV = Path(r"D:\dev\ddsoft-oa-web\.env")
DEFAULT_CLIENT_ID = "e5cd7e4891bf95d1d19206ce24a7b32e"

_lock = threading.Lock()


def parse_env(path):
    out = {}
    for line in path.read_text(encoding="utf-8-sig").splitlines():
        s = line.strip()
        if not s or s.startswith("#") or "=" not in s:
            continue
        k, v = s.split("=", 1)
        out[k.strip()] = v.strip().strip('"').strip("'")
    return out


def login():
    env = parse_env(ENV_FILE)
    web = parse_env(WEB_ENV)
    client_id = web.get("VITE_APP_CLIENT_ID") or DEFAULT_CLIENT_ID
    body = json.dumps({
        "tenantId": env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000",
        "clientId": client_id, "grantType": "password",
        "username": env.get("VITE_AUTO_LOGIN_USERNAME"),
        "password": env.get("VITE_AUTO_LOGIN_PASSWORD"),
        "browser": "Chrome", "os": "Windows",
    }).encode("utf-8")
    conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
    conn.request("POST", "/auth/login", body=body,
                  headers={"Content-Type": "application/json", "clientid": client_id})
    resp = conn.getresponse()
    raw = resp.read().decode("utf-8", "replace")
    conn.close()
    p = json.loads(raw)
    token = (p.get("data") or {}).get("access_token") or (p.get("data") or {}).get("accessToken")
    if not token:
        raise RuntimeError(f"login failed http={resp.status} body={raw[:500]}")
    return token, client_id


def pct(sorted_vals, q):
    if not sorted_vals:
        return None
    if len(sorted_vals) == 1:
        return round(sorted_vals[0], 2)
    pos = (len(sorted_vals) - 1) * q
    lo = int(pos)
    hi = min(lo + 1, len(sorted_vals) - 1)
    return round(sorted_vals[lo] + (sorted_vals[hi] - sorted_vals[lo]) * (pos - lo), 2)


def one_request(conn, token, client_id, action, args, idx):
    rk = f"fperf-{action.split('.')[-1]}-{uuid.uuid4().hex[:8]}-{idx}"
    body = json.dumps({"action": action, "version": "1.0.0", "args": args,
                       "requestKey": rk, "caller": "f-perf-readonly",
                       "agent": False, "dryRun": False}, ensure_ascii=False).encode("utf-8")
    headers = {"Content-Type": "application/json", "Authorization": "Bearer " + token,
               "clientid": client_id, "Connection": "keep-alive"}
    t0 = time.perf_counter()
    try:
        conn.request("POST", "/action/invoke", body=body, headers=headers)
        resp = conn.getresponse()
        raw = resp.read().decode("utf-8", "replace")
        ms = (time.perf_counter() - t0) * 1000
        http_status = resp.status
    except Exception as e:  # noqa: BLE001
        ms = (time.perf_counter() - t0) * 1000
        return {"ok": False, "ms": round(ms, 2), "http": None,
                "error": f"{type(e).__name__}: {e}"}
    try:
        p = json.loads(raw)
    except Exception:
        p = {}
    outer_code = p.get("code")
    data = p.get("data") if isinstance(p, dict) else None
    inner_status = data.get("status") if isinstance(data, dict) else None
    data_ready = data.get("dataReady") if isinstance(data, dict) else None
    # 传输+网关信封成功；业务 FAILED 单独计数（INCOMPLETE/dataReady=false 属诚实响应，不算失败）
    ok = http_status == 200 and outer_code == 200 and inner_status != "FAILED"
    return {"ok": ok, "ms": round(ms, 2), "http": http_status, "outerCode": outer_code,
            "innerStatus": inner_status, "dataReady": data_ready,
            "errorCode": (data or {}).get("code") if isinstance(data, dict) else None,
            "msg": ((p.get("msg") if isinstance(p, dict) else "") or "")[:200]}


def run_action(action, args, token, client_id):
    # warmup（顺序 10 次，不计入统计）
    warm = http.client.HTTPConnection(HOST, PORT, timeout=30)
    for i in range(10):
        try:
            one_request(warm, token, client_id, action, args, f"w{i}")
        except Exception:
            pass
    warm.close()

    results = []
    errors = []
    counter = {"i": 0}

    def worker():
        conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
        while True:
            with _lock:
                if counter["i"] >= TOTAL:
                    break
                idx = counter["i"]
                counter["i"] += 1
            r = one_request(conn, token, client_id, action, args, idx)
            with _lock:
                results.append(r)
                if not r.get("ok") and len(errors) < 10:
                    errors.append({k: r.get(k) for k in ("http", "outerCode", "innerStatus",
                                                          "errorCode", "msg", "error")})
            if r.get("http") is None:
                try:
                    conn.close()
                except Exception:
                    pass
                conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
        conn.close()

    t0 = time.perf_counter()
    threads = [threading.Thread(target=worker) for _ in range(CONCURRENCY)]
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    wall = time.perf_counter() - t0

    lats = sorted(r["ms"] for r in results if "ms" in r)
    ok_n = sum(1 for r in results if r.get("ok"))
    http_err = sum(1 for r in results if r.get("http") and r["http"] >= 400)
    business_failed = sum(1 for r in results if r.get("innerStatus") == "FAILED")
    data_ready_false = sum(1 for r in results if r.get("dataReady") is False)
    return {
        "action": action, "args": args, "total": len(results), "concurrency": CONCURRENCY,
        "success": ok_n, "successRate": round(ok_n / len(results), 4) if results else None,
        "httpErrorCount": http_err, "businessFailedCount": business_failed,
        "dataReadyFalseCount": data_ready_false,
        "wallSeconds": round(wall, 3),
        "throughputRps": round(len(results) / wall, 2) if wall else None,
        "latencyMs": {
            "min": lats[0] if lats else None,
            "p50": pct(lats, 0.50), "p90": pct(lats, 0.90),
            "p95": pct(lats, 0.95), "p99": pct(lats, 0.99),
            "max": lats[-1] if lats else None,
            "mean": round(statistics.fmean(lats), 2) if lats else None,
        },
        "sampleErrors": errors,
    }


def main():
    token, client_id = login()
    print(f"login ok tokenLen={len(token)}", flush=True)
    actions = [
        ("workflow.todo.list", {"limit": 10}),
        ("workflow.precheck", {"title": "F包只读压测预审单", "formData": {}}),
    ]
    out = {
        "target": f"http://{HOST}:{PORT}",
        "environment": {
            "mode": "本机同机 dev 单实例（Windows + 本机 PG 18.7 Docker 转发 + 本机 Redis）",
            "concurrency": CONCURRENCY, "totalPerAction": TOTAL, "warmupPerAction": 10,
            "client": "Python py -3 http.client 多线程；客户端墙钟延迟，非服务端耗时",
            "readOnly": True,
            "note": "precheck 无金额/表单变量，预期诚实 INCOMPLETE/dataReady=false，不计为失败；"
                    "网关审计表会产生只读调用审计行（非业务表数据变更）。",
        },
        "startedAt": time.strftime("%Y-%m-%d %H:%M:%S"),
        "results": [],
    }
    for action, args in actions:
        print(f"perf {action} ...", flush=True)
        r = run_action(action, args, token, client_id)
        out["results"].append(r)
        print(json.dumps(r, ensure_ascii=False)[:900], flush=True)
    out["finishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    (EVID / "F_perf.json").write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print("written F_perf.json")


if __name__ == "__main__":
    main()
