-- =============================================================================
-- CMR 模块 · 任务详情补齐「紧要程度 / 参与人员 / 任务提醒 / 提醒方式」四字段
-- 20261123-chenweihua
--
-- 背景：
--   任务详情页（/crms/office/task/detail）基本信息区这四项一直写死
--   （— / — / 准时 / 系统消息），任务列表卡片的「紧要程度」也恒显示「—」——
--   fe_crm_task 没有对应列。
--
-- 处理方式：
--   四个字段只存储与展示，不做定时推送（提醒推送是独立的消息域能力，不在本期）。
--   priority / remind_type / remind_way 直接存原型中文文案（与订单域弹窗选项同口径）；
--   participants 存 jsonb 数组 [{userId,name}]，与客户协作人 team 同形状。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重复执行结果一致；存量行参与人员默认空数组。
-- =============================================================================

ALTER TABLE fe_crm_task ADD COLUMN IF NOT EXISTS priority varchar(20);
ALTER TABLE fe_crm_task ADD COLUMN IF NOT EXISTS participants jsonb NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE fe_crm_task ADD COLUMN IF NOT EXISTS remind_type varchar(20);
ALTER TABLE fe_crm_task ADD COLUMN IF NOT EXISTS remind_way varchar(20);

COMMENT ON COLUMN fe_crm_task.priority IS '紧要程度（原型文案）：重要 / 普通 / 重要且紧急';
COMMENT ON COLUMN fe_crm_task.participants IS '参与人员JSON数组：[{userId,name}]，与客户协作人team同形状';
COMMENT ON COLUMN fe_crm_task.remind_type IS '任务提醒时机（原型文案）：准时 / 提前 / 延后，只存储展示不做推送';
COMMENT ON COLUMN fe_crm_task.remind_way IS '提醒方式（原型文案）：系统消息 / 邮件通知 / 短信通知，只存储展示不做推送';
