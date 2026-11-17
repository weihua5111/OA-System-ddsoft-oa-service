-- ============================================================================
-- V20261116_28 伙伴关系管理 · 03 卷渠道授权与价盘域：18 新表 + 价盘政策种子
--
-- 依据文档：D:\dev\oa-web\docs\partner-backend-contract\ v1.1（唯一契约真源）
--   03 卷 §3.1（通用桥接资源表名建议）§3.2（授权专项族）§3.3（渠道门店与报单）
--   §3.4（价盘专项族）§3.5（目标与授信统计）+ 附录 A.32~A.47 / A.100.4~A.100.6。
-- 真源：oa-web src/views/partner/demo/authorization.ts / channel.ts / pricebook.ts /
--   business.ts（桥接简化形状）。
-- 口径与 V20261115_16 / V20261116_26 完全一致（text JSON / varchar 审计 / 部分唯一索引）。
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS /
--   INSERT ... WHERE NOT EXISTS，重放安全。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动包事务。不含任何 DROP。
--
-- 本脚本 18 新表：
--   授权专项族（父伙伴 owner 档，partner_id 收敛）：
--     fe_partner_authorization      授权台账（A.100.5 完整形；同名桥接资源由本族承接，见下）
--     fe_partner_auth_renewal       续签申请
--     fe_partner_channel_order      渠道订单（额度占用载体）
--   渠道专项族（父伙伴 owner 档）：
--     fe_partner_terminal_store     终端门店（A.100.4）
--     fe_partner_sellout_order      终端报单（A.100.4）
--     fe_partner_pos_monthly        伙伴月度 POS（A.100.4，每伙伴每月一行）
--   价盘专项族（company 档，价盘与政策跨伙伴统一）：
--     fe_partner_price_item         价盘 SKU（A.100.6）
--     fe_partner_price_change       价格变更申请
--     fe_partner_price_rebate_policy 返利/激励政策（A.100.6；与 04 卷通用 rebatePolicy
--                                    fe_partner_rebate_policy 是两套形状，不复用）
--   通用桥接资源（独立 owner 档，dealer 自由文本无父伙伴链接；pricePolicy 为 company 档）：
--     fe_partner_channel_node       渠道结构树（A.33，平铺 + parent_id，list 组装树）
--     fe_partner_sales_target       销售目标（A.34，附加 partner_id 供达成率统计）
--     fe_partner_credit             授信台账（A.35，附加 partner_id 供授权副作用 upsert）
--     fe_partner_price_policy       产品价格政策（A.36，company 档）
--     fe_partner_sell_order         销售订单（A.39）
--     fe_partner_stock_report       库存报告（A.40）
--     fe_partner_sell_out           动销报告（A.46）
--     fe_partner_store              门店简化台账（A.47，与专项 terminal_store 两套形状）
--     fe_partner_price_violation    窜货/价格违规（A.41）
--
-- 关键裁决（详见 03 卷实现状态节）：
--   * authorization 同名消解：附录 B 桥接映射与 §3.2 专项族同占 /partner/authorization/list。
--     按「显式分卷条目优先」裁决：专项族承接全部 /partner/authorization/*（list 返回 A.100.5
--     完整形，附加 partnerName 输出）；A.32 桥接形状不单独建表，前端切换时按投影适配。
--     故本脚本授权只有一张表 fe_partner_authorization（§3.1 建议表名）。
--   * store_status 漂移：§3.6 写 normal/closed/renovating，demo 真源 StoreStatus 与
--     A.100.4 引用的类型是 active/closed/renovating ⇒ 从 demo 用 active。
--     桥接 store（A.47）的 status 是另一套 open/closed/renovating，互不混用。
--   * auth_status：§3.6 列 active/suspended/terminated，demo 真源另有 expired
--     （resume 过期分支 / checkOrder 判定都用它）⇒ 四值全收。
--   * price_change_field：§3.6 列 standardPrice/channelPrice/authPrice/promoPrice 四值，
--     demo 类型只有后三值 ⇒ 从契约收四值（standardPrice 变更同样走层级投影校验）。
--   * price_change_status：§3.6 另有 implemented，demo 动作只产出 pending/approved/rejected
--     ⇒ 枚举收四值，服务不产出 implemented（契约未定义触发动作）。
--   * 业务 updatedBy/updatedAt（A.100.5/A.100.6 对外字段）与审计 update_by/update_time
--     分列承接：biz_updated_by / biz_updated_at（yyyy-MM-dd 文本），避免语义混用。
--   * credit.limit 是 SQL 保留字 ⇒ 列名 credit_limit，实体字段 limit，Converter 显式映射。
--   * sellOrder.date / priceRebatePolicy.start/end 同理避保留字 ⇒ order_date /
--     policy_start / policy_end 列，Converter 显式映射。
--   * authNo/orderNo 是展示编号（demo 按计数生成，删除后可能重号）⇒ 不设唯一约束。
--   * 价盘政策种子 pol01~pol06（demo policySeed 原样）：company 级基础配置，
--     使 bind-policy / activate 开箱即用；固定 id 1930001~1930006，按 id 判重幂等。
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 一、授权台账 fe_partner_authorization（专项族完整形，父伙伴 owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_authorization (
    id                bigint        NOT NULL,
    auth_no           varchar(32)   NOT NULL,
    partner_id        bigint        NOT NULL,
    grade             varchar(16)   NOT NULL,
    regions           text          NOT NULL,
    lines             text          NOT NULL,
    valid_from        date          NOT NULL,
    valid_to          date          NOT NULL,
    credit_limit      numeric(18,2) NOT NULL DEFAULT 0,
    status            varchar(16)   NOT NULL DEFAULT 'active',
    suspend_reason    varchar(500),
    terminate_reason  varchar(500),
    biz_updated_by    varchar(64),
    biz_updated_at    varchar(10),
    remark            varchar(500),
    del_flag          char(1)       NOT NULL DEFAULT '0',
    tenant_id         varchar(20)   NOT NULL DEFAULT '000000',
    version           integer       NOT NULL DEFAULT 0,
    create_by         varchar(64),
    create_time       timestamp,
    update_by         varchar(64),
    update_time       timestamp,
    CONSTRAINT pk_fe_partner_authorization PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_authorization IS '伙伴经销授权台账（03 卷 §3.2，A.100.5 完整形；同名桥接资源由本族承接）';
COMMENT ON COLUMN fe_partner_authorization.auth_no IS '授权编号 AUTH-{yyyy}-{4位序}（展示编号，不设唯一约束）';
COMMENT ON COLUMN fe_partner_authorization.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_authorization.grade IS '授权等级：exclusive 独家 / regional 区域 / dealer 经销';
COMMENT ON COLUMN fe_partner_authorization.regions IS '授权区域 JSON 数组（可多选）';
COMMENT ON COLUMN fe_partner_authorization.lines IS '授权产品线 JSON 数组（与价盘品类同词汇）';
COMMENT ON COLUMN fe_partner_authorization.valid_from IS '生效日 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_authorization.valid_to IS '失效日 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_authorization.credit_limit IS '授信额度（万元）';
COMMENT ON COLUMN fe_partner_authorization.status IS 'active 生效 / suspended 暂停 / terminated 终止 / expired 过期（demo 真源四值）';
COMMENT ON COLUMN fe_partner_authorization.suspend_reason IS '暂停原因（暂停必填，恢复清空）';
COMMENT ON COLUMN fe_partner_authorization.terminate_reason IS '终止原因（终止必填，留痕）';
COMMENT ON COLUMN fe_partner_authorization.biz_updated_by IS '业务更新人（A.100.5 updatedBy 对外字段，与审计 update_by 分列）';
COMMENT ON COLUMN fe_partner_authorization.biz_updated_at IS '业务更新日期 yyyy-MM-dd（A.100.5 updatedAt 对外字段）';

CREATE INDEX IF NOT EXISTS idx_partner_auth_partner ON fe_partner_authorization (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_auth_status  ON fe_partner_authorization (status);


-- ----------------------------------------------------------------------------
-- 二、续签申请 fe_partner_auth_renewal
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_auth_renewal (
    id            bigint        NOT NULL,
    auth_id       bigint        NOT NULL,
    old_valid_to  date          NOT NULL,
    new_valid_to  date          NOT NULL,
    reason        varchar(500)  NOT NULL,
    applicant     varchar(64)   NOT NULL,
    applied_at    date          NOT NULL,
    status        varchar(16)   NOT NULL DEFAULT 'pending',
    reviewer      varchar(64),
    reviewed_at   date,
    opinion       varchar(500),
    remark        varchar(500),
    del_flag      char(1)       NOT NULL DEFAULT '0',
    tenant_id     varchar(20)   NOT NULL DEFAULT '000000',
    version       integer       NOT NULL DEFAULT 0,
    create_by     varchar(64),
    create_time   timestamp,
    update_by     varchar(64),
    update_time   timestamp,
    CONSTRAINT pk_fe_partner_auth_renewal PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_auth_renewal IS '授权续签申请（03 卷 §3.2，A.100.5 AuthRenewal）';
COMMENT ON COLUMN fe_partner_auth_renewal.auth_id IS '所属授权 fe_partner_authorization.id';
COMMENT ON COLUMN fe_partner_auth_renewal.old_valid_to IS '申请时失效日快照（审批通过回写授权后旧值仍可追溯，避免显示「新→新」）';
COMMENT ON COLUMN fe_partner_auth_renewal.new_valid_to IS '申请延长到的失效日（必须晚于 max(当前失效日, 今天)）';
COMMENT ON COLUMN fe_partner_auth_renewal.status IS 'pending 待审批 / approved 已通过 / rejected 已驳回';
COMMENT ON COLUMN fe_partner_auth_renewal.applicant IS '申请人（登录账号展示名；复核人不得相同）';

CREATE INDEX IF NOT EXISTS idx_partner_auth_renewal_auth   ON fe_partner_auth_renewal (auth_id);
CREATE INDEX IF NOT EXISTS idx_partner_auth_renewal_status ON fe_partner_auth_renewal (status);


-- ----------------------------------------------------------------------------
-- 三、渠道订单 fe_partner_channel_order（额度占用载体）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_channel_order (
    id             bigint        NOT NULL,
    order_no       varchar(32)   NOT NULL,
    partner_id     bigint        NOT NULL,
    auth_id        bigint,
    region         varchar(64)   NOT NULL,
    line           varchar(64)   NOT NULL,
    amount         numeric(18,2) NOT NULL DEFAULT 0,
    order_date     date          NOT NULL,
    settle_status  varchar(16)   NOT NULL DEFAULT 'open',
    remark         varchar(500),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    version        integer       NOT NULL DEFAULT 0,
    create_by      varchar(64),
    create_time    timestamp,
    update_by      varchar(64),
    update_time    timestamp,
    CONSTRAINT pk_fe_partner_channel_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_channel_order IS '渠道订单（03 卷 §3.2，A.100.5 ChannelOrder；open 占用额度 / settled 释放）';
COMMENT ON COLUMN fe_partner_channel_order.order_no IS '订单编号 CO{yyyyMMdd}{3位序}（展示编号，不设唯一约束）';
COMMENT ON COLUMN fe_partner_channel_order.auth_id IS '下单所依据的授权；null＝无授权下单（越权，历史种子整改对象）';
COMMENT ON COLUMN fe_partner_channel_order.amount IS '订单金额（万元）';
COMMENT ON COLUMN fe_partner_channel_order.settle_status IS 'open 未结清（占用额度）/ settled 已结清（释放额度）';

CREATE INDEX IF NOT EXISTS idx_partner_channel_order_partner ON fe_partner_channel_order (partner_id, settle_status);
CREATE INDEX IF NOT EXISTS idx_partner_channel_order_auth    ON fe_partner_channel_order (auth_id);


-- ----------------------------------------------------------------------------
-- 四、终端门店 fe_partner_terminal_store（渠道专项族）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_terminal_store (
    id             bigint        NOT NULL,
    store_no       varchar(32)   NOT NULL,
    name           varchar(128)  NOT NULL,
    partner_id     bigint        NOT NULL,
    region         varchar(64),
    city           varchar(64),
    type           varchar(16),
    status         varchar(16)   NOT NULL DEFAULT 'active',
    covered_skus   integer       NOT NULL DEFAULT 0,
    target_skus    integer       NOT NULL DEFAULT 0,
    lines          text,
    opened_at      date,
    last_order_at  date,
    close_reason   varchar(500),
    remark         varchar(500),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    version        integer       NOT NULL DEFAULT 0,
    create_by      varchar(64),
    create_time    timestamp,
    update_by      varchar(64),
    update_time    timestamp,
    CONSTRAINT pk_fe_partner_terminal_store PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_terminal_store IS '终端门店（03 卷 §3.3，A.100.4 TerminalStore）';
COMMENT ON COLUMN fe_partner_terminal_store.partner_id IS '所属伙伴 fe_partner.id';
COMMENT ON COLUMN fe_partner_terminal_store.type IS '门店类型：flagship 旗舰 / specialty 专卖 / hardware 五金 / convenience 便利';
COMMENT ON COLUMN fe_partner_terminal_store.status IS 'active 营业 / closed 闭店 / renovating 装修（demo 真源；§3.6 的 normal 为漂移，不采用）';
COMMENT ON COLUMN fe_partner_terminal_store.covered_skus IS '已铺 SKU 数（扩铺每线 +4，不超过目标）';
COMMENT ON COLUMN fe_partner_terminal_store.target_skus IS '目标 SKU 数（铺货率分母）';
COMMENT ON COLUMN fe_partner_terminal_store.lines IS '已铺产品线 JSON 数组（sell-out 下单校验依据）';
COMMENT ON COLUMN fe_partner_terminal_store.last_order_at IS '最近一次报单日期（报单成功系统维护；静默门店判定用）';
COMMENT ON COLUMN fe_partner_terminal_store.close_reason IS '闭店原因（闭店必填，重新营业清空）';

CREATE INDEX IF NOT EXISTS idx_partner_terminal_store_partner ON fe_partner_terminal_store (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_terminal_store_status  ON fe_partner_terminal_store (status);


-- ----------------------------------------------------------------------------
-- 五、终端报单 fe_partner_sellout_order
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_sellout_order (
    id             bigint        NOT NULL,
    order_no       varchar(32)   NOT NULL,
    partner_id     bigint        NOT NULL,
    store_id       bigint        NOT NULL,
    sku            varchar(64)   NOT NULL,
    line           varchar(64)   NOT NULL,
    qty            numeric(18,2) NOT NULL DEFAULT 0,
    amount         numeric(18,2) NOT NULL DEFAULT 0,
    order_date     date          NOT NULL,
    status         varchar(16)   NOT NULL DEFAULT 'pending',
    return_reason  varchar(500),
    remark         varchar(500),
    del_flag       char(1)       NOT NULL DEFAULT '0',
    tenant_id      varchar(20)   NOT NULL DEFAULT '000000',
    version        integer       NOT NULL DEFAULT 0,
    create_by      varchar(64),
    create_time    timestamp,
    update_by      varchar(64),
    update_time    timestamp,
    CONSTRAINT pk_fe_partner_sellout_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_sellout_order IS '终端报单（03 卷 §3.3，A.100.4 SelloutOrder）';
COMMENT ON COLUMN fe_partner_sellout_order.order_no IS '报单编号 SO{yyyyMMdd}{3位序}（展示编号，不设唯一约束）';
COMMENT ON COLUMN fe_partner_sellout_order.store_id IS '所属门店 fe_partner_terminal_store.id';
COMMENT ON COLUMN fe_partner_sellout_order.sku IS 'SKU（必须在价盘 fe_partner_price_item 内）';
COMMENT ON COLUMN fe_partner_sellout_order.amount IS '金额（万元）';
COMMENT ON COLUMN fe_partner_sellout_order.status IS 'pending 待发货 / shipped 已发货 / received 已签收 / returned 已退货';
COMMENT ON COLUMN fe_partner_sellout_order.return_reason IS '退货原因（退货必填；退货额同步计入当月 POS returns）';

CREATE INDEX IF NOT EXISTS idx_partner_sellout_order_partner ON fe_partner_sellout_order (partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_sellout_order_store   ON fe_partner_sellout_order (store_id);
CREATE INDEX IF NOT EXISTS idx_partner_sellout_order_status  ON fe_partner_sellout_order (status);


-- ----------------------------------------------------------------------------
-- 六、伙伴月度 POS fe_partner_pos_monthly
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_pos_monthly (
    id          bigint        NOT NULL,
    partner_id  bigint        NOT NULL,
    month       varchar(7)    NOT NULL,
    sell_in     numeric(18,2) NOT NULL DEFAULT 0,
    sell_out    numeric(18,2) NOT NULL DEFAULT 0,
    returns     numeric(18,2) NOT NULL DEFAULT 0,
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_pos_monthly PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_pos_monthly IS '伙伴月度 POS（03 卷 §3.3，A.100.4 PosMonthly；每伙伴每月一行）';
COMMENT ON COLUMN fe_partner_pos_monthly.month IS '月份 YYYY-MM';
COMMENT ON COLUMN fe_partner_pos_monthly.sell_in IS '进货额（万元）';
COMMENT ON COLUMN fe_partner_pos_monthly.sell_out IS '动销额（万元）';
COMMENT ON COLUMN fe_partner_pos_monthly.returns IS '退货额（万元；报单退货时系统累加，保留两位小数）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_pos_month ON fe_partner_pos_monthly (partner_id, month)
    WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 七、价盘 SKU fe_partner_price_item（company 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_item (
    id              bigint        NOT NULL,
    sku             varchar(64)   NOT NULL,
    product         varchar(128)  NOT NULL,
    category        varchar(64)   NOT NULL DEFAULT '未分类',
    standard_price  numeric(18,2) NOT NULL DEFAULT 0,
    channel_price   numeric(18,2) NOT NULL DEFAULT 0,
    auth_price      numeric(18,2) NOT NULL DEFAULT 0,
    promo_price     numeric(18,2),
    promo_start     date,
    promo_end       date,
    effective_from  date          NOT NULL,
    effective_to    date          NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'draft',
    policy_id       bigint,
    biz_updated_by  varchar(64),
    biz_updated_at  varchar(10),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_price_item PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_item IS '价盘 SKU（03 卷 §3.4，A.100.6 PriceItem；company 档，单价元/件）';
COMMENT ON COLUMN fe_partner_price_item.sku IS 'SKU（未删除行唯一）';
COMMENT ON COLUMN fe_partner_price_item.category IS '品类（缺省「未分类」；与授权产品线同词汇）';
COMMENT ON COLUMN fe_partner_price_item.standard_price IS '标准价（目录价，层级最高）';
COMMENT ON COLUMN fe_partner_price_item.channel_price IS '渠道价（普通渠道提货价）';
COMMENT ON COLUMN fe_partner_price_item.auth_price IS '授权价（授权经销商最低价，层级最低）';
COMMENT ON COLUMN fe_partner_price_item.promo_price IS '促销价：null＝无促销；有值时必须 ≥ 授权价且 < 渠道价';
COMMENT ON COLUMN fe_partner_price_item.status IS 'draft 草稿 / active 生效 / expired 失效（create 强制 draft）';
COMMENT ON COLUMN fe_partner_price_item.policy_id IS '绑定的返利/激励政策 fe_partner_price_rebate_policy.id（启用前必须绑定）';
COMMENT ON COLUMN fe_partner_price_item.biz_updated_by IS '业务更新人（A.100.6 updatedBy 对外字段）';
COMMENT ON COLUMN fe_partner_price_item.biz_updated_at IS '业务更新日期 yyyy-MM-dd（A.100.6 updatedAt 对外字段）';

CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_price_item_sku ON fe_partner_price_item (sku)
    WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_partner_price_item_status ON fe_partner_price_item (status);


-- ----------------------------------------------------------------------------
-- 八、价格变更申请 fe_partner_price_change
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_change (
    id              bigint        NOT NULL,
    price_id        bigint        NOT NULL,
    field           varchar(32)   NOT NULL,
    old_value       numeric(18,2) NOT NULL DEFAULT 0,
    new_value       numeric(18,2) NOT NULL DEFAULT 0,
    promo_start     date,
    promo_end       date,
    old_promo_start date,
    old_promo_end   date,
    reason          varchar(500)  NOT NULL,
    applicant       varchar(64)   NOT NULL,
    applied_at      date          NOT NULL,
    status          varchar(16)   NOT NULL DEFAULT 'pending',
    approver        varchar(64),
    approved_at     date,
    opinion         varchar(500),
    remark          varchar(500),
    del_flag        char(1)       NOT NULL DEFAULT '0',
    tenant_id       varchar(20)   NOT NULL DEFAULT '000000',
    version         integer       NOT NULL DEFAULT 0,
    create_by       varchar(64),
    create_time     timestamp,
    update_by       varchar(64),
    update_time     timestamp,
    CONSTRAINT pk_fe_partner_price_change PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_change IS '价格变更申请（03 卷 §3.4，A.100.6 PriceChange；审批通过才回写价盘）';
COMMENT ON COLUMN fe_partner_price_change.price_id IS '所属价盘 fe_partner_price_item.id';
COMMENT ON COLUMN fe_partner_price_change.field IS '变更字段：standardPrice / channelPrice / authPrice / promoPrice（§3.6 四值）';
COMMENT ON COLUMN fe_partner_price_change.old_value IS '变更前价格快照（promoPrice 原为 null 时记 0）';
COMMENT ON COLUMN fe_partner_price_change.old_promo_start IS '旧促销起日快照（只改期不改价的变更要能展示期变化）';
COMMENT ON COLUMN fe_partner_price_change.old_promo_end IS '旧促销止日快照';
COMMENT ON COLUMN fe_partner_price_change.status IS 'pending 待审批 / approved 已通过 / rejected 已驳回（§3.6 另列 implemented，契约未定义触发动作，服务不产出）';

CREATE INDEX IF NOT EXISTS idx_partner_price_change_price  ON fe_partner_price_change (price_id);
CREATE INDEX IF NOT EXISTS idx_partner_price_change_status ON fe_partner_price_change (status);


-- ----------------------------------------------------------------------------
-- 九、返利/激励政策 fe_partner_price_rebate_policy（company 档 + 种子）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_rebate_policy (
    id           bigint        NOT NULL,
    name         varchar(128)  NOT NULL,
    type         varchar(16)   NOT NULL,
    rate         numeric(8,4)  NOT NULL DEFAULT 0,
    base         varchar(16)   NOT NULL,
    policy_start date          NOT NULL,
    policy_end   date          NOT NULL,
    status       varchar(16)   NOT NULL DEFAULT 'draft',
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    version      integer       NOT NULL DEFAULT 0,
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_price_rebate_policy PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_rebate_policy IS '价盘返利/激励政策（03 卷 §3.4，A.100.6 RebatePolicy；company 档。与 04 卷通用 rebatePolicy 两套形状）';
COMMENT ON COLUMN fe_partner_price_rebate_policy.type IS 'rebate 返利 / spif SPIF 单笔激励 / ship_debit Ship&Debit';
COMMENT ON COLUMN fe_partner_price_rebate_policy.rate IS '计提比率 0–1';
COMMENT ON COLUMN fe_partner_price_rebate_policy.base IS 'sell_in 按进货 / sell_out 按动销';
COMMENT ON COLUMN fe_partner_price_rebate_policy.policy_start IS '政策生效日（实体字段 start，避 SQL 保留字）';
COMMENT ON COLUMN fe_partner_price_rebate_policy.policy_end IS '政策失效日（实体字段 end）';
COMMENT ON COLUMN fe_partner_price_rebate_policy.status IS 'active 生效 / expired 过期 / draft 草稿（只能绑定 active）';

CREATE INDEX IF NOT EXISTS idx_partner_price_rebate_policy_status ON fe_partner_price_rebate_policy (status);

-- 政策种子（demo pricebook.ts policySeed pol01~pol06 原样；company 级基础配置，
-- 使 bind-policy / activate 开箱即用。固定 id，按 id 判重幂等）。
INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930001, '年度返利·机械件', 'rebate', 0.03, 'sell_in', DATE '2026-01-01', DATE '2026-12-31', 'active', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930001);

INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930002, 'Q4 冲量 SPIF', 'spif', 0.02, 'sell_out', DATE '2026-10-01', DATE '2026-12-31', 'active', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930002);

INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930003, '包材集采返利', 'rebate', 0.015, 'sell_in', DATE '2026-01-01', DATE '2026-12-31', 'active', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930003);

INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930004, '大额设备 Ship&Debit', 'ship_debit', 0.05, 'sell_in', DATE '2026-01-01', DATE '2026-12-31', 'active', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930004);

INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930005, '上半年返利', 'rebate', 0.02, 'sell_in', DATE '2026-01-01', DATE '2026-06-30', 'expired', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930005);

INSERT INTO fe_partner_price_rebate_policy (id, name, type, rate, base, policy_start, policy_end, status, del_flag, tenant_id, version, create_by, create_time, update_by, update_time)
SELECT 1930006, '新品推广 SPIF', 'spif', 0.03, 'sell_out', DATE '2026-12-01', DATE '2027-02-28', 'draft', '0', '000000', 1, 'system', NOW(), 'system', NOW()
WHERE NOT EXISTS (SELECT 1 FROM fe_partner_price_rebate_policy WHERE id = 1930006);


-- ----------------------------------------------------------------------------
-- 十、渠道结构树 fe_partner_channel_node（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_channel_node (
    id          bigint        NOT NULL,
    parent_id   bigint,
    name        varchar(128)  NOT NULL,
    level       varchar(32)   NOT NULL,
    region      varchar(64)   NOT NULL,
    amount      numeric(18,2) NOT NULL DEFAULT 0,
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_channel_node PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_channel_node IS '渠道结构树节点（03 卷 §3.1 资源 channelTree，A.33；平铺 + parent_id，list 组装树）';
COMMENT ON COLUMN fe_partner_channel_node.parent_id IS '父节点 id；null＝根节点（删除级联逻辑删子孙）';
COMMENT ON COLUMN fe_partner_channel_node.level IS '层级：厂商 / 总代 / 一级 / 二级 / 终端（自由文本，demo 原样）';
COMMENT ON COLUMN fe_partner_channel_node.amount IS '渠道金额（万元）';

CREATE INDEX IF NOT EXISTS idx_partner_channel_node_parent ON fe_partner_channel_node (parent_id);


-- ----------------------------------------------------------------------------
-- 十一、销售目标 fe_partner_sales_target（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_sales_target (
    id          bigint        NOT NULL,
    partner_id  bigint,
    dealer      varchar(128)  NOT NULL,
    period      varchar(20)   NOT NULL,
    target      numeric(18,2) NOT NULL DEFAULT 0,
    achieved    numeric(18,2) NOT NULL DEFAULT 0,
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_sales_target PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_sales_target IS '销售目标（03 卷 §3.1 资源 target，A.34；年/季分解）';
COMMENT ON COLUMN fe_partner_sales_target.partner_id IS '关联伙伴 fe_partner.id（附加列，可空；达成率统计按它过滤，桥接形状 dealer 仍是自由文本）';
COMMENT ON COLUMN fe_partner_sales_target.dealer IS '经销商名称（自由文本，demo 桥接形状）';
COMMENT ON COLUMN fe_partner_sales_target.period IS '期间（如 2026 Q4）';
COMMENT ON COLUMN fe_partner_sales_target.target IS '目标额（万元）';
COMMENT ON COLUMN fe_partner_sales_target.achieved IS '已达成额（万元）';

CREATE INDEX IF NOT EXISTS idx_partner_sales_target_partner ON fe_partner_sales_target (partner_id, period);
CREATE INDEX IF NOT EXISTS idx_partner_sales_target_dealer  ON fe_partner_sales_target (dealer);


-- ----------------------------------------------------------------------------
-- 十二、授信台账 fe_partner_credit（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_credit (
    id           bigint        NOT NULL,
    partner_id   bigint,
    dealer       varchar(128)  NOT NULL,
    credit_limit numeric(18,2) NOT NULL DEFAULT 0,
    used         numeric(18,2) NOT NULL DEFAULT 0,
    terms        varchar(32)   NOT NULL DEFAULT '月结30',
    status       varchar(16)   NOT NULL DEFAULT 'normal',
    owner_id     bigint,
    owner_name   varchar(64),
    dept_id      bigint,
    dept_name    varchar(64),
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    version      integer       NOT NULL DEFAULT 0,
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_credit PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_credit IS '授信台账（03 卷 §3.1 资源 credit，A.35；授权新建副作用 upsert 落点）';
COMMENT ON COLUMN fe_partner_credit.partner_id IS '关联伙伴 fe_partner.id（附加列，可空；授权新建按它 upsert，每伙伴至多一行）';
COMMENT ON COLUMN fe_partner_credit.credit_limit IS '授信额度（万元；实体字段 limit，避 SQL 保留字。授权新建时回写为该伙伴全部生效授权 creditLimit 之和）';
COMMENT ON COLUMN fe_partner_credit.used IS '已用额度（万元；展示字段，occupied 统计实时按未结清渠道订单+配额占用计算，不读本列）';
COMMENT ON COLUMN fe_partner_credit.terms IS '账期（缺省 月结30）';
COMMENT ON COLUMN fe_partner_credit.status IS 'normal 正常 / warning 预警 / blocked 冻结';

CREATE UNIQUE INDEX IF NOT EXISTS uk_partner_credit_partner ON fe_partner_credit (partner_id)
    WHERE del_flag = '0' AND partner_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_partner_credit_dealer ON fe_partner_credit (dealer);


-- ----------------------------------------------------------------------------
-- 十三、产品价格政策 fe_partner_price_policy（通用桥接，company 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_policy (
    id           bigint        NOT NULL,
    product      varchar(128)  NOT NULL,
    factory      numeric(18,2) NOT NULL DEFAULT 0,
    wholesale    numeric(18,2) NOT NULL DEFAULT 0,
    distribution numeric(18,2) NOT NULL DEFAULT 0,
    retail       numeric(18,2) NOT NULL DEFAULT 0,
    min_price    numeric(18,2) NOT NULL DEFAULT 0,
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    version      integer       NOT NULL DEFAULT 0,
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_price_policy PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_policy IS '产品价格政策（03 卷 §3.1 资源 pricePolicy，A.36；company 档——价格政策跨分公司统一，豁免 owner 收敛）';
COMMENT ON COLUMN fe_partner_price_policy.product IS '产品名称';
COMMENT ON COLUMN fe_partner_price_policy.factory IS '出厂价（元/件）';
COMMENT ON COLUMN fe_partner_price_policy.wholesale IS '批发价（元/件）';
COMMENT ON COLUMN fe_partner_price_policy.distribution IS '分销价（元/件）';
COMMENT ON COLUMN fe_partner_price_policy.retail IS '零售价（元/件）';
COMMENT ON COLUMN fe_partner_price_policy.min_price IS '最低限价（元/件）';

CREATE INDEX IF NOT EXISTS idx_partner_price_policy_product ON fe_partner_price_policy (product);


-- ----------------------------------------------------------------------------
-- 十四、销售订单 fe_partner_sell_order（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_sell_order (
    id          bigint        NOT NULL,
    order_no    varchar(32)   NOT NULL,
    dealer      varchar(128)  NOT NULL,
    amount      numeric(18,2) NOT NULL DEFAULT 0,
    order_date  date          NOT NULL,
    status      varchar(16)   NOT NULL DEFAULT 'pending',
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_sell_order PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_sell_order IS '销售订单（03 卷 §3.1 资源 sellOrder，A.39；桥接简化台账）';
COMMENT ON COLUMN fe_partner_sell_order.order_no IS '订单编号';
COMMENT ON COLUMN fe_partner_sell_order.amount IS '订单金额（万元）';
COMMENT ON COLUMN fe_partner_sell_order.order_date IS '订单日期（实体字段 date，避 SQL 保留字）';
COMMENT ON COLUMN fe_partner_sell_order.status IS 'pending 待确认 / confirmed 已确认 / shipped 已发货 / received 已签收';

CREATE INDEX IF NOT EXISTS idx_partner_sell_order_dealer ON fe_partner_sell_order (dealer);
CREATE INDEX IF NOT EXISTS idx_partner_sell_order_status ON fe_partner_sell_order (status);


-- ----------------------------------------------------------------------------
-- 十五、库存报告 fe_partner_stock_report（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_stock_report (
    id           bigint        NOT NULL,
    dealer       varchar(128)  NOT NULL,
    period       varchar(20)   NOT NULL,
    stock        numeric(18,2) NOT NULL DEFAULT 0,
    slow_moving  numeric(18,2) NOT NULL DEFAULT 0,
    health       numeric(8,4)  NOT NULL DEFAULT 0,
    owner_id     bigint,
    owner_name   varchar(64),
    dept_id      bigint,
    dept_name    varchar(64),
    remark       varchar(500),
    del_flag     char(1)       NOT NULL DEFAULT '0',
    tenant_id    varchar(20)   NOT NULL DEFAULT '000000',
    version      integer       NOT NULL DEFAULT 0,
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_stock_report PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_stock_report IS '库存报告（03 卷 §3.1 资源 stockReport，A.40）';
COMMENT ON COLUMN fe_partner_stock_report.stock IS '库存额（万元）';
COMMENT ON COLUMN fe_partner_stock_report.slow_moving IS '滞销库存额（万元）';
COMMENT ON COLUMN fe_partner_stock_report.health IS '库存健康度（比率 0–1）';

CREATE INDEX IF NOT EXISTS idx_partner_stock_report_dealer ON fe_partner_stock_report (dealer);


-- ----------------------------------------------------------------------------
-- 十六、动销报告 fe_partner_sell_out（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_sell_out (
    id          bigint        NOT NULL,
    dealer      varchar(128)  NOT NULL,
    period      varchar(20)   NOT NULL,
    sku         varchar(64)   NOT NULL,
    sold        numeric(18,2) NOT NULL DEFAULT 0,
    amount      numeric(18,2) NOT NULL DEFAULT 0,
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_sell_out PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_sell_out IS '动销报告（03 卷 §3.1 资源 sellOut，A.46；与专项 sellout_order 两套形状）';
COMMENT ON COLUMN fe_partner_sell_out.sold IS '动销数量';
COMMENT ON COLUMN fe_partner_sell_out.amount IS '动销金额（万元）';

CREATE INDEX IF NOT EXISTS idx_partner_sell_out_dealer ON fe_partner_sell_out (dealer);


-- ----------------------------------------------------------------------------
-- 十七、门店简化台账 fe_partner_store（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_store (
    id          bigint        NOT NULL,
    dealer      varchar(128)  NOT NULL,
    name        varchar(128)  NOT NULL,
    city        varchar(64)   NOT NULL,
    area        numeric(12,2) NOT NULL DEFAULT 0,
    status      varchar(16)   NOT NULL DEFAULT 'open',
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_store PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_store IS '门店简化台账（03 卷 §3.1 资源 store，A.47；与专项 terminal_store 两套形状）';
COMMENT ON COLUMN fe_partner_store.area IS '门店面积（平方米）';
COMMENT ON COLUMN fe_partner_store.status IS 'open 营业 / closed 闭店 / renovating 装修（A.47 桥接口径，与专项 active 口径不混用）';

CREATE INDEX IF NOT EXISTS idx_partner_store_dealer ON fe_partner_store (dealer);


-- ----------------------------------------------------------------------------
-- 十八、窜货/价格违规 fe_partner_price_violation（通用桥接，owner 档）
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS fe_partner_price_violation (
    id          bigint        NOT NULL,
    dealer      varchar(128)  NOT NULL,
    type        varchar(32)   NOT NULL,
    batch       varchar(64)   NOT NULL,
    region      varchar(64)   NOT NULL,
    status      varchar(16)   NOT NULL DEFAULT 'open',
    penalty     varchar(200)  NOT NULL DEFAULT '',
    owner_id    bigint,
    owner_name  varchar(64),
    dept_id     bigint,
    dept_name   varchar(64),
    remark      varchar(500),
    del_flag    char(1)       NOT NULL DEFAULT '0',
    tenant_id   varchar(20)   NOT NULL DEFAULT '000000',
    version     integer       NOT NULL DEFAULT 0,
    create_by   varchar(64),
    create_time timestamp,
    update_by   varchar(64),
    update_time timestamp,
    CONSTRAINT pk_fe_partner_price_violation PRIMARY KEY (id)
);
COMMENT ON TABLE  fe_partner_price_violation IS '窜货/价格违规（03 卷 §3.1 资源 violation，A.41）';
COMMENT ON COLUMN fe_partner_price_violation.type IS '违规类型（自由文本，demo 原样：窜货 / 低价倾销 等）';
COMMENT ON COLUMN fe_partner_price_violation.batch IS '涉及批次';
COMMENT ON COLUMN fe_partner_price_violation.status IS 'open 待处理 / appeal 申诉中 / penalized 已处罚';
COMMENT ON COLUMN fe_partner_price_violation.penalty IS '处罚措施（自由文本）';

CREATE INDEX IF NOT EXISTS idx_partner_price_violation_dealer ON fe_partner_price_violation (dealer);
CREATE INDEX IF NOT EXISTS idx_partner_price_violation_status ON fe_partner_price_violation (status);
