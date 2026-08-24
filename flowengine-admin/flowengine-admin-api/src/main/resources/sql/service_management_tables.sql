-- ============================================================
-- 服务管理模块数据库表结构
-- 数据库: flowable (PostgreSQL)
-- 编码: UTF-8
-- ============================================================

-- ----------------------------
-- 1. 服务专题表 (oa_service_special)
-- ----------------------------
DROP TABLE IF EXISTS oa_service_special;
CREATE TABLE oa_service_special (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    comprehensive_name VARCHAR(200) NOT NULL COMMENT '专题名称',
    comprehensive_column_id VARCHAR(64) COMMENT '栏目ID',
    comprehensive_column_name VARCHAR(200) COMMENT '栏目名称',
    comprehensive_type VARCHAR(64) COMMENT '类型ID',
    comprehensive_type_name VARCHAR(200) COMMENT '类型名称',
    comprehensive_image VARCHAR(500) COMMENT '封面图片',
    show_right CHAR(1) DEFAULT '0' COMMENT '是否显示右侧区域: 0-否 1-是',
    head_title VARCHAR(200) COMMENT '头部标题',
    head_color VARCHAR(50) COMMENT '标题颜色',
    head_width VARCHAR(20) COMMENT '应用详情宽度(%)',
    head_height VARCHAR(20) COMMENT '应用详情高度(px)',
    head_image VARCHAR(500) COMMENT '头部图片',
    head_content TEXT COMMENT '头部内容',
    head_type TEXT COMMENT '头部设置(JSON)',
    head_background_type CHAR(1) DEFAULT '0' COMMENT '头部背景类型: 0-颜色 1-图片',
    head_gradient TEXT COMMENT '头部渐变色配置(JSON)',
    tab_type TEXT COMMENT '中间Tab设置(JSON)',
    right_type TEXT COMMENT '右区设置(JSON)',
    background_type CHAR(1) DEFAULT '0' COMMENT '背景类型: 0-颜色 1-图片',
    gradient TEXT COMMENT '背景渐变色配置(JSON)',
    user_list TEXT COMMENT '授权用户列表(JSON)',
    dept_list TEXT COMMENT '授权部门列表(JSON)',
    role_list TEXT COMMENT '授权角色列表(JSON)',
    router VARCHAR(500) COMMENT '路由URL',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志: 0-存在 1-删除',
    tenant_code VARCHAR(12) DEFAULT '' COMMENT '租户编码'
) WITH (OIDS=FALSE);
COMMENT ON TABLE oa_service_special IS '服务专题表';

-- 创建索引
CREATE INDEX idx_service_special_column ON oa_service_special(comprehensive_column_id);
CREATE INDEX idx_service_special_type ON oa_service_special(comprehensive_type);
CREATE INDEX idx_service_special_del_flag ON oa_service_special(del_flag);
CREATE INDEX idx_service_special_create_time ON oa_service_special(create_time DESC);

-- ----------------------------
-- 2. 工作专题表 (oa_work_special)
-- ----------------------------
DROP TABLE IF EXISTS oa_work_special;
CREATE TABLE oa_work_special (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    name VARCHAR(200) NOT NULL COMMENT '专题名称',
    column_id VARCHAR(64) COMMENT '栏目ID',
    column_name VARCHAR(200) COMMENT '栏目名称',
    type VARCHAR(64) COMMENT '类型ID',
    type_name VARCHAR(200) COMMENT '类型名称',
    image VARCHAR(500) COMMENT '封面图片',
    logo VARCHAR(500) COMMENT 'Logo',
    background_type CHAR(1) DEFAULT '0' COMMENT '背景类型: 0-颜色 1-图片',
    gradient TEXT COMMENT '背景渐变色配置(JSON)',
    show_right CHAR(1) DEFAULT '0' COMMENT '是否显示右侧区域: 0-否 1-是',
    application_id VARCHAR(64) COMMENT '应用ID',
    classification VARCHAR(200) COMMENT '分类',
    default_app VARCHAR(64) COMMENT '默认应用',
    menu_id VARCHAR(64) COMMENT '菜单ID',
    style TEXT COMMENT '样式配置(JSON)',
    role_button TEXT COMMENT '角色按钮配置(JSON)',
    head_title VARCHAR(200) COMMENT '头部标题',
    head_color VARCHAR(50) COMMENT '标题颜色',
    head_width VARCHAR(20) COMMENT '应用详情宽度(%)',
    head_height VARCHAR(20) COMMENT '应用详情高度(px)',
    head_content TEXT COMMENT '头部内容',
    head_type TEXT COMMENT '头部设置(JSON)',
    head_background_type CHAR(1) DEFAULT '0' COMMENT '头部背景类型: 0-颜色 1-图片',
    head_gradient TEXT COMMENT '头部渐变色配置(JSON)',
    tab_type TEXT COMMENT '中间Tab设置(JSON)',
    right_type TEXT COMMENT '右区设置(JSON)',
    user_list TEXT COMMENT '授权用户列表(JSON)',
    dept_list TEXT COMMENT '授权部门列表(JSON)',
    role_list TEXT COMMENT '授权角色列表(JSON)',
    router VARCHAR(500) COMMENT '路由URL',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志: 0-存在 1-删除',
    tenant_code VARCHAR(12) DEFAULT '' COMMENT '租户编码'
) WITH (OIDS=FALSE);
COMMENT ON TABLE oa_work_special IS '工作专题表';

