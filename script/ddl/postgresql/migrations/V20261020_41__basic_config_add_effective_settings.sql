-- =====================================================================
-- 迁移：system_basic_config 补齐设置页全量生效配置 29 列
-- 日期：20261020
-- 作者：chenweihua
-- 背景：客户端（oa-electron）/#/seting 设置页存在大批配置项只有 localStorage
--       持久化、无后端通道（标签按钮、自定义按钮、右键菜单、悬浮设置、
--       黑白名单、访问监控、主题快照、登录信息可编辑字段等），
--       导致换端/清缓存后配置丢失，无法做到"配置 100% 保存后台"。
-- 影响：仅加列，全部可空，默认 NULL；老数据与既有 33 个数据字段不受影响；
--       客户端读取到 NULL 时保留本地值，读取到字符串（含空串/JSON）时以后端为权威。
-- 口径：数组类配置（按钮、菜单、名单、悬浮应用等）以 JSON 文本存 text 列，
--       布尔类沿用全表 smallint 1/0 口径；主题整包存 theme_snapshot（JSON 文本）；
--       列名与实体字段驼峰-下划线不对称处（float_show_text 等）实体已显式 @TableField。
-- 幂等：ADD COLUMN IF NOT EXISTS + COMMENT，可重复执行。
-- =====================================================================

-- ========== 标签栏按钮 / 自定义按钮 / 右键菜单 / 排除页面（8列） ==========
-- 20261020-chenweihua 「标签栏按钮」整组配置（含启用/文案/图标/位置/排序），JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS tab_bar_buttons text;
COMMENT ON COLUMN public.system_basic_config.tab_bar_buttons IS '标签栏按钮组配置：JSON数组文本，对应客户端 settings.tabBarButtons';

-- 自定义按钮总开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_button smallint;
COMMENT ON COLUMN public.system_basic_config.custom_button IS '自定义按钮总开关：1开启 0关闭';

-- 自定义按钮组（名称/URL/图标/打开方式等），JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_buttons text;
COMMENT ON COLUMN public.system_basic_config.custom_buttons IS '自定义按钮组配置：JSON数组文本，对应客户端 settings.customButtons';

-- 系统右键菜单项组（17项：刷新/复制/粘贴…），JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS context_menu_items text;
COMMENT ON COLUMN public.system_basic_config.context_menu_items IS '系统右键菜单项配置：JSON数组文本，对应客户端 settings.contextMenuItems';

-- 自定义右键菜单总开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_context_menu smallint;
COMMENT ON COLUMN public.system_basic_config.custom_context_menu IS '自定义右键菜单总开关：1开启 0关闭';

-- 自定义右键菜单项组，JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_context_menu_items text;
COMMENT ON COLUMN public.system_basic_config.custom_context_menu_items IS '自定义右键菜单项配置：JSON数组文本，对应客户端 settings.customContextMenuItems';

-- 排除系统右键菜单的页面名单，JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS excluded_pages text;
COMMENT ON COLUMN public.system_basic_config.excluded_pages IS '排除系统右键菜单页面名单：JSON数组文本，对应客户端 settings.excludedPages';

-- ========== 悬浮设置（10列） ==========
-- 启用悬浮球（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_enabled smallint;
COMMENT ON COLUMN public.system_basic_config.float_enabled IS '启用悬浮球：1开启 0关闭';

-- 悬浮球允许拖动（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS allow_drag smallint;
COMMENT ON COLUMN public.system_basic_config.allow_drag IS '悬浮球允许拖动：1开启 0关闭';

-- 悬浮球允许拖动2（第二个拖动开关，对应客户端 settings.allowDrag2，1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS allow_drag2 smallint;
COMMENT ON COLUMN public.system_basic_config.allow_drag2 IS '悬浮球允许拖动2：1开启 0关闭';

-- 悬浮球显示文字（列名加 float_ 前缀避免与按钮组内 showText 歧义，1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_show_text smallint;
COMMENT ON COLUMN public.system_basic_config.float_show_text IS '悬浮球显示文字：1开启 0关闭，对应客户端 settings.showText';

-- 悬浮球背景色
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_bg_color character varying(20);
COMMENT ON COLUMN public.system_basic_config.float_bg_color IS '悬浮球背景色（如 #007AFF）';

