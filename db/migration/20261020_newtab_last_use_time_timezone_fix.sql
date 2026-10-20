-- ============================================================
-- 20261020 newtab_recent_app.last_use_time 时区类型修正
-- 背景：
--   1) GET /newtab/recent-app/list 报 500：
--        BadSqlGrammarException: Error attempting to get column 'last_use_time'
--        Cause: Cannot convert the column of type TIMESTAMPTZ to requested type java.time.LocalDateTime
--      实体字段是 LocalDateTime，MyBatis 默认 handler 读列走
--      rs.getObject(col, LocalDateTime.class)，该重载对 timestamptz 列直接抛异常。
--      表现是「记录写得进去（POST /record 返回 200），但列表读不出来」。
--   2) 20261019_audit_time_timezone_fix.sql 已把全库 timestamptz 的
--      **审计列**（create_time / update_time）统一转成 without time zone，
--      但它的过滤条件是 column_name IN ('create_time','update_time')，
--      last_use_time 属于**业务时间列**，不在该集合里，因此被漏下 ——
--      它是本库 newtab_* / ec_* 几十张表中唯一一个还带时区的列。
--      同类的旧表 fe_user_often.last_use_time 一直是 timestamp(6) without time zone，
--      本次修正就是向它以及其余全库表对齐。
-- PG 服务器时区为 Asia/Shanghai，USING ... AT TIME ZONE 'Asia/Shanghai'
-- 保留原墙钟时间（应用侧写入的本来就是 LocalDateTime 墙钟值，往返无损）。
-- 重复执行安全：仅在列仍为 timestamptz 时才 ALTER。
-- ============================================================

BEGIN;
DO $$
DECLARE
  r     RECORD;
  fixed BOOLEAN := FALSE;
BEGIN
  FOR r IN
    SELECT table_name, column_name FROM information_schema.columns
    WHERE table_schema = 'public' AND data_type = 'timestamp with time zone'
      AND table_name = 'newtab_recent_app' AND column_name = 'last_use_time'
  LOOP
    EXECUTE format(
      'ALTER TABLE public.%I ALTER COLUMN %I TYPE timestamp(6) without time zone USING %I AT TIME ZONE %L',
      r.table_name, r.column_name, r.column_name, 'Asia/Shanghai');
    fixed := TRUE;
    RAISE NOTICE '已修正 %.% -> timestamp(6) without time zone', r.table_name, r.column_name;
  END LOOP;

  IF NOT fixed THEN
    RAISE NOTICE 'newtab_recent_app.last_use_time 已是 without time zone，跳过';
  END IF;
END $$;
COMMIT;

-- 执行后校验：newtab_* / ec_* 业务表不应再有带时区的时间列（期望 0 行）
--   SELECT table_name, column_name FROM information_schema.columns
--    WHERE table_schema='public' AND data_type='timestamp with time zone'
--      AND (table_name LIKE 'newtab%' OR table_name LIKE 'ec%');
