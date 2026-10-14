-- ============================================================
-- V20261014_02__frm_index_converge.sql
-- 存量 6 张表单物理表索引收敛（对应《任务明细清单》F9.1 存量部分 + 验收项 A4）
--
-- 目标形态（与建表模板 generateIndexSqls + 约束完全一致，共 5 个）：
--   ① pkey                          (id)                        —— 主键
--   ② uk_frm_<hash>_inst_step       (inst_id, step_id)          —— 保留（F4.4 明确：ON CONFLICT 依赖它）
--   ③ uk_frm_biz_<table>            (form_key, biz_key) WHERE del_flag=0 —— 业务唯一
--   ④ idx_frm_<hash>_form           (form_id, form_version)     —— 表单聚合
--   ⑤ idx_frm_<hash>_create_time    (create_time DESC) WHERE del_flag=0 —— 时间倒序（部分索引）
--
-- 删除的 5 个单列索引（del_flag / tenant_id / data_status / step_key / starter）：
--   实测基数证据（万行表 fe_frm_fd_6_v1）：distinct 分别 1 / 1 / 1 / 1 / 50，
--   全部低于约 1% 选择性阈值，PG 规划器本就不会用，只剩 INSERT 维护成本。
--   删除清单与 FormTableManagerService.generateIndexSqls 的类注释声明一致（5 个）。
--
-- 同时把存量 create_time 索引重建为「WHERE del_flag=0」部分索引：
--   存量是非部分索引，模板自 F9.1 起就是部分索引，形态对齐后不再有两套写法。
--
-- 🔴 破坏性操作：执行前已全量备份索引定义至
--    script/ddl/postgresql/migrations/backup/20261014_indexes_before_converge.sql
--    回滚 = 对该文件按表执行（本脚本只删索引，不触碰任何行数据）。
-- ============================================================

-- ---------- fe_frm_fd_1_v1（hash 7386） ----------
DROP INDEX IF EXISTS idx_frm_7386_del;
DROP INDEX IF EXISTS idx_frm_7386_tenant;
DROP INDEX IF EXISTS idx_frm_7386_data_status;
DROP INDEX IF EXISTS idx_frm_7386_starter;
DROP INDEX IF EXISTS idx_frm_7386_step_key;
DROP INDEX IF EXISTS idx_frm_7386_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_7386_create_time ON fe_frm_fd_1_v1 (create_time DESC) WHERE del_flag = 0;

-- ---------- fe_frm_fd_2_v1（hash 3dad） ----------
DROP INDEX IF EXISTS idx_frm_3dad_del;
DROP INDEX IF EXISTS idx_frm_3dad_tenant;
DROP INDEX IF EXISTS idx_frm_3dad_data_status;
DROP INDEX IF EXISTS idx_frm_3dad_starter;
DROP INDEX IF EXISTS idx_frm_3dad_step_key;
DROP INDEX IF EXISTS idx_frm_3dad_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_3dad_create_time ON fe_frm_fd_2_v1 (create_time DESC) WHERE del_flag = 0;

-- ---------- fe_frm_fd_3_v1（hash 3d31） ----------
DROP INDEX IF EXISTS idx_frm_3d31_del;
DROP INDEX IF EXISTS idx_frm_3d31_tenant;
DROP INDEX IF EXISTS idx_frm_3d31_data_status;
DROP INDEX IF EXISTS idx_frm_3d31_starter;
DROP INDEX IF EXISTS idx_frm_3d31_step_key;
DROP INDEX IF EXISTS idx_frm_3d31_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_3d31_create_time ON fe_frm_fd_3_v1 (create_time DESC) WHERE del_flag = 0;

-- ---------- fe_frm_fd_4_v1（hash 7b37） ----------
DROP INDEX IF EXISTS idx_frm_7b37_del;
DROP INDEX IF EXISTS idx_frm_7b37_tenant;
DROP INDEX IF EXISTS idx_frm_7b37_data_status;
DROP INDEX IF EXISTS idx_frm_7b37_starter;
DROP INDEX IF EXISTS idx_frm_7b37_step_key;
DROP INDEX IF EXISTS idx_frm_7b37_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_7b37_create_time ON fe_frm_fd_4_v1 (create_time DESC) WHERE del_flag = 0;

-- ---------- fe_frm_fd_5_v1（hash 26ee） ----------
DROP INDEX IF EXISTS idx_frm_26ee_del;
DROP INDEX IF EXISTS idx_frm_26ee_tenant;
DROP INDEX IF EXISTS idx_frm_26ee_data_status;
DROP INDEX IF EXISTS idx_frm_26ee_starter;
DROP INDEX IF EXISTS idx_frm_26ee_step_key;
DROP INDEX IF EXISTS idx_frm_26ee_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_26ee_create_time ON fe_frm_fd_5_v1 (create_time DESC) WHERE del_flag = 0;

-- ---------- fe_frm_fd_6_v1（hash 7b3b） ----------
DROP INDEX IF EXISTS idx_frm_7b3b_del;
DROP INDEX IF EXISTS idx_frm_7b3b_tenant;
DROP INDEX IF EXISTS idx_frm_7b3b_data_status;
DROP INDEX IF EXISTS idx_frm_7b3b_starter;
DROP INDEX IF EXISTS idx_frm_7b3b_step_key;
DROP INDEX IF EXISTS idx_frm_7b3b_create_time;
CREATE INDEX IF NOT EXISTS idx_frm_7b3b_create_time ON fe_frm_fd_6_v1 (create_time DESC) WHERE del_flag = 0;
