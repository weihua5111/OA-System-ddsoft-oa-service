#!/usr/bin/env python3
"""双轨 UI 接线静态校验：确保 UI Schema 的 fallback 页面与任务 Action 端点真实存在。"""
from __future__ import annotations

import json
import os
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WEB = Path(os.environ.get("DDSOFT_WEB_ROOT") or ROOT.parent / "ddsoft-oa-web")


def main() -> int:
    errors: list[str] = []
    spec_path = ROOT / "spec/ui/collab-task.json"
    spec = json.loads(spec_path.read_text(encoding="utf-8"))
    fallback = spec.get("fallback", {})
    route = fallback.get("classicRoute")
    component = fallback.get("component")
    if not route or not component:
        errors.append("spec/ui/collab-task.json 缺少 fallback.classicRoute 或 fallback.component")
    else:
        component_path = WEB / component
        if not component_path.is_file():
            errors.append(f"fallback 组件不存在: {component_path}")
        routes_file = WEB / "src/router/elegant/routes.ts"
        routes_text = routes_file.read_text(encoding="utf-8") if routes_file.is_file() else ""
        if f"path: '{route}'" not in routes_text and f'path: "{route}"' not in routes_text:
            errors.append(f"路由未注册: {route}")

    api_files = [
        WEB / "src/service/api/collab-task.ts",
        WEB / "src/service/api/oa/task.ts",
    ]
    api_text = "\n".join(p.read_text(encoding="utf-8") for p in api_files if p.is_file())
    for endpoint in ("/oa/task/create", "/oa/task/assign/", "/oa/task/finish"):
        if endpoint not in api_text:
            errors.append(f"传统前端未接入 Action 端点: {endpoint}")

    evidence = {
        "task": "GS-01",
        "check": "ui_parity_wiring",
        "web_root": str(WEB),
        "route": route,
        "component": component,
        "status": "passed" if not errors else "failed",
        "errors": errors,
    }
    evidence_dir = ROOT / "evidence/GS-01"
    evidence_dir.mkdir(parents=True, exist_ok=True)
    (evidence_dir / "ui_parity_wiring.json").write_text(
        json.dumps(evidence, ensure_ascii=False, indent=2), encoding="utf-8"
    )
    print(json.dumps(evidence, ensure_ascii=False))
    return 0 if not errors else 1


if __name__ == "__main__":
    sys.exit(main())