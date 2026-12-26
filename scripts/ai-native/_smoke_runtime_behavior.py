# -*- coding: utf-8 -*-
"""校验新 jar 的运行时行为：AI 兼容层反射解析存量路由、Context Graph 节点来源。只读，不打印凭据。"""
import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import e2e_claim_live as live  # noqa: E402


def get(path, token):
    r = urllib.request.Request(live.BASE + path, headers={"Authorization": "Bearer " + token})
    with urllib.request.urlopen(r, timeout=10) as resp:
        return json.loads(resp.read().decode("utf-8", "replace"))


def main() -> int:
    token = live.login()

    feats = get("/ai-compat/features", token).get("data") or []
    print("features=%d" % len(feats))
    for f in feats[:4]:
        print("  %-12s declared=%-22s resolved=%s src=%s match=%s"
              % (f.get("feature"), f.get("legacyRoute"), f.get("legacyBasePath"),
                 f.get("legacyRouteSource"), f.get("legacyRouteDeclaredMatchesResolved")))

    g = get("/memory/context-graph?subjectId=1&query=" + urllib.parse.quote("报销"), token).get("data") or {}
    print("contextGraph keys=%s" % sorted(g.keys()))
    print("  nodesSource=%s" % json.dumps(g.get("nodesSource"), ensure_ascii=False))
    print("  relevance=%s basis=%s baseline=%s basis2=%s"
          % (g.get("relevance"), g.get("relevanceBasis"), g.get("baselineTokens"), g.get("baselineBasis")))
    nodes = g.get("nodes") or {}
    print("  objects=%s events=%s knowledge=%s"
          % (len(nodes.get("objects") or []), len(nodes.get("events") or []), len(nodes.get("knowledge") or [])))

    de = get("/digital-employees", token).get("data") or []
    print("digitalEmployees=%d" % len(de))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
