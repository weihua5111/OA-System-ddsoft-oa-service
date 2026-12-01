-- V20261201_01__fix_menu_tree.sql
-- 修复生产动态路由下"菜单挂不住、页面 404"的菜单树脏数据。
--
-- 背景（20261201 排查）：
--   前端生产构建走 VITE_AUTH_ROUTE_MODE=dynamic，路由完全由 /system/menu/getRouters 下发。
--   库里存在 26 个「menu_type='C'（菜单）+ path 为空 + 挂有子菜单」的容器节点，
--   RuoYi 约定 C 类型是叶子页面、不能有子节点，构树时整棵子树被丢弃，
--   导致「文件管理 / 客户管理 / okr管理 / 业务流程 / 知识管理域 …」下的页面在生产全部注册不出来。
--   本地 pnpm dev 走静态生成路由，所以一直没暴露。
--
-- 本迁移做三件事，全部幂等，重复执行不会重复改：
--   1. 26 个容器节点 C → M（目录），补稳定 path 与 Layout；
--   2. 「文件管理」页面挂到顶层「文件管理」目录下，保住 /filemanager/filemanager；
--   3. 250 条死占位菜单（C 类型、无 path、无 component、无子项）置 visible='1' 隐藏，不删数据。
--
-- 回滚：visible 改回 '0'；容器节点菜单类型/parent 回退需用备份，
--       云端备份见 /opt/oa-docker/_backup/20261201-023721/sys_menu_backup_20261201.csv。

-- 1) 容器节点：C → M
WITH m(menu_id, slug) AS (VALUES
  (2056742430003965954::bigint, 'client-download'),
  (2056742497226076161::bigint, 'sys-admin'),
  (2056742918074150914::bigint, 'service-desk'),
  (2056743264926314498::bigint, 'ops-console'),
  (2056769346949947394::bigint, 'g88888'),
  (2056777889837031426::bigint, 'g666666'),
  (2062805179502125058::bigint, 'crm-admin'),
  (2063513385006256130::bigint, 'sys-monitor'),
  (2063789076679389186::bigint, 'pm-plan'),
  (2063793710856826881::bigint, 'biz-flow'),
  (2064170129428533249::bigint, 'sys-manage'),
  (2064770595401207810::bigint, 'contract-admin'),
  (2064872711453143041::bigint, 'admin-console'),
  (2067158008631128066::bigint, 'ops-panel'),
  (2088472350336126977::bigint, 'comm-mode'),
  (2091067889498177537::bigint, 'task-plan'),
  (2094094780396134401::bigint, 'planned'),
  (2094250058269749250::bigint, 'meeting-dev'),
  (2117792212209053698::bigint, 'info-center'),
  (2117928263875543041::bigint, 'okr-admin'),
  (2121558270652968961::bigint, 'biz-docs'),
  (2121558346544705538::bigint, 'rules'),
  (2121558423514378242::bigint, 'admin-office'),
  (2121558725806256130::bigint, 'contract-tpl'),
  (2121875606257770498::bigint, 'kpi-monitor'),
  (2126529118606426114::bigint, 'knowledge')
)
UPDATE sys_menu s
   SET menu_type = 'M',
       path      = m.slug,
       component = COALESCE(NULLIF(s.component, ''), 'Layout')
  FROM m
 WHERE s.menu_id = m.menu_id
   AND s.menu_type = 'C'
   AND COALESCE(s.path, '') = '';

-- 2) 文件管理页面挂到顶层「文件管理」目录（path=filemanager）
UPDATE sys_menu
   SET parent_id = 2110671916926722051,
       path      = 'filemanager',
       component = 'filemanager/filemanager/index',
       menu_type = 'C'
 WHERE menu_id = 2094203053505933314
   AND (parent_id <> 2110671916926722051 OR COALESCE(path, '') <> 'filemanager');

-- 3) 死占位菜单隐藏
UPDATE sys_menu m
   SET visible = '1'
 WHERE m.menu_type = 'C'
   AND COALESCE(m.path, '') = ''
   AND COALESCE(m.component, '') = ''
   AND m.visible = '0'
   AND NOT EXISTS (SELECT 1 FROM sys_menu c WHERE c.parent_id = m.menu_id);
