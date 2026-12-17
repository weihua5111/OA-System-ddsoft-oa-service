-- ============================================================================
-- V20261216_03 Studio 模板市场 · 本地模板库 + 权限点
--
-- 背景：Studio 编辑器的「另存为模板」与模板市场安装都要落同一张本地模板表；
--   市场服务仍是独立部署的闭源服务，主项目只存「模板副本」，不存市场全量商品库。
--
-- 约定：
--   · 命名前缀沿用 fe_（与 fe_market_* 同风格）；
--   · 带 tenant_id：MyBatis-Plus 租户插件自动过滤与补列；安装器走 JdbcTemplate
--     原生 SQL 时必须显式带（见 JdbcLocalObjectPort）；
--   · 主键由应用侧雪花 ID 写入，不建序列；
--   · 不建逻辑删除列：模板是纯副本，删除即物理删行（与既有三类「卸载不删业务数据」不同）；
--   · 已应用的 V20261216_01 内容冻结，item_type 的取值说明在本文件里用 COMMENT 覆盖。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1) 本地模板库：另存为模板（source=local）与市场安装（source=market）同库同结构
-- ----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fe_studio_template (
    id             BIGINT       NOT NULL,
    tenant_id      VARCHAR(64)  NOT NULL DEFAULT '000000',
    name           VARCHAR(200) NOT NULL DEFAULT '',
    -- page=整页模板 / component=组件子树模板
    scope          VARCHAR(16)  NOT NULL DEFAULT 'component',
    description    VARCHAR(500) NOT NULL DEFAULT '',
    cover          VARCHAR(500) NOT NULL DEFAULT '',
    -- 模板内容 JSON 原文，后端不解析（节点口径由前端 pack.ts 决定）
    content        TEXT         NOT NULL DEFAULT '',
    -- local=本实例另存 / market=市场安装
    source         VARCHAR(16)  NOT NULL DEFAULT 'local',
    -- 市场来源信息；本地模板为空串
    item_id        VARCHAR(64)  NOT NULL DEFAULT '',
    version        VARCHAR(32)  NOT NULL DEFAULT '',
    latest_version VARCHAR(32)  NOT NULL DEFAULT '',
    status         VARCHAR(16)  NOT NULL DEFAULT 'active',
    create_by      VARCHAR(64)  NOT NULL DEFAULT '',
    create_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fe_studio_template_pkey PRIMARY KEY (id)
);

-- 列表按「租户 + 范围 + 状态」取，本地表只有 active 会被列出
CREATE INDEX IF NOT EXISTS idx_fe_studio_template_scope
    ON fe_studio_template (tenant_id, scope, status);

-- 卸载与更新提示按商品号反查本地副本
CREATE INDEX IF NOT EXISTS idx_fe_studio_template_item
    ON fe_studio_template (tenant_id, item_id);

COMMENT ON TABLE fe_studio_template IS 'Studio 本地模板库（另存为模板 + 市场安装的模板副本）';
COMMENT ON COLUMN fe_studio_template.scope IS 'page=整页模板 / component=组件子树模板';
COMMENT ON COLUMN fe_studio_template.content IS '模板内容 JSON 原文，后端不解析';
COMMENT ON COLUMN fe_studio_template.source IS 'local=本实例另存 / market=市场安装';
COMMENT ON COLUMN fe_studio_template.item_id IS '市场商品 ID；本地模板为空串';
COMMENT ON COLUMN fe_studio_template.latest_version IS '市场最新版本；只提示，不覆盖本地模板';
COMMENT ON COLUMN fe_studio_template.status IS 'active=可用 / off=停用';

-- ----------------------------------------------------------------------------
-- 2) 存量表注释扩到四类（V20261216_01 已冻结，不改原文件）
-- ----------------------------------------------------------------------------
DO $$
BEGIN
    -- 市场模块为独立部署，部分环境（如未装市场的生产库）没有 fe_market_publish 表，跳过
    IF to_regclass('fe_market_publish') IS NOT NULL THEN
        EXECUTE 'COMMENT ON COLUMN fe_market_publish.item_type IS ''app / form / workflow / template''';
    END IF;
END $$;

-- ----------------------------------------------------------------------------
-- 3) 本地模板库权限点（照 V20261216_02：纯权限点 menu_type='F'，不新增侧边栏条目）
--    menu_id 12510~12512：紧接市场连接器 12500~12509 之后的空段；
--    只绑定超级管理员 role_id=1，其余角色由运维在「系统管理 → 角色」里勾选。
--    权限串与 StudioTemplateController 的 @SaCheckPermission 逐字一致。
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12510, 'Studio-模板-列表', 1, '', NULL, '1', '0', 'F', '0', '0', 'studio:template:list', '#', 1, NOW(), 'Studio 本地模板库列表', 960, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'studio:template:list')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 12510);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12511, 'Studio-模板-另存', 1, '', NULL, '1', '0', 'F', '0', '0', 'studio:template:save', '#', 1, NOW(), '把页面或组件另存为本地模板', 961, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'studio:template:save')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 12511);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 12512, 'Studio-模板-删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'studio:template:delete', '#', 1, NOW(), '删除本地模板（已插入页面的内容不受影响）', 962, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'studio:template:delete')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 12512);

-- 超级管理员 role_id=1 绑定本批（若已有则跳过）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 12510 AND 12512
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
