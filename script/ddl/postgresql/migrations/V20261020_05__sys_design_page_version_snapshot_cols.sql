-- 2026-09-15 chenweihua
-- sys_design_page_version：补齐实体 SysDesignPageVersion 已声明、库表缺失的列
-- 修复 /menu/getPageVersionList → BadSqlGrammarException: 字段 "version" 不存在
-- PostgreSQL 18 / 库 postgres

ALTER TABLE public.sys_design_page_version
  ADD COLUMN IF NOT EXISTS version character varying(64);

ALTER TABLE public.sys_design_page_version
  ADD COLUMN IF NOT EXISTS data text;

ALTER TABLE public.sys_design_page_version
  ADD COLUMN IF NOT EXISTS snapshot text;

COMMENT ON COLUMN public.sys_design_page_version.version IS 'version label';
COMMENT ON COLUMN public.sys_design_page_version.data IS 'compat page data json';
COMMENT ON COLUMN public.sys_design_page_version.snapshot IS 'compat snapshot json';
