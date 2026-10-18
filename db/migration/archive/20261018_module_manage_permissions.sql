-- ============================================================================
-- 20261018-chenweihua：零权限模块的写操作权限码种子（F-11 / F-12 / 6.3 遗留项配套）
--
-- 背景：
--   docs/20261017-后端安全审计报告.md 与 docs/20261018-鉴权收口与M-02修复.md 确认：
--     · carousel / ebook / questionnaire / vote / wiki 共 7 个控制器、81 个端点
--       全部只有登录态、无权限码，任意登录用户可增删改；
--     · ReportController 9 个端点零权限（模块当前未装配，属"将来会变成洞"）；
--     · FileInheritController.getFinalPermissions 可查他人文件权限位（F-12）。
--
--   代码侧已完成的加固：
--     · 上述模块的**写端点**补了权限码（读端点保持登录可用，避免打断前台展示）；
--     · 用户面写操作（电子书阅读记录/书评、问卷提交、投票提交、wiki 点赞收藏）
--       刻意不加管理权限码，只依赖登录态 + 业务层幂等/归属校验；
--     · ReportController 9 个端点补 report:report:*，未登记菜单 → 默认 fail-closed；
--     · getFinalPermissions 查他人需 file:permission:query。
--
-- 🔴 上线顺序：先执行本脚本并核对授权，再发布带注解的代码。顺序颠倒 = 发布瞬间
--    除超级管理员外，所有内容管理员在后台点「新增/编辑/删除」全部 403。
--
-- 约定：幂等（按 perms 判重）、事务包裹、menu_type='F'（不新增侧边栏菜单）。
-- menu_id 段：9980~9987（模块管理类）、9990~9996（报表，预留）。
-- ============================================================================

-- ----------------------------------------------------------------------------
-- 20261018 二次处理（N4-03 补检归位）：14 条 sys_menu INSERT 在 perms 判重之外
--   增补 menu_id 判重守卫（双条件并存，原 perms 守卫未删）；admin 绑定与第 4 段
--   业务角色反查授权原样保留；perms 数据内容零改动。
-- ----------------------------------------------------------------------------

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 模块管理权限点
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9980, '轮播管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'carousel:manage', '#', 1, NOW(),
       'CarouselController.java 全部写端点（含图片）', 60, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'carousel:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9980);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9981, '电子书管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'ebook:manage', '#', 1, NOW(),
       'EBookController.java create/update/delete/publish/unpublish', 61, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'ebook:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9981);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9982, '问卷管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'questionnaire:manage', '#', 1, NOW(),
       'QuestionnaireController.java 创建/编辑/删除/发布/关闭/题目/导出/置顶/加精', 62, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'questionnaire:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9982);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9983, '投票管理', 1, '', NULL, '1', '0', 'F', '0', '0', 'vote:manage', '#', 1, NOW(),
       'VoteController.java saveVote/updateVoteState/del', 63, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'vote:manage')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9983);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9984, '知识库文章编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'wiki:article:edit', '#', 1, NOW(),
       'WikiArticleController.java POST/PUT/DELETE（点赞收藏不在此列）', 64, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'wiki:article:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9984);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9985, '知识库分类编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'wiki:category:edit', '#', 1, NOW(),
       'WikiCategoryController.java POST/PUT/DELETE', 65, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'wiki:category:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9985);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9986, '文件权限查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'file:permission:query', '#', 1, NOW(),
       'FileInheritController.java /final-permissions 查他人', 66, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'file:permission:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9986);

-- ----------------------------------------------------------------------------
-- 2. 报表权限点（模块当前未装配，登记后默认 fail-closed，仅超管可用）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9990, '报表查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:query', '#', 1, NOW(),
       'ReportController.java detail/page/execution-history', 70, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:query')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9990);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9991, '报表新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:add', '#', 1, NOW(),
       'ReportController.java POST /', 71, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:add')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9991);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9992, '报表修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:edit', '#', 1, NOW(),
       'ReportController.java PUT /{id}', 72, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:edit')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9992);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9993, '报表删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:remove', '#', 1, NOW(),
       'ReportController.java DELETE /{id}', 73, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:remove')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9993);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9994, '报表执行', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:execute', '#', 1, NOW(),
       'ReportController.java POST /{id}/execute', 74, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:execute')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9994);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9995, '报表导出', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:export', '#', 1, NOW(),
       'ReportController.java GET /{id}/export', 75, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:export')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9995);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9996, '报表调度', 1, '', NULL, '1', '0', 'F', '0', '0', 'report:report:schedule', '#', 1, NOW(),
       'ReportController.java PUT /{id}/schedule', 76, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'report:report:schedule')
  AND NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 9996);

-- ----------------------------------------------------------------------------
-- 3. 超级管理员授权
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9980 AND 9996
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

