#!/usr/bin/env python3
"""D9-05-01 E-A 独立门禁：逐项复核 E-E2E / E-PERF / E-PARITY / E-SEC 证据。

用法：
  python verify_d90501.py --check          # 全部通过退出 0，否则非 0 并打印缺失项
  python verify_d90501.py --check --json   # 以 JSON 输出判定详情

只读证据与业务源码文件哈希，不修改任何文件。
"""
from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import re
import sys
from pathlib import Path
from typing import Any

WEB_EVIDENCE = Path("D:/dev/ddsoft-oa-web/evidence/ai-native")
DESK_EVIDENCE = Path("D:/dev/ddsoft-oa-desktop/evidence/ai-native")
SVC_EVIDENCE = Path("D:/dev/ddsoft-oa-service/evidence/D9-05-01")

MATRIX = WEB_EVIDENCE / "matrix.json"
PERF = WEB_EVIDENCE / "perf.json"
PARITY = DESK_EVIDENCE / "desktop-parity.json"
UPDATE = DESK_EVIDENCE / "desktop-update.json"
SUMMARY = SVC_EVIDENCE / "summary.json"
E_SEC = SVC_EVIDENCE / "e_sec_signature.json"

REQUIRED_VIEWPORTS = {(1280, 800), (1440, 900), (1920, 1080)}
REQUIRED_TARGETS = {"Web", "Desktop"}
REQUIRED_SCENARIOS = {
    "whitelist_render", "invalid_schema_reject", "ai_unavailable_degrade",
    "handoff_entry", "high_risk_confirm"
}
REQUIRED_PERF_KEYS = {"fcpMs", "lcpMs", "interactiveMs", "firstScreenScriptBytes"}
REQUIRED_THRESHOLD_CEILINGS = {
    "fcpMs": 800, "lcpMs": 2000, "interactiveMs": 1200, "firstScreenScriptBytes": 512000
}
REQUIRED_PARITY_PREFIXES = ("componentWhitelist", "actionWhitelist", "dangerousPattern",
                            "dualTrackProjection/", "handoff/", "degradeAndHandoff口径")
CREDENTIAL_PATTERNS = [
    re.compile(r"-----BEGIN (?:RSA |EC |OPENSSH |DSA )?PRIVATE KEY-----"),
    re.compile(r"(?<!public_)(?<!pub_)\b(?:password|secret|api[_-]?key|access[_-]?token)\s*[\"']?\s*[:=]\s*[\"'][^\"']{6,}", re.I),
    re.compile(r"Bearer\s+[A-Za-z0-9._\-]{16,}"),
    re.compile(r"Authorization\s*:\s*Basic\s+[A-Za-z0-9+/=]{12,}", re.I),
]


def parse_ts(value: Any) -> dt.datetime | None:
    if not isinstance(value, str):
        return None
    try:
        return dt.datetime.fromisoformat(value.replace("Z", "+00:00"))
    except ValueError:
        return None


