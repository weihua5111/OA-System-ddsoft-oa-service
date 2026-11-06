-- =============================================================================
-- 信息平台 · 迁移：文章操作日志表 info_article_log（20261105-chenweihua）
-- 目标库：PostgreSQL 18.6 @ localhost:5432 / db=postgres
--
-- info_article_log 口径
--   · 一次操作一行，operation 取值 publish/update/audit/delete，
--     与前端「操作日志」弹框的四个动作一一对应；
--   · 审核结果不另开状态列，直接冗余 audit_status('1'通过/'2'不通过) + audit_remark，
--     这样「谁在什么时间审核通过还是不通过、审核内容是什么」一行就能答完整，
--     不必回查 info_article（文章的 audit_status 会被后续编辑重置，历史会丢）；
--   · operator_name 在写入时冗余：sys_user 可能被注销或改名，
--     日志必须保留当时的操作人姓名，不能靠 join 事后还原；
--   · 日志只写不删，del_flag 保留但业务上不做软删入口。
--
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务：不写 BEGIN/COMMIT，Flyway 自动为每个 migration 包事务。
-- =============================================================================

CREATE TABLE IF NOT EXISTS info_article_log (
    id              bigint        NOT NULL,
    article_id      bigint        NOT NULL,
    article_title   varchar(500),
    operation       varchar(32)   NOT NULL,
    operator_id     varchar(64),
    operator_name   varchar(64),
    operate_time    timestamp     NOT NULL,
    audit_status    char(1),
    audit_remark    varchar(1000),
    detail          varchar(1000),
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_code     varchar(64),
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    CONSTRAINT pk_info_article_log PRIMARY KEY (id)
);

COMMENT ON TABLE  info_article_log IS '信息文章操作日志：新建/编辑/审核/删除逐条留痕，供列表页「日志」弹框展示';
COMMENT ON COLUMN info_article_log.operation IS 'publish 新建 / update 编辑 / audit 审核 / delete 删除';
COMMENT ON COLUMN info_article_log.operator_name IS '操作人姓名，写入时冗余（sys_user 改名或注销后日志仍可读）';
COMMENT ON COLUMN info_article_log.operate_time IS '操作发生时间；审核行即审核时间';
COMMENT ON COLUMN info_article_log.audit_status IS '仅 audit 行有值：1 通过 / 2 不通过（文章表的该字段会被后续编辑重置，故此处单独留档）';
COMMENT ON COLUMN info_article_log.audit_remark IS '仅 audit 行有值：审核意见原文';
COMMENT ON COLUMN info_article_log.detail IS '操作补充说明，如「审核通过后重新提交」之类的上下文';

CREATE INDEX IF NOT EXISTS idx_info_article_log_article
    ON info_article_log (article_id, operate_time DESC)
    WHERE del_flag = '0';

CREATE INDEX IF NOT EXISTS idx_info_article_log_tenant_id
    ON info_article_log (tenant_id);
