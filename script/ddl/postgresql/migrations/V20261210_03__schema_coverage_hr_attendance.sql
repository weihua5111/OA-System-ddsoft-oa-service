-- ============================================================================
-- V20261210_03  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（hr_attendance）
--
-- 为什么需要这个迁移：
--   全库普查发现 930 张被 @TableName 映射的表里，有 400 张在任何文本迁移中都没有
--   CREATE TABLE，只存在于 baseline/flowengine_baseline_20261201.dump（PGDMP 二进制）。
--   后果是这些表的 schema 不可 diff、不可评审、不可从文本重建。
--
-- 生成方式（本机无 psql/pg_dump/pg_restore，故走 JDBC 读系统目录）：
--   从活库 pg_catalog 取 format_type(atttypid, atttypmod) 得到与 pg_dump 同口径的类型文本，
--   连同 NOT NULL / DEFAULT / 主键 / 索引 / 表列注释一并还原。
--   **必须从活库取而不是照 PO 推**：仓库靠 TenantColumnBootstrap 在启动时
--   ALTER TABLE ADD COLUMN 补 tenant_id（迁移里 613 条 CREATE TABLE 有 149 条不含该列），
--   照 PO 生成会漏掉这些运行期补的列，重建出的库与真实库不一致。
--
-- 幂等性：全部 CREATE SEQUENCE / CREATE TABLE / CREATE INDEX 均带 IF NOT EXISTS，
--   对已有这些表的库是空操作，重放安全。不含任何 DROP / ALTER / 数据写入。
--
-- 依赖：本组不依赖任何扩展。
--
-- 验收（2026-12-10 实测）：把本批 6 个文件的全部语句在隔离 schema zz_t61_verify 中
--   执行，4400 条语句 OK / 0 失败，建成 349 表 + 222 序列 + 1708 索引，
--   随后 DROP SCHEMA CASCADE，残留 schema 数 0，未触碰 public。
--
-- 不在本批范围：另有 51 张被 @TableName 映射的表在库内根本不存在
--   （如 community_group / testpaper_warehouse / sys_style_config 等），
--   属「代码映射了但库无此表」的另一类问题，需按 PO 定义另行建表或确认是否已废弃，
--   不在本次凭空生成，清单见工作清单 T6.1 附注。
-- ============================================================================

CREATE SEQUENCE IF NOT EXISTS "attendance_checkin_record_id_seq";
-- attendance_checkin_record
CREATE TABLE IF NOT EXISTS "attendance_checkin_record" (
  "id" bigint DEFAULT nextval('attendance_checkin_record_id_seq'::regclass) NOT NULL,
  "location_id" bigint,
  "rule_id" bigint,
  "group_id" bigint,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100) NOT NULL,
  "dept_id" bigint,
  "dept_name" character varying(200),
  "check_in_date" character varying(10) NOT NULL,
  "check_in_time" character varying(8) NOT NULL,
  "check_in_type" character varying(1) NOT NULL,
  "check_in_type_name" character varying(20),
  "status" character varying(20) DEFAULT '正常'::character varying,
  "shift_name" character varying(100),
  "abnormal_minutes" integer DEFAULT 0,
  "device" character varying(1) NOT NULL,
  "device_name" character varying(20),
  "ip_address" character varying(50),
  "actual_address" character varying(500),
  "actual_longitude" numeric(10,6),
  "actual_latitude" numeric(10,6),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_checkin_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_checkin_record_tenant_id ON attendance_checkin_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_checkin_record_check_date ON attendance_checkin_record USING btree (check_in_date);
