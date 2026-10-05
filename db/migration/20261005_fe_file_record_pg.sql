-- =====================================================================
-- 20261005-陈伟华：补建 fe_file_record（文件操作审计日志表）PostgreSQL DDL
-- 背景：T7 已将关键写操作（分享创建/删除/下载/移动等）接线到 FeFileLogService，
--       该服务通过 MyBatis-Plus insert 落库 fe_file_record；
--       原系统为 MySQL，迁移 PostgreSQL 时该表缺失，后端重启加载新契约后
--       写操作会因缺表 500，故补建。
-- 列名与类型对齐项目既有表风格（fe_file_manager / fe_file_manager_share）。
-- 执行：psql -f 20261005_fe_file_record_pg.sql
-- =====================================================================

CREATE TABLE IF NOT EXISTS fe_file_record (
    id                  BIGSERIAL PRIMARY KEY,
    file_id             BIGINT,
    file_name           VARCHAR(512),
    file_type           VARCHAR(64),
    file_full_path      VARCHAR(1000),
    record_type         VARCHAR(32),
    record_info         TEXT,
    ip                  VARCHAR(64),
    device              VARCHAR(64),
    operation_user_id   VARCHAR(64),
    operation_user_name VARCHAR(64),
    file_parent_id      BIGINT,
    log_floor           INTEGER,
    log_parent_id       BIGINT,
    open_log_type       VARCHAR(32),
    edit_log_type       VARCHAR(32),
    paste_log_type      VARCHAR(32),
    del_log_type        VARCHAR(32),
    read_flag           CHAR(1) DEFAULT '0',
    read_time           TIMESTAMP,
    file_show_name      VARCHAR(512),
    tenant_code         VARCHAR(12),
    del_flag            CHAR(1) DEFAULT '0',
    create_by           VARCHAR(64),
    create_time         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64),
    update_time         TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_fe_file_record_file_id     ON fe_file_record(file_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_record_oper_user   ON fe_file_record(operation_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_record_record_type ON fe_file_record(record_type);
CREATE INDEX IF NOT EXISTS idx_fe_file_record_file_parent ON fe_file_record(file_parent_id);