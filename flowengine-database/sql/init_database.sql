-- ============================================================
-- FlowEngine 数据库管理模块 - 数据库初始化脚本
-- 包含：数据库连接配置表、SQL执行日志表
-- ============================================================

-- ----------------------------
-- 1. 数据库连接配置表
-- ----------------------------
DROP TABLE IF EXISTS `sys_database_connection`;
CREATE TABLE `sys_database_connection` (
    `id` bigint NOT NULL COMMENT '连接ID',
    `connection_name` varchar(100) NOT NULL COMMENT '连接名称',
    `connection_type` varchar(20) NOT NULL COMMENT '连接类型: MySQL, PostgreSQL, Oracle, SQLServer',
    `host` varchar(255) NOT NULL COMMENT '主机地址',
    `port` int NOT NULL COMMENT '端口号',
    `database_name` varchar(100) NOT NULL COMMENT '数据库名称',
    `schema` varchar(100) DEFAULT NULL COMMENT 'Schema名称(主要用于PostgreSQL)',
    `username` varchar(100) NOT NULL COMMENT '用户名',
    `password` varchar(500) NOT NULL COMMENT '密码(AES加密存储)',
    `jdbc_url` varchar(500) DEFAULT NULL COMMENT 'JDBC完整URL',
    `charset` varchar(50) DEFAULT 'utf8mb4' COMMENT '编码格式',
    `max_pool_size` int DEFAULT 10 COMMENT '最大连接池大小',
    `connection_timeout` int DEFAULT 30000 COMMENT '连接超时时间(毫秒)',
    `query_timeout` int DEFAULT 30000 COMMENT '查询超时时间(毫秒)',
    `socket_timeout` int DEFAULT NULL COMMENT 'Socket超时时间(毫秒)',
    `ssl` tinyint(1) DEFAULT 0 COMMENT '是否启用SSL',
    `status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '连接状态: 1-启用, 2-禁用',
    `is_default` tinyint(1) NOT NULL DEFAULT 0 COMMENT '是否默认连接: 0-否, 1-是',
    `description` varchar(500) DEFAULT NULL COMMENT '描述/备注',
    `del_flag` tinyint(1) NOT NULL DEFAULT 0 COMMENT '删除标志: 0-未删除, 1-已删除',
    `create_by` bigint DEFAULT NULL COMMENT '创建者',
    `create_time` datetime DEFAULT NULL COMMENT '创建时间',
    `update_by` bigint DEFAULT NULL COMMENT '更新者',
    `update_time` datetime DEFAULT NULL COMMENT '更新时间',
    `tenant_id` bigint DEFAULT NULL COMMENT '租户ID',
    `remark` varchar(500) DEFAULT NULL COMMENT '备注',
    PRIMARY KEY (`id`),
    KEY `idx_connection_type` (`connection_type`),
    KEY `idx_status` (`status`),
    KEY `idx_del_flag` (`del_flag`),
    KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='数据库连接配置表';

-- ----------------------------
-- 2. SQL执行日志表
-- ----------------------------
DROP TABLE IF EXISTS `sys_sql_execute_log`;
CREATE TABLE `sys_sql_execute_log` (
    `id` bigint NOT NULL COMMENT '日志ID',
    `connection_id` bigint NOT NULL COMMENT '连接ID',
    `connection_name` varchar(100) DEFAULT NULL COMMENT '连接名称',
    `sql_content` text NOT NULL COMMENT 'SQL语句内容',
    `sql_type` varchar(20) NOT NULL COMMENT 'SQL类型: SELECT, INSERT, UPDATE, DELETE, DDL, OTHER',
    `execute_type` varchar(20) NOT NULL COMMENT '执行类型: QUERY-查询, DDL-建删改表, DML-增删改数据',
    `execute_time` bigint NOT NULL DEFAULT 0 COMMENT '执行耗时(毫秒)',
    `affected_rows` int DEFAULT NULL COMMENT '影响行数',
    `result_rows` int DEFAULT NULL COMMENT '返回行数(查询时)',
    `result_status` tinyint(1) NOT NULL DEFAULT 1 COMMENT '执行结果状态: 1-成功, 2-失败',
    `error_message` text DEFAULT NULL COMMENT '错误信息',
    `user_id` bigint DEFAULT NULL COMMENT '用户ID',
    `user_name` varchar(100) DEFAULT NULL COMMENT '用户名称',
    `ip_address` varchar(50) DEFAULT NULL COMMENT 'IP地址',
    `user_agent` varchar(500) DEFAULT NULL COMMENT '用户代理',
    `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `tenant_id` bigint DEFAULT NULL COMMENT '租户ID',
    PRIMARY KEY (`id`),
    KEY `idx_connection_id` (`connection_id`),
    KEY `idx_user_id` (`user_id`),
    KEY `idx_create_time` (`create_time`),
    KEY `idx_result_status` (`result_status`),
    KEY `idx_sql_type` (`sql_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='SQL执行日志表';

-- ----------------------------
-- 3. 示例数据
-- ----------------------------
INSERT INTO `sys_database_connection` (`id`, `connection_name`, `connection_type`, `host`, `port`, `database_name`, `schema`, `username`, `password`, `status`, `is_default`, `description`, `del_flag`) VALUES
(1, '本地MySQL', 'MySQL', 'localhost', 3306, 'ry_oa', NULL, 'root', 'encrypted_password_here', 1, 1, '本地开发环境MySQL数据库', 0),
(2, '测试PostgreSQL', 'PostgreSQL', '192.168.1.100', 5432, 'testdb', 'public', 'postgres', 'encrypted_password_here', 1, 0, '测试环境PostgreSQL数据库', 0);

-- ----------------------------
-- 4. 菜单SQL（用于RuoYi后台菜单管理）
-- ----------------------------
-- 父菜单ID需要根据实际情况调整，这里使用示例ID
-- INSERT INTO `sys_menu` (`menu_name`, `parent_id`, `order_num`, `path`, `component`, `is_frame`, `menu_type`, `visible`, `status`, `perms`, `icon`, `create_by`, `create_time`, `remark`) VALUES
-- ('数据库管理', 0, 8, 'database', NULL, 1, 'M', '0', '0', '', 'tabler:database', 'admin', NOW(), '数据库管理目录');
