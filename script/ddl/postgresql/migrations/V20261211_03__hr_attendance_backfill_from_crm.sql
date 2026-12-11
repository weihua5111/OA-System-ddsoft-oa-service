-- T3.4 第②阶段：把 crm 考勤数据回填进 hr 新增列
--
-- 前置：V20261211_02 已加列。本迁移只 UPDATE 新增列，不动 hr 任何原有列、不删任何行。
-- crm 侧仍是当前服务方，本阶段结束后**系统行为完全不变**。
--
-- 连接键与匹配率实测（写迁移前先验，对不上就不该写）：
--   打卡：hr_punch_record 160 行 / crm attendance_checkin_record 160 行，
--         按 user_id + (check_in_date || ' ' || check_in_time)::timestamp 匹配 160 行，
--         一对多 0 条 —— 全匹配且唯一，不会漏填也不会重复填。
--   日汇总：hr_attendance_daily 88 行 / crm attendance_daily_summary 88 行，
--         按 user_id + check_date::date = work_date 匹配 88 行，一对多 0 条。
--
-- 类型差异必须显式转换：crm 的 check_in_date / check_date 是 varchar，
-- hr 的 punch_time 是 timestamp、work_date 是 date，直接比较会报
-- operator does not exist: character varying = date。
--
-- 幂等：所有 SET 都带「目标列为 NULL」条件，重复执行不会覆盖已回填的值，
-- 也不会覆盖 hr 自己后续写入的数据。

-- ---------- 打卡明细 ----------
UPDATE hr_punch_record h SET
    location_id        = a.location_id,
    rule_id            = a.rule_id,
    group_id           = a.group_id,
    dept_id            = a.dept_id,
    user_name          = a.user_name,
    dept_name          = a.dept_name,
    check_in_type      = a.check_in_type,
    check_in_type_name = a.check_in_type_name,
    status             = a.status,
    shift_name         = a.shift_name,
    abnormal_minutes   = a.abnormal_minutes,
    device             = a.device,
    device_name        = a.device_name,
    ip_address         = a.ip_address,
    actual_address     = a.actual_address,
    actual_longitude   = a.actual_longitude,
    actual_latitude    = a.actual_latitude
FROM attendance_checkin_record a
WHERE a.user_id::text = h.user_id::text
  AND h.punch_time = (a.check_in_date || ' ' || a.check_in_time)::timestamp
  AND h.check_in_type IS NULL;

-- ---------- 日汇总 ----------
-- early_leave_minutes 不回填：hr 已有同义的 early_minutes，
-- 两列并存会让后续查询不知道该读哪个。第③阶段改写查询时统一读 early_minutes。
-- 幂等守卫用 complete_check 而不是打卡时刻：缺卡日（absent=1）的上下班时刻
-- 本来就是 NULL，用时刻做守卫会让这些行每次执行都被重填，守卫等于没生效。
-- complete_check 在 crm 侧恒有值（实测 88 行全非空），是可靠的「已回填」标记。
UPDATE hr_attendance_daily h SET
    check_in_time    = a.check_in_time,
    check_out_time   = a.check_out_time,
    check_in_status  = a.check_in_status,
    check_out_status = a.check_out_status,
    location_id      = a.location_id,
    group_id         = a.group_id,
    absent           = a.absent,
    complete_check   = a.complete_check
FROM attendance_daily_summary a
WHERE a.user_id::text = h.user_id::text
  AND a.check_date::date = h.work_date
  AND h.complete_check IS NULL;