-- 创建索引
CREATE INDEX idx_work_special_column ON oa_work_special(column_id);
CREATE INDEX idx_work_special_type ON oa_work_special(type);
CREATE INDEX idx_work_special_del_flag ON oa_work_special(del_flag);
CREATE INDEX idx_work_special_create_time ON oa_work_special(create_time DESC);

-- ----------------------------
-- 3. 服务咨询表 (oa_service_consult)
-- ----------------------------
DROP TABLE IF EXISTS oa_service_consult;
CREATE TABLE oa_service_consult (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    service_id VARCHAR(64) NOT NULL COMMENT '服务ID(关联服务专题)',
    service_name VARCHAR(200) COMMENT '服务名称',
    user_id BIGINT COMMENT '用户ID',
    user_name VARCHAR(100) COMMENT '用户名称',
    user_avatar VARCHAR(500) COMMENT '用户头像',
    question TEXT NOT NULL COMMENT '咨询问题',
    answer TEXT COMMENT '回复内容',
    answer_time TIMESTAMP COMMENT '回复时间',
    answer_by VARCHAR(64) COMMENT '回复人',
    status INTEGER DEFAULT 0 COMMENT '状态: 0-待回复 1-已回复',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag CHAR(1) DEFAULT '0' COMMENT '删除标志: 0-存在 1-删除',
    tenant_code VARCHAR(12) DEFAULT '' COMMENT '租户编码'
) WITH (OIDS=FALSE);
COMMENT ON TABLE oa_service_consult IS '服务咨询表';

-- 创建索引
CREATE INDEX idx_service_consult_service_id ON oa_service_consult(service_id);
CREATE INDEX idx_service_consult_user_id ON oa_service_consult(user_id);
CREATE INDEX idx_service_consult_status ON oa_service_consult(status);
CREATE INDEX idx_service_consult_del_flag ON oa_service_consult(del_flag);
CREATE INDEX idx_service_consult_create_time ON oa_service_consult(create_time DESC);

-- ----------------------------
-- 4. 插入示例数据
-- ----------------------------

-- 服务专题示例数据
INSERT INTO oa_service_special (id, comprehensive_name, comprehensive_column_id, comprehensive_column_name, comprehensive_type, comprehensive_type_name, show_right, background_type, create_by, create_time, del_flag) VALUES
('1', '公共服务专题', '1', '默认栏目', 'type1', '默认类型', '1', '0', 'admin', CURRENT_TIMESTAMP, '0'),
('2', '便民服务专题', '1', '默认栏目', 'type2', '服务类型', '0', '0', 'admin', CURRENT_TIMESTAMP, '0'),
('3', '企业服务专题', '2', '服务栏目', 'type1', '默认类型', '1', '1', 'admin', CURRENT_TIMESTAMP, '0');

-- 工作专题示例数据
INSERT INTO oa_work_special (id, name, column_id, column_name, type, type_name, show_right, background_type, create_by, create_time, del_flag) VALUES
('w1', '政务服务平台', '1', '默认栏目', 'type1', '默认类型', '1', '0', 'admin', CURRENT_TIMESTAMP, '0'),
('w2', '公共服务平台', '1', '默认栏目', 'type2', '服务类型', '0', '0', 'admin', CURRENT_TIMESTAMP, '0'),
('w3', '企业办事平台', '3', '办事栏目', 'type1', '默认类型', '1', '1', 'admin', CURRENT_TIMESTAMP, '0');

-- 服务咨询示例数据
INSERT INTO oa_service_consult (id, service_id, service_name, user_id, user_name, question, status, create_by, create_time, del_flag) VALUES
('c1', '1', '公共服务专题', 1, '测试用户', '这个服务怎么办理？', 0, 'system', CURRENT_TIMESTAMP, '0'),
('c2', '1', '公共服务专题', 1, '测试用户', '需要准备什么材料？', 1, 'system', CURRENT_TIMESTAMP, '0');

-- 更新咨询回复
UPDATE oa_service_consult SET answer = '请携带身份证到服务大厅办理', answer_time = CURRENT_TIMESTAMP, answer_by = 'admin', status = 1 WHERE id = 'c2';

-- ============================================================
-- 执行完成
-- ============================================================