-- 悬浮球字体大小（带单位文本，如 14px）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_font_size character varying(20);
COMMENT ON COLUMN public.system_basic_config.float_font_size IS '悬浮球字体大小：文本含单位，对应客户端 settings.fontSize';

-- 悬浮球圆角度（带单位文本，如 8px）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_border_radius character varying(20);
COMMENT ON COLUMN public.system_basic_config.float_border_radius IS '悬浮球圆角度：文本含单位，对应客户端 settings.borderRadius';

-- 悬浮球宽度（带单位文本）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS float_width character varying(20);
COMMENT ON COLUMN public.system_basic_config.float_width IS '悬浮球宽度：文本含单位，对应客户端 settings.floatWidth';

-- 自定义悬浮应用总开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_float_app smallint;
COMMENT ON COLUMN public.system_basic_config.custom_float_app IS '自定义悬浮应用总开关：1开启 0关闭';

-- 自定义悬浮应用组（名称/URL/图标/打开方式），JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS custom_float_apps text;
COMMENT ON COLUMN public.system_basic_config.custom_float_apps IS '自定义悬浮应用组：JSON数组文本，对应客户端 settings.customFloatApps';

-- ========== 黑白名单（2列） ==========
-- 当前生效黑名单，JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS current_blacklist text;
COMMENT ON COLUMN public.system_basic_config.current_blacklist IS '当前生效URL黑名单：JSON数组文本，对应客户端 settings.currentBlacklist';

-- 当前生效白名单，JSON 数组文本
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS current_whitelist text;
COMMENT ON COLUMN public.system_basic_config.current_whitelist IS '当前生效URL白名单：JSON数组文本，对应客户端 settings.currentWhitelist';

-- ========== 访问监控（5列） ==========
-- 当前监控关键词
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS current_monitoring_keywords character varying(500);
COMMENT ON COLUMN public.system_basic_config.current_monitoring_keywords IS '当前访问监控关键词，对应客户端 settings.currentMonitoringKeywords';

-- 内容过滤开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS content_filtering smallint;
COMMENT ON COLUMN public.system_basic_config.content_filtering IS '内容过滤开关：1开启 0关闭';

-- 内容监控开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS content_monitoring smallint;
COMMENT ON COLUMN public.system_basic_config.content_monitoring IS '内容监控开关：1开启 0关闭';

-- 智能拦截开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS smart_interception smallint;
COMMENT ON COLUMN public.system_basic_config.smart_interception IS '智能拦截开关：1开启 0关闭';

-- 内容分析开关（1/0）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS content_analysis smallint;
COMMENT ON COLUMN public.system_basic_config.content_analysis IS '内容分析开关：1开启 0关闭';

-- ========== 主题快照（1列） ==========
-- 主题整包（currentThemeId/customTheme/styleOverrides/manuallySetColors）JSON 文本，
-- 客户端启动回读后按跨窗口同步同口径整包应用，避免逐色拆列
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS theme_snapshot text;
COMMENT ON COLUMN public.system_basic_config.theme_snapshot IS '主题快照：JSON文本{currentThemeId,customTheme,styleOverrides,manuallySetColors}，客户端启动整包回读应用';

-- ========== 登录信息可编辑字段（4列） ==========
-- 用户姓名（载荷键用 userName 避让行标题 name='实时保存配置'）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS user_name character varying(100);
COMMENT ON COLUMN public.system_basic_config.user_name IS '用户姓名（可编辑），对应客户端 settings.name';

-- 用户邮箱
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS user_email character varying(100);
COMMENT ON COLUMN public.system_basic_config.user_email IS '用户邮箱（可编辑），对应客户端 settings.email';

-- 头像地址（上传后可能是 dataURL，用 text）
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS avatar_url text;
COMMENT ON COLUMN public.system_basic_config.avatar_url IS '用户头像地址，对应客户端 settings.avatarUrl';

-- 后台服务器地址
ALTER TABLE public.system_basic_config ADD COLUMN IF NOT EXISTS backend_server character varying(500);
COMMENT ON COLUMN public.system_basic_config.backend_server IS '后台服务器地址（可编辑），对应客户端 settings.backendServer';
