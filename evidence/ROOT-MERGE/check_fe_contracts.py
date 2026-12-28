# -*- coding: utf-8 -*-
"""主控交叉校验：前端 9 个模块 AI 原生配置 <-> 后端 spec/actions 契约一致性。

共享 FeatureRecord（如 ORG-GOVERNANCE 覆盖 user/dept/post/role 四个经典页面）的
classic_hci / ui fallback 只记录一个代表页面，因此对共享功能跳过逐模块 classicRoute 比对，
改为要求 uiSchemaId 一致、classicComponent 真实存在、action 在 spec/actions 与白名单内。
"""
import io, json, os, re, sys

FE_ROOT = r"D:\dev\ddsoft-oa-web"
FE_MOD_DIR = os.path.join(FE_ROOT, "src", "views", "_business", "ai-native-shell", "modules")
BE_ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
BE_SPEC = os.path.join(BE_ROOT, "spec")

MODULES = ["appAdmin", "systemUser", "systemDept", "systemTenant", "systemPost",
           "menuAdmin", "role", "portalCarousel", "basicSettings"]
SHARED_FEATURES = {"ORG-GOVERNANCE"}
# 内置 /svc/* 别名路由（builtin.ts）加载同一经典组件，必须能在 AI 入口路由匹配中命中
EXPECTED_ALIASES = {
    "appAdmin": "/svc/app-admin",
    "systemUser": "/svc/user",
    "systemDept": "/svc/dept",
    "systemPost": "/svc/post",
    "menuAdmin": "/svc/menu",
    "role": "/svc/role",
}
RISK_MAP = {"L0": 0, "L1": 1, "L2": 2, "L3": 3, "L4": 4}


def parse_intents(src):
    out = []
    for m in re.finditer(r"\{\s*\n\s*id:\s*'([^']+)'", src):
        start = m.start()
        depth = 0
        end = None
        for i in range(start, len(src)):
            if src[i] == '{':
                depth += 1
            elif src[i] == '}':
                depth -= 1
                if depth == 0:
                    end = i + 1
                    break
        block = src[start:end]
        action = re.search(r"action:\s*'([^']+)'", block)
        risk = re.search(r"riskLevel:\s*(\d)", block)
        handoff = "handoffOnly: true" in block
        inputs = []
        im = re.search(r"inputs:\s*\[(.*?)\]\s*[,}]", block, re.S)
        if im:
            for nm in re.finditer(r"name:\s*'([^']+)'", im.group(1)):
                inputs.append(nm.group(1))
            opt_count = len(re.findall(r"value:\s*'", im.group(1)))
        else:
            opt_count = 0
        out.append({"id": m.group(1), "action": action.group(1) if action else None,
                    "riskLevel": int(risk.group(1)) if risk else None,
                    "handoffOnly": handoff, "inputs": inputs, "optCount": opt_count})
    return out


def src_block_of(src, intent_id):
    """返回 `id: '<intent_id>'` 对应 intent 对象的源码片段（花括号配对）。"""
    m = re.search(r"\{\s*\n\s*id:\s*'" + re.escape(intent_id) + r"'", src)
    if not m:
        return ""
    start = m.start()
    depth = 0
    for i in range(start, len(src)):
        if src[i] == "{":
            depth += 1
        elif src[i] == "}":
            depth -= 1
            if depth == 0:
                return src[start:i + 1]
    return ""


