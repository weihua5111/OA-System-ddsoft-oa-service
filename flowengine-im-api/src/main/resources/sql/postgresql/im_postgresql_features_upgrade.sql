-- ============================================================
-- FlowEngine IM模块 PostgreSQL 特性升级表结构
-- ============================================================
-- 版本: v1.0
-- 日期: 2026-04-06
-- 编制人: FlowEngine AI
-- 说明: 使用 PostgreSQL 特有类型优化表结构
-- 配合规范: tongyong/Java后台开发约束Skill.md 附录B
-- ============================================================

-- ============================================================
-- 1. 消息内容表（im_msg_content）升级
-- 使用 TIMESTAMP WITH TIME ZONE + JSONB
-- ============================================================
-- 升级消息内容表，添加 PostgreSQL 特有字段
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_msg_content' AND column_name = 'extra_data') THEN
        ALTER TABLE im_msg_content
            ADD COLUMN extra_data JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_msg_content' AND column_name = 'msg_type') THEN
        ALTER TABLE im_msg_content
            ADD COLUMN msg_type VARCHAR(20) DEFAULT 'text'::VARCHAR;
    END IF;
END $$;

COMMENT ON COLUMN im_msg_content.extra_data IS '消息扩展数据（JSONB格式）';
COMMENT ON COLUMN im_msg_content.msg_type IS '消息类型：text-文本，image-图片，file-文件，audio-语音，video-视频';

-- 创建 JSONB 索引
CREATE INDEX IF NOT EXISTS idx_im_msg_content_extra_data
ON im_msg_content USING GIN (extra_data);

-- ============================================================
-- 2. 会话表（layim_users）升级
-- 使用 TIMESTAMP WITH TIME ZONE
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'layim_users' AND column_name = 'session_extra') THEN
        ALTER TABLE layim_users
            ADD COLUMN session_extra JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'layim_users' AND column_name = 'last_msg_preview') THEN
        ALTER TABLE layim_users
            ADD COLUMN last_msg_preview VARCHAR(100) DEFAULT ''::VARCHAR;
    END IF;
END $$;

COMMENT ON COLUMN layim_users.session_extra IS '会话扩展数据（JSONB格式）';
COMMENT ON COLUMN layim_users.last_msg_preview IS '最后消息预览';

-- ============================================================
-- 3. 群组表（im_group）升级
-- 使用 JSONB 存储应用列表
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_group' AND column_name = 'group_settings') THEN
        ALTER TABLE im_group
            ADD COLUMN group_settings JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   AND table_name = 'im_group' AND column_name = 'group_stats') THEN
        ALTER TABLE im_group
            ADD COLUMN group_stats JSONB DEFAULT '{"member_count":0,"msg_count":0}'::JSONB;
    END IF;

    -- 删除旧的 apps 字段（如果存在且不是 JSONB 类型）
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_group' AND column_name = 'apps'
               AND data_type != 'jsonb') THEN
        -- 将 apps 迁移到 group_settings
        EXECUTE 'UPDATE im_group SET group_settings = group_settings || jsonb_build_object(''apps'', apps::TEXT) WHERE apps IS NOT NULL';
        -- 删除旧字段
        ALTER TABLE im_group DROP COLUMN IF EXISTS apps;
    END IF;

    -- 删除旧的 app_list_json 字段
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_group' AND column_name = 'app_list_json') THEN
        ALTER TABLE im_group DROP COLUMN IF EXISTS app_list_json;
    END IF;
END $$;

COMMENT ON COLUMN im_group.group_settings IS '群组设置（JSONB格式）：禁言、邀请权限等';
COMMENT ON COLUMN im_group.group_stats IS '群组统计（JSONB格式）：成员数、消息数等';

-- 创建 JSONB 索引
CREATE INDEX IF NOT EXISTS idx_im_group_settings
ON im_group USING GIN (group_settings);

-- ============================================================
-- 4. 群组成员表（im_group_user）升级
-- 使用数组类型存储成员角色
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_group_user' AND column_name = 'user_roles') THEN
        ALTER TABLE im_group_user
            ADD COLUMN user_roles TEXT[] DEFAULT '{}'::TEXT[];
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_group_user' AND column_name = 'join_source') THEN
        ALTER TABLE im_group_user
            ADD COLUMN join_source VARCHAR(20) DEFAULT 'invite'::VARCHAR;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_group_user' AND column_name = 'member_stats') THEN
        ALTER TABLE im_group_user
            ADD COLUMN member_stats JSONB DEFAULT '{"msg_count":0,"last_active":null}'::JSONB;
    END IF;
END $$;

COMMENT ON COLUMN im_group_user.user_roles IS '用户角色数组：owner-群主，admin-管理员，member-普通成员';
COMMENT ON COLUMN im_group_user.join_source IS '加入来源：invite-邀请，qrcode-二维码，search-搜索';
COMMENT ON COLUMN im_group_user.member_stats IS '成员统计（JSONB格式）：发言数、最后活跃时间';

