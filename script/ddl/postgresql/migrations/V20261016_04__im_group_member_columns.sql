-- =====================================================================
-- 20261016-chenweihua：修复 IM 群成员表与领域模型的结构漂移
--
-- 背景（IM 模块审计 P0-1）：
--   ImGroupMemberMapper.xml 与 ImGroupMember 聚合根都按一套「宽表」结构编写，
--   引用了 nickname / dept_id / dept_name / join_type / last_speak_time /
--   speak_count / mute_end_time / is_in_group / is_read / last_read_message_id /
--   unread_count / ext_data 共 12 列，但线上 im_group_member 只有 13 列，这 12 列
--   一列都不存在。结果是除 selectById 外每一条群成员语句都必然报
--   column does not exist，群成员查询/加人查重/退群/禁言全部不可用。
--
--   线上 im_group 与 im_group_member 均为 0 行，说明群功能从未真正跑通，
--   因此本次补列不存在数据丢失风险。
--
-- 处置口径：领域模型是这套功能的设计意图（禁言、成员级未读都依赖这些列），
--   裁剪代码会让这些功能永久静默失效，所以补齐表结构而不是删字段。
--
-- 全部使用 IF NOT EXISTS，脚本可重复执行。
-- =====================================================================

-- 群内昵称
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS nickname      varchar(64);
-- 成员所属部门（冗余快照，避免列表查询每次回查 sys_user）
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS dept_id       bigint;
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS dept_name     varchar(128);
-- 入群方式
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS join_type     varchar(32);
-- 发言统计
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS last_speak_time timestamp;
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS speak_count    integer DEFAULT 0;
-- 禁言截止时间：ImGroupMember.isEstoppel() 依赖此列，为空即未禁言
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS mute_end_time  timestamp;
-- 是否仍在群内：'1' 在群，'0' 已退群。与 del_flag 并存语义不同，
-- del_flag 表达的是记录逻辑删除，is_in_group 表达的是「退群但保留历史」
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS is_in_group   varchar(1) DEFAULT '1';
-- 成员维度的已读游标
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS is_read             varchar(1) DEFAULT '0';
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS last_read_message_id varchar(64);
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS unread_count         integer DEFAULT 0;
-- 扩展位
ALTER TABLE im_group_member ADD COLUMN IF NOT EXISTS ext_data text;

-- 存量行回填：is_in_group 默认值只对新增行生效，显式回填一次
UPDATE im_group_member SET is_in_group = '1' WHERE is_in_group IS NULL;
UPDATE im_group_member SET del_flag     = '0' WHERE del_flag     IS NULL;

-- 群成员列表是最高频查询：按群 + 在群内过滤
CREATE INDEX IF NOT EXISTS idx_group_member_group
    ON im_group_member (group_id, is_in_group);

-- 「我加入了哪些群」与加人查重
CREATE INDEX IF NOT EXISTS idx_group_member_user
    ON im_group_member (user_id, is_in_group);
