-- ============================================
-- 考勤配置表 SQL脚本 (PostgreSQL)
-- 生成日期: 2026-04-01
-- 说明: 参照旧OA configuration模块 考勤配置
-- ============================================

-- ----------------------------
-- 考勤配置表
-- ----------------------------
DROP TABLE IF EXISTS sys_checkin_config CASCADE;
CREATE TABLE sys_checkin_config (
    id                  BIGINT PRIMARY KEY,
    config_name         VARCHAR(100) DEFAULT ''::VARCHAR,
    config_type         VARCHAR(50) DEFAULT ''::VARCHAR,
    checkin_type        VARCHAR(20) DEFAULT 'normal'::VARCHAR,
    work_start_time     VARCHAR(10) DEFAULT '09:00'::VARCHAR,
    work_end_time       VARCHAR(10) DEFAULT '18:00'::VARCHAR,
    am_start_time       VARCHAR(10) DEFAULT '09:00'::VARCHAR,
    am_end_time         VARCHAR(10) DEFAULT '12:00'::VARCHAR,
    pm_start_time       VARCHAR(10) DEFAULT '14:00'::VARCHAR,
    pm_end_time         VARCHAR(10) DEFAULT '18:00'::VARCHAR,
    late_threshold      INTEGER DEFAULT 0,
    early_threshold     INTEGER DEFAULT 0,
    must_upload_pic     VARCHAR(2) DEFAULT '0'::VARCHAR,
    must_upload_addr    VARCHAR(2) DEFAULT '0'::VARCHAR,
    allow_remote_checkin VARCHAR(2) DEFAULT '0'::VARCHAR,
    remote_range        INTEGER DEFAULT 100,
    work_days           VARCHAR(50) DEFAULT '1,2,3,4,5'::VARCHAR,
    enable_ai_check     VARCHAR(2) DEFAULT '0'::VARCHAR,
    enable_face_compare VARCHAR(2) DEFAULT '0'::VARCHAR,
    enable_outer_check  VARCHAR(2) DEFAULT '1'::VARCHAR,
    overtime_rules      TEXT DEFAULT ''::TEXT,
    leave_rules         TEXT DEFAULT ''::TEXT,
    holiday_config      TEXT DEFAULT ''::TEXT,
    location_list       TEXT DEFAULT ''::TEXT,
    wifi_list           TEXT DEFAULT ''::TEXT,
    is_default          VARCHAR(2) DEFAULT '0'::VARCHAR,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_checkin_config IS '考勤配置表';
COMMENT ON COLUMN sys_checkin_config.checkin_type IS '考勤类型（normal=正常考勤，flexible=弹性考勤，remote=远程考勤）';
COMMENT ON COLUMN sys_checkin_config.late_threshold IS '迟到阈值（分钟）';
COMMENT ON COLUMN sys_checkin_config.early_threshold IS '早退阈值（分钟）';
COMMENT ON COLUMN sys_checkin_config.work_days IS '工作日（逗号分隔，1=周一，7=周日）';

CREATE SEQUENCE IF NOT EXISTS seq_sys_checkin_config START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_checkin_config ALTER COLUMN id SET DEFAULT nextval('seq_sys_checkin_config'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_del_flag ON sys_checkin_config(del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_status ON sys_checkin_config(status);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_is_default ON sys_checkin_config(is_default);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_config_type ON sys_checkin_config(config_type);

-- 初始化默认考勤配置
INSERT INTO sys_checkin_config (id, config_name, config_type, checkin_type, work_start_time, work_end_time, am_start_time, am_end_time, pm_start_time, pm_end_time, late_threshold, early_threshold, work_days, is_default, status, create_by, create_time) VALUES
(nextval('seq_sys_checkin_config'), '标准考勤', 'standard', 'normal', '09:00', '18:00', '09:00', '12:00', '14:00', '18:00', 30, 30, '1,2,3,4,5', '1', '1', 'admin', CURRENT_TIMESTAMP),
(nextval('seq_sys_checkin_config'), '弹性考勤', 'flexible', 'flexible', '08:00', '20:00', '08:00', '12:00', '14:00', '20:00', 60, 60, '1,2,3,4,5', '0', '1', 'admin', CURRENT_TIMESTAMP);

-- ----------------------------
-- 考勤班次表
-- ----------------------------
DROP TABLE IF EXISTS sys_checkin_shift CASCADE;
CREATE TABLE sys_checkin_shift (
    id                  BIGINT PRIMARY KEY,
    config_id           BIGINT NOT NULL DEFAULT 0,
    shift_name          VARCHAR(100) DEFAULT ''::VARCHAR,
    shift_type          VARCHAR(20) DEFAULT ''::VARCHAR,
    checkin_time        VARCHAR(100) DEFAULT ''::VARCHAR,
    checkout_time       VARCHAR(100) DEFAULT ''::VARCHAR,
    valid_start_time    VARCHAR(10) DEFAULT ''::VARCHAR,
    valid_end_time      VARCHAR(10) DEFAULT ''::VARCHAR,
    late_threshold      INTEGER DEFAULT 0,
    early_threshold     INTEGER DEFAULT 0,
    overtime_threshold  INTEGER DEFAULT 0,
    work_hours          DECIMAL(5,2) DEFAULT 0,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_checkin_shift IS '考勤班次表';

CREATE SEQUENCE IF NOT EXISTS seq_sys_checkin_shift START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_checkin_shift ALTER COLUMN id SET DEFAULT nextval('seq_sys_checkin_shift'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_checkin_shift_config_id ON sys_checkin_shift(config_id);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_shift_del_flag ON sys_checkin_shift(del_flag);

-- ----------------------------
-- 考勤地点表
-- ----------------------------
DROP TABLE IF EXISTS sys_checkin_location CASCADE;
CREATE TABLE sys_checkin_location (
    id                  BIGINT PRIMARY KEY,
    config_id           BIGINT NOT NULL DEFAULT 0,
    location_name       VARCHAR(100) DEFAULT ''::VARCHAR,
    latitude            DECIMAL(10,6),
    longitude           DECIMAL(10,6),
    radius              INTEGER DEFAULT 100,
    address             VARCHAR(500) DEFAULT ''::VARCHAR,
    is_enabled          VARCHAR(2) DEFAULT '1'::VARCHAR,
    status              VARCHAR(2) DEFAULT '1'::VARCHAR,
    del_flag            VARCHAR(2) DEFAULT '0'::VARCHAR,
    create_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    update_by           VARCHAR(64) DEFAULT ''::VARCHAR,
    update_time         TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    remark              VARCHAR(500) DEFAULT ''::VARCHAR
);

COMMENT ON TABLE sys_checkin_location IS '考勤地点表';

CREATE SEQUENCE IF NOT EXISTS seq_sys_checkin_location START WITH 1 INCREMENT BY 1;
ALTER TABLE sys_checkin_location ALTER COLUMN id SET DEFAULT nextval('seq_sys_checkin_location'::regclass);

CREATE INDEX IF NOT EXISTS idx_sys_checkin_location_config_id ON sys_checkin_location(config_id);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_location_del_flag ON sys_checkin_location(del_flag);
