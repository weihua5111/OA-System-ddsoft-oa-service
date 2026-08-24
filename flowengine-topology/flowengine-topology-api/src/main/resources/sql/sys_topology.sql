-- ============================================
-- FlowEngine 拓扑图模块 数据库表结构
-- 迁移自 jeespring-topology
-- 创建时间: 2026-04-17
-- ============================================

-- 拓扑图表
CREATE TABLE IF NOT EXISTS sys_topology (
    id BIGSERIAL PRIMARY KEY,
    topology_name VARCHAR(100) NOT NULL COMMENT '拓扑图名称',
    topology_url VARCHAR(500) COMMENT '拓扑图存储路径/URL',
    type VARCHAR(50) COMMENT '拓扑图类型',
    description VARCHAR(500) COMMENT '描述',
    cover VARCHAR(500) COMMENT '封面图路径',
    update_counts INTEGER DEFAULT 0 COMMENT '编辑次数',
    love_counts INTEGER DEFAULT 0 COMMENT '点赞次数',
    look_counts INTEGER DEFAULT 0 COMMENT '查看次数',
    status VARCHAR(10) DEFAULT '0' COMMENT '状态：0-正常',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_topology IS '拓扑图表';
COMMENT ON COLUMN sys_topology.id IS '主键ID';
COMMENT ON COLUMN sys_topology.topology_name IS '拓扑图名称';
COMMENT ON COLUMN sys_topology.topology_url IS '拓扑图存储路径/URL';
COMMENT ON COLUMN sys_topology.type IS '拓扑图类型';
COMMENT ON COLUMN sys_topology.description IS '描述';
COMMENT ON COLUMN sys_topology.cover IS '封面图路径';
COMMENT ON COLUMN sys_topology.update_counts IS '编辑次数';
COMMENT ON COLUMN sys_topology.love_counts IS '点赞次数';
COMMENT ON COLUMN sys_topology.look_counts IS '查看次数';
COMMENT ON COLUMN sys_topology.status IS '状态';

-- 拓扑图成员表
CREATE TABLE IF NOT EXISTS sys_topology_member (
    id BIGSERIAL PRIMARY KEY,
    topology_id BIGINT NOT NULL COMMENT '拓扑图ID',
    user_id BIGINT COMMENT '用户ID',
    user_name VARCHAR(100) COMMENT '用户名称',
    user_image VARCHAR(500) COMMENT '用户头像',
    is_love VARCHAR(1) DEFAULT '0' COMMENT '是否收藏：0-未收藏 1-已收藏',
    share_id VARCHAR(50) COMMENT '分享明细ID',
    member_type VARCHAR(1) DEFAULT '0' COMMENT '成员类型：0-可编辑 1-只读',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_topology_member IS '拓扑图分享成员表';
COMMENT ON COLUMN sys_topology_member.topology_id IS '拓扑图ID';
COMMENT ON COLUMN sys_topology_member.user_id IS '用户ID';
COMMENT ON COLUMN sys_topology_member.is_love IS '是否收藏';
COMMENT ON COLUMN sys_topology_member.member_type IS '成员类型';

-- 拓扑图分享信息表
CREATE TABLE IF NOT EXISTS sys_topology_share_info (
    id BIGSERIAL PRIMARY KEY,
    topology_id BIGINT NOT NULL COMMENT '拓扑图ID',
    topology_name VARCHAR(100) COMMENT '拓扑图名称',
    share_type VARCHAR(1) DEFAULT '1' COMMENT '分享类型：1-内部只查看 2-内部可编辑 3-外部只查看 4-外部可编辑',
    share_user_id BIGINT COMMENT '分享人ID',
    share_user_name VARCHAR(100) COMMENT '分享人名称',
    status VARCHAR(1) DEFAULT '0' COMMENT '分享状态：0-分享中 1-取消分享',
    share_url VARCHAR(500) COMMENT '分享链接',
    share_code VARCHAR(64) COMMENT '分享码',
    share_phones VARCHAR(500) COMMENT '外部人员手机号列表',
    valid_start_time TIMESTAMP COMMENT '分享有效期开始时间',
    valid_end_time TIMESTAMP COMMENT '分享有效期结束时间',
    need_password VARCHAR(1) DEFAULT '0' COMMENT '是否需要密码：0-否 1-是',
    access_password VARCHAR(64) COMMENT '访问密码（加密）',
    del_flag VARCHAR(1) DEFAULT '0' COMMENT '删除标志：0-正常 1-删除',
    remark VARCHAR(500) COMMENT '备注',
    tenant_id BIGINT DEFAULT 1 COMMENT '租户编号',
    create_by VARCHAR(64) DEFAULT '' COMMENT '创建者',
    create_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_by VARCHAR(64) DEFAULT '' COMMENT '更新者',
    update_time TIMESTAMP DEFAULT CURRENT_TIMESTAMP COMMENT '更新时间'
);

COMMENT ON TABLE sys_topology_share_info IS '拓扑图分享信息表';
COMMENT ON COLUMN sys_topology_share_info.share_type IS '分享类型';
COMMENT ON COLUMN sys_topology_share_info.status IS '分享状态';
COMMENT ON COLUMN sys_topology_share_info.share_code IS '分享码';
COMMENT ON COLUMN sys_topology_share_info.need_password IS '是否需要密码';

-- 索引
CREATE INDEX idx_topology_name ON sys_topology(topology_name);
CREATE INDEX idx_topology_status ON sys_topology(status);
CREATE INDEX idx_topology_del_flag ON sys_topology(del_flag);
CREATE INDEX idx_member_topology_id ON sys_topology_member(topology_id);
CREATE INDEX idx_member_user_id ON sys_topology_member(user_id);
CREATE INDEX idx_share_topology_id ON sys_topology_share_info(topology_id);
CREATE INDEX idx_share_code ON sys_topology_share_info(share_code);
