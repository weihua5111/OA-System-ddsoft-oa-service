-- =============================================================================
-- 20261114 个人中心「通讯信息」补齐自助维护字段
--
-- 背景：企业微信「我的 → 基础信息 → 通讯信息」需要本人维护 QQ 与家庭住址。
--       手机号/邮箱/微信/现住址已分别存于 sys_user（phonenumber/email/wechat）与
--       sys_user_extension（live_address），本次只补扩展表缺失的两列。
--
-- 约定：ADD COLUMN IF NOT EXISTS，可重复执行；不加 NOT NULL，历史行保持 NULL。
-- =============================================================================

ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS qq             VARCHAR(32);
ALTER TABLE sys_user_extension ADD COLUMN IF NOT EXISTS family_address VARCHAR(255);

COMMENT ON COLUMN sys_user_extension.qq             IS 'QQ';
COMMENT ON COLUMN sys_user_extension.family_address IS '家庭住址';
