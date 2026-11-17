-- ============================================================================
-- V20261116_30 伙伴关系管理 · 04 卷激励返利与配额域：14 新表（纯 DDL，无业务种子）
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   04 卷 §4.1（通用桥接资源表名建议）§4.2（统一激励台账专项族）§4.3（价格保护）
--   §4.4（POS 导入）§4.5（营销活动与报备）§4.6（提货配额 X2）
--   + 附录 A.49~A.57 / A.100.7 / A.100.22。
-- 真源：oa-web src/views/partner/demo/incentive.ts / quota.ts / business.ts（桥接简化形状）。
-- 口径与 V20261116_28 完全一致（text JSON / varchar 审计 / 部分唯一索引）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 14 新表：
--   通用桥接（rebatePolicy / incentivePolicy 为 company 档，其余独立 owner 档）：
--     fe_partner_rebate_policy        返利政策（business.ts RebatePolicy 简化形状；
--                                     与 03 卷 fe_partner_price_rebate_policy 是两套形状，不复用）
--     fe_partner_rebate_settlement    返利结算单（business.ts RebateSettlement）
--     fe_partner_mdf_apply            MDF 市场基金申请（business.ts Mdf）
--     fe_partner_incentive_policy     统一激励政策（A.49，company 档）
--     fe_partner_incentive_txn        统一激励交易台账（A.50，返利/MDF/SPIF/价保共用同一批交易）
--     fe_partner_incentive_accrual    统一计提台账（A.51，一次计算产出伙伴总成本单一口径）
--     fe_partner_price_protection     价格保护申请（A.52，附加 opinion 列承接 settle 动作入参）
--     fe_partner_stock_snapshot       渠道库存快照（A.53）
--     fe_partner_pos_import           POS 动销导入批次（A.54）
--     fe_partner_marketing_campaign   联合营销活动（A.55）
--     fe_partner_off_portal_deal      免登录报备（A.56，归因按不可变机会号分桶）
--   提货配额 X2 专项族（company 档，渠道内部作业数据）：
--     fe_partner_quota                提货配额（A.58，伙伴+区域+产品线+期间四维）
--     fe_partner_quota_usage          配额占用/释放流水（A.100.22，usedAmount 只由流水回写）
--     fe_partner_quota_change_log     配额变更留痕（§4.6.6 调整上限 / §4.6.7 冻结原因，只追加）
--
-- 关键裁决（详见 04 卷实现状态节）：
--   * 字段以附录 A 为准：IncentivePolicy 用 demo 形状（type 五值含 ship_debit、
--     partnerScope 分层码、baseType sell_in/sell_out、calcType 四值、threshold/rate/
--     tierBonusRate/bonusTierScope），分卷正文的 tiers/validFrom/validTo/scope 描述为漂移。
--   * 计提基准默认 sell_out（＝契约 sell-through 动销），create 缺省落 sell_out。
--   * incentive_type 字典收五值（含 ship_debit）：附录 A 真源五值，分卷正文四值为漂移。
--   * rebateSettlement.rate 存 0–1（契约比率铁律；demo 百分比值由前端适配层换算）。
--   * priceProtection.opinion 是 settle 动作入参（契约 §4.3），附录列表形状无此字段，
--     作为附加列承接（先例：03 卷授权 list 附加 partnerName 输出）。
--   * quota 双闸的授信额度实时取 fe_partner_authorization 全部 active 行 creditLimit 之和
--     （不读 fe_partner_credit 台账快照）；credit=0 不拦（§4.6.2 前端口径）。
--   * quotaNo 与四维组（partner_id+region+line+period）设部分唯一索引（未删除行），
--     服务层查重文案先行，DB 约束兜底。
--   * quota_usage 占用幂等：部分唯一索引 (quota_id, order_no) WHERE type='occupy'（§4.6.9）。
--   * 业务 updatedBy/updatedAt（Quota 对外字段）与审计 update_by/update_time 分列承接：
--     biz_updated_by / biz_updated_at（yyyy-MM-dd 文本）。
--   * desc / value 避 SQL 关键字 ⇒ policy_desc / stock_value 列，Converter 显式映射。
--   * 无业务种子：激励政策/交易/配额等运行期数据经 CRUD 端点创建或运维导入
--     （与 01~03 卷主档无种子口径一致；fe_partner 主档全库无种子）。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、返利政策 fe_partner_rebate_policy（company 档，business.ts 简化形状）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_rebate_policy (
    id                bigint        NOT NULL,
    name              varchar(128)  NOT NULL,
    type              varchar(32)   NOT NULL,
    tiers             varchar(500)  NOT NULL,
    period            varchar(32)   NOT NULL,
    status            varchar(16)   NOT NULL DEFAULT 'draft',
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_rebate_policy PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_rebate_policy IS '返利政策（04 卷 §4.1，business.ts RebatePolicy；company 档，与价盘族政策表两套形状）';
COMMENT ON COLUMN fe_partner_rebate_policy.type IS '政策类型自由文本（按额阶梯 / 达成率 / 单品）';
COMMENT ON COLUMN fe_partner_rebate_policy.tiers IS '档位描述文本（如「≥500万返2% / ≥1000万返3%」）';
COMMENT ON COLUMN fe_partner_rebate_policy.period IS '结算周期自由文本（季度 / 年度 / 月度）';
COMMENT ON COLUMN fe_partner_rebate_policy.status IS 'active 生效 / draft 草稿';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rebate_policy_status ON fe_partner_rebate_policy (del_flag, status);


-- ----------------------------------------------------------------------------
-- 二、返利结算单 fe_partner_rebate_settlement（owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_rebate_settlement (
    id                bigint        NOT NULL,
    dealer            varchar(128)  NOT NULL,
    policy            varchar(128)  NOT NULL,
    period            varchar(32)   NOT NULL,
    base              numeric(18,2) NOT NULL DEFAULT 0,
    rate              numeric(10,4) NOT NULL DEFAULT 0,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'calc',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_rebate_settlement PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_rebate_settlement IS '返利结算单（04 卷 §4.1，business.ts RebateSettlement；owner 档）';
COMMENT ON COLUMN fe_partner_rebate_settlement.base IS '计提基数（万元）';
COMMENT ON COLUMN fe_partner_rebate_settlement.rate IS '返利比率 0–1（契约铁律；demo 百分比值由前端适配层换算）';
COMMENT ON COLUMN fe_partner_rebate_settlement.amount IS '返利金额（万元）';
COMMENT ON COLUMN fe_partner_rebate_settlement.status IS 'calc 待确认 / confirmed 已确认 / paid 已付款';
CREATE INDEX IF NOT EXISTS idx_fe_partner_rebate_settlement_owner ON fe_partner_rebate_settlement (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_rebate_settlement_dept ON fe_partner_rebate_settlement (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 三、MDF 市场基金申请 fe_partner_mdf_apply（owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_mdf_apply (
    id                bigint        NOT NULL,
    dealer            varchar(128)  NOT NULL,
    activity          varchar(256)  NOT NULL,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'apply',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_mdf_apply PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_mdf_apply IS 'MDF 市场基金申请（04 卷 §4.1，business.ts Mdf；owner 档）';
COMMENT ON COLUMN fe_partner_mdf_apply.amount IS '申请金额（万元）';
COMMENT ON COLUMN fe_partner_mdf_apply.status IS 'apply 申请中 / approved 已批准 / executed 已执行 / reimbursed 已核销';
CREATE INDEX IF NOT EXISTS idx_fe_partner_mdf_apply_owner ON fe_partner_mdf_apply (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_mdf_apply_dept ON fe_partner_mdf_apply (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 四、统一激励政策 fe_partner_incentive_policy（company 档，A.49）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_incentive_policy (
    id                bigint        NOT NULL,
    type              varchar(32)   NOT NULL,
    name              varchar(128)  NOT NULL,
    partner_scope     varchar(256)  NOT NULL DEFAULT 'all',
    base_type         varchar(16)   NOT NULL DEFAULT 'sell_out',
    calc_type         varchar(16)   NOT NULL,
    threshold         numeric(18,4) NOT NULL DEFAULT 0,
    rate              numeric(10,4) NOT NULL DEFAULT 0,
    tier_bonus_rate   numeric(10,4) NOT NULL DEFAULT 0,
    bonus_tier_scope  varchar(256)  NOT NULL DEFAULT '',
    period            varchar(32)   NOT NULL,
    status            varchar(16)   NOT NULL DEFAULT 'draft',
    budget            numeric(18,2) NOT NULL DEFAULT 0,
    policy_desc       varchar(1000) NOT NULL DEFAULT '',
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_incentive_policy PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_incentive_policy IS '统一激励政策（04 卷 §4.2，A.49 IncentivePolicy；company 档；返利/MDF/SPIF/价保共用）';
COMMENT ON COLUMN fe_partner_incentive_policy.type IS 'rebate / mdf / spif / ship_debit / price_protection（附录真源五值）';
COMMENT ON COLUMN fe_partner_incentive_policy.partner_scope IS '适用伙伴范围：all 或分层码逗号分隔（如 T1,T2），分层数据读治理域 fe_partner_tier';
COMMENT ON COLUMN fe_partner_incentive_policy.base_type IS '计提基准：sell_in 按进货 / sell_out 按动销（＝契约 sell-through，缺省）';
COMMENT ON COLUMN fe_partner_incentive_policy.calc_type IS 'amount 按金额 / qty 按数量 / tier 按阶梯 / achievement 按达成率';
COMMENT ON COLUMN fe_partner_incentive_policy.threshold IS '门槛值：金额（万元）或数量';
COMMENT ON COLUMN fe_partner_incentive_policy.rate IS '计提比例 0–1（qty 口径为 万/件）';
COMMENT ON COLUMN fe_partner_incentive_policy.tier_bonus_rate IS '阶梯分层加成比例 0–1，按全基数计提；0 无加成';
COMMENT ON COLUMN fe_partner_incentive_policy.bonus_tier_scope IS '加成适用分层码逗号分隔，空＝全员不加成';
COMMENT ON COLUMN fe_partner_incentive_policy.period IS '计提周期（2026-Q3 / 2026-08 等）';
COMMENT ON COLUMN fe_partner_incentive_policy.status IS 'draft / active / paused / expired（仅 active 可执行计提）';
COMMENT ON COLUMN fe_partner_incentive_policy.budget IS '预算（万元）';
COMMENT ON COLUMN fe_partner_incentive_policy.policy_desc IS '政策说明（实体 desc，避 SQL 关键字 DESC）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_policy_status ON fe_partner_incentive_policy (del_flag, status);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_policy_period ON fe_partner_incentive_policy (del_flag, period);


-- ----------------------------------------------------------------------------
-- 五、统一激励交易台账 fe_partner_incentive_txn（owner 档，A.50）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_incentive_txn (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    txn_type          varchar(16)   NOT NULL,
    period            varchar(32)   NOT NULL,
    product           varchar(128)  NOT NULL,
    qty               integer       NOT NULL DEFAULT 0,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    source_doc        varchar(64)   NOT NULL,
    txn_date          date          NOT NULL,
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_incentive_txn PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_incentive_txn IS '统一激励交易台账（04 卷 §4.2，A.50 IncentiveTxn；全部激励项目共用同一批交易，禁止各项目自带交易口径）';
COMMENT ON COLUMN fe_partner_incentive_txn.txn_type IS 'sell_in 进货 / sell_out 动销 / invoice 开票';
COMMENT ON COLUMN fe_partner_incentive_txn.amount IS '交易金额（万元）';
COMMENT ON COLUMN fe_partner_incentive_txn.source_doc IS '来源单号（PO- / POS- 前缀）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_txn_partner ON fe_partner_incentive_txn (del_flag, partner_id, period);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_txn_owner ON fe_partner_incentive_txn (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_txn_dept ON fe_partner_incentive_txn (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 六、统一计提台账 fe_partner_incentive_accrual（owner 档，A.51）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_incentive_accrual (
    id                bigint        NOT NULL,
    policy_id         bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    period            varchar(32)   NOT NULL,
    base_amount       numeric(18,4) NOT NULL DEFAULT 0,
    accrual_amount    numeric(18,4) NOT NULL DEFAULT 0,
    payout_status     varchar(16)   NOT NULL DEFAULT 'accrued',
    payout_type       varchar(16)   NOT NULL DEFAULT 'deduct',
    calc_time         varchar(10)   NOT NULL,
    hit_note          varchar(1000) NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_incentive_accrual PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_incentive_accrual IS '统一计提台账（04 卷 §4.2，A.51 IncentiveAccrual；同政策同期间重新计提覆盖旧记录）';
COMMENT ON COLUMN fe_partner_incentive_accrual.base_amount IS '计提基数（万元；qty 口径为数量）';
COMMENT ON COLUMN fe_partner_incentive_accrual.accrual_amount IS '计提金额（万元）';
COMMENT ON COLUMN fe_partner_incentive_accrual.payout_status IS 'accrued 已计提 / confirmed 伙伴已确认 / paid 已付款 / deducted 已抵扣';
COMMENT ON COLUMN fe_partner_incentive_accrual.payout_type IS 'deduct 抵扣 / cash 付现（mdf 缺省 cash，其余缺省 deduct）';
COMMENT ON COLUMN fe_partner_incentive_accrual.calc_time IS '计提日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_incentive_accrual.hit_note IS '命中说明（可解释：哪笔交易命中哪条政策）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_accrual_policy ON fe_partner_incentive_accrual (del_flag, policy_id, period);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_accrual_partner ON fe_partner_incentive_accrual (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_accrual_owner ON fe_partner_incentive_accrual (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_incentive_accrual_dept ON fe_partner_incentive_accrual (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 七、价格保护申请 fe_partner_price_protection（owner 档，A.52 + opinion 附加列）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_protection (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    period            varchar(32)   NOT NULL,
    sku               varchar(64)   NOT NULL,
    product           varchar(128)  NOT NULL,
    orig_price        numeric(18,6) NOT NULL DEFAULT 0,
    new_price         numeric(18,6) NOT NULL DEFAULT 0,
    stock_qty         integer       NOT NULL DEFAULT 0,
    diff_amount       numeric(18,4) NOT NULL DEFAULT 0,
    protect_from      date          NOT NULL,
    protect_to        date          NOT NULL,
    stock_scope       varchar(16)   NOT NULL,
    reason            varchar(500)  NOT NULL DEFAULT '',
    status            varchar(16)   NOT NULL DEFAULT 'submitted',
    settle_type       varchar(16)   NOT NULL DEFAULT 'deduct',
    applicant         varchar(64)   NOT NULL,
    apply_time        varchar(10)   NOT NULL,
    opinion           varchar(500),
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_price_protection PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_protection IS '价格保护申请（04 卷 §4.3，A.52 PriceProtection；保护期+适用库存范围显式建模 M5.13）';
COMMENT ON COLUMN fe_partner_price_protection.orig_price IS '原价（元/件）';
COMMENT ON COLUMN fe_partner_price_protection.new_price IS '新价（元/件）';
COMMENT ON COLUMN fe_partner_price_protection.stock_qty IS '适用库存数量（必须 > 0）';
COMMENT ON COLUMN fe_partner_price_protection.diff_amount IS '差额金额（万元）';
COMMENT ON COLUMN fe_partner_price_protection.stock_scope IS '适用库存范围：batch 批次 / sku 单品 / channel 渠道';
COMMENT ON COLUMN fe_partner_price_protection.reason IS '申请原因（价格补偿必须有书面理由，便于审计追溯）';
COMMENT ON COLUMN fe_partner_price_protection.status IS 'draft / submitted 待审批 / approved 已批准 / settled 已兑付 / rejected 已驳回';
COMMENT ON COLUMN fe_partner_price_protection.settle_type IS 'deduct 抵扣 / cash 付现';
COMMENT ON COLUMN fe_partner_price_protection.apply_time IS '申请日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_price_protection.opinion IS '审批/结算意见（§4.3 settle 动作入参，附加列；列表形状以附录 A 为准）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_price_protection_partner ON fe_partner_price_protection (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_price_protection_owner ON fe_partner_price_protection (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_price_protection_dept ON fe_partner_price_protection (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 八、渠道库存快照 fe_partner_stock_snapshot（owner 档，A.53）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_stock_snapshot (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    period            varchar(32)   NOT NULL,
    sku               varchar(64)   NOT NULL,
    product           varchar(128)  NOT NULL,
    qty               integer       NOT NULL DEFAULT 0,
    aged_days         integer       NOT NULL DEFAULT 0,
    stock_value       numeric(18,2) NOT NULL DEFAULT 0,
    channel_level     varchar(32)   NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_stock_snapshot PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_stock_snapshot IS '渠道库存快照（04 卷 §4.1，A.53 StockSnapshot；owner 档）';
COMMENT ON COLUMN fe_partner_stock_snapshot.aged_days IS '库龄（天）';
COMMENT ON COLUMN fe_partner_stock_snapshot.stock_value IS '库存金额（万元；实体 value，避 SQL 关键字）';
COMMENT ON COLUMN fe_partner_stock_snapshot.channel_level IS '渠道层级（总代 / 一级经销商 / 二级经销商）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_stock_snapshot_partner ON fe_partner_stock_snapshot (del_flag, partner_id, period);
CREATE INDEX IF NOT EXISTS idx_fe_partner_stock_snapshot_owner ON fe_partner_stock_snapshot (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_stock_snapshot_dept ON fe_partner_stock_snapshot (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 九、POS 动销导入批次 fe_partner_pos_import（owner 档，A.54）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_pos_import (
    id                bigint        NOT NULL,
    partner_id        bigint        NOT NULL,
    period            varchar(32)   NOT NULL,
    file_name         varchar(256)  NOT NULL,
    total_rows        integer       NOT NULL DEFAULT 0,
    success_rows      integer       NOT NULL DEFAULT 0,
    error_rows        integer       NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'pending',
    import_time       varchar(10)   NOT NULL DEFAULT '',
    parse_note        varchar(500)  NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_pos_import PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_pos_import IS 'POS 动销导入批次（04 卷 §4.4，A.54 PosImport；仅支持 CSV，逐行错误回执）';
COMMENT ON COLUMN fe_partner_pos_import.status IS 'pending 待上传 / parsed 已解析 / failed 格式不支持';
COMMENT ON COLUMN fe_partner_pos_import.import_time IS '解析日期 yyyy-MM-dd（未解析为空串）';
COMMENT ON COLUMN fe_partner_pos_import.parse_note IS '解析说明（列映射与错误摘要）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_pos_import_partner ON fe_partner_pos_import (del_flag, partner_id, period);
CREATE INDEX IF NOT EXISTS idx_fe_partner_pos_import_owner ON fe_partner_pos_import (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_pos_import_dept ON fe_partner_pos_import (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 十、联合营销活动 fe_partner_marketing_campaign（owner 档，A.55）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_marketing_campaign (
    id                bigint        NOT NULL,
    name              varchar(128)  NOT NULL,
    partner_id        bigint        NOT NULL,
    type              varchar(16)   NOT NULL,
    budget            numeric(18,2) NOT NULL DEFAULT 0,
    used_amount       numeric(18,2) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'draft',
    start_date        date          NOT NULL,
    end_date          date          NOT NULL,
    leads             integer       NOT NULL DEFAULT 0,
    conversion        numeric(10,4) NOT NULL DEFAULT 0,
    owner             varchar(64)   NOT NULL DEFAULT '',
    owner_id          bigint,
    owner_name        varchar(64),
    dept_id           bigint,
    dept_name         varchar(64),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_marketing_campaign PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_marketing_campaign IS '联合营销活动（04 卷 §4.5，A.55 MarketingCampaign；TCMA / MDF 合作）';
COMMENT ON COLUMN fe_partner_marketing_campaign.type IS 'tcma 联合营销 / mdf_coop MDF 合作';
COMMENT ON COLUMN fe_partner_marketing_campaign.used_amount IS '已使用金额（万元，后端算，create 不收前端值，缺省 0）';
COMMENT ON COLUMN fe_partner_marketing_campaign.status IS 'draft / running / settled 已核销 / closed';
COMMENT ON COLUMN fe_partner_marketing_campaign.leads IS '线索数（后端算，create 缺省 0）';
COMMENT ON COLUMN fe_partner_marketing_campaign.conversion IS '转化率 0–1（后端算，create 缺省 0）';
COMMENT ON COLUMN fe_partner_marketing_campaign.owner IS '活动负责人（业务字段，与归属 owner_id 区分）';
CREATE INDEX IF NOT EXISTS idx_fe_partner_marketing_campaign_partner ON fe_partner_marketing_campaign (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_marketing_campaign_owner ON fe_partner_marketing_campaign (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_marketing_campaign_dept ON fe_partner_marketing_campaign (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 十一、免登录报备 fe_partner_off_portal_deal（owner 档，A.56）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_off_portal_deal (
    id                  bigint        NOT NULL,
    partner_name        varchar(128)  NOT NULL,
    partner_id          bigint        NOT NULL,
    contact             varchar(64)   NOT NULL DEFAULT '',
    customer            varchar(128)  NOT NULL,
    opportunity_id      varchar(64)   NOT NULL,
    amount              numeric(18,2) NOT NULL DEFAULT 0,
    source              varchar(16)   NOT NULL,
    submitted_at        varchar(10)   NOT NULL,
    status              varchar(16)   NOT NULL DEFAULT 'submitted',
    attribution_type    varchar(16)   NOT NULL DEFAULT 'sourced',
    attribution_percent numeric(10,2) NOT NULL DEFAULT 0,
    token               varchar(64)   NOT NULL DEFAULT '',
    owner_id            bigint,
    owner_name          varchar(64),
    dept_id             bigint,
    dept_name           varchar(64),
    remark              varchar(500),
    del_flag            char(1)       NOT NULL DEFAULT '0',
    tenant_id           varchar(20)   NOT NULL DEFAULT '000000',
    version             integer       NOT NULL DEFAULT 0,
    create_by           varchar(64),
    create_time         timestamp,
    update_by           varchar(64),
    update_time         timestamp,
    CONSTRAINT pk_fe_partner_off_portal_deal PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_off_portal_deal IS '免登录报备（04 卷 §4.5，A.56 OffPortalDeal；归因按不可变机会号分桶，客户改名不重置额度）';
COMMENT ON COLUMN fe_partner_off_portal_deal.customer IS '客户名称（仅展示，不参与归因额度分桶）';
COMMENT ON COLUMN fe_partner_off_portal_deal.opportunity_id IS '不可变机会号（CRM 商机号，归因额度按此分桶）';
COMMENT ON COLUMN fe_partner_off_portal_deal.source IS 'email / link / im';
COMMENT ON COLUMN fe_partner_off_portal_deal.submitted_at IS '报备日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_off_portal_deal.status IS 'submitted 待受理 / accepted 已受理（保护期）/ rejected 已驳回（释放归因额度）';
COMMENT ON COLUMN fe_partner_off_portal_deal.attribution_type IS 'sourced 伙伴带来 / influenced 伙伴协助';
COMMENT ON COLUMN fe_partner_off_portal_deal.attribution_percent IS '归因比例 0–100（同机会合计不得超 100）';
COMMENT ON COLUMN fe_partner_off_portal_deal.token IS '免登录访问令牌';
CREATE INDEX IF NOT EXISTS idx_fe_partner_off_portal_deal_opp ON fe_partner_off_portal_deal (del_flag, opportunity_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_off_portal_deal_partner ON fe_partner_off_portal_deal (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_off_portal_deal_owner ON fe_partner_off_portal_deal (del_flag, owner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_off_portal_deal_dept ON fe_partner_off_portal_deal (del_flag, dept_id);


-- ----------------------------------------------------------------------------
-- 十二、提货配额 fe_partner_quota（X2 专项族，company 档，A.58）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_quota (
    id                bigint        NOT NULL,
    quota_no          varchar(32)   NOT NULL,
    partner_id        bigint        NOT NULL,
    region            varchar(64)   NOT NULL,
    line              varchar(64)   NOT NULL,
    period            varchar(7)    NOT NULL,
    limit_amount      numeric(18,2) NOT NULL DEFAULT 0,
    used_amount       numeric(18,2) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'active',
    remark            varchar(500),
    biz_updated_by    varchar(64),
    biz_updated_at    varchar(10),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_quota PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_quota IS '提货配额（04 卷 §4.6 X2，A.58 Quota；伙伴+区域+产品线+期间四维，防压货窜货源头治理）';
COMMENT ON COLUMN fe_partner_quota.quota_no IS '配额编号（未删除行唯一，QUA-{年}-{流水}）';
COMMENT ON COLUMN fe_partner_quota.region IS '提货区域（与授权区域同词汇，跨域一致）';
COMMENT ON COLUMN fe_partner_quota.line IS '提货产品线（与价盘品类同词汇）';
COMMENT ON COLUMN fe_partner_quota.period IS '提货期间 yyyy-MM';
COMMENT ON COLUMN fe_partner_quota.limit_amount IS '配额上限（万元）';
COMMENT ON COLUMN fe_partner_quota.used_amount IS '已占用（万元），只由占用/释放流水回写，不直接改';
COMMENT ON COLUMN fe_partner_quota.status IS 'active 生效 / frozen 冻结 / expired 过期 / closed 结束';
COMMENT ON COLUMN fe_partner_quota.biz_updated_by IS '业务更新人（对外 updatedBy，与审计 update_by 分列）';
COMMENT ON COLUMN fe_partner_quota.biz_updated_at IS '业务更新日期 yyyy-MM-dd（对外 updatedAt）';
CREATE UNIQUE INDEX IF NOT EXISTS uq_fe_partner_quota_no ON fe_partner_quota (quota_no) WHERE del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uq_fe_partner_quota_dim ON fe_partner_quota (partner_id, region, line, period) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_fe_partner_quota_partner ON fe_partner_quota (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_fe_partner_quota_status ON fe_partner_quota (del_flag, status);


-- ----------------------------------------------------------------------------
-- 十三、配额占用/释放流水 fe_partner_quota_usage（只追加，A.100.22）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_quota_usage (
    id                bigint        NOT NULL,
    quota_id          bigint        NOT NULL,
    type              varchar(16)   NOT NULL,
    amount            numeric(18,2) NOT NULL DEFAULT 0,
    order_no          varchar(64)   NOT NULL,
    operator          varchar(64)   NOT NULL,
    occur_at          varchar(10)   NOT NULL,
    reason            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_quota_usage PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_quota_usage IS '配额占用/释放流水（04 卷 §4.6，A.100.22 QuotaUsage；只追加，usedAmount 由此回写）';
COMMENT ON COLUMN fe_partner_quota_usage.type IS 'occupy 占用 / release 释放';
COMMENT ON COLUMN fe_partner_quota_usage.amount IS '变动金额（万元，正数）';
COMMENT ON COLUMN fe_partner_quota_usage.order_no IS '关联单号（占用填提货单号；释放填退货/取消单）';
COMMENT ON COLUMN fe_partner_quota_usage.occur_at IS '发生日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_quota_usage.reason IS '释放必须写原因';
CREATE INDEX IF NOT EXISTS idx_fe_partner_quota_usage_quota ON fe_partner_quota_usage (del_flag, quota_id);
CREATE UNIQUE INDEX IF NOT EXISTS uq_fe_partner_quota_usage_occupy ON fe_partner_quota_usage (quota_id, order_no) WHERE del_flag = '0' AND type = 'occupy';


-- ----------------------------------------------------------------------------
-- 十四、配额变更留痕 fe_partner_quota_change_log（只追加，§4.6.6 / §4.6.7）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_quota_change_log (
    id                bigint        NOT NULL,
    quota_id          bigint        NOT NULL,
    change_type       varchar(16)   NOT NULL,
    from_limit        numeric(18,2),
    to_limit          numeric(18,2),
    reason            varchar(500),
    operator          varchar(64)   NOT NULL,
    occur_at          varchar(10)   NOT NULL,
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_quota_change_log PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_quota_change_log IS '配额变更留痕（04 卷 §4.6.6 调整上限 / §4.6.7 冻结原因；谁在什么时候把上限从多少改到多少）';
COMMENT ON COLUMN fe_partner_quota_change_log.change_type IS 'adjust 调整上限 / freeze 冻结 / unfreeze 解冻';
COMMENT ON COLUMN fe_partner_quota_change_log.from_limit IS '调整前上限（万元；冻结/解冻为空）';
COMMENT ON COLUMN fe_partner_quota_change_log.to_limit IS '调整后上限（万元；冻结/解冻为空）';
COMMENT ON COLUMN fe_partner_quota_change_log.reason IS '冻结原因（冻结必填）/ 调整备注';
CREATE INDEX IF NOT EXISTS idx_fe_partner_quota_change_log_quota ON fe_partner_quota_change_log (del_flag, quota_id);