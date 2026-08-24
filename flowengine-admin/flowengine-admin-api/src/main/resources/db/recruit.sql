-- ===============================================
-- 招聘管理模块数据库表结构
-- 数据库: PostgreSQL
-- 作者: FlowEngine
-- ===============================================

-- 1. 招聘信息表
CREATE TABLE IF NOT EXISTS fe_recruit_post (
    id BIGSERIAL PRIMARY KEY,
    post_name VARCHAR(100) NOT NULL COMMENT '岗位名称',
    post_code VARCHAR(50) COMMENT '岗位编码',
    recruit_num INTEGER DEFAULT 1 COMMENT '招聘人数',
    apply_num INTEGER DEFAULT 0 COMMENT '已投递人数',
    salary_min DECIMAL(12, 2) COMMENT '薪资范围-最低',
    salary_max DECIMAL(12, 2) COMMENT '薪资范围-最高',
    salary_unit VARCHAR(20) DEFAULT 'month' COMMENT '薪资单位（月薪/年薪）',
    work_address VARCHAR(200) COMMENT '工作地点',
    post_type VARCHAR(20) COMMENT '职位类型（全职/兼职/实习）',
    education VARCHAR(20) COMMENT '学历要求',
    work_experience VARCHAR(50) COMMENT '工作经验',
    age_requirement VARCHAR(50) COMMENT '年龄要求',
    post_description TEXT COMMENT '岗位描述',
    requirements TEXT COMMENT '任职要求',
    benefits TEXT COMMENT '福利待遇',
    contact VARCHAR(100) COMMENT '联系方式',
    contact_email VARCHAR(100) COMMENT '联系邮箱',
    contact_phone VARCHAR(20) COMMENT '联系电话',
    status VARCHAR(10) DEFAULT '1' COMMENT '招聘状态（0-下架 1-招聘中 2-已招满）',
    is_top VARCHAR(10) DEFAULT '0' COMMENT '置顶状态（0-否 1-是）',
    view_count INTEGER DEFAULT 0 COMMENT '浏览次数',
    publish_start_time TIMESTAMP COMMENT '发布开始时间',
    publish_end_time TIMESTAMP COMMENT '发布结束时间',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志（0-正常）'
);

-- 创建索引
CREATE INDEX idx_recruit_post_status ON fe_recruit_post(status);
CREATE INDEX idx_recruit_post_type ON fe_recruit_post(post_type);
CREATE INDEX idx_recruit_post_create_time ON fe_recruit_post(create_time);
CREATE INDEX idx_recruit_post_is_top ON fe_recruit_post(is_top);

COMMENT ON TABLE fe_recruit_post IS '招聘信息表';
COMMENT ON COLUMN fe_recruit_post.post_name IS '岗位名称';
COMMENT ON COLUMN fe_recruit_post.post_code IS '岗位编码';
COMMENT ON COLUMN fe_recruit_post.recruit_num IS '招聘人数';
COMMENT ON COLUMN fe_recruit_post.apply_num IS '已投递人数';
COMMENT ON COLUMN fe_recruit_post.salary_unit IS '薪资单位（月薪/年薪）';
COMMENT ON COLUMN fe_recruit_post.post_type IS '职位类型（全职/兼职/实习）';
COMMENT ON COLUMN fe_recruit_post.status IS '招聘状态（0-下架 1-招聘中 2-已招满）';
COMMENT ON COLUMN fe_recruit_post.is_top IS '置顶状态（0-否 1-是）';

-- 2. 简历表
CREATE TABLE IF NOT EXISTS fe_resume (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL COMMENT '求职者姓名',
    sex VARCHAR(10) COMMENT '性别',
    age INTEGER COMMENT '年龄',
    phone VARCHAR(20) NOT NULL COMMENT '联系电话',
    email VARCHAR(100) COMMENT '邮箱',
    education VARCHAR(20) COMMENT '最高学历',
    school VARCHAR(100) COMMENT '毕业院校',
    major VARCHAR(100) COMMENT '所学专业',
    work_years INTEGER COMMENT '工作年限',
    current_company VARCHAR(100) COMMENT '当前公司',
    current_position VARCHAR(100) COMMENT '当前职位',
    expected_salary_min DECIMAL(12, 2) COMMENT '期望薪资-最低',
    expected_salary_max DECIMAL(12, 2) COMMENT '期望薪资-最高',
    expected_position VARCHAR(100) COMMENT '期望职位',
    expected_location VARCHAR(200) COMMENT '期望工作地点',
    resume_file VARCHAR(500) COMMENT '简历文件路径',
    resume_file_name VARCHAR(200) COMMENT '简历文件名称',
    target_post_id BIGINT COMMENT '求职意向岗位ID',
    target_post_name VARCHAR(100) COMMENT '求职意向岗位名称',
    self_evaluation TEXT COMMENT '个人优势',
    work_experience TEXT COMMENT '工作经历',
    project_experience TEXT COMMENT '项目经验',
    audit_status VARCHAR(10) DEFAULT '0' COMMENT '审核状态（0-待审核 1-通过 2-未通过）',
    audit_opinion VARCHAR(500) COMMENT '审核意见',
    apply_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '投递时间',
    interview_time TIMESTAMP COMMENT '面试时间',
    remark VARCHAR(500) COMMENT '备注',
    user_id BIGINT COMMENT '投递用户ID',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志（0-正常）'
);

