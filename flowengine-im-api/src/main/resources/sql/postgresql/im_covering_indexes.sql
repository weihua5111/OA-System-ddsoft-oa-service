-- =============================================
-- IM模块 PostgreSQL 覆盖索引设计
-- 创建日期: 2026-04-06
-- 说明: 减少回表查询，提升查询性能
-- 配合规范: 07-高性能与高并发规范.md 7.3节
-- =============================================

-- =============================================
-- 1. 消息表覆盖索引 (im_msg_content)
-- =============================================

-- 私聊消息覆盖索引（支持按用户查询最近消息）
CREATE INDEX IF NOT EXISTS idx_msg_content_cover_friend
ON im_msg_content(to_user_id, create_date DESC)
INCLUDE (msg_id, from_id, content, content_type, read_state, is_show);

-- 群聊消息覆盖索引
CREATE INDEX IF NOT EXISTS idx_msg_content_cover_group
ON im_msg_content(msg_source_id, create_date DESC)
INCLUDE (msg_id, from_id, content, content_type, read_state, is_show);

-- 消息搜索覆盖索引（支持全文检索前的初步筛选）
CREATE INDEX IF NOT EXISTS idx_msg_content_cover_search
ON im_msg_content(is_show, content_type, create_date DESC)
INCLUDE (msg_id, from_id, to_user_id, content, msg_source_id);

-- 会话消息覆盖索引（支持按双方查询历史消息）
CREATE INDEX IF NOT EXISTS idx_msg_content_cover_session
ON im_msg_content(to_user_id, from_id, create_date DESC)
INCLUDE (msg_id, content, content_type, read_state);

-- =============================================
-- 2. 会话表覆盖索引 (layim_users)
-- =============================================

-- 会话列表覆盖索引（支持按用户查询会话列表，含置顶和排序）
CREATE INDEX IF NOT EXISTS idx_layim_user_cover_list
ON layim_users(user_id, is_top DESC, last_chat_time DESC)
INCLUDE (id, to_user_id, user_name, to_user_name, un_read, type, group_id, to_user_photo);

-- 会话未读覆盖索引（快速获取未读会话）
CREATE INDEX IF NOT EXISTS idx_layim_user_cover_unread
ON layim_users(user_id, last_chat_time DESC)
INCLUDE (id, to_user_id, un_read, type)
WHERE un_read > 0;

-- 会话详情覆盖索引（支持免回表获取会话基本信息）
CREATE INDEX IF NOT EXISTS idx_layim_user_cover_detail
ON layim_users(user_id, to_user_id)
INCLUDE (id, user_name, to_user_name, to_user_photo, type, group_id, last_chat_time, un_read);

-- =============================================
-- 3. 群组成员表覆盖索引 (im_group_user)
-- =============================================

-- 群成员列表覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_user_cover_list
ON im_group_user(group_id, delete_type, position)
INCLUDE (id, user_id, user_name, user_avatar, is_estoppel, create_date);

-- 用户所在群覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_user_cover_user
ON im_group_user(user_id, delete_type, create_date DESC)
INCLUDE (id, group_id, position, is_estoppel);

-- 非禁言成员覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_user_cover_active
ON im_group_user(group_id, create_date DESC)
INCLUDE (id, user_id, user_name, user_avatar)
WHERE delete_type = 0 AND is_estoppel = 0;

-- =============================================
-- 4. 系统消息表覆盖索引 (im_sys_msg_content)
-- =============================================

-- 系统消息覆盖索引
CREATE INDEX IF NOT EXISTS idx_sys_msg_cover_user
ON im_sys_msg_content(to_user_id, read_state, timestamp DESC)
INCLUDE (msg_id, title, content, content_type);

-- 系统消息未读覆盖索引
CREATE INDEX IF NOT EXISTS idx_sys_msg_cover_unread
ON im_sys_msg_content(to_user_id, timestamp DESC)
INCLUDE (msg_id, title, content, content_type)
WHERE read_state = 0;

-- =============================================
-- 5. 群组表覆盖索引 (im_group)
-- =============================================

-- 群组状态覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_cover_status
ON im_group(group_status, del_flag, create_time DESC)
INCLUDE (group_id, group_name, group_avatar, group_num, create_user);

-- 用户创建的群覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_cover_creator
ON im_group(create_user, del_flag, create_time DESC)
INCLUDE (group_id, group_name, group_status, group_num);

-- 群号查询覆盖索引
CREATE INDEX IF NOT EXISTS idx_group_cover_num
ON im_group(group_num, del_flag)
INCLUDE (group_id, group_name, group_avatar, group_status)
WHERE del_flag = 0;

-- =============================================
-- 6. 关注用户表覆盖索引 (im_attention_user)
-- =============================================

-- 用户关注列表覆盖索引
CREATE INDEX IF NOT EXISTS idx_attention_cover_from
ON im_attention_user(from_id, is_attention, create_date DESC)
INCLUDE (id, to_user_id, is_show);

-- 被关注列表覆盖索引
CREATE INDEX IF NOT EXISTS idx_attention_cover_to
ON im_attention_user(to_user_id, is_attention, create_date DESC)
INCLUDE (id, from_id, is_show);

-- =============================================
-- 7. 置顶会话表覆盖索引 (im_topping_user)
-- =============================================

-- 用户置顶列表覆盖索引
CREATE INDEX IF NOT EXISTS idx_topping_cover_user
ON im_topping_user(user_id, is_show, create_date DESC)
INCLUDE (id, to_user_id, type);

-- =============================================
-- 8. 消息已读记录表覆盖索引 (im_msg_read_record)
-- =============================================

-- 消息已读用户覆盖索引
CREATE INDEX IF NOT EXISTS idx_msg_read_cover_msg
ON im_msg_read_record(msg_id)
INCLUDE (id, user_id, user_name, read_time);

-- 用户已读消息覆盖索引
CREATE INDEX IF NOT EXISTS idx_msg_read_cover_user
ON im_msg_read_record(user_id, read_time DESC)
INCLUDE (id, msg_id, user_name);

-- =============================================
-- 9. 自动回复设置表覆盖索引 (im_auto_reply_setting)
-- =============================================

-- 关键词匹配覆盖索引
CREATE INDEX IF NOT EXISTS idx_auto_reply_cover_keyword
ON im_auto_reply_setting(keyword, match_mode, priority DESC)
INCLUDE (id, reply_content, reply_type, is_open)
WHERE del_flag = 0 AND is_open = 1;

-- =============================================
-- 10. 统计信息收集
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
