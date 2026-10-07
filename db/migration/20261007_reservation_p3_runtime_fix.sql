-- ============================================================================
-- 20261007-chenweihua：P3 运行域补充脚本
--
-- 背景：P0 的 20261007_reservation_runtime_schema.sql 里 fe_rsv_order_trace 只设计了
--       「谁、做了什么、从什么状态到什么状态」，漏了「什么时候」。
--       订单详情页的时间轴与审计都依赖时间戳，靠雪花 ID 反推时间属于把实现细节当业务字段用，
--       故此处补一列。ADD COLUMN IF NOT EXISTS 保证脚本可重复执行。
--
-- 影响面：纯新增列，不改变任何既有语义；历史行 create_time 为 NULL，
--        前端时间轴对 NULL 显示为空即可，不做回填（回填只能靠 ID 反推，不可靠）。
-- ============================================================================

ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS create_time timestamp;
COMMENT ON COLUMN fe_rsv_order_trace.create_time IS '轨迹发生时间，P3 补充：原设计遗漏，审计与时间轴必需';
