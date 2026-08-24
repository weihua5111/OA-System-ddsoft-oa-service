-- =============================================
-- IM模块 PostgreSQL 条件索引设计
-- 创建日期: 2026-04-06
-- 说明: 只索引热点数据，减少索引体积
-- 配合规范: 07-高性能与高并发规范.md 7.3节
-- =============================================

-- =============================================
-- 1. 未读消息条件索引 (im_msg_content)
-- =============================================

-- 私聊未读消息条件索引（只索引未读消息）
CREATE INDEX IF NOT EXISTS idx_msg_content_unread_friend
ON im_msg_content(to_user_id, create_date DESC)
WHERE read_state = 0 AND is_show = 1;

-- 群聊未读消息条件索引
CREATE INDEX IF NOT EXISTS idx_msg_content_unread_group
ON im_msg_content(msg_source_id, create_date DESC)
WHERE read_state = 0 AND is_show = 1;

-- =============================================
-- 2. 未撤回消息条件索引 (im_msg_content)
-- =============================================

-- 私聊未撤回消息条件索引
CREATE INDEX IF NOT EXISTS idx_msg_content_not_withdrawn_friend
ON im_msg_content(to_user_id, create_date DESC)
WHERE is_show = 1;

-- 群聊未撤回消息条件索引
CREATE INDEX IF NOT EXISTS idx_msg_content_not_withdrawn_group
ON im_msg_content(msg_source_id, create_date DESC)
WHERE is_show = 1;

-- =============================================
-- 3. 活跃会话条件索引 (layim_users)
-- =============================================

-- 用户活跃会话条件索引（未删除的会话）
CREATE INDEX IF NOT EXISTS idx_layim_user_active
ON layim_users(user_id, last_chat_time DESC)
WHERE is_show = 1;

-- 用户置顶会话条件索引
CREATE INDEX IF NOT EXISTS idx_layim_user_topped
ON layim_users(user_id, toping_time DESC)
WHERE is_top = 1 AND is_show = 1;

-- 用户未读会话条件索引
CREATE INDEX IF NOT EXISTS idx_layim_user_has_unread
ON layim_users(user_id, last_chat_time DESC)
WHERE un_read > 0 AND is_show = 1;

-- =============================================
-- 4. 未禁言成员条件索引 (im_group_user)
-- =============================================

-- 群内未禁言成员条件索引
CREATE INDEX IF NOT EXISTS idx_group_user_not_estoppel
ON im_group_user(group_id, create_date DESC)
WHERE delete_type = 0 AND is_estoppel = 0;

-- 用户加入的未禁言群条件索引
CREATE INDEX IF NOT EXISTS idx_group_user_user_active
ON im_group_user(user_id, create_date DESC)
WHERE delete_type = 0 AND is_estoppel = 0;

-- =============================================
-- 5. 未读系统消息条件索引 (im_sys_msg_content)
-- =============================================

-- 用户未读系统消息条件索引
CREATE INDEX IF NOT EXISTS idx_sys_msg_unread
ON im_sys_msg_content(to_user_id, timestamp DESC)
WHERE read_state = 0;

-- =============================================
-- 6. 活跃群组条件索引 (im_group)
-- =============================================

-- 正常状态群组条件索引
CREATE INDEX IF NOT EXISTS idx_group_normal
ON im_group(create_time DESC)
WHERE del_flag = 0 AND group_status = 1;

-- 用户创建的正常状态群组条件索引
CREATE INDEX IF NOT EXISTS idx_group_user_normal
ON im_group(create_user, create_time DESC)
WHERE del_flag = 0 AND group_status = 1;

-- =============================================
-- 7. 关注关系条件索引 (im_attention_user)
-- =============================================

-- 用户有效关注条件索引
CREATE INDEX IF NOT EXISTS idx_attention_user_valid
ON im_attention_user(from_id, create_date DESC)
WHERE is_attention = 1 AND is_show = 1;

-- 被有效关注条件索引
CREATE INDEX IF NOT EXISTS idx_attention_target_valid
ON im_attention_user(to_user_id, create_date DESC)
WHERE is_attention = 1 AND is_show = 1;

-- =============================================
-- 8. 有效置顶条件索引 (im_topping_user)
-- =============================================

-- 用户有效置顶条件索引
CREATE INDEX IF NOT EXISTS idx_topping_user_valid
ON im_topping_user(user_id, create_date DESC)
WHERE is_show = 1;

-- =============================================
-- 9. 消息已读记录条件索引 (im_msg_read_record)
-- =============================================

-- 消息已读记录（支持快速查询已读人数）
CREATE INDEX IF NOT EXISTS idx_msg_read_record_recent
ON im_msg_read_record(msg_id, read_time DESC)
WHERE read_time > NOW() - INTERVAL '7 days';

-- =============================================
-- 10. 自动回复有效条件索引 (im_auto_reply_setting)
-- =============================================

-- 启用的关键词回复条件索引
CREATE INDEX IF NOT EXISTS idx_auto_reply_enabled
ON im_auto_reply_setting(priority DESC)
WHERE del_flag = 0 AND is_open = 1;

-- =============================================
-- 11. 欢迎语有效条件索引 (im_auto_welcome)
-- =============================================

-- 用户启用的欢迎语条件索引
CREATE INDEX IF NOT EXISTS idx_auto_welcome_enabled
ON im_auto_welcome(user_id, create_time DESC)
WHERE del_flag = 0 AND is_open = 1;

-- =============================================
-- 12. 统计信息收集
-- =============================================

ANALYZE im_msg_content;
ANALYZE layim_users;
ANALYZE im_group_user;
ANALYZE im_sys_msg_content;
ANALYZE im_group;
ANALYZE im_attention_user;
ANALYZE im_topping_user;
ANALYZE im_msg_read_record;
ANALYZE im_auto_reply_setting;
ANALYZE im_auto_welcome;
