-- 20261109-chenweihua：群全员禁言
-- 企业群常见需求：群主/管理员可开启全员禁言，只有群主和管理员能发言。
-- 与「单人禁言（im_group_member.is_estoppel）」互补：单人禁言优先，全员禁言对普通成员整体生效。
-- 幂等：IF NOT EXISTS，重复执行不改变结果。

ALTER TABLE im_group ADD COLUMN IF NOT EXISTS all_muted boolean NOT NULL DEFAULT false;

COMMENT ON COLUMN im_group.all_muted IS '是否全员禁言（true 时仅群主/管理员可发言）';