CREATE INDEX IF NOT EXISTS idx_checkin_record_del_flag ON attendance_checkin_record USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_checkin_record_user_date ON attendance_checkin_record USING btree (user_id, check_in_date);
CREATE INDEX IF NOT EXISTS idx_checkin_record_user_id ON attendance_checkin_record USING btree (user_id);
COMMENT ON TABLE "attendance_checkin_record" IS '打卡记录表';
COMMENT ON COLUMN "attendance_checkin_record"."location_id" IS '考勤地点ID';
COMMENT ON COLUMN "attendance_checkin_record"."rule_id" IS '考勤规则ID';
COMMENT ON COLUMN "attendance_checkin_record"."group_id" IS '考勤组ID';
COMMENT ON COLUMN "attendance_checkin_record"."user_id" IS '用户ID';
COMMENT ON COLUMN "attendance_checkin_record"."user_name" IS '用户名称';
COMMENT ON COLUMN "attendance_checkin_record"."dept_id" IS '部门ID';
COMMENT ON COLUMN "attendance_checkin_record"."dept_name" IS '部门名称';
COMMENT ON COLUMN "attendance_checkin_record"."check_in_date" IS '打卡日期（yyyy-MM-dd）';
COMMENT ON COLUMN "attendance_checkin_record"."check_in_time" IS '打卡时间（HH:mm:ss）';
COMMENT ON COLUMN "attendance_checkin_record"."check_in_type" IS '打卡类型（1-上班打卡 2-下班打卡）';
COMMENT ON COLUMN "attendance_checkin_record"."check_in_type_name" IS '打卡类型名称';
COMMENT ON COLUMN "attendance_checkin_record"."status" IS '考勤状态（正常/迟到/早退/缺勤）';
COMMENT ON COLUMN "attendance_checkin_record"."shift_name" IS '班次';
COMMENT ON COLUMN "attendance_checkin_record"."abnormal_minutes" IS '迟到/早退时长（分钟）';
COMMENT ON COLUMN "attendance_checkin_record"."device" IS '数据来源（1-PC 2-手机）';
COMMENT ON COLUMN "attendance_checkin_record"."device_name" IS '打卡设备名称';
COMMENT ON COLUMN "attendance_checkin_record"."ip_address" IS '打卡IP地址';
COMMENT ON COLUMN "attendance_checkin_record"."actual_address" IS '实际打卡地点';
COMMENT ON COLUMN "attendance_checkin_record"."actual_longitude" IS '实际打卡经度';
COMMENT ON COLUMN "attendance_checkin_record"."actual_latitude" IS '实际打卡纬度';

