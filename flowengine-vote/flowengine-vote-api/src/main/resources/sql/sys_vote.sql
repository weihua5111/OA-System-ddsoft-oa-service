-- ============================================
-- FlowEngine 投票模块 数据库表结构
-- 迁移自 jeespring-community/vote
-- 创建时间: 2026-04-17
-- ============================================

-- 投票表
CREATE TABLE IF NOT EXISTS sys_vote (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(200) NOT NULL COMMENT '投票标题',
    explain_text VARCHAR(1000) COMMENT '投票说明',
    state INTEGER DEFAULT 1 COMMENT '投票状态：1-未发布 2-已发布 3-已开始 4-已结束',
    start_time TIMESTAMP COMMENT '开始时间',
    end_time TIMESTAMP COMMENT '结束时间',
    auth_all_user INTEGER DEFAULT 1 COMMENT '是否所有人都有权限：0-否 1-是',
    everyday_max_num INTEGER COMMENT '每日最大可投票次数',
    create_user VARCHAR(64) COMMENT '创建人ID',
    show_content VARCHAR(500) COMMENT '投票提交后显示的内容',
    activity_id VARCHAR(64) COMMENT '关联的活动ID',
    background_photo VARCHAR(500) COMMENT '背景图片',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_vote IS '投票表';
COMMENT ON COLUMN sys_vote.title IS '投票标题';
COMMENT ON COLUMN sys_vote.explain_text IS '投票说明';
COMMENT ON COLUMN sys_vote.state IS '投票状态';
COMMENT ON COLUMN sys_vote.start_time IS '开始时间';
COMMENT ON COLUMN sys_vote.end_time IS '结束时间';
COMMENT ON COLUMN sys_vote.auth_all_user IS '是否所有人都有权限';

-- 投票选项表
CREATE TABLE IF NOT EXISTS sys_vote_option (
    id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT NOT NULL COMMENT '投票ID',
    content_title VARCHAR(200) COMMENT '选项标题/问题',
    choice_type VARCHAR(1) DEFAULT '1' COMMENT '选择类型：1-单选 2-多选',
    min_choice_num INTEGER DEFAULT 1 COMMENT '多选时最少要选多少个',
    max_choice_num INTEGER DEFAULT 1 COMMENT '多选时最大可以选多少个',
    content_str VARCHAR(4000) COMMENT '选项内容字符串（用___分隔）',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_vote_option IS '投票选项表';
COMMENT ON COLUMN sys_vote_option.parent_id IS '投票ID';
COMMENT ON COLUMN sys_vote_option.content_title IS '选项标题';
COMMENT ON COLUMN sys_vote_option.choice_type IS '选择类型';
COMMENT ON COLUMN sys_vote_option.content_str IS '选项内容字符串';

-- 投票用户答案表
CREATE TABLE IF NOT EXISTS sys_vote_user_answer (
    id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT NOT NULL COMMENT '投票选项ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    answer VARCHAR(500) COMMENT '用户选择的答案',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_vote_user_answer IS '投票用户答案表';
COMMENT ON COLUMN sys_vote_user_answer.parent_id IS '投票选项ID';
COMMENT ON COLUMN sys_vote_user_answer.user_id IS '用户ID';
COMMENT ON COLUMN sys_vote_user_answer.answer IS '用户选择的答案';

-- 投票用户权限表
CREATE TABLE IF NOT EXISTS sys_vote_user (
    id BIGSERIAL PRIMARY KEY,
    parent_id BIGINT NOT NULL COMMENT '投票ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_vote_user IS '投票用户权限表';
COMMENT ON COLUMN sys_vote_user.parent_id IS '投票ID';
COMMENT ON COLUMN sys_vote_user.user_id IS '用户ID';

-- 索引
CREATE INDEX idx_vote_title ON sys_vote(title);
CREATE INDEX idx_vote_state ON sys_vote(state);
CREATE INDEX idx_vote_create_user ON sys_vote(create_user);
CREATE INDEX idx_vote_del_flag ON sys_vote(del_flag);
CREATE INDEX idx_option_parent_id ON sys_vote_option(parent_id);
CREATE INDEX idx_answer_parent_id ON sys_vote_user_answer(parent_id);
CREATE INDEX idx_answer_user_id ON sys_vote_user_answer(user_id);
CREATE INDEX idx_vote_user_parent_id ON sys_vote_user(parent_id);
CREATE INDEX idx_vote_user_user_id ON sys_vote_user(user_id);
