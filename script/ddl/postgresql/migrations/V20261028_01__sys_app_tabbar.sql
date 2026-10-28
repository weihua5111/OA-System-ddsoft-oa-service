-- ============================================================
-- 20261028-chenweihua：App 端底部导航配置表 sys_app_tabbar 建表 + 种子数据
--
-- 放置位置（必须在本目录，不是 db/migration/）：
--   application.yml 里 spring.flyway.locations = filesystem:script/ddl/postgresql/migrations，
--   db/migration/ 下的脚本 Flyway 根本不读（.gitignore L130-L136 注释、
--   docs/svc-basic配置后端化整改报告.md 的 P1-2 都记录了这一点）。
--   只有放在本目录，后端重启时才会自动建表，/fe/app/tabbar/tabs 的报错才会消失。
--   版本号 20261028.01：本目录已应用到 20261026.09，新号在其之后。
--
-- 背景（报错根因）：
--   后端日志 17:41:29 报
--     请求地址 '/fe/app/tabbar/tabs'，数据访问异常
--     org.postgresql.util.PSQLException: 错误: 关系 "sys_app_tabbar" 不存在
--   AppTabbarMapper.xml 的 4 个 select 全部是 `SELECT * FROM sys_app_tabbar`，
--   但 baseline（db/baseline/schema-baseline-20261018.sql）里只有 sys_mobile_tabbar，
--   从来没有 sys_app_tabbar —— 实体 AppTabbar、Controller、Service 都写好了，
--   表却漏建了，属于「代码先行、DDL 缺失」。本脚本补齐这张表。
--
-- 设计约束（逐条对照代码，不凭猜测）：
--   1. 列名/类型严格对齐 AppTabbarMapper.xml 的 BaseResultMap 与
--      AppTabbar.java 的 Java 类型（36 列，一个不多一个不少）：
--        - Long    → bigint
--        - Integer → integer
--        - String  → character varying(n) / char(1)
--        - LocalDateTime → timestamp(6) without time zone
--   2. del_flag 用 character(1) DEFAULT '0'：实体是 @TableLogic String，
--      Mapper 里写的是 `del_flag = '0'`，与同族表 sys_mobile_tabbar 完全一致。
--   3. enabled 用 char(1)：实体是 String，Mapper 写的是 `enabled = '1'`。
--   4. is_check 用 integer：实体是 Integer（不是 String），H5 侧按「1 显示 / 0 隐藏」消费。
--   5. tenant_id 用 bigint DEFAULT 0 NOT NULL：
--        - 实体声明 `Long tenantId`，bigint 与之精确匹配；
--          若用 varchar(20)，查询时 '000000'→Long 读成 0，回写时又写回 '0'，
--          后续 `tenant_id = '000000'` 就再也过滤不到这行（脏数据隐患）。
--        - 同族表 sys_mobile_tabbar 的 tenant_id 就是 bigint，且线上可正常查询，
--          本表沿用同一先例。
--        - 多租户插件 PlusTenantLineHandler.getTenantId() 恒返回
--          StringValue('000000')，SQL 里是字面量 `tenant_id = '000000'`；
--          PostgreSQL 会把未知类型字面量按列类型强制解析，bigint 列下即 0，
--          所以种子数据必须写 0（而不是 '000000'），两者匹配。
--        - 本表不在 application.yml 的 tenant.excludes 清单内，
--          租户条件必然注入，故 tenant_id 上建索引。
--   6. id 用 bigint，实体是 @TableId(IdType.ASSIGN_ID)（雪花由应用侧生成），
--      这里仍建序列并设为列默认值，与 sys_mobile_tabbar 保持同一写法，
--      便于人工/SQL 直接插入时无需显式给 id。
--
-- 幂等性：CREATE ... IF NOT EXISTS + INSERT ... SELECT ... WHERE NOT EXISTS，
--         事务包裹，可重复执行（种子行按主键 id 判存在，逻辑删除后重跑也不会撞主键）。
-- ============================================================

BEGIN;

-- ---------- 1. 序列（先建序列，供建表时的 DEFAULT nextval 引用） ----------
-- START WITH 100：种子数据占用 id 1~5，留 94 个空位，人工插入也不会撞号。
CREATE SEQUENCE IF NOT EXISTS public.sys_app_tabbar_id_seq
    START WITH 100
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

