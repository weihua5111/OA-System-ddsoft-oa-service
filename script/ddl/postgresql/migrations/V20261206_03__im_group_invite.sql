-- IM 群邀请链接 / 二维码
-- 背景：群成员只能由群主/管理员逐个从通讯录拉人，群外用户没有任何自助入群入口，
--       也无法把群以二维码形式分享给同事。本表保存群的邀请 token，
--       扫码/打开链接的人凭 token 调 /fe/im/group/invite/join 自助入群。
-- 设计：
--   · 一个群只保留一条「当前有效」的邀请记录（复用查询按 create_time 倒序取最新），
--     群主反复打开二维码拿到的是同一个链接，不会每次点击都新增一条记录；
--   · token 全局唯一，链接可被多人使用，失效由 expire_time 控制，
--     max_uses = 0 表示不限次数（仅做使用量统计）。
-- 幂等：IF NOT EXISTS / token 唯一约束，重复执行不会报错。

CREATE TABLE IF NOT EXISTS im_group_invite (
    id           VARCHAR(64) NOT NULL,
    group_id     VARCHAR(64) NOT NULL,
    token        VARCHAR(64) NOT NULL,
    inviter_id   BIGINT,
    inviter_name VARCHAR(100),
    expire_time  TIMESTAMP   NOT NULL,
    max_uses     INTEGER     NOT NULL DEFAULT 0,
    used_count   INTEGER     NOT NULL DEFAULT 0,
    create_time  TIMESTAMP   NOT NULL DEFAULT now(),
    tenant_id    VARCHAR(20) NOT NULL DEFAULT '000000',
    CONSTRAINT pk_im_group_invite PRIMARY KEY (id),
    CONSTRAINT uk_im_group_invite_token UNIQUE (token)
);

COMMENT ON TABLE im_group_invite IS 'IM群邀请链接（扫码/链接入群，凭 token 兑换群成员身份）';
COMMENT ON COLUMN im_group_invite.group_id IS '所属群ID（im_group.group_id）';
COMMENT ON COLUMN im_group_invite.token IS '邀请令牌（全局唯一，链接/二维码携带）';
COMMENT ON COLUMN im_group_invite.inviter_id IS '生成邀请的用户ID';
COMMENT ON COLUMN im_group_invite.inviter_name IS '生成邀请的用户名称（快照）';
COMMENT ON COLUMN im_group_invite.expire_time IS '过期时间（到期后链接不可再用）';
COMMENT ON COLUMN im_group_invite.max_uses IS '最大使用次数，0 表示不限次数';
COMMENT ON COLUMN im_group_invite.used_count IS '已使用次数（成功入群一次加一）';
COMMENT ON COLUMN im_group_invite.create_time IS '创建时间';
COMMENT ON COLUMN im_group_invite.tenant_id IS '租户编号';

-- 按群查「当前有效邀请」（群主/管理员再次打开二维码时复用同一条）
CREATE INDEX IF NOT EXISTS idx_im_group_invite_group
    ON im_group_invite (tenant_id, group_id, create_time DESC);
