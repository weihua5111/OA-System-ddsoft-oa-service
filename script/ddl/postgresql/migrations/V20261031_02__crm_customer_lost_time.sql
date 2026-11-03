-- =============================================================================
-- CMR 模块 · 迁移 14：客户流失时间
-- 20261031-chenweihua
--
-- 背景（BP-13）：
--   原型《客户成交率分析》有一条「流失率%」的月度曲线，
--   而 fe_crm_customer 只有 status（lost = 已流失），
--   **没有「什么时候流失的」这一列** —— 状态只能回答「现在是不是已流失」，
--   回答不了「这个月流失了几个」。
--
--   拿 update_time 冒充流失时间是谎报：资料改一次 update_time 就跟着变，
--   客户会「在每个月流失一次」。
--
-- 处理方式：
--   加一列 lost_time，只在**状态变成 lost 的那一刻**由应用层写入；
--   历史已流失的客户这一列保持 NULL —— 不知道什么时候流失的就别写，
--   统计时这类客户不计入任何月份的流失数（分母仍是该月的客户总数）。
--
--   顺带说明：这是「以后能算准」的改法，历史数据补不回来，也补不了 ——
--   历史流失时点没有任何来源，拿创建时间或更新时间冒充都是错的。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

ALTER TABLE fe_crm_customer ADD COLUMN IF NOT EXISTS lost_time timestamp without time zone;

COMMENT ON COLUMN fe_crm_customer.lost_time IS '客户流失时间：状态变为 lost 的那一刻写入；历史数据未回填（无可靠来源）';

-- 按月取流失客户数时走这一列
CREATE INDEX IF NOT EXISTS idx_crm_customer_lost_time ON fe_crm_customer (lost_time);
