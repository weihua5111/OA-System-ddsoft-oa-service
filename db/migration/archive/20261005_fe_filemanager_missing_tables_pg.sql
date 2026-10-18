-- =====================================================================
-- 20261005-陈伟华：补建 filemanager 模块 MySQL→PostgreSQL 迁移缺失表
-- 背景：grep Mapper 引用表名与 PG 实际表做差集，发现 4 张活跃功能表缺失：
--   fe_data_selector_logs / fe_data_selector_user（数据选择器日志，FeDataSelectorLogController 使用）
--   fe_excel_cell_position / fe_excel_subtable（Excel 兼容，FeExcelCompatController/FileExcelController 使用）
-- 缺失时调用相关接口会 500（表不存在），故补建。
-- 列名/类型对齐项目既有表风格（fe_file_manager / fe_file_manager_share）。
-- 执行：psql -f 20261005_fe_filemanager_missing_tables_pg.sql
-- =====================================================================

-- 1) 数据选择器日志表
CREATE TABLE IF NOT EXISTS fe_data_selector_logs (
    id              BIGSERIAL PRIMARY KEY,
    query_user_id   VARCHAR(64),
    query_user_name VARCHAR(64),
    query_time      TIMESTAMP,
    query_keyword   VARCHAR(500),
    query_result    TEXT,
    order_id        BIGINT,
    selector_name   VARCHAR(128),
    remark          VARCHAR(500),
    create_by       VARCHAR(64),
    create_time     TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1) DEFAULT '0',
    tenant_code     VARCHAR(12)
);
CREATE INDEX IF NOT EXISTS idx_fe_data_selector_logs_user  ON fe_data_selector_logs(query_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_data_selector_logs_oid   ON fe_data_selector_logs(order_id);

-- 2) 数据选择器用户表
CREATE TABLE IF NOT EXISTS fe_data_selector_user (
    id          BIGSERIAL PRIMARY KEY,
    selector_id BIGINT,
    user_id     VARCHAR(64),
    user_name   VARCHAR(64),
    dept_id     VARCHAR(64),
    dept_name   VARCHAR(128),
    auto_assign VARCHAR(16),
    remark      VARCHAR(500),
    create_by   VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64),
    update_time TIMESTAMP,
    del_flag    CHAR(1) DEFAULT '0',
    tenant_code VARCHAR(12)
);
CREATE INDEX IF NOT EXISTS idx_fe_data_selector_user_sid ON fe_data_selector_user(selector_id);

-- 3) Excel 单元格位置表
CREATE TABLE IF NOT EXISTS fe_excel_cell_position (
    id          BIGSERIAL PRIMARY KEY,
    unique_id   VARCHAR(64),
    file_num    VARCHAR(100),
    sheet_name  VARCHAR(128),
    cell_colmn  VARCHAR(16),
    cell_row_num INTEGER,
    cell_value  TEXT,
    remark      VARCHAR(500),
    create_by   VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by   VARCHAR(64),
    update_time TIMESTAMP,
    del_flag    CHAR(1) DEFAULT '0',
    tenant_code VARCHAR(12)
);
CREATE INDEX IF NOT EXISTS idx_fe_excel_cell_pos_file ON fe_excel_cell_position(file_num);

-- 4) Excel 子表配置表
CREATE TABLE IF NOT EXISTS fe_excel_subtable (
    id           BIGSERIAL PRIMARY KEY,
    file_id      VARCHAR(100),
    excel_column VARCHAR(128),
    start_num    INTEGER,
    end_num      INTEGER,
    remark       VARCHAR(500),
    create_by    VARCHAR(64),
    create_time  TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP,
    del_flag     CHAR(1) DEFAULT '0',
    tenant_code  VARCHAR(12)
);
CREATE INDEX IF NOT EXISTS idx_fe_excel_subtable_file ON fe_excel_subtable(file_id);