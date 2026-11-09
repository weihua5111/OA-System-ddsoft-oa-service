-- ============================================================================
-- fe_app.app_group 扩容：支持一个应用挂多个分类
--
-- 背景：
--   /app-admin 的「应用分类」改为多选后，前端把多个分类 ID 用英文逗号拼成一个字符串
--   写入 fe_app.app_group。原字段为 character varying(64)，而分类 ID 是 19 位雪花号，
--   约 3 个分类即超长，保存时报：
--     ERROR: value too long for type character varying(64)
--
-- 变更：
--   app_group 扩到 character varying(512)（约可容纳 25 个分类 ID），类型/默认值其余不变。
--   幂等：重复执行只是再次设置同一长度，不会影响已有数据。
-- ============================================================================

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'fe_app'
          AND column_name = 'app_group'
    ) THEN
        ALTER TABLE public.fe_app
            ALTER COLUMN app_group TYPE character varying(512);
    END IF;
END $$;
