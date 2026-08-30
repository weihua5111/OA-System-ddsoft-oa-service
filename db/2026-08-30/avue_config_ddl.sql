-- =============================================
-- Avue CRUD 可视化配置器 — 表结构 DDL
-- 日期: 2026-08-30
-- 说明: 存储 Avue CRUD 表格配置实例
-- =============================================

-- 配置主表
CREATE TABLE IF NOT EXISTS avue_config (
    id              BIGINT          NOT NULL PRIMARY KEY,
    config_name     VARCHAR(200)    NOT NULL,
    config_desc     VARCHAR(500),
    option_json     TEXT,
    status          VARCHAR(1)      NOT NULL DEFAULT '0',
    create_by       VARCHAR(64),
    create_time     TIMESTAMP       NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        VARCHAR(1)      NOT NULL DEFAULT '0'
);

-- 按配置名称检索
CREATE INDEX IF NOT EXISTS idx_avue_config_name ON avue_config (config_name);
-- 按状态筛选
CREATE INDEX IF NOT EXISTS idx_avue_config_status ON avue_config (status);
-- 按创建时间倒序（列表默认排序）
CREATE INDEX IF NOT EXISTS idx_avue_config_create_time ON avue_config (create_time DESC);

COMMENT ON TABLE  avue_config IS 'Avue CRUD 配置表';
COMMENT ON COLUMN avue_config.id          IS '主键ID（雪花ID）';
COMMENT ON COLUMN avue_config.config_name IS '配置名称';
COMMENT ON COLUMN avue_config.config_desc IS '配置描述';
COMMENT ON COLUMN avue_config.option_json IS 'Avue CRUD option JSON 字符串';
COMMENT ON COLUMN avue_config.status      IS '状态（0正常 1停用）';
COMMENT ON COLUMN avue_config.create_by   IS '创建者';
COMMENT ON COLUMN avue_config.create_time IS '创建时间';
COMMENT ON COLUMN avue_config.update_by   IS '更新者';
COMMENT ON COLUMN avue_config.update_time IS '更新时间';
COMMENT ON COLUMN avue_config.del_flag    IS '删除标志（0存在 1删除）';
