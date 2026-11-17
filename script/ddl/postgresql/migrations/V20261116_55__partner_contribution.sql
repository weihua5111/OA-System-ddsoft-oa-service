-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E7 · 360 分析贡献 contribution（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.10（P2 360 分析）；附录 A.100.24（PartnerAnalytics）；demo analytics.ts CONTRIB_ROWS
-- 表：fe_partner_contribution（伙伴采购贡献快照，partner_id 主键——附录 A.100.24 无 id、无 version）
-- 裁决：
--   1) 只存原始贡献字段（amount/grossProfit/lastOrderDays/orders）；recency/frequency/monetary/segment/contributionShare/
--      grossMargin/strength/strengthLevel/risk/riskItems/performanceScore/financeLevel/concentrationRisk 全部由
--      PartnerAnalyticsCalc 派生（service 内存计算，跨域取主档/记分卡/互动/财务/复审），不另存派生列。
--   2) 金额单位万元 numeric(18,2)；gross_profit 可负（p021=-48）；last_order_days/orders 整数。
--   3) 仅 analytics/list、analytics/concentration、analytics/peer/{partnerId} 三个投影只读端点（无增删改）；
--      list 按 contribution 降序内存排序+分页。relationshipTimeline/analyticsMetrics 无契约端点，不建表不实现。
--   4) 种子 24 条 p001–p024 → partner_id 9001–9024（迁移 49 演示伙伴主档）。
-- 幂等：ON CONFLICT (partner_id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_contribution (
    partner_id      bigint        NOT NULL,
    amount          numeric(18,2) NOT NULL,
    gross_profit    numeric(18,2) NOT NULL,
    last_order_days integer       NOT NULL,
    orders          integer       NOT NULL,
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_contribution PRIMARY KEY (partner_id)
);

CREATE INDEX IF NOT EXISTS idx_partner_contribution_amount ON fe_partner_contribution (del_flag, amount);

COMMENT ON TABLE  fe_partner_contribution IS '伙伴采购贡献快照（05 卷 §5.10 analytics，360 分析独立贡献口径）';
COMMENT ON COLUMN fe_partner_contribution.partner_id IS '伙伴 id（主键，字符串出参）';
COMMENT ON COLUMN fe_partner_contribution.amount IS '累计贡献额/采购额（万元）';
COMMENT ON COLUMN fe_partner_contribution.gross_profit IS '毛利额（万元，可负）';
COMMENT ON COLUMN fe_partner_contribution.last_order_days IS '最近一次采购距今天数';
COMMENT ON COLUMN fe_partner_contribution.orders IS '累计采购频次';
COMMENT ON COLUMN fe_partner_contribution.remark IS '备注';
COMMENT ON COLUMN fe_partner_contribution.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_contribution.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_contribution.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_contribution.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_contribution.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_contribution.update_time IS '更新时间';

-- 采购贡献种子（24 条，逐字搬 demo analytics.ts CONTRIB_ROWS；元组序 [partnerId,采购额,毛利额,最近采购距今天数,采购频次]）
INSERT INTO fe_partner_contribution
    (partner_id, amount, gross_profit, last_order_days, orders,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9001, 4860, 1264, 3, 42, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9002, 3980, 875, 5, 38, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9003, 2140, 428, 12, 24, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9004, 1560, 405, 26, 18, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9005, 1320, 528, 8, 16, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9006, 2880, 462, 19, 29, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9007, 3240, 1053, 4, 33, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9008, 1980, 356, 31, 21, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9009, 1420, 227, 44, 15, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9010, 1760, 211, 22, 19, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9011, 2640, 739, 6, 27, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9012, 3420, 616, 9, 31, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9013, 1880, 301, 27, 20, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9014, 2310, 739, 11, 26, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9015, 2050, 512, 14, 23, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9016, 1690, 372, 18, 20, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9017, 1240, 496, 7, 14, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9018, 1180, 189, 39, 13, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9019, 860, 86, 52, 10, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9020, 2160, 691, 10, 25, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9021, 320, -48, 96, 4, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9022, 1480, 415, 16, 17, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9023, 640, 38, 68, 8, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9024, 1940, 543, 13, 22, '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (partner_id) DO NOTHING;