-- ============================================================================
-- 20261116-chenweihua：协同任务重构 ct_* 种子（综合开发指南 T0-01，§5.2/§4.3）
-- 内容：① TASK 类型 + 全局默认状态方案（9 态 + 转换 + 守卫）
--       ② 新版菜单（menu_id 11100-11147，dev 库实测空闲段）
--       ③ ct:* 权限码 38 个 + 角色绑定矩阵（role 1/3 全量，role 4 协作子集）
-- 与旧 task:* 68 码并存互不影响（双跑期）；旧码随 M1 旧模块下线处置。
-- 幂等：种子按业务键判重，绑定按 (role_id,menu_id) 判重，可重复执行。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- 1. 全局默认状态方案 + TASK 类型（固定小 ID，与雪花 ID 段不冲突）
-- ----------------------------------------------------------------------------
INSERT INTO ct_status_scheme (id, name, scope, create_by, tenant_id)
SELECT 1001, '任务默认状态方案', 'GLOBAL', 1, '000000'
WHERE NOT EXISTS (SELECT 1 FROM ct_status_scheme WHERE id = 1001);

INSERT INTO ct_type (id, code, name, icon, builtin, status_scheme_id, enabled, sort_order, create_by, tenant_id)
SELECT 1001, 'TASK', '任务', 'ep:finished', 1, 1001, 1, 1, 1, '000000'
WHERE NOT EXISTS (SELECT 1 FROM ct_type WHERE code = 'TASK' AND tenant_id = '000000');

-- 9 态（字符串码，前后端同一套；类别驱动看板泳道与统计口径）
INSERT INTO ct_status (id, scheme_id, code, name, category, color, sort_order, tenant_id)
SELECT v.id, 1001, v.code, v.name, v.category, v.color, v.sort, '000000'
FROM (VALUES
    (1011, 'DRAFT',     '草稿',   'TODO',      '#909399', 1),
    (1012, 'TODO',      '待开始', 'TODO',      '#409EFF', 2),
    (1013, 'DOING',     '进行中', 'DOING',     '#E6A23C', 3),
    (1014, 'SUBMITTED', '待提交', 'DOING',     '#F56C6C', 4),
    (1015, 'AUDITING',  '待验收', 'DOING',     '#B88230', 5),
    (1016, 'DONE',      '已完成', 'DONE',      '#67C23A', 6),
    (1017, 'PAUSED',    '已暂停', 'DOING',     '#909399', 7),
    (1018, 'CANCELLED', '已取消', 'CANCELLED', '#C0C4CC', 8),
    (1019, 'VOID',      '已作废', 'CANCELLED', '#C0C4CC', 9)
) AS v(id, code, name, category, color, sort)
WHERE NOT EXISTS (SELECT 1 FROM ct_status s WHERE s.scheme_id = 1001 AND s.code = v.code);

-- 默认转换矩阵（§5.2）：唯一写入口经此校验；结项/验收走守卫转换，无旁路
INSERT INTO ct_transition (id, scheme_id, from_code, to_code, guard_json, tenant_id)
SELECT v.id, 1001, v.f, v.t, v.g::jsonb, '000000'
FROM (VALUES
    (1101, 'DRAFT',     'TODO',      NULL),
    (1102, 'TODO',      'DOING',     NULL),
    (1103, 'DOING',     'SUBMITTED', NULL),
    (1104, 'SUBMITTED', 'AUDITING',  NULL),
    (1105, 'AUDITING',  'DONE',      '{"acceptanceRequired":true}'),
    (1106, 'AUDITING',  'DOING',     '{"remark":"驳回重做"}'),
    (1107, 'DOING',     'PAUSED',    NULL),
    (1108, 'PAUSED',    'DOING',     NULL),
    (1109, 'DRAFT',     'CANCELLED', NULL),
    (1110, 'TODO',      'CANCELLED', NULL),
    (1111, 'DOING',     'CANCELLED', NULL),
    (1112, 'DRAFT',     'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1113, 'TODO',      'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1114, 'DOING',     'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1115, 'SUBMITTED', 'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1116, 'AUDITING',  'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1117, 'PAUSED',    'VOID',      '{"roles":["OWNER","PM","SYSTEM"]}'),
    (1118, 'DONE',      'DOING',     '{"roles":["OWNER","PM","SYSTEM"],"remark":"重开"}')
) AS v(id, f, t, g)
WHERE NOT EXISTS (
    SELECT 1 FROM ct_transition x
    WHERE x.scheme_id = 1001 AND x.from_code = v.f AND x.to_code = v.t
);

COMMIT;

-- ----------------------------------------------------------------------------
-- 2. 新版菜单：目录 11100 + 页面 11101-11108 + 权限点 11110-11147
--    （旧 collab-task 为前端静态路由无 DB 菜单，此处不冲突；
--      task/detail 与 share 访客页 hideInMenu，不占菜单）
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 11100, '任务协作（新版）', 0, 'collab-task', NULL, '1', '0', 'M', '0', '0', '', 'ep:finished', 1, NOW(),
       'ct 重构 T0-01', 90, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 11100);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT v.menu_id, v.menu_name, 11100, v.path, v.component, '1', '0', 'C', '0', '0', v.perms, '#', 1, NOW(),
       'ct 重构 T0-01', v.sort, '0', 1
