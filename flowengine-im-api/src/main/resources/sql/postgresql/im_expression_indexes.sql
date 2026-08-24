-- =============================================
-- IM模块 PostgreSQL 表达式索引设计
-- 创建日期: 2026-04-06
-- 说明: 优化特殊查询场景，如全文搜索、时间分组等
-- 配合规范: 07-高性能与高并发规范.md 7.3节
-- =============================================

-- =============================================
-- 1. 消息内容全文搜索索引 (im_msg_content)
-- =============================================

-- 启用 pg_trgm 扩展（如果未启用）
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- 消息内容模糊搜索索引（支持前后模糊匹配）
CREATE INDEX IF NOT EXISTS idx_msg_content_trgm
ON im_msg_content USING gin (content gin_trgm_ops);

-- 私聊消息全文搜索索引
CREATE INDEX IF NOT EXISTS idx_msg_content_fts_friend
ON im_msg_content USING gin (to_tsvector('simple', content))
WHERE type = 'friend';

-- 群聊消息全文搜索索引
CREATE INDEX IF NOT EXISTS idx_msg_content_fts_group
ON im_msg_content USING gin (to_tsvector('simple', content))
WHERE type = 'group';

-- =============================================
-- 2. 时间戳表达式索引 (im_msg_content)
-- =============================================

-- 按小时分组查询索引
CREATE INDEX IF NOT EXISTS idx_msg_content_hour_friend
ON im_msg_content(to_user_id, date_trunc('hour', create_date));

CREATE INDEX IF NOT EXISTS idx_msg_content_hour_group
ON im_msg_content(msg_source_id, date_trunc('hour', create_date));

-- 按天分组查询索引
CREATE INDEX IF NOT EXISTS idx_msg_content_day_friend
ON im_msg_content(to_user_id, date_trunc('day', create_date));

CREATE INDEX IF NOT EXISTS idx_msg_content_day_group
ON im_msg_content(msg_source_id, date_trunc('day', create_date));

-- =============================================
-- 3. 会话时间表达式索引 (layim_users)
-- =============================================

-- 按天分组查询会话索引
CREATE INDEX IF NOT EXISTS idx_layim_user_day
ON layim_users(user_id, date_trunc('day', last_chat_time));

-- 按周分组查询会话索引
CREATE INDEX IF NOT EXISTS idx_layim_user_week
ON layim_users(user_id, date_trunc('week', last_chat_time));

-- =============================================
-- 4. 系统消息时间表达式索引 (im_sys_msg_content)
-- =============================================

-- 按天分组查询系统消息索引
CREATE INDEX IF NOT EXISTS idx_sys_msg_day
ON im_sys_msg_content(to_user_id, date_trunc('day', timestamp));

-- 按月分组查询系统消息索引
CREATE INDEX IF NOT EXISTS idx_sys_msg_month
ON im_sys_msg_content(to_user_id, date_trunc('month', timestamp));

-- =============================================
-- 5. 群组时间表达式索引 (im_group)
-- =============================================

-- 按月创建群组索引
CREATE INDEX IF NOT EXISTS idx_group_month
ON im_group(date_trunc('month', create_time));

-- =============================================
-- 6. 群组成员时间表达式索引 (im_group_user)
-- =============================================

-- 按月加入群组索引
CREATE INDEX IF NOT EXISTS idx_group_user_month
ON im_group_user(user_id, date_trunc('month', create_date));

-- =============================================
-- 7. JSONB 字段索引 (im_group - app_list_json)
-- =============================================

-- 群组应用列表 JSONB 索引
CREATE INDEX IF NOT EXISTS idx_group_app_list_jsonb
ON im_group USING gin (app_list_json);

-- =============================================
-- 8. 自动回复关键词表达式索引 (im_auto_reply_setting)
-- =============================================

-- 关键词长度表达式索引（优化短关键词查询）
CREATE INDEX IF NOT EXISTS idx_auto_reply_keyword_len
ON im_auto_reply_setting(length(keyword), priority DESC)
WHERE del_flag = 0 AND is_open = 1;

-- 关键词前缀匹配索引（支持左前缀查询）
CREATE INDEX IF NOT EXISTS idx_auto_reply_keyword_prefix
ON im_auto_reply_setting(keyword varchar_pattern_ops, priority DESC)
WHERE del_flag = 0 AND is_open = 1;

-- =============================================
-- 9. 群号表达式索引 (im_group)
-- =============================================

-- 群号数字部分索引（支持纯数字群号查询）
CREATE INDEX IF NOT EXISTS idx_group_num_numeric
ON im_group(tenant_id, (regexp_replace(group_num, '\D', '', 'g')::BIGINT))
WHERE del_flag = 0;

-- =============================================
-- 10. 消息时间戳 Unix 时间戳索引 (im_msg_content)
-- =============================================

-- Unix 时间戳索引（用于时间范围查询）
CREATE INDEX IF NOT EXISTS idx_msg_content_unix_friend
ON im_msg_content(to_user_id, EXTRACT(EPOCH FROM create_date)::BIGINT);

CREATE INDEX IF NOT EXISTS idx_msg_content_unix_group
ON im_msg_content(msg_source_id, EXTRACT(EPOCH FROM create_date)::BIGINT);

-- =============================================
-- 11. 统计信息收集
-- =============================================

ANALYZE im_msg_content;
ANALYZE layim_users;
ANALYZE im_sys_msg_content;
ANALYZE im_group;
ANALYZE im_group_user;
ANALYZE im_auto_reply_setting;
