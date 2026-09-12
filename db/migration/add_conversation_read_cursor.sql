-- Sprint C: 添加会话读游标支持
-- 执行时间: 2026-09-12

-- 创建会话读游标表
CREATE TABLE "public"."im_conversation_read_cursor" (
  "id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "user_id" int8 NOT NULL,
  "session_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "conversation_seq" BIGINT NOT NULL DEFAULT 0,
  "msg_id" varchar(64) COLLATE "pg_catalog"."default",
  "last_read_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);

-- 添加注释
COMMENT ON TABLE "public"."im_conversation_read_cursor" IS '会话读游标表';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."id" IS '主键ID';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."user_id" IS '用户ID';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."session_id" IS '会话ID';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."conversation_seq" IS '会话序列号(读到的最新消息序列号)';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."msg_id" IS '读到的最新消息ID';
COMMENT ON COLUMN "public"."im_conversation_read_cursor"."last_read_time" IS '最后读取时间';

-- 创建索引
CREATE INDEX "idx_conversation_read_cursor_user_session" ON "public"."im_conversation_read_cursor" ("user_id", "session_id");
CREATE UNIQUE INDEX "uk_conversation_read_cursor_user_session" ON "public"."im_conversation_read_cursor" ("user_id", "session_id");
