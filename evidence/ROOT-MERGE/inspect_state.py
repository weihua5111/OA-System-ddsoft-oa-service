# -*- coding: utf-8 -*-
import io, json, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TARGETS = ["ORG-GOVERNANCE", "PLATFORM-TENANT-GOVERNANCE", "PORTAL-CAROUSEL",
           "APP-ADMIN", "MENU-ADMIN", "BASIC-SETTINGS"]

def load(rel):
    with io.open(os.path.join(ROOT, rel), encoding="utf-8") as f:
        return json.load(f)

reg = load("spec/features/registry.json")
feats = reg["features"] if isinstance(reg, dict) else reg
print("registry features:", len(feats))
for f in feats:
    fid = f.get("featureId") or f.get("feature_id") or f.get("id")
    if fid in TARGETS:
        gates = f.get("gates", {})
        passed = sum(1 for g in gates.values() if isinstance(g, dict) and g.get("status") == "passed")
        print("  %-28s status=%-12s tasks=%s gates=%d/%d" % (fid, f.get("status"), f.get("tasks"), passed, len(gates)))

pr = load("spec/permissions/registry.json")
print("permission registry total:", pr.get("total"), "featureRecords:", len(pr.get("featureRecords", [])))
for rec in pr.get("featureRecords", []):
    if rec.get("feature_id") in TARGETS:
        print("  permrec:", rec.get("feature_id"), rec.get("status"), rec.get("permissions"), rec.get("modules"))

st = load("spec/tasks/status.json")
print("status.json keys:", list(st.keys())[:10] if isinstance(st, dict) else type(st))
tasks = st.get("tasks", st if isinstance(st, list) else [])
if isinstance(tasks, dict):
    items = [dict(v, id=k) for k, v in tasks.items()]
else:
    items = tasks
for t in items:
    tid = t.get("id") or t.get("taskId")
    if tid and (tid.startswith("PORTAL-CAROUSEL") or tid.startswith("APP-ADMIN") or tid.startswith("MENU-ADMIN") or tid.startswith("BASIC-SETTINGS")):
        print("  task:", tid, t.get("status"))

comp = load("spec/tasks/completed.json")
print("completed.json type:", type(comp).__name__, "len:", len(comp) if hasattr(comp, '__len__') else '')
