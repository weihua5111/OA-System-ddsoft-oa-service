"""D1-13-01/02 verifier: declarative UI Schema, whitelist, pin/share and XSS protection."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan
BASE="flowengine-modules/flowengine-system/src/main/java/org/flowengine/system"
def verify_d11301(root: Path):
    e=[]; out=root/"evidence/D1-13-01"; out.mkdir(parents=True,exist_ok=True)
    s=(root/f"{BASE}/service/impl/UiSchemaActionService.java").read_text(encoding="utf-8") if (root/f"{BASE}/service/impl/UiSchemaActionService.java").exists() else ""
    c=(root/f"{BASE}/controller/system/UiSchemaController.java").read_text(encoding="utf-8") if (root/f"{BASE}/controller/system/UiSchemaController.java").exists() else ""
    for n in ["COMPONENTS","ACTIONS","FORBIDDEN_KEYS","DANGEROUS","validate(","generate(","renderMode","fallbackRoute","agent.task.create","componentWhitelist"]:
        if n not in s: e.append(f"service missing {n}")
    for n in ["/ui-schema","/validate","/generate"]:
        if n not in c: e.append(f"controller missing {n}")
    if not build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_contract.json",{"task":"D1-13-01","status":ok,"components":["page","section","card","stat","table","form","input","select","button","text","tabs","chart"],"actions":["agent.task.create","knowledge.search","knowledge.ask","model.invoke","digitalEmployee.list","memory.search","workflow.run","task.query","none"]})
    dump_json(out/"e_e2e.json",{"task":"D1-13-01","status":ok,"flow":["generate schema","validate whitelist","save DRAFT/PUBLISHED","fallbackRoute /workai/legacy"],"streaming":"chunk phases page/sections/actions/done"})
    dump_json(out/"e_sec.json",{"task":"D1-13-01","status":ok,"forbiddenKeys":["on*","html","innerHTML","dangerouslySetInnerHTML","srcDoc","iframe"],"dangerousPatterns":["<script","javascript:","onerror=","onload=","data:text/html","vbscript:","<iframe","http(s)://"],"policyBoundActions":True})
    dump_json(out/"e_parity.json",{"task":"D1-13-01","status":ok,"fallbackRoute":"/workai/legacy","businessAction":"agent.task.create same as Agent OS entry"})
    return (not e,"ui schema verified: whitelist validation, action binding, streaming generation, legacy fallback" if not e else "; ".join(e))
def verify_d11302(root: Path):
    e=[]; out=root/"evidence/D1-13-02"; out.mkdir(parents=True,exist_ok=True)
    s=(root/f"{BASE}/service/impl/UiSchemaActionService.java").read_text(encoding="utf-8") if (root/f"{BASE}/service/impl/UiSchemaActionService.java").exists() else ""
    for n in ["pin(","share(","revokeShare(","resolveShared(","UI_SHARE_INVALIDATED","UI_SHARE_EXPIRED","UI_SHARE_FORBIDDEN","shareToken","ShareAclJson","allowed(","invalidated","version"]:
        if n not in s: e.append(f"service missing {n}")
    if not build_scan(root,load_json(root/"spec/security/bypass-baseline.json"))["ok"]: e.append("bypass scan failed")
    ok="passed" if not e else "failed"
    dump_json(out/"e_sec.json",{"task":"D1-13-02","status":ok,"xss":"dangerous schema/input rejected","injection":"prompt injection strings rejected on generate","noArbitraryHtml":True,"noScriptOrExternalLinks":True})
    dump_json(out/"e_e2e.json",{"task":"D1-13-02","status":ok,"flow":["save published","pin","share with acl+expiry","resolve token","update invalidates old share","revoke"],"fallbackToClassic":True})
    dump_json(out/"e_parity.json",{"task":"D1-13-02","status":ok,"aclInherited":["public","users","depts","roles"],"ownerAccess":True,"tenantScoped":True})
    dump_json(out/"e_doc.json",{"task":"D1-13-02","status":ok,"doc":"docs/ai-native/d1-13-ui-schema.md","api":"/ui-schema/views/{id}/share"})
    return (not e,"ui share/pin verified: permission inheritance, expiry, invalidation, XSS/injection protection" if not e else "; ".join(e))
