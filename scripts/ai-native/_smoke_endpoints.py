# -*- coding: utf-8 -*-
"""对运行中的 8083 做端点冒烟（复用 e2e_claim_live 的登录与调用实现，不打印任何凭据）。"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import e2e_claim_live as live  # noqa: E402

PATHS = [
    "/d3/form-design/list",
    "/d3/workflow-model/list",
    "/memory/entries",
    "/knowledge/docs",
    "/agent-mesh/agents",
    "/agent-os/tasks",
    "/digital-employees",
    "/prompt-skills/versions",
    "/ai-compat/features",
    "/action/manifest",
    "/ui-schema/views",
    "/evalops/failures",
    "/model-gateway/usage",
]


def main() -> int:
    token = live.login()
    bad = 0
    for p in PATHS:
        r = live.call(p, token)
        ok = live.ok(r)
        if not ok:
            bad += 1
        print("%-28s http=%s code=%s ok=%s ms=%s" % (p, r.get("http"), r.get("code"), ok, r.get("ms")))
    print("SMOKE total=%d bad=%d" % (len(PATHS), bad))
    return 1 if bad else 0


if __name__ == "__main__":
    raise SystemExit(main())
