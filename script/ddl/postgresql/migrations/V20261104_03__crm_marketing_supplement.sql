-- =============================================================================
-- CMR 模块 · 迁移：营销补充域（模板库 / 模板分类 / 自动祝福配置 / 节假日清单）
-- 20261101-chenweihua（BP-07）
--
-- 背景（BP-07）：
--   原型里有三块「页面结构做完了但没有数据源」的地方：
--
--   ① 《短信模板》《邮件模板》两页 + 内嵌的《模板分类管理》面板 ——
--      前端用会话内数组 + TEMPLATE_CATEGORY_PRESET 假数据撑着，
--      保存只弹「后端未就绪」。⇒ 库里没有任何模板表 / 模板分类表。
--   ② 《生日自动祝福功能设置》《节假日自动祝福功能设置》两页 ——
--      表单收集了客户范围 / 客户属性 / 联系人口径 / 短信内容 / 邮件内容 / 发送时间，
--      「保存」按钮弹「后端暂无祝福配置表」，**零请求**。
--      节日清单也是原型预置常量（BLESS_HOLIDAY_PRESET），不是后端数据。
--   ③ 《祝福记录》（祝福发送记录）页与《客户关怀》页的「祝福发送记录」页签 ——
--      「接收号码或邮件地址」「发送状态」两列恒显示「—」，
--      因为 fe_crm_customer_care 既没有号码/邮箱列，也没有发送结果列。
--
-- 另外两个真缺口：
--   ④ fe_crm_customer_care 的「发送状态」筛选位是**禁用**的 ——
--      CustomerCareQuery 没有 sendStatus 入参（BP-07 验收⑤）。
--   ⑤ fe_crm_sms_task / fe_crm_email_task 的状态机在「待发送」断头 ——
--      MassSendStatusEnum.SENT 全工程无写入点，也没有 /send 端点，
--      审核通过后单据永远停在「待发送」，原型的「已发送 / 发送时间 / 到达条数」三列永远空着。
--
-- 口径决定（写在这里，避免以后各说各话）：
--   · **模板分类一张表 + category_type 列区分短信/邮件**：
--     原型两个《分类管理》面板同构（6 列 / 同一套表单），且分类名两边会重名
--     （短信侧叫「祝福短信」、邮件侧也叫「祝福短信」），
--     分成两张表就得分叉两套 CRUD 与两套前端页面。
--   · **短信模板与邮件模板分两张表**：
--     字段形状不同（短信只有「模板内容」，邮件有「模板标题 + 模板正文」），
--     硬塞一张表会多出一堆恒为空的列。
--   · **自动祝福配置一张表 + config_kind 列区分生日/节假日**：
--     两页字段几乎完全相同（原型《节假日》页的「短信内容」默认值甚至还是生日那句），
--     差异只有「邮件标题」文案与变量说明里的第 4 条 {节日名}。
--   · **发送仍是落库模拟，不接宿主真实通道**：
--     宿主有真通道（flowengine-common-sms 基于 SMS4J / flowengine-common-mail 基于 JakartaMail），
--     但 CRM 模块既没依赖它们、也没引用它们，且环境里没有服务商配置；
--     真发短信/邮件是对外产生副作用的动作，不该在没有配置与授权时默认打开。
--     通道对接属于 BP-06（批量导入 + 通道集成）的范围。
--     ⇒ 本次把「待发送 → 已发送」的状态流转补齐（send_time / sent_count / arrive_count 落库），
--       前端在发送处如实标注「落库模拟，未接真实通道」。
--
-- 幂等：CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS /
--       ALTER TABLE ... ADD COLUMN IF NOT EXISTS / 权限种子按 perms 判重，
--       重复执行结果一致。
--
-- 权限码：menu_id 10144 起（V20261026_02 用到 10143）。
-- =============================================================================

