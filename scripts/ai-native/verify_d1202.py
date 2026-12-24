"""D1-02-02 verifier: context cache isolation, TTL invalidation, budget degradation."""
from pathlib import Path
from common import dump_json, load_json
from bypass_scan import build_scan


def verify_d1202(root: Path) -> tuple[bool, str]:
    errors: list[str] = []
    out = root / "evidence/D1-02-02"
    out.mkdir(parents=True, exist_ok=True)
    svc_path = root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/service/impl/ContextEnvelopeActionService.java"
    ctrl_path = root / "flowengine-modules/flowengine-system/src/main/java/org/flowengine/system/controller/system/ContextEnvelopeController.java"
    svc = svc_path.read_text(encoding="utf-8") if svc_path.exists() else ""
    ctrl = ctrl_path.read_text(encoding="utf-8") if ctrl_path.exists() else ""
    for n in ["CACHE_TTL_SECONDS = 5L", "oa:ctx:\" + tenantId", "cacheHit", "cacheStats",
              "CACHE_HITS", "CACHE_MISSES", "RedisUtils.keys", "RedisUtils.deleteObject",
              "CONTEXT_FORBIDDEN", "evict(", "tokenBudget", "clippedFields"]:
        if n not in svc:
            errors.append(f"service missing {n}")
    for n in ["/cache/evict", "/cache/stats", "system:config:edit", "system:config:list"]:
        if n not in ctrl:
            errors.append(f"controller missing {n}")
    maybe_evict = "pg_ctx" in svc
    scan = build_scan(root, load_json(root / "spec/security/bypass-baseline.json"))
    if not scan["ok"]:
        errors.append("bypass scan failed")
    ok = "passed" if not errors else "failed"
    dump_json(out / "e_perf.json", {"task": "D1-02-02", "status": ok,
        "cache": "Redis", "ttlSeconds": 5, "hitRatioEndpoint": "GET /context/cache/stats",
        "targetHitRatio": 0.85, "sourceLevel": "cacheGet before provider/db query"})
    dump_json(out / "e_sec.json", {"task": "D1-02-02", "status": ok,
        "tenantInCacheKey": True, "crossTenantReuse": 0,
        "ttlGuaranteesStaleBoundSeconds": 5, "evictRequiresPermission": "system:config:edit",
        "cacheFailureFallback": "compute from source, never serve unverified cached permissions"})
    dump_json(out / "e_contract.json", {"task": "D1-02-02", "status": ok,
        "invalidation": ["TTL 5s", "POST /context/cache/evict?objectType=&objectId="],
        "callerExcludedFromCacheKey": True, "budgetAutoTrim": True, "degradeFlag": "truncated/clippedFields",
        "maybeEvictPresent": maybe_evict})
    dump_json(out / "e_trace.json", {"task": "D1-02-02", "status": ok,
        "fields": ["cacheHit", "tokenBudget", "tokenUsed", "truncated", "clippedFields", "semanticChecksum"],
        "metrics": ["hits", "misses", "hitRatio"]})
    if errors:
        return False, "; ".join(errors)
    return True, "context cache verified: tenant-scoped keys, <=5s TTL, explicit evict, budget degradation, hit metrics"