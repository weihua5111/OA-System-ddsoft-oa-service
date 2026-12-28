"""Root-owned merge helper: lane integration.json -> spec/features/registry.json.

用法:
  py evidence/ROOT-MERGE/merge_integration.py            # dry run
  py evidence/ROOT-MERGE/merge_integration.py --write    # write registry.json (LF, no BOM, 2-space indent)

每条 integration.json 形如:
  {"lane": "BE-XXX", "features": [<FeatureRecord>...], "permissions": [...], "notes": "..."}
同一 feature_id 已存在则整条替换，不存在则追加到末尾。
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
REG = ROOT / "spec" / "features" / "registry.json"
LANES = ["BE-ORG", "BE-TENANT", "BE-CAROUSEL", "BE-APPADMIN", "BE-MENU", "BE-SETTINGS"]


def load(path: Path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def main() -> int:
    registry = load(REG)
    if not isinstance(registry, list):
        print("[error] registry.json is not an array")
        return 1
    by_id = {f.get("feature_id"): i for i, f in enumerate(registry)}
    for lane in LANES:
        p = ROOT / "evidence" / lane / "integration.json"
        if not p.is_file():
            print(f"[skip] {lane}: no integration.json")
            continue
        try:
            data = load(p)
        except Exception as exc:  # noqa: BLE001
            print(f"[error] {lane}: invalid JSON: {exc}")
            return 1
        for feat in data.get("features", []) or []:
            fid = feat.get("feature_id") if isinstance(feat, dict) else None
            if not fid:
                print(f"[warn] {lane}: feature without feature_id skipped")
                continue
            if fid in by_id:
                registry[by_id[fid]] = feat
                print(f"[update] {fid} <- {lane}")
            else:
                by_id[fid] = len(registry)
                registry.append(feat)
                print(f"[insert] {fid} <- {lane}")
    if "--write" in sys.argv:
        # newline="\n" 防止 Windows 文本模式把 LF 翻成 CRLF（原 registry 为 LF 无 BOM）
        REG.write_text(json.dumps(registry, ensure_ascii=False, indent=2) + "\n", encoding="utf-8", newline="\n")
        print(f"[write] {REG} features={len(registry)}")
    else:
        print("[dry-run] pass --write to apply")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