-- 创建数组索引
CREATE INDEX IF NOT EXISTS idx_im_group_user_roles
ON im_group_user USING GIN (user_roles);

-- ============================================================
-- 5. 消息已读记录表（im_msg_read_record）升级
-- 使用 BIGSERIAL 主键
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_msg_read_record' AND column_name = 'read_extra') THEN
        ALTER TABLE im_msg_read_record
            ADD COLUMN read_extra JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_msg_read_record' AND column_name = 'read_type') THEN
        ALTER TABLE im_msg_read_record
            ADD COLUMN read_type VARCHAR(20) DEFAULT 'single'::VARCHAR;
    END IF;
END $$;

COMMENT ON COLUMN im_msg_read_record.read_extra IS '阅读扩展数据（JSONB格式）';
COMMENT ON COLUMN im_msg_read_record.read_type IS '阅读类型：single-单条阅读，batch-批量阅读';

-- 创建序列（如果主键不是 BIGSERIAL）
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_sequences WHERE sequencename = 'seq_im_msg_read_record') THEN
        CREATE SEQUENCE seq_im_msg_read_record START WITH 1 INCREMENT BY 1;
    END IF;
END $$;

-- ============================================================
-- 6. 热点缓存表（im_hotspot_cache）升级
-- 使用 JSONB 存储访问历史
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_hotspot_cache' AND column_name = 'cache_metadata') THEN
        ALTER TABLE im_hotspot_cache
            ADD COLUMN cache_metadata JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_hotspot_cache' AND column_name = 'hit_users') THEN
        ALTER TABLE im_hotspot_cache
            ADD COLUMN hit_users TEXT[] DEFAULT '{}'::TEXT[];
    END IF;
END $$;

COMMENT ON COLUMN im_hotspot_cache.cache_metadata IS '缓存元数据（JSONB格式）：版本、标签等';
COMMENT ON COLUMN im_hotspot_cache.hit_users IS '访问用户ID数组（最近N个）';

-- ============================================================
-- 7. 搜索历史表（im_message_search_history）升级
-- 使用全文搜索支持
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_message_search_history' AND column_name = 'search_fts') THEN
        ALTER TABLE im_message_search_history
            ADD COLUMN search_fts TSVECTOR;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_message_search_history' AND column_name = 'search_filters') THEN
        ALTER TABLE im_message_search_history
            ADD COLUMN search_filters JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

-- 创建全文搜索索引
CREATE INDEX IF NOT EXISTS idx_im_message_search_fts
ON im_message_search_history USING GIN (search_fts);

-- 创建触发器自动更新全文搜索向量
CREATE OR REPLACE FUNCTION fn_update_search_fts()
RETURNS TRIGGER AS $$
BEGIN
    NEW.search_fts := to_tsvector('simple', COALESCE(NEW.search_keyword, ''));
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_im_message_search_fts ON im_message_search_history;
CREATE TRIGGER trg_im_message_search_fts
    BEFORE INSERT OR UPDATE ON im_message_search_history
    FOR EACH ROW EXECUTE FUNCTION fn_update_search_fts();

COMMENT ON COLUMN im_message_search_history.search_fts IS '搜索关键词全文搜索向量';
COMMENT ON COLUMN im_message_search_history.search_filters IS '搜索过滤器（JSONB格式）';

-- ============================================================
-- 8. 自动回复内容表（im_reply_content）升级
-- 使用 JSONB 存储扩展数据
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_reply_content' AND column_name = 'reply_config') THEN
        ALTER TABLE im_reply_content
            ADD COLUMN reply_config JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_reply_content' AND column_name = 'trigger_keywords') THEN
        ALTER TABLE im_reply_content
            ADD COLUMN trigger_keywords TEXT[] DEFAULT '{}'::TEXT[];
    END IF;
END $$;

COMMENT ON COLUMN im_reply_content.reply_config IS '回复配置（JSONB格式）：响应延迟、随机回复等';
COMMENT ON COLUMN im_reply_content.trigger_keywords IS '触发关键词数组';

-- 创建数组索引
CREATE INDEX IF NOT EXISTS idx_im_reply_content_keywords
ON im_reply_content USING GIN (trigger_keywords);

-- ============================================================
-- 9. 评价记录表（im_reply_rating）升级
-- 使用 JSONB 存储评分详情
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_reply_rating' AND column_name = 'rating_details') THEN
        ALTER TABLE im_reply_rating
            ADD COLUMN rating_details JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

COMMENT ON COLUMN im_reply_rating.rating_details IS '评价详情（JSONB格式）：评分维度、标签等';

-- ============================================================
-- 10. 会话密钥表（im_session_key）升级
-- 使用数组类型存储支持的算法
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_session_key' AND column_name = 'supported_algos') THEN
        ALTER TABLE im_session_key
            ADD COLUMN supported_algos TEXT[] DEFAULT '{RSA}'::TEXT[];
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_session_key' AND column_name = 'key_metadata') THEN
        ALTER TABLE im_session_key
            ADD COLUMN key_metadata JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

