-- T3.4 第①阶段：hr 考勤表吸收 crm 侧字段，为「hr 成为唯一考勤存储」做准备
--
-- 用户 2026-12-11 决议：hr 吸收全部字段，CRM 四个考勤页面留在原菜单、
-- 由 hr 提供同 URL 同响应形状的数据。本迁移只做**加列**，不改任何现有列、
-- 不动任何数据、不影响任何在跑的查询——crm 侧仍是当前的服务方。
--
-- 缺口由 information_schema 逐列比对得出（不是照抄 crm 建表语句）：
--   attendance_checkin_record 28 列 -> hr_punch_record 12 列
--   attendance_daily_summary  19 列 -> hr_attendance_daily 16 列
--
-- **刻意不照抄的三处**，照抄会在 hr 内部重新制造冗余：
--   check_in_date / check_in_time  <- 可由 hr 已有的 punch_time 格式化派生，不新增列
--   check_date                     <- 等价于 hr 已有的 work_date
--   early_leave_minutes            <- 等价于 hr 已有的 early_minutes
--
-- **刻意要存的三处快照**：user_name / dept_name / shift_name。
-- 它们是打卡当时的人名、部门名、班次名。若改成查询时 join 取现名，
-- 员工改名或调岗后，历史考勤记录会显示成现在的名字——那是篡改历史展示。
--
-- del_flag 两侧类型不同（crm varchar(1) / hr char(1)），本次不动 hr 的类型：
-- 改类型会牵动 hr 现有查询与实体映射，属第③阶段切换时一并处理的事。

-- ---------- hr_punch_record：补 17 列 ----------
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS location_id        bigint;
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS rule_id            bigint;
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS group_id           bigint;
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS dept_id            bigint;
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS user_name          varchar(100);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS dept_name          varchar(200);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS check_in_type      varchar(1);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS check_in_type_name varchar(20);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS status             varchar(20);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS shift_name         varchar(100);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS abnormal_minutes   integer;
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS device             varchar(1);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS device_name        varchar(20);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS ip_address         varchar(50);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS actual_address     varchar(500);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS actual_longitude   numeric(10,6);
ALTER TABLE hr_punch_record ADD COLUMN IF NOT EXISTS actual_latitude    numeric(10,6);

COMMENT ON COLUMN hr_punch_record.check_in_type      IS '打卡方向：1=上班 2=下班（原 crm attendance_checkin_record 同名列）';
COMMENT ON COLUMN hr_punch_record.status             IS '打卡判定：正常/迟到/早退（统计口径依赖此列，不是 punch_time 能推出的）';
COMMENT ON COLUMN hr_punch_record.abnormal_minutes   IS '异常分钟数：迟到或早退的时长，统计累计分钟用';
COMMENT ON COLUMN hr_punch_record.user_name          IS '打卡当时的用户名快照，不 join 现名——改名后历史记录须保持原样';
COMMENT ON COLUMN hr_punch_record.dept_name          IS '打卡当时的部门名快照，同上';
COMMENT ON COLUMN hr_punch_record.shift_name         IS '打卡当时的班次名快照，同上';
COMMENT ON COLUMN hr_punch_record.actual_address     IS '外勤打卡实际地址';
COMMENT ON COLUMN hr_punch_record.actual_longitude   IS '外勤打卡经度';
COMMENT ON COLUMN hr_punch_record.actual_latitude    IS '外勤打卡纬度';

-- ---------- hr_attendance_daily：补 8 列 ----------
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS check_in_time    varchar(8);
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS check_out_time   varchar(8);
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS check_in_status  varchar(20);
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS check_out_status varchar(20);
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS location_id      bigint;
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS group_id         bigint;
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS absent           varchar(1);
ALTER TABLE hr_attendance_daily ADD COLUMN IF NOT EXISTS complete_check   varchar(1);

COMMENT ON COLUMN hr_attendance_daily.check_in_time    IS '上班打卡时刻 HH:mm:ss（hr 原只有 work_hours 时长，缺时刻）';
COMMENT ON COLUMN hr_attendance_daily.check_out_time   IS '下班打卡时刻 HH:mm:ss';
COMMENT ON COLUMN hr_attendance_daily.absent           IS '是否缺卡：1=缺卡';
COMMENT ON COLUMN hr_attendance_daily.complete_check   IS '是否完整打卡（上下班都有）：1=完整';
COMMENT ON COLUMN hr_attendance_daily.check_in_status  IS '上班判定：正常/迟到/缺卡';
COMMENT ON COLUMN hr_attendance_daily.check_out_status IS '下班判定：正常/早退/缺卡';