BEGIN;
-- ----------------------------------------------------------------------------
-- 1) 模板分类（短信 / 邮件共用一张表，用 category_type 区分）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_template_category (
    id            bigint        NOT NULL,
    category_name varchar(128) NOT NULL,
    category_type varchar(16)  NOT NULL DEFAULT 'sms',
    enabled       varchar(1)   NOT NULL DEFAULT '1',
    remark        varchar(500),
    sort_order    int          NOT NULL DEFAULT 0,
    del_flag      varchar(1)   NOT NULL DEFAULT '0',
    tenant_id     varchar(20),
    version       int          NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp    NOT NULL DEFAULT now(),
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_crm_template_category PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_template_category IS 'CRM 模板分类（短信 / 邮件共用，category_type 区分）';
COMMENT ON COLUMN fe_crm_template_category.category_type IS '分类类型：sms 短信模板 / email 邮件模板';
COMMENT ON COLUMN fe_crm_template_category.enabled IS '启用分类：1 启用 / 0 停用（停用后不在新建模板的下拉里出现）';

CREATE INDEX IF NOT EXISTS idx_crm_template_category_type
    ON fe_crm_template_category (category_type, del_flag);

-- ----------------------------------------------------------------------------
-- 2) 短信模板
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_sms_template (
    id               bigint         NOT NULL,
    template_content varchar(1000)  NOT NULL,
    category_id      bigint,
    del_flag         varchar(1)    NOT NULL DEFAULT '0',
    tenant_id        varchar(20),
    version          int           NOT NULL DEFAULT 0,
    create_by        bigint,
    create_time      timestamp     NOT NULL DEFAULT now(),
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_crm_sms_template PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_sms_template IS 'CRM 短信模板库（原型《短信模板》）';

CREATE INDEX IF NOT EXISTS idx_crm_sms_template_category ON fe_crm_sms_template (category_id);

-- ----------------------------------------------------------------------------
-- 3) 邮件模板
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_email_template (
    id               bigint        NOT NULL,
    template_title   varchar(128)  NOT NULL,
    template_content text,
    category_id      bigint,
    del_flag         varchar(1)   NOT NULL DEFAULT '0',
    tenant_id        varchar(20),
    version          int          NOT NULL DEFAULT 0,
    create_by        bigint,
    create_time      timestamp    NOT NULL DEFAULT now(),
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_crm_email_template PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_email_template IS 'CRM 邮件模板库（原型《邮件模板》）';

CREATE INDEX IF NOT EXISTS idx_crm_email_template_category ON fe_crm_email_template (category_id);

-- ----------------------------------------------------------------------------
-- 4) 自动祝福配置（生日 / 节假日共用一张表，用 config_kind 区分）
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_blessing_config (
    id               bigint         NOT NULL,
    config_kind      varchar(16)    NOT NULL,
    scope_type       varchar(16)    NOT NULL DEFAULT 'all',
    customer_filters jsonb,
    contact_mode     varchar(16)    NOT NULL DEFAULT 'primary',
    sms_enabled      varchar(1)    NOT NULL DEFAULT '0',
    sms_content      varchar(1000),
    email_enabled    varchar(1)    NOT NULL DEFAULT '0',
    sender_email     varchar(128),
    email_title      varchar(256),
    email_content    text,
    send_time        varchar(8),
    enabled          varchar(1)    NOT NULL DEFAULT '0',
    del_flag         varchar(1)    NOT NULL DEFAULT '0',
    tenant_id        varchar(20),
    version          int           NOT NULL DEFAULT 0,
    create_by        bigint,
    create_time      timestamp     NOT NULL DEFAULT now(),
    update_by        bigint,
    update_time      timestamp,
    CONSTRAINT pk_fe_crm_blessing_config PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_blessing_config IS 'CRM 自动祝福功能设置（生日 / 节假日共用，config_kind 区分）';
COMMENT ON COLUMN fe_crm_blessing_config.config_kind IS '配置类型：birthday 生日 / holiday 节假日';
COMMENT ON COLUMN fe_crm_blessing_config.scope_type IS '客户范围：all 全部客户 / specified 指定客户';
COMMENT ON COLUMN fe_crm_blessing_config.customer_filters IS '客户属性筛选（客户状态 / 类型 / 星级 / 来源 / 企业规模 / 关注状态），留空表示不限';
COMMENT ON COLUMN fe_crm_blessing_config.contact_mode IS '联系人口径：primary 首要联系人 / all 全部联系人';
COMMENT ON COLUMN fe_crm_blessing_config.send_time IS '发送时间（HH:mm，09:00 ~ 23:00 整点）';
COMMENT ON COLUMN fe_crm_blessing_config.enabled IS '自动祝福总开关：1 启用 / 0 停用';

-- 一个类型只允许有一条有效配置（软删除的旧行不占位）
CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_blessing_config_kind
    ON fe_crm_blessing_config (config_kind) WHERE del_flag = '0';

-- ----------------------------------------------------------------------------
-- 5) 节假日清单
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_crm_blessing_holiday (
    id            bigint        NOT NULL,
    holiday_name  varchar(64)   NOT NULL,
    date_type     varchar(16)   NOT NULL DEFAULT 'solar',
    date_month    int           NOT NULL,
    date_day      int           NOT NULL,
    date_text     varchar(64),
    sms_enabled   varchar(1)   NOT NULL DEFAULT '0',
    sms_content   varchar(1000),
    email_enabled varchar(1)   NOT NULL DEFAULT '0',
    email_content text,
    remark        varchar(500),
    sort_order    int           NOT NULL DEFAULT 0,
    del_flag      varchar(1)   NOT NULL DEFAULT '0',
    tenant_id     varchar(20),
    version       int          NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp    NOT NULL DEFAULT now(),
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_crm_blessing_holiday PRIMARY KEY (id)
);