FROM (VALUES
    (11101, '我的任务',   'my',        'collab-task/my/index',        'ct:task:list',      1),
    (11102, '项目空间',   'space',     'collab-task/space/index',     'ct:task:list',      2),
    (11103, '进展中心',   'progress',  'collab-task/progress/index',  'ct:progress:list',  3),
    (11104, '仪表盘',     'dashboard', 'collab-task/dashboard/index', 'ct:metric:query',   4),
    (11105, '负载视图',   'workload',  'collab-task/workload/index',  'ct:metric:query',   5),
    (11106, '度量报表',   'report',    'collab-task/report/index',    'ct:metric:query',   6),
    (11107, '配置中心',   'config',    'collab-task/config/index',    'ct:config:edit',    7),
    (11108, '管理透视',   'monitor',   'collab-task/monitor/index',   'ct:monitor:query',  8)
) AS v(menu_id, menu_name, path, component, perms, sort)
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = v.menu_id);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT v.menu_id, v.menu_name, 11100, '', NULL, '1', '0', 'F', '0', '0', v.perms, '#', 1, NOW(),
       'ct 重构 T0-01', v.sort, '0', 1
FROM (VALUES
    (11110, '任务查询',     'ct:task:list',          10),
    (11111, '任务详情',     'ct:task:query',         11),
    (11112, '任务新增',     'ct:task:add',           12),
    (11113, '任务修改',     'ct:task:edit',          13),
    (11114, '任务删除',     'ct:task:remove',        14),
    (11115, '任务流转',     'ct:task:transit',       15),
    (11116, '任务转派',     'ct:task:assign',        16),
    (11117, '任务批量操作', 'ct:task:batch',         17),
    (11118, '任务导入',     'ct:task:import',        18),
    (11119, '任务导出',     'ct:task:export',        19),
    (11120, '进展查询',     'ct:progress:list',      20),
    (11121, '进展新增',     'ct:progress:add',       21),
    (11122, '进展修改',     'ct:progress:edit',      22),
    (11123, '进展删除',     'ct:progress:remove',    23),
    (11124, '进展评价',     'ct:progress:review',    24),
    (11125, '工时查询',     'ct:worklog:list',       25),
    (11126, '工时登记',     'ct:worklog:add',        26),
    (11127, '工时审批',     'ct:worklog:approve',    27),
    (11128, '检查项维护',   'ct:checklist:edit',     28),
    (11129, '评论发表',     'ct:comment:add',        29),
    (11130, '评论删除',     'ct:comment:remove',     30),
    (11131, '附件上传',     'ct:attachment:add',     31),
    (11132, '附件删除',     'ct:attachment:remove',  32),
    (11133, '关联维护',     'ct:relation:edit',      33),
    (11134, '保存视图',     'ct:view:save',          34),
    (11135, '模板维护',     'ct:template:edit',      35),
    (11136, '配置维护',     'ct:config:edit',        36),
    (11137, '自动化维护',   'ct:automation:edit',    37),
    (11138, '基线维护',     'ct:baseline:edit',      38),
    (11139, '验收审批',     'ct:acceptance:approve', 39),
    (11140, '成本维护',     'ct:cost:edit',          40),
    (11141, '分享管理',     'ct:share:edit',         41),
    (11142, '透视查询',     'ct:monitor:query',      42),
    (11143, '管控操作',     'ct:monitor:ops',        43),
    (11144, '度量查询',     'ct:metric:query',       44),
    (11145, '提醒规则',     'ct:notify:rule',        45),
    (11146, '回收站恢复',   'ct:recycle:restore',    46),
    (11147, '回收站清除',   'ct:recycle:remove',     47)
) AS v(menu_id, menu_name, perms, sort)
WHERE NOT EXISTS (SELECT 1 FROM sys_menu m WHERE m.perms = v.perms);

-- ----------------------------------------------------------------------------
-- 3. 角色绑定：role 1/3 全量（目录+页面+权限点）；role 4 MEMBER 协作子集
--    数据范围另由服务端 ct_member EXISTS + sys_role.data_scope 强制
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r
JOIN sys_menu m ON m.menu_id BETWEEN 11100 AND 11147 AND m.del_flag = '0'
WHERE r.role_id IN (1, 3) AND r.del_flag = '0'
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = m.menu_id);

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 4, m.menu_id
FROM sys_menu m
WHERE m.del_flag = '0'
  AND (m.menu_id IN (11100, 11101, 11102, 11103)
       OR m.perms IN ('ct:task:list','ct:task:query','ct:task:add','ct:task:edit','ct:task:transit',
                      'ct:progress:list','ct:progress:add','ct:progress:edit',
                      'ct:worklog:list','ct:worklog:add','ct:checklist:edit',
                      'ct:comment:add','ct:comment:remove','ct:attachment:add','ct:attachment:remove',
                      'ct:relation:edit','ct:view:save','ct:notify:rule'))
  AND EXISTS (SELECT 1 FROM sys_role r WHERE r.role_id = 4 AND r.del_flag = '0')
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu x WHERE x.role_id = 4 AND x.menu_id = m.menu_id);

COMMIT;

-- ----------------------------------------------------------------------------
-- 可回滚校验块：种子完整性（类型/9 态/18 转换/38 权限码）
-- ----------------------------------------------------------------------------
DO $$
DECLARE
    n_status integer;
    n_trans integer;
    n_perms integer;
BEGIN
    SELECT count(*) INTO n_status FROM ct_status WHERE scheme_id = 1001 AND del_flag = 0;
    SELECT count(*) INTO n_trans FROM ct_transition WHERE scheme_id = 1001 AND del_flag = 0;
    SELECT count(*) INTO n_perms FROM sys_menu WHERE perms LIKE 'ct:%' AND del_flag = '0';
    IF n_status < 9 OR n_trans < 18 OR n_perms < 38 THEN
        RAISE EXCEPTION 'ct 种子不完整：状态 %/9，转换 %/18，权限码 %/38', n_status, n_trans, n_perms;
    END IF;
END $$;