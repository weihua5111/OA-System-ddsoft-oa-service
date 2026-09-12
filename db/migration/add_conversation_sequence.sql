-- P2-17: 添加会话级序列号字段，用于保证消息顺序和缺口检测
-- 执行时间: 2026-09-12

-- 为 im_message 表添加 conversation_seq 字段
ALTER TABLE "public"."im_message" 
ADD COLUMN "conversation_seq" BIGINT DEFAULT 0;

-- 添加注释
COMMENT ON COLUMN "public"."im_message"."conversation_seq" IS '会话级序列号，用于保证消息顺序和缺口检测';

-- 为每个会话创建序列号索引，提高查询性能
CREATE INDEX "idx_im_message_session_seq" ON "public"."im_message" ("session_id", "conversation_seq");

-- 为序列号创建唯一约束，防止同一会话内序列号重复
CREATE UNIQUE INDEX "uk_im_message_session_seq" ON "public"."im_message" ("session_id", "conversation_seq") WHERE "del_flag" = '0';
