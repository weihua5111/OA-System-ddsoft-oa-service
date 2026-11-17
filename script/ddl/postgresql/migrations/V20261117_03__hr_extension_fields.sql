-- ============================================================================
-- V20261117_03 人事管理 · 员工扩展三列 + 入职单生效回写列（20261117-chenweihua）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b0-t6-brief.md
-- 目标库  ：PostgreSQL @ localhost:5432 / db=postgres
--
-- 幂等性：全部 ADD COLUMN IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，重放安全（additive，无 DROP）。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
--
-- 口径说明：
--   1. sys_user_extension 补 bank_card / job_level_id / hire_date 三列（均 nullable）：
--      入职/转正/异动生效联动写路径（hr-infrastructure 只写 Mapper）与员工投影补全依赖。
--   2. 工号 employee_no 真源在 sys_user（SysUser.java L121，实表已有列），extension 不重复建列；
--      不加 employee_no 唯一索引 —— 存量数据可能重复（简报拍板），唯一性由服务层
--      HrEmployeeNoGenerator 查存在递增重试收敛。
--   3. hr_onboarding 补 user_id：入职生效创建 sys_user 后回写关联（简报「回写 effected+user_id」；
--      V20261117_01 建表时无此列，此处 additive 补齐），投影按 user_id 关联生效入职单取 probation_months。
--
-- 验证状态：本地 DB 当前 STOPPED，本脚本按 PG 语法编写未经真库实测，待 DB 恢复后由 Flyway 应用验证。
-- ============================================================================

ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS bank_card    varchar(64);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS job_level_id bigint;
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS hire_date    date;

COMMENT ON COLUMN sys_user_extension.bank_card    IS '银行卡号（人事入职建档/档案维护；展示侧按权限掩码）';
COMMENT ON COLUMN sys_user_extension.job_level_id IS '职级 hr_job_level.id（入职定级/转正调级/异动调级生效写入）';
COMMENT ON COLUMN sys_user_extension.hire_date    IS '入职日期（入职生效写入；投影 entryDate 优先取本列，回退 sys_user.entry_date）';

ALTER TABLE hr_onboarding ADD COLUMN IF NOT EXISTS user_id bigint;

COMMENT ON COLUMN hr_onboarding.user_id IS '生效建档员工 sys_user.user_id（入职生效回写；草稿/未生效为空）';

CREATE INDEX IF NOT EXISTS idx_hr_onboarding_user ON hr_onboarding (user_id) WHERE del_flag = '0';