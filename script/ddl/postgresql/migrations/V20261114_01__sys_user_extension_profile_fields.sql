-- =============================================================================
-- 20261114 个人中心「个人信息」补齐人事档案字段
--
-- 背景：企业微信「我的 → 基础信息 → 个人信息」卡片新增了以下字段，统一落库到
--       人事档案扩展表 sys_user_extension（该表原本已存有 birth_date / nation /
--       political / marital_status / id_card / native_place / id_card_address /
--       live_address，本次只补齐缺失列）。
--
-- 约定：
--   1. 全部使用 ADD COLUMN IF NOT EXISTS，可重复执行，不改动已有数据。
--   2. 新列不加 NOT NULL 约束，历史行保持 NULL，前端以「—」兜底。
--   3. 年龄不落库，由 birth_date 实时计算，避免数据随时间失准。
-- =============================================================================

ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS english_name        VARCHAR(64);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS nationality         VARCHAR(64);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS id_type             VARCHAR(32);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS id_expiry           VARCHAR(64);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS hukou_type          VARCHAR(32);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS hukou_address       VARCHAR(255);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS first_work_date     DATE;
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS social_security_no  VARCHAR(64);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS housing_fund_no     VARCHAR(64);

COMMENT ON COLUMN sys_user_extension.english_name       IS '英文名';
COMMENT ON COLUMN sys_user_extension.nationality        IS '国籍';
COMMENT ON COLUMN sys_user_extension.id_type            IS '证件类型';
COMMENT ON COLUMN sys_user_extension.id_expiry          IS '证件有效期（文本，兼容「长期」等描述）';
COMMENT ON COLUMN sys_user_extension.hukou_type         IS '户口性质';
COMMENT ON COLUMN sys_user_extension.hukou_address      IS '户口所在地';
COMMENT ON COLUMN sys_user_extension.first_work_date    IS '首次参加工作日期';
COMMENT ON COLUMN sys_user_extension.social_security_no IS '个人社保账号';
COMMENT ON COLUMN sys_user_extension.housing_fund_no    IS '个人公积金账号';
