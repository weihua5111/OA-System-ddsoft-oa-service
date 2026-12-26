# -*- coding: utf-8 -*-
"""记忆合流真实链路冒烟：/workai/my/memories 增查改删（已切到 sys_memory_entry）。不打印凭据。"""
import json
import sys
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import e2e_claim_live as live  # noqa: E402

BASE = live.BASE


def req(method, path, token, body=None):
    data = json.dumps(body).encode("utf-8") if body is not None else None
    r = urllib.request.Request(BASE + path, data=data, method=method,
                               headers={"Authorization": "Bearer " + token,
                                        "Content-Type": "application/json"})
    try:
        with urllib.request.urlopen(r, timeout=10) as resp:
            return resp.status, json.loads(resp.read().decode("utf-8", "replace"))
    except urllib.error.HTTPError as e:
        return e.code, {"error": e.reason}


def main() -> int:
    token = live.login()
    s, before = req("GET", "/workai/my/memories", token)
    print("LIST before http=%s code=%s rows=%s" % (s, before.get("code"),
          len(before.get("data") or []) if isinstance(before.get("data"), list) else "n/a"))

    s, created = req("POST", "/workai/my/memories", token,
                     {"category": "PREF", "content": "合流冒烟：偏好简短回答", "source": "MANUAL"})
    print("CREATE http=%s code=%s data=%s" % (s, created.get("code"),
          json.dumps(created.get("data"), ensure_ascii=False)[:160]))
    mid = None
    if isinstance(created.get("data"), dict):
        mid = created["data"].get("id")

    s, after = req("GET", "/workai/my/memories", token)
    rows = after.get("data") if isinstance(after.get("data"), list) else []
    print("LIST after http=%s code=%s rows=%s" % (s, after.get("code"), len(rows)))
    hit = [r for r in rows if isinstance(r, dict) and "合流冒烟" in str(r.get("content", ""))]
    print("FOUND new row=%s" % bool(hit))
    if hit:
        print("ROW=%s" % json.dumps(hit[0], ensure_ascii=False)[:200])

    if mid is not None:
        s, toggled = req("PUT", "/workai/my/memories/%s" % mid, token, {"enabled": False})
        print("TOGGLE http=%s code=%s" % (s, toggled.get("code")))
        s, deleted = req("DELETE", "/workai/my/memories/%s" % mid, token)
        print("DELETE http=%s code=%s" % (s, deleted.get("code")))
        s, final = req("GET", "/workai/my/memories", token)
        rows2 = final.get("data") if isinstance(final.get("data"), list) else []
        print("LIST final http=%s code=%s rows=%s stillPresent=%s"
              % (s, final.get("code"), len(rows2),
                 any("合流冒烟" in str(r.get("content", "")) for r in rows2 if isinstance(r, dict))))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
