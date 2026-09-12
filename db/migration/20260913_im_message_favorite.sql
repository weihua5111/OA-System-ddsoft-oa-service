-- P1-6: 消息收藏表
-- 执行时间: 2026-09-13
-- 说明: 收藏时快照消息摘要，消息删除后列表仍可展示

CREATE TABLE IF NOT EXISTS "public"."im_message_favorite" (
  "id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "user_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "msg_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "session_id" varchar(128) COLLATE "pg_catalog"."default",
  "session_type" varchar(16) COLLATE "pg_catalog"."default" DEFAULT 'friend',
  "session_name" varchar(256) COLLATE "pg_catalog"."default",
  "content" text COLLATE "pg_catalog"."default",
  "content_type" varchar(32) COLLATE "pg_catalog"."default",
  "sender_id" varchar(64) COLLATE "pg_catalog"."default",
  "sender_name" varchar(128) COLLATE "pg_catalog"."default",
  "sender_avatar" varchar(512) COLLATE "pg_catalog"."default",
  "remark" varchar(512) COLLATE "pg_catalog"."default",
  "favorite_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id"),
  CONSTRAINT "uk_im_fav_user_msg" UNIQUE ("user_id", "msg_id")
);

COMMENT ON TABLE "public"."im_message_favorite" IS 'IM消息收藏';
COMMENT ON COLUMN "public"."im_message_favorite"."user_id" IS '收藏用户ID';
COMMENT ON COLUMN "public"."im_message_favorite"."msg_id" IS '消息ID';
COMMENT ON COLUMN "public"."im_message_favorite"."session_id" IS '会话ID（私聊peer/群groupId或session_id）';
COMMENT ON COLUMN "public"."im_message_favorite"."session_type" IS 'friend/group';
COMMENT ON COLUMN "public"."im_message_favorite"."content" IS '收藏时消息内容快照';

CREATE INDEX IF NOT EXISTS "idx_im_fav_user_time"
  ON "public"."im_message_favorite" ("user_id", "favorite_time" DESC);
CREATE INDEX IF NOT EXISTS "idx_im_fav_msg_id"
  ON "public"."im_message_favorite" ("msg_id");