COMMENT ON TABLE fe_crm_blessing_holiday IS 'CRM 节假日清单（原型《节假日自动祝福功能设置》的节日表格）';
COMMENT ON COLUMN fe_crm_blessing_holiday.date_type IS '日期类型：solar 公历 / lunar 农历';
COMMENT ON COLUMN fe_crm_blessing_holiday.date_month IS '月：公历月 或 农历月（正月=1 … 腊月=12）';
COMMENT ON COLUMN fe_crm_blessing_holiday.date_day IS '日：公历日 或 农历日（初一=1 … 三十=30）';
COMMENT ON COLUMN fe_crm_blessing_holiday.date_text IS '展示文案（原型表里的「农历 正月初一」这类写法）';

-- ----------------------------------------------------------------------------
-- 6) 客户关怀：补「接收号码或邮件地址」「发送状态」两列
-- ----------------------------------------------------------------------------
-- 20261101-chenweihua：这两列是原型《祝福记录》表头里的两列，
-- 此前前端永远显示「—」。原型《祝福记录》与《客户关怀》的「祝福发送记录」页签
-- 是同一份数据需求（两页列同名同序），所以落在 fe_crm_customer_care 上。
ALTER TABLE fe_crm_customer_care ADD COLUMN IF NOT EXISTS receiver    varchar(128);
ALTER TABLE fe_crm_customer_care ADD COLUMN IF NOT EXISTS send_status varchar(16);

COMMENT ON COLUMN fe_crm_customer_care.receiver IS '接收号码或邮件地址（祝福发送记录列）';
COMMENT ON COLUMN fe_crm_customer_care.send_status IS '发送状态：sent 发送成功 / failed 发送失败';

CREATE INDEX IF NOT EXISTS idx_crm_customer_care_send_status
    ON fe_crm_customer_care (send_status, del_flag);

-- ----------------------------------------------------------------------------
-- 7) 群发任务：记录用了哪个模板
-- ----------------------------------------------------------------------------
-- 20261101-chenweihua：原型《新建群发》面板里短信 / 邮件都带
-- 「从（短信|邮件）模板库选择」入口，《群发详情》邮件档也有一行「邮件模板：」。
-- 没有 template_id 就只能把模板内容抄进正文 —— 抄完之后
-- 「这单用的是哪个模板」就再也查不出来了。
ALTER TABLE fe_crm_sms_task   ADD COLUMN IF NOT EXISTS template_id bigint;
ALTER TABLE fe_crm_email_task ADD COLUMN IF NOT EXISTS template_id bigint;

COMMENT ON COLUMN fe_crm_sms_task.template_id IS '引用的短信模板 id（fe_crm_sms_template.id）';
COMMENT ON COLUMN fe_crm_email_task.template_id IS '引用的邮件模板 id（fe_crm_email_template.id）';

-- ----------------------------------------------------------------------------
-- 8) 权限码（menu_id 10144 起）
-- ----------------------------------------------------------------------------
-- ----------------------------------------------------------------------------
-- crm:sms-template:* —— 短信模板
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10144, '短信模板查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-template:list', '#', 1, NOW(), 'CRM 短信模板 查询', 600, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-template:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10145, '短信模板详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-template:query', '#', 1, NOW(), 'CRM 短信模板 详情', 601, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-template:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10146, '短信模板新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-template:add', '#', 1, NOW(), 'CRM 短信模板 新增', 602, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-template:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10147, '短信模板修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-template:edit', '#', 1, NOW(), 'CRM 短信模板 修改', 603, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-template:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10148, '短信模板删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-template:remove', '#', 1, NOW(), 'CRM 短信模板 删除', 604, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-template:remove');

-- ----------------------------------------------------------------------------
-- crm:email-template:* —— 邮件模板
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10149, '邮件模板查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-template:list', '#', 1, NOW(), 'CRM 邮件模板 查询', 605, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-template:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10150, '邮件模板详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-template:query', '#', 1, NOW(), 'CRM 邮件模板 详情', 606, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-template:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10151, '邮件模板新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-template:add', '#', 1, NOW(), 'CRM 邮件模板 新增', 607, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-template:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10152, '邮件模板修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-template:edit', '#', 1, NOW(), 'CRM 邮件模板 修改', 608, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-template:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10153, '邮件模板删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-template:remove', '#', 1, NOW(), 'CRM 邮件模板 删除', 609, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-template:remove');

-- ----------------------------------------------------------------------------
-- crm:template-category:* —— 模板分类
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10154, '模板分类查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:template-category:list', '#', 1, NOW(), 'CRM 模板分类 查询', 610, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:template-category:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10155, '模板分类详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:template-category:query', '#', 1, NOW(), 'CRM 模板分类 详情', 611, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:template-category:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10156, '模板分类新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:template-category:add', '#', 1, NOW(), 'CRM 模板分类 新增', 612, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:template-category:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10157, '模板分类修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:template-category:edit', '#', 1, NOW(), 'CRM 模板分类 修改', 613, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:template-category:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10158, '模板分类删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:template-category:remove', '#', 1, NOW(), 'CRM 模板分类 删除', 614, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:template-category:remove');

-- ----------------------------------------------------------------------------
-- crm:blessing-config:* —— 自动祝福配置
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10159, '自动祝福配置读取', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-config:query', '#', 1, NOW(), 'CRM 自动祝福配置 读取', 615, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-config:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10160, '自动祝福配置保存', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-config:edit', '#', 1, NOW(), 'CRM 自动祝福配置 保存', 616, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-config:edit');

-- ----------------------------------------------------------------------------
-- crm:blessing-holiday:* —— 节假日清单
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10161, '节假日清单查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-holiday:list', '#', 1, NOW(), 'CRM 节假日清单 查询', 617, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-holiday:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10162, '节假日清单详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-holiday:query', '#', 1, NOW(), 'CRM 节假日清单 详情', 618, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-holiday:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10163, '节假日清单新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-holiday:add', '#', 1, NOW(), 'CRM 节假日清单 新增', 619, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-holiday:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10164, '节假日清单修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-holiday:edit', '#', 1, NOW(), 'CRM 节假日清单 修改', 620, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-holiday:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10165, '节假日清单删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:blessing-holiday:remove', '#', 1, NOW(), 'CRM 节假日清单 删除', 621, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:blessing-holiday:remove');

-- ----------------------------------------------------------------------------
-- crm:sms-task:* —— 短信群发
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10166, '短信群发发送', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:sms-task:send', '#', 1, NOW(), 'CRM 短信群发 发送', 622, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:sms-task:send');

-- ----------------------------------------------------------------------------
-- crm:email-task:* —— 邮件群发
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 10167, '邮件群发发送', 1, '', NULL, '1', '0', 'F', '0', '0', 'crm:email-task:send', '#', 1, NOW(), 'CRM 邮件群发 发送', 623, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'crm:email-task:send');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 10144 AND 10167
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
