-- ================================================
-- FlowEngine 问卷调查 + 电子书模块 数据库表结构
-- 创建时间: 2026-04-17
-- 数据库: PostgreSQL
-- ================================================

-- ================================================
-- 问卷调查模块表结构
-- ================================================

-- 问卷表
CREATE TABLE fe_questionnaire (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    title VARCHAR(200) NOT NULL COMMENT '问卷标题',
    description VARCHAR(500) COMMENT '问卷描述',
    category_id VARCHAR(64) COMMENT '分类ID',
    access_flag VARCHAR(1) DEFAULT '1' COMMENT '访问权限: 1-所有人 2-指定人 3-仅创建人',
    anonymous_flag VARCHAR(1) DEFAULT '0' COMMENT '是否匿名: 0-否 1-是',
    status INTEGER DEFAULT 0 COMMENT '问卷状态: 0-草稿 1-已发布 2-已关闭',
    begin_time TIMESTAMP COMMENT '开始时间',
    end_time TIMESTAMP COMMENT '结束时间',
    response_count INTEGER DEFAULT 0 COMMENT '响应数量',
    top_flag BOOLEAN DEFAULT FALSE COMMENT '是否置顶',
    elite_flag BOOLEAN DEFAULT FALSE COMMENT '是否加精',
    create_by VARCHAR(64) COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64) COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0 COMMENT '删除标志: 0-未删除 1-已删除',
    remark VARCHAR(500) COMMENT '备注'
);

COMMENT ON TABLE fe_questionnaire IS '问卷表';
COMMENT ON COLUMN fe_questionnaire.title IS '问卷标题';
COMMENT ON COLUMN fe_questionnaire.description IS '问卷描述';
COMMENT ON COLUMN fe_questionnaire.category_id IS '分类ID';
COMMENT ON COLUMN fe_questionnaire.access_flag IS '访问权限: 1-所有人 2-指定人 3-仅创建人';
COMMENT ON COLUMN fe_questionnaire.anonymous_flag IS '是否匿名: 0-否 1-是';
COMMENT ON COLUMN fe_questionnaire.status IS '问卷状态: 0-草稿 1-已发布 2-已关闭';
COMMENT ON COLUMN fe_questionnaire.response_count IS '响应数量';

