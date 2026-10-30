-- =============================================================================
-- 20261030 修复：/filemanager/filemanager 生产 404（菜单数据错配）
--
-- 【现象】生产（VITE_AUTH_ROUTE_MODE=dynamic）访问 /filemanager/filemanager 报 404，
--         本地 pnpm dev（static 模式，直接吃 elegant 生成的 routes.ts）正常。
--
-- 【根因】sys_menu.menu_id = 2094203053505933314（文件管理）这条数据填错了列：
--         path = ''（空）、component = NULL，真实路径被写进了 href = '/filemanager/filemanager'。
--         而后端 SysMenuServiceImpl#buildMenus 只读 path / component / menu_type / is_frame
--         四列（SysMenu#getRouterPath / #getComponentInfo），**从不读 href**，于是下发给前端的
--         路由是 path='' + component='Layout'：
--           1) 前端 parseRouter 把空串补成 '/' 再拼父级（父 = menu_id 1 系统管理）→ 变成 '/system/'，
--              一条挂在系统管理下、没有组件的空壳路由；
--           2) 路由表里始终不存在 /filemanager/filemanager → 前端命中 404 页
--              （nginx 有 try_files ... /index.html 回落，所以 404 不是服务器返回的）。
--
-- 【修法】按本库中「生产可用」菜单的形状补齐（对照 menu_id=118 文件管理：
--         parent 目录 path='system' + 子菜单 path='oss' + component='system/oss/index'
--         → 前端拼出 /system/oss，线上一直正常）：
--           一级目录  文件管理  parent_id=0  path='filemanager'  menu_type='M'  component=''
--           子菜单    文件管理  parent_id=↑  path='filemanager'  menu_type='C'  component='filemanager/filemanager/index'
--         后端下发后前端 parseRouter 归一化：
--           'filemanager/filemanager/index' → 去尾 /index → '/'→'_' → 'filemanager_filemanager'
--           → component 变 'view.filemanager_filemanager'（imports.ts 已有该 key，指向
--             src/views/_business/filemanager/filemanager/index.vue），path 拼成 '/filemanager/filemanager'。
--         与 elegant 静态路由里 name='filemanager_filemanager' 完全一致，dynamic/static 两种模式同名不冲突
--         （dynamic 模式下静态 authRoutes 本来就不注册）。
--
-- 【不动的部分】menu_name / visible / status / is_frame / icon / sort / type / is_show /
--               open_way / ext_data 一律不改：本次只补 path、component、父子关系，
--               href 清空是它本来就是错的列。超级管理员（user_id=1）走 selectMenuTreeAll()
--               不看 sys_role_menu，该菜单原本也没有任何角色授权，故授权表保持原样，
--               可见范围与改前完全一致（不给无关角色意外开权限）。
--
-- 【幂等】目录已存在则复用其 menu_id，不重复插入；sys_menu_extend 缺行才补，有则跳过。
--         可在任意库上重复执行。
-- =============================================================================

BEGIN;

-- _fix：child_id 写死目标菜单（避免按名字匹配到同名的 RuoYi 自带 OSS「文件管理」menu_id=118）；
--        dir_id 为一级目录的 menu_id —— 已存在 'filemanager' 目录就复用，否则取 max+1
--        （本库 sys_menu.menu_id 无序列默认值，必须显式赋值）。
CREATE TEMP TABLE _fix ON COMMIT DROP AS
SELECT 2094203053505933314::int8 AS child_id,
       COALESCE(
           (SELECT m.menu_id
            FROM sys_menu m
            WHERE m.parent_id = 0
              AND m.menu_type = 'M'
              AND m.path = 'filemanager'
              AND m.del_flag = '0'
            ORDER BY m.menu_id
            LIMIT 1),
           (SELECT max(menu_id) + 1 FROM sys_menu)
       ) AS dir_id;

-- 1) 一级目录「文件管理」
--    component 留空：SysMenu#getComponentInfo() 在 component 为空且非子级内链时回退 'Layout'，
--    与 menu_id=2/3/5/6 等既有目录写法一致（menu_id=1 显式写 'Layout'，效果相同）。
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, query_param,
                      is_frame, is_cache, menu_type, visible, status, perms, icon,
                      create_time, update_time, remark, sort, route_name, href,
                      is_show, del_flag, open_way)
SELECT f.dir_id,
       '文件管理',
       0,
       'filemanager',
       '',
       '',
       '1',          -- is_frame：1=非外链（NO_FRAME），命中 getRouterPath 的「/ + path」分支
       '0',          -- is_cache：0=缓存
       'M',          -- 目录
       '0',          -- visible：0=显示
       '0',          -- status：0=正常
       '',
       'folder',
       now(),
       now(),
       '文件管理目录（20261030 修复路由 404 新建）',
       4,
       NULL,
       NULL,
       1,
       '0',
       'self'
FROM _fix f
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.menu_id = f.dir_id);

-- 2) 修正原菜单：路径从 href 搬回 path，补 component，并挂到新目录下
UPDATE sys_menu c
SET parent_id   = f.dir_id,
    path        = 'filemanager',
    component   = 'filemanager/filemanager/index',
    href        = NULL,
    menu_type   = 'C',
    update_time = now()
FROM _fix f
WHERE c.menu_id = f.child_id;

-- 3) 给新目录补 sys_menu_extend（菜单管理界面的图标/扩展配置），整体复制子菜单那行再换主键，
--    这样 structureValue（iconify://ph:folder##333333）等既有字段不用逐个枚举、也不会漏列。
CREATE TEMP TABLE _ext ON COMMIT DROP AS
SELECT * FROM sys_menu_extend WHERE menu_id = (SELECT child_id FROM _fix);

UPDATE _ext SET menu_id = (SELECT dir_id FROM _fix);

INSERT INTO sys_menu_extend
SELECT * FROM _ext x
WHERE NOT EXISTS (SELECT 1 FROM sys_menu_extend s WHERE s.menu_id = x.menu_id);

COMMIT;

-- =============================================================================
-- 校验：改完应为 目录(M, parent_id=0, path='filemanager') + 子菜单(C, path='filemanager',
-- component='filemanager/filemanager/index')，两者拼出的前端路由即 /filemanager/filemanager
-- 用 path 而非临时表定位（_fix 已随 COMMIT 销毁）。
-- =============================================================================
SELECT m.menu_id, m.menu_name, m.parent_id, p.menu_name AS parent_name, m.menu_type,
       m.path, m.component, m.visible, m.status, m.del_flag, quote_literal(m.href) AS href
FROM sys_menu m
LEFT JOIN sys_menu p ON p.menu_id = m.parent_id
WHERE m.path = 'filemanager'
ORDER BY m.parent_id, m.menu_id;
