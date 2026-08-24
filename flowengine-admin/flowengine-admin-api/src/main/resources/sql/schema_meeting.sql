-- ============================================================
-- 会议管理模块数据库表结构
-- FlowEngine 会议管理模块
-- ============================================================

-- ----------------------------
-- 1. 会议主表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting;
CREATE TABLE oa_meeting (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '会议ID',
    title VARCHAR(255) NOT NULL COMMENT '会议标题',
    type VARCHAR(50) DEFAULT NULL COMMENT '会议类型',
    status VARCHAR(20) DEFAULT 'not_started' COMMENT '会议状态: not_started-未开始, starting-即将开始, ongoing-进行中, completed-已完成',
    begin_date TIMESTAMP DEFAULT NULL COMMENT '开始时间',
    end_date TIMESTAMP DEFAULT NULL COMMENT '结束时间',
    deadline TIMESTAMP DEFAULT NULL COMMENT '报名截止时间',
    content TEXT DEFAULT NULL COMMENT '会议内容',
    room_id VARCHAR(64) DEFAULT NULL COMMENT '会议室ID',
    host_user_id BIGINT DEFAULT NULL COMMENT '主持人ID',
    log_user_id BIGINT DEFAULT NULL COMMENT '记录人ID',
    convenor BIGINT DEFAULT NULL COMMENT '发起人ID',
    notice_text VARCHAR(500) DEFAULT NULL COMMENT '通知文本',
    notice_type VARCHAR(50) DEFAULT NULL COMMENT '通知类型',
    notice_before_minutes INT DEFAULT 30 COMMENT '提前多少分钟提醒',
    notice_times INT DEFAULT 1 COMMENT '提醒次数',
    notice_time_interval INT DEFAULT 10 COMMENT '提醒间隔(分钟)',
    user_count INT DEFAULT 0 COMMENT '参与人数',
    notice_text1 VARCHAR(500) DEFAULT NULL COMMENT '通知文本1',
    notice_type1 VARCHAR(50) DEFAULT NULL COMMENT '通知类型1',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    INDEX idx_title (title),
    INDEX idx_status (status),
    INDEX idx_begin_date (begin_date),
    INDEX idx_room_id (room_id),
    INDEX idx_host_user_id (host_user_id),
    INDEX idx_convenor (convenor),
    INDEX idx_create_time (create_time),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议主表';

-- ----------------------------
-- 2. 会议室表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_room;
CREATE TABLE oa_meeting_room (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '会议室ID',
    name VARCHAR(100) NOT NULL COMMENT '会议室名称',
    address VARCHAR(255) DEFAULT NULL COMMENT '会议室地点',
    type VARCHAR(50) DEFAULT NULL COMMENT '会议室类型',
    capacity INT DEFAULT 0 COMMENT '会议室容量',
    device VARCHAR(255) DEFAULT NULL COMMENT '会议室设备',
    company_id BIGINT DEFAULT NULL COMMENT '归属公司ID',
    memo VARCHAR(500) DEFAULT NULL COMMENT '备注',
    open_days VARCHAR(50) DEFAULT '1,2,3,4,5' COMMENT '开放日(逗号分隔)',
    begin_open_time VARCHAR(10) DEFAULT '08:00' COMMENT '开始开放时间',
    end_open_time VARCHAR(10) DEFAULT '18:00' COMMENT '结束开放时间',
    sort_num INT DEFAULT 0 COMMENT '排序号',
    status CHAR(1) DEFAULT '1' COMMENT '状态(0-停用, 1-启用)',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_name (name),
    INDEX idx_company_id (company_id),
    INDEX idx_status (status),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议室表';

-- ----------------------------
-- 3. 会议参与人表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_person;
CREATE TABLE oa_meeting_person (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'ID',
    meeting_id VARCHAR(64) NOT NULL COMMENT '会议ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_name VARCHAR(100) DEFAULT NULL COMMENT '用户名称',
    user_avatar VARCHAR(255) DEFAULT NULL COMMENT '用户头像',
    type CHAR(1) DEFAULT '1' COMMENT '类型: 1-参与, 2-请假',
    join_flag CHAR(1) DEFAULT '1' COMMENT '报名标识: 0-不参加, 1-参加',
    sign_flag CHAR(1) DEFAULT '0' COMMENT '签到标识: 0-未签到, 1-已签到',
    sign_date TIMESTAMP DEFAULT NULL COMMENT '签到时间',
    read_flag INT DEFAULT 0 COMMENT '是否已读: 0-未读, 1-已读',
    memo VARCHAR(500) DEFAULT NULL COMMENT '备注',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_meeting_id (meeting_id),
    INDEX idx_user_id (user_id),
    INDEX idx_join_flag (join_flag),
    INDEX idx_sign_flag (sign_flag),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议参与人表';

-- ----------------------------
-- 4. 会议参与部门表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_dept;
CREATE TABLE oa_meeting_dept (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'ID',
    meeting_id VARCHAR(64) NOT NULL COMMENT '会议ID',
    dept_id BIGINT NOT NULL COMMENT '部门ID',
    dept_name VARCHAR(100) DEFAULT NULL COMMENT '部门名称',
    type CHAR(1) DEFAULT '1' COMMENT '类型: 1-参与, 2-请假',
    join_count INT DEFAULT 0 COMMENT '报名人数',
    leave_count INT DEFAULT 0 COMMENT '请假人数',
    read_flag INT DEFAULT 0 COMMENT '是否已读: 0-未读, 1-已读',
    memo VARCHAR(500) DEFAULT NULL COMMENT '备注',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_meeting_id (meeting_id),
    INDEX idx_dept_id (dept_id),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议参与部门表';

-- ----------------------------
-- 5. 会议部门人员表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_dept_person;
CREATE TABLE oa_meeting_dept_person (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'ID',
    meeting_id VARCHAR(64) NOT NULL COMMENT '会议ID',
    dept_id BIGINT NOT NULL COMMENT '部门ID',
    dept_name VARCHAR(100) DEFAULT NULL COMMENT '部门名称',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    user_name VARCHAR(100) DEFAULT NULL COMMENT '用户名称',
    user_avatar VARCHAR(255) DEFAULT NULL COMMENT '用户头像',
    type CHAR(1) DEFAULT '1' COMMENT '类型: 1-参与, 2-请假',
    sign_flag INT DEFAULT 0 COMMENT '签到标识: 0-未签到, 1-已签到',
    sign_date TIMESTAMP DEFAULT NULL COMMENT '签到时间',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_meeting_id (meeting_id),
    INDEX idx_dept_id (dept_id),
    INDEX idx_user_id (user_id),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议部门人员表';

-- ----------------------------
-- 6. 会议议程表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_agenda;
CREATE TABLE oa_meeting_agenda (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '议程ID',
    meeting_id VARCHAR(64) NOT NULL COMMENT '会议ID',
    sort INT DEFAULT 1 COMMENT '排序号',
    title VARCHAR(255) DEFAULT NULL COMMENT '议程标题',
    content TEXT DEFAULT NULL COMMENT '议程内容',
    report_dept_id BIGINT DEFAULT NULL COMMENT '汇报部门ID',
    report_dept_name VARCHAR(100) DEFAULT NULL COMMENT '汇报部门名称',
    report_user_id BIGINT DEFAULT NULL COMMENT '汇报人ID',
    report_user_name VARCHAR(100) DEFAULT NULL COMMENT '汇报人名称',
    report_user_avatar VARCHAR(255) DEFAULT NULL COMMENT '汇报人头像',
    conclusion TEXT DEFAULT NULL COMMENT '议题结论',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_meeting_id (meeting_id),
    INDEX idx_sort (sort),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议议程表';

-- ----------------------------
-- 7. 会议纪要表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_minutes;
CREATE TABLE oa_meeting_minutes (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '纪要ID',
    meeting_id VARCHAR(64) NOT NULL COMMENT '会议ID',
    title VARCHAR(255) DEFAULT NULL COMMENT '纪要标题',
    content TEXT DEFAULT NULL COMMENT '纪要内容',
    memo VARCHAR(500) DEFAULT NULL COMMENT '特别备注',
    notice_text VARCHAR(500) DEFAULT NULL COMMENT '通知文本',
    notice_type VARCHAR(50) DEFAULT NULL COMMENT '通知类型',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_meeting_id (meeting_id),
    INDEX idx_create_time (create_time),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议纪要表';

-- ----------------------------
-- 8. 会议纪要议程表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_minutes_agenda;
CREATE TABLE oa_meeting_minutes_agenda (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT 'ID',
    minutes_id VARCHAR(64) NOT NULL COMMENT '会议纪要ID',
    title VARCHAR(255) DEFAULT NULL COMMENT '议程标题',
    content TEXT DEFAULT NULL COMMENT '讨论内容',
    report_dept_id BIGINT DEFAULT NULL COMMENT '汇报部门ID',
    report_dept_name VARCHAR(100) DEFAULT NULL COMMENT '汇报部门名称',
    report_user_id BIGINT DEFAULT NULL COMMENT '汇报人ID',
    report_user_name VARCHAR(100) DEFAULT NULL COMMENT '汇报人名称',
    report_user_avatar VARCHAR(255) DEFAULT NULL COMMENT '汇报人头像',
    conclusion TEXT DEFAULT NULL COMMENT '议题结论',
    create_by VARCHAR(64) DEFAULT NULL COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT NULL COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0-存在, 1-删除)',
    INDEX idx_minutes_id (minutes_id),
    INDEX idx_del_flag (del_flag)
) COMMENT '会议纪要议程表';

-- ----------------------------
-- 9. 会议操作日志表
-- ----------------------------
DROP TABLE IF EXISTS oa_meeting_log;
CREATE TABLE oa_meeting_log (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '日志ID',
    table_id VARCHAR(64) DEFAULT NULL COMMENT '关联表ID',
    table_name VARCHAR(50) DEFAULT NULL COMMENT '表名',
    operation_type VARCHAR(50) DEFAULT NULL COMMENT '操作类型',
    user_id BIGINT DEFAULT NULL COMMENT '用户ID',
    user_name VARCHAR(100) DEFAULT NULL COMMENT '用户名',
    memo VARCHAR(500) DEFAULT NULL COMMENT '日志内容',
    ip_address VARCHAR(50) DEFAULT NULL COMMENT 'IP地址',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_table_id (table_id),
    INDEX idx_table_name (table_name),
    INDEX idx_user_id (user_id),
    INDEX idx_create_time (create_time)
) COMMENT '会议操作日志表';

-- ----------------------------
-- 10. 字典数据: 会议类型
-- ----------------------------
-- 需要在 sys_dict_data 表中添加 oa_meeting_type 字典类型
-- INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, remark, create_by, create_time) VALUES
-- (NEXT VALUE FOR seq_sys_dict_data, 1, '周例会', 'weekly', 'oa_meeting_type', '', 'default', '周例会', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 2, '月例会', 'monthly', 'oa_meeting_type', '', 'default', '月例会', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 3, '专题会议', 'special', 'oa_meeting_type', '', 'default', '专题会议', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 4, '项目会议', 'project', 'oa_meeting_type', '', 'default', '项目会议', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 5, '其他', 'other', 'oa_meeting_type', '', 'default', '其他', 'admin', NOW());

-- ----------------------------
-- 11. 字典数据: 会议室类型
-- ----------------------------
-- 需要在 sys_dict_data 表中添加 oa_meeting_room_type 字典类型
-- INSERT INTO sys_dict_data (dict_code, dict_sort, dict_label, dict_value, dict_type, css_class, list_class, remark, create_by, create_time) VALUES
-- (NEXT VALUE FOR seq_sys_dict_data, 1, '小型会议室', 'small', 'oa_meeting_room_type', '', 'default', '小型会议室', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 2, '中型会议室', 'medium', 'oa_meeting_room_type', '', 'default', '中型会议室', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 3, '大型会议室', 'large', 'oa_meeting_room_type', '', 'default', '大型会议室', 'admin', NOW()),
-- (NEXT VALUE FOR seq_sys_dict_data, 4, '多功能厅', 'multi', 'oa_meeting_room_type', '', 'default', '多功能厅', 'admin', NOW());

-- ============================================================
-- 测试数据
-- ============================================================

-- 插入会议室测试数据
-- INSERT INTO oa_meeting_room (id, name, address, type, capacity, device, status, create_by, create_time) VALUES
-- ('room001', '第一会议室', 'A栋1楼101室', 'medium', 20, '投影仪,音响,白板,麦克风', '1', 'admin', NOW()),
-- ('room002', '第二会议室', 'A栋2楼201室', 'small', 10, '投影仪,白板', '1', 'admin', NOW()),
-- ('room003', '第三会议室', 'B栋1楼101室', 'large', 50, '投影仪,音响,白板,视频会议设备', '1', 'admin', NOW()),
-- ('room004', '多功能厅', 'C栋3楼301室', 'multi', 100, '投影仪,音响,舞台灯光,视频会议设备', '1', 'admin', NOW());

-- 插入会议测试数据
-- INSERT INTO oa_meeting (id, title, type, status, begin_date, end_date, deadline, content, room_id, host_user_id, log_user_id, convenor, create_by, create_time) VALUES
-- ('meeting001', '2024年度工作规划会议', 'yearly', 'completed', '2024-01-15 09:00:00', '2024-01-15 12:00:00', '2024-01-14 18:00:00', '讨论2024年度工作规划和目标', 'room003', 1, 2, 1, 'admin', NOW()),
-- ('meeting002', '项目周例会', 'project', 'ongoing', '2024-03-20 14:00:00', '2024-03-20 15:30:00', '2024-03-20 10:00:00', '项目进度汇报和问题讨论', 'room001', 1, 2, 1, 'admin', NOW()),
-- ('meeting003', '技术分享会', 'special', 'not_started', '2024-04-01 15:00:00', '2024-04-01 17:00:00', '2024-03-31 18:00:00', '新技术分享和讨论', 'room002', 3, 1, 3, 'admin', NOW());