-- ---------- 2. 表结构 ----------
CREATE TABLE IF NOT EXISTS public.sys_app_tabbar (
    id                bigint         NOT NULL DEFAULT nextval('public.sys_app_tabbar_id_seq'::regclass),
    -- 基本配置
    name              character varying(50)   NOT NULL DEFAULT ''::character varying,
    title             character varying(50),
    url               character varying(255)  NOT NULL DEFAULT ''::character varying,
    type              character varying(20)   NOT NULL DEFAULT 'tab'::character varying,
    open_type         character varying(20)   DEFAULT '_self'::character varying,
    position          integer                 DEFAULT 1,
    -- 图标配置
    icon              character varying(255),
    selected_icon     character varying(255),
    icon_size         integer                 DEFAULT 22,
    show_icon         integer                 DEFAULT 1,
    icon_color        character varying(32)   DEFAULT '#999999'::character varying,
    -- 文字配置
    text              character varying(50),
    font_size         integer                 DEFAULT 10,
    text_color        character varying(32)   DEFAULT '#999999'::character varying,
    show_text         integer                 DEFAULT 1,
    -- 徽标配置
    badge             character varying(20),
    badge_color       character varying(32),
    show_badge        integer                 DEFAULT 0,
    -- 功能配置
    enabled           character(1)            DEFAULT '1'::bpchar,
    is_check          integer                 DEFAULT 1,
    show_red_dot      integer                 DEFAULT 0,
    -- 权限配置（生效范围，逗号/JSON 串，selectByUserId 走 LIKE 匹配）
    user_ids          character varying(2000),
    dept_ids          character varying(2000),
    role_ids          character varying(2000),
    -- 样式配置
    background_color  character varying(32)   DEFAULT '#FFFFFF'::character varying,
    border_color      character varying(32),
    custom_style      character varying(500),
    -- 通用字段
    sort              integer                 DEFAULT 0,
    remark            character varying(500),
    tenant_id         bigint                  DEFAULT 0 NOT NULL,
    create_by         character varying(64),
    create_time       timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    update_by         character varying(64),
    update_time       timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag          character(1)            DEFAULT '0'::bpchar,
    CONSTRAINT sys_app_tabbar_pkey PRIMARY KEY (id)
);

-- 序列归属 id 列：DROP 表时连带回收序列（重复执行只是重设归属，无副作用）
ALTER SEQUENCE public.sys_app_tabbar_id_seq OWNED BY public.sys_app_tabbar.id;

-- ---------- 3. 索引 ----------
-- 4 个 select 的 where 都带 type / del_flag，order by 都是 sort；
-- 组合索引 (type, sort) 一次覆盖 /tabs 与 /links 两条主路径。
CREATE INDEX IF NOT EXISTS idx_sys_app_tabbar_type ON public.sys_app_tabbar (type, sort);
-- 表未被 tenant.excludes 排除，全局租户插件每次查询都注入 tenant_id 条件
CREATE INDEX IF NOT EXISTS idx_sys_app_tabbar_tenant_id ON public.sys_app_tabbar (tenant_id);

