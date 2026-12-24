"""One-shot generator for D0-02-01 org governance contracts (objects/actions/events/policies)."""
from __future__ import annotations

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SPEC = ROOT / "spec"


def write(path: Path, data: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def prop(name: str, typ: str = "string", required: bool = False, pii: bool = False,
         sensitive: bool = False, values: list[str] | None = None) -> dict:
    p: dict = {"name": name, "type": typ, "required": required, "pii": pii, "sensitive": sensitive}
    if values:
        p["values"] = values
    return p


ACTIONS = [
    # name, object, display, risk, permissions, events, agent_allowed
    ("org.tree.query", "Org", "查询组织树", "L1", ["system:dept:list"], [], True),
    ("org.dept.query", "Dept", "查询部门", "L1", ["system:dept:query", "system:dept:list"], [], True),
    ("org.dept.create", "Dept", "新增部门", "L2", ["system:dept:add"], ["DeptCreated"], True),
    ("org.dept.update", "Dept", "修改部门", "L2", ["system:dept:edit"], ["DeptUpdated"], True),
    ("org.dept.delete", "Dept", "删除部门", "L3", ["system:dept:remove"], ["DeptDeleted"], True),
    ("org.position.query", "Position", "查询岗位", "L1", ["system:post:query", "system:post:list"], [], True),
    ("org.position.create", "Position", "新增岗位", "L2", ["system:post:add"], ["PostCreated"], True),
    ("org.position.update", "Position", "修改岗位", "L2", ["system:post:edit"], ["PostUpdated"], True),
    ("org.position.delete", "Position", "删除岗位", "L3", ["system:post:remove"], ["PostDeleted"], True),
    ("org.user.query", "User", "查询用户", "L1", ["system:user:query", "system:user:list"], [], True),
    ("org.user.create", "User", "新增用户", "L2", ["system:user:add"], ["UserCreated"], True),
    ("org.user.update", "User", "修改用户", "L2", ["system:user:edit"], ["UserUpdated"], True),
    ("org.user.delete", "User", "删除用户", "L3", ["system:user:remove"], ["UserDeleted"], True),
    ("org.user.status", "User", "启停用户", "L2", ["system:user:edit"], ["UserStatusChanged"], True),
    ("org.user.reset-password", "User", "重置用户密码", "L2", ["system:user:resetPwd"], ["UserPasswordReset"], True),
    ("org.user.role.query", "User", "查询用户授权角色", "L1", ["system:user:query"], [], True),
    ("org.user.role.grant", "User", "用户授权角色", "L2", ["system:user:edit"], ["UserRolesGranted"], True),
    ("org.role.query", "Role", "查询角色", "L1", ["system:role:query", "system:role:list"], [], True),
    ("org.role.create", "Role", "新增角色", "L2", ["system:role:add"], ["RoleCreated"], True),
    ("org.role.update", "Role", "修改角色", "L2", ["system:role:edit"], ["RoleUpdated"], True),
    ("org.role.delete", "Role", "删除角色", "L3", ["system:role:remove"], ["RoleDeleted"], True),
    ("org.role.status", "Role", "启停角色", "L2", ["system:role:edit"], ["RoleStatusChanged"], True),
    ("org.role.data-scope", "Role", "配置角色数据权限", "L2", ["system:role:edit"], ["RoleDataScopeChanged"], True),
    ("org.role.auth-user.grant", "Role", "角色授权用户", "L2", ["system:role:edit"], ["RoleUsersGranted"], True),
    ("org.role.auth-user.revoke", "Role", "取消角色用户授权", "L2", ["system:role:edit"], ["RoleUsersRevoked"], True),
]

EVENT_AGG = {
    "DeptCreated": "Dept", "DeptUpdated": "Dept", "DeptDeleted": "Dept",
    "PostCreated": "Post", "PostUpdated": "Post", "PostDeleted": "Post",
    "UserCreated": "User", "UserUpdated": "User", "UserDeleted": "User",
    "UserStatusChanged": "User", "UserPasswordReset": "User", "UserRolesGranted": "User",
    "RoleCreated": "Role", "RoleUpdated": "Role", "RoleDeleted": "Role",
    "RoleStatusChanged": "Role", "RoleDataScopeChanged": "Role",
    "RoleUsersGranted": "Role", "RoleUsersRevoked": "Role",
}

EVENT_ID_FIELD = {
    "Dept": "deptId", "Post": "postId", "User": "userId", "Role": "roleId",
}

for action, obj, display, risk, perms, events, agent_allowed in ACTIONS:
    slug = action.replace(".", "-")
    inp = f"spec/schema/action/{slug}.input.json"
    outp = f"spec/schema/action/{slug}.output.json"
    write(ROOT / inp, {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "type": "object",
        "description": display + "入参",
        "properties": {
            "tenantId": {"type": "string"},
            "id": {"type": "long"},
        },
        "additionalProperties": True,
    })
    write(ROOT / outp, {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "type": "object",
        "properties": {"success": {"type": "boolean"}, "data": {"type": "object"}},
        "additionalProperties": True,
    })
    require_confirm = risk == "L3"
    write(SPEC / "actions" / f"{action}.json", {
        "action": action,
        "version": "1.0.0",
        "object_type": obj,
        "display_name": display,
        "risk": risk,
        "requires_confirmation": require_confirm,
        "requires_human_approval": False,
        "permissions": perms,
        "data_scope": "tenant",
        "input_schema": inp,
        "output_schema": outp,
        "idempotency": {"strategy": "request_key" if risk != "L1" else "none", "ttl_seconds": 300},
        "slo": {"p95_ms": 300 if risk == "L1" else 500, "p99_ms": 1000, "availability": "99.99%"},
        "events": events,
        "audit": {"required": True, "include_diff": risk != "L1", "pii_fields": []},
        "agent_allowed": agent_allowed,
    })
    write(SPEC / "policies" / f"{action}.json", {
        "policy": action,
        "version": "1.0.0",
        "effect": "allow",
        "subjects": ["role:super_admin", "role:admin", "role:org_admin"],
        "resources": [obj],
        "condition": f"subject.tenantId != '' && subject.permissions contains '{perms[0]}'",
        "require": ["tenant_context"],
        "deny_message": "缺少组织治理权限：" + perms[0],
        "audit": True,
    })

for event, agg in EVENT_AGG.items():
    schema_rel = f"spec/schema/event/{event.lower()}.json"
    write(ROOT / schema_rel, {
        "$schema": "https://json-schema.org/draft/2020-12/schema",
        "title": event,
        "type": "object",
        "required": ["eventId", "event", "occurredAt", "tenantId", "aggregateId", "correlationId"],
        "properties": {
            "eventId": {"type": "string", "format": "uuid"},
            "event": {"const": event},
            "occurredAt": {"type": "string", "format": "date-time"},
            "tenantId": {"type": "string"},
            "aggregateId": {"type": "string"},
            "operatorId": {"type": "long"},
            "operatorTenantId": {"type": "string"},
            "correlationId": {"type": "string", "format": "uuid"},
        },
        "additionalProperties": True,
    })
    write(SPEC / "events" / f"{event}.json", {
        "event": event,
        "version": "1.0.0",
        "producer": "flowengine-server",
        "aggregate": agg,
        "aggregate_id_field": EVENT_ID_FIELD[agg],
        "tenant_field": "tenantId",
        "partition_key": agg.lower() + ":{aggregateId}",
        "schema": schema_rel,
        "delivery": "at-least-once",
        "ordering": "per-aggregate",
        "consumers": ["audit", "search-index", "notification"],
        "retention_days": 365,
    })

DEPTS_ACTIONS = [a for a in ACTIONS if a[0].startswith("org.dept.")]
OBJ_SPEC = {
    "Org": {
        "display_name": "组织", "module": "flowengine-system", "tenant_scoped": True,
        "sensitive_level": "INTERNAL",
        "properties": [prop("id", "long", True), prop("tenantId", "string", True),
                       prop("name", "string", True), prop("parentId", "long")],
        "states": ["ACTIVE"], "transitions": [],
    },
    "Dept": {
        "display_name": "部门", "module": "flowengine-system", "table": "sys_dept",
        "tenant_scoped": True, "sensitive_level": "INTERNAL",
        "properties": [prop("deptId", "long", True), prop("parentId", "long", True),
                       prop("deptName", "string", True), prop("deptCode", "string"),
                       prop("status", "enum", False, values=["0", "1"]),
                       prop("phone", "string", False, pii=True), prop("email", "string", False, pii=True)],
        "states": ["0", "1"],
    },
    "Position": {
        "display_name": "岗位", "module": "flowengine-system", "table": "sys_post",
        "tenant_scoped": True, "sensitive_level": "INTERNAL",
        "properties": [prop("postId", "long", True), prop("postName", "string", True),
                       prop("postCode", "string", True), prop("deptId", "long"),
                       prop("status", "enum", False, values=["0", "1"])],
        "states": ["0", "1"],
    },
    "User": {
        "display_name": "用户", "module": "flowengine-system", "table": "sys_user",
        "tenant_scoped": True, "sensitive_level": "CONFIDENTIAL",
        "properties": [prop("userId", "long", True), prop("userName", "string", True),
                       prop("nickName", "string", True), prop("deptId", "long"),
                       prop("phonenumber", "string", False, pii=True), prop("email", "string", False, pii=True),
                       prop("status", "enum", False, values=["0", "1"])],
        "states": ["0", "1"],
    },
    "Role": {
        "display_name": "角色", "module": "flowengine-system", "table": "sys_role",
        "tenant_scoped": True, "sensitive_level": "CONFIDENTIAL",
        "properties": [prop("roleId", "long", True), prop("roleName", "string", True),
                       prop("roleKey", "string", True), prop("dataScope", "enum"),
                       prop("status", "enum", False, values=["0", "1"])],
        "states": ["0", "1"],
    },
}

for obj, meta in OBJ_SPEC.items():
    actions = [a[0] for a in ACTIONS if a[1] == obj]
    events = []
    for a in ACTIONS:
        if a[1] == obj:
            events.extend(a[5])
    if obj == "Org":
        actions = ["org.tree.query"]
        events = []
    transitions = []
    if obj in ("Dept", "Position", "User", "Role"):
        status_action = {
            "Dept": "org.dept.update", "Position": "org.position.update",
            "User": "org.user.status", "Role": "org.role.status",
        }[obj]
        transitions = [
            {"from": "0", "to": "1", "action": status_action},
            {"from": "1", "to": "0", "action": status_action},
        ]
    doc = {
        "object_type": obj,
        "version": "1.0.0",
        "display_name": meta["display_name"],
        "module": meta["module"],
        "primary_key": "deptId" if obj == "Dept" else "postId" if obj == "Position" else "userId" if obj == "User" else "roleId" if obj == "Role" else "id",
        "tenant_scoped": True,
        "sensitive_level": meta["sensitive_level"],
        "properties": meta["properties"],
        "states": meta["states"],
        "transitions": transitions,
        "actions": actions,
        "events": sorted(set(events)),
        "context_providers": ["org.context.tenant-tree"],
        "relations": [],
        "owner": "org-platform-team",
    }
    if meta.get("table"):
        doc["table"] = meta["table"]
    if obj == "Dept":
        doc["relations"] = [{"name": "parent", "target": "Dept", "cardinality": "one-to-many"}]
    if obj == "Position":
        doc["relations"] = [{"name": "dept", "target": "Dept", "cardinality": "many-to-one"}]
    if obj == "User":
        doc["relations"] = [{"name": "dept", "target": "Dept", "cardinality": "many-to-one"},
                            {"name": "roles", "target": "Role", "cardinality": "many-to-many"}]
    if obj == "Role":
        doc["relations"] = [{"name": "users", "target": "User", "cardinality": "many-to-many"}]
    write(SPEC / "ontology" / f"{obj}.json", doc)

# Feature registry entry
registry_path = SPEC / "features" / "registry.json"
registry = json.loads(registry_path.read_text(encoding="utf-8"))
entry = {
    "feature_id": "ORG-GOVERNANCE",
    "domain": "D0",
    "name": "组织/部门/岗位/用户/角色对象化治理",
    "priority": "P0",
    "classic_hci": {
        "menu": "system:dept,system:post,system:user,system:role",
        "route": "/system/dept,/system/post,/system/user,/system/role",
        "component": "src/views/system/dept/index.vue",
        "permissions": ["system:dept:list", "system:post:list", "system:user:list", "system:role:list"],
        "apis": ["GET/POST/PUT/DELETE /system/dept", "GET/POST/PUT/DELETE /system/post",
                 "GET/POST/PUT/DELETE /system/user", "GET/POST/PUT/DELETE /system/role"],
    },
    "ai_native": {
        "intents": ["查询组织树", "新增部门", "新增岗位", "新增用户", "授权用户角色", "查询角色权限"],
        "entry": ["intent", "page-copilot", "agent"],
        "ui_schema": "spec/ui/platform-tenant-governance.json",
    },
    "object_types": ["Org", "Dept", "Position", "User", "Role"],
    "actions": [a[0] for a in ACTIONS],
    "events": sorted(EVENT_AGG.keys()),
    "policies": [a[0] for a in ACTIONS],
    "tasks": ["D0-02-01"],
    "parity_cases": ["ui-parity/platform/tenant-governance.yaml"],
    "owner": "org-platform-team",
    "status": "in_progress",
}
if not any(r.get("feature_id") == "ORG-GOVERNANCE" for r in registry):
    registry.append(entry)
else:
    registry = [entry if r.get("feature_id") == "ORG-GOVERNANCE" else r for r in registry]
write(registry_path, registry)
print(f"generated {len(ACTIONS)} actions, {len(EVENT_AGG)} events, {len(OBJ_SPEC)} objects")