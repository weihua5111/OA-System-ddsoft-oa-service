-- ============================================================================
-- /app-admin 独立应用分类：存量分类默认开启「应用页面显示」
--
-- 背景：
--   V20261109_07 从 sys_app_classify 快照迁移时按原值复制 show_in_apps，旧表有效分类
--   76 条里只有 1 条为 '1'。/wecom/apps-standalone 现按该开关判定分类是否展示，
--   若不批量开启，切换口径后页面会从「有应用就显示」骤降到只剩 1 个分类可见。
--
-- 约束：
--   1. 只作用于从旧表迁移过来的存量记录（id 仍存在于 sys_app_classify），
--      用户之后在 /app-admin 新建的分类保持表单默认关，需手动开启开关。
--   2. 幂等：WHERE show_in_apps <> '1'，重复执行不改变结果。
--   3. 只改独立表，不影响 /app-classify 的 sys_app_classify。
-- ============================================================================

DO $$
BEGIN
    IF to_regclass('public.sys_app_admin_classify') IS NOT NULL
       AND to_regclass('public.sys_app_classify') IS NOT NULL THEN
        UPDATE public.sys_app_admin_classify c
        SET show_in_apps = '1'
        WHERE c.show_in_apps <> '1'
          AND EXISTS (
              SELECT 1
              FROM public.sys_app_classify s
              WHERE s.id = c.id
                AND COALESCE(btrim(s.del_flag), '0') = '0'
          );
    END IF;
END $$;