-- 问卷题目表
CREATE TABLE fe_questionnaire_question (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    questionnaire_id VARCHAR(64) NOT NULL COMMENT '问卷ID',
    content VARCHAR(500) NOT NULL COMMENT '题目内容',
    type INTEGER NOT NULL COMMENT '题目类型: 1-单选 2-多选 3-填空 4-评分',
    required BOOLEAN DEFAULT FALSE COMMENT '是否必填',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    max_length INTEGER COMMENT '最大字数(填空题)',
    min_length INTEGER COMMENT '最小字数(填空题)',
    min_score INTEGER DEFAULT 1 COMMENT '评分范围最小值',
    max_score INTEGER DEFAULT 5 COMMENT '评分范围最大值',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_questionnaire_question IS '问卷题目表';
COMMENT ON COLUMN fe_questionnaire_question.type IS '题目类型: 1-单选 2-多选 3-填空 4-评分';

-- 题目选项表
CREATE TABLE fe_questionnaire_option (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    question_id VARCHAR(64) NOT NULL COMMENT '题目ID',
    content VARCHAR(200) NOT NULL COMMENT '选项内容',
    value VARCHAR(100) COMMENT '选项值',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    is_default BOOLEAN DEFAULT FALSE COMMENT '是否默认选中',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_questionnaire_option IS '题目选项表';

-- 问卷响应表
CREATE TABLE fe_questionnaire_response (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    questionnaire_id VARCHAR(64) NOT NULL COMMENT '问卷ID',
    user_id VARCHAR(64) COMMENT '用户ID',
    user_name VARCHAR(100) COMMENT '用户姓名',
    anonymous BOOLEAN DEFAULT FALSE COMMENT '是否匿名',
    submit_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '提交时间',
    ip_address VARCHAR(50) COMMENT 'IP地址',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_questionnaire_response IS '问卷响应表';

-- 答题记录表
CREATE TABLE fe_questionnaire_answer (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    response_id VARCHAR(64) NOT NULL COMMENT '响应ID',
    question_id VARCHAR(64) NOT NULL COMMENT '题目ID',
    question_type INTEGER NOT NULL COMMENT '题目类型',
    answer_content TEXT COMMENT '答案内容',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_questionnaire_answer IS '答题记录表';

-- 索引
CREATE INDEX idx_questionnaire_category ON fe_questionnaire(category_id);
CREATE INDEX idx_questionnaire_status ON fe_questionnaire(status);
CREATE INDEX idx_questionnaire_create_time ON fe_questionnaire(create_time DESC);
CREATE INDEX idx_question_questionnaire ON fe_questionnaire_question(questionnaire_id);
CREATE INDEX idx_option_question ON fe_questionnaire_option(question_id);
CREATE INDEX idx_response_questionnaire ON fe_questionnaire_response(questionnaire_id);
CREATE INDEX idx_response_user ON fe_questionnaire_response(user_id);
CREATE INDEX idx_answer_response ON fe_questionnaire_answer(response_id);


-- ================================================
-- 电子书模块表结构
-- ================================================

-- 电子书表
CREATE TABLE fe_ebook (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    title VARCHAR(200) NOT NULL COMMENT '书名',
    sub_title VARCHAR(200) COMMENT '副标题',
    cover_path VARCHAR(500) COMMENT '封面图路径',
    module_id VARCHAR(64) COMMENT '模块ID',
    column_id VARCHAR(64) COMMENT '栏目ID',
    category_id VARCHAR(64) COMMENT '分类ID',
    description VARCHAR(1000) COMMENT '内容简介',
    url VARCHAR(500) COMMENT '阅读链接',
    read_count INTEGER DEFAULT 0 COMMENT '阅读量',
    public_flag VARCHAR(1) DEFAULT '1' COMMENT '是否公开: 0-不公开 1-公开',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0,
    remark VARCHAR(500)
);

COMMENT ON TABLE fe_ebook IS '电子书表';
COMMENT ON COLUMN fe_ebook.read_count IS '阅读量';
COMMENT ON COLUMN fe_ebook.public_flag IS '是否公开: 0-不公开 1-公开';

-- 电子书文件表
CREATE TABLE fe_ebook_file (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    book_id VARCHAR(64) NOT NULL COMMENT '电子书ID',
    file_name VARCHAR(200) NOT NULL COMMENT '文件名',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    file_size BIGINT COMMENT '文件大小',
    file_type VARCHAR(50) COMMENT '文件类型: pdf/epub/mobi等',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_ebook_file IS '电子书文件表';
COMMENT ON COLUMN fe_ebook_file.file_type IS '文件类型: pdf/epub/mobi等';

-- 阅读记录表
CREATE TABLE fe_ebook_read (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    book_id VARCHAR(64) NOT NULL COMMENT '电子书ID',
    user_id VARCHAR(64) COMMENT '用户ID',
    read_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '阅读时间',
    progress INTEGER DEFAULT 0 COMMENT '阅读进度(百分比)',
    duration INTEGER DEFAULT 0 COMMENT '阅读时长(秒)',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_ebook_read IS '阅读记录表';
COMMENT ON COLUMN fe_ebook_read.progress IS '阅读进度(百分比)';
COMMENT ON COLUMN fe_ebook_read.duration IS '阅读时长(秒)';

-- 书评表
CREATE TABLE fe_ebook_review (
    id VARCHAR(64) PRIMARY KEY DEFAULT gen_random_uuid()::varchar,
    book_id VARCHAR(64) NOT NULL COMMENT '电子书ID',
    user_id VARCHAR(64) COMMENT '用户ID',
    user_name VARCHAR(100) COMMENT '用户名',
    rating INTEGER NOT NULL COMMENT '评分(1-5星)',
    content TEXT NOT NULL COMMENT '评论内容',
    like_count INTEGER DEFAULT 0 COMMENT '点赞数',
    anonymous BOOLEAN DEFAULT FALSE COMMENT '是否匿名',
    reply_count INTEGER DEFAULT 0 COMMENT '回复数',
    create_by VARCHAR(64),
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    update_by VARCHAR(64),
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    del_flag INTEGER DEFAULT 0
);

COMMENT ON TABLE fe_ebook_review IS '书评表';
COMMENT ON COLUMN fe_ebook_review.rating IS '评分(1-5星)';

-- 索引
CREATE INDEX idx_ebook_category ON fe_ebook(category_id);
CREATE INDEX idx_ebook_column ON fe_ebook(column_id);
CREATE INDEX idx_ebook_public ON fe_ebook(public_flag);
CREATE INDEX idx_ebook_create_time ON fe_ebook(create_time DESC);
CREATE INDEX idx_ebook_file_book ON fe_ebook_file(book_id);
CREATE INDEX idx_read_book ON fe_ebook_read(book_id);
CREATE INDEX idx_read_user ON fe_ebook_read(user_id);
CREATE INDEX idx_review_book ON fe_ebook_review(book_id);
CREATE INDEX idx_review_user ON fe_ebook_review(user_id);