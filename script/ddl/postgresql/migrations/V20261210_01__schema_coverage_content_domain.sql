-- ============================================================================
-- V20261210_01  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（content_domain）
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

CREATE SEQUENCE IF NOT EXISTS "article_info_id_seq";
-- article_info
CREATE TABLE IF NOT EXISTS "article_info" (
  "id" bigint DEFAULT nextval('article_info_id_seq'::regclass) NOT NULL,
  "article_title" character varying(200) NOT NULL,
  "article_content" text,
  "module_id" character varying(64),
  "column_id" character varying(64),
  "class_id" character varying(64),
  "user_id" character varying(64),
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "read_count" integer DEFAULT 0,
  "like_count" integer DEFAULT 0,
  "comment_count" integer DEFAULT 0,
  "share_count" integer DEFAULT 0,
  "top_flag" character(1) DEFAULT '0'::bpchar,
  "top_date" timestamp(6) without time zone,
  "elite_flag" character(1) DEFAULT '0'::bpchar,
  "elite_date" timestamp(6) without time zone,
  "audit_status" character(1) DEFAULT '0'::bpchar,
  "audit_date" timestamp(6) without time zone,
  "audit_user_id" character varying(64),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "send_id" character varying(64),
  "is_top" character(1) DEFAULT '0'::bpchar,
  "is_fine" character(1) DEFAULT '0'::bpchar,
  "status" character(1) DEFAULT '2'::bpchar,
  "article_type" character varying(64),
  "content_id" character varying(64),
  "group_id" character varying(64),
  "home_page_type" character varying(32),
  "home_page_imag" character varying(1000),
  "create_date" timestamp(6) without time zone,
  "update_date" timestamp(6) without time zone,
  CONSTRAINT "article_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ai_audit ON article_info USING btree (audit_status);
CREATE INDEX IF NOT EXISTS idx_ai_class ON article_info USING btree (class_id);
CREATE INDEX IF NOT EXISTS idx_ai_column ON article_info USING btree (column_id);
CREATE INDEX IF NOT EXISTS idx_ai_del ON article_info USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ai_elite ON article_info USING btree (elite_flag);
CREATE INDEX IF NOT EXISTS idx_ai_module ON article_info USING btree (module_id);
CREATE INDEX IF NOT EXISTS idx_ai_top ON article_info USING btree (top_flag);
CREATE INDEX IF NOT EXISTS idx_ai_user ON article_info USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_article_info_tenant_id ON article_info USING btree (tenant_id);
COMMENT ON TABLE "article_info" IS '文章信息表';
COMMENT ON COLUMN "article_info"."top_flag" IS '0取消置顶 1置顶';
COMMENT ON COLUMN "article_info"."elite_flag" IS '0取消加精 1加精';
COMMENT ON COLUMN "article_info"."audit_status" IS '0待审批 1审批通过 2审批退回';

CREATE SEQUENCE IF NOT EXISTS "article_reply_content_id_seq";
-- article_reply_content
CREATE TABLE IF NOT EXISTS "article_reply_content" (
  "id" bigint DEFAULT nextval('article_reply_content_id_seq'::regclass) NOT NULL,
  "handler_reply_content" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "article_reply_content_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_arc_del ON article_reply_content USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_article_reply_content_tenant_id ON article_reply_content USING btree (tenant_id);
COMMENT ON TABLE "article_reply_content" IS '文章评论内容表';

CREATE SEQUENCE IF NOT EXISTS "article_reply_info_id_seq";
-- article_reply_info
CREATE TABLE IF NOT EXISTS "article_reply_info" (
  "id" bigint DEFAULT nextval('article_reply_info_id_seq'::regclass) NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "reply_id" character varying(64),
  "user_id" character varying(64),
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "top_flag" character(1) DEFAULT '0'::bpchar,
  "top_date" timestamp(6) without time zone,
  "elite_flag" character(1) DEFAULT '0'::bpchar,
  "elite_date" timestamp(6) without time zone,
  "audit_status" character(1) DEFAULT '0'::bpchar,
  "audit_date" timestamp(6) without time zone,
  "audit_user_id" character varying(64),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "article_reply_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ari_article ON article_reply_info USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_ari_reply ON article_reply_info USING btree (reply_id);
CREATE INDEX IF NOT EXISTS idx_ari_user ON article_reply_info USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_article_reply_info_tenant_id ON article_reply_info USING btree (tenant_id);
COMMENT ON TABLE "article_reply_info" IS '文章评论表';

CREATE SEQUENCE IF NOT EXISTS "community_activity_id_seq";
-- community_activity
CREATE TABLE IF NOT EXISTS "community_activity" (
  "id" bigint DEFAULT nextval('community_activity_id_seq'::regclass) NOT NULL,
  "title" character varying(200) NOT NULL,
  "content" text,
  "cover_url" character varying(500),
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "location" character varying(200),
  "max_participants" integer DEFAULT 0,
  "current_participants" integer DEFAULT 0,
  "activity_type" character varying(50),
  "status" character varying(20) DEFAULT 'published'::character varying,
  "is_award" character(1) DEFAULT '0'::bpchar,
  "award_content" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_activity_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ca_create_time ON community_activity USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_ca_del ON community_activity USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ca_status ON community_activity USING btree (status);
CREATE INDEX IF NOT EXISTS idx_ca_time ON community_activity USING btree (start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_community_activity_tenant_id ON community_activity USING btree (tenant_id);
COMMENT ON TABLE "community_activity" IS '社区活动表';
COMMENT ON COLUMN "community_activity"."status" IS 'draft/published/ongoing/ended/cancelled';
COMMENT ON COLUMN "community_activity"."is_award" IS '0无奖励 1有奖励';

CREATE SEQUENCE IF NOT EXISTS "community_activity_registration_id_seq";
-- community_activity_registration
CREATE TABLE IF NOT EXISTS "community_activity_registration" (
  "id" bigint DEFAULT nextval('community_activity_registration_id_seq'::regclass) NOT NULL,
  "activity_id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "real_name" character varying(100),
  "phone" character varying(20),
  "email" character varying(100),
  "company" character varying(200),
  "department" character varying(200),
  "job_title" character varying(100),
  "remarks" character varying(500),
  "registration_time" timestamp(6) without time zone,
  "status" character varying(20) DEFAULT 'registered'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_activity_registration_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_car_activity_user ON community_activity_registration USING btree (activity_id, user_id) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_careg_activity ON community_activity_registration USING btree (activity_id);
CREATE INDEX IF NOT EXISTS idx_careg_del ON community_activity_registration USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_careg_user ON community_activity_registration USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_activity_registration_tenant_id ON community_activity_registration USING btree (tenant_id);
COMMENT ON TABLE "community_activity_registration" IS '活动报名表';
COMMENT ON COLUMN "community_activity_registration"."status" IS 'registered/cancelled/checked_in/attended';

CREATE SEQUENCE IF NOT EXISTS "community_activity_signin_id_seq";
-- community_activity_signin
CREATE TABLE IF NOT EXISTS "community_activity_signin" (
  "id" bigint DEFAULT nextval('community_activity_signin_id_seq'::regclass) NOT NULL,
  "activity_id" bigint NOT NULL,
  "registration_id" bigint,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "sign_in_time" timestamp(6) without time zone,
  "sign_in_location" character varying(200),
  "sign_in_photo" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_activity_signin_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cas_activity ON community_activity_signin USING btree (activity_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_cas_activity_user ON community_activity_signin USING btree (activity_id, user_id) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_cas_user ON community_activity_signin USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_activity_signin_tenant_id ON community_activity_signin USING btree (tenant_id);
COMMENT ON TABLE "community_activity_signin" IS '活动签到表';

CREATE SEQUENCE IF NOT EXISTS "community_activity_work_id_seq";
-- community_activity_work
CREATE TABLE IF NOT EXISTS "community_activity_work" (
  "id" bigint DEFAULT nextval('community_activity_work_id_seq'::regclass) NOT NULL,
  "activity_id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "title" character varying(200),
  "content" text,
  "file_urls" text,
  "work_status" character varying(20) DEFAULT 'pending'::character varying,
  "audit_user_id" character varying(64),
  "audit_user_name" character varying(100),
  "audit_time" timestamp(6) without time zone,
  "audit_remarks" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_activity_work_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_caw_activity ON community_activity_work USING btree (activity_id);
CREATE INDEX IF NOT EXISTS idx_caw_status ON community_activity_work USING btree (work_status);
CREATE INDEX IF NOT EXISTS idx_caw_user ON community_activity_work USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_activity_work_tenant_id ON community_activity_work USING btree (tenant_id);
COMMENT ON TABLE "community_activity_work" IS '活动作品表';
COMMENT ON COLUMN "community_activity_work"."work_status" IS 'pending/approved/rejected';

CREATE SEQUENCE IF NOT EXISTS "community_article_collection_id_seq";
-- community_article_collection
CREATE TABLE IF NOT EXISTS "community_article_collection" (
  "id" bigint DEFAULT nextval('community_article_collection_id_seq'::regclass) NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "user_name" character varying(100),
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_article_collection_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cac_article ON community_article_collection USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_cac_user ON community_article_collection USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_article_collection_tenant_id ON community_article_collection USING btree (tenant_id);
COMMENT ON TABLE "community_article_collection" IS '社区文章收藏表';

CREATE SEQUENCE IF NOT EXISTS "community_article_like_id_seq";
-- community_article_like
CREATE TABLE IF NOT EXISTS "community_article_like" (
  "id" bigint DEFAULT nextval('community_article_like_id_seq'::regclass) NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "user_name" character varying(100),
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_article_like_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cal_article ON community_article_like USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_cal_user ON community_article_like USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_article_like_tenant_id ON community_article_like USING btree (tenant_id);
COMMENT ON TABLE "community_article_like" IS '社区文章点赞表';

CREATE SEQUENCE IF NOT EXISTS "community_article_read_id_seq";
-- community_article_read
CREATE TABLE IF NOT EXISTS "community_article_read" (
  "id" bigint DEFAULT nextval('community_article_read_id_seq'::regclass) NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "read_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_article_read_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_car_article ON community_article_read USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_car_user ON community_article_read USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_community_article_read_tenant_id ON community_article_read USING btree (tenant_id);
COMMENT ON TABLE "community_article_read" IS '社区文章阅读记录表';

CREATE SEQUENCE IF NOT EXISTS "community_notice_id_seq";
-- community_notice
CREATE TABLE IF NOT EXISTS "community_notice" (
  "id" bigint DEFAULT nextval('community_notice_id_seq'::regclass) NOT NULL,
  "type" character varying(20) NOT NULL,
  "title" character varying(200),
  "content" character varying(1000),
  "source_type" character varying(20),
  "source_id" character varying(64),
  "source_user_id" character varying(64),
  "source_user_name" character varying(100),
  "target_user_id" character varying(64) NOT NULL,
  "url" character varying(500),
  "is_read" character(1) DEFAULT '0'::bpchar,
  "read_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_notice_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cn_create_time ON community_notice USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_cn_del ON community_notice USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_cn_is_read ON community_notice USING btree (is_read);
CREATE INDEX IF NOT EXISTS idx_cn_source_user ON community_notice USING btree (source_user_id);
CREATE INDEX IF NOT EXISTS idx_cn_target_user ON community_notice USING btree (target_user_id);
CREATE INDEX IF NOT EXISTS idx_cn_type ON community_notice USING btree (type);
CREATE INDEX IF NOT EXISTS idx_community_notice_tenant_id ON community_notice USING btree (tenant_id);
COMMENT ON TABLE "community_notice" IS '社区通知表';
COMMENT ON COLUMN "community_notice"."type" IS 'article_like/article_comment/article_follow/activity_apply/work_submit/work_audit/@mention/system';
COMMENT ON COLUMN "community_notice"."is_read" IS '0未读 1已读';

-- community_points_account
CREATE TABLE IF NOT EXISTS "community_points_account" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(64),
  "total_points" integer DEFAULT 0 NOT NULL,
  "frozen_points" integer DEFAULT 0 NOT NULL,
  "available_points" integer DEFAULT 0 NOT NULL,
  "version" integer DEFAULT 0 NOT NULL,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_code" character varying(32) DEFAULT 'default'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_points_account_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_community_points_account_tenant_id ON community_points_account USING btree (tenant_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_community_points_account_user ON community_points_account USING btree (user_id);
COMMENT ON TABLE "community_points_account" IS '用户积分账户';
COMMENT ON COLUMN "community_points_account"."user_id" IS '用户ID';
COMMENT ON COLUMN "community_points_account"."user_name" IS '用户名称';
COMMENT ON COLUMN "community_points_account"."total_points" IS '总积分';
COMMENT ON COLUMN "community_points_account"."frozen_points" IS '冻结中（悬赏未结算）';
COMMENT ON COLUMN "community_points_account"."available_points" IS '可用 = total - frozen';
COMMENT ON COLUMN "community_points_account"."version" IS '乐观锁版本';

-- community_points_record
CREATE TABLE IF NOT EXISTS "community_points_record" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "biz_type" character varying(32) NOT NULL,
  "ref_id" bigint,
  "delta" integer NOT NULL,
  "before_points" integer,
  "after_points" integer,
  "remark" character varying(255),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_code" character varying(32) DEFAULT 'default'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_points_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_community_points_record_tenant_id ON community_points_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_community_points_record_user ON community_points_record USING btree (user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_community_points_record_user_time ON community_points_record USING btree (user_id, create_time DESC);
COMMENT ON TABLE "community_points_record" IS '积分流水';
COMMENT ON COLUMN "community_points_record"."user_id" IS '用户ID';
COMMENT ON COLUMN "community_points_record"."biz_type" IS '业务类型：REWARD_FREEZE / REWARD_SETTLE / REWARD_REFUND / ANSWER_REWARD / DAILY_SIGN / ADMIN_ADJUST';
COMMENT ON COLUMN "community_points_record"."ref_id" IS '关联问题/回答 ID';
COMMENT ON COLUMN "community_points_record"."delta" IS '积分变动（正加负减）';
COMMENT ON COLUMN "community_points_record"."before_points" IS '变动前可用积分';
COMMENT ON COLUMN "community_points_record"."after_points" IS '变动后可用积分';

CREATE SEQUENCE IF NOT EXISTS "community_user_info_id_seq";
-- community_user_info
CREATE TABLE IF NOT EXISTS "community_user_info" (
  "id" bigint DEFAULT nextval('community_user_info_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "follow_count" integer DEFAULT 0,
  "fans_count" integer DEFAULT 0,
  "article_count" integer DEFAULT 0,
  "like_count" integer DEFAULT 0,
  "comment_count" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_user_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_community_user_info_tenant_id ON community_user_info USING btree (tenant_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_cui_user ON community_user_info USING btree (user_id);
COMMENT ON TABLE "community_user_info" IS '社区用户信息表';

CREATE SEQUENCE IF NOT EXISTS "community_weibo_id_seq";
-- community_weibo
CREATE TABLE IF NOT EXISTS "community_weibo" (
  "id" bigint DEFAULT nextval('community_weibo_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "user_photo" character varying(500),
  "content" text,
  "image_urls" text,
  "video_url" character varying(500),
  "at_user_ids" character varying(500),
  "at_user_names" character varying(500),
  "topic_ids" character varying(500),
  "topic_names" character varying(500),
  "forward_id" bigint,
  "forward_user_id" character varying(64),
  "forward_content" text,
  "like_count" integer DEFAULT 0,
  "comment_count" integer DEFAULT 0,
  "forward_count" integer DEFAULT 0,
  "read_count" integer DEFAULT 0,
  "status" character varying(20) DEFAULT 'published'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "location" character varying(200),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "community_weibo_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_community_weibo_tenant_id ON community_weibo USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_cw_create_time ON community_weibo USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_cw_del ON community_weibo USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_cw_forward ON community_weibo USING btree (forward_id);
CREATE INDEX IF NOT EXISTS idx_cw_status ON community_weibo USING btree (status);
CREATE INDEX IF NOT EXISTS idx_cw_topic ON community_weibo USING btree (topic_ids);
CREATE INDEX IF NOT EXISTS idx_cw_user ON community_weibo USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_cw_user_time ON community_weibo USING btree (user_id, create_time DESC);
COMMENT ON TABLE "community_weibo" IS '微博表（增强版）';
COMMENT ON COLUMN "community_weibo"."location" IS '发布位置信息';

-- info_article
CREATE TABLE IF NOT EXISTS "info_article" (
  "id" bigint NOT NULL,
  "article_title" character varying(200) NOT NULL,
  "article_content" text NOT NULL,
  "module_id" character varying(64) DEFAULT NULL::character varying,
  "column_id" character varying(64) DEFAULT NULL::character varying,
  "class_id" character varying(64) DEFAULT NULL::character varying,
  "user_id" character varying(64) DEFAULT NULL::character varying,
  "user_name" character varying(100) DEFAULT NULL::character varying,
  "user_photo" character varying(500) DEFAULT NULL::character varying,
  "read_count" integer DEFAULT 0 NOT NULL,
  "like_count" integer DEFAULT 0 NOT NULL,
  "comment_count" integer DEFAULT 0 NOT NULL,
  "share_count" integer DEFAULT 0 NOT NULL,
  "top_flag" character(1) DEFAULT '0'::bpchar,
  "top_date" timestamp(6) without time zone,
  "elite_flag" character(1) DEFAULT '0'::bpchar,
  "elite_date" timestamp(6) without time zone,
  "audit_status" character(1) DEFAULT '0'::bpchar,
  "audit_date" timestamp(6) without time zone,
  "audit_user_id" character varying(64) DEFAULT NULL::character varying,
  "audit_remark" character varying(500) DEFAULT NULL::character varying,
  "banner_flag" character(1) DEFAULT '0'::bpchar,
  "video_type" character varying(20) DEFAULT NULL::character varying,
  "online_video" character varying(500) DEFAULT NULL::character varying,
  "video_url" character varying(500) DEFAULT NULL::character varying,
  "special" character varying(64) DEFAULT NULL::character varying,
  "class_if_cation" character varying(64) DEFAULT NULL::character varying,
  "catalogue" character varying(64) DEFAULT NULL::character varying,
  "show_company_user" character varying(4000) DEFAULT NULL::character varying,
  "show_company_dept" character varying(4000) DEFAULT NULL::character varying,
  "show_company_role" character varying(4000) DEFAULT NULL::character varying,
  "need_audit" character(1) DEFAULT '1'::bpchar,
  "audit_user_list" character varying(4000) DEFAULT NULL::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "link" character varying(500),
  "color" character varying(20),
  "image" character varying(500),
  "keywords" character varying(500),
  "description" character varying(1000),
  "weight" integer DEFAULT 0,
  "weight_date" timestamp(6) without time zone,
  "hits" integer DEFAULT 0,
  "posid" character varying(100),
  "custom_content_view" character varying(500),
  "view_config" character varying(2000),
  "begin_date" timestamp(6) without time zone,
  "end_date" timestamp(6) without time zone,
  "cover_type" character varying(50),
  "tags" character varying(4000),
  "is_sticky" character(1) DEFAULT '0'::bpchar,
  "app_list" character varying(4000),
  "app_type" character varying(50),
  "activity_flag" character(1) DEFAULT '0'::bpchar,
  "release_scope" character varying(20),
  "cover_bg_type" character varying(10),
  "cover_bg_color" character varying(20),
  "cover_bg_image" character varying(500),
  "select_article" character varying(4000),
  "files" text,
  "activity_name" character varying(200),
  "activity_location" character varying(500),
  "activity_start" character varying(50),
  "activity_end" character varying(50),
  "activity_reward" character varying(500),
  "activity_max_join" integer DEFAULT 0,
  "activity_join_deadline" character varying(50),
  "video_cover" character varying(500),
  "video_duration" integer DEFAULT 0,
  "video_intro" character varying(1000),
  "comment_switch" character(1) DEFAULT '0'::bpchar,
  "upload_works_flag" character(1) DEFAULT '0'::bpchar,
  "layout_style" character varying(20),
  "selected_menu" character varying(64),
  "new_video_type" character varying(10),
  "new_video_type_content" character varying(4000),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_audit_del ON info_article USING btree (audit_status, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_banner_del ON info_article USING btree (banner_flag, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_class_del ON info_article USING btree (class_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_column_del ON info_article USING btree (column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_create_time ON info_article USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_info_article_tenant_id ON info_article USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_article_title ON info_article USING btree (article_title);
CREATE INDEX IF NOT EXISTS idx_info_article_top_elite ON info_article USING btree (top_flag, elite_flag);
CREATE INDEX IF NOT EXISTS idx_info_article_user_del ON info_article USING btree (user_id, del_flag);
COMMENT ON TABLE "info_article" IS '信息文章表（对齐旧表 article_info）';
COMMENT ON COLUMN "info_article"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article"."article_title" IS '文章标题';
COMMENT ON COLUMN "info_article"."article_content" IS '文章正文（富文本HTML）';
COMMENT ON COLUMN "info_article"."module_id" IS '模块ID';
COMMENT ON COLUMN "info_article"."column_id" IS '栏目ID';
COMMENT ON COLUMN "info_article"."class_id" IS '分类ID';
COMMENT ON COLUMN "info_article"."user_id" IS '发布用户ID';
COMMENT ON COLUMN "info_article"."user_name" IS '发布用户名';
COMMENT ON COLUMN "info_article"."user_photo" IS '发布用户头像URL';
COMMENT ON COLUMN "info_article"."read_count" IS '阅读数（冗余计数, 阅读记录表去重）';
COMMENT ON COLUMN "info_article"."like_count" IS '点赞数（冗余计数）';
COMMENT ON COLUMN "info_article"."comment_count" IS '评论数（冗余计数）';
COMMENT ON COLUMN "info_article"."share_count" IS '分享数（冗余计数）';
COMMENT ON COLUMN "info_article"."top_flag" IS '置顶标志(0否 1是)';
COMMENT ON COLUMN "info_article"."top_date" IS '置顶时间';
COMMENT ON COLUMN "info_article"."elite_flag" IS '加精标志(0否 1是)';
COMMENT ON COLUMN "info_article"."elite_date" IS '加精时间';
COMMENT ON COLUMN "info_article"."audit_status" IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN "info_article"."audit_date" IS '审核时间';
COMMENT ON COLUMN "info_article"."audit_user_id" IS '审核人ID';
COMMENT ON COLUMN "info_article"."audit_remark" IS '审核意见';
COMMENT ON COLUMN "info_article"."banner_flag" IS '轮播标志(0否 1是, 轮播数据源)';
COMMENT ON COLUMN "info_article"."video_type" IS '视频类型(非空即视频文章, 如tudou/youku等)';
COMMENT ON COLUMN "info_article"."online_video" IS '在线视频地址';
COMMENT ON COLUMN "info_article"."video_url" IS '视频文件URL';
COMMENT ON COLUMN "info_article"."special" IS '所属专题ID';
COMMENT ON COLUMN "info_article"."class_if_cation" IS '文章分类关键词/归类';
COMMENT ON COLUMN "info_article"."catalogue" IS '目录/汇编标识';
COMMENT ON COLUMN "info_article"."show_company_user" IS '可见用户白名单(JSON, 逗号分隔ID)';
COMMENT ON COLUMN "info_article"."show_company_dept" IS '可见部门白名单(JSON)';
COMMENT ON COLUMN "info_article"."show_company_role" IS '可见角色白名单(JSON)';
COMMENT ON COLUMN "info_article"."need_audit" IS '是否需要审核(0直接发布 1待审核), 配合栏目配置';
COMMENT ON COLUMN "info_article"."audit_user_list" IS '指定审核人列表(JSON)';
COMMENT ON COLUMN "info_article"."create_by" IS '创建者';
COMMENT ON COLUMN "info_article"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_article"."update_by" IS '更新者';
COMMENT ON COLUMN "info_article"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_article"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_article"."tenant_code" IS '租户编码';
COMMENT ON COLUMN "info_article"."link" IS '外部链接（CMS外链文章, 填了直接跳转而非展示正文）';
COMMENT ON COLUMN "info_article"."color" IS '标题颜色（red/green/blue/yellow/orange 或 hex）';
COMMENT ON COLUMN "info_article"."image" IS '文章图片（封面图, 独立于articleContent内的img）';
COMMENT ON COLUMN "info_article"."keywords" IS '关键字（SEO标签, 逗号分隔）';
COMMENT ON COLUMN "info_article"."description" IS '描述/摘要（用于SEO和列表预览）';
COMMENT ON COLUMN "info_article"."weight" IS '权重（越大越靠前, 配合weightDate期限使用, 默认0）';
COMMENT ON COLUMN "info_article"."weight_date" IS '权重期限（超过此时间后weight自动失效）';
COMMENT ON COLUMN "info_article"."hits" IS '点击数（与readCount冗余, 旧cms字段名保留以对齐接口）';
COMMENT ON COLUMN "info_article"."posid" IS '推荐位（多选, 逗号分隔：1首页焦点图 2栏目页文章推荐）';
COMMENT ON COLUMN "info_article"."custom_content_view" IS '自定义内容视图（自定义模板路径）';
COMMENT ON COLUMN "info_article"."view_config" IS '视图参数（JSON字符串, 配合customContentView使用）';
COMMENT ON COLUMN "info_article"."begin_date" IS '生效开始时间（NULL表示立即生效）';
COMMENT ON COLUMN "info_article"."end_date" IS '生效结束时间（NULL表示长期有效）';
COMMENT ON COLUMN "info_article"."cover_type" IS '封面类型（none无图 attach附图 big大图 three三图 cover_big封面大图 title_h标题横图 comment_open评论审批开 comment_close评论关闭）';
COMMENT ON COLUMN "info_article"."tags" IS '标签（JSON数组[{id,name}]）';
COMMENT ON COLUMN "info_article"."is_sticky" IS '置顶滚动（0否 1是）';
COMMENT ON COLUMN "info_article"."app_list" IS '选择应用（JSON数组[appId,...]）';
COMMENT ON COLUMN "info_article"."app_type" IS '应用样式（square方样式/circle圆样式/...）';
COMMENT ON COLUMN "info_article"."activity_flag" IS '活动标志（0否 1是）';
COMMENT ON COLUMN "info_article"."release_scope" IS '发布范围（public公开 dept部门 role角色 user用户）';
COMMENT ON COLUMN "info_article"."cover_bg_type" IS '封面背景类型（1颜色 2图片）';
COMMENT ON COLUMN "info_article"."cover_bg_color" IS '封面背景颜色（hex）';
COMMENT ON COLUMN "info_article"."cover_bg_image" IS '封面背景图片URL（与coverBgColor二选一）';
COMMENT ON COLUMN "info_article"."select_article" IS '关联文章ID（多用于专题聚合）';
COMMENT ON COLUMN "info_article"."files" IS '附件列表（JSON数组[{name,url,size,type}]）';
COMMENT ON COLUMN "info_article"."activity_name" IS '活动名称';
COMMENT ON COLUMN "info_article"."activity_location" IS '活动地点';
COMMENT ON COLUMN "info_article"."activity_start" IS '活动开始时间（ISO）';
COMMENT ON COLUMN "info_article"."activity_end" IS '活动结束时间（ISO）';
COMMENT ON COLUMN "info_article"."activity_reward" IS '活动奖励描述';
COMMENT ON COLUMN "info_article"."activity_max_join" IS '最多参与人数（0=不限）';
COMMENT ON COLUMN "info_article"."activity_join_deadline" IS '活动报名截止时间（ISO）';
COMMENT ON COLUMN "info_article"."video_cover" IS '视频封面图URL';
COMMENT ON COLUMN "info_article"."video_duration" IS '视频时长（秒）';
COMMENT ON COLUMN "info_article"."video_intro" IS '视频简介';
COMMENT ON COLUMN "info_article"."comment_switch" IS '评论开关（0开 1关, 独立于needAudit审核开关）';
COMMENT ON COLUMN "info_article"."upload_works_flag" IS '活动允许上传作品（0否 1是）';
COMMENT ON COLUMN "info_article"."layout_style" IS '视频详情样式（样式1/样式2）';
COMMENT ON COLUMN "info_article"."selected_menu" IS '视频选择菜单ID（指向菜单树节点）';
COMMENT ON COLUMN "info_article"."new_video_type" IS '视频类型（1本地上传 2第三方嵌入 3轮播图）';
COMMENT ON COLUMN "info_article"."new_video_type_content" IS '视频类型内容（本地上传URL/第三方嵌入链接/轮播图ID）';

-- info_article_collection
CREATE TABLE IF NOT EXISTS "info_article_collection" (
  "id" bigint NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100) DEFAULT NULL::character varying,
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_collection_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_collection_tenant_id ON info_article_collection USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_collection_article ON info_article_collection USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_info_collection_user ON info_article_collection USING btree (user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_collection ON info_article_collection USING btree (article_id, user_id);
COMMENT ON TABLE "info_article_collection" IS '信息文章收藏表（对齐旧表 community_article_collection）';
COMMENT ON COLUMN "info_article_collection"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article_collection"."article_id" IS '文章ID';
COMMENT ON COLUMN "info_article_collection"."user_id" IS '收藏用户ID';
COMMENT ON COLUMN "info_article_collection"."user_name" IS '收藏用户名';
COMMENT ON COLUMN "info_article_collection"."create_time" IS '收藏时间';
COMMENT ON COLUMN "info_article_collection"."tenant_code" IS '租户编码';

-- info_article_like
CREATE TABLE IF NOT EXISTS "info_article_like" (
  "id" bigint NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100) DEFAULT NULL::character varying,
  "create_time" timestamp(6) without time zone,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_like_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_like_tenant_id ON info_article_like USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_like_article ON info_article_like USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_info_like_user ON info_article_like USING btree (user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_info_article_like ON info_article_like USING btree (article_id, user_id);
COMMENT ON TABLE "info_article_like" IS '信息文章点赞表（对齐旧表 community_article_like）';
COMMENT ON COLUMN "info_article_like"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article_like"."article_id" IS '文章ID';
COMMENT ON COLUMN "info_article_like"."user_id" IS '点赞用户ID';
COMMENT ON COLUMN "info_article_like"."user_name" IS '点赞用户名';
COMMENT ON COLUMN "info_article_like"."create_time" IS '点赞时间';
COMMENT ON COLUMN "info_article_like"."tenant_code" IS '租户编码';

-- info_article_read
CREATE TABLE IF NOT EXISTS "info_article_read" (
  "id" bigint NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "read_time" timestamp(6) without time zone,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_read_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_read_tenant_id ON info_article_read USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_read_article ON info_article_read USING btree (article_id);
CREATE INDEX IF NOT EXISTS idx_info_read_article_user ON info_article_read USING btree (article_id, user_id);
CREATE INDEX IF NOT EXISTS idx_info_read_user ON info_article_read USING btree (user_id);
COMMENT ON TABLE "info_article_read" IS '信息文章阅读记录表（对齐旧表 community_article_read）';
COMMENT ON COLUMN "info_article_read"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article_read"."article_id" IS '文章ID';
COMMENT ON COLUMN "info_article_read"."user_id" IS '阅读用户ID';
COMMENT ON COLUMN "info_article_read"."read_time" IS '阅读时间';
COMMENT ON COLUMN "info_article_read"."tenant_code" IS '租户编码';

-- info_article_reply
CREATE TABLE IF NOT EXISTS "info_article_reply" (
  "id" bigint NOT NULL,
  "article_id" character varying(64) NOT NULL,
  "reply_id" character varying(64) DEFAULT NULL::character varying,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100) DEFAULT NULL::character varying,
  "user_photo" character varying(500) DEFAULT NULL::character varying,
  "top_flag" character(1) DEFAULT '0'::bpchar,
  "top_date" timestamp(6) without time zone,
  "elite_flag" character(1) DEFAULT '0'::bpchar,
  "elite_date" timestamp(6) without time zone,
  "audit_status" character(1) DEFAULT '1'::bpchar,
  "audit_date" timestamp(6) without time zone,
  "audit_user_id" character varying(64) DEFAULT NULL::character varying,
  "is_acception" character(1) DEFAULT '0'::bpchar,
  "sort" integer DEFAULT 0 NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "file_urls" text,
  CONSTRAINT "info_article_reply_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_reply_tenant_id ON info_article_reply USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_reply_article_del ON info_article_reply USING btree (article_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_parent_del ON info_article_reply USING btree (reply_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_reply_user_del ON info_article_reply USING btree (user_id, del_flag);
COMMENT ON TABLE "info_article_reply" IS '信息回复表（对齐旧表 article_reply_info）';
COMMENT ON COLUMN "info_article_reply"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article_reply"."article_id" IS '文章ID';
COMMENT ON COLUMN "info_article_reply"."reply_id" IS '父回复ID(为空表示一级回复)';
COMMENT ON COLUMN "info_article_reply"."user_id" IS '回复用户ID';
COMMENT ON COLUMN "info_article_reply"."user_name" IS '回复用户名';
COMMENT ON COLUMN "info_article_reply"."user_photo" IS '回复用户头像URL';
COMMENT ON COLUMN "info_article_reply"."top_flag" IS '置顶标志(0否 1是)';
COMMENT ON COLUMN "info_article_reply"."top_date" IS '置顶时间';
COMMENT ON COLUMN "info_article_reply"."elite_flag" IS '加精标志(0否 1是)';
COMMENT ON COLUMN "info_article_reply"."elite_date" IS '加精时间';
COMMENT ON COLUMN "info_article_reply"."audit_status" IS '审核状态(0待审 1通过 2拒绝)';
COMMENT ON COLUMN "info_article_reply"."audit_date" IS '审核时间';
COMMENT ON COLUMN "info_article_reply"."audit_user_id" IS '审核人ID';
COMMENT ON COLUMN "info_article_reply"."is_acception" IS '是否被采纳为最佳回复(0否 1是)';
COMMENT ON COLUMN "info_article_reply"."sort" IS '排序号(同级回复内生效)';
COMMENT ON COLUMN "info_article_reply"."create_by" IS '创建者';
COMMENT ON COLUMN "info_article_reply"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_article_reply"."update_by" IS '更新者';
COMMENT ON COLUMN "info_article_reply"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_article_reply"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_article_reply"."tenant_code" IS '租户编码';
COMMENT ON COLUMN "info_article_reply"."file_urls" IS '回复附件（JSON数组，元素为 {name,url}）';

-- info_article_reply_content
CREATE TABLE IF NOT EXISTS "info_article_reply_content" (
  "id" bigint NOT NULL,
  "handler_reply_content" text NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_reply_content_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_reply_content_tenant_id ON info_article_reply_content USING btree (tenant_id);
COMMENT ON TABLE "info_article_reply_content" IS '信息回复内容表（对齐旧表 article_reply_content）';
COMMENT ON COLUMN "info_article_reply_content"."id" IS '主键ID（雪花算法生成, 与回复表ID同值）';
COMMENT ON COLUMN "info_article_reply_content"."handler_reply_content" IS '回复正文（富文本HTML）';
COMMENT ON COLUMN "info_article_reply_content"."create_by" IS '创建者';
COMMENT ON COLUMN "info_article_reply_content"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_article_reply_content"."update_by" IS '更新者';
COMMENT ON COLUMN "info_article_reply_content"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_article_reply_content"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_article_reply_content"."tenant_code" IS '租户编码';

-- info_article_reply_like
CREATE TABLE IF NOT EXISTS "info_article_reply_like" (
  "id" bigint NOT NULL,
  "reply_id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(128),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_article_reply_like_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_article_reply_like_tenant_id ON info_article_reply_like USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_reply_like_reply_id ON info_article_reply_like USING btree (reply_id);
CREATE INDEX IF NOT EXISTS idx_reply_like_user_id ON info_article_reply_like USING btree (user_id);
COMMENT ON TABLE "info_article_reply_like" IS '信息回复点赞表（对齐旧系统回复点赞功能）';
COMMENT ON COLUMN "info_article_reply_like"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_article_reply_like"."reply_id" IS '回复ID';
COMMENT ON COLUMN "info_article_reply_like"."user_id" IS '点赞用户ID';
COMMENT ON COLUMN "info_article_reply_like"."user_name" IS '点赞用户名';
COMMENT ON COLUMN "info_article_reply_like"."create_time" IS '点赞时间';
COMMENT ON COLUMN "info_article_reply_like"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_article_reply_like"."create_by" IS '创建者';
COMMENT ON COLUMN "info_article_reply_like"."update_by" IS '更新者';
COMMENT ON COLUMN "info_article_reply_like"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_article_reply_like"."tenant_code" IS '租户编码';

-- info_class
CREATE TABLE IF NOT EXISTS "info_class" (
  "id" bigint NOT NULL,
  "module_id" character varying(64) NOT NULL,
  "column_id" character varying(64) NOT NULL,
  "name" character varying(64) NOT NULL,
  "sort" integer DEFAULT 0 NOT NULL,
  "manager_auth" character varying(7) DEFAULT NULL::character varying,
  "background_type" integer,
  "background_color" character varying(20) DEFAULT NULL::character varying,
  "background_image" character varying(500) DEFAULT NULL::character varying,
  "description" character varying(500) DEFAULT NULL::character varying,
  "logo" character varying(500) DEFAULT NULL::character varying,
  "application" character varying(4000) DEFAULT NULL::character varying,
  "application_name" character varying(4000) DEFAULT NULL::character varying,
  "title" character varying(200) DEFAULT NULL::character varying,
  "font_size" character varying(10) DEFAULT NULL::character varying,
  "font_color" character varying(20) DEFAULT NULL::character varying,
  "user_list" character varying(4000) DEFAULT NULL::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_class_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_class_column_del ON info_class USING btree (column_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_module_del ON info_class USING btree (module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_class_sort ON info_class USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_info_class_tenant_id ON info_class USING btree (tenant_id);
COMMENT ON TABLE "info_class" IS '信息分类表（对齐旧表 knowledge_class）';
COMMENT ON COLUMN "info_class"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_class"."module_id" IS '模块ID';
COMMENT ON COLUMN "info_class"."column_id" IS '所属栏目ID';
COMMENT ON COLUMN "info_class"."name" IS '分类名称';
COMMENT ON COLUMN "info_class"."sort" IS '排序号（越小越靠前）';
COMMENT ON COLUMN "info_class"."manager_auth" IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论, 可组合)';
COMMENT ON COLUMN "info_class"."background_type" IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN "info_class"."background_color" IS '背景色';
COMMENT ON COLUMN "info_class"."background_image" IS '背景图URL';
COMMENT ON COLUMN "info_class"."description" IS '分类简介';
COMMENT ON COLUMN "info_class"."logo" IS 'Logo图标URL';
COMMENT ON COLUMN "info_class"."application" IS '关联应用标识(JSON)';
COMMENT ON COLUMN "info_class"."application_name" IS '关联应用名称(JSON, 与application对应)';
COMMENT ON COLUMN "info_class"."title" IS '展示标题';
COMMENT ON COLUMN "info_class"."font_size" IS '字体大小';
COMMENT ON COLUMN "info_class"."font_color" IS '字体颜色';
COMMENT ON COLUMN "info_class"."user_list" IS '可见权限用户ID列表(JSON, 兼容旧版权限配置)';
COMMENT ON COLUMN "info_class"."create_by" IS '创建者';
COMMENT ON COLUMN "info_class"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_class"."update_by" IS '更新者';
COMMENT ON COLUMN "info_class"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_class"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_class"."tenant_code" IS '租户编码';

-- info_column
CREATE TABLE IF NOT EXISTS "info_column" (
  "id" bigint NOT NULL,
  "module_id" character varying(64) NOT NULL,
  "name" character varying(64) NOT NULL,
  "sort" integer DEFAULT 0 NOT NULL,
  "manager_auth" character varying(7) DEFAULT NULL::character varying,
  "background_type" integer,
  "background_color" character varying(20) DEFAULT NULL::character varying,
  "background_image" character varying(500) DEFAULT NULL::character varying,
  "description" character varying(500) DEFAULT NULL::character varying,
  "logo" character varying(500) DEFAULT NULL::character varying,
  "application" character varying(4000) DEFAULT NULL::character varying,
  "application_name" character varying(4000) DEFAULT NULL::character varying,
  "title" character varying(200) DEFAULT NULL::character varying,
  "font_size" character varying(10) DEFAULT NULL::character varying,
  "font_color" character varying(20) DEFAULT NULL::character varying,
  "user_list" character varying(4000) DEFAULT NULL::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_column_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_column_module_del ON info_column USING btree (module_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_column_sort ON info_column USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_info_column_tenant_id ON info_column USING btree (tenant_id);
COMMENT ON TABLE "info_column" IS '信息栏目表（对齐旧表 knowledge_column）';
COMMENT ON COLUMN "info_column"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_column"."module_id" IS '模块ID（区分不同业务来源）';
COMMENT ON COLUMN "info_column"."name" IS '栏目名称';
COMMENT ON COLUMN "info_column"."sort" IS '排序号（越小越靠前）';
COMMENT ON COLUMN "info_column"."manager_auth" IS '管理权限位(1可加精 2可置顶 3可删评论 4可置顶评论, 可组合)';
COMMENT ON COLUMN "info_column"."background_type" IS '背景类型(1背景色 2背景图)';
COMMENT ON COLUMN "info_column"."background_color" IS '背景色';
COMMENT ON COLUMN "info_column"."background_image" IS '背景图URL';
COMMENT ON COLUMN "info_column"."description" IS '栏目简介';
COMMENT ON COLUMN "info_column"."logo" IS 'Logo图标URL';
COMMENT ON COLUMN "info_column"."application" IS '关联应用标识(JSON)';
COMMENT ON COLUMN "info_column"."application_name" IS '关联应用名称(JSON, 与application对应)';
COMMENT ON COLUMN "info_column"."title" IS '展示标题';
COMMENT ON COLUMN "info_column"."font_size" IS '字体大小';
COMMENT ON COLUMN "info_column"."font_color" IS '字体颜色';
COMMENT ON COLUMN "info_column"."user_list" IS '可见权限用户ID列表(JSON, 兼容旧版权限配置)';
COMMENT ON COLUMN "info_column"."create_by" IS '创建者';
COMMENT ON COLUMN "info_column"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_column"."update_by" IS '更新者';
COMMENT ON COLUMN "info_column"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_column"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_column"."tenant_code" IS '租户编码';

-- info_notice
CREATE TABLE IF NOT EXISTS "info_notice" (
  "id" bigint NOT NULL,
  "type" character varying(20) DEFAULT NULL::character varying,
  "title" character varying(200) DEFAULT NULL::character varying,
  "content" character varying(1000) DEFAULT NULL::character varying,
  "source_type" character varying(20) DEFAULT NULL::character varying,
  "source_id" character varying(64) DEFAULT NULL::character varying,
  "source_user_id" character varying(64) DEFAULT NULL::character varying,
  "source_user_name" character varying(100) DEFAULT NULL::character varying,
  "target_user_id" character varying(64) DEFAULT NULL::character varying,
  "url" character varying(500) DEFAULT NULL::character varying,
  "is_read" character(1) DEFAULT '0'::bpchar,
  "read_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_notice_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_notice_create_time ON info_notice USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_info_notice_target_del ON info_notice USING btree (target_user_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_info_notice_tenant_id ON info_notice USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_info_notice_type_del ON info_notice USING btree (type, del_flag);
COMMENT ON TABLE "info_notice" IS '信息通知公告表（对齐旧表 community_notice）';
COMMENT ON COLUMN "info_notice"."id" IS '主键ID（雪花算法生成）';
COMMENT ON COLUMN "info_notice"."type" IS '消息类型(如notice公告/reply回复提醒等)';
COMMENT ON COLUMN "info_notice"."title" IS '标题';
COMMENT ON COLUMN "info_notice"."content" IS '内容';
COMMENT ON COLUMN "info_notice"."source_type" IS '来源类型(如ARTICLE/REPLY等)';
COMMENT ON COLUMN "info_notice"."source_id" IS '来源ID(如文章ID)';
COMMENT ON COLUMN "info_notice"."source_user_id" IS '触发用户ID';
COMMENT ON COLUMN "info_notice"."source_user_name" IS '触发用户名';
COMMENT ON COLUMN "info_notice"."target_user_id" IS '接收用户ID(为空表示全员)';
COMMENT ON COLUMN "info_notice"."url" IS '跳转链接';
COMMENT ON COLUMN "info_notice"."is_read" IS '是否已读(0未读 1已读)';
COMMENT ON COLUMN "info_notice"."read_time" IS '阅读时间';
COMMENT ON COLUMN "info_notice"."create_by" IS '创建者';
COMMENT ON COLUMN "info_notice"."create_time" IS '创建时间';
COMMENT ON COLUMN "info_notice"."update_by" IS '更新者';
COMMENT ON COLUMN "info_notice"."update_time" IS '更新时间';
COMMENT ON COLUMN "info_notice"."del_flag" IS '删除标志(0正常 1删除)';
COMMENT ON COLUMN "info_notice"."tenant_code" IS '租户编码';

-- info_system_config
CREATE TABLE IF NOT EXISTS "info_system_config" (
  "id" bigint NOT NULL,
  "config_key" character varying(100) NOT NULL,
  "config_value" text,
  "remark" character varying(500),
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp without time zone,
  "update_by" character varying(64),
  "update_time" timestamp without time zone,
  "tenant_code" character varying(20),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "info_system_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_info_system_config_tenant_id ON info_system_config USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "newtab_app_id_seq";
-- newtab_app
CREATE TABLE IF NOT EXISTS "newtab_app" (
  "id" bigint DEFAULT nextval('newtab_app_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "url" character varying(500) DEFAULT NULL::character varying,
  "icon" character varying(500) DEFAULT NULL::character varying,
  "icon_type" character varying(20) DEFAULT 'emoji'::character varying,
  "version" character varying(50) DEFAULT NULL::character varying,
  "rating" numeric(3,2) DEFAULT 0.00,
  "downloads" character varying(50) DEFAULT '0'::character varying,
  "tags" character varying(500) DEFAULT NULL::character varying,
  "topic_id" bigint,
  "category_id" bigint,
  "description" text,
  "screenshots" character varying(2000) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "status" smallint DEFAULT 1,
  "create_user" bigint,
  "create_dept" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_app_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_app_category_id ON newtab_app USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_newtab_app_create_user ON newtab_app USING btree (create_user);
CREATE INDEX IF NOT EXISTS idx_newtab_app_del_flag ON newtab_app USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_newtab_app_status ON newtab_app USING btree (status);
CREATE INDEX IF NOT EXISTS idx_newtab_app_tenant_id ON newtab_app USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_app_topic_id ON newtab_app USING btree (topic_id);
COMMENT ON TABLE "newtab_app" IS '新标签页应用表';

CREATE SEQUENCE IF NOT EXISTS "newtab_app_layout_id_seq";
-- newtab_app_layout
CREATE TABLE IF NOT EXISTS "newtab_app_layout" (
  "id" bigint DEFAULT nextval('newtab_app_layout_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "zone" character varying(50) NOT NULL,
  "layout_data" text,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_app_layout_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_app_layout_tenant_id ON newtab_app_layout USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_app_layout_user_id ON newtab_app_layout USING btree (user_id);
COMMENT ON TABLE "newtab_app_layout" IS '新标签页应用布局表';

CREATE SEQUENCE IF NOT EXISTS "newtab_app_permission_id_seq";
-- newtab_app_permission
CREATE TABLE IF NOT EXISTS "newtab_app_permission" (
  "id" bigint DEFAULT nextval('newtab_app_permission_id_seq'::regclass) NOT NULL,
  "app_id" bigint NOT NULL,
  "permission_type" character varying(20) NOT NULL,
  "permission_id" bigint NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "remark" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_app_permission_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_app_permission_app ON newtab_app_permission USING btree (app_id) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_newtab_app_permission_tenant_id ON newtab_app_permission USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_app_permission_type ON newtab_app_permission USING btree (permission_type, permission_id) WHERE (del_flag = 0);
CREATE UNIQUE INDEX IF NOT EXISTS uk_newtab_app_permission ON newtab_app_permission USING btree (app_id, permission_type, permission_id) WHERE (del_flag = 0);
COMMENT ON TABLE "newtab_app_permission" IS '应用权限表';
COMMENT ON COLUMN "newtab_app_permission"."id" IS '主键ID';
COMMENT ON COLUMN "newtab_app_permission"."app_id" IS '应用ID';
COMMENT ON COLUMN "newtab_app_permission"."permission_type" IS '权限类型:user-用户 dept-部门 role-角色';
COMMENT ON COLUMN "newtab_app_permission"."permission_id" IS '权限ID(用户ID/部门ID/角色ID)';
COMMENT ON COLUMN "newtab_app_permission"."create_by" IS '创建者';
COMMENT ON COLUMN "newtab_app_permission"."create_time" IS '创建时间';
COMMENT ON COLUMN "newtab_app_permission"."update_by" IS '更新者';
COMMENT ON COLUMN "newtab_app_permission"."update_time" IS '更新时间';
COMMENT ON COLUMN "newtab_app_permission"."del_flag" IS '删除标志:0-正常 1-已删除';
COMMENT ON COLUMN "newtab_app_permission"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "newtab_category_id_seq";
-- newtab_category
CREATE TABLE IF NOT EXISTS "newtab_category" (
  "id" bigint DEFAULT nextval('newtab_category_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "ancestors" character varying(500) DEFAULT NULL::character varying,
  "sort" integer DEFAULT 0,
  "icon" character varying(100) DEFAULT NULL::character varying,
  "create_user" bigint,
  "create_dept" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_category_parent_id ON newtab_category USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_newtab_category_sort ON newtab_category USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_newtab_category_tenant_id ON newtab_category USING btree (tenant_id);
COMMENT ON TABLE "newtab_category" IS '新标签页分类表';

CREATE SEQUENCE IF NOT EXISTS "newtab_my_app_id_seq";
-- newtab_my_app
CREATE TABLE IF NOT EXISTS "newtab_my_app" (
  "id" bigint DEFAULT nextval('newtab_my_app_id_seq'::regclass) NOT NULL,
  "app_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "sort_no" integer DEFAULT 0,
  "is_top" smallint DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "remark" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_my_app_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_my_app_app ON newtab_my_app USING btree (app_id) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_newtab_my_app_tenant_id ON newtab_my_app USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_my_app_user ON newtab_my_app USING btree (user_id) WHERE (del_flag = 0);
CREATE UNIQUE INDEX IF NOT EXISTS uk_newtab_my_app_user_app ON newtab_my_app USING btree (user_id, app_id) WHERE (del_flag = 0);
COMMENT ON TABLE "newtab_my_app" IS '我的应用收藏表';
COMMENT ON COLUMN "newtab_my_app"."id" IS '主键ID';
COMMENT ON COLUMN "newtab_my_app"."app_id" IS '应用ID';
COMMENT ON COLUMN "newtab_my_app"."user_id" IS '用户ID';
COMMENT ON COLUMN "newtab_my_app"."sort_no" IS '排序号';
COMMENT ON COLUMN "newtab_my_app"."is_top" IS '是否置顶:0-否 1-是';
COMMENT ON COLUMN "newtab_my_app"."create_by" IS '创建者';
COMMENT ON COLUMN "newtab_my_app"."create_time" IS '创建时间';
COMMENT ON COLUMN "newtab_my_app"."update_by" IS '更新者';
COMMENT ON COLUMN "newtab_my_app"."update_time" IS '更新时间';
COMMENT ON COLUMN "newtab_my_app"."del_flag" IS '删除标志:0-正常 1-已删除';
COMMENT ON COLUMN "newtab_my_app"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "newtab_page_settings_id_seq";
-- newtab_page_settings
CREATE TABLE IF NOT EXISTS "newtab_page_settings" (
  "id" bigint DEFAULT nextval('newtab_page_settings_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "enabled" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "app_grid_config" text,
  "dock_config" text,
  "sidebar_config" text,
  "topbar_left_config" text,
  "topbar_right_config" text,
  "folder_config" text,
  "background_config" text,
  "create_user" bigint,
  "create_dept" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_page_settings_pkey" PRIMARY KEY ("id")
);
CREATE UNIQUE INDEX IF NOT EXISTS idx_newtab_page_settings_config_key ON newtab_page_settings USING btree (config_key) WHERE (config_key IS NOT NULL);
CREATE INDEX IF NOT EXISTS idx_newtab_page_settings_del_flag ON newtab_page_settings USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_newtab_page_settings_enabled ON newtab_page_settings USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_newtab_page_settings_tenant_id ON newtab_page_settings USING btree (tenant_id);
COMMENT ON TABLE "newtab_page_settings" IS '新标签页页面设置配置表';

CREATE SEQUENCE IF NOT EXISTS "newtab_quick_app_id_seq";
-- newtab_quick_app
CREATE TABLE IF NOT EXISTS "newtab_quick_app" (
  "id" bigint DEFAULT nextval('newtab_quick_app_id_seq'::regclass) NOT NULL,
  "app_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "sort_no" integer DEFAULT 0,
  "source" character varying(10) DEFAULT 'pc'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "remark" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_quick_app_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_quick_app_app ON newtab_quick_app USING btree (app_id) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_newtab_quick_app_tenant_id ON newtab_quick_app USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_quick_app_user ON newtab_quick_app USING btree (user_id, source) WHERE (del_flag = 0);
COMMENT ON TABLE "newtab_quick_app" IS '快捷应用表';
COMMENT ON COLUMN "newtab_quick_app"."id" IS '主键ID';
COMMENT ON COLUMN "newtab_quick_app"."app_id" IS '应用ID';
COMMENT ON COLUMN "newtab_quick_app"."user_id" IS '用户ID';
COMMENT ON COLUMN "newtab_quick_app"."sort_no" IS '排序号';
COMMENT ON COLUMN "newtab_quick_app"."source" IS '来源:pc/mobile';
COMMENT ON COLUMN "newtab_quick_app"."create_by" IS '创建者';
COMMENT ON COLUMN "newtab_quick_app"."create_time" IS '创建时间';
COMMENT ON COLUMN "newtab_quick_app"."update_by" IS '更新者';
COMMENT ON COLUMN "newtab_quick_app"."update_time" IS '更新时间';
COMMENT ON COLUMN "newtab_quick_app"."del_flag" IS '删除标志:0-正常 1-已删除';
COMMENT ON COLUMN "newtab_quick_app"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "newtab_recent_app_id_seq";
-- newtab_recent_app
CREATE TABLE IF NOT EXISTS "newtab_recent_app" (
  "id" bigint DEFAULT nextval('newtab_recent_app_id_seq'::regclass) NOT NULL,
  "app_id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "use_count" integer DEFAULT 1,
  "last_use_time" timestamp(6) without time zone DEFAULT now(),
  "source" character varying(10) DEFAULT 'pc'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" smallint DEFAULT 0,
  "remark" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_recent_app_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_recent_app_app ON newtab_recent_app USING btree (app_id) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_newtab_recent_app_tenant_id ON newtab_recent_app USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_newtab_recent_app_user_time ON newtab_recent_app USING btree (user_id, last_use_time DESC) WHERE (del_flag = 0);
CREATE UNIQUE INDEX IF NOT EXISTS uk_newtab_recent_app_user_app ON newtab_recent_app USING btree (user_id, app_id, source) WHERE (del_flag = 0);
COMMENT ON TABLE "newtab_recent_app" IS '最近使用应用表';
COMMENT ON COLUMN "newtab_recent_app"."id" IS '主键ID';
COMMENT ON COLUMN "newtab_recent_app"."app_id" IS '应用ID';
COMMENT ON COLUMN "newtab_recent_app"."user_id" IS '用户ID';
COMMENT ON COLUMN "newtab_recent_app"."use_count" IS '使用次数';
COMMENT ON COLUMN "newtab_recent_app"."last_use_time" IS '最后使用时间';
COMMENT ON COLUMN "newtab_recent_app"."source" IS '来源:pc/mobile';
COMMENT ON COLUMN "newtab_recent_app"."create_by" IS '创建者';
COMMENT ON COLUMN "newtab_recent_app"."create_time" IS '创建时间';
COMMENT ON COLUMN "newtab_recent_app"."update_by" IS '更新者';
COMMENT ON COLUMN "newtab_recent_app"."update_time" IS '更新时间';
COMMENT ON COLUMN "newtab_recent_app"."del_flag" IS '删除标志:0-正常 1-已删除';
COMMENT ON COLUMN "newtab_recent_app"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "newtab_topic_id_seq";
-- newtab_topic
CREATE TABLE IF NOT EXISTS "newtab_topic" (
  "id" bigint DEFAULT nextval('newtab_topic_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "cover" character varying(500) DEFAULT NULL::character varying,
  "description" text,
  "sort" integer DEFAULT 0,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "create_user" bigint,
  "create_dept" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "newtab_topic_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_newtab_topic_del_flag ON newtab_topic USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_newtab_topic_sort ON newtab_topic USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_newtab_topic_tenant_id ON newtab_topic USING btree (tenant_id);
COMMENT ON TABLE "newtab_topic" IS '新标签页专题表';

CREATE SEQUENCE IF NOT EXISTS "testpaper_id_seq";
-- testpaper
CREATE TABLE IF NOT EXISTS "testpaper" (
  "id" bigint DEFAULT nextval('testpaper_id_seq'::regclass) NOT NULL,
  "title" character varying(200) NOT NULL,
  "description" character varying(2000),
  "total_score" integer DEFAULT 100,
  "pass_score" integer DEFAULT 60,
  "time_limit" integer DEFAULT 0,
  "is_shuffle" integer DEFAULT 0,
  "show_answer" integer DEFAULT 1,
  "state" integer DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "testpaper_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_testpaper_tenant_id ON testpaper USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_tp_del ON testpaper USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_tp_state ON testpaper USING btree (state);
COMMENT ON TABLE "testpaper" IS '试卷主表';
COMMENT ON COLUMN "testpaper"."is_shuffle" IS '0否 1是';
COMMENT ON COLUMN "testpaper"."show_answer" IS '0否 1是';
COMMENT ON COLUMN "testpaper"."state" IS '1未发布 2已发布';

CREATE SEQUENCE IF NOT EXISTS "testpaper_question_id_seq";
-- testpaper_question
CREATE TABLE IF NOT EXISTS "testpaper_question" (
  "id" bigint DEFAULT nextval('testpaper_question_id_seq'::regclass) NOT NULL,
  "testpaper_id" character varying(64) NOT NULL,
  "question_name" character varying(500) NOT NULL,
  "question_type" integer,
  "score" integer DEFAULT 10,
  "right_answer" character varying(500),
  "option_content" text,
  "sort" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "testpaper_question_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_testpaper_question_tenant_id ON testpaper_question USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_tpq_del ON testpaper_question USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_tpq_testpaper ON testpaper_question USING btree (testpaper_id);
COMMENT ON TABLE "testpaper_question" IS '试卷题目表';
COMMENT ON COLUMN "testpaper_question"."question_type" IS '1单选 2多选 3判断 4问答';

CREATE SEQUENCE IF NOT EXISTS "testpaper_user_answer_id_seq";
-- testpaper_user_answer
CREATE TABLE IF NOT EXISTS "testpaper_user_answer" (
  "id" bigint DEFAULT nextval('testpaper_user_answer_id_seq'::regclass) NOT NULL,
  "testpaper_id" character varying(64) NOT NULL,
  "question_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "user_name" character varying(100),
  "user_answer" text,
  "is_correct" character(1),
  "score" integer DEFAULT 0,
  "answer_date" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "testpaper_user_answer_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_testpaper_user_answer_tenant_id ON testpaper_user_answer USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_tua_question ON testpaper_user_answer USING btree (question_id);
CREATE INDEX IF NOT EXISTS idx_tua_testpaper ON testpaper_user_answer USING btree (testpaper_id);
CREATE INDEX IF NOT EXISTS idx_tua_user ON testpaper_user_answer USING btree (user_id);
COMMENT ON TABLE "testpaper_user_answer" IS '试卷用户答案表';
COMMENT ON COLUMN "testpaper_user_answer"."is_correct" IS '0错误 1正确';

CREATE SEQUENCE IF NOT EXISTS "vote_id_seq";
-- vote
CREATE TABLE IF NOT EXISTS "vote" (
  "id" bigint DEFAULT nextval('vote_id_seq'::regclass) NOT NULL,
  "title" character varying(200) NOT NULL,
  "explain_text" character varying(2000),
  "state" integer DEFAULT 1,
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "auth_all_user" integer DEFAULT 1,
  "everyday_max_num" integer DEFAULT 0,
  "submit_state" character(1) DEFAULT '0'::bpchar,
  "show_content" character varying(2000),
  "create_user" character varying(64),
  "create_user_name" character varying(100),
  "create_user_photo" character varying(500),
  "background_photo" character varying(500),
  "activity_id" character varying(64),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "current_participants" integer DEFAULT 0,
  CONSTRAINT "vote_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_vote_create ON vote USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_vote_del ON vote USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_vote_state ON vote USING btree (state);
CREATE INDEX IF NOT EXISTS idx_vote_tenant_id ON vote USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_vote_time ON vote USING btree (start_time, end_time);
COMMENT ON TABLE "vote" IS '投票主表';
COMMENT ON COLUMN "vote"."state" IS '1未发布 2已发布 3已开始 4已结束';
COMMENT ON COLUMN "vote"."auth_all_user" IS '0否 1是';
COMMENT ON COLUMN "vote"."submit_state" IS '0未提交 1已提交';
COMMENT ON COLUMN "vote"."current_participants" IS '当前参与人数（与 community_activity.current_participants 同口径）';

CREATE SEQUENCE IF NOT EXISTS "vote_list_id_seq";
-- vote_list
CREATE TABLE IF NOT EXISTS "vote_list" (
  "id" bigint DEFAULT nextval('vote_list_id_seq'::regclass) NOT NULL,
  "vote_id" character varying(64) NOT NULL,
  "item_name" character varying(200) NOT NULL,
  "item_content" text,
  "vote_count" integer DEFAULT 0,
  "sort" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "choice_type" character varying(64),
  "min_choice_num" integer,
  "max_choice_num" integer,
  "content_str" text,
  CONSTRAINT "vote_list_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_vl_del ON vote_list USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_vl_vote ON vote_list USING btree (vote_id);
CREATE INDEX IF NOT EXISTS idx_vote_list_tenant_id ON vote_list USING btree (tenant_id);
COMMENT ON TABLE "vote_list" IS '投票选项表';

CREATE SEQUENCE IF NOT EXISTS "vote_user_answer_id_seq";
-- vote_user_answer
CREATE TABLE IF NOT EXISTS "vote_user_answer" (
  "id" bigint DEFAULT nextval('vote_user_answer_id_seq'::regclass) NOT NULL,
  "vote_id" character varying(64) NOT NULL,
  "vote_list_id" character varying(64) NOT NULL,
  "user_id" character varying(64),
  "user_name" character varying(100),
  "answer_date" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "vote_user_answer_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_vote_user_answer_tenant_id ON vote_user_answer USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_vua_user ON vote_user_answer USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_vua_vote ON vote_user_answer USING btree (vote_id);
CREATE INDEX IF NOT EXISTS idx_vua_vote_list ON vote_user_answer USING btree (vote_list_id);
COMMENT ON TABLE "vote_user_answer" IS '投票用户答案表';
COMMENT ON COLUMN "vote_user_answer"."del_flag" IS '删除标志：0正常 1已删除';

