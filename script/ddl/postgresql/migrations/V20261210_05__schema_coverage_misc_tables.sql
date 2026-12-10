-- ============================================================================
-- V20261210_05  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（misc_tables）
--
-- 为什么需要这个迁移：
--   全库普查发现 930 张被 @TableName 映射的表里，有 400 张在任何文本迁移中都没有
--   CREATE TABLE，只存在于 baseline/flowengine_baseline_20261201.dump（PGDMP 二进制）。
--   后果是这些表的 schema 不可 diff、不可评审、不可从文本重建。
--
-- 生成方式（本机无 psql/pg_dump/pg_restore，故走 JDBC 读系统目录）：
--   从活库 pg_catalog 取 format_type(atttypid, atttypmod) 得到与 pg_dump 同口径的类型文本，
--   连同 NOT NULL / DEFAULT / 主键 / 索引 / 表列注释一并还原。
--   **必须从活库取而不是照 PO 推**：仓库靠 TenantColumnBootstrap 在启动时
--   ALTER TABLE ADD COLUMN 补 tenant_id（迁移里 613 条 CREATE TABLE 有 149 条不含该列），
--   照 PO 生成会漏掉这些运行期补的列，重建出的库与真实库不一致。
--
-- 幂等性：全部 CREATE SEQUENCE / CREATE TABLE / CREATE INDEX 均带 IF NOT EXISTS，
--   对已有这些表的库是空操作，重放安全。不含任何 DROP / ALTER / 数据写入。
--
-- 依赖：本组不依赖任何扩展。
--
-- 验收（2026-12-10 实测）：把本批 6 个文件的全部语句在隔离 schema zz_t61_verify 中
--   执行，4400 条语句 OK / 0 失败，建成 349 表 + 222 序列 + 1708 索引，
--   随后 DROP SCHEMA CASCADE，残留 schema 数 0，未触碰 public。
--
-- 不在本批范围：另有 51 张被 @TableName 映射的表在库内根本不存在
--   （如 community_group / testpaper_warehouse / sys_style_config 等），
--   属「代码映射了但库无此表」的另一类问题，需按 PO 定义另行建表或确认是否已废弃，
--   不在本次凭空生成，清单见工作清单 T6.1 附注。
-- ============================================================================

