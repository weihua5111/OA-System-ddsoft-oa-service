-- ============================================================================
-- V20261116_26 伙伴关系管理 · 治理域收尾：参与度指标 + QBR 评审 + 主档银行账号列
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   01 卷 §1.1（engagementMetric / qbrReview 资源行）§1.3（QBR 动作 / 参与度缺省计算）
--   §1.8（实现状态与设计收敛）+ 附录 A.17（EngagementMetric）/ A.18（QbrReview）。
-- 真源：oa-web src/views/partner/demo/governance.ts（engagementSeed / qbrSeed /
--   addQbr / saveQbrItem / publishQbr / saveEngagement）。
-- 口径与 V20261115_10 完全一致（text JSON / varchar 审计 / boolean / 部分唯一索引）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS /
--   ALTER ... ADD COLUMN IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表 + 1 列：
--   fe_partner_engagement_metric（参与度指标，P1，health 行的键）
--   fe_partner_qbr_review（QBR 季度业务评审，P1/P2，items 落 text JSON）
--   fe_partner.bank_account（敏感变更 bank_account 生效时的主档落点，迁移 26 新增；
--     附录 A info 无此字段，DTO 附加输出、前端忽略未知字段，见 01 卷 §1.8）
-- tier / review_plan / sensitive_change / grade_log 已在迁移 09/10 建表，不重建。
-- kyb_check 是 P3，本期不建表（health 的 KYB 项计 0）。
--
-- 口径说明：
--   * 两表都是伙伴子资源（owner 档经 fe_partner 收敛，同 tier/review_plan），
--     不设 owner_id/dept_id 列，scope 走 PartnerSubResourceScope。
--   * engagement：active_score / level 是可编辑字段（PvEngagementTable 显式传值）；
--     create 缺省时后端按种子公式算 active_score、engagementLevelOf 算 level，
--     update 不强制重算（忠实 demo saveEngagement）。
--     level: excellent / good / watch / risk（阈值 80/62/45）。
--   * qbr：create 强制 status='draft' / items=[]（demo addQbr）；
--     item 动作按 item.id upsert items JSON；publish 置 published 无守卫。
--     status: draft / published / archived；items[].status: open/doing/done/closed。
--   * 每伙伴每期间至多一条参与度指标（部分唯一索引）；QBR 不设唯一约束
--     （契约未定义，demo 亦未强制）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、参与度指标 fe_partner_engagement_metric
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_engagement_metric (
    id                    bigint        NOT NULL,
    partner_id            bigint        NOT NULL,
    period                varchar(20)   NOT NULL,
    login_days            integer       NOT NULL DEFAULT 0,
    profile_completeness  numeric(5,2)  NOT NULL DEFAULT 0,
    training_completion   numeric(5,2)  NOT NULL DEFAULT 0,
    asset_download        integer       NOT NULL DEFAULT 0,
    response_hours        numeric(5,2)  NOT NULL DEFAULT 0,
    active_score          numeric(5,2)  NOT NULL DEFAULT 0,
    level                 varchar(16)   NOT NULL DEFAULT 'risk',
    remark                varchar(500),
    del_flag              char(1)       NOT NULL DEFAULT '0',
    tenant_id             varchar(20)   NOT NULL DEFAULT '000000',
    version               integer       NOT NULL DEFAULT 0,
    create_by             varchar(64),
    create_time           timestamp,
    update_by             varchar(64),
    update_time           timestamp,
    CONSTRAINT pk_fe_partner_engagement_metric PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_engagement_metric IS '伙伴参与度指标（P1，health 健康度行的键）';
COMMENT ON COLUMN fe_partner_engagement_metric.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_engagement_metric.period IS '统计期间（如 2026-Q3）';
COMMENT ON COLUMN fe_partner_engagement_metric.login_days IS '登录天数';
COMMENT ON COLUMN fe_partner_engagement_metric.profile_completeness IS '档案完整度（0-100）';
COMMENT ON COLUMN fe_partner_engagement_metric.training_completion IS '培训完成度（0-100）';
COMMENT ON COLUMN fe_partner_engagement_metric.asset_download IS '资产下载次数';
COMMENT ON COLUMN fe_partner_engagement_metric.response_hours IS '平均响应时长（小时）';
COMMENT ON COLUMN fe_partner_engagement_metric.active_score IS '参与度总分 0-100（可编辑；create 缺省按种子公式计算）';
COMMENT ON COLUMN fe_partner_engagement_metric.level IS '健康度等级：excellent / good / watch / risk（阈值 80/62/45，可编辑）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_engagement_period ON fe_partner_engagement_metric (partner_id, period)
    WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_partner_engagement_partner ON fe_partner_engagement_metric (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_engagement_level   ON fe_partner_engagement_metric (level);


-- ----------------------------------------------------------------------------
-- 二、QBR 季度业务评审 fe_partner_qbr_review
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_qbr_review (
    id           bigint        NOT NULL,
    partner_id   bigint        NOT NULL,
    period       varchar(20)   NOT NULL,
    review_date  date,
    attendees    varchar(500),
    score        numeric(5,2)  NOT NULL DEFAULT 0,
    status       varchar(16)   NOT NULL DEFAULT 'draft',
    summary      varchar(1000),
    items        text,
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    version      integer       NOT NULL DEFAULT 0,
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_qbr_review PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_qbr_review IS '伙伴 QBR 季度业务评审（P1/P2，发布后同步伙伴门户）';
COMMENT ON COLUMN fe_partner_qbr_review.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_qbr_review.period IS '评审期间（如 2026-Q3）';
COMMENT ON COLUMN fe_partner_qbr_review.review_date IS '评审日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_qbr_review.attendees IS '参会人（自由文本）';
COMMENT ON COLUMN fe_partner_qbr_review.score IS '综合得分 0-100';
COMMENT ON COLUMN fe_partner_qbr_review.status IS 'draft 草稿 / published 已发布 / archived 已归档（create 强制 draft）';
COMMENT ON COLUMN fe_partner_qbr_review.summary IS '评审纪要';
COMMENT ON COLUMN fe_partner_qbr_review.items IS '改进项 QbrItem[] JSON 文本（id/title/category/owner/due/status/conclusion；未闭环=open|doing）';

CREATE INDEX IF NOT EXISTS idx_partner_qbr_partner ON fe_partner_qbr_review (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_qbr_status  ON fe_partner_qbr_review (status);


-- ----------------------------------------------------------------------------
-- 三、主档新增银行账号列（敏感变更 bank_account 生效落点）
-- ----------------------------------------------------------------------------

ALTER TABLE fe_partner ADD COLUMN IF NOT EXISTS bank_account varchar(64);
COMMENT ON COLUMN fe_partner.bank_account IS '银行账号（敏感字段，变更走 sensitiveChange 双人复核+冷静期；附录 A info 无此字段，DTO 附加输出）';