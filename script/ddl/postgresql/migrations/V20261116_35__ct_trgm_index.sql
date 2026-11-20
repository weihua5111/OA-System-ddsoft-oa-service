-- ============================================================================
-- 20261116-chenweihua：ct_task 全文检索 trgm 索引补建（T0-01 收尾）
-- 背景：dev 库 pg_trgm 为半安装态（gin_trgm_ops 操作符类存在但 pg_extension
--       未注册，CREATE EXTENSION 报 set_limit already exists），_33 容错块跳过。
--       操作符类可用即可直接建 GIN 索引，无需注册扩展。
-- 幂等：IF NOT EXISTS；操作符类不存在时跳过（应用层退化 ILIKE）。
-- ============================================================================

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE INDEX IF NOT EXISTS idx_ct_task_title_trgm ON ct_task USING gin (title gin_trgm_ops);
        CREATE INDEX IF NOT EXISTS idx_ct_task_desc_trgm ON ct_task USING gin (description gin_trgm_ops);
    ELSE
        RAISE NOTICE 'gin_trgm_ops 不存在，全文检索退化 ILIKE';
    END IF;
END $$;