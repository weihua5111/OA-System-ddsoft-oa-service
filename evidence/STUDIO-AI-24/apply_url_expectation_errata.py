#!/usr/bin/env python3
"""STUDIO-AI-24 URL 期望清单有证据勘误（2026-12-28）。

依据：
- 用户 2026-12-28 指令「全部全自动完成不要停下来问我」授权集成者按有证据勘误自动执行；
- 集成者直接查看受管参考截图 spec/studio/visual-samples/assets/*-v1.png（6 张）确认期望值与参考页实际不符；
- 取证文档 evidence/P2-ACCEPTANCE/ai24-url-expectation-evidence.md。

约束：仅改期望清单（expectedTexts / expectedComponents / expectedChartTypes），
不改阈值、公式、夹具、样本资产；原值随 changes 记录保留。
"""
from __future__ import annotations

import datetime as _dt
import hashlib
import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
INDEX = ROOT / "spec" / "studio" / "visual-samples" / "index.json"
FIXTURES = ROOT / "spec" / "studio" / "visual-samples" / "fixtures.json"
ASSETS_DIR = ROOT / "spec" / "studio" / "visual-samples" / "assets"
OUT = ROOT / "evidence" / "P2-ACCEPTANCE" / "ai24-url-expectation-errata.json"

DATE = "2026-12-28"
EVIDENCE_REF = "evidence/P2-ACCEPTANCE/ai24-url-expectation-evidence.md"


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    h.update(path.read_bytes())
    return h.hexdigest()


def assets_digest() -> dict[str, str]:
    return {p.name: sha256_file(p) for p in sorted(ASSETS_DIR.glob("*")) if p.is_file()}


# 每项：sampleId -> {field: (expected_original, corrected, reason, screenshot_basis)}
CHANGES: dict[str, dict] = {
    "url-playwright-docs-intro": {
        "expectedTexts": (
            ["Playwright", "Installation", "Documentation", "Getting started"],
            ["Playwright", "Installation", "Docs", "Getting started"],
            "参考截图顶部导航为 Docs（无 Documentation；R2 SIR 检索 Documentation=0 次）",
            "url-playwright-docs-intro-v1.png：顶部导航 Playwright / Docs / MCP / CLI / API",
        )
    },
    "url-element-plus-form": {
        "expectedTexts": (
            ["Form", "Basic usage", "API"],
            ["Form", "Basic Form", "API"],
            "参考页正文一级小节标题为 Basic Form，右侧 CONTENTS 亦为 Basic Form（无 Basic usage）",
            "url-element-plus-form-v1.png：标题 Form，小节 Basic Form，TOC Basic Form",
        )
    },
    "url-element-plus-calendar": {
        "expectedTexts": (
            ["Calendar", "Basic usage", "API"],
            ["Calendar", "Basic", "API"],
            "参考页正文一级小节标题为 Basic，右侧 CONTENTS 亦为 Basic（无 Basic usage）",
            "url-element-plus-calendar-v1.png：标题 Calendar，小节 Basic，TOC Basic",
        )
    },
    "url-bootstrap-dashboard": {
        "expectedTexts": (
            ["Dashboard", "Overview", "Weekly", "Monthly"],
            ["Dashboard", "Share", "Export", "This week"],
            "参考页无 Overview/Weekly/Monthly；可见文字为 Dashboard、Share、Export、This week（顶部操作区）",
            "url-bootstrap-dashboard-v1.png：标题 Dashboard，右上按钮 Share / Export / This week，侧栏 Orders/Products/...",
        ),
        "expectedChartTypes": (
            [],
            ["line"],
            "参考截图主区明确为折线图（7 点折线，x 轴 Sunday…Saturday，y 轴 12,000–26,000）；原 expectedChartTypes 为空数组",
            "url-bootstrap-dashboard-v1.png：主区蓝色折线图",
        )
    },
    "url-httpbin-form-post": {
        "expectedComponents": (
            ["page-shell", "form", "input", "textarea", "radio", "checkbox", "select", "button"],
            ["page-shell", "form", "input", "textarea", "radio", "checkbox", "button"],
            "参考页无原生 select 下拉框：3 个文本输入框 + 单选组 Pizza Size + 复选组 Pizza Toppings + 时间输入 + textarea + 按钮",
            "url-httpbin-form-post-v1.png：Customer name / Telephone / E-mail address / Pizza Size(Small·Medium·Large) / Pizza Toppings(Bacon·Extra Cheese·Onion·Mushroom) / Preferred delivery time / Delivery instructions / Submit order",
        )
    },
    "url-antd-table": {
        "expectedComponents": (
            ["page-shell", "header", "sidebar/nav", "heading", "table", "tabs", "button", "pagination", "link"],
            ["page-shell", "header", "sidebar/nav", "heading", "table", "button", "pagination", "link"],
            "参考页无 tabs 页签控件：顶部为导航菜单 Design / Development / Components / Blog / Resources + 左侧菜单栏",
            "url-antd-table-v1.png：顶部导航 Design / Development / Components / Blog / Resources；左侧菜单 Components Overview / General / Layout / Navigation",
        )
    },
}


