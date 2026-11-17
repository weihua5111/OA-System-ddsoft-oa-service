-- ============================================================================
-- V20261116_45 伙伴关系管理 · 05 卷机会服务与治理域：专项族 portal 交易 2 表
-- （原编号 43 与并行的 data_query 迁移撞号，Flyway 版本须唯一，故顺延至 45；E3b 用 46）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   05 卷 §5.6（伙伴门户）+ 附录 A.100.14（PortalInquiry / PortalOrder）。
-- 真源：oa-web src/views/partner/demo/portal.ts（ptdb.inquiries / ptdb.orders）。
-- 口径与 V20261116_41 完全一致（varchar 审计 / 幂等 DDL / date 列日期粒度）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 2 新表：
--   fe_partner_portal_inquiry  门户询价（提交 → 平台报价 → 接受报价闭环生成订单）
--   fe_partner_portal_order    伙伴订单（草稿 → 提交 → 平台确认 → 发货 → 收货 / 取消）
--
-- 关键裁决（详见 05 卷实现状态节 §5.13）：
--   * 询价/订单是伙伴自助交易数据（partner_id 归属），不补业务种子（运行期产生）；
--     列表按 partnerId 身份裁剪（门户只看到自己的询价/订单）。
--   * 单价口径是「元/件」BigDecimal numeric(18,2)，非万元；订单金额（万元）= qty×price/10000
--     仅前端派生展示，不落库（附录 PortalOrder 无 amount 列）。
--   * 目录与提货价复用价盘 fe_partner_price_item（status=active 才可询/下单）；
--     门户提货价 portalPriceOf：促销期内取促销价，否则取渠道价（不另建价格口径）。
--   * 门户准入：伙伴主档 status=qualified 才可使用自助门户（契约 inquiry create 明列，
--     order create 按门户闸一致适用）；partnerId 由入参显式传入并校验存在。
--   * inqNo=INQ-{年}-{雪花 id}、orderNo=PO-{年}-{雪花 id}（demo seq 尾 4 位仅演示态，后端雪花保唯一）。
--   * created_at/submitted_at/... 均 date 列（demo 日期粒度 yyyy-MM-dd），实体对外文本，PO LocalDate。
--   * accept 接受报价跨资源生成订单（status=submitted、price=quotedPrice、inquiryId 回填），询价置 closed。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、门户询价 fe_partner_portal_inquiry（portal.ts PortalInquiry）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_inquiry (
    id              bigint        NOT NULL,
    inq_no          varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    sku             varchar(32)   NOT NULL,
    product         varchar(200)  NOT NULL,
    qty             integer       NOT NULL DEFAULT 0,
    target_price    numeric(18,2) NOT NULL DEFAULT 0,
    note            varchar(500),
    status          varchar(16)   NOT NULL DEFAULT 'submitted',
    created_at      date          NOT NULL,
    quoted_price    numeric(18,2),
    quoted_at       date,
    quote_valid_to  date,
    quote_note      varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_inquiry PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_inquiry IS '门户询价（05 卷 §5.6 专项族 portal，portal.ts PortalInquiry；伙伴自助，按 partnerId 身份裁剪）';
COMMENT ON COLUMN fe_partner_portal_inquiry.inq_no IS '询价单号 INQ-{年}-{雪花 id}';
COMMENT ON COLUMN fe_partner_portal_inquiry.partner_id IS '伙伴主档 id（门户身份裁剪；准入须 qualified）';
COMMENT ON COLUMN fe_partner_portal_inquiry.sku IS '目录 SKU（须价盘 status=active）';
COMMENT ON COLUMN fe_partner_portal_inquiry.product IS '产品名称（冗余自价盘）';
COMMENT ON COLUMN fe_partner_portal_inquiry.qty IS '询价数量（须 > 0）';
COMMENT ON COLUMN fe_partner_portal_inquiry.target_price IS '目标价（元/件，须 > 0；非万元）';
COMMENT ON COLUMN fe_partner_portal_inquiry.status IS 'inquiry_status：submitted 待报价 / quoted 已报价 / closed 已成交 / expired 已过期';
COMMENT ON COLUMN fe_partner_portal_inquiry.created_at IS '询价日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_inquiry.quoted_price IS '平台报价（元/件，可空；接受报价时落订单 price）';
COMMENT ON COLUMN fe_partner_portal_inquiry.quoted_at IS '报价日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_inquiry.quote_valid_to IS '报价有效期 yyyy-MM-dd（过期不可接受）';
COMMENT ON COLUMN fe_partner_portal_inquiry.quote_note IS '报价说明';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_portal_inquiry_no ON fe_partner_portal_inquiry (inq_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_inquiry_partner ON fe_partner_portal_inquiry (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_inquiry_status ON fe_partner_portal_inquiry (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_inquiry_sku ON fe_partner_portal_inquiry (del_flag, sku);


-- ----------------------------------------------------------------------------
-- 二、伙伴订单 fe_partner_portal_order（portal.ts PortalOrder）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_portal_order (
    id              bigint        NOT NULL,
    order_no        varchar(64)   NOT NULL,
    partner_id      bigint        NOT NULL,
    sku             varchar(32)   NOT NULL,
    product         varchar(200)  NOT NULL,
    qty             integer       NOT NULL DEFAULT 0,
    price           numeric(18,2) NOT NULL DEFAULT 0,
    status          varchar(16)   NOT NULL DEFAULT 'draft',
    created_at      date          NOT NULL,
    submitted_at    date,
    confirmed_at    date,
    shipped_at      date,
    received_at     date,
    cancelled_at    date,
    cancel_reason   varchar(500),
    tracking_no     varchar(64),
    inquiry_id      bigint,
    note            varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_portal_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_portal_order IS '伙伴订单（05 卷 §5.6 专项族 portal，portal.ts PortalOrder；伙伴自助，按 partnerId 身份裁剪）';
COMMENT ON COLUMN fe_partner_portal_order.order_no IS '订单号 PO-{年}-{雪花 id}';
COMMENT ON COLUMN fe_partner_portal_order.partner_id IS '伙伴主档 id（门户身份裁剪；准入须 qualified）';
COMMENT ON COLUMN fe_partner_portal_order.sku IS '目录 SKU（须价盘 status=active）';
COMMENT ON COLUMN fe_partner_portal_order.product IS '产品名称（冗余自价盘）';
COMMENT ON COLUMN fe_partner_portal_order.qty IS '下单数量（须 > 0）';
COMMENT ON COLUMN fe_partner_portal_order.price IS '成交单价（元/件；草稿取门户提货价 portalPriceOf，接受报价取 quotedPrice；非万元）';
COMMENT ON COLUMN fe_partner_portal_order.status IS 'portal_order_status：draft 草稿 / submitted 待确认 / confirmed 已确认 / shipped 已发货 / received 已收货 / cancelled 已取消';
COMMENT ON COLUMN fe_partner_portal_order.created_at IS '创建日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_order.submitted_at IS '提交日期 yyyy-MM-dd（确认超时判定起点，超 7 天未确认即超时）';
COMMENT ON COLUMN fe_partner_portal_order.confirmed_at IS '平台确认日期 yyyy-MM-dd（平台渠道/履约侧落，门户不做）';
COMMENT ON COLUMN fe_partner_portal_order.shipped_at IS '发货日期 yyyy-MM-dd（平台履约侧落，门户不做）';
COMMENT ON COLUMN fe_partner_portal_order.received_at IS '确认收货日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_order.cancelled_at IS '取消日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_portal_order.cancel_reason IS '取消原因（撤单必填，可追溯）';
COMMENT ON COLUMN fe_partner_portal_order.tracking_no IS '物流单号（平台发货侧落）';
COMMENT ON COLUMN fe_partner_portal_order.inquiry_id IS '来源询价 id（接受报价生成订单时回填，可空）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_partner_portal_order_no ON fe_partner_portal_order (order_no) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_order_partner ON fe_partner_portal_order (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_order_status ON fe_partner_portal_order (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_portal_order_inquiry ON fe_partner_portal_order (del_flag, inquiry_id);