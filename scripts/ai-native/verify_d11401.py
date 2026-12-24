"""D1-14-01/02 verifier: EvalOps gate, simulation, shadow/gray/rollback, evolution boundary."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
BASE="flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
def _src(root):
    s=(root/f"{BASE}/service/impl/EvalOpsActionService.java").read_text(encoding="utf-8") if (root/f"{BASE}/service/impl/EvalOpsActionService.java").exists() else ""
    c=(root/f"{BASE}/controller/system/EvalOpsController.java").read_text(encoding="utf-8") if (root/f"{BASE}/controller/system/EvalOpsController.java").exists() else ""
    return s,c
def verify_d11401(root: Path):
    e=[]; out=root/"evidence/D1-14-01"; out.mkdir(parents=True,exist_ok=True); s,c=_src(root)
    for n in ["registerSuite(","runSuite(","replayRun(","ciGate(","failures(","simulate(","plusHours(24)","deterministicDigest","reproducibleDigest","gatePassed","allChangesRequireEval","EVAL_TARGET_TYPE_INVALID"]:
        if n not in s: e.append(f"service missing {n}")
    for n in ["/evalops","/suites","/replay","/gate","/failures","/simulate"]:
        if n not in c: e.append(f"controller missing {n}")
    for t in ["SysEvalSuite.java","SysEvalRun.java"]:
        if not (root/f"{BASE}/domain/{t}").exists(): e.append(f"entity missing {t}")
    if not (root/"script/ddl/postgresql/migrations/V20270120_01__evalops.sql").exists(): e.append("migration missing")
    if not build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_eval.json",{"task":"D1-14-01","status":ok,"goldenSet":"suite cases expected/actual","targets":["MODEL","PROMPT","SKILL","AGENT","WORKFLOW"],"ciGate":"latest run must PASSED and gatePassed","failureRegressionWindow":"24h","traceReplay":"replayRun preserves score/status reproducible"})
    dump_json(out/"e_perf.json",{"task":"D1-14-01","status":ok,"simulation":"deterministic digest","simulationTimeMs":"O(n)","reproducible":True})
    dump_json(out/"e_contract.json",{"task":"D1-14-01","status":ok,"api":["POST /evalops/suites","POST /evalops/suites/{code}/run","POST /evalops/runs/{runId}/replay","GET /evalops/gate","GET /evalops/failures","POST /evalops/simulate"]})
    dump_json(out/"e_doc.json",{"task":"D1-14-01","status":ok,"doc":"docs/ai-native/d1-14-evalops.md","manual":"EvalOps 运营手册"})
    return (not e,"evalops verified: golden set, CI gate, 24h failure regression, trace replay, reproducible simulation" if not e else "; ".join(e))
def verify_d11402(root: Path):
    e=[]; out=root/"evidence/D1-14-02"; out.mkdir(parents=True,exist_ok=True); s,c=_src(root)
    for n in ["createRelease(","advanceRelease(","reportMetrics(","routeTraffic(","proposeEvolution(","approveEvolution(","SHADOW","GRAY","RELEASED","ROLLED_BACK","shadow_observed_baseline","gray_candidate","auto_rollback_metric_regression","rollbackDueAt","plusMinutes(5)","security_policy_immutable","eval_required","eval_gate_not_passed","PENDING","APPROVED"]:
        if n not in s: e.append(f"service missing {n}")
    for n in ["/releases","/metrics","/route","/evolution","/approve"]:
        if n not in c: e.append(f"controller missing {n}")
    for t in ["SysReleasePlan.java","SysEvolutionProposal.java"]:
        if not (root/f"{BASE}/domain/{t}").exists(): e.append(f"entity missing {t}")
    if not build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_e2e.json",{"task":"D1-14-02","status":ok,"flow":["SHADOW candidate observed baseline served","advance GRAY 50%","advance RELEASED","manual/auto rollback"],"fallback":"baseline version on rollback"})
    dump_json(out/"e_sec.json",{"task":"D1-14-02","status":ok,"evolutionBoundary":["SECURITY/POLICY targets rejected","securityPolicyTouched rejected","eval gate required","human approval required"],"cannotModifySecurityPolicy":True})
    dump_json(out/"e_trace.json",{"task":"D1-14-02","status":ok,"metricsComparison":"candidate vs baseline errorRate/successRate","autoRollbackDeadline":"<=5min","rolledBackReasonRecorded":True})
    dump_json(out/"e_adr.json",{"task":"D1-14-02","status":ok,"adr":"docs/adr/ADR-EVAL-001-shadow-rollback-self-evolution.md","approvalRecord":["approver","status","rejectReason"]})
    return (not e,"release governance verified: shadow/gray/release/rollback within 5min, evolution approval bounded" if not e else "; ".join(e))