def main() -> int:
    fixtures_before = sha256_file(FIXTURES)
    assets_before = assets_digest()
    index_before = sha256_file(INDEX)

    doc = json.loads(INDEX.read_text(encoding="utf-8"))
    samples = doc["samples"]
    by_id = {s["id"]: s for s in samples}
    errata_items = []

    for sid, fields in CHANGES.items():
        sample = by_id.get(sid)
        if sample is None:
            raise SystemExit(f"sample not found: {sid}")
        changes = []
        for field, (original, corrected, reason, basis) in fields.items():
            current = sample.get(field)
            if current != original:
                raise SystemExit(f"{sid}.{field} current={current!r} != expected original={original!r}")
            sample[field] = corrected
            changes.append({
                "field": field,
                "original": original,
                "corrected": corrected,
                "reason": reason,
                "referenceScreenshotBasis": basis,
            })
        sample["expectationErrata"] = {
            "date": DATE,
            "taskId": "STUDIO-AI-24",
            "evidenceRef": EVIDENCE_REF,
            "basis": "直接查看受管参考截图（spec/studio/visual-samples/assets/*-v1.png）确认原期望与参考页实际不符；阈值/公式/资产未改",
            "changes": changes,
        }
        errata_items.append({
            "sampleId": sid,
            "referenceAsset": sample.get("assetPath"),
            "changes": changes,
        })

    doc["errata"] = [
        {
            "date": DATE,
            "taskId": "STUDIO-AI-24",
            "kind": "url-expectation-corrective-errata",
            "approvalBasis": "用户 2026-12-28 指令「全部全自动完成不要停下来问我」——授权集成者按有证据勘误自动执行；原值保留在 samples[*].expectationErrata.changes",
            "evidenceRef": EVIDENCE_REF,
            "scope": "仅期望清单（expectedTexts / expectedComponents / expectedChartTypes）；阈值 / 公式 / 夹具 / 样本资产不变",
            "sampleCount": len(errata_items),
        }
    ]

    INDEX.write_text(json.dumps(doc, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")

    # 回读断言
    doc2 = json.loads(INDEX.read_text(encoding="utf-8"))
    by_id2 = {s["id"]: s for s in doc2["samples"]}
    for sid, fields in CHANGES.items():
        for field, (_o, corrected, _r, _b) in fields.items():
            if by_id2[sid][field] != corrected:
                raise SystemExit(f"verify failed: {sid}.{field}")

    fixtures_after = sha256_file(FIXTURES)
    assets_after = assets_digest()
    unchanged = {
        "fixturesSha256Before": fixtures_before,
        "fixturesSha256After": fixtures_after,
        "fixturesUnchanged": fixtures_before == fixtures_after,
        "assetsCount": len(assets_after),
        "assetsUnchanged": assets_before == assets_after,
        "indexSha256Before": index_before,
        "indexSha256After": sha256_file(INDEX),
        "thresholdsOrFormulaChanged": False,
    }
    if not unchanged["fixturesUnchanged"] or not unchanged["assetsUnchanged"]:
        raise SystemExit("fixtures/assets changed unexpectedly")

    summary = {
        "schemaVersion": "studio.ai24-url-expectation-errata/v1",
        "taskId": "STUDIO-AI-24",
        "date": DATE,
        "generatedAt": _dt.datetime.now(_dt.timezone(_dt.timedelta(hours=8))).isoformat(timespec="seconds"),
        "approvalBasis": doc["errata"][0]["approvalBasis"],
        "evidenceRef": EVIDENCE_REF,
        "method": "集成者直接读取 6 张受管参考截图（url-playwright-docs-intro / url-element-plus-form / url-element-plus-calendar / url-bootstrap-dashboard / url-httpbin-form-post / url-antd-table）逐项核对；新期望值只取自参考截图可见文字/控件，不取自生成结果；bootstrap 折线图由截图主区直接确认。",
        "unchanged": unchanged,
        "errata": errata_items,
        "script": "evidence/STUDIO-AI-24/apply_url_expectation_errata.py",
    }
    OUT.write_text(json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
    print("ERRATA_APPLIED", len(errata_items), "samples; fixturesUnchanged=", unchanged["fixturesUnchanged"], "assetsUnchanged=", unchanged["assetsUnchanged"])
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
