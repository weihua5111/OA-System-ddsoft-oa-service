-- 20261228-chenweihua IM AI 工作台（IM-AI-NATIVE-4.0）与 AI 原生入口权限补全
--
-- 问题：
--   1) ImAiWorkspaceController / ImAiNativeGovernanceController 等 AI 原生接口统一校验
--      @SaCheckPermission("portal:layout:query")，但 sys_menu 从未登记该权限码（全表 1526 个
--      权限码无 portal:layout:query），任何非超管角色都无法被授予 ⇒ 普通账号访问 /im/ai-native/**
--      全链路 403（含 /faq/list、/governance 等）。
--   2) Action 网关入口 POST /action/invoke 校验 system:action:invoke，V20270212_03 仅登记了菜单、
--      未绑定任何角色 ⇒ 普通账号即使拿到业务权限也无法经 Action Mesh 调用 AI 原生动作。
--
-- 口径（对齐 V20261127_08__answer_grant_core_perms.sql 先例）：
--   portal:layout:query 与 system:action:invoke 属于「企业内部工具入口权限」，默认对启用中的角色
--   开箱可用（管理员可在「系统管理-角色管理」按角色随时收回）；Action 网关自身的风险分级 / HITL /
--   幂等 / 策略内核仍在每次调用时按 Manifest 与 subject 逐次鉴权，不因本迁移放宽。
--   管理端写权限（system:config:edit、system:action:* 管理项）不在此批发放。
--
-- 幂等：menu 按 perms 判重；role_menu 按 (role_id, menu_id) 判重；可重放。
-- 不写 BEGIN/COMMIT（Flyway 自动包事务）。

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009101::bigint, 'AI 原生门户查询'::varchar, 1::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'portal:layout:query'::varchar, '#'::varchar, 1, NOW(),
       'AI 原生工作台/门户入口查询（IM AI 工作台等 AI 原生控制器共用）'::varchar, 11, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009101 OR m.perms = 'portal:layout:query'
);

-- 补登 Action 网关调用权限菜单（与 V20270212_03 同口径，防止菜单被清理后角色授权落空）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time,
                      remark, sort, del_flag, is_show)
SELECT 1992000000000009001::bigint, '动作调用'::varchar, 106::bigint, ''::varchar, NULL::varchar, '1', '0',
       'F'::varchar, '0', '0', 'system:action:invoke'::varchar, '#'::varchar, 1, NOW(),
       'Action 网关调用（POST /action/invoke）'::varchar, 10, '0', 1
WHERE NOT EXISTS (
  SELECT 1 FROM sys_menu m WHERE m.menu_id = 1992000000000009001 OR m.perms = 'system:action:invoke'
);

-- 默认发放给启用中的角色（企业内部门户/AI 工作台入口，可按角色收回）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.status = '0'
  AND r.del_flag = '0'
  AND m.status = '0'
  AND m.del_flag = '0'
  AND m.perms IN ('portal:layout:query', 'system:action:invoke')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );
