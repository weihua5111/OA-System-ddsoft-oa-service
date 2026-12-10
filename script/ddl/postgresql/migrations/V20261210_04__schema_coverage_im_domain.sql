-- ============================================================================
-- V20261210_04  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（im_domain）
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
-- 依赖：本组含 gin_trgm_ops 索引，依赖 pg_trgm 扩展。既有迁移 V20261005__fe_file_manager_fulltext_search.sql
--   与 V20261020_03__im_message_search_indexes.sql 已执行 CREATE EXTENSION IF NOT EXISTS pg_trgm，
--   按版本号顺序它们先于本迁移，故此处不重复创建。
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

-- im_assistant_setting
CREATE TABLE IF NOT EXISTS "im_assistant_setting" (
  "im_assistant_setting_id" character varying(64) NOT NULL,
  "name" character varying(100),
  "background_image_type" smallint DEFAULT 0,
  "background_image" character varying(200),
  "background_colour" character varying(50),
  "left_bubble_colour" character varying(50),
  "left_bubble_characters" character varying(200),
  "right_bubble_colour" character varying(50),
  "right_bubble_characters" character varying(200),
  "logo_image_address" character varying(200),
  "robot_image_address" character varying(200),
  "reception_list" text,
  "help" text,
  "selected_app" character varying(200),
  "selected_app_name" character varying(200),
  "origin_marking" character varying(50),
  "is_open_column" character varying(10) DEFAULT '1'::character varying,
  "column_id" character varying(64),
  "is_history" character varying(10) DEFAULT '1'::character varying,
  "is_no_login" character varying(10) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" smallint DEFAULT 0,
  "appearance_config" jsonb DEFAULT '{}'::jsonb,
  "behavior_config" jsonb DEFAULT '{}'::jsonb,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_assistant_setting_pkey" PRIMARY KEY ("im_assistant_setting_id")
);
CREATE INDEX IF NOT EXISTS idx_im_assistant_create_by ON im_assistant_setting USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_im_assistant_create_time ON im_assistant_setting USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_assistant_del_flag ON im_assistant_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_assistant_delete_state ON im_assistant_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_assistant_name ON im_assistant_setting USING btree (name);
CREATE INDEX IF NOT EXISTS idx_im_assistant_setting_tenant_id ON im_assistant_setting USING btree (tenant_id);
COMMENT ON TABLE "im_assistant_setting" IS 'IM助手设置表';
COMMENT ON COLUMN "im_assistant_setting"."appearance_config" IS '外观配置（JSONB格式）：背景色、气泡样式等';
COMMENT ON COLUMN "im_assistant_setting"."behavior_config" IS '行为配置（JSONB格式）：响应延迟、自动回复等';

