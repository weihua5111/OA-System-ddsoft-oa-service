-- IM 敏感词表（2026-11-30）
--
-- 背景：IM 消息审核按 im_sensitive_word 做命中过滤，代码见敏感词 Mapper / 管理端。
--       该表此前只在开发库手工执行 sql/im_sensitive_word.sql 建过，Flyway 链没有对应迁移
--       ⇒ 新环境 IM 审核功能报「关系 "im_sensitive_word" 不存在」。
--
-- 相对手工脚本的修正：
--   1. 补 tenant_id（线上库实有，NOT NULL DEFAULT '000000'；多租户过滤依赖它）；
--   2. 索引改成带表名前缀的名字 —— PostgreSQL 索引名在 schema 内唯一，
--      手工脚本里的 idx_category / idx_word 属通用名，换环境极易与其它表撞名；
--   3. 不再插入「测试敏感词1/2」这类演示数据，避免污染生产词库。
--
-- 索引策略：已经存在「同列单列索引」的（开发库就有 idx_category / idx_word）不再重复建，
--          避免 V20261128_01 清理过的冗余索引又长回来；只有缺索引的环境才补建。
--
-- 幂等：CREATE TABLE IF NOT EXISTS + 列上有索引即跳过；重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。

CREATE TABLE IF NOT EXISTS im_sensitive_word (
    id              bigserial       NOT NULL,
    category        varchar(50)     NOT NULL,
    word            varchar(500)    NOT NULL,
    is_regex        boolean         DEFAULT FALSE,
    status          smallint        DEFAULT 1,
    created_by      varchar(100),
    created_time    timestamp(6)    DEFAULT CURRENT_TIMESTAMP,
    updated_by      varchar(100),
    updated_time    timestamp(6)    DEFAULT CURRENT_TIMESTAMP,
    remark          varchar(500),
    tenant_id       varchar(20)     NOT NULL DEFAULT '000000',
    CONSTRAINT im_sensitive_word_pkey PRIMARY KEY (id)
);

COMMENT ON TABLE im_sensitive_word IS 'IM 敏感词库（支持关键词与正则），消息发送/审计时命中拦截';
COMMENT ON COLUMN im_sensitive_word.category IS '分类（custom/politics/porn 等业务自定义）';
COMMENT ON COLUMN im_sensitive_word.word IS '词条内容';
COMMENT ON COLUMN im_sensitive_word.is_regex IS '是否按正则匹配';
COMMENT ON COLUMN im_sensitive_word.status IS '1 启用 / 0 停用';

/** 单列索引是否存在（不看索引名，避免与历史手工索引重复） */
CREATE OR REPLACE FUNCTION pg_temp.wb_has_single_col_index(p_table text, p_column text)
RETURNS boolean AS $$
    SELECT EXISTS (
        SELECT 1
        FROM pg_index x
        JOIN pg_class t ON t.oid = x.indrelid
        JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = x.indkey[0]
        WHERE t.relname = p_table
          AND a.attname = p_column
          AND x.indnatts = 1
    );
$$ LANGUAGE sql;

DO $$
BEGIN
    IF NOT pg_temp.wb_has_single_col_index('im_sensitive_word', 'category') THEN
        CREATE INDEX idx_im_sensitive_word_category ON im_sensitive_word (category);
    END IF;

    IF NOT pg_temp.wb_has_single_col_index('im_sensitive_word', 'word') THEN
        CREATE INDEX idx_im_sensitive_word_word ON im_sensitive_word (word);
    END IF;

    IF NOT pg_temp.wb_has_single_col_index('im_sensitive_word', 'tenant_id') THEN
        CREATE INDEX idx_im_sensitive_word_tenant_id ON im_sensitive_word (tenant_id);
    END IF;
END $$;
