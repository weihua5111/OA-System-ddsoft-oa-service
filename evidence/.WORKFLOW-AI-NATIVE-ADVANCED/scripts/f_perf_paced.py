# -*- coding: utf-8 -*-
"""F 包：限速稳态压测（在应用单用户令牌桶阈值内节流）。

背景：flowengine.capacity 默认在线 0 档 = 单用户在途 16、速率 20 req/s、burst 20；
无节流 8 并发 ×200 次突发被 429（见 F_perf_burst8x200.json）。
本脚本全局节流到 RATE_RPS（默认 10），4 worker，每 Action 200 次；
延迟分位仅统计成功请求，429/错误单独计数，不重试。
产物：F_perf.json（含 burst 摘要引用 + paced 结果）。
"""
import http.client
import json
import statistics
import sys
import threading
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import f_perf as fp  # noqa: E402

PORT = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
CONCURRENCY = int(sys.argv[2]) if len(sys.argv) > 2 else 4
TOTAL = int(sys.argv[3]) if len(sys.argv) > 3 else 200
RATE_RPS = float(sys.argv[4]) if len(sys.argv) > 4 else 10.0
HOST = "127.0.0.1"
EVID = fp.EVID

_pacer_lock = threading.Lock()
_next_slot = [time.perf_counter()]


def pace():
    with _pacer_lock:
        now = time.perf_counter()
        slot = max(now, _next_slot[0])
        _next_slot[0] = slot + 1.0 / RATE_RPS
    wait = slot - time.perf_counter()
    if wait > 0:
        time.sleep(wait)


def run_paced(action, args, token, client_id):
    # 预热 10 次（同样节流，不计统计）
    warm = http.client.HTTPConnection(HOST, PORT, timeout=30)
    for i in range(10):
        pace()
        try:
            fp.one_request(warm, token, client_id, action, args, f"w{i}")
        except Exception:
            pass
    warm.close()

    results, errors = [], []
    counter = {"i": 0}
    lock = threading.Lock()

    def worker():
        conn = http.client.HTTPConnection(HOST, PORT, timeout=30)
        while True:
            with lock:
                if counter["i"] >= TOTAL:
                    break
                idx = counter["i"]
                counter["i"] += 1
            pace()
            r = fp.one_request(conn, token, client_id, action, args, idx)
            with lock:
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

    ok = [r for r in results if r.get("ok")]
    ok_lats = sorted(r["ms"] for r in ok if "ms" in r)
    all_lats = sorted(r["ms"] for r in results if "ms" in r)
    n429 = sum(1 for r in results if r.get("http") == 429 or r.get("outerCode") == 429)
    http_err = sum(1 for r in results if r.get("http") and r["http"] >= 400 and r["http"] != 429)
    biz_failed = sum(1 for r in results if r.get("innerStatus") == "FAILED")
    return {
        "action": action, "args": args, "mode": "paced",
        "concurrency": CONCURRENCY, "targetRateRps": RATE_RPS, "total": len(results),
        "success": len(ok), "successRate": round(len(ok) / len(results), 4) if results else None,
        "http429Count": n429, "otherHttpErrorCount": http_err, "businessFailedCount": biz_failed,
        "wallSeconds": round(wall, 3), "actualThroughputRps": round(len(results) / wall, 2) if wall else None,
        "latencyMsSuccessOnly": {
            "min": ok_lats[0] if ok_lats else None,
            "p50": fp.pct(ok_lats, 0.50), "p90": fp.pct(ok_lats, 0.90),
            "p95": fp.pct(ok_lats, 0.95), "p99": fp.pct(ok_lats, 0.99),
            "max": ok_lats[-1] if ok_lats else None,
            "mean": round(statistics.fmean(ok_lats), 2) if ok_lats else None,
            "sampleCount": len(ok_lats),
        },
        "latencyMsAllIncluding429": {
            "p50": fp.pct(all_lats, 0.50), "p95": fp.pct(all_lats, 0.95),
            "p99": fp.pct(all_lats, 0.99),
        },
        "sampleErrors": errors,
    }


def main():
    token, client_id = fp.login()
    print(f"login ok tokenLen={len(token)}; paced {RATE_RPS} rps x {CONCURRENCY} workers", flush=True)
    burst_path = EVID / "F_perf_burst8x200.json"
    burst = json.loads(burst_path.read_text(encoding="utf-8")) if burst_path.exists() else None
    out = {
        "target": f"http://{HOST}:{PORT}",
        "environment": {
            "mode": "本机同机 dev 单实例（Windows + 本机 PG18.7 Docker 转发 + 本机 Redis）；测试期间另有并行会话使用 8095 实例，机器存在多 JVM 资源竞争",
            "limiter": "flowengine.capacity 默认在线0档：单用户在途并发16、令牌桶20 req/s、burst=20（PerUserQuotaLimiter/UserQuotaInterceptor，429 带 Retry-After:1）",
            "paced": f"全局节流 {RATE_RPS} req/s，{CONCURRENCY} worker，每 Action {TOTAL} 次 + 10 预热；分位仅统计成功请求",
            "readOnly": True,
            "note": "precheck 无金额时诚实 INCOMPLETE/dataReady=false，不计失败；网关审计表产生只读调用审计行。",
        },
        "startedAt": time.strftime("%Y-%m-%d %H:%M:%S"),
        "burstUnpacedReference": {
            "file": "F_perf_burst8x200.json",
            "summary": [{"action": r["action"], "total": r["total"], "success": r["success"],
                         "successRate": r["successRate"], "httpErrorCount": r["httpErrorCount"],
                         "p95All": r["latencyMs"]["p95"], "p99All": r["latencyMs"]["p99"]}
                        for r in burst["results"]] if burst else None,
        },
        "results": [],
    }
    for action, args in [
        ("workflow.todo.list", {"limit": 10}),
        ("workflow.precheck", {"title": "F包稳态压测预审单", "formData": {}}),
    ]:
        print(f"paced perf {action} ...", flush=True)
        r = run_paced(action, args, token, client_id)
        out["results"].append(r)
        print(json.dumps(r, ensure_ascii=False)[:1100], flush=True)
    out["finishedAt"] = time.strftime("%Y-%m-%d %H:%M:%S")
    (EVID / "F_perf.json").write_text(json.dumps(out, ensure_ascii=False, indent=2), encoding="utf-8")
    print("written F_perf.json")


if __name__ == "__main__":
    main()
