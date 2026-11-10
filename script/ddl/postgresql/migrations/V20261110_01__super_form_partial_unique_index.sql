-- 20261110-chenweihua：分享表与实例-记录关联表的唯一约束改成「部分唯一索引」
--
-- 为什么：这两个表都是**逻辑删**（del_flag='1'），但唯一约束是全量的
--   UNIQUE (instance_id, user_id) / UNIQUE (instance_id, biz_type, biz_id)。
-- 逻辑删掉的行仍然占着唯一键 ⇒ 「取消分享后再分享同一个人」、
-- 「把记录移出实例后再挂回来」都会撞唯一约束报错，功能直接不可用。
--
-- 改法：删掉全量约束，改成只约束未删除行的部分唯一索引（与仓库里
-- V20261013_22__frm_biz_key.sql 的写法一致）。

-- 注意：这两个唯一键是用 CONSTRAINT 建的（不是 CREATE UNIQUE INDEX），
-- 所以要 ALTER TABLE ... DROP CONSTRAINT，直接 DROP INDEX 会被 PG 拒绝。

ALTER TABLE super_form_instance_share DROP CONSTRAINT IF EXISTS uk_super_form_instance_share;

CREATE UNIQUE INDEX IF NOT EXISTS uk_super_form_instance_share_active
    ON super_form_instance_share (instance_id, user_id)
    WHERE del_flag = '0';

ALTER TABLE super_form_instance_record DROP CONSTRAINT IF EXISTS uk_super_form_instance_record;

CREATE UNIQUE INDEX IF NOT EXISTS uk_super_form_instance_record_active
    ON super_form_instance_record (instance_id, biz_type, biz_id)
    WHERE del_flag = '0';

COMMENT ON INDEX uk_super_form_instance_share_active IS '分享关系部分唯一索引：只约束未删除的分享记录';
COMMENT ON INDEX uk_super_form_instance_record_active IS '实例-业务记录关联部分唯一索引：只约束未删除的关联行';
