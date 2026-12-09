-- ============================================================================
-- V20261209_01 伙伴关系管理 · 门户售后（退货 / 换货 / 索赔）1 表
--
-- 依据文档：oa-web src/views/partner/demo/portal-aftersales.ts（前端先行数据层，本迁移补后端落点）。
-- 口径与 V20261116_45（门户交易）完全一致：varchar 审计 / 幂等 DDL / date 列日期粒度。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 1 新表：
--   fe_partner_portal_after_sales  门户售后单（退货 / 换货 / 索赔）
--
-- 关键裁决：
--   * 不复用 fe_partner_return_order —— 后者是采购方对供应商的退货语义，
--     且 type 是自由 varchar(100)、无 CHECK 无枚举，语义与门户自助不符。
--   * 售后单挂在门户订单上（order_id），仅「已发货 / 已收货」订单可申请；
--     同一订单存在未完结售后单（submitted/approved）时不允许重复提交。
--   * 金额口径是「元」numeric(18,2)（与门户订单 price「元/件」一致）：
--     退货 / 换货按订单单价折算（qty × order.price），索赔取伙伴申报金额 claimAmount。
--     前端演示层用「万元」，切换后端时按 amount / 10000 展示，不改库。
--   * 索赔数量固定取订单数量（qty 冗余订单 qty），不收前端数量。
--   * partner_id 归属，列表按 partnerId 身份裁剪；不补业务种子（运行期产生）。
--   * as_no=AS-{年}-{雪花 id}，与门户订单 PO-{年}-{雪花 id} 同风格。
--   * created_at/handled_at 均 date 列（demo 日期粒度 yyyy-MM-dd），实体对外文本，PO LocalDate。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 门户售后 fe_partner_portal_after_sales（portal-aftersales.ts AfterSalesCase）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_after_sales (
    id              bigint        NOT NULL,
    as_no           varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    order_id        bigint        NOT NULL,
    order_no        varchar(64)   NOT NULL,
    sku             varchar(32)   NOT NULL,
    product         varchar(200)  NOT NULL,
    type            varchar(16)   NOT NULL,
    qty             integer       NOT NULL DEFAULT 0,
    amount          numeric(18,2) NOT NULL DEFAULT 0,
    reason          varchar(500)  NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'submitted',
    created_at      date          NOT NULL,
    handled_at      date,
    reply           varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_after_sales PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_after_sales IS '门户售后单（退货 / 换货 / 索赔；oa-web demo/portal-aftersales.ts；按 partnerId 身份裁剪）';
COMMENT ON COLUMN fe_partner_portal_after_sales.as_no IS '售后单号 AS-{年}-{雪花 id}';
COMMENT ON COLUMN fe_partner_portal_after_sales.partner_id IS '伙伴主档 id（门户身份裁剪；准入须 qualified）';
COMMENT ON COLUMN fe_partner_portal_after_sales.order_id IS '门户订单 id（仅 shipped / received 可申请）';
COMMENT ON COLUMN fe_partner_portal_after_sales.order_no IS '门户订单号（冗余自订单，便于列表展示）';
COMMENT ON COLUMN fe_partner_portal_after_sales.sku IS '目录 SKU（冗余自订单）';
COMMENT ON COLUMN fe_partner_portal_after_sales.product IS '产品名称（冗余自订单）';
COMMENT ON COLUMN fe_partner_portal_after_sales.type IS 'after_sales_type：return 退货 / exchange 换货 / claim 索赔';
COMMENT ON COLUMN fe_partner_portal_after_sales.qty IS '涉及数量（退货 / 换货须 > 0 且不超过订单数量；索赔固定取订单数量）';
COMMENT ON COLUMN fe_partner_portal_after_sales.amount IS '涉及金额（元，非万元）：退货 / 换货 = qty × 订单单价，索赔取伙伴申报金额';
COMMENT ON COLUMN fe_partner_portal_after_sales.reason IS '售后原因（申请必填，可追溯）';
COMMENT ON COLUMN fe_partner_portal_after_sales.status IS 'after_sales_status：submitted 待处理 / approved 已受理 / rejected 已驳回 / done 已完结 / cancelled 已撤销';
COMMENT ON COLUMN fe_partner_portal_after_sales.created_at IS '申请日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_after_sales.handled_at IS '处理日期 yyyy-MM-dd（撤销 / 平台处理时落）';
COMMENT ON COLUMN fe_partner_portal_after_sales.reply IS '平台处理回复（平台处理必填）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_portal_after_sales_no ON fe_partner_portal_after_sales (as_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_after_sales_partner ON fe_partner_portal_after_sales (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_after_sales_order ON fe_partner_portal_after_sales (del_flag, order_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_after_sales_status ON fe_partner_portal_after_sales (del_flag, status);
