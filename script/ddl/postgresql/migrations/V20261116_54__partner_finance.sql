-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E7 · 财务健康 finance（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.10（P2 X4）；附录 A.100.23（PartnerFinance）；demo finance.ts FINANCE_ROWS
-- 表：fe_partner_finance（伙伴财务快照，partner_id 主键——附录 A.100.23 无 id、无 version、无 partnerName）
-- 裁决：
--   1) 只存原始财务字段；debtRatio/profitMargin/level/score/issues/advice 全部由 PartnerFinanceCalc 派生（service 内存计算），
--      不另存派生列，避免两份口径打架（demo 约束：资产负债率由总负债/总资产派生）。
--   2) 金额单位万元 numeric(18,2)；比率输出 0–1；report_date 日期粒度 date。
--   3) audit_opinion 中文枚举：无保留意见/带强调事项段/保留意见/无法表示意见/否定意见。
--   4) 仅 finance/list 端点（投影只读，无增删改）；list 按 level 权重 risk→warn→healthy、同级负债率降序内存排序+分页。
--   5) 种子 24 条 p001–p024 → partner_id 9001–9024（迁移 49 演示伙伴主档），含阈值边界样本（负债率 0.70/0.85、现金流 0/负）。
-- 幂等：ON CONFLICT (partner_id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_finance (
    partner_id          bigint        NOT NULL,
    period              varchar(20)   NOT NULL,
    total_assets        numeric(18,2) NOT NULL,
    total_liabilities   numeric(18,2) NOT NULL,
    operating_cash_flow numeric(18,2) NOT NULL,
    revenue             numeric(18,2) NOT NULL,
    net_profit          numeric(18,2) NOT NULL,
    audit_opinion       varchar(40)   NOT NULL,
    auditor             varchar(100)  NOT NULL,
    report_date         date          NOT NULL,
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_fe_partner_finance PRIMARY KEY (partner_id)
);

CREATE INDEX IF NOT EXISTS idx_partner_finance_period ON fe_partner_finance (del_flag, period);

COMMENT ON TABLE  fe_partner_finance IS '伙伴财务快照（05 卷 §5.10 finance，X4 财务健康）';
COMMENT ON COLUMN fe_partner_finance.partner_id IS '伙伴 id（主键，字符串出参）';
COMMENT ON COLUMN fe_partner_finance.period IS '报告期（如 2026-Q2）';
COMMENT ON COLUMN fe_partner_finance.total_assets IS '总资产（万元）';
COMMENT ON COLUMN fe_partner_finance.total_liabilities IS '总负债（万元）';
COMMENT ON COLUMN fe_partner_finance.operating_cash_flow IS '经营活动现金流净额（万元）';
COMMENT ON COLUMN fe_partner_finance.revenue IS '营业收入（万元）';
COMMENT ON COLUMN fe_partner_finance.net_profit IS '净利润（万元）';
COMMENT ON COLUMN fe_partner_finance.audit_opinion IS '审计意见（中文枚举）';
COMMENT ON COLUMN fe_partner_finance.auditor IS '审计机构';
COMMENT ON COLUMN fe_partner_finance.report_date IS '报告出具日 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_finance.remark IS '备注';
COMMENT ON COLUMN fe_partner_finance.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_finance.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_finance.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_finance.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_finance.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_finance.update_time IS '更新时间';

-- 财务快照种子（24 条，逐字搬 demo finance.ts FINANCE_ROWS；元组序 [partnerId,总资产,总负债,经营现金流,营收,净利润,审计意见,审计机构,报告期,报告日]）
INSERT INTO fe_partner_finance
    (partner_id, period, total_assets, total_liabilities, operating_cash_flow, revenue, net_profit, audit_opinion, auditor, report_date,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9001, '2026-Q2', 42000, 16800, 5200, 38000, 3600, '无保留意见', '致衡会计师事务所', '2026-08-20', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9002, '2026-Q2', 26000, 10400, 2800, 22000, 1900, '无保留意见', '中汇会计师事务所', '2026-08-22', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9003, '2026-Q2', 18000, 10800, 900, 15000, 800, '无保留意见', '中汇会计师事务所', '2026-08-25', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9004, '2026-Q2', 12000, 8400, 600, 9800, 420, '带强调事项段', '立信会计师事务所', '2026-08-28', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9005, '2026-Q2', 9000, 2700, 1500, 7600, 1100, '无保留意见', '致衡会计师事务所', '2026-09-01', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9006, '2026-Q2', 34000, 23800, 1200, 29000, 1500, '保留意见', '国富天健会计师事务所', '2026-09-03', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9007, '2026-Q2', 7000, 4550, 800, 6000, 500, '无保留意见', '立信会计师事务所', '2026-09-05', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9008, '2026-Q2', 15000, 6000, 2100, 13000, 1200, '无保留意见', '致衡会计师事务所', '2026-09-06', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9009, '2026-Q2', 5200, 3900, 120, 4800, 180, '保留意见', '国富天健会计师事务所', '2026-09-08', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9010, '2026-Q1', 9800, 8820, -620, 8600, -430, '保留意见', '国富天健会计师事务所', '2026-05-30', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9011, '2026-Q2', 21000, 8400, 3100, 18000, 2400, '无保留意见', '中汇会计师事务所', '2026-08-21', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9012, '2026-Q2', 46000, 32200, 2600, 39000, 2100, '无保留意见', '致衡会计师事务所', '2026-08-23', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9013, '2026-Q2', 16000, 8800, 1400, 14000, 900, '无保留意见', '立信会计师事务所', '2026-08-26', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9014, '2026-Q2', 11000, 3300, 1700, 9500, 1300, '无保留意见', '致衡会计师事务所', '2026-08-29', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9015, '2026-Q2', 19000, 7600, 1900, 16000, 1600, '无保留意见', '中汇会计师事务所', '2026-09-02', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9016, '2026-Q2', 8000, 4800, 700, 7200, 400, '带强调事项段', '立信会计师事务所', '2026-09-04', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9017, '2026-Q2', 13000, 3900, 1600, 11000, 1400, '无保留意见', '致衡会计师事务所', '2026-09-07', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9018, '2026-Q2', 24000, 16800, 1500, 21000, 1200, '保留意见', '国富天健会计师事务所', '2026-09-09', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9019, '2026-Q1', 6800, 5780, -180, 5900, -260, '无法表示意见', '国富天健会计师事务所', '2026-06-12', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9020, '2026-Q2', 14000, 4900, 1800, 12500, 1500, '无保留意见', '中汇会计师事务所', '2026-09-10', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9021, '2025-Q4', 4200, 3780, -900, 3000, -1500, '否定意见', '国富天健会计师事务所', '2026-03-28', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9022, '2026-Q2', 10500, 6300, 1100, 9200, 800, '无保留意见', '立信会计师事务所', '2026-09-11', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9023, '2026-Q1', 6000, 4800, 150, 3800, -120, '保留意见', '国富天健会计师事务所', '2026-05-28', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9024, '2026-Q2', 7500, 3000, 900, 6800, 620, '无保留意见', '致衡会计师事务所', '2026-09-12', '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (partner_id) DO NOTHING;