-- ---------- 4. 列注释 ----------
COMMENT ON TABLE  public.sys_app_tabbar IS 'App端底部导航TabBar配置（uniapp，参考 sys_mobile_tabbar）';
COMMENT ON COLUMN public.sys_app_tabbar.id IS '主键，应用侧雪花生成（IdType.ASSIGN_ID）';
COMMENT ON COLUMN public.sys_app_tabbar.name IS 'TabBar名称（唯一，后台新增/修改时校验）';
COMMENT ON COLUMN public.sys_app_tabbar.title IS '页面标题';
COMMENT ON COLUMN public.sys_app_tabbar.url IS '页面路由路径，如 pages/index/index';
COMMENT ON COLUMN public.sys_app_tabbar.type IS '类型：tab-标签页，link-外链';
COMMENT ON COLUMN public.sys_app_tabbar.open_type IS '打开方式：_self-当前页，_blank-新窗口';
COMMENT ON COLUMN public.sys_app_tabbar.position IS '位置：1-底部固定，H5 侧据此换算 isFixed';
COMMENT ON COLUMN public.sys_app_tabbar.icon IS '默认图标名（不含斜杠时 H5 拼 /static/tabbar/<name>）';
COMMENT ON COLUMN public.sys_app_tabbar.selected_icon IS '选中态图标名';
COMMENT ON COLUMN public.sys_app_tabbar.icon_size IS '图标尺寸（px）';
COMMENT ON COLUMN public.sys_app_tabbar.show_icon IS '是否显示图标：1-显示，0-隐藏';
COMMENT ON COLUMN public.sys_app_tabbar.icon_color IS '图标颜色';
COMMENT ON COLUMN public.sys_app_tabbar.text IS '显示文字';
COMMENT ON COLUMN public.sys_app_tabbar.font_size IS '文字大小（px）';
COMMENT ON COLUMN public.sys_app_tabbar.text_color IS '文字颜色';
COMMENT ON COLUMN public.sys_app_tabbar.show_text IS '是否显示文字：1-显示，0-隐藏';
COMMENT ON COLUMN public.sys_app_tabbar.badge IS '徽标内容';
COMMENT ON COLUMN public.sys_app_tabbar.badge_color IS '徽标颜色';
COMMENT ON COLUMN public.sys_app_tabbar.show_badge IS '是否显示徽标：1-显示，0-隐藏';
COMMENT ON COLUMN public.sys_app_tabbar.enabled IS '是否启用：1-启用，0-停用（selectEnabled 过滤）';
COMMENT ON COLUMN public.sys_app_tabbar.is_check IS '是否在H5底部导航中展示：1-展示，0-隐藏';
COMMENT ON COLUMN public.sys_app_tabbar.show_red_dot IS '是否显示红点：1-显示，0-隐藏';
COMMENT ON COLUMN public.sys_app_tabbar.user_ids IS '生效用户ID串，空=全部用户';
COMMENT ON COLUMN public.sys_app_tabbar.dept_ids IS '生效部门ID串，空=全部部门';
COMMENT ON COLUMN public.sys_app_tabbar.role_ids IS '生效角色ID串，空=全部角色';
COMMENT ON COLUMN public.sys_app_tabbar.background_color IS '导航栏背景色';
COMMENT ON COLUMN public.sys_app_tabbar.border_color IS '导航栏边框色';
COMMENT ON COLUMN public.sys_app_tabbar.custom_style IS '自定义样式（JSON串）';
COMMENT ON COLUMN public.sys_app_tabbar.sort IS '排序号，升序';
COMMENT ON COLUMN public.sys_app_tabbar.remark IS '备注';
COMMENT ON COLUMN public.sys_app_tabbar.tenant_id IS '租户编号（0 = 默认租户 000000，与 bigint 列类型对应）';
COMMENT ON COLUMN public.sys_app_tabbar.create_by IS '创建者';
COMMENT ON COLUMN public.sys_app_tabbar.create_time IS '创建时间';
COMMENT ON COLUMN public.sys_app_tabbar.update_by IS '更新者';
COMMENT ON COLUMN public.sys_app_tabbar.update_time IS '更新时间';
COMMENT ON COLUMN public.sys_app_tabbar.del_flag IS '删除标志：0-未删除，1-已删除（@TableLogic）';

-- ---------- 5. 种子数据：5 个标签页 ----------
-- 取值来源（不是凭空造的）：
--   url / text  → appfa/src/pages.json 的 tabBar.list（首页/联系/办事/服务/我的）
--   icon / selected_icon → appfa/static/tabbar/ 下真实存在的 png 文件名
--   position=1 / is_check=1 / enabled='1' → H5 自定义导航栏的渲染前提
--   注：pages.json 里第 6 项 pages/webview/webview 无本地图标、且不属导航栏固定项，
--       故不种为 tab，需要外链时由后台以 type='link' 自行新增。
INSERT INTO sys_app_tabbar (
    id, name, title, url, type, open_type, position,
    icon, selected_icon, icon_size, show_icon, icon_color,
    text, font_size, text_color, show_text,
    badge, badge_color, show_badge,
    enabled, is_check, show_red_dot,
    background_color, border_color, sort, remark, tenant_id, create_by, create_time, del_flag
)
SELECT v.id, v.name, v.title, v.url, v.type, v.open_type, v.position,
       v.icon, v.selected_icon, v.icon_size, v.show_icon, v.icon_color,
       v.text, v.font_size, v.text_color, v.show_text,
       NULL, NULL, 0,
       '1', 1, 0,
       -- tenant_id=0 对应默认租户 '000000'（bigint 列）；create_by='1' 是 varchar 列，必须给字符串
       v.background_color, v.border_color, v.sort, v.remark, 0, '1', NOW(), '0'
