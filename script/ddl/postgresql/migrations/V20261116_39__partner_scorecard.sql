-- ============================================================================
-- V20261116_39 伙伴关系管理 · 05 卷机会服务与治理域：专项族 performance 记分卡 1 表（纯 DDL，无业务种子）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.3（绩效记分卡专用接口）+ 附录 A.100.10（Scorecard/ScorecardLog）。
-- 真源：oa-web src/views/partner/demo/performance.ts（pdb 形状）。
-- 口径与 V20261116_38 完全一致（varchar 审计 / 幂等 DDL / 比率 numeric(9,6)）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 1 新表：
--   fe_partner_scorecard  绩效记分卡（五维评分 → 加权总分 → 等级 → 评分/复核/发布流转）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 与桥接 fe_partner_performance 是两套形状，各自独立建表不复用（桥接是通用 CRUD 台账，
--     本表是五维评分流转专项）。
--   * 无 owner_id/dept_id 列：评估流转天然跨部门（demo 种子评分人渠道部、复核人总监），
--     契约 §5.3 未要求 owner 收敛，列表与动作均不做归属裁剪。
--   * weights/scores/prev_scores/logs 落 text JSON（契约 00 卷 §4：JSON 一律 text），
--     形状分别为 Record<dimension,number> ×3 与 ScorecardLog[]。
--   * scorecard_dimension 含 compliance（demo 五维），契约 §5.11 枚举表漏列 compliance，按 demo 补齐。
--   * 等级/总分/环比/权重异常均为派生值，不落库，服务层按 demo 同套阈值计算后随出参返回。
--   * scored_at/reviewed_at/published_at 是 date 列，未评分/未复核/未发布时为 NULL，
--     实体对外 yyyy-MM-dd 文本（空为 null），Converter 显式转换。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、绩效记分卡 fe_partner_scorecard（performance.ts Scorecard）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_scorecard (
    id              bigint        NOT NULL,
    partner_id      bigint        NOT NULL,
    period          varchar(32)   NOT NULL,
    prev_period     varchar(32),
    status          varchar(16)   NOT NULL DEFAULT 'scoring',
    weights         text          NOT NULL,
    scores          text          NOT NULL,
    prev_scores     text          NOT NULL,
    scorer          varchar(64),
    scored_at       date,
    score_opinion   varchar(500),
    reviewer        varchar(64),
    reviewed_at     date,
    review_opinion  varchar(500),
    publisher       varchar(64),
    published_at    date,
    publish_opinion varchar(500),
    logs            text          NOT NULL DEFAULT '[]',
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_scorecard PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_scorecard IS '绩效记分卡（05 卷 §5.3 专项族 performance，performance.ts Scorecard；与桥接 fe_partner_performance 两套形状）';
COMMENT ON COLUMN fe_partner_scorecard.partner_id IS '评估伙伴主档 id（create 校验存在于主档）';
COMMENT ON COLUMN fe_partner_scorecard.period IS '本期评估周期（如 2026-Q3）';
COMMENT ON COLUMN fe_partner_scorecard.prev_period IS '上期（环比基准）；新建为空，历史数据接线时回填';
COMMENT ON COLUMN fe_partner_scorecard.status IS 'scorecard_status：scoring 评分中 / reviewing 待复核 / published 已发布';
COMMENT ON COLUMN fe_partner_scorecard.weights IS '五维权重 JSON（quality/delivery/cost/service/compliance，合计必须为 1）';
COMMENT ON COLUMN fe_partner_scorecard.scores IS '本期五维得分 JSON（0-100）';
COMMENT ON COLUMN fe_partner_scorecard.prev_scores IS '上期五维得分 JSON（0-100，环比基准）';
COMMENT ON COLUMN fe_partner_scorecard.scorer IS '评分人（提交评分时取登录昵称）';
COMMENT ON COLUMN fe_partner_scorecard.scored_at IS '评分日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_scorecard.reviewer IS '复核人（不得与评分人相同）';
COMMENT ON COLUMN fe_partner_scorecard.reviewed_at IS '复核日期 yyyy-MM-dd（发布前置：必须非空）';
COMMENT ON COLUMN fe_partner_scorecard.publisher IS '发布人';
COMMENT ON COLUMN fe_partner_scorecard.published_at IS '发布日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_scorecard.logs IS '流转留痕 ScorecardLog[] JSON（at/actor/action/opinion/stage）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_scorecard_partner ON fe_partner_scorecard (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_scorecard_status ON fe_partner_scorecard (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_scorecard_period ON fe_partner_scorecard (del_flag, period);
