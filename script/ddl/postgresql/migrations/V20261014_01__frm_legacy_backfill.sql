-- ============================================================
-- V20261014_01__frm_legacy_backfill.sql
-- 存量 6 张表单物理表回填（对应《任务明细清单》验收项 A2 / A3）
--
-- 背景（两条缺口都是「模板改了，存量表生于模板之前」）：
--   ① f_ext 兜底列：建表模板自 F4.2（commit 963cb34f 批）起含 f_ext JSONB，
--      但 6 张存量表建于模板之前，靠增量同步（只 ADD schema 字段列）永远拿不到。
--   ② FORMDATA| 自描述表注释：设计文档 §5.3 定义了该协议（元数据表丢失时
--      凭 obj_description LIKE 'FORMDATA|%' 反推归属），但代码此前只写表单标题，
--      协议从未落地。本日已补代码（FormTableManagerService.buildSelfDescribingComment，
--      注释格式 // 20261014-chenweihua:），本脚本负责回填存量表，两边格式一致。
--
-- 安全性：ADD COLUMN IF NOT EXISTS（可空、无默认值）与 COMMENT ON 均为非破坏性操作，
--      不触碰任何行数据；DO 块只读 fe_frm_physical_table + pg_class。
-- ============================================================

-- ① f_ext 兜底列（DDL 失败时数据先进这里，补偿成功后提升为真实列；存量行为 NULL）
ALTER TABLE fe_frm_fd_1_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;
ALTER TABLE fe_frm_fd_2_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;
ALTER TABLE fe_frm_fd_3_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;
ALTER TABLE fe_frm_fd_4_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;
ALTER TABLE fe_frm_fd_5_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;
ALTER TABLE fe_frm_fd_6_v1 ADD COLUMN IF NOT EXISTS f_ext JSONB;

COMMENT ON COLUMN fe_frm_fd_1_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';
COMMENT ON COLUMN fe_frm_fd_2_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';
COMMENT ON COLUMN fe_frm_fd_3_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';
COMMENT ON COLUMN fe_frm_fd_4_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';
COMMENT ON COLUMN fe_frm_fd_5_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';
COMMENT ON COLUMN fe_frm_fd_6_v1.f_ext IS 'JSONB 兜底列: DDL 失败时数据先进这里, 补偿成功后提升为真实列';

-- ② FORMDATA| 自描述表注释（格式与 FormTableManagerService.buildSelfDescribingComment 一致：
--    FORMDATA|formKey=..|slug=..|rev=..|oid=..|driver=form-physical-table/2.0|title=..）
--    slug 用 formKey：本实现表名即 fe_frm_<formKey>_v<n>，formKey 即业务对象名。
--    title 取元数据表里的表单标题，放最后一段（反查 SQL 按 split_part 位置取第 2/3 段）。
--    存量注释是各表单的人工标题（如「99」「示例表单」），不丢，并入 title= 段。
DO $$
DECLARE r record;
BEGIN
  FOR r IN SELECT form_key, form_version, table_name, table_comment FROM fe_frm_physical_table LOOP
    EXECUTE format('COMMENT ON TABLE %I IS %L', r.table_name,
      format('FORMDATA|formKey=%s|slug=%s|rev=%s|oid=%s|driver=form-physical-table/2.0|title=%s',
        r.form_key, r.form_key, r.form_version,
        (SELECT oid FROM pg_class WHERE relname = r.table_name),
        coalesce(r.table_comment, '')));
  END LOOP;
END $$;
