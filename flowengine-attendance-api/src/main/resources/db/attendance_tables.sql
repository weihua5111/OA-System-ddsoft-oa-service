-- =============================================================
-- FlowEngine 考勤打卡模块数据库表结构
-- 创建时间: 2026-04-17
-- 说明: 基于j系统 jeespring-business 的考勤模块设计
-- =============================================================

-- 1. 考勤地点表
CREATE TABLE IF NOT EXISTS attendance_location (
    id BIGSERIAL PRIMARY KEY,
    loc_name VARCHAR(200) NOT NULL COMMENT '地点名称',
    address VARCHAR(500) NOT NULL COMMENT '详细地址',
    longitude DECIMAL(10, 6) NOT NULL COMMENT '经度',
    latitude DECIMAL(10, 6) NOT NULL COMMENT '纬度',
    check_radius INTEGER NOT NULL DEFAULT 200 COMMENT '打卡范围（米）',
    allow_outside VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '是否允许范围外打卡（0-否 1-是）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注'
);

COMMENT ON TABLE attendance_location IS '考勤地点表';
CREATE INDEX idx_attendance_location_del_flag ON attendance_location(del_flag);

-- 2. 考勤组表
CREATE TABLE IF NOT EXISTS attendance_group (
    id BIGSERIAL PRIMARY KEY,
    group_name VARCHAR(100) NOT NULL COMMENT '考勤组名称',
    uuid VARCHAR(32) NOT NULL COMMENT 'UUID（用于关联时间段）',
    start_time VARCHAR(8) NOT NULL COMMENT '开始时间（如：09:00:00）',
    end_time VARCHAR(8) NOT NULL COMMENT '结束时间（如：18:00:00）',
    enable VARCHAR(1) NOT NULL DEFAULT '1' COMMENT '是否启用（0-否 1-是）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_group IS '考勤组表';
CREATE INDEX idx_attendance_group_uuid ON attendance_group(uuid);
CREATE INDEX idx_attendance_group_del_flag ON attendance_group(del_flag);

-- 3. 考勤规则表
CREATE TABLE IF NOT EXISTS attendance_rule (
    id BIGSERIAL PRIMARY KEY,
    rule_name VARCHAR(100) NOT NULL COMMENT '规则名称',
    work_start_time VARCHAR(8) NOT NULL COMMENT '上班时间（如：09:00:00）',
    work_end_time VARCHAR(8) NOT NULL COMMENT '下班时间（如：18:00:00）',
    late_allow_minutes INTEGER NOT NULL DEFAULT 0 COMMENT '允许迟到时间（分钟）',
    early_leave_allow_minutes INTEGER NOT NULL DEFAULT 0 COMMENT '允许早退时间（分钟）',
    enable VARCHAR(1) NOT NULL DEFAULT '1' COMMENT '是否启用（0-否 1-是）',
    group_id BIGINT NOT NULL COMMENT '考勤组ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注'
);

COMMENT ON TABLE attendance_rule IS '考勤规则表';
CREATE INDEX idx_attendance_rule_group_id ON attendance_rule(group_id);
CREATE INDEX idx_attendance_rule_del_flag ON attendance_rule(del_flag);

-- 4. 考勤用户表
CREATE TABLE IF NOT EXISTS attendance_user (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    location_id BIGINT NOT NULL COMMENT '考勤地点ID',
    user_type VARCHAR(1) NOT NULL COMMENT '用户类型（1-PC考勤用户 2-自由打卡用户）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_user IS '考勤用户表';
CREATE INDEX idx_attendance_user_user_id ON attendance_user(user_id);
CREATE INDEX idx_attendance_user_location_id ON attendance_user(location_id);
CREATE INDEX idx_attendance_user_user_type ON attendance_user(user_type);
CREATE INDEX idx_attendance_user_del_flag ON attendance_user(del_flag);
CREATE UNIQUE INDEX uk_attendance_user_user_id ON attendance_user(user_id) WHERE del_flag = '0';

-- 5. 考勤组用户关联表
CREATE TABLE IF NOT EXISTS attendance_group_user (
    id BIGSERIAL PRIMARY KEY,
    uuid VARCHAR(32) NOT NULL COMMENT '考勤组UUID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_group_user IS '考勤组用户关联表';
CREATE INDEX idx_attendance_group_user_uuid ON attendance_group_user(uuid);
CREATE INDEX idx_attendance_group_user_user_id ON attendance_group_user(user_id);
CREATE INDEX idx_attendance_group_user_del_flag ON attendance_group_user(del_flag);

-- 6. 打卡记录表
CREATE TABLE IF NOT EXISTS attendance_checkin_record (
    id BIGSERIAL PRIMARY KEY,
    location_id BIGINT COMMENT '考勤地点ID',
    rule_id BIGINT COMMENT '考勤规则ID',
    group_id BIGINT COMMENT '考勤组ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_name VARCHAR(100) NOT NULL COMMENT '用户名称',
    dept_id BIGINT COMMENT '部门ID',
    dept_name VARCHAR(200) COMMENT '部门名称',
    check_in_date VARCHAR(10) NOT NULL COMMENT '打卡日期（yyyy-MM-dd）',
    check_in_time VARCHAR(8) NOT NULL COMMENT '打卡时间（HH:mm:ss）',
    check_in_type VARCHAR(1) NOT NULL COMMENT '打卡类型（1-上班打卡 2-下班打卡）',
    check_in_type_name VARCHAR(20) COMMENT '打卡类型名称',
    status VARCHAR(20) DEFAULT '正常' COMMENT '考勤状态（正常/迟到/早退/缺勤）',
    shift_name VARCHAR(100) COMMENT '班次',
    abnormal_minutes INTEGER DEFAULT 0 COMMENT '迟到/早退时长（分钟）',
    device VARCHAR(1) NOT NULL COMMENT '数据来源（1-PC 2-手机）',
    device_name VARCHAR(20) COMMENT '打卡设备名称',
    ip_address VARCHAR(50) COMMENT '打卡IP地址',
    actual_address VARCHAR(500) COMMENT '实际打卡地点',
    actual_longitude DECIMAL(10, 6) COMMENT '实际打卡经度',
    actual_latitude DECIMAL(10, 6) COMMENT '实际打卡纬度',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注'
);

COMMENT ON TABLE attendance_checkin_record IS '打卡记录表';
CREATE INDEX idx_checkin_record_user_id ON attendance_checkin_record(user_id);
CREATE INDEX idx_checkin_record_check_date ON attendance_checkin_record(check_in_date);
CREATE INDEX idx_checkin_record_user_date ON attendance_checkin_record(user_id, check_in_date);
CREATE INDEX idx_checkin_record_del_flag ON attendance_checkin_record(del_flag);

-- 7. 每日考勤汇总表
CREATE TABLE IF NOT EXISTS attendance_daily_summary (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    check_date VARCHAR(10) NOT NULL COMMENT '考勤日期（yyyy-MM-dd）',
    check_in_time VARCHAR(8) COMMENT '上班打卡时间',
    check_out_time VARCHAR(8) COMMENT '下班打卡时间',
    check_in_status VARCHAR(20) COMMENT '上班打卡状态',
    check_out_status VARCHAR(20) COMMENT '下班打卡状态',
    location_id BIGINT COMMENT '考勤地点ID',
    group_id BIGINT COMMENT '考勤组ID',
    absent VARCHAR(1) DEFAULT '0' COMMENT '是否旷工（0-否 1-是）',
    late_minutes INTEGER DEFAULT 0 COMMENT '迟到时长（分钟）',
    early_leave_minutes INTEGER DEFAULT 0 COMMENT '早退时长（分钟）',
    complete_check VARCHAR(1) DEFAULT '1' COMMENT '是否完整打卡（0-否 1-是）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_daily_summary IS '每日考勤汇总表';
CREATE INDEX idx_daily_summary_user_id ON attendance_daily_summary(user_id);
CREATE INDEX idx_daily_summary_check_date ON attendance_daily_summary(check_date);
CREATE INDEX idx_daily_summary_user_date ON attendance_daily_summary(user_id, check_date);
CREATE INDEX idx_daily_summary_del_flag ON attendance_daily_summary(del_flag);
CREATE UNIQUE INDEX uk_daily_summary_user_date ON attendance_daily_summary(user_id, check_date) WHERE del_flag = '0';

-- 8. 外勤打卡记录表
CREATE TABLE IF NOT EXISTS attendance_outside_checkin (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_name VARCHAR(100) COMMENT '用户名称',
    dept_id BIGINT COMMENT '部门ID',
    dept_name VARCHAR(200) COMMENT '部门名称',
    check_type VARCHAR(1) NOT NULL COMMENT '签到类型（1-出差 2-外出 3-其他）',
    check_type_name VARCHAR(20) COMMENT '签到类型名称',
    check_date VARCHAR(10) NOT NULL COMMENT '打卡日期（yyyy-MM-dd）',
    check_time VARCHAR(8) NOT NULL COMMENT '打卡时间（HH:mm:ss）',
    location_name VARCHAR(200) NOT NULL COMMENT '地点名称',
    address VARCHAR(500) NOT NULL COMMENT '地点地址',
    longitude DECIMAL(10, 6) NOT NULL COMMENT '经度',
    latitude DECIMAL(10, 6) NOT NULL COMMENT '纬度',
    remark VARCHAR(500) COMMENT '备注',
    attachments TEXT COMMENT '附件URL列表（JSON格式）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_outside_checkin IS '外勤打卡记录表';
CREATE INDEX idx_outside_checkin_user_id ON attendance_outside_checkin(user_id);
CREATE INDEX idx_outside_checkin_check_date ON attendance_outside_checkin(check_date);
CREATE INDEX idx_outside_checkin_del_flag ON attendance_outside_checkin(del_flag);

-- 9. 考勤配置表
CREATE TABLE IF NOT EXISTS attendance_config (
    id BIGSERIAL PRIMARY KEY,
    limit_enabled VARCHAR(1) NOT NULL DEFAULT '1' COMMENT '是否启用打卡时间限制（0-否 1-是）',
    remind_minutes INTEGER DEFAULT 30 COMMENT '打卡提醒时间（分钟）',
    remind_enabled VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '是否启用提醒（0-否 1-是）',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) NOT NULL DEFAULT '0' COMMENT '删除标志（0-正常 1-删除）'
);

COMMENT ON TABLE attendance_config IS '考勤配置表';

-- 插入默认考勤配置
INSERT INTO attendance_config (limit_enabled, remind_minutes, remind_enabled)
SELECT '1', 30, '0' WHERE NOT EXISTS (SELECT 1 FROM attendance_config LIMIT 1);

-- =============================================================
-- 初始化测试数据（可选）
-- =============================================================

-- 插入测试考勤地点
INSERT INTO attendance_location (loc_name, address, longitude, latitude, check_radius, allow_outside, create_by)
VALUES ('总部办公室', '北京市朝阳区某某路123号', 116.407526, 39.904214, 200, '0', 'admin');

-- 插入测试考勤组
INSERT INTO attendance_group (group_name, uuid, start_time, end_time, enable, create_by)
VALUES ('标准班次', 'std001', '09:00:00', '18:00:00', '1', 'admin');

-- 插入测试考勤规则
INSERT INTO attendance_rule (rule_name, work_start_time, work_end_time, late_allow_minutes, early_leave_allow_minutes, group_id, create_by)
VALUES ('标准规则', '09:00:00', '18:00:00', 30, 30, 1, 'admin');
