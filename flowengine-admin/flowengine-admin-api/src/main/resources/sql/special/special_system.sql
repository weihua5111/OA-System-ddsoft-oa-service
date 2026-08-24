-- ==============================================================
-- 专题系统数据库表结构
-- 数据库: PostgreSQL
-- 创建时间: 2026-04-20
-- 描述: 专题系统模块的数据库表，包括专题、分类、轮播图、权限等
-- ==============================================================

-- 1. 专题分类表
CREATE TABLE IF NOT EXISTS oa_special_classify (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    name VARCHAR(50) NOT NULL COMMENT '分类名称',
    code VARCHAR(50) NOT NULL COMMENT '分类编码',
    icon VARCHAR(255) COMMENT '分类图标',
    description VARCHAR(200) COMMENT '分类描述',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    status VARCHAR(1) DEFAULT '1' COMMENT '状态: 1-启用 0-禁用',
    special_type VARCHAR(20) COMMENT '专题类型: service-服务专题, work-办事专题, app-应用专题',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除',
    tenant_code VARCHAR(20) DEFAULT '' COMMENT '租户编码'
);

COMMENT ON TABLE oa_special_classify IS '专题分类表';
COMMENT ON COLUMN oa_special_classify.id IS '主键ID';
COMMENT ON COLUMN oa_special_classify.name IS '分类名称';
COMMENT ON COLUMN oa_special_classify.code IS '分类编码';
COMMENT ON COLUMN oa_special_classify.icon IS '分类图标';
COMMENT ON COLUMN oa_special_classify.description IS '分类描述';
COMMENT ON COLUMN oa_special_classify.sort_order IS '排序号';
COMMENT ON COLUMN oa_special_classify.status IS '状态: 1-启用 0-禁用';
COMMENT ON COLUMN oa_special_classify.special_type IS '专题类型';

CREATE INDEX IF NOT EXISTS idx_special_classify_code ON oa_special_classify(code);
CREATE INDEX IF NOT EXISTS idx_special_classify_type ON oa_special_classify(special_type);
CREATE INDEX IF NOT EXISTS idx_special_classify_del ON oa_special_classify(del_flag);

-- 2. 专题轮播图表
CREATE TABLE IF NOT EXISTS oa_special_banner (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    title VARCHAR(100) NOT NULL COMMENT '轮播图标题',
    image_url VARCHAR(500) NOT NULL COMMENT '轮播图图片URL',
    link_url VARCHAR(500) COMMENT '跳转链接',
    special_id VARCHAR(64) COMMENT '关联专题ID',
    special_type VARCHAR(20) COMMENT '关联专题类型',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    position VARCHAR(20) DEFAULT 'index' COMMENT '显示位置: index-首页, detail-详情页',
    status VARCHAR(1) DEFAULT '1' COMMENT '状态: 1-启用 0-禁用',
    link_type VARCHAR(20) DEFAULT 'special' COMMENT '跳转类型: none-无跳转, internal-内部链接, external-外部链接, special-专题',
    target VARCHAR(10) DEFAULT '_blank' COMMENT '打开方式: _self-当前窗口, _blank-新窗口',
    start_time TIMESTAMP COMMENT '开始时间',
    end_time TIMESTAMP COMMENT '结束时间',
    remark VARCHAR(500) COMMENT '备注',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除',
    tenant_code VARCHAR(20) DEFAULT '' COMMENT '租户编码'
);

COMMENT ON TABLE oa_special_banner IS '专题轮播图表';
COMMENT ON COLUMN oa_special_banner.title IS '轮播图标题';
COMMENT ON COLUMN oa_special_banner.image_url IS '轮播图图片URL';
COMMENT ON COLUMN oa_special_banner.link_url IS '跳转链接';
COMMENT ON COLUMN oa_special_banner.special_id IS '关联专题ID';
COMMENT ON COLUMN oa_special_banner.position IS '显示位置';
COMMENT ON COLUMN oa_special_banner.link_type IS '跳转类型';
COMMENT ON COLUMN oa_special_banner.target IS '打开方式';
COMMENT ON COLUMN oa_special_banner.start_time IS '开始时间';
COMMENT ON COLUMN oa_special_banner.end_time IS '结束时间';

