-- ============================================
-- V20261005__fe_file_manager_fulltext_search.sql
-- 20261005-chenweihua：文件全文检索索引（P3-25）
--
-- 背景：文件搜索原以 `file_name LIKE '%kw%'` 实现，属全表扫描；数据量增长后
-- 搜索成为瓶颈，且无法按相关度排序。
--
-- 方案（PostgreSQL 原生，不引入 ES/OpenSearch，降低运维复杂度）：
--   1) pg_trgm：为 file_name / tags / description 建 GIN trigram 索引，
--      使 `ILIKE '%kw%'`、`LIKE '%kw%'` 走索引，子串匹配语义**完全不变**，
--      对中文（无空格分词）同样有效——这是替代 LIKE 全表扫描最稳的做法。
--   2) tsvector：新增生成列 search_vector（file_name 权重 A、tags 权重 B、
--      description 权重 C），建 GIN 索引，用于**英文/数字**词的词元检索与
--      相关度排序（中文由 trigram 兜底），二者互补。
--
-- 兼容性：全部 IF NOT EXISTS，可重复执行；不改动任何既有列与数据。
-- ============================================

-- 1. 确保扩展存在（pg_trgm 为 PG 内置 contrib，权限不足时由 DBA 预装）
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- 2. 文件名子串检索索引（覆盖 LIKE '%kw%' / ILIKE '%kw%'）
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_name_trgm
    ON fe_file_manager USING gin (file_name gin_trgm_ops);

-- 3. 标签、描述子串检索索引（标签检索同样常用）
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_tags_trgm
    ON fe_file_manager USING gin (tags gin_trgm_ops);

CREATE INDEX IF NOT EXISTS idx_fe_file_manager_desc_trgm
    ON fe_file_manager USING gin (description gin_trgm_ops);

-- 4. 词元检索向量列 + GIN 索引（英文/数字词的相关度检索）
--    使用 'simple' 配置，避免依赖具体语言分词器；中文由上面的 trigram 承担。
ALTER TABLE fe_file_manager
    ADD COLUMN IF NOT EXISTS search_vector tsvector
    GENERATED ALWAYS AS (
        setweight(to_tsvector('simple', coalesce(file_name, '')), 'A') ||
        setweight(to_tsvector('simple', coalesce(tags, '')), 'B') ||
        setweight(to_tsvector('simple', coalesce(description, '')), 'C')
    ) STORED;

CREATE INDEX IF NOT EXISTS idx_fe_file_manager_search_vector
    ON fe_file_manager USING gin (search_vector);

-- ============================================
-- 验证脚本 (可选)
-- ============================================
-- SELECT indexname, indexdef FROM pg_indexes WHERE tablename = 'fe_file_manager' AND indexname LIKE '%trgm%';
-- EXPLAIN ANALYZE SELECT id FROM fe_file_manager WHERE file_name ILIKE '%报告%' LIMIT 20;
