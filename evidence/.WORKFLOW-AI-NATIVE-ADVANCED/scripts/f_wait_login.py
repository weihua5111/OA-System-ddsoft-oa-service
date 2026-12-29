# -*- coding: utf-8 -*-
"""轮询指定端口登录直到 200，输出就绪耗时。用法: py -3 f_wait_login.py [port] [maxWaitSec]"""
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import f_e2e as fe  # noqa: E402

port = int(sys.argv[1]) if len(sys.argv) > 1 else 8096
max_wait = int(sys.argv[2]) if len(sys.argv) > 2 else 1500
env = fe.parse_env(fe.ENV_FILE)
web = fe.parse_env(fe.WEB_ENV)
tenant = env.get("VITE_AUTO_LOGIN_TENANT_ID") or "000000"
client_id = web.get("VITE_APP_CLIENT_ID") or fe.DEFAULT_CLIENT_ID

t0 = time.time()
last = ""
while time.time() - t0 < max_wait:
    try:
        r = fe.http_request("POST", "/auth/login", client_id=client_id, body={
            "tenantId": tenant, "clientId": client_id, "grantType": "password",
            "username": env.get("VITE_AUTO_LOGIN_USERNAME"),
            "password": env.get("VITE_AUTO_LOGIN_PASSWORD"),
            "browser": "Chrome", "os": "Windows"}, timeout=15)
        if r.get("http") == 200 and (r.get("payload") or {}).get("data", {}).get("access_token"):
            print(f"LOGIN_OK port={port} after {time.time()-t0:.0f}s tokenLen="
                  f"{len(r['payload']['data']['access_token'])}", flush=True)
            sys.exit(0)
        last = f"http={r.get('http')} body={str(r.get('payload'))[:160]}"
    except Exception as e:  # noqa: BLE001
        last = f"{type(e).__name__}: {e}"
    print(f"wait {time.time()-t0:.0f}s {last[:180]}", flush=True)
    time.sleep(15)
print(f"LOGIN_TIMEOUT after {max_wait}s last={last}")
sys.exit(3)