-- ----------------------------------------------------------------------------
-- 4. 业务角色授权 —— 以「能打开该模块页面」为锚点推导，不写死 role_id
--
--    判据来自前端路由（oa-web/src/router/elegant/routes.ts）：
--      /carousel/*                    → 轮播管理页
--      /questionnaire/*               → 问卷管理页
--      /wiki/*                        → 知识库
--      /community/community/ebook 与 /library/library/ebook → 电子书
--      /community/community/vote      → 投票
--    能进这些页面的人，就是这些模块的内容维护者。
--
--    wiki 例外说明：wiki:article:edit 只给「能进知识库页面」的角色，
--    普通员工若不在这批角色里，就只能读、不能写——这符合知识库「编辑审核制」的常见模型；
--    若线上是「全员可写」，执行 4.2 的 role_key 模板补授即可。
-- ----------------------------------------------------------------------------

-- 4.1 轮播
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms = 'carousel:manage'
WHERE anchor.path LIKE '/carousel%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

-- 4.2 问卷
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms = 'questionnaire:manage'
WHERE anchor.path LIKE '/questionnaire%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

-- 4.3 知识库（文章 + 分类）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms IN ('wiki:article:edit', 'wiki:category:edit')
WHERE anchor.path LIKE '/wiki%'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

-- 4.4 电子书
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms = 'ebook:manage'
WHERE (anchor.path LIKE '%/ebook%' OR anchor.component LIKE '%ebook%')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

-- 4.5 投票
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms = 'vote:manage'
WHERE (anchor.path LIKE '%/vote%' OR anchor.component LIKE '%vote%')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

-- 4.6 文件权限查询：只给已有文件下载权限的角色（能下载他人 Office 文件的人才需要查别人的权限位）
--
--     注意：锚点只用 file:office:download。
--     曾误把 file:slice:set 列为锚点，但它其实是 FeSliceUploadService 里的
--     Redis key 前缀（SLICE_SET_KEY_PREFIX = "file:slice:set:"），不是权限码，
--     永远不可能出现在 sys_menu.perms 里，留在锚点里只会让这段查询看起来生效实则无效。
--     代码中真实的 file 权限码只有 file:office:download 与 file:permission:query 两个。
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT DISTINCT rm.role_id, target.menu_id
FROM sys_menu anchor
JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
JOIN sys_menu target ON target.perms = 'file:permission:query'
WHERE anchor.perms = 'file:office:download'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = rm.role_id AND x.menu_id = target.menu_id);

COMMIT;

-- ============================================================================
-- 5. 上线前核对（逐条执行并把结果贴进变更单）
-- ============================================================================

-- 5.1 权限点是否登记完整（期望 13 行）
-- SELECT menu_id, perms FROM sys_menu WHERE menu_id BETWEEN 9980 AND 9996 ORDER BY menu_id;

-- 5.2 授权结果（期望：超管 + 各模块内容管理员角色）
-- SELECT r.role_id, r.role_key, r.role_name, m.perms
--   FROM sys_role_menu rm
--   JOIN sys_role r ON r.role_id = rm.role_id
--   JOIN sys_menu m ON m.menu_id = rm.menu_id
--  WHERE m.menu_id BETWEEN 9980 AND 9996
--  ORDER BY r.role_id, m.perms;

-- 5.3 反向核对：能进模块页面却没有管理权限的角色（期望 0 行；有则说明锚点没覆盖到）
-- SELECT DISTINCT r.role_id, r.role_key, anchor.path
--   FROM sys_menu anchor
--   JOIN sys_role_menu rm ON rm.menu_id = anchor.menu_id
--   JOIN sys_role r ON r.role_id = rm.role_id
--  WHERE anchor.path LIKE '/carousel%'
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu x JOIN sys_menu m ON m.menu_id = x.menu_id
--                     WHERE x.role_id = rm.role_id AND m.perms = 'carousel:manage');

-- 5.4 若某模块线上是「全员可写」（典型：wiki），按 role_key 补授
-- INSERT INTO sys_role_menu (role_id, menu_id)
-- SELECT r.role_id, m.menu_id
--   FROM sys_role r CROSS JOIN sys_menu m
--  WHERE r.role_key IN ('<role_key>')
--    AND r.del_flag = '0' AND r.status = '0'
--    AND m.perms = 'wiki:article:edit'
--    AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = r.role_id AND rm.menu_id = m.menu_id);

-- 5.5 发布后验证
--   普通员工令牌 POST /carousel/add            → 期望 403
--   内容管理员令牌 POST /carousel/add          → 期望 200
--   普通员工令牌 GET  /carousel/list           → 期望 200（读端点保持登录可用）
--   普通员工令牌 POST /ebook/read/{bookId}     → 期望 200（用户面写操作不加管理权限码）