def sha256_file(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            h.update(chunk)
    return h.hexdigest()


def load_json(path: Path, errors: list[str], label: str, require_timestamp: bool = True) -> dict | None:
    if not path.is_file():
        errors.append(f"证据文件缺失: {path}")
        return None
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except Exception as exc:  # noqa: BLE001
        errors.append(f"证据 JSON 解析失败 {path}: {exc}")
        return None
    if not isinstance(data, dict):
        errors.append(f"证据根节点不是对象: {path}")
        return None
    if require_timestamp:
        if not data.get("timestamp"):
            errors.append(f"{label} 缺少 timestamp")
        else:
            ts = parse_ts(data["timestamp"])
            if ts is None:
                errors.append(f"{label} timestamp 非 ISO 格式: {data['timestamp']}")
    else:
        # 运维线产物不含内嵌 timestamp，以文件 mtime 作为新鲜度依据
        mtime = dt.datetime.fromtimestamp(path.stat().st_mtime, tz=dt.timezone.utc)
        data.setdefault("_file_mtime_iso", mtime.isoformat())
    return data


def check_freshness(files: list[tuple[str, dict | None]], max_age_hours: int, errors: list[str]) -> None:
    now = dt.datetime.now(dt.timezone.utc)
    for label, data in files:
        if data is None:
            continue
        ts = parse_ts(data.get("timestamp") or data.get("_file_mtime_iso"))
        if ts is None:
            continue
        if ts.tzinfo is None:
            ts = ts.replace(tzinfo=dt.timezone.utc)
        age_h = (now - ts).total_seconds() / 3600
        if age_h < -1 or age_h > max_age_hours:
            errors.append(f"{label} 时间戳过期或超前: age={age_h:.1f}h (允许 ≤ {max_age_hours}h)")


def check_no_credentials(paths: list[Path], errors: list[str]) -> None:
    for p in paths:
        if not p.is_file():
            continue
        text = p.read_text(encoding="utf-8", errors="replace")
        for pat in CREDENTIAL_PATTERNS:
            m = pat.search(text)
            if m:
                errors.append(f"证据含疑似凭证 {p.name}: {m.group(0)[:80]}")


def check_matrix(matrix: dict | None, errors: list[str]) -> dict:
    if matrix is None:
        return {"status": "FAIL", "pass": 0, "total": 0}
    total = matrix.get("totalCases")
    passed = matrix.get("passCount")
    failed = matrix.get("failCount")
    cases = matrix.get("cases")
    if not isinstance(cases, list):
        errors.append("E-E2E: cases 缺失或非数组")
        return {"status": "FAIL", "pass": 0, "total": 0}
    if total != len(cases) or passed is None or failed is None:
        errors.append("E-E2E: totalCases/passCount/failCount 与 cases 不一致")
    if failed != 0:
        errors.append(f"E-E2E: 失败用例数={failed}（要求 0）")
    fail_cases = [c.get("id") for c in cases if c.get("status") != "PASS"]
    if fail_cases:
        errors.append(f"E-E2E: 非 PASS 用例: {', '.join(map(str, fail_cases[:10]))}")
    combos = set()
    for c in cases:
        vp = c.get("viewport") or {}
        key = (c.get("target"), vp.get("width"), vp.get("height"), c.get("scenario"))
        combos.add(key)
        if not isinstance(c.get("durationMs"), (int, float)):
            errors.append(f"E-E2E: 用例缺少耗时 {c.get('id')}")
    expected = {(t, w, h, s) for (w, h) in REQUIRED_VIEWPORTS for t in REQUIRED_TARGETS for s in REQUIRED_SCENARIOS}
    missing = sorted(expected - combos, key=str)
    if missing:
        errors.append(f"E-E2E: 缺少 {len(missing)} 个矩阵组合: {missing[:6]}")
    if passed != len(expected) or total != len(expected) or failed != 0 or fail_cases or missing:
        return {"status": "FAIL", "pass": passed, "total": total}
    return {"status": "PASS", "pass": passed, "total": total, "fail": failed}


def check_perf(perf: dict | None, errors: list[str]) -> dict:
    if perf is None:
        return {"status": "FAIL", "pass": 0, "total": 0}
    th = perf.get("thresholds") or {}
    for k, ceiling in REQUIRED_THRESHOLD_CEILINGS.items():
        v = th.get(k)
        if not isinstance(v, (int, float)) or v <= 0 or v > ceiling:
            errors.append(f"E-PERF: 阈值 {k}={v} 缺失或被放宽（上限 {ceiling}）")
    if not th.get("rationale"):
        errors.append("E-PERF: 缺少阈值依据 rationale")
    measurements = perf.get("measurements")
    if not isinstance(measurements, list) or len(measurements) < 6:
        errors.append("E-PERF: 测量数不足 6（3 视口 × 2 端）")
        return {"status": "FAIL", "pass": 0, "total": 0}
    seen = set()
    for m in measurements:
        vp = m.get("viewport") or {}
        key = (m.get("target"), vp.get("width"), vp.get("height"))
        seen.add(key)
        measured = m.get("measured") or {}
        if m.get("status") != "PASS":
            errors.append(f"E-PERF: 测量未通过 {key}")
        for k, ceiling in REQUIRED_THRESHOLD_CEILINGS.items():
            val = measured.get(k)
            if not isinstance(val, (int, float)) or val <= 0:
                errors.append(f"E-PERF: {key} 缺少有效 {k}={val}")
            elif val > ceiling:
                errors.append(f"E-PERF: {key} {k}={val} 超出预算 {ceiling}")
        if not isinstance(m.get("resources"), list) or not m["resources"]:
            errors.append(f"E-PERF: {key} 缺少资源明细，结果不可复核")
    expected = {(t, w, h) for (w, h) in REQUIRED_VIEWPORTS for t in REQUIRED_TARGETS}
    missing = sorted(expected - seen, key=str)
    if missing:
        errors.append(f"E-PERF: 缺少测量组合 {missing}")
    if perf.get("failCount") != 0 or perf.get("status") != "PASS":
        errors.append("E-PERF: perf.json 汇总状态非 PASS 或 failCount != 0")
    ok = not any(e.startswith("E-PERF") for e in errors)
    return {"status": "PASS" if ok else "FAIL", "pass": perf.get("passCount"), "total": len(measurements)}


def check_parity(parity: dict | None, errors: list[str]) -> dict:
    if parity is None:
        return {"status": "FAIL", "rate": 0}
    rate = parity.get("consistencyRate")
    items = parity.get("items")
    if not isinstance(items, list) or len(items) < 15:
        errors.append("E-PARITY: 比对项不足 15 项")
        return {"status": "FAIL", "rate": rate}
    names = [i.get("name", "") for i in items]
    for prefix in REQUIRED_PARITY_PREFIXES:
        if not any(n.startswith(prefix) for n in names):
            errors.append(f"E-PARITY: 缺少比对类别 {prefix}")
    inequality = [i.get("name") for i in items if i.get("equal") is not True]
    if inequality:
        errors.append(f"E-PARITY: 不一致项 {inequality}")
    if rate != 100 or parity.get("failedItems") != 0 or parity.get("passedItems") != len(items):
        errors.append(f"E-PARITY: 一致率={rate}，passed={parity.get('passedItems')}，failed={parity.get('failedItems')}")
    if parity.get("status") != "PASS":
        errors.append("E-PARITY: 汇总状态非 PASS")
    ok = not any(e.startswith("E-PARITY") for e in errors)
    return {"status": "PASS" if ok else "FAIL", "rate": rate, "items": len(items)}


def check_signature(update: dict | None, e_sec: dict | None, errors: list[str]) -> dict:
    if update is None or e_sec is None:
        errors.append("E-SEC: desktop-update.json 或 e_sec_signature.json 缺失")
        return {"status": "FAIL"}
    alg = update.get("algorithm") or {}
    if not alg.get("asymmetric") or alg.get("degraded") is not False or "ECDSA" not in str(alg.get("name", "")):
        errors.append("E-SEC: 更新签名算法非 ECDSA 非降级非对称签名")
    if (update.get("private_key_policy") or {}).get("private_key_in_repo") is not False:
        errors.append("E-SEC: 私钥入库策略未声明 false")
    if (update.get("offline_build") or {}).get("result") != "PASS":
        errors.append("E-SEC: 离线构建未 PASS")
    cases = (update.get("tests") or {}).get("cases")
    if not isinstance(cases, list) or len(cases) < 5:
        errors.append("E-SEC: 运维线签名测试用例不足 5 项")
    node_test = (e_sec.get("nodeTest") or {})
    if node_test.get("status") != "PASS" or node_test.get("fail") != 0 or (node_test.get("pass") or 0) < 10:
        errors.append(f"E-SEC: 独立复跑签名单测未通过: {node_test}")
    checks = e_sec.get("checks") or {}
    if not checks or any(v is not True for v in checks.values()):
        errors.append(f"E-SEC: 签名核验项存在失败: {[k for k, v in checks.items() if v is not True]}")
    if e_sec.get("failedChecks") or e_sec.get("status") != "PASS":
        errors.append(f"E-SEC: e_sec_signature.json 状态非 PASS: {e_sec.get('failedChecks')}")
    ok = not any(e.startswith("E-SEC") for e in errors)
    return {"status": "PASS" if ok else "FAIL", "checks": len(checks), "nodeTestPass": node_test.get("pass")}


def check_summary(summary: dict | None, matrix: dict | None, perf: dict | None,
                  parity: dict | None, e_sec: dict | None, errors: list[str]) -> dict:
    if summary is None:
        return {"status": "FAIL"}
    if summary.get("task") != "D9-05-01":
        errors.append("SUMMARY: task 非 D9-05-01")
    if summary.get("evidenceGrade") != "E-A":
        errors.append("SUMMARY: evidenceGrade 非 E-A")
    if summary.get("verdict") != "PASS":
        errors.append(f"SUMMARY: verdict={summary.get('verdict')}（要求 PASS）")
    checks = summary.get("checks") or {}
    required = {"E_E2E_MATRIX", "E_PERF_BUDGET", "E_PARITY", "E_SEC_UPDATE_SIGNATURE"}
    if set(checks.keys()) != required:
        errors.append(f"SUMMARY: checks 键不匹配: {sorted(checks.keys())}")
    for name in sorted(required & set(checks.keys())):
        item = checks[name] or {}
        if item.get("status") != "PASS":
            errors.append(f"SUMMARY: {name} status={item.get('status')}（要求 PASS）")
        for field in ("threshold", "measured", "artifacts"):
            if not item.get(field):
                errors.append(f"SUMMARY: {name} 缺少 {field}")
        for art in item.get("artifacts") or []:
            if not Path(art).is_file():
                errors.append(f"SUMMARY: {name} 引用证据文件不存在: {art}")
        if "PENDING" in json.dumps(item, ensure_ascii=False):
            errors.append(f"SUMMARY: {name} 仍含 PENDING 标记")
    # 交叉核对汇总值与底层证据（防止 summary 虚报）
    m = checks.get("E_E2E_MATRIX", {}).get("measured", {})
    if matrix and (m.get("pass") != matrix.get("passCount") or m.get("fail") != matrix.get("failCount")):
        errors.append("SUMMARY: E_E2E_MATRIX 计数与 matrix.json 不一致")
    p = checks.get("E_PERF_BUDGET", {}).get("measured", {})
    if perf and p.get("pass") != perf.get("passCount"):
        errors.append("SUMMARY: E_PERF_BUDGET 计数与 perf.json 不一致")
    r = checks.get("E_PARITY", {}).get("measured", {})
    if parity and r.get("consistencyRate") != parity.get("consistencyRate"):
        errors.append("SUMMARY: E_PARITY 一致率与 desktop-parity.json 不一致")
    s = checks.get("E_SEC_UPDATE_SIGNATURE", {}).get("measured", {})
    if e_sec and s.get("evidenceFileExists") is not True:
        errors.append("SUMMARY: E_SEC_UPDATE_SIGNATURE 未反映签名证据存在")
    return {"status": "PASS" if not any(e.startswith("SUMMARY") for e in errors) else "FAIL"}


def check_source_hashes(matrix: dict | None, parity: dict | None, errors: list[str]) -> dict:
    sources: dict[str, str] = {}
    for meta in (matrix or {}).get("sources", []):
        if isinstance(meta, dict) and meta.get("path") and meta.get("sha256"):
            sources[meta["path"]] = meta["sha256"]
    psrc = (parity or {}).get("sources", {})
    for meta in psrc.values():
        if isinstance(meta, dict) and meta.get("path") and meta.get("sha256"):
            sources[meta["path"]] = meta["sha256"]
    if len(sources) < 5:
        errors.append("HASH: 证据中源码指纹不足 5 个，无法确认证据与当前源码对应")
        return {"status": "FAIL", "checked": 0}
    for p, expected in sources.items():
        path = Path(p)
        if not path.is_file():
            errors.append(f"HASH: 源码文件不存在 {p}")
        elif sha256_file(path) != expected:
            errors.append(f"HASH: 源码已变更但证据未重采: {p}")
    return {"status": "PASS" if not any(e.startswith("HASH") for e in errors) else "FAIL", "checked": len(sources)}


def main() -> int:
    ap = argparse.ArgumentParser(description="D9-05-01 E-A 证据门禁")
    ap.add_argument("--check", action="store_true", help="逐项复核证据，全通过退出 0")
    ap.add_argument("--json", action="store_true", help="以 JSON 格式输出判定结果")
    ap.add_argument("--max-age-hours", type=int, default=72, help="证据时间戳最大有效时长（小时）")
    ap.add_argument("--skip-source-hash", action="store_true", help="跳过源码哈希新鲜度核对")
    args = ap.parse_args()
    if not args.check:
        ap.print_help()
        return 2

    errors: list[str] = []
    matrix = load_json(MATRIX, errors, "matrix.json")
    perf = load_json(PERF, errors, "perf.json")
    parity = load_json(PARITY, errors, "desktop-parity.json")
    update = load_json(UPDATE, errors, "desktop-update.json", require_timestamp=False)
    summary = load_json(SUMMARY, errors, "summary.json")
    e_sec = load_json(E_SEC, errors, "e_sec_signature.json")
    check_freshness([("matrix.json", matrix), ("perf.json", perf), ("desktop-parity.json", parity),
                     ("desktop-update.json", update), ("summary.json", summary), ("e_sec_signature.json", e_sec)],
                    args.max_age_hours, errors)
    check_no_credentials([MATRIX, PERF, PARITY, UPDATE, SUMMARY, E_SEC], errors)

    results = {
        "E_E2E_MATRIX": check_matrix(matrix, errors),
        "E_PERF_BUDGET": check_perf(perf, errors),
        "E_PARITY": check_parity(parity, errors),
        "E_SEC_UPDATE_SIGNATURE": check_signature(update, e_sec, errors),
        "SUMMARY": check_summary(summary, matrix, perf, parity, e_sec, errors),
    }
    if not args.skip_source_hash:
        results["SOURCE_HASH_FRESHNESS"] = check_source_hashes(matrix, parity, errors)

    verdict = "PASS" if not errors else "FAIL"
    if args.json:
        print(json.dumps({"task": "D9-05-01", "verdict": verdict, "results": results,
                          "missingOrFailed": errors}, ensure_ascii=False, indent=2))
    else:
        print("=== D9-05-01 E-A 证据门禁 ===")
        for name, res in results.items():
            print(f"[{res['status']}] {name}: {json.dumps(res, ensure_ascii=False)}")
        if errors:
            print(f"\n缺失/失败项 ({len(errors)}):")
            for e in errors:
                print("  - " + e)
        else:
            print("\n全部证据复核通过：E-E2E / E-PERF / E-PARITY / E-SEC / SUMMARY / 源码指纹 / 无凭证。")
        print("VERDICT: " + verdict)
    return 0 if verdict == "PASS" else 1


if __name__ == "__main__":
    sys.exit(main())