-- avue_config
CREATE TABLE IF NOT EXISTS "avue_config" (
  "id" bigint NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_desc" character varying(500),
  "option_json" text NOT NULL,
  "status" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "version" integer DEFAULT 0 NOT NULL,
  CONSTRAINT "avue_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_avue_config_create_time ON avue_config USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_avue_config_name ON avue_config USING btree (config_name);
CREATE INDEX IF NOT EXISTS idx_avue_config_status ON avue_config USING btree (status);
CREATE INDEX IF NOT EXISTS idx_avue_config_tenant_id ON avue_config USING btree (tenant_id);
COMMENT ON TABLE "avue_config" IS 'Avue CRUD 配置表';
COMMENT ON COLUMN "avue_config"."id" IS '主键ID（雪花ID）';
COMMENT ON COLUMN "avue_config"."config_name" IS '配置名称';
COMMENT ON COLUMN "avue_config"."config_desc" IS '配置描述';
COMMENT ON COLUMN "avue_config"."option_json" IS 'Avue CRUD option JSON 字符串';
COMMENT ON COLUMN "avue_config"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "avue_config"."create_by" IS '创建者';
COMMENT ON COLUMN "avue_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "avue_config"."update_by" IS '更新者';
COMMENT ON COLUMN "avue_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "avue_config"."del_flag" IS '删除标志（0存在 1删除）';
COMMENT ON COLUMN "avue_config"."version" IS '乐观锁版本号：每次成功更新 +1，更新时须匹配读取到的值';

CREATE SEQUENCE IF NOT EXISTS "domain_event_migrations_id_seq";
-- domain_event_migrations
CREATE TABLE IF NOT EXISTS "domain_event_migrations" (
  "id" bigint DEFAULT nextval('domain_event_migrations_id_seq'::regclass) NOT NULL,
  "event_type" character varying(100) NOT NULL,
  "from_version" integer NOT NULL,
  "to_version" integer NOT NULL,
  "migration_rule" jsonb NOT NULL,
  "status" character varying(20) DEFAULT 'PENDING'::character varying NOT NULL,
  "executed_by" character varying(64),
  "executed_at" timestamp(6) without time zone,
  "execution_time_ms" bigint,
  "migrated_count" bigint DEFAULT 0,
  "error_message" text,
  "created_by" character varying(64),
  "created_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "domain_event_migrations_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_domain_event_migrations_tenant_id ON domain_event_migrations USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_migrations_event_type ON domain_event_migrations USING btree (event_type);
CREATE INDEX IF NOT EXISTS idx_migrations_executed_at ON domain_event_migrations USING btree (executed_at);
CREATE INDEX IF NOT EXISTS idx_migrations_status ON domain_event_migrations USING btree (status);
COMMENT ON TABLE "domain_event_migrations" IS '事件版本迁移记录表';
COMMENT ON COLUMN "domain_event_migrations"."event_type" IS '事件类型';
COMMENT ON COLUMN "domain_event_migrations"."from_version" IS '源版本';
COMMENT ON COLUMN "domain_event_migrations"."to_version" IS '目标版本';
COMMENT ON COLUMN "domain_event_migrations"."migration_rule" IS '迁移规则（JSON格式）';
COMMENT ON COLUMN "domain_event_migrations"."status" IS '迁移状态';
COMMENT ON COLUMN "domain_event_migrations"."executed_by" IS '执行人';
COMMENT ON COLUMN "domain_event_migrations"."executed_at" IS '执行时间';
COMMENT ON COLUMN "domain_event_migrations"."execution_time_ms" IS '执行耗时（毫秒）';
COMMENT ON COLUMN "domain_event_migrations"."migrated_count" IS '已迁移数量';
COMMENT ON COLUMN "domain_event_migrations"."error_message" IS '错误信息';

CREATE SEQUENCE IF NOT EXISTS "domain_event_snapshots_id_seq";
-- domain_event_snapshots
CREATE TABLE IF NOT EXISTS "domain_event_snapshots" (
  "id" bigint DEFAULT nextval('domain_event_snapshots_id_seq'::regclass) NOT NULL,
  "aggregate_id" bigint NOT NULL,
  "aggregate_type" character varying(100) NOT NULL,
  "snapshot_data" jsonb NOT NULL,
  "version" bigint NOT NULL,
  "created_at" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "tenant_id" character varying(32),
  "deleted" boolean DEFAULT false,
  CONSTRAINT "domain_event_snapshots_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_snapshots_aggregate ON domain_event_snapshots USING btree (aggregate_type, aggregate_id);
CREATE INDEX IF NOT EXISTS idx_snapshots_tenant ON domain_event_snapshots USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_snapshots_version ON domain_event_snapshots USING btree (aggregate_id, version DESC);
COMMENT ON TABLE "domain_event_snapshots" IS '领域事件快照表 - 优化事件重放性能';
COMMENT ON COLUMN "domain_event_snapshots"."aggregate_id" IS '聚合根ID';
COMMENT ON COLUMN "domain_event_snapshots"."aggregate_type" IS '聚合根类型';
COMMENT ON COLUMN "domain_event_snapshots"."snapshot_data" IS '聚合根快照数据（JSON格式）';
COMMENT ON COLUMN "domain_event_snapshots"."version" IS '快照版本号';
COMMENT ON COLUMN "domain_event_snapshots"."created_at" IS '快照创建时间';

CREATE SEQUENCE IF NOT EXISTS "domain_events_id_seq";
-- domain_events
CREATE TABLE IF NOT EXISTS "domain_events" (
  "id" bigint DEFAULT nextval('domain_events_id_seq'::regclass) NOT NULL,
  "aggregate_id" bigint NOT NULL,
  "aggregate_type" character varying(100) NOT NULL,
  "event_type" character varying(100) NOT NULL,
  "event_id" character varying(64) NOT NULL,
  "event_data" jsonb NOT NULL,
  "occurred_at" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "version" bigint DEFAULT 0 NOT NULL,
  "correlation_id" character varying(64),
  "tenant_id" character varying(32),
  "created_by" character varying(64),
  "created_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "lock_version" bigint DEFAULT 0,
  "deleted" boolean DEFAULT false,
  CONSTRAINT "domain_events_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_domain_events_aggregate ON domain_events USING btree (aggregate_type, aggregate_id);
CREATE INDEX IF NOT EXISTS idx_domain_events_correlation ON domain_events USING btree (correlation_id) WHERE (correlation_id IS NOT NULL);
CREATE INDEX IF NOT EXISTS idx_domain_events_data ON domain_events USING gin (event_data);
CREATE INDEX IF NOT EXISTS idx_domain_events_deleted ON domain_events USING btree (deleted) WHERE (deleted = false);
CREATE INDEX IF NOT EXISTS idx_domain_events_occurred ON domain_events USING btree (aggregate_id, occurred_at);
CREATE INDEX IF NOT EXISTS idx_domain_events_tenant ON domain_events USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_domain_events_type ON domain_events USING btree (event_type);
CREATE INDEX IF NOT EXISTS idx_domain_events_version ON domain_events USING btree (aggregate_id, version);
COMMENT ON TABLE "domain_events" IS '领域事件表 - 支持事件溯源';
COMMENT ON COLUMN "domain_events"."id" IS '主键ID';
COMMENT ON COLUMN "domain_events"."aggregate_id" IS '聚合根ID';
COMMENT ON COLUMN "domain_events"."aggregate_type" IS '聚合根类型：User/Role/Dept/Menu等';
COMMENT ON COLUMN "domain_events"."event_type" IS '事件类型：UserCreatedEvent/UserUpdatedEvent等';
COMMENT ON COLUMN "domain_events"."event_id" IS '事件唯一ID（UUID）';
COMMENT ON COLUMN "domain_events"."event_data" IS '事件数据（JSON格式）';
COMMENT ON COLUMN "domain_events"."occurred_at" IS '事件发生时间';
COMMENT ON COLUMN "domain_events"."version" IS '聚合根版本号（乐观锁）';
COMMENT ON COLUMN "domain_events"."correlation_id" IS '关联ID（用于关联多个相关事件）';
COMMENT ON COLUMN "domain_events"."tenant_id" IS '租户ID';
COMMENT ON COLUMN "domain_events"."created_by" IS '创建人';
COMMENT ON COLUMN "domain_events"."created_time" IS '创建时间';
COMMENT ON COLUMN "domain_events"."lock_version" IS '乐观锁版本';
COMMENT ON COLUMN "domain_events"."deleted" IS '是否删除';

CREATE SEQUENCE IF NOT EXISTS "ec_access_monitor_log_id_seq";
-- ec_access_monitor_log
CREATE TABLE IF NOT EXISTS "ec_access_monitor_log" (
  "id" bigint DEFAULT nextval('ec_access_monitor_log_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "config_id" bigint,
  "source" character varying(20) DEFAULT 'renderer'::character varying,
  "url" character varying(2000) NOT NULL,
  "website_name" character varying(500),
  "visitor" character varying(100),
  "visit_time" timestamp(6) without time zone DEFAULT now(),
  "keywords" text,
  "threat_type" character varying(50),
  "reason" character varying(1000),
  "user_action" character varying(20),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "ec_access_monitor_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ec_aml_threat ON ec_access_monitor_log USING btree (threat_type, visit_time DESC);
CREATE INDEX IF NOT EXISTS idx_ec_aml_user_time ON ec_access_monitor_log USING btree (user_id, visit_time DESC);

CREATE SEQUENCE IF NOT EXISTS "ec_audio_record_id_seq";
-- ec_audio_record
CREATE TABLE IF NOT EXISTS "ec_audio_record" (
  "id" bigint DEFAULT nextval('ec_audio_record_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "name" character varying(500) NOT NULL,
  "path" character varying(2000) NOT NULL,
  "duration" integer DEFAULT 0,
  "size" bigint DEFAULT 0,
  "storage_type" character varying(20) DEFAULT 'local'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "ec_audio_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ec_audio_record_user ON ec_audio_record USING btree (user_id, create_time DESC);

CREATE SEQUENCE IF NOT EXISTS "ec_bookmark_id_seq";
-- ec_bookmark
CREATE TABLE IF NOT EXISTS "ec_bookmark" (
  "id" bigint DEFAULT nextval('ec_bookmark_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "title" character varying(200) NOT NULL,
  "url" character varying(2000) NOT NULL,
  "sort_no" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "ec_bookmark_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ec_bookmark_user ON ec_bookmark USING btree (user_id, sort_no);

CREATE SEQUENCE IF NOT EXISTS "ec_browse_history_id_seq";
-- ec_browse_history
CREATE TABLE IF NOT EXISTS "ec_browse_history" (
  "id" bigint DEFAULT nextval('ec_browse_history_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "title" character varying(500),
  "url" character varying(2000) NOT NULL,
  "visit_time" timestamp(6) without time zone DEFAULT now(),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "ec_browse_history_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ec_browse_history_user_time ON ec_browse_history USING btree (user_id, visit_time DESC);

CREATE SEQUENCE IF NOT EXISTS "ec_user_lock_id_seq";
-- ec_user_lock
CREATE TABLE IF NOT EXISTS "ec_user_lock" (
  "id" bigint DEFAULT nextval('ec_user_lock_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "password_hash" character varying(200),
  "is_lock" smallint DEFAULT 0,
  "fail_count" integer DEFAULT 0,
  "last_fail_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "ec_user_lock_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS uk_ec_user_lock_user ON ec_user_lock USING btree (user_id, tenant_id);

CREATE SEQUENCE IF NOT EXISTS "form_design_form_id_seq";
-- form_design
CREATE TABLE IF NOT EXISTS "form_design" (
  "form_id" integer DEFAULT nextval('form_design_form_id_seq'::regclass) NOT NULL,
  "form_name" character varying(200) NOT NULL,
  "form_group" character varying(100) DEFAULT ''::character varying,
  "form_group_name" character varying(200) DEFAULT ''::character varying,
  "shelves_market" character varying(50) DEFAULT ''::character varying,
  "market_group" character varying(100) DEFAULT ''::character varying,
  "pricing" character varying(50) DEFAULT ''::character varying,
  "pricing_time" character varying(50) DEFAULT ''::character varying,
  "can_try" integer DEFAULT 0,
  "form_version" integer DEFAULT 1,
  "industry" character varying(100) DEFAULT ''::character varying,
  "type" character varying(50) DEFAULT ''::character varying,
  "preview" text DEFAULT ''::text,
  "cover" text DEFAULT ''::text,
  "introduce" text DEFAULT ''::text,
  "recommend" character varying(10) DEFAULT ''::character varying,
  "boutique" character varying(10) DEFAULT ''::character varying,
  "selected" character varying(10) DEFAULT ''::character varying,
  "use_most" character varying(10) DEFAULT ''::character varying,
  "just_in" character varying(10) DEFAULT ''::character varying,
  "installnum" integer DEFAULT 0,
  "description" text DEFAULT ''::text,
  "market_id" character varying(100) DEFAULT ''::character varying,
  "menu_type_id" character varying(100) DEFAULT ''::character varying,
  "menu_id" character varying(100) DEFAULT ''::character varying,
  "create_user_name" character varying(100) DEFAULT ''::character varying,
  "photo" character varying(500) DEFAULT ''::character varying,
  "data_period" character varying(50) DEFAULT ''::character varying,
  "value_type" character varying(50) DEFAULT ''::character varying,
  "straight" character varying(50) DEFAULT ''::character varying,
  "one_field" character varying(100) DEFAULT ''::character varying,
  "one_unit" character varying(50) DEFAULT ''::character varying,
  "warning_field" character varying(200) DEFAULT ''::character varying,
  "warning" text DEFAULT ''::text,
  "trend" character varying(50) DEFAULT ''::character varying,
  "stat_period" character varying(50) DEFAULT ''::character varying,
  "compose" character varying(50) DEFAULT ''::character varying,
  "start_switch" integer DEFAULT 0,
  "compose_type" integer DEFAULT 0,
  "specify_data" text DEFAULT ''::text,
  "relevance" text DEFAULT ''::text,
  "personal_analysis" text DEFAULT ''::text,
  "dept_analysis" text DEFAULT ''::text,
  "compose_unit" text DEFAULT ''::text,
  "label" text DEFAULT ''::text,
  "light_warning_setting" text DEFAULT ''::text,
  "detailed_data_fields" text DEFAULT ''::text,
  "export_detailed_data" text DEFAULT ''::text,
  "related_process" text DEFAULT ''::text,
  "user_efficiency_analysis" text DEFAULT ''::text,
  "documents_analysis" text DEFAULT ''::text,
  "one_field_name" character varying(200) DEFAULT ''::character varying,
  "dashboard_data_max" integer DEFAULT 0,
  "risk_warning" text DEFAULT ''::text,
  "warning_cycle" bigint DEFAULT 0,
  "monthly_cumulative" integer DEFAULT 0,
  "annual_cumulative" integer DEFAULT 0,
  "select_dept_list" text DEFAULT ''::text,
  "dept_name" character varying(200) DEFAULT ''::character varying,
  "user_list" text DEFAULT ''::text,
  "dept_list" text DEFAULT ''::text,
  "role_list" text DEFAULT ''::text,
  "first_prompt" character varying(200) DEFAULT ''::character varying,
  "warning_prompt" character varying(200) DEFAULT ''::character varying,
  "related_prompt" character varying(200) DEFAULT ''::character varying,
  "person_prompt" character varying(200) DEFAULT ''::character varying,
  "unit_prompt" character varying(200) DEFAULT ''::character varying,
  "trend_prompt" character varying(200) DEFAULT ''::character varying,
  "documents_prompt" character varying(200) DEFAULT ''::character varying,
  "export_user_list" text DEFAULT ''::text,
  "export_user_name" character varying(200) DEFAULT ''::character varying,
  "if_follow_with_interest" boolean DEFAULT false,
  "person_responsible" character varying(100) DEFAULT ''::character varying,
  "person_responsible_name" character varying(100) DEFAULT ''::character varying,
  "responsible_department" character varying(100) DEFAULT ''::character varying,
  "responsible_department_name" character varying(200) DEFAULT ''::character varying,
  "compliance_value" integer DEFAULT 0,
  "percentage_compliance_value" character varying(50) DEFAULT ''::character varying,
  "lei_ji" text DEFAULT ''::text,
  "dang_qi" text DEFAULT ''::text,
  "tong_bi" text DEFAULT ''::text,
  "huan_bi" text DEFAULT ''::text,
  "has_child" boolean DEFAULT false,
  "onlin_from_display_area" text DEFAULT ''::text,
  "onlin_from_update_area" text DEFAULT ''::text,
  "onlin_from_fixed_column_width" character varying(50) DEFAULT ''::character varying,
  "switch_all" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" text DEFAULT ''::text,
  "status" integer DEFAULT 0,
  "publish_time" timestamp(6) without time zone,
  "publish_by" character varying(64) DEFAULT ''::character varying,
  "publish_by_name" character varying(100) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "form_design_pkey" PRIMARY KEY ("form_id")
);
CREATE INDEX IF NOT EXISTS idx_form_design_del_flag ON form_design USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_design_group ON form_design USING btree (form_group);
CREATE INDEX IF NOT EXISTS idx_form_design_name ON form_design USING btree (form_name);
CREATE INDEX IF NOT EXISTS idx_form_design_publish_time ON form_design USING btree (publish_time);
CREATE INDEX IF NOT EXISTS idx_form_design_status ON form_design USING btree (status);
CREATE INDEX IF NOT EXISTS idx_form_design_tenant_id ON form_design USING btree (tenant_id);
COMMENT ON TABLE "form_design" IS '表单设计表';
COMMENT ON COLUMN "form_design"."form_id" IS '表单ID';
COMMENT ON COLUMN "form_design"."form_name" IS '表单名称';
COMMENT ON COLUMN "form_design"."form_group" IS '内部分类';
COMMENT ON COLUMN "form_design"."form_group_name" IS '内部分类名称';
COMMENT ON COLUMN "form_design"."type" IS '类型';
COMMENT ON COLUMN "form_design"."del_flag" IS '删除标志（0-正常 1-删除）';
COMMENT ON COLUMN "form_design"."status" IS '表单状态: 0-草稿(DRAFT), 1-待发布(PENDING), 2-已发布(PUBLISHED), 3-已下线(DEPRECATED)';
COMMENT ON COLUMN "form_design"."publish_time" IS '发布时间';
COMMENT ON COLUMN "form_design"."publish_by" IS '发布人ID';
COMMENT ON COLUMN "form_design"."publish_by_name" IS '发布人名称';

CREATE SEQUENCE IF NOT EXISTS "form_design_content_content_id_seq";
-- form_design_content
CREATE TABLE IF NOT EXISTS "form_design_content" (
  "content_id" integer DEFAULT nextval('form_design_content_content_id_seq'::regclass) NOT NULL,
  "form_id" integer NOT NULL,
  "form_version" integer NOT NULL,
  "form_content" text DEFAULT ''::text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" text DEFAULT ''::text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "form_design_content_pkey" PRIMARY KEY ("content_id")
);
CREATE INDEX IF NOT EXISTS idx_form_design_content_del_flag ON form_design_content USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_design_content_form_id ON form_design_content USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_form_design_content_tenant_id ON form_design_content USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_form_design_content_version ON form_design_content USING btree (form_id, form_version);
COMMENT ON TABLE "form_design_content" IS '表单设计内容表';
COMMENT ON COLUMN "form_design_content"."content_id" IS '内容ID';
COMMENT ON COLUMN "form_design_content"."form_id" IS '表单ID';
COMMENT ON COLUMN "form_design_content"."form_version" IS '表单版本号';
COMMENT ON COLUMN "form_design_content"."form_content" IS '表单内容（JSON格式）';
COMMENT ON COLUMN "form_design_content"."del_flag" IS '删除标志（0-正常 1-删除）';

-- form_design_group
CREATE TABLE IF NOT EXISTS "form_design_group" (
  "id" bigint NOT NULL,
  "name" character varying(200) NOT NULL,
  "sort_no" integer DEFAULT 0,
  "parent_id" character varying(64) DEFAULT '0'::character varying,
  "parent_ids" character varying(500) DEFAULT ''::character varying,
  "parent_names" character varying(500) DEFAULT ''::character varying,
  "create_user_id" character varying(64) DEFAULT ''::character varying,
  "create_user_name" character varying(100) DEFAULT ''::character varying,
  "create_dept" character varying(100) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_user_id" character varying(64) DEFAULT ''::character varying,
  "update_user_name" character varying(100) DEFAULT ''::character varying,
  "update_dept" character varying(100) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" text DEFAULT ''::text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "form_design_group_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_form_design_group_del_flag ON form_design_group USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_design_group_parent_id ON form_design_group USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_form_design_group_tenant_id ON form_design_group USING btree (tenant_id);
COMMENT ON TABLE "form_design_group" IS '表单设计分类表';
COMMENT ON COLUMN "form_design_group"."id" IS '分类ID';
COMMENT ON COLUMN "form_design_group"."del_flag" IS '删除标志（0-正常 1-删除）';

-- form_field_version
CREATE TABLE IF NOT EXISTS "form_field_version" (
  "id" bigint NOT NULL,
  "form_id" character varying(64) NOT NULL,
  "field_prop" character varying(100) NOT NULL,
  "version_no" integer NOT NULL,
  "version_name" character varying(200) DEFAULT ''::character varying,
  "version_desc" character varying(500) DEFAULT ''::character varying,
  "field_content" text DEFAULT ''::text,
  "content_length" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_by_name" character varying(100) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" text DEFAULT ''::text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "form_field_version_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_form_field_version_del_flag ON form_field_version USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_field_version_form_id ON form_field_version USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_form_field_version_no ON form_field_version USING btree (form_id, version_no);
CREATE INDEX IF NOT EXISTS idx_form_field_version_tenant_id ON form_field_version USING btree (tenant_id);
COMMENT ON TABLE "form_field_version" IS '表单字段版本表';
COMMENT ON COLUMN "form_field_version"."id" IS '版本ID';
COMMENT ON COLUMN "form_field_version"."del_flag" IS '删除标志（0-正常 1-删除）';

-- form_follow_with_interest
CREATE TABLE IF NOT EXISTS "form_follow_with_interest" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "form_id" character varying(64) NOT NULL,
  "form_group" character varying(100) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "form_follow_with_interest_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_form_follow_del_flag ON form_follow_with_interest USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_follow_form_id ON form_follow_with_interest USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_form_follow_user_id ON form_follow_with_interest USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_form_follow_with_interest_tenant_id ON form_follow_with_interest USING btree (tenant_id);
COMMENT ON TABLE "form_follow_with_interest" IS '表单关注表';
COMMENT ON COLUMN "form_follow_with_interest"."id" IS '主键';
COMMENT ON COLUMN "form_follow_with_interest"."del_flag" IS '删除标志（0-正常 1-删除）';

CREATE SEQUENCE IF NOT EXISTS "forward_articles_id_seq";
-- forward_articles
CREATE TABLE IF NOT EXISTS "forward_articles" (
  "id" bigint DEFAULT nextval('forward_articles_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "article_id" character varying(64),
  "article_title" character varying(200),
  "forward_content" text,
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "forward_articles_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fa_article ON forward_articles USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_fa_user ON forward_articles USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_forward_articles_tenant_id ON forward_articles USING btree (tenant_id);
COMMENT ON TABLE "forward_articles" IS '转发文章表';

CREATE SEQUENCE IF NOT EXISTS "monitor_alert_id_seq";
-- monitor_alert
CREATE TABLE IF NOT EXISTS "monitor_alert" (
  "id" bigint DEFAULT nextval('monitor_alert_id_seq'::regclass) NOT NULL,
  "alert_name" character varying(100) NOT NULL,
  "alert_type" character varying(50) NOT NULL,
  "alert_level" smallint DEFAULT 2 NOT NULL,
  "metric" character varying(100) NOT NULL,
  "operator" character varying(10) NOT NULL,
  "threshold" numeric(20,4) NOT NULL,
  "duration" integer DEFAULT 60,
  "interval_sec" integer DEFAULT 300,
  "message_template" character varying(500),
  "notify_ways" character varying(50) DEFAULT '1'::character varying,
  "notify_user_ids" character varying(500),
  "status" smallint DEFAULT 1,
  "alert_count" integer DEFAULT 0,
  "last_alert_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "monitor_alert_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_alert_level ON monitor_alert USING btree (alert_level);
CREATE INDEX IF NOT EXISTS idx_alert_status ON monitor_alert USING btree (status);
COMMENT ON TABLE "monitor_alert" IS '监控告警规则表';
COMMENT ON COLUMN "monitor_alert"."id" IS '告警ID';
COMMENT ON COLUMN "monitor_alert"."alert_name" IS '告警名称';
COMMENT ON COLUMN "monitor_alert"."alert_type" IS '告警类型（cpu memory disk network jvm database application custom）';
COMMENT ON COLUMN "monitor_alert"."alert_level" IS '告警级别（1_info 2_warning 3_error 4_critical）';
COMMENT ON COLUMN "monitor_alert"."metric" IS '监控指标';
COMMENT ON COLUMN "monitor_alert"."operator" IS '条件运算符（gt gte lt lte eq neq）';
COMMENT ON COLUMN "monitor_alert"."threshold" IS '阈值';
COMMENT ON COLUMN "monitor_alert"."duration" IS '持续时间（秒）';
COMMENT ON COLUMN "monitor_alert"."interval_sec" IS '告警间隔（秒）';
COMMENT ON COLUMN "monitor_alert"."message_template" IS '告警消息模板';
COMMENT ON COLUMN "monitor_alert"."notify_ways" IS '通知方式（1_邮件 2_短信 3_微信 4_钉钉 5_Webhook）';
COMMENT ON COLUMN "monitor_alert"."notify_user_ids" IS '通知用户ID列表';
COMMENT ON COLUMN "monitor_alert"."status" IS '启用状态（0禁用 1启用）';
COMMENT ON COLUMN "monitor_alert"."alert_count" IS '告警次数';
COMMENT ON COLUMN "monitor_alert"."last_alert_time" IS '最后告警时间';
COMMENT ON COLUMN "monitor_alert"."create_by" IS '创建者';
COMMENT ON COLUMN "monitor_alert"."create_time" IS '创建时间';
COMMENT ON COLUMN "monitor_alert"."update_by" IS '更新者';
COMMENT ON COLUMN "monitor_alert"."update_time" IS '更新时间';
COMMENT ON COLUMN "monitor_alert"."remark" IS '备注';
COMMENT ON COLUMN "monitor_alert"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "monitor_alert_history_id_seq";
-- monitor_alert_history
CREATE TABLE IF NOT EXISTS "monitor_alert_history" (
  "id" bigint DEFAULT nextval('monitor_alert_history_id_seq'::regclass) NOT NULL,
  "alert_id" bigint NOT NULL,
  "alert_name" character varying(100),
  "alert_type" character varying(50),
  "alert_level" smallint,
  "message" character varying(500),
  "metric_value" numeric(20,4),
  "threshold" numeric(20,4),
  "status" smallint DEFAULT 0,
  "trigger_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "notify_time" timestamp(6) without time zone,
  "confirm_time" timestamp(6) without time zone,
  "confirm_user_id" bigint,
  "resolve_time" timestamp(6) without time zone,
  "ignore_time" timestamp(6) without time zone,
  "ignore_user_id" bigint,
  "ignore_reason" character varying(500),
  "resolve_remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "monitor_alert_history_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_history_alert ON monitor_alert_history USING btree (alert_id);
CREATE INDEX IF NOT EXISTS idx_history_status ON monitor_alert_history USING btree (status);
CREATE INDEX IF NOT EXISTS idx_history_trigger_time ON monitor_alert_history USING btree (trigger_time);
COMMENT ON TABLE "monitor_alert_history" IS '监控告警历史记录表';
COMMENT ON COLUMN "monitor_alert_history"."id" IS '历史ID';
COMMENT ON COLUMN "monitor_alert_history"."alert_id" IS '告警规则ID';
COMMENT ON COLUMN "monitor_alert_history"."alert_name" IS '告警规则名称';
COMMENT ON COLUMN "monitor_alert_history"."alert_type" IS '告警类型';
COMMENT ON COLUMN "monitor_alert_history"."alert_level" IS '告警级别';
COMMENT ON COLUMN "monitor_alert_history"."message" IS '告警消息';
COMMENT ON COLUMN "monitor_alert_history"."metric_value" IS '当前指标值';
COMMENT ON COLUMN "monitor_alert_history"."threshold" IS '阈值';
COMMENT ON COLUMN "monitor_alert_history"."status" IS '告警状态（0_触发中 1_已通知 2_已确认 3_已解决 4_已忽略）';
COMMENT ON COLUMN "monitor_alert_history"."trigger_time" IS '触发时间';
COMMENT ON COLUMN "monitor_alert_history"."notify_time" IS '通知时间';
COMMENT ON COLUMN "monitor_alert_history"."confirm_time" IS '确认时间';
COMMENT ON COLUMN "monitor_alert_history"."confirm_user_id" IS '确认用户ID';
COMMENT ON COLUMN "monitor_alert_history"."resolve_time" IS '解决时间';
COMMENT ON COLUMN "monitor_alert_history"."ignore_time" IS '忽略时间';
COMMENT ON COLUMN "monitor_alert_history"."ignore_user_id" IS '忽略用户ID';
COMMENT ON COLUMN "monitor_alert_history"."ignore_reason" IS '忽略原因';
COMMENT ON COLUMN "monitor_alert_history"."resolve_remark" IS '解决备注';
COMMENT ON COLUMN "monitor_alert_history"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "oa_collected_work_id_seq";
-- oa_collected_work
CREATE TABLE IF NOT EXISTS "oa_collected_work" (
  "id" bigint DEFAULT nextval('oa_collected_work_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "title" character varying(200) NOT NULL,
  "cover_image" character varying(500),
  "description" character varying(1000),
  "category" character varying(50),
  "tags" text,
  "chapter_count" integer DEFAULT 0,
  "view_count" integer DEFAULT 0,
  "collect_count" integer DEFAULT 0,
  "score_avg" numeric(3,1) DEFAULT 0,
  "score_count" integer DEFAULT 0,
  "word_count" integer DEFAULT 0,
  "status" character varying(20) DEFAULT 'published'::character varying,
  "is_public" character(1) DEFAULT '1'::bpchar,
  "is_recommend" character(1) DEFAULT '0'::bpchar,
  "top_flag" character(1) DEFAULT '0'::bpchar,
  "audit_status" character(1) DEFAULT '1'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_collected_work_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_collected_work_tenant_id ON oa_collected_work USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_ocw_audit ON oa_collected_work USING btree (audit_status);
CREATE INDEX IF NOT EXISTS idx_ocw_category ON oa_collected_work USING btree (category);
CREATE INDEX IF NOT EXISTS idx_ocw_create_time ON oa_collected_work USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ocw_del ON oa_collected_work USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ocw_recommend ON oa_collected_work USING btree (is_recommend);
CREATE INDEX IF NOT EXISTS idx_ocw_score_avg ON oa_collected_work USING btree (score_avg DESC);
CREATE INDEX IF NOT EXISTS idx_ocw_status ON oa_collected_work USING btree (status);
CREATE INDEX IF NOT EXISTS idx_ocw_user ON oa_collected_work USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_ocw_view_count ON oa_collected_work USING btree (view_count DESC);
COMMENT ON TABLE "oa_collected_work" IS '文集/作品集主表';
COMMENT ON COLUMN "oa_collected_work"."category" IS '小说/散文/诗歌/技术文档/其他';
COMMENT ON COLUMN "oa_collected_work"."status" IS 'published已发布/draft草稿/deleted删除';
COMMENT ON COLUMN "oa_collected_work"."is_public" IS '0私密 1公开';
COMMENT ON COLUMN "oa_collected_work"."is_recommend" IS '0普通 1推荐';
COMMENT ON COLUMN "oa_collected_work"."top_flag" IS '0取消置顶 1置顶';
COMMENT ON COLUMN "oa_collected_work"."audit_status" IS '0待审批 1通过 2驳回';

CREATE SEQUENCE IF NOT EXISTS "oa_collected_work_chapter_id_seq";
-- oa_collected_work_chapter
CREATE TABLE IF NOT EXISTS "oa_collected_work_chapter" (
  "id" bigint DEFAULT nextval('oa_collected_work_chapter_id_seq'::regclass) NOT NULL,
  "work_id" bigint NOT NULL,
  "title" character varying(200) NOT NULL,
  "content" text,
  "sort_order" integer DEFAULT 0,
  "word_count" integer DEFAULT 0,
  "read_count" integer DEFAULT 0,
  "like_count" integer DEFAULT 0,
  "is_free" character(1) DEFAULT '1'::bpchar,
  "status" character varying(20) DEFAULT 'published'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_collected_work_chapter_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_collected_work_chapter_tenant_id ON oa_collected_work_chapter USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_ocwc_del ON oa_collected_work_chapter USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ocwc_sort ON oa_collected_work_chapter USING btree (sort_order);
CREATE INDEX IF NOT EXISTS idx_ocwc_work ON oa_collected_work_chapter USING btree (work_id);
COMMENT ON TABLE "oa_collected_work_chapter" IS '作品章节表';
COMMENT ON COLUMN "oa_collected_work_chapter"."is_free" IS '0付费/订阅 1免费试读';
COMMENT ON COLUMN "oa_collected_work_chapter"."status" IS 'published/draft/deleted';

CREATE SEQUENCE IF NOT EXISTS "oa_employee_seq";
-- oa_employee
CREATE TABLE IF NOT EXISTS "oa_employee" (
  "id" bigint DEFAULT nextval('oa_employee_seq'::regclass) NOT NULL,
  "user_id" bigint,
  "personnel_name" character varying(100) NOT NULL,
  "login_name" character varying(100),
  "phone" character varying(20),
  "email" character varying(200),
  "gender" character(1) DEFAULT '0'::bpchar,
  "nation" character varying(50),
  "birthday" date,
  "id_card" character varying(20),
  "native_place" character varying(200),
  "marital_status" character(1) DEFAULT '0'::bpchar,
  "political_status" character varying(20),
  "education" character varying(20),
  "graduate_school" character varying(200),
  "major" character varying(100),
  "no" character varying(50),
  "department_id" bigint,
  "department_name" character varying(100),
  "post_name" character varying(100),
  "post_level" character varying(50),
  "entry_date" date,
  "on_job_status" character(1) DEFAULT '1'::bpchar,
  "user_type" character(1) DEFAULT '1'::bpchar,
  "user_role" character varying(100),
  "contract_type" character varying(50),
  "contract_start" date,
  "contract_end" date,
  "salary" numeric(12,2),
  "avatar_url" character varying(500),
  "sort_order" integer DEFAULT 0,
  "allow_login" character(1) DEFAULT '1'::bpchar,
  "status" character(1) DEFAULT '1'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_employee_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_employee_tenant_id ON oa_employee USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oe_del ON oa_employee USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_oe_dept ON oa_employee USING btree (department_id);
CREATE INDEX IF NOT EXISTS idx_oe_entry ON oa_employee USING btree (entry_date);
CREATE INDEX IF NOT EXISTS idx_oe_name ON oa_employee USING btree (personnel_name);
CREATE INDEX IF NOT EXISTS idx_oe_no ON oa_employee USING btree (no);
CREATE INDEX IF NOT EXISTS idx_oe_status ON oa_employee USING btree (on_job_status);
CREATE INDEX IF NOT EXISTS idx_oe_user_id ON oa_employee USING btree (user_id);
COMMENT ON TABLE "oa_employee" IS '员工档案表';
COMMENT ON COLUMN "oa_employee"."gender" IS '性别: 0-未知 1-男 2-女';
COMMENT ON COLUMN "oa_employee"."marital_status" IS '婚姻状态: 0-未婚 1-已婚 2-离异 3-丧偶';
COMMENT ON COLUMN "oa_employee"."on_job_status" IS '在职状态: 0-离职 1-在职 2-停职 3-兼职 4-实习';
COMMENT ON COLUMN "oa_employee"."user_type" IS '用户类型: 1-正式 2-临时 3-编外 4-外包';
COMMENT ON COLUMN "oa_employee"."allow_login" IS '是否允许登录: 0-否 1-是';

-- oa_employee_education
CREATE TABLE IF NOT EXISTS "oa_employee_education" (
  "id" bigint NOT NULL,
  "employee_id" character varying(64),
  "education" character varying(50),
  "school" character varying(200),
  "major" character varying(100),
  "education_type" character varying(50),
  "degree" character varying(50),
  "degree_type" character varying(50),
  "start_date" date,
  "end_date" date,
  "is_highest" boolean DEFAULT false,
  "certificate_no" character varying(100),
  "sort_order" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp without time zone,
  "update_by" character varying(64),
  "update_time" timestamp without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "oa_employee_education_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_employee_education_employee ON oa_employee_education USING btree (employee_id);
CREATE INDEX IF NOT EXISTS idx_employee_education_highest ON oa_employee_education USING btree (employee_id, is_highest);
CREATE INDEX IF NOT EXISTS idx_employee_education_tenant ON oa_employee_education USING btree (del_flag, tenant_id);
COMMENT ON TABLE "oa_employee_education" IS '员工学历信息（人员模块）';

CREATE SEQUENCE IF NOT EXISTS "oa_employee_family_seq";
-- oa_employee_family
CREATE TABLE IF NOT EXISTS "oa_employee_family" (
  "id" bigint DEFAULT nextval('oa_employee_family_seq'::regclass) NOT NULL,
  "employee_id" character varying(64) NOT NULL,
  "name" character varying(100),
  "relation" character varying(50),
  "phone" character varying(20),
  "birthday" date,
  "work_unit" character varying(200),
  "sort_order" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_employee_family_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_employee_family_tenant_id ON oa_employee_family USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oef_del ON oa_employee_family USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_oef_emp ON oa_employee_family USING btree (employee_id);
COMMENT ON TABLE "oa_employee_family" IS '员工家庭成员表';

CREATE SEQUENCE IF NOT EXISTS "oa_employee_work_seq";
-- oa_employee_work
CREATE TABLE IF NOT EXISTS "oa_employee_work" (
  "id" bigint DEFAULT nextval('oa_employee_work_seq'::regclass) NOT NULL,
  "employee_id" character varying(64) NOT NULL,
  "company_name" character varying(200),
  "post_name" character varying(100),
  "start_date" date,
  "end_date" date,
  "description" text,
  "sort_order" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_employee_work_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_employee_work_tenant_id ON oa_employee_work USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oew_del ON oa_employee_work USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_oew_emp ON oa_employee_work USING btree (employee_id);
COMMENT ON TABLE "oa_employee_work" IS '员工工作经历表';

CREATE SEQUENCE IF NOT EXISTS "oa_meeting_seq";
-- oa_meeting
CREATE TABLE IF NOT EXISTS "oa_meeting" (
  "id" bigint DEFAULT nextval('oa_meeting_seq'::regclass) NOT NULL,
  "title" character varying(255) NOT NULL,
  "content" text,
  "room_id" character varying(64),
  "room_name" character varying(100),
  "start_time" timestamp(6) without time zone NOT NULL,
  "end_time" timestamp(6) without time zone NOT NULL,
  "status" character varying(32) DEFAULT 'scheduled'::character varying,
  "host_user_id" character varying(64),
  "host_user_name" character varying(100),
  "host_user_photo" character varying(255),
  "participant_ids" text,
  "participant_names" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500),
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_meeting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_meeting_room_id ON oa_meeting USING btree (room_id);
CREATE INDEX IF NOT EXISTS idx_meeting_start_time ON oa_meeting USING btree (start_time);
CREATE INDEX IF NOT EXISTS idx_meeting_status ON oa_meeting USING btree (status);
CREATE INDEX IF NOT EXISTS idx_oa_meeting_room ON oa_meeting USING btree (room_id);
CREATE INDEX IF NOT EXISTS idx_oa_meeting_start_time ON oa_meeting USING btree (start_time);
CREATE INDEX IF NOT EXISTS idx_oa_meeting_status ON oa_meeting USING btree (status);
CREATE INDEX IF NOT EXISTS idx_oa_meeting_tenant_id ON oa_meeting USING btree (tenant_id);
COMMENT ON TABLE "oa_meeting" IS '会议主表';
COMMENT ON COLUMN "oa_meeting"."id" IS '主键ID';
COMMENT ON COLUMN "oa_meeting"."title" IS '会议标题';
COMMENT ON COLUMN "oa_meeting"."content" IS '会议内容';
COMMENT ON COLUMN "oa_meeting"."room_id" IS '会议室ID';
COMMENT ON COLUMN "oa_meeting"."room_name" IS '会议室名称';
COMMENT ON COLUMN "oa_meeting"."start_time" IS '开始时间';
COMMENT ON COLUMN "oa_meeting"."end_time" IS '结束时间';
COMMENT ON COLUMN "oa_meeting"."status" IS '状态: scheduled(未开始)/inProgress(进行中)/completed(已完成)/cancelled(已取消)';
COMMENT ON COLUMN "oa_meeting"."host_user_id" IS '主持人ID';
COMMENT ON COLUMN "oa_meeting"."host_user_name" IS '主持人名称';
COMMENT ON COLUMN "oa_meeting"."host_user_photo" IS '主持人头像';
COMMENT ON COLUMN "oa_meeting"."participant_ids" IS '参与人ID列表(JSON)';
COMMENT ON COLUMN "oa_meeting"."participant_names" IS '参与人名称列表(JSON)';
COMMENT ON COLUMN "oa_meeting"."create_by" IS '创建者';
COMMENT ON COLUMN "oa_meeting"."create_time" IS '创建时间';
COMMENT ON COLUMN "oa_meeting"."update_by" IS '更新者';
COMMENT ON COLUMN "oa_meeting"."update_time" IS '更新时间';
COMMENT ON COLUMN "oa_meeting"."remark" IS '备注';
COMMENT ON COLUMN "oa_meeting"."del_flag" IS '删除标志（0存在 1删除）';

CREATE SEQUENCE IF NOT EXISTS "oa_meeting_room_seq";
-- oa_meeting_room
CREATE TABLE IF NOT EXISTS "oa_meeting_room" (
  "id" bigint DEFAULT nextval('oa_meeting_room_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "location" character varying(255),
  "capacity" integer DEFAULT 10,
  "status" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500),
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_meeting_room_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_meeting_room_status ON oa_meeting_room USING btree (status);
CREATE INDEX IF NOT EXISTS idx_oa_meeting_room_tenant_id ON oa_meeting_room USING btree (tenant_id);
COMMENT ON TABLE "oa_meeting_room" IS '会议室表';
COMMENT ON COLUMN "oa_meeting_room"."id" IS '主键ID';
COMMENT ON COLUMN "oa_meeting_room"."name" IS '会议室名称';
COMMENT ON COLUMN "oa_meeting_room"."location" IS '会议室位置';
COMMENT ON COLUMN "oa_meeting_room"."capacity" IS '容纳人数';
COMMENT ON COLUMN "oa_meeting_room"."status" IS '会议室状态: 0可用 1禁用';
COMMENT ON COLUMN "oa_meeting_room"."create_by" IS '创建者';
COMMENT ON COLUMN "oa_meeting_room"."create_time" IS '创建时间';
COMMENT ON COLUMN "oa_meeting_room"."update_by" IS '更新者';
COMMENT ON COLUMN "oa_meeting_room"."update_time" IS '更新时间';
COMMENT ON COLUMN "oa_meeting_room"."remark" IS '备注';
COMMENT ON COLUMN "oa_meeting_room"."del_flag" IS '删除标志（0存在 1删除）';

-- oa_personnel_contract
CREATE TABLE IF NOT EXISTS "oa_personnel_contract" (
  "id" bigint NOT NULL,
  "employee_id" character varying(64),
  "employee_name" character varying(100),
  "department_id" bigint,
  "department_name" character varying(100),
  "employee_no" character varying(50),
  "phone" character varying(20),
  "contract_no" character varying(64),
  "contract_type" character varying(50),
  "contract_name" character varying(200),
  "start_date" date,
  "end_date" date,
  "contract_years" numeric(5,2),
  "probation_months" integer,
  "probation_salary" numeric(12,2),
  "formal_salary" numeric(12,2),
  "contract_amount" numeric(14,2),
  "sign_date" date,
  "sign_place" character varying(200),
  "attachment_url" character varying(500),
  "attachment_name" character varying(255),
  "status" character varying(2),
  "sign_time" timestamp without time zone,
  "sign_by" character varying(64),
  "sign_by_name" character varying(100),
  "terminate_date" date,
  "terminate_reason" character varying(500),
  "terminate_by" character varying(64),
  "terminate_by_name" character varying(100),
  "remark" character varying(500),
  "sort_order" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp without time zone,
  "update_by" character varying(64),
  "update_time" timestamp without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "oa_personnel_contract_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_personnel_contract_employee ON oa_personnel_contract USING btree (employee_id);
CREATE INDEX IF NOT EXISTS idx_personnel_contract_end_date ON oa_personnel_contract USING btree (end_date);
CREATE INDEX IF NOT EXISTS idx_personnel_contract_no ON oa_personnel_contract USING btree (contract_no);
CREATE INDEX IF NOT EXISTS idx_personnel_contract_status ON oa_personnel_contract USING btree (status);
CREATE INDEX IF NOT EXISTS idx_personnel_contract_tenant ON oa_personnel_contract USING btree (del_flag, tenant_id);
COMMENT ON TABLE "oa_personnel_contract" IS '人员合同（人员模块）';
COMMENT ON COLUMN "oa_personnel_contract"."contract_type" IS '合同类型：1-固定期限 2-无固定期限 3-以完成一定工作为期限';
COMMENT ON COLUMN "oa_personnel_contract"."status" IS '状态：0-草稿 1-待签署 2-已签署 3-执行中 4-已到期 5-已终止';

CREATE SEQUENCE IF NOT EXISTS "oa_topic_seq";
-- oa_topic
CREATE TABLE IF NOT EXISTS "oa_topic" (
  "id" bigint DEFAULT nextval('oa_topic_seq'::regclass) NOT NULL,
  "title" character varying(255) NOT NULL,
  "summary" text,
  "content" text,
  "type" character varying(32) DEFAULT 'application'::character varying,
  "cover_image" character varying(500),
  "status" character varying(32) DEFAULT 'draft'::character varying,
  "view_count" integer DEFAULT 0,
  "publish_time" timestamp(6) without time zone,
  "sort" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500),
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_topic_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_topic_status ON oa_topic USING btree (status);
CREATE INDEX IF NOT EXISTS idx_oa_topic_tenant_id ON oa_topic USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oa_topic_type ON oa_topic USING btree (type);
COMMENT ON TABLE "oa_topic" IS 'OA专题表';
COMMENT ON COLUMN "oa_topic"."id" IS '主键ID';
COMMENT ON COLUMN "oa_topic"."title" IS '专题标题';
COMMENT ON COLUMN "oa_topic"."summary" IS '专题摘要';
COMMENT ON COLUMN "oa_topic"."content" IS '专题内容';
COMMENT ON COLUMN "oa_topic"."type" IS '专题类型: application/work/service';
COMMENT ON COLUMN "oa_topic"."cover_image" IS '封面图片URL';
COMMENT ON COLUMN "oa_topic"."status" IS '专题状态: draft/published/archived';
COMMENT ON COLUMN "oa_topic"."view_count" IS '浏览量';
COMMENT ON COLUMN "oa_topic"."publish_time" IS '发布时间';
COMMENT ON COLUMN "oa_topic"."sort" IS '排序';
COMMENT ON COLUMN "oa_topic"."create_by" IS '创建者';
COMMENT ON COLUMN "oa_topic"."create_time" IS '创建时间';
COMMENT ON COLUMN "oa_topic"."update_by" IS '更新者';
COMMENT ON COLUMN "oa_topic"."update_time" IS '更新时间';
COMMENT ON COLUMN "oa_topic"."remark" IS '备注';
COMMENT ON COLUMN "oa_topic"."del_flag" IS '删除标志（0存在 1删除）';

CREATE SEQUENCE IF NOT EXISTS "oa_wage_seq";
-- oa_wage
CREATE TABLE IF NOT EXISTS "oa_wage" (
  "id" bigint DEFAULT nextval('oa_wage_seq'::regclass) NOT NULL,
  "wage_no" character varying(64) NOT NULL,
  "title" character varying(200) NOT NULL,
  "wage_month" date NOT NULL,
  "total_count" integer DEFAULT 0,
  "total_amount" numeric(14,2) DEFAULT 0,
  "status" character(1) DEFAULT '0'::bpchar,
  "publish_time" timestamp(6) without time zone,
  "publish_by" character varying(64),
  "publish_by_name" character varying(100),
  "description" text,
  "attachments" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_wage_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_wage_tenant_id ON oa_wage USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_ow_del ON oa_wage USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ow_month ON oa_wage USING btree (wage_month);
CREATE INDEX IF NOT EXISTS idx_ow_status ON oa_wage USING btree (status);
CREATE INDEX IF NOT EXISTS idx_ow_wage_no ON oa_wage USING btree (wage_no);
COMMENT ON TABLE "oa_wage" IS '工资单主表';
COMMENT ON COLUMN "oa_wage"."status" IS '状态: 0-草稿 1-已发布';

CREATE SEQUENCE IF NOT EXISTS "oa_wage_item_seq";
-- oa_wage_item
CREATE TABLE IF NOT EXISTS "oa_wage_item" (
  "id" bigint DEFAULT nextval('oa_wage_item_seq'::regclass) NOT NULL,
  "wage_id" character varying(64) NOT NULL,
  "employee_id" character varying(64),
  "personnel_name" character varying(100) NOT NULL,
  "phone" character varying(20),
  "department_id" bigint,
  "department_name" character varying(100),
  "year" integer,
  "month" integer,
  "base_pay" numeric(10,2) DEFAULT 0,
  "merit_pay" numeric(10,2) DEFAULT 0,
  "bonus" numeric(10,2) DEFAULT 0,
  "overtime_pay" numeric(10,2) DEFAULT 0,
  "meal_allowance" numeric(10,2) DEFAULT 0,
  "traffic_allowance" numeric(10,2) DEFAULT 0,
  "communication_allowance" numeric(10,2) DEFAULT 0,
  "position_allowance" numeric(10,2) DEFAULT 0,
  "full_attendance_allowance" numeric(10,2) DEFAULT 0,
  "other_allowance" numeric(10,2) DEFAULT 0,
  "attendance_days" numeric(5,1) DEFAULT 0,
  "late_deduction" numeric(10,2) DEFAULT 0,
  "absence_deduction" numeric(10,2) DEFAULT 0,
  "punishment" numeric(10,2) DEFAULT 0,
  "absence_deduct" numeric(10,2) DEFAULT 0,
  "social_security" numeric(10,2) DEFAULT 0,
  "provident_fund" numeric(10,2) DEFAULT 0,
  "individual_tax" numeric(10,2) DEFAULT 0,
  "other_deduction" numeric(10,2) DEFAULT 0,
  "net_pay" numeric(10,2) DEFAULT 0,
  "real_pay" numeric(10,2) DEFAULT 0,
  "status" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "oa_wage_item_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oa_wage_item_tenant_id ON oa_wage_item USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_owi_del ON oa_wage_item USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_owi_emp ON oa_wage_item USING btree (employee_id);
CREATE INDEX IF NOT EXISTS idx_owi_month ON oa_wage_item USING btree (year, month);
CREATE INDEX IF NOT EXISTS idx_owi_status ON oa_wage_item USING btree (status);
CREATE INDEX IF NOT EXISTS idx_owi_wage ON oa_wage_item USING btree (wage_id);
COMMENT ON TABLE "oa_wage_item" IS '工资明细表';

CREATE SEQUENCE IF NOT EXISTS "questionnaire_user_answer_id_seq";
-- questionnaire_user_answer
CREATE TABLE IF NOT EXISTS "questionnaire_user_answer" (
  "id" bigint DEFAULT nextval('questionnaire_user_answer_id_seq'::regclass) NOT NULL,
  "questionnaire_id" character varying(64) NOT NULL,
  "question_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "user_name" character varying(100),
  "answer_content" text,
  "answer_date" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "questionnaire_user_answer_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_qua_question ON questionnaire_user_answer USING btree (question_id);
CREATE INDEX IF NOT EXISTS idx_qua_questionnaire ON questionnaire_user_answer USING btree (questionnaire_id);
CREATE INDEX IF NOT EXISTS idx_qua_user ON questionnaire_user_answer USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_questionnaire_user_answer_tenant_id ON questionnaire_user_answer USING btree (tenant_id);
COMMENT ON TABLE "questionnaire_user_answer" IS '问卷用户答案表';

CREATE SEQUENCE IF NOT EXISTS "service_column_id_seq";
-- service_column
CREATE TABLE IF NOT EXISTS "service_column" (
  "id" bigint DEFAULT nextval('service_column_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "module_id" bigint,
  "sort" integer DEFAULT 0,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp(3) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(3) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "service_column_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_service_column_del_flag ON service_column USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_service_column_module_id ON service_column USING btree (module_id);
CREATE INDEX IF NOT EXISTS idx_service_column_tenant_id ON service_column USING btree (tenant_id);
COMMENT ON TABLE "service_column" IS '服务专题栏目表';
COMMENT ON COLUMN "service_column"."id" IS '主键ID';
COMMENT ON COLUMN "service_column"."name" IS '栏目名称';
COMMENT ON COLUMN "service_column"."module_id" IS '模块ID';
COMMENT ON COLUMN "service_column"."sort" IS '排序号';
COMMENT ON COLUMN "service_column"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "service_column"."create_by" IS '创建者';
COMMENT ON COLUMN "service_column"."create_time" IS '创建时间';
COMMENT ON COLUMN "service_column"."update_by" IS '更新者';
COMMENT ON COLUMN "service_column"."update_time" IS '更新时间';

CREATE SEQUENCE IF NOT EXISTS "weibo_users_follow_id_seq";
-- weibo_users_follow
CREATE TABLE IF NOT EXISTS "weibo_users_follow" (
  "id" bigint DEFAULT nextval('weibo_users_follow_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "follow_user_id" character varying(64) NOT NULL,
  "follow_user_name" character varying(100),
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "weibo_users_follow_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_weibo_users_follow_tenant_id ON weibo_users_follow USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_wuf_follow_user ON weibo_users_follow USING btree (follow_user_id);
CREATE INDEX IF NOT EXISTS idx_wuf_user ON weibo_users_follow USING btree (user_id);
COMMENT ON TABLE "weibo_users_follow" IS '用户关注表';

