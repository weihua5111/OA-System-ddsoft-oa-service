-- ============================================================================
-- V20261210_02  补齐「代码有 @TableName 映射但无文本迁移」的表 schema（fe_domain）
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

-- fe_app
CREATE TABLE IF NOT EXISTS "fe_app" (
  "id" bigint NOT NULL,
  "uuid" character varying(64),
  "app_name" character varying(100) NOT NULL,
  "app_noun" character varying(255),
  "source" character varying(50),
  "link_type" character varying(20),
  "link_url" character varying(500),
  "open_mode" character varying(20) DEFAULT 'iframe'::character varying,
  "table_form_id" character varying(64),
  "data_selector_id" character varying(64),
  "bus_flow_id" character varying(64),
  "bus_flow_step_id" character varying(64),
  "web_icon" character varying(255),
  "app_icon" character varying(255),
  "app_group" character varying(512),
  "subscript_url" character varying(255),
  "app_show_status" integer DEFAULT 1,
  "sort_no" integer DEFAULT 1,
  "menu_id" character varying(64),
  "model_id" character varying(64),
  "oa_open_type" character varying(20),
  "app_description" text,
  "price" numeric(10,2) DEFAULT 0,
  "is_trial" integer DEFAULT 1,
  "trial_day" integer DEFAULT 0,
  "trial_vesion" character varying(50),
  "computer_icon" character varying(255),
  "phone_icon" character varying(255),
  "table_icon" character varying(255),
  "pop_up_height" character varying(20),
  "pop_up_width" character varying(20),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(10) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "app_code" character varying(50),
  "app_type" character varying(50),
  "category_id" bigint,
  "cover_image" character varying(500),
  "description" character varying(500),
  "url" character varying(500),
  "route_path" character varying(255),
  "route_name" character varying(100),
  "component_path" character varying(255),
  "route_params" character varying(500),
  "external_url" character varying(500),
  "open_type" character varying(20),
  "is_show" character varying(10) DEFAULT '1'::character varying,
  "status" character varying(20) DEFAULT 'enabled'::character varying,
  "install_status" character varying(20) DEFAULT 'installed'::character varying,
  "sort" integer DEFAULT 0,
  "background_color" character varying(20),
  "text_color" character varying(20),
  "version" character varying(50),
  "user_ids" text,
  "dept_ids" text,
  "role_ids" text,
  "permission" character varying(100),
  "app_config" text,
  "extend1" character varying(500),
  "extend2" character varying(500),
  "extend3" character varying(500),
  "tenant_id" bigint DEFAULT 1,
  "icon" character varying(255),
  CONSTRAINT "fe_app_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_app_del ON fe_app USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_app_group ON fe_app USING btree (app_group);
CREATE INDEX IF NOT EXISTS idx_app_show ON fe_app USING btree (app_show_status);
CREATE INDEX IF NOT EXISTS idx_app_sort ON fe_app USING btree (sort_no);
CREATE INDEX IF NOT EXISTS idx_app_type ON fe_app USING btree (link_type);
CREATE INDEX IF NOT EXISTS idx_fe_app_category_id ON fe_app USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_fe_app_code ON fe_app USING btree (app_code);
CREATE INDEX IF NOT EXISTS idx_fe_app_install_status ON fe_app USING btree (install_status);
CREATE INDEX IF NOT EXISTS idx_fe_app_sort ON fe_app USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_fe_app_status ON fe_app USING btree (status);
COMMENT ON TABLE "fe_app" IS '应用表';
COMMENT ON COLUMN "fe_app"."link_type" IS '链接类型:iframe内嵌/link外链/bussProcess业务流程/form表单等';
COMMENT ON COLUMN "fe_app"."open_mode" IS '打开方式:iframe/pagenew/dialog等';
COMMENT ON COLUMN "fe_app"."app_code" IS '应用编码';
COMMENT ON COLUMN "fe_app"."category_id" IS '所属分类ID';
COMMENT ON COLUMN "fe_app"."status" IS '状态：enabled-启用，disabled-禁用';
COMMENT ON COLUMN "fe_app"."install_status" IS '安装状态：installed-已安装，uninstalled-未安装';

-- fe_app_classify
CREATE TABLE IF NOT EXISTS "fe_app_classify" (
  "id" bigint NOT NULL,
  "group_name" character varying(100) NOT NULL,
  "parent_id" character varying(64) DEFAULT '0'::character varying,
  "icon" character varying(255),
  "app_icon" character varying(255),
  "display_diagram" character varying(255),
  "background_image" character varying(500),
  "sort" integer DEFAULT 0,
  "topping" integer DEFAULT 0,
  "list_style" character varying(20) DEFAULT 'grid'::character varying,
  "pc_show" character varying(10) DEFAULT '1'::character varying,
  "app_show" character varying(10) DEFAULT '1'::character varying,
  "brief_introduction" character varying(500),
  "title_colour" character varying(20),
  "brief_introduction_colour" character varying(20),
  "agency_work" character varying(255),
  "work_done" character varying(255),
  "group_parameter" text,
  "title" character varying(100),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(10) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "classify_name" character varying(100),
  "classify_code" character varying(50),
  "type" character varying(50),
  "path" character varying(500),
  "background_color" character varying(20),
  "status" integer DEFAULT 1,
  "show_flag" integer DEFAULT 1,
  "extend1" character varying(500),
  "extend2" character varying(500),
  "extend3" character varying(500),
  "tenant_id" bigint DEFAULT 1,
  CONSTRAINT "fe_app_classify_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_classify_del ON fe_app_classify USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_classify_parent ON fe_app_classify USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_classify_sort ON fe_app_classify USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_code ON fe_app_classify USING btree (classify_code);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_show_flag ON fe_app_classify USING btree (show_flag);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_status ON fe_app_classify USING btree (status);
COMMENT ON TABLE "fe_app_classify" IS '应用分类表';
COMMENT ON COLUMN "fe_app_classify"."group_name" IS '分类名称';
COMMENT ON COLUMN "fe_app_classify"."parent_id" IS '父级ID';
COMMENT ON COLUMN "fe_app_classify"."list_style" IS '列表样式:grid宫格/list列表';
COMMENT ON COLUMN "fe_app_classify"."classify_name" IS '分类名称';
COMMENT ON COLUMN "fe_app_classify"."classify_code" IS '分类编码';
COMMENT ON COLUMN "fe_app_classify"."status" IS '状态：0-禁用，1-启用';
COMMENT ON COLUMN "fe_app_classify"."show_flag" IS '是否显示：0-隐藏，1-显示';

-- fe_app_classify_permission
CREATE TABLE IF NOT EXISTS "fe_app_classify_permission" (
  "id" bigint NOT NULL,
  "classify_id" character varying(64) NOT NULL,
  "permission_type" character varying(10) NOT NULL,
  "target_id" character varying(64) NOT NULL,
  "target_name" character varying(100),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_app_classify_permission_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_app_classify_permission_tenant_id ON fe_app_classify_permission USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_perm_classify ON fe_app_classify_permission USING btree (classify_id);
CREATE INDEX IF NOT EXISTS idx_perm_target ON fe_app_classify_permission USING btree (target_id);
CREATE INDEX IF NOT EXISTS idx_perm_type ON fe_app_classify_permission USING btree (permission_type);
COMMENT ON TABLE "fe_app_classify_permission" IS '应用分类权限表';
COMMENT ON COLUMN "fe_app_classify_permission"."permission_type" IS '权限类型:1-用户 2-部门 3-角色';

-- fe_app_quickly
CREATE TABLE IF NOT EXISTS "fe_app_quickly" (
  "id" bigint NOT NULL,
  "app_id" character varying(64),
  "app_name" character varying(100),
  "app_icon" character varying(255),
  "user_id" character varying(64),
  "sort" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_app_quickly_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_app_quickly_tenant_id ON fe_app_quickly USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_quickly_app ON fe_app_quickly USING btree (app_id);
CREATE INDEX IF NOT EXISTS idx_quickly_user ON fe_app_quickly USING btree (user_id);
COMMENT ON TABLE "fe_app_quickly" IS '快捷应用表';
COMMENT ON COLUMN "fe_app_quickly"."user_id" IS '用户ID';

CREATE SEQUENCE IF NOT EXISTS "fe_async_task_id_seq";
-- fe_async_task
CREATE TABLE IF NOT EXISTS "fe_async_task" (
  "id" bigint DEFAULT nextval('fe_async_task_id_seq'::regclass) NOT NULL,
  "task_id" character varying(64) NOT NULL,
  "task_type" character varying(50),
  "task_name" character varying(200),
  "status" character varying(20) DEFAULT 'running'::character varying,
  "total_count" integer DEFAULT 0,
  "processed_count" integer DEFAULT 0,
  "failed_count" integer DEFAULT 0,
  "params" text,
  "result" text,
  "error_msg" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_async_task_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_async_task_tenant_id ON fe_async_task USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_task_id ON fe_async_task USING btree (task_id);
CREATE INDEX IF NOT EXISTS idx_fe_task_status ON fe_async_task USING btree (status);
COMMENT ON TABLE "fe_async_task" IS '异步任务表';

CREATE SEQUENCE IF NOT EXISTS "fe_desktop_config_seq";
-- fe_desktop_config
CREATE TABLE IF NOT EXISTS "fe_desktop_config" (
  "id" bigint DEFAULT nextval('fe_desktop_config_seq'::regclass) NOT NULL,
  "user_id" character varying(64),
  "config_type" integer NOT NULL,
  "config_name" character varying(100) NOT NULL,
  "config_data" text DEFAULT ''::text,
  "is_default" integer DEFAULT 0,
  "sort_order" integer DEFAULT 0,
  "status" integer DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_desktop_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_desktop_default ON fe_desktop_config USING btree (user_id, config_type, is_default);
CREATE INDEX IF NOT EXISTS idx_desktop_user_type ON fe_desktop_config USING btree (user_id, config_type);
CREATE INDEX IF NOT EXISTS idx_fe_desktop_config_tenant_id ON fe_desktop_config USING btree (tenant_id);
COMMENT ON TABLE "fe_desktop_config" IS '桌面配置表';
COMMENT ON COLUMN "fe_desktop_config"."user_id" IS '所属用户ID（null表示公共配置）';
COMMENT ON COLUMN "fe_desktop_config"."config_type" IS '配置类型：1=快捷方式，2=组件布局，3=主题配置';
COMMENT ON COLUMN "fe_desktop_config"."config_data" IS '配置数据（JSON格式）';
COMMENT ON COLUMN "fe_desktop_config"."is_default" IS '是否默认配置：0=否，1=是';

CREATE SEQUENCE IF NOT EXISTS "fe_file_copy_rule_id_seq";
-- fe_file_copy_rule
CREATE TABLE IF NOT EXISTS "fe_file_copy_rule" (
  "id" bigint DEFAULT nextval('fe_file_copy_rule_id_seq'::regclass) NOT NULL,
  "rule_name" character varying(100) NOT NULL,
  "rule_type" character varying(20) DEFAULT '1'::character varying NOT NULL,
  "copy_mode" character varying(20) DEFAULT 'copy'::character varying NOT NULL,
  "target_library_id" bigint,
  "target_folder_id" bigint,
  "retain_days" integer DEFAULT 0,
  "auto_delete_old_version" character(1) DEFAULT '0'::bpchar,
  "status" character(1) DEFAULT '1'::bpchar,
  "priority" integer DEFAULT 0,
  "description" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(20) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_copy_rule_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_copy_rule_del ON fe_file_copy_rule USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_file_copy_rule_status ON fe_file_copy_rule USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_file_copy_rule_tenant_id ON fe_file_copy_rule USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_copy_rule_type ON fe_file_copy_rule USING btree (rule_type);
COMMENT ON TABLE "fe_file_copy_rule" IS '文件复制规则表';
COMMENT ON COLUMN "fe_file_copy_rule"."rule_name" IS '规则名称';
COMMENT ON COLUMN "fe_file_copy_rule"."rule_type" IS '规则类型：1-自动 2-手动';
COMMENT ON COLUMN "fe_file_copy_rule"."copy_mode" IS '复制模式：copy-复制 move-移动';
COMMENT ON COLUMN "fe_file_copy_rule"."target_library_id" IS '目标知识库ID';
COMMENT ON COLUMN "fe_file_copy_rule"."target_folder_id" IS '目标文件夹ID';
COMMENT ON COLUMN "fe_file_copy_rule"."retain_days" IS '保留天数，0表示永久保留';
COMMENT ON COLUMN "fe_file_copy_rule"."auto_delete_old_version" IS '是否自动删除旧版本：0-否 1-是';
COMMENT ON COLUMN "fe_file_copy_rule"."status" IS '状态：0-禁用 1-启用';
COMMENT ON COLUMN "fe_file_copy_rule"."priority" IS '优先级，数字越大优先级越高';

CREATE SEQUENCE IF NOT EXISTS "fe_file_filtering_rule_id_seq";
-- fe_file_filtering_rule
CREATE TABLE IF NOT EXISTS "fe_file_filtering_rule" (
  "id" bigint DEFAULT nextval('fe_file_filtering_rule_id_seq'::regclass) NOT NULL,
  "file_id" bigint,
  "rule_name" character varying(200),
  "rule_type" character(1) DEFAULT '1'::bpchar,
  "support_obj_id" character varying(64),
  "support_obj_type" character varying(10),
  "filtering_rule" text,
  "priority" integer DEFAULT 0,
  "enabled" character(1) DEFAULT '1'::bpchar,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_filtering_rule_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_filtering_rule_tenant_id ON fe_file_filtering_rule USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_filter_del ON fe_file_filtering_rule USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_filter_enabled ON fe_file_filtering_rule USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_fe_filter_file_id ON fe_file_filtering_rule USING btree (file_id);
CREATE INDEX IF NOT EXISTS idx_fe_filter_obj ON fe_file_filtering_rule USING btree (support_obj_id, support_obj_type);
COMMENT ON TABLE "fe_file_filtering_rule" IS '文件过滤规则表';
COMMENT ON COLUMN "fe_file_filtering_rule"."file_id" IS '关联文件ID，NULL表示全局规则';
COMMENT ON COLUMN "fe_file_filtering_rule"."rule_type" IS '1=白名单（只允许符合条件的） 2=黑名单（排除符合条件的）';
COMMENT ON COLUMN "fe_file_filtering_rule"."support_obj_type" IS '1:用户 2:角色 3:部门';
COMMENT ON COLUMN "fe_file_filtering_rule"."filtering_rule" IS 'JSON格式: {"fileTypes":["doc","pdf"],"maxSize":10485760,"excludeNames":["*.tmp","*.bak"]}';
COMMENT ON COLUMN "fe_file_filtering_rule"."priority" IS '优先级，数字越大优先级越高';

CREATE SEQUENCE IF NOT EXISTS "fe_file_manager_id_seq";
-- fe_file_manager
CREATE TABLE IF NOT EXISTS "fe_file_manager" (
  "id" bigint DEFAULT nextval('fe_file_manager_id_seq'::regclass) NOT NULL,
  "file_name" character varying(500) NOT NULL,
  "file_size" bigint DEFAULT 0,
  "file_type" character varying(50),
  "file_suffix" character varying(50),
  "file_href" character varying(1000),
  "file_path" character varying(1000),
  "file_parent_id" bigint,
  "file_floor" integer DEFAULT 0,
  "file_parent_path" character varying(1000),
  "file_orig_url" character varying(500),
  "version_num" integer DEFAULT 1,
  "recycle_flag" character(1) DEFAULT '0'::bpchar,
  "file_num" character varying(100),
  "library_flag" character(1) DEFAULT '0'::bpchar,
  "library_id" bigint,
  "is_public" character(1) DEFAULT '0'::bpchar,
  "description" character varying(1000),
  "tags" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "is_top" character varying(1) DEFAULT '0'::character varying,
  "download" integer DEFAULT 0,
  "browse_count" integer DEFAULT 0,
  "cover_url" character varying(500),
  "icon" character varying(100),
  "color" character varying(50),
  "library_type" character varying(50),
  "sort_order" integer DEFAULT 0,
  "status" character varying(20) DEFAULT '1'::character varying,
  "remark" character varying(500),
  "file_exists" smallint,
  "file_exists_check_time" timestamp(6) without time zone,
  "file_md5" character varying(64),
  "search_vector" tsvector GENERATED ALWAYS AS (((setweight(to_tsvector('simple'::regconfig, (COALESCE(file_name, ''::character varying))::text), 'A'::"char") || setweight(to_tsvector('simple'::regconfig, (COALESCE(tags, ''::character varying))::text), 'B'::"char")) || setweight(to_tsvector('simple'::regconfig, (COALESCE(description, ''::character varying))::text), 'C'::"char"))) STORED,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "temp" smallint DEFAULT 0 NOT NULL,
  CONSTRAINT "fe_file_manager_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_create_by ON fe_file_manager USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_fe_file_del ON fe_file_manager USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_file_library ON fe_file_manager USING btree (library_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_browse_count ON fe_file_manager USING btree (browse_count DESC);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_desc_trgm ON fe_file_manager USING gin (description gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_download ON fe_file_manager USING btree (download);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_file_exists ON fe_file_manager USING btree (file_exists);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_is_top ON fe_file_manager USING btree (is_top);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_name_trgm ON fe_file_manager USING gin (file_name gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_search_vector ON fe_file_manager USING gin (search_vector);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_tags_trgm ON fe_file_manager USING gin (tags gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_temp_ctime ON fe_file_manager USING btree (temp, create_time) WHERE (temp = 1);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_tenant_id ON fe_file_manager USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_num ON fe_file_manager USING btree (file_num);
CREATE INDEX IF NOT EXISTS idx_fe_file_parent_id ON fe_file_manager USING btree (file_parent_id);
CREATE INDEX IF NOT EXISTS idx_fe_file_recycle ON fe_file_manager USING btree (recycle_flag);
COMMENT ON TABLE "fe_file_manager" IS '文件管理主表';
COMMENT ON COLUMN "fe_file_manager"."recycle_flag" IS '0正常 1回收站';
COMMENT ON COLUMN "fe_file_manager"."library_flag" IS '0非知识库 1知识库';
COMMENT ON COLUMN "fe_file_manager"."browse_count" IS '浏览次数';
COMMENT ON COLUMN "fe_file_manager"."temp" IS '临时态：1=已上传未被业务登记，72h 后由定时任务回收；0=已确认或历史数据';

CREATE SEQUENCE IF NOT EXISTS "fe_file_manager_auth_id_seq";
-- fe_file_manager_auth
CREATE TABLE IF NOT EXISTS "fe_file_manager_auth" (
  "id" bigint DEFAULT nextval('fe_file_manager_auth_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "auth_type" character varying(20) NOT NULL,
  "auth_obj_id" character varying(64),
  "auth_obj_name" character varying(100),
  "auth_obj_type" character varying(20),
  "read_auth" character(1) DEFAULT '1'::bpchar,
  "down_auth" character(1) DEFAULT '0'::bpchar,
  "edit_auth" character(1) DEFAULT '0'::bpchar,
  "del_auth" character(1) DEFAULT '0'::bpchar,
  "create_auth" character(1) DEFAULT '0'::bpchar,
  "owner_auth" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_time" timestamp(6) without time zone,
  "logger_auth" character(1) DEFAULT '0'::bpchar,
  "inherit_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "update_by" character varying(64),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_manager_auth_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_auth_file ON fe_file_manager_auth USING btree (file_id);
CREATE INDEX IF NOT EXISTS idx_fe_auth_obj ON fe_file_manager_auth USING btree (auth_obj_id, auth_obj_type);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_auth_tenant_id ON fe_file_manager_auth USING btree (tenant_id);
COMMENT ON TABLE "fe_file_manager_auth" IS '文件权限表';
COMMENT ON COLUMN "fe_file_manager_auth"."auth_type" IS '1用户 2角色 3部门';
COMMENT ON COLUMN "fe_file_manager_auth"."logger_auth" IS '日志读取权限: 0-否, 1-是';
COMMENT ON COLUMN "fe_file_manager_auth"."inherit_flag" IS '继承权限标记: 0-非继承, 1-继承';

CREATE SEQUENCE IF NOT EXISTS "fe_file_manager_recycle_id_seq";
-- fe_file_manager_recycle
CREATE TABLE IF NOT EXISTS "fe_file_manager_recycle" (
  "id" bigint DEFAULT nextval('fe_file_manager_recycle_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "file_name" character varying(500),
  "file_size" bigint,
  "file_type" character varying(50),
  "file_href" character varying(1000),
  "file_floor" integer,
  "file_path" character varying(1000),
  "recycle_time" timestamp(6) without time zone,
  "expire_time" timestamp(6) without time zone,
  "delete_by" character varying(64),
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_manager_recycle_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_recycle_tenant_id ON fe_file_manager_recycle USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_recycle_expire ON fe_file_manager_recycle USING btree (expire_time);
COMMENT ON TABLE "fe_file_manager_recycle" IS '文件回收站';

CREATE SEQUENCE IF NOT EXISTS "fe_file_manager_share_id_seq";
-- fe_file_manager_share
CREATE TABLE IF NOT EXISTS "fe_file_manager_share" (
  "id" bigint DEFAULT nextval('fe_file_manager_share_id_seq'::regclass) NOT NULL,
  "share_code" character varying(64) NOT NULL,
  "file_id" bigint,
  "file_ids" text,
  "share_type" character(1) DEFAULT '1'::bpchar,
  "share_range" character(1) DEFAULT '1'::bpchar,
  "password" character varying(64),
  "effective_time" timestamp(6) without time zone,
  "expire_time" timestamp(6) without time zone,
  "btn_down" character(1) DEFAULT '1'::bpchar,
  "btn_edit" character(1) DEFAULT '0'::bpchar,
  "btn_saveas" character(1) DEFAULT '0'::bpchar,
  "view_count" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_manager_share_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_share_tenant_id ON fe_file_manager_share USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_share_expire ON fe_file_manager_share USING btree (expire_time);
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_share_code ON fe_file_manager_share USING btree (share_code);
COMMENT ON TABLE "fe_file_manager_share" IS '文件分享表';
COMMENT ON COLUMN "fe_file_manager_share"."share_type" IS '1内部 2外部';
COMMENT ON COLUMN "fe_file_manager_share"."share_range" IS '1所有文件 2指定文件';

CREATE SEQUENCE IF NOT EXISTS "fe_file_manager_share_user_id_seq";
-- fe_file_manager_share_user
CREATE TABLE IF NOT EXISTS "fe_file_manager_share_user" (
  "id" bigint DEFAULT nextval('fe_file_manager_share_user_id_seq'::regclass) NOT NULL,
  "share_id" bigint NOT NULL,
  "share_code" character varying(64),
  "user_id" character varying(64),
  "user_name" character varying(100),
  "user_type" character varying(20),
  "read_flag" character(1) DEFAULT '0'::bpchar,
  "read_time" timestamp(6) without time zone,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_manager_share_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_share_user_tenant_id ON fe_file_manager_share_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_share_user_share ON fe_file_manager_share_user USING btree (share_id);
CREATE INDEX IF NOT EXISTS idx_fe_share_user_user ON fe_file_manager_share_user USING btree (user_id);

CREATE SEQUENCE IF NOT EXISTS "fe_file_preview_cache_id_seq";
-- fe_file_preview_cache
CREATE TABLE IF NOT EXISTS "fe_file_preview_cache" (
  "id" bigint DEFAULT nextval('fe_file_preview_cache_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "source_suffix" character varying(32),
  "cache_path" character varying(512),
  "cache_size" bigint,
  "page_range" character varying(64),
  "source_hash" character varying(64),
  "hit_count" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "last_hit_time" timestamp(6) without time zone,
  "expire_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_preview_cache_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_preview_cache_tenant_id ON fe_file_preview_cache USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_preview_expire ON fe_file_preview_cache USING btree (expire_time);
CREATE INDEX IF NOT EXISTS idx_preview_file ON fe_file_preview_cache USING btree (file_id);
COMMENT ON TABLE "fe_file_preview_cache" IS 'Office/PDF 预览转换缓存';
COMMENT ON COLUMN "fe_file_preview_cache"."file_id" IS '源文件ID';
COMMENT ON COLUMN "fe_file_preview_cache"."source_suffix" IS '源文件后缀';
COMMENT ON COLUMN "fe_file_preview_cache"."cache_path" IS '缓存文件路径';
COMMENT ON COLUMN "fe_file_preview_cache"."cache_size" IS '缓存文件大小';
COMMENT ON COLUMN "fe_file_preview_cache"."page_range" IS '页码范围';
COMMENT ON COLUMN "fe_file_preview_cache"."source_hash" IS '源文件MD5（用于校验）';
COMMENT ON COLUMN "fe_file_preview_cache"."hit_count" IS '命中次数';
COMMENT ON COLUMN "fe_file_preview_cache"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_file_preview_cache"."last_hit_time" IS '最后命中时间';
COMMENT ON COLUMN "fe_file_preview_cache"."expire_time" IS '过期时间';

CREATE SEQUENCE IF NOT EXISTS "fe_file_reading_record_id_seq";
-- fe_file_reading_record
CREATE TABLE IF NOT EXISTS "fe_file_reading_record" (
  "id" bigint DEFAULT nextval('fe_file_reading_record_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "file_name" character varying(500),
  "file_type" character varying(50),
  "user_id" character varying(64) NOT NULL,
  "user_name" character varying(100),
  "read_start_time" timestamp(6) without time zone NOT NULL,
  "read_end_time" timestamp(6) without time zone,
  "read_duration" integer DEFAULT 0,
  "ip_address" character varying(64),
  "device_type" character varying(32),
  "read_status" character varying(20) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_reading_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_reading_record_tenant_id ON fe_file_reading_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_reading_file ON fe_file_reading_record USING btree (file_id);
CREATE INDEX IF NOT EXISTS idx_fe_reading_status ON fe_file_reading_record USING btree (read_status);
CREATE INDEX IF NOT EXISTS idx_fe_reading_time ON fe_file_reading_record USING btree (read_start_time);
CREATE INDEX IF NOT EXISTS idx_fe_reading_user ON fe_file_reading_record USING btree (user_id);
COMMENT ON TABLE "fe_file_reading_record" IS '文件阅读记录表';
COMMENT ON COLUMN "fe_file_reading_record"."read_status" IS '1-开始 2-暂停 3-完成';

CREATE SEQUENCE IF NOT EXISTS "fe_file_upload_slice_id_seq";
-- fe_file_upload_slice
CREATE TABLE IF NOT EXISTS "fe_file_upload_slice" (
  "id" bigint DEFAULT nextval('fe_file_upload_slice_id_seq'::regclass) NOT NULL,
  "upload_id" character varying(64) NOT NULL,
  "file_name" character varying(255) NOT NULL,
  "file_size" bigint,
  "file_suffix" character varying(32),
  "file_type" character varying(32),
  "slice_index" integer NOT NULL,
  "slice_size" bigint NOT NULL,
  "slice_path" character varying(512),
  "slice_hash" character varying(64),
  "chunk_total" integer NOT NULL,
  "chunk_uploaded" integer DEFAULT 0,
  "status" character varying(16) DEFAULT 'uploading'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "expire_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_upload_slice_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_upload_slice_tenant_id ON fe_file_upload_slice USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_slice_expire ON fe_file_upload_slice USING btree (expire_time);
CREATE INDEX IF NOT EXISTS idx_slice_status ON fe_file_upload_slice USING btree (status);
CREATE INDEX IF NOT EXISTS idx_slice_upload ON fe_file_upload_slice USING btree (upload_id);
COMMENT ON TABLE "fe_file_upload_slice" IS '大文件分片上传记录';
COMMENT ON COLUMN "fe_file_upload_slice"."upload_id" IS '上传批次ID';
COMMENT ON COLUMN "fe_file_upload_slice"."file_name" IS '文件名';
COMMENT ON COLUMN "fe_file_upload_slice"."file_size" IS '文件总大小';
COMMENT ON COLUMN "fe_file_upload_slice"."file_suffix" IS '文件后缀';
COMMENT ON COLUMN "fe_file_upload_slice"."file_type" IS '文件类型';
COMMENT ON COLUMN "fe_file_upload_slice"."slice_index" IS '分片索引';
COMMENT ON COLUMN "fe_file_upload_slice"."slice_size" IS '分片大小';
COMMENT ON COLUMN "fe_file_upload_slice"."slice_path" IS '分片存储路径';
COMMENT ON COLUMN "fe_file_upload_slice"."slice_hash" IS '分片MD5';
COMMENT ON COLUMN "fe_file_upload_slice"."chunk_total" IS '总分片数';
COMMENT ON COLUMN "fe_file_upload_slice"."chunk_uploaded" IS '已上传分片数';
COMMENT ON COLUMN "fe_file_upload_slice"."status" IS '状态：uploading-上传中 merged-已合并 failed-失败';
COMMENT ON COLUMN "fe_file_upload_slice"."create_by" IS '上传人';
COMMENT ON COLUMN "fe_file_upload_slice"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_file_upload_slice"."expire_time" IS '过期时间（超时未完成自动清理）';

CREATE SEQUENCE IF NOT EXISTS "fe_file_user_record_id_seq";
-- fe_file_user_record
CREATE TABLE IF NOT EXISTS "fe_file_user_record" (
  "id" bigint DEFAULT nextval('fe_file_user_record_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "file_id" bigint NOT NULL,
  "file_name" character varying(255),
  "file_type" character varying(32),
  "type" integer DEFAULT 1 NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "access_count" integer DEFAULT 0 NOT NULL,
  CONSTRAINT "fe_file_user_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_user_record_tenant_id ON fe_file_user_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_file_record_file ON fe_file_user_record USING btree (file_id);
CREATE INDEX IF NOT EXISTS idx_file_record_time ON fe_file_user_record USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_file_record_user ON fe_file_user_record USING btree (user_id, type);
CREATE INDEX IF NOT EXISTS idx_fur_user_type_access ON fe_file_user_record USING btree (user_id, type, access_count DESC);
COMMENT ON TABLE "fe_file_user_record" IS '用户文件记录：最近访问、常用、收藏';
COMMENT ON COLUMN "fe_file_user_record"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_file_user_record"."file_id" IS '文件ID';
COMMENT ON COLUMN "fe_file_user_record"."file_name" IS '文件名称（冗余）';
COMMENT ON COLUMN "fe_file_user_record"."file_type" IS '文件类型（冗余）';
COMMENT ON COLUMN "fe_file_user_record"."type" IS '记录类型：1-最近访问 2-常用 3-收藏';
COMMENT ON COLUMN "fe_file_user_record"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_file_user_record"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_file_user_record"."access_count" IS '本人对该文件的累计操作次数（访问/编辑/分享/下载），每操作一次 +1；最近使用按 >=3 且次数倒序';

CREATE SEQUENCE IF NOT EXISTS "fe_file_version_id_seq";
-- fe_file_version
CREATE TABLE IF NOT EXISTS "fe_file_version" (
  "id" bigint DEFAULT nextval('fe_file_version_id_seq'::regclass) NOT NULL,
  "file_id" bigint NOT NULL,
  "version_num" integer DEFAULT 1 NOT NULL,
  "file_name" character varying(255) NOT NULL,
  "file_size" bigint,
  "file_suffix" character varying(32),
  "file_path" character varying(512),
  "file_href" character varying(512),
  "version_type" character varying(16) DEFAULT 'manual'::character varying,
  "change_desc" character varying(512),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "is_current" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_file_version_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_file_version_tenant_id ON fe_file_version USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_version_current ON fe_file_version USING btree (file_id, is_current);
CREATE INDEX IF NOT EXISTS idx_version_file ON fe_file_version USING btree (file_id);
COMMENT ON TABLE "fe_file_version" IS '文件历史版本';
COMMENT ON COLUMN "fe_file_version"."file_id" IS '文件ID';
COMMENT ON COLUMN "fe_file_version"."version_num" IS '版本号';
COMMENT ON COLUMN "fe_file_version"."file_name" IS '文件名';
COMMENT ON COLUMN "fe_file_version"."file_size" IS '文件大小';
COMMENT ON COLUMN "fe_file_version"."file_suffix" IS '文件后缀';
COMMENT ON COLUMN "fe_file_version"."file_path" IS '物理存储路径';
COMMENT ON COLUMN "fe_file_version"."file_href" IS '访问路径';
COMMENT ON COLUMN "fe_file_version"."version_type" IS '版本类型：manual-手动上传 update-更新覆盖';
COMMENT ON COLUMN "fe_file_version"."change_desc" IS '变更说明';
COMMENT ON COLUMN "fe_file_version"."create_by" IS '创建人';
COMMENT ON COLUMN "fe_file_version"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_file_version"."is_current" IS '是否当前版本：0-否 1-是';

-- fe_form_category
CREATE TABLE IF NOT EXISTS "fe_form_category" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "code" character varying(50) NOT NULL,
  "description" character varying(500),
  "icon" character varying(255),
  "sort" integer DEFAULT 0,
  "form_count" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_form_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_form_category_sort ON fe_form_category USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_fe_form_category_tenant_id ON fe_form_category USING btree (tenant_id);
COMMENT ON TABLE "fe_form_category" IS '表单分类表';

-- fe_form_comment
CREATE TABLE IF NOT EXISTS "fe_form_comment" (
  "id" bigint NOT NULL,
  "form_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "user_name" character varying(100),
  "user_avatar" character varying(255),
  "content" text NOT NULL,
  "parent_id" character varying(64),
  "rating" integer DEFAULT 5,
  "status" character varying(20) DEFAULT 'active'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_form_comment_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_form_comment_create_time ON fe_form_comment USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_form_comment_form_id ON fe_form_comment USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_comment_parent_id ON fe_form_comment USING btree (parent_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_comment_tenant_id ON fe_form_comment USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_comment_user_id ON fe_form_comment USING btree (user_id);
COMMENT ON TABLE "fe_form_comment" IS '表单评论表';

-- fe_form_template
CREATE TABLE IF NOT EXISTS "fe_form_template" (
  "id" bigint NOT NULL,
  "name" character varying(255) NOT NULL,
  "description" text,
  "cover_image" character varying(500),
  "thumbnail" character varying(500),
  "category_id" character varying(64),
  "design_content" text,
  "schema_content" text,
  "publish_status" character varying(20) DEFAULT 'private'::character varying,
  "status" character varying(20) DEFAULT 'active'::character varying,
  "use_count" integer DEFAULT 0,
  "favorite_count" integer DEFAULT 0,
  "tags" character varying(500),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "publish_time" timestamp(6) without time zone,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_form_template_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_category_id ON fe_form_template USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_create_by ON fe_form_template USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_create_time ON fe_form_template USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_publish_status ON fe_form_template USING btree (publish_status);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_status ON fe_form_template USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_tenant_id ON fe_form_template USING btree (tenant_id);
COMMENT ON TABLE "fe_form_template" IS '表单模板表';
COMMENT ON COLUMN "fe_form_template"."publish_status" IS '发布状态: private-私有, public-公开';

-- fe_form_template_favorite
CREATE TABLE IF NOT EXISTS "fe_form_template_favorite" (
  "id" bigint NOT NULL,
  "template_id" character varying(64) NOT NULL,
  "user_id" bigint NOT NULL,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_form_template_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_favorite_template_id ON fe_form_template_favorite USING btree (template_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_favorite_tenant_id ON fe_form_template_favorite USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_form_template_favorite_user_id ON fe_form_template_favorite USING btree (user_id);
COMMENT ON TABLE "fe_form_template_favorite" IS '表单模板收藏表';

CREATE SEQUENCE IF NOT EXISTS "fe_frm_ddl_log_id_seq";
-- fe_frm_ddl_log
CREATE TABLE IF NOT EXISTS "fe_frm_ddl_log" (
  "id" bigint DEFAULT nextval('fe_frm_ddl_log_id_seq'::regclass) NOT NULL,
  "form_key" character varying(64) NOT NULL,
  "form_version" integer,
  "ddl_type" character varying(16) NOT NULL,
  "ddl_sql" text NOT NULL,
  "target_table" character varying(128),
  "executed_by" character varying(64),
  "executed_at" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "success" smallint NOT NULL,
  "error_message" text,
  "duration_ms" integer,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "trigger_source" character varying(16) DEFAULT 'UNKNOWN'::character varying,
  CONSTRAINT "fe_frm_ddl_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_frm_ddl_at ON fe_frm_ddl_log USING btree (executed_at DESC);
CREATE INDEX IF NOT EXISTS idx_fe_frm_ddl_form ON fe_frm_ddl_log USING btree (form_key, form_version);
CREATE INDEX IF NOT EXISTS idx_fe_frm_ddl_log_tenant_id ON fe_frm_ddl_log USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_frm_ddl_log_trigger_source ON fe_frm_ddl_log USING btree (trigger_source);
COMMENT ON TABLE "fe_frm_ddl_log" IS 'DDL 操作审计';
COMMENT ON COLUMN "fe_frm_ddl_log"."trigger_source" IS 'DDL触发来源: DESIGNER_SAVE(设计器保存)/FORM_PUBLISH(表单发布)/MANUAL(手工)/MIGRATION(数据迁移)';

CREATE SEQUENCE IF NOT EXISTS "fe_frm_field_meta_id_seq";
-- fe_frm_field_meta
CREATE TABLE IF NOT EXISTS "fe_frm_field_meta" (
  "id" bigint DEFAULT nextval('fe_frm_field_meta_id_seq'::regclass) NOT NULL,
  "table_id" bigint NOT NULL,
  "field_name" character varying(64) NOT NULL,
  "db_column" character varying(64) NOT NULL,
  "db_type" character varying(32) NOT NULL,
  "db_length" integer,
  "db_decimal" integer,
  "nullable" smallint DEFAULT 1 NOT NULL,
  "db_comment" character varying(255) NOT NULL,
  "default_value" text,
  "ordinal" integer DEFAULT 0 NOT NULL,
  "widget_type" character varying(32),
  "created_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "lifecycle" character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
  CONSTRAINT "fe_frm_field_meta_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_frm_field_meta_tenant_id ON fe_frm_field_meta USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_frm_fm_table ON fe_frm_field_meta USING btree (table_id);
COMMENT ON TABLE "fe_frm_field_meta" IS '表单物理表字段元数据';
COMMENT ON COLUMN "fe_frm_field_meta"."field_name" IS '前端字段名（rule[].field）';
COMMENT ON COLUMN "fe_frm_field_meta"."db_column" IS '物理列名（f_xxx）';
COMMENT ON COLUMN "fe_frm_field_meta"."db_type" IS 'PG 数据类型';
COMMENT ON COLUMN "fe_frm_field_meta"."widget_type" IS '前端组件类型';
COMMENT ON COLUMN "fe_frm_field_meta"."lifecycle" IS '字段生命周期: ACTIVE生效/RETIRED组件已删列保留/DISABLED人工停用';

CREATE SEQUENCE IF NOT EXISTS "fe_frm_migration_log_id_seq";
-- fe_frm_migration_log
CREATE TABLE IF NOT EXISTS "fe_frm_migration_log" (
  "id" bigint DEFAULT nextval('fe_frm_migration_log_id_seq'::regclass) NOT NULL,
  "form_key" character varying(64) NOT NULL,
  "form_version" integer,
  "target_table" character varying(128) NOT NULL,
  "inst_id" character varying(64) NOT NULL,
  "source" character varying(16) NOT NULL,
  "success" smallint NOT NULL,
  "migrated_vars" integer DEFAULT 0 NOT NULL,
  "skipped_vars" integer DEFAULT 0 NOT NULL,
  "error_message" text,
  "executed_at" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_frm_migration_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_frm_migration_log_tenant_id ON fe_frm_migration_log USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_frm_ml_form ON fe_frm_migration_log USING btree (form_key);
CREATE INDEX IF NOT EXISTS idx_fe_frm_ml_inst ON fe_frm_migration_log USING btree (inst_id);
COMMENT ON TABLE "fe_frm_migration_log" IS 'Flowable 变量迁移到物理业务表 日志';

CREATE SEQUENCE IF NOT EXISTS "fe_frm_physical_table_id_seq";
-- fe_frm_physical_table
CREATE TABLE IF NOT EXISTS "fe_frm_physical_table" (
  "id" bigint DEFAULT nextval('fe_frm_physical_table_id_seq'::regclass) NOT NULL,
  "form_key" character varying(64) NOT NULL,
  "form_version" integer NOT NULL,
  "table_name" character varying(128) NOT NULL,
  "table_comment" character varying(500),
  "schema_json" jsonb DEFAULT '[]'::jsonb NOT NULL,
  "proc_keys" jsonb DEFAULT '[]'::jsonb NOT NULL,
  "status" smallint DEFAULT 1 NOT NULL,
  "activated" smallint DEFAULT 0 NOT NULL,
  "record_count" bigint DEFAULT 0 NOT NULL,
  "created_by" character varying(64),
  "created_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "updated_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_frm_physical_table_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_frm_physical_table_tenant_id ON fe_frm_physical_table USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_frm_pt_activated ON fe_frm_physical_table USING btree (activated);
CREATE INDEX IF NOT EXISTS idx_fe_frm_pt_key ON fe_frm_physical_table USING btree (form_key);
COMMENT ON TABLE "fe_frm_physical_table" IS '表单物理业务表注册（一张物理表 = 一行）';
COMMENT ON COLUMN "fe_frm_physical_table"."form_key" IS '表单 key（拼音短码）';
COMMENT ON COLUMN "fe_frm_physical_table"."form_version" IS '表单版本';
COMMENT ON COLUMN "fe_frm_physical_table"."table_name" IS '物理表名（fe_frm_xxx_v1）';
COMMENT ON COLUMN "fe_frm_physical_table"."table_comment" IS '物理表中文注释';
COMMENT ON COLUMN "fe_frm_physical_table"."schema_json" IS '字段 schema 快照';
COMMENT ON COLUMN "fe_frm_physical_table"."proc_keys" IS '关联的 proc_key 列表';
COMMENT ON COLUMN "fe_frm_physical_table"."activated" IS '是否当前激活版本（1=是）';
COMMENT ON COLUMN "fe_frm_physical_table"."record_count" IS '该物理表已写入的数据行数（缓存）';

CREATE SEQUENCE IF NOT EXISTS "fe_home_carousel_seq";
-- fe_home_carousel
CREATE TABLE IF NOT EXISTS "fe_home_carousel" (
  "id" bigint DEFAULT nextval('fe_home_carousel_seq'::regclass) NOT NULL,
  "title" character varying(200) NOT NULL,
  "image_url" character varying(500) NOT NULL,
  "link_url" character varying(500) DEFAULT ''::character varying,
  "target" character varying(20) DEFAULT '_self'::character varying,
  "sort_order" integer DEFAULT 0,
  "status" integer DEFAULT 1,
  "remark" character varying(500) DEFAULT ''::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_home_carousel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_carousel_del_flag ON fe_home_carousel USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_carousel_sort_order ON fe_home_carousel USING btree (sort_order);
CREATE INDEX IF NOT EXISTS idx_carousel_status ON fe_home_carousel USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_home_carousel_tenant_id ON fe_home_carousel USING btree (tenant_id);
COMMENT ON TABLE "fe_home_carousel" IS '首页轮播图表';
COMMENT ON COLUMN "fe_home_carousel"."id" IS '主键ID';
COMMENT ON COLUMN "fe_home_carousel"."title" IS '轮播图标题';
COMMENT ON COLUMN "fe_home_carousel"."image_url" IS '轮播图片URL';
COMMENT ON COLUMN "fe_home_carousel"."link_url" IS '跳转链接';
COMMENT ON COLUMN "fe_home_carousel"."target" IS '跳转方式：_self=当前窗口，_blank=新窗口';
COMMENT ON COLUMN "fe_home_carousel"."sort_order" IS '排序值（越小越靠前）';
COMMENT ON COLUMN "fe_home_carousel"."status" IS '显示状态：0=隐藏，1=显示';
COMMENT ON COLUMN "fe_home_carousel"."del_flag" IS '是否删除：0=未删除，1=已删除';

-- fe_home_panel
CREATE TABLE IF NOT EXISTS "fe_home_panel" (
  "id" bigint NOT NULL,
  "panel_code" character varying(64) DEFAULT ''::character varying NOT NULL,
  "panel_name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "panel_config" text,
  "is_default" character(1) DEFAULT '0'::bpchar,
  "user_id" character varying(64) DEFAULT ''::character varying,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_home_panel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_home_panel_create_time ON fe_home_panel USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_home_panel_del_flag ON fe_home_panel USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_home_panel_is_default ON fe_home_panel USING btree (is_default);
CREATE INDEX IF NOT EXISTS idx_fe_home_panel_tenant_id ON fe_home_panel USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_home_panel_user_id ON fe_home_panel USING btree (user_id);
COMMENT ON TABLE "fe_home_panel" IS '首页面板配置表';
COMMENT ON COLUMN "fe_home_panel"."panel_config" IS '面板配置JSON';
COMMENT ON COLUMN "fe_home_panel"."is_default" IS '是否默认面板';

-- fe_im_auto_reply_expand_setting
CREATE TABLE IF NOT EXISTS "fe_im_auto_reply_expand_setting" (
  "setting_id" character varying(64) NOT NULL,
  "setting_name" character varying(100),
  "assistant_id" character varying(64),
  "keyword" character varying(200),
  "keyword_type" character varying(20) DEFAULT 'fuzzy'::character varying,
  "reply_content" text,
  "reply_type" character varying(20) DEFAULT 'TEXT'::character varying,
  "media_url" character varying(500),
  "priority" integer DEFAULT 0,
  "match_count" integer DEFAULT 0,
  "is_enabled" boolean DEFAULT true,
  "is_system" boolean DEFAULT false,
  "response_delay" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "remark" character varying(500),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_im_auto_reply_expand_setting_pkey" PRIMARY KEY ("setting_id")
);
CREATE INDEX IF NOT EXISTS idx_fe_im_auto_reply_expand_setting_tenant_id ON fe_im_auto_reply_expand_setting USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_reply_expand_active ON fe_im_auto_reply_expand_setting USING btree (priority DESC) WHERE (((del_flag)::text = '0'::text) AND (is_enabled = true));
CREATE INDEX IF NOT EXISTS idx_reply_expand_assistant ON fe_im_auto_reply_expand_setting USING btree (assistant_id);
CREATE INDEX IF NOT EXISTS idx_reply_expand_enabled ON fe_im_auto_reply_expand_setting USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_reply_expand_keyword ON fe_im_auto_reply_expand_setting USING btree (keyword);
CREATE INDEX IF NOT EXISTS idx_reply_expand_keyword_type ON fe_im_auto_reply_expand_setting USING btree (keyword_type);
CREATE INDEX IF NOT EXISTS idx_reply_expand_match_cover ON fe_im_auto_reply_expand_setting USING btree (is_enabled, priority DESC);
CREATE INDEX IF NOT EXISTS idx_reply_expand_priority ON fe_im_auto_reply_expand_setting USING btree (priority DESC);
COMMENT ON TABLE "fe_im_auto_reply_expand_setting" IS 'IM Auto Reply Expand Setting - Auto reply expansion rules';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."setting_id" IS 'Primary key';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."setting_name" IS 'Rule name';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."assistant_id" IS 'Related AI assistant ID';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."keyword" IS 'Trigger keyword';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."keyword_type" IS 'EXACT-Exact match, FUZZY-Contains match, REGEX-Regular expression match';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."reply_content" IS 'Reply content (supports template variables)';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."reply_type" IS 'TEXT/IMAGE/FILE/CUSTOM';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."media_url" IS 'Media file URL';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."priority" IS 'Priority (higher number = higher priority)';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."match_count" IS 'Number of times the rule has been matched';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."is_enabled" IS 'Whether the rule is enabled';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."is_system" IS 'Whether it is a system built-in rule';
COMMENT ON COLUMN "fe_im_auto_reply_expand_setting"."response_delay" IS 'Response delay in seconds';

CREATE SEQUENCE IF NOT EXISTS "fe_note_appendix_rel_id_seq";
-- fe_note_appendix_rel
CREATE TABLE IF NOT EXISTS "fe_note_appendix_rel" (
  "id" bigint DEFAULT nextval('fe_note_appendix_rel_id_seq'::regclass) NOT NULL,
  "note_id" bigint NOT NULL,
  "appendix_name" character varying(255),
  "appendix_rel_path" character varying(500),
  "appendix_abs_path" character varying(500),
  "appendix_size" character varying(50),
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_appendix_rel_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_appendix_rel_note_id ON fe_note_appendix_rel USING btree (note_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_appendix_rel_tenant_id ON fe_note_appendix_rel USING btree (tenant_id);
COMMENT ON TABLE "fe_note_appendix_rel" IS '笔记附件关联表';
COMMENT ON COLUMN "fe_note_appendix_rel"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_appendix_rel"."note_id" IS '笔记ID';
COMMENT ON COLUMN "fe_note_appendix_rel"."appendix_name" IS '附件名称';
COMMENT ON COLUMN "fe_note_appendix_rel"."appendix_rel_path" IS '附件相对路径';
COMMENT ON COLUMN "fe_note_appendix_rel"."appendix_abs_path" IS '附件绝对路径';
COMMENT ON COLUMN "fe_note_appendix_rel"."appendix_size" IS '附件大小';

CREATE SEQUENCE IF NOT EXISTS "fe_note_auth_id_seq";
-- fe_note_auth
CREATE TABLE IF NOT EXISTS "fe_note_auth" (
  "id" bigint DEFAULT nextval('fe_note_auth_id_seq'::regclass) NOT NULL,
  "note_id" bigint NOT NULL,
  "acc_user_id" bigint NOT NULL,
  "acc_type" character varying(10) DEFAULT '0'::character varying,
  "auth_user_id" bigint,
  "auth_type" character varying(10) DEFAULT '0'::character varying,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_auth_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_auth_acc_user_id ON fe_note_auth USING btree (acc_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_auth_note_id ON fe_note_auth USING btree (note_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_auth_tenant_id ON fe_note_auth USING btree (tenant_id);
COMMENT ON TABLE "fe_note_auth" IS '笔记权限表';
COMMENT ON COLUMN "fe_note_auth"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_auth"."note_id" IS '笔记ID';
COMMENT ON COLUMN "fe_note_auth"."acc_user_id" IS '访问用户ID';
COMMENT ON COLUMN "fe_note_auth"."acc_type" IS '访问类型(0-读 1-写 2-分享 3-下载)';
COMMENT ON COLUMN "fe_note_auth"."auth_user_id" IS '授权用户ID';
COMMENT ON COLUMN "fe_note_auth"."auth_type" IS '授权类型(0-授予 1-撤销)';

CREATE SEQUENCE IF NOT EXISTS "fe_note_content_id_seq";
-- fe_note_content
CREATE TABLE IF NOT EXISTS "fe_note_content" (
  "id" bigint DEFAULT nextval('fe_note_content_id_seq'::regclass) NOT NULL,
  "user_id" bigint,
  "note_content" text,
  "note_pri_id" bigint,
  "note_version" character varying(50),
  "note_directory" character varying(500),
  "note_labe" character varying(255),
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_content_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_content_pri_id ON fe_note_content USING btree (note_pri_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_content_tenant_id ON fe_note_content USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_content_user_id ON fe_note_content USING btree (user_id);
COMMENT ON TABLE "fe_note_content" IS '笔记内容表';
COMMENT ON COLUMN "fe_note_content"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_content"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_note_content"."note_content" IS '笔记内容';
COMMENT ON COLUMN "fe_note_content"."note_pri_id" IS '笔记主表ID';
COMMENT ON COLUMN "fe_note_content"."note_version" IS '版本号';
COMMENT ON COLUMN "fe_note_content"."note_directory" IS '笔记目录';
COMMENT ON COLUMN "fe_note_content"."note_labe" IS '笔记标签';

CREATE SEQUENCE IF NOT EXISTS "fe_note_label_id_seq";
-- fe_note_label
CREATE TABLE IF NOT EXISTS "fe_note_label" (
  "id" bigint DEFAULT nextval('fe_note_label_id_seq'::regclass) NOT NULL,
  "user_id" bigint,
  "note_label" character varying(100),
  "note_label_type" character varying(10) DEFAULT '0'::character varying,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_label_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_label_label_type ON fe_note_label USING btree (note_label_type);
CREATE INDEX IF NOT EXISTS idx_fe_note_label_tenant_id ON fe_note_label USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_label_user_id ON fe_note_label USING btree (user_id);
COMMENT ON TABLE "fe_note_label" IS '笔记标签表';
COMMENT ON COLUMN "fe_note_label"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_label"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_note_label"."note_label" IS '标签名称';
COMMENT ON COLUMN "fe_note_label"."note_label_type" IS '标签类型(0-私有 1-公开)';

CREATE SEQUENCE IF NOT EXISTS "fe_note_record_id_seq";
-- fe_note_record
CREATE TABLE IF NOT EXISTS "fe_note_record" (
  "id" bigint DEFAULT nextval('fe_note_record_id_seq'::regclass) NOT NULL,
  "note_id" bigint NOT NULL,
  "acc_driver" character varying(20),
  "acc_ip" character varying(50),
  "record_type" character varying(10) NOT NULL,
  "record_info" character varying(500),
  "user_id" bigint,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_record_note_id ON fe_note_record USING btree (note_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_record_tenant_id ON fe_note_record USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_record_type ON fe_note_record USING btree (record_type);
CREATE INDEX IF NOT EXISTS idx_fe_note_record_user_id ON fe_note_record USING btree (user_id);
COMMENT ON TABLE "fe_note_record" IS '笔记操作记录表';
COMMENT ON COLUMN "fe_note_record"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_record"."note_id" IS '笔记ID';
COMMENT ON COLUMN "fe_note_record"."acc_driver" IS '访问驱动(app/pc/web)';
COMMENT ON COLUMN "fe_note_record"."acc_ip" IS '访问IP';
COMMENT ON COLUMN "fe_note_record"."record_type" IS '记录类型(1-创建 2-查看 3-分享 4-下载 5-修改 6-添加权限 7-删除权限 8-更新权限 9-添加标签 10-删除标签)';
COMMENT ON COLUMN "fe_note_record"."record_info" IS '记录描述';
COMMENT ON COLUMN "fe_note_record"."user_id" IS '用户ID';

CREATE SEQUENCE IF NOT EXISTS "fe_note_share_id_seq";
-- fe_note_share
CREATE TABLE IF NOT EXISTS "fe_note_share" (
  "id" bigint DEFAULT nextval('fe_note_share_id_seq'::regclass) NOT NULL,
  "note_id" bigint NOT NULL,
  "note_share_people" character varying(255),
  "note_share_obj_type" character varying(10) DEFAULT '0'::character varying,
  "note_share_auth" character varying(10) DEFAULT '0'::character varying,
  "note_acc_app_url" character varying(500),
  "note_acc_pc_url" character varying(500),
  "share_token" character varying(64),
  "expire_time" timestamp(3) without time zone,
  "view_count" integer DEFAULT 0,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_note_share_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_share_note_id ON fe_note_share USING btree (note_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_share_tenant_id ON fe_note_share USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_share_token ON fe_note_share USING btree (share_token);
COMMENT ON TABLE "fe_note_share" IS '笔记分享表';
COMMENT ON COLUMN "fe_note_share"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_share"."note_id" IS '笔记ID';
COMMENT ON COLUMN "fe_note_share"."note_share_people" IS '分享对象(用户ID或群组ID)';
COMMENT ON COLUMN "fe_note_share"."note_share_obj_type" IS '分享对象类型(0-用户 1-群组)';
COMMENT ON COLUMN "fe_note_share"."note_share_auth" IS '分享权限(0-读 1-写 2-分享 3-下载 4-创建者)';
COMMENT ON COLUMN "fe_note_share"."note_acc_app_url" IS 'APP访问URL';
COMMENT ON COLUMN "fe_note_share"."note_acc_pc_url" IS 'PC访问URL';
COMMENT ON COLUMN "fe_note_share"."share_token" IS '分享Token(唯一)';
COMMENT ON COLUMN "fe_note_share"."expire_time" IS '过期时间';
COMMENT ON COLUMN "fe_note_share"."view_count" IS '浏览次数';

CREATE SEQUENCE IF NOT EXISTS "fe_note_total_id_seq";
-- fe_note_total
CREATE TABLE IF NOT EXISTS "fe_note_total" (
  "id" bigint DEFAULT nextval('fe_note_total_id_seq'::regclass) NOT NULL,
  "user_id" bigint NOT NULL,
  "note_content" text,
  "note_directory" character varying(500),
  "note_label" character varying(255),
  "note_title" character varying(255),
  "note_label_type" character varying(10) DEFAULT '0'::character varying,
  "note_parent_id" bigint,
  "note_sort" character varying(20),
  "note_share_user" character varying(2000),
  "create_by" bigint,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "is_top" smallint DEFAULT 0 NOT NULL,
  "is_star" smallint DEFAULT 0 NOT NULL,
  CONSTRAINT "fe_note_total_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_note_total_del_flag ON fe_note_total USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_note_total_note_parent_id ON fe_note_total USING btree (note_parent_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_total_note_title ON fe_note_total USING btree (note_title);
CREATE INDEX IF NOT EXISTS idx_fe_note_total_tenant_id ON fe_note_total USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_note_total_user_id ON fe_note_total USING btree (user_id);
COMMENT ON TABLE "fe_note_total" IS '笔记主表';
COMMENT ON COLUMN "fe_note_total"."id" IS '主键ID';
COMMENT ON COLUMN "fe_note_total"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_note_total"."note_content" IS '笔记内容(富文本/Markdown)';
COMMENT ON COLUMN "fe_note_total"."note_directory" IS '笔记目录/路径';
COMMENT ON COLUMN "fe_note_total"."note_label" IS '笔记标签(JSON数组)';
COMMENT ON COLUMN "fe_note_total"."note_title" IS '笔记标题';
COMMENT ON COLUMN "fe_note_total"."note_label_type" IS '标签类型(0-私有 1-公开)';
COMMENT ON COLUMN "fe_note_total"."note_parent_id" IS '父笔记ID(层级结构)';
COMMENT ON COLUMN "fe_note_total"."note_sort" IS '排序';
COMMENT ON COLUMN "fe_note_total"."note_share_user" IS '共享用户(JSON数组)';
COMMENT ON COLUMN "fe_note_total"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "fe_note_total"."is_top" IS '是否置顶：0-否，1-是';
COMMENT ON COLUMN "fe_note_total"."is_star" IS '是否星标：0-否，1-是';

CREATE SEQUENCE IF NOT EXISTS "seq_fe_oa_contract";
-- fe_oa_contract
CREATE TABLE IF NOT EXISTS "fe_oa_contract" (
  "id" bigint DEFAULT nextval('seq_fe_oa_contract'::regclass) NOT NULL,
  "contract_no" character varying(50),
  "contract_name" character varying(200) NOT NULL,
  "contract_type" character varying(20) DEFAULT '1'::character varying,
  "payment_type" character varying(20) DEFAULT '1'::character varying,
  "party_a" character varying(200),
  "party_b" character varying(200),
  "amount" numeric(15,2) DEFAULT 0,
  "sign_date" timestamp(3) without time zone,
  "start_date" timestamp(3) without time zone,
  "end_date" timestamp(3) without time zone,
  "status" character varying(20) DEFAULT 'draft'::character varying,
  "remark" text,
  "attachment_urls" text,
  "responsible_persons" text,
  "members" text,
  "copy_persons" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "our_party" character varying(200),
  "counterparty_contact" character varying(100),
  "counterparty_phone" character varying(30),
  "currency" character varying(10) DEFAULT 'CNY'::character varying,
  "payment_terms" character varying(200),
  "deposit_amount" numeric(15,2) DEFAULT 0,
  "warranty_months" integer DEFAULT 0,
  "seal_status" character varying(20) DEFAULT 'none'::character varying,
  "risk_level" character varying(10) DEFAULT 'low'::character varying,
  "archive_status" character varying(20) DEFAULT 'unfiled'::character varying,
  CONSTRAINT "fe_oa_contract_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_create_time ON fe_oa_contract USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_contract_end_date ON fe_oa_contract USING btree (end_date);
CREATE INDEX IF NOT EXISTS idx_contract_payment_type ON fe_oa_contract USING btree (payment_type);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_no ON fe_oa_contract USING btree (contract_no);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_party_b ON fe_oa_contract USING btree (party_b);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_status_end ON fe_oa_contract USING btree (status, end_date);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_tenant_id ON fe_oa_contract USING btree (tenant_id);
COMMENT ON TABLE "fe_oa_contract" IS 'OA合同主表';
COMMENT ON COLUMN "fe_oa_contract"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_contract"."contract_no" IS '合同编号';
COMMENT ON COLUMN "fe_oa_contract"."contract_name" IS '合同名称';
COMMENT ON COLUMN "fe_oa_contract"."contract_type" IS '合同类型: 1-正式合同 2-临时合同 3-编外合同';
COMMENT ON COLUMN "fe_oa_contract"."payment_type" IS '付款类型: 1-收款 2-付款';
COMMENT ON COLUMN "fe_oa_contract"."party_a" IS '甲方';
COMMENT ON COLUMN "fe_oa_contract"."party_b" IS '乙方';
COMMENT ON COLUMN "fe_oa_contract"."amount" IS '合同金额';
COMMENT ON COLUMN "fe_oa_contract"."sign_date" IS '签订日期';
COMMENT ON COLUMN "fe_oa_contract"."start_date" IS '开始日期';
COMMENT ON COLUMN "fe_oa_contract"."end_date" IS '到期日期';
COMMENT ON COLUMN "fe_oa_contract"."status" IS '状态: draft-草稿 active-履约中 completed-已完成 terminated-已终止';
COMMENT ON COLUMN "fe_oa_contract"."remark" IS '备注';
COMMENT ON COLUMN "fe_oa_contract"."attachment_urls" IS '附件URL列表(JSON数组)';
COMMENT ON COLUMN "fe_oa_contract"."responsible_persons" IS '负责人列表(JSON数组)';
COMMENT ON COLUMN "fe_oa_contract"."members" IS '参与人列表(JSON数组)';
COMMENT ON COLUMN "fe_oa_contract"."copy_persons" IS '抄送人列表(JSON数组)';
COMMENT ON COLUMN "fe_oa_contract"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_contract"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_contract"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_contract"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_contract"."del_flag" IS '删除标志: 0-存在 1-删除';

CREATE SEQUENCE IF NOT EXISTS "seq_fe_oa_contract_log";
-- fe_oa_contract_log
CREATE TABLE IF NOT EXISTS "fe_oa_contract_log" (
  "id" bigint DEFAULT nextval('seq_fe_oa_contract_log'::regclass) NOT NULL,
  "contract_id" bigint NOT NULL,
  "operate_type" character varying(50) NOT NULL,
  "operate_content" text,
  "operator" character varying(64),
  "operate_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_contract_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_log_contract_id ON fe_oa_contract_log USING btree (contract_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_log_tenant_id ON fe_oa_contract_log USING btree (tenant_id);
COMMENT ON TABLE "fe_oa_contract_log" IS 'OA合同变更记录表';
COMMENT ON COLUMN "fe_oa_contract_log"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_contract_log"."contract_id" IS '合同ID';
COMMENT ON COLUMN "fe_oa_contract_log"."operate_type" IS '操作类型';
COMMENT ON COLUMN "fe_oa_contract_log"."operate_content" IS '操作内容';
COMMENT ON COLUMN "fe_oa_contract_log"."operator" IS '操作人';
COMMENT ON COLUMN "fe_oa_contract_log"."operate_time" IS '操作时间';
COMMENT ON COLUMN "fe_oa_contract_log"."del_flag" IS '删除标志';

CREATE SEQUENCE IF NOT EXISTS "seq_fe_oa_contract_plan";
-- fe_oa_contract_plan
CREATE TABLE IF NOT EXISTS "fe_oa_contract_plan" (
  "id" bigint DEFAULT nextval('seq_fe_oa_contract_plan'::regclass) NOT NULL,
  "contract_id" bigint NOT NULL,
  "plan_date" timestamp(3) without time zone NOT NULL,
  "plan_amount" numeric(15,2) NOT NULL,
  "actual_amount" numeric(15,2) DEFAULT 0,
  "plan_type" character varying(20) NOT NULL,
  "status" character varying(20) DEFAULT 'pending'::character varying,
  "remark" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_contract_plan_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_contract_plan_contract_id ON fe_oa_contract_plan USING btree (contract_id);
CREATE INDEX IF NOT EXISTS idx_contract_plan_date ON fe_oa_contract_plan USING btree (plan_date);
CREATE INDEX IF NOT EXISTS idx_contract_plan_status ON fe_oa_contract_plan USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_plan_cid_status ON fe_oa_contract_plan USING btree (contract_id, status, plan_date);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_plan_tenant_id ON fe_oa_contract_plan USING btree (tenant_id);
COMMENT ON TABLE "fe_oa_contract_plan" IS 'OA合同计划表';
COMMENT ON COLUMN "fe_oa_contract_plan"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_contract_plan"."contract_id" IS '合同ID';
COMMENT ON COLUMN "fe_oa_contract_plan"."plan_date" IS '计划日期';
COMMENT ON COLUMN "fe_oa_contract_plan"."plan_amount" IS '计划金额';
COMMENT ON COLUMN "fe_oa_contract_plan"."actual_amount" IS '实际金额';
COMMENT ON COLUMN "fe_oa_contract_plan"."plan_type" IS '计划类型: receive-收款 payment-付款';
COMMENT ON COLUMN "fe_oa_contract_plan"."status" IS '状态: pending-待执行 completed-已完成 overdue-已逾期';
COMMENT ON COLUMN "fe_oa_contract_plan"."remark" IS '备注';
COMMENT ON COLUMN "fe_oa_contract_plan"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_contract_plan"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_contract_plan"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_contract_plan"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_contract_plan"."del_flag" IS '删除标志: 0-存在 1-删除';

CREATE SEQUENCE IF NOT EXISTS "seq_fe_oa_contract_seal";
-- fe_oa_contract_seal
CREATE TABLE IF NOT EXISTS "fe_oa_contract_seal" (
  "id" bigint DEFAULT nextval('seq_fe_oa_contract_seal'::regclass) NOT NULL,
  "contract_id" bigint NOT NULL,
  "seal_type" character varying(20) NOT NULL,
  "seal_name" character varying(100),
  "copies" integer DEFAULT 1,
  "purpose" character varying(300),
  "applicant" character varying(64),
  "applicant_name" character varying(100),
  "custodian" character varying(64),
  "custodian_name" character varying(100),
  "apply_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "seal_time" timestamp(3) without time zone,
  "scene_photo_url" character varying(500),
  "status" character varying(20) DEFAULT 'pending'::character varying,
  "remark" text,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_contract_seal_contract ON fe_oa_contract_seal USING btree (contract_id);

-- fe_oa_doc_sum_day
CREATE TABLE IF NOT EXISTS "fe_oa_doc_sum_day" (
  "id" character varying(64) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "dept_id" bigint,
  "dept_name" character varying(100),
  "work_date" date NOT NULL,
  "completed_work" text,
  "tomorrow_plan" text,
  "problems" text,
  "remarks" character varying(500),
  "status" smallint DEFAULT 0,
  "submit_time" timestamp(3) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp(3) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(3) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_doc_sum_day_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_del_flag ON fe_oa_doc_sum_day USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_dept_name ON fe_oa_doc_sum_day USING btree (dept_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_status ON fe_oa_doc_sum_day USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_tenant_id ON fe_oa_doc_sum_day USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_user_date ON fe_oa_doc_sum_day USING btree (user_id, work_date);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_user_name ON fe_oa_doc_sum_day USING btree (user_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_day_work_date ON fe_oa_doc_sum_day USING btree (work_date);
COMMENT ON TABLE "fe_oa_doc_sum_day" IS '日工作纪实表';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."user_name" IS '用户名';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."dept_id" IS '部门ID';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."dept_name" IS '部门名称';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."work_date" IS '工作日期';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."completed_work" IS '今日完成工作';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."tomorrow_plan" IS '明日工作计划';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."problems" IS '今日问题/心得';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."remarks" IS '备注';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."status" IS '状态(0-草稿 1-已提交)';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."submit_time" IS '提交时间';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_doc_sum_day"."update_time" IS '更新时间';

-- fe_oa_doc_sum_month
CREATE TABLE IF NOT EXISTS "fe_oa_doc_sum_month" (
  "id" character varying(64) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "dept_id" bigint,
  "dept_name" character varying(100),
  "year" integer NOT NULL,
  "month" integer NOT NULL,
  "month_start_date" date,
  "month_end_date" date,
  "completed_work" text,
  "next_month_plan" text,
  "problems" text,
  "gains" text,
  "work_hours" numeric(10,2),
  "completion_rate" integer,
  "remarks" character varying(500),
  "status" smallint DEFAULT 0,
  "submit_time" timestamp(3) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp(3) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(3) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_doc_sum_month_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_del_flag ON fe_oa_doc_sum_month USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_dept_name ON fe_oa_doc_sum_month USING btree (dept_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_status ON fe_oa_doc_sum_month USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_tenant_id ON fe_oa_doc_sum_month USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_user_name ON fe_oa_doc_sum_month USING btree (user_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_month_year_month ON fe_oa_doc_sum_month USING btree (year, month);
COMMENT ON TABLE "fe_oa_doc_sum_month" IS '月工作纪实表';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."user_name" IS '用户名';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."dept_id" IS '部门ID';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."dept_name" IS '部门名称';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."year" IS '年份';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."month" IS '月份(1-12)';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."month_start_date" IS '月开始日期';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."month_end_date" IS '月结束日期';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."completed_work" IS '本月完成工作';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."next_month_plan" IS '下月工作计划';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."problems" IS '本月问题/心得';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."gains" IS '本月收获/成长';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."work_hours" IS '工作量统计(小时)';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."completion_rate" IS '完成率(%)';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."remarks" IS '备注';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."status" IS '状态(0-草稿 1-已提交)';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."submit_time" IS '提交时间';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_doc_sum_month"."update_time" IS '更新时间';

-- fe_oa_doc_sum_quarter
CREATE TABLE IF NOT EXISTS "fe_oa_doc_sum_quarter" (
  "id" character varying(64) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "dept_id" bigint,
  "dept_name" character varying(100),
  "year" integer NOT NULL,
  "quarter" integer NOT NULL,
  "quarter_start_date" date,
  "quarter_end_date" date,
  "completed_work" text,
  "next_quarter_plan" text,
  "problems" text,
  "gains" text,
  "achievements" text,
  "work_hours" numeric(10,2),
  "completion_rate" integer,
  "self_evaluation" text,
  "remarks" character varying(500),
  "status" smallint DEFAULT 0,
  "submit_time" timestamp(3) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp(3) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(3) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_doc_sum_quarter_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_del_flag ON fe_oa_doc_sum_quarter USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_dept_name ON fe_oa_doc_sum_quarter USING btree (dept_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_status ON fe_oa_doc_sum_quarter USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_tenant_id ON fe_oa_doc_sum_quarter USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_user_name ON fe_oa_doc_sum_quarter USING btree (user_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_quarter_year_quarter ON fe_oa_doc_sum_quarter USING btree (year, quarter);
COMMENT ON TABLE "fe_oa_doc_sum_quarter" IS '季度工作纪实表';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."user_name" IS '用户名';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."dept_id" IS '部门ID';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."dept_name" IS '部门名称';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."year" IS '年份';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."quarter" IS '季度(1-4)';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."quarter_start_date" IS '季度开始日期';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."quarter_end_date" IS '季度结束日期';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."completed_work" IS '本季度完成工作';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."next_quarter_plan" IS '下季度工作计划';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."problems" IS '本季度问题/心得';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."gains" IS '本季度收获/成长';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."achievements" IS '本季度成果/业绩';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."work_hours" IS '工作量统计(小时)';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."completion_rate" IS '完成率(%)';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."self_evaluation" IS '自我评价';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."remarks" IS '备注';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."status" IS '状态(0-草稿 1-已提交)';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."submit_time" IS '提交时间';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_doc_sum_quarter"."update_time" IS '更新时间';

-- fe_oa_doc_sum_week
CREATE TABLE IF NOT EXISTS "fe_oa_doc_sum_week" (
  "id" character varying(64) NOT NULL,
  "user_id" bigint,
  "user_name" character varying(64),
  "dept_id" bigint,
  "dept_name" character varying(100),
  "year" integer NOT NULL,
  "week" integer NOT NULL,
  "week_start_date" date,
  "week_end_date" date,
  "completed_work" text,
  "next_week_plan" text,
  "problems" text,
  "gains" text,
  "remarks" character varying(500),
  "status" smallint DEFAULT 0,
  "submit_time" timestamp(3) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "create_by" character varying(64),
  "create_time" timestamp(3) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(3) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_doc_sum_week_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_del_flag ON fe_oa_doc_sum_week USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_dept_name ON fe_oa_doc_sum_week USING btree (dept_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_status ON fe_oa_doc_sum_week USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_tenant_id ON fe_oa_doc_sum_week USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_user_name ON fe_oa_doc_sum_week USING btree (user_name);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_user_year_week ON fe_oa_doc_sum_week USING btree (user_id, year, week);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_week_date ON fe_oa_doc_sum_week USING btree (week_start_date, week_end_date);
CREATE INDEX IF NOT EXISTS idx_fe_oa_doc_sum_week_year_week ON fe_oa_doc_sum_week USING btree (year, week);
COMMENT ON TABLE "fe_oa_doc_sum_week" IS '周工作纪实表';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."user_name" IS '用户名';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."dept_id" IS '部门ID';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."dept_name" IS '部门名称';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."year" IS '年份';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."week" IS '周次(1-52)';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."week_start_date" IS '周开始日期';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."week_end_date" IS '周结束日期';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."completed_work" IS '本周完成工作';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."next_week_plan" IS '下周工作计划';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."problems" IS '本周问题/心得';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."gains" IS '本周收获';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."remarks" IS '备注';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."status" IS '状态(0-草稿 1-已提交)';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."submit_time" IS '提交时间';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."del_flag" IS '删除标志(0-正常 1-删除)';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_doc_sum_week"."update_time" IS '更新时间';

-- fe_oa_form_template
CREATE TABLE IF NOT EXISTS "fe_oa_form_template" (
  "id" bigint NOT NULL,
  "template_name" character varying(200) NOT NULL,
  "template_code" character varying(50),
  "category_id" character varying(64),
  "category_name" character varying(100),
  "template_type" character varying(50),
  "description" text,
  "content" text,
  "cover_url" character varying(500),
  "use_count" integer DEFAULT 0,
  "is_recommend" character varying(1) DEFAULT '0'::character varying,
  "is_public" character varying(1) DEFAULT '0'::character varying,
  "source" character varying(20),
  "publish_status" character varying(1) DEFAULT '0'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_form_template_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_form_template_tenant_id ON fe_oa_form_template USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_form_tpl_category ON fe_oa_form_template USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_form_tpl_code ON fe_oa_form_template USING btree (template_code);
CREATE INDEX IF NOT EXISTS idx_form_tpl_del ON fe_oa_form_template USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_tpl_name ON fe_oa_form_template USING btree (template_name);
CREATE INDEX IF NOT EXISTS idx_form_tpl_public ON fe_oa_form_template USING btree (is_public, publish_status);
COMMENT ON TABLE "fe_oa_form_template" IS 'OA表单模板表';
COMMENT ON COLUMN "fe_oa_form_template"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_form_template"."template_name" IS '模板名称';
COMMENT ON COLUMN "fe_oa_form_template"."template_code" IS '模板编码';
COMMENT ON COLUMN "fe_oa_form_template"."category_id" IS '模板分类ID';
COMMENT ON COLUMN "fe_oa_form_template"."category_name" IS '模板分类名称';
COMMENT ON COLUMN "fe_oa_form_template"."template_type" IS '模板类型(workflow/form/survey)';
COMMENT ON COLUMN "fe_oa_form_template"."description" IS '模板描述';
COMMENT ON COLUMN "fe_oa_form_template"."content" IS '模板内容(JSON)';
COMMENT ON COLUMN "fe_oa_form_template"."cover_url" IS '封面图URL';
COMMENT ON COLUMN "fe_oa_form_template"."use_count" IS '使用次数';
COMMENT ON COLUMN "fe_oa_form_template"."is_recommend" IS '是否推荐(0-否,1-是)';
COMMENT ON COLUMN "fe_oa_form_template"."is_public" IS '是否公开(0-私有,1-公开)';
COMMENT ON COLUMN "fe_oa_form_template"."source" IS '模板来源(system/user/template_market)';
COMMENT ON COLUMN "fe_oa_form_template"."publish_status" IS '发布状态(0-草稿,1-已发布)';
COMMENT ON COLUMN "fe_oa_form_template"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_form_template"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_form_template"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_form_template"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_form_template"."del_flag" IS '删除标志(0-正常,1-删除)';

-- fe_oa_form_template_category
CREATE TABLE IF NOT EXISTS "fe_oa_form_template_category" (
  "id" bigint NOT NULL,
  "category_name" character varying(100) NOT NULL,
  "parent_id" character varying(64),
  "icon" character varying(200),
  "sort" integer DEFAULT 0,
  "status" character varying(1) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_form_template_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_form_template_category_tenant_id ON fe_oa_form_template_category USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_form_cat_del ON fe_oa_form_template_category USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_form_cat_parent ON fe_oa_form_template_category USING btree (parent_id);
COMMENT ON TABLE "fe_oa_form_template_category" IS 'OA表单模板分类表';
COMMENT ON COLUMN "fe_oa_form_template_category"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_form_template_category"."category_name" IS '分类名称';
COMMENT ON COLUMN "fe_oa_form_template_category"."parent_id" IS '父分类ID';
COMMENT ON COLUMN "fe_oa_form_template_category"."icon" IS '分类图标';
COMMENT ON COLUMN "fe_oa_form_template_category"."sort" IS '排序';
COMMENT ON COLUMN "fe_oa_form_template_category"."status" IS '状态(0-禁用,1-启用)';
COMMENT ON COLUMN "fe_oa_form_template_category"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_form_template_category"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_form_template_category"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_form_template_category"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_form_template_category"."del_flag" IS '删除标志(0-正常,1-删除)';

-- fe_oa_notice
CREATE TABLE IF NOT EXISTS "fe_oa_notice" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "to_user_id" character varying(64) NOT NULL,
  "content" text,
  "module_code" character varying(64),
  "function_code" character varying(64),
  "read_flag" character(1) DEFAULT '0'::bpchar,
  "read_date" timestamp(6) without time zone,
  "content_url" character varying(500),
  "app_content_url" character varying(500),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_notice_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_function_code ON fe_oa_notice USING btree (function_code);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_module_code ON fe_oa_notice USING btree (module_code);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_read_flag ON fe_oa_notice USING btree (to_user_id, read_flag);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_tenant_id ON fe_oa_notice USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_to_user ON fe_oa_notice USING btree (to_user_id);

-- fe_oa_notice_module
CREATE TABLE IF NOT EXISTS "fe_oa_notice_module" (
  "id" character varying(64) NOT NULL,
  "code" character varying(64) NOT NULL,
  "name" character varying(100),
  "type" character(1) DEFAULT '1'::bpchar,
  "sort_no" integer DEFAULT 0,
  "status" character(1) DEFAULT '1'::bpchar,
  "packup_mode" character(1) DEFAULT '1'::bpchar,
  "display_mode" character(1) DEFAULT '1'::bpchar,
  "ring" character varying(10) DEFAULT '1'::character varying,
  "option_type" character(1) NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_notice_module_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_module_tenant_id ON fe_oa_notice_module USING btree (tenant_id);

-- fe_oa_notice_options
CREATE TABLE IF NOT EXISTS "fe_oa_notice_options" (
  "id" character varying(64) NOT NULL,
  "code" character varying(64) NOT NULL,
  "name" character varying(100),
  "type" character(1) DEFAULT '1'::bpchar,
  "sort_no" integer DEFAULT 0,
  "status" character(1) DEFAULT '1'::bpchar,
  "packup_mode" character(1) DEFAULT '1'::bpchar,
  "display_mode" character(1) DEFAULT '1'::bpchar,
  "ring" character varying(10) DEFAULT '1'::character varying,
  "option_type" character(1) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_notice_options_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_options_tenant_id ON fe_oa_notice_options USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_oa_notice_options_user ON fe_oa_notice_options USING btree (user_id, option_type);

-- fe_oa_product
CREATE TABLE IF NOT EXISTS "fe_oa_product" (
  "id" bigint NOT NULL,
  "product_no" character varying(50),
  "product_name" character varying(200) NOT NULL,
  "category_id" character varying(64),
  "category_name" character varying(100),
  "spec" character varying(200),
  "unit" character varying(20),
  "price" numeric(12,2),
  "cost_price" numeric(12,2),
  "stock" integer DEFAULT 0,
  "image_url" character varying(500),
  "description" text,
  "status" character varying(1) DEFAULT '0'::character varying,
  "sort" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_product_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_product_tenant_id ON fe_oa_product USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_product_category ON fe_oa_product USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_product_del ON fe_oa_product USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_product_name ON fe_oa_product USING btree (product_name);
CREATE INDEX IF NOT EXISTS idx_product_no ON fe_oa_product USING btree (product_no);
CREATE INDEX IF NOT EXISTS idx_product_status ON fe_oa_product USING btree (status);
COMMENT ON TABLE "fe_oa_product" IS 'OA商品表';
COMMENT ON COLUMN "fe_oa_product"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_product"."product_no" IS '商品编码';
COMMENT ON COLUMN "fe_oa_product"."product_name" IS '商品名称';
COMMENT ON COLUMN "fe_oa_product"."category_id" IS '商品分类ID';
COMMENT ON COLUMN "fe_oa_product"."category_name" IS '商品分类名称';
COMMENT ON COLUMN "fe_oa_product"."spec" IS '商品规格';
COMMENT ON COLUMN "fe_oa_product"."unit" IS '单位';
COMMENT ON COLUMN "fe_oa_product"."price" IS '销售价';
COMMENT ON COLUMN "fe_oa_product"."cost_price" IS '成本价';
COMMENT ON COLUMN "fe_oa_product"."stock" IS '库存数量';
COMMENT ON COLUMN "fe_oa_product"."image_url" IS '商品主图URL';
COMMENT ON COLUMN "fe_oa_product"."description" IS '商品详情';
COMMENT ON COLUMN "fe_oa_product"."status" IS '状态(0-下架,1-上架)';
COMMENT ON COLUMN "fe_oa_product"."sort" IS '排序';
COMMENT ON COLUMN "fe_oa_product"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_product"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_product"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_product"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_product"."del_flag" IS '删除标志(0-正常,1-删除)';

-- fe_oa_product_category
CREATE TABLE IF NOT EXISTS "fe_oa_product_category" (
  "id" bigint NOT NULL,
  "category_name" character varying(100) NOT NULL,
  "parent_id" character varying(64),
  "icon" character varying(200),
  "sort" integer DEFAULT 0,
  "status" character varying(1) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_product_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_product_category_tenant_id ON fe_oa_product_category USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_product_cat_del ON fe_oa_product_category USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_product_cat_parent ON fe_oa_product_category USING btree (parent_id);
COMMENT ON TABLE "fe_oa_product_category" IS 'OA商品分类表';
COMMENT ON COLUMN "fe_oa_product_category"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_product_category"."category_name" IS '分类名称';
COMMENT ON COLUMN "fe_oa_product_category"."parent_id" IS '父分类ID';
COMMENT ON COLUMN "fe_oa_product_category"."icon" IS '分类图标';
COMMENT ON COLUMN "fe_oa_product_category"."sort" IS '排序';
COMMENT ON COLUMN "fe_oa_product_category"."status" IS '状态(0-禁用,1-启用)';
COMMENT ON COLUMN "fe_oa_product_category"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_product_category"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_product_category"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_product_category"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_product_category"."del_flag" IS '删除标志(0-正常,1-删除)';

-- fe_oa_product_order
CREATE TABLE IF NOT EXISTS "fe_oa_product_order" (
  "id" bigint NOT NULL,
  "order_no" character varying(50),
  "customer_name" character varying(100),
  "customer_phone" character varying(20),
  "customer_address" character varying(500),
  "product_id" character varying(64),
  "product_name" character varying(200),
  "quantity" integer DEFAULT 1,
  "amount" numeric(12,2),
  "status" character varying(1) DEFAULT '0'::character varying,
  "pay_method" character varying(20),
  "pay_time" timestamp(6) without time zone,
  "remark" character varying(500),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_product_order_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_product_order_tenant_id ON fe_oa_product_order USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_order_customer ON fe_oa_product_order USING btree (customer_name);
CREATE INDEX IF NOT EXISTS idx_order_del ON fe_oa_product_order USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_order_no ON fe_oa_product_order USING btree (order_no);
CREATE INDEX IF NOT EXISTS idx_order_product ON fe_oa_product_order USING btree (product_id);
CREATE INDEX IF NOT EXISTS idx_order_status ON fe_oa_product_order USING btree (status);
COMMENT ON TABLE "fe_oa_product_order" IS 'OA商品订单表';
COMMENT ON COLUMN "fe_oa_product_order"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_product_order"."order_no" IS '订单编号';
COMMENT ON COLUMN "fe_oa_product_order"."customer_name" IS '客户名称';
COMMENT ON COLUMN "fe_oa_product_order"."customer_phone" IS '客户电话';
COMMENT ON COLUMN "fe_oa_product_order"."customer_address" IS '客户地址';
COMMENT ON COLUMN "fe_oa_product_order"."product_id" IS '商品ID';
COMMENT ON COLUMN "fe_oa_product_order"."product_name" IS '商品名称';
COMMENT ON COLUMN "fe_oa_product_order"."quantity" IS '购买数量';
COMMENT ON COLUMN "fe_oa_product_order"."amount" IS '订单金额';
COMMENT ON COLUMN "fe_oa_product_order"."status" IS '订单状态(0-待支付,1-已支付,2-已发货,3-已完成,4-已取消)';
COMMENT ON COLUMN "fe_oa_product_order"."pay_method" IS '支付方式';
COMMENT ON COLUMN "fe_oa_product_order"."pay_time" IS '支付时间';
COMMENT ON COLUMN "fe_oa_product_order"."remark" IS '备注';
COMMENT ON COLUMN "fe_oa_product_order"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_product_order"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_product_order"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_product_order"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_product_order"."del_flag" IS '删除标志(0-正常,1-删除)';

-- fe_oa_product_price
CREATE TABLE IF NOT EXISTS "fe_oa_product_price" (
  "id" bigint NOT NULL,
  "product_id" character varying(64) NOT NULL,
  "price_type" character varying(20),
  "price_type_name" character varying(50),
  "price" numeric(12,2) NOT NULL,
  "min_quantity" integer DEFAULT 1,
  "effective_date" timestamp(6) without time zone,
  "expire_date" timestamp(6) without time zone,
  "status" character varying(1) DEFAULT '1'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_oa_product_price_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_oa_product_price_tenant_id ON fe_oa_product_price USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_price_del ON fe_oa_product_price USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_price_product ON fe_oa_product_price USING btree (product_id);
CREATE INDEX IF NOT EXISTS idx_price_type ON fe_oa_product_price USING btree (price_type);
COMMENT ON TABLE "fe_oa_product_price" IS 'OA商品价格表';
COMMENT ON COLUMN "fe_oa_product_price"."id" IS '主键ID';
COMMENT ON COLUMN "fe_oa_product_price"."product_id" IS '商品ID';
COMMENT ON COLUMN "fe_oa_product_price"."price_type" IS '价格类型(member/vip/wholesale/retail)';
COMMENT ON COLUMN "fe_oa_product_price"."price_type_name" IS '价格类型名称';
COMMENT ON COLUMN "fe_oa_product_price"."price" IS '价格';
COMMENT ON COLUMN "fe_oa_product_price"."min_quantity" IS '最低购买数量';
COMMENT ON COLUMN "fe_oa_product_price"."effective_date" IS '生效日期';
COMMENT ON COLUMN "fe_oa_product_price"."expire_date" IS '失效日期';
COMMENT ON COLUMN "fe_oa_product_price"."status" IS '状态(0-禁用,1-启用)';
COMMENT ON COLUMN "fe_oa_product_price"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_oa_product_price"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_oa_product_price"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_oa_product_price"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_oa_product_price"."del_flag" IS '删除标志(0-正常,1-删除)';

CREATE SEQUENCE IF NOT EXISTS "fe_office_pdf_conversion_id_seq";
-- fe_office_pdf_conversion
CREATE TABLE IF NOT EXISTS "fe_office_pdf_conversion" (
  "id" bigint DEFAULT nextval('fe_office_pdf_conversion_id_seq'::regclass) NOT NULL,
  "task_id" character varying(64) NOT NULL,
  "source_file_id" bigint,
  "source_file_name" character varying(255),
  "source_file_url" character varying(500),
  "target_file_url" character varying(500),
  "target_local_path" character varying(500),
  "conversion_status" character varying(20) DEFAULT 'pending'::character varying,
  "page_count" integer,
  "file_size" bigint,
  "thumbnail_url" character varying(500),
  "error_msg" character varying(500),
  "user_id" bigint,
  "tenant_code" character varying(20),
  "del_flag" character varying(1) DEFAULT '0'::character varying,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "expire_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_office_pdf_conversion_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_conversion_tenant_id ON fe_office_pdf_conversion USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_create_time ON fe_office_pdf_conversion USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_expire ON fe_office_pdf_conversion USING btree (expire_time);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_file ON fe_office_pdf_conversion USING btree (source_file_id);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_status ON fe_office_pdf_conversion USING btree (conversion_status);
CREATE INDEX IF NOT EXISTS idx_fe_office_pdf_task ON fe_office_pdf_conversion USING btree (task_id);
COMMENT ON TABLE "fe_office_pdf_conversion" IS 'PDF转换记录表';
COMMENT ON COLUMN "fe_office_pdf_conversion"."id" IS '主键ID';
COMMENT ON COLUMN "fe_office_pdf_conversion"."task_id" IS '任务ID(UUID)';
COMMENT ON COLUMN "fe_office_pdf_conversion"."source_file_id" IS '源文件ID';
COMMENT ON COLUMN "fe_office_pdf_conversion"."source_file_name" IS '源文件名';
COMMENT ON COLUMN "fe_office_pdf_conversion"."source_file_url" IS '源文件URL';
COMMENT ON COLUMN "fe_office_pdf_conversion"."target_file_url" IS '目标文件URL(PDF)';
COMMENT ON COLUMN "fe_office_pdf_conversion"."target_local_path" IS '目标本地路径';
COMMENT ON COLUMN "fe_office_pdf_conversion"."conversion_status" IS '转换状态: pending-待处理, converting-转换中, completed-已完成, failed-失败';
COMMENT ON COLUMN "fe_office_pdf_conversion"."page_count" IS 'PDF页数';
COMMENT ON COLUMN "fe_office_pdf_conversion"."file_size" IS '文件大小(字节)';
COMMENT ON COLUMN "fe_office_pdf_conversion"."thumbnail_url" IS '缩略图URL';
COMMENT ON COLUMN "fe_office_pdf_conversion"."error_msg" IS '错误信息';
COMMENT ON COLUMN "fe_office_pdf_conversion"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_office_pdf_conversion"."tenant_code" IS '租户编码';
COMMENT ON COLUMN "fe_office_pdf_conversion"."del_flag" IS '删除标志: 0-未删除, 1-已删除';
COMMENT ON COLUMN "fe_office_pdf_conversion"."create_by" IS '创建者';
COMMENT ON COLUMN "fe_office_pdf_conversion"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_office_pdf_conversion"."update_by" IS '更新者';
COMMENT ON COLUMN "fe_office_pdf_conversion"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_office_pdf_conversion"."expire_time" IS '过期时间';

-- fe_online_form
CREATE TABLE IF NOT EXISTS "fe_online_form" (
  "id" bigint NOT NULL,
  "form_name" character varying(200) DEFAULT ''::character varying NOT NULL,
  "form_url" character varying(500) DEFAULT ''::character varying,
  "form_type" character varying(50) DEFAULT 'normal'::character varying,
  "permission_type" character varying(50) DEFAULT 'private'::character varying,
  "view_count" integer DEFAULT 0,
  "collect_count" integer DEFAULT 0,
  "like_count" integer DEFAULT 0,
  "status" character varying(2) DEFAULT '0'::character varying,
  "remark" character varying(1000) DEFAULT ''::character varying,
  "create_dept" bigint,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone,
  "del_flag" character varying(2) DEFAULT '0'::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_online_form_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_create_by ON fe_online_form USING btree (create_by);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_create_time ON fe_online_form USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_del_flag ON fe_online_form USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_name ON fe_online_form USING btree (form_name);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_status ON fe_online_form USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_tenant_id ON fe_online_form USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_type ON fe_online_form USING btree (form_type);
COMMENT ON TABLE "fe_online_form" IS '在线表格主表';
COMMENT ON COLUMN "fe_online_form"."id" IS '主键ID';
COMMENT ON COLUMN "fe_online_form"."form_name" IS '表单名称';
COMMENT ON COLUMN "fe_online_form"."form_url" IS '表单URL';
COMMENT ON COLUMN "fe_online_form"."form_type" IS '表单类型';
COMMENT ON COLUMN "fe_online_form"."permission_type" IS '权限类型:INSIDERSONLYVIEW内部只读/INTERNALSTAFFCANBEEDITED内部编辑/OUTSIDERS_ONLY_VIEW外部只读/OUTSIDERS_STAFF_CAN_BE_EDITED外部编辑';
COMMENT ON COLUMN "fe_online_form"."view_count" IS '查看次数';
COMMENT ON COLUMN "fe_online_form"."collect_count" IS '收藏次数';
COMMENT ON COLUMN "fe_online_form"."like_count" IS '点赞次数';
COMMENT ON COLUMN "fe_online_form"."status" IS '状态(0正常/1停用)';
COMMENT ON COLUMN "fe_online_form"."remark" IS '备注';
COMMENT ON COLUMN "fe_online_form"."del_flag" IS '删除标志(0存在/1删除)';

-- fe_online_form_category
CREATE TABLE IF NOT EXISTS "fe_online_form_category" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "code" character varying(50) NOT NULL,
  "sort" integer DEFAULT 0,
  "icon" character varying(255),
  "description" character varying(500),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_online_form_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_category_sort ON fe_online_form_category USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_fe_online_form_category_tenant_id ON fe_online_form_category USING btree (tenant_id);
COMMENT ON TABLE "fe_online_form_category" IS '在线表单分类表';

CREATE SEQUENCE IF NOT EXISTS "fe_search_favorite_seq";
-- fe_search_favorite
CREATE TABLE IF NOT EXISTS "fe_search_favorite" (
  "id" bigint DEFAULT nextval('fe_search_favorite_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "keyword" character varying(200) NOT NULL,
  "name" character varying(200) NOT NULL,
  "search_type" character varying(20) DEFAULT 'all'::character varying,
  "filter_params" text DEFAULT ''::text,
  "remark" character varying(500) DEFAULT ''::character varying,
  "sort_order" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_search_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_favorite_keyword ON fe_search_favorite USING btree (keyword);
CREATE INDEX IF NOT EXISTS idx_favorite_user ON fe_search_favorite USING btree (user_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_favorite_user_id ON fe_search_favorite USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_favorite_user_keyword ON fe_search_favorite USING btree (user_id, keyword);
CREATE INDEX IF NOT EXISTS idx_fe_search_favorite_tenant_id ON fe_search_favorite USING btree (tenant_id);
COMMENT ON TABLE "fe_search_favorite" IS '搜索收藏表';
COMMENT ON COLUMN "fe_search_favorite"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_search_favorite"."keyword" IS '收藏关键词';
COMMENT ON COLUMN "fe_search_favorite"."name" IS '收藏名称（用户自定义）';
COMMENT ON COLUMN "fe_search_favorite"."search_type" IS '搜索类型：workflow=工作流，document=文档，all=全部';
COMMENT ON COLUMN "fe_search_favorite"."filter_params" IS '附加筛选条件（JSON格式）';
COMMENT ON COLUMN "fe_search_favorite"."sort_order" IS '排序值';

CREATE SEQUENCE IF NOT EXISTS "fe_search_history_seq";
-- fe_search_history
CREATE TABLE IF NOT EXISTS "fe_search_history" (
  "id" bigint DEFAULT nextval('fe_search_history_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "keyword" character varying(200) NOT NULL,
  "search_type" character varying(20) DEFAULT 'all'::character varying,
  "source_module" character varying(50) DEFAULT 'global_search'::character varying,
  "result_count" integer DEFAULT 0,
  "click_count" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_search_history_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_search_history_tenant_id ON fe_search_history USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_history_create_time ON fe_search_history USING btree (create_time DESC);
CREATE INDEX IF NOT EXISTS idx_history_keyword ON fe_search_history USING btree (keyword);
CREATE INDEX IF NOT EXISTS idx_history_trgm ON fe_search_history USING gin (keyword gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_history_user_id ON fe_search_history USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_history_user_time ON fe_search_history USING btree (user_id, create_time DESC);
COMMENT ON TABLE "fe_search_history" IS '搜索历史记录表';
COMMENT ON COLUMN "fe_search_history"."id" IS '主键ID';
COMMENT ON COLUMN "fe_search_history"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_search_history"."keyword" IS '搜索关键词';
COMMENT ON COLUMN "fe_search_history"."search_type" IS '搜索类型：workflow=工作流，document=文档，all=全部';
COMMENT ON COLUMN "fe_search_history"."source_module" IS '搜索来源模块';
COMMENT ON COLUMN "fe_search_history"."result_count" IS '搜索结果数量';
COMMENT ON COLUMN "fe_search_history"."click_count" IS '点击次数';

-- fe_template_category
CREATE TABLE IF NOT EXISTS "fe_template_category" (
  "id" bigint NOT NULL,
  "name" character varying(100) NOT NULL,
  "code" character varying(50) NOT NULL,
  "description" character varying(500),
  "icon" character varying(255),
  "sort" integer DEFAULT 0,
  "template_count" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_template_category_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_template_category_sort ON fe_template_category USING btree (sort);
CREATE INDEX IF NOT EXISTS idx_fe_template_category_tenant_id ON fe_template_category USING btree (tenant_id);
COMMENT ON TABLE "fe_template_category" IS '模板分类表';

CREATE SEQUENCE IF NOT EXISTS "fe_user_browse_id_seq";
-- fe_user_browse
CREATE TABLE IF NOT EXISTS "fe_user_browse" (
  "id" bigint DEFAULT nextval('fe_user_browse_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "browse_type" character varying(20) NOT NULL,
  "browse_id" bigint NOT NULL,
  "browse_time" timestamp(6) without time zone DEFAULT now() NOT NULL,
  "ip_address" character varying(64),
  "device_type" character varying(32),
  "user_agent" character varying(500),
  "browse_duration" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT now(),
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT now(),
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_browse_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_browse_del ON fe_user_browse USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_browse_type ON fe_user_browse USING btree (browse_type, browse_id);
CREATE INDEX IF NOT EXISTS idx_fe_browse_user ON fe_user_browse USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_fe_browse_user_time ON fe_user_browse USING btree (user_id, browse_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_user_browse_tenant_id ON fe_user_browse USING btree (tenant_id);
COMMENT ON TABLE "fe_user_browse" IS '用户浏览足迹表';
COMMENT ON COLUMN "fe_user_browse"."browse_type" IS '浏览类型: file-文件, folder-文件夹, library-知识库';
COMMENT ON COLUMN "fe_user_browse"."browse_id" IS '被浏览的对象ID';
COMMENT ON COLUMN "fe_user_browse"."browse_time" IS '浏览时间';
COMMENT ON COLUMN "fe_user_browse"."ip_address" IS '访问者IP地址';
COMMENT ON COLUMN "fe_user_browse"."device_type" IS '设备类型: pc-电脑, mobile-手机, tablet-平板';
COMMENT ON COLUMN "fe_user_browse"."user_agent" IS '浏览器UserAgent信息';
COMMENT ON COLUMN "fe_user_browse"."browse_duration" IS '浏览时长(秒)';

-- fe_user_favorite
CREATE TABLE IF NOT EXISTS "fe_user_favorite" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "favorite_user_id" character varying(64) NOT NULL,
  "favorite_user_name" character varying(100),
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_user_favorite_del_flag ON fe_user_favorite USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_user_favorite_tenant_id ON fe_user_favorite USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_user_favorite_user_id ON fe_user_favorite USING btree (user_id);
COMMENT ON TABLE "fe_user_favorite" IS '用户收藏用户表';

CREATE SEQUENCE IF NOT EXISTS "fe_user_follow_id_seq";
-- fe_user_follow
CREATE TABLE IF NOT EXISTS "fe_user_follow" (
  "id" bigint DEFAULT nextval('fe_user_follow_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "follow_type" character varying(20) NOT NULL,
  "follow_id" character varying(64) NOT NULL,
  "follow_count" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_follow_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_follow_del ON fe_user_follow USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_follow_id ON fe_user_follow USING btree (follow_id);
CREATE INDEX IF NOT EXISTS idx_fe_follow_target ON fe_user_follow USING btree (follow_id, follow_type);
CREATE INDEX IF NOT EXISTS idx_fe_follow_type ON fe_user_follow USING btree (follow_type);
CREATE INDEX IF NOT EXISTS idx_fe_follow_user_id ON fe_user_follow USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_fe_follow_user_type ON fe_user_follow USING btree (user_id, follow_type);
CREATE INDEX IF NOT EXISTS idx_fe_user_follow_tenant_id ON fe_user_follow USING btree (tenant_id);
COMMENT ON TABLE "fe_user_follow" IS '用户关注表';
COMMENT ON COLUMN "fe_user_follow"."follow_type" IS '1:关注用户 2:关注文件 3:关注文库';
COMMENT ON COLUMN "fe_user_follow"."follow_id" IS '被关注的用户/文件/文库ID';
COMMENT ON COLUMN "fe_user_follow"."follow_count" IS '粉丝数量';

-- fe_user_group
CREATE TABLE IF NOT EXISTS "fe_user_group" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "group_name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "parent_id" character varying(64) DEFAULT '0'::character varying,
  "sort_order" integer DEFAULT 0,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_group_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_del_flag ON fe_user_group USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_tenant_id ON fe_user_group USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_user_id ON fe_user_group USING btree (user_id);
COMMENT ON TABLE "fe_user_group" IS '用户收藏分组表';
COMMENT ON COLUMN "fe_user_group"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_user_group"."group_name" IS '分组名称';
COMMENT ON COLUMN "fe_user_group"."parent_id" IS '父分组ID';

-- fe_user_group_user
CREATE TABLE IF NOT EXISTS "fe_user_group_user" (
  "id" bigint NOT NULL,
  "group_id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_group_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_user_group_id ON fe_user_group_user USING btree (group_id);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_user_tenant_id ON fe_user_group_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_user_group_user_user_id ON fe_user_group_user USING btree (user_id);
COMMENT ON TABLE "fe_user_group_user" IS '用户分组关联表';

-- fe_user_often
CREATE TABLE IF NOT EXISTS "fe_user_often" (
  "id" bigint NOT NULL,
  "user_id" character varying(64) NOT NULL,
  "often_user_id" character varying(64) NOT NULL,
  "often_user_name" character varying(100),
  "use_count" integer DEFAULT 1,
  "last_use_time" timestamp(6) without time zone,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone,
  "del_flag" character(1) DEFAULT '0'::bpchar,
  "tenant_code" character varying(12) DEFAULT ''::character varying,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_user_often_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_user_often_tenant_id ON fe_user_often USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_user_often_use_count ON fe_user_often USING btree (use_count DESC);
CREATE INDEX IF NOT EXISTS idx_fe_user_often_user_id ON fe_user_often USING btree (user_id);
COMMENT ON TABLE "fe_user_often" IS '用户常用联系人表';
COMMENT ON COLUMN "fe_user_often"."use_count" IS '使用次数';
COMMENT ON COLUMN "fe_user_often"."last_use_time" IS '最后使用时间';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_attachment_id_seq";
-- fe_wf_attachment
CREATE TABLE IF NOT EXISTS "fe_wf_attachment" (
  "id" bigint DEFAULT nextval('fe_wf_attachment_id_seq'::regclass) NOT NULL,
  "file_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "item_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "login_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "file_name" character varying(256) DEFAULT ''::character varying NOT NULL,
  "file_url" character varying(512) DEFAULT ''::character varying NOT NULL,
  "file_size" integer DEFAULT 0 NOT NULL,
  "upload_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_attachment_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_att_inst ON fe_wf_attachment USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_att_step ON fe_wf_attachment USING btree (step_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_attachment_tenant_id ON fe_wf_attachment USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_attachment" IS '流程附件表';

-- fe_wf_button_config
CREATE TABLE IF NOT EXISTS "fe_wf_button_config" (
  "id" bigint NOT NULL,
  "button_id" bigint,
  "definition_id" character varying(128),
  "step_id" bigint,
  "proc_id" character varying(128),
  "button_type" character varying(64),
  "button_code" character varying(128),
  "button_name" character varying(256),
  "button_icon" character varying(256),
  "button_color" character varying(64),
  "button_action" character varying(256),
  "action_params" text,
  "is_visible" integer,
  "is_enabled" integer,
  "sort_order" integer,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  "config" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_button_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_button_config_defid ON fe_wf_button_config USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_button_config_tenant_id ON fe_wf_button_config USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_category_id_seq";
-- fe_wf_category
CREATE TABLE IF NOT EXISTS "fe_wf_category" (
  "id" bigint DEFAULT nextval('fe_wf_category_id_seq'::regclass) NOT NULL,
  "category_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "parent_id" character varying(64),
  "category_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "category_code" character varying(64),
  "sort" integer DEFAULT 0,
  "icon" character varying(128),
  "color" character varying(32),
  "description" character varying(512),
  "status" integer DEFAULT 1,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "category_type" integer DEFAULT 1,
  "remark" character varying(500),
  CONSTRAINT "fe_wf_category_pkey" PRIMARY KEY ("id")
);
COMMENT ON TABLE "fe_wf_category" IS '流程分类表';
COMMENT ON COLUMN "fe_wf_category"."category_id" IS '分类ID';
COMMENT ON COLUMN "fe_wf_category"."parent_id" IS '父分类ID';
COMMENT ON COLUMN "fe_wf_category"."category_name" IS '分类名称';
COMMENT ON COLUMN "fe_wf_category"."category_code" IS '分类编码';

-- fe_wf_cc
CREATE TABLE IF NOT EXISTS "fe_wf_cc" (
  "id" bigint NOT NULL,
  "cc_id" character varying(128),
  "inst_id" character varying(128),
  "step_inst_id" character varying(128),
  "task_id" character varying(128),
  "proc_id" character varying(128),
  "proc_name" character varying(256),
  "step_name" character varying(256),
  "starter_id" character varying(128),
  "starter_name" character varying(256),
  "start_time" timestamp(6) without time zone,
  "title" character varying(512),
  "urgency" character varying(32),
  "cc_user_id" character varying(128),
  "cc_user_name" character varying(256),
  "cc_time" timestamp(6) without time zone,
  "read_status" integer,
  "read_time" timestamp(6) without time zone,
  "tenant_id" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_cc_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_cc_instid ON fe_wf_cc USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_cc_userid ON fe_wf_cc USING btree (cc_user_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_comment_id_seq";
-- fe_wf_comment
CREATE TABLE IF NOT EXISTS "fe_wf_comment" (
  "id" bigint DEFAULT nextval('fe_wf_comment_id_seq'::regclass) NOT NULL,
  "comment_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "pid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "idx" integer DEFAULT 0 NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "content" text DEFAULT ''::text NOT NULL,
  "login_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "post_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_comment_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_comment_inst ON fe_wf_comment USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_comment_step ON fe_wf_comment USING btree (step_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_comment_tenant_id ON fe_wf_comment USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_comment" IS '流程评论表';

-- fe_wf_condition_expr
CREATE TABLE IF NOT EXISTS "fe_wf_condition_expr" (
  "id" bigint NOT NULL,
  "definition_id" character varying(128),
  "step_id" character varying(128),
  "source_step_id" character varying(128),
  "target_step_id" character varying(128),
  "flow_sequence" integer,
  "expression_type" character varying(64),
  "expression_content" text,
  "expression_desc" character varying(1000),
  "priority" integer,
  "is_default" integer,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_condition_expr_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_condition_expr_defid ON fe_wf_condition_expr USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_condition_expr_tenant_id ON fe_wf_condition_expr USING btree (tenant_id);

-- fe_wf_data_operation
CREATE TABLE IF NOT EXISTS "fe_wf_data_operation" (
  "id" bigint NOT NULL,
  "definition_id" character varying(128),
  "step_id" character varying(128),
  "proc_id" character varying(128),
  "operation_name" character varying(256),
  "operation_type" character varying(64),
  "table_name" character varying(128),
  "field_name" character varying(128),
  "operation_value" text,
  "value_type" character varying(32),
  "trigger_timing" character varying(32),
  "condition_expression" text,
  "sql_content" text,
  "api_endpoint" character varying(512),
  "api_method" character varying(16),
  "api_headers" text,
  "api_body" text,
  "is_enabled" boolean DEFAULT true,
  "sort_order" integer,
  "extra_config" text,
  "remark" character varying(1000),
  "create_by" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_data_operation_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_data_operation_defid ON fe_wf_data_operation USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_data_operation_tenant_id ON fe_wf_data_operation USING btree (tenant_id);

-- fe_wf_draft
CREATE TABLE IF NOT EXISTS "fe_wf_draft" (
  "id" bigint NOT NULL,
  "draft_id" character varying(128),
  "proc_key" character varying(128),
  "proc_id" character varying(128),
  "proc_name" character varying(256),
  "title" character varying(512),
  "form_data" text,
  "starter" character varying(128),
  "urgency" character varying(32),
  "business_type" character varying(64),
  "business_key" character varying(128),
  "extend_data" text,
  "tenant_id" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_draft_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_draft_draftid ON fe_wf_draft USING btree (draft_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_draft_starter ON fe_wf_draft USING btree (starter);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_end_event_cc_id_seq";
-- fe_wf_end_event_cc
CREATE TABLE IF NOT EXISTS "fe_wf_end_event_cc" (
  "id" bigint DEFAULT nextval('fe_wf_end_event_cc_id_seq'::regclass) NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_user_name" character varying(128),
  "operator" character varying(64),
  "opinion" character varying(1024),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_end_event_cc_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_end_cc_proc_id ON fe_wf_end_event_cc USING btree (proc_id);
CREATE INDEX IF NOT EXISTS idx_fe_end_cc_user_id ON fe_wf_end_event_cc USING btree (cc_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_end_event_cc_tenant_id ON fe_wf_end_event_cc USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_end_event_cc" IS 'process end event cc config - cc on flow end';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_favorite_id_seq";
-- fe_wf_favorite
CREATE TABLE IF NOT EXISTS "fe_wf_favorite" (
  "id" bigint DEFAULT nextval('fe_wf_favorite_id_seq'::regclass) NOT NULL,
  "favorite_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "favorite_type" character varying(32) DEFAULT ''::character varying NOT NULL,
  "proc_key" character varying(255),
  "proc_id" character varying(64),
  "proc_name" character varying(255),
  "inst_id" character varying(64),
  "inst_name" character varying(255),
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(128),
  "folder_name" character varying(64) DEFAULT '默认收藏夹'::character varying,
  "status" character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
  "favorite_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "remove_time" timestamp(6) without time zone,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 0,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fav_del ON fe_wf_favorite USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fav_folder ON fe_wf_favorite USING btree (folder_name);
CREATE INDEX IF NOT EXISTS idx_fav_inst ON fe_wf_favorite USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fav_proc_key ON fe_wf_favorite USING btree (proc_key);
CREATE INDEX IF NOT EXISTS idx_fav_status ON fe_wf_favorite USING btree (status);
CREATE INDEX IF NOT EXISTS idx_fav_type ON fe_wf_favorite USING btree (favorite_type);
CREATE INDEX IF NOT EXISTS idx_fav_user ON fe_wf_favorite USING btree (user_id);
COMMENT ON TABLE "fe_wf_favorite" IS '流程收藏表';
COMMENT ON COLUMN "fe_wf_favorite"."favorite_type" IS '收藏类型: PROCESS_DEF-流程定义, PROCESS_INST-流程实例';

-- fe_wf_form_design
CREATE TABLE IF NOT EXISTS "fe_wf_form_design" (
  "id" bigint NOT NULL,
  "name" character varying(256),
  "code" character varying(128),
  "version" integer,
  "json" text,
  "status" integer,
  "description" character varying(1000),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  CONSTRAINT "fe_wf_form_design_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_design_code ON fe_wf_form_design USING btree (code);

-- fe_wf_form_field_link
CREATE TABLE IF NOT EXISTS "fe_wf_form_field_link" (
  "link_id" bigint DEFAULT 0 NOT NULL,
  "definition_id" character varying(128),
  "step_id" bigint,
  "proc_id" character varying(128),
  "form_id" character varying(128),
  "field_name" character varying(256),
  "field_label" character varying(256),
  "field_type" character varying(64),
  "attribute_name" character varying(256),
  "attribute_value" text,
  "link_type" character varying(64),
  "link_expression" text,
  "is_visible" integer,
  "is_editable" integer,
  "is_required" integer,
  "validation_rule" text,
  "default_value" text,
  "placeholder" character varying(256),
  "tooltip" character varying(1000),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_form_field_link_pkey" PRIMARY KEY ("link_id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_field_link_defid ON fe_wf_form_field_link USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_field_link_tenant_id ON fe_wf_form_field_link USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_form_macro_id_seq";
-- fe_wf_form_macro
CREATE TABLE IF NOT EXISTS "fe_wf_form_macro" (
  "id" bigint DEFAULT nextval('fe_wf_form_macro_id_seq'::regclass) NOT NULL,
  "macro_id" character varying(64) NOT NULL,
  "name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "type" character varying(32) DEFAULT 'text'::character varying NOT NULL,
  "formula" text,
  "config_json" text,
  "preview_html" text,
  "status" smallint DEFAULT 1 NOT NULL,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_form_macro_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_macro_status ON fe_wf_form_macro USING btree (status, del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_macro_tenant_id ON fe_wf_form_macro USING btree (tenant_id);

-- fe_wf_form_version
CREATE TABLE IF NOT EXISTS "fe_wf_form_version" (
  "id" bigint NOT NULL,
  "form_id" bigint,
  "version" integer,
  "json" text,
  "version_note" character varying(1000),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_form_version_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_version_formid ON fe_wf_form_version USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_form_version_tenant_id ON fe_wf_form_version USING btree (tenant_id);

-- fe_wf_forward_record
CREATE TABLE IF NOT EXISTS "fe_wf_forward_record" (
  "id" bigint NOT NULL,
  "forward_record_id" character varying(128),
  "inst_id" character varying(128),
  "proc_key" character varying(128),
  "step_id" character varying(128),
  "step_name" character varying(256),
  "task_id" character varying(128),
  "from_user_id" character varying(128),
  "from_user_name" character varying(256),
  "from_dept_name" character varying(256),
  "to_user_id" character varying(128),
  "to_user_name" character varying(256),
  "to_dept_name" character varying(256),
  "forward_user_id" character varying(128),
  "forward_user_name" character varying(256),
  "forward_time" timestamp(6) without time zone,
  "forward_opinion" text,
  "forward_status" integer,
  "handle_time" timestamp(6) without time zone,
  "handle_result" character varying(256),
  "keep_original_permission" integer,
  "original_can_handle" integer,
  "new_task_id" character varying(128),
  "forward_level" integer,
  "parent_forward_id" character varying(128),
  "variables_snapshot" text,
  "notify_status" integer,
  "remark" character varying(1000),
  "del_flag" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_forward_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_forward_record_instid ON fe_wf_forward_record USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_forward_record_tenant_id ON fe_wf_forward_record USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_guide_config_id_seq";
-- fe_wf_guide_config
CREATE TABLE IF NOT EXISTS "fe_wf_guide_config" (
  "id" bigint DEFAULT nextval('fe_wf_guide_config_id_seq'::regclass) NOT NULL,
  "definition_id" character varying(64),
  "step_id" bigint,
  "proc_id" character varying(64),
  "guide_type" character varying(32),
  "title" character varying(255),
  "content" text,
  "guide_order" integer DEFAULT 0,
  "attachment_url" character varying(500),
  "trigger_condition" character varying(500),
  "guide_config" text,
  "is_enabled" integer DEFAULT 1,
  "create_by" character varying(64) DEFAULT ''::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64) DEFAULT ''::character varying,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(500) DEFAULT ''::character varying,
  "boot_create_status" character varying(8) DEFAULT '0'::character varying,
  "tradition_create_status" character varying(8) DEFAULT '0'::character varying,
  "boot_create_value" character varying(255),
  "tradition_create_value" character varying(255),
  "css" character varying(8) DEFAULT '1'::character varying,
  "tab_css" character varying(8) DEFAULT '1'::character varying,
  "background_picture" character varying(500),
  "head_setting" text,
  "tab_setting" text,
  "right_setting" text,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_guide_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_guide_config_definition_id ON fe_wf_guide_config USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_guide_config_guide_type ON fe_wf_guide_config USING btree (guide_type);
CREATE INDEX IF NOT EXISTS idx_fe_wf_guide_config_tenant_id ON fe_wf_guide_config USING btree (tenant_id);

-- fe_wf_historic_task
CREATE TABLE IF NOT EXISTS "fe_wf_historic_task" (
  "id" bigint NOT NULL,
  "historic_task_id" character varying(128),
  "inst_id" character varying(128),
  "proc_def_id" character varying(128),
  "task_definition_key" character varying(128),
  "task_name" character varying(256),
  "assignee" character varying(128),
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "delete_reason" character varying(512),
  "proc_key" character varying(128),
  "step_id" character varying(128),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_historic_task_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_hid ON fe_wf_historic_task USING btree (historic_task_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_instid ON fe_wf_historic_task USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_historic_task_tenant_id ON fe_wf_historic_task USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_back_id_seq";
-- fe_wf_inst_back
CREATE TABLE IF NOT EXISTS "fe_wf_inst_back" (
  "id" bigint DEFAULT nextval('fe_wf_inst_back_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "from_step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "from_step_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "from_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "to_step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "to_step_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "to_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "back_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "to_task_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "opinion" text,
  "back_type" integer,
  "from_user_name" character varying(64),
  "to_user_name" character varying(64),
  "create_time" timestamp(6) without time zone,
  CONSTRAINT "fe_wf_inst_back_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_back_tenant_id ON fe_wf_inst_back USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_inst_back" IS '流程实例退回表';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_cc_id_seq";
-- fe_wf_inst_cc
CREATE TABLE IF NOT EXISTS "fe_wf_inst_cc" (
  "id" bigint DEFAULT nextval('fe_wf_inst_cc_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "task_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_form_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_to_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "del_flag" integer DEFAULT 0,
  "cc_user_id" character varying(64),
  "operator" character varying(64),
  "opinion" character varying(1024),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "read_status" integer DEFAULT 0,
  "read_time" timestamp(6) without time zone,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_cc_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_cc_tenant_id ON fe_wf_inst_cc USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_inst_cc_inst_step ON fe_wf_inst_cc USING btree (inst_id, step_id);
CREATE INDEX IF NOT EXISTS idx_inst_cc_inst_user_del ON fe_wf_inst_cc USING btree (inst_id, cc_to_user_id) WHERE ((del_flag = 0) OR (del_flag IS NULL));
COMMENT ON TABLE "fe_wf_inst_cc" IS '流程实例抄送表';
COMMENT ON COLUMN "fe_wf_inst_cc"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_favorite_id_seq";
-- fe_wf_inst_favorite
CREATE TABLE IF NOT EXISTS "fe_wf_inst_favorite" (
  "id" bigint DEFAULT nextval('fe_wf_inst_favorite_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(255) DEFAULT ''::character varying NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_favorite_tenant_id ON fe_wf_inst_favorite USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_inst_fav_inst ON fe_wf_inst_favorite USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_inst_fav_user ON fe_wf_inst_favorite USING btree (user_id);
COMMENT ON TABLE "fe_wf_inst_favorite" IS '用户收藏的流程实例';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_hold_up_id_seq";
-- fe_wf_inst_hold_up
CREATE TABLE IF NOT EXISTS "fe_wf_inst_hold_up" (
  "id" bigint DEFAULT nextval('fe_wf_inst_hold_up_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "hold_up_user_id" bigint DEFAULT 0 NOT NULL,
  "hold_up_user_name" character varying(100),
  "hold_up_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "hold_up_reason" text,
  "activate_user_id" bigint,
  "activate_user_name" character varying(100),
  "activate_time" timestamp(3) without time zone,
  "activate_reason" text,
  "create_time" timestamp(3) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_hold_up_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_hold_up_activate_user_id ON fe_wf_inst_hold_up USING btree (activate_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_hold_up_del_flag ON fe_wf_inst_hold_up USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_hold_up_hold_up_user_id ON fe_wf_inst_hold_up USING btree (hold_up_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_hold_up_inst_id ON fe_wf_inst_hold_up USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_hold_up_tenant_id ON fe_wf_inst_hold_up USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_inst_hold_up" IS '流程实例挂起表';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."id" IS '主键ID';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."inst_id" IS '流程实例ID';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."hold_up_user_id" IS '挂起用户ID';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."hold_up_user_name" IS '挂起用户名称';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."hold_up_time" IS '挂起时间';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."hold_up_reason" IS '挂起原因';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."activate_user_id" IS '恢复用户ID';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."activate_user_name" IS '恢复用户名称';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."activate_time" IS '恢复时间';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."activate_reason" IS '恢复原因';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_wf_inst_hold_up"."del_flag" IS '删除标志(0-正常 1-删除)';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_info_id_seq";
-- fe_wf_inst_info
CREATE TABLE IF NOT EXISTS "fe_wf_inst_info" (
  "id" bigint DEFAULT nextval('fe_wf_inst_info_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "name" character varying(256) DEFAULT ''::character varying NOT NULL,
  "sn" character varying(64) DEFAULT ''::character varying NOT NULL,
  "start_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "starter" character varying(64) DEFAULT ''::character varying NOT NULL,
  "urgency" character varying(32) DEFAULT '普通'::character varying NOT NULL,
  "num" character varying(64) DEFAULT ''::character varying NOT NULL,
  "work_name_expression" text,
  "step_form_info" text,
  "process_name" character varying(256),
  "status" integer DEFAULT 1 NOT NULL,
  "hold_up_status" integer DEFAULT 0 NOT NULL,
  "time_out_status" integer DEFAULT 0 NOT NULL,
  "delete_status" integer DEFAULT 0 NOT NULL,
  "excel_total_address" character varying(1000),
  "excel_month_address" character varying(1000),
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_key" character varying(400) DEFAULT ''::character varying NOT NULL,
  "current_step_id" character varying(64),
  "current_step_name" character varying(128),
  "taskid" character varying(64),
  "business_key" character varying(256),
  "business_type" character varying(64),
  "tenant_id" bigint DEFAULT 0 NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "bpmn_xml_snapshot" text,
  "bpmn_xml_snapshot_hash" character varying(64),
  "proc_version" integer,
  "proc_definition_db_id" bigint,
  "snapshot_step_settings" text,
  "snapshot_form_config" text,
  "snapshot_button_config" text,
  "snapshot_participant_rules" text,
  "snapshot_timing_rules" text,
  "snapshot_guide_config" text,
  "snapshot_hash" character varying(64),
  "form_id" character varying(64) DEFAULT ''::character varying,
  "frm_ver" character varying(64) DEFAULT ''::character varying,
  "modelid" character varying(64),
  "urgency_name" character varying(32) DEFAULT '普通'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_info_form_id ON fe_wf_inst_info USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_inst_info_proc_def_db ON fe_wf_inst_info USING btree (proc_definition_db_id);
CREATE INDEX IF NOT EXISTS idx_inst_info_proc_def_db_id ON fe_wf_inst_info USING btree (proc_definition_db_id);
CREATE INDEX IF NOT EXISTS idx_inst_info_proc_key_start_time ON fe_wf_inst_info USING btree (proc_key, start_time DESC NULLS LAST, id DESC);
CREATE INDEX IF NOT EXISTS idx_inst_info_proc_version ON fe_wf_inst_info USING btree (proc_key, proc_version);
CREATE INDEX IF NOT EXISTS idx_inst_info_starter_time ON fe_wf_inst_info USING btree (starter, create_time);
CREATE INDEX IF NOT EXISTS idx_inst_info_status ON fe_wf_inst_info USING btree (status, create_time);
CREATE INDEX IF NOT EXISTS idx_inst_info_v3_modelid_version ON fe_wf_inst_info USING btree (modelid, proc_version);
CREATE INDEX IF NOT EXISTS idx_inst_proc ON fe_wf_inst_info USING btree (proc_id);
CREATE INDEX IF NOT EXISTS idx_inst_proc_key ON fe_wf_inst_info USING btree (proc_key);
CREATE INDEX IF NOT EXISTS idx_inst_starter ON fe_wf_inst_info USING btree (starter);
COMMENT ON TABLE "fe_wf_inst_info" IS '流程实例表';
COMMENT ON COLUMN "fe_wf_inst_info"."inst_id" IS '实例ID';
COMMENT ON COLUMN "fe_wf_inst_info"."status" IS '实例状态: 1-申请, 2-执行中, 3-已办结';
COMMENT ON COLUMN "fe_wf_inst_info"."hold_up_status" IS '挂起状态: 0-未挂起, 1-已挂起';
COMMENT ON COLUMN "fe_wf_inst_info"."bpmn_xml_snapshot" IS '流程启动时的 BPMN XML 快照。详情页解析步骤时优先读取此字段，避免被后续修改的流程图影响。NULL 时回退读取 fe_wf_model 当前版本。';
COMMENT ON COLUMN "fe_wf_inst_info"."proc_version" IS '启动时引用的流程版本号';
COMMENT ON COLUMN "fe_wf_inst_info"."proc_definition_db_id" IS '启动时引用的 fe_wf_process_definition.id';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_step_settings" IS '【v3.0】启动时刻的 stepSetting JSONB 副本；运行中实例只读此列，与 fe_wf_step_setting_v3 完全解耦';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_form_config" IS '启动时 form_config 的 JSON 快照';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_button_config" IS '启动时 button_config 的 JSON 快照';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_participant_rules" IS '启动时 人员规则 的 JSON 快照';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_timing_rules" IS '启动时 定时规则 的 JSON 快照';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_guide_config" IS '启动时 引导配置 的 JSON 快照';
COMMENT ON COLUMN "fe_wf_inst_info"."snapshot_hash" IS '本实例启动时的快照 SHA-256';
COMMENT ON COLUMN "fe_wf_inst_info"."form_id" IS '表单ID (对应 form_design.id 的字符串形式)';
COMMENT ON COLUMN "fe_wf_inst_info"."frm_ver" IS '表单版本号 (创建实例时锁定的表单版本)';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_step_id_seq";
-- fe_wf_inst_step
CREATE TABLE IF NOT EXISTS "fe_wf_inst_step" (
  "id" bigint DEFAULT nextval('fe_wf_inst_step_id_seq'::regclass) NOT NULL,
  "step_instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "sort_no" integer DEFAULT 1 NOT NULL,
  "receive_time" timestamp(6) without time zone,
  "deal_time" timestamp(6) without time zone,
  "deal_user" character varying(64),
  "del_flag" integer DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_step_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_step_tenant_id ON fe_wf_inst_step USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_inst_step_del ON fe_wf_inst_step USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_inst_step_inst ON fe_wf_inst_step USING btree (inst_id);
COMMENT ON TABLE "fe_wf_inst_step" IS '流程实例步骤表';

-- fe_wf_inst_subscribe
CREATE TABLE IF NOT EXISTS "fe_wf_inst_subscribe" (
  "id" bigint NOT NULL,
  "inst_id" character varying(128),
  "user_id" character varying(128),
  "subscribe_type" character varying(32),
  "subscribe_time" timestamp(6) without time zone,
  "expire_time" timestamp(6) without time zone,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_inst_subscribe_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_subscribe_instid ON fe_wf_inst_subscribe USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_subscribe_tenant_id ON fe_wf_inst_subscribe USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_subscribe_userid ON fe_wf_inst_subscribe USING btree (user_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_inst_urge_id_seq";
-- fe_wf_inst_urge
CREATE TABLE IF NOT EXISTS "fe_wf_inst_urge" (
  "id" bigint DEFAULT nextval('fe_wf_inst_urge_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "from_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "to_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "urge_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "task_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "from_user_name" character varying(100),
  "to_user_name" character varying(100),
  "user_ids" character varying(500),
  "message" text,
  "operator" character varying(64),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "create_time" timestamp(6) without time zone,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_inst_urge_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_urge_inst_id ON fe_wf_inst_urge USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_urge_tenant_id ON fe_wf_inst_urge USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_inst_urge_to_user_id ON fe_wf_inst_urge USING btree (to_user_id);
COMMENT ON TABLE "fe_wf_inst_urge" IS '流程实例催办表';
COMMENT ON COLUMN "fe_wf_inst_urge"."inst_id" IS '流程实例ID';
COMMENT ON COLUMN "fe_wf_inst_urge"."step_id" IS '步骤定义Key';
COMMENT ON COLUMN "fe_wf_inst_urge"."step_name" IS '步骤名称';
COMMENT ON COLUMN "fe_wf_inst_urge"."from_user_id" IS '发起催办的用户ID';
COMMENT ON COLUMN "fe_wf_inst_urge"."to_user_id" IS '被催办的用户ID';
COMMENT ON COLUMN "fe_wf_inst_urge"."urge_time" IS '催办时间';
COMMENT ON COLUMN "fe_wf_inst_urge"."task_id" IS 'Flowable任务ID';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_instance_participant_id_seq";
-- fe_wf_instance_participant
CREATE TABLE IF NOT EXISTS "fe_wf_instance_participant" (
  "id" bigint DEFAULT nextval('fe_wf_instance_participant_id_seq'::regclass) NOT NULL,
  "instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "participant_type" character varying(32),
  "participant_role" character varying(32),
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_instance_participant_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instance_participant_tenant_id ON fe_wf_instance_participant USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_part_del ON fe_wf_instance_participant USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_part_inst ON fe_wf_instance_participant USING btree (instance_id);
CREATE INDEX IF NOT EXISTS idx_part_user ON fe_wf_instance_participant USING btree (user_id);
COMMENT ON TABLE "fe_wf_instance_participant" IS '流程实例参与者表';

-- fe_wf_instinfo_ueditor
CREATE TABLE IF NOT EXISTS "fe_wf_instinfo_ueditor" (
  "id" bigint NOT NULL,
  "inst_id" character varying(128),
  "object_id" character varying(128),
  "main_key_id" character varying(128),
  "editor_type" character varying(64),
  "content" text,
  "version" integer,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_instinfo_ueditor_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_instid ON fe_wf_instinfo_ueditor USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_objid ON fe_wf_instinfo_ueditor USING btree (object_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_tenant_id ON fe_wf_instinfo_ueditor USING btree (tenant_id);

-- fe_wf_instinfo_ueditor_log
CREATE TABLE IF NOT EXISTS "fe_wf_instinfo_ueditor_log" (
  "id" bigint NOT NULL,
  "inst_id" character varying(128),
  "template_id" character varying(128),
  "operation_type" character varying(32),
  "operator" character varying(128),
  "operate_time" timestamp(6) without time zone,
  "ip_address" character varying(64),
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_instinfo_ueditor_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_log_instid ON fe_wf_instinfo_ueditor_log USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_log_tenant_id ON fe_wf_instinfo_ueditor_log USING btree (tenant_id);

-- fe_wf_instinfo_ueditor_stamp
CREATE TABLE IF NOT EXISTS "fe_wf_instinfo_ueditor_stamp" (
  "id" bigint NOT NULL,
  "inst_id" character varying(128),
  "step_id" character varying(128),
  "object_id" character varying(128),
  "main_key_id" character varying(128),
  "stamp_type" character varying(64),
  "stamp_url" character varying(512),
  "position_x" double precision,
  "position_y" double precision,
  "width" double precision,
  "height" double precision,
  "rotation" double precision,
  "signer" character varying(128),
  "sign_time" timestamp(6) without time zone,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_instinfo_ueditor_stamp_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_stamp_instid ON fe_wf_instinfo_ueditor_stamp USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_instinfo_ueditor_stamp_tenant_id ON fe_wf_instinfo_ueditor_stamp USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_ledger_column_id_seq";
-- fe_wf_ledger_column
CREATE TABLE IF NOT EXISTS "fe_wf_ledger_column" (
  "id" bigint DEFAULT nextval('fe_wf_ledger_column_id_seq'::regclass) NOT NULL,
  "column_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "config_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "field_name" character varying(128),
  "column_title" character varying(255),
  "column_width" integer DEFAULT 100,
  "align" character varying(20) DEFAULT 'left'::character varying,
  "sortable" integer DEFAULT 0,
  "searchable" integer DEFAULT 0,
  "formatter" text,
  "source_step_id" character varying(64),
  "source_form_id" character varying(64),
  "source_form_version" integer DEFAULT 1,
  "source_field_id" character varying(64),
  "data_source" character varying(32) DEFAULT 'flow_property'::character varying,
  "sort_no" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_ledger_column_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_column_config_id ON fe_wf_ledger_column USING btree (config_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_column_del_flag ON fe_wf_ledger_column USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_column_tenant_id ON fe_wf_ledger_column USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_ledger_column" IS '台账列配置表';
COMMENT ON COLUMN "fe_wf_ledger_column"."column_id" IS '列ID';
COMMENT ON COLUMN "fe_wf_ledger_column"."config_id" IS '配置ID';
COMMENT ON COLUMN "fe_wf_ledger_column"."field_name" IS '字段名(流程属性key或表单字段ID)';
COMMENT ON COLUMN "fe_wf_ledger_column"."column_title" IS '列标题';
COMMENT ON COLUMN "fe_wf_ledger_column"."column_width" IS '列宽度';
COMMENT ON COLUMN "fe_wf_ledger_column"."align" IS '对齐方式: left, center, right';
COMMENT ON COLUMN "fe_wf_ledger_column"."sortable" IS '是否可排序: 0-否, 1-是';
COMMENT ON COLUMN "fe_wf_ledger_column"."searchable" IS '是否可搜索: 0-否, 1-是';
COMMENT ON COLUMN "fe_wf_ledger_column"."formatter" IS '格式化器';
COMMENT ON COLUMN "fe_wf_ledger_column"."source_step_id" IS '源步骤ID(表单字段来源)';
COMMENT ON COLUMN "fe_wf_ledger_column"."source_form_id" IS '源表单ID(表单字段来源)';
COMMENT ON COLUMN "fe_wf_ledger_column"."source_form_version" IS '源表单版本';
COMMENT ON COLUMN "fe_wf_ledger_column"."source_field_id" IS '源字段ID(表单字段来源)';
COMMENT ON COLUMN "fe_wf_ledger_column"."data_source" IS '数据来源: flow_property-流程属性, form_field-表单字段';
COMMENT ON COLUMN "fe_wf_ledger_column"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_ledger_config_id_seq";
-- fe_wf_ledger_config
CREATE TABLE IF NOT EXISTS "fe_wf_ledger_config" (
  "id" bigint DEFAULT nextval('fe_wf_ledger_config_id_seq'::regclass) NOT NULL,
  "config_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "flow_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "flow_name" character varying(255),
  "name" character varying(255),
  "data_source_type" integer,
  "data_source" text,
  "field_mapping" text,
  "url" character varying(512),
  "ledger_url" character varying(512),
  "enabled" integer DEFAULT 1,
  "page_size" integer DEFAULT 15,
  "view_all_users" text,
  "export_all_users" text,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "proc_version" integer DEFAULT 1 NOT NULL,
  CONSTRAINT "fe_wf_ledger_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_config_del_flag ON fe_wf_ledger_config USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_config_flow_id ON fe_wf_ledger_config USING btree (flow_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_config_ledger_url ON fe_wf_ledger_config USING btree (ledger_url);
CREATE INDEX IF NOT EXISTS idx_fe_wf_ledger_config_tenant_id ON fe_wf_ledger_config USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_ledger_config" IS '台账配置表';
COMMENT ON COLUMN "fe_wf_ledger_config"."config_id" IS '配置ID';
COMMENT ON COLUMN "fe_wf_ledger_config"."flow_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_ledger_config"."flow_name" IS '流程名称';
COMMENT ON COLUMN "fe_wf_ledger_config"."name" IS '配置名称';
COMMENT ON COLUMN "fe_wf_ledger_config"."data_source_type" IS '数据源类型: 1-SQL, 2-API';
COMMENT ON COLUMN "fe_wf_ledger_config"."data_source" IS '数据源SQL或API地址';
COMMENT ON COLUMN "fe_wf_ledger_config"."field_mapping" IS '表单字段映射JSON';
COMMENT ON COLUMN "fe_wf_ledger_config"."url" IS '台账页面URL';
COMMENT ON COLUMN "fe_wf_ledger_config"."ledger_url" IS '台账URL';
COMMENT ON COLUMN "fe_wf_ledger_config"."enabled" IS '是否启用: 0-禁用, 1-启用';
COMMENT ON COLUMN "fe_wf_ledger_config"."page_size" IS '默认每页条数';
COMMENT ON COLUMN "fe_wf_ledger_config"."view_all_users" IS '可查看全部数据人员(JSON)';
COMMENT ON COLUMN "fe_wf_ledger_config"."export_all_users" IS '可导出全部数据人员(JSON)';
COMMENT ON COLUMN "fe_wf_ledger_config"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_model_id_seq";
-- fe_wf_model
CREATE TABLE IF NOT EXISTS "fe_wf_model" (
  "id" bigint DEFAULT nextval('fe_wf_model_id_seq'::regclass) NOT NULL,
  "model_key" character varying(64) DEFAULT ''::character varying NOT NULL,
  "model_name" character varying(256) DEFAULT ''::character varying NOT NULL,
  "version" integer DEFAULT 1,
  "category_id" bigint,
  "description" character varying(1024),
  "model_editor_json" text,
  "model_svg_xml" text,
  "form_json" text,
  "form_type" character varying(32) DEFAULT 'custom'::character varying,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(512),
  "status" character varying(16) DEFAULT 'draft'::character varying,
  "introduce" character varying(500),
  "cover" character varying(256),
  "preview" character varying(512),
  "create_image" character varying(256),
  "pricing" numeric(10,2),
  "pricing_time" character varying(8) DEFAULT '0'::character varying,
  "can_try" integer,
  "external_use" integer DEFAULT 0,
  "market_group" character varying(64),
  "industry" character varying(64),
  "type" character varying(64),
  "shelves_market" character varying(8) DEFAULT '0'::character varying,
  "recommend" character varying(8) DEFAULT '0'::character varying,
  "boutique" character varying(8) DEFAULT '0'::character varying,
  "selected_mark" character varying(8) DEFAULT '0'::character varying,
  "use_most" character varying(8) DEFAULT '0'::character varying,
  "just_in" character varying(8) DEFAULT '0'::character varying,
  "dept" character varying(256),
  "auto_begin_number" integer,
  "auto_number_length" integer,
  "work_name_expression" character varying(256),
  "max_number" integer,
  "bpmn_xml" text,
  "bpmn_xml_hash" character varying(64),
  "model_step_json" text,
  "kb_set" text,
  "proc_version" integer DEFAULT 1 NOT NULL,
  "proc_definition_db_id" bigint,
  "proc_deployment_id" character varying(64),
  "parent_model_id" bigint,
  "latest_version" boolean DEFAULT false NOT NULL,
  "is_draft" boolean DEFAULT true,
  "rev" integer DEFAULT 0 NOT NULL,
  "published_by" character varying(64),
  "published_time" timestamp(6) without time zone,
  CONSTRAINT "fe_wf_model_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_model_category ON fe_wf_model USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_model_del ON fe_wf_model USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_model_dept_gin ON fe_wf_model USING gin (string_to_array((dept)::text, ','::text));
CREATE INDEX IF NOT EXISTS idx_model_key ON fe_wf_model USING btree (model_key);
CREATE INDEX IF NOT EXISTS idx_model_key_is_draft ON fe_wf_model USING btree (model_key, is_draft);
CREATE INDEX IF NOT EXISTS idx_model_key_latest ON fe_wf_model USING btree (model_key, latest_version) WHERE (del_flag = 0);
CREATE UNIQUE INDEX IF NOT EXISTS uk_model_key_deployed_proc_version ON fe_wf_model USING btree (model_key, proc_version) WHERE ((is_draft = false) AND (proc_version IS NOT NULL));
COMMENT ON TABLE "fe_wf_model" IS '流程模型表';
COMMENT ON COLUMN "fe_wf_model"."model_key" IS '模型Key';
COMMENT ON COLUMN "fe_wf_model"."model_name" IS '模型名称';
COMMENT ON COLUMN "fe_wf_model"."category_id" IS '业务分类ID，指向 fe_wf_category.id（bigint）。注意不是 fe_wf_category.category_id 那个业务 UUID 列。20261019-chenweihua 由 varchar(64) 迁移而来';
COMMENT ON COLUMN "fe_wf_model"."model_editor_json" IS 'BPMN编辑器JSON';
COMMENT ON COLUMN "fe_wf_model"."form_json" IS '表单配置JSON';
COMMENT ON COLUMN "fe_wf_model"."status" IS '状态: draft-草稿, published-已发布';
COMMENT ON COLUMN "fe_wf_model"."is_draft" IS '是否设计草稿：TRUE=草稿(可多行同 modelKey)；FALSE=已部署版本';
COMMENT ON COLUMN "fe_wf_model"."rev" IS '乐观锁版本号，每次 UPDATE 自动 +1';
COMMENT ON COLUMN "fe_wf_model"."published_by" IS 'v3.0 发布操作者（流程发布快照时记录）';
COMMENT ON COLUMN "fe_wf_model"."published_time" IS 'v3.0 发布时间（流程发布快照时记录）';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_model_op_log_id_seq";
-- fe_wf_model_op_log
CREATE TABLE IF NOT EXISTS "fe_wf_model_op_log" (
  "id" bigint DEFAULT nextval('fe_wf_model_op_log_id_seq'::regclass) NOT NULL,
  "model_id" bigint DEFAULT 0 NOT NULL,
  "model_key" character varying(64),
  "model_name" character varying(256),
  "operation" character varying(32) DEFAULT ''::character varying NOT NULL,
  "operator_id" bigint,
  "operator_name" character varying(64),
  "operate_ip" character varying(128),
  "operate_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "remark" character varying(512),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_model_op_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_model_op_log_model_id ON fe_wf_model_op_log USING btree (model_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_model_op_log_operate_time ON fe_wf_model_op_log USING btree (operate_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_wf_model_op_log_operation ON fe_wf_model_op_log USING btree (operation);
CREATE INDEX IF NOT EXISTS idx_fe_wf_model_op_log_operator_id ON fe_wf_model_op_log USING btree (operator_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_model_op_log_tenant_id ON fe_wf_model_op_log USING btree (tenant_id);

-- fe_wf_monitor_stat
CREATE TABLE IF NOT EXISTS "fe_wf_monitor_stat" (
  "id" bigint NOT NULL,
  "stat_date" character varying(32),
  "proc_def_key" character varying(128),
  "proc_def_name" character varying(256),
  "start_count" bigint,
  "complete_count" bigint,
  "running_count" bigint,
  "reject_count" bigint,
  "cancel_count" bigint,
  "avg_duration" double precision,
  "total_duration" bigint,
  "handle_count" bigint,
  "tenant_id" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "fe_wf_monitor_stat_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_monitor_stat_date ON fe_wf_monitor_stat USING btree (stat_date);
CREATE INDEX IF NOT EXISTS idx_fe_wf_monitor_stat_key ON fe_wf_monitor_stat USING btree (proc_def_key);

-- fe_wf_more_form
CREATE TABLE IF NOT EXISTS "fe_wf_more_form" (
  "id" bigint NOT NULL,
  "inst_id" character varying(64) DEFAULT NULL::character varying,
  "proc_id" character varying(64) DEFAULT NULL::character varying,
  "step_id" character varying(64) DEFAULT NULL::character varying,
  "form_id" bigint,
  "form_version" integer DEFAULT 1,
  "form_name" character varying(255) DEFAULT NULL::character varying,
  "create_user_id" bigint,
  "create_user_name" character varying(64) DEFAULT NULL::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone,
  "del_flag" smallint DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_more_form_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_more_form_form_id ON fe_wf_more_form USING btree (form_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_more_form_inst_id ON fe_wf_more_form USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_more_form_inst_time ON fe_wf_more_form USING btree (inst_id, create_time DESC);
CREATE INDEX IF NOT EXISTS idx_fe_wf_more_form_proc_step ON fe_wf_more_form USING btree (proc_id, step_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_more_form_tenant_id ON fe_wf_more_form USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_more_form" IS '关联表单表-记录流程实例与业务表单的关联关系';
COMMENT ON COLUMN "fe_wf_more_form"."id" IS '主键ID';
COMMENT ON COLUMN "fe_wf_more_form"."inst_id" IS '流程实例ID';
COMMENT ON COLUMN "fe_wf_more_form"."proc_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_more_form"."step_id" IS '步骤定义Key';
COMMENT ON COLUMN "fe_wf_more_form"."form_id" IS '业务表单ID';
COMMENT ON COLUMN "fe_wf_more_form"."form_version" IS '业务表单版本号';
COMMENT ON COLUMN "fe_wf_more_form"."form_name" IS '业务表单名称';
COMMENT ON COLUMN "fe_wf_more_form"."create_user_id" IS '创建人ID';
COMMENT ON COLUMN "fe_wf_more_form"."create_user_name" IS '创建人姓名';
COMMENT ON COLUMN "fe_wf_more_form"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_wf_more_form"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_wf_more_form"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_oa_step_id_seq";
-- fe_wf_oa_step
CREATE TABLE IF NOT EXISTS "fe_wf_oa_step" (
  "id" bigint DEFAULT nextval('fe_wf_oa_step_id_seq'::regclass) NOT NULL,
  "modelid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "stepid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "name" character varying(255),
  "ordnum" integer DEFAULT 0,
  "vstepid" integer DEFAULT 0,
  "del_flag" smallint DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_oa_step_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_oa_step_tenant_id ON fe_wf_oa_step USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oa_step_model_step ON fe_wf_oa_step USING btree (modelid, stepid);
CREATE INDEX IF NOT EXISTS idx_oa_step_modelid ON fe_wf_oa_step USING btree (modelid);
CREATE INDEX IF NOT EXISTS idx_oa_step_stepid ON fe_wf_oa_step USING btree (stepid);
COMMENT ON TABLE "fe_wf_oa_step" IS 'OA步骤配置表';
COMMENT ON COLUMN "fe_wf_oa_step"."modelid" IS '模型ID';
COMMENT ON COLUMN "fe_wf_oa_step"."stepid" IS '步骤ID';
COMMENT ON COLUMN "fe_wf_oa_step"."ordnum" IS '排序号';
COMMENT ON COLUMN "fe_wf_oa_step"."vstepid" IS '虚拟步骤ID';
COMMENT ON COLUMN "fe_wf_oa_step"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_oa_vstep_id_seq";
-- fe_wf_oa_vstep
CREATE TABLE IF NOT EXISTS "fe_wf_oa_vstep" (
  "id" bigint DEFAULT nextval('fe_wf_oa_vstep_id_seq'::regclass) NOT NULL,
  "modelid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "stepid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "vstepid" integer DEFAULT 0 NOT NULL,
  "vstepname" character varying(255),
  "type" character varying(32) DEFAULT 'normal'::character varying,
  "condition_expr" text,
  "assign_type" character varying(32) DEFAULT 'user'::character varying,
  "assign_value" text,
  "step_config" text,
  "del_flag" smallint DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_oa_vstep_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_oa_vstep_tenant_id ON fe_wf_oa_vstep USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_oa_vstep_modelid ON fe_wf_oa_vstep USING btree (modelid);
CREATE INDEX IF NOT EXISTS idx_oa_vstep_stepid ON fe_wf_oa_vstep USING btree (stepid);
CREATE INDEX IF NOT EXISTS idx_oa_vstep_vstepid ON fe_wf_oa_vstep USING btree (vstepid);
COMMENT ON TABLE "fe_wf_oa_vstep" IS 'OA虚拟步骤表';
COMMENT ON COLUMN "fe_wf_oa_vstep"."type" IS '类型: normal-普通, condition-条件, end-结束';
COMMENT ON COLUMN "fe_wf_oa_vstep"."assign_type" IS '分配类型: user-指定用户, role-指定角色, dept-指定部门';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_operate_log_id_seq";
-- fe_wf_operate_log
CREATE TABLE IF NOT EXISTS "fe_wf_operate_log" (
  "id" bigint DEFAULT nextval('fe_wf_operate_log_id_seq'::regclass) NOT NULL,
  "process_instance_id" character varying(64),
  "step_instance_id" character varying(64),
  "task_id" character varying(64),
  "operator" character varying(64) DEFAULT ''::character varying NOT NULL,
  "action" character varying(32) DEFAULT ''::character varying NOT NULL,
  "comment" text,
  "before_status" character varying(32),
  "after_status" character varying(32),
  "operate_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "ip_address" character varying(64),
  "user_agent" character varying(512),
  "extra_data" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_operate_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_operate_log_tenant_id ON fe_wf_operate_log USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_log_inst ON fe_wf_operate_log USING btree (process_instance_id);
CREATE INDEX IF NOT EXISTS idx_log_operator ON fe_wf_operate_log USING btree (operator);
CREATE INDEX IF NOT EXISTS idx_log_task ON fe_wf_operate_log USING btree (task_id);
CREATE INDEX IF NOT EXISTS idx_log_time ON fe_wf_operate_log USING btree (operate_time);
COMMENT ON TABLE "fe_wf_operate_log" IS '流程操作日志表';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_opinion_id_seq";
-- fe_wf_opinion
CREATE TABLE IF NOT EXISTS "fe_wf_opinion" (
  "id" bigint DEFAULT nextval('fe_wf_opinion_id_seq'::regclass) NOT NULL,
  "opinion_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "content" text DEFAULT ''::text NOT NULL,
  "login_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "department" character varying(128),
  "start_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "post_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "progress" character varying(64),
  "efficiency" integer DEFAULT 0 NOT NULL,
  "force_status" integer DEFAULT 0 NOT NULL,
  "opinion_type" integer DEFAULT 1 NOT NULL,
  "longitude" character varying(64),
  "latitude" character varying(64),
  "address" character varying(256),
  "approval_result" integer,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "score" integer,
  "score_user_id" character varying(64),
  "score_time" timestamp(6) without time zone,
  "task_id" character varying(64),
  "step_name" character varying(255),
  "approver" character varying(64),
  "approver_name" character varying(128),
  "type" character varying(32) DEFAULT 'host'::character varying,
  "opinion" text,
  "result" character varying(32),
  "attachments" text,
  "approve_time" timestamp(6) without time zone,
  "node_type" character varying(64),
  "task_type" character varying(64),
  "business_key" character varying(128),
  "business_type" character varying(128),
  "tenant_id" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT "fe_wf_opinion_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_opinion_business_key ON fe_wf_opinion USING btree (business_key);
CREATE INDEX IF NOT EXISTS idx_opinion_create_time ON fe_wf_opinion USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_opinion_del ON fe_wf_opinion USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_opinion_inst ON fe_wf_opinion USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_opinion_result ON fe_wf_opinion USING btree (result);
CREATE INDEX IF NOT EXISTS idx_opinion_score ON fe_wf_opinion USING btree (score);
CREATE INDEX IF NOT EXISTS idx_opinion_step ON fe_wf_opinion USING btree (step_id);
CREATE INDEX IF NOT EXISTS idx_opinion_task_id ON fe_wf_opinion USING btree (task_id);
CREATE INDEX IF NOT EXISTS idx_opinion_tenant ON fe_wf_opinion USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_opinion_user ON fe_wf_opinion USING btree (login_name);
COMMENT ON TABLE "fe_wf_opinion" IS '审批意见表';
COMMENT ON COLUMN "fe_wf_opinion"."opinion_type" IS '意见类型: 1-正常审批, 2-补交意见, 3-已跳过补交';
COMMENT ON COLUMN "fe_wf_opinion"."approval_result" IS '审批结果: 1-同意, 2-不同意';
COMMENT ON COLUMN "fe_wf_opinion"."score" IS '评分';
COMMENT ON COLUMN "fe_wf_opinion"."score_user_id" IS '评分人ID';
COMMENT ON COLUMN "fe_wf_opinion"."score_time" IS '评分时间';
COMMENT ON COLUMN "fe_wf_opinion"."task_id" IS '任务ID';
COMMENT ON COLUMN "fe_wf_opinion"."step_name" IS '步骤名称';
COMMENT ON COLUMN "fe_wf_opinion"."approver" IS '核准人用户ID';
COMMENT ON COLUMN "fe_wf_opinion"."approver_name" IS '核准人昵称';
COMMENT ON COLUMN "fe_wf_opinion"."type" IS '办理类型: host-主办, agent-委托';
COMMENT ON COLUMN "fe_wf_opinion"."opinion" IS '核准意见(新字段,与 content 同义)';
COMMENT ON COLUMN "fe_wf_opinion"."result" IS '核准结果: approve-通过, reject-驳回, back-退回, transfer-转办, delegate-委托, cancel-取消';
COMMENT ON COLUMN "fe_wf_opinion"."attachments" IS '附件JSON';
COMMENT ON COLUMN "fe_wf_opinion"."approve_time" IS '核准时间';
COMMENT ON COLUMN "fe_wf_opinion"."node_type" IS '节点类型';
COMMENT ON COLUMN "fe_wf_opinion"."task_type" IS '任务类型';
COMMENT ON COLUMN "fe_wf_opinion"."business_key" IS '业务Key';
COMMENT ON COLUMN "fe_wf_opinion"."business_type" IS '业务类型';
COMMENT ON COLUMN "fe_wf_opinion"."tenant_id" IS '租户ID';
COMMENT ON COLUMN "fe_wf_opinion"."create_time" IS '创建时间(新字段)';

-- fe_wf_proc_def
CREATE TABLE IF NOT EXISTS "fe_wf_proc_def" (
  "id" bigint NOT NULL,
  "proc_def_key" character varying(128),
  "proc_def_name" character varying(256),
  "version" integer,
  "category_id" character varying(128),
  "category_name" character varying(256),
  "description" character varying(1000),
  "status" integer,
  "model_editor_json" text,
  "model_svg_xml" text,
  "form_json" text,
  "form_type" character varying(32),
  "external_use" character varying(8),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  CONSTRAINT "fe_wf_proc_def_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_proc_def_key ON fe_wf_proc_def USING btree (proc_def_key);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_proc_favorite_id_seq";
-- fe_wf_proc_favorite
CREATE TABLE IF NOT EXISTS "fe_wf_proc_favorite" (
  "id" bigint DEFAULT nextval('fe_wf_proc_favorite_id_seq'::regclass) NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_key" character varying(255) DEFAULT ''::character varying NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_proc_favorite_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_proc_favorite_tenant_id ON fe_wf_proc_favorite USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_proc_favorite" IS '用户收藏的流程定义';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_proc_info_id_seq";
-- fe_wf_proc_info
CREATE TABLE IF NOT EXISTS "fe_wf_proc_info" (
  "id" bigint DEFAULT nextval('fe_wf_proc_info_id_seq'::regclass) NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "key" character varying(400) DEFAULT ''::character varying NOT NULL,
  "version" integer DEFAULT 0 NOT NULL,
  "name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "cateid" bigint DEFAULT 0 NOT NULL,
  "modelid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "deployid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "stepid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "formid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "frmver" character varying(16) DEFAULT ''::character varying NOT NULL,
  "creator" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "description" character varying(200),
  "latest" integer DEFAULT 0 NOT NULL,
  "status" integer DEFAULT 1 NOT NULL,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "proc_version" integer DEFAULT 1 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_proc_info_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_proc_info_tenant_id ON fe_wf_proc_info USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_proc_cateid ON fe_wf_proc_info USING btree (cateid);
CREATE INDEX IF NOT EXISTS idx_proc_del ON fe_wf_proc_info USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_proc_key ON fe_wf_proc_info USING btree (key);
CREATE INDEX IF NOT EXISTS idx_proc_status ON fe_wf_proc_info USING btree (status);
COMMENT ON TABLE "fe_wf_proc_info" IS '流程定义表';
COMMENT ON COLUMN "fe_wf_proc_info"."proc_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_proc_info"."latest" IS '最新状态: 0-不是, 1-是';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_process_authority_id_seq";
-- fe_wf_process_authority
CREATE TABLE IF NOT EXISTS "fe_wf_process_authority" (
  "id" bigint DEFAULT nextval('fe_wf_process_authority_id_seq'::regclass) NOT NULL,
  "authority_id" character varying(64) DEFAULT NULL::character varying,
  "flow_id" character varying(64) DEFAULT NULL::character varying,
  "step_id" character varying(64) DEFAULT NULL::character varying,
  "authority_type" integer DEFAULT 1,
  "user_id" character varying(64) DEFAULT NULL::character varying,
  "user_name" character varying(100) DEFAULT NULL::character varying,
  "user_login_name" character varying(100) DEFAULT NULL::character varying,
  "dept_id" character varying(64) DEFAULT NULL::character varying,
  "dept_name" character varying(100) DEFAULT NULL::character varying,
  "post_id" character varying(64) DEFAULT NULL::character varying,
  "post_name" character varying(100) DEFAULT NULL::character varying,
  "role_id" character varying(64) DEFAULT NULL::character varying,
  "role_name" character varying(100) DEFAULT NULL::character varying,
  "expression" character varying(500) DEFAULT NULL::character varying,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_process_authority_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_auth_del ON fe_wf_process_authority USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_auth_dept ON fe_wf_process_authority USING btree (dept_id);
CREATE INDEX IF NOT EXISTS idx_auth_flow_id ON fe_wf_process_authority USING btree (flow_id);
CREATE INDEX IF NOT EXISTS idx_auth_flow_type ON fe_wf_process_authority USING btree (flow_id, authority_type);
CREATE INDEX IF NOT EXISTS idx_auth_post ON fe_wf_process_authority USING btree (post_id);
CREATE INDEX IF NOT EXISTS idx_auth_role ON fe_wf_process_authority USING btree (role_id);
CREATE INDEX IF NOT EXISTS idx_auth_user ON fe_wf_process_authority USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_process_authority_tenant_id ON fe_wf_process_authority USING btree (tenant_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_process_definition_id_seq";
-- fe_wf_process_definition
CREATE TABLE IF NOT EXISTS "fe_wf_process_definition" (
  "id" bigint DEFAULT nextval('fe_wf_process_definition_id_seq'::regclass) NOT NULL,
  "definition_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_key" character varying(64) DEFAULT ''::character varying NOT NULL,
  "name" character varying(256) DEFAULT ''::character varying NOT NULL,
  "version" integer DEFAULT 0 NOT NULL,
  "category_id" character varying(64),
  "description" character varying(1024),
  "deployment_id" character varying(64),
  "bpmn_resource_name" character varying(256),
  "diagram_resource_name" character varying(256),
  "form_key" character varying(128),
  "form_type" character varying(32) DEFAULT 'custom'::character varying,
  "suspension_state" integer DEFAULT 1,
  "startable_in_task_list" integer DEFAULT 1,
  "deployment_time" timestamp(6) without time zone,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "model_id" bigint,
  "model_key" character varying(64),
  "bpmn_xml_snapshot" text,
  "step_settings_snapshot" text,
  "step_definitions_snapshot" text,
  "form_configs_snapshot" text,
  "button_configs_snapshot" text,
  "participant_rules_snapshot" text,
  "timing_rules_snapshot" text,
  "guide_config_snapshot" text,
  "snapshot_hash" character varying(64),
  "published_time" timestamp(6) without time zone,
  "published_by" character varying(64),
  "instance_count" integer DEFAULT 0,
  "step_setting_revision_min" bigint,
  "step_setting_revision_max" bigint,
  "step_setting_count" integer,
  CONSTRAINT "fe_wf_process_definition_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_def_category ON fe_wf_process_definition USING btree (category_id);
CREATE INDEX IF NOT EXISTS idx_def_key ON fe_wf_process_definition USING btree (definition_key);
CREATE INDEX IF NOT EXISTS idx_def_status ON fe_wf_process_definition USING btree (suspension_state, del_flag);
CREATE INDEX IF NOT EXISTS idx_process_def_deployment_id ON fe_wf_process_definition USING btree (deployment_id);
CREATE INDEX IF NOT EXISTS idx_process_def_key_version_desc ON fe_wf_process_definition USING btree (model_key, version DESC) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_process_def_model_id ON fe_wf_process_definition USING btree (model_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_wf_process_definition_key_version ON fe_wf_process_definition USING btree (model_key, version) WHERE (del_flag = 0);
CREATE UNIQUE INDEX IF NOT EXISTS uk_process_def_key_version ON fe_wf_process_definition USING btree (model_key, version) WHERE (del_flag = 0);
COMMENT ON TABLE "fe_wf_process_definition" IS '流程定义表';
COMMENT ON COLUMN "fe_wf_process_definition"."definition_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_process_definition"."definition_key" IS '流程定义Key';
COMMENT ON COLUMN "fe_wf_process_definition"."deployment_id" IS 'Flowable deployment_id';
COMMENT ON COLUMN "fe_wf_process_definition"."suspension_state" IS '挂起状态:1-激活,2-挂起';
COMMENT ON COLUMN "fe_wf_process_definition"."model_id" IS '引用 fe_wf_model.id';
COMMENT ON COLUMN "fe_wf_process_definition"."model_key" IS '冗余 model_key，便于按 key 反查最新 version';
COMMENT ON COLUMN "fe_wf_process_definition"."bpmn_xml_snapshot" IS 'BPMN XML 完整快照';
COMMENT ON COLUMN "fe_wf_process_definition"."step_settings_snapshot" IS '全部 step_settings JSON 数组';
COMMENT ON COLUMN "fe_wf_process_definition"."step_definitions_snapshot" IS '全部 step_definition JSON 数组';
COMMENT ON COLUMN "fe_wf_process_definition"."form_configs_snapshot" IS '全部表单定义 JSON';
COMMENT ON COLUMN "fe_wf_process_definition"."button_configs_snapshot" IS '全部按钮配置 JSON';
COMMENT ON COLUMN "fe_wf_process_definition"."participant_rules_snapshot" IS 'fe_wf_process_authority JSON';
COMMENT ON COLUMN "fe_wf_process_definition"."timing_rules_snapshot" IS 'fe_wf_timing_submit_rule JSON';
COMMENT ON COLUMN "fe_wf_process_definition"."guide_config_snapshot" IS 'fe_wf_guide_config + fe_wf_guide_step JSON';
COMMENT ON COLUMN "fe_wf_process_definition"."snapshot_hash" IS '全量快照 SHA-256';
COMMENT ON COLUMN "fe_wf_process_definition"."published_time" IS '流程版本发布时间';
COMMENT ON COLUMN "fe_wf_process_definition"."published_by" IS '【v3.0】发布操作者 user_id';
COMMENT ON COLUMN "fe_wf_process_definition"."instance_count" IS '当前引用此 version 的实例数（缓存）';
COMMENT ON COLUMN "fe_wf_process_definition"."step_setting_revision_min" IS '【v3.0】本版本 stepSetting 的最小 revision（发布时记录）';
COMMENT ON COLUMN "fe_wf_process_definition"."step_setting_revision_max" IS '【v3.0】本版本 stepSetting 的最大 revision（发布时记录）';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_process_instance_id_seq";
-- fe_wf_process_instance
CREATE TABLE IF NOT EXISTS "fe_wf_process_instance" (
  "id" bigint DEFAULT nextval('fe_wf_process_instance_id_seq'::regclass) NOT NULL,
  "instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_key" character varying(64) DEFAULT ''::character varying NOT NULL,
  "business_key" character varying(256),
  "name" character varying(256),
  "description" character varying(1024),
  "status" character varying(32) DEFAULT 'RUNNING'::character varying,
  "start_user_id" character varying(64),
  "start_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "end_time" timestamp(6) without time zone,
  "end_activity_id" character varying(64),
  "cancel_reason" character varying(512),
  "cancel_user_id" character varying(64),
  "variables" text,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_process_instance_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_inst_business ON fe_wf_process_instance USING btree (business_key);
CREATE INDEX IF NOT EXISTS idx_inst_def ON fe_wf_process_instance USING btree (definition_key);
CREATE INDEX IF NOT EXISTS idx_inst_del ON fe_wf_process_instance USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_inst_status ON fe_wf_process_instance USING btree (status);
CREATE INDEX IF NOT EXISTS idx_inst_user ON fe_wf_process_instance USING btree (start_user_id);
COMMENT ON TABLE "fe_wf_process_instance" IS '流程实例表';
COMMENT ON COLUMN "fe_wf_process_instance"."instance_id" IS '流程实例ID';
COMMENT ON COLUMN "fe_wf_process_instance"."business_key" IS '业务主键';
COMMENT ON COLUMN "fe_wf_process_instance"."status" IS '状态:RUNNING/COMPLETED/CANCELLED/SUSPENDED';

-- fe_wf_serial_number
CREATE TABLE IF NOT EXISTS "fe_wf_serial_number" (
  "id" bigint NOT NULL,
  "definition_id" character varying(128) DEFAULT ''::character varying NOT NULL,
  "prefix" character varying(64),
  "format_type" character varying(32),
  "date_format" character varying(64),
  "sequence_length" integer,
  "number_template" character varying(512),
  "current_sequence" bigint DEFAULT 0,
  "start_value" bigint DEFAULT 1,
  "step" integer DEFAULT 1,
  "max_value" bigint,
  "is_enabled" boolean DEFAULT true,
  "reset_type" character varying(32) DEFAULT 'NEVER'::character varying,
  "work_name_expression" character varying(512),
  "del_flag" integer DEFAULT 0,
  "create_by" bigint,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" bigint,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(1000),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_serial_number_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_number_defid ON fe_wf_serial_number USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_number_delflag ON fe_wf_serial_number USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_number_enabled ON fe_wf_serial_number USING btree (is_enabled);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_number_tenant_id ON fe_wf_serial_number USING btree (tenant_id);

-- fe_wf_serial_record
CREATE TABLE IF NOT EXISTS "fe_wf_serial_record" (
  "id" bigint NOT NULL,
  "definition_id" character varying(128) DEFAULT ''::character varying NOT NULL,
  "period_key" character varying(64) DEFAULT ''::character varying NOT NULL,
  "current_value" bigint DEFAULT 0,
  "max_value" bigint,
  "del_flag" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "remark" character varying(1000),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_serial_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_record_defid_period ON fe_wf_serial_record USING btree (definition_id, period_key);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_record_delflag ON fe_wf_serial_record USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_wf_serial_record_tenant_id ON fe_wf_serial_record USING btree (tenant_id);

-- fe_wf_setting
CREATE TABLE IF NOT EXISTS "fe_wf_setting" (
  "id" bigint NOT NULL,
  "proc_def_key" character varying(128),
  "proc_def_name" character varying(256),
  "setting_type" character varying(64),
  "setting_key" character varying(128),
  "setting_value" text,
  "setting_json" text,
  "status" integer,
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "remark" character varying(1000),
  CONSTRAINT "fe_wf_setting_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_setting_defkey ON fe_wf_setting USING btree (proc_def_key);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_signal_log_id_seq";
-- fe_wf_signal_log
CREATE TABLE IF NOT EXISTS "fe_wf_signal_log" (
  "id" bigint DEFAULT nextval('fe_wf_signal_log_id_seq'::regclass) NOT NULL,
  "signal_name" character varying(128) DEFAULT ''::character varying NOT NULL,
  "signal_type" character varying(32) DEFAULT 'global'::character varying NOT NULL,
  "source" character varying(64),
  "process_instance_id" character varying(64),
  "execution_id" character varying(64),
  "task_id" character varying(64),
  "proc_def_key" character varying(128),
  "proc_def_id" character varying(128),
  "element_id" character varying(128),
  "element_name" character varying(256),
  "trigger_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "result" character varying(32) DEFAULT 'triggered'::character varying NOT NULL,
  "variables_json" text,
  "error_message" text,
  "trigger_user_id" character varying(64),
  "trigger_login_name" character varying(100),
  "trigger_nick_name" character varying(100),
  "remark" character varying(512),
  "tenant_id" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_signal_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_signal_log_del ON fe_wf_signal_log USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_signal_log_exec ON fe_wf_signal_log USING btree (execution_id);
CREATE INDEX IF NOT EXISTS idx_signal_log_inst ON fe_wf_signal_log USING btree (process_instance_id);
CREATE INDEX IF NOT EXISTS idx_signal_log_name ON fe_wf_signal_log USING btree (signal_name);
CREATE INDEX IF NOT EXISTS idx_signal_log_name_time ON fe_wf_signal_log USING btree (signal_name, trigger_time DESC);
CREATE INDEX IF NOT EXISTS idx_signal_log_result ON fe_wf_signal_log USING btree (result);
CREATE INDEX IF NOT EXISTS idx_signal_log_time ON fe_wf_signal_log USING btree (trigger_time DESC);
CREATE INDEX IF NOT EXISTS idx_signal_log_type ON fe_wf_signal_log USING btree (signal_type);
CREATE INDEX IF NOT EXISTS idx_signal_log_user ON fe_wf_signal_log USING btree (trigger_user_id);
COMMENT ON TABLE "fe_wf_signal_log" IS '信号事件日志表';
COMMENT ON COLUMN "fe_wf_signal_log"."id" IS '主键ID（数据库 sequence 自动生成：fe_wf_signal_log_id_seq）';
COMMENT ON COLUMN "fe_wf_signal_log"."signal_name" IS '信号名称（对应 BPMN 中 Signal 的 name 属性）';
COMMENT ON COLUMN "fe_wf_signal_log"."signal_type" IS '信号类型：execution=执行级信号, global=全局信号';
COMMENT ON COLUMN "fe_wf_signal_log"."source" IS '触发来源：process_instance=流程实例, api=外部API, timer=定时器, event=事件监听';
COMMENT ON COLUMN "fe_wf_signal_log"."process_instance_id" IS '关联流程实例ID（可为null，全局信号无实例绑定）';
COMMENT ON COLUMN "fe_wf_signal_log"."execution_id" IS '关联执行ID（执行级信号的执行上下文）';
COMMENT ON COLUMN "fe_wf_signal_log"."task_id" IS '关联任务ID（如信号由任务触发）';
COMMENT ON COLUMN "fe_wf_signal_log"."proc_def_key" IS '流程定义Key';
COMMENT ON COLUMN "fe_wf_signal_log"."proc_def_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_signal_log"."element_id" IS '信号关联的元素ID（BPMN 中抛出信号的 Activity ID）';
COMMENT ON COLUMN "fe_wf_signal_log"."element_name" IS '信号关联的元素名称';
COMMENT ON COLUMN "fe_wf_signal_log"."trigger_time" IS '触发时间';
COMMENT ON COLUMN "fe_wf_signal_log"."result" IS '事件结果：triggered=触发成功, no_subscription=无订阅者, error=执行错误';
COMMENT ON COLUMN "fe_wf_signal_log"."variables_json" IS '触发变量JSON（保存发送时携带的流程变量快照）';
COMMENT ON COLUMN "fe_wf_signal_log"."error_message" IS '错误信息（result=error 时填充）';
COMMENT ON COLUMN "fe_wf_signal_log"."trigger_user_id" IS '触发人用户ID';
COMMENT ON COLUMN "fe_wf_signal_log"."trigger_login_name" IS '触发人登录名';
COMMENT ON COLUMN "fe_wf_signal_log"."trigger_nick_name" IS '触发人昵称';
COMMENT ON COLUMN "fe_wf_signal_log"."remark" IS '备注/说明';
COMMENT ON COLUMN "fe_wf_signal_log"."tenant_id" IS '租户ID';
COMMENT ON COLUMN "fe_wf_signal_log"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_wf_signal_log"."update_time" IS '更新时间';
COMMENT ON COLUMN "fe_wf_signal_log"."del_flag" IS '删除标志：0-未删除, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_stamp_usage_seq";
-- fe_wf_stamp_usage
CREATE TABLE IF NOT EXISTS "fe_wf_stamp_usage" (
  "id" bigint DEFAULT nextval('fe_wf_stamp_usage_seq'::regclass) NOT NULL,
  "stamp_id" bigint DEFAULT 0 NOT NULL,
  "business_type" character varying(50) DEFAULT ''::character varying NOT NULL,
  "business_id" character varying(64),
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "use_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_stamp_usage_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_stamp_usage_business ON fe_wf_stamp_usage USING btree (business_type, business_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_stamp_usage_tenant_id ON fe_wf_stamp_usage USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_stamp_usage_user ON fe_wf_stamp_usage USING btree (user_id);
COMMENT ON TABLE "fe_wf_stamp_usage" IS '印章使用记录表';
COMMENT ON COLUMN "fe_wf_stamp_usage"."id" IS '主键ID';
COMMENT ON COLUMN "fe_wf_stamp_usage"."stamp_id" IS '印章ID';
COMMENT ON COLUMN "fe_wf_stamp_usage"."business_type" IS '业务类型: contract/flow_instance/attachment';
COMMENT ON COLUMN "fe_wf_stamp_usage"."business_id" IS '业务ID';
COMMENT ON COLUMN "fe_wf_stamp_usage"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_wf_stamp_usage"."use_time" IS '使用时间';
COMMENT ON COLUMN "fe_wf_stamp_usage"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_wf_stamp_usage"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_start_event_cc_id_seq";
-- fe_wf_start_event_cc
CREATE TABLE IF NOT EXISTS "fe_wf_start_event_cc" (
  "id" bigint DEFAULT nextval('fe_wf_start_event_cc_id_seq'::regclass) NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "cc_user_name" character varying(128),
  "operator" character varying(64),
  "opinion" character varying(1024),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_start_event_cc_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_start_cc_proc_id ON fe_wf_start_event_cc USING btree (proc_id);
CREATE INDEX IF NOT EXISTS idx_fe_start_cc_user_id ON fe_wf_start_event_cc USING btree (cc_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_start_event_cc_tenant_id ON fe_wf_start_event_cc USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_start_event_cc" IS 'process start event cc config - cc on flow start';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_step_id_seq";
-- fe_wf_step
CREATE TABLE IF NOT EXISTS "fe_wf_step" (
  "id" bigint DEFAULT nextval('fe_wf_step_id_seq'::regclass) NOT NULL,
  "modelid" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "name" character varying(64) DEFAULT ''::character varying NOT NULL,
  "ordnum" integer DEFAULT 0 NOT NULL,
  "vstepid" integer DEFAULT 0 NOT NULL,
  "del_flag" integer DEFAULT 0 NOT NULL,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_step_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_step_tenant_id ON fe_wf_step USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_step_model ON fe_wf_step USING btree (modelid);
CREATE INDEX IF NOT EXISTS idx_step_proc ON fe_wf_step USING btree (proc_id);
COMMENT ON TABLE "fe_wf_step" IS '流程步骤表';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_step_definition_id_seq";
-- fe_wf_step_definition
CREATE TABLE IF NOT EXISTS "fe_wf_step_definition" (
  "id" bigint DEFAULT nextval('fe_wf_step_definition_id_seq'::regclass) NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_key" character varying(64),
  "step_name" character varying(128),
  "step_type" character varying(32),
  "assignee_type" character varying(32) DEFAULT 'user'::character varying,
  "assignee_expression" character varying(512),
  "candidate_users" character varying(512),
  "candidate_groups" character varying(512),
  "form_key" character varying(128),
  "form_type" character varying(32) DEFAULT 'custom'::character varying,
  "priority" integer DEFAULT 50,
  "timeout" integer,
  "notification" character varying(1) DEFAULT '1'::character varying,
  "allow_back" character varying(1) DEFAULT '0'::character varying,
  "allow_reject" character varying(1) DEFAULT '1'::character varying,
  "allow_delegate" character varying(1) DEFAULT '1'::character varying,
  "allow_transfer" character varying(1) DEFAULT '1'::character varying,
  "allow_callback" character varying(1) DEFAULT '0'::character varying,
  "auto_complete" character varying(1) DEFAULT '0'::character varying,
  "skip_expression" character varying(512),
  "next_steps" character varying(1024),
  "script" text,
  "extension" text,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "model_id" character varying(64),
  "proc_version" integer DEFAULT 1 NOT NULL,
  CONSTRAINT "fe_wf_step_definition_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_step_def ON fe_wf_step_definition USING btree (definition_id);
CREATE INDEX IF NOT EXISTS idx_step_def_model_ver ON fe_wf_step_definition USING btree (model_id, proc_version) WHERE (del_flag = 0);
CREATE INDEX IF NOT EXISTS idx_step_del ON fe_wf_step_definition USING btree (del_flag);
COMMENT ON TABLE "fe_wf_step_definition" IS '步骤定义表';

-- fe_wf_step_form_datasource
CREATE TABLE IF NOT EXISTS "fe_wf_step_form_datasource" (
  "id" bigint NOT NULL,
  "data_source_id" character varying(128),
  "step_id" character varying(128),
  "proc_id" character varying(128),
  "name" character varying(256),
  "source_type" integer,
  "source_value" text,
  "source_config" text,
  "multiple" integer,
  "required" integer,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_step_form_datasource_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_step_form_datasource_tenant_id ON fe_wf_step_form_datasource USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_step_form_ds_procid ON fe_wf_step_form_datasource USING btree (proc_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_step_instance_id_seq";
-- fe_wf_step_instance
CREATE TABLE IF NOT EXISTS "fe_wf_step_instance" (
  "id" bigint DEFAULT nextval('fe_wf_step_instance_id_seq'::regclass) NOT NULL,
  "step_instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "process_instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_definition_id" character varying(64),
  "step_name" character varying(128),
  "assignee" character varying(64),
  "owner" character varying(64),
  "status" character varying(32) DEFAULT 'PENDING'::character varying,
  "start_time" timestamp(6) without time zone,
  "end_time" timestamp(6) without time zone,
  "claim_time" timestamp(6) without time zone,
  "complete_time" timestamp(6) without time zone,
  "comment" text,
  "opinion" text,
  "attachment" text,
  "form_data" text,
  "outcome" character varying(64),
  "duration" integer,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_step_instance_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_step_assignee ON fe_wf_step_instance USING btree (assignee);
CREATE INDEX IF NOT EXISTS idx_step_inst ON fe_wf_step_instance USING btree (process_instance_id);
CREATE INDEX IF NOT EXISTS idx_step_status ON fe_wf_step_instance USING btree (status);
COMMENT ON TABLE "fe_wf_step_instance" IS '步骤实例表';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_step_setting_id_seq1";
-- fe_wf_step_setting_legacy
CREATE TABLE IF NOT EXISTS "fe_wf_step_setting_legacy" (
  "id" bigint DEFAULT nextval('fe_wf_step_setting_id_seq1'::regclass) NOT NULL,
  "model_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_id" character varying(64),
  "version" integer DEFAULT 1,
  "del_flag" integer DEFAULT 0,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "default_form" text,
  "default_version" text,
  "first_step" integer DEFAULT 0,
  "opinion_name" text DEFAULT ''::character varying,
  "opinion_tip" text DEFAULT '请输入审批意见'::character varying,
  "opinion_style" text DEFAULT '1'::character varying,
  "show_quick" integer DEFAULT 1,
  "show_agree" integer DEFAULT 1,
  "show_evaluate" integer DEFAULT 0,
  "show_feedback_time" integer DEFAULT 0,
  "enable_notice" integer DEFAULT 0,
  "show_custom_label" integer DEFAULT 0,
  "show_process_step_chart" integer DEFAULT 1,
  "show_public_att" integer DEFAULT 1,
  "show_opinion_edit" integer DEFAULT 1,
  "backup_opinion_abled" integer DEFAULT 0,
  "show_related_data" integer DEFAULT 1,
  "show_autograph_photo" integer DEFAULT 1,
  "show_start_time" integer DEFAULT 0,
  "show_consume_time" integer DEFAULT 0,
  "show_edit_del_option" integer DEFAULT 1,
  "opinion_position" integer DEFAULT 0,
  "user_select_in_detail" integer DEFAULT 0,
  "required_option" integer DEFAULT 0,
  "required_opinion" integer DEFAULT 0,
  "agree_required" integer DEFAULT 0,
  "disagree_required" integer DEFAULT 0,
  "menu_type_id" text,
  "pc_step_position" text DEFAULT 'up'::character varying,
  "pc_step_style" text DEFAULT '1'::character varying,
  "step_show" text DEFAULT 'allStep'::character varying,
  "step_att_show" text DEFAULT 'allStep'::character varying,
  "opinion_show" text DEFAULT 'allStep'::character varying,
  "show_step_list" text,
  "show_att_step_list" text,
  "show_opinion_step_list" text,
  "limit_time" integer DEFAULT 0,
  "limit_time_cal_mode" text DEFAULT 'submitTime'::character varying,
  "reminder_time" integer DEFAULT 0,
  "reminder_number" integer DEFAULT 0,
  "reminder_interval" integer DEFAULT 0,
  "next_step_user" integer DEFAULT 0,
  "all_step_user" integer DEFAULT 0,
  "flow_sponsor" integer DEFAULT 0,
  "assign_step_user" integer DEFAULT 0,
  "assign_user" integer DEFAULT 0,
  "assign_step_user_model" text,
  "assign_user_list" text,
  "week_day_exclude" text DEFAULT ''::character varying,
  "auto_user_list" text,
  "timeout_feedback_user_list" text,
  "notice_expression" text,
  "timeout_notice_expression" text,
  "efficiency_config" text,
  "public_att_authority" text,
  "icon_type" integer DEFAULT 1,
  "icon_imgurl" text,
  "icon_imgurl2" text,
  "icon_imgurl3" text,
  "button_config" text,
  "user_config" text,
  "form_config" text,
  "automation_config" text,
  "attach_config" text,
  "collaboration_config" text,
  "storage_config" text,
  "data_operation_config" text,
  "ledger_config" text,
  "operation_config" text,
  "kanban_config" text,
  "splicing_config" text,
  "proc_version" integer DEFAULT 1 NOT NULL,
  "evaluate_name" text,
  "feedback_copywriting" text,
  "notice_time" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  "start_event_config" text,
  CONSTRAINT "fe_wf_step_setting_legacy_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_step_setting_legacy_tenant_id ON fe_wf_step_setting_legacy USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_step_setting_del_flag ON fe_wf_step_setting_legacy USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_step_setting_menu_type ON fe_wf_step_setting_legacy USING btree (menu_type_id);
CREATE INDEX IF NOT EXISTS idx_step_setting_model_id ON fe_wf_step_setting_legacy USING btree (model_id);
CREATE INDEX IF NOT EXISTS idx_step_setting_model_update ON fe_wf_step_setting_legacy USING btree (model_id, update_time);
CREATE INDEX IF NOT EXISTS idx_step_setting_model_ver ON fe_wf_step_setting_legacy USING btree (model_id, proc_version) WHERE (del_flag = 0);
COMMENT ON TABLE "fe_wf_step_setting_legacy" IS '【v3.0 旧表备份】保留 1 个月回溯；新代码不再读写；字段按 Tab 分列的 65+ 列结构';
COMMENT ON COLUMN "fe_wf_step_setting_legacy"."first_step" IS '第一个节点: 1-是, 0-不是';
COMMENT ON COLUMN "fe_wf_step_setting_legacy"."evaluate_name" IS '评价名称';
COMMENT ON COLUMN "fe_wf_step_setting_legacy"."feedback_copywriting" IS '反馈文案';
COMMENT ON COLUMN "fe_wf_step_setting_legacy"."notice_time" IS '通知时间（分钟）';
COMMENT ON COLUMN "fe_wf_step_setting_legacy"."start_event_config" IS 'start event sub-config JSON: {conditionSubmit, eventSubmit, apiSubmit}, added 2026-10-16';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_step_sign_user_id_seq";
-- fe_wf_step_sign_user
CREATE TABLE IF NOT EXISTS "fe_wf_step_sign_user" (
  "id" bigint DEFAULT nextval('fe_wf_step_sign_user_id_seq'::regclass) NOT NULL,
  "step_sign_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "step_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_type" integer DEFAULT 2 NOT NULL,
  "sort_no" integer DEFAULT 1 NOT NULL,
  "deal_status" integer DEFAULT 0 NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "read_time" timestamp(6) without time zone,
  "deal_time" timestamp(6) without time zone,
  "show_status" integer DEFAULT 0 NOT NULL,
  "jump_status" integer DEFAULT 0 NOT NULL,
  "temp_status" integer DEFAULT 0 NOT NULL,
  "transfer_status" integer DEFAULT 0 NOT NULL,
  "task_id" character varying(64),
  "del_flag" integer DEFAULT 0 NOT NULL,
  "urge_num" integer DEFAULT 0,
  "proc_key" character varying(64),
  "proc_version" integer DEFAULT 1 NOT NULL,
  "model_id" character varying(64),
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_step_sign_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_step_sign_user_tenant_id ON fe_wf_step_sign_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_sign_del ON fe_wf_step_sign_user USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sign_inst ON fe_wf_step_sign_user USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_sign_step ON fe_wf_step_sign_user USING btree (step_id);
CREATE INDEX IF NOT EXISTS idx_sign_task_id ON fe_wf_step_sign_user USING btree (task_id);
CREATE INDEX IF NOT EXISTS idx_sign_user ON fe_wf_step_sign_user USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_step_sign_user_inst_step ON fe_wf_step_sign_user USING btree (inst_id, step_id);
CREATE INDEX IF NOT EXISTS idx_step_sign_user_inst_step_user_type ON fe_wf_step_sign_user USING btree (inst_id, step_id, user_type);
CREATE INDEX IF NOT EXISTS idx_step_sign_user_inst_ver ON fe_wf_step_sign_user USING btree (inst_id, proc_version);
CREATE UNIQUE INDEX IF NOT EXISTS uk_sign_inst_step_user_type ON fe_wf_step_sign_user USING btree (inst_id, step_id, user_id, user_type) WHERE (del_flag = 0);
COMMENT ON TABLE "fe_wf_step_sign_user" IS '步骤会签人员表';
COMMENT ON COLUMN "fe_wf_step_sign_user"."user_type" IS '办理人类型: 1-主办人, 2-经办人';
COMMENT ON COLUMN "fe_wf_step_sign_user"."deal_status" IS '办理状态: 0-未办理, 1-已办理';
COMMENT ON COLUMN "fe_wf_step_sign_user"."urge_num" IS '该待办人被催办的次数';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_submit_snapshot_id_seq";
-- fe_wf_submit_snapshot
CREATE TABLE IF NOT EXISTS "fe_wf_submit_snapshot" (
  "id" bigint DEFAULT nextval('fe_wf_submit_snapshot_id_seq'::regclass) NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "task_id" character varying(64),
  "step_id" character varying(64),
  "user_id" character varying(64),
  "action" character varying(64),
  "before_json" text,
  "after_json" text,
  "db_state_json" text,
  "healthy" boolean,
  "issues" text,
  "created_at" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_submit_snapshot_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_submit_snapshot_tenant_id ON fe_wf_submit_snapshot USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_submit_snapshot_inst ON fe_wf_submit_snapshot USING btree (inst_id);

CREATE SEQUENCE IF NOT EXISTS "fe_wf_subscribe_id_seq";
-- fe_wf_subscribe
CREATE TABLE IF NOT EXISTS "fe_wf_subscribe" (
  "id" bigint DEFAULT nextval('fe_wf_subscribe_id_seq'::regclass) NOT NULL,
  "subscribe_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "subscribe_type" character varying(32) DEFAULT ''::character varying NOT NULL,
  "proc_key" character varying(255),
  "proc_id" character varying(64),
  "proc_name" character varying(255),
  "inst_id" character varying(64),
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(128),
  "status" character varying(16) DEFAULT 'ACTIVE'::character varying NOT NULL,
  "notify_types" character varying(64) DEFAULT 'IN_APP'::character varying,
  "subscribe_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "unsubscribe_time" timestamp(6) without time zone,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 0,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_subscribe_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_sub_del ON fe_wf_subscribe USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_sub_inst ON fe_wf_subscribe USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_sub_proc_key ON fe_wf_subscribe USING btree (proc_key);
CREATE INDEX IF NOT EXISTS idx_sub_status ON fe_wf_subscribe USING btree (status);
CREATE INDEX IF NOT EXISTS idx_sub_type ON fe_wf_subscribe USING btree (subscribe_type);
CREATE INDEX IF NOT EXISTS idx_sub_user ON fe_wf_subscribe USING btree (user_id);
COMMENT ON TABLE "fe_wf_subscribe" IS '流程订阅表';
COMMENT ON COLUMN "fe_wf_subscribe"."subscribe_type" IS '订阅类型: PROCESS_DEF-按流程定义, PROCESS_INST-按流程实例';
COMMENT ON COLUMN "fe_wf_subscribe"."notify_types" IS '通知方式: IN_APP-站内信, SMS-短信, EMAIL-邮件, ALL-全部';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_subscribe_notify_id_seq";
-- fe_wf_subscribe_notify
CREATE TABLE IF NOT EXISTS "fe_wf_subscribe_notify" (
  "id" bigint DEFAULT nextval('fe_wf_subscribe_notify_id_seq'::regclass) NOT NULL,
  "notify_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "subscribe_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "event_type" character varying(32) DEFAULT ''::character varying NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(128),
  "title" character varying(256),
  "content" text,
  "notify_type" character varying(32) DEFAULT 'IN_APP'::character varying,
  "send_status" character varying(16) DEFAULT 'PENDING'::character varying,
  "send_time" timestamp(6) without time zone,
  "read_status" character varying(16) DEFAULT 'UNREAD'::character varying,
  "read_time" timestamp(6) without time zone,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 0,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_subscribe_notify_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_notify_del ON fe_wf_subscribe_notify USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_notify_event ON fe_wf_subscribe_notify USING btree (event_type);
CREATE INDEX IF NOT EXISTS idx_notify_inst ON fe_wf_subscribe_notify USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_notify_read ON fe_wf_subscribe_notify USING btree (read_status);
CREATE INDEX IF NOT EXISTS idx_notify_status ON fe_wf_subscribe_notify USING btree (send_status);
CREATE INDEX IF NOT EXISTS idx_notify_sub ON fe_wf_subscribe_notify USING btree (subscribe_id);
CREATE INDEX IF NOT EXISTS idx_notify_user ON fe_wf_subscribe_notify USING btree (user_id);
COMMENT ON TABLE "fe_wf_subscribe_notify" IS '订阅通知记录表';
COMMENT ON COLUMN "fe_wf_subscribe_notify"."event_type" IS '事件类型: START-发起, APPROVE-审批, REJECT-驳回, COMPLETE-完成, COMMENT-评论';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_task_id_seq";
-- fe_wf_task
CREATE TABLE IF NOT EXISTS "fe_wf_task" (
  "id" bigint DEFAULT nextval('fe_wf_task_id_seq'::regclass) NOT NULL,
  "task_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "name" character varying(256),
  "description" character varying(1024),
  "process_instance_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_key" character varying(64) DEFAULT ''::character varying NOT NULL,
  "execution_id" character varying(64),
  "assignee" character varying(64),
  "owner" character varying(64),
  "candidate_user" character varying(64),
  "candidate_group" character varying(64),
  "priority" character varying(16) DEFAULT 'NORMAL'::character varying,
  "category" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "due_date" timestamp(6) without time zone,
  "claim_time" timestamp(6) without time zone,
  "suspension_state" character varying(16) DEFAULT '1'::character varying,
  "tenant_id" bigint DEFAULT 0,
  "create_by" character varying(64),
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "task_name" character varying(256),
  "task_def_key" character varying(64),
  "proc_inst_id" character varying(64),
  "proc_def_id" character varying(64),
  "proc_def_key" character varying(64),
  "status" integer DEFAULT 0,
  "task_type" character varying(32) DEFAULT 'normal'::character varying,
  "node_type" character varying(32),
  "candidate_users" character varying(512),
  "candidate_groups" character varying(512),
  "end_time" timestamp(6) without time zone,
  "business_key" character varying(64),
  "business_type" character varying(64),
  "remark" character varying(1024),
  CONSTRAINT "fe_wf_task_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_task_assignee ON fe_wf_task USING btree (assignee);
CREATE INDEX IF NOT EXISTS idx_task_candidate_user ON fe_wf_task USING btree (candidate_user);
CREATE INDEX IF NOT EXISTS idx_task_create ON fe_wf_task USING btree (create_time);
CREATE INDEX IF NOT EXISTS idx_task_def ON fe_wf_task USING btree (definition_key);
CREATE INDEX IF NOT EXISTS idx_task_del ON fe_wf_task USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_task_inst ON fe_wf_task USING btree (process_instance_id);
COMMENT ON TABLE "fe_wf_task" IS '流程任务表';

-- fe_wf_temp_sign_user
CREATE TABLE IF NOT EXISTS "fe_wf_temp_sign_user" (
  "id" bigint NOT NULL,
  "temp_sign_user_id" character varying(128),
  "inst_id" character varying(128),
  "proc_key" character varying(128),
  "step_id" character varying(128),
  "step_name" character varying(256),
  "user_id" character varying(128),
  "user_name" character varying(256),
  "task_id" character varying(128),
  "parent_task_id" character varying(128),
  "add_user_id" character varying(128),
  "add_user_name" character varying(256),
  "add_time" timestamp(6) without time zone,
  "deal_status" integer,
  "deal_time" timestamp(6) without time zone,
  "deal_opinion" text,
  "approval_result" integer,
  "valid_status" integer,
  "affect_flow" integer,
  "remark" character varying(1000),
  "del_flag" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_temp_sign_user_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_temp_sign_user_instid ON fe_wf_temp_sign_user USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_temp_sign_user_tenant_id ON fe_wf_temp_sign_user USING btree (tenant_id);
CREATE INDEX IF NOT EXISTS idx_temp_sign_user_inst_step_del ON fe_wf_temp_sign_user USING btree (inst_id, step_id) WHERE (del_flag = 0);

-- fe_wf_timing_submit
CREATE TABLE IF NOT EXISTS "fe_wf_timing_submit" (
  "id" bigint NOT NULL,
  "inst_id" character varying(128),
  "proc_id" character varying(128),
  "step_id" character varying(128),
  "step_instance_id" character varying(128),
  "submit_time" timestamp(6) without time zone,
  "task_id" character varying(128),
  "submit_user" character varying(128),
  "status" integer,
  "form_data" text,
  "remark" character varying(1000),
  "tenant_id" bigint,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_timing_submit_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_timing_submit_instid ON fe_wf_timing_submit USING btree (inst_id);

-- fe_wf_timing_submit_rule
CREATE TABLE IF NOT EXISTS "fe_wf_timing_submit_rule" (
  "id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "definition_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "enabled" integer DEFAULT 0,
  "rules_json" text,
  "step_defaults_json" text,
  "create_by" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_by" character varying(64),
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 0,
  "del_flag" integer DEFAULT 0,
  "proc_version" integer DEFAULT 1 NOT NULL,
  CONSTRAINT "fe_wf_timing_submit_rule_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_timing_rule_del ON fe_wf_timing_submit_rule USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_timing_rule_enabled ON fe_wf_timing_submit_rule USING btree (enabled);
CREATE INDEX IF NOT EXISTS idx_timing_rule_tenant ON fe_wf_timing_submit_rule USING btree (tenant_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_timing_rule_def_version ON fe_wf_timing_submit_rule USING btree (definition_id, proc_version) WHERE (del_flag = 0);
COMMENT ON TABLE "fe_wf_timing_submit_rule" IS 'Timing submit rule config table';
COMMENT ON COLUMN "fe_wf_timing_submit_rule"."proc_version" IS '流程定义版本号，从1开始；定时提交配置按 (definition_id, proc_version) 隔离';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_urge_record_id_seq";
-- fe_wf_urge_record
CREATE TABLE IF NOT EXISTS "fe_wf_urge_record" (
  "id" bigint DEFAULT nextval('fe_wf_urge_record_id_seq'::regclass) NOT NULL,
  "record_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_id" character varying(64),
  "proc_key" character varying(100),
  "step_id" character varying(64),
  "step_name" character varying(100),
  "task_id" character varying(64),
  "urge_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "urge_user_name" character varying(100),
  "target_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "target_user_name" character varying(100),
  "urge_type" character varying(20) DEFAULT 'SINGLE'::character varying,
  "urge_remark" text,
  "urge_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "result_code" character varying(20) DEFAULT 'SUCCESS'::character varying,
  "result_msg" character varying(200),
  "notify_id" character varying(64),
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 1,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_urge_record_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_urge_record_inst_id ON fe_wf_urge_record USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_urge_record_target_user_id ON fe_wf_urge_record USING btree (target_user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_urge_record_urge_time ON fe_wf_urge_record USING btree (urge_time);
CREATE INDEX IF NOT EXISTS idx_fe_wf_urge_record_urge_user_id ON fe_wf_urge_record USING btree (urge_user_id);
CREATE INDEX IF NOT EXISTS idx_urge_del ON fe_wf_urge_record USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_urge_inst ON fe_wf_urge_record USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_urge_proc ON fe_wf_urge_record USING btree (proc_id);
CREATE INDEX IF NOT EXISTS idx_urge_target_user ON fe_wf_urge_record USING btree (target_user_id);
CREATE INDEX IF NOT EXISTS idx_urge_time ON fe_wf_urge_record USING btree (urge_time);
CREATE INDEX IF NOT EXISTS idx_urge_urge_user ON fe_wf_urge_record USING btree (urge_user_id);
COMMENT ON TABLE "fe_wf_urge_record" IS '流程催办记录表';
COMMENT ON COLUMN "fe_wf_urge_record"."record_id" IS '记录唯一ID(UUID)';
COMMENT ON COLUMN "fe_wf_urge_record"."inst_id" IS '流程实例ID';
COMMENT ON COLUMN "fe_wf_urge_record"."proc_id" IS '流程定义ID';
COMMENT ON COLUMN "fe_wf_urge_record"."proc_key" IS '流程定义Key';
COMMENT ON COLUMN "fe_wf_urge_record"."step_id" IS '当前步骤定义Key';
COMMENT ON COLUMN "fe_wf_urge_record"."step_name" IS '当前步骤名称';
COMMENT ON COLUMN "fe_wf_urge_record"."task_id" IS 'Flowable任务ID';
COMMENT ON COLUMN "fe_wf_urge_record"."urge_user_id" IS '催办人ID(发起催办的用户)';
COMMENT ON COLUMN "fe_wf_urge_record"."urge_user_name" IS '催办人姓名';
COMMENT ON COLUMN "fe_wf_urge_record"."target_user_id" IS '被催办人ID(接收催办的用户)';
COMMENT ON COLUMN "fe_wf_urge_record"."target_user_name" IS '被催办人姓名';
COMMENT ON COLUMN "fe_wf_urge_record"."urge_type" IS '催办类型: SINGLE-单独催办一人, ALL-催办全部待办人';
COMMENT ON COLUMN "fe_wf_urge_record"."urge_remark" IS '催办备注信息';
COMMENT ON COLUMN "fe_wf_urge_record"."urge_time" IS '催办操作时间';
COMMENT ON COLUMN "fe_wf_urge_record"."result_code" IS '催办结果: SUCCESS-成功, FAILED-失败, SKIPPED-跳过(已在限流)';
COMMENT ON COLUMN "fe_wf_urge_record"."result_msg" IS '结果详细消息';
COMMENT ON COLUMN "fe_wf_urge_record"."notify_id" IS '关联的通知记录ID';
COMMENT ON COLUMN "fe_wf_urge_record"."tenant_id" IS '租户ID';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_urgency_change_log_id_seq";
-- fe_wf_urgency_change_log
CREATE TABLE IF NOT EXISTS "fe_wf_urgency_change_log" (
  "id" bigint DEFAULT nextval('fe_wf_urgency_change_log_id_seq'::regclass) NOT NULL,
  "log_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "inst_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "proc_key" character varying(255),
  "old_urgency" character varying(32),
  "old_urgency_name" character varying(64),
  "new_urgency" character varying(32) DEFAULT ''::character varying NOT NULL,
  "new_urgency_name" character varying(64),
  "change_user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "change_user_name" character varying(128),
  "change_reason" character varying(500),
  "change_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP NOT NULL,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" bigint DEFAULT 0,
  "del_flag" integer DEFAULT 0,
  CONSTRAINT "fe_wf_urgency_change_log_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_urgency_log_del ON fe_wf_urgency_change_log USING btree (del_flag);
CREATE INDEX IF NOT EXISTS idx_urgency_log_inst ON fe_wf_urgency_change_log USING btree (inst_id);
CREATE INDEX IF NOT EXISTS idx_urgency_log_proc ON fe_wf_urgency_change_log USING btree (proc_id);
CREATE INDEX IF NOT EXISTS idx_urgency_log_time ON fe_wf_urgency_change_log USING btree (change_time);
CREATE INDEX IF NOT EXISTS idx_urgency_log_user ON fe_wf_urgency_change_log USING btree (change_user_id);
COMMENT ON TABLE "fe_wf_urgency_change_log" IS '紧急程度变更日志表';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_stamp_seq";
-- fe_wf_user_stamp_png
CREATE TABLE IF NOT EXISTS "fe_wf_user_stamp_png" (
  "id" bigint DEFAULT nextval('fe_wf_stamp_seq'::regclass) NOT NULL,
  "user_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "user_name" character varying(100),
  "stamp_name" character varying(100) DEFAULT ''::character varying NOT NULL,
  "stamp_url" character varying(500) DEFAULT ''::character varying NOT NULL,
  "is_default" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "del_flag" integer DEFAULT 0,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_user_stamp_png_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_stamp_user ON fe_wf_user_stamp_png USING btree (user_id);
CREATE INDEX IF NOT EXISTS idx_fe_wf_user_stamp_png_tenant_id ON fe_wf_user_stamp_png USING btree (tenant_id);
COMMENT ON TABLE "fe_wf_user_stamp_png" IS '用户印章表';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."id" IS '主键ID';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."user_id" IS '用户ID';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."user_name" IS '用户名称';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."stamp_name" IS '印章名称';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."stamp_url" IS '印章图片URL';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."is_default" IS '是否默认: 0-否, 1-是';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."create_time" IS '创建时间';
COMMENT ON COLUMN "fe_wf_user_stamp_png"."del_flag" IS '删除标志: 0-正常, 1-已删除';

CREATE SEQUENCE IF NOT EXISTS "fe_wf_work_name_config_id_seq";
-- fe_wf_work_name_config
CREATE TABLE IF NOT EXISTS "fe_wf_work_name_config" (
  "id" bigint DEFAULT nextval('fe_wf_work_name_config_id_seq'::regclass) NOT NULL,
  "proc_id" character varying(64) DEFAULT ''::character varying NOT NULL,
  "auto_begin_number" integer DEFAULT 1,
  "auto_number_length" integer DEFAULT 4,
  "work_name_expression" text,
  "max_number" integer DEFAULT 0,
  "create_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "update_time" timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
  "tenant_id" character varying(20) DEFAULT '000000'::character varying NOT NULL,
  CONSTRAINT "fe_wf_work_name_config_pkey" PRIMARY KEY ("id")
);
CREATE INDEX IF NOT EXISTS idx_fe_wf_work_name_config_tenant_id ON fe_wf_work_name_config USING btree (tenant_id);
CREATE UNIQUE INDEX IF NOT EXISTS idx_work_name_proc_id ON fe_wf_work_name_config USING btree (proc_id);
COMMENT ON TABLE "fe_wf_work_name_config" IS '工作名称表达式配置表';

