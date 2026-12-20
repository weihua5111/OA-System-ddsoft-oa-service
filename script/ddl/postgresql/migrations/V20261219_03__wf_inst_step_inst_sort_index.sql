-- 20261219-chenweihua
-- StepTimeoutFiredMapper.selectTimeoutCandidates 里的相关子查询
--   SELECT MAX(prev.deal_time) FROM fe_wf_inst_step prev
--   WHERE prev.inst_id = s.inst_id AND prev.sort_no < s.sort_no AND prev.deal_time IS NOT NULL
-- 此前只有单列 idx_inst_step_inst(inst_id)，命中实例后仍需逐行过滤 sort_no。
-- 步骤超时扫描是定时任务，实例步骤表随流程办结持续增长，缺这个复合索引会让每个候选行各扫一遍同实例的全部步骤。
-- 幂等：可重复执行。
CREATE INDEX IF NOT EXISTS idx_inst_step_inst_sort ON fe_wf_inst_step (inst_id, sort_no);
