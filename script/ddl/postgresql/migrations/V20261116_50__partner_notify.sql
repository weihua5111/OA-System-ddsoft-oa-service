-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E6 · 站内信 notify（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.9；附录 A.100.18（Message）；demo notify.ts MESSAGE_ROWS
-- 表：fe_partner_message（站内信，无 version 列——附录 A.100.18 未列 version）
-- 裁决：
--   1) createdAt 日期粒度（date），实体 String yyyy-MM-dd；read 布尔（PG read 非保留字）。
--   2) partnerId/route/bizNo 可空；种子 bizNo 全 null（demo 元组无 bizNo 字段）。
--   3) 种子 20 条 ms01–ms20 → id 9201–9220；partnerId p0NN→90NN（迁移 49 演示伙伴）。
--      read=true 7 条（ms01/02/03/12/15/17/18），false 13 条；content 逐字搬 demo。
--   4) 默认排序 read ASC（未读优先）→ createdAt DESC → id ASC；白名单 sort 经 PartnerSortSupport。
--   5) 无订阅/到期端点（C.17 toggleSubscription/updateAheadDays/subscriptionList/expiryItems demo-only）。
-- 幂等：ON CONFLICT (id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_message (
    id           bigint       NOT NULL,
    category     varchar(20)  NOT NULL,
    level        varchar(20)  NOT NULL,
    title        varchar(200) NOT NULL,
    content      text         NOT NULL,
    partner_id   bigint,
    biz_no       varchar(64),
    route        varchar(200),
    created_at   date         NOT NULL,
    read         boolean      NOT NULL DEFAULT false,
    remark       varchar(500),
    del_flag     char(1)      NOT NULL DEFAULT '0',
    tenant_id    varchar(20)  NOT NULL DEFAULT '000000',
    create_by    varchar(64),
    create_time  timestamp,
    update_by    varchar(64),
    update_time  timestamp,
    CONSTRAINT pk_fe_partner_message PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_partner_message_category ON fe_partner_message (del_flag, category);
CREATE INDEX IF NOT EXISTS idx_partner_message_partner  ON fe_partner_message (del_flag, partner_id);
CREATE INDEX IF NOT EXISTS idx_partner_message_read     ON fe_partner_message (del_flag, read);
CREATE INDEX IF NOT EXISTS idx_partner_message_created  ON fe_partner_message (created_at);

COMMENT ON TABLE  fe_partner_message IS '伙伴站内信（05 卷 §5.9 notify）';
COMMENT ON COLUMN fe_partner_message.id IS '雪花 id（字符串出参）';
COMMENT ON COLUMN fe_partner_message.category IS '分类 system/approval/expiry/risk/performance/biz';
COMMENT ON COLUMN fe_partner_message.level IS '级别 normal/important/urgent';
COMMENT ON COLUMN fe_partner_message.title IS '标题';
COMMENT ON COLUMN fe_partner_message.content IS '正文';
COMMENT ON COLUMN fe_partner_message.partner_id IS '关联伙伴 id（可空，全局公告为 null）';
COMMENT ON COLUMN fe_partner_message.biz_no IS '关联业务单号（可空）';
COMMENT ON COLUMN fe_partner_message.route IS '前端跳转路由（可空）';
COMMENT ON COLUMN fe_partner_message.created_at IS '创建日期 yyyy-MM-dd';
COMMENT ON COLUMN fe_partner_message.read IS '是否已读';
COMMENT ON COLUMN fe_partner_message.remark IS '备注';
COMMENT ON COLUMN fe_partner_message.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_message.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_message.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_message.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_message.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_message.update_time IS '更新时间';

-- 站内信种子（20 条，content 逐字搬 demo notify.ts MESSAGE_ROWS）
INSERT INTO fe_partner_message
    (id, category, level, title, content, partner_id, biz_no, route, created_at, read,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9201, 'system', 'normal', '伙伴模块演示数据已就绪', '当前为静态演示层，后端接口对接后整层移除。', NULL, NULL, NULL, '2026-11-01', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9202, 'approval', 'important', '准入评审待处理：宏远汽配', 'ADM20261101 已提交，等待采购总监审批（时限 T+3）。', 9013, NULL, '/partner/approvals', '2026-11-08', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9203, 'approval', 'important', '询比价待处理：东方宏业防腐涂料', 'RFQ2026-018 等待采购经理审批（时限 T+5~10）。', 9006, NULL, '/partner/approvals', '2026-11-02', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9204, 'approval', 'urgent', '价格保护审批已超时', 'PP2026-0075 西部天成价保护申请已超过 T+5 时限，自动升级给财务总监。', 9010, NULL, '/partner/approvals', '2026-11-05', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9205, 'expiry', 'important', '营业执照即将到期：盛达包装', '盛达包装材料有限公司的营业执照将于 15 天后到期，请提醒及时续证。', 9019, NULL, '/partner/qualification', '2026-11-10', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9206, 'expiry', 'urgent', '环保资质已过期：盛达包装', '环保资质已过期，该伙伴处于灰名单，新订单需人工放行。', 9019, NULL, '/partner/qualification', '2026-11-12', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9207, 'expiry', 'important', '年度框架合同即将到期：天工智能', 'CT2026-0088 年度框架合同将于 60 天内到期，请评估续签。', 9015, NULL, '/partner/contract', '2026-11-11', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9208, 'expiry', 'important', '周期性复审临近：华鼎精密', '华鼎精密供应商复审将于 15 天内到期，请安排复审。', 9001, NULL, '/partner/compliance', '2026-11-09', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9209, 'risk', 'urgent', 'KYB 核验未通过：中原失信', '该伙伴 KYB 核验未通过且已列入黑名单，禁止发起任何新交易。', 9021, NULL, '/partner/compliance', '2026-11-07', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9210, 'risk', 'important', '财务健康度预警：西部天成', '资产负债率 90.0%，经营现金流为负，建议改用预付结算。', 9010, NULL, '/partner/admission', '2026-11-13', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9211, 'risk', 'important', '集中度预警：供应商口径', '华鼎精密在供应商口径占比超过预警线，建议引入备选供应商。', 9001, NULL, '/partner/analytics', '2026-11-13', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9212, 'performance', 'normal', 'Q3 绩效记分卡待复核', '2026-Q3 记分卡已评分完成，等待复核人确认。', 9002, NULL, '/partner/scorecard', '2026-11-06', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9213, 'performance', 'important', '绩效不合格需整改：中原失信', '本期绩效总分低于合格线，请制定整改计划。', 9021, NULL, '/partner/scorecard', '2026-11-04', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9214, 'biz', 'normal', '样品验证待验收', '金桥跨境提交的出口木箱样品已待验收 5 天，超过验收时限。', 9020, NULL, '/partner/samples', '2026-11-11', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9215, 'biz', 'normal', '新订单已确认', 'PO2026-0431 晶科新能源模组订单已确认，进入生产。', 9012, NULL, '/partner/orders', '2026-11-12', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9216, 'biz', 'normal', '对账单待确认', '本月对账单已生成，请供应商在 5 天内完成三单匹配确认。', 9003, NULL, '/partner/reconciliation', '2026-11-13', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9217, 'system', 'normal', '演示数据已重置', '伙伴主档已恢复初始种子数据。', NULL, NULL, NULL, '2026-11-14', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9218, 'approval', 'normal', '分层调整已通过：华鼎精密', 'TIER2026-0031 已审批通过，调整为战略供应商。', 9001, NULL, '/partner/tier', '2026-11-03', true, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9219, 'expiry', 'normal', '授权证书即将到期：广联达渠道', '渠道授权证书将在 30 天内到期，请关注续签。', 9007, NULL, '/partner/authorization', '2026-11-08', false, '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9220, 'biz', 'important', '退出案件待承接方案：云启信息', 'EX2026-0003 已批准，请登记承接方案与资产回收计划。', 9005, NULL, '/partner/exit', '2026-11-03', false, '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;