-- ============================================================================
-- V20261116_60 数据查询系统：留存上传的原始表格
--
-- 背景：
--   1) 编辑页需要支持修改「表头行 / 开始行」。库内 fe_data_query_data 只存了
--      按原表头解析后的列值（空表头列已丢弃），无法据此反推原始表格，必须留存原文件。
--   2) 管理端需要提供「下载上传过的电子表格」。
--
-- 设计：
--   · 一套查询系统一份原文件，query_id 即主键（一对一），不会出现多版本堆积；
--   · 文件内容存 bytea：上传上限 20MB，单行存储可接受，避免引入磁盘路径/对象存储依赖；
--   · 换表时覆盖同一行（应用层 delete + insert），旧文件不保留历史版本。
--
-- 幂等：CREATE TABLE IF NOT EXISTS / COMMENT 可重复执行；不含 DROP。
-- ============================================================================

CREATE TABLE IF NOT EXISTS fe_data_query_source (
    query_id    bigint       NOT NULL,
    file_name   varchar(255) NOT NULL,
    file_size   bigint       NOT NULL DEFAULT 0,
    content     bytea        NOT NULL,
    tenant_id   varchar(20)  NOT NULL DEFAULT '000000',
    create_time timestamp,
    update_time timestamp,
    CONSTRAINT pk_fe_data_query_source PRIMARY KEY (query_id)
);

COMMENT ON TABLE fe_data_query_source IS '数据查询系统上传的原始电子表格（一套系统一份）';
COMMENT ON COLUMN fe_data_query_source.file_name IS '上传时的原始文件名（含扩展名，解析器按扩展名识别格式）';
COMMENT ON COLUMN fe_data_query_source.file_size IS '文件字节数';
COMMENT ON COLUMN fe_data_query_source.content IS '原始文件内容（xlsx/xls/csv，上限 20MB）';
