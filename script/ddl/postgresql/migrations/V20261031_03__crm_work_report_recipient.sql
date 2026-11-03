-- =============================================================================
-- CMR 模块 · 迁移 15：工作报告接收人
-- 20261031-chenweihua
--
-- 背景（BP-13）：
--   原型《报告统计》顶部有「我提交的 / 提交给我的 / 我下属的」三个页签，
--   而 fe_crm_work_report 只有提交人（submitter_id），**没有接收人** ——
--   「提交给我的」这一档按什么过滤？按现在的表结构，它永远查不出东西。
--
-- 处理方式：
--   加两列 recipient_id / recipient_name，由提交报告时写入「这份报告是交给谁的」；
--   三个页签各自的过滤条件（relation 入参）落在这一列与提交人、部门上。
--
--   ⚠️ 历史报告的接收人无从得知（库里没有任何来源），这一列保持 NULL ——
--      「提交给我的」这一档在历史数据上是空的，这是事实，不是缺陷；
--      拿提交人当接收人会让「提交给我的」变成「我提交的」，页签就白做了。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

ALTER TABLE fe_crm_work_report ADD COLUMN IF NOT EXISTS recipient_id bigint;

COMMENT ON COLUMN fe_crm_work_report.recipient_id IS '接收人 id（BP-13：报告统计「提交给我的」这一档按它过滤；历史数据未回填）';

ALTER TABLE fe_crm_work_report ADD COLUMN IF NOT EXISTS recipient_name varchar(64);

COMMENT ON COLUMN fe_crm_work_report.recipient_name IS '接收人姓名（冗余列，列表页直接读）';

-- 「提交给我的」这一档按接收人过滤并按提交时间倒序翻页
CREATE INDEX IF NOT EXISTS idx_crm_work_report_recipient ON fe_crm_work_report (recipient_id, submit_time);
