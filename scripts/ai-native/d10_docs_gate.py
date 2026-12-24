# SPDX-License-Identifier: GPL-3.0-only
"""D10-05-01：文档站链接、SDK/示例、开源社区入口与外部贡献演练校验。"""
from __future__ import annotations

import argparse
import html.parser
import json
import sys
import tempfile
from pathlib import Path
from typing import Any

from new_feature import generate_feature
from d10_common import gate_main, run_cmd, run_py

TASK = "D10-05-01"
ROOT = Path(__file__).resolve().parents[2]
SITE = ROOT / "spec/site/index.html"
COMMUNITY_FILES = [
    "README.md", "CONTRIBUTING.md", "SECURITY.md", "PRODUCTION-SECURITY.md",
    ".github/CODEOWNERS", ".github/PULL_REQUEST_TEMPLATE.md", "LICENSE", "COMMERCIAL.md", "CLA.md",
    "THIRD_PARTY_NOTICES.md", "ANONYMOUS-ENDPOINTS.md",
]
# 仓库 .gitignore 排除 docs/；对外 SDK 与文档站放在 spec/、examples/ 下以保证可入库
SDK_FILES = [
    "examples/action-gateway/sdk/ActionGatewayClient.java",
    "examples/action-gateway/sdk/actionGateway.ts",
]


class _LinkParser(html.parser.HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.links: list[str] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if tag == "a":
            for name, value in attrs:
                if name == "href" and value:
                    self.links.append(value)


def doc_site() -> dict[str, Any]:
    parser = _LinkParser()
    parser.feed(SITE.read_text(encoding="utf-8"))
    broken = [href for href in parser.links
              if not (SITE.parent / href.split("#", 1)[0]).resolve().is_file()]
    sections = SITE.read_text(encoding="utf-8").count("<section")
    ok = len(parser.links) >= 20 and sections >= 4 and not broken
    return {"ok": ok, "file": "spec/site/index.html", "links": len(parser.links),
            "sections": sections, "brokenLinks": broken}


def sdk_and_examples() -> dict[str, Any]:
    files = {rel: (ROOT / rel).is_file() and (ROOT / rel).stat().st_size > 0 for rel in SDK_FILES}
    java = (ROOT / SDK_FILES[0]).read_text(encoding="utf-8")
    ts = (ROOT / SDK_FILES[1]).read_text(encoding="utf-8")
    tokens = {"request_key": "request_key" in java and "request_key" in ts,
              "risk": "risk" in java and "risk" in ts,
              "hitl": "confirm" in java.lower() and "confirm" in ts.lower()}
    example = "examples/action-gateway/call_d8_list.mjs"
    syntax = run_cmd(["node", "--check", example])
    readme = (ROOT / "examples/action-gateway/README.md").is_file()
    ok = all(files.values()) and all(tokens.values()) and syntax[0] == 0 and readme
    return {"ok": ok, "files": files, "contractTokens": tokens,
            "exampleSyntaxRc": syntax[0], "exampleReadme": readme}


def community() -> dict[str, Any]:
    present = {name: (ROOT / name).is_file() for name in COMMUNITY_FILES}
    missing = [name for name, ok in present.items() if not ok]
    lint_rc, lint_out, _ = run_py("scripts/ai-native/spec_lint.py")
    with tempfile.TemporaryDirectory(prefix="d10-contrib-") as tmp:
        tmp_root = Path(tmp)
        (tmp_root / "spec/schema").mkdir(parents=True)
        import shutil
        shutil.copytree(ROOT / "spec/schema", tmp_root / "spec/schema", dirs_exist_ok=True)
        written = generate_feature(
            feature_id="D10-DEMO-EXT", domain="D10", name="外部贡献演示", object_type="DemoContrib",
            route="/d10/demo", component="src/views/d10/demo/index.vue",
            permissions=["d10:demo:query"], owner="community-team",
            spec_root=tmp_root / "spec", parity_root=tmp_root / "ui-parity", tasks=["GS-03"],
        )
    ok = not missing and lint_rc == 0 and len(written) > 0
    return {"ok": ok, "missing": missing, "specLintRc": lint_rc,
            "specLintTail": lint_out[-200:], "contributionDrillFiles": len(written)}


def main() -> int:
    return gate_main(TASK, {
        "e_doc_site": doc_site(),
        "e_sdk": sdk_and_examples(),
        "e_community": community(),
    })


if __name__ == "__main__":
    sys.exit(main())
