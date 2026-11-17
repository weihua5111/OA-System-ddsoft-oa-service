-- =============================================================================
-- 伙伴关系管理系统 · 05 卷 Batch E6 · 集成接口 integration（20261116-chenweihua）
-- 契约：05-机会服务与治理域.md §5.9；附录 A.100.19（Integration）；demo integration.ts integrationSeed
-- 表：fe_partner_integration（集成接口，无 version 列、无 partner_id——附录 A.100.19 未列）
-- 裁决：
--   1) status 列存种子 nominal 值留痕；list/sync 输出经 PartnerIntegrationCalc.judgeStatus 派生
--      （!enabled→paused / failCount>=3→disconnected / successRate<0.95→degraded / else connected）。
--   2) lastSyncAt 时间粒度 yyyy-MM-dd HH:mm（timestamp 列，PO LocalDateTime，converter DATETIME formatter）。
--   3) syncCount/failCount bigint（Long）；sync 动作 syncCount+=32（SYNC_BATCH）、lastSyncAt=now。
--   4) 种子 6 条 it01–it06 → id 9231–9236；不建 SyncLog/FieldMapping 表（无端点，demo-only）。
--   5) 仅 list+sync 端点（C.18 retryLog/toggleIntegration demo-only）。
-- 幂等：ON CONFLICT (id) DO NOTHING；create_by='system'。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_partner_integration (
    id            bigint       NOT NULL,
    kind          varchar(20)  NOT NULL,
    name          varchar(100) NOT NULL,
    direction     varchar(20)  NOT NULL,
    status        varchar(20)  NOT NULL,
    frequency     varchar(64)  NOT NULL,
    last_sync_at  timestamp,
    sync_count    bigint       NOT NULL DEFAULT 0,
    fail_count    bigint       NOT NULL DEFAULT 0,
    endpoint      varchar(300) NOT NULL,
    enabled       boolean      NOT NULL DEFAULT true,
    owner         varchar(64)  NOT NULL,
    remark        varchar(500),
    del_flag      char(1)      NOT NULL DEFAULT '0',
    tenant_id     varchar(20)  NOT NULL DEFAULT '000000',
    create_by     varchar(64),
    create_time   timestamp,
    update_by     varchar(64),
    update_time   timestamp,
    CONSTRAINT pk_fe_partner_integration PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_partner_integration_kind   ON fe_partner_integration (del_flag, kind);
CREATE INDEX IF NOT EXISTS idx_partner_integration_status ON fe_partner_integration (del_flag, status);

COMMENT ON TABLE  fe_partner_integration IS '伙伴集成接口（05 卷 §5.9 integration）';
COMMENT ON COLUMN fe_partner_integration.id IS '雪花 id（字符串出参）';
COMMENT ON COLUMN fe_partner_integration.kind IS '类型 erp/srm/tax/bank/crm/wms';
COMMENT ON COLUMN fe_partner_integration.name IS '接口名称';
COMMENT ON COLUMN fe_partner_integration.direction IS '方向 pull/push/both';
COMMENT ON COLUMN fe_partner_integration.status IS 'nominal 状态留痕（输出经 judgeStatus 派生）connected/degraded/disconnected/paused';
COMMENT ON COLUMN fe_partner_integration.frequency IS '同步频率描述';
COMMENT ON COLUMN fe_partner_integration.last_sync_at IS '最近同步时间 yyyy-MM-dd HH:mm';
COMMENT ON COLUMN fe_partner_integration.sync_count IS '累计同步条数';
COMMENT ON COLUMN fe_partner_integration.fail_count IS '累计失败条数';
COMMENT ON COLUMN fe_partner_integration.endpoint IS '外部端点 URL';
COMMENT ON COLUMN fe_partner_integration.enabled IS '是否启用';
COMMENT ON COLUMN fe_partner_integration.owner IS '负责人';
COMMENT ON COLUMN fe_partner_integration.remark IS '备注';
COMMENT ON COLUMN fe_partner_integration.del_flag IS '逻辑删 0 存在 1 删除';
COMMENT ON COLUMN fe_partner_integration.tenant_id IS '租户 id';
COMMENT ON COLUMN fe_partner_integration.create_by IS '创建人';
COMMENT ON COLUMN fe_partner_integration.create_time IS '创建时间';
COMMENT ON COLUMN fe_partner_integration.update_by IS '更新人';
COMMENT ON COLUMN fe_partner_integration.update_time IS '更新时间';

-- 集成接口种子（6 条，逐字搬 demo integration.ts integrationSeed；status 为 nominal 留痕）
INSERT INTO fe_partner_integration
    (id, kind, name, direction, status, frequency, last_sync_at, sync_count, fail_count, endpoint, enabled, owner,
     del_flag, tenant_id, create_by, create_time)
VALUES
    (9231, 'erp', 'ERP 财务核算系统', 'both', 'connected', '每 30 分钟增量', '2026-11-15 08:30:00', 8642, 12, 'https://erp.internal/api/partner', true, '财务部·王雅琴', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9232, 'srm', '集团 SRM 平台', 'push', 'connected', '每小时', '2026-11-15 09:00:00', 5218, 6, 'https://srm.group.internal/portal/rest', true, '采购部·周敏', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9233, 'tax', '税务发票平台', 'pull', 'degraded', '每日 02:00', '2026-11-14 02:10:00', 1284, 87, 'https://tax.gov.local/invoice/open', true, '财务部·王雅琴', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9234, 'bank', '银行付款网关', 'push', 'connected', '实时（付款触发）', '2026-11-15 09:12:00', 2960, 3, 'https://pay.bank.local/transfer', true, '财务部·王雅琴', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9235, 'crm', 'CRM 客户中心', 'both', 'paused', '每 2 小时', '2026-11-12 14:20:00', 3410, 21, 'https://crm.internal/openapi', false, '销售部·周敏', '0', '000000', 'system', CURRENT_TIMESTAMP),
    (9236, 'wms', 'WMS 仓储系统', 'pull', 'disconnected', '每 15 分钟', '2026-11-13 22:05:00', 1893, 214, 'https://wms.internal/stock', true, '物流部·林川', '0', '000000', 'system', CURRENT_TIMESTAMP)
ON CONFLICT (id) DO NOTHING;