-- 创建索引
CREATE INDEX idx_resume_target_post ON fe_resume(target_post_id);
CREATE INDEX idx_resume_user ON fe_resume(user_id);
CREATE INDEX idx_resume_audit_status ON fe_resume(audit_status);
CREATE INDEX idx_resume_apply_time ON fe_resume(apply_time);
CREATE INDEX idx_resume_phone ON fe_resume(phone);

COMMENT ON TABLE fe_resume IS '简历表';
COMMENT ON COLUMN fe_resume.audit_status IS '审核状态（0-待审核 1-通过 2-未通过）';
COMMENT ON COLUMN fe_resume.apply_time IS '投递时间';
COMMENT ON COLUMN fe_resume.interview_time IS '面试时间';

-- 3. 面试安排表
CREATE TABLE IF NOT EXISTS fe_interview (
    id BIGSERIAL PRIMARY KEY,
    resume_id BIGINT COMMENT '简历ID',
    candidate_name VARCHAR(50) COMMENT '求职者姓名',
    candidate_phone VARCHAR(20) COMMENT '联系电话',
    target_position VARCHAR(100) COMMENT '求职岗位',
    interview_time TIMESTAMP NOT NULL COMMENT '面试时间',
    interview_location VARCHAR(200) COMMENT '面试地点',
    interviewer_id BIGINT COMMENT '面试官ID',
    interviewer_name VARCHAR(50) COMMENT '面试官姓名',
    interviewer_contact VARCHAR(50) COMMENT '面试官联系方式',
    interview_type VARCHAR(10) DEFAULT '0' COMMENT '面试类型（0-初试 1-复试 2-终面）',
    status VARCHAR(10) DEFAULT '0' COMMENT '面试状态（0-待面试 1-已通过 2-未通过 3-已取消）',
    result TEXT COMMENT '面试结果',
    remark VARCHAR(500) COMMENT '备注',
    post_id BIGINT COMMENT '岗位ID（冗余字段）',
    user_id BIGINT COMMENT '投递人ID',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户ID',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志（0-正常）'
);

-- 创建索引
CREATE INDEX idx_interview_resume ON fe_interview(resume_id);
CREATE INDEX idx_interview_post ON fe_interview(post_id);
CREATE INDEX idx_interview_interviewer ON fe_interview(interviewer_id);
CREATE INDEX idx_interview_status ON fe_interview(status);
CREATE INDEX idx_interview_time ON fe_interview(interview_time);

COMMENT ON TABLE fe_interview IS '面试安排表';
COMMENT ON COLUMN fe_interview.interview_type IS '面试类型（0-初试 1-复试 2-终面）';
COMMENT ON COLUMN fe_interview.status IS '面试状态（0-待面试 1-已通过 2-未通过 3-已取消）';

-- ===============================================
-- 字典数据（用于系统字典表）
-- ===============================================

-- 职位类型字典
-- INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
-- VALUES ('职位类型', 'recruit_post_type', '0', 'admin', NOW(), '招聘职位类型');

-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (1, '全职', 'full_time', 'recruit_post_type', '', 'default', 'Y', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (2, '兼职', 'part_time', 'recruit_post_type', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (3, '实习', 'intern', 'recruit_post_type', '', 'default', 'N', '0', 'admin', NOW());

-- 学历要求字典
-- INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
-- VALUES ('学历要求', 'sys_education', '0', 'admin', NOW(), '学历要求字典');

-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (1, '不限', '不限', 'sys_education', '', 'default', 'Y', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (2, '高中/中专', '高中/中专', 'sys_education', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (3, '大专', '大专', 'sys_education', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (4, '本科', '本科', 'sys_education', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (5, '硕士', '硕士', 'sys_education', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (6, '博士', '博士', 'sys_education', '', 'default', 'N', '0', 'admin', NOW());

-- 薪资单位字典
-- INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
-- VALUES ('薪资单位', 'salary_unit', '0', 'admin', NOW(), '薪资单位字典');

-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (1, '月薪', 'month', 'salary_unit', '', 'default', 'Y', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (2, '年薪', 'year', 'salary_unit', '', 'default', 'N', '0', 'admin', NOW());

-- 工作年限字典
-- INSERT INTO sys_dict_type (dict_name, dict_type, status, create_by, create_time, remark)
-- VALUES ('工作年限', 'work_years', '0', 'admin', NOW(), '工作年限字典');

-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (1, '不限', '不限', 'work_years', '', 'default', 'Y', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (2, '1年以下', '1年以下', 'work_years', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (3, '1-3年', '1-3年', 'work_years', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (4, '3-5年', '3-5年', 'work_years', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (5, '5-10年', '5-10年', 'work_years', '', 'default', 'N', '0', 'admin', NOW());
-- INSERT INTO sys_dict_data (dict_sort, dict_label, dict_value, dict_type, css_class, list_class, is_default, status, create_by, create_time)
-- VALUES (6, '10年以上', '10年以上', 'work_years', '', 'default', 'N', '0', 'admin', NOW());
