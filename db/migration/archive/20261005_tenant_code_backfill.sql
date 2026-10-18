-- ============================================================================
-- 租户字段回填：filemanager 域 fe_file_* 业务表 tenant_code 补齐为默认租户 000000
--
-- 开发时间：2026-10-05
-- 作者：chenweihua
--
-- 【为什么需要回填】
-- PlusTenantLineHandler 在取不到租户号时 getTenantId() 返回 NullValue()，
-- INSERT 时就把 tenant_code 写成 NULL；ignoreTable() 更是直接 return true
-- 完全不过滤。结果是 fe_file_manager 等表的 tenant_code 长期为 NULL，
-- 租户隔离形同虚设。本脚本补齐存量，使拦截器重新生效。
--
-- 【执行顺序要求】
-- 必须先执行本脚本，再发布应用代码。反序会让带 tenant_code 条件的查询
-- 立刻查不到这些 NULL 行，表现为「文件全没了」。
--
-- 【范围】只处理 fe_file_ 前缀的表。cms / form / oa / tool 等其他 fe_ 域的表
-- 同样存在租户号为空的情况，但不在本次 filemanager 审计范围内，
-- 一并收紧会牵连首页轮播、公告等无关功能，故不在此处理。
--
-- 【幂等】可重复执行：只更新 NULL/空串行，不触碰已有正确租户号的数据。
-- 【回滚】见文件末尾 ROLLBACK 段。
-- ============================================================================

BEGIN;

-- 文件主表：70 行全部为 NULL
UPDATE fe_file_manager         SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
-- 授权表：103 行全部为 NULL
UPDATE fe_file_manager_auth    SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
-- 回收站表：2 行为 NULL
UPDATE fe_file_manager_recycle SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
-- 分享表：1 行为空串
UPDATE fe_file_manager_share   SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';

-- 下列表当前无数据（bad=0），仍纳入脚本：后续新增记录会走拦截器自动赋值，
-- 此处 UPDATE 命中 0 行属预期，不影响幂等性。
UPDATE fe_file_copy_rule        SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
UPDATE fe_file_filtering_rule   SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
UPDATE fe_file_manager_share_user SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
UPDATE fe_file_reading_record   SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';
UPDATE fe_file_record           SET tenant_code = '000000' WHERE tenant_code IS NULL OR tenant_code = '';

COMMIT;

-- ----------------------------------------------------------------------------
-- 执行后自检：bad 列全部应为 0
-- ----------------------------------------------------------------------------
-- DO $$
-- DECLARE r record; cnt bigint; bad bigint;
-- BEGIN
--   FOR r IN SELECT c.relname FROM pg_class c JOIN pg_namespace n ON n.oid=c.relnamespace
--            WHERE n.nspname='public' AND c.relkind='r' AND c.relname LIKE 'fe\_file%'
--              AND EXISTS(SELECT 1 FROM pg_attribute a WHERE a.attrelid=c.oid AND a.attname='tenant_code')
--   LOOP
--     EXECUTE format('SELECT count(*), count(*) FILTER (WHERE tenant_code IS NULL OR tenant_code='''') FROM %I', r.relname) INTO cnt, bad;
--     RAISE NOTICE '% % rows, bad=%', rpad(r.relname,32), cnt, bad;
--   END LOOP;
-- END $$;

-- ----------------------------------------------------------------------------
-- ROLLBACK（仅在需要撤销时手工执行；执行前请确认 db/backup 下的数据存档）
-- ----------------------------------------------------------------------------
-- BEGIN;
-- UPDATE fe_file_manager         SET tenant_code = NULL WHERE tenant_code = '000000';
-- UPDATE fe_file_manager_auth    SET tenant_code = NULL WHERE tenant_code = '000000';
-- UPDATE fe_file_manager_recycle SET tenant_code = NULL WHERE tenant_code = '000000';
-- UPDATE fe_file_manager_share   SET tenant_code = ''   WHERE tenant_code = '000000';
-- COMMIT;