CREATE INDEX IF NOT EXISTS idx_special_banner_position ON oa_special_banner(position);
CREATE INDEX IF NOT EXISTS idx_special_banner_special ON oa_special_banner(special_id);
CREATE INDEX IF NOT EXISTS idx_special_banner_del ON oa_special_banner(del_flag);
CREATE INDEX IF NOT EXISTS idx_special_banner_status ON oa_special_banner(status);

-- 3. 专题授权用户表
CREATE TABLE IF NOT EXISTS oa_special_user (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    special_id VARCHAR(64) NOT NULL COMMENT '专题ID',
    user_id BIGINT NOT NULL COMMENT '用户ID',
    special_type VARCHAR(20) COMMENT '专题类型',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除'
);

COMMENT ON TABLE oa_special_user IS '专题授权用户表';
COMMENT ON COLUMN oa_special_user.special_id IS '专题ID';
COMMENT ON COLUMN oa_special_user.user_id IS '用户ID';

CREATE INDEX IF NOT EXISTS idx_special_user_special ON oa_special_user(special_id);
CREATE INDEX IF NOT EXISTS idx_special_user_user ON oa_special_user(user_id);
CREATE INDEX IF NOT EXISTS idx_special_user_del ON oa_special_user(del_flag);

-- 4. 专题授权部门表
CREATE TABLE IF NOT EXISTS oa_special_office (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    special_id VARCHAR(64) NOT NULL COMMENT '专题ID',
    office_id BIGINT NOT NULL COMMENT '部门ID',
    special_type VARCHAR(20) COMMENT '专题类型',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除'
);

COMMENT ON TABLE oa_special_office IS '专题授权部门表';
COMMENT ON COLUMN oa_special_office.special_id IS '专题ID';
COMMENT ON COLUMN oa_special_office.office_id IS '部门ID';

CREATE INDEX IF NOT EXISTS idx_special_office_special ON oa_special_office(special_id);
CREATE INDEX IF NOT EXISTS idx_special_office_office ON oa_special_office(office_id);
CREATE INDEX IF NOT EXISTS idx_special_office_del ON oa_special_office(del_flag);

-- 5. 专题授权角色表
CREATE TABLE IF NOT EXISTS oa_special_role (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    special_id VARCHAR(64) NOT NULL COMMENT '专题ID',
    role_id BIGINT NOT NULL COMMENT '角色ID',
    special_type VARCHAR(20) COMMENT '专题类型',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除'
);

COMMENT ON TABLE oa_special_role IS '专题授权角色表';
COMMENT ON COLUMN oa_special_role.special_id IS '专题ID';
COMMENT ON COLUMN oa_special_role.role_id IS '角色ID';

CREATE INDEX IF NOT EXISTS idx_special_role_special ON oa_special_role(special_id);
CREATE INDEX IF NOT EXISTS idx_special_role_role ON oa_special_role(role_id);
CREATE INDEX IF NOT EXISTS idx_special_role_del ON oa_special_role(del_flag);

-- 6. 专题资料文件表
CREATE TABLE IF NOT EXISTS oa_special_data_file (
    id VARCHAR(64) PRIMARY KEY DEFAULT '',
    special_id VARCHAR(64) NOT NULL COMMENT '专题ID',
    file_name VARCHAR(200) NOT NULL COMMENT '文件名称',
    file_path VARCHAR(500) NOT NULL COMMENT '文件路径',
    file_size BIGINT COMMENT '文件大小',
    file_type VARCHAR(50) COMMENT '文件类型',
    sort_order INTEGER DEFAULT 0 COMMENT '排序号',
    special_type VARCHAR(20) COMMENT '专题类型',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志: 0-正常, 1-已删除'
);

COMMENT ON TABLE oa_special_data_file IS '专题资料文件表';
COMMENT ON COLUMN oa_special_data_file.special_id IS '专题ID';
COMMENT ON COLUMN oa_special_data_file.file_name IS '文件名称';
COMMENT ON COLUMN oa_special_data_file.file_path IS '文件路径';
COMMENT ON COLUMN oa_special_data_file.file_size IS '文件大小';
COMMENT ON COLUMN oa_special_data_file.file_type IS '文件类型';

CREATE INDEX IF NOT EXISTS idx_special_file_special ON oa_special_data_file(special_id);
CREATE INDEX IF NOT EXISTS idx_special_file_del ON oa_special_data_file(del_flag);

-- 7. 更新现有专题表（oa_service_special, oa_work_special, oa_app_special）
-- 为现有的专题表添加新字段

-- 为服务专题表添加字段
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'synopsis') THEN
        ALTER TABLE oa_service_special ADD COLUMN synopsis VARCHAR(500) COMMENT '专题简介/摘要';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'study_count') THEN
        ALTER TABLE oa_service_special ADD COLUMN study_count INTEGER DEFAULT 0 COMMENT '学习人数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'label_one') THEN
        ALTER TABLE oa_service_special ADD COLUMN label_one VARCHAR(50) COMMENT '专题标签1';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'label_two') THEN
        ALTER TABLE oa_service_special ADD COLUMN label_two VARCHAR(50) COMMENT '专题标签2';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'label_tree') THEN
        ALTER TABLE oa_service_special ADD COLUMN label_tree VARCHAR(50) COMMENT '专题标签3';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'author') THEN
        ALTER TABLE oa_service_special ADD COLUMN author VARCHAR(50) COMMENT '作者名称';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'author_avatar') THEN
        ALTER TABLE oa_service_special ADD COLUMN author_avatar VARCHAR(255) COMMENT '作者头像';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'author_signature') THEN
        ALTER TABLE oa_service_special ADD COLUMN author_signature VARCHAR(200) COMMENT '作者签名';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'follower_count') THEN
        ALTER TABLE oa_service_special ADD COLUMN follower_count INTEGER DEFAULT 0 COMMENT '粉丝数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'following_count') THEN
        ALTER TABLE oa_service_special ADD COLUMN following_count INTEGER DEFAULT 0 COMMENT '关注数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'classify_code') THEN
        ALTER TABLE oa_service_special ADD COLUMN classify_code VARCHAR(50) COMMENT '分类编码';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'audit_status') THEN
        ALTER TABLE oa_service_special ADD COLUMN audit_status VARCHAR(20) DEFAULT 'approved' COMMENT '审核状态: pending-待审核, approved-已通过, rejected-已拒绝';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_service_special' AND column_name = 'audit_remark') THEN
        ALTER TABLE oa_service_special ADD COLUMN audit_remark VARCHAR(500) COMMENT '审核意见';
    END IF;
END $$;

-- 为办事专题表添加字段
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'synopsis') THEN
        ALTER TABLE oa_work_special ADD COLUMN synopsis VARCHAR(500) COMMENT '专题简介/摘要';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'study_count') THEN
        ALTER TABLE oa_work_special ADD COLUMN study_count INTEGER DEFAULT 0 COMMENT '学习人数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'label_one') THEN
        ALTER TABLE oa_work_special ADD COLUMN label_one VARCHAR(50) COMMENT '专题标签1';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'label_two') THEN
        ALTER TABLE oa_work_special ADD COLUMN label_two VARCHAR(50) COMMENT '专题标签2';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'label_tree') THEN
        ALTER TABLE oa_work_special ADD COLUMN label_tree VARCHAR(50) COMMENT '专题标签3';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'author') THEN
        ALTER TABLE oa_work_special ADD COLUMN author VARCHAR(50) COMMENT '作者名称';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'author_avatar') THEN
        ALTER TABLE oa_work_special ADD COLUMN author_avatar VARCHAR(255) COMMENT '作者头像';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'author_signature') THEN
        ALTER TABLE oa_work_special ADD COLUMN author_signature VARCHAR(200) COMMENT '作者签名';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'follower_count') THEN
        ALTER TABLE oa_work_special ADD COLUMN follower_count INTEGER DEFAULT 0 COMMENT '粉丝数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'following_count') THEN
        ALTER TABLE oa_work_special ADD COLUMN following_count INTEGER DEFAULT 0 COMMENT '关注数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'classify_code') THEN
        ALTER TABLE oa_work_special ADD COLUMN classify_code VARCHAR(50) COMMENT '分类编码';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'audit_status') THEN
        ALTER TABLE oa_work_special ADD COLUMN audit_status VARCHAR(20) DEFAULT 'approved' COMMENT '审核状态';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_work_special' AND column_name = 'audit_remark') THEN
        ALTER TABLE oa_work_special ADD COLUMN audit_remark VARCHAR(500) COMMENT '审核意见';
    END IF;
