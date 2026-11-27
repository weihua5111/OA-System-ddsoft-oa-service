-- ============================================================================
-- 20261127-chenweihua：问答核心权限发放（生产可用性 P0）
--
-- 背景：V20261126_01 只把问答权限绑给超级管理员（role_id=1），任何普通角色
-- 登录后 /answer 全链路 403，问答对全公司不可用。
--
-- 产品口径：问答是企业内部知识交流工具，读 / 问 / 答对「启用中的角色」默认开放；
-- 管理端（answer:admin:*）仍只保留给超级管理员，不在此批发放。
-- 角色级差异仍可在「系统管理-角色管理」里随时收回，本迁移只做默认开箱可用。
--
-- 幂等：NOT EXISTS 双条件，重放安全；不写 BEGIN/COMMIT（Flyway 自动包事务）。
-- ============================================================================

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
CROSS JOIN sys_menu m
WHERE r.status = '0'
  AND r.del_flag = '0'
  AND m.status = '0'
  AND m.del_flag = '0'
  AND m.perms IN ('answer:question:list', 'answer:question:publish', 'answer:answer:publish')
  AND NOT EXISTS (
    SELECT 1 FROM sys_role_menu rm
    WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id
  );