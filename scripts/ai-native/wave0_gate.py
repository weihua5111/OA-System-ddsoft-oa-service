#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Wave 0' 统一门禁（不依赖模型的部分）。

对应 v5.2 任务卡：
  W0-01 契约-运行时合轨（双向门禁）      -> G4
  W0-02 证据等级                        -> G5
  W0-03 口径与状态统一                  -> G6 / G7 / G8
  W0-04 平台必修缺陷（唯一性 + 写通道）  -> G1 / G2 / G3
  W0-05 真机验收（需模型）              -> G9（--with-model 入口，缺凭据时 SKIP）

用法：
  py scripts/ai-native/wave0_gate.py                # 严格模式，有红项退出 1
  py scripts/ai-native/wave0_gate.py --report-only  # 只出报告，恒退出 0
  py scripts/ai-native/wave0_gate.py --with-model   # 追加模型冒烟入口检查

输出：evidence/W0-GATE/summary.json（+ mapping-draft.json）
只读，不修改任何业务文件。
"""
from __future__ import annotations

import argparse
import datetime
import io
import json
import os
import re
import sys
from pathlib import Path

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import capability_inventory as ci  # noqa: E402

ROOT = Path(ci.ROOT)
OUT_DIR = ROOT / "evidence" / "W0-GATE"
MAPPING = ROOT / "spec" / "mapping" / "action-capability.json"
EXEMPTIONS = ROOT / "spec" / "adr" / "write-channel-exemptions.json"

STR = re.compile(r'"((?:[^"\\]|\\.)*)"')
SQL_WRITE = re.compile(
    r"(?i)\bINSERT\s+INTO\s+([a-z_][a-z0-9_]*)|"
    r"\bUPDATE\s+([a-z_][a-z0-9_]*)(?:\s+(?:AS\s+)?[a-z_][a-z0-9_]*)?\s+SET\b|"
    r"\bDELETE\s+FROM\s+([a-z_][a-z0-9_]*)")
GATEWAY_HINT = re.compile(r"\bgateway\w*\s*\.|requireGateway\s*\(|OaActionGateway")
NEXT_BEAN = re.compile(r"@Bean\b")
CLASS_END = re.compile(r"\n\}")

MODEL_ENV = ("WORKAI_AI_ENABLED", "WORKAI_AI_BASE_URL", "WORKAI_AI_API_KEY",
             "WORKAI_AI_MODEL", "WORKAI_AI_SECRET")


def read_text(path: Path) -> str:
    with io.open(str(path), "r", encoding="utf-8", errors="replace") as f:
        return f.read()


def load_json(path: Path):
    with io.open(str(path), "r", encoding="utf-8") as f:
        return json.load(f)


def mtime(path: Path) -> str:
    return datetime.datetime.fromtimestamp(path.stat().st_mtime).isoformat(timespec="seconds")


def check(cid, title, status, detail, items=None):
    return {"id": cid, "title": title, "status": status, "detail": detail, "items": items or []}


# ---------------------------------------------------------------- G1 / G2
def g_uniqueness(caps):
    by_code = {}
    for c in caps:
        by_code.setdefault(c["code"], []).append(c)
    dups = {k: v for k, v in by_code.items() if len(v) > 1}

    items = []
    for code, regs in sorted(dups.items()):
        items.append({
            "code": code,
            "registrations": [
                {"source": r["source"], "line": r["line"], "beanMethod": r["beanMethod"]}
                for r in regs
            ],
        })
    g1 = check(
        "G1", "能力码唯一性（源码级）",
        "RED" if dups else "PASS",
        "重复能力码 %d 个；运行期检测被 allow-bean-definition-overriding 掩盖，必须源码级校验" % len(dups)
        if dups else "无重复能力码",
        items)

    by_bean = {}
    for c in caps:
        if c["beanMethod"]:
            by_bean.setdefault(c["beanMethod"], []).append(c)
    bean_dups = {k: v for k, v in by_bean.items() if len(v) > 1}
    bitems = []
    for name, regs in sorted(bean_dups.items()):
        bitems.append({
            "beanMethod": name,
            "codes": sorted({r["code"] for r in regs}),
            "registrations": [{"source": r["source"], "line": r["line"]} for r in regs],
        })
    g2 = check(
        "G2", "@Bean 方法名唯一性（静默覆盖风险）",
        "RED" if bean_dups else "PASS",
        "同名 @Bean %d 个：Spring 静默覆盖，运行时只保留一个，另一份为死代码" % len(bean_dups)
        if bean_dups else "无同名 @Bean",
        bitems)
    return g1, g2


# ---------------------------------------------------------------------- G3
def g_write_channel(caps):
    files = {}
    for c in caps:
        files.setdefault(c["absPath"], []).append(c)

    exempt = {}
    if EXEMPTIONS.exists():
        try:
            for e in load_json(EXEMPTIONS).get("exemptions", []):
                exempt[e.get("code")] = e
        except (ValueError, OSError):
            exempt = {}

    direct, gateway, unknown = [], [], []
    for path, regs in files.items():
        text = read_text(Path(path))
        regs.sort(key=lambda r: r["pos"])
        for idx, reg in enumerate(regs):
            if reg["sideEffect"] != "WRITE":
                continue
            end = regs[idx + 1]["pos"] if idx + 1 < len(regs) else len(text)
            # 段边界再收紧：下一个 @Bean 或类结束，避免把辅助方法的 SQL 算到本能力头上
            nb = NEXT_BEAN.search(text, reg["pos"] + 1)
            if nb and nb.start() < end:
                end = nb.start()
            ce = CLASS_END.search(text, reg["pos"])
            if ce and ce.start() < end:
                end = ce.start()
            seg = text[reg["pos"]:end]
            literals = " ".join(STR.findall(seg))
            hits = SQL_WRITE.findall(literals)
            tables = sorted({t for tup in hits for t in tup if t})
            entry = {
                "code": reg["code"],
                "source": reg["source"],
                "line": reg["line"],
                "beanMethod": reg["beanMethod"],
            }
            if tables:
                entry["tables"] = tables
                entry["statements"] = len(hits)
                entry["exempted"] = reg["code"] in exempt
                if entry["exempted"]:
                    entry["exemption"] = exempt[reg["code"]]
                direct.append(entry)
            elif GATEWAY_HINT.search(seg):
                gateway.append(entry)
            else:
                unknown.append(entry)

    direct.sort(key=lambda x: (x["code"], x["source"]))
    unexempted = [d for d in direct if not d["exempted"]]
    status = "RED" if unexempted else "PASS"
    detail = ("写能力 %d 个：直写业务表 %d（未豁免 %d）、经网关 %d、通道未识别 %d"
              % (len(direct) + len(gateway) + len(unknown), len(direct), len(unexempted),
                 len(gateway), len(unknown)))
    return check("G3", "写能力通道合规（AI 写操作须经领域应用服务）", status, detail, {
        "directWrite": direct,
        "viaGateway": sorted(gateway, key=lambda x: x["code"]),
        "channelUnknown": sorted(unknown, key=lambda x: x["code"]),
    })


# ---------------------------------------------------------------------- G4
def _tokens(s):
    return [t for t in s.lower().replace("_", ".").split(".") if t]


def _draft_mapping(actions, caps):
    codes = sorted({c["code"] for c in caps})
    draft = []
    for a in actions:
        at = _tokens(a)
        scored = []
        for code in codes:
            ct = _tokens(code)
            shared = len(set(at) & set(ct))
            if not shared:
                continue
            score = shared / float(max(len(at), len(ct)))
            scored.append((score, code))
        scored.sort(reverse=True)
        best = scored[0] if scored else None
        second = scored[1] if len(scored) > 1 else None
        draft.append({
            "action": a,
            "candidate": best[1] if best else None,
            "confidence": round(best[0], 2) if best else 0,
            "ambiguous": bool(best and second and abs(best[0] - second[0]) < 0.01),
            "alternatives": [c for _s, c in scored[1:4]],
        })
    return draft


HOLDBACK = ROOT / "spec" / "adr" / "contract-holdback.json"
EXECUTOR_SOURCES = (
    ROOT / "flowengine-server" / "src" / "main" / "java" / "org" / "flowengine" / "web"
    / "service" / "OaActionGatewayImpl.java",
    ROOT / "flowengine-server" / "src" / "main" / "java" / "org" / "flowengine" / "web"
    / "service" / "D2ActionDelegateImpl.java",
)


def _holdback_violations(manifests, planned):
    """暂缓契约（模板生成、不得直接落地）的硬约束校验。

    清单见 spec/adr/contract-holdback.json：契约必须存在、agent_allowed 必须为 false、
    必须在映射表声明规划态，且执行器源码中不得出现该动作码（一旦接线就必须先解除暂缓）。
    """
    if not HOLDBACK.exists():
        return [], 0
    try:
        holdback = load_json(HOLDBACK)
    except (ValueError, OSError) as exc:
        return [{"action": "*", "reason": "暂缓清单解析失败：%s" % exc}], 0

    sources = []
    for path in EXECUTOR_SOURCES:
        try:
            with io.open(str(path), "r", encoding="utf-8", errors="ignore") as f:
                sources.append(f.read())
        except OSError:
            continue

    violations = []
    entries = holdback.get("contracts") or []
    for item in entries:
        action = item.get("action")
        if not action:
            violations.append({"action": "*", "reason": "暂缓清单条目缺少 action"})
            continue
        manifest = manifests.get(action)
        if manifest is None:
            violations.append({"action": action,
                               "reason": "暂缓契约文件不存在：spec/actions/%s.json" % action})
            continue
        if manifest.get("agent_allowed") is not False:
            violations.append({"action": action, "reason": "暂缓契约 agent_allowed 必须为 false"})
        if action not in planned:
            violations.append({"action": action,
                               "reason": "暂缓契约必须在 action-capability.json 的 unimplemented_actions 中声明规划态"})
        token = '"%s"' % action
        if any(token in text for text in sources):
            violations.append({"action": action,
                               "reason": "执行器源码已出现该动作码，须先解除暂缓并给出映射或规划态说明"})
    return violations, len(entries)


def g_parity(caps):
    actions, contract_files, manifests = [], [], {}
    for p in sorted((ROOT / "spec" / "actions").glob("*.json")):
        try:
            data = load_json(p)
            actions.append(data["action"])
            contract_files.append(p)
            manifests[str(data["action"])] = data
        except (ValueError, OSError, KeyError):
            continue
    codes = {c["code"] for c in caps}
    draft = _draft_mapping(actions, caps)

    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with io.open(str(OUT_DIR / "mapping-draft.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump({
            "generatedBy": "scripts/ai-native/wave0_gate.py",
            "note": "自动候选，仅供人工确认；确认后写入 spec/mapping/action-capability.json",
            "candidates": draft,
        }, f, ensure_ascii=False, indent=2)

    if not MAPPING.exists():
        return check(
            "G4", "契约-运行时双向一致", "RED",
            "缺少映射表 spec/mapping/action-capability.json；契约 %d 条 / 运行时 %d 个能力码无法双向校验，"
            "已生成候选草案 evidence/W0-GATE/mapping-draft.json" % (len(actions), len(codes)),
            {"contractActions": len(actions), "runtimeCodes": len(codes)})

    try:
        data = load_json(MAPPING)
    except (ValueError, OSError) as exc:
        return check("G4", "契约-运行时双向一致", "RED", "映射表解析失败：%s" % exc)

    mapped = {m["action"]: m["capability_code"] for m in data.get("mappings", [])}
    declared_unmapped = {u["code"]: u.get("reason", "") for u in data.get("unmapped_capabilities", [])}
    planned = {u["action"]: u.get("reason", "") for u in data.get("unimplemented_actions", [])}

    contract_no_impl = sorted(a for a, c in mapped.items() if c not in codes)
    contract_unmapped = sorted(a for a in actions if a not in mapped and a not in planned)
    impl_no_contract = sorted(
        c for c in codes if c not in mapped.values() and c not in declared_unmapped)
    planned_without_reason = sorted(a for a, r in planned.items() if not r)
    holdback_violations, holdback_total = _holdback_violations(manifests, planned)
    items = {
        "contractWithoutImplementation": contract_no_impl,
        "contractNotMapped": contract_unmapped,
        "implementationWithoutContract": impl_no_contract,
        "declaredUnmapped": len(declared_unmapped),
        "declaredPlannedActions": sorted(planned),
        "plannedWithoutReason": planned_without_reason,
        "holdbackContracts": holdback_total,
        "holdbackViolations": holdback_violations,
        "sentinelToolCodes": data.get("sentinelToolCodes", []),
    }
    red = bool(contract_no_impl or contract_unmapped or impl_no_contract
               or planned_without_reason or holdback_violations)
    detail = ("有契约无实现 %d、有实现无契约 %d、契约未映射 %d、已声明未映射 %d、"
              "已声明规划态契约 %d、暂缓契约 %d（违规 %d）"
              % (len(contract_no_impl), len(impl_no_contract), len(contract_unmapped),
                 len(declared_unmapped), len(planned), holdback_total, len(holdback_violations)))
    status = "RED" if red else ("WARN" if planned else "PASS")
    return check("G4", "契约-运行时双向一致", status, detail, items)


# ---------------------------------------------------------------------- G5
def g_evidence():
    ev = ROOT / "evidence"
    dirs = sorted(d for d in ev.iterdir()
                  if d.is_dir() and d.name not in ("templates", "W0-GATE")) if ev.exists() else []
    missing, graded = [], []
    for d in dirs:
        s = d / "summary.json"
        if not s.exists():
            missing.append({"dir": d.name, "reason": "缺少 summary.json"})
            continue
        try:
            data = load_json(s)
        except (ValueError, OSError) as exc:
            missing.append({"dir": d.name, "reason": "summary.json 解析失败：%s" % exc})
            continue
        grade = data.get("evidenceGrade")
        method = data.get("method")
        if grade not in ("E-A", "E-B", "E-C") or not method:
            missing.append({"dir": d.name, "reason": "缺少 evidenceGrade(E-A/E-B/E-C) 或 method",
                            "evidenceGrade": grade, "method": method})
        else:
            graded.append({"dir": d.name, "evidenceGrade": grade, "method": method})
    red = bool(missing)
    detail = "证据目录 %d 个：已标等级 %d，缺等级/方法 %d" % (len(dirs), len(graded), len(missing))
    return check("G5", "证据等级与生成方法（W0-02）", "RED" if red else "PASS", detail,
                 {"missing": missing, "graded": graded})


# ---------------------------------------------------------------------- G6
def g_status():
    completed = []
    cj = ROOT / "spec" / "tasks" / "completed.json"
    if cj.exists():
        try:
            completed = load_json(cj)
        except (ValueError, OSError):
            completed = []
    completed_set = set(completed)

    ev = ROOT / "evidence"
    ev_dirs = sorted(d.name for d in ev.iterdir()
                     if d.is_dir() and d.name not in ("templates", "W0-GATE")) if ev.exists() else []
    ev_set = set(ev_dirs)

    features = []
    fj = ROOT / "spec" / "features" / "registry.json"
    if fj.exists():
        try:
            features = load_json(fj)
        except (ValueError, OSError):
            features = []

    feat_items, feat_red = [], False
    for f in features:
        tasks = f.get("tasks") or []
        st = f.get("status")
        done = [t for t in tasks if t in completed_set]
        pending = [t for t in tasks if t not in completed_set]
        if st == "done" and pending:
            feat_red = True
        feat_items.append({"feature_id": f.get("feature_id"), "status": st,
                           "tasks": tasks, "tasksNotCompleted": pending})

    evidence_not_completed = sorted(ev_set - completed_set)
    completed_without_evidence = sorted(completed_set - ev_set)
    red = bool(evidence_not_completed or completed_without_evidence or feat_red)
    detail = ("completed.json %d 项 / evidence 目录 %d 个；证据有但未登记 %d，登记但无证据 %d；"
              "feature 状态与任务不一致 %s"
              % (len(completed_set), len(ev_set), len(evidence_not_completed),
                 len(completed_without_evidence), "是" if feat_red else "否"))
    return check("G6", "状态单一来源一致性（W0-03）", "RED" if red else "PASS", detail, {
        "evidenceNotInCompleted": evidence_not_completed,
        "completedWithoutEvidence": completed_without_evidence,
        "features": feat_items,
    })


# ---------------------------------------------------------------------- G7
def g_denominators():
    rows = []
    cur = ROOT / "spec" / "inventory" / "current.json"
    if cur.exists():
        try:
            counts = load_json(cur).get("counts", {})
        except (ValueError, OSError):
            counts = {}
        rows.append({"source": "spec/inventory/current.json", "mtime": mtime(cur),
                     "historical": False, **counts})

    reg = ROOT / "spec" / "permissions" / "registry.json"
    if reg.exists():
        try:
            d = load_json(reg)
        except (ValueError, OSError):
            d = {}
        rows.append({"source": "spec/permissions/registry.json", "mtime": mtime(reg),
                     "historical": False,
                     "permissions": d.get("total"), "coreMapped": d.get("coreMapped")})

    s = ROOT / "evidence" / "D0-02-02" / "summary.json"
    if s.exists():
        try:
            txt = json.dumps(load_json(s), ensure_ascii=False)
        except (ValueError, OSError):
            txt = ""
        m = re.search(r"(\d+)/(\d+)\s+mapped", txt)
        if m:
            rows.append({"source": "evidence/D0-02-02/summary.json", "mtime": mtime(s),
                         "historical": True,
                         "permissions": int(m.group(2)), "mapped": int(m.group(1))})

    # 口径：只有「当前生成物」（spec/ 下的快照与注册表）必须彼此一致；
    # evidence/ 是历史取证，按约定只增补不改写，其分母只作为时点记录参与比对，不判红。
    live_values = {r.get("permissions") for r in rows
                   if not r.get("historical") and r.get("permissions") is not None}
    hist_values = {r.get("permissions") for r in rows
                   if r.get("historical") and r.get("permissions") is not None}
    red = len(live_values) > 1
    detail = ("当前生成物权限分母 %s（%d 个取值）" % (sorted(live_values), len(live_values)))
    if hist_values and live_values and hist_values != live_values:
        detail += ("；历史证据分母 %s 属取证时点值，按只增补约定不改写，仅记录漂移"
                   % sorted(hist_values))
    if red:
        detail += "；需重新生成 spec/inventory/current.json 与 spec/permissions/registry.json"
    return check("G7", "指标分母一致性（W0-03）", "RED" if red else "PASS", detail, rows)


# ---------------------------------------------------------------------- G8
def g_dirs():
    need = {
        "spec/constitution": lambda p: p.exists() and any(p.iterdir()),
        "spec/adr": lambda p: p.exists() and any(p.iterdir()),
        "spec/tasks/locks": lambda p: p.exists(),
    }
    missing = [name for name, ok in need.items() if not ok(ROOT / name)]
    detail = "缺失或为空：%s" % ", ".join(missing) if missing else "必需目录齐备"
    return check("G8", "规范包必需目录（W0-03）", "RED" if missing else "PASS", detail, missing)


# ---------------------------------------------------------------------- G9
def g_model(with_model):
    env = {k: bool(os.environ.get(k)) for k in MODEL_ENV}
    configured = all(env.values())
    if not with_model:
        return check("G9", "真实模型冒烟入口（W0-05）", "SKIP",
                     "未指定 --with-model；本轮只做不依赖模型的落地", {"env": env})
    if not configured:
        missing = [k for k, v in env.items() if not v]
        return check("G9", "真实模型冒烟入口（W0-05）", "SKIP",
                     "模型凭据未配置（缺 %s）；入口已就绪，配置后可直接跑 W0-05 冒烟" % ", ".join(missing),
                     {"env": env})
    return check("G9", "真实模型冒烟入口（W0-05）", "RED",
                 "模型凭据已配置，但 W0-05 冒烟脚本尚未实现（需逐能力 pass/fail 报告）", {"env": env})


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--report-only", action="store_true", help="只出报告，恒退出 0")
    ap.add_argument("--with-model", action="store_true", help="检查真实模型冒烟入口")
    args = ap.parse_args()

    caps, scanned = ci.collect()
    g1, g2 = g_uniqueness(caps)
    checks = [g1, g2, g_write_channel(caps), g_parity(caps), g_evidence(), g_status(),
              g_denominators(), g_dirs(), g_model(args.with_model)]

    red = [c for c in checks if c["status"] == "RED"]
    summary = {
        "generatedBy": "scripts/ai-native/wave0_gate.py",
        "generatedAt": datetime.datetime.now().isoformat(timespec="seconds"),
        "mode": "report-only" if args.report_only else "strict",
        "scannedJavaFiles": scanned,
        "registrations": len(caps),
        "distinctCodes": len({c["code"] for c in caps}),
        "redCount": len(red),
        "warnCount": sum(1 for c in checks if c["status"] == "WARN"),
        "passCount": sum(1 for c in checks if c["status"] == "PASS"),
        "skipCount": sum(1 for c in checks if c["status"] == "SKIP"),
        "checks": checks,
    }
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    with io.open(str(OUT_DIR / "summary.json"), "w", encoding="utf-8", newline="\n") as f:
        json.dump(summary, f, ensure_ascii=False, indent=2)

    print("[wave0-gate] mode=%s registrations=%d distinct=%d red=%d warn=%d pass=%d skip=%d"
          % (summary["mode"], len(caps), summary["distinctCodes"],
             summary["redCount"], summary["warnCount"], summary["passCount"], summary["skipCount"]))
    for c in checks:
        print("  %-4s %-4s %s — %s" % (c["id"], c["status"], c["title"], c["detail"]))
    print("[wave0-gate] written %s" % os.path.relpath(str(OUT_DIR / "summary.json"), str(ROOT)))

    if red and not args.report_only:
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
