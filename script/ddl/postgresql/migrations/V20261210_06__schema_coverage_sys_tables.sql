-- ============================================================================
-- V20261210_06  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（sys_tables）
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

CREATE SEQUENCE IF NOT EXISTS "sys_address_permission_id_seq";
-- sys_address_permission
CREATE TABLE IF NOT EXISTS "sys_address_permission" (
  "id" bigint DEFAULT nextval('sys_address_permission_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "permission_action" character varying(50) DEFAULT 'view'::character varying,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "scope_type" character varying(50) DEFAULT 'all'::character varying,
  "scope_dept_ids" text,
  "scope_user_ids" text,
  "view_all_fields" integer DEFAULT 1,
  "view_fields" text,
  "hidden_fields" text,
  "edit_all_fields" integer DEFAULT 0,
  "edit_fields" text,
  "export_enabled" integer DEFAULT 0,
  "print_enabled" integer DEFAULT 0,
  "share_enabled" integer DEFAULT 0,
  "max_view_count" integer,
  "max_export_count" integer,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_address_permission_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_address_permission_del ON sys_address_permission USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_address_permission_enabled ON sys_address_permission USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_address_permission_type ON sys_address_permission USING btree (config_type);
COMMENT ON TABLE "sys_address_permission" IS '个人设置-通讯录权限配置表';
COMMENT ON COLUMN "sys_address_permission"."config_type" IS '配置类型：default-默认权限，custom-自定义权限';
COMMENT ON COLUMN "sys_address_permission"."permission_action" IS '权限动作：view-查看，edit-编辑，delete-删除';
COMMENT ON COLUMN "sys_address_permission"."is_enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "sys_address_permission"."scope_type" IS '可见范围类型：all-所有人，dept-本部门，custom-自定义';

CREATE SEQUENCE IF NOT EXISTS "sys_address_setting_id_seq";
-- sys_address_setting
CREATE TABLE IF NOT EXISTS "sys_address_setting" (
  "id" bigint DEFAULT nextval('sys_address_setting_id_seq'::regclass) NOT NULL,
  "config_key" character varying(64) NOT NULL,
  "data_level" integer DEFAULT 0,
  "user_ids" character varying(2000),
  "user_names" character varying(2000),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_address_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_address_setting_del ON sys_address_setting USING btree (del_flag);
COMMENT ON TABLE "sys_address_setting" IS '个人设置-通讯录整体配置';
COMMENT ON COLUMN "sys_address_setting"."config_key" IS 'dataLevel / deptUser / companyUser / organizationUser';

CREATE SEQUENCE IF NOT EXISTS "sys_app_business_config_id_seq";
-- sys_app_business_config
CREATE TABLE IF NOT EXISTS "sys_app_business_config" (
  "id" bigint DEFAULT nextval('sys_app_business_config_id_seq'::regclass) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "app_name" character varying(200),
  "app_icon" character varying(500),
  "web_icon" character varying(500),
  "app_group" character varying(100),
  "link_type" character varying(50),
  "link_url" character varying(500),
  "open_mode" character varying(50),
  "is_show" character(1) DEFAULT '1'::bpchar,
  "is_default" integer DEFAULT 0,
  "sort" integer DEFAULT 0,
  "group_name" character varying(200),
  "group_icon" character varying(500),
  "grid_style" character varying(50),
  "list_style" character varying(50),
  "pc_show" character varying(10),
  "app_show" character varying(10),
  "title" character varying(200),
  "brief_intro" character varying(500),
  "display_diagram" character varying(500),
  "background_image" character varying(500),
  "img" character varying(500),
  "img1" character varying(500),
  "img2" character varying(500),
  "app_list" text,
  "user_list" text,
  "dept_list" text,
  "role_list" text,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "content" text,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_app_business_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_app_business_del ON sys_app_business_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_app_business_parent ON sys_app_business_config USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_app_business_type ON sys_app_business_config USING btree (config_type);
COMMENT ON TABLE "sys_app_business_config" IS '个人设置-应用分类/专业应用/快捷应用配置表';
COMMENT ON COLUMN "sys_app_business_config"."config_type" IS '配置类型：appClassify-应用分类，majorApp-专业应用，quicklyApp-快捷应用';

CREATE SEQUENCE IF NOT EXISTS "sys_app_classify_id_seq";
-- sys_app_classify
CREATE TABLE IF NOT EXISTS "sys_app_classify" (
  "id" bigint DEFAULT nextval('sys_app_classify_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "code" character varying(50) NOT NULL,
  "icon" character varying(255),
  "parent_id" bigint DEFAULT 0,
  "path" character varying(500),
  "level" integer DEFAULT 1,
  "is_show" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "background_color" character varying(20),
  "text_color" character varying(20),
  "border_color" character varying(20),
  "border_radius" integer,
  "head" character varying(500),
  "select_app" character varying(500),
  "cover_image" character varying(500),
  "user_ids" text,
  "dept_ids" text,
  "role_ids" text,
  "extend1" character varying(500),
  "extend2" character varying(500),
  "extend3" character varying(500),
  "remark" character varying(500),
  "tenant_id" bigint DEFAULT 1,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "status" integer DEFAULT 1,
  "type" character varying(50),
  "business_type" character varying(50) DEFAULT NULL::character varying,
  "show_in_apps" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_app_classify_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sac_code ON sys_app_classify USING btree (code);
CREATE INDEX IF NOT EXISTS idx_sac_del_flag ON sys_app_classify USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sac_parent_id ON sys_app_classify USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_sac_sort ON sys_app_classify USING btree (sort);
COMMENT ON TABLE "sys_app_classify" IS '应用分类表';
COMMENT ON COLUMN "sys_app_classify"."code" IS '分类编码，唯一';
COMMENT ON COLUMN "sys_app_classify"."parent_id" IS '父级ID，0表示顶级';
COMMENT ON COLUMN "sys_app_classify"."path" IS '层级路径，如: /1/2/3';
COMMENT ON COLUMN "sys_app_classify"."is_show" IS '是否显示: 0-隐藏 1-显示';
COMMENT ON COLUMN "sys_app_classify"."head" IS 'PC版本设计JSON';
COMMENT ON COLUMN "sys_app_classify"."select_app" IS '选择应用JSON';
COMMENT ON COLUMN "sys_app_classify"."status" IS '状态：0-正常，1-停用（字典 sys_normal_disable）';
COMMENT ON COLUMN "sys_app_classify"."type" IS '业务类型编码，关联 sys_hhy_business_type 表的 code 字段';
COMMENT ON COLUMN "sys_app_classify"."show_in_apps" IS '是否在应用页面显示：0-不显示（默认），1-显示';

-- sys_app_icon
CREATE TABLE IF NOT EXISTS "sys_app_icon" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "icon_url" character varying(500),
  "background_color" character varying(50),
  "jump_url" character varying(500),
  "open_mode" character varying(20) DEFAULT 'current'::character varying,
  "sort_order" integer DEFAULT 0,
  "status" smallint DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_app_icon_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_app_icon_tenant_id ON sys_app_icon USING btree (tenant_id);
COMMENT ON TABLE "sys_app_icon" IS '应用图标';
COMMENT ON COLUMN "sys_app_icon"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_app_page_config_id_seq";
-- sys_app_page_config
CREATE TABLE IF NOT EXISTS "sys_app_page_config" (
  "id" bigint DEFAULT nextval('sys_app_page_config_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "effect_page" character varying(50) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "page_title" character varying(200),
  "title_color" character varying(50),
  "title_align" character varying(20),
  "copywriting_title" character varying(500),
  "copywriting_content" text,
  "copywriting_color" character varying(50),
  "show_user_avatar" integer DEFAULT 1,
  "show_user_name" integer DEFAULT 1,
  "show_user_dept" integer DEFAULT 1,
  "avatar_url" character varying(500),
  "module_news_enabled" integer DEFAULT 1,
  "module_schedule_enabled" integer DEFAULT 1,
  "module_approval_enabled" integer DEFAULT 1,
  "module_message_enabled" integer DEFAULT 1,
  "module_contact_enabled" integer DEFAULT 1,
  "module_service_enabled" integer DEFAULT 1,
  "layout_type" character varying(50) DEFAULT 'grid'::character varying,
  "columns_count" integer DEFAULT 4,
  "item_spacing" integer DEFAULT 10,
  "background_color" character varying(50),
  "background_image" character varying(500),
  "border_radius" integer DEFAULT 8,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_app_page_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_app_page_del ON sys_app_page_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_app_page_effect ON sys_app_page_config USING btree (effect_page);
CREATE INDEX IF NOT EXISTS idx_app_page_enabled ON sys_app_page_config USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_app_page_type ON sys_app_page_config USING btree (config_type);
COMMENT ON TABLE "sys_app_page_config" IS '个人设置-APP页面配置表';
COMMENT ON COLUMN "sys_app_page_config"."effect_page" IS '生效页面：home-首页，sidebar-边栏，contact-联系人，mine-我的';
COMMENT ON COLUMN "sys_app_page_config"."config_type" IS '配置类型：title-标题，copywriting-文案，userInfo-用户信息，moduleSwitch-模块开关';
COMMENT ON COLUMN "sys_app_page_config"."is_enabled" IS '是否启用：0-禁用，1-启用';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_area";
-- sys_area
CREATE TABLE IF NOT EXISTS "sys_area" (
  "area_id" bigint DEFAULT nextval('seq_sys_area'::regclass) NOT NULL,
  "parent_id" bigint DEFAULT 0 NOT NULL,
  "ancestors" character varying(500) DEFAULT ''::character varying,
  "area_name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "order_num" integer DEFAULT 0,
  "area_code" character varying(50) DEFAULT ''::character varying,
  "area_level" character varying(10) DEFAULT ''::character varying,
  "area_type" character varying(2) DEFAULT '1'::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_area_pkey" PRIMARY KEY ("area_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_area_ancestors ON sys_area USING btree (ancestors);
CREATE INDEX IF NOT EXISTS idx_sys_area_area_code ON sys_area USING btree (area_code);
CREATE INDEX IF NOT EXISTS idx_sys_area_del_flag ON sys_area USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_area_parent_id ON sys_area USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_area_status ON sys_area USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_area_tenant_id ON sys_area USING btree (tenant_id);
COMMENT ON TABLE "sys_area" IS '系统区域表';
COMMENT ON COLUMN "sys_area"."area_type" IS '区域类型（1=省，2=市，3=区/县）';
COMMENT ON COLUMN "sys_area"."status" IS '区域状态（0=正常，1=停用）';
COMMENT ON COLUMN "sys_area"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_business_config_id_seq";
-- sys_business_config
CREATE TABLE IF NOT EXISTS "sys_business_config" (
  "id" bigint DEFAULT nextval('sys_business_config_id_seq'::regclass) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "year" character varying(10),
  "month" character varying(10),
  "personnel_name" character varying(100),
  "phone" character varying(20),
  "department" character varying(100),
  "base_pay" numeric(12,2),
  "merit_pay" numeric(12,2),
  "bonus" numeric(12,2),
  "punishment" numeric(12,2),
  "meal_subsidy" numeric(12,2),
  "transport_subsidy" numeric(12,2),
  "commission" numeric(12,2),
  "social_security" numeric(12,2),
  "personal_tax" numeric(12,2),
  "accumulation_fund" numeric(12,2),
  "total_salary" numeric(12,2),
  "contract_title" character varying(200),
  "contract_type" character varying(50),
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "number_of_years" integer,
  "entry_time" timestamp(6) without time zone,
  "probation_time" integer,
  "post" character varying(100),
  "content" text,
  "file_url" character varying(500),
  "state" character varying(10) DEFAULT '0'::character varying,
  "status" character varying(10) DEFAULT '1'::character varying,
  "sort" integer DEFAULT 0,
  "remark" character varying(500),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_business_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_business_config_del ON sys_business_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_business_config_state ON sys_business_config USING btree (state);
CREATE INDEX IF NOT EXISTS idx_business_config_type ON sys_business_config USING btree (config_type);
CREATE INDEX IF NOT EXISTS idx_business_config_year_month ON sys_business_config USING btree (year, month);
COMMENT ON TABLE "sys_business_config" IS '个人设置-业务配置表（工资/合同/人事/实习）';
COMMENT ON COLUMN "sys_business_config"."config_type" IS '配置类型：wage-工资，contract-合同，person-人事，intern-实习';
COMMENT ON COLUMN "sys_business_config"."state" IS '状态：0-未发布，1-已发布';

-- sys_carousel
CREATE TABLE IF NOT EXISTS "sys_carousel" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "style_id" integer DEFAULT 1 NOT NULL,
  "grid_columns" integer,
  "auto_play" boolean DEFAULT true,
  "display_time" integer DEFAULT 3000,
  "transition_speed" numeric(5,2) DEFAULT 0.50,
  "status" smallint DEFAULT 1,
  "sort_order" integer DEFAULT 0,
  "remark" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_carousel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_carousel_tenant_id ON sys_carousel USING btree (tenant_id);
COMMENT ON TABLE "sys_carousel" IS '轮播图';
COMMENT ON COLUMN "sys_carousel"."id" IS '轮播图ID';
COMMENT ON COLUMN "sys_carousel"."style_id" IS '样式：1通栏 2多图网格 3普通 4图文网格';
COMMENT ON COLUMN "sys_carousel"."tenant_id" IS '租户编号';

-- sys_carousel_image
CREATE TABLE IF NOT EXISTS "sys_carousel_image" (
  "id" bigint NOT NULL,
  "carousel_id" bigint NOT NULL,
  "image_url" character varying(500) NOT NULL,
  "description" character varying(200),
  "show_description" boolean DEFAULT false,
  "link_url" character varying(500),
  "open_mode" character varying(20) DEFAULT 'current'::character varying,
  "sort_order" integer DEFAULT 0,
  "status" smallint DEFAULT 1,
  "remark" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_carousel_image_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_carousel_image_carousel_id ON sys_carousel_image USING btree (carousel_id);
CREATE INDEX IF NOT EXISTS idx_sys_carousel_image_tenant_id ON sys_carousel_image USING btree (tenant_id);
COMMENT ON TABLE "sys_carousel_image" IS '轮播图图片';
COMMENT ON COLUMN "sys_carousel_image"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_checkin_config";
-- sys_checkin_config
CREATE TABLE IF NOT EXISTS "sys_checkin_config" (
  "id" bigint DEFAULT nextval('seq_sys_checkin_config'::regclass) NOT NULL,
  "config_name" character varying(100) DEFAULT ''::character varying,
  "config_type" character varying(50) DEFAULT ''::character varying,
  "checkin_type" character varying(20) DEFAULT 'normal'::character varying,
  "work_start_time" character varying(10) DEFAULT '09:00'::character varying,
  "work_end_time" character varying(10) DEFAULT '18:00'::character varying,
  "am_start_time" character varying(10) DEFAULT '09:00'::character varying,
  "am_end_time" character varying(10) DEFAULT '12:00'::character varying,
  "pm_start_time" character varying(10) DEFAULT '14:00'::character varying,
  "pm_end_time" character varying(10) DEFAULT '18:00'::character varying,
  "late_threshold" integer DEFAULT 0,
  "early_threshold" integer DEFAULT 0,
  "must_upload_pic" character varying(2) DEFAULT '0'::character varying,
  "must_upload_addr" character varying(2) DEFAULT '0'::character varying,
  "allow_remote_checkin" character varying(2) DEFAULT '0'::character varying,
  "remote_range" integer DEFAULT 100,
  "work_days" character varying(50) DEFAULT '1,2,3,4,5'::character varying,
  "enable_ai_check" character varying(2) DEFAULT '0'::character varying,
  "enable_face_compare" character varying(2) DEFAULT '0'::character varying,
  "enable_outer_check" character varying(2) DEFAULT '1'::character varying,
  "overtime_rules" text DEFAULT ''::text,
  "leave_rules" text DEFAULT ''::text,
  "holiday_config" text DEFAULT ''::text,
  "location_list" text DEFAULT ''::text,
  "wifi_list" text DEFAULT ''::text,
  "is_default" character varying(2) DEFAULT '0'::character varying,
  "status" character varying(2) DEFAULT '1'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_checkin_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_config_type ON sys_checkin_config USING btree (config_type);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_del_flag ON sys_checkin_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_is_default ON sys_checkin_config USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_status ON sys_checkin_config USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_checkin_config_tenant_id ON sys_checkin_config USING btree (tenant_id);
COMMENT ON TABLE "sys_checkin_config" IS '考勤配置表';
COMMENT ON COLUMN "sys_checkin_config"."checkin_type" IS '考勤类型（normal=正常考勤，flexible=弹性考勤，remote=远程考勤）';
COMMENT ON COLUMN "sys_checkin_config"."late_threshold" IS '迟到阈值（分钟）';
COMMENT ON COLUMN "sys_checkin_config"."early_threshold" IS '早退阈值（分钟）';
COMMENT ON COLUMN "sys_checkin_config"."work_days" IS '工作日（逗号分隔，1=周一，7=周日）';
COMMENT ON COLUMN "sys_checkin_config"."tenant_id" IS '租户编号';

-- sys_client
CREATE TABLE IF NOT EXISTS "sys_client" (
  "id" bigint NOT NULL,
  "client_id" character varying(64) DEFAULT ''::character varying,
  "client_key" character varying(32) DEFAULT ''::character varying,
  "client_secret" character varying(255) DEFAULT ''::character varying,
  "grant_type" character varying(255) DEFAULT ''::character varying,
  "device_type" character varying(32) DEFAULT ''::character varying,
  "active_timeout" integer DEFAULT 1800,
  "timeout" integer DEFAULT 604800,
  "status" character(1) DEFAULT '0'::bpchar,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  CONSTRAINT "sys_client_pkey" PRIMARY KEY ("id")
);

CREATE SEQUENCE IF NOT EXISTS "sys_cms_article_id_seq";
-- sys_cms_article
CREATE TABLE IF NOT EXISTS "sys_cms_article" (
  "id" bigint DEFAULT nextval('sys_cms_article_id_seq'::regclass) NOT NULL,
  "column_id" bigint,
  "title" character varying(255) NOT NULL,
  "summary" character varying(500),
  "cover" character varying(500),
  "author" character varying(64),
  "publish_date" timestamp(6) without time zone,
  "view_count" integer DEFAULT 0,
  "status" character varying(16) DEFAULT 'published'::character varying,
  "content" text,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_cms_article_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cms_article_column ON sys_cms_article USING btree (column_id);
CREATE INDEX IF NOT EXISTS idx_cms_article_del ON sys_cms_article USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_cms_article_status ON sys_cms_article USING btree (status);
COMMENT ON TABLE "sys_cms_article" IS 'CMS 文章';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_company_config";
-- sys_company_config
CREATE TABLE IF NOT EXISTS "sys_company_config" (
  "id" bigint DEFAULT nextval('seq_sys_company_config'::regclass) NOT NULL,
  "company_name" character varying(255) DEFAULT ''::character varying,
  "short_name" character varying(100) DEFAULT ''::character varying,
  "credit_code" character varying(50) DEFAULT ''::character varying,
  "legal_person" character varying(100) DEFAULT ''::character varying,
  "contact_phone" character varying(20) DEFAULT ''::character varying,
  "address" character varying(500) DEFAULT ''::character varying,
  "logo" character varying(500) DEFAULT ''::character varying,
  "description" text DEFAULT ''::text,
  "sync_enabled" character varying(2) DEFAULT '0'::character varying,
  "third_party_id" character varying(255) DEFAULT ''::character varying,
  "third_party_key" character varying(255) DEFAULT ''::character varying,
  "third_party_secret" character varying(255) DEFAULT ''::character varying,
  "third_party_url" character varying(500) DEFAULT ''::character varying,
  "remark" text DEFAULT ''::text,
  "sort" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '1'::character varying,
  "tenant_id" bigint DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "version" integer DEFAULT 0,
  CONSTRAINT "sys_company_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_company_status ON sys_company_config USING btree (status);
CREATE INDEX IF NOT EXISTS idx_company_tenant ON sys_company_config USING btree (tenant_id);
COMMENT ON TABLE "sys_company_config" IS '公司配置表';
COMMENT ON COLUMN "sys_company_config"."id" IS '主键ID';
COMMENT ON COLUMN "sys_company_config"."company_name" IS '公司名称';
COMMENT ON COLUMN "sys_company_config"."short_name" IS '公司简称';
COMMENT ON COLUMN "sys_company_config"."credit_code" IS '统一社会信用代码';
COMMENT ON COLUMN "sys_company_config"."legal_person" IS '法人代表';
COMMENT ON COLUMN "sys_company_config"."sync_enabled" IS '是否启用同步：0-禁用，1-启用';
COMMENT ON COLUMN "sys_company_config"."third_party_id" IS '第三方ID';
COMMENT ON COLUMN "sys_company_config"."third_party_key" IS '第三方KEY';
COMMENT ON COLUMN "sys_company_config"."third_party_secret" IS '第三方Secret';

-- sys_config
CREATE TABLE IF NOT EXISTS "sys_config" (
  "config_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "config_name" character varying(100) DEFAULT ''::character varying,
  "config_key" character varying(100) DEFAULT ''::character varying,
  "config_value" text DEFAULT ''::character varying,
  "config_type" character(1) DEFAULT 'N'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500),
  CONSTRAINT "sys_config_pkey" PRIMARY KEY ("config_id")
);
COMMENT ON TABLE "sys_config" IS '参数配置表';

-- sys_configuration
CREATE TABLE IF NOT EXISTS "sys_configuration" (
  "id" bigint NOT NULL,
  "font_size" character varying(20),
  "menu_css" character varying(100),
  "menu_width" integer,
  "collapse_icon" character varying(100),
  "menu_address" character varying(50),
  "menu_address_margin" character varying(50),
  "menu_address_value" integer,
  "menu_address_suffix" character varying(20),
  "system_width" character varying(50),
  "system_width_value" integer,
  "index_background" character varying(200),
  "index_background_value" character varying(200),
  "flow_css" character varying(100),
  "work_css" character varying(100),
  "market_server" character varying(200),
  "system_title" character varying(100),
  "system_title_icon" character varying(200),
  "login_icon" character varying(200),
  "is_enable_watermark" character(1) DEFAULT '0'::bpchar,
  "watermark_transparent" character varying(20),
  "watermark_show_content" character varying(200),
  "is_bold" character(1) DEFAULT '0'::bpchar,
  "is_auto_convert" character(1) DEFAULT '0'::bpchar,
  "auto_save_switch" character(1) DEFAULT '1'::bpchar,
  "cooperate_with_switch" character(1) DEFAULT '1'::bpchar,
  "im_websocket_enabled" character(1) DEFAULT '1'::bpchar,
  "max_concurrent_logins" integer DEFAULT 3,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "index_with" integer,
  "head_with" integer,
  "flow_with" integer,
  "form_with" integer,
  "public_file_with" integer,
  "related_data_with" integer,
  "opinion_with" integer,
  "plug_in_with" integer DEFAULT 1,
  "plug_in_with_url" character varying(200),
  "plug_in_with_post" character varying(20),
  "plug_in_with_file_url" character varying(500),
  "perview" integer DEFAULT 1,
  "perview_url" character varying(200),
  "perview_post" character varying(20),
  "perview_file_url" character varying(500),
  "appid" character varying(100),
  "appkey" character varying(200),
  "download_host" character varying(500),
  "domain" character varying(500),
  "modifier" character varying(500),
  "file_server_flag" character(1) DEFAULT '0'::bpchar,
  "file_server_ip" character varying(50),
  "file_server_port" character varying(20),
  "file_server_route_one" character varying(200),
  "file_server_route_two" character varying(200),
  "file_server_route_three" character varying(200),
  "content_with" integer,
  "content_with_background" character varying(50),
  "content_with_background_value" character varying(500),
  "label_mode" character varying(20),
  "messag_push_type" character varying(20),
  "messag_push_key" character varying(200),
  "messag_push_secret" character varying(500),
  "sms_switch" character varying(20),
  "sms_platform" character varying(20),
  "sms_account" character varying(100),
  "sms_password" character varying(200),
  "sms_signature" character varying(200),
  "use_sms_member_list" text,
  "boot_page_switch_list" text,
  "preview_ip" character varying(100),
  "preview_post" character varying(20),
  "preview_source" character varying(500),
  "websocket_url" character varying(500),
  "auto_save" integer DEFAULT 3,
  "card" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_configuration_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_configuration_tenant_id ON sys_configuration USING btree (tenant_id);
COMMENT ON TABLE "sys_configuration" IS '系统全局配置';
COMMENT ON COLUMN "sys_configuration"."index_with" IS '流程整体宽度';
COMMENT ON COLUMN "sys_configuration"."head_with" IS '流程头宽度';
COMMENT ON COLUMN "sys_configuration"."flow_with" IS '步骤条宽度';
COMMENT ON COLUMN "sys_configuration"."form_with" IS '表单区宽度';
COMMENT ON COLUMN "sys_configuration"."public_file_with" IS '公共附件宽度';
COMMENT ON COLUMN "sys_configuration"."related_data_with" IS '相关数据宽度';
COMMENT ON COLUMN "sys_configuration"."opinion_with" IS '意见区宽度';
COMMENT ON COLUMN "sys_configuration"."plug_in_with" IS '附件阅读插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同';
COMMENT ON COLUMN "sys_configuration"."plug_in_with_url" IS '附件阅读插件配置地址';
COMMENT ON COLUMN "sys_configuration"."plug_in_with_post" IS '附件阅读插件端口号';
COMMENT ON COLUMN "sys_configuration"."plug_in_with_file_url" IS '附件阅读插件文件来源地址';
COMMENT ON COLUMN "sys_configuration"."perview" IS '附件编辑插件类型：1-onlyoffice, 2-专用阅读器, 3-wps桌面, 4-wps协同';
COMMENT ON COLUMN "sys_configuration"."perview_url" IS '附件编辑插件配置地址';
COMMENT ON COLUMN "sys_configuration"."perview_post" IS '附件编辑插件端口号';
COMMENT ON COLUMN "sys_configuration"."perview_file_url" IS '附件编辑插件文件来源地址';
COMMENT ON COLUMN "sys_configuration"."appid" IS 'WPS协同AppID';
COMMENT ON COLUMN "sys_configuration"."appkey" IS 'WPS协同AppKey';
COMMENT ON COLUMN "sys_configuration"."download_host" IS 'WPS下载地址';
COMMENT ON COLUMN "sys_configuration"."domain" IS 'WPS原生地址';
COMMENT ON COLUMN "sys_configuration"."modifier" IS 'WPS加密规则';
COMMENT ON COLUMN "sys_configuration"."file_server_flag" IS '文件服务器启用开关：0-关闭, 1-开启';
COMMENT ON COLUMN "sys_configuration"."file_server_ip" IS '文件服务器IP';
COMMENT ON COLUMN "sys_configuration"."file_server_port" IS '文件服务器端口';
COMMENT ON COLUMN "sys_configuration"."file_server_route_one" IS '文件服务器存放路径1';
COMMENT ON COLUMN "sys_configuration"."file_server_route_two" IS '文件服务器存放路径2';
COMMENT ON COLUMN "sys_configuration"."file_server_route_three" IS '文件服务器存放路径3';
COMMENT ON COLUMN "sys_configuration"."content_with" IS '内容区宽度(px)';
COMMENT ON COLUMN "sys_configuration"."content_with_background" IS '内容区背景类型：0-颜色, 1-图片';
COMMENT ON COLUMN "sys_configuration"."content_with_background_value" IS '内容区背景值(颜色或图片路径)';
COMMENT ON COLUMN "sys_configuration"."label_mode" IS '标签页模式：0-不启用, 1-启用';
COMMENT ON COLUMN "sys_configuration"."messag_push_type" IS '消息推送类型：0-个推, 1-极光';
COMMENT ON COLUMN "sys_configuration"."messag_push_key" IS '消息推送 Key';
COMMENT ON COLUMN "sys_configuration"."messag_push_secret" IS '消息推送 Secret';
COMMENT ON COLUMN "sys_configuration"."sms_switch" IS '短信通知开关：0-关闭, 1-开启';
COMMENT ON COLUMN "sys_configuration"."sms_platform" IS '短信平台：0-企业宝, 1-云mas, 2-致晟, 3-阿里云';
COMMENT ON COLUMN "sys_configuration"."sms_account" IS '短信账号';
COMMENT ON COLUMN "sys_configuration"."sms_password" IS '短信密码';
COMMENT ON COLUMN "sys_configuration"."sms_signature" IS '短信签名';
COMMENT ON COLUMN "sys_configuration"."use_sms_member_list" IS '短信通知生效用户列表(JSON)';
COMMENT ON COLUMN "sys_configuration"."boot_page_switch_list" IS '引导页配置列表(JSON)';
COMMENT ON COLUMN "sys_configuration"."preview_ip" IS '在线预览文件插件地址';
COMMENT ON COLUMN "sys_configuration"."preview_post" IS '在线预览端口号';
COMMENT ON COLUMN "sys_configuration"."preview_source" IS '在线预览文件来源地址';
COMMENT ON COLUMN "sys_configuration"."websocket_url" IS '表格协同WebSocket地址';
COMMENT ON COLUMN "sys_configuration"."auto_save" IS '表格协同自动保存时间(秒)';
COMMENT ON COLUMN "sys_configuration"."card" IS '客服经理名片图片';
COMMENT ON COLUMN "sys_configuration"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_context_menu_id_seq";
-- sys_context_menu
CREATE TABLE IF NOT EXISTS "sys_context_menu" (
  "id" bigint DEFAULT nextval('sys_context_menu_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "code" character varying(100) NOT NULL,
  "menu_ids" character varying(2000),
  "status" smallint DEFAULT 1,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "is_deleted" smallint DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_context_menu_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_context_menu_is_deleted ON sys_context_menu USING btree (is_deleted);
CREATE INDEX IF NOT EXISTS idx_context_menu_status ON sys_context_menu USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_context_menu_tenant_id ON sys_context_menu USING btree (tenant_id);
COMMENT ON TABLE "sys_context_menu" IS '右键菜单类型表';
COMMENT ON COLUMN "sys_context_menu"."name" IS '右键菜单名称';
COMMENT ON COLUMN "sys_context_menu"."code" IS '右键菜单编码(唯一)';
COMMENT ON COLUMN "sys_context_menu"."menu_ids" IS '绑定的菜单ID列表';
COMMENT ON COLUMN "sys_context_menu"."status" IS '状态: 0-停用 1-启用';
COMMENT ON COLUMN "sys_context_menu"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_context_menu_item_id_seq";
-- sys_context_menu_item
CREATE TABLE IF NOT EXISTS "sys_context_menu_item" (
  "id" bigint DEFAULT nextval('sys_context_menu_item_id_seq'::regclass) NOT NULL,
  "context_menu_id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "icon" character varying(100),
  "action_type" character varying(50),
  "action_value" character varying(500),
  "sort" integer DEFAULT 0,
  "status" smallint DEFAULT 1,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "is_deleted" smallint DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_context_menu_item_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_context_menu_item_is_deleted ON sys_context_menu_item USING btree (is_deleted);
CREATE INDEX IF NOT EXISTS idx_context_menu_item_menu ON sys_context_menu_item USING btree (context_menu_id);
CREATE INDEX IF NOT EXISTS idx_context_menu_item_menu_id ON sys_context_menu_item USING btree (context_menu_id);
CREATE INDEX IF NOT EXISTS idx_context_menu_item_sort ON sys_context_menu_item USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_context_menu_item_status ON sys_context_menu_item USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_context_menu_item_tenant_id ON sys_context_menu_item USING btree (tenant_id);
COMMENT ON TABLE "sys_context_menu_item" IS '右键菜单项表';
COMMENT ON COLUMN "sys_context_menu_item"."context_menu_id" IS '右键菜单ID';
COMMENT ON COLUMN "sys_context_menu_item"."name" IS '菜单项名称';
COMMENT ON COLUMN "sys_context_menu_item"."icon" IS '图标';
COMMENT ON COLUMN "sys_context_menu_item"."action_type" IS '动作类型: url-打开链接 function-执行函数 confirm-确认操作';
COMMENT ON COLUMN "sys_context_menu_item"."action_value" IS '动作值';
COMMENT ON COLUMN "sys_context_menu_item"."sort" IS '排序';
COMMENT ON COLUMN "sys_context_menu_item"."status" IS '状态: 0-停用 1-启用';
COMMENT ON COLUMN "sys_context_menu_item"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_contract_file_id_seq";
-- sys_contract_file
CREATE TABLE IF NOT EXISTS "sys_contract_file" (
  "id" bigint DEFAULT nextval('sys_contract_file_id_seq'::regclass) NOT NULL,
  "contract_id" bigint DEFAULT 0 NOT NULL,
  "file_name" character varying(200) DEFAULT ''::character varying,
  "file_url" character varying(500) DEFAULT ''::character varying,
  "file_size" bigint DEFAULT 0,
  "file_type" character varying(50) DEFAULT ''::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_contract_file_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_file_contract ON sys_contract_file USING btree (contract_id);
CREATE INDEX IF NOT EXISTS idx_contract_file_del ON sys_contract_file USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_file_contract ON sys_contract_file USING btree (contract_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_file_tenant_id ON sys_contract_file USING btree (tenant_id);
COMMENT ON TABLE "sys_contract_file" IS '合同文件表';
COMMENT ON COLUMN "sys_contract_file"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_contract_info_id_seq";
-- sys_contract_info
CREATE TABLE IF NOT EXISTS "sys_contract_info" (
  "id" bigint DEFAULT nextval('sys_contract_info_id_seq'::regclass) NOT NULL,
  "name" character varying(200) DEFAULT ''::character varying,
  "no" character varying(50) DEFAULT ''::character varying,
  "type" character varying(50) DEFAULT ''::character varying,
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "auto_time" character varying(50) DEFAULT ''::character varying,
  "payment_type" character varying(50) DEFAULT ''::character varying,
  "contract_money" numeric(14,2) DEFAULT 0.00,
  "sign_time" timestamp(6) without time zone,
  "sign_status" integer DEFAULT 0,
  "purchase" character varying(100) DEFAULT ''::character varying,
  "gist" character varying(200) DEFAULT ''::character varying,
  "principal" bigint DEFAULT 0,
  "principal_name" character varying(100) DEFAULT ''::character varying,
  "principal_image" character varying(500) DEFAULT ''::character varying,
  "principal_office" character varying(100) DEFAULT ''::character varying,
  "principal_post" character varying(100) DEFAULT ''::character varying,
  "belong_project" character varying(200) DEFAULT ''::character varying,
  "parent_id" bigint DEFAULT 0,
  "order_table" character varying(100) DEFAULT ''::character varying,
  "party_a" character varying(200) DEFAULT ''::character varying,
  "party_b" character varying(200) DEFAULT ''::character varying,
  "party_c" character varying(200) DEFAULT ''::character varying,
  "party_d" character varying(200) DEFAULT ''::character varying,
  "content" text,
  "important" text,
  "related" text DEFAULT ''::character varying,
  "reminder" character varying(10) DEFAULT '0'::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "gathering" numeric(14,2) DEFAULT 0.00,
  "payment" numeric(14,2) DEFAULT 0.00,
  "contract_id" character varying(64) DEFAULT ''::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "before_day" integer,
  "before_caution_member" character varying(500),
  "before_num" character varying(50),
  "out" character varying(10),
  "out_caution_member" character varying(500),
  "out_num" character varying(50),
  "quality" character varying(10),
  "quality_count" integer,
  "quality_unit" character varying(20),
  "quality_start_date" date,
  "quality_num" integer,
  "quality_member" character varying(500),
  "receipt" character varying(10),
  "verification" character varying(10),
  CONSTRAINT "sys_contract_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_del_flag ON sys_contract_info USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_contract_end_time ON sys_contract_info USING btree (end_time);
CREATE INDEX IF NOT EXISTS idx_contract_no ON sys_contract_info USING btree (no);
CREATE INDEX IF NOT EXISTS idx_contract_parent_id ON sys_contract_info USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_contract_principal ON sys_contract_info USING btree (principal);
CREATE INDEX IF NOT EXISTS idx_contract_start_time ON sys_contract_info USING btree (start_time);
CREATE INDEX IF NOT EXISTS idx_contract_status ON sys_contract_info USING btree (status);
CREATE INDEX IF NOT EXISTS idx_contract_type ON sys_contract_info USING btree (type);
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_create_time ON sys_contract_info USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_status ON sys_contract_info USING btree (status, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_info_tenant_id ON sys_contract_info USING btree (tenant_id);
COMMENT ON TABLE "sys_contract_info" IS '合同信息表';
COMMENT ON COLUMN "sys_contract_info"."no" IS '合同编号';
COMMENT ON COLUMN "sys_contract_info"."type" IS '合同类型';
COMMENT ON COLUMN "sys_contract_info"."contract_money" IS '合同金额';
COMMENT ON COLUMN "sys_contract_info"."sign_status" IS '签署状态:0未签/1已签';
COMMENT ON COLUMN "sys_contract_info"."principal" IS '负责人用户ID';
COMMENT ON COLUMN "sys_contract_info"."status" IS '履行状态:0执行中/1已完成/2已终止';
COMMENT ON COLUMN "sys_contract_info"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_contract_info"."before_day" IS '到期提前提醒天数';
COMMENT ON COLUMN "sys_contract_info"."before_caution_member" IS '到期提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN "sys_contract_info"."before_num" IS '到期提醒频次';
COMMENT ON COLUMN "sys_contract_info"."out" IS '超期提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN "sys_contract_info"."out_caution_member" IS '超期提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN "sys_contract_info"."out_num" IS '超期提醒频次';
COMMENT ON COLUMN "sys_contract_info"."quality" IS '质保提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN "sys_contract_info"."quality_count" IS '质保期时长';
COMMENT ON COLUMN "sys_contract_info"."quality_unit" IS '质保期单位：day-天，month-月，year-年';
COMMENT ON COLUMN "sys_contract_info"."quality_start_date" IS '质保开始日期';
COMMENT ON COLUMN "sys_contract_info"."quality_num" IS '质保提醒提前天数';
COMMENT ON COLUMN "sys_contract_info"."quality_member" IS '质保提醒人员（用户ID逗号分隔）';
COMMENT ON COLUMN "sys_contract_info"."receipt" IS '收付款提醒：0-不提醒，1-提醒';
COMMENT ON COLUMN "sys_contract_info"."verification" IS '验收提醒：0-不提醒，1-提醒';

CREATE SEQUENCE IF NOT EXISTS "sys_contract_member_id_seq";
-- sys_contract_member
CREATE TABLE IF NOT EXISTS "sys_contract_member" (
  "id" bigint DEFAULT nextval('sys_contract_member_id_seq'::regclass) NOT NULL,
  "contract_id" bigint DEFAULT 0 NOT NULL,
  "member_type" character varying(20) DEFAULT 'member'::character varying,
  "user_id" bigint DEFAULT 0,
  "user_name" character varying(100) DEFAULT ''::character varying,
  "user_image" character varying(500) DEFAULT ''::character varying,
  "office" character varying(100) DEFAULT ''::character varying,
  "post" character varying(100) DEFAULT ''::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_contract_member_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_member_contract ON sys_contract_member USING btree (contract_id);
CREATE INDEX IF NOT EXISTS idx_contract_member_type ON sys_contract_member USING btree (member_type);
CREATE INDEX IF NOT EXISTS idx_contract_member_user ON sys_contract_member USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_sys_contract_member_contract ON sys_contract_member USING btree (contract_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_member_tenant_id ON sys_contract_member USING btree (tenant_id);
COMMENT ON TABLE "sys_contract_member" IS '合同成员表';
COMMENT ON COLUMN "sys_contract_member"."contract_id" IS '合同ID';
COMMENT ON COLUMN "sys_contract_member"."member_type" IS '成员类型:member参与人/cc抄送';
COMMENT ON COLUMN "sys_contract_member"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_css_setting_id_seq";
-- sys_css_setting
CREATE TABLE IF NOT EXISTS "sys_css_setting" (
  "id" bigint DEFAULT nextval('sys_css_setting_id_seq'::regclass) NOT NULL,
  "name" character varying(100) DEFAULT NULL::character varying,
  "use_member_list" text,
  "department_list" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" integer DEFAULT 0,
  "tenant_code" character varying(20) DEFAULT NULL::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_css_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_css_setting_del ON sys_css_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_css_setting_tenant_id ON sys_css_setting USING btree (tenant_id);
COMMENT ON TABLE "sys_css_setting" IS '自定义皮肤配置(基础设置-样式相关)';
COMMENT ON COLUMN "sys_css_setting"."name" IS '皮肤名称';
COMMENT ON COLUMN "sys_css_setting"."use_member_list" IS '生效用户列表(JSON数组文本)';
COMMENT ON COLUMN "sys_css_setting"."department_list" IS '生效部门列表(JSON数组文本)';
COMMENT ON COLUMN "sys_css_setting"."del_flag" IS '删除标志';
COMMENT ON COLUMN "sys_css_setting"."tenant_code" IS '租户编号';
COMMENT ON COLUMN "sys_css_setting"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_custom_program";
-- sys_custom_program
CREATE TABLE IF NOT EXISTS "sys_custom_program" (
  "id" bigint DEFAULT nextval('seq_sys_custom_program'::regclass) NOT NULL,
  "program_name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "program_code" character varying(50) DEFAULT ''::character varying NOT NULL,
  "program_type" character varying(20) DEFAULT 'app'::character varying,
  "category_id" bigint,
  "icon_url" character varying(500) DEFAULT ''::character varying,
  "icon_color" character varying(20) DEFAULT ''::character varying,
  "app_url" character varying(500) DEFAULT ''::character varying,
  "pc_url" character varying(500) DEFAULT ''::character varying,
  "target" character varying(20) DEFAULT '_self'::character varying,
  "params" text DEFAULT ''::text,
  "description" character varying(500) DEFAULT ''::character varying,
  "version" character varying(20) DEFAULT ''::character varying,
  "author" character varying(100) DEFAULT ''::character varying,
  "size" character varying(20) DEFAULT ''::character varying,
  "permission" character varying(200) DEFAULT ''::character varying,
  "required_roles" character varying(200) DEFAULT ''::character varying,
  "required_depts" character varying(200) DEFAULT ''::character varying,
  "is_external" character varying(2) DEFAULT '0'::character varying,
  "is_fullscreen" character varying(2) DEFAULT '0'::character varying,
  "show_in_menu" character varying(2) DEFAULT '1'::character varying,
  "show_in_desktop" character varying(2) DEFAULT '1'::character varying,
  "quick_app" character varying(2) DEFAULT '0'::character varying,
  "order_num" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '1'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_custom_program_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_category_id ON sys_custom_program USING btree (category_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_custom_program_code_unique ON sys_custom_program USING btree (program_code, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_del_flag ON sys_custom_program USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_program_code ON sys_custom_program USING btree (program_code);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_status ON sys_custom_program USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_custom_program_tenant_id ON sys_custom_program USING btree (tenant_id);
COMMENT ON TABLE "sys_custom_program" IS '自定义应用配置表';
COMMENT ON COLUMN "sys_custom_program"."program_type" IS '程序类型（app=应用，plugin=插件，widget=小组件）';
COMMENT ON COLUMN "sys_custom_program"."target" IS '打开方式（_self=当前页，_blank=新窗口）';
COMMENT ON COLUMN "sys_custom_program"."is_external" IS '是否外部链接（0=否，1=是）';
COMMENT ON COLUMN "sys_custom_program"."quick_app" IS '是否快捷应用（0=否，1=是）';
COMMENT ON COLUMN "sys_custom_program"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_database_backup_record_id_seq";
-- sys_database_backup_record
CREATE TABLE IF NOT EXISTS "sys_database_backup_record" (
  "id" bigint DEFAULT nextval('sys_database_backup_record_id_seq'::regclass) NOT NULL,
  "backup_name" character varying(255),
  "database_name" character varying(200),
  "backup_type" character varying(20),
  "file_size" bigint,
  "file_path" character varying(500),
  "trigger_type" character varying(20),
  "status" character varying(20),
  "error_message" text,
  "backup_time" timestamp(6) without time zone,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar NOT NULL,
  CONSTRAINT "sys_database_backup_record_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_database_backup_record" IS '???????';
COMMENT ON COLUMN "sys_database_backup_record"."id" IS '??';
COMMENT ON COLUMN "sys_database_backup_record"."backup_name" IS '?????';
COMMENT ON COLUMN "sys_database_backup_record"."database_name" IS '?????';
COMMENT ON COLUMN "sys_database_backup_record"."backup_type" IS '?????FULL';
COMMENT ON COLUMN "sys_database_backup_record"."file_size" IS '????????';
COMMENT ON COLUMN "sys_database_backup_record"."file_path" IS '????';
COMMENT ON COLUMN "sys_database_backup_record"."trigger_type" IS '?????MANUAL/SCHEDULED';
COMMENT ON COLUMN "sys_database_backup_record"."status" IS '???RUNNING/SUCCESS/FAILED';
COMMENT ON COLUMN "sys_database_backup_record"."error_message" IS '????';
COMMENT ON COLUMN "sys_database_backup_record"."backup_time" IS '????';
COMMENT ON COLUMN "sys_database_backup_record"."del_flag" IS '??????';

CREATE SEQUENCE IF NOT EXISTS "sys_database_backup_setting_id_seq";
-- sys_database_backup_setting
CREATE TABLE IF NOT EXISTS "sys_database_backup_setting" (
  "id" bigint DEFAULT nextval('sys_database_backup_setting_id_seq'::regclass) NOT NULL,
  "database_name" character varying(200),
  "enabled" character varying(1) DEFAULT '0'::character varying NOT NULL,
  "cycle" character varying(20) DEFAULT 'daily'::character varying NOT NULL,
  "execute_time" character varying(10) DEFAULT '02:30'::character varying NOT NULL,
  "retention_count" integer DEFAULT 7 NOT NULL,
  "last_run_time" timestamp(6) without time zone,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar NOT NULL,
  CONSTRAINT "sys_database_backup_setting_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_database_backup_setting" IS '?????????';
COMMENT ON COLUMN "sys_database_backup_setting"."id" IS '??';
COMMENT ON COLUMN "sys_database_backup_setting"."database_name" IS '?????';
COMMENT ON COLUMN "sys_database_backup_setting"."enabled" IS '?????1=???0=??';
COMMENT ON COLUMN "sys_database_backup_setting"."cycle" IS '?????daily/weekly/monthly';
COMMENT ON COLUMN "sys_database_backup_setting"."execute_time" IS '??????? HH:mm';
COMMENT ON COLUMN "sys_database_backup_setting"."retention_count" IS '??????';
COMMENT ON COLUMN "sys_database_backup_setting"."last_run_time" IS '??????';
COMMENT ON COLUMN "sys_database_backup_setting"."del_flag" IS '??????';

-- sys_database_connection
CREATE TABLE IF NOT EXISTS "sys_database_connection" (
  "id" bigint NOT NULL,
  "connection_name" character varying(100) NOT NULL,
  "connection_type" character varying(20) NOT NULL,
  "host" character varying(255) NOT NULL,
  "port" integer NOT NULL,
  "database_name" character varying(100) NOT NULL,
  "schema" character varying(100),
  "username" character varying(100) NOT NULL,
  "password" character varying(500) NOT NULL,
  "jdbc_url" character varying(500),
  "max_pool_size" integer DEFAULT 10,
  "connection_timeout" integer DEFAULT 30000,
  "query_timeout" integer DEFAULT 30000,
  "status" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "description" character varying(500),
  "del_flag" smallint DEFAULT 0,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "tenant_id" bigint DEFAULT 1,
  "remark" character varying(500),
  "charset" character varying(20) DEFAULT 'UTF-8'::character varying,
  "socket_timeout" integer,
  "ssl" boolean,
  CONSTRAINT "sys_database_connection_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_connection_type ON sys_database_connection USING btree (connection_type, del_flag);
CREATE INDEX IF NOT EXISTS idx_is_default ON sys_database_connection USING btree (is_default, del_flag);
CREATE INDEX IF NOT EXISTS idx_status ON sys_database_connection USING btree (status, del_flag);
CREATE UNIQUE INDEX IF NOT EXISTS uk_connection_name ON sys_database_connection USING btree (connection_name, tenant_id, del_flag);

CREATE SEQUENCE IF NOT EXISTS "seq_sys_demo_config";
-- sys_demo_config
CREATE TABLE IF NOT EXISTS "sys_demo_config" (
  "id" bigint DEFAULT nextval('seq_sys_demo_config'::regclass) NOT NULL,
  "config_name" character varying(100) DEFAULT ''::character varying,
  "demo_mode" character varying(20) DEFAULT 'off'::character varying,
  "demo_timeout" integer DEFAULT 300,
  "demo_data_scope" character varying(20) DEFAULT 'all'::character varying,
  "allow_data_modify" character varying(2) DEFAULT '0'::character varying,
  "allow_data_delete" character varying(2) DEFAULT '0'::character varying,
  "allow_file_upload" character varying(2) DEFAULT '1'::character varying,
  "allow_api_call" character varying(2) DEFAULT '1'::character varying,
  "demo_user_list" text DEFAULT ''::text,
  "demo_role_list" character varying(500) DEFAULT ''::character varying,
  "demo_dept_list" character varying(500) DEFAULT ''::character varying,
  "demo_notice" text DEFAULT ''::text,
  "demo_banner_enabled" character varying(2) DEFAULT '1'::character varying,
  "demo_banner_text" character varying(200) DEFAULT '演示环境'::character varying,
  "demo_banner_color" character varying(20) DEFAULT '#ff6b6b'::character varying,
  "watermark_enabled" character varying(2) DEFAULT '1'::character varying,
  "watermark_text" character varying(100) DEFAULT '演示数据'::character varying,
  "reset_interval" integer DEFAULT 0,
  "auto_reset_enabled" character varying(2) DEFAULT '0'::character varying,
  "auto_reset_cron" character varying(100) DEFAULT ''::character varying,
  "status" character varying(2) DEFAULT '1'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  CONSTRAINT "sys_demo_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_demo_config_del_flag ON sys_demo_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_demo_config_demo_mode ON sys_demo_config USING btree (demo_mode);
CREATE INDEX IF NOT EXISTS idx_sys_demo_config_status ON sys_demo_config USING btree (status);
COMMENT ON TABLE "sys_demo_config" IS '演示模式配置表';
COMMENT ON COLUMN "sys_demo_config"."demo_mode" IS '演示模式（off=关闭，read=只读，full=完全）';
COMMENT ON COLUMN "sys_demo_config"."demo_timeout" IS '演示超时时间（秒）';
COMMENT ON COLUMN "sys_demo_config"."demo_data_scope" IS '数据范围（all=全部，partial=部分，mock=模拟）';

-- sys_dept
CREATE TABLE IF NOT EXISTS "sys_dept" (
  "dept_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "parent_id" bigint DEFAULT 0,
  "ancestors" character varying(500) DEFAULT ''::character varying,
  "dept_name" character varying(30) DEFAULT ''::character varying,
  "dept_category" character varying(100) DEFAULT NULL::character varying,
  "order_num" integer DEFAULT 0,
  "leader" bigint,
  "phone" character varying(11) DEFAULT NULL::character varying,
  "email" character varying(50) DEFAULT NULL::character varying,
  "status" character(1) DEFAULT '0'::bpchar,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "deputy_leader" character varying(500) DEFAULT NULL::character varying,
  "clerk" character varying(500) DEFAULT NULL::character varying,
  "dept_code" character varying(8),
  "dept_level" integer DEFAULT 1,
  "is_enable" character(1) DEFAULT '0'::bpchar,
  "is_approve" character(1) DEFAULT 'N'::bpchar,
  "address" character varying(255),
  "approvers" character varying(255),
  CONSTRAINT "sys_dept_pkey" PRIMARY KEY ("dept_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_dept_ancestors ON sys_dept USING btree (ancestors);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_dept_dept_code ON sys_dept USING btree (dept_code) WHERE (dept_code IS NOT NULL);
CREATE INDEX IF NOT EXISTS idx_sys_dept_dept_name ON sys_dept USING btree (dept_name);
CREATE INDEX IF NOT EXISTS idx_sys_dept_order_num ON sys_dept USING btree (order_num);
CREATE INDEX IF NOT EXISTS idx_sys_dept_parent_id ON sys_dept USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_ancestors ON sys_dept USING btree (ancestors) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_leader ON sys_dept USING btree (leader) WHERE ((del_flag = '0'::bpchar) AND (leader IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_name ON sys_dept USING btree (dept_name) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_parent_sort ON sys_dept USING btree (parent_id, order_num) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_dept_read_tenant_status ON sys_dept USING btree (tenant_id, status) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_dept_status ON sys_dept USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_dept_tenant_id ON sys_dept USING btree (tenant_id);
COMMENT ON TABLE "sys_dept" IS '部门表';
COMMENT ON COLUMN "sys_dept"."dept_id" IS '部门ID';
COMMENT ON COLUMN "sys_dept"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_dept"."parent_id" IS '父部门ID';
COMMENT ON COLUMN "sys_dept"."ancestors" IS '祖级列表';
COMMENT ON COLUMN "sys_dept"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_dept"."dept_category" IS '部门类别编码';
COMMENT ON COLUMN "sys_dept"."order_num" IS '显示顺序';
COMMENT ON COLUMN "sys_dept"."leader" IS '负责人';
COMMENT ON COLUMN "sys_dept"."phone" IS '联系电话';
COMMENT ON COLUMN "sys_dept"."email" IS '邮箱';
COMMENT ON COLUMN "sys_dept"."status" IS '部门状态（0正常 1停用）';
COMMENT ON COLUMN "sys_dept"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_dept"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dept"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dept"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dept"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dept"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_dept"."deputy_leader" IS '部门副负责人(用户ID JSON数组)';
COMMENT ON COLUMN "sys_dept"."clerk" IS '部门文员(用户ID JSON数组)';
COMMENT ON COLUMN "sys_dept"."dept_code" IS '机构编码(6-8位数字)';
COMMENT ON COLUMN "sys_dept"."dept_level" IS '部门级别(1-10)';
COMMENT ON COLUMN "sys_dept"."is_enable" IS '是否启用(0启用 1停用)';
COMMENT ON COLUMN "sys_dept"."is_approve" IS '是否审批(0否 1是)';
COMMENT ON COLUMN "sys_dept"."address" IS '地址';
COMMENT ON COLUMN "sys_dept"."approvers" IS '审批人员枚举(逗号分隔: LEADER/DEPUTY_LEADER/CLERK)';

CREATE SEQUENCE IF NOT EXISTS "sys_dept_extend_extend_id_seq";
-- sys_dept_extend
CREATE TABLE IF NOT EXISTS "sys_dept_extend" (
  "extend_id" bigint DEFAULT nextval('sys_dept_extend_extend_id_seq'::regclass) NOT NULL,
  "dept_id" bigint NOT NULL,
  "code" character varying(50),
  "parent_code" character varying(50),
  "organization_code" character varying(50),
  "type" character varying(10),
  "grade" character varying(10),
  "is_dang" smallint DEFAULT 0 NOT NULL,
  "address" character varying(255),
  "zip_code" character varying(20),
  "master" character varying(50),
  "fax" character varying(20),
  "receiver" character varying(100),
  "join_review_type" character varying(10),
  "join_review_days" integer,
  "join_review_expiry_date" date,
  "copy_title" character varying(100),
  "has_children" smallint DEFAULT 0 NOT NULL,
  "child_dept_list" character varying(500),
  "wechat_num_code" integer,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_dept_extend_pkey" PRIMARY KEY ("extend_id")
);
CREATE INDEX IF NOT EXISTS idx_dept_extend_dept_id ON sys_dept_extend USING btree (dept_id);
CREATE INDEX IF NOT EXISTS idx_sys_dept_extend_tenant_id ON sys_dept_extend USING btree (tenant_id);
COMMENT ON COLUMN "sys_dept_extend"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_dept_scope_setting_id_seq";
-- sys_dept_scope_setting
CREATE TABLE IF NOT EXISTS "sys_dept_scope_setting" (
  "id" bigint DEFAULT nextval('sys_dept_scope_setting_id_seq'::regclass) NOT NULL,
  "scope_type" character varying(32) NOT NULL,
  "dept_id" bigint NOT NULL,
  "dept_name" character varying(128),
  "permission_level" character varying(32),
  "is_default" character(1) DEFAULT '0'::bpchar,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_dept_scope_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_dept_scope_default ON sys_dept_scope_setting USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_dept_scope_del ON sys_dept_scope_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_dept_scope_type ON sys_dept_scope_setting USING btree (scope_type);
COMMENT ON TABLE "sys_dept_scope_setting" IS '个人设置-部门配置';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_desktop_config";
-- sys_desktop_config
CREATE TABLE IF NOT EXISTS "sys_desktop_config" (
  "config_id" bigint DEFAULT nextval('seq_sys_desktop_config'::regclass) NOT NULL,
  "name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "layout_type" character varying(10) DEFAULT '1'::character varying,
  "layout_config" text DEFAULT ''::text,
  "toolbar_config" text DEFAULT ''::text,
  "aside_theme" character varying(50) DEFAULT ''::character varying,
  "background_color" character varying(20) DEFAULT ''::character varying,
  "background_image" character varying(500) DEFAULT ''::character varying,
  "icon_style" character varying(50) DEFAULT ''::character varying,
  "icon_size" integer DEFAULT 48,
  "icons_per_row" integer DEFAULT 8,
  "show_clock" character varying(2) DEFAULT '1'::character varying,
  "show_weather" character varying(2) DEFAULT '1'::character varying,
  "show_quick_entry" character varying(2) DEFAULT '1'::character varying,
  "show_notification" character varying(2) DEFAULT '1'::character varying,
  "order_num" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_desktop_config_pkey" PRIMARY KEY ("config_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_del_flag ON sys_desktop_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_status ON sys_desktop_config USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_config_tenant_id ON sys_desktop_config USING btree (tenant_id);
COMMENT ON TABLE "sys_desktop_config" IS '桌面配置表';
COMMENT ON COLUMN "sys_desktop_config"."config_id" IS '配置ID';
COMMENT ON COLUMN "sys_desktop_config"."layout_type" IS '布局类型（1=传统布局，2=现代化布局，3=简约布局）';
COMMENT ON COLUMN "sys_desktop_config"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_desktop_menu";
-- sys_desktop_menu
CREATE TABLE IF NOT EXISTS "sys_desktop_menu" (
  "menu_id" bigint DEFAULT nextval('seq_sys_desktop_menu'::regclass) NOT NULL,
  "config_id" bigint DEFAULT 0 NOT NULL,
  "sys_menu_id" bigint,
  "name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "url" character varying(500) DEFAULT ''::character varying,
  "icon" character varying(100) DEFAULT ''::character varying,
  "menu_type" character varying(20) DEFAULT ''::character varying,
  "position" character varying(20) DEFAULT ''::character varying,
  "pos_x" integer,
  "pos_y" integer,
  "width" integer,
  "height" integer,
  "order_num" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_desktop_menu_pkey" PRIMARY KEY ("menu_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_config_id ON sys_desktop_menu USING btree (config_id);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_del_flag ON sys_desktop_menu USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_menu_tenant_id ON sys_desktop_menu USING btree (tenant_id);
COMMENT ON TABLE "sys_desktop_menu" IS '桌面菜单表';
COMMENT ON COLUMN "sys_desktop_menu"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_desktop_toolbar";
-- sys_desktop_toolbar
CREATE TABLE IF NOT EXISTS "sys_desktop_toolbar" (
  "toolbar_id" bigint DEFAULT nextval('seq_sys_desktop_toolbar'::regclass) NOT NULL,
  "config_id" bigint DEFAULT 0 NOT NULL,
  "name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "icon" character varying(100) DEFAULT ''::character varying,
  "url" character varying(500) DEFAULT ''::character varying,
  "tool_type" character varying(20) DEFAULT ''::character varying,
  "new_window" character varying(2) DEFAULT '0'::character varying,
  "order_num" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_desktop_toolbar_pkey" PRIMARY KEY ("toolbar_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_config_id ON sys_desktop_toolbar USING btree (config_id);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_del_flag ON sys_desktop_toolbar USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_desktop_toolbar_tenant_id ON sys_desktop_toolbar USING btree (tenant_id);
COMMENT ON TABLE "sys_desktop_toolbar" IS '桌面工具栏表';
COMMENT ON COLUMN "sys_desktop_toolbar"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_device_license_id_seq";
-- sys_device_license
CREATE TABLE IF NOT EXISTS "sys_device_license" (
  "id" bigint DEFAULT nextval('sys_device_license_id_seq'::regclass) NOT NULL,
  "license_type" character varying(50) NOT NULL,
  "license_name" character varying(100) NOT NULL,
  "device_name" character varying(100),
  "device_id" character varying(200),
  "device_info" character varying(500),
  "mac_address" character varying(100),
  "ip_address" character varying(50),
  "effective_start" timestamp(6) without time zone,
  "effective_end" timestamp(6) without time zone,
  "max_devices" integer DEFAULT 1,
  "current_devices" integer DEFAULT 0,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "restrict_by_role" character(1) DEFAULT '0'::bpchar,
  "restrict_by_user" character(1) DEFAULT '0'::bpchar,
  "restrict_by_dept" character(1) DEFAULT '0'::bpchar,
  "role_ids" character varying(500),
  "user_ids" character varying(500),
  "dept_ids" character varying(500),
  "whitelist" text,
  "blacklist" text,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_device_license_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_device_license_del ON sys_device_license USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_device_license_enabled ON sys_device_license USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_device_license_type ON sys_device_license USING btree (license_type);
COMMENT ON TABLE "sys_device_license" IS '个人设置-设备许可配置表';
COMMENT ON COLUMN "sys_device_license"."license_type" IS '许可类型：pc-PC端，desktop-桌面端，mobile-移动端';
COMMENT ON COLUMN "sys_device_license"."is_enabled" IS '是否启用：0-禁用，1-启用';

-- sys_dict_data
CREATE TABLE IF NOT EXISTS "sys_dict_data" (
  "dict_code" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "dict_sort" integer DEFAULT 0,
  "dict_label" character varying(100) DEFAULT ''::character varying,
  "dict_value" character varying(100) DEFAULT ''::character varying,
  "dict_type" character varying(100) DEFAULT ''::character varying,
  "css_class" character varying(100) DEFAULT NULL::character varying,
  "list_class" character varying(100) DEFAULT NULL::character varying,
  "is_default" character(1) DEFAULT 'N'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_dict_data_pkey" PRIMARY KEY ("dict_code")
);
COMMENT ON TABLE "sys_dict_data" IS '字典数据表';
COMMENT ON COLUMN "sys_dict_data"."dict_code" IS '字典编码';
COMMENT ON COLUMN "sys_dict_data"."dict_sort" IS '字典排序';
COMMENT ON COLUMN "sys_dict_data"."dict_label" IS '字典标签';
COMMENT ON COLUMN "sys_dict_data"."dict_value" IS '字典键值';
COMMENT ON COLUMN "sys_dict_data"."dict_type" IS '字典类型';
COMMENT ON COLUMN "sys_dict_data"."css_class" IS '样式属性（其他样式扩展）';
COMMENT ON COLUMN "sys_dict_data"."list_class" IS '表格回显样式';
COMMENT ON COLUMN "sys_dict_data"."is_default" IS '是否默认（Y是 N否）';
COMMENT ON COLUMN "sys_dict_data"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dict_data"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dict_data"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dict_data"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dict_data"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_dict_data"."remark" IS '备注';

-- sys_dict_type
CREATE TABLE IF NOT EXISTS "sys_dict_type" (
  "dict_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "dict_name" character varying(100) DEFAULT ''::character varying,
  "dict_type" character varying(100) DEFAULT ''::character varying,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_dict_type_pkey" PRIMARY KEY ("dict_id")
);
CREATE UNIQUE INDEX IF NOT EXISTS sys_dict_type_index1 ON sys_dict_type USING btree (tenant_id, dict_type);
COMMENT ON TABLE "sys_dict_type" IS '字典类型表';
COMMENT ON COLUMN "sys_dict_type"."dict_id" IS '字典主键';
COMMENT ON COLUMN "sys_dict_type"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_dict_type"."dict_name" IS '字典名称';
COMMENT ON COLUMN "sys_dict_type"."dict_type" IS '字典类型';
COMMENT ON COLUMN "sys_dict_type"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_dict_type"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_dict_type"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_dict_type"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_dict_type"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_dict_type"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "sys_faapp_config_id_seq";
-- sys_faapp_config
CREATE TABLE IF NOT EXISTS "sys_faapp_config" (
  "id" bigint DEFAULT nextval('sys_faapp_config_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "effect_page" character varying(50) NOT NULL,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "carousel_items" text,
  "carousel_auto_play" integer DEFAULT 1,
  "carousel_interval" integer DEFAULT 3000,
  "carousel_height" integer DEFAULT 200,
  "carousel_indicator" character varying(50) DEFAULT 'dot'::character varying,
  "carousel_arrow" character varying(50) DEFAULT 'hover'::character varying,
  "quick_items" text,
  "quick_columns" integer DEFAULT 4,
  "quick_style" character varying(50) DEFAULT 'icon'::character varying,
  "quick_show_label" integer DEFAULT 1,
  "tabbar_items" text,
  "tabbar_position" character varying(50) DEFAULT 'bottom'::character varying,
  "tabbar_height" integer DEFAULT 50,
  "tabbar_bg_color" character varying(50) DEFAULT '#ffffff'::character varying,
  "tabbar_active_color" character varying(50) DEFAULT '#1989fa'::character varying,
  "tabbar_inactive_color" character varying(50) DEFAULT '#999'::character varying,
  "display_style" character varying(50),
  "sort" integer DEFAULT 0,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "content" text,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_faapp_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_faapp_config_type ON sys_faapp_config USING btree (config_type);
CREATE INDEX IF NOT EXISTS idx_faapp_del ON sys_faapp_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_faapp_effect_page ON sys_faapp_config USING btree (effect_page);
CREATE INDEX IF NOT EXISTS idx_faapp_enabled ON sys_faapp_config USING btree (is_enabled);
COMMENT ON TABLE "sys_faapp_config" IS '个人设置-FaApp配置表';
COMMENT ON COLUMN "sys_faapp_config"."config_type" IS '配置类型：carousel-轮播，quick-快捷方式，tabbar-TabBar';
COMMENT ON COLUMN "sys_faapp_config"."effect_page" IS '生效页面：home-首页，sidebar-边栏，contact-联系人，mine-我的，article-文章详情';
COMMENT ON COLUMN "sys_faapp_config"."is_enabled" IS '是否启用：0-禁用，1-启用';

CREATE SEQUENCE IF NOT EXISTS "sys_icon_id_seq";
-- sys_icon
CREATE TABLE IF NOT EXISTS "sys_icon" (
  "id" bigint DEFAULT nextval('sys_icon_id_seq'::regclass) NOT NULL,
  "name" character varying(100) DEFAULT ''::character varying,
  "type" character varying(50) DEFAULT ''::character varying NOT NULL,
  "color" character varying(50) DEFAULT ''::character varying NOT NULL,
  "icon_length" integer DEFAULT 0,
  "icon_width" integer DEFAULT 0,
  "image" character varying(500) DEFAULT ''::character varying,
  "operation" character varying(50) DEFAULT ''::character varying NOT NULL,
  "user_id" bigint DEFAULT 0,
  "user_name" character varying(100) DEFAULT ''::character varying,
  "collection_count" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "category" character varying(100) DEFAULT ''::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" text DEFAULT ''::text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint DEFAULT 0,
  CONSTRAINT "sys_icon_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_icon_del_flag ON sys_icon USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_icon_operation ON sys_icon USING btree (operation);
CREATE INDEX IF NOT EXISTS idx_icon_status ON sys_icon USING btree (status);
CREATE INDEX IF NOT EXISTS idx_icon_type ON sys_icon USING btree (type);
CREATE INDEX IF NOT EXISTS idx_icon_user_id ON sys_icon USING btree (user_id);
COMMENT ON TABLE "sys_icon" IS '图标管理表';
COMMENT ON COLUMN "sys_icon"."id" IS '图标ID';
COMMENT ON COLUMN "sys_icon"."name" IS '图标名称';
COMMENT ON COLUMN "sys_icon"."type" IS '图标类型';
COMMENT ON COLUMN "sys_icon"."color" IS '图标颜色';
COMMENT ON COLUMN "sys_icon"."icon_length" IS '图标长度';
COMMENT ON COLUMN "sys_icon"."icon_width" IS '图标宽度';
COMMENT ON COLUMN "sys_icon"."image" IS '图标图片URL';
COMMENT ON COLUMN "sys_icon"."operation" IS '操作类型:system系统图标/user用户上传';
COMMENT ON COLUMN "sys_icon"."user_id" IS '上传用户ID';
COMMENT ON COLUMN "sys_icon"."user_name" IS '上传用户名称';
COMMENT ON COLUMN "sys_icon"."collection_count" IS '收藏次数';
COMMENT ON COLUMN "sys_icon"."status" IS '状态:0正常/1禁用';
COMMENT ON COLUMN "sys_icon"."category" IS '图标分类';

CREATE SEQUENCE IF NOT EXISTS "sys_icon_collection_id_seq";
-- sys_icon_collection
CREATE TABLE IF NOT EXISTS "sys_icon_collection" (
  "id" bigint DEFAULT nextval('sys_icon_collection_id_seq'::regclass) NOT NULL,
  "icon_id" bigint DEFAULT 0 NOT NULL,
  "user_id" bigint DEFAULT 0 NOT NULL,
  "user_name" character varying(100) DEFAULT ''::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  CONSTRAINT "sys_icon_collection_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_icon_coll_del_flag ON sys_icon_collection USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_icon_coll_icon_id ON sys_icon_collection USING btree (icon_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_icon_coll_user_icon ON sys_icon_collection USING btree (user_id, icon_id);
CREATE INDEX IF NOT EXISTS idx_icon_coll_user_id ON sys_icon_collection USING btree (user_id);
COMMENT ON TABLE "sys_icon_collection" IS '图标收藏表';
COMMENT ON COLUMN "sys_icon_collection"."icon_id" IS '图标ID';
COMMENT ON COLUMN "sys_icon_collection"."user_id" IS '收藏用户ID';
COMMENT ON COLUMN "sys_icon_collection"."user_name" IS '收藏用户名称';

CREATE SEQUENCE IF NOT EXISTS "sys_im_assistant_id_seq";
-- sys_im_assistant
CREATE TABLE IF NOT EXISTS "sys_im_assistant" (
  "id" bigint DEFAULT nextval('sys_im_assistant_id_seq'::regclass) NOT NULL,
  "name" character varying(128) NOT NULL,
  "description" character varying(500),
  "avatar" character varying(500),
  "im_size" character varying(16),
  "enabled" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_im_assistant_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_assistant_del ON sys_im_assistant USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_assistant_enabled ON sys_im_assistant USING btree (enabled);
COMMENT ON TABLE "sys_im_assistant" IS '个人设置-IM 小助手';

CREATE SEQUENCE IF NOT EXISTS "sys_im_helper_reply_id_seq";
-- sys_im_helper_reply
CREATE TABLE IF NOT EXISTS "sys_im_helper_reply" (
  "id" bigint DEFAULT nextval('sys_im_helper_reply_id_seq'::regclass) NOT NULL,
  "pattern" integer,
  "pattern_type" character varying(32),
  "selected_id" character varying(2000),
  "selected_name" character varying(2000),
  "priority_level" character varying(32),
  "statistics_switch" character(1) DEFAULT '0'::bpchar,
  "word_content" text,
  "menus" text,
  "datas" text,
  "applactions" text,
  "flows" text,
  "articles" text,
  "files" text,
  "is_default" character(1) DEFAULT '0'::bpchar,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_im_helper_reply_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_reply_default ON sys_im_helper_reply USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_im_reply_del ON sys_im_helper_reply USING btree (del_flag);
COMMENT ON TABLE "sys_im_helper_reply" IS '个人设置-IM 聊天回复；is_default=1 表示不匹配回复';

CREATE SEQUENCE IF NOT EXISTS "sys_im_helper_reply_log_id_seq";
-- sys_im_helper_reply_log
CREATE TABLE IF NOT EXISTS "sys_im_helper_reply_log" (
  "id" bigint DEFAULT nextval('sys_im_helper_reply_log_id_seq'::regclass) NOT NULL,
  "im_auto_reply_expand_setting_id" bigint NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "input_content" text,
  "content" text,
  "selected_url" character varying(500),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_im_helper_reply_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_reply_log_del ON sys_im_helper_reply_log USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_reply_log_setting ON sys_im_helper_reply_log USING btree (im_auto_reply_expand_setting_id);
COMMENT ON TABLE "sys_im_helper_reply_log" IS '个人设置-IM 提示词日志';

CREATE SEQUENCE IF NOT EXISTS "sys_im_helper_tip_id_seq";
-- sys_im_helper_tip
CREATE TABLE IF NOT EXISTS "sys_im_helper_tip" (
  "id" bigint DEFAULT nextval('sys_im_helper_tip_id_seq'::regclass) NOT NULL,
  "pattern" integer,
  "pattern_type" character varying(32),
  "priority_level" character varying(32),
  "selected_id" character varying(2000),
  "selected_name" character varying(2000),
  "im_assistant_setting_id" bigint,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_im_helper_tip_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_tip_assistant ON sys_im_helper_tip USING btree (im_assistant_setting_id);
CREATE INDEX IF NOT EXISTS idx_im_tip_del ON sys_im_helper_tip USING btree (del_flag);
COMMENT ON TABLE "sys_im_helper_tip" IS '个人设置-IM 提示词';

CREATE SEQUENCE IF NOT EXISTS "sys_im_helper_welcome_id_seq";
-- sys_im_helper_welcome
CREATE TABLE IF NOT EXISTS "sys_im_helper_welcome" (
  "id" bigint DEFAULT nextval('sys_im_helper_welcome_id_seq'::regclass) NOT NULL,
  "send_max" integer DEFAULT 1,
  "condition_type" integer,
  "condition_day_max" integer,
  "condition_talk_max" integer,
  "judge_type" integer,
  "user_positions" character varying(1000),
  "role_list" character varying(2000),
  "dept_list" character varying(2000),
  "user_list" character varying(2000),
  "word_content" text,
  "menus" text,
  "datas" text,
  "applactions" text,
  "flows" text,
  "articles" text,
  "files" text,
  "meeting" text,
  "functions" text,
  "selected_id" character varying(2000),
  "selected_name" character varying(2000),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_im_helper_welcome_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_welcome_del ON sys_im_helper_welcome USING btree (del_flag);
COMMENT ON TABLE "sys_im_helper_welcome" IS '个人设置-IM 开场白';

CREATE SEQUENCE IF NOT EXISTS "sys_im_settings_id_seq";
-- sys_im_settings
CREATE TABLE IF NOT EXISTS "sys_im_settings" (
  "id" bigint DEFAULT nextval('sys_im_settings_id_seq'::regclass) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "background_type" integer DEFAULT 1,
  "background_image" character varying(500),
  "background_color" character varying(50),
  "left_bubble_color" character varying(50),
  "left_bubble_text" character varying(200),
  "right_bubble_color" character varying(50),
  "right_bubble_text" character varying(200),
  "logo_image" character varying(500),
  "robot_image" character varying(500),
  "reception_list" character varying(50),
  "help_enabled" integer DEFAULT 1,
  "selected_app" character varying(100),
  "origin_marking" character varying(100),
  "is_open_column" integer DEFAULT 0,
  "column_id" character varying(100),
  "column_name" character varying(200),
  "is_history" integer DEFAULT 1,
  "is_no_login" integer DEFAULT 0,
  "virtual_user_id" character varying(100),
  "virtual_photo" character varying(500),
  "send_max" integer DEFAULT 1,
  "resp_max" integer DEFAULT 1,
  "condition_type" integer DEFAULT 0,
  "condition_day" integer,
  "condition_talk" integer,
  "judge_type" integer DEFAULT 0,
  "word_content" text,
  "menus" text,
  "datas" text,
  "applications" text,
  "flows" text,
  "articles" text,
  "files" text,
  "meeting" text,
  "functions" text,
  "match_type" integer DEFAULT 0,
  "match_keyword" character varying(500),
  "reply_type" integer DEFAULT 0,
  "click_count" integer DEFAULT 0,
  "stat_count" integer DEFAULT 0,
  "against_count" integer DEFAULT 0,
  "priority_level" integer DEFAULT 1,
  "reply_content" text,
  "reply_expand" text,
  "prompt_keyword" character varying(500),
  "prompt_content" text,
  "prompt_enabled" integer DEFAULT 1,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "xianshi" character varying(50),
  "authority_management" text,
  CONSTRAINT "sys_im_settings_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_im_settings_del ON sys_im_settings USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_im_settings_enabled ON sys_im_settings USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_im_settings_type ON sys_im_settings USING btree (config_type);
COMMENT ON TABLE "sys_im_settings" IS '个人设置-IM设置配置表';
COMMENT ON COLUMN "sys_im_settings"."config_type" IS '配置类型：assistant-小助手，prologue-开场白，reply-快捷回复，prompt-输入提示';
COMMENT ON COLUMN "sys_im_settings"."is_enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "sys_im_settings"."xianshi" IS '窗体右边显示类型：userInfo-个人信息，app-应用信息';
COMMENT ON COLUMN "sys_im_settings"."authority_management" IS '窗体右边显示权限配置（JSON）';

-- sys_index_setting
CREATE TABLE IF NOT EXISTS "sys_index_setting" (
  "id" bigint NOT NULL,
  "layout_type" character varying(50),
  "type_value" character varying(200),
  "content" text,
  "thematic_type" character varying(50),
  "thematic_column" character varying(50),
  "thematic" character varying(50),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_index_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_index_setting_tenant_id ON sys_index_setting USING btree (tenant_id);
COMMENT ON TABLE "sys_index_setting" IS '首页设置';
COMMENT ON COLUMN "sys_index_setting"."layout_type" IS '首页背景类型（原 type，PG 保留字避让）';
COMMENT ON COLUMN "sys_index_setting"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_interface_config_id_seq";
-- sys_interface_config
CREATE TABLE IF NOT EXISTS "sys_interface_config" (
  "id" bigint DEFAULT nextval('sys_interface_config_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "api_url" character varying(500),
  "api_method" character varying(20) DEFAULT 'GET'::character varying,
  "api_headers" text,
  "api_params" text,
  "api_body" text,
  "api_response_mapping" text,
  "db_connection" character varying(100),
  "sql_content" text,
  "sql_params" text,
  "sql_timeout" integer DEFAULT 30,
  "sql_max_rows" integer DEFAULT 1000,
  "http_url" character varying(500),
  "http_method" character varying(20) DEFAULT 'GET'::character varying,
  "http_headers" text,
  "http_body" text,
  "http_timeout" integer DEFAULT 30,
  "auth_type" character varying(50),
  "auth_username" character varying(100),
  "auth_password" character varying(200),
  "auth_token" character varying(500),
  "auth_api_key" character varying(200),
  "response_type" character varying(20) DEFAULT 'json'::character varying,
  "cache_enabled" integer DEFAULT 0,
  "cache_ttl" integer DEFAULT 300,
  "test_params" text,
  "last_test_time" timestamp(6) without time zone,
  "last_test_result" text,
  "allowed_users" text,
  "usage_count" integer DEFAULT 0,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_interface_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_interface_config_del ON sys_interface_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_interface_config_enabled ON sys_interface_config USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_interface_config_type ON sys_interface_config USING btree (config_type);
COMMENT ON TABLE "sys_interface_config" IS '个人设置-接口/SQL配置表';
COMMENT ON COLUMN "sys_interface_config"."config_type" IS '配置类型：api-API接口，sql-SQL查询，http-HTTP请求';
COMMENT ON COLUMN "sys_interface_config"."is_enabled" IS '是否启用：0-禁用，1-启用';

CREATE SEQUENCE IF NOT EXISTS "sys_ip_whitelist_id_seq";
-- sys_ip_whitelist
CREATE TABLE IF NOT EXISTS "sys_ip_whitelist" (
  "id" bigint DEFAULT nextval('sys_ip_whitelist_id_seq'::regclass) NOT NULL,
  "rule_type" character varying(20) NOT NULL,
  "rule_name" character varying(100) NOT NULL,
  "ip_address" character varying(100),
  "ip_range_start" character varying(50),
  "ip_range_end" character varying(50),
  "cidr_mask" character varying(50),
  "description" character varying(500),
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "effective_start" timestamp(6) without time zone,
  "effective_end" timestamp(6) without time zone,
  "restrict_by_role" character(1) DEFAULT '0'::bpchar,
  "restrict_by_user" character(1) DEFAULT '0'::bpchar,
  "restrict_by_dept" character(1) DEFAULT '0'::bpchar,
  "role_ids" character varying(500),
  "user_ids" character varying(500),
  "dept_ids" character varying(500),
  "priority" integer DEFAULT 0,
  "fail_count" integer DEFAULT 0,
  "fail_duration" integer DEFAULT 0,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_ip_whitelist_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ip_whitelist_del ON sys_ip_whitelist USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_ip_whitelist_enabled ON sys_ip_whitelist USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_ip_whitelist_priority ON sys_ip_whitelist USING btree (priority DESC);
CREATE INDEX IF NOT EXISTS idx_ip_whitelist_type ON sys_ip_whitelist USING btree (rule_type);
COMMENT ON TABLE "sys_ip_whitelist" IS '个人设置-IP白名单/黑名单配置表';
COMMENT ON COLUMN "sys_ip_whitelist"."rule_type" IS '规则类型：whitelist-白名单，blacklist-黑名单';
COMMENT ON COLUMN "sys_ip_whitelist"."is_enabled" IS '是否启用：0-禁用，1-启用';

CREATE SEQUENCE IF NOT EXISTS "sys_log_id_seq";
-- sys_log
CREATE TABLE IF NOT EXISTS "sys_log" (
  "id" bigint DEFAULT nextval('sys_log_id_seq'::regclass) NOT NULL,
  "log_type" smallint DEFAULT 1 NOT NULL,
  "content" character varying(500),
  "method" character varying(200),
  "url" character varying(500),
  "params" text,
  "request_method" character varying(10),
  "user_id" bigint,
  "user_name" character varying(50),
  "ip" character varying(128),
  "location" character varying(255),
  "status" smallint DEFAULT 0,
  "error_msg" text,
  "cost_time" bigint,
  "user_agent" character varying(500),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "sys_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_log_create_time ON sys_log USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_sys_log_ip ON sys_log USING btree (ip);
CREATE INDEX IF NOT EXISTS idx_sys_log_status ON sys_log USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_log_type ON sys_log USING btree (log_type);
CREATE INDEX IF NOT EXISTS idx_sys_log_user ON sys_log USING btree (user_id);
COMMENT ON TABLE "sys_log" IS '系统日志表';
COMMENT ON COLUMN "sys_log"."id" IS '日志ID';
COMMENT ON COLUMN "sys_log"."log_type" IS '日志类型（1访问日志 2操作日志 3异常日志）';
COMMENT ON COLUMN "sys_log"."content" IS '日志内容';
COMMENT ON COLUMN "sys_log"."method" IS '请求方法';
COMMENT ON COLUMN "sys_log"."url" IS '请求路径';
COMMENT ON COLUMN "sys_log"."params" IS '请求参数';
COMMENT ON COLUMN "sys_log"."request_method" IS '请求方式';
COMMENT ON COLUMN "sys_log"."user_id" IS '操作用户ID';
COMMENT ON COLUMN "sys_log"."user_name" IS '操作用户名';
COMMENT ON COLUMN "sys_log"."ip" IS '操作IP地址';
COMMENT ON COLUMN "sys_log"."location" IS '操作地点';
COMMENT ON COLUMN "sys_log"."status" IS '操作状态（0成功 1失败）';
COMMENT ON COLUMN "sys_log"."error_msg" IS '错误消息';
COMMENT ON COLUMN "sys_log"."cost_time" IS '消耗时间(ms)';
COMMENT ON COLUMN "sys_log"."user_agent" IS '用户代理';
COMMENT ON COLUMN "sys_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_log"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_login_page_config_id_seq";
-- sys_login_page_config
CREATE TABLE IF NOT EXISTS "sys_login_page_config" (
  "id" bigint DEFAULT nextval('sys_login_page_config_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "account_login_enabled" integer DEFAULT 1,
  "mobile_login_enabled" integer DEFAULT 1,
  "wx_login_enabled" integer DEFAULT 0,
  "qq_login_enabled" integer DEFAULT 0,
  "login_style" character varying(50) DEFAULT 'default'::character varying,
  "background_picture" character varying(500),
  "background_video" character varying(500),
  "background_color" character varying(50),
  "logo_url" character varying(500),
  "small_logo_url" character varying(500),
  "title1" character varying(200),
  "title2" character varying(200),
  "title3" character varying(200),
  "title1_align" character varying(20) DEFAULT 'center'::character varying,
  "title2_align" character varying(20) DEFAULT 'center'::character varying,
  "color1" character varying(50),
  "color2" character varying(50),
  "color3" character varying(50),
  "company_name" character varying(200),
  "company_logo" character varying(500),
  "company_intro" text,
  "company_link" character varying(500),
  "copyright_text" character varying(500),
  "icp_number" character varying(100),
  "captcha_enabled" integer DEFAULT 1,
  "remember_me_enabled" integer DEFAULT 1,
  "forget_password_enabled" integer DEFAULT 1,
  "register_enabled" integer DEFAULT 0,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_login_page_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_login_config_del ON sys_login_page_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_login_config_enabled ON sys_login_page_config USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_login_config_type ON sys_login_page_config USING btree (config_type);
COMMENT ON TABLE "sys_login_page_config" IS '个人设置-登录页配置表';
COMMENT ON COLUMN "sys_login_page_config"."config_type" IS '配置类型：style-样式，background-背景，info-公司信息';
COMMENT ON COLUMN "sys_login_page_config"."is_enabled" IS '是否启用：0-禁用，1-启用';

-- sys_logininfor
CREATE TABLE IF NOT EXISTS "sys_logininfor" (
  "info_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "user_name" character varying(50) DEFAULT ''::character varying,
  "client_key" character varying(32) DEFAULT ''::character varying,
  "device_type" character varying(32) DEFAULT ''::character varying,
  "ipaddr" character varying(128) DEFAULT ''::character varying,
  "login_location" character varying(255) DEFAULT ''::character varying,
  "browser" character varying(50) DEFAULT ''::character varying,
  "os" character varying(50) DEFAULT ''::character varying,
  "status" character(1) DEFAULT '0'::bpchar,
  "msg" character varying(255) DEFAULT ''::character varying,
  "login_time" timestamp(6) without time zone,
  CONSTRAINT "sys_logininfor_pkey" PRIMARY KEY ("info_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_logininfor_lt ON sys_logininfor USING btree (login_time);
CREATE INDEX IF NOT EXISTS idx_sys_logininfor_s ON sys_logininfor USING btree (status);
COMMENT ON TABLE "sys_logininfor" IS '系统访问记录';
COMMENT ON COLUMN "sys_logininfor"."info_id" IS '访问ID';
COMMENT ON COLUMN "sys_logininfor"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_logininfor"."user_name" IS '用户账号';
COMMENT ON COLUMN "sys_logininfor"."client_key" IS '客户端';
COMMENT ON COLUMN "sys_logininfor"."device_type" IS '设备类型';
COMMENT ON COLUMN "sys_logininfor"."ipaddr" IS '登录IP地址';
COMMENT ON COLUMN "sys_logininfor"."login_location" IS '登录地点';
COMMENT ON COLUMN "sys_logininfor"."browser" IS '浏览器类型';
COMMENT ON COLUMN "sys_logininfor"."os" IS '操作系统';
COMMENT ON COLUMN "sys_logininfor"."status" IS '登录状态（0成功 1失败）';
COMMENT ON COLUMN "sys_logininfor"."msg" IS '提示消息';
COMMENT ON COLUMN "sys_logininfor"."login_time" IS '访问时间';

-- sys_menu
CREATE TABLE IF NOT EXISTS "sys_menu" (
  "menu_id" bigint NOT NULL,
  "menu_name" character varying(50) NOT NULL,
  "parent_id" bigint DEFAULT 0,
  "path" character varying(200) DEFAULT ''::character varying,
  "component" character varying(255) DEFAULT NULL::character varying,
  "query_param" character varying(255) DEFAULT NULL::character varying,
  "is_frame" character(1) DEFAULT '1'::bpchar,
  "is_cache" character(1) DEFAULT '0'::bpchar,
  "menu_type" character(1) DEFAULT ''::bpchar,
  "visible" character(1) DEFAULT '0'::bpchar,
  "status" character(1) DEFAULT '0'::bpchar,
  "perms" character varying(100) DEFAULT NULL::character varying,
  "icon" character varying(100) DEFAULT '#'::character varying,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT ''::character varying,
  "type" bigint,
  "sort" integer,
  "route_name" character varying(100),
  "href" character varying(500),
  "target" character varying(20),
  "top_menu_id" bigint,
  "app_icon" character varying(255),
  "is_folding" character varying(1) DEFAULT '0'::character varying,
  "folding_type" integer DEFAULT 0,
  "menu_address" character varying(255),
  "menu_category" character varying(100),
  "is_show" integer DEFAULT 1,
  "use_user_ids" text,
  "use_office_ids" text,
  "use_role_ids" text,
  "children" text,
  "has_children" boolean DEFAULT false,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "open_way" character varying(20) DEFAULT 'self'::character varying,
  CONSTRAINT "sys_menu_pkey" PRIMARY KEY ("menu_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_menu_del_flag ON sys_menu USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_menu_is_show ON sys_menu USING btree (is_show);
CREATE INDEX IF NOT EXISTS idx_sys_menu_menu_name ON sys_menu USING btree (menu_name);
CREATE INDEX IF NOT EXISTS idx_sys_menu_menu_type ON sys_menu USING btree (menu_type);
CREATE INDEX IF NOT EXISTS idx_sys_menu_parent_id ON sys_menu USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_perms ON sys_menu USING btree (perms);
CREATE INDEX IF NOT EXISTS idx_sys_menu_status ON sys_menu USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type ON sys_menu USING btree (type);
COMMENT ON TABLE "sys_menu" IS '菜单权限表';
COMMENT ON COLUMN "sys_menu"."menu_id" IS '菜单ID';
COMMENT ON COLUMN "sys_menu"."menu_name" IS '菜单名称';
COMMENT ON COLUMN "sys_menu"."parent_id" IS '父菜单ID';
COMMENT ON COLUMN "sys_menu"."path" IS '路由地址';
COMMENT ON COLUMN "sys_menu"."component" IS '组件路径';
COMMENT ON COLUMN "sys_menu"."query_param" IS '路由参数';
COMMENT ON COLUMN "sys_menu"."is_frame" IS '是否为外链（0是 1否）';
COMMENT ON COLUMN "sys_menu"."is_cache" IS '是否缓存（0缓存 1不缓存）';
COMMENT ON COLUMN "sys_menu"."menu_type" IS '菜单类型（M目录 C菜单 F按钮）';
COMMENT ON COLUMN "sys_menu"."visible" IS '显示状态（0显示 1隐藏）';
COMMENT ON COLUMN "sys_menu"."status" IS '菜单状态（0正常 1停用）';
COMMENT ON COLUMN "sys_menu"."perms" IS '权限标识';
COMMENT ON COLUMN "sys_menu"."icon" IS '菜单图标';
COMMENT ON COLUMN "sys_menu"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_menu"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_menu"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_menu"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_menu"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_menu"."remark" IS '备注';
COMMENT ON COLUMN "sys_menu"."type" IS '菜单类型ID（对应sys_menu_type.type_id）';
COMMENT ON COLUMN "sys_menu"."sort" IS '排序字段（兼容旧系统）';
COMMENT ON COLUMN "sys_menu"."route_name" IS '路由名称';
COMMENT ON COLUMN "sys_menu"."href" IS '对应链接';
COMMENT ON COLUMN "sys_menu"."target" IS '打开方式';
COMMENT ON COLUMN "sys_menu"."top_menu_id" IS '顶部菜单ID';
COMMENT ON COLUMN "sys_menu"."app_icon" IS '应用图标';
COMMENT ON COLUMN "sys_menu"."is_folding" IS '是否折叠（0否1是）';
COMMENT ON COLUMN "sys_menu"."folding_type" IS '折叠方式';
COMMENT ON COLUMN "sys_menu"."menu_address" IS '菜单位置';
COMMENT ON COLUMN "sys_menu"."menu_category" IS '菜单分类';
COMMENT ON COLUMN "sys_menu"."is_show" IS '是否显示（1显示0隐藏）';
COMMENT ON COLUMN "sys_menu"."use_user_ids" IS '可见用户ID串';
COMMENT ON COLUMN "sys_menu"."use_office_ids" IS '可见部门ID串';
COMMENT ON COLUMN "sys_menu"."use_role_ids" IS '可见角色ID串';
COMMENT ON COLUMN "sys_menu"."children" IS '子节点缓存（兼容字段）';
COMMENT ON COLUMN "sys_menu"."has_children" IS '是否有子节点';
COMMENT ON COLUMN "sys_menu"."del_flag" IS '删除标志（0正常1删除）';

-- sys_menu_extend
CREATE TABLE IF NOT EXISTS "sys_menu_extend" (
  "menu_id" bigint NOT NULL,
  "verify_type" smallint DEFAULT 0,
  "verify_password" character varying(100),
  "verify_cache_minutes" integer DEFAULT 30,
  "verify_user_ids" character varying(1000),
  "verify_dept_ids" character varying(1000),
  "verify_role_ids" character varying(1000),
  "selected_color" character varying(20),
  "selected_font_size" character varying(10),
  "selected_font_weight" character varying(10),
  "background_color" character varying(20),
  "font_size" character varying(10),
  "icon_type" character varying(20) DEFAULT 'iconify'::character varying,
  "microscale" character varying(10) DEFAULT 'off'::character varying,
  "microscale_url" character varying(500),
  "microscale_method" character varying(10) DEFAULT 'GET'::character varying,
  "microscale_interval" integer DEFAULT 60,
  "badge_format" character varying(20) DEFAULT 'normal'::character varying,
  "badge_position" character varying(20) DEFAULT 'right-top'::character varying,
  "context_menu_id" bigint,
  "more_type" character varying(20),
  "more_url" character varying(500),
  "more_css" character varying(500),
  "ext_data" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_menu_extend_pkey" PRIMARY KEY ("menu_id")
);
CREATE INDEX IF NOT EXISTS idx_menu_extend_context_menu ON sys_menu_extend USING btree (context_menu_id);
CREATE INDEX IF NOT EXISTS idx_menu_extend_microscale ON sys_menu_extend USING btree (microscale);
CREATE INDEX IF NOT EXISTS idx_menu_extend_verify_type ON sys_menu_extend USING btree (verify_type);
CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_context_menu_id ON sys_menu_extend USING btree (context_menu_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_tenant_id ON sys_menu_extend USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_extend_verify_type ON sys_menu_extend USING btree (verify_type);
COMMENT ON TABLE "sys_menu_extend" IS '菜单扩展表（验证、样式、微标、更多菜单等）';
COMMENT ON COLUMN "sys_menu_extend"."menu_id" IS '菜单ID，与sys_menu.menu_id一致';
COMMENT ON COLUMN "sys_menu_extend"."verify_type" IS '验证类型: 0-无验证 1-密码验证 2-手机验证 3-用户验证 4-部门验证 5-角色验证';
COMMENT ON COLUMN "sys_menu_extend"."icon_type" IS '图标类型: iconify-Iconify图标 local-本地上传';
COMMENT ON COLUMN "sys_menu_extend"."microscale" IS '是否显示微标: on-显示 off-不显示';
COMMENT ON COLUMN "sys_menu_extend"."badge_format" IS '徽标格式: dot-圆点 normal-普通数字';
COMMENT ON COLUMN "sys_menu_extend"."badge_position" IS '徽标位置: left-top-左上 right-top-右上 left-bottom-左下 right-bottom-右下';
COMMENT ON COLUMN "sys_menu_extend"."more_type" IS '更多类型: remaining-剩余菜单 assign_url-指定URL assign_menu-指定菜单';
COMMENT ON COLUMN "sys_menu_extend"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_menu_scope_setting_id_seq";
-- sys_menu_scope_setting
CREATE TABLE IF NOT EXISTS "sys_menu_scope_setting" (
  "id" bigint DEFAULT nextval('sys_menu_scope_setting_id_seq'::regclass) NOT NULL,
  "scope_type" character varying(32) NOT NULL,
  "menu_id" bigint NOT NULL,
  "menu_name" character varying(128),
  "is_default" character(1) DEFAULT '0'::bpchar,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_menu_scope_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_menu_scope_default ON sys_menu_scope_setting USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_menu_scope_del ON sys_menu_scope_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_menu_scope_type ON sys_menu_scope_setting USING btree (scope_type);
COMMENT ON TABLE "sys_menu_scope_setting" IS '个人设置-菜单配置';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_menu_type";
-- sys_menu_type
CREATE TABLE IF NOT EXISTS "sys_menu_type" (
  "type_id" bigint DEFAULT nextval('seq_sys_menu_type'::regclass) NOT NULL,
  "name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "sub_name_one" character varying(100) DEFAULT ''::character varying,
  "sub_name_two" character varying(100) DEFAULT ''::character varying,
  "sub_name_tre" character varying(100) DEFAULT ''::character varying,
  "sub_name_one_color" character varying(20) DEFAULT ''::character varying,
  "show_structure" character varying(2) DEFAULT '0'::character varying,
  "type" character varying(50) DEFAULT ''::character varying,
  "layout" character varying(20) DEFAULT ''::character varying,
  "structure" character varying(20) DEFAULT ''::character varying,
  "level" integer DEFAULT 1,
  "effect" character varying(10) DEFAULT ''::character varying,
  "background_url" character varying(500) DEFAULT ''::character varying,
  "background_colour" character varying(20) DEFAULT ''::character varying,
  "multi_select" character varying(2) DEFAULT '0'::character varying,
  "drag_sort" character varying(2) DEFAULT '0'::character varying,
  "more" character varying(10) DEFAULT ''::character varying,
  "more_counts" integer DEFAULT 0,
  "more_css" character varying(200) DEFAULT ''::character varying,
  "rotation" character varying(2) DEFAULT '0'::character varying,
  "rotation_time" integer DEFAULT 3000,
  "rotation_css" character varying(200) DEFAULT ''::character varying,
  "parting_line" character varying(2) DEFAULT '0'::character varying,
  "parting_line_css" character varying(200) DEFAULT ''::character varying,
  "parting_line_colour" character varying(20) DEFAULT ''::character varying,
  "pound" integer DEFAULT 5,
  "parting_line_length" character varying(20) DEFAULT ''::character varying,
  "left_spacing" character varying(20) DEFAULT ''::character varying,
  "right_spacing" character varying(20) DEFAULT ''::character varying,
  "top_spacing" character varying(20) DEFAULT ''::character varying,
  "lower_spacing" character varying(20) DEFAULT ''::character varying,
  "menu_local" character varying(2) DEFAULT '0'::character varying,
  "icon_path" character varying(500) DEFAULT ''::character varying,
  "icon_local" character varying(2) DEFAULT '0'::character varying,
  "push_type" character varying(2) DEFAULT '0'::character varying,
  "point_url" character varying(500) DEFAULT ''::character varying,
  "window_width" character varying(20) DEFAULT ''::character varying,
  "window_height" character varying(20) DEFAULT ''::character varying,
  "color" character varying(20) DEFAULT ''::character varying,
  "font_size" character varying(10) DEFAULT ''::character varying,
  "img_list" text DEFAULT ''::text,
  "display_type" character varying(20) DEFAULT 'hover'::character varying,
  "effect_page" character varying(200) DEFAULT ''::character varying,
  "float_position" character varying(20) DEFAULT 'left-center'::character varying,
  "is_movable" character varying(10) DEFAULT 'no'::character varying,
  "is_collapsed" character varying(10) DEFAULT 'no'::character varying,
  "context_menu_id" character varying(100) DEFAULT ''::character varying,
  "is_default" character varying(2) DEFAULT '0'::character varying,
  "order_num" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_menu_type_pkey" PRIMARY KEY ("type_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_del_flag ON sys_menu_type USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_is_default ON sys_menu_type USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_order_num ON sys_menu_type USING btree (order_num);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_status ON sys_menu_type USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_tenant_id ON sys_menu_type USING btree (tenant_id);
COMMENT ON TABLE "sys_menu_type" IS '菜单类型表';
COMMENT ON COLUMN "sys_menu_type"."more" IS '更多设置：0否 1是 app应用 rest剩余菜单';
COMMENT ON COLUMN "sys_menu_type"."display_type" IS '显示类型（hover=悬浮，rightclick=右键）';
COMMENT ON COLUMN "sys_menu_type"."float_position" IS '悬浮位置';
COMMENT ON COLUMN "sys_menu_type"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_menu_type_config_id_seq";
-- sys_menu_type_config
CREATE TABLE IF NOT EXISTS "sys_menu_type_config" (
  "id" bigint DEFAULT nextval('sys_menu_type_config_id_seq'::regclass) NOT NULL,
  "menu_type_id" bigint NOT NULL,
  "display_type" character varying(20) DEFAULT 'hover'::character varying,
  "effect_page" character varying(500),
  "float_position" character varying(20) DEFAULT 'left-bottom'::character varying,
  "is_movable" character varying(10) DEFAULT 'yes'::character varying,
  "is_collapsed" character varying(10) DEFAULT 'no'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "is_deleted" smallint DEFAULT 0 NOT NULL,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_menu_type_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_menu_type_config_is_deleted ON sys_menu_type_config USING btree (is_deleted);
CREATE INDEX IF NOT EXISTS idx_menu_type_config_menu_type_id ON sys_menu_type_config USING btree (menu_type_id);
CREATE INDEX IF NOT EXISTS idx_menu_type_config_type ON sys_menu_type_config USING btree (menu_type_id);
CREATE INDEX IF NOT EXISTS idx_sys_menu_type_config_tenant_id ON sys_menu_type_config USING btree (tenant_id);
COMMENT ON TABLE "sys_menu_type_config" IS '菜单类型扩展配置表';
COMMENT ON COLUMN "sys_menu_type_config"."menu_type_id" IS '菜单类型ID';
COMMENT ON COLUMN "sys_menu_type_config"."display_type" IS '显示类型: hover-悬浮显示 rightclick-右键显示';
COMMENT ON COLUMN "sys_menu_type_config"."effect_page" IS '生效页面URL(支持正则)';
COMMENT ON COLUMN "sys_menu_type_config"."float_position" IS '悬浮位置: left-center-左中 left-bottom-左下 right-center-右中 right-bottom-右下';
COMMENT ON COLUMN "sys_menu_type_config"."is_movable" IS '是否可移动: yes/no';
COMMENT ON COLUMN "sys_menu_type_config"."is_collapsed" IS '是否默认收起: yes/no';
COMMENT ON COLUMN "sys_menu_type_config"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_mobile_app_config_id_seq";
-- sys_mobile_app_config
CREATE TABLE IF NOT EXISTS "sys_mobile_app_config" (
  "id" bigint DEFAULT nextval('sys_mobile_app_config_id_seq'::regclass) NOT NULL,
  "enable_push" character(1) DEFAULT '1'::bpchar,
  "enable_location" character(1) DEFAULT '0'::bpchar,
  "enable_camera" character(1) DEFAULT '0'::bpchar,
  "enable_microphone" character(1) DEFAULT '0'::bpchar,
  "auto_download" character(1) DEFAULT '0'::bpchar,
  "wifi_only_download" character(1) DEFAULT '1'::bpchar,
  "cache_size" integer DEFAULT 100,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_mobile_app_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_mobile_app_del ON sys_mobile_app_config USING btree (del_flag);
COMMENT ON TABLE "sys_mobile_app_config" IS '个人设置-移动端配置（TabBar 走 sys_mobile_tabbar）';

CREATE SEQUENCE IF NOT EXISTS "sys_mobile_tabbar_id_seq";
-- sys_mobile_tabbar
CREATE TABLE IF NOT EXISTS "sys_mobile_tabbar" (
  "id" bigint DEFAULT nextval('sys_mobile_tabbar_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "custom_button" integer DEFAULT 0,
  "button_height" integer DEFAULT 50,
  "show_address_bar" integer DEFAULT 1,
  "address_bar_editable" integer DEFAULT 0,
  "url_open_method" character varying(20) DEFAULT 'newTab'::character varying,
  "tab_position" character varying(20) DEFAULT 'bottom'::character varying,
  "show_title_bar" integer DEFAULT 1,
  "show_tab_bar" integer DEFAULT 1,
  "merge_title_tab_bar" integer DEFAULT 0,
  "merge_bar_order" character varying(50) DEFAULT 'title,tab'::character varying,
  "vertical_tab_menu" integer DEFAULT 0,
  "new_tab_default_name" character varying(100),
  "title_bar_height" integer DEFAULT 44,
  "tab_bar_height" integer DEFAULT 50,
  "tab_bar_bg_color" character varying(20) DEFAULT '#ffffff'::character varying,
  "tab_bar_buttons" text,
  "custom_buttons" text,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_mobile_tabbar_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_mobile_tabbar_del ON sys_mobile_tabbar USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_mobile_tabbar_enabled ON sys_mobile_tabbar USING btree (is_enabled);
COMMENT ON TABLE "sys_mobile_tabbar" IS '个人设置-移动端TabBar配置表';
COMMENT ON COLUMN "sys_mobile_tabbar"."is_enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "sys_mobile_tabbar"."url_open_method" IS 'URL打开方式：newTab-新标签，currentTab-当前标签';
COMMENT ON COLUMN "sys_mobile_tabbar"."tab_position" IS 'TabBar位置：bottom-底部，top-顶部，left-左侧，right-右侧';

CREATE SEQUENCE IF NOT EXISTS "sys_monitor_alert_id_seq";
-- sys_monitor_alert
CREATE TABLE IF NOT EXISTS "sys_monitor_alert" (
  "id" bigint DEFAULT nextval('sys_monitor_alert_id_seq'::regclass) NOT NULL,
  "alert_type" character varying(50) DEFAULT ''::character varying,
  "alert_name" character varying(200) DEFAULT ''::character varying,
  "severity" character varying(20) DEFAULT 'LOW'::character varying,
  "current_value" character varying(100) DEFAULT ''::character varying,
  "threshold_value" character varying(100) DEFAULT ''::character varying,
  "message" character varying(1000) DEFAULT ''::character varying,
  "details" text DEFAULT ''::text,
  "resolved" character varying(2) DEFAULT '0'::character varying,
  "resolved_by" character varying(64) DEFAULT ''::character varying,
  "resolved_time" timestamp(6) without time zone,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "sys_monitor_alert_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_alert_create_time ON sys_monitor_alert USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_alert_resolved ON sys_monitor_alert USING btree (resolved);
CREATE INDEX IF NOT EXISTS idx_alert_severity ON sys_monitor_alert USING btree (severity);
CREATE INDEX IF NOT EXISTS idx_alert_type ON sys_monitor_alert USING btree (alert_type);
COMMENT ON TABLE "sys_monitor_alert" IS '资源告警记录表';
COMMENT ON COLUMN "sys_monitor_alert"."alert_type" IS '告警类型:THREAD/MEMORY/CONNECTION';
COMMENT ON COLUMN "sys_monitor_alert"."severity" IS '严重级别:LOW/MEDIUM/HIGH/CRITICAL';
COMMENT ON COLUMN "sys_monitor_alert"."resolved" IS '是否解决:0否/1是';

CREATE SEQUENCE IF NOT EXISTS "sys_monitor_cleanup_history_id_seq";
-- sys_monitor_cleanup_history
CREATE TABLE IF NOT EXISTS "sys_monitor_cleanup_history" (
  "id" bigint DEFAULT nextval('sys_monitor_cleanup_history_id_seq'::regclass) NOT NULL,
  "cleanup_type" character varying(20) DEFAULT 'MANUAL'::character varying,
  "before_thread_count" integer DEFAULT 0,
  "after_thread_count" integer DEFAULT 0,
  "cleaned_count" integer DEFAULT 0,
  "before_memory" bigint DEFAULT 0,
  "after_memory" bigint DEFAULT 0,
  "cleaned_memory" bigint DEFAULT 0,
  "trigger_method" character varying(100) DEFAULT ''::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "sys_monitor_cleanup_history_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_cleanup_create_time ON sys_monitor_cleanup_history USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_cleanup_type ON sys_monitor_cleanup_history USING btree (cleanup_type);
COMMENT ON TABLE "sys_monitor_cleanup_history" IS '资源清理历史记录表';
COMMENT ON COLUMN "sys_monitor_cleanup_history"."cleanup_type" IS '清理类型:AUTO自动/MANUAL手动';
COMMENT ON COLUMN "sys_monitor_cleanup_history"."cleaned_memory" IS '清理内存字节数';

CREATE SEQUENCE IF NOT EXISTS "sys_monitor_config_id_seq";
-- sys_monitor_config
CREATE TABLE IF NOT EXISTS "sys_monitor_config" (
  "id" bigint DEFAULT nextval('sys_monitor_config_id_seq'::regclass) NOT NULL,
  "cpu_threshold" character varying(20) DEFAULT '80'::character varying,
  "jvm_threshold" character varying(20) DEFAULT '80'::character varying,
  "ram_threshold" character varying(20) DEFAULT '85'::character varying,
  "thread_threshold" integer DEFAULT 150,
  "email" character varying(200) DEFAULT ''::character varying,
  "enabled" character varying(2) DEFAULT '1'::character varying,
  "auto_cleanup" character varying(2) DEFAULT '1'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  CONSTRAINT "sys_monitor_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_monitor_config_enabled ON sys_monitor_config USING btree (enabled);
COMMENT ON TABLE "sys_monitor_config" IS '系统监控配置表';
COMMENT ON COLUMN "sys_monitor_config"."cpu_threshold" IS 'CPU使用率告警阈值%';
COMMENT ON COLUMN "sys_monitor_config"."jvm_threshold" IS 'JVM使用率告警阈值%';
COMMENT ON COLUMN "sys_monitor_config"."ram_threshold" IS '内存使用率告警阈值%';
COMMENT ON COLUMN "sys_monitor_config"."thread_threshold" IS '线程数告警阈值';
COMMENT ON COLUMN "sys_monitor_config"."email" IS '告警通知邮箱';

-- sys_notice
CREATE TABLE IF NOT EXISTS "sys_notice" (
  "notice_id" bigint NOT NULL,
  "notice_title" character varying(50) NOT NULL,
  "notice_type" character(1) NOT NULL,
  "notice_content" text,
  "status" character(1) DEFAULT '0'::bpchar,
  "remark" character varying(255),
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "sys_notice_pkey" PRIMARY KEY ("notice_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_notice_status ON sys_notice USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_notice_tenant ON sys_notice USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_notice_type ON sys_notice USING btree (notice_type);
COMMENT ON TABLE "sys_notice" IS '通知公告表';
COMMENT ON COLUMN "sys_notice"."notice_id" IS '公告ID';
COMMENT ON COLUMN "sys_notice"."notice_title" IS '公告标题';
COMMENT ON COLUMN "sys_notice"."notice_type" IS '公告类型（1通知 2公告）';
COMMENT ON COLUMN "sys_notice"."notice_content" IS '公告内容';
COMMENT ON COLUMN "sys_notice"."status" IS '公告状态（0正常 1关闭）';
COMMENT ON COLUMN "sys_notice"."remark" IS '备注';
COMMENT ON COLUMN "sys_notice"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_notification_setting_id_seq";
-- sys_notification_setting
CREATE TABLE IF NOT EXISTS "sys_notification_setting" (
  "id" bigint DEFAULT nextval('sys_notification_setting_id_seq'::regclass) NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "effective_user" character varying(2000),
  "effective_dept" character varying(2000),
  "effective_role" character varying(2000),
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "desktop_notify_enabled" integer DEFAULT 1,
  "desktop_notify_sound" integer DEFAULT 1,
  "desktop_notify_badge" integer DEFAULT 1,
  "email_enabled" integer DEFAULT 0,
  "email_address" character varying(200),
  "email_filter_keywords" text,
  "sms_enabled" integer DEFAULT 0,
  "sms_phone" character varying(20),
  "sms_filter_keywords" text,
  "dnd_enabled" integer DEFAULT 0,
  "dnd_start_time" time(6) without time zone,
  "dnd_end_time" time(6) without time zone,
  "dnd_allow_important" integer DEFAULT 0,
  "filter_enabled" integer DEFAULT 0,
  "filter_keywords" text,
  "filter_action" character varying(20) DEFAULT 'block'::character varying,
  "silence_keywords" text,
  "notify_types" text,
  "notify_priority" character varying(20) DEFAULT 'normal'::character varying,
  "content" text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_notification_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_notification_del ON sys_notification_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_notification_enabled ON sys_notification_setting USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_notification_type ON sys_notification_setting USING btree (config_type);
COMMENT ON TABLE "sys_notification_setting" IS '个人设置-通知设置配置表';
COMMENT ON COLUMN "sys_notification_setting"."config_type" IS '配置类型：pc-桌面通知，email-邮件通知，sms-短信通知，dnd-勿扰模式';
COMMENT ON COLUMN "sys_notification_setting"."is_enabled" IS '是否启用：0-禁用，1-启用';

-- sys_oper_log
CREATE TABLE IF NOT EXISTS "sys_oper_log" (
  "oper_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "title" character varying(50) DEFAULT ''::character varying,
  "business_type" integer DEFAULT 0,
  "method" character varying(100) DEFAULT ''::character varying,
  "request_method" character varying(10) DEFAULT ''::character varying,
  "operator_type" integer DEFAULT 0,
  "oper_name" character varying(50) DEFAULT ''::character varying,
  "dept_name" character varying(50) DEFAULT ''::character varying,
  "oper_url" character varying(255) DEFAULT ''::character varying,
  "oper_ip" character varying(128) DEFAULT ''::character varying,
  "oper_location" character varying(255) DEFAULT ''::character varying,
  "oper_param" character varying(4000) DEFAULT ''::character varying,
  "json_result" character varying(4000) DEFAULT ''::character varying,
  "status" integer DEFAULT 0,
  "error_msg" character varying(4000) DEFAULT ''::character varying,
  "oper_time" timestamp(6) without time zone,
  "cost_time" bigint DEFAULT 0,
  CONSTRAINT "sys_oper_log_pkey" PRIMARY KEY ("oper_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_oper_log_bt ON sys_oper_log USING btree (business_type);
CREATE INDEX IF NOT EXISTS idx_sys_oper_log_ot ON sys_oper_log USING btree (oper_time);
CREATE INDEX IF NOT EXISTS idx_sys_oper_log_s ON sys_oper_log USING btree (status);
COMMENT ON TABLE "sys_oper_log" IS '操作日志记录';
COMMENT ON COLUMN "sys_oper_log"."oper_id" IS '日志主键';
COMMENT ON COLUMN "sys_oper_log"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_oper_log"."title" IS '模块标题';
COMMENT ON COLUMN "sys_oper_log"."business_type" IS '业务类型（0其它 1新增 2修改 3删除）';
COMMENT ON COLUMN "sys_oper_log"."method" IS '方法名称';
COMMENT ON COLUMN "sys_oper_log"."request_method" IS '请求方式';
COMMENT ON COLUMN "sys_oper_log"."operator_type" IS '操作类别（0其它 1后台用户 2手机端用户）';
COMMENT ON COLUMN "sys_oper_log"."oper_name" IS '操作人员';
COMMENT ON COLUMN "sys_oper_log"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_oper_log"."oper_url" IS '请求URL';
COMMENT ON COLUMN "sys_oper_log"."oper_ip" IS '主机地址';
COMMENT ON COLUMN "sys_oper_log"."oper_location" IS '操作地点';
COMMENT ON COLUMN "sys_oper_log"."oper_param" IS '请求参数';
COMMENT ON COLUMN "sys_oper_log"."json_result" IS '返回参数';
COMMENT ON COLUMN "sys_oper_log"."status" IS '操作状态（0正常 1异常）';
COMMENT ON COLUMN "sys_oper_log"."error_msg" IS '错误消息';
COMMENT ON COLUMN "sys_oper_log"."oper_time" IS '操作时间';
COMMENT ON COLUMN "sys_oper_log"."cost_time" IS '消耗时间';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_order_setting";
-- sys_order_setting
CREATE TABLE IF NOT EXISTS "sys_order_setting" (
  "id" bigint DEFAULT nextval('seq_sys_order_setting'::regclass) NOT NULL,
  "carousel_upper" character varying(500) DEFAULT ''::character varying,
  "carousel_below" character varying(500) DEFAULT ''::character varying,
  "application_list" text DEFAULT ''::text,
  "application_name" character varying(500) DEFAULT ''::character varying,
  "dynamic_data" text DEFAULT ''::text,
  "order_tips" character varying(500) DEFAULT ''::character varying,
  "service_phone" character varying(20) DEFAULT ''::character varying,
  "show_service" character varying(2) DEFAULT '1'::character varying,
  "remark" text DEFAULT ''::text,
  "tenant_id" bigint DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "version" integer DEFAULT 0,
  CONSTRAINT "sys_order_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_order_tenant ON sys_order_setting USING btree (tenant_id);
COMMENT ON TABLE "sys_order_setting" IS '订单设置表';
COMMENT ON COLUMN "sys_order_setting"."id" IS '主键ID';
COMMENT ON COLUMN "sys_order_setting"."carousel_upper" IS '上轮播图URL';
COMMENT ON COLUMN "sys_order_setting"."carousel_below" IS '下轮播图URL';
COMMENT ON COLUMN "sys_order_setting"."application_list" IS '选择的应用列表（JSON）';
COMMENT ON COLUMN "sys_order_setting"."application_name" IS '选择的应用名称';
COMMENT ON COLUMN "sys_order_setting"."dynamic_data" IS '动态数据配置（JSON）';

CREATE SEQUENCE IF NOT EXISTS "sys_oss_oss_id_seq";
-- sys_oss
CREATE TABLE IF NOT EXISTS "sys_oss" (
  "oss_id" bigint DEFAULT nextval('sys_oss_oss_id_seq'::regclass) NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "file_name" character varying(255) DEFAULT ''::character varying NOT NULL,
  "original_name" character varying(255) DEFAULT ''::character varying NOT NULL,
  "file_suffix" character varying(10) DEFAULT ''::character varying NOT NULL,
  "url" character varying(500) DEFAULT ''::character varying NOT NULL,
  "service" character varying(20) DEFAULT 'local'::character varying,
  "module" character varying(50) DEFAULT 'common'::character varying,
  "year_month" character varying(7) DEFAULT NULL::character varying,
  "file_size" bigint DEFAULT 0,
  "content_type" character varying(100) DEFAULT NULL::character varying,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "ext1" character varying(500) DEFAULT ''::character varying,
  "ext2" character varying(500) DEFAULT ''::character varying,
  "ext3" character varying(500) DEFAULT ''::character varying,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_oss_pkey" PRIMARY KEY ("oss_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_oss_create_by ON sys_oss USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_sys_oss_create_time ON sys_oss USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_sys_oss_del_flag ON sys_oss USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_oss_module ON sys_oss USING btree (module);
CREATE INDEX IF NOT EXISTS idx_sys_oss_service ON sys_oss USING btree (service);
CREATE INDEX IF NOT EXISTS idx_sys_oss_tenant ON sys_oss USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_oss_year_month ON sys_oss USING btree (year_month);
COMMENT ON TABLE "sys_oss" IS '对象存储表';
COMMENT ON COLUMN "sys_oss"."oss_id" IS '对象存储主键';
COMMENT ON COLUMN "sys_oss"."tenant_id" IS '租户编码';
COMMENT ON COLUMN "sys_oss"."file_name" IS '文件名（存储文件名）';
COMMENT ON COLUMN "sys_oss"."original_name" IS '原始文件名';
COMMENT ON COLUMN "sys_oss"."file_suffix" IS '文件后缀名';
COMMENT ON COLUMN "sys_oss"."url" IS '访问URL路径';
COMMENT ON COLUMN "sys_oss"."service" IS '存储服务商: local=本地, minio=MinIO, aliyun=阿里云等';
COMMENT ON COLUMN "sys_oss"."module" IS '所属模块: workflow, filemanager, common 等';
COMMENT ON COLUMN "sys_oss"."year_month" IS '年月: YYYY-MM，如: 2026-07';
COMMENT ON COLUMN "sys_oss"."file_size" IS '文件大小（字节）';
COMMENT ON COLUMN "sys_oss"."content_type" IS '文件MIME类型';
COMMENT ON COLUMN "sys_oss"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_oss"."create_by" IS '上传人';
COMMENT ON COLUMN "sys_oss"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_oss"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_oss"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_oss"."del_flag" IS '删除标志（0=正常，1=删除）';
COMMENT ON COLUMN "sys_oss"."ext1" IS '扩展字段1（存储文件额外信息JSON）';
COMMENT ON COLUMN "sys_oss"."ext2" IS '扩展字段2';
COMMENT ON COLUMN "sys_oss"."ext3" IS '扩展字段3';
COMMENT ON COLUMN "sys_oss"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "sys_oss_access_url_id_seq";
-- sys_oss_access_url
CREATE TABLE IF NOT EXISTS "sys_oss_access_url" (
  "id" bigint DEFAULT nextval('sys_oss_access_url_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "access_type" character varying(16) NOT NULL,
  "access_url" character varying(1000) NOT NULL,
  "expired_time" timestamp(6) without time zone,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_oss_access_url_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_oss_url_del ON sys_oss_access_url USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_oss_url_file ON sys_oss_access_url USING btree (file_id, access_type);
CREATE INDEX IF NOT EXISTS idx_sys_oss_access_url_tenant_id ON sys_oss_access_url USING btree (tenant_id);
COMMENT ON TABLE "sys_oss_access_url" IS 'OSS 文件访问 URL';
COMMENT ON COLUMN "sys_oss_access_url"."tenant_id" IS '租户编号';

-- sys_oss_config
CREATE TABLE IF NOT EXISTS "sys_oss_config" (
  "oss_config_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "access_key" character varying(255) DEFAULT NULL::character varying,
  "secret_key" character varying(255) DEFAULT NULL::character varying,
  "bucket_name" character varying(255) DEFAULT NULL::character varying,
  "prefix" character varying(255) DEFAULT NULL::character varying,
  "endpoint" character varying(255) DEFAULT NULL::character varying,
  "domain" character varying(255) DEFAULT NULL::character varying,
  "is_https" character(1) DEFAULT 'N'::character varying,
  "region" character varying(255) DEFAULT NULL::character varying,
  "access_policy" character(1) DEFAULT '1'::character varying,
  "status" character(1) DEFAULT '0'::character varying,
  "ext1" character varying(255) DEFAULT NULL::character varying,
  "create_dept" bigint DEFAULT 103,
  "create_by" bigint DEFAULT 1,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_oss_config_pkey" PRIMARY KEY ("oss_config_id")
);
COMMENT ON TABLE "sys_oss_config" IS '对象存储配置表';
COMMENT ON COLUMN "sys_oss_config"."oss_config_id" IS '主键';
COMMENT ON COLUMN "sys_oss_config"."tenant_id" IS '租户编码';
COMMENT ON COLUMN "sys_oss_config"."config_key" IS '配置key';
COMMENT ON COLUMN "sys_oss_config"."access_key" IS 'accessKey';
COMMENT ON COLUMN "sys_oss_config"."secret_key" IS '秘钥';
COMMENT ON COLUMN "sys_oss_config"."bucket_name" IS '桶名称';
COMMENT ON COLUMN "sys_oss_config"."prefix" IS '前缀';
COMMENT ON COLUMN "sys_oss_config"."endpoint" IS '访问站点';
COMMENT ON COLUMN "sys_oss_config"."domain" IS '自定义域名';
COMMENT ON COLUMN "sys_oss_config"."is_https" IS '是否https（Y=是,N=否）';
COMMENT ON COLUMN "sys_oss_config"."region" IS '域';
COMMENT ON COLUMN "sys_oss_config"."access_policy" IS '桶权限类型(0=private 1=public 2=custom)';
COMMENT ON COLUMN "sys_oss_config"."status" IS '是否默认（0=是,1=否）';
COMMENT ON COLUMN "sys_oss_config"."ext1" IS '扩展字段';
COMMENT ON COLUMN "sys_oss_config"."remark" IS '备注';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_payment_config";
-- sys_payment_config
CREATE TABLE IF NOT EXISTS "sys_payment_config" (
  "id" bigint DEFAULT nextval('seq_sys_payment_config'::regclass) NOT NULL,
  "config_type" character varying(50) DEFAULT ''::character varying,
  "enabled" character varying(2) DEFAULT '0'::character varying,
  "app_id" character varying(255) DEFAULT ''::character varying,
  "merchant_id" character varying(255) DEFAULT ''::character varying,
  "private_key" text DEFAULT ''::text,
  "alipay_public_key" text DEFAULT ''::text,
  "sign_type" character varying(50) DEFAULT 'RSA2'::character varying,
  "charset" character varying(20) DEFAULT 'UTF-8'::character varying,
  "gateway_url" character varying(500) DEFAULT ''::character varying,
  "notify_url" character varying(500) DEFAULT ''::character varying,
  "refund_notify_url" character varying(500) DEFAULT ''::character varying,
  "api_key" text DEFAULT ''::text,
  "api_key_serial_no" character varying(255) DEFAULT ''::character varying,
  "bank_account" character varying(100) DEFAULT ''::character varying,
  "bank_name" character varying(255) DEFAULT ''::character varying,
  "account_name" character varying(100) DEFAULT ''::character varying,
  "remark" text DEFAULT ''::text,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "version" integer DEFAULT 0,
  CONSTRAINT "sys_payment_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_payment_enabled ON sys_payment_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_payment_tenant ON sys_payment_config USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_payment_type ON sys_payment_config USING btree (config_type);
COMMENT ON TABLE "sys_payment_config" IS '支付配置表';
COMMENT ON COLUMN "sys_payment_config"."id" IS '主键ID';
COMMENT ON COLUMN "sys_payment_config"."config_type" IS '配置类型：alipay-支付宝，wechat-微信，bank-银行转账';
COMMENT ON COLUMN "sys_payment_config"."enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "sys_payment_config"."app_id" IS 'APPID';
COMMENT ON COLUMN "sys_payment_config"."merchant_id" IS '商户号';
COMMENT ON COLUMN "sys_payment_config"."private_key" IS '应用私钥';
COMMENT ON COLUMN "sys_payment_config"."alipay_public_key" IS '支付宝公钥';
COMMENT ON COLUMN "sys_payment_config"."api_key" IS 'API密钥（微信使用）';
COMMENT ON COLUMN "sys_payment_config"."bank_account" IS '银行账号';
COMMENT ON COLUMN "sys_payment_config"."bank_name" IS '银行名称';
COMMENT ON COLUMN "sys_payment_config"."account_name" IS '开户名';

-- sys_personal_information
CREATE TABLE IF NOT EXISTS "sys_personal_information" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "home_type" character varying(50),
  "home_type_value" character varying(200),
  "desktop_tool_style" character varying(100),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_personal_information_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_personal_information_tenant_id ON sys_personal_information USING btree (tenant_id);
COMMENT ON TABLE "sys_personal_information" IS '用户个人门户信息';
COMMENT ON COLUMN "sys_personal_information"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_personnel_id_seq";
-- sys_personnel
CREATE TABLE IF NOT EXISTS "sys_personnel" (
  "id" bigint DEFAULT nextval('sys_personnel_id_seq'::regclass) NOT NULL,
  "personnel_name" character varying(100) DEFAULT ''::character varying,
  "year" character varying(10) DEFAULT ''::character varying,
  "month" character varying(10) DEFAULT ''::character varying,
  "name" character varying(100) DEFAULT ''::character varying,
  "phone" character varying(20) DEFAULT ''::character varying,
  "department" character varying(100) DEFAULT ''::character varying,
  "attendance" numeric(10,2) DEFAULT 0.00,
  "base_pay" numeric(12,2) DEFAULT 0.00,
  "merit_pay" numeric(12,2) DEFAULT 0.00,
  "bonus" numeric(12,2) DEFAULT 0.00,
  "punishment" numeric(12,2) DEFAULT 0.00,
  "attendance_punishment" numeric(12,2) DEFAULT 0.00,
  "meal_tonic" numeric(12,2) DEFAULT 0.00,
  "subsidy" numeric(12,2) DEFAULT 0.00,
  "commission" numeric(12,2) DEFAULT 0.00,
  "expense" numeric(12,2) DEFAULT 0.00,
  "other_deduction" numeric(12,2) DEFAULT 0.00,
  "other" numeric(12,2) DEFAULT 0.00,
  "social_security" numeric(12,2) DEFAULT 0.00,
  "accumulation" numeric(12,2) DEFAULT 0.00,
  "personal_tax" numeric(12,2) DEFAULT 0.00,
  "total" numeric(12,2) DEFAULT 0.00,
  "state" character varying(2) DEFAULT '0'::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_personnel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_personnel_del_flag ON sys_personnel USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_personnel_department ON sys_personnel USING btree (department);
CREATE INDEX IF NOT EXISTS idx_personnel_name ON sys_personnel USING btree (name);
CREATE INDEX IF NOT EXISTS idx_personnel_phone ON sys_personnel USING btree (phone);
CREATE INDEX IF NOT EXISTS idx_personnel_state ON sys_personnel USING btree (state);
CREATE INDEX IF NOT EXISTS idx_personnel_year_month ON sys_personnel USING btree (year, month);
CREATE INDEX IF NOT EXISTS idx_sys_personnel_tenant_id ON sys_personnel USING btree (tenant_id);
COMMENT ON TABLE "sys_personnel" IS '人员工资表';
COMMENT ON COLUMN "sys_personnel"."personnel_name" IS '工资名称';
COMMENT ON COLUMN "sys_personnel"."year" IS '年份';
COMMENT ON COLUMN "sys_personnel"."month" IS '月份';
COMMENT ON COLUMN "sys_personnel"."name" IS '员工姓名';
COMMENT ON COLUMN "sys_personnel"."phone" IS '手机号码';
COMMENT ON COLUMN "sys_personnel"."department" IS '部门';
COMMENT ON COLUMN "sys_personnel"."attendance" IS '实际出勤天数';
COMMENT ON COLUMN "sys_personnel"."base_pay" IS '基本工资';
COMMENT ON COLUMN "sys_personnel"."merit_pay" IS '绩效工资';
COMMENT ON COLUMN "sys_personnel"."bonus" IS '奖金';
COMMENT ON COLUMN "sys_personnel"."punishment" IS '处罚';
COMMENT ON COLUMN "sys_personnel"."attendance_punishment" IS '考勤扣款';
COMMENT ON COLUMN "sys_personnel"."meal_tonic" IS '餐补贴';
COMMENT ON COLUMN "sys_personnel"."subsidy" IS '交通补贴';
COMMENT ON COLUMN "sys_personnel"."commission" IS '提成';
COMMENT ON COLUMN "sys_personnel"."expense" IS '报销';
COMMENT ON COLUMN "sys_personnel"."other_deduction" IS '其他扣款';
COMMENT ON COLUMN "sys_personnel"."other" IS '其他';
COMMENT ON COLUMN "sys_personnel"."social_security" IS '社保';
COMMENT ON COLUMN "sys_personnel"."accumulation" IS '住房公积金';
COMMENT ON COLUMN "sys_personnel"."personal_tax" IS '个人所得税';
COMMENT ON COLUMN "sys_personnel"."total" IS '实发工资';
COMMENT ON COLUMN "sys_personnel"."state" IS '发布状态:0未发布/1已发布';
COMMENT ON COLUMN "sys_personnel"."tenant_id" IS '租户编号';

-- sys_portal_panel
CREATE TABLE IF NOT EXISTS "sys_portal_panel" (
  "id" bigint NOT NULL,
  "panel_code" character varying(64) NOT NULL,
  "panel_name" character varying(128) NOT NULL,
  "panel_type" character varying(32) DEFAULT 'card'::character varying,
  "category" character varying(32) DEFAULT 'system'::character varying,
  "icon" character varying(128),
  "description" character varying(512),
  "config_json" text,
  "data_api" character varying(512),
  "component_path" character varying(256),
  "sort_no" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '1'::character varying,
  "user_configurable" character varying(2) DEFAULT '1'::character varying,
  "default_span" integer DEFAULT 12,
  "default_height" integer DEFAULT 300,
  "tenant_code" character varying(64),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_portal_panel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_portal_panel_category ON sys_portal_panel USING btree (category);
CREATE INDEX IF NOT EXISTS idx_portal_panel_code ON sys_portal_panel USING btree (panel_code);
CREATE INDEX IF NOT EXISTS idx_portal_panel_sort ON sys_portal_panel USING btree (sort_no, del_flag);
CREATE INDEX IF NOT EXISTS idx_portal_panel_status ON sys_portal_panel USING btree (status, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_portal_panel_tenant_id ON sys_portal_panel USING btree (tenant_id);
COMMENT ON TABLE "sys_portal_panel" IS '门户面板配置表';
COMMENT ON COLUMN "sys_portal_panel"."id" IS '主键ID';
COMMENT ON COLUMN "sys_portal_panel"."panel_code" IS '面板编码（唯一标识）';
COMMENT ON COLUMN "sys_portal_panel"."panel_name" IS '面板名称';
COMMENT ON COLUMN "sys_portal_panel"."panel_type" IS '面板类型：card-卡片、chart-图表、list-列表、form-表单、iframe-嵌入页';
COMMENT ON COLUMN "sys_portal_panel"."category" IS '面板分类：system-系统、business-业务、tool-工具、info-信息';
COMMENT ON COLUMN "sys_portal_panel"."icon" IS '面板图标';
COMMENT ON COLUMN "sys_portal_panel"."description" IS '面板描述';
COMMENT ON COLUMN "sys_portal_panel"."config_json" IS '面板配置JSON（默认配置）';
COMMENT ON COLUMN "sys_portal_panel"."data_api" IS '面板数据接口';
COMMENT ON COLUMN "sys_portal_panel"."component_path" IS '面板组件路径（前端组件路径）';
COMMENT ON COLUMN "sys_portal_panel"."sort_no" IS '排序号';
COMMENT ON COLUMN "sys_portal_panel"."status" IS '状态：0-禁用，1-启用';
COMMENT ON COLUMN "sys_portal_panel"."user_configurable" IS '是否支持用户自定义：0-不支持，1-支持';
COMMENT ON COLUMN "sys_portal_panel"."default_span" IS '默认宽度（grid列数）';
COMMENT ON COLUMN "sys_portal_panel"."default_height" IS '默认高度（像素）';
COMMENT ON COLUMN "sys_portal_panel"."tenant_code" IS '租户编码';
COMMENT ON COLUMN "sys_portal_panel"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_portal_panel"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_portal_panel"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_portal_panel"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_portal_panel"."del_flag" IS '删除标志：0-正常，1-删除';
COMMENT ON COLUMN "sys_portal_panel"."tenant_id" IS '租户编号';

-- sys_portal_user_layout
CREATE TABLE IF NOT EXISTS "sys_portal_user_layout" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "layout_name" character varying(128) DEFAULT '默认布局'::character varying,
  "layout_type" character varying(32) DEFAULT 'home'::character varying,
  "layout_config" text,
  "is_default" character varying(2) DEFAULT '0'::character varying,
  "status" character varying(2) DEFAULT '1'::character varying,
  "sort_no" integer DEFAULT 0,
  "remark" character varying(512),
  "tenant_code" character varying(64),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_portal_user_layout_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_portal_user_layout_tenant_id ON sys_portal_user_layout USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_user_layout_default ON sys_portal_user_layout USING btree (user_id, is_default, del_flag);
CREATE INDEX IF NOT EXISTS idx_user_layout_type ON sys_portal_user_layout USING btree (user_id, layout_type, del_flag);
CREATE INDEX IF NOT EXISTS idx_user_layout_user ON sys_portal_user_layout USING btree (user_id, del_flag);
COMMENT ON TABLE "sys_portal_user_layout" IS '用户面板布局配置表';
COMMENT ON COLUMN "sys_portal_user_layout"."id" IS '主键ID';
COMMENT ON COLUMN "sys_portal_user_layout"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_portal_user_layout"."layout_name" IS '布局名称';
COMMENT ON COLUMN "sys_portal_user_layout"."layout_type" IS '布局类型：home-首页、dashboard-仪表盘';
COMMENT ON COLUMN "sys_portal_user_layout"."layout_config" IS '布局配置JSON（包含面板列表、位置、尺寸等配置）';
COMMENT ON COLUMN "sys_portal_user_layout"."is_default" IS '是否默认布局：0-否，1-是';
COMMENT ON COLUMN "sys_portal_user_layout"."status" IS '状态';
COMMENT ON COLUMN "sys_portal_user_layout"."sort_no" IS '排序号';
COMMENT ON COLUMN "sys_portal_user_layout"."remark" IS '备注';
COMMENT ON COLUMN "sys_portal_user_layout"."tenant_code" IS '租户编码';
COMMENT ON COLUMN "sys_portal_user_layout"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_portal_user_layout"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_portal_user_layout"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_portal_user_layout"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_portal_user_layout"."del_flag" IS '删除标志：0-正常，1-删除';
COMMENT ON COLUMN "sys_portal_user_layout"."tenant_id" IS '租户编号';

-- sys_post
CREATE TABLE IF NOT EXISTS "sys_post" (
  "post_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "dept_id" bigint,
  "post_code" character varying(64) NOT NULL,
  "post_category" character varying(100) DEFAULT NULL::character varying,
  "post_name" character varying(50) NOT NULL,
  "post_sort" integer NOT NULL,
  "status" character(1) NOT NULL,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_post_pkey" PRIMARY KEY ("post_id")
);
COMMENT ON TABLE "sys_post" IS '岗位信息表';
COMMENT ON COLUMN "sys_post"."post_id" IS '岗位ID';
COMMENT ON COLUMN "sys_post"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_post"."dept_id" IS '部门id';
COMMENT ON COLUMN "sys_post"."post_code" IS '岗位编码';
COMMENT ON COLUMN "sys_post"."post_category" IS '岗位类别编码';
COMMENT ON COLUMN "sys_post"."post_name" IS '岗位名称';
COMMENT ON COLUMN "sys_post"."post_sort" IS '显示顺序';
COMMENT ON COLUMN "sys_post"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "sys_post"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_post"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_post"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_post"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_post"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_post"."remark" IS '备注';

-- sys_role
CREATE TABLE IF NOT EXISTS "sys_role" (
  "role_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "role_name" character varying(30) NOT NULL,
  "role_key" character varying(100) NOT NULL,
  "role_sort" integer NOT NULL,
  "data_scope" character(1) DEFAULT '1'::bpchar,
  "menu_check_strictly" boolean DEFAULT true,
  "dept_check_strictly" boolean DEFAULT true,
  "status" character(1) NOT NULL,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  CONSTRAINT "sys_role_pkey" PRIMARY KEY ("role_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_role_read_rolekey ON sys_role USING btree (role_key) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_role_read_tenant_sort ON sys_role USING btree (tenant_id, role_sort) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_role_read_tenant_status ON sys_role USING btree (tenant_id, status) WHERE (del_flag = '0'::bpchar);
CREATE UNIQUE INDEX IF NOT EXISTS idx_sys_role_role_key ON sys_role USING btree (role_key);
CREATE INDEX IF NOT EXISTS idx_sys_role_role_name ON sys_role USING btree (role_name);
CREATE INDEX IF NOT EXISTS idx_sys_role_status ON sys_role USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sys_role_tenant_id ON sys_role USING btree (tenant_id);
COMMENT ON TABLE "sys_role" IS '角色信息表';
COMMENT ON COLUMN "sys_role"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_role"."role_name" IS '角色名称';
COMMENT ON COLUMN "sys_role"."role_key" IS '角色权限字符串';
COMMENT ON COLUMN "sys_role"."role_sort" IS '显示顺序';
COMMENT ON COLUMN "sys_role"."data_scope" IS '数据范围（1：全部数据权限 2：自定数据权限 3：本部门数据权限 4：本部门及以下数据权限 5：仅本人数据权限 6：部门及以下或本人数据权限）';
COMMENT ON COLUMN "sys_role"."menu_check_strictly" IS '菜单树选择项是否关联显示';
COMMENT ON COLUMN "sys_role"."dept_check_strictly" IS '部门树选择项是否关联显示';
COMMENT ON COLUMN "sys_role"."status" IS '角色状态（0正常 1停用）';
COMMENT ON COLUMN "sys_role"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_role"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_role"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_role"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_role"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_role"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_role"."remark" IS '备注';

-- sys_role_dept
CREATE TABLE IF NOT EXISTS "sys_role_dept" (
  "role_id" bigint NOT NULL,
  "dept_id" bigint NOT NULL,
  CONSTRAINT "sys_role_dept_pkey" PRIMARY KEY ("role_id", "dept_id")
);
COMMENT ON TABLE "sys_role_dept" IS '角色和部门关联表';
COMMENT ON COLUMN "sys_role_dept"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role_dept"."dept_id" IS '部门ID';

CREATE SEQUENCE IF NOT EXISTS "sys_role_extend_extend_id_seq";
-- sys_role_extend
CREATE TABLE IF NOT EXISTS "sys_role_extend" (
  "extend_id" bigint DEFAULT nextval('sys_role_extend_extend_id_seq'::regclass) NOT NULL,
  "role_id" bigint NOT NULL,
  "role_type" character varying(50),
  "office_id" bigint,
  "office_name" character varying(100),
  "sys_data" smallint DEFAULT 0 NOT NULL,
  "old_name" character varying(100),
  "old_enname" character varying(100),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_role_extend_pkey" PRIMARY KEY ("extend_id")
);
CREATE INDEX IF NOT EXISTS idx_role_extend_role_id ON sys_role_extend USING btree (role_id);
CREATE INDEX IF NOT EXISTS idx_sys_role_extend_tenant_id ON sys_role_extend USING btree (tenant_id);
COMMENT ON COLUMN "sys_role_extend"."tenant_id" IS '租户编号';

-- sys_role_menu
CREATE TABLE IF NOT EXISTS "sys_role_menu" (
  "role_id" bigint NOT NULL,
  "menu_id" bigint NOT NULL,
  CONSTRAINT "sys_role_menu_pkey" PRIMARY KEY ("role_id", "menu_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_role_menu_menu_id ON sys_role_menu USING btree (menu_id);
CREATE INDEX IF NOT EXISTS idx_sys_role_menu_role_id ON sys_role_menu USING btree (role_id);
COMMENT ON TABLE "sys_role_menu" IS '角色和菜单关联表';
COMMENT ON COLUMN "sys_role_menu"."role_id" IS '角色ID';
COMMENT ON COLUMN "sys_role_menu"."menu_id" IS '菜单ID';

CREATE SEQUENCE IF NOT EXISTS "sys_role_scope_setting_id_seq";
-- sys_role_scope_setting
CREATE TABLE IF NOT EXISTS "sys_role_scope_setting" (
  "id" bigint DEFAULT nextval('sys_role_scope_setting_id_seq'::regclass) NOT NULL,
  "scope_type" character varying(32) NOT NULL,
  "role_id" bigint NOT NULL,
  "role_name" character varying(64),
  "permission_level" character varying(32),
  "scope_dept_ids" text,
  "scope_user_ids" text,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_role_scope_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_role_scope_del ON sys_role_scope_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_role_scope_enabled ON sys_role_scope_setting USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_role_scope_type ON sys_role_scope_setting USING btree (scope_type);
COMMENT ON TABLE "sys_role_scope_setting" IS '个人设置-角色配置';

-- sys_service_page_config
CREATE TABLE IF NOT EXISTS "sys_service_page_config" (
  "id" character varying(64) NOT NULL,
  "page_key" character varying(64) NOT NULL,
  "page_name" character varying(100) NOT NULL,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar NOT NULL,
  "remark" character varying(500),
  "config_json" text,
  "create_dept" bigint,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "sys_service_page_config_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_service_page_config" IS '??????';
COMMENT ON COLUMN "sys_service_page_config"."page_key" IS '??????';
COMMENT ON COLUMN "sys_service_page_config"."page_name" IS '????';
COMMENT ON COLUMN "sys_service_page_config"."del_flag" IS '????';
COMMENT ON COLUMN "sys_service_page_config"."remark" IS '??';
COMMENT ON COLUMN "sys_service_page_config"."config_json" IS '?????? JSON??????';

-- sys_social
CREATE TABLE IF NOT EXISTS "sys_social" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "auth_id" character varying(255) NOT NULL,
  "source" character varying(255) NOT NULL,
  "open_id" character varying(255) DEFAULT NULL::character varying,
  "user_name" character varying(30) NOT NULL,
  "nick_name" character varying(30) DEFAULT ''::character varying,
  "email" character varying(255) DEFAULT ''::character varying,
  "avatar" character varying(500) DEFAULT ''::character varying,
  "access_token" character varying(2000) NOT NULL,
  "expire_in" bigint,
  "refresh_token" character varying(2000) DEFAULT NULL::character varying,
  "access_code" character varying(255) DEFAULT NULL::character varying,
  "union_id" character varying(255) DEFAULT NULL::character varying,
  "scope" character varying(255) DEFAULT NULL::character varying,
  "token_type" character varying(255) DEFAULT NULL::character varying,
  "id_token" character varying(2000) DEFAULT NULL::character varying,
  "mac_algorithm" character varying(255) DEFAULT NULL::character varying,
  "mac_key" character varying(255) DEFAULT NULL::character varying,
  "code" character varying(255) DEFAULT NULL::character varying,
  "oauth_token" character varying(255) DEFAULT NULL::character varying,
  "oauth_token_secret" character varying(255) DEFAULT NULL::character varying,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_social_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_social" IS '社会化关系表';
COMMENT ON COLUMN "sys_social"."id" IS '主键';
COMMENT ON COLUMN "sys_social"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_social"."tenant_id" IS '租户id';
COMMENT ON COLUMN "sys_social"."auth_id" IS '平台+平台唯一id';
COMMENT ON COLUMN "sys_social"."source" IS '用户来源';
COMMENT ON COLUMN "sys_social"."open_id" IS '平台编号唯一id';
COMMENT ON COLUMN "sys_social"."user_name" IS '登录账号';
COMMENT ON COLUMN "sys_social"."nick_name" IS '用户昵称';
COMMENT ON COLUMN "sys_social"."email" IS '用户邮箱';
COMMENT ON COLUMN "sys_social"."avatar" IS '头像地址';
COMMENT ON COLUMN "sys_social"."access_token" IS '用户的授权令牌';
COMMENT ON COLUMN "sys_social"."expire_in" IS '用户的授权令牌的有效期，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."refresh_token" IS '刷新令牌，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."access_code" IS '平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."union_id" IS '用户的 unionid';
COMMENT ON COLUMN "sys_social"."scope" IS '授予的权限，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."token_type" IS '个别平台的授权信息，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."id_token" IS 'id token，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."mac_algorithm" IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."mac_key" IS '小米平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."code" IS '用户的授权code，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."oauth_token" IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."oauth_token_secret" IS 'Twitter平台用户的附带属性，部分平台可能没有';
COMMENT ON COLUMN "sys_social"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_social"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_social"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_social"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_social"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_social"."del_flag" IS '删除标志（0代表存在 1代表删除）';

-- sys_sql_execute_log
CREATE TABLE IF NOT EXISTS "sys_sql_execute_log" (
  "id" bigint NOT NULL,
  "connection_id" bigint NOT NULL,
  "connection_name" character varying(100),
  "sql_content" text NOT NULL,
  "sql_type" character varying(20) NOT NULL,
  "execute_type" character varying(20) NOT NULL,
  "execute_time" bigint NOT NULL,
  "affected_rows" integer,
  "result_rows" integer,
  "result_status" smallint NOT NULL,
  "error_message" text,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100),
  "ip_address" character varying(255),
  "user_agent" character varying(500),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  CONSTRAINT "sys_sql_execute_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sql_log_connection_id ON sys_sql_execute_log USING btree (connection_id);
CREATE INDEX IF NOT EXISTS idx_sql_log_create_time ON sys_sql_execute_log USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_sql_log_result_status ON sys_sql_execute_log USING btree (result_status);
CREATE INDEX IF NOT EXISTS idx_sql_log_type ON sys_sql_execute_log USING btree (sql_type);
CREATE INDEX IF NOT EXISTS idx_sql_log_user_id ON sys_sql_execute_log USING btree (user_id);
COMMENT ON COLUMN "sys_sql_execute_log"."ip_address" IS '客户端来源 IP。取 X-Forwarded-For 第一段（多级代理下后面几段是代理本身）；255 是为容纳长代理链，非刻意冗余';

-- sys_tenant
CREATE TABLE IF NOT EXISTS "sys_tenant" (
  "id" bigint NOT NULL,
  "tenant_id" character varying(20) NOT NULL,
  "contact_user_name" character varying(20) DEFAULT NULL::character varying,
  "contact_phone" character varying(20) DEFAULT NULL::character varying,
  "company_name" character varying(30) DEFAULT NULL::character varying,
  "license_number" character varying(30) DEFAULT NULL::character varying,
  "address" character varying(200) DEFAULT NULL::character varying,
  "intro" character varying(200) DEFAULT NULL::character varying,
  "domain" character varying(200) DEFAULT NULL::character varying,
  "remark" character varying(200) DEFAULT NULL::character varying,
  "package_id" bigint,
  "expire_time" timestamp(6) without time zone,
  "account_count" integer DEFAULT '-1'::integer,
  "status" character(1) DEFAULT '0'::bpchar,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  CONSTRAINT "sys_tenant_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "sys_tenant" IS '租户表';
COMMENT ON COLUMN "sys_tenant"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_tenant"."contact_phone" IS '联系电话';
COMMENT ON COLUMN "sys_tenant"."company_name" IS '联系人';
COMMENT ON COLUMN "sys_tenant"."license_number" IS '统一社会信用代码';
COMMENT ON COLUMN "sys_tenant"."address" IS '地址';
COMMENT ON COLUMN "sys_tenant"."intro" IS '企业简介';
COMMENT ON COLUMN "sys_tenant"."domain" IS '域名';
COMMENT ON COLUMN "sys_tenant"."remark" IS '备注';
COMMENT ON COLUMN "sys_tenant"."package_id" IS '租户套餐编号';
COMMENT ON COLUMN "sys_tenant"."expire_time" IS '过期时间';
COMMENT ON COLUMN "sys_tenant"."account_count" IS '用户数量（-1不限制）';
COMMENT ON COLUMN "sys_tenant"."status" IS '租户状态（0正常 1停用）';
COMMENT ON COLUMN "sys_tenant"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_tenant"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_tenant"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_tenant"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_tenant"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_tenant"."update_time" IS '更新时间';

-- sys_tenant_package
CREATE TABLE IF NOT EXISTS "sys_tenant_package" (
  "package_id" bigint NOT NULL,
  "package_name" character varying(20) DEFAULT ''::character varying,
  "menu_ids" character varying(3000) DEFAULT ''::character varying,
  "remark" character varying(200) DEFAULT ''::character varying,
  "menu_check_strictly" boolean DEFAULT true,
  "status" character(1) DEFAULT '0'::bpchar,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  CONSTRAINT "sys_tenant_package_pkey" PRIMARY KEY ("package_id")
);
COMMENT ON TABLE "sys_tenant_package" IS '租户套餐表';
COMMENT ON COLUMN "sys_tenant_package"."package_id" IS '租户套餐id';
COMMENT ON COLUMN "sys_tenant_package"."package_name" IS '套餐名称';
COMMENT ON COLUMN "sys_tenant_package"."menu_ids" IS '关联菜单id';
COMMENT ON COLUMN "sys_tenant_package"."remark" IS '备注';
COMMENT ON COLUMN "sys_tenant_package"."status" IS '状态（0正常 1停用）';
COMMENT ON COLUMN "sys_tenant_package"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_tenant_package"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_tenant_package"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_tenant_package"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_tenant_package"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_tenant_package"."update_time" IS '更新时间';

CREATE SEQUENCE IF NOT EXISTS "sys_theme_option_id_seq";
-- sys_theme_option
CREATE TABLE IF NOT EXISTS "sys_theme_option" (
  "id" bigint DEFAULT nextval('sys_theme_option_id_seq'::regclass) NOT NULL,
  "user_id" bigint DEFAULT 0 NOT NULL,
  "nav_theme" character varying(32) DEFAULT 'light'::character varying NOT NULL,
  "color_weak" character varying(25) DEFAULT '0'::character varying NOT NULL,
  "primary_color" character varying(25) DEFAULT '#409EFF'::character varying NOT NULL,
  "logo_bg_color" character varying(25) DEFAULT ''::character varying,
  "logo_text_color" character varying(25) DEFAULT ''::character varying,
  "header_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_text_color" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_hover_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_hover_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_hover_text_color" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_selected_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_selected_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_one_selected_text_color" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_text_color" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_hover_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_hover_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_hover_text_color" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_selected_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_selected_bg_color2" character varying(25) DEFAULT ''::character varying,
  "header_menu_other_selected_text_color" character varying(25) DEFAULT ''::character varying,
  "header_right_bg_color" character varying(25) DEFAULT ''::character varying,
  "header_right_text_color" character varying(25) DEFAULT ''::character varying,
  "header_right_hover_bg_color" character varying(25) DEFAULT ''::character varying,
  "header_right_hover_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_hover_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_hover_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_hover_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_selected_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_selected_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_one_selected_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_hover_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_hover_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_hover_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_selected_bg_color1" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_selected_bg_color2" character varying(25) DEFAULT ''::character varying,
  "sider_menu_other_selected_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_user_avatar_bg_color" character varying(25) DEFAULT ''::character varying,
  "sider_user_avatar_text_color" character varying(25) DEFAULT ''::character varying,
  "sider_user_avatar_text_size" character varying(10) DEFAULT ''::character varying,
  "sider_user_avatar_head_portrait_size" character varying(10) DEFAULT ''::character varying,
  "sider_user_avatar_head_portrait_border" character varying(50) DEFAULT ''::character varying,
  "header_vice_bg_color1" character varying(25) DEFAULT ''::character varying,
  "header_vice_bg_color2" character varying(25) DEFAULT ''::character varying,
  "nav_layout" character varying(50) DEFAULT 'default'::character varying,
  "status" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_theme_option_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_theme_option_tenant_id ON sys_theme_option USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_theme_del_flag ON sys_theme_option USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_theme_nav_theme ON sys_theme_option USING btree (nav_theme);
CREATE INDEX IF NOT EXISTS idx_theme_user_id ON sys_theme_option USING btree (user_id);
COMMENT ON TABLE "sys_theme_option" IS '主题配置表';
COMMENT ON COLUMN "sys_theme_option"."nav_theme" IS '导航主题:light明亮/dark暗色';
COMMENT ON COLUMN "sys_theme_option"."color_weak" IS '色盲模式:0关闭/1开启';
COMMENT ON COLUMN "sys_theme_option"."primary_color" IS '主题色';
COMMENT ON COLUMN "sys_theme_option"."nav_layout" IS '导航布局';
COMMENT ON COLUMN "sys_theme_option"."tenant_id" IS '租户编号';

-- sys_user
CREATE TABLE IF NOT EXISTS "sys_user" (
  "user_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "dept_id" bigint,
  "user_name" character varying(30) NOT NULL,
  "nick_name" character varying(30) NOT NULL,
  "user_type" character varying(10) DEFAULT 'sys_user'::character varying,
  "email" character varying(50) DEFAULT ''::character varying,
  "phonenumber" character varying(11) DEFAULT ''::character varying,
  "sex" character(1) DEFAULT '0'::bpchar,
  "avatar" bigint,
  "password" character varying(100) DEFAULT ''::character varying,
  "status" character(1) DEFAULT '0'::bpchar,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "login_ip" character varying(128) DEFAULT ''::character varying,
  "login_date" timestamp(6) without time zone,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "remark" character varying(500) DEFAULT NULL::character varying,
  "personnel_id" character varying(64),
  "personnel_name" character varying(100),
  "department_id" bigint,
  "department_name" character varying(100),
  "post_name" character varying(100),
  "locale" character varying(20) DEFAULT 'zh-CN'::character varying,
  "theme_settings" text,
  "post_id" bigint,
  "employee_no" character varying(50),
  "user_level" integer,
  "education" character varying(50),
  "address" character varying(500),
  "id_card" character varying(18),
  "user_signature" character varying(1000),
  "wechat" character varying(100),
  "entry_date" date,
  "formal_date" date,
  "id_card_front" bigint,
  "id_card_back" bigint,
  "ext_user_type" character varying(50),
  "main_post_dept_id" bigint,
  "other_post_dept_ids" character varying(500),
  CONSTRAINT "sys_user_pkey" PRIMARY KEY ("user_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_create_time ON sys_user USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_sys_user_dept_status ON sys_user USING btree (dept_id, status);
CREATE INDEX IF NOT EXISTS idx_sys_user_employee_no ON sys_user USING btree (employee_no);
CREATE INDEX IF NOT EXISTS idx_sys_user_entry_date ON sys_user USING btree (entry_date);
CREATE INDEX IF NOT EXISTS idx_sys_user_ext_user_type ON sys_user USING btree (ext_user_type);
CREATE INDEX IF NOT EXISTS idx_sys_user_main_post_dept_id ON sys_user USING btree (main_post_dept_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_read_dept ON sys_user USING btree (dept_id) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_user_read_email ON sys_user USING btree (email) WHERE ((del_flag = '0'::bpchar) AND (email IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_sys_user_read_phonenumber ON sys_user USING btree (phonenumber) WHERE ((del_flag = '0'::bpchar) AND (phonenumber IS NOT NULL));
CREATE INDEX IF NOT EXISTS idx_sys_user_read_status_createtime ON sys_user USING btree (status, create_time DESC) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_user_read_tenant_status ON sys_user USING btree (tenant_id, status) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_user_read_username ON sys_user USING btree (user_name) WHERE (del_flag = '0'::bpchar);
CREATE INDEX IF NOT EXISTS idx_sys_user_user_level ON sys_user USING btree (user_level);
COMMENT ON TABLE "sys_user" IS '用户信息表';
COMMENT ON COLUMN "sys_user"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_user"."dept_id" IS '部门ID';
COMMENT ON COLUMN "sys_user"."user_name" IS '用户账号';
COMMENT ON COLUMN "sys_user"."nick_name" IS '用户昵称';
COMMENT ON COLUMN "sys_user"."user_type" IS '用户类型（sys_user系统用户）';
COMMENT ON COLUMN "sys_user"."email" IS '用户邮箱';
COMMENT ON COLUMN "sys_user"."phonenumber" IS '手机号码';
COMMENT ON COLUMN "sys_user"."sex" IS '用户性别（0男 1女 2未知）';
COMMENT ON COLUMN "sys_user"."avatar" IS '用户头像(OSS对象ID)';
COMMENT ON COLUMN "sys_user"."password" IS '密码';
COMMENT ON COLUMN "sys_user"."status" IS '账号状态（0正常 1停用）';
COMMENT ON COLUMN "sys_user"."del_flag" IS '删除标志（0代表存在 1代表删除）';
COMMENT ON COLUMN "sys_user"."login_ip" IS '最后登陆IP';
COMMENT ON COLUMN "sys_user"."login_date" IS '最后登陆时间';
COMMENT ON COLUMN "sys_user"."create_dept" IS '创建部门';
COMMENT ON COLUMN "sys_user"."create_by" IS '创建者';
COMMENT ON COLUMN "sys_user"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_user"."update_by" IS '更新者';
COMMENT ON COLUMN "sys_user"."update_time" IS '更新时间';
COMMENT ON COLUMN "sys_user"."remark" IS '备注';
COMMENT ON COLUMN "sys_user"."personnel_id" IS '关联员工档案ID';
COMMENT ON COLUMN "sys_user"."personnel_name" IS '员工姓名';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_user_contact";
-- sys_user_contact
CREATE TABLE IF NOT EXISTS "sys_user_contact" (
  "id" bigint DEFAULT nextval('seq_sys_user_contact'::regclass) NOT NULL,
  "user_id" bigint DEFAULT 0 NOT NULL,
  "relation" character varying(50) DEFAULT ''::character varying,
  "contact_name" character varying(100) DEFAULT ''::character varying,
  "phone" character varying(20) DEFAULT ''::character varying,
  "email" character varying(100) DEFAULT ''::character varying,
  "work_unit" character varying(200) DEFAULT ''::character varying,
  "job_position" character varying(100) DEFAULT ''::character varying,
  "is_emergency" character varying(2) DEFAULT '0'::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_user_contact_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_del_flag ON sys_user_contact USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_tenant_id ON sys_user_contact USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_contact_user_id ON sys_user_contact USING btree (user_id);
COMMENT ON TABLE "sys_user_contact" IS '用户联系人信息表';
COMMENT ON COLUMN "sys_user_contact"."is_emergency" IS '是否紧急联系人（0=否，1=是）';
COMMENT ON COLUMN "sys_user_contact"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_user_degree";
-- sys_user_degree
CREATE TABLE IF NOT EXISTS "sys_user_degree" (
  "id" bigint DEFAULT nextval('seq_sys_user_degree'::regclass) NOT NULL,
  "user_id" bigint DEFAULT 0 NOT NULL,
  "school_name" character varying(200) DEFAULT ''::character varying,
  "education" character varying(50) DEFAULT ''::character varying,
  "major" character varying(100) DEFAULT ''::character varying,
  "degree_type" character varying(50) DEFAULT ''::character varying,
  "entrance_date" timestamp(6) without time zone,
  "graduation_date" timestamp(6) without time zone,
  "is_highest" character varying(2) DEFAULT '0'::character varying,
  "certificate_no" character varying(100) DEFAULT ''::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_user_degree_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_degree_del_flag ON sys_user_degree USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_user_degree_tenant_id ON sys_user_degree USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_degree_user_id ON sys_user_degree USING btree (user_id);
COMMENT ON TABLE "sys_user_degree" IS '用户学历信息表';
COMMENT ON COLUMN "sys_user_degree"."is_highest" IS '是否最高学历（0=否，1=是）';
COMMENT ON COLUMN "sys_user_degree"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_user_extend_extend_id_seq";
-- sys_user_extend
CREATE TABLE IF NOT EXISTS "sys_user_extend" (
  "extend_id" bigint DEFAULT nextval('sys_user_extend_extend_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "no" character varying(50),
  "phone" character varying(20),
  "office_num" character varying(50),
  "vice_office" character varying(100),
  "vice_office_name" character varying(100),
  "office_ids" character varying(500),
  "entry_date" timestamp(6) without time zone,
  "entry_year" character varying(10),
  "birthday" timestamp(6) without time zone,
  "native_place" character varying(100),
  "post" character varying(50),
  "post_name" character varying(100),
  "position_level" character varying(20),
  "post_level" character varying(20),
  "on_the_job" character varying(10),
  "user_role" character varying(100),
  "auth_number" character varying(50),
  "auth_name" character varying(50),
  "login_protect" character varying(10),
  "address" character varying(255),
  "current_address" character varying(255),
  "home_address" character varying(255),
  "card_id" character varying(18),
  "degree" character varying(20),
  "profession" character varying(100),
  "marital_status" character varying(10),
  "political" character varying(20),
  "common_language" character varying(500),
  "is_party_member" smallint DEFAULT 0 NOT NULL,
  "join_date" date,
  "join_address" character varying(255),
  "join_type" character varying(20),
  "worker_date" date,
  "worker_info" character varying(255),
  "update_log" text,
  "frontcard_image" character varying(255),
  "backcard_image" character varying(255),
  "electronic_photo" character varying(255),
  "qr_code" character varying(255),
  "wxqrcode" character varying(255),
  "oauth_id" character varying(100),
  "oauth_secret" character varying(100),
  "autograph_photo" character varying(255),
  "sort_num" integer DEFAULT 0 NOT NULL,
  "demo_flag" smallint DEFAULT 0 NOT NULL,
  "login_user" character varying(50),
  "login_user_time" timestamp(6) without time zone,
  "grade" integer DEFAULT 0 NOT NULL,
  "file_num" integer DEFAULT 0 NOT NULL,
  "im_dept_name" character varying(100),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_user_extend_pkey" PRIMARY KEY ("extend_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_extend_tenant_id ON sys_user_extend USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_user_extend_user_id ON sys_user_extend USING btree (user_id);
COMMENT ON COLUMN "sys_user_extend"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_user_extension";
-- sys_user_extension
CREATE TABLE IF NOT EXISTS "sys_user_extension" (
  "id" bigint DEFAULT nextval('seq_sys_user_extension'::regclass) NOT NULL,
  "user_id" bigint DEFAULT 0 NOT NULL,
  "birth_date" timestamp(6) without time zone,
  "gender" character varying(2) DEFAULT ''::character varying,
  "nation" character varying(50) DEFAULT ''::character varying,
  "native_place" character varying(200) DEFAULT ''::character varying,
  "birth_place" character varying(200) DEFAULT ''::character varying,
  "id_card" character varying(18) DEFAULT ''::character varying,
  "id_card_address" character varying(500) DEFAULT ''::character varying,
  "political" character varying(50) DEFAULT ''::character varying,
  "marital_status" character varying(20) DEFAULT ''::character varying,
  "blood_type" character varying(10) DEFAULT ''::character varying,
  "height" integer,
  "weight" integer,
  "health_status" character varying(50) DEFAULT ''::character varying,
  "hobby" character varying(500) DEFAULT ''::character varying,
  "specialty" character varying(500) DEFAULT ''::character varying,
  "language" character varying(200) DEFAULT ''::character varying,
  "emergency_contact" character varying(100) DEFAULT ''::character varying,
  "emergency_phone" character varying(20) DEFAULT ''::character varying,
  "live_address" character varying(500) DEFAULT ''::character varying,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "english_name" character varying(64),
  "nationality" character varying(64),
  "id_type" character varying(32),
  "id_expiry" character varying(64),
  "hukou_type" character varying(32),
  "hukou_address" character varying(255),
  "first_work_date" date,
  "social_security_no" character varying(64),
  "housing_fund_no" character varying(64),
  "qq" character varying(32),
  "family_address" character varying(255),
  "bank_card" character varying(64),
  "job_level_id" bigint,
  "hire_date" date,
  "primary_post_id" bigint,
  CONSTRAINT "sys_user_extension_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_del_flag ON sys_user_extension USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_id_card ON sys_user_extension USING btree (id_card);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_tenant_id ON sys_user_extension USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_extension_user_id ON sys_user_extension USING btree (user_id);
COMMENT ON TABLE "sys_user_extension" IS '用户扩展信息表';
COMMENT ON COLUMN "sys_user_extension"."political" IS '政治面貌';
COMMENT ON COLUMN "sys_user_extension"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_user_extension"."english_name" IS '英文名';
COMMENT ON COLUMN "sys_user_extension"."nationality" IS '国籍';
COMMENT ON COLUMN "sys_user_extension"."id_type" IS '证件类型';
COMMENT ON COLUMN "sys_user_extension"."id_expiry" IS '证件有效期（文本，兼容「长期」等描述）';
COMMENT ON COLUMN "sys_user_extension"."hukou_type" IS '户口性质';
COMMENT ON COLUMN "sys_user_extension"."hukou_address" IS '户口所在地';
COMMENT ON COLUMN "sys_user_extension"."first_work_date" IS '首次参加工作日期';
COMMENT ON COLUMN "sys_user_extension"."social_security_no" IS '个人社保账号';
COMMENT ON COLUMN "sys_user_extension"."housing_fund_no" IS '个人公积金账号';
COMMENT ON COLUMN "sys_user_extension"."qq" IS 'QQ';
COMMENT ON COLUMN "sys_user_extension"."family_address" IS '家庭住址';
COMMENT ON COLUMN "sys_user_extension"."bank_card" IS '银行卡号（人事入职建档/档案维护；展示侧按权限掩码）';
COMMENT ON COLUMN "sys_user_extension"."job_level_id" IS '职级 hr_job_level.id（入职定级/转正调级/异动调级生效写入）';
COMMENT ON COLUMN "sys_user_extension"."hire_date" IS '入职日期（入职生效写入；投影 entryDate 优先取本列，回退 sys_user.entry_date）';
COMMENT ON COLUMN "sys_user_extension"."primary_post_id" IS '主岗位 sys_post.post_id（入职/异动生效写入；投影主岗 COALESCE 本列优先，回退 min(sys_user_post.post_id) 兼容存量）';

-- sys_user_online
CREATE TABLE IF NOT EXISTS "sys_user_online" (
  "session_id" character varying(100) NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(50),
  "dept_name" character varying(100),
  "ip" character varying(128),
  "location" character varying(255),
  "browser" character varying(100),
  "os" character varying(100),
  "status" character varying(20) DEFAULT 'online'::character varying,
  "login_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "last_access_time" timestamp(6) without time zone,
  "expire_time" bigint,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  CONSTRAINT "sys_user_online_pkey" PRIMARY KEY ("session_id")
);
CREATE INDEX IF NOT EXISTS idx_online_login_time ON sys_user_online USING btree (login_time);
CREATE INDEX IF NOT EXISTS idx_online_status ON sys_user_online USING btree (status);
CREATE INDEX IF NOT EXISTS idx_online_user_id ON sys_user_online USING btree (user_id);
COMMENT ON TABLE "sys_user_online" IS '在线用户表';
COMMENT ON COLUMN "sys_user_online"."session_id" IS '会话ID';
COMMENT ON COLUMN "sys_user_online"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user_online"."user_name" IS '用户名';
COMMENT ON COLUMN "sys_user_online"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_user_online"."ip" IS 'IP地址';
COMMENT ON COLUMN "sys_user_online"."location" IS '登录地点';
COMMENT ON COLUMN "sys_user_online"."browser" IS '浏览器类型';
COMMENT ON COLUMN "sys_user_online"."os" IS '操作系统';
COMMENT ON COLUMN "sys_user_online"."status" IS '登录状态（online offline）';
COMMENT ON COLUMN "sys_user_online"."login_time" IS '登录时间';
COMMENT ON COLUMN "sys_user_online"."last_access_time" IS '最后访问时间';
COMMENT ON COLUMN "sys_user_online"."expire_time" IS '过期时间（秒）';
COMMENT ON COLUMN "sys_user_online"."tenant_id" IS '租户编号';

-- sys_user_post
CREATE TABLE IF NOT EXISTS "sys_user_post" (
  "user_id" bigint NOT NULL,
  "post_id" bigint NOT NULL,
  CONSTRAINT "sys_user_post_pkey" PRIMARY KEY ("user_id", "post_id")
);
COMMENT ON TABLE "sys_user_post" IS '用户与岗位关联表';
COMMENT ON COLUMN "sys_user_post"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user_post"."post_id" IS '岗位ID';

CREATE SEQUENCE IF NOT EXISTS "sys_user_relation_id_seq";
-- sys_user_relation
CREATE TABLE IF NOT EXISTS "sys_user_relation" (
  "id" bigint DEFAULT nextval('sys_user_relation_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "parent_user_id" bigint NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "sys_user_relation_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_user_relation_parent ON sys_user_relation USING btree (parent_user_id);
CREATE INDEX IF NOT EXISTS idx_user_relation_user ON sys_user_relation USING btree (user_id);
COMMENT ON TABLE "sys_user_relation" IS '用户上下级关系表';

-- sys_user_role
CREATE TABLE IF NOT EXISTS "sys_user_role" (
  "user_id" bigint NOT NULL,
  "role_id" bigint NOT NULL,
  CONSTRAINT "sys_user_role_pkey" PRIMARY KEY ("user_id", "role_id")
);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_read_role ON sys_user_role USING btree (role_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_read_user_role ON sys_user_role USING btree (user_id, role_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_role_id ON sys_user_role USING btree (role_id);
CREATE INDEX IF NOT EXISTS idx_sys_user_role_user_id ON sys_user_role USING btree (user_id);
COMMENT ON TABLE "sys_user_role" IS '用户和角色关联表';
COMMENT ON COLUMN "sys_user_role"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_user_role"."role_id" IS '角色ID';

CREATE SEQUENCE IF NOT EXISTS "sys_user_scope_setting_id_seq";
-- sys_user_scope_setting
CREATE TABLE IF NOT EXISTS "sys_user_scope_setting" (
  "id" bigint DEFAULT nextval('sys_user_scope_setting_id_seq'::regclass) NOT NULL,
  "scope_type" character varying(32) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "dept_id" bigint,
  "role_id" bigint,
  "is_enabled" character(1) DEFAULT '1'::bpchar,
  "sort" integer DEFAULT 0,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  CONSTRAINT "sys_user_scope_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_user_scope_del ON sys_user_scope_setting USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_user_scope_enabled ON sys_user_scope_setting USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_user_scope_type ON sys_user_scope_setting USING btree (scope_type);
COMMENT ON TABLE "sys_user_scope_setting" IS '个人设置-用户配置（默认用户/用户权限）';

CREATE SEQUENCE IF NOT EXISTS "sys_websocket_config_seq";
-- sys_websocket_config
CREATE TABLE IF NOT EXISTS "sys_websocket_config" (
  "id" bigint DEFAULT nextval('sys_websocket_config_seq'::regclass) NOT NULL,
  "config_key" character varying(100) NOT NULL,
  "config_value" bigint DEFAULT 0 NOT NULL,
  "config_desc" character varying(500),
  "default_value" bigint DEFAULT 0 NOT NULL,
  "min_value" bigint DEFAULT 0 NOT NULL,
  "max_value" bigint DEFAULT 999999 NOT NULL,
  "create_dept" bigint DEFAULT 0,
  "create_by" bigint DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint DEFAULT 0,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "sys_websocket_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sys_websocket_config_tenant_id ON sys_websocket_config USING btree (tenant_id);
COMMENT ON TABLE "sys_websocket_config" IS 'WebSocket限流配置表';
COMMENT ON COLUMN "sys_websocket_config"."config_key" IS '配置键';
COMMENT ON COLUMN "sys_websocket_config"."config_value" IS '配置值';
COMMENT ON COLUMN "sys_websocket_config"."config_desc" IS '配置描述';
COMMENT ON COLUMN "sys_websocket_config"."default_value" IS '默认值';
COMMENT ON COLUMN "sys_websocket_config"."min_value" IS '最小值';
COMMENT ON COLUMN "sys_websocket_config"."max_value" IS '最大值';
COMMENT ON COLUMN "sys_websocket_config"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "sys_websocket_connection_log_id_seq";
-- sys_websocket_connection_log
CREATE TABLE IF NOT EXISTS "sys_websocket_connection_log" (
  "id" bigint DEFAULT nextval('sys_websocket_connection_log_id_seq'::regclass) NOT NULL,
  "session_id" character varying(64) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(100),
  "dept_name" character varying(100),
  "ip_address" character varying(128),
  "location" character varying(255),
  "browser" character varying(100),
  "os" character varying(100),
  "device_type" character varying(50),
  "client_key" character varying(100),
  "connection_type" character varying(20),
  "connect_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "disconnect_time" timestamp(6) without time zone,
  "duration_seconds" bigint,
  "disconnect_reason" character varying(100),
  "status" character varying(20) DEFAULT 'ONLINE'::character varying,
  "tenant_id" character varying(20),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "sys_websocket_connection_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_ws_log_connect_time ON sys_websocket_connection_log USING btree (connect_time);
CREATE INDEX IF NOT EXISTS idx_ws_log_ip_address ON sys_websocket_connection_log USING btree (ip_address);
CREATE INDEX IF NOT EXISTS idx_ws_log_session_id ON sys_websocket_connection_log USING btree (session_id);
CREATE INDEX IF NOT EXISTS idx_ws_log_status ON sys_websocket_connection_log USING btree (status);
CREATE INDEX IF NOT EXISTS idx_ws_log_user_id ON sys_websocket_connection_log USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_ws_log_user_name ON sys_websocket_connection_log USING btree (user_name);
COMMENT ON TABLE "sys_websocket_connection_log" IS 'WebSocket连接日志表';
COMMENT ON COLUMN "sys_websocket_connection_log"."id" IS '主键ID';
COMMENT ON COLUMN "sys_websocket_connection_log"."session_id" IS '会话ID';
COMMENT ON COLUMN "sys_websocket_connection_log"."user_id" IS '用户ID';
COMMENT ON COLUMN "sys_websocket_connection_log"."user_name" IS '用户账号';
COMMENT ON COLUMN "sys_websocket_connection_log"."dept_name" IS '部门名称';
COMMENT ON COLUMN "sys_websocket_connection_log"."ip_address" IS 'IP地址';
COMMENT ON COLUMN "sys_websocket_connection_log"."location" IS '登录地点';
COMMENT ON COLUMN "sys_websocket_connection_log"."browser" IS '浏览器类型';
COMMENT ON COLUMN "sys_websocket_connection_log"."os" IS '操作系统';
COMMENT ON COLUMN "sys_websocket_connection_log"."device_type" IS '设备类型';
COMMENT ON COLUMN "sys_websocket_connection_log"."client_key" IS '客户端标识';
COMMENT ON COLUMN "sys_websocket_connection_log"."connection_type" IS '连接类型: IM_CHAT, NOTIFICATION, PROXY';
COMMENT ON COLUMN "sys_websocket_connection_log"."connect_time" IS '连接时间';
COMMENT ON COLUMN "sys_websocket_connection_log"."disconnect_time" IS '断开时间';
COMMENT ON COLUMN "sys_websocket_connection_log"."duration_seconds" IS '连接时长(秒)';
COMMENT ON COLUMN "sys_websocket_connection_log"."disconnect_reason" IS '断开原因';
COMMENT ON COLUMN "sys_websocket_connection_log"."status" IS '状态: ONLINE, OFFLINE, EXPIRED';
COMMENT ON COLUMN "sys_websocket_connection_log"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "sys_websocket_connection_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "sys_websocket_connection_log"."update_time" IS '更新时间';

CREATE SEQUENCE IF NOT EXISTS "seq_sys_weibo_config";
-- sys_weibo_config
CREATE TABLE IF NOT EXISTS "sys_weibo_config" (
  "id" bigint DEFAULT nextval('seq_sys_weibo_config'::regclass) NOT NULL,
  "config_type" character varying(50) DEFAULT ''::character varying,
  "weibo_user_id" character varying(100) DEFAULT ''::character varying,
  "weibo_user_name" character varying(100) DEFAULT ''::character varying,
  "weibo_avatar" character varying(500) DEFAULT ''::character varying,
  "permission_type" character varying(20) DEFAULT 'public'::character varying,
  "enabled" character varying(2) DEFAULT '1'::character varying,
  "remark" text DEFAULT ''::text,
  "sort" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '1'::character varying,
  "tenant_id" bigint DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "version" integer DEFAULT 0,
  CONSTRAINT "sys_weibo_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_weibo_status ON sys_weibo_config USING btree (status);
CREATE INDEX IF NOT EXISTS idx_weibo_tenant ON sys_weibo_config USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_weibo_type ON sys_weibo_config USING btree (config_type);
COMMENT ON TABLE "sys_weibo_config" IS '微博配置表';
COMMENT ON COLUMN "sys_weibo_config"."id" IS '主键ID';
COMMENT ON COLUMN "sys_weibo_config"."config_type" IS '配置类型：follow-默认关注，fans-默认粉丝';
COMMENT ON COLUMN "sys_weibo_config"."weibo_user_id" IS '微博用户ID';
COMMENT ON COLUMN "sys_weibo_config"."weibo_user_name" IS '微博用户名';
COMMENT ON COLUMN "sys_weibo_config"."weibo_avatar" IS '微博头像';
COMMENT ON COLUMN "sys_weibo_config"."permission_type" IS '权限类型：public-公开，private-私密';

-- system_access_monitoring_config
CREATE TABLE IF NOT EXISTS "system_access_monitoring_config" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "effective_user" character varying(100),
  "effective_department" character varying(100),
  "effective_role" character varying(100),
  "enabled" smallint DEFAULT 1,
  "monitoring_keywords" character varying(1000),
  "content_filtering" smallint DEFAULT 0,
  "content_monitoring" smallint DEFAULT 0,
  "smart_interception" smallint DEFAULT 0,
  "content_analysis" smallint DEFAULT 0,
  "create_user" character varying(64) DEFAULT ''::character varying,
  "update_user" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  "del_flag" smallint DEFAULT 0,
  "is_default" smallint,
  CONSTRAINT "system_access_monitoring_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_accessmonitoring_del_flag ON system_access_monitoring_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_accessmonitoring_effective_dept ON system_access_monitoring_config USING btree (effective_department);
CREATE INDEX IF NOT EXISTS idx_accessmonitoring_effective_role ON system_access_monitoring_config USING btree (effective_role);
CREATE INDEX IF NOT EXISTS idx_accessmonitoring_effective_user ON system_access_monitoring_config USING btree (effective_user);
CREATE INDEX IF NOT EXISTS idx_accessmonitoring_enabled ON system_access_monitoring_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_access_monitoring_config_tenant_id ON system_access_monitoring_config USING btree (tenant_id);
COMMENT ON TABLE "system_access_monitoring_config" IS '访问监控配置表';
COMMENT ON COLUMN "system_access_monitoring_config"."id" IS '主键ID';
COMMENT ON COLUMN "system_access_monitoring_config"."name" IS '配置名称';
COMMENT ON COLUMN "system_access_monitoring_config"."effective_user" IS '生效用户ID';
COMMENT ON COLUMN "system_access_monitoring_config"."effective_department" IS '生效部门ID';
COMMENT ON COLUMN "system_access_monitoring_config"."effective_role" IS '生效角色ID';
COMMENT ON COLUMN "system_access_monitoring_config"."enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "system_access_monitoring_config"."monitoring_keywords" IS '监控关键词，多个用逗号分隔';
COMMENT ON COLUMN "system_access_monitoring_config"."content_filtering" IS '内容过滤：0-关闭，1-开启';
COMMENT ON COLUMN "system_access_monitoring_config"."content_monitoring" IS '内容监控：0-关闭，1-开启';
COMMENT ON COLUMN "system_access_monitoring_config"."smart_interception" IS '智能拦截：0-关闭，1-开启';
COMMENT ON COLUMN "system_access_monitoring_config"."content_analysis" IS '内容分析：0-关闭，1-开启';
COMMENT ON COLUMN "system_access_monitoring_config"."create_user" IS '创建者';
COMMENT ON COLUMN "system_access_monitoring_config"."update_user" IS '更新者';
COMMENT ON COLUMN "system_access_monitoring_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "system_access_monitoring_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "system_access_monitoring_config"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "system_access_monitoring_config"."del_flag" IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN "system_access_monitoring_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';

CREATE SEQUENCE IF NOT EXISTS "system_basic_config_id_seq";
-- system_basic_config
CREATE TABLE IF NOT EXISTS "system_basic_config" (
  "id" bigint DEFAULT nextval('system_basic_config_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "enabled" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "show_address_bar" smallint DEFAULT 1,
  "address_bar_editable" smallint DEFAULT 1,
  "url_open_method" character varying(20) DEFAULT 'newTab'::character varying,
  "tab_position" character varying(20) DEFAULT 'title-top'::character varying,
  "show_title_bar" smallint DEFAULT 1,
  "show_tab_bar" smallint DEFAULT 1,
  "merge_title_tab_bar" smallint DEFAULT 0,
  "merge_bar_order" character varying(20) DEFAULT 'title-left'::character varying,
  "vertical_tab_menu" smallint DEFAULT 0,
  "new_tab_default_name" character varying(50) DEFAULT '新标签页'::character varying,
  "title_bar_height" integer DEFAULT 45,
  "tab_bar_height" integer DEFAULT 40,
  "button_height" integer DEFAULT 32,
  "user_avatar_height" integer DEFAULT 32,
  "tab_tab_height" integer DEFAULT 32,
  "window_control_button_size" integer DEFAULT 32,
  "window_control_icon_size" integer DEFAULT 16,
  "title_bar_bg_color" character varying(20) DEFAULT '#f5f5f5'::character varying,
  "tab_bar_bg_color" character varying(20) DEFAULT '#ffffff'::character varying,
  "tab_default_bg" character varying(20) DEFAULT '#f5f5f7'::character varying,
  "tab_default_text_color" character varying(20) DEFAULT '#1d1d1f'::character varying,
  "tab_default_font_size" integer DEFAULT 14,
  "tab_active_bg" character varying(20) DEFAULT '#007AFF'::character varying,
  "tab_active_text_color" character varying(20) DEFAULT '#ffffff'::character varying,
  "tab_active_font_size" integer DEFAULT 14,
  "tab_active_border_color" character varying(20) DEFAULT '#007aff'::character varying,
  "tab_default_close_color" character varying(20) DEFAULT '#86868b'::character varying,
  "tab_active_close_color" character varying(20) DEFAULT '#ffffff'::character varying,
  "tab_border_radius" character varying(100) DEFAULT '6,6,0,0'::character varying,
  "show_bookmarks" smallint DEFAULT 0,
  "lock_screen_background" character varying(500) DEFAULT NULL::character varying,
  "selected_tab_style" character varying(500) DEFAULT NULL::character varying,
  "create_user" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "new_tab_default_url" character varying(500),
  "tab_bar_buttons" text,
  "custom_button" smallint,
  "custom_buttons" text,
  "context_menu_items" text,
  "custom_context_menu" smallint,
  "custom_context_menu_items" text,
  "excluded_pages" text,
  "float_enabled" smallint,
  "allow_drag" smallint,
  "allow_drag2" smallint,
  "float_show_text" smallint,
  "float_bg_color" character varying(20),
  "float_font_size" character varying(20),
  "float_border_radius" character varying(20),
  "float_width" character varying(20),
  "custom_float_app" smallint,
  "custom_float_apps" text,
  "current_blacklist" text,
  "current_whitelist" text,
  "current_monitoring_keywords" character varying(500),
  "content_filtering" smallint,
  "content_monitoring" smallint,
  "smart_interception" smallint,
  "content_analysis" smallint,
  "theme_snapshot" text,
  "user_name" character varying(100),
  "user_email" character varying(100),
  "avatar_url" text,
  "backend_server" character varying(500),
  CONSTRAINT "system_basic_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_system_basic_config_enabled ON system_basic_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_basic_config_tenant_id ON system_basic_config USING btree (tenant_id);
COMMENT ON TABLE "system_basic_config" IS '基础设置配置表';
COMMENT ON COLUMN "system_basic_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN "system_basic_config"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "system_basic_config"."new_tab_default_url" IS '新标签页默认URL：打开新标签页时访问的地址，NULL或空串回退客户端内置默认页';
COMMENT ON COLUMN "system_basic_config"."tab_bar_buttons" IS '标签栏按钮组配置：JSON数组文本，对应客户端 settings.tabBarButtons';
COMMENT ON COLUMN "system_basic_config"."custom_button" IS '自定义按钮总开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."custom_buttons" IS '自定义按钮组配置：JSON数组文本，对应客户端 settings.customButtons';
COMMENT ON COLUMN "system_basic_config"."context_menu_items" IS '系统右键菜单项配置：JSON数组文本，对应客户端 settings.contextMenuItems';
COMMENT ON COLUMN "system_basic_config"."custom_context_menu" IS '自定义右键菜单总开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."custom_context_menu_items" IS '自定义右键菜单项配置：JSON数组文本，对应客户端 settings.customContextMenuItems';
COMMENT ON COLUMN "system_basic_config"."excluded_pages" IS '排除系统右键菜单页面名单：JSON数组文本，对应客户端 settings.excludedPages';
COMMENT ON COLUMN "system_basic_config"."float_enabled" IS '启用悬浮球：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."allow_drag" IS '悬浮球允许拖动：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."allow_drag2" IS '悬浮球允许拖动2：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."float_show_text" IS '悬浮球显示文字：1开启 0关闭，对应客户端 settings.showText';
COMMENT ON COLUMN "system_basic_config"."float_bg_color" IS '悬浮球背景色（如 #007AFF）';
COMMENT ON COLUMN "system_basic_config"."float_font_size" IS '悬浮球字体大小：文本含单位，对应客户端 settings.fontSize';
COMMENT ON COLUMN "system_basic_config"."float_border_radius" IS '悬浮球圆角度：文本含单位，对应客户端 settings.borderRadius';
COMMENT ON COLUMN "system_basic_config"."float_width" IS '悬浮球宽度：文本含单位，对应客户端 settings.floatWidth';
COMMENT ON COLUMN "system_basic_config"."custom_float_app" IS '自定义悬浮应用总开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."custom_float_apps" IS '自定义悬浮应用组：JSON数组文本，对应客户端 settings.customFloatApps';
COMMENT ON COLUMN "system_basic_config"."current_blacklist" IS '当前生效URL黑名单：JSON数组文本，对应客户端 settings.currentBlacklist';
COMMENT ON COLUMN "system_basic_config"."current_whitelist" IS '当前生效URL白名单：JSON数组文本，对应客户端 settings.currentWhitelist';
COMMENT ON COLUMN "system_basic_config"."current_monitoring_keywords" IS '当前访问监控关键词，对应客户端 settings.currentMonitoringKeywords';
COMMENT ON COLUMN "system_basic_config"."content_filtering" IS '内容过滤开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."content_monitoring" IS '内容监控开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."smart_interception" IS '智能拦截开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."content_analysis" IS '内容分析开关：1开启 0关闭';
COMMENT ON COLUMN "system_basic_config"."theme_snapshot" IS '主题快照：JSON文本{currentThemeId,customTheme,styleOverrides,manuallySetColors}，客户端启动整包回读应用';
COMMENT ON COLUMN "system_basic_config"."user_name" IS '用户姓名（可编辑），对应客户端 settings.name';
COMMENT ON COLUMN "system_basic_config"."user_email" IS '用户邮箱（可编辑），对应客户端 settings.email';
COMMENT ON COLUMN "system_basic_config"."avatar_url" IS '用户头像地址，对应客户端 settings.avatarUrl';
COMMENT ON COLUMN "system_basic_config"."backend_server" IS '后台服务器地址（可编辑），对应客户端 settings.backendServer';

-- system_blacklist_whitelist_config
CREATE TABLE IF NOT EXISTS "system_blacklist_whitelist_config" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "effective_user" character varying(100),
  "effective_department" character varying(100),
  "effective_role" character varying(100),
  "enabled" smallint DEFAULT 1,
  "blacklist" text,
  "whitelist" text,
  "create_user" character varying(64) DEFAULT ''::character varying,
  "update_user" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  "del_flag" smallint DEFAULT 0,
  "is_default" smallint,
  CONSTRAINT "system_blacklist_whitelist_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_blackwhitelist_del_flag ON system_blacklist_whitelist_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_blackwhitelist_effective_dept ON system_blacklist_whitelist_config USING btree (effective_department);
CREATE INDEX IF NOT EXISTS idx_blackwhitelist_effective_role ON system_blacklist_whitelist_config USING btree (effective_role);
CREATE INDEX IF NOT EXISTS idx_blackwhitelist_effective_user ON system_blacklist_whitelist_config USING btree (effective_user);
CREATE INDEX IF NOT EXISTS idx_blackwhitelist_enabled ON system_blacklist_whitelist_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_blacklist_whitelist_config_tenant_id ON system_blacklist_whitelist_config USING btree (tenant_id);
COMMENT ON TABLE "system_blacklist_whitelist_config" IS '黑白名单配置表';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."id" IS '主键ID';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."name" IS '配置名称';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."effective_user" IS '生效用户ID';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."effective_department" IS '生效部门ID';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."effective_role" IS '生效角色ID';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."blacklist" IS '黑名单URL列表JSON数组';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."whitelist" IS '白名单URL列表JSON数组';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."create_user" IS '创建者';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."update_user" IS '更新者';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."del_flag" IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN "system_blacklist_whitelist_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';

-- system_contextmenu_config
CREATE TABLE IF NOT EXISTS "system_contextmenu_config" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "effective_user" character varying(100),
  "effective_department" character varying(100),
  "effective_role" character varying(100),
  "enabled" smallint DEFAULT 1,
  "custom_context_menu" smallint DEFAULT 0,
  "context_menu_items" text,
  "custom_context_menu_items" text,
  "excluded_pages" text,
  "create_user" character varying(64) DEFAULT ''::character varying,
  "update_user" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  "del_flag" smallint DEFAULT 0,
  "is_default" smallint,
  CONSTRAINT "system_contextmenu_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contextmenu_del_flag ON system_contextmenu_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_contextmenu_effective_dept ON system_contextmenu_config USING btree (effective_department);
CREATE INDEX IF NOT EXISTS idx_contextmenu_effective_role ON system_contextmenu_config USING btree (effective_role);
CREATE INDEX IF NOT EXISTS idx_contextmenu_effective_user ON system_contextmenu_config USING btree (effective_user);
CREATE INDEX IF NOT EXISTS idx_contextmenu_enabled ON system_contextmenu_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_contextmenu_config_tenant_id ON system_contextmenu_config USING btree (tenant_id);
COMMENT ON TABLE "system_contextmenu_config" IS '右键菜单配置表';
COMMENT ON COLUMN "system_contextmenu_config"."id" IS '主键ID';
COMMENT ON COLUMN "system_contextmenu_config"."name" IS '配置名称';
COMMENT ON COLUMN "system_contextmenu_config"."effective_user" IS '生效用户ID';
COMMENT ON COLUMN "system_contextmenu_config"."effective_department" IS '生效部门ID';
COMMENT ON COLUMN "system_contextmenu_config"."effective_role" IS '生效角色ID';
COMMENT ON COLUMN "system_contextmenu_config"."enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "system_contextmenu_config"."custom_context_menu" IS '是否启用自定义菜单：0-否，1-是';
COMMENT ON COLUMN "system_contextmenu_config"."context_menu_items" IS '右键菜单项JSON数组';
COMMENT ON COLUMN "system_contextmenu_config"."custom_context_menu_items" IS '自定义菜单项JSON数组';
COMMENT ON COLUMN "system_contextmenu_config"."excluded_pages" IS '排除页面URL数组JSON';
COMMENT ON COLUMN "system_contextmenu_config"."create_user" IS '创建者';
COMMENT ON COLUMN "system_contextmenu_config"."update_user" IS '更新者';
COMMENT ON COLUMN "system_contextmenu_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "system_contextmenu_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "system_contextmenu_config"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "system_contextmenu_config"."del_flag" IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN "system_contextmenu_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';

-- system_float_config
CREATE TABLE IF NOT EXISTS "system_float_config" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "effective_user" character varying(100),
  "effective_department" character varying(100),
  "effective_role" character varying(100),
  "enabled" smallint DEFAULT 1,
  "float_enabled" smallint DEFAULT 1,
  "allow_drag" smallint DEFAULT 1,
  "allow_drag2" smallint DEFAULT 1,
  "show_text" smallint DEFAULT 1,
  "float_bg_color" character varying(20) DEFAULT '#ffffff'::character varying,
  "font_size" character varying(10) DEFAULT '14'::character varying,
  "border_radius" character varying(10) DEFAULT '4'::character varying,
  "float_width" character varying(10) DEFAULT '200'::character varying,
  "custom_float_app" smallint DEFAULT 0,
  "custom_float_apps" text,
  "create_user" character varying(64) DEFAULT ''::character varying,
  "update_user" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  "del_flag" smallint DEFAULT 0,
  "is_default" smallint,
  CONSTRAINT "system_float_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_float_del_flag ON system_float_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_float_effective_dept ON system_float_config USING btree (effective_department);
CREATE INDEX IF NOT EXISTS idx_float_effective_role ON system_float_config USING btree (effective_role);
CREATE INDEX IF NOT EXISTS idx_float_effective_user ON system_float_config USING btree (effective_user);
CREATE INDEX IF NOT EXISTS idx_float_enabled ON system_float_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_float_config_tenant_id ON system_float_config USING btree (tenant_id);
COMMENT ON TABLE "system_float_config" IS '悬浮窗配置表';
COMMENT ON COLUMN "system_float_config"."id" IS '主键ID';
COMMENT ON COLUMN "system_float_config"."name" IS '配置名称';
COMMENT ON COLUMN "system_float_config"."effective_user" IS '生效用户ID';
COMMENT ON COLUMN "system_float_config"."effective_department" IS '生效部门ID';
COMMENT ON COLUMN "system_float_config"."effective_role" IS '生效角色ID';
COMMENT ON COLUMN "system_float_config"."enabled" IS '是否启用：0-禁用，1-启用';
COMMENT ON COLUMN "system_float_config"."float_enabled" IS '悬浮窗是否启用：0-否，1-是';
COMMENT ON COLUMN "system_float_config"."allow_drag" IS '是否允许拖拽：0-否，1-是';
COMMENT ON COLUMN "system_float_config"."allow_drag2" IS '是否允许拖拽2：0-否，1-是';
COMMENT ON COLUMN "system_float_config"."show_text" IS '是否显示文字：0-否，1-是';
COMMENT ON COLUMN "system_float_config"."float_bg_color" IS '悬浮窗背景颜色';
COMMENT ON COLUMN "system_float_config"."font_size" IS '字体大小';
COMMENT ON COLUMN "system_float_config"."border_radius" IS '圆角大小';
COMMENT ON COLUMN "system_float_config"."float_width" IS '悬浮窗宽度';
COMMENT ON COLUMN "system_float_config"."custom_float_app" IS '是否启用自定义应用：0-否，1-是';
COMMENT ON COLUMN "system_float_config"."custom_float_apps" IS '自定义悬浮应用JSON数组';
COMMENT ON COLUMN "system_float_config"."create_user" IS '创建者';
COMMENT ON COLUMN "system_float_config"."update_user" IS '更新者';
COMMENT ON COLUMN "system_float_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "system_float_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "system_float_config"."tenant_id" IS '租户编号';
COMMENT ON COLUMN "system_float_config"."del_flag" IS '删除标志：0-未删除，1-已删除';
COMMENT ON COLUMN "system_float_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';

CREATE SEQUENCE IF NOT EXISTS "system_tabbar_config_id_seq";
-- system_tabbar_config
CREATE TABLE IF NOT EXISTS "system_tabbar_config" (
  "id" bigint DEFAULT nextval('system_tabbar_config_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "enabled" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "custom_button" smallint DEFAULT 0,
  "button_height" integer DEFAULT 32,
  "tab_bar_buttons" text,
  "custom_buttons" text,
  "create_user" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "system_tabbar_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_system_tabbar_config_enabled ON system_tabbar_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_tabbar_config_tenant_id ON system_tabbar_config USING btree (tenant_id);
COMMENT ON TABLE "system_tabbar_config" IS '标签栏配置表';
COMMENT ON COLUMN "system_tabbar_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN "system_tabbar_config"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "system_theme_config_id_seq";
-- system_theme_config
CREATE TABLE IF NOT EXISTS "system_theme_config" (
  "id" bigint DEFAULT nextval('system_theme_config_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "enabled" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "current_theme_id" character varying(50) DEFAULT NULL::character varying,
  "custom_theme" text,
  "create_user" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "system_theme_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_system_theme_config_enabled ON system_theme_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_theme_config_tenant_id ON system_theme_config USING btree (tenant_id);
COMMENT ON TABLE "system_theme_config" IS '主题配置表';
COMMENT ON COLUMN "system_theme_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN "system_theme_config"."tenant_id" IS '租户编号';

-- system_user_config
CREATE TABLE IF NOT EXISTS "system_user_config" (
  "id" bigint NOT NULL,
  "user_id" bigint NOT NULL,
  "config_type" character varying(50) NOT NULL,
  "config_content" text,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "system_user_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_system_user_config_tenant_id ON system_user_config USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_user_config_type ON system_user_config USING btree (config_type);
CREATE UNIQUE INDEX IF NOT EXISTS idx_user_config_uniq ON system_user_config USING btree (user_id, config_type);
CREATE INDEX IF NOT EXISTS idx_user_config_user ON system_user_config USING btree (user_id);
COMMENT ON TABLE "system_user_config" IS '用户配置表（/svc/basic 设置页）';
COMMENT ON COLUMN "system_user_config"."id" IS '主键ID';
COMMENT ON COLUMN "system_user_config"."user_id" IS '用户ID';
COMMENT ON COLUMN "system_user_config"."config_type" IS '配置类型：site-基础设置, notification-通知设置, im-IM设置, workbench-工作台设置, float-悬浮配置, contextmenu-右键菜单配置';
COMMENT ON COLUMN "system_user_config"."config_content" IS '配置内容JSON';
COMMENT ON COLUMN "system_user_config"."create_time" IS '创建时间';
COMMENT ON COLUMN "system_user_config"."update_time" IS '更新时间';
COMMENT ON COLUMN "system_user_config"."tenant_id" IS '租户编号';

CREATE SEQUENCE IF NOT EXISTS "system_watermark_config_id_seq";
-- system_watermark_config
CREATE TABLE IF NOT EXISTS "system_watermark_config" (
  "id" bigint DEFAULT nextval('system_watermark_config_id_seq'::regclass) NOT NULL,
  "name" character varying(100) NOT NULL,
  "config_key" character varying(100) DEFAULT NULL::character varying,
  "effective_user" character varying(500) DEFAULT NULL::character varying,
  "effective_dept" character varying(500) DEFAULT NULL::character varying,
  "effective_role" character varying(500) DEFAULT NULL::character varying,
  "enabled" smallint DEFAULT 1,
  "is_default" smallint DEFAULT 0,
  "content" text,
  "font_color" character varying(50) DEFAULT 'rgba(0,0,0,0.15)'::character varying,
  "font_size" integer DEFAULT 16,
  "font_weight" character varying(20) DEFAULT 'normal'::character varying,
  "font_family" character varying(100) DEFAULT 'sans-serif'::character varying,
  "z_index" integer DEFAULT 9,
  "rotate" integer DEFAULT '-22'::integer,
  "gap_x" integer DEFAULT 100,
  "gap_y" integer DEFAULT 100,
  "offset_x" integer DEFAULT 0,
  "offset_y" integer DEFAULT 0,
  "width" integer DEFAULT 120,
  "height" integer DEFAULT 64,
  "create_user" bigint,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "system_watermark_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_system_watermark_config_enabled ON system_watermark_config USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_system_watermark_config_tenant_id ON system_watermark_config USING btree (tenant_id);
COMMENT ON TABLE "system_watermark_config" IS '水印配置表';
COMMENT ON COLUMN "system_watermark_config"."is_default" IS '是否全局默认行: 1=默认表单行(每模块至多一行,三scope空,enabled=1) 0=表格配置行';
COMMENT ON COLUMN "system_watermark_config"."tenant_id" IS '租户编号';

