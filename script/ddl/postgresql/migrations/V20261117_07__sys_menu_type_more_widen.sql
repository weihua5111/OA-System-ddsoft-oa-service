-- ============================================================================
-- 20261117-chenweihua：sys_menu_type.more 扩容，支持「应用按钮」类型级配置
--
-- 背景：
--   顶栏折叠按钮改为九点【应用按钮】后，弹框尺寸/内容由菜单类型（/menu-admin/home
--   编辑菜单，addStair.vue）的「更多设置」驱动。原 more 列为 char(2)（仅存 '0'/'1'），
--   无法容纳新增取值 'app'（应用）/'rest'（剩余菜单，占位未实现）。
--
-- 变更：
--   more 扩到 varchar(10)，取值：'0'否 '1'是 'app'应用 'rest'剩余菜单。
--   幂等：列存在则改类型（已有 '0'/'1' 数据不受影响），不存在则补列。
-- ============================================================================

DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM information_schema.columns
        WHERE table_schema = 'public'
          AND table_name = 'sys_menu_type'
          AND column_name = 'more'
    ) THEN
        ALTER TABLE public.sys_menu_type
            ALTER COLUMN more TYPE character varying(10);
    ELSE
        ALTER TABLE public.sys_menu_type
            ADD COLUMN more character varying(10);
    END IF;
END $$;

COMMENT ON COLUMN public.sys_menu_type.more IS '更多设置：0否 1是 app应用 rest剩余菜单';
