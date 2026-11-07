-- 20261107-chenweihua：折叠字段 / 选择表格 / 绑定业务 改为多选
-- 三者均以逗号分隔的字符串存储多个值：
--   collapse_field  字段名列表（取自主表表单）
--   table_id        avue_config 配置 ID 列表（原为 BIGINT 单值，现转 VARCHAR 容纳多 ID）
--   bind_business   业务类型编码列表（task/schedule/goal/info）
-- 本迁移版本号大于 V07/V08，Flyway 按序执行时 super_form_config 表必然已存在，ALTER 安全。
ALTER TABLE super_form_config
    ALTER COLUMN table_id TYPE VARCHAR(500) USING (table_id::text);

ALTER TABLE super_form_config
    ALTER COLUMN collapse_field TYPE VARCHAR(500);

ALTER TABLE super_form_config
    ALTER COLUMN bind_business TYPE VARCHAR(200);

COMMENT ON COLUMN super_form_config.table_id IS '选择表格：绑定的 avue_config 配置 ID 列表（多选，逗号分隔）';
COMMENT ON COLUMN super_form_config.collapse_field IS '折叠字段：取自主表表单的字段名列表（多选，逗号分隔）';
COMMENT ON COLUMN super_form_config.bind_business IS '绑定业务：业务类型编码列表（多选，逗号分隔；task=任务 schedule=日程 goal=目标 info=信息文章）';
