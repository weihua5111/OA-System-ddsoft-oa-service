#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""D3 系列判级收敛：按真实产物把 E-A 降为 E-B（只增补历史字段）。

背景：D3 的 13 张卡在文档里是 `[ ]`（未勾选），但 evidence 目录的 summary 写
`evidenceGrade=E-A`；`verify_d3_common.py` 原先把六个维度直接写成「已执行」。
本轮已把六个维度改为 `status="not-executed"` + `executed=false` + `notExecutedReason`，
因此这些目录不再具备 E-A「真实运行产生证据」的依据，按 v5.2 B.5 收敛为 E-B
（静态核对 + 真实 surefire 单测）。

同时把判级写进 evidence_grade.GRADES，防止任何人跑非 dry-run 时写回 E-A。
"""
from __future__ import annotations

import datetime as dt
import io
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))

import evidence_grade as eg  # noqa: E402

EVIDENCE = ROOT / "evidence"
GRADE_FILE = ROOT / "scripts" / "ai-native" / "evidence_grade.py"

D3_DIRS = sorted(d.name for d in EVIDENCE.iterdir()
                 if d.is_dir() and re.fullmatch(r"D3-\d\d-\d\d", d.name))

METHOD = ("静态核对（契约/端点/权限/迁移 Token）+ 真实 surefire 单测；"
          "e_contract/e_e2e/e_parity/e_sec/e_trace/e_perf 六个维度由 verify_d3_common 标注为 "
          "not-executed（未执行真实 HTTP/DB/浏览器与模型评测），故判 E-B")
REASON = ("按 v5.2 B.5 复核：原 summary 声明 E-A，但六个运行维度实为脚本静态字面量、"
          "未真实执行；本轮已把维度改为 not-executed 并保留 notExecutedReason，"
          "判级由 E-A 收敛为 E-B。历史字段保留。")


def regrade_summaries() -> int:
    now = dt.datetime.now().astimezone().isoformat(timespec="seconds")
    changed = 0
    for name in D3_DIRS:
        sp = EVIDENCE / name / "summary.json"
        if not sp.exists():
            continue
        data = json.loads(sp.read_text(encoding="utf-8"))
        prev = data.get("evidenceGrade")
        if prev == "E-B" and data.get("regrade"):
            continue
        data["regrade"] = {
            "at": now,
            "previousGrade": prev,
            "newGrade": "E-B",
            "previousMethod": data.get("method"),
            "reason": REASON,
        }
        data["evidenceGrade"] = "E-B"
        data["method"] = METHOD
        data["gradedBy"] = "证据复核（2026-12-25）：按 v5.2 B.5 由 E-A 收敛为 E-B"
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        changed += 1
        print("[regrade-d3] %s %s -> E-B" % (name, prev))
    return changed


def patch_grade_table() -> int:
    text = io.open(str(GRADE_FILE), encoding="utf-8").read()
    if "_D3_HONEST_E_B" in text:
        print("[regrade-d3] 判级表已含 D3 收敛块，跳过")
        return 0
    # 注意：evidence_grade.py 只 import 了 argparse/io/json/os/sys，没有 re；
    # 这里的块只用 os 与 str 方法，避免 NameError。
    block = (
        "\n# 2026-12-25：D3 系列按 B.5 收敛为 E-B（见 _regrade_d3.py）。\n"
        "# 六个运行维度已由 verify_d3_common / verify_d30101 / verify_d30102 标注 not-executed，\n"
        "# 不具备 E-A 依据；运行层真实 DB / MockMvc 证据独立存放在 evidence/D3-RUNTIME。\n"
        "_D3_HONEST_E_B = (\"静态核对（契约/端点/权限/迁移 Token）+ 真实 surefire 单测；\"\n"
        "                  \"e_contract/e_e2e/e_parity/e_sec/e_trace/e_perf 标注 not-executed，故判 E-B；\"\n"
        "                  \"运行层真实 PostgreSQL/MockMvc 证据见 evidence/D3-RUNTIME\")\n"
        "for _name in sorted(os.listdir(EVIDENCE)):\n"
        "    if not os.path.isfile(os.path.join(EVIDENCE, _name, \"summary.json\")):\n"
        "        continue\n"
        "    _parts = _name.split(\"-\")\n"
        "    if len(_parts) == 3 and _parts[0] == \"D3\" and _parts[1].isdigit() and _parts[2].isdigit():\n"
        "        GRADES[_name] = (\"E-B\", _D3_HONEST_E_B, \"high\", None)\n"
    )
    marker = "def read_json(path):"
    if marker not in text:
        print("[regrade-d3] 未找到插入点，不改判级表")
        return 0
    text = text.replace(marker, block + "\n\n" + marker, 1)
    io.open(str(GRADE_FILE), "w", encoding="utf-8", newline="\n").write(text)
    print("[regrade-d3] 判级表已加入 D3 收敛块")
    return 1


def main() -> int:
    n = regrade_summaries()
    patch_grade_table()
    print("[regrade-d3] 目录收敛 %d 个" % n)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
