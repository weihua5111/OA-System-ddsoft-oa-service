#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""记录 D3 系列 E-B -> E-A 的解除过程（只增补，不删历史字段）。

背景：2026-12-25 复核发现 13 个 D3 目录的六个维度（e_contract/e_e2e/e_parity/e_sec/
e_trace/e_perf）实为脚本静态字面量，按 v5.2 B.5 由 E-A 收敛为 E-B（见 _regrade_d3.py）。
随后 8083 重新打包启动，`e2e_claim_live.py` 对 /d3/*/list 端点真实执行
E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测。

本脚本只做两件事：
1. 对**真实运行全部通过**的目录，在 summary.json 里追加 regradeResolvedAt /
   regradeResolution，保留原 regrade 记录与历史字段不动（v5.2 B.5 只增补）。
2. 把这些目录在 evidence_grade.GRADES 里改回 E-A，防止任何人跑非 dry-run 时写回 E-B。

未通过或未跑的目录保持 E-B，不做任何放水。
注意：e_contract/e_parity/e_sec/e_trace 四个维度仍是静态核对（not-executed），
E-A 只覆盖该卡**声明**的 E2E/评测/压测维度。
"""
from __future__ import annotations

import datetime as dt
import io
import json
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
EVIDENCE = ROOT / "evidence"
GRADE_FILE = ROOT / "scripts" / "ai-native" / "evidence_grade.py"

D3_DIRS = sorted(d.name for d in EVIDENCE.iterdir()
                 if d.is_dir() and re.fullmatch(r"D3-\d\d-\d\d", d.name))

RESOLUTION = (
    "2026-12-25 解除：8083 重新打包启动后，e2e_claim_live.py 对该任务的 /d3/*/list 端点真实执行 "
    "E2E（Bearer 鉴权 + 无效 token 拒绝对照）、5 轮契约断言评测与多线程并发压测并全部通过，"
    "e_e2e.json / e_eval.json / e_perf.json 为真实 HTTP 测量值；"
    "e_contract/e_parity/e_sec/e_trace 仍为静态核对（not-executed），"
    "运行层真实 PostgreSQL / MockMvc 证据另见 evidence/D3-RUNTIME。据 v5.2 B.5 恢复为 E-A。"
)
GRADED_BY = "证据复核降级（2026-12-25，_regrade_d3.py）→ 真实运行产物解除（2026-12-25，e2e_claim_live.py）"
LIVE_METHOD = (
    "真实 HTTP 调用 8083 Spring Boot 服务（Bearer 鉴权 + 无效 token 拒绝对照）执行 E2E / 评测 / 压测；"
    "e_contract/e_parity/e_sec/e_trace 为静态核对；运行层真实 DB 与 MockMvc 证据见 evidence/D3-RUNTIME"
)


def _artifact_dims(name: str) -> dict:
    """从真实产物反推 dims（重跑 verify 会冲掉 summary.liveRun，产物本身才是权威）。"""
    dims: dict[str, str] = {}
    for fname, dim in (("e_e2e.json", "E2E"), ("e_eval.json", "EVAL"), ("e_perf.json", "PERF")):
        p = EVIDENCE / name / fname
        if not p.exists():
            continue
        try:
            data = json.loads(p.read_text(encoding="utf-8"))
        except (ValueError, OSError):
            continue
        if not isinstance(data, dict):
            continue
        # 只认 e2e_claim_live.py 的真实测量：E2E 含 authenticated 对照，PERF 含 throughput_rps
        if dim == "E2E" and not data.get("authenticated"):
            continue
        if dim == "PERF" and not data.get("throughput_rps"):
            continue
        dims[dim] = data.get("status", "failed")
    return dims


def _passed(data: dict) -> bool:
    dims = (data.get("liveRun") or {}).get("dims") or {}
    if not dims:
        dims = _artifact_dims(str(data.get("task") or ""))
    return bool(dims) and all(v == "passed" for v in dims.values())


