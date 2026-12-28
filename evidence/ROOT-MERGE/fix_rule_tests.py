# -*- coding: utf-8 -*-
"""主控修正：把 org/appadmin/menu 新增规则的 consequences/tests 对齐 rule_tests_runner 支持原语。

只改这些规则文件的 consequences 与 tests，其余字段原样保留；UTF-8 LF 2-space 落盘。
"""
import io, json, os

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
RULES_DIR = os.path.join(ROOT, "spec", "ontology", "rules")

UPDATES = {
    "appadmin-classify-delete-children-guard": {
        "consequences": [{"require_value": ["classify.childrenCount", 0]}],
        "tests": [
            {"given": {"classify": {"id": 1, "childrenCount": 1}}, "expect": {"allowed": False}},
            {"given": {"classify": {"id": 2, "childrenCount": 0}}, "expect": {"allowed": True}},
        ],
    },
    "appadmin-delete-requires-human-approval": {
        "consequences": [
            {"require_permission": "sys:app:remove"},
            {"require_value": ["subject.agent", False]},
            {"require": ["subject.humanApproved"]},
        ],
        "tests": [
            {"given": {"action": "app.delete", "subject": {"agent": True, "humanApproved": True, "permissions": ["sys:app:remove"]}}, "expect": {"allowed": False}},
            {"given": {"action": "app.delete", "subject": {"agent": False, "humanApproved": False, "permissions": ["sys:app:remove"]}}, "expect": {"allowed": False}},
            {"given": {"action": "app.delete", "subject": {"agent": False, "humanApproved": True, "permissions": ["sys:app:remove"]}}, "expect": {"allowed": True}},
            {"given": {"action": "app.classify.delete", "subject": {"agent": True, "humanApproved": True, "permissions": ["sys:appClassify:remove"]}}, "expect": {"allowed": False}},
        ],
    },
    "appadmin-status-valid-values": {
        "consequences": [{"require_one_of": ["appShowStatus", [0, 1]]}],
        "tests": [
            {"given": {"action": "app.status", "appShowStatus": 2}, "expect": {"allowed": False}},
            {"given": {"action": "app.status", "appShowStatus": 1}, "expect": {"allowed": True}},
            {"given": {"action": "app.status", "appShowStatus": 0}, "expect": {"allowed": True}},
        ],
    },
    "menu.type.save.name_unique": {
        "consequences": [
            {"require_non_empty": "name"},
            {"require_value": ["nameUnique", True]},
        ],
        "tests": [
            {"given": {"name": "OA菜单", "menuTypeId": None, "existingTypeNames": ["OA菜单"], "nameUnique": False}, "expect": {"allowed": False}},
            {"given": {"name": "", "menuTypeId": None, "existingTypeNames": [], "nameUnique": True}, "expect": {"allowed": False}},
            {"given": {"name": "新菜单套", "menuTypeId": None, "existingTypeNames": ["OA菜单"], "nameUnique": True}, "expect": {"allowed": True}},
        ],
    },
    "menu.type.delete.soft_delete": {
        "consequences": [
            {"require_permission": "system:menu:remove"},
            {"require_non_empty": "typeId"},
            {"require": ["existingType"]},
            {"require_human_confirmation": True},
        ],
        "tests": [
            {"given": {"typeId": 2001, "existingType": {"id": 2001, "name": "OA菜单"}, "delFlag": "0", "subject": {"permissions": ["system:menu:remove"]}, "approval": "HUMAN_APPROVED"}, "expect": {"allowed": True}},
            {"given": {"typeId": 9999, "existingType": None, "subject": {"permissions": ["system:menu:remove"]}, "approval": "HUMAN_APPROVED"}, "expect": {"allowed": False}},
        ],
    },
    "menu.node.delete.soft_delete": {
        "consequences": [
            {"require_permission": "system:menu:remove"},
            {"require_non_empty": "menuId"},
            {"require_value": ["referenceConflict", False]},
            {"require_human_confirmation": True},
        ],
        "tests": [
            {"given": {"menuId": 3001, "checkReferences": False, "childCount": 2, "referenceConflict": False, "subject": {"permissions": ["system:menu:remove"]}, "approval": "HUMAN_APPROVED"}, "expect": {"allowed": True}},
            {"given": {"menuId": 3002, "checkReferences": True, "childCount": 2, "referenceConflict": True, "subject": {"permissions": ["system:menu:remove"]}, "approval": "HUMAN_APPROVED"}, "expect": {"allowed": False}},
        ],
    },
    "org.delete.requires_human_approval": {
        "consequences": [
            {"require_value": ["actorType", "human"]},
            {"require_value": ["twoDistinctApprovers", True]},
        ],
        "tests": [
            {"given": {"action": "org.dept.delete", "actorType": "agent", "twoDistinctApprovers": True}, "expect": {"allowed": False}},
            {"given": {"action": "org.dept.delete", "actorType": "human", "twoDistinctApprovers": False}, "expect": {"allowed": False}},
            {"given": {"action": "org.dept.delete", "actorType": "human", "twoDistinctApprovers": True}, "expect": {"allowed": True}},
            {"given": {"action": "org.role.delete", "actorType": "human", "twoDistinctApprovers": True}, "expect": {"allowed": True}},
        ],
    },
    "org.dept.create.guard": {
        "consequences": [
            {"require_permission": "system:dept:add"},
            {"require": ["subject.tenantId", "confirmation"]},
            {"require_non_empty": "deptName"},
            {"require_value": ["deptNameUnique", True]},
        ],
        "tests": [
            {"given": {"subject": {"permissions": ["system:dept:add"], "tenantId": "t1"}, "deptName": "研发部", "parentId": 0, "confirmation": True, "deptNameUnique": True}, "expect": {"allowed": True}},
            {"given": {"subject": {"permissions": [], "tenantId": "t1"}, "deptName": "研发部", "parentId": 0, "confirmation": True, "deptNameUnique": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permissions": ["system:dept:add"], "tenantId": "t1"}, "deptName": "", "parentId": 0, "confirmation": True, "deptNameUnique": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permissions": ["system:dept:add"], "tenantId": "t1"}, "deptName": "研发部", "parentId": 0, "confirmation": False, "deptNameUnique": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permissions": ["system:dept:add"], "tenantId": "t1"}, "deptName": "研发部", "parentId": 0, "confirmation": True, "deptNameUnique": False}, "expect": {"allowed": False}},
        ],
    },
    "org.role.grant.data_scope_guard": {
        "consequences": [
            {"require_one_of": ["subject.permission", ["system:role:edit", "system:role:add", "system:user:edit"]]},
            {"require_one_of": ["dataScope", ["1", "2", "3", "4", "5", "6"]]},
            {"require": ["confirmation"]},
        ],
        "tests": [
            {"given": {"subject": {"permission": "system:role:edit", "permissions": ["system:role:edit"]}, "action": "org.role.data-scope", "dataScope": "4", "roleId": 3, "userIds": [], "confirmation": True}, "expect": {"allowed": True}},
            {"given": {"subject": {"permission": "", "permissions": []}, "action": "org.role.data-scope", "dataScope": "4", "roleId": 3, "userIds": [], "confirmation": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permission": "system:role:edit", "permissions": ["system:role:edit"]}, "action": "org.role.data-scope", "dataScope": "9", "roleId": 3, "userIds": [], "confirmation": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permission": "system:role:edit", "permissions": ["system:role:edit"]}, "action": "org.role.auth-user.grant", "dataScope": "3", "roleId": 3, "userIds": [5], "confirmation": False}, "expect": {"allowed": False}},
        ],
    },
    "org.user.create.quota_guard": {
        "consequences": [
            {"require_permission": "system:user:add"},
            {"require": ["tenant.accountBalance", "confirmation"]},
            {"require_non_empty": "userName"},
        ],
        "tests": [
            {"given": {"subject": {"permissions": ["system:user:add"]}, "tenant": {"accountBalance": True}, "userName": "alice", "phonenumber": "13800000001", "email": "a@example.com", "confirmation": True}, "expect": {"allowed": True}},
            {"given": {"subject": {"permissions": ["system:user:add"]}, "tenant": {"accountBalance": False}, "userName": "alice", "phonenumber": "13800000001", "email": "a@example.com", "confirmation": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permissions": []}, "tenant": {"accountBalance": True}, "userName": "alice", "phonenumber": "13800000001", "email": "a@example.com", "confirmation": True}, "expect": {"allowed": False}},
            {"given": {"subject": {"permissions": ["system:user:add"]}, "tenant": {"accountBalance": True}, "userName": "", "phonenumber": "13800000001", "email": "a@example.com", "confirmation": True}, "expect": {"allowed": False}},
        ],
    },
}

def main():
    for stem, upd in UPDATES.items():
        path = os.path.join(RULES_DIR, stem + ".json")
        with io.open(path, encoding="utf-8") as f:
            data = json.load(f)
        data["consequences"] = upd["consequences"]
        data["tests"] = upd["tests"]
        with io.open(path, "w", encoding="utf-8", newline="\n") as f:
            f.write(json.dumps(data, ensure_ascii=False, indent=2) + "\n")
        print("updated", stem)
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
