-- ===========================================================
-- FlowEngine 数据库管理模块 - 数据库初始化脚本
-- 适用于 MySQL 5.7+ / PostgreSQL 12+
-- 创建时间: 2026-04-05
-- ===========================================================

-- ------------------------
-- 1. 数据库连接配置表
-- ------------------------
CREATE TABLE IF NOT EXISTS `sys_database_connection` (
    `id` BIGINT NOT NULL COMMENT '连接ID' PRIMARY KEY,
    `connection_name` VARCHAR(100) NOT NULL COMMENT '连接名称',
    `connection_type` VARCHAR(20) NOT NULL COMMENT '连接类型: MySQL, PostgreSQL, Oracle, SQLServer',
    `host` VARCHAR(255) NOT NULL COMMENT '主机地址',
    `port` INT NOT NULL COMMENT '端口号',
    `database_name` VARCHAR(100) NOT NULL COMMENT '数据库名称',
    `schema` VARCHAR(100) DEFAULT NULL COMMENT 'Schema名称 (主要用于PostgreSQL)',
    `username` VARCHAR(100) NOT NULL COMMENT '用户名',
    `password` VARCHAR(500) NOT NULL COMMENT '密码 (AES加密存储)',
    `jdbc_url` VARCHAR(500) DEFAULT NULL COMMENT 'JDBC完整URL (可选)',
    `max_pool_size` INT DEFAULT 10 COMMENT '最大连接池大小',
    `connection_timeout` INT DEFAULT 30000 COMMENT '连接超时时间(毫秒)',
    `query_timeout` INT DEFAULT 30000 COMMENT '查询超时时间(毫秒)',
    `status` TINYINT DEFAULT 1 COMMENT '连接状态: 1-启用, 2-禁用',
    `is_default` TINYINT DEFAULT 0 COMMENT '是否默认连接: 0-否, 1-是',
    `description` VARCHAR(500) DEFAULT NULL COMMENT '描述/备注',
    `del_flag` TINYINT DEFAULT 0 COMMENT '删除标志: 0-未删除, 1-已删除',
    `create_by` BIGINT DEFAULT NULL COMMENT '创建者',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_by` BIGINT DEFAULT NULL COMMENT '更新者',
    `update_time` DATETIME DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `tenant_id` BIGINT DEFAULT 1 COMMENT '租户ID',
    `remark` VARCHAR(500) DEFAULT NULL COMMENT '备注',
    UNIQUE KEY `uk_connection_name` (`connection_name`, `tenant_id`, `del_flag`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='数据库连接配置表';

-- 索引
CREATE INDEX `idx_connection_type` ON `sys_database_connection` (`connection_type`, `del_flag`);
CREATE INDEX `idx_status` ON `sys_database_connection` (`status`, `del_flag`);
CREATE INDEX `idx_is_default` ON `sys_database_connection` (`is_default`, `del_flag`);

-- ------------------------
-- 2. SQL执行日志表
-- ------------------------
CREATE TABLE IF NOT EXISTS `sys_sql_execute_log` (
    `id` BIGINT NOT NULL COMMENT '日志ID' PRIMARY KEY,
    `connection_id` BIGINT NOT NULL COMMENT '连接ID',
    `connection_name` VARCHAR(100) DEFAULT NULL COMMENT '连接名称',
    `sql_content` TEXT NOT NULL COMMENT 'SQL语句内容',
    `sql_type` VARCHAR(20) NOT NULL COMMENT 'SQL类型: SELECT, INSERT, UPDATE, DELETE, DDL, OTHER',
    `execute_type` VARCHAR(20) NOT NULL COMMENT '执行类型: QUERY, DDL, DML',
    `execute_time` BIGINT NOT NULL COMMENT '执行耗时(毫秒)',
    `affected_rows` INT DEFAULT NULL COMMENT '影响行数',
    `result_rows` INT DEFAULT NULL COMMENT '返回行数(查询时)',
    `result_status` TINYINT NOT NULL COMMENT '执行结果状态: 1-成功, 2-失败',
    `error_message` TEXT DEFAULT NULL COMMENT '错误信息',
    `user_id` BIGINT NOT NULL COMMENT '用户ID',
    `user_name` VARCHAR(100) DEFAULT NULL COMMENT '用户名称',
    `ip_address` VARCHAR(50) DEFAULT NULL COMMENT 'IP地址',
    `user_agent` VARCHAR(500) DEFAULT NULL COMMENT '用户代理',
    `create_time` DATETIME DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `tenant_id` BIGINT DEFAULT 1 COMMENT '租户ID',
    INDEX `idx_connection_id` (`connection_id`),
    INDEX `idx_user_id` (`user_id`),
    INDEX `idx_create_time` (`create_time`),
    INDEX `idx_result_status` (`result_status`),
    INDEX `idx_sql_type` (`sql_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='SQL执行日志表';

-- 清理过期数据定时任务建议 (MySQL Event)
-- CREATE EVENT IF NOT EXISTS `evt_clean_sql_logs`
-- ON SCHEDULE EVERY 1 DAY
-- DO DELETE FROM `sys_sql_execute_log` WHERE `create_time` < DATE_SUB(NOW(), INTERVAL 90 DAY);

-- ===========================================================
-- PostgreSQL 版本
-- ===========================================================
-- 注意: PostgreSQL 使用以下脚本

/*
-- 1. 数据库连接配置表
CREATE TABLE IF NOT EXISTS sys_database_connection (
    id BIGINT NOT NULL PRIMARY KEY,
    connection_name VARCHAR(100) NOT NULL,
    connection_type VARCHAR(20) NOT NULL,
    host VARCHAR(255) NOT NULL,
    port INT NOT NULL,
    database_name VARCHAR(100) NOT NULL,
    schema_name VARCHAR(100),
    username VARCHAR(100) NOT NULL,
    password VARCHAR(500) NOT NULL,
    jdbc_url VARCHAR(500),
    max_pool_size INT DEFAULT 10,
    connection_timeout INT DEFAULT 30000,
    query_timeout INT DEFAULT 30000,
    status SMALLINT DEFAULT 1,
    is_default SMALLINT DEFAULT 0,
    description VARCHAR(500),
    del_flag SMALLINT DEFAULT 0,
    create_by BIGINT,
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by BIGINT,
    update_time TIMESTAMP,
    tenant_id BIGINT DEFAULT 1,
    remark VARCHAR(500)
);

CREATE UNIQUE INDEX uk_connection_name ON sys_database_connection (connection_name, tenant_id, del_flag);
CREATE INDEX idx_connection_type ON sys_database_connection (connection_type, del_flag);
CREATE INDEX idx_status ON sys_database_connection (status, del_flag);

-- 2. SQL执行日志表
CREATE TABLE IF NOT EXISTS sys_sql_execute_log (
    id BIGINT NOT NULL PRIMARY KEY,
    connection_id BIGINT NOT NULL,
    connection_name VARCHAR(100),
    sql_content TEXT NOT NULL,
    sql_type VARCHAR(20) NOT NULL,
    execute_type VARCHAR(20) NOT NULL,
    execute_time BIGINT NOT NULL,
    affected_rows INT,
    result_rows INT,
    result_status SMALLINT NOT NULL,
    error_message TEXT,
    user_id BIGINT NOT NULL,
    user_name VARCHAR(100),
    ip_address VARCHAR(50),
    user_agent VARCHAR(500),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    tenant_id BIGINT DEFAULT 1
);

CREATE INDEX idx_connection_id ON sys_sql_execute_log (connection_id);
CREATE INDEX idx_user_id ON sys_sql_execute_log (user_id);
CREATE INDEX idx_create_time ON sys_sql_execute_log (create_time);
CREATE INDEX idx_result_status ON sys_sql_execute_log (result_status);

-- 清理过期日志
DELETE FROM sys_sql_execute_log WHERE create_time < NOW() - INTERVAL '90 days';
*/
