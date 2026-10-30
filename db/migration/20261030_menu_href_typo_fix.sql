-- =============================================================================
-- 20261030-chenweihua  菜单「链接地址」(sys_menu.href) 纠错：2 条 href 写错
--
-- 背景：OA 菜单管理把页面地址填在 href 里（path 留空），侧边栏点击链路
--   defaultMenu.ts#getNodeRoutePath() 依次取 urlCorresponding → path → href，
--   再由 use-default-menu.ts#handleMenuSelect() 直接 router.push(href)。
--   href 写错 → push 到一个前端根本没这个 path 的地址 → 命中 not-found → 404。
--   这类问题与「路由表缺页面」是两回事，只能改数据。
--
-- 本次 2 条（均已在 oa-web 路由表中核对）：
--   1) 公海池    /public-pool  →  /crm/public-pool
--      依据：elegant 路由 crm_public-pool = /crm/public-pool
--            （src/router/elegant/routes.ts:2406，视图 src/views/crm/public-pool/index.vue）
--      同目录兄弟菜单（CRM工作台/客户管理/线索管理…）href 统一带 /crm/ 前缀，本条漏写。
--   2) 项目配置  /project/project/config  →  /project/config
--      依据：customRoutes 里 project 父路由 path='/project'（routes/index.ts:2750-2751），
--            子路由 project_config path='config'（同文件 2829-2830），拼接即 /project/config。
--            多写的一层 project 是照着「目录名 project/project」填的，前端路由不是这个形状。
--
-- 说明：href 命中的菜单 path 均为空串（falsy），getNodeRoutePath 会正确落到 href，
--   所以只改 href 即可，不动 path/component/menu_type，避免影响后端 buildMenus 的产物。
--
-- 幂等：WHERE 里带上 href 旧值，重复执行第二次起为 0 行更新。
-- =============================================================================

BEGIN;

UPDATE sys_menu
   SET href = '/crm/public-pool',
       update_time = NOW()
 WHERE menu_id = 2062805463515226114
   AND href = '/public-pool';

UPDATE sys_menu
   SET href = '/project/config',
       update_time = NOW()
 WHERE menu_id = 2110399725303742466
   AND href = '/project/project/config';

-- 复核：期望 /crm/public-pool 与 /project/config 各 1 行
SELECT menu_id, href
  FROM sys_menu
 WHERE menu_id IN (2062805463515226114, 2110399725303742466)
 ORDER BY menu_id;

COMMIT;
