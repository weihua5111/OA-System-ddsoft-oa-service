-- 20261107-chenweihua：超级表单配置表追加「绑定业务」字段
-- 绑定业务为固定枚举（task=任务 schedule=日程 goal=目标 info=信息文章），前端下拉选择后落库业务类型编码。
-- 使用 ADD COLUMN IF NOT EXISTS 保证幂等：无论 V20261107_07 是否已执行，本迁移均可安全追加列。
ALTER TABLE super_form_config
    ADD COLUMN IF NOT EXISTS bind_business VARCHAR(50);

COMMENT ON COLUMN super_form_config.bind_business IS '绑定业务：业务类型编码（task=任务 schedule=日程 goal=目标 info=信息文章）';

CREATE INDEX IF NOT EXISTS idx_super_form_config_business ON super_form_config (bind_business);
