-- =============================================
-- 门户模块数据库表结构
-- FlowEngine 门户仪表盘模块
-- 生成时间：2026-04-20
-- =============================================

-- 1. 门户面板配置表
CREATE TABLE IF NOT EXISTS sys_portal_panel (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '面板ID',
    panel_code VARCHAR(50) NOT NULL COMMENT '面板编码',
    panel_name VARCHAR(100) NOT NULL COMMENT '面板名称',
    panel_type VARCHAR(20) DEFAULT NULL COMMENT '面板类型(flow=流程类,project=项目类,custom=自定义,data=数据类)',
    category VARCHAR(50) DEFAULT NULL COMMENT '分类',
    icon VARCHAR(255) DEFAULT NULL COMMENT '图标',
    description VARCHAR(500) DEFAULT NULL COMMENT '描述',
    config_json TEXT DEFAULT NULL COMMENT '配置JSON',
    data_api VARCHAR(255) DEFAULT NULL COMMENT '数据API',
    component_path VARCHAR(255) DEFAULT NULL COMMENT '组件路径',
    sort_no INT DEFAULT 0 COMMENT '排序号',
    status CHAR(1) DEFAULT '0' COMMENT '状态(0=正常,1=停用)',
    user_configurable CHAR(1) DEFAULT '1' COMMENT '是否用户可配置(0=否,1=是)',
    default_span INT DEFAULT 12 COMMENT '默认宽度',
    default_height INT DEFAULT 300 COMMENT '默认高度',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0=存在,1=删除)',
    UNIQUE KEY uk_panel_code (panel_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门户面板配置表';

-- 2. 门户用户布局表
CREATE TABLE IF NOT EXISTS sys_portal_user_layout (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '布局ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    layout_name VARCHAR(100) NOT NULL COMMENT '布局名称',
    layout_type VARCHAR(20) DEFAULT 'home' COMMENT '布局类型(home=首页,project=项目页)',
    layout_config TEXT DEFAULT NULL COMMENT '布局配置JSON',
    is_default CHAR(1) DEFAULT '0' COMMENT '是否默认布局(0=否,1=是)',
    status CHAR(1) DEFAULT '0' COMMENT '状态(0=正常,1=停用)',
    sort_no INT DEFAULT 0 COMMENT '排序号',
    remark VARCHAR(500) DEFAULT NULL COMMENT '备注',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0=存在,1=删除)',
    KEY idx_user_id (user_id),
    KEY idx_layout_type (layout_type),
    KEY idx_user_type (user_id, layout_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门户用户布局表';

-- 3. 门户快捷方式表
CREATE TABLE IF NOT EXISTS sys_portal_shortcut (
    id VARCHAR(64) NOT NULL PRIMARY KEY COMMENT '快捷方式ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    name VARCHAR(50) NOT NULL COMMENT '快捷方式名称',
    icon VARCHAR(255) DEFAULT NULL COMMENT '快捷方式图标',
    url VARCHAR(255) NOT NULL COMMENT '快捷方式URL',
    shortcut_type VARCHAR(20) DEFAULT 'custom' COMMENT '类型(system=系统应用,custom=自定义链接)',
    external_app VARCHAR(50) DEFAULT NULL COMMENT '外部应用标识',
    sort_no INT DEFAULT 0 COMMENT '排序号',
    status CHAR(1) DEFAULT '0' COMMENT '状态(0=正常,1=停用)',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志(0=存在,1=删除)',
    KEY idx_user_id (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_general_ci COMMENT='门户快捷方式表';

-- =============================================
-- 初始化默认面板数据
-- =============================================
INSERT INTO sys_portal_panel (id, panel_code, panel_name, panel_type, category, icon, description, config_json, data_api, component_path, sort_no, status, user_configurable, default_span, default_height, create_by, del_flag) VALUES
-- 流程相关面板
('panel_001', 'flow_todo', '流程待办', 'flow', 'workflow', 'i-carbon:task-complete', '显示待办流程和统计', '{}', '/portal/panel/data/todo', 'portal/panel/data/todo', 1, '0', '1', 12, 300, 'system', '0'),
('panel_002', 'flow_pie', '流程统计', 'flow', 'workflow', 'i-carbon:chart-pie', '流程状态饼图和柱状图', '{}', '/portal/panel/data/flow', 'portal/panel/data/flow', 2, '0', '1', 12, 350, 'system', '0'),
-- 用户信息面板
('panel_003', 'user_info', '用户信息', 'custom', 'user', 'i-carbon:user', '用户信息和快捷入口', '{"style":"styleOne","backgroundType":1,"backgroundColor":"linear-gradient(135deg, #667eea 0%, #764ba2 100%)"}', '/portal/panel/data/user', 'portal/panel/data/user', 3, '0', '0', 12, 200, 'system', '0'),
-- 项目面板
('panel_004', 'project', '项目管理', 'project', 'project', 'i-carbon:folder-details', '项目列表和进度', '{}', '/portal/panel/data/project', 'portal/panel/data/project', 4, '0', '1', 12, 300, 'system', '0'),
-- 数据面板
('panel_005', 'excel_data', 'Excel数据', 'data', 'data', 'i-carbon:table', 'Excel数据导入和展示', '{}', '/portal/panel/data/excel', 'portal/panel/data/excel', 5, '0', '1', 12, 400, 'system', '0'),
-- 自定义布局面板
('panel_006', 'custom_layout', '自定义布局', 'custom', 'custom', 'i-carbon:layout', '自由组合的面板布局', '{}', '/portal/panel/data/custom', 'portal/panel/data/custom', 6, '0', '1', 12, 300, 'system', '0');

-- =============================================
-- 初始化默认快捷方式
-- =============================================
INSERT INTO sys_portal_shortcut (id, user_id, name, icon, url, shortcut_type, external_app, sort_no, status, create_by, del_flag) VALUES
('shortcut_001', 0, '审批', '/icons/approve.svg', '/workflow/todo', 'system', 'approve', 1, '0', 'system', '0'),
('shortcut_002', 0, '考勤', '/icons/attendance.svg', '/attendance', 'system', 'attendance', 2, '0', 'system', '0'),
('shortcut_003', 0, '日程', '/icons/calendar.svg', '/calendar', 'system', 'calendar', 3, '0', 'system', '0'),
('shortcut_004', 0, '邮件', '/icons/mail.svg', '/mail', 'system', 'mail', 4, '0', 'system', '0'),
('shortcut_005', 0, '云盘', '/icons/drive.svg', '/drive', 'system', 'drive', 5, '0', 'system', '0'),
('shortcut_006', 0, '会议', '/icons/meeting.svg', '/meeting', 'system', 'meeting', 6, '0', 'system', '0'),
('shortcut_007', 0, '报表', '/icons/report.svg', '/report', 'system', 'report', 7, '0', 'system', '0'),
('shortcut_008', 0, '通讯录', '/icons/contact.svg', '/contact', 'system', 'contact', 8, '0', 'system', '0');
