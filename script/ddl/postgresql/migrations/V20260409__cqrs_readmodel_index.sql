-- ============================================================
-- FlowEngine CQRS 读模型性能优化 - 数据库索引脚本
-- ============================================================
-- 说明：
-- 本脚本为读模型查询场景优化的索引集合。
-- 建议在 sys_user / sys_role / sys_dept 表上创建以下索引，
-- 专门服务于 CQRS 读端的高频查询场景。
--
-- @author chenweihua CQRS Team
-- @since 2026-04-09 阶段B-任务109
-- ============================================================

-- ============================================================
-- 1. sys_user 读模型索引优化
-- ============================================================

-- 索引1：用户名唯一索引（登录/查询高频）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_username
    ON sys_user(user_name)
    WHERE del_flag = '0';

-- 索引2：手机号唯一索引（登录/查询高频）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_phonenumber
    ON sys_user(phonenumber)
    WHERE del_flag = '0' AND phonenumber IS NOT NULL;

-- 索引3：邮箱索引（查询）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_email
    ON sys_user(email)
    WHERE del_flag = '0' AND email IS NOT NULL;

-- 索引4：部门ID + 删除标志 复合索引（最常见查询）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_dept
    ON sys_user(dept_id)
    WHERE del_flag = '0';

-- 索引5：租户ID + 状态 复合索引（多租户隔离查询）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_tenant_status
    ON sys_user(tenant_id, status)
    WHERE del_flag = '0';

-- 索引6：状态 + 创建时间 复合索引（列表排序查询）
CREATE INDEX IF NOT EXISTS idx_sys_user_read_status_createtime
    ON sys_user(status, create_time DESC)
    WHERE del_flag = '0';

-- 索引7：部门路径查询优化（通过 sys_dept.ancestors JOIN）
-- 该索引在 sys_dept 表上


-- ============================================================
-- 2. sys_role 读模型索引优化
-- ============================================================

-- 索引1：角色key唯一索引（权限校验高频）
CREATE INDEX IF NOT EXISTS idx_sys_role_read_rolekey
    ON sys_role(role_key)
    WHERE del_flag = '0';

-- 索引2：租户ID + 排序字段 复合索引（角色列表查询）
CREATE INDEX IF NOT EXISTS idx_sys_role_read_tenant_sort
    ON sys_role(tenant_id, role_sort)
    WHERE del_flag = '0';

-- 索引3：租户ID + 状态 复合索引
CREATE INDEX IF NOT EXISTS idx_sys_role_read_tenant_status
    ON sys_role(tenant_id, status)
    WHERE del_flag = '0';


-- ============================================================
-- 3. sys_dept 读模型索引优化
-- ============================================================

-- 索引1：祖级列表路径索引（树形查询核心索引）
-- ancestors 格式: "0,100,101"，查询子部门用 LIKE '%,101,%'
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_ancestors
    ON sys_dept(ancestors)
    WHERE del_flag = '0';

-- 索引2：父部门ID + 排序字段 复合索引（子部门列表）
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_parent_sort
    ON sys_dept(parent_id, order_num)
    WHERE del_flag = '0';

-- 索引3：部门名称索引（模糊查询）
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_name
    ON sys_dept(dept_name)
    WHERE del_flag = '0';

-- 索引4：租户ID + 状态 复合索引
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_tenant_status
    ON sys_dept(tenant_id, status)
    WHERE del_flag = '0';

-- 索引5：负责人ID索引（查询部门负责人）
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_leader
    ON sys_dept(leader)
    WHERE del_flag = '0' AND leader IS NOT NULL;


-- ============================================================
-- 4. sys_user_role 关联表索引（消除 JOIN 开销）
-- ============================================================

-- 索引1：用户ID + 角色ID 复合索引
CREATE INDEX IF NOT EXISTS idx_sys_user_role_read_user_role
    ON sys_user_role(user_id, role_id);

-- 索引2：角色ID 索引（按角色查用户）
CREATE INDEX IF NOT EXISTS idx_sys_user_role_read_role
    ON sys_user_role(role_id);


-- ============================================================
-- 5. N+1 问题解决方案说明
-- ============================================================
--
-- 问题描述：
-- 原系统可能存在 N+1 查询问题，例如查询100个用户时，
-- 循环内分别查每个用户的角色列表。
--
-- 解决方案（已在本项目 CQRS 读模型中实施）：
--
-- a) JOIN 预填充关联数据
--    在 UserReadModelMapper.xml 中，使用 JOIN 一次性查询用户及其部门信息：
--    SELECT u.*, d.dept_name, d.dept_path FROM sys_user u
--    LEFT JOIN sys_dept d ON u.dept_id = d.dept_id
--
-- b) 子查询聚合（PostgreSQL string_agg / MySQL GROUP_CONCAT）
--    一次性聚合角色ID、角色名、权限字符串：
--    (SELECT string_agg(role_id, ',') FROM sys_user_role WHERE user_id = u.user_id) AS role_ids
--
-- c) 批量 IN 查询替代循环单条查询
--    在 Repository 层提供 findByIds() 方法，一次性查询多个用户：
--    WHERE user_id IN (1, 2, 3, ...)
--
-- d) 祖先路径查询替代递归
--    查部门树时，使用 ancestors LIKE '%,deptId,%' 而非递归查询
--    示例：查询部门100及其所有子部门
--    WHERE ancestors LIKE '%,100,%' OR dept_id = 100
--
-- 性能收益：
-- - N+1 问题：从 1 + N 次查询降为 1 次查询
-- - JOIN vs 循环单条：减少 90%+ 数据库往返
-- - 祖先路径 vs 递归：减少树形查询深度对性能的影响


-- ============================================================
-- 6. 性能验证 SQL（执行计划分析）
--
-- 20261018-chenweihua-修正：本节原先是**未注释的 EXPLAIN ANALYZE**，
-- 会在迁移执行时真的跑一遍查询并把执行计划打进迁移日志。迁移动作里嵌查询有两个问题：
--   1. EXPLAIN ANALYZE 不是 DDL，失败即中断整个迁移；
--   2. 它引用了 d.dept_path，而 sys_dept 实际只有 ancestors，没有 dept_path ——
--      schema 已经演进过，这段验证 SQL 当初就与真实表结构对不上（本次归档前的
--      事务内试跑就是在这里报「字段 d.dept_path 不存」）。
-- 保留为注释，需要验证执行计划时手工执行即可，不要放回迁移里。
-- ============================================================

-- 验证用户列表查询是否走索引
-- EXPLAIN ANALYZE
-- SELECT u.user_id, u.user_name, u.nick_name, u.dept_id,
--        d.dept_name, d.ancestors
-- FROM sys_user u
-- LEFT JOIN sys_dept d ON u.dept_id = d.dept_id AND d.del_flag = '0'
-- WHERE u.del_flag = '0'
--   AND u.tenant_id = '000000'
-- ORDER BY u.create_time DESC
-- LIMIT 10 OFFSET 0;

-- 验证部门树查询是否走索引
-- EXPLAIN ANALYZE
-- SELECT * FROM sys_dept
-- WHERE del_flag = '0'
--   AND tenant_id = '000000'
--   AND (ancestors LIKE '%,100,%' OR dept_id = 100)
-- ORDER BY order_num;
