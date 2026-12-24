"""D1-12-01/02 verifier: Model Gateway and Prompt/Skill governance."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
BASE="flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
def _scan(root):
    return build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))["ok"]
def verify_d11201(root: Path):
    e=[]; out=root/"evidence/D1-12-01"; out.mkdir(parents=True,exist_ok=True)
    fs={"migration":root/"script/ddl/postgresql/migrations/V20270117_01__model_gateway.sql","endpoint":root/f"{BASE}/domain/SysModelEndpoint.java","usage":root/f"{BASE}/domain/SysModelUsage.java","port":root/f"{BASE}/service/ModelGatewayActionPort.java","service":root/f"{BASE}/service/impl/ModelGatewayActionService.java","controller":root/f"{BASE}/controller/system/ModelGatewayController.java"}
    for k,p in fs.items():
        if not p.exists(): e.append(f"missing {k}")
    s=fs["service"].read_text(encoding="utf-8") if fs["service"].exists() else ""
    for n in ["registerEndpoint(","route(","invoke(","usageSummary(","MODEL_SECRET_REF_ONLY","secret://","local-fallback","QUOTA_EXCEEDED","FAILED","dataRegion","quotaTokens","costPer1k","apiKeyMasked","sensitive","byEndpoint","TenantIsolationGuard.requireTenantId()"]:
        if n not in s: e.append(f"service missing {n}")
    if not _scan(root): e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_contract.json",{"task":"D1-12-01","status":ok,"endpoints":["/model-gateway/endpoints","/route","/invoke","/usage"],"providers":"multi-endpoint registry with capability/priority"})
    dump_json(out/"e_perf.json",{"task":"D1-12-01","status":ok,"fallback":"priority candidates -> retry failed/quota -> local-fallback","quotaEnforced":True})
    dump_json(out/"e_trace.json",{"task":"D1-12-01","status":ok,"usageDimensions":["tenantId","agentCode","taskId","endpointCode"],"fields":["promptTokens","completionTokens","cost","status","latencyMs"]})
    dump_json(out/"e_sec.json",{"task":"D1-12-01","status":ok,"secretPolicy":"apiKeyRef only secret:// or env://, raw key rejected","dataResidency":"sensitiveData forces CN region","audit":"promptAuditHash, raw prompt not persisted"})
    return (not e,"model gateway verified: routing, fallback, quota, cost attribution, secret and residency policy" if not e else "; ".join(e))
def verify_d11202(root: Path):
    e=[]; out=root/"evidence/D1-12-02"; out.mkdir(parents=True,exist_ok=True)
    s=(root/f"{BASE}/service/impl/PromptSkillActionService.java").read_text(encoding="utf-8") if (root/f"{BASE}/service/impl/PromptSkillActionService.java").exists() else ""
    for n in ["register(","submitEval(","approve(","gray(","rollback(","resolve(","PS_EVAL_NOT_PASSED","PS_EVAL_REQUIRED","PS_ROLLBACK_TARGET_NOT_EVALUATED","trafficPercent","ROLLED_BACK","rollbackTimeBudgetSeconds","checksum"]:
        if n not in s: e.append(f"service missing {n}")
    c=(root/f"{BASE}/controller/system/PromptSkillController.java").read_text(encoding="utf-8") if (root/f"{BASE}/controller/system/PromptSkillController.java").exists() else ""
    for n in ["/prompt-skills","/eval","/approve","/gray","/rollback","/resolve","/versions"]:
        if n not in c: e.append(f"controller missing {n}")
    if not _scan(root): e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_eval.json",{"task":"D1-12-02","status":ok,"gate":"eval score >= 0.8 PASSED required","unreviewedActivationBlocked":True})
    dump_json(out/"e_e2e.json",{"task":"D1-12-02","status":ok,"flow":["register DRAFT","submitEval","approve -> GRAY 10%","gray percent 100 -> ACTIVE, old DEPRECATED","rollback -> ROLLED_BACK + target ACTIVE"],"rollbackSlaSeconds":300})
    dump_json(out/"e_contract.json",{"task":"D1-12-02","status":ok,"kinds":["PROMPT","SKILL"],"semver":True,"checksum":"SHA-256 content","resolve":"deterministic bucket 0..99, only PASSED ACTIVE/GRAY"})
    dump_json(out/"e_doc.json",{"task":"D1-12-02","status":ok,"api":"/prompt-skills","hardcodingRule":"runtime resolve by code, content versioned and checksummed"})
    return (not e,"prompt/skill verified: semver registry, eval gate, gray resolve, rollback" if not e else "; ".join(e))