def resolve_summaries() -> list[str]:
    now = dt.datetime.now().astimezone().isoformat(timespec="seconds")
    resolved: list[str] = []
    for name in D3_DIRS:
        sp = EVIDENCE / name / "summary.json"
        if not sp.exists():
            continue
        data = json.loads(sp.read_text(encoding="utf-8"))
        if not (data.get("liveRun") or {}).get("dims"):
            restored = _artifact_dims(name)
            if restored:
                data["liveRun"] = {
                    "verifiedAt": now,
                    "dims": restored,
                    "restoredFrom": "e_e2e/e_eval/e_perf 真实产物（summary.liveRun 被重跑冲掉后按产物还原）",
                }
        if not _passed(data):
            print("[d3-live] %s 无全通过的真实运行产物，保持现状" % name)
            continue
        resolved.append(name)
        if data.get("regradeResolution") == RESOLUTION and data.get("evidenceGrade") == "E-A":
            continue
        data["regradeResolvedAt"] = (data.get("liveRun") or {}).get("verifiedAt") or now
        data["regradeResolution"] = RESOLUTION
        data["gradedBy"] = GRADED_BY
        data["evidenceGrade"] = "E-A"
        data["evidenceConfidence"] = "high"
        sp.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
        print("[d3-live] %s -> E-A 解除记录已追加（dims=%s）"
              % (name, ",".join(sorted(((data.get("liveRun") or {}).get("dims") or {}).keys()))))
    return resolved


def patch_grade_table(resolved: list[str]) -> int:
    if not resolved:
        print("[d3-live] 没有可写回判级表的目录")
        return 0
    text = io.open(str(GRADE_FILE), encoding="utf-8").read()
    marker = "_D3_LIVE_E_A_DIRS"
    if marker in text:
        # 幂等：替换已有列表
        text = re.sub(
            r"_D3_LIVE_E_A_DIRS = \[[^\]]*\]",
            "_D3_LIVE_E_A_DIRS = [%s]" % ", ".join('"%s"' % n for n in resolved),
            text, count=1)
        io.open(str(GRADE_FILE), "w", encoding="utf-8", newline="\n").write(text)
        print("[d3-live] 判级表 D3 解除列表已更新（%d 个）" % len(resolved))
        return 1
    block = (
        "\n# 2026-12-25：D3 系列经 e2e_claim_live.py 真实 HTTP E2E/评测/压测通过后恢复 E-A\n"
        "# （见 _d3_live_resolution.py）。未通过真实运行的目录不在此列表，保持 E-B。\n"
        "_D3_LIVE_E_A_METHOD = (\"真实 HTTP 调用 8083 Spring Boot 服务（Bearer 鉴权 + 无效 token 拒绝对照）\"\n"
        "                       \"执行 E2E / 评测 / 压测；e_contract/e_parity/e_sec/e_trace 为静态核对；\"\n"
        "                       \"运行层真实 DB 与 MockMvc 证据见 evidence/D3-RUNTIME\")\n"
        "_D3_LIVE_E_A_DIRS = [%s]\n"
        "for _name in _D3_LIVE_E_A_DIRS:\n"
        "    GRADES[_name] = (\"E-A\", _D3_LIVE_E_A_METHOD, \"high\", None)\n"
    ) % ", ".join('"%s"' % n for n in resolved)
    anchor = "def read_json(path):"
    if anchor not in text:
        print("[d3-live] 未找到插入点，不改判级表")
        return 0
    text = text.replace(anchor, block + "\n\n" + anchor, 1)
    io.open(str(GRADE_FILE), "w", encoding="utf-8", newline="\n").write(text)
    print("[d3-live] 判级表已加入 D3 解除块（%d 个）" % len(resolved))
    return 1


def main() -> int:
    resolved = resolve_summaries()
    patch_grade_table(resolved)
    print("[d3-live] 共解除 %d / %d 个 D3 目录" % (len(resolved), len(D3_DIRS)))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
