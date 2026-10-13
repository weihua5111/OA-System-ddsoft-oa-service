-- =====================================================================
-- 20261013-chenweihua: 字段生命周期列（清单 B1 / F1.1）
--
-- 存在意义（B1 产出目标）：字段有 lifecycle 状态，退役字段可观测、可统计、可复活。
-- 这是 B5「同名字段关联」的基础 —— 没有状态位就无从判断「这个列是不是已经没人用了」。
--
-- 设计原则（方案 §6.3）：物理列**永不 DROP**，组件删除只改元数据状态。
-- 这样历史数据不丢：组件删了但列还在，重新拖入同名组件即可复活。
-- =====================================================================

-- ACTIVE（生效）/ RETIRED（组件已删，列保留）/ DISABLED（人工停用）
ALTER TABLE fe_frm_field_meta
    ADD COLUMN IF NOT EXISTS lifecycle VARCHAR(16) NOT NULL DEFAULT 'ACTIVE';

COMMENT ON COLUMN fe_frm_field_meta.lifecycle IS
    '字段生命周期: ACTIVE生效/RETIRED组件已删列保留/DISABLED人工停用';

-- 存量全部视为 ACTIVE。
-- 幂等：已执行过则本 UPDATE 影响 0 行（NOT NULL DEFAULT 已保证无 NULL，
-- 这条语句是给「列存在但历史行是 NULL」的不一致场景兜底）。
UPDATE fe_frm_field_meta SET lifecycle = 'ACTIVE' WHERE lifecycle IS NULL OR lifecycle = '';

-- 🔴 不要加 CHECK 约束约束枚举值。
--   枚举是 Java 侧 FieldLifecycle 的镜像，未来加第四个状态时，
--   一条 ALTER TABLE ... DROP CONSTRAINT 比排查「插不进去」便宜得多。
--   fromCode 已对非法值降级为 ACTIVE，读侧不会因此崩。

-- 索引：支撑 F1.5「跨版本查全部退役字段」接口。
-- 该接口的 WHERE 条件是 lifecycle = 'RETIRED'，走 fe_frm_physical_table 的 table_id 关联，
-- 单列低基数索引命中率低，但表本身行数量级在千级以内，
-- 先不加索引，等实测慢再加 —— 与 B9「索引等数据量过阈值再建」的策略保持一致。
