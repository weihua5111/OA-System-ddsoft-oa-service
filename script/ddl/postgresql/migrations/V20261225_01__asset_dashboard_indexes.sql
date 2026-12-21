-- ============================================================================
-- 工作台聚合补索引（V20261225_01）
-- 20261220-chenweihua
--
-- 【为什么】工作台维修成本 TOP 按 repair_cost 倒序取前 N，现有索引没有 repair_cost 列，
--   数据量上来后是全表排序；在途单据同时按 approve_status + effect_status 过滤，
--   现有 idx_asset_bill_approve 只有 approve_status，effect_status 只能回表过滤。
--
-- 【幂等】CREATE INDEX IF NOT EXISTS + 部分索引 WHERE del_flag = '0'，重跑不重复建。
-- ============================================================================

CREATE INDEX IF NOT EXISTS idx_asset_repair_cost
    ON fe_asset_info (tenant_id, repair_cost DESC)
    WHERE del_flag = '0' AND repair_cost > 0;

CREATE INDEX IF NOT EXISTS idx_asset_bill_inflight
    ON fe_asset_bill (tenant_id, approve_status, effect_status)
    WHERE del_flag = '0';
