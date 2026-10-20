-- ============================================================
-- 20261020 业务时间列时区类型批量修正（12 列）
-- 背景：
--   1) 20261019_audit_time_timezone_fix.sql 只按列名过滤
--      column_name IN ('create_time','update_time')，把全库「审计列」
--      从 timestamptz 转成了 timestamp without time zone；
--      业务时间列（trigger_time / execute_time / create_date 等）不在集合内，
--      因此残留了一批「列带时区、Java 字段是 LocalDateTime」的组合。
--   2) PG JDBC 42.7.11 的转换矩阵里，ResultSet.getObject(col, LocalDateTime.class)
--      对 TIMESTAMPTZ 列直接抛
--      "Cannot convert the column of type TIMESTAMPTZ to requested type java.time.LocalDateTime"，
--      而 MyBatis-Plus 默认的 LocalDateTimeTypeHandler 走的正是这个重载，
--      项目又没有全局注册容错 handler ——
--      所以这些表一旦被 selectList / selectById 读取就必报 500（写能成功，读必失败）。
--      newtab_recent_app.last_use_time 的 500 就是同一条根因，已单独修过。
--   3) 逐列核实过 Java 映射：11 列唯一映射类型是 java.time.LocalDateTime
--      （im_sync_device / im_sync_record 在 im-api 与 im-infrastructure 各有一份 PO，
--       两份都是 LocalDateTime）；im_msg_content.recall_time 无任何 Java 映射
--      （其 Mapper XML 是死配置，接口文件不存在），一并转是为了口径统一，
--      避免以后有人给这个字段加映射时再踩一次。
--   4) 全库没有针对这些列的 AT TIME ZONE / extract / date_trunc 用法，
--      没有 jdbcType=TIMESTAMP_WITH_TIMEZONE，数据源 URL 也不带时区参数，
--      应用侧写入的一直是 LocalDateTime 墙钟值 —— 转成 without time zone 是语义还原，
--      不是妥协。同名的旧表列（如 fe_user_often.last_use_time）本来就是
--      timestamp(6) without time zone，本次是向其余全库表对齐。
--
-- 换算方式：PG 服务器时区为 Asia/Shanghai，
--   USING col AT TIME ZONE 'Asia/Shanghai'
--   把 timestamptz 的绝对时刻折算成上海墙钟时间，值不漂移（与 20261019 / 20261020
--   两次既有迁移行为完全一致，不能省，裸 TYPE 会按 UTC 折算导致时间差 8 小时）。
--
-- 影响面：列上有 4 个普通索引（idx_signal_log_time / idx_sync_device_active /
--   idx_sync_record_time / idx_corner_time），ALTER COLUMN TYPE 会随表重写自动重建；
--   这些列均无 DEFAULT、无视图/规则依赖（已用 pg_depend 查证），
--   涉及 9 张表在 dev 库共 1 行数据，重写成本可忽略。
--
-- 重复执行安全：只枚举仍为 timestamptz 的列，已修正的直接跳过。
-- ============================================================

BEGIN;
DO $$
DECLARE
  r     RECORD;
  fixed INTEGER := 0;
BEGIN
  FOR r IN
    SELECT c.table_name, c.column_name
    FROM information_schema.columns c
    JOIN (VALUES
      ('fe_wf_signal_log',   'trigger_time'),
      ('flow_timing_submit', 'execute_time'),
      ('flow_timing_submit', 'submit_time'),
      ('im_attention_user',  'create_date'),
      ('im_custom_list_user','add_time'),
      ('im_msg_content',     'recall_time'),
      ('im_sync_device',     'last_active_time'),
      ('im_sync_device',     'last_sync_time'),
      ('im_sync_record',     'last_sync_time'),
      ('im_top_left_corner', 'start_time'),
      ('im_top_left_corner', 'end_time'),
      ('im_topping_user',    'create_date')
    ) AS w(table_name, column_name)
      ON w.table_name = c.table_name AND w.column_name = c.column_name
    WHERE c.table_schema = 'public'
      AND c.data_type = 'timestamp with time zone'
    ORDER BY c.table_name, c.column_name
  LOOP
    EXECUTE format(
      'ALTER TABLE public.%I ALTER COLUMN %I TYPE timestamp(6) without time zone USING %I AT TIME ZONE %L',
      r.table_name, r.column_name, r.column_name, 'Asia/Shanghai');
    fixed := fixed + 1;
    RAISE NOTICE '已修正 %.% -> timestamp(6) without time zone', r.table_name, r.column_name;
  END LOOP;

  IF fixed = 0 THEN
    RAISE NOTICE '12 个业务时间列已全部是 without time zone，跳过';
  ELSE
    RAISE NOTICE '本次共修正 % 列（目标 12 列）', fixed;
  END IF;
END $$;
COMMIT;

-- ------------------------------------------------------------
-- 执行后校验：以下两条期望均为 0 行
-- ------------------------------------------------------------
-- 1) 白名单里不应再有带时区的列
--   SELECT table_name, column_name, data_type FROM information_schema.columns
--    WHERE table_schema='public' AND data_type='timestamp with time zone'
--      AND (table_name, column_name) IN (
--        ('fe_wf_signal_log','trigger_time'),('flow_timing_submit','execute_time'),
--        ('flow_timing_submit','submit_time'),('im_attention_user','create_date'),
--        ('im_custom_list_user','add_time'),('im_msg_content','recall_time'),
--        ('im_sync_device','last_active_time'),('im_sync_device','last_sync_time'),
--        ('im_sync_record','last_sync_time'),('im_top_left_corner','start_time'),
--        ('im_top_left_corner','end_time'),('im_topping_user','create_date'));
-- 2) 全库业务表整体扫描（排除视图，视图列型不可 ALTER，如 v_current_slow_queries）
--   SELECT c.table_name, c.column_name FROM information_schema.columns c
--    WHERE c.table_schema='public' AND c.data_type='timestamp with time zone'
--      AND c.table_name IN (SELECT tablename FROM pg_tables WHERE schemaname='public');
