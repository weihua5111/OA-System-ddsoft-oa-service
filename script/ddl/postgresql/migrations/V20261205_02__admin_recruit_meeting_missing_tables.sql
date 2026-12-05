-- ================================================================
-- 门户图集与表单预警缺失表补齐
-- 生成日期: 2026-12-05
-- 来源：PO（含继承链）+ Mapper 注解 SQL + 现有库同名列类型惯例
-- 范围：前端 oa-web 实际在调的功能所依赖、但库中不存在的表
-- ================================================================

-- fe_resume（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\recruit\entity\ResumeEntity.java）
CREATE TABLE IF NOT EXISTS fe_resume (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    sex CHAR(1),
    age INTEGER,
    phone VARCHAR(20),
    email VARCHAR(100),
    education VARCHAR(50),
    school VARCHAR(200),
    major VARCHAR(100),
    work_years INTEGER,
    current_company VARCHAR(255),
    current_position VARCHAR(255),
    expected_salary_min NUMERIC(20,4),
    expected_salary_max NUMERIC(20,4),
    expected_position VARCHAR(255),
    expected_location VARCHAR(255),
    resume_file VARCHAR(255),
    resume_file_name VARCHAR(255),
    target_post_id BIGINT,
    target_post_name VARCHAR(255),
    self_evaluation TEXT,
    work_experience VARCHAR(255),
    project_experience VARCHAR(255),
    audit_status CHAR(1),
    audit_opinion VARCHAR(40),
    apply_time TIMESTAMP,
    interview_time TIMESTAMP,
    remark VARCHAR(500),
    user_id BIGINT,
    tenant_id VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_resume.name IS '求职者姓名';
COMMENT ON COLUMN fe_resume.sex IS '性别';
COMMENT ON COLUMN fe_resume.age IS '年龄';
COMMENT ON COLUMN fe_resume.phone IS '联系电话';
COMMENT ON COLUMN fe_resume.email IS '邮箱';
COMMENT ON COLUMN fe_resume.education IS '最高学历';
COMMENT ON COLUMN fe_resume.school IS '毕业院校';
COMMENT ON COLUMN fe_resume.major IS '所学专业';
COMMENT ON COLUMN fe_resume.work_years IS '工作年限';
COMMENT ON COLUMN fe_resume.current_company IS '当前公司';
COMMENT ON COLUMN fe_resume.current_position IS '当前职位';
COMMENT ON COLUMN fe_resume.expected_salary_min IS '期望薪资-最低';
COMMENT ON COLUMN fe_resume.expected_salary_max IS '期望薪资-最高';
COMMENT ON COLUMN fe_resume.expected_position IS '期望职位';
COMMENT ON COLUMN fe_resume.expected_location IS '期望工作地点';
COMMENT ON COLUMN fe_resume.resume_file IS '简历文件路径';
COMMENT ON COLUMN fe_resume.resume_file_name IS '简历文件名称';
COMMENT ON COLUMN fe_resume.target_post_id IS '求职意向岗位ID';
COMMENT ON COLUMN fe_resume.target_post_name IS '求职意向岗位名称';
COMMENT ON COLUMN fe_resume.self_evaluation IS '个人优势';
COMMENT ON COLUMN fe_resume.work_experience IS '工作经历';
COMMENT ON COLUMN fe_resume.project_experience IS '项目经验';
COMMENT ON COLUMN fe_resume.audit_status IS '审核状态（0-待审核 1-通过 2-未通过）';
COMMENT ON COLUMN fe_resume.audit_opinion IS '审核意见';
COMMENT ON COLUMN fe_resume.apply_time IS '投递时间';
COMMENT ON COLUMN fe_resume.interview_time IS '面试时间';
COMMENT ON COLUMN fe_resume.remark IS '备注';
COMMENT ON COLUMN fe_resume.user_id IS '投递用户ID';
COMMENT ON COLUMN fe_resume.tenant_id IS '租户ID';

-- fe_recruit_post（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\recruit\entity\RecruitPostEntity.java）
CREATE TABLE IF NOT EXISTS fe_recruit_post (
    id BIGINT PRIMARY KEY,
    post_name VARCHAR(100),
    post_code VARCHAR(64),
    recruit_num INTEGER,
    apply_num INTEGER,
    salary_min NUMERIC(20,4),
    salary_max NUMERIC(20,4),
    salary_unit VARCHAR(255),
    work_address VARCHAR(500),
    post_type VARCHAR(255),
    education VARCHAR(50),
    work_experience VARCHAR(255),
    age_requirement VARCHAR(255),
    post_description VARCHAR(255),
    requirements TEXT,
    benefits VARCHAR(255),
    contact VARCHAR(100),
    contact_email VARCHAR(128),
    contact_phone VARCHAR(20),
    status VARCHAR(16),
    is_top CHAR(1),
    view_count INTEGER,
    publish_start_time TIMESTAMP,
    publish_end_time TIMESTAMP,
    remark VARCHAR(500),
    tenant_id VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_recruit_post.post_name IS '岗位名称';
COMMENT ON COLUMN fe_recruit_post.post_code IS '岗位编码';
COMMENT ON COLUMN fe_recruit_post.recruit_num IS '招聘人数';
COMMENT ON COLUMN fe_recruit_post.apply_num IS '已投递人数';
COMMENT ON COLUMN fe_recruit_post.salary_min IS '薪资范围-最低';
COMMENT ON COLUMN fe_recruit_post.salary_max IS '薪资范围-最高';
COMMENT ON COLUMN fe_recruit_post.salary_unit IS '薪资单位（月薪/年薪）';
COMMENT ON COLUMN fe_recruit_post.work_address IS '工作地点';
COMMENT ON COLUMN fe_recruit_post.post_type IS '职位类型（全职/兼职/实习）';
COMMENT ON COLUMN fe_recruit_post.education IS '学历要求';
COMMENT ON COLUMN fe_recruit_post.work_experience IS '工作经验';
COMMENT ON COLUMN fe_recruit_post.age_requirement IS '年龄要求';
COMMENT ON COLUMN fe_recruit_post.post_description IS '岗位描述';
COMMENT ON COLUMN fe_recruit_post.requirements IS '任职要求';
COMMENT ON COLUMN fe_recruit_post.benefits IS '福利待遇';
COMMENT ON COLUMN fe_recruit_post.contact IS '联系方式';
COMMENT ON COLUMN fe_recruit_post.contact_email IS '联系邮箱';
COMMENT ON COLUMN fe_recruit_post.contact_phone IS '联系电话';
COMMENT ON COLUMN fe_recruit_post.status IS '招聘状态（0-下架 1-招聘中 2-已招满）';
COMMENT ON COLUMN fe_recruit_post.is_top IS '置顶状态（0-否 1-是）';
COMMENT ON COLUMN fe_recruit_post.view_count IS '浏览次数';
COMMENT ON COLUMN fe_recruit_post.publish_start_time IS '发布开始时间';
COMMENT ON COLUMN fe_recruit_post.publish_end_time IS '发布结束时间';
COMMENT ON COLUMN fe_recruit_post.remark IS '备注';
COMMENT ON COLUMN fe_recruit_post.tenant_id IS '租户ID';

-- oa_meeting_agenda（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingAgendaEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_agenda (
    id BIGINT PRIMARY KEY,
    meeting_id VARCHAR(64),
    sort INTEGER,
    title VARCHAR(200),
    content TEXT,
    report_dept_id BIGINT,
    report_dept_name VARCHAR(255),
    report_user_id BIGINT,
    report_user_name VARCHAR(255),
    report_user_avatar VARCHAR(255),
    conclusion VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_agenda.meeting_id IS '会议ID';
COMMENT ON COLUMN oa_meeting_agenda.sort IS '排序号';
COMMENT ON COLUMN oa_meeting_agenda.title IS '议程标题';
COMMENT ON COLUMN oa_meeting_agenda.content IS '议程内容';
COMMENT ON COLUMN oa_meeting_agenda.report_dept_id IS '汇报部门ID';
COMMENT ON COLUMN oa_meeting_agenda.report_dept_name IS '汇报部门名称';
COMMENT ON COLUMN oa_meeting_agenda.report_user_id IS '汇报人ID';
COMMENT ON COLUMN oa_meeting_agenda.report_user_name IS '汇报人名称';
COMMENT ON COLUMN oa_meeting_agenda.report_user_avatar IS '汇报人头像';
COMMENT ON COLUMN oa_meeting_agenda.conclusion IS '议题结论';
COMMENT ON COLUMN oa_meeting_agenda.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_agenda.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_agenda.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_agenda.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_agenda.del_flag IS '删除标志';

-- oa_meeting_dept（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingDeptEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_dept (
    id BIGINT PRIMARY KEY,
    meeting_id VARCHAR(64),
    dept_id BIGINT,
    dept_name VARCHAR(64),
    type VARCHAR(32),
    join_count INTEGER,
    leave_count INTEGER,
    read_flag SMALLINT,
    memo VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_dept.meeting_id IS '会议ID';
COMMENT ON COLUMN oa_meeting_dept.dept_id IS '部门ID';
COMMENT ON COLUMN oa_meeting_dept.dept_name IS '部门名称';
COMMENT ON COLUMN oa_meeting_dept.type IS '类型: 1-参与, 2-请假';
COMMENT ON COLUMN oa_meeting_dept.join_count IS '报名人数';
COMMENT ON COLUMN oa_meeting_dept.leave_count IS '请假人数';
COMMENT ON COLUMN oa_meeting_dept.read_flag IS '是否已读: 0-未读, 1-已读';
COMMENT ON COLUMN oa_meeting_dept.memo IS '备注';
COMMENT ON COLUMN oa_meeting_dept.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_dept.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_dept.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_dept.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_dept.del_flag IS '删除标志';

-- oa_meeting_dept_person（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingDeptPersonEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_dept_person (
    id BIGINT PRIMARY KEY,
    meeting_id VARCHAR(64),
    dept_id BIGINT,
    dept_name VARCHAR(64),
    user_id BIGINT,
    user_name VARCHAR(100),
    user_avatar VARCHAR(500),
    type VARCHAR(32),
    sign_flag INTEGER,
    sign_date DATE,
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_dept_person.meeting_id IS '会议ID';
COMMENT ON COLUMN oa_meeting_dept_person.dept_id IS '部门ID';
COMMENT ON COLUMN oa_meeting_dept_person.dept_name IS '部门名称';
COMMENT ON COLUMN oa_meeting_dept_person.user_id IS '用户ID';
COMMENT ON COLUMN oa_meeting_dept_person.user_name IS '用户名称';
COMMENT ON COLUMN oa_meeting_dept_person.user_avatar IS '用户头像';
COMMENT ON COLUMN oa_meeting_dept_person.type IS '类型: 1-参与, 2-请假';
COMMENT ON COLUMN oa_meeting_dept_person.sign_flag IS '签到标识: 0-未签到, 1-已签到';
COMMENT ON COLUMN oa_meeting_dept_person.sign_date IS '签到时间';
COMMENT ON COLUMN oa_meeting_dept_person.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_dept_person.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_dept_person.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_dept_person.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_dept_person.del_flag IS '删除标志';

-- oa_meeting_log（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingLogEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_log (
    id BIGINT PRIMARY KEY,
    table_id BIGINT,
    table_name VARCHAR(255),
    operation_type VARCHAR(32),
    user_id BIGINT,
    user_name VARCHAR(100),
    memo VARCHAR(500),
    ip_address VARCHAR(50),
    create_time TIMESTAMP
);
COMMENT ON COLUMN oa_meeting_log.table_id IS '关联表ID(会议ID/纪要ID等)';
COMMENT ON COLUMN oa_meeting_log.table_name IS '表名';
COMMENT ON COLUMN oa_meeting_log.operation_type IS '操作类型';
COMMENT ON COLUMN oa_meeting_log.user_id IS '用户ID';
COMMENT ON COLUMN oa_meeting_log.user_name IS '用户名称';
COMMENT ON COLUMN oa_meeting_log.memo IS '日志内容';
COMMENT ON COLUMN oa_meeting_log.ip_address IS 'IP地址';
COMMENT ON COLUMN oa_meeting_log.create_time IS '创建时间';

-- oa_meeting_minutes（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingMinutesEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_minutes (
    id BIGINT PRIMARY KEY,
    meeting_id VARCHAR(64),
    title VARCHAR(200),
    content TEXT,
    memo VARCHAR(500),
    notice_text VARCHAR(1024),
    notice_type CHAR(1),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_minutes.meeting_id IS '会议ID';
COMMENT ON COLUMN oa_meeting_minutes.title IS '纪要标题';
COMMENT ON COLUMN oa_meeting_minutes.content IS '纪要内容';
COMMENT ON COLUMN oa_meeting_minutes.memo IS '特别备注';
COMMENT ON COLUMN oa_meeting_minutes.notice_text IS '通知文本';
COMMENT ON COLUMN oa_meeting_minutes.notice_type IS '通知类型';
COMMENT ON COLUMN oa_meeting_minutes.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_minutes.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_minutes.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_minutes.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_minutes.del_flag IS '删除标志';

-- oa_meeting_minutes_agenda（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingMinutesAgendaEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_minutes_agenda (
    id BIGINT PRIMARY KEY,
    minutes_id VARCHAR(255),
    title VARCHAR(200),
    content TEXT,
    report_dept_id BIGINT,
    report_dept_name VARCHAR(255),
    report_user_id BIGINT,
    report_user_name VARCHAR(255),
    report_user_avatar VARCHAR(255),
    conclusion VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_minutes_agenda.minutes_id IS '会议纪要ID';
COMMENT ON COLUMN oa_meeting_minutes_agenda.title IS '议程标题';
COMMENT ON COLUMN oa_meeting_minutes_agenda.content IS '讨论内容';
COMMENT ON COLUMN oa_meeting_minutes_agenda.report_dept_id IS '汇报部门ID';
COMMENT ON COLUMN oa_meeting_minutes_agenda.report_dept_name IS '汇报部门名称';
COMMENT ON COLUMN oa_meeting_minutes_agenda.report_user_id IS '汇报人ID';
COMMENT ON COLUMN oa_meeting_minutes_agenda.report_user_name IS '汇报人名称';
COMMENT ON COLUMN oa_meeting_minutes_agenda.report_user_avatar IS '汇报人头像';
COMMENT ON COLUMN oa_meeting_minutes_agenda.conclusion IS '议题结论';
COMMENT ON COLUMN oa_meeting_minutes_agenda.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_minutes_agenda.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_minutes_agenda.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_minutes_agenda.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_minutes_agenda.del_flag IS '删除标志';

-- oa_meeting_person（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\meeting\entity\OaMeetingPersonEntity.java）
CREATE TABLE IF NOT EXISTS oa_meeting_person (
    id BIGINT PRIMARY KEY,
    meeting_id VARCHAR(64),
    user_id BIGINT,
    user_name VARCHAR(100),
    user_avatar VARCHAR(500),
    type VARCHAR(32),
    join_flag VARCHAR(255),
    sign_flag VARCHAR(255),
    sign_date DATE,
    read_flag SMALLINT,
    memo VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN oa_meeting_person.meeting_id IS '会议ID';
COMMENT ON COLUMN oa_meeting_person.user_id IS '用户ID';
COMMENT ON COLUMN oa_meeting_person.user_name IS '用户名称';
COMMENT ON COLUMN oa_meeting_person.user_avatar IS '用户头像';
COMMENT ON COLUMN oa_meeting_person.type IS '类型: 1-参与, 2-请假';
COMMENT ON COLUMN oa_meeting_person.join_flag IS '报名标识: 0-不参加, 1-参加';
COMMENT ON COLUMN oa_meeting_person.sign_flag IS '签到标识: 0-未签到, 1-已签到';
COMMENT ON COLUMN oa_meeting_person.sign_date IS '签到时间';
COMMENT ON COLUMN oa_meeting_person.read_flag IS '是否已读: 0-未读, 1-已读';
COMMENT ON COLUMN oa_meeting_person.memo IS '备注';
COMMENT ON COLUMN oa_meeting_person.create_by IS '创建人';
COMMENT ON COLUMN oa_meeting_person.create_time IS '创建时间';
COMMENT ON COLUMN oa_meeting_person.update_by IS '更新人';
COMMENT ON COLUMN oa_meeting_person.update_time IS '更新时间';
COMMENT ON COLUMN oa_meeting_person.del_flag IS '删除标志';

-- fe_price（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\market\entity\PriceEntity.java）
CREATE TABLE IF NOT EXISTS fe_price (
    price_id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    product_id VARCHAR(64),
    selected_product_id VARCHAR(255),
    selected_version_id VARCHAR(255),
    selected_version_name VARCHAR(255),
    product_name VARCHAR(200),
    version_name VARCHAR(200),
    version_id VARCHAR(255),
    specifications TEXT,
    specifications_content VARCHAR(255),
    selected_version_price NUMERIC(20,4),
    state INTEGER,
    shopping_cart BOOLEAN,
    buy_now BOOLEAN,
    independent_image BOOLEAN,
    user_coefficient TEXT,
    refund_days INTEGER,
    payment_notification_email VARCHAR(255),
    params TEXT,
    copywriting TEXT,
    cover_image VARCHAR(500),
    preview_images TEXT,
    tenant_id VARCHAR(20),
    create_by VARCHAR(64),
    create_date TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_price.price_id IS '价格ID (雪花ID)';
COMMENT ON COLUMN fe_price.name IS '价格名称';
COMMENT ON COLUMN fe_price.product_id IS '产品ID';
COMMENT ON COLUMN fe_price.selected_product_id IS '选中产品ID';
COMMENT ON COLUMN fe_price.selected_version_id IS '选中版本ID';
COMMENT ON COLUMN fe_price.selected_version_name IS '选中版本名称';
COMMENT ON COLUMN fe_price.product_name IS '产品名称';
COMMENT ON COLUMN fe_price.version_name IS '版本名称';
COMMENT ON COLUMN fe_price.version_id IS '版本ID';
COMMENT ON COLUMN fe_price.specifications IS '规格参数 (JSON格式)';
COMMENT ON COLUMN fe_price.specifications_content IS '规格参数内容';
COMMENT ON COLUMN fe_price.selected_version_price IS '版本价格';
COMMENT ON COLUMN fe_price.state IS '状态: 0-上线, 1-下线';
COMMENT ON COLUMN fe_price.shopping_cart IS '允许购物车购买';
COMMENT ON COLUMN fe_price.buy_now IS '允许立即购买';
COMMENT ON COLUMN fe_price.independent_image IS '独立图片';
COMMENT ON COLUMN fe_price.user_coefficient IS '用户系数 (JSON格式)';
COMMENT ON COLUMN fe_price.refund_days IS '退款天数';
COMMENT ON COLUMN fe_price.payment_notification_email IS '支付通知邮箱';
COMMENT ON COLUMN fe_price.params IS '产品参数 (JSON格式)';
COMMENT ON COLUMN fe_price.copywriting IS '文案内容 (JSON格式)';
COMMENT ON COLUMN fe_price.cover_image IS '封面图片';
COMMENT ON COLUMN fe_price.preview_images IS '预览图片 (JSON格式)';
COMMENT ON COLUMN fe_price.tenant_id IS '租户ID';
COMMENT ON COLUMN fe_price.create_by IS '创建者';
COMMENT ON COLUMN fe_price.create_date IS '创建时间';
COMMENT ON COLUMN fe_price.update_by IS '更新者';
COMMENT ON COLUMN fe_price.update_time IS '更新时间';
COMMENT ON COLUMN fe_price.del_flag IS '删除标志: 0-未删除, 1-已删除';

-- fe_price_audit（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\market\entity\PriceAuditEntity.java）
CREATE TABLE IF NOT EXISTS fe_price_audit (
    id BIGINT PRIMARY KEY,
    price_id BIGINT,
    audit_status CHAR(1),
    audit_opinion VARCHAR(40),
    auditor VARCHAR(100),
    audit_time TIMESTAMP,
    remark VARCHAR(500),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN fe_price_audit.price_id IS '价格ID';
COMMENT ON COLUMN fe_price_audit.audit_status IS '审核状态: pending-待审核, approved-已通过, rejected-已拒绝';
COMMENT ON COLUMN fe_price_audit.audit_opinion IS '审核意见';
COMMENT ON COLUMN fe_price_audit.auditor IS '审核人';
COMMENT ON COLUMN fe_price_audit.audit_time IS '审核时间';
COMMENT ON COLUMN fe_price_audit.remark IS '备注';
COMMENT ON COLUMN fe_price_audit.create_by IS '创建者';
COMMENT ON COLUMN fe_price_audit.create_time IS '创建时间';
COMMENT ON COLUMN fe_price_audit.update_by IS '更新者';
COMMENT ON COLUMN fe_price_audit.update_time IS '更新时间';
COMMENT ON COLUMN fe_price_audit.del_flag IS '删除标志';

-- sys_user_job（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\entity\SysUserJob.java）
CREATE TABLE IF NOT EXISTS sys_user_job (
    job_id BIGINT PRIMARY KEY,
    user_id BIGINT,
    start_date DATE,
    end_date DATE,
    unit_name VARCHAR(64),
    post VARCHAR(100),
    certificate TEXT,
    remark VARCHAR(500),
    del_flag CHAR(1),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP
);
COMMENT ON COLUMN sys_user_job.user_id IS '用户ID';
COMMENT ON COLUMN sys_user_job.start_date IS '开始日期';
COMMENT ON COLUMN sys_user_job.end_date IS '结束日期';
COMMENT ON COLUMN sys_user_job.unit_name IS '单位名称';
COMMENT ON COLUMN sys_user_job.post IS '岗位';
COMMENT ON COLUMN sys_user_job.certificate IS '离职证明';
COMMENT ON COLUMN sys_user_job.remark IS '备注';
COMMENT ON COLUMN sys_user_job.del_flag IS '删除标志（0=存在，1=删除）';
COMMENT ON COLUMN sys_user_job.create_by IS '创建者';
COMMENT ON COLUMN sys_user_job.create_time IS '创建时间';
COMMENT ON COLUMN sys_user_job.update_by IS '更新者';
COMMENT ON COLUMN sys_user_job.update_time IS '更新时间';

-- sys_project_task_config（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\business\entity\ProjectTaskConfig.java）
CREATE TABLE IF NOT EXISTS sys_project_task_config (
    id BIGINT PRIMARY KEY,
    config_type VARCHAR(50),
    config_name VARCHAR(100),
    priority INTEGER,
    related_projects_enabled INTEGER,
    target_enabled INTEGER,
    stage_enabled INTEGER,
    subtask_enabled INTEGER,
    parent_task_enabled INTEGER,
    comment_enabled CHAR(1),
    data_enabled INTEGER,
    task_type_enabled INTEGER,
    degree_enabled INTEGER,
    open_target_enabled INTEGER,
    operator_enabled INTEGER,
    man_hour_enabled INTEGER,
    ork_target_enabled INTEGER,
    cc_enabled INTEGER,
    inventory_enabled INTEGER,
    handwrite_enabled INTEGER,
    remarks_enabled INTEGER,
    term_task_enabled INTEGER,
    tag_enabled INTEGER,
    project_priority INTEGER,
    project_related_enabled INTEGER,
    project_target_enabled INTEGER,
    project_stage_enabled INTEGER,
    sub_project_enabled INTEGER,
    parent_project_enabled INTEGER,
    project_comment_enabled INTEGER,
    project_data_enabled INTEGER,
    project_type_enabled INTEGER,
    project_degree_enabled INTEGER,
    project_open_target_enabled INTEGER,
    supervisor_enabled INTEGER,
    project_man_hour_enabled INTEGER,
    client_enabled INTEGER,
    client_type_enabled INTEGER,
    project_tag_enabled INTEGER,
    project_ork_target_enabled INTEGER,
    dept_ids TEXT,
    user_ids VARCHAR(500),
    role_ids TEXT,
    sort INTEGER,
    remark VARCHAR(500),
    tenant_id VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN sys_project_task_config.config_type IS '配置类型：task-任务配置，project-项目配置';
COMMENT ON COLUMN sys_project_task_config.config_name IS '配置名称';
COMMENT ON COLUMN sys_project_task_config.priority IS '优先级';
COMMENT ON COLUMN sys_project_task_config.related_projects_enabled IS '相关项目开启';
COMMENT ON COLUMN sys_project_task_config.target_enabled IS '项目目标开启';
COMMENT ON COLUMN sys_project_task_config.stage_enabled IS '相关阶段开启';
COMMENT ON COLUMN sys_project_task_config.subtask_enabled IS '子任务开启';
COMMENT ON COLUMN sys_project_task_config.parent_task_enabled IS '父任务开启';
COMMENT ON COLUMN sys_project_task_config.comment_enabled IS '开启评论开启';
COMMENT ON COLUMN sys_project_task_config.data_enabled IS '相关数据开启';
COMMENT ON COLUMN sys_project_task_config.task_type_enabled IS '任务类型开启';
COMMENT ON COLUMN sys_project_task_config.degree_enabled IS '重要程度开启';
COMMENT ON COLUMN sys_project_task_config.open_target_enabled IS '开启目标开启';
COMMENT ON COLUMN sys_project_task_config.operator_enabled IS '完成操作人开启';
COMMENT ON COLUMN sys_project_task_config.man_hour_enabled IS '工时开启';
COMMENT ON COLUMN sys_project_task_config.ork_target_enabled IS 'OKR目标开启';
COMMENT ON COLUMN sys_project_task_config.cc_enabled IS '抄送开启';
COMMENT ON COLUMN sys_project_task_config.inventory_enabled IS '清单开启';
COMMENT ON COLUMN sys_project_task_config.handwrite_enabled IS '手写开启';
COMMENT ON COLUMN sys_project_task_config.remarks_enabled IS '备注开启';
COMMENT ON COLUMN sys_project_task_config.term_task_enabled IS '定期任务开启';
COMMENT ON COLUMN sys_project_task_config.tag_enabled IS '标签开启';
COMMENT ON COLUMN sys_project_task_config.project_priority IS '项目优先级';
COMMENT ON COLUMN sys_project_task_config.project_related_enabled IS '相关项目开启';
COMMENT ON COLUMN sys_project_task_config.project_target_enabled IS '项目目标开启';
COMMENT ON COLUMN sys_project_task_config.project_stage_enabled IS '相关阶段开启';
COMMENT ON COLUMN sys_project_task_config.sub_project_enabled IS '子项目开启';
COMMENT ON COLUMN sys_project_task_config.parent_project_enabled IS '父项目开启';
COMMENT ON COLUMN sys_project_task_config.project_comment_enabled IS '开启评论开启';
COMMENT ON COLUMN sys_project_task_config.project_data_enabled IS '相关数据开启';
COMMENT ON COLUMN sys_project_task_config.project_type_enabled IS '项目类型开启';
COMMENT ON COLUMN sys_project_task_config.project_degree_enabled IS '重要程度开启';
COMMENT ON COLUMN sys_project_task_config.project_open_target_enabled IS '开启目标开启';
COMMENT ON COLUMN sys_project_task_config.supervisor_enabled IS '监督人开启';
COMMENT ON COLUMN sys_project_task_config.project_man_hour_enabled IS '工时开启';
COMMENT ON COLUMN sys_project_task_config.client_enabled IS '对应客户开启';
COMMENT ON COLUMN sys_project_task_config.client_type_enabled IS '客户类型开启';
COMMENT ON COLUMN sys_project_task_config.project_tag_enabled IS '标签开启';
COMMENT ON COLUMN sys_project_task_config.project_ork_target_enabled IS 'OKR目标开启';
COMMENT ON COLUMN sys_project_task_config.dept_ids IS '关联部门ID(JSON数组)';
COMMENT ON COLUMN sys_project_task_config.user_ids IS '关联用户ID(JSON数组)';
COMMENT ON COLUMN sys_project_task_config.role_ids IS '关联角色ID(JSON数组)';
COMMENT ON COLUMN sys_project_task_config.sort IS '排序';
COMMENT ON COLUMN sys_project_task_config.remark IS '备注';
COMMENT ON COLUMN sys_project_task_config.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_project_task_config.create_by IS '创建者';
COMMENT ON COLUMN sys_project_task_config.create_time IS '创建时间';
COMMENT ON COLUMN sys_project_task_config.update_by IS '更新者';
COMMENT ON COLUMN sys_project_task_config.update_time IS '更新时间';
COMMENT ON COLUMN sys_project_task_config.del_flag IS '删除标志：0-未删除，1-已删除';

-- sys_market_app_classify（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\business\entity\MarketAppClassify.java）
CREATE TABLE IF NOT EXISTS sys_market_app_classify (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    code VARCHAR(64),
    icon VARCHAR(100),
    parent_id BIGINT,
    path VARCHAR(500),
    is_show CHAR(1),
    sort INTEGER,
    head VARCHAR(500),
    select_expr VARCHAR(255),
    background_color VARCHAR(20),
    text_color VARCHAR(20),
    border_color VARCHAR(20),
    border_radius INTEGER,
    user_ids VARCHAR(500),
    dept_ids TEXT,
    role_ids TEXT,
    remark VARCHAR(500),
    tenant_id VARCHAR(20),
    create_by VARCHAR(64),
    create_time TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP,
    del_flag CHAR(1)
);
COMMENT ON COLUMN sys_market_app_classify.name IS '分类名称';
COMMENT ON COLUMN sys_market_app_classify.code IS '分类编码';
COMMENT ON COLUMN sys_market_app_classify.icon IS '分类图标';
COMMENT ON COLUMN sys_market_app_classify.parent_id IS '父级ID';
COMMENT ON COLUMN sys_market_app_classify.path IS '层级路径';
COMMENT ON COLUMN sys_market_app_classify.is_show IS '是否显示，0-隐藏，1-显示';
COMMENT ON COLUMN sys_market_app_classify.sort IS '排序';
COMMENT ON COLUMN sys_market_app_classify.head IS 'PC版本设计';
COMMENT ON COLUMN sys_market_app_classify.select_expr IS '选择应用';
COMMENT ON COLUMN sys_market_app_classify.background_color IS '背景颜色';
COMMENT ON COLUMN sys_market_app_classify.text_color IS '文字颜色';
COMMENT ON COLUMN sys_market_app_classify.border_color IS '边框颜色';
COMMENT ON COLUMN sys_market_app_classify.border_radius IS '圆角大小';
COMMENT ON COLUMN sys_market_app_classify.user_ids IS '关联用户ID(JSON数组)';
COMMENT ON COLUMN sys_market_app_classify.dept_ids IS '关联部门ID(JSON数组)';
COMMENT ON COLUMN sys_market_app_classify.role_ids IS '关联角色ID(JSON数组)';
COMMENT ON COLUMN sys_market_app_classify.remark IS '备注';
COMMENT ON COLUMN sys_market_app_classify.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_market_app_classify.create_by IS '创建者';
COMMENT ON COLUMN sys_market_app_classify.create_time IS '创建时间';
COMMENT ON COLUMN sys_market_app_classify.update_by IS '更新者';
COMMENT ON COLUMN sys_market_app_classify.update_time IS '更新时间';
COMMENT ON COLUMN sys_market_app_classify.del_flag IS '删除标志，0-未删除，1-已删除';

-- sys_market_major_app（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\business\entity\MarketMajorApp.java）
CREATE TABLE IF NOT EXISTS sys_market_major_app (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    code VARCHAR(64),
    icon VARCHAR(100),
    classify_id VARCHAR(64),
    type VARCHAR(32),
    sql_config_name VARCHAR(255),
    content TEXT,
    req_type VARCHAR(255),
    headers_json TEXT,
    raw_json_data TEXT,
    sql_result_structures VARCHAR(255),
    background_color VARCHAR(20),
    text_color VARCHAR(20),
    border_color VARCHAR(20),
    font_size VARCHAR(10),
    width INTEGER,
    height INTEGER,
    img1 VARCHAR(500),
    img2 VARCHAR(500),
    enabled CHAR(1),
    is_new_window INTEGER,
    is_show CHAR(1),
    user_ids VARCHAR(500),
    dept_ids TEXT,
    role_ids TEXT,
    sort INTEGER,
    remark VARCHAR(500),
    tenant_id VARCHAR(20),
    del_flag CHAR(1),
    create_time TIMESTAMP,
    create_by VARCHAR(64),
    update_time TIMESTAMP,
    update_by VARCHAR(64),
    version INTEGER,
    deleted SMALLINT
);
COMMENT ON COLUMN sys_market_major_app.name IS '应用名称';
COMMENT ON COLUMN sys_market_major_app.code IS '应用编码';
COMMENT ON COLUMN sys_market_major_app.icon IS '应用图标';
COMMENT ON COLUMN sys_market_major_app.classify_id IS '分类ID';
COMMENT ON COLUMN sys_market_major_app.type IS '类型：1-接口，2-SQL语句';
COMMENT ON COLUMN sys_market_major_app.sql_config_name IS 'SQL配置名称';
COMMENT ON COLUMN sys_market_major_app.content IS 'SQL内容';
COMMENT ON COLUMN sys_market_major_app.req_type IS '请求方式';
COMMENT ON COLUMN sys_market_major_app.headers_json IS '请求头JSON';
COMMENT ON COLUMN sys_market_major_app.raw_json_data IS '请求体原始JSON';
COMMENT ON COLUMN sys_market_major_app.sql_result_structures IS 'SQL结果返回结构';
COMMENT ON COLUMN sys_market_major_app.background_color IS '背景颜色';
COMMENT ON COLUMN sys_market_major_app.text_color IS '文字颜色';
COMMENT ON COLUMN sys_market_major_app.border_color IS '边框颜色';
COMMENT ON COLUMN sys_market_major_app.font_size IS '字体大小';
COMMENT ON COLUMN sys_market_major_app.width IS '宽度';
COMMENT ON COLUMN sys_market_major_app.height IS '高度';
COMMENT ON COLUMN sys_market_major_app.img1 IS '图片1';
COMMENT ON COLUMN sys_market_major_app.img2 IS '图片2';
COMMENT ON COLUMN sys_market_major_app.enabled IS '是否启用';
COMMENT ON COLUMN sys_market_major_app.is_new_window IS '是否新窗口打开';
COMMENT ON COLUMN sys_market_major_app.is_show IS '是否显示';
COMMENT ON COLUMN sys_market_major_app.user_ids IS '关联用户ID(JSON数组)';
COMMENT ON COLUMN sys_market_major_app.dept_ids IS '关联部门ID(JSON数组)';
COMMENT ON COLUMN sys_market_major_app.role_ids IS '关联角色ID(JSON数组)';
COMMENT ON COLUMN sys_market_major_app.sort IS '排序';
COMMENT ON COLUMN sys_market_major_app.remark IS '备注';
COMMENT ON COLUMN sys_market_major_app.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_market_major_app.del_flag IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN sys_market_major_app.create_time IS '创建时间';
COMMENT ON COLUMN sys_market_major_app.create_by IS '创建者';
COMMENT ON COLUMN sys_market_major_app.update_time IS '更新时间';
COMMENT ON COLUMN sys_market_major_app.update_by IS '更新者';
COMMENT ON COLUMN sys_market_major_app.version IS '乐观锁版本';

-- sys_market_quickly_app（PO: flowengine-admin\flowengine-admin-api\src\main\java\org\flowengine\admin\domain\model\business\entity\MarketQuicklyApp.java）
CREATE TABLE IF NOT EXISTS sys_market_quickly_app (
    id BIGINT PRIMARY KEY,
    name VARCHAR(100),
    app_name VARCHAR(100),
    type VARCHAR(32),
    img VARCHAR(1000),
    img1 VARCHAR(500),
    img2 VARCHAR(500),
    app_list VARCHAR(4000),
    classify_id VARCHAR(64),
    user_ids VARCHAR(500),
    dept_ids TEXT,
    role_ids TEXT,
    search_for INTEGER,
    enabled CHAR(1),
    is_show CHAR(1),
    background_color VARCHAR(20),
    text_color VARCHAR(20),
    width INTEGER,
    height INTEGER,
    sort INTEGER,
    remark VARCHAR(500),
    tenant_id VARCHAR(20),
    del_flag CHAR(1),
    create_time TIMESTAMP,
    create_by VARCHAR(64),
    update_time TIMESTAMP,
    update_by VARCHAR(64),
    version INTEGER,
    deleted SMALLINT
);
COMMENT ON COLUMN sys_market_quickly_app.name IS '名称';
COMMENT ON COLUMN sys_market_quickly_app.app_name IS '应用名称';
COMMENT ON COLUMN sys_market_quickly_app.type IS '类型';
COMMENT ON COLUMN sys_market_quickly_app.img IS '图片';
COMMENT ON COLUMN sys_market_quickly_app.img1 IS '图片1';
COMMENT ON COLUMN sys_market_quickly_app.img2 IS '图片2';
COMMENT ON COLUMN sys_market_quickly_app.app_list IS '应用列表';
COMMENT ON COLUMN sys_market_quickly_app.classify_id IS '分类ID';
COMMENT ON COLUMN sys_market_quickly_app.user_ids IS '关联用户ID(JSON数组)';
COMMENT ON COLUMN sys_market_quickly_app.dept_ids IS '关联部门ID(JSON数组)';
COMMENT ON COLUMN sys_market_quickly_app.role_ids IS '关联角色ID(JSON数组)';
COMMENT ON COLUMN sys_market_quickly_app.search_for IS '搜索用途';
COMMENT ON COLUMN sys_market_quickly_app.enabled IS '是否启用';
COMMENT ON COLUMN sys_market_quickly_app.is_show IS '是否显示';
COMMENT ON COLUMN sys_market_quickly_app.background_color IS '背景颜色';
COMMENT ON COLUMN sys_market_quickly_app.text_color IS '文字颜色';
COMMENT ON COLUMN sys_market_quickly_app.width IS '宽度';
COMMENT ON COLUMN sys_market_quickly_app.height IS '高度';
COMMENT ON COLUMN sys_market_quickly_app.sort IS '排序';
COMMENT ON COLUMN sys_market_quickly_app.remark IS '备注';
COMMENT ON COLUMN sys_market_quickly_app.tenant_id IS '租户ID';
COMMENT ON COLUMN sys_market_quickly_app.del_flag IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN sys_market_quickly_app.create_time IS '创建时间';
COMMENT ON COLUMN sys_market_quickly_app.create_by IS '创建者';
COMMENT ON COLUMN sys_market_quickly_app.update_time IS '更新时间';
COMMENT ON COLUMN sys_market_quickly_app.update_by IS '更新者';
COMMENT ON COLUMN sys_market_quickly_app.version IS '乐观锁版本';
