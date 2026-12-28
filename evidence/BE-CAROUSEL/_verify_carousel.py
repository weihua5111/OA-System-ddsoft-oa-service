# -*- coding: utf-8 -*-
"""离线复核 integration.json 的 PORTAL-CAROUSEL FeatureRecord 全部门禁与契约约束。"""
from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(r"D:\dev\ddsoft-oa-service")
sys.path.insert(0, str(ROOT / "scripts" / "ai-native"))
from spec_lint import GateEvaluator, load_gates_config, validate_record_gates, _load_entities  # noqa: E402
from common import validate_schema, load_schema  # noqa: E402

integration = json.loads((ROOT / "evidence/BE-CAROUSEL/integration.json").read_text(encoding="utf-8"))
record = integration["features"][0]
spec_root = ROOT / "spec"
gates_cfg = load_gates_config(spec_root)
entities = _load_entities(spec_root)
evaluator = GateEvaluator(spec_root, gates_cfg, entities, semantic_ok=True)
tier = record["risk_tier"]
gate_results = evaluator.evaluate(record, tier)
errors, pending, waived = validate_record_gates(
    record, tier, gate_results, gates_cfg, ROOT, strict=True,
)
print("strict gate errors:", len(errors))
for e in errors:
    print("  ERR:", e)
print("pending:", len(pending), "waived:", len(waived))
for gid in sorted(gate_results):
    gr = gate_results[gid]
    declared = record["gates"].get(gid, {}).get("status")
    print(f"{gid}: auto={gr['status']:14} declared={str(declared):14} detail={gr['detail'][:100]}")

# schema checks for new contracts
checks: list[tuple[str, str]] = []
for a in record["actions"]:
    checks.append((f"spec/actions/{a}.json", "action-manifest"))
    checks.append((f"spec/policies/{a}.json", "policy"))
for e in record["events"]:
    checks.append((f"spec/events/{e}.json", "event"))
for obj in record["object_types"]:
    checks.append((f"spec/ontology/{obj}.json", "object-type"))
checks.append(("spec/ui/portal-carousel.json", "ui-schema"))
checks.append(("spec/agents/portal-carousel-assistant.json", "agent-manifest"))
checks.append(("spec/evals/portal-carousel-ai-native/cases.json", "eval-case"))

schema_bad = []
for rel, schema_name in checks:
    data = json.loads((ROOT / rel).read_text(encoding="utf-8"))
    errs = validate_schema(data, load_schema(schema_name, ROOT))
    if errs:
        schema_bad.append((rel, errs))
print("schema checks:", f"{len(checks)} files", "ALL OK" if not schema_bad else schema_bad)

for folder, schema_name in (("metrics", "metric"), ("glossary", "glossary"), ("rules", "rule")):
    for f in sorted((spec_root / "ontology" / folder).glob("carousel*")):
        errs = validate_schema(json.loads(f.read_text(encoding="utf-8")), load_schema(schema_name, ROOT))
        print(f"semantic schema {f.relative_to(ROOT).as_posix()}: {'OK' if not errs else errs}")

# action constraints per plan
bad = []
for a in record["actions"]:
    m = json.loads((ROOT / "spec/actions" / f"{a}.json").read_text(encoding="utf-8"))
    if not isinstance(m.get("dry_run"), bool):
        bad.append((a, "dry_run not bool"))
    if m.get("capability_type") == "QUERY":
        if m.get("risk") != "L0" or m.get("events") != [] or m.get("requires_confirmation") or m.get("requires_human_approval"):
            bad.append((a, "QUERY constraints"))
        if m.get("dry_run") is not False:
            bad.append((a, "QUERY dry_run must be false"))
    if m.get("risk") == "L2":
        if not m.get("requires_confirmation"):
            bad.append((a, "L2 requires_confirmation"))
        if m.get("dry_run") is not True:
            bad.append((a, "L2 dry_run must be true"))
    if m.get("risk") == "L4":
        if not m.get("requires_confirmation") or not m.get("requires_human_approval") or m.get("agent_allowed") is not False:
            bad.append((a, "L4 confirmation/approval/agent_allowed"))
        comp = m.get("compensation", "")
        prefix = "runbook:spec/adr/ADR-009-"
        if not comp.startswith(prefix) or not (ROOT / comp.split("#")[0][len("runbook:"):]).is_file():
            bad.append((a, f"L4 compensation invalid: {comp}"))
    if m.get("capability_type") != "QUERY" and m.get("idempotency", {}).get("ttl_seconds", 0) < 86400:
        bad.append((a, "COMMAND ttl < 86400"))
    pol = json.loads((ROOT / "spec/policies" / f"{a}.json").read_text(encoding="utf-8"))
    if pol.get("audit") is not True or not pol.get("condition") or "tenant" not in pol.get("condition", ""):
        bad.append((a, "policy incomplete"))
print("action constraint violations:", bad if bad else "NONE")

# agent coverage / denied L4
agent = json.loads((ROOT / "spec/agents/portal-carousel-assistant.json").read_text(encoding="utf-8"))
allowed = set(agent["allowed_actions"])
denied = set(agent["denied_actions"])
missing_allowed = []
for a in record["actions"]:
    m = json.loads((ROOT / "spec/actions" / f"{a}.json").read_text(encoding="utf-8"))
    if m.get("agent_allowed") and a not in allowed:
        missing_allowed.append(a)
    if m.get("risk") == "L4" and a not in denied:
        missing_allowed.append(a + " (denied_actions missing)")
print("agent_allowed actions missing from agent manifest:", missing_allowed or "NONE")

# ui refs
ui = json.loads((ROOT / "spec/ui/portal-carousel.json").read_text(encoding="utf-8"))
refs = set(ui["bindings"].values())
for comp in ui["components"]:
    if comp.get("source"):
        refs.add(comp["source"])
    for a in comp.get("actions", []):
        refs.add(a)
registered = set(record["actions"])
print("ui unknown action refs:", sorted(r for r in refs if r not in registered) or "NONE")
print("ui refs all carousel.*:", all(r.startswith("carousel.") for r in refs))

# eval basic checks
suite = json.loads((ROOT / "spec/evals/portal-carousel-ai-native/cases.json").read_text(encoding="utf-8"))
ids = [c["id"] for c in suite["cases"]]
covered = {f.split(":", 1)[1] for c in suite["cases"] for f in c.get("fixtures", []) if f.startswith("action:")}
print("eval cases:", len(ids), "unique ids:", len(set(ids)), "actions covered:", len(covered), "missing:", sorted(registered - covered))

# feature record schema + evidence paths
rec_errs = validate_schema(record, load_schema("feature-record", ROOT))
print("feature-record schema:", "OK" if not rec_errs else rec_errs)
missing_ev = []
bad_status = []
for gid, entry in record["gates"].items():
    for rel in entry.get("evidence", []):
        p = ROOT / rel
        if not p.is_file():
            missing_ev.append((gid, rel))
        elif p.suffix.lower() == ".json":
            try:
                d = json.loads(p.read_text(encoding="utf-8"))
                if isinstance(d, dict) and "status" in d and d.get("status") != "passed":
                    bad_status.append((gid, rel, d.get("status")))
            except Exception as exc:
                bad_status.append((gid, rel, str(exc)))
print("missing evidence files:", missing_ev or "NONE")
print("non-passed evidence status:", bad_status or "NONE")

# runbook anchors
rb = (ROOT / "spec/adr/ADR-009-轮播图删除补偿Runbook.md").read_text(encoding="utf-8")
for a in ("carousel.delete", "carousel.image.delete"):
    print("runbook section", a, ":", f"## {a}" in rb)