FROM (VALUES
    (1, '首页', '首页', 'pages/index/index',   'tab', '_self', 1, 'home.png',    'home-active.png',    22, 1, '#999999', '首页', 10, '#999999', 1, '#FFFFFF', '#E5E5E5', 1, 'H5底部导航-首页'),
    (2, '联系', '联系', 'pages/contact/contact','tab', '_self', 1, 'contact.png', 'contact-active.png', 22, 1, '#999999', '联系', 10, '#999999', 1, '#FFFFFF', '#E5E5E5', 2, 'H5底部导航-联系（IM消息列表）'),
    (3, '办事', '办事', 'pages/create/create',  'tab', '_self', 1, 'create.png',  'create-active.png',  22, 1, '#999999', '办事', 10, '#999999', 1, '#FFFFFF', '#E5E5E5', 3, 'H5底部导航-办事'),
    (4, '服务', '服务', 'pages/service/service','tab', '_self', 1, 'service.png', 'service-active.png', 22, 1, '#999999', '服务', 10, '#999999', 1, '#FFFFFF', '#E5E5E5', 4, 'H5底部导航-服务'),
    (5, '我的', '我的', 'pages/mine/mine',      'tab', '_self', 1, 'mine.png',    'mine-active.png',    22, 1, '#999999', '我的', 10, '#999999', 1, '#FFFFFF', '#E5E5E5', 5, 'H5底部导航-我的')
) AS v(id, name, title, url, type, open_type, position,
       icon, selected_icon, icon_size, show_icon, icon_color,
       text, font_size, text_color, show_text,
       background_color, border_color, sort, remark)
-- 按主键判存在：重跑不重复插，行被逻辑删除后重跑也不会撞主键
WHERE NOT EXISTS (SELECT 1 FROM sys_app_tabbar t WHERE t.id = v.id);

-- ---------- 6. 权限码种子 ----------
-- 背景：AppTabbarController 用了 app:tabbar:list/query/add/edit/remove 五个权限码，
--       但 sys_menu 从未登记（全库检索无 app:tabbar 记录），
--       非超管角色无法被分配；其中 /fe/app/tabbar/tabs 走 app:tabbar:list，
--       未登记时超管可放行、普通角色直接 403。
-- 约定：与 V20261020_27__sys_icon_permissions.sql 同风格——幂等（WHERE NOT EXISTS）、
--       事务包裹；全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--       menu_id 取 10201-10205：9xxx 已排到 9999，10xxx 被 CRM 权限占到 10143
--       （见 V20261026_02__crm_permissions.sql），10200 起实测空闲；
--       超级管理员 role_id=1 同步绑定。
--       sys_menu.create_by 是 bigint，故这里可以写整数 1；
--       上面 sys_app_tabbar.create_by 是 varchar，必须写 '1'（PG 无 int→varchar 赋值转换）。
INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 10201, 'App导航查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'app:tabbar:list', '#', 1, NOW(),
       'AppTabbarController.java /fe/app/tabbar/tabs 等列表类接口', 500, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'app:tabbar:list');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 10202, 'App导航详情', 1, '', NULL, '1', '0',
       'F', '0', '0', 'app:tabbar:query', '#', 1, NOW(),
       'AppTabbarController.java /fe/app/tabbar/{id}', 501, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'app:tabbar:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 10203, 'App导航新增', 1, '', NULL, '1', '0',
       'F', '0', '0', 'app:tabbar:add', '#', 1, NOW(),
       'AppTabbarController.java POST /fe/app/tabbar', 502, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'app:tabbar:add');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 10204, 'App导航修改', 1, '', NULL, '1', '0',
       'F', '0', '0', 'app:tabbar:edit', '#', 1, NOW(),
       'AppTabbarController.java PUT /fe/app/tabbar', 503, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'app:tabbar:edit');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 10205, 'App导航删除', 1, '', NULL, '1', '0',
       'F', '0', '0', 'app:tabbar:remove', '#', 1, NOW(),
       'AppTabbarController.java /fe/app/tabbar/{id} 与 /batch', 504, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'app:tabbar:remove');

-- 超级管理员 role_id=1 绑定（按 perms 反查 menu_id，避免硬编码区间与已有数据冲突）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.perms IN ('app:tabbar:list', 'app:tabbar:query', 'app:tabbar:add', 'app:tabbar:edit', 'app:tabbar:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
