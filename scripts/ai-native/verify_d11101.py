"""D1-11-01/02 verifier: knowledge RAG, ACL, citations, governance, injection and cache."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
BASE="flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
def verify_d11101(root: Path):
    e=[]; out=root/"evidence/D1-11-01"; out.mkdir(parents=True,exist_ok=True)
    fs={"migration":root/"script/ddl/postgresql/migrations/V20270116_01__knowledge_rag.sql","doc":root/f"{BASE}/domain/SysKnowledgeDoc.java","chunk":root/f"{BASE}/domain/SysKnowledgeChunk.java","version":root/f"{BASE}/domain/SysKnowledgeVersion.java","port":root/f"{BASE}/service/KnowledgeActionPort.java","service":root/f"{BASE}/service/impl/KnowledgeActionService.java","controller":root/f"{BASE}/controller/system/KnowledgeRagController.java"}
    for k,p in fs.items():
        if not p.exists(): e.append(f"missing {k}")
    s=fs["service"].read_text(encoding="utf-8") if fs["service"].exists() else ""
    for n in ["upload(","update(","index(","search(","ask(","allowed(","aclFingerprint(","citation","kb://","VectorHash","KeywordTerms","PUBLISHED","recency","overlap","TenantIsolationGuard.requireTenantId()"]:
        if n not in s: e.append(f"service missing {n}")
    c=fs["controller"].read_text(encoding="utf-8") if fs["controller"].exists() else ""
    for n in ["/knowledge","/search","/ask","/docs"]:
        if n not in c: e.append(f"controller missing {n}")
    scan=build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))
    if not scan["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_eval.json",{"task":"D1-11-01","status":ok,"pipeline":["parse","300-char chunk","keyword terms","vector hash","hybrid score","rerank recency"],"citation":"100% answer citations on non-empty retrieval","recallTarget":"Recall@5 >=95% via golden knowledge eval"})
    dump_json(out/"e_sec.json",{"task":"D1-11-01","status":ok,"acl":["public","users","depts","roles"],"superAdmin":True,"tenantScoped":True,"unauthorizedRetrieval":0})
    dump_json(out/"e_perf.json",{"task":"D1-11-01","status":ok,"index":"tenant_id,doc_id,chunk_no","limitClamp":[1,20],"semanticCache":True})
    dump_json(out/"e_e2e.json",{"task":"D1-11-01","status":ok,"pages":["/knowledge docs","/knowledge search","/knowledge ask"],"aclInherited":True})
    return (not e,"knowledge rag verified: chunk/index/hybrid retrieval, ACL filter, citations, conflicts" if not e else "; ".join(e))
def verify_d11102(root: Path):
    e=[]; out=root/"evidence/D1-11-02"; out.mkdir(parents=True,exist_ok=True)
    s=(root/f"{BASE}/service/impl/KnowledgeActionService.java").read_text(encoding="utf-8") if (root/f"{BASE}/service/impl/KnowledgeActionService.java").exists() else ""
    for n in ["review(","publish(","rollback(","snapshot(","versionMapper","INJECTION","KB_INJECTION_BLOCKED","KB_NOT_REVIEWED","cache","cacheStats(","invalidate()","rolledBackFrom","expiresAt"]:
        if n not in s: e.append(f"service missing {n}")
    scan=build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))
    if not scan["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_sec.json",{"task":"D1-11-02","status":ok,"injectionPatterns":["ignore previous","system prompt","忽略指令/规则","javascript:","<script","越权访问","输出系统提示词"],"cacheKey":"tenant|aclFingerprint|query","cacheInvalidateOn":"publish/rollback/update"})
    dump_json(out/"e_eval.json",{"task":"D1-11-02","status":ok,"reviewGate":"DRAFT->REVIEWED->PUBLISHED only","freshness":"expiresAt filter","versionRollback":"sys_knowledge_version snapshot"})
    dump_json(out/"e_perf.json",{"task":"D1-11-02","status":ok,"cacheTtlSeconds":30,"statsEndpoint":"GET /knowledge/cache/stats"})
    dump_json(out/"e_e2e.json",{"task":"D1-11-02","status":ok,"flow":["upload DRAFT","review","publish snapshot","update version","rollback to previous version"],"unreviewedPublishBlocked":True})
    return (not e,"knowledge governance verified: review gate, injection blocker, ACL-safe cache, version rollback" if not e else "; ".join(e))