def main():
    actions = {}
    for fn in os.listdir(os.path.join(BE_SPEC, "actions")):
        if fn.endswith(".json"):
            d = json.load(io.open(os.path.join(BE_SPEC, "actions", fn), encoding="utf-8"))
            actions[d["action"]] = d
    registry = json.load(io.open(os.path.join(BE_SPEC, "features", "registry.json"), encoding="utf-8"))
    features = {f["feature_id"]: f for f in registry}
    whitelist_src = io.open(os.path.join(FE_ROOT, "src", "views", "_business", "ai-native-shell", "contract.ts"), encoding="utf-8").read()
    whitelist = set(re.findall(r"'([a-z][a-z0-9_-]*(?:\.[a-z0-9_-]+)+)'", whitelist_src))

    problems, warns = [], []
    summary = []
    for mod in MODULES:
        src = io.open(os.path.join(FE_MOD_DIR, mod + ".ts"), encoding="utf-8").read()
        feature_id = re.search(r"featureId:\s*'([^']+)'", src).group(1)
        ui_schema_id = re.search(r"uiSchemaId:\s*'([^']+)'", src).group(1)
        classic_route = re.search(r"classicRoute:\s*'([^']+)'", src).group(1)
        classic_component = re.search(r"classicComponent:\s*'([^']+)'", src).group(1)
        pm = re.search(r"routePrefixes:\s*\[(.*?)\]", src, re.S)
        prefixes = re.findall(r"'([^']+)'", pm.group(1)) if pm else []
        intents = parse_intents(src)
        summary.append((mod, feature_id, len(intents), prefixes))

        if not os.path.exists(os.path.join(FE_ROOT, classic_component)):
            problems.append(f"{mod}: classicComponent not exists {classic_component}")
        feat = features.get(feature_id)
        if not feat:
            problems.append(f"{mod}: feature {feature_id} not in registry")
        elif feature_id not in SHARED_FEATURES:
            if classic_route != (feat.get("classic_hci") or {}).get("route"):
                problems.append(f"{mod}: classicRoute {classic_route} != registry {feat.get('classic_hci', {}).get('route')}")
            if classic_component != (feat.get("classic_hci") or {}).get("component"):
                problems.append(f"{mod}: classicComponent {classic_component} != registry")
        # ui schema
        ui_doc = None
        for uf in os.listdir(os.path.join(BE_SPEC, "ui")):
            if uf.endswith(".json"):
                d = json.load(io.open(os.path.join(BE_SPEC, "ui", uf), encoding="utf-8"))
                if d.get("featureId") == feature_id:
                    ui_doc = d
                    break
        if not ui_doc:
            problems.append(f"{mod}: no ui schema for feature {feature_id}")
        else:
            if ui_doc.get("uiSchemaId") != ui_schema_id:
                problems.append(f"{mod}: uiSchemaId {ui_schema_id} != spec {ui_doc.get('uiSchemaId')}")
            if feature_id not in SHARED_FEATURES:
                fb = ui_doc.get("fallback") or {}
                if fb.get("classicRoute") != classic_route:
                    problems.append(f"{mod}: classicRoute {classic_route} != ui fallback {fb.get('classicRoute')}")
                if fb.get("component") != classic_component:
                    problems.append(f"{mod}: classicComponent {classic_component} != ui fallback {fb.get('component')}")
        if classic_route not in prefixes:
            problems.append(f"{mod}: classicRoute {classic_route} not in routePrefixes {prefixes}")
        alias = EXPECTED_ALIASES.get(mod)
        if alias and alias not in prefixes:
            problems.append(f"{mod}: svc alias {alias} not in routePrefixes {prefixes}")

        for it in intents:
            a = it["action"]
            if not a:
                problems.append(f"{mod}:{it['id']}: no action")
                continue
            if a not in whitelist:
                problems.append(f"{mod}:{a}: not in ACTION_WHITELIST")
            m = actions.get(a)
            if not m:
                problems.append(f"{mod}:{a}: spec action missing")
                continue
            if feat and a not in (feat.get("actions") or []):
                msg = f"{mod}:{a}: not in feature {feature_id} actions"
                (warns if a in actions else problems).append(msg)
            expected = RISK_MAP.get(str(m.get("risk")), -1)
            if it["riskLevel"] != expected:
                problems.append(f"{mod}:{a}: frontend riskLevel {it['riskLevel']} != spec risk {m.get('risk')}({expected})")
            cap = str(m.get("capability_type") or "")
            # 20261228 口径：后端 agent_allowed=false（L3/L4，如 L4 删除需双人复核）必须 handoffOnly；
            # agent_allowed=true 的 COMMAND（L1/L2）必须可在抽屉发起并走 Action Gateway 确认闭环。
            if cap == "COMMAND" and m.get("agent_allowed") is False and not it["handoffOnly"]:
                problems.append(f"{mod}:{a}: agent_allowed=false COMMAND must be handoffOnly (got online submit)")
            if cap == "COMMAND" and m.get("agent_allowed") is True and it["handoffOnly"]:
                problems.append(f"{mod}:{a}: agent_allowed=true COMMAND must be executable (got handoffOnly)")
            if cap == "COMMAND" and it["handoffOnly"] and not re.search(r"handoffReason:\s*'[^']+'", src_block_of(src, it["id"])):
                problems.append(f"{mod}:{a}: handoffOnly COMMAND must carry handoffReason")
            if cap == "QUERY" and it["handoffOnly"]:
                problems.append(f"{mod}:{a}: QUERY intent should not be handoffOnly")
            if not it["handoffOnly"]:
                schema_path = m.get("input_schema")
                if schema_path and os.path.exists(os.path.join(BE_ROOT, schema_path)):
                    sc = json.load(io.open(os.path.join(BE_ROOT, schema_path), encoding="utf-8"))
                    props = set((sc.get("properties") or {}).keys())
                    req = set(sc.get("required") or [])
                    for nm in it["inputs"]:
                        if nm not in props:
                            problems.append(f"{mod}:{a}: frontend input '{nm}' not in input_schema properties {sorted(props)}")
                    for nm in req:
                        if nm not in it["inputs"]:
                            problems.append(f"{mod}:{a}: required input '{nm}' missing in frontend inputs {it['inputs']}")
                    for pname, pdef in (sc.get("properties") or {}).items():
                        if isinstance(pdef, dict) and isinstance(pdef.get("enum"), list):
                            # 前端枚举下拉选项数必须与后端 enum 数一致（防止漏项/多项）
                            im = re.search(r"name:\s*'" + re.escape(pname) + r"'", src)
                            if im:
                                seg = src[im.start():im.start() + 2500]
                                opt_vals = re.findall(r"value:\s*'([^']+)'", seg)
                                if opt_vals and set(opt_vals) != set(pdef["enum"]):
                                    problems.append(f"{mod}:{a}: input '{pname}' options != backend enum ({len(opt_vals)} vs {len(pdef['enum'])})")
                else:
                    problems.append(f"{mod}:{a}: input_schema missing {schema_path}")
    for row in summary:
        print("MODULE %-16s feature=%-26s intents=%-2d prefixes=%s" % row)
    print("--- problems: %d ---" % len(problems))
    for p in problems:
        print("  -", p)
    print("--- warnings: %d ---" % len(warns))
    for w in warns:
        print("  ~", w)
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
