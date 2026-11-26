-- 2026-09-15 chenweihua
-- sys_design_page_version：补齐实体 SysDesignPageVersion 已声明、库表缺失的列
-- 修复 /menu/getPageVersionList → BadSqlGrammarException: 字段 "version" 不存在
-- PostgreSQL 18 / 库 postgres
--
-- 2026-11-25 chenweihua：老设计器（yft-design）整体下线，该表已由
-- V20261125_01__drop_legacy_design_tables.sql 删除。本迁移保留历史记录，
-- 改为"表存在才执行"，避免全新库执行到本脚本时因表不存在而失败。

DO $$
BEGIN
  IF to_regclass('public.sys_design_page_version') IS NOT NULL THEN
    ALTER TABLE public.sys_design_page_version
      ADD COLUMN IF NOT EXISTS version character varying(64);

    ALTER TABLE public.sys_design_page_version
      ADD COLUMN IF NOT EXISTS data text;

    ALTER TABLE public.sys_design_page_version
      ADD COLUMN IF NOT EXISTS snapshot text;

    COMMENT ON COLUMN public.sys_design_page_version.version IS 'version label';
    COMMENT ON COLUMN public.sys_design_page_version.data IS 'compat page data json';
    COMMENT ON COLUMN public.sys_design_page_version.snapshot IS 'compat snapshot json';
  END IF;
END $$;
