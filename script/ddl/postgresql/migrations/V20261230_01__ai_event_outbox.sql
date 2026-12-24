-- AI-Native 事件 Outbox：业务事务内写入、至少一次投递、按聚合有序
CREATE TABLE IF NOT EXISTS "ai_outbox_event" (
  "id" bigserial PRIMARY KEY,
  "event_id" uuid NOT NULL,
  "event_type" varchar(100) NOT NULL,
  "aggregate_type" varchar(100) NOT NULL,
  "aggregate_id" varchar(64) NOT NULL,
  "tenant_id" varchar(20) NOT NULL DEFAULT '000000',
  "partition_key" varchar(64) NOT NULL,
  "payload" jsonb NOT NULL,
  "status" varchar(20) NOT NULL DEFAULT 'PENDING',
  "retry_count" integer NOT NULL DEFAULT 0,
  "last_error" text,
  "created_at" timestamptz NOT NULL DEFAULT NOW(),
  "published_at" timestamptz,
  CONSTRAINT uk_ai_outbox_event_id UNIQUE ("event_id")
);

CREATE INDEX IF NOT EXISTS idx_ai_outbox_pending
  ON "ai_outbox_event" ("status", "id") WHERE "status" = 'PENDING';
CREATE INDEX IF NOT EXISTS idx_ai_outbox_partition
  ON "ai_outbox_event" ("partition_key", "id");
CREATE INDEX IF NOT EXISTS idx_ai_outbox_tenant
  ON "ai_outbox_event" ("tenant_id", "created_at");

COMMENT ON TABLE "ai_outbox_event" IS 'AI-Native 事件 Outbox 表';
COMMENT ON COLUMN "ai_outbox_event"."event_id" IS '事件唯一 ID，消费端幂等键';
COMMENT ON COLUMN "ai_outbox_event"."status" IS 'PENDING/PUBLISHED/FAILED';
COMMENT ON COLUMN "ai_outbox_event"."payload" IS '事件 JSON payload，符合 spec/schema/event 契约';