END $$;

-- 为应用专题表添加字段
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'synopsis') THEN
        ALTER TABLE oa_app_special ADD COLUMN synopsis VARCHAR(500) COMMENT '专题简介/摘要';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'study_count') THEN
        ALTER TABLE oa_app_special ADD COLUMN study_count INTEGER DEFAULT 0 COMMENT '学习人数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'label_one') THEN
        ALTER TABLE oa_app_special ADD COLUMN label_one VARCHAR(50) COMMENT '专题标签1';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'label_two') THEN
        ALTER TABLE oa_app_special ADD COLUMN label_two VARCHAR(50) COMMENT '专题标签2';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'label_tree') THEN
        ALTER TABLE oa_app_special ADD COLUMN label_tree VARCHAR(50) COMMENT '专题标签3';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'author') THEN
        ALTER TABLE oa_app_special ADD COLUMN author VARCHAR(50) COMMENT '作者名称';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'author_avatar') THEN
        ALTER TABLE oa_app_special ADD COLUMN author_avatar VARCHAR(255) COMMENT '作者头像';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'author_signature') THEN
        ALTER TABLE oa_app_special ADD COLUMN author_signature VARCHAR(200) COMMENT '作者签名';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'follower_count') THEN
        ALTER TABLE oa_app_special ADD COLUMN follower_count INTEGER DEFAULT 0 COMMENT '粉丝数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'following_count') THEN
        ALTER TABLE oa_app_special ADD COLUMN following_count INTEGER DEFAULT 0 COMMENT '关注数';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'classify_code') THEN
        ALTER TABLE oa_app_special ADD COLUMN classify_code VARCHAR(50) COMMENT '分类编码';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'audit_status') THEN
        ALTER TABLE oa_app_special ADD COLUMN audit_status VARCHAR(20) DEFAULT 'approved' COMMENT '审核状态';
    END IF;
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns WHERE table_name = 'oa_app_special' AND column_name = 'audit_remark') THEN
        ALTER TABLE oa_app_special ADD COLUMN audit_remark VARCHAR(500) COMMENT '审核意见';
    END IF;
END $$;

-- 8. 插入默认分类数据
INSERT INTO oa_special_classify (id, name, code, icon, description, sort_order, status, special_type, del_flag)
VALUES
    ('classify_recommend', '推荐专题', 'recommend', 'icon-recommend', '推荐专题分类', 1, '1', 'service', '0'),
    ('classify_latest', '最新专题', 'latest', 'icon-latest', '最新专题分类', 2, '1', 'service', '0'),
    ('classify_hot', '热门专题', 'hot', 'icon-hot', '热门专题分类', 3, '1', 'service', '0')
ON CONFLICT (id) DO NOTHING;

-- 9. 插入默认轮播图数据
INSERT INTO oa_special_banner (id, title, image_url, link_url, sort_order, position, status, link_type, target, del_flag)
VALUES
    ('banner_1', '专题推荐', '/images/banner-special-1.png', '', 1, 'index', '1', 'special', '_blank', '0'),
    ('banner_2', '热门专题', '/images/banner-special-2.png', '', 2, 'index', '1', 'special', '_blank', '0'),
    ('banner_3', '最新专题', '/images/banner-special-3.png', '', 3, 'index', '1', 'special', '_blank', '0')
ON CONFLICT (id) DO NOTHING;

-- ==============================================================
-- 结束
-- ==============================================================
