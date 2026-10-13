-- 20261013-chenweihua：Web 数据库管理 —— 数据编辑审计表 + 权限串种子
--
-- 一、db_data_audit_log：数据行编辑审计（B2 / F3.5）
-- 二、sys_menu 权限串播种（F6.3）
--
-- 幂等：全部 IF NOT EXISTS / WHERE NOT EXISTS，重复执行安全。

BEGIN;

-- ============================================================
-- 一、数据编辑审计表
-- ============================================================
-- 🔴 为什么必须记 before_value：只记改后值等于没审计 ——
--    数据被误改后既无法追溯原始内容，也就无法「改回去」。
CREATE TABLE IF NOT EXISTS db_data_audit_log (
    id            BIGINT       PRIMARY KEY,
    connection_id BIGINT,
    table_name    VARCHAR(128) NOT NULL,
    operation     VARCHAR(16)  NOT NULL,
    pk_values     TEXT,
    before_value  TEXT,
    after_value   TEXT,
    sql_text      TEXT,
    operator      VARCHAR(64),
    user_id       BIGINT,
    ip_address    VARCHAR(64),
    success       SMALLINT     NOT NULL DEFAULT 1,
    error_message TEXT,
    create_time   TIMESTAMP    NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE db_data_audit_log IS '数据库管理-数据行编辑审计（含改前改后值）';

-- 按「表 + 时间」查审计是最高频的查询场景
CREATE INDEX IF NOT EXISTS idx_db_data_audit_table_time
    ON db_data_audit_log (table_name, create_time DESC);

CREATE INDEX IF NOT EXISTS idx_db_data_audit_operator
    ON db_data_audit_log (operator, create_time DESC);

-- ============================================================
-- 二、权限串播种（F6.3）
-- ============================================================
--
-- 🔴 实查确认（20261013）：sys_menu 中 perms LIKE 'database%' 的记录数为 0。
--    也就是说此前所有 @SaCheckPermission("database:*") 注解，
--    除超管外任何角色都拿不到 —— 前端显示按钮、后端一律 403。
--
-- 全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）。

-- 连接管理
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9701, '数据库连接查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:conn:list',
       '#', 1, NOW(), '数据库连接列表查询', 201, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:conn:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9702, '数据库连接详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:conn:query',
       '#', 1, NOW(), '数据库连接详情与数据库信息', 202, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:conn:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9703, '数据库连接新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:conn:add',
       '#', 1, NOW(), '新增数据库连接与连接测试', 203, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:conn:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9704, '数据库连接修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:conn:edit',
       '#', 1, NOW(), '修改数据库连接与连接测试', 204, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:conn:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9705, '数据库连接删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:conn:remove',
       '#', 1, NOW(), '删除数据库连接', 205, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:conn:remove');

-- SQL 工作台
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9706, 'SQL查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:sql:query',
       '#', 1, NOW(), 'SQL 查询与元数据浏览（含 DDL 文本查看）', 206, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:sql:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9707, 'SQL执行', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:sql:execute',
       '#', 1, NOW(), 'SQL 执行（受动态表单表 DDL 保护约束）', 207, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:sql:execute');

-- 表对象结构操作（B1）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9708, '表结构新建', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:object:add',
       '#', 1, NOW(), '建表', 208, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:object:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9709, '表结构修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:object:edit',
       '#', 1, NOW(), '改表/加列/改列/重命名/索引/外键', 209, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:object:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9710, '表结构删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:object:remove',
       '#', 1, NOW(), '删表/删列（需 confirm=true）', 210, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:object:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9711, '表数据清空', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:object:truncate',
       '#', 1, NOW(), '清空表数据（需 confirm=true）', 211, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:object:truncate');

-- 数据行操作（B2）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9712, '数据查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:data:query',
       '#', 1, NOW(), '行数据查询与 SQL 预览', 212, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:data:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9713, '数据新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:data:add',
       '#', 1, NOW(), '插入行数据', 213, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:data:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9714, '数据修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:data:edit',
       '#', 1, NOW(), '更新/批量更新行数据', 214, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:data:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9715, '数据删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:data:remove',
       '#', 1, NOW(), '删除行数据（需 confirm=true）', 215, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:data:remove');

-- 导入导出（B7）
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9716, '导出Excel', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:export:excel',
       '#', 1, NOW(), '导出查询结果', 216, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:export:excel');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9717, '导出CSV', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:export:csv',
       '#', 1, NOW(), '导出 CSV（流式）', 217, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:export:csv');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9718, 'CSV导入', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:import:csv',
       '#', 1, NOW(), 'CSV 导入（流式 + 逐行校验）', 218, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:import:csv');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9719, '连接池监控', 1, '', NULL, '1', '0', 'F', '0', '0', 'database:pool:query',
       '#', 1, NOW(), '连接池健康指标查询', 219, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'database:pool:query');

-- 超级管理员 role_id=1 绑定
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9701 AND 9719
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);
-- ============================================================
-- 补列：sys_database_connection 缺 3 列导致 SQL 工作台全挂
--
-- 现象：新增数据源连接后，SQL 工作台的 /database/sql/** 全部 500，
--      报「column ... does not exist」。
-- 根因：DatabaseConnection 实体与数据源注册表会读写 charset / socket_timeout / ssl，
--      但建表脚本里没有这三列。
-- 为什么之前没暴露：本地库的表是更早手工建的，后来这 3 个字段才加进实体 ——
--      实体加了、DDL 没跟上，于是「本地能跑（表早就被人补过列）、
--      重建库就炸」。本次是把本地库的手工 ALTER 补进脚本，让新环境一次到位。
--
-- ⚠️ 用 IF NOT EXISTS：本地库已手工加过列，再跑一次必须无副作用，
--    否则这个脚本就只能在「全新库」上跑，本地反而跑不通。
-- ============================================================
ALTER TABLE sys_database_connection ADD COLUMN IF NOT EXISTS charset VARCHAR(20) DEFAULT 'UTF-8';
ALTER TABLE sys_database_connection ADD COLUMN IF NOT EXISTS socket_timeout INTEGER DEFAULT NULL;
ALTER TABLE sys_database_connection ADD COLUMN IF NOT EXISTS ssl BOOLEAN DEFAULT NULL;
-- ============================================================
-- 加宽 sys_sql_execute_log.ip_address：varchar(50) 存不下真实 IP
--
-- 现象：每条 SQL 执行日志都报「对于可变字符类型来说，值太长了(50)」，
--      实测该表 0 行 —— 日志一条都没存下来，SQL 审计形同虚设。
-- 根因：这是 varchar(50) 的列来自整库导出脚本 db/public.fixed.sql，
--      而真实来源可能是「客户端, 代理1, 代理2」形式的整条 XFF 链，
--      50 字符不够。
-- 为什么改成 255 而不是刚好够：IPv6 最长 39 字符，加上 XFF 多级代理拼接，
-- 50 属于「刚好卡在边缘」的值 —— 不同代理链长度不同，必然还会再撞一次。
-- ⚠️ 加宽是纯放宽，不涉及数据转换，不存在丢数据的风险。
-- ============================================================
ALTER TABLE sys_sql_execute_log
    ALTER COLUMN ip_address TYPE VARCHAR(255);

COMMENT ON COLUMN sys_sql_execute_log.ip_address IS
    '客户端来源 IP。取 X-Forwarded-For 第一段（多级代理下后面几段是代理本身）；255 是为容纳长代理链，非刻意冗余';

COMMIT;