CREATE SEQUENCE IF NOT EXISTS "attendance_config_id_seq";
-- attendance_config
CREATE TABLE IF NOT EXISTS "attendance_config" (
  "id" bigint DEFAULT nextval('attendance_config_id_seq'::regclass) NOT NULL,
  "limit_enabled" character varying(1) DEFAULT '1'::character varying NOT NULL,
  "remind_minutes" integer DEFAULT 30,
  "remind_enabled" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_config_tenant_id ON attendance_config USING btree (tenant_id);
COMMENT ON TABLE "attendance_config" IS '考勤配置表';
COMMENT ON COLUMN "attendance_config"."limit_enabled" IS '是否启用打卡时间限制（0-否 1-是）';
COMMENT ON COLUMN "attendance_config"."remind_minutes" IS '打卡提醒时间（分钟）';
COMMENT ON COLUMN "attendance_config"."remind_enabled" IS '是否启用提醒（0-否 1-是）';

CREATE SEQUENCE IF NOT EXISTS "attendance_daily_summary_id_seq";
-- attendance_daily_summary
CREATE TABLE IF NOT EXISTS "attendance_daily_summary" (
  "id" bigint DEFAULT nextval('attendance_daily_summary_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "check_date" character varying(10) NOT NULL,
  "check_in_time" character varying(8),
  "check_out_time" character varying(8),
  "check_in_status" character varying(20),
  "check_out_status" character varying(20),
  "location_id" bigint,
  "group_id" bigint,
  "absent" character varying(1) DEFAULT '0'::character varying,
  "late_minutes" integer DEFAULT 0,
  "early_leave_minutes" integer DEFAULT 0,
  "complete_check" character varying(1) DEFAULT '1'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_daily_summary_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_daily_summary_tenant_id ON attendance_daily_summary USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_daily_summary_check_date ON attendance_daily_summary USING btree (check_date);
CREATE INDEX IF NOT EXISTS idx_daily_summary_del_flag ON attendance_daily_summary USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_daily_summary_user_date ON attendance_daily_summary USING btree (user_id, check_date);
CREATE INDEX IF NOT EXISTS idx_daily_summary_user_id ON attendance_daily_summary USING btree (user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_daily_summary_user_date ON attendance_daily_summary USING btree (user_id, check_date) WHERE ((del_flag)::text = '0'::text);
COMMENT ON TABLE "attendance_daily_summary" IS '每日考勤汇总表';
COMMENT ON COLUMN "attendance_daily_summary"."user_id" IS '用户ID';
COMMENT ON COLUMN "attendance_daily_summary"."check_date" IS '考勤日期（yyyy-MM-dd）';
COMMENT ON COLUMN "attendance_daily_summary"."check_in_time" IS '上班打卡时间';
COMMENT ON COLUMN "attendance_daily_summary"."check_out_time" IS '下班打卡时间';
COMMENT ON COLUMN "attendance_daily_summary"."check_in_status" IS '上班打卡状态';
COMMENT ON COLUMN "attendance_daily_summary"."check_out_status" IS '下班打卡状态';
COMMENT ON COLUMN "attendance_daily_summary"."location_id" IS '考勤地点ID';
COMMENT ON COLUMN "attendance_daily_summary"."group_id" IS '考勤组ID';
COMMENT ON COLUMN "attendance_daily_summary"."absent" IS '是否旷工（0-否 1-是）';
COMMENT ON COLUMN "attendance_daily_summary"."late_minutes" IS '迟到时长（分钟）';
COMMENT ON COLUMN "attendance_daily_summary"."early_leave_minutes" IS '早退时长（分钟）';
COMMENT ON COLUMN "attendance_daily_summary"."complete_check" IS '是否完整打卡（0-否 1-是）';

CREATE SEQUENCE IF NOT EXISTS "attendance_group_id_seq";
-- attendance_group
CREATE TABLE IF NOT EXISTS "attendance_group" (
  "id" bigint DEFAULT nextval('attendance_group_id_seq'::regclass) NOT NULL,
  "group_name" character varying(100) NOT NULL,
  "uuid" character varying(32) NOT NULL,
  "start_time" character varying(8) NOT NULL,
  "end_time" character varying(8) NOT NULL,
  "enable" character varying(1) DEFAULT '1'::character varying NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_group_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_group_del_flag ON attendance_group USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_attendance_group_tenant_id ON attendance_group USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_attendance_group_uuid ON attendance_group USING btree (uuid);
COMMENT ON TABLE "attendance_group" IS '考勤组表';
COMMENT ON COLUMN "attendance_group"."group_name" IS '考勤组名称';
COMMENT ON COLUMN "attendance_group"."uuid" IS 'UUID（用于关联时间段）';
COMMENT ON COLUMN "attendance_group"."start_time" IS '开始时间（如：09:00:00）';
COMMENT ON COLUMN "attendance_group"."end_time" IS '结束时间（如：18:00:00）';
COMMENT ON COLUMN "attendance_group"."enable" IS '是否启用（0-否 1-是）';

CREATE SEQUENCE IF NOT EXISTS "attendance_group_user_id_seq";
-- attendance_group_user
CREATE TABLE IF NOT EXISTS "attendance_group_user" (
  "id" bigint DEFAULT nextval('attendance_group_user_id_seq'::regclass) NOT NULL,
  "uuid" character varying(32) NOT NULL,
  "user_id" bigint NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_group_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_group_user_del_flag ON attendance_group_user USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_attendance_group_user_tenant_id ON attendance_group_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_attendance_group_user_user_id ON attendance_group_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_attendance_group_user_uuid ON attendance_group_user USING btree (uuid);
COMMENT ON TABLE "attendance_group_user" IS '考勤组用户关联表';
COMMENT ON COLUMN "attendance_group_user"."uuid" IS '考勤组UUID';
COMMENT ON COLUMN "attendance_group_user"."user_id" IS '用户ID';

CREATE SEQUENCE IF NOT EXISTS "attendance_location_id_seq";
-- attendance_location
CREATE TABLE IF NOT EXISTS "attendance_location" (
  "id" bigint DEFAULT nextval('attendance_location_id_seq'::regclass) NOT NULL,
  "loc_name" character varying(200) NOT NULL,
  "address" character varying(500) NOT NULL,
  "longitude" numeric(10,6) NOT NULL,
  "latitude" numeric(10,6) NOT NULL,
  "check_radius" integer DEFAULT 200 NOT NULL,
  "allow_outside" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_location_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_location_del_flag ON attendance_location USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_attendance_location_tenant_id ON attendance_location USING btree (tenant_id);
COMMENT ON TABLE "attendance_location" IS '考勤地点表';
COMMENT ON COLUMN "attendance_location"."loc_name" IS '地点名称';
COMMENT ON COLUMN "attendance_location"."address" IS '详细地址';
COMMENT ON COLUMN "attendance_location"."longitude" IS '经度';
COMMENT ON COLUMN "attendance_location"."latitude" IS '纬度';
COMMENT ON COLUMN "attendance_location"."check_radius" IS '打卡范围（米）';
COMMENT ON COLUMN "attendance_location"."allow_outside" IS '是否允许范围外打卡（0-否 1-是）';

CREATE SEQUENCE IF NOT EXISTS "attendance_outside_checkin_id_seq";
-- attendance_outside_checkin
CREATE TABLE IF NOT EXISTS "attendance_outside_checkin" (
  "id" bigint DEFAULT nextval('attendance_outside_checkin_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100),
  "dept_id" bigint,
  "dept_name" character varying(200),
  "check_type" character varying(1) NOT NULL,
  "check_type_name" character varying(20),
  "check_date" character varying(10) NOT NULL,
  "check_time" character varying(8) NOT NULL,
  "location_name" character varying(200) NOT NULL,
  "address" character varying(500) NOT NULL,
  "longitude" numeric(10,6) NOT NULL,
  "latitude" numeric(10,6) NOT NULL,
  "remark" character varying(500),
  "attachments" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_outside_checkin_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_outside_checkin_tenant_id ON attendance_outside_checkin USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_outside_checkin_check_date ON attendance_outside_checkin USING btree (check_date);
CREATE INDEX IF NOT EXISTS idx_outside_checkin_del_flag ON attendance_outside_checkin USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_outside_checkin_user_id ON attendance_outside_checkin USING btree (user_id);
COMMENT ON TABLE "attendance_outside_checkin" IS '外勤打卡记录表';
COMMENT ON COLUMN "attendance_outside_checkin"."user_id" IS '用户ID';
COMMENT ON COLUMN "attendance_outside_checkin"."user_name" IS '用户名称';
COMMENT ON COLUMN "attendance_outside_checkin"."dept_id" IS '部门ID';
COMMENT ON COLUMN "attendance_outside_checkin"."dept_name" IS '部门名称';
COMMENT ON COLUMN "attendance_outside_checkin"."check_type" IS '签到类型（1-出差 2-外出 3-其他）';
COMMENT ON COLUMN "attendance_outside_checkin"."check_type_name" IS '签到类型名称';
COMMENT ON COLUMN "attendance_outside_checkin"."check_date" IS '打卡日期（yyyy-MM-dd）';
COMMENT ON COLUMN "attendance_outside_checkin"."check_time" IS '打卡时间（HH:mm:ss）';
COMMENT ON COLUMN "attendance_outside_checkin"."location_name" IS '地点名称';
COMMENT ON COLUMN "attendance_outside_checkin"."address" IS '地点地址';
COMMENT ON COLUMN "attendance_outside_checkin"."longitude" IS '经度';
COMMENT ON COLUMN "attendance_outside_checkin"."latitude" IS '纬度';
COMMENT ON COLUMN "attendance_outside_checkin"."remark" IS '备注';
COMMENT ON COLUMN "attendance_outside_checkin"."attachments" IS '附件URL列表（JSON格式）';

CREATE SEQUENCE IF NOT EXISTS "attendance_rule_id_seq";
-- attendance_rule
CREATE TABLE IF NOT EXISTS "attendance_rule" (
  "id" bigint DEFAULT nextval('attendance_rule_id_seq'::regclass) NOT NULL,
  "rule_name" character varying(100) NOT NULL,
  "work_start_time" character varying(8) NOT NULL,
  "work_end_time" character varying(8) NOT NULL,
  "late_allow_minutes" integer DEFAULT 0 NOT NULL,
  "early_leave_allow_minutes" integer DEFAULT 0 NOT NULL,
  "enable" character varying(1) DEFAULT '1'::character varying NOT NULL,
  "group_id" bigint NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_rule_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_rule_del_flag ON attendance_rule USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_attendance_rule_group_id ON attendance_rule USING btree (group_id);
CREATE INDEX IF NOT EXISTS idx_attendance_rule_tenant_id ON attendance_rule USING btree (tenant_id);
COMMENT ON TABLE "attendance_rule" IS '考勤规则表';
COMMENT ON COLUMN "attendance_rule"."rule_name" IS '规则名称';
COMMENT ON COLUMN "attendance_rule"."work_start_time" IS '上班时间（如：09:00:00）';
COMMENT ON COLUMN "attendance_rule"."work_end_time" IS '下班时间（如：18:00:00）';
COMMENT ON COLUMN "attendance_rule"."late_allow_minutes" IS '允许迟到时间（分钟）';
COMMENT ON COLUMN "attendance_rule"."early_leave_allow_minutes" IS '允许早退时间（分钟）';
COMMENT ON COLUMN "attendance_rule"."enable" IS '是否启用（0-否 1-是）';
COMMENT ON COLUMN "attendance_rule"."group_id" IS '考勤组ID';

CREATE SEQUENCE IF NOT EXISTS "attendance_user_id_seq";
-- attendance_user
CREATE TABLE IF NOT EXISTS "attendance_user" (
  "id" bigint DEFAULT nextval('attendance_user_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "location_id" bigint NOT NULL,
  "user_type" character varying(1) NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "attendance_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attendance_user_del_flag ON attendance_user USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_attendance_user_location_id ON attendance_user USING btree (location_id);
CREATE INDEX IF NOT EXISTS idx_attendance_user_tenant_id ON attendance_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_attendance_user_user_id ON attendance_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_attendance_user_user_type ON attendance_user USING btree (user_type);
CREATE UNIQUE INDEX IF NOT EXISTS uk_attendance_user_user_id ON attendance_user USING btree (user_id) WHERE ((del_flag)::text = '0'::text);
COMMENT ON TABLE "attendance_user" IS '考勤用户表';
COMMENT ON COLUMN "attendance_user"."user_id" IS '用户ID';
COMMENT ON COLUMN "attendance_user"."location_id" IS '考勤地点ID';
COMMENT ON COLUMN "attendance_user"."user_type" IS '用户类型（1-PC考勤用户 2-自由打卡用户）';

