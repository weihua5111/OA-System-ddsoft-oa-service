#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""把契约代理暂存的新契约合并进契约层，并补齐映射表（W0-01）。

做四件事：
  1. spec/actions/pending/*.json 移入 spec/actions/（pending 是非递归扫描下的静默黑洞，
     契约放在那里既不被 lint/G4 校验，也不被运行时 reloadSpecs 加载）。
  2. 映射表 mappings 追加新契约（去重）。
  3. unmapped_capabilities 删除已映射的能力码；剩余条目按「本轮排除域 / 确实不可映射」重写原因，
     避免继续写着「按高频意图切片补契约」这种已经不成立的说明。
  4. 与既有规划态契约语义重叠的条目，在 reason 里显式标注重叠对象，不静默并存。

用法：py scripts/ai-native/_merge_contracts.py [--dry-run]
"""
from __future__ import annotations

import io
import json
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ACTIONS = ROOT / "spec" / "actions"
PENDING = ACTIONS / "pending"
MAPPING = ROOT / "spec" / "mapping" / "action-capability.json"
REPORT = ROOT / "spec" / "reports" / "contract-mappability.json"

# 新契约与既有规划态契约的语义重叠（来自契约代理报告 S9）。去留需拍板，此处只做显式标注。
OVERLAPS = {
    "d30102.start": "workflow.instance.start",
    "d30102.decide": "workflow.task.approve / workflow.task.reject",
    "d30102.transfer": "workflow.task.transfer",
    "d30201.save": "form.design.create / form.design.update",
    "d30201.act": "form.design.delete",
    "d30501.save": "studio.project.create",
}

EXCLUDED_DOMAIN_REASON = ("本轮排除域（D4/D5/D6/D7/D9 不做）：暂不纳入契约，"
                          "待该域开工时按 W0-01 增量补契约与映射")


def main() -> int:
    dry = "--dry-run" in sys.argv
    if not REPORT.exists():
        print("[merge] 缺少 %s" % REPORT)
        return 1
    report = json.loads(io.open(str(REPORT), encoding="utf-8").read())
    merge = report["mappingMerge"]
    add_mappings = merge["addMappings"]
    remove_codes = set(merge["removeFromUnmappedCapabilities"])
    keep_unmapped = set(merge["keepUnmappedCapabilities"])

    mapping = json.loads(io.open(str(MAPPING), encoding="utf-8").read())

    # ---- 1) 移动 pending 契约 ----
    pending_files = sorted(PENDING.glob("*.json")) if PENDING.is_dir() else []
    moved = []
    for src in pending_files:
        dst = ACTIONS / src.name
        if dst.exists():
            print("[merge] 目标已存在，跳过：%s" % dst.name)
            continue
        moved.append(src.name)
        if not dry:
            shutil.move(str(src), str(dst))

    # ---- 2) 追加映射 ----
    existing_pairs = {(m["action"], m["capability_code"]) for m in mapping["mappings"]}
    added = []
    for item in add_mappings:
        pair = (item["action"], item["capability_code"])
        if pair in existing_pairs:
            continue
        mapping["mappings"].append({"action": item["action"], "capability_code": item["capability_code"]})
        existing_pairs.add(pair)
        added.append(item["capability_code"])
    mapping["mappings"].sort(key=lambda m: (m["capability_code"], m["action"]))

    # ---- 3) 清理 unmapped_capabilities 并重写原因 ----
    sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))
    import capability_inventory as ci  # noqa: E402

    runtime_codes = {c["code"] for c in ci.collect()[0]}
    mapped_codes = {m["capability_code"] for m in mapping["mappings"]}
    kept, dropped, stale = [], [], []
    for entry in mapping["unmapped_capabilities"]:
        code = entry["code"]
        if code in mapped_codes:
            dropped.append(code)
            continue
        if code not in runtime_codes:
            # 运行时已不存在该能力码：继续声明「暂未纳入契约」是假声明，直接剔除并留痕。
            stale.append(code)
            continue
        if code in keep_unmapped:
            entry = dict(entry)
            entry["reason"] = ("运行时能力真实存在，但无可用契约可映射（无等价本体对象类型 / 无真实权限点），"
                               "详见 spec/reports/contract-mappability.md §5")
        else:
            entry = dict(entry)
            entry["reason"] = EXCLUDED_DOMAIN_REASON
        kept.append(entry)
    mapping["unmapped_capabilities"] = kept

    # ---- 4) 标注规划态重叠 ----
    annotated = []
    new_unimplemented = []
    for entry in mapping["unimplemented_actions"]:
        action = entry.get("action")
        if action in OVERLAPS and "语义重叠" not in entry.get("reason", ""):
            entry = dict(entry)
            entry["reason"] = entry.get("reason", "") + (
                "｜语义重叠：已映射契约 %s 覆盖同一语义，去留待拍板（勿静默并存）" % OVERLAPS[action])
            annotated.append(action)
        new_unimplemented.append(entry)
    mapping["unimplemented_actions"] = new_unimplemented

    # ---- 5) 备注 ----
    note = ("2026-12-24 W0-01 合并：新增 %d 条契约映射（契约自 spec/actions/pending 移入根目录）；"
            "unmapped_capabilities 由 %d 条降为 %d 条。" % (len(added), len(dropped) + len(kept), len(kept)))
    if note not in mapping["notes"]:
        mapping["notes"].append(note)

    print("[merge] moved=%d addedMappings=%d droppedUnmapped=%d staleRemoved=%d keptUnmapped=%d annotatedOverlaps=%d%s"
          % (len(moved), len(added), len(dropped), len(stale), len(kept), len(annotated),
             " (dry-run)" if dry else ""))
    if stale:
        print("  剔除过期声明（运行时已无该能力码）：%s" % ", ".join(stale))
    if moved:
        print("  moved: %s%s" % (", ".join(moved[:8]), " ..." if len(moved) > 8 else ""))
    if annotated:
        print("  annotated overlaps: %s" % ", ".join(annotated))
    remaining = {e["code"] for e in kept}
    excluded = set()
    for codes in (report.get("summary", {}).get("excludedDomains", {}).get("byDomain", {}) or {}).values():
        excluded.update(codes)
    unexpected = remaining - keep_unmapped - excluded
    if unexpected:
        print("  [警告] 剩余未映射能力码既不在报告的不可映射清单、也不在排除域：%s"
              % ", ".join(sorted(unexpected)))
    else:
        print("  对账通过：剩余未映射 %d = 不可映射 %d + 排除域 %d"
              % (len(remaining), len(remaining & keep_unmapped), len(remaining & excluded)))

    if dry:
        return 0

    io.open(str(MAPPING), "w", encoding="utf-8", newline="\n").write(
        json.dumps(mapping, ensure_ascii=False, indent=2) + "\n")
    if PENDING.is_dir() and not any(PENDING.iterdir()):
        PENDING.rmdir()
        print("  已删除空的 spec/actions/pending 目录")
    print("[merge] written %s" % MAPPING)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
