-- V20261201_02__workflow_detail_query_indexes.sql
-- 流程详情页角色/权限判定补复合索引。
--
-- 背景（20261201 排查）：
--   - fe_wf_temp_sign_user 只有 (inst_id) 索引，按 (inst_id, step_id, del_flag) 查临时加签时
--     只能先扫该实例全部行再回表过滤；
--   - fe_wf_inst_cc 只有 (inst_id, step_id) 索引，权限守卫按 (inst_id, cc_to_user_id) 查抄送人
--     无法命中前导列组合。
--
-- 两条索引均为幂等新增，不改数据、不改契约，可重复执行。

CREATE INDEX IF NOT EXISTS idx_temp_sign_user_inst_step_del
    ON fe_wf_temp_sign_user (inst_id, step_id)
    WHERE del_flag = 0;

CREATE INDEX IF NOT EXISTS idx_inst_cc_inst_user_del
    ON fe_wf_inst_cc (inst_id, cc_to_user_id)
    WHERE del_flag = 0 OR del_flag IS NULL;
