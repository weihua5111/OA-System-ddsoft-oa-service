-- ============================================================
-- FlowEngine IM 撤回时限配置升级脚本（PostgreSQL）
-- ============================================================
-- 版本: v1.0
-- 日期: 2026-05-10
-- 编制人: FlowEngine AI
-- 说明: 为 im_msg_content 表添加撤回时限配置字段
-- ============================================================

-- 为 im_msg_content 表添加撤回时限字段（秒，默认3天=259200秒）
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_msg_content') THEN
        -- 检查字段是否已存在
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'im_msg_content'
              AND column_name = 'recall_days'
        ) THEN
            ALTER TABLE im_msg_content ADD COLUMN recall_days INTEGER DEFAULT 259200;
            COMMENT ON COLUMN im_msg_content.recall_days IS '撤回时限（秒），默认259200秒（3天），发送消息时按用户设置写入';
            RAISE NOTICE 'im_msg_content.recall_days 字段添加成功';
        ELSE
            RAISE NOTICE 'im_msg_content.recall_days 字段已存在，跳过';
        END IF;

        -- 确保 msg_status 字段存在（用于标记撤回状态）
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'im_msg_content'
              AND column_name = 'msg_status'
        ) THEN
            ALTER TABLE im_msg_content ADD COLUMN msg_status VARCHAR(20) DEFAULT 'normal';
            COMMENT ON COLUMN im_msg_content.msg_status IS '消息状态：normal-正常，recalled-已撤回，deleted-已删除';
            RAISE NOTICE 'im_msg_content.msg_status 字段添加成功';
        ELSE
            RAISE NOTICE 'im_msg_content.msg_status 字段已存在，跳过';
        END IF;

        -- 确保 recall_time 字段存在
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'public'
              AND table_name = 'im_msg_content'
              AND column_name = 'recall_time'
        ) THEN
            ALTER TABLE im_msg_content ADD COLUMN recall_time TIMESTAMP WITH TIME ZONE;
            COMMENT ON COLUMN im_msg_content.recall_time IS '撤回时间';
            RAISE NOTICE 'im_msg_content.recall_time 字段添加成功';
        ELSE
            RAISE NOTICE 'im_msg_content.recall_time 字段已存在，跳过';
        END IF;
    ELSE
        RAISE NOTICE 'im_msg_content 表不存在，跳过本脚本';
    END IF;
END $$;

-- 为撤回时限字段创建索引（用于按时间范围查询可撤回消息）
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_msg_content') THEN
        -- 创建索引（如果不存在）
        CREATE INDEX IF NOT EXISTS idx_im_msg_content_recall_days
            ON im_msg_content(recall_days)
            WHERE recall_days IS NOT NULL;

        -- 创建索引（如果不存在）
        CREATE INDEX IF NOT EXISTS idx_im_msg_content_msg_status
            ON im_msg_content(msg_status)
            WHERE msg_status IS NOT NULL;
    END IF;
END $$;

-- 分析表以更新统计信息
DO $$
BEGIN
    IF EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'im_msg_content') THEN
        ANALYZE im_msg_content;
        RAISE NOTICE 'im_msg_content 表分析完成';
    END IF;
END $$;

-- ============================================================
-- 默认撤回时限配置值（秒）
-- ============================================================
-- 1分钟:   60
-- 5分钟:   300
-- 30分钟:  1800
-- 1小时:   3600
-- 12小时:  43200
-- 1天:     86400
-- 3天:     259200 (默认值)
-- 7天:     604800
-- 30天:    2592000
-- ============================================================
