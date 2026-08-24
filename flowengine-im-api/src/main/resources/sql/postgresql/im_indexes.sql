-- ============================================================
-- FlowEngine IM模块 索引脚本（PostgreSQL）
-- 对照 flowengine-im.sql + im_tables.sql 中实际存在的表和字段
-- ============================================================
--
-- 【重要】索引分层说明：
-- 本文件为基础索引（Basic Indexes），提供核心查询字段的索引支持。
--
-- 请按以下顺序执行专业索引文件以获得最佳性能：
--
-- 1. im_covering_indexes.sql  - 覆盖索引（Covering Indexes）
--    作用：减少回表查询，将常用查询字段直接包含在索引中
--    适用场景：高频列表查询、详情查询
--
-- 2. im_conditional_indexes.sql - 条件索引（Partial Indexes）
--    作用：只索引热点数据，减少索引体积
--    适用场景：未读消息、活跃会话、未禁言成员等
--
-- 3. im_expression_indexes.sql  - 表达式索引（Expression Indexes）
--    作用：优化特殊查询场景，如全文搜索、时间分组
--    适用场景：模糊搜索、时间范围统计、JSONB查询
--
-- 执行顺序：im_indexes.sql -> im_covering_indexes.sql -> im_conditional_indexes.sql -> im_expression_indexes.sql
--
-- 配合规范：07-高性能与高并发规范.md 7.3节
-- ============================================================

