-- 20261101-chenweihua（BP-08 联系人筛选补齐）
-- 联系人列表的三个新筛选项要在这三列上做范围/等值扫描：
--   · birthday        —— 生日区间
--   · role            —— 角色
--   · last_followup_time（客户表）—— 「最后跟进」筛的是所属客户最后跟进时间
-- 之前这三列都没有索引（last_contact_time 已有），筛选一多就是全表扫。
CREATE INDEX IF NOT EXISTS idx_crm_contact_birthday ON fe_crm_contact (birthday);
CREATE INDEX IF NOT EXISTS idx_crm_contact_role ON fe_crm_contact (role);
CREATE INDEX IF NOT EXISTS idx_crm_customer_last_followup_time ON fe_crm_customer (last_followup_time);