-- im_attention_user
CREATE TABLE IF NOT EXISTS "im_attention_user" (
  "id" bigint NOT NULL,
  "from_id" character varying(64) NOT NULL,
  "to_user_id" character varying(64) NOT NULL,
  "is_attention" character varying(10) DEFAULT '1'::character varying NOT NULL,
  "is_show" smallint DEFAULT 1 NOT NULL,
  "create_date" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_attention_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_attention_from ON im_attention_user USING btree (from_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_from_id ON im_attention_user USING btree (from_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_to_user_id ON im_attention_user USING btree (to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_user_attention ON im_attention_user USING btree (from_id, to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_attention_user_tenant_id ON im_attention_user USING btree (tenant_id);
COMMENT ON TABLE "im_attention_user" IS '关注用户表';

-- im_auto_reply_setting
CREATE TABLE IF NOT EXISTS "im_auto_reply_setting" (
  "id" bigint NOT NULL,
  "reply_type" character varying(20) DEFAULT 'keyword'::character varying NOT NULL,
  "keyword" character varying(200),
  "keyword_logic" character varying(10) DEFAULT 'or'::character varying NOT NULL,
  "reply_content" text,
  "reply_type2" character varying(20),
  "reply_content2" text,
  "reply_type3" character varying(20),
  "reply_content3" text,
  "priority" integer DEFAULT 0 NOT NULL,
  "is_open" smallint DEFAULT 1 NOT NULL,
  "match_mode" character varying(10) DEFAULT 'fuzzy'::character varying NOT NULL,
  "begin_time" character varying(50),
  "end_time" character varying(50),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_auto_reply_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_auto_reply_cover_keyword ON im_auto_reply_setting USING btree (keyword, match_mode, priority DESC) WHERE ((del_flag = 0) AND (is_open = 1));
CREATE INDEX IF NOT EXISTS idx_auto_reply_enabled ON im_auto_reply_setting USING btree (priority DESC) WHERE ((del_flag = 0) AND (is_open = 1));
CREATE INDEX IF NOT EXISTS idx_auto_reply_keyword_len ON im_auto_reply_setting USING btree (length((keyword)::text), priority DESC) WHERE ((del_flag = 0) AND (is_open = 1));
CREATE INDEX IF NOT EXISTS idx_auto_reply_keyword_prefix ON im_auto_reply_setting USING btree (keyword varchar_pattern_ops, priority DESC) WHERE ((del_flag = 0) AND (is_open = 1));
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_create_by ON im_auto_reply_setting USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_del_flag ON im_auto_reply_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_keyword ON im_auto_reply_setting USING btree (keyword);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_match_mode ON im_auto_reply_setting USING btree (match_mode);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_open ON im_auto_reply_setting USING btree (is_open);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_priority ON im_auto_reply_setting USING btree (priority DESC);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_reply_type ON im_auto_reply_setting USING btree (reply_type);
CREATE INDEX IF NOT EXISTS idx_im_auto_reply_setting_tenant_id ON im_auto_reply_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_reply_keyword ON im_auto_reply_setting USING btree (keyword);
CREATE INDEX IF NOT EXISTS idx_reply_open ON im_auto_reply_setting USING btree (is_open);
COMMENT ON TABLE "im_auto_reply_setting" IS '自动回复设置表';
COMMENT ON COLUMN "im_auto_reply_setting"."reply_type" IS '回复类型 keyword/fuzzy/all';
COMMENT ON COLUMN "im_auto_reply_setting"."keyword_logic" IS '关键字逻辑 and/or';
COMMENT ON COLUMN "im_auto_reply_setting"."match_mode" IS '匹配模式 fuzzy模糊/exact精确';

-- im_auto_welcome
CREATE TABLE IF NOT EXISTS "im_auto_welcome" (
  "id" bigint NOT NULL,
  "name" character varying(100),
  "user_id" character varying(64) NOT NULL,
  "welcome_type" character varying(20) DEFAULT 'first'::character varying NOT NULL,
  "welcome_word" text,
  "is_open" smallint DEFAULT 1 NOT NULL,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_auto_welcome_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_auto_welcome_enabled ON im_auto_welcome USING btree (user_id, create_time DESC) WHERE ((del_flag = 0) AND (is_open = 1));
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_del_flag ON im_auto_welcome USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_open ON im_auto_welcome USING btree (is_open);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_tenant_id ON im_auto_welcome USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_type ON im_auto_welcome USING btree (welcome_type);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_id ON im_auto_welcome USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_welcome_del_flag ON im_auto_welcome USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_welcome_user ON im_auto_welcome USING btree (user_id);
COMMENT ON TABLE "im_auto_welcome" IS 'IM auto welcome message configuration';
COMMENT ON COLUMN "im_auto_welcome"."welcome_type" IS 'Welcome type: text/image/audio/rich_text';
COMMENT ON COLUMN "im_auto_welcome"."create_by" IS 'Creator';
COMMENT ON COLUMN "im_auto_welcome"."create_time" IS 'Create time';
COMMENT ON COLUMN "im_auto_welcome"."update_by" IS 'Updater';
COMMENT ON COLUMN "im_auto_welcome"."update_time" IS 'Update time';
COMMENT ON COLUMN "im_auto_welcome"."del_flag" IS 'Delete flag: 0-normal, 1-deleted';

-- im_auto_welcome_user_log
CREATE TABLE IF NOT EXISTS "im_auto_welcome_user_log" (
  "id" bigint NOT NULL,
  "welcome_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "welcome_user" character varying(64) NOT NULL,
  "welcome_word" text,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_auto_welcome_user_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_create_time ON im_auto_welcome_user_log USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_tenant_id ON im_auto_welcome_user_log USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_welcome_id ON im_auto_welcome_user_log USING btree (welcome_id);
CREATE INDEX IF NOT EXISTS idx_im_auto_welcome_user_log_welcome_user ON im_auto_welcome_user_log USING btree (welcome_user);
CREATE INDEX IF NOT EXISTS idx_welcome_log_user_id ON im_auto_welcome_user_log USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_welcome_log_welcome_id ON im_auto_welcome_user_log USING btree (welcome_id);
CREATE INDEX IF NOT EXISTS idx_welcomelog_uid ON im_auto_welcome_user_log USING btree (user_id);
COMMENT ON TABLE "im_auto_welcome_user_log" IS 'IM auto welcome message send log';
COMMENT ON COLUMN "im_auto_welcome_user_log"."welcome_id" IS 'Welcome ID';
COMMENT ON COLUMN "im_auto_welcome_user_log"."user_id" IS 'User ID who received the welcome';
COMMENT ON COLUMN "im_auto_welcome_user_log"."create_time" IS 'Create time';

-- im_custom_list
CREATE TABLE IF NOT EXISTS "im_custom_list" (
  "custom_list_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "list_name" character varying(100) NOT NULL,
  "list_icon" character varying(500),
  "list_color" character varying(20),
  "list_order" integer DEFAULT 0,
  "is_public" boolean DEFAULT false,
  "allow_search" boolean DEFAULT false,
  "max_members" integer DEFAULT 100,
  "member_count" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone,
  "create_by" character varying(64),
  "update_by" character varying(64),
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_custom_list_pkey" PRIMARY KEY ("custom_list_id")
);
CREATE INDEX IF NOT EXISTS idx_custom_list_name ON im_custom_list USING btree (user_id, list_name);
CREATE INDEX IF NOT EXISTS idx_custom_list_owner ON im_custom_list USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_custom_list_tenant_id ON im_custom_list USING btree (tenant_id);
COMMENT ON TABLE "im_custom_list" IS 'IM Custom List Table';
COMMENT ON COLUMN "im_custom_list"."custom_list_id" IS 'Custom List ID';
COMMENT ON COLUMN "im_custom_list"."user_id" IS 'Owner User ID';
COMMENT ON COLUMN "im_custom_list"."list_name" IS 'List Name';
COMMENT ON COLUMN "im_custom_list"."list_icon" IS 'List Icon URL';
COMMENT ON COLUMN "im_custom_list"."list_color" IS 'List Color';
COMMENT ON COLUMN "im_custom_list"."list_order" IS 'Sort Order';
COMMENT ON COLUMN "im_custom_list"."is_public" IS 'Is Public List';
COMMENT ON COLUMN "im_custom_list"."allow_search" IS 'Allow Search';
COMMENT ON COLUMN "im_custom_list"."max_members" IS 'Maximum Members';
COMMENT ON COLUMN "im_custom_list"."member_count" IS 'Current Member Count';
COMMENT ON COLUMN "im_custom_list"."create_time" IS 'Create Time';
COMMENT ON COLUMN "im_custom_list"."update_time" IS 'Update Time';
COMMENT ON COLUMN "im_custom_list"."del_flag" IS 'Delete Flag';

CREATE SEQUENCE IF NOT EXISTS "im_custom_list_user_id_seq";
-- im_custom_list_user
CREATE TABLE IF NOT EXISTS "im_custom_list_user" (
  "id" bigint DEFAULT nextval('im_custom_list_user_id_seq'::regclass) NOT NULL,
  "custom_list_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100),
  "user_avatar" character varying(500),
  "nick_name" character varying(100),
  "remark" character varying(200),
  "member_order" integer DEFAULT 0,
  "add_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_custom_list_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_custom_list_user_list ON im_custom_list_user USING btree (custom_list_id);
CREATE INDEX IF NOT EXISTS idx_custom_list_user_member ON im_custom_list_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_custom_list_user_tenant_id ON im_custom_list_user USING btree (tenant_id);
COMMENT ON TABLE "im_custom_list_user" IS 'IM Custom List Member Table';
COMMENT ON COLUMN "im_custom_list_user"."id" IS 'Member ID';
COMMENT ON COLUMN "im_custom_list_user"."custom_list_id" IS 'Custom List ID';
COMMENT ON COLUMN "im_custom_list_user"."user_id" IS 'User ID';
COMMENT ON COLUMN "im_custom_list_user"."user_name" IS 'User Name';
COMMENT ON COLUMN "im_custom_list_user"."user_avatar" IS 'User Avatar URL';
COMMENT ON COLUMN "im_custom_list_user"."nick_name" IS 'Nickname in List';
COMMENT ON COLUMN "im_custom_list_user"."remark" IS 'Remark';
COMMENT ON COLUMN "im_custom_list_user"."member_order" IS 'Member Order';
COMMENT ON COLUMN "im_custom_list_user"."add_time" IS 'Add Time';
COMMENT ON COLUMN "im_custom_list_user"."del_flag" IS 'Delete Flag';

-- im_group
CREATE TABLE IF NOT EXISTS "im_group" (
  "group_id" character varying(64) NOT NULL,
  "group_name" character varying(100) NOT NULL,
  "group_avatar" character varying(200),
  "group_num" character varying(50),
  "create_user" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "group_status" character varying(10) DEFAULT '0'::character varying NOT NULL,
  "app_list_json" text,
  "apps" character varying(500),
  "start" character varying(10) DEFAULT '0'::character varying NOT NULL,
  "tenant_id" character varying(20),
  "del_flag" smallint DEFAULT 0 NOT NULL,
  "folder_id" character varying(64),
  "folder_name" character varying(200),
  "all_muted" boolean DEFAULT false NOT NULL,
  CONSTRAINT "im_group_pkey" PRIMARY KEY ("group_id")
);
CREATE INDEX IF NOT EXISTS idx_group_cover_creator ON im_group USING btree (create_user, del_flag, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_group_cover_num ON im_group USING btree (group_num, del_flag) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_group_cover_status ON im_group USING btree (group_status, del_flag, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_group_month ON im_group USING btree (date_trunc('month'::text, create_time));
CREATE INDEX IF NOT EXISTS idx_group_num_numeric ON im_group USING btree (tenant_id, ((regexp_replace((group_num)::text, '\D'::text, ''::text, 'g'::text))::bigint)) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_im_group_create_by ON im_group USING btree (create_user);
CREATE INDEX IF NOT EXISTS idx_im_group_create_date ON im_group USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_create_time ON im_group USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_create_user ON im_group USING btree (create_user);
CREATE INDEX IF NOT EXISTS idx_im_group_del_flag ON im_group USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_group_delete_state ON im_group USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_group_status ON im_group USING btree (group_status);
CREATE INDEX IF NOT EXISTS idx_im_group_tenant ON im_group USING btree (tenant_id);
COMMENT ON TABLE "im_group" IS 'IM群组表';
COMMENT ON COLUMN "im_group"."group_id" IS '群组ID';
COMMENT ON COLUMN "im_group"."group_name" IS '群组名称';
COMMENT ON COLUMN "im_group"."group_avatar" IS '群头像';
COMMENT ON COLUMN "im_group"."group_num" IS '群号';
COMMENT ON COLUMN "im_group"."group_status" IS '群状态 0:正常 1:解散';
COMMENT ON COLUMN "im_group"."app_list_json" IS '应用列表JSON';
COMMENT ON COLUMN "im_group"."start" IS '是否开启 0:否 1:是';
COMMENT ON COLUMN "im_group"."del_flag" IS '删除标志 0:存在 1:删除';
COMMENT ON COLUMN "im_group"."folder_id" IS '群文件夹ID（file_manager_folder.id）';
COMMENT ON COLUMN "im_group"."folder_name" IS '群文件夹名称（冗余存储，避免群信息接口再查文件模块）';
COMMENT ON COLUMN "im_group"."all_muted" IS '是否全员禁言（true 时仅群主/管理员可发言）';

-- im_group_member
CREATE TABLE IF NOT EXISTS "im_group_member" (
  "id" character varying(64) NOT NULL,
  "group_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100),
  "avatar" character varying(500),
  "role" character varying(20) DEFAULT 'member'::character varying,
  "join_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "nickname" character varying(64),
  "dept_id" bigint,
  "dept_name" character varying(128),
  "join_type" character varying(32),
  "last_speak_time" timestamp(6) without time zone,
  "speak_count" integer DEFAULT 0,
  "mute_end_time" timestamp(6) without time zone,
  "is_in_group" character varying(1) DEFAULT '1'::character varying,
  "is_read" character varying(1) DEFAULT '0'::character varying,
  "last_read_message_id" character varying(64),
  "unread_count" integer DEFAULT 0,
  "ext_data" text,
  CONSTRAINT "im_group_member_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_group_member_group ON im_group_member USING btree (group_id, is_in_group);
CREATE INDEX IF NOT EXISTS idx_group_member_user ON im_group_member USING btree (user_id, is_in_group);
CREATE INDEX IF NOT EXISTS idx_im_group_member_group_id ON im_group_member USING btree (group_id);
CREATE INDEX IF NOT EXISTS idx_im_group_member_tenant_id ON im_group_member USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_group_member_user_id ON im_group_member USING btree (user_id);
COMMENT ON TABLE "im_group_member" IS 'IM群组成员表';

-- im_group_user
CREATE TABLE IF NOT EXISTS "im_group_user" (
  "group_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_avatar" character varying(200),
  "position" character varying(10) DEFAULT '3'::character varying NOT NULL,
  "is_estoppel" character varying(10) DEFAULT '0'::character varying NOT NULL,
  "estoppel_time" timestamp(6) without time zone,
  "estoppel_num" character varying(20),
  "delete_type" character varying(10) DEFAULT '0'::character varying NOT NULL,
  "create_date" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "user_roles" text[] DEFAULT '{}'::text[],
  "join_source" character varying(20) DEFAULT 'invite'::character varying,
  "member_stats" jsonb DEFAULT '{"msg_count": 0, "last_active": null}'::jsonb,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_group_user_pkey" PRIMARY KEY ("group_id", "user_id")
);
CREATE INDEX IF NOT EXISTS idx_group_user_month ON im_group_user USING btree (user_id, date_trunc('month'::text, create_date));
CREATE INDEX IF NOT EXISTS idx_igroup_user_uid ON im_group_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_create_date ON im_group_user USING btree (create_date DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_user_delete ON im_group_user USING btree (group_id, delete_type);
CREATE INDEX IF NOT EXISTS idx_im_group_user_estoppel ON im_group_user USING btree (group_id, is_estoppel);
CREATE INDEX IF NOT EXISTS idx_im_group_user_group_id ON im_group_user USING btree (group_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_group_user ON im_group_user USING btree (group_id, user_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_join_time ON im_group_user USING btree (create_date DESC);
CREATE INDEX IF NOT EXISTS idx_im_group_user_position ON im_group_user USING btree (group_id, "position");
CREATE INDEX IF NOT EXISTS idx_im_group_user_roles ON im_group_user USING gin (user_roles);
CREATE INDEX IF NOT EXISTS idx_im_group_user_tenant_id ON im_group_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_group_user_user_id ON im_group_user USING btree (user_id);
COMMENT ON TABLE "im_group_user" IS '群组成员表';
COMMENT ON COLUMN "im_group_user"."group_id" IS '群组ID';
COMMENT ON COLUMN "im_group_user"."user_id" IS '用户ID';
COMMENT ON COLUMN "im_group_user"."position" IS '身份 1:群主 2:管理员 3:成员';
COMMENT ON COLUMN "im_group_user"."is_estoppel" IS '是否禁言 0:否 1:是';
COMMENT ON COLUMN "im_group_user"."estoppel_time" IS '禁言截止时间';
COMMENT ON COLUMN "im_group_user"."estoppel_num" IS '禁言次数';
COMMENT ON COLUMN "im_group_user"."delete_type" IS '退群标记 0:在群 1:已退群';
COMMENT ON COLUMN "im_group_user"."user_roles" IS '用户角色数组：owner-群主，admin-管理员，member-普通成员';
COMMENT ON COLUMN "im_group_user"."join_source" IS '加入来源：invite-邀请，qrcode-二维码，search-搜索';
COMMENT ON COLUMN "im_group_user"."member_stats" IS '成员统计（JSONB格式）：发言数、最后活跃时间';

-- im_message
CREATE TABLE IF NOT EXISTS "im_message" (
  "id" character varying(64) NOT NULL,
  "session_id" character varying(64) NOT NULL,
  "from_user_id" bigint NOT NULL,
  "from_user_name" character varying(100),
  "to_user_id" bigint,
  "to_user_name" character varying(100),
  "chat_type" character varying(20),
  "message_type" character varying(20),
  "content" text,
  "content_type" character varying(20),
  "recall_days" integer,
  "send_time" timestamp(6) without time zone,
  "is_read" character varying(1) DEFAULT '0'::character varying,
  "read_time" timestamp(6) without time zone,
  "attachments" text,
  "ext_data" text,
  "ip_address" character varying(50),
  "client_msg_id" character varying(64),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "withdraw_time" timestamp(6) without time zone,
  "withdraw_user_id" bigint,
  "withdraw_reason" character varying(256),
  "read_count" integer DEFAULT 0,
  "read_user_ids" text,
  "last_read_time" timestamp(6) without time zone,
  "conversation_seq" bigint,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "at_user_ids" text,
  "at_all" smallint DEFAULT 0 NOT NULL,
  CONSTRAINT "im_message_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_message_content_trgm ON im_message USING gin (lower(content) gin_trgm_ops) WHERE (((del_flag)::text = '0'::text) AND (withdraw_time IS NULL));
CREATE INDEX IF NOT EXISTS idx_im_message_create_time ON im_message USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_message_from_user_id ON im_message USING btree (from_user_id);
CREATE INDEX IF NOT EXISTS idx_im_message_read_count ON im_message USING btree (read_count) WHERE (read_count > 0);
CREATE INDEX IF NOT EXISTS idx_im_message_send_time ON im_message USING btree (send_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_message_session_send_time ON im_message USING btree (session_id, send_time DESC) WHERE ((del_flag)::text = '0'::text);
CREATE INDEX IF NOT EXISTS idx_im_message_session_seq ON im_message USING btree (session_id, conversation_seq) WHERE (((del_flag)::text = '0'::text) AND (conversation_seq IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_im_message_session_time ON im_message USING btree (session_id, send_time DESC);
CREATE INDEX IF NOT EXISTS idx_im_message_tenant_id ON im_message USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_message_to_user_id ON im_message USING btree (to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_message_unread ON im_message USING btree (to_user_id, is_read);
CREATE INDEX IF NOT EXISTS idx_im_message_withdraw_time ON im_message USING btree (withdraw_time) WHERE (withdraw_time IS NOT NULL);
CREATE UNIQUE INDEX IF NOT EXISTS uk_im_message_client_msg_id ON im_message USING btree (client_msg_id) WHERE ((client_msg_id IS NOT NULL) AND (btrim((client_msg_id)::text) <> ''::text) AND ((del_flag)::text = '0'::text));
COMMENT ON TABLE "im_message" IS 'IM消息表';
COMMENT ON COLUMN "im_message"."id" IS '消息ID';
COMMENT ON COLUMN "im_message"."session_id" IS '会话ID';
COMMENT ON COLUMN "im_message"."from_user_id" IS '发送者ID';
COMMENT ON COLUMN "im_message"."to_user_id" IS '接收者ID';
COMMENT ON COLUMN "im_message"."message_type" IS '消息类型';
COMMENT ON COLUMN "im_message"."content" IS '消息内容';
COMMENT ON COLUMN "im_message"."is_read" IS '是否已读';
COMMENT ON COLUMN "im_message"."client_msg_id" IS '客户端消息ID，用于幂等性校验';
COMMENT ON COLUMN "im_message"."withdraw_time" IS '撤回时间 - 消息被撤回的时间戳';
COMMENT ON COLUMN "im_message"."withdraw_user_id" IS '撤回操作人ID - 执行撤回操作的用户ID';
COMMENT ON COLUMN "im_message"."withdraw_reason" IS '撤回原因 - 撤回时的原因说明（可选）';
COMMENT ON COLUMN "im_message"."read_count" IS '已读人数 - 该消息已被多少人已读';
COMMENT ON COLUMN "im_message"."read_user_ids" IS '已读用户ID列表 - JSON数组格式，如 "[1,2,3]"';
COMMENT ON COLUMN "im_message"."last_read_time" IS '最后已读时间 - 该消息最后一次被已读的时间';
COMMENT ON COLUMN "im_message"."conversation_seq" IS '会话内递增序号（Redis INCR + DB 种子）';
COMMENT ON COLUMN "im_message"."at_user_ids" IS '被提及用户ID，逗号分隔；仅群聊有值';
COMMENT ON COLUMN "im_message"."at_all" IS '1=@所有人（仅群主/管理员可用）';

CREATE SEQUENCE IF NOT EXISTS "im_msg_forbidde_setting_msg_forbidden_id_seq";
-- im_msg_forbidde_setting
CREATE TABLE IF NOT EXISTS "im_msg_forbidde_setting" (
  "msg_forbidden_id" bigint DEFAULT nextval('im_msg_forbidde_setting_msg_forbidden_id_seq'::regclass) NOT NULL,
  "msg_forbidden_type" integer,
  "msg_forbidden_type_id" character varying(2000),
  "msg_forbidden_type_name" character varying(2000),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_msg_forbidde_setting_pkey" PRIMARY KEY ("msg_forbidden_id")
);
CREATE INDEX IF NOT EXISTS idx_im_msg_forbidde_setting_tenant_id ON im_msg_forbidde_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_msg_forbidde_del ON im_msg_forbidde_setting USING btree (del_flag);
COMMENT ON TABLE "im_msg_forbidde_setting" IS 'IM设置-禁用IM配置';

CREATE SEQUENCE IF NOT EXISTS "im_msg_jinyan_setting_msg_jinyan_id_seq";
-- im_msg_jinyan_setting
CREATE TABLE IF NOT EXISTS "im_msg_jinyan_setting" (
  "msg_jinyan_id" bigint DEFAULT nextval('im_msg_jinyan_setting_msg_jinyan_id_seq'::regclass) NOT NULL,
  "msg_jinyan_type" integer,
  "msg_jinyan_type_id" character varying(2000),
  "msg_jinyan_type_name" character varying(2000),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_msg_jinyan_setting_pkey" PRIMARY KEY ("msg_jinyan_id")
);
CREATE INDEX IF NOT EXISTS idx_im_msg_jinyan_setting_tenant_id ON im_msg_jinyan_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_msg_jinyan_del ON im_msg_jinyan_setting USING btree (del_flag);
COMMENT ON TABLE "im_msg_jinyan_setting" IS 'IM设置-全局禁言配置';

CREATE SEQUENCE IF NOT EXISTS "im_msg_monitoring_setting_msg_monitoring_id_seq";
-- im_msg_monitoring_setting
CREATE TABLE IF NOT EXISTS "im_msg_monitoring_setting" (
  "msg_monitoring_id" bigint DEFAULT nextval('im_msg_monitoring_setting_msg_monitoring_id_seq'::regclass) NOT NULL,
  "msg_monitoring_type" integer,
  "msg_monitoring_type_id" character varying(2000),
  "msg_monitoring_type_name" character varying(2000),
  "msg_quilt_monitoring_type" integer,
  "msg_quilt_monitoring_type_id" character varying(2000),
  "msg_quilt_monitoring_type_name" character varying(2000),
  "msg_monitoring_is_dalete" character varying(1) DEFAULT '0'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_msg_monitoring_setting_pkey" PRIMARY KEY ("msg_monitoring_id")
);
CREATE INDEX IF NOT EXISTS idx_im_msg_monitoring_setting_tenant_id ON im_msg_monitoring_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_msg_monitoring_del ON im_msg_monitoring_setting USING btree (del_flag);
COMMENT ON TABLE "im_msg_monitoring_setting" IS 'IM设置-聊天监控配置';

CREATE SEQUENCE IF NOT EXISTS "im_msg_recall_setting_msg_recall_id_seq";
-- im_msg_recall_setting
CREATE TABLE IF NOT EXISTS "im_msg_recall_setting" (
  "msg_recall_id" bigint DEFAULT nextval('im_msg_recall_setting_msg_recall_id_seq'::regclass) NOT NULL,
  "msg_recall_type" integer,
  "msg_recall_type_id" character varying(2000),
  "msg_recall_type_name" character varying(2000),
  "msg_recall_long_time" integer,
  "msg_recall_if_trace" character varying(1) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_msg_recall_setting_pkey" PRIMARY KEY ("msg_recall_id")
);
CREATE INDEX IF NOT EXISTS idx_im_msg_recall_setting_tenant_id ON im_msg_recall_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_msg_recall_del ON im_msg_recall_setting USING btree (del_flag);
COMMENT ON TABLE "im_msg_recall_setting" IS 'IM设置-可撤回配置';

CREATE SEQUENCE IF NOT EXISTS "im_msg_save_setting_msg_save_id_seq";
-- im_msg_save_setting
CREATE TABLE IF NOT EXISTS "im_msg_save_setting" (
  "msg_save_id" bigint DEFAULT nextval('im_msg_save_setting_msg_save_id_seq'::regclass) NOT NULL,
  "msg_save_type" integer,
  "msg_save_type_id" character varying(2000),
  "msg_save_type_name" character varying(2000),
  "msg_save_long_time" integer,
  "msg_save_unit" integer DEFAULT 1,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_msg_save_setting_pkey" PRIMARY KEY ("msg_save_id")
);
CREATE INDEX IF NOT EXISTS idx_im_msg_save_setting_tenant_id ON im_msg_save_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_msg_save_del ON im_msg_save_setting USING btree (del_flag);
COMMENT ON TABLE "im_msg_save_setting" IS 'IM设置-消息存储时长配置';

-- im_reply_rating
CREATE TABLE IF NOT EXISTS "im_reply_rating" (
  "rating_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "target_type" character varying(20) NOT NULL,
  "target_id" character varying(64) NOT NULL,
  "rating_type" integer NOT NULL,
  "rating_content" character varying(500),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_reply_rating_pkey" PRIMARY KEY ("rating_id")
);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_del_flag ON im_reply_rating USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_target ON im_reply_rating USING btree (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_tenant_id ON im_reply_rating USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_reply_rating_user_id ON im_reply_rating USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_reply_rating_del_flag ON im_reply_rating USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_reply_rating_target ON im_reply_rating USING btree (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_reply_rating_type ON im_reply_rating USING btree (rating_type);
CREATE INDEX IF NOT EXISTS idx_reply_rating_user_id ON im_reply_rating USING btree (user_id);
COMMENT ON TABLE "im_reply_rating" IS 'IM Reply Rating Table';
COMMENT ON COLUMN "im_reply_rating"."rating_id" IS 'Rating ID';
COMMENT ON COLUMN "im_reply_rating"."user_id" IS 'User ID';
COMMENT ON COLUMN "im_reply_rating"."target_type" IS 'Target type: AUTO_REPLY/ASSISTANT/WELCOME';
COMMENT ON COLUMN "im_reply_rating"."target_id" IS 'Target ID';
COMMENT ON COLUMN "im_reply_rating"."rating_type" IS 'Rating type: 1-LIKE, 2-DISLIKE';
COMMENT ON COLUMN "im_reply_rating"."rating_content" IS 'Rating content (optional)';
COMMENT ON COLUMN "im_reply_rating"."create_by" IS 'Creator';
COMMENT ON COLUMN "im_reply_rating"."create_time" IS 'Create time';
COMMENT ON COLUMN "im_reply_rating"."update_by" IS 'Updater';
COMMENT ON COLUMN "im_reply_rating"."update_time" IS 'Update time';
COMMENT ON COLUMN "im_reply_rating"."del_flag" IS 'Delete flag: 0-normal, 1-deleted';

-- im_session
CREATE TABLE IF NOT EXISTS "im_session" (
  "id" character varying(64) NOT NULL,
  "session_type" character varying(20) DEFAULT 'single'::character varying NOT NULL,
  "session_name" character varying(100),
  "avatar" character varying(500),
  "owner_id" character varying(32) NOT NULL,
  "target_user_id" character varying(32),
  "group_id" character varying(64),
  "last_message_id" character varying(64),
  "last_message_content" character varying(1000),
  "last_message_type" character varying(20),
  "last_message_time" timestamp(6) without time zone,
  "unread_count" integer DEFAULT 0,
  "is_top" character varying(1) DEFAULT '0'::character varying,
  "is_muted" character varying(1) DEFAULT '0'::character varying,
  "status" character varying(1) DEFAULT '0'::character varying,
  "ext_data" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "mention_unread" integer DEFAULT 0 NOT NULL,
  "clear_time" timestamp without time zone,
  CONSTRAINT "im_session_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_session_group ON im_session USING btree (group_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_im_session_group_unique ON im_session USING btree (owner_id, group_id) WHERE (((session_type)::text = 'group'::text) AND ((del_flag)::text = '0'::text));
CREATE INDEX IF NOT EXISTS idx_im_session_owner ON im_session USING btree (owner_id, is_top DESC, last_message_time DESC);
CREATE UNIQUE INDEX IF NOT EXISTS idx_im_session_single_unique ON im_session USING btree (owner_id, target_user_id) WHERE (((session_type)::text = 'single'::text) AND ((del_flag)::text = '0'::text));
CREATE INDEX IF NOT EXISTS idx_im_session_target_user_id ON im_session USING btree (target_user_id);
CREATE INDEX IF NOT EXISTS idx_im_session_tenant_id ON im_session USING btree (tenant_id);
COMMENT ON TABLE "im_session" IS 'IM会话表';
COMMENT ON COLUMN "im_session"."id" IS '会话ID';
COMMENT ON COLUMN "im_session"."session_type" IS '会话类型: single-单聊 group-群聊';
COMMENT ON COLUMN "im_session"."owner_id" IS '会话所有者用户ID';
COMMENT ON COLUMN "im_session"."target_user_id" IS '对方用户ID';
COMMENT ON COLUMN "im_session"."group_id" IS '群组ID';
COMMENT ON COLUMN "im_session"."mention_unread" IS '本会话未读@我条数，与会话未读数独立';
COMMENT ON COLUMN "im_session"."clear_time" IS '按用户清空聊天记录的水印：该时刻之前的消息对本会话所有者不可见；NULL 表示从未清空过';

CREATE SEQUENCE IF NOT EXISTS "im_session_key_id_seq";
-- im_session_key
CREATE TABLE IF NOT EXISTS "im_session_key" (
  "id" bigint DEFAULT nextval('im_session_key_id_seq'::regclass) NOT NULL,
  "session_id" character varying(64) NOT NULL,
  "session_type" character varying(20) DEFAULT 'friend'::character varying NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "peer_user_id" character varying(64),
  "encrypted_shared_key" text,
  "key_version" integer DEFAULT 1,
  "is_valid" boolean DEFAULT true,
  "expire_time" timestamp(6) without time zone,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_time" timestamp(6) without time zone,
  "is_deleted" smallint DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_session_key_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_session_key_tenant_id ON im_session_key USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_sk_expire ON im_session_key USING btree (expire_time);
CREATE INDEX IF NOT EXISTS idx_im_sk_session ON im_session_key USING btree (session_id);
CREATE INDEX IF NOT EXISTS idx_im_sk_user ON im_session_key USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_sk_valid ON im_session_key USING btree (is_valid);
COMMENT ON TABLE "im_session_key" IS 'IM加密会话密钥表';
COMMENT ON COLUMN "im_session_key"."session_id" IS '会话ID(用户ID或群ID)';
COMMENT ON COLUMN "im_session_key"."session_type" IS '会话类型: friend-私聊 group-群聊';
COMMENT ON COLUMN "im_session_key"."user_id" IS '用户ID';
COMMENT ON COLUMN "im_session_key"."peer_user_id" IS '对方用户ID(私聊时)';
COMMENT ON COLUMN "im_session_key"."encrypted_shared_key" IS '加密的共享密钥';
COMMENT ON COLUMN "im_session_key"."key_version" IS '密钥版本号';
COMMENT ON COLUMN "im_session_key"."is_valid" IS '密钥是否有效';
COMMENT ON COLUMN "im_session_key"."expire_time" IS '密钥过期时间';

-- im_settings_corner
CREATE TABLE IF NOT EXISTS "im_settings_corner" (
  "left_corner_id" character varying(64) NOT NULL,
  "photo" character varying(500),
  "corner_url" character varying(500),
  "url_type" integer,
  "left_corner_position" character varying(20),
  "overall_arrangement" character varying(20),
  "url_content" text,
  "authority_management" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_settings_corner_pkey" PRIMARY KEY ("left_corner_id")
);
CREATE INDEX IF NOT EXISTS idx_im_settings_corner_tenant_id ON im_settings_corner USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_settings_corner_del ON im_settings_corner USING btree (del_flag);
COMMENT ON TABLE "im_settings_corner" IS 'IM设置-左上角自定义';

-- im_settings_custom_list
CREATE TABLE IF NOT EXISTS "im_settings_custom_list" (
  "custom_list_id" character varying(64) NOT NULL,
  "list_name" character varying(100),
  "photo" character varying(500),
  "custom_list_url" character varying(200),
  "url_type" integer,
  "url_content" text,
  "authority_management" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_settings_custom_list_pkey" PRIMARY KEY ("custom_list_id")
);
CREATE INDEX IF NOT EXISTS idx_im_settings_custom_list_tenant_id ON im_settings_custom_list USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_settings_custom_list_del ON im_settings_custom_list USING btree (del_flag);
COMMENT ON TABLE "im_settings_custom_list" IS 'IM设置-列表自定义（首页快捷链接）';

CREATE SEQUENCE IF NOT EXISTS "im_sync_device_id_seq";
-- im_sync_device
CREATE TABLE IF NOT EXISTS "im_sync_device" (
  "id" bigint DEFAULT nextval('im_sync_device_id_seq'::regclass) NOT NULL,
  "device_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "device_name" character varying(100),
  "device_type" character varying(20),
  "device_version" character varying(50),
  "last_active_time" timestamp(6) without time zone,
  "last_sync_time" timestamp(6) without time zone,
  "is_online" boolean DEFAULT false,
  "client_ip" character varying(50),
  "os_version" character varying(50),
  "app_version" character varying(50),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_sync_device_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_sync_device_tenant_id ON im_sync_device USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sync_device_active ON im_sync_device USING btree (last_active_time DESC);
CREATE INDEX IF NOT EXISTS idx_sync_device_online ON im_sync_device USING btree (is_online) WHERE (is_online = true);
CREATE INDEX IF NOT EXISTS idx_sync_device_user ON im_sync_device USING btree (user_id);
COMMENT ON TABLE "im_sync_device" IS 'IM synchronization device table';
COMMENT ON COLUMN "im_sync_device"."id" IS 'Primary key ID';
COMMENT ON COLUMN "im_sync_device"."device_id" IS 'Device unique identifier';
COMMENT ON COLUMN "im_sync_device"."user_id" IS 'User ID';
COMMENT ON COLUMN "im_sync_device"."device_name" IS 'Device name';
COMMENT ON COLUMN "im_sync_device"."device_type" IS 'Device type: WEB/MOBILE/PC';
COMMENT ON COLUMN "im_sync_device"."device_version" IS 'Device version';
COMMENT ON COLUMN "im_sync_device"."last_active_time" IS 'Last active time';
COMMENT ON COLUMN "im_sync_device"."last_sync_time" IS 'Last synchronization time';
COMMENT ON COLUMN "im_sync_device"."is_online" IS 'Is online';
COMMENT ON COLUMN "im_sync_device"."client_ip" IS 'Client IP address';
COMMENT ON COLUMN "im_sync_device"."os_version" IS 'Operating system version';
COMMENT ON COLUMN "im_sync_device"."app_version" IS 'Application version';
COMMENT ON COLUMN "im_sync_device"."create_time" IS 'Create time';
COMMENT ON COLUMN "im_sync_device"."update_time" IS 'Update time';

CREATE SEQUENCE IF NOT EXISTS "im_sync_record_sync_id_seq";
-- im_sync_record
CREATE TABLE IF NOT EXISTS "im_sync_record" (
  "sync_id" bigint DEFAULT nextval('im_sync_record_sync_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "device_id" character varying(64),
  "session_type" character varying(20),
  "last_sync_msg_id" character varying(32),
  "last_sync_time" timestamp(6) without time zone,
  "sync_status" character varying(20) DEFAULT 'SUCCESS'::character varying,
  "sync_type" character varying(20),
  "sync_data" jsonb,
  "error_message" character varying(500),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_sync_record_pkey" PRIMARY KEY ("sync_id")
);
CREATE INDEX IF NOT EXISTS idx_im_sync_record_tenant_id ON im_sync_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sync_record_device ON im_sync_record USING btree (device_id);
CREATE INDEX IF NOT EXISTS idx_sync_record_status ON im_sync_record USING btree (sync_status);
CREATE INDEX IF NOT EXISTS idx_sync_record_time ON im_sync_record USING btree (last_sync_time DESC);
CREATE INDEX IF NOT EXISTS idx_sync_record_type ON im_sync_record USING btree (sync_type);
CREATE INDEX IF NOT EXISTS idx_sync_record_user ON im_sync_record USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_sync_record_user_device ON im_sync_record USING btree (user_id, device_id);
COMMENT ON TABLE "im_sync_record" IS 'IM synchronization record table';
COMMENT ON COLUMN "im_sync_record"."sync_id" IS 'Synchronization record ID';
COMMENT ON COLUMN "im_sync_record"."user_id" IS 'User ID';
COMMENT ON COLUMN "im_sync_record"."device_id" IS 'Device ID';
COMMENT ON COLUMN "im_sync_record"."session_type" IS 'Session type: friend-private, group-group chat';
COMMENT ON COLUMN "im_sync_record"."last_sync_msg_id" IS 'Last synchronized message ID';
COMMENT ON COLUMN "im_sync_record"."last_sync_time" IS 'Last synchronization time';
COMMENT ON COLUMN "im_sync_record"."sync_status" IS 'Synchronization status: SUCCESS/FAILED/PENDING';
COMMENT ON COLUMN "im_sync_record"."sync_type" IS 'Synchronization type: MESSAGE/SESSION/CONTACT/SETTING';
COMMENT ON COLUMN "im_sync_record"."sync_data" IS 'Synchronized detailed data';
COMMENT ON COLUMN "im_sync_record"."error_message" IS 'Error message';
COMMENT ON COLUMN "im_sync_record"."create_time" IS 'Create time';

-- im_sys_msg_content
CREATE TABLE IF NOT EXISTS "im_sys_msg_content" (
  "msg_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "to_user_id" character varying(64) NOT NULL,
  "title_id" integer,
  "title" character varying(200),
  "content" text,
  "content_url" character varying(500),
  "content_type" character varying(50) DEFAULT 'TEXT'::character varying NOT NULL,
  "timestamp" timestamp(6) without time zone NOT NULL,
  "read_state" smallint DEFAULT 1 NOT NULL,
  "msg_receive_type" smallint DEFAULT 1 NOT NULL,
  "log_id" character varying(64),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_sys_msg_content_pkey" PRIMARY KEY ("msg_id")
);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_read_state ON im_sys_msg_content USING btree (read_state);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_timestamp ON im_sys_msg_content USING btree ("timestamp" DESC);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_to_user_id ON im_sys_msg_content USING btree (to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_sys_message_user_unread ON im_sys_msg_content USING btree (to_user_id, read_state);
CREATE INDEX IF NOT EXISTS idx_im_sys_msg_content_tenant_id ON im_sys_msg_content USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_sys_read ON im_sys_msg_content USING btree (to_user_id, read_state);
CREATE INDEX IF NOT EXISTS idx_im_sys_to_user_id ON im_sys_msg_content USING btree (to_user_id);
CREATE INDEX IF NOT EXISTS idx_sys_msg_cover_unread ON im_sys_msg_content USING btree (to_user_id, "timestamp" DESC) WHERE (read_state = 0);
CREATE INDEX IF NOT EXISTS idx_sys_msg_cover_user ON im_sys_msg_content USING btree (to_user_id, read_state, "timestamp" DESC);
CREATE INDEX IF NOT EXISTS idx_sys_msg_day ON im_sys_msg_content USING btree (to_user_id, date_trunc('day'::text, "timestamp"));
CREATE INDEX IF NOT EXISTS idx_sys_msg_month ON im_sys_msg_content USING btree (to_user_id, date_trunc('month'::text, "timestamp"));
CREATE INDEX IF NOT EXISTS idx_sys_msg_unread ON im_sys_msg_content USING btree (to_user_id, "timestamp" DESC) WHERE (read_state = 0);
COMMENT ON TABLE "im_sys_msg_content" IS '系统消息表';
COMMENT ON COLUMN "im_sys_msg_content"."msg_id" IS '消息ID';
COMMENT ON COLUMN "im_sys_msg_content"."user_id" IS '发送人ID';
COMMENT ON COLUMN "im_sys_msg_content"."to_user_id" IS '接收人ID';
COMMENT ON COLUMN "im_sys_msg_content"."title_id" IS '标题ID';
COMMENT ON COLUMN "im_sys_msg_content"."title" IS '消息标题';
COMMENT ON COLUMN "im_sys_msg_content"."content" IS '消息内容';
COMMENT ON COLUMN "im_sys_msg_content"."content_url" IS '内容链接';
COMMENT ON COLUMN "im_sys_msg_content"."content_type" IS '内容类型';
COMMENT ON COLUMN "im_sys_msg_content"."timestamp" IS '消息时间戳';
COMMENT ON COLUMN "im_sys_msg_content"."read_state" IS '是否已读 0:已读 1:未读';
COMMENT ON COLUMN "im_sys_msg_content"."msg_receive_type" IS '是否收到 0:已收 1:未收';
COMMENT ON COLUMN "im_sys_msg_content"."log_id" IS '日志ID';

CREATE SEQUENCE IF NOT EXISTS "im_top_left_corner_id_seq";
-- im_top_left_corner
CREATE TABLE IF NOT EXISTS "im_top_left_corner" (
  "id" bigint DEFAULT nextval('im_top_left_corner_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "corner_name" character varying(100),
  "photo" character varying(500),
  "corner_position" character varying(20) DEFAULT 'TOP_LEFT'::character varying,
  "corner_type" character varying(20) DEFAULT 'LINK'::character varying,
  "corner_url" character varying(500),
  "url_type" character varying(20) DEFAULT 'LINK'::character varying,
  "url_content" character varying(500),
  "corner_order" integer DEFAULT 0,
  "is_enabled" boolean DEFAULT true,
  "show_condition" character varying(200),
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "click_count" integer DEFAULT 0,
  "show_count" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "front_zone" character varying(32),
  CONSTRAINT "im_top_left_corner_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_corner_del_flag ON im_top_left_corner USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_corner_enabled ON im_top_left_corner USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_corner_order ON im_top_left_corner USING btree (corner_order);
CREATE INDEX IF NOT EXISTS idx_corner_position ON im_top_left_corner USING btree (corner_position);
CREATE INDEX IF NOT EXISTS idx_corner_time ON im_top_left_corner USING btree (start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_corner_user_id ON im_top_left_corner USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_top_left_corner_tenant_id ON im_top_left_corner USING btree (tenant_id);
COMMENT ON TABLE "im_top_left_corner" IS 'IM Corner UI Customization Table';
COMMENT ON COLUMN "im_top_left_corner"."id" IS 'Primary key';
COMMENT ON COLUMN "im_top_left_corner"."user_id" IS 'Owner user ID';
COMMENT ON COLUMN "im_top_left_corner"."corner_name" IS 'Corner name';
COMMENT ON COLUMN "im_top_left_corner"."photo" IS 'Icon URL';
COMMENT ON COLUMN "im_top_left_corner"."corner_position" IS 'Corner position: TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT';
COMMENT ON COLUMN "im_top_left_corner"."corner_type" IS 'Corner type: LINK, MINIPROGRAM, H5, NATIVE';
COMMENT ON COLUMN "im_top_left_corner"."corner_url" IS 'Click jump URL';
COMMENT ON COLUMN "im_top_left_corner"."url_type" IS 'URL type: LINK, MINIPROGRAM, H5, NATIVE';
COMMENT ON COLUMN "im_top_left_corner"."url_content" IS 'Miniprogram original ID / H5 page path / etc';
COMMENT ON COLUMN "im_top_left_corner"."corner_order" IS 'Display order';
COMMENT ON COLUMN "im_top_left_corner"."is_enabled" IS 'Is enabled';
COMMENT ON COLUMN "im_top_left_corner"."show_condition" IS 'Show condition (JSON format)';
COMMENT ON COLUMN "im_top_left_corner"."start_time" IS 'Start display time';
COMMENT ON COLUMN "im_top_left_corner"."end_time" IS 'End display time';
COMMENT ON COLUMN "im_top_left_corner"."click_count" IS 'Click count';
COMMENT ON COLUMN "im_top_left_corner"."show_count" IS 'Show count';
COMMENT ON COLUMN "im_top_left_corner"."create_by" IS 'Creator';
COMMENT ON COLUMN "im_top_left_corner"."create_time" IS 'Create time';
COMMENT ON COLUMN "im_top_left_corner"."update_by" IS 'Updater';
COMMENT ON COLUMN "im_top_left_corner"."update_time" IS 'Update time';
COMMENT ON COLUMN "im_top_left_corner"."del_flag" IS 'Delete flag';
COMMENT ON COLUMN "im_top_left_corner"."remark" IS 'Remark';
COMMENT ON COLUMN "im_top_left_corner"."front_zone" IS '前端应用面板分区：top / rightTop / rightCenter / rightBottom；为空或未知值按 top 处理（见 FrontZone 值对象）';

-- im_topping_user
CREATE TABLE IF NOT EXISTS "im_topping_user" (
  "id" bigint NOT NULL,
  "to_user_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "is_show" smallint DEFAULT 1 NOT NULL,
  "type" character varying(20) DEFAULT 'friend'::character varying NOT NULL,
  "create_date" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_topping_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_is_show ON im_topping_user USING btree (is_show);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_tenant_id ON im_topping_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_to_user ON im_topping_user USING btree (to_user_id);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_type ON im_topping_user USING btree (type);
CREATE INDEX IF NOT EXISTS idx_im_topping_user_user_id ON im_topping_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_topping_user_uid ON im_topping_user USING btree (user_id);
COMMENT ON TABLE "im_topping_user" IS '置顶会话表';

CREATE SEQUENCE IF NOT EXISTS "im_user_public_key_id_seq";
-- im_user_public_key
CREATE TABLE IF NOT EXISTS "im_user_public_key" (
  "id" bigint DEFAULT nextval('im_user_public_key_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "public_key" text NOT NULL,
  "status" smallint DEFAULT 1,
  "is_active" boolean DEFAULT true,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_time" timestamp(6) without time zone,
  "is_deleted" smallint DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "im_user_public_key_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_upk_active ON im_user_public_key USING btree (is_active);
CREATE INDEX IF NOT EXISTS idx_im_upk_status ON im_user_public_key USING btree (status);
CREATE INDEX IF NOT EXISTS idx_im_upk_user_id ON im_user_public_key USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_im_user_public_key_tenant_id ON im_user_public_key USING btree (tenant_id);
COMMENT ON TABLE "im_user_public_key" IS 'IM用户公钥表';
COMMENT ON COLUMN "im_user_public_key"."user_id" IS '用户ID';
COMMENT ON COLUMN "im_user_public_key"."public_key" IS '用户公钥(Base64编码)';
COMMENT ON COLUMN "im_user_public_key"."status" IS '状态: 0-无效 1-有效';
COMMENT ON COLUMN "im_user_public_key"."is_active" IS '是否当前使用';
COMMENT ON COLUMN "im_user_public_key"."create_time" IS '创建时间';
COMMENT ON COLUMN "im_user_public_key"."update_time" IS '更新时间';

