-- ============================================================
-- FlowEngine CQRS 读模型性能优化索引脚本
-- ============================================================
-- 创建时间: 2026-04-09
-- 任务: 阶段B-任务109 - 读模型查询性能优化
-- ============================================================

-- 1. 用户读模型索引
-- 用户表 (sys_user) 索引优化

-- 用户名唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_user_username ON sys_user(user_name);

-- 手机号唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_user_phone ON sys_user(phonenumber);

-- 邮箱唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_user_email ON sys_user(email);

-- 部门ID索引（用户按部门查询）
CREATE INDEX IF NOT EXISTS idx_sys_user_dept_id ON sys_user(dept_id);

-- 状态索引（查询启用/停用用户）
CREATE INDEX IF NOT EXISTS idx_sys_user_status ON sys_user(status);

-- 租户ID索引（多租户隔离）
CREATE INDEX IF NOT EXISTS idx_sys_user_tenant_id ON sys_user(tenant_id);

-- 部门+状态复合索引（常见查询模式）
CREATE INDEX IF NOT EXISTS idx_sys_user_dept_status ON sys_user(dept_id, status);

-- 创建时间索引（排序、分页）
CREATE INDEX IF NOT EXISTS idx_sys_user_create_time ON sys_user(create_time DESC);

-- 用户-角色关联表索引
CREATE INDEX IF NOT EXISTS idx_sys_user_role_user_id ON sys_user_role(user_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_role_id ON sys_user_role(role_id);

-- 2. 角色读模型索引
-- 角色表 (sys_role) 索引优化

-- 角色key唯一索引
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_role_role_key ON sys_role(role_key);

-- 角色名称索引（模糊查询）
CREATE INDEX IF NOT EXISTS idx_sys_role_role_name ON sys_role(role_name);

-- 状态索引
CREATE INDEX IF NOT EXISTS idx_sys_role_status ON sys_role(status);

-- 租户ID索引
CREATE INDEX IF NOT EXISTS idx_sys_role_tenant_id ON sys_role(tenant_id);

-- 角色-菜单关联表索引
CREATE INDEX IF NOT EXISTS idx_sys_role_menu_role_id ON sys_role_menu(role_id);
CREATE INDEX IF NOT EXISTS idx_sys_role_menu_menu_id ON sys_role_menu(menu_id);

-- 3. 部门读模型索引
-- 部门表 (sys_dept) 索引优化

-- 父部门ID索引（树形结构）
CREATE INDEX IF NOT EXISTS idx_sys_dept_parent_id ON sys_dept(parent_id);

-- 祖级列表索引（用于查询子部门树）
CREATE INDEX IF NOT EXISTS idx_sys_dept_ancestors ON sys_dept(ancestors);

-- 部门名称索引
CREATE INDEX IF NOT EXISTS idx_sys_dept_dept_name ON sys_dept(dept_name);

-- 状态索引
CREATE INDEX IF NOT EXISTS idx_sys_dept_status ON sys_dept(status);

-- 租户ID索引
CREATE INDEX IF NOT EXISTS idx_sys_dept_tenant_id ON sys_dept(tenant_id);

-- 显示顺序索引（树形排序）
CREATE INDEX IF NOT EXISTS idx_sys_dept_order_num ON sys_dept(order_num);

-- 4. 菜单读模型索引
-- 菜单表 (sys_menu) 索引优化

-- 父菜单ID索引（树形结构）
CREATE INDEX IF NOT EXISTS idx_sys_menu_parent_id ON sys_menu(parent_id);

-- 菜单名称索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_menu_name ON sys_menu(menu_name);

-- 状态索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_status ON sys_menu(status);

-- 租户ID索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_tenant_id ON sys_menu(tenant_id);

-- 菜单类型索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_menu_type ON sys_menu(menu_type);

-- 显示顺序索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_order_num ON sys_menu(order_num);

-- 权限标识索引
CREATE INDEX IF NOT EXISTS idx_sys_menu_perms ON sys_menu(perms);

-- ============================================================
-- 说明：
-- 1. 上述索引针对读模型查询场景优化
-- 2. 索引命名遵循 PostgreSQL 命名规范
-- 3. 复合索引字段顺序按照等值查询优先原则排列
-- 4. 执行前请确认数据库连接信息
-- ============================================================