-- -------------------- 1. im_msg_content --------------------
-- 字段：msg_id, from_id, to_user_id, msg_source_id, type, content,
--       content_type, timestamp, read_state, msg_receive_type,
--       msg_source_type, is_show, create_date
-- 已有索引：idx_im_msg_from_id, idx_im_msg_to_user_id, idx_im_msg_source,
--          idx_im_msg_timestamp, idx_im_msg_read_state（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_msg_content_from_id ON im_msg_content(from_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_to_user_id ON im_msg_content(to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_create_date ON im_msg_content(create_date DESC);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_type ON im_msg_content(type);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_read_state ON im_msg_content(read_state);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_to_user_read ON im_msg_content(to_user_id, read_state);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_from_to_time ON im_msg_content(from_id, to_user_id, create_date DESC);
CREATE INDEX IF NOT EXISTS idx_im_msg_content_session ON im_msg_content(to_user_id, from_id, create_date DESC);

-- -------------------- 2. im_sys_msg_content --------------------
-- 字段：msg_id, user_id, to_user_id, title_id, title, content, content_url,
--       content_type, timestamp, read_state, msg_receive_type, log_id
-- 已有索引：idx_im_sys_to_user_id, idx_im_sys_read（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_sys_message_to_user_id ON im_sys_msg_content(to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_read_state ON im_sys_msg_content(read_state);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_user_unread ON im_sys_msg_content(to_user_id, read_state);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_timestamp ON im_sys_msg_content(timestamp DESC);

-- -------------------- 3. layim_users (聊天会话表) --------------------
-- 注意：表名为 layim_users，不是 im_chat_session
-- 字段：id, user_id, user_name, user_photo, to_user_id, to_user_name,
--       to_user_photo, type, group_id, create_time, toping_time,
--       last_chat_time, is_top, un_read, not_disturb, duration,
--       im_user_mag_id, is_show
-- 已有索引：idx_layim_user_id, idx_layim_to_user, idx_layim_last_chat, idx_layim_top（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_layim_user_id ON layim_users(user_id);
CREATE INDEX IF NOT EXISTS idx_layim_to_user ON layim_users(user_id, to_user_id);
CREATE INDEX IF NOT EXISTS idx_layim_last_chat ON layim_users(last_chat_time DESC);
CREATE INDEX IF NOT EXISTS idx_layim_top ON layim_users(user_id, is_top);
CREATE INDEX IF NOT EXISTS idx_layim_user_time ON layim_users(user_id, last_chat_time DESC);
CREATE INDEX IF NOT EXISTS idx_layim_user_top_time ON layim_users(user_id, is_top DESC, last_chat_time DESC);
CREATE INDEX IF NOT EXISTS idx_layim_type ON layim_users(type);
CREATE INDEX IF NOT EXISTS idx_layim_not_disturb ON layim_users(user_id, not_disturb);
CREATE INDEX IF NOT EXISTS idx_layim_is_show ON layim_users(is_show);

-- -------------------- 4. im_group --------------------
-- 字段：group_id, group_name, group_avatar, group_num, create_user, create_time,
--       group_status, app_list_json, apps, start, tenant_id, del_flag
-- 无独立索引（在 flowengine-im.sql 表定义中无 CREATE INDEX 语句）
CREATE INDEX IF NOT EXISTS idx_im_group_create_user ON im_group(create_user);
CREATE INDEX IF NOT EXISTS idx_im_group_create_time ON im_group(create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_status ON im_group(group_status);
CREATE INDEX IF NOT EXISTS idx_im_group_del_flag ON im_group(del_flag);
CREATE INDEX IF NOT EXISTS idx_im_group_tenant ON im_group(tenant_id);

-- -------------------- 5. im_group_user --------------------
-- 字段：group_id, user_id, user_name, user_avatar, position, is_estoppel,
--       estoppel_time, estoppel_num, delete_type, create_date
-- 已有索引：idx_igroup_user_uid（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_group_user_group_id ON im_group_user(group_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_user_id ON im_group_user(user_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_group_user ON im_group_user(group_id, user_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_position ON im_group_user(group_id, position);
CREATE INDEX IF NOT EXISTS idx_im_group_user_estoppel ON im_group_user(group_id, is_estoppel);
CREATE INDEX IF NOT EXISTS idx_im_group_user_create_date ON im_group_user(create_date DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_user_delete ON im_group_user(group_id, delete_type);

-- -------------------- 6. im_topping_user (置顶会话表) --------------------
-- 字段：id, to_user_id, user_id, create_date, is_show, type
-- 已有索引：idx_topping_user_uid（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_topping_user_user_id ON im_topping_user(user_id);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_to_user ON im_topping_user(to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_type ON im_topping_user(type);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_is_show ON im_topping_user(is_show);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_create_date ON im_topping_user(create_date DESC);

-- -------------------- 7. im_attention_user --------------------
-- 字段：id, from_id, to_user_id, is_attention, create_date, is_show
-- 已有索引：idx_attention_from（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_attention_from_id ON im_attention_user(from_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_to_user_id ON im_attention_user(to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_user_attention ON im_attention_user(from_id, to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_create_date ON im_attention_user(create_date DESC);

-- -------------------- 8. im_assistant_setting --------------------
-- 字段：im_assistant_setting_id, name, background_image_type, background_image,
--       background_colour, left_bubble_colour, left_bubble_characters,
--       right_bubble_colour, right_bubble_characters, logo_image_address,
--       robot_image_address, reception_list, help, selected_app, selected_app_name,
--       origin_marking, is_open_column, column_id, is_history, is_no_login,
--       create_by, create_time, update_by, update_time, del_flag
-- 无独立索引
CREATE INDEX IF NOT EXISTS idx_im_assistant_name ON im_assistant_setting(name);
CREATE INDEX IF NOT EXISTS idx_im_assistant_create_by ON im_assistant_setting(create_by);
CREATE INDEX IF NOT EXISTS idx_im_assistant_create_time ON im_assistant_setting(create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_assistant_del_flag ON im_assistant_setting(del_flag);

-- -------------------- 9. im_auto_reply_setting --------------------
-- 字段：id, reply_type, keyword, keyword_logic, reply_content, reply_type2/3,
--       reply_content2/3, priority, is_open, match_mode, begin_time, end_time,
--       create_by, create_time, update_by, update_time, del_flag
-- 已有索引：idx_reply_keyword, idx_reply_open（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_keyword ON im_auto_reply_setting(keyword);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_open ON im_auto_reply_setting(is_open);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_match_mode ON im_auto_reply_setting(match_mode);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_create_by ON im_auto_reply_setting(create_by);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_del_flag ON im_auto_reply_setting(del_flag);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_priority ON im_auto_reply_setting(priority DESC);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_reply_type ON im_auto_reply_setting(reply_type);

-- -------------------- 10. im_auto_reply_log --------------------
-- 字段：id, user_id, from_user_id, question, reply_content, reply_id,
--       reply_type, create_time
-- 已有索引：idx_replylog_user, idx_replylog_time（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_log_user_id ON im_auto_reply_log(user_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_log_from_user ON im_auto_reply_log(from_user_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_log_reply_type ON im_auto_reply_log(reply_type);

-- -------------------- 11. im_auto_welcome --------------------
-- 字段：id, name, user_id, welcome_type, welcome_word, is_open,
--       create_by, create_time, update_by, update_time, del_flag
-- 已有索引：idx_welcome_user（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_id ON im_auto_welcome(user_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_type ON im_auto_welcome(welcome_type);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_open ON im_auto_welcome(is_open);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_del_flag ON im_auto_welcome(del_flag);

-- -------------------- 12. im_auto_welcome_user_log --------------------
-- 字段：id, welcome_id, user_id, welcome_user, welcome_word, create_time
-- 已有索引：idx_welcomelog_uid（flowengine-im.sql）
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_welcome_id ON im_auto_welcome_user_log(welcome_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_welcome_user ON im_auto_welcome_user_log(welcome_user);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_create_time ON im_auto_welcome_user_log(create_time DESC);

-- -------------------- 13. im_msg_read_record --------------------
-- 字段：id, msg_id, user_id, user_name, user_avatar, read_time
-- 消息已读记录表
DROP TABLE IF EXISTS im_msg_read_record CASCADE;
CREATE TABLE im_msg_read_record (
    id              BIGINT PRIMARY KEY,
    msg_id          BIGINT NOT NULL DEFAULT 0,
    user_id         BIGINT NOT NULL DEFAULT 0,
    user_name       VARCHAR(100) DEFAULT ''::VARCHAR,
    user_avatar     VARCHAR(500) DEFAULT ''::VARCHAR,
    read_time       TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    create_by       VARCHAR(64) DEFAULT ''::VARCHAR,
    create_time     TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

COMMENT ON TABLE im_msg_read_record IS '消息已读记录表';
COMMENT ON COLUMN im_msg_read_record.msg_id IS '消息ID';
COMMENT ON COLUMN im_msg_read_record.user_id IS '用户ID';
COMMENT ON COLUMN im_msg_read_record.read_time IS '阅读时间';

CREATE SEQUENCE IF NOT EXISTS seq_im_msg_read_record START WITH 1 INCREMENT BY 1;
ALTER TABLE im_msg_read_record ALTER COLUMN id SET DEFAULT nextval('seq_im_msg_read_record'::regclass);

CREATE INDEX IF NOT EXISTS idx_im_msg_read_record_user_id ON im_msg_read_record(user_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_read_record_msg_id ON im_msg_read_record(msg_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_read_record_user_msg ON im_msg_read_record(user_id, msg_id);
CREATE INDEX IF NOT EXISTS idx_im_msg_read_record_read_time ON im_msg_read_record(read_time DESC);

-- -------------------- 14. im_custom_list --------------------
-- 字段：custom_list_id, photo, list_name, custom_list_url, url_type,
--       url_content, authority_management, authority_management_content,
--       num, create_by, create_time, update_by, update_time, del_flag
-- 已在 im_tables.sql 中创建索引，此处防止重复
CREATE INDEX IF NOT EXISTS idx_im_custom_list_create_by ON im_custom_list(create_by);
CREATE INDEX IF NOT EXISTS idx_im_custom_list_del_flag ON im_custom_list(del_flag);

-- -------------------- 15. im_top_left_corner --------------------
-- 字段：left_corner_id, photo, left_corner_position, overall_arrangement,
--       left_corner_url, url_type, url_content, authority_management,
--       authority_management_content, num, create_by, create_time,
--       update_by, update_time, del_flag
-- 已在 im_tables.sql 中创建索引
CREATE INDEX IF NOT EXISTS idx_im_top_left_corner_create_by ON im_top_left_corner(create_by);
CREATE INDEX IF NOT EXISTS idx_im_top_left_corner_del_flag ON im_top_left_corner(del_flag);

-- -------------------- 16. im_reply_rating --------------------
-- 字段：rating_id, user_id, target_type, target_id, rating_type,
--       rating_content, create_by, create_time, update_by, update_time, del_flag
-- 已在 im_tables.sql 中创建索引
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_user_id ON im_reply_rating(user_id);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_target ON im_reply_rating(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_del_flag ON im_reply_rating(del_flag);

-- -------------------- 17. im_reply_content --------------------
-- 字段：content_id, assistant_id, content_title, content_body, content_type,
--       content_tags, content_category, priority, use_count, like_count,
--       dislike_count, is_enabled, create_by, create_time, update_by, update_time, del_flag
-- 已在 im_tables.sql 中创建索引
CREATE INDEX IF NOT EXISTS idx_im_reply_content_assistant_id ON im_reply_content(assistant_id);
CREATE INDEX IF NOT EXISTS idx_im_reply_content_category ON im_reply_content(content_category);
CREATE INDEX IF NOT EXISTS idx_im_reply_content_enabled ON im_reply_content(is_enabled);
CREATE INDEX IF NOT EXISTS idx_im_reply_content_del_flag ON im_reply_content(del_flag);

-- -------------------- 分析统计 --------------------
ANALYZE im_msg_content;
ANALYZE im_sys_msg_content;
ANALYZE layim_users;
ANALYZE im_group;
ANALYZE im_group_user;
ANALYZE im_topping_user;
ANALYZE im_attention_user;
ANALYZE im_assistant_setting;
ANALYZE im_auto_reply_setting;
ANALYZE im_auto_reply_log;
ANALYZE im_auto_welcome;
ANALYZE im_auto_welcome_user_log;
ANALYZE im_custom_list;
ANALYZE im_top_left_corner;
ANALYZE im_reply_rating;
ANALYZE im_reply_content;
-- im_msg_read_record 需先建表后再 ANALYZE
ANALYZE im_msg_read_record;
