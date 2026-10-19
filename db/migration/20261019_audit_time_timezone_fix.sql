-- ============================================================
-- 20261019 审计时间列时区类型修正（配合 MetaObjectHandler 挂载修复）
-- 背景：
--   1) 全库 17 张表的 create_time/update_time 为 timestamptz，实体用 LocalDateTime，
--      MyBatis 读取会抛 "Cannot convert the column of type TIMESTAMPTZ"；
--   2) MybatisPlusConfig 此前未把 MetaObjectHandler 挂进 GlobalConfig（排除自动配置
--      手动装配时的接线遗漏），审计字段全部以显式 NULL 写入、从未填充。
--   handler 修复挂载后填充恢复，读链路必须先转为 without time zone，否则所有查询崩溃。
-- PG 服务器时区为 Asia/Shanghai，USING ... AT TIME ZONE 'Asia/Shanghai' 保留原墙钟时间。
-- ec_* 六表的同类转换见 20261019_ec_schema.sql（建表脚本已直接改为 without time zone）。
-- ============================================================

BEGIN;
DO $$
DECLARE r RECORD;
BEGIN
  FOR r IN
    SELECT table_name, column_name FROM information_schema.columns
    WHERE table_schema='public' AND data_type='timestamp with time zone'
      AND column_name IN ('create_time','update_time')
      AND table_name IN (
        'fe_im_auto_reply_expand_setting','im_sync_record','newtab_recent_app',
        'system_blacklist_whitelist_config','flow_timing_submit','im_custom_list',
        'im_custom_list_user','im_top_left_corner','fe_wf_signal_log',
        'system_access_monitoring_config','im_sync_device','system_user_config',
        'newtab_quick_app','newtab_my_app','newtab_app_permission',
        'system_contextmenu_config','system_float_config')
  LOOP
    EXECUTE format(
      'ALTER TABLE public.%I ALTER COLUMN %I TYPE timestamp(6) without time zone USING %I AT TIME ZONE %L',
      r.table_name, r.column_name, r.column_name, 'Asia/Shanghai');
  END LOOP;
END $$;
COMMIT;