COMMENT ON COLUMN im_session_key.supported_algos IS '支持的加密算法数组：RSA、AES、ChaCha20';
COMMENT ON COLUMN im_session_key.key_metadata IS '密钥元数据（JSONB格式）：密钥长度、生成时间等';

-- ============================================================
-- 11. 小助手设置表（im_assistant_setting）升级
-- 使用 JSONB 存储复杂配置
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_assistant_setting' AND column_name = 'appearance_config') THEN
        ALTER TABLE im_assistant_setting
            ADD COLUMN appearance_config JSONB DEFAULT '{}'::JSONB;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_assistant_setting' AND column_name = 'behavior_config') THEN
        ALTER TABLE im_assistant_setting
            ADD COLUMN behavior_config JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

-- 将分散的字段迁移到 JSONB 配置
DO $$
BEGIN
    -- 迁移背景颜色配置
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_assistant_setting' AND column_name = 'background_colour') THEN
        EXECUTE 'UPDATE im_assistant_setting SET appearance_config = appearance_config || jsonb_build_object(''background_colour'', background_colour) WHERE background_colour IS NOT NULL';
    END IF;

    -- 迁移气泡配置
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_assistant_setting' AND column_name = 'left_bubble_colour') THEN
        EXECUTE 'UPDATE im_assistant_setting SET appearance_config = appearance_config || jsonb_build_object(''left_bubble_colour'', left_bubble_colour, ''left_bubble_characters'', left_bubble_characters, ''right_bubble_colour'', right_bubble_colour, ''right_bubble_characters'', right_bubble_characters) WHERE left_bubble_colour IS NOT NULL';
    END IF;
END $$;

COMMENT ON COLUMN im_assistant_setting.appearance_config IS '外观配置（JSONB格式）：背景色、气泡样式等';
COMMENT ON COLUMN im_assistant_setting.behavior_config IS '行为配置（JSONB格式）：响应延迟、自动回复等';

-- ============================================================
-- 12. 同步记录表（im_sync_record）升级
-- 使用 JSONB 存储同步状态
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_sync_record' AND column_name = 'sync_state') THEN
        ALTER TABLE im_sync_record
            ADD COLUMN sync_state JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

COMMENT ON COLUMN im_sync_record.sync_state IS '同步状态（JSONB格式）：进度、错误信息等';

-- ============================================================
-- 13. 同步设备表（im_sync_device）升级
-- 使用 JSONB 存储设备信息
-- ============================================================
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_name = 'im_sync_device' AND column_name = 'device_info') THEN
        ALTER TABLE im_sync_device
            ADD COLUMN device_info JSONB DEFAULT '{}'::JSONB;
    END IF;
END $$;

COMMENT ON COLUMN im_sync_device.device_info IS '设备信息（JSONB格式）：系统版本、App版本等';

-- ============================================================
-- 14. 关注用户表（im_attention_user）升级
-- 使用 TIMESTAMP WITH TIME ZONE
-- ============================================================
DO $$
BEGIN
    -- 确保时间字段使用 TIMESTAMP WITH TIME ZONE
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_attention_user'
               AND column_name = 'create_date'
               AND data_type = 'timestamp without time zone') THEN
        -- 创建新字段
        ALTER TABLE im_attention_user ADD COLUMN create_date_tz TIMESTAMP WITH TIME ZONE;
        -- 迁移数据
        EXECUTE 'UPDATE im_attention_user SET create_date_tz = create_date::TIMESTAMP WITH TIME ZONE WHERE create_date IS NOT NULL';
        -- 删除旧字段
        ALTER TABLE im_attention_user DROP COLUMN create_date;
        -- 重命名新字段
        ALTER TABLE im_attention_user RENAME COLUMN create_date_tz TO create_date;
    END IF;
END $$;

-- ============================================================
-- 15. 置顶会话表（im_topping_user）升级
-- 使用 TIMESTAMP WITH TIME ZONE
-- ============================================================
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_name = 'im_topping_user'
               AND column_name = 'create_date'
               AND data_type = 'timestamp without time zone') THEN
        ALTER TABLE im_topping_user ADD COLUMN create_date_tz TIMESTAMP WITH TIME ZONE;
        EXECUTE 'UPDATE im_topping_user SET create_date_tz = create_date::TIMESTAMP WITH TIME ZONE WHERE create_date IS NOT NULL';
        ALTER TABLE im_topping_user DROP COLUMN create_date;
        ALTER TABLE im_topping_user RENAME COLUMN create_date_tz TO create_date;
    END IF;
END $$;

-- ============================================================
-- 16. 分析统计信息收集
-- ============================================================

ANALYZE im_msg_content;
ANALYZE layim_users;
ANALYZE im_group;
ANALYZE im_group_user;
ANALYZE im_msg_read_record;
ANALYZE im_hotspot_cache;
ANALYZE im_message_search_history;
ANALYZE im_reply_content;
ANALYZE im_reply_rating;
ANALYZE im_session_key;
ANALYZE im_assistant_setting;
ANALYZE im_sync_record;
ANALYZE im_sync_device;
ANALYZE im_attention_user;
ANALYZE im_topping_user;
