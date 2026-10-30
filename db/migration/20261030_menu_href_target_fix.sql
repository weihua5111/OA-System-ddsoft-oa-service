-- =============================================================================
-- 20261030-chenweihua  菜单「链接地址」(sys_menu.href) 指向纠正：4 条
--
-- 背景（与 20261030_menu_href_typo_fix.sql 同一类）：菜单管理把页面地址填在 href，
--   侧边栏点击直接 router.push(href)。这几条填的地址在前端根本不存在，
--   改数据指向「已有的现成页面」即可，不需要为它们新建页面。
--   前端动态路由兜底（oa-web createDynamicRoutes）负责把这些现成页面在生产注册出来。
--
-- 逐条依据（均已在 oa-web 路由表中核对）：
--   1) 登录日志   /monitor/monitor/m/logininfor
--      → /monitor/monitor/m/online?tab=login
--      前端没有独立的登录日志路由，它是「用户活动监控」页（monitor_monitor_m_online）
--      的第二个页签。本次同步改了该页：activeTab 初始值读 route.query.tab
--      （src/views/_common/monitor/monitor_m/online/index.vue），带 tab=login 直达登录日志。
--      旧前端（未重新打包前）会忽略 query 落在「在线用户」页签，同样能进页面、不会 404。
--   2) 工作清单   /oa/oa/worklist  → /project/backlog
--      customRoutes：project(/project) → project_backlog('backlog')，标题「待办事项」，
--      视图 _business/project/project/workspace/index.vue。
--   3) 工单管理   /oa/oa/workorder  → /crm/work-order
--      按用户选择指向 CRM 工单页（RouteMap crm_work-order=/crm/work-order，
--      视图 views/crm/work-order/index.vue；CRM 族路由 meta.constant=true，登录后直达）。
--   4) 聊天监控   「IM 实时通信监控」 → /im/monitor
--      原 href 填的是页面标题不是地址，任何前端都无法匹配。
--      该页真实路由 im_monitor=/im/monitor（同级已有「IM监控」菜单用的就是它）。
--
-- 未处理：menu_id=2056777889837031426（名称 666666 / href=423423，父级 88888）是测试数据，
--   href 不是任何地址，无法靠改代码让它「可访问」，请在菜单管理里直接删除或停用。
--
-- 幂等：WHERE 带 href 旧值，重复执行第二次起为 0 行更新。
-- =============================================================================

BEGIN;

UPDATE sys_menu
   SET href = '/monitor/monitor/m/online?tab=login',
       update_time = NOW()
 WHERE menu_id = 2063513817686462465
   AND href = '/monitor/monitor/m/logininfor';

UPDATE sys_menu
   SET href = '/project/backlog',
       update_time = NOW()
 WHERE menu_id = 2063789809248137217
   AND href = '/oa/oa/worklist';

UPDATE sys_menu
   SET href = '/crm/work-order',
       update_time = NOW()
 WHERE menu_id = 2063789916207083521
   AND href = '/oa/oa/workorder';

UPDATE sys_menu
   SET href = '/im/monitor',
       update_time = NOW()
 WHERE menu_id = 2097246524937207809
   AND href = 'IM 实时通信监控';

-- 复核：期望 4 行，按 menu_id 升序 href 依次是
--   /monitor/monitor/m/online?tab=login | /project/backlog | /crm/work-order | /im/monitor
SELECT menu_id, href
  FROM sys_menu
 WHERE menu_id IN (2063513817686462465, 2063789809248137217, 2063789916207083521, 2097246524937207809)
 ORDER BY menu_id;

COMMIT;
