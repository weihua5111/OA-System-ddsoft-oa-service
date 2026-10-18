-- P0-1: 添加消息状态机和撤回功能支持
-- 执行时间: 2026-09-12
-- 目的: 实现完整的消息状态机（SENDING/SENT/DELIVERED/READ）和消息撤回功能

-- ========== 1. 创建消息状态表 ==========
-- 用于记录消息的状态变化历史，支持状态查询和审计
CREATE TABLE IF NOT EXISTS "public"."im_message_state" (
  "id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "msg_id" varchar(64) COLLATE "pg_catalog"."default" NOT NULL,
  "state" varchar(20) COLLATE "pg_catalog"."default" NOT NULL,
  "state_time" timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  "device_id" varchar(128) COLLATE "pg_catalog"."default",
  "user_id" int8,
  "instance_id" varchar(32) COLLATE "pg_catalog"."default",
  "extra_data" text COLLATE "pg_catalog"."default",
  "create_time" timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY ("id")
);

-- 添加表注释
COMMENT ON TABLE "public"."im_message_state" IS '消息状态表 - 记录消息的状态变化历史';
COMMENT ON COLUMN "public"."im_message_state"."id" IS '主键ID';
COMMENT ON COLUMN "public"."im_message_state"."msg_id" IS '消息ID';
COMMENT ON COLUMN "public"."im_message_state"."state" IS '状态类型: SENDING-发送中, SENT-已发送, DELIVERED-已送达, READ-已读';
COMMENT ON COLUMN "public"."im_message_state"."state_time" IS '状态时间';
COMMENT ON COLUMN "public"."im_message_state"."device_id" IS '设备ID (可选)';
COMMENT ON COLUMN "public"."im_message_state"."user_id" IS '用户ID (可选)';
COMMENT ON COLUMN "public"."im_message_state"."instance_id" IS '实例ID (多实例部署时记录)';
COMMENT ON COLUMN "public"."im_message_state"."extra_data" IS '扩展数据 (JSON格式)';

-- 创建索引以提高查询性能
CREATE INDEX IF NOT EXISTS "idx_im_message_state_msg_id" ON "public"."im_message_state" ("msg_id");
CREATE INDEX IF NOT EXISTS "idx_im_message_state_state" ON "public"."im_message_state" ("state");
CREATE INDEX IF NOT EXISTS "idx_im_message_state_state_time" ON "public"."im_message_state" ("state_time" DESC);
CREATE INDEX IF NOT EXISTS "idx_im_message_state_user_device" ON "public"."im_message_state" ("user_id", "device_id");

-- ========== 2. 为 im_message 表添加撤回相关字段 ==========
-- 添加撤回时间字段
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "withdraw_time" timestamp(6);

COMMENT ON COLUMN "public"."im_message"."withdraw_time" IS '撤回时间 - 消息被撤回的时间戳';

-- 添加撤回操作人字段
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "withdraw_user_id" int8;

COMMENT ON COLUMN "public"."im_message"."withdraw_user_id" IS '撤回操作人ID - 执行撤回操作的用户ID';

-- 添加撤回原因字段（可选）
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "withdraw_reason" varchar(256) COLLATE "pg_catalog"."default";

COMMENT ON COLUMN "public"."im_message"."withdraw_reason" IS '撤回原因 - 撤回时的原因说明（可选）';

-- ========== 3. 为 im_message 表添加已读统计字段 ==========
-- 添加已读人数字段
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "read_count" int4 DEFAULT 0;

COMMENT ON COLUMN "public"."im_message"."read_count" IS '已读人数 - 该消息已被多少人已读';

-- 添加已读用户ID列表字段（使用JSON数组存储）
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "read_user_ids" text COLLATE "pg_catalog"."default";

COMMENT ON COLUMN "public"."im_message"."read_user_ids" IS '已读用户ID列表 - JSON数组格式，如 "[1,2,3]"';

-- 添加最后已读时间字段
ALTER TABLE "public"."im_message" 
ADD COLUMN IF NOT EXISTS "last_read_time" timestamp(6);

COMMENT ON COLUMN "public"."im_message"."last_read_time" IS '最后已读时间 - 该消息最后一次被已读的时间';

-- ========== 4. 创建撤回时间索引 ==========
-- 用于查询可撤回的消息（撤回时间窗口：2分钟内）
CREATE INDEX IF NOT EXISTS "idx_im_message_withdraw_time" ON "public"."im_message" ("withdraw_time") WHERE "withdraw_time" IS NOT NULL;

-- ========== 5. 创建已读统计索引 ==========
-- 用于查询用户的已读消息
CREATE INDEX IF NOT EXISTS "idx_im_message_read_count" ON "public"."im_message" ("read_count") WHERE "read_count" > 0;

-- ========== 6. 数据迁移 - 初始化现有消息状态 ==========
-- 为现有消息设置初始状态为 SENT（已发送）
-- 20261018 二次处理（N4-03）：WHERE 增补收敛守卫，避免重放把已读消息的
-- read_count / read_user_ids / last_read_time 重新清零覆盖；仅初始化"全部仍为默认值"的行。
UPDATE "public"."im_message"
SET "withdraw_time" = NULL,
    "withdraw_user_id" = NULL,
    "read_count" = 0,
    "read_user_ids" = '[]',
    "last_read_time" = NULL
WHERE "withdraw_time" IS NULL
  AND "withdraw_user_id" IS NULL
  AND COALESCE("read_count", 0) = 0
  AND ("read_user_ids" IS NULL OR "read_user_ids" = '[]')
  AND "last_read_time" IS NULL;

-- ========== 7. 性能优化建议 ==========
-- 建议定期清理历史状态数据，避免表过大
-- 建议保留最近30天的状态记录，超过30天的数据可以归档或删除

-- ========== 8. 权限设置 ==========
-- 确保应用用户有对 im_message_state 表的读写权限
-- GRANT SELECT, INSERT, UPDATE, DELETE ON TABLE "public"."im_message_state" TO your_app_user;
