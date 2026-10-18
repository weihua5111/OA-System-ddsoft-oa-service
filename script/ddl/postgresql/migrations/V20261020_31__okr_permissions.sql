-- ============================================================================
-- 20261010-chenweihua：OKR 目标管理系统权限码种子（okr:* + task:*）
--
-- 依据文档：docs/OKR目标管理系统-方案-v3.1.md §3.4 权限种子（全补，用户确认）
--
-- 背景：
--   实测 select count(*) from sys_menu where perms like 'task:%'  → 0
--        select count(*) from sys_menu where perms like 'okr:%'   → 0
--   即任务域自建立起就没有权限点登记，任何非超管角色都拿不到任务功能（F8 缺口）；
--   OKR 侧本次新增，若不登记则除超管外全部 403。
--
-- 约定（与 20261003_chenweihua_avue_permissions.sql 同风格）：
--   幂等（WHERE NOT EXISTS 按 perms 判重）、事务包裹；
--   全部 menu_type='F'（纯权限点，不新增侧边栏菜单、不改现有界面）；
--   menu_id 从 9640 起续排（现有 96xx 已占至 9638，见 9632-9638 表单/设计类权限）；
--   超级管理员 role_id=1 同步绑定。
-- ============================================================================

BEGIN;

-- ----------------------------------------------------------------------------
-- okr:* 权限点（menu_id 9640 起）
-- 动作收敛集（方案 §3.4）：list / query / add / edit / remove + export|score|link
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9640, 'OKR周期查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:cycle:list', '#', 1, NOW(), 'OKR 周期列表', 200, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:cycle:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9641, 'OKR周期详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:cycle:query', '#', 1, NOW(), 'OKR 周期详情查询', 201, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:cycle:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9642, 'OKR周期新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:cycle:add', '#', 1, NOW(), 'OKR 周期新增', 202, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:cycle:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9643, 'OKR周期修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:cycle:edit', '#', 1, NOW(), 'OKR 周期修改与状态流转', 203, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:cycle:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9644, 'OKR周期删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:cycle:remove', '#', 1, NOW(), 'OKR 周期删除', 204, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:cycle:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9645, 'OKR目标查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:goal:list', '#', 1, NOW(), 'OKR 目标列表与对齐树', 205, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:goal:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9646, 'OKR目标详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:goal:query', '#', 1, NOW(), 'OKR 目标详情查询', 206, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:goal:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9647, 'OKR目标新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:goal:add', '#', 1, NOW(), 'OKR 目标新增', 207, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:goal:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9648, 'OKR目标修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:goal:edit', '#', 1, NOW(), 'OKR 目标修改与放弃', 208, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:goal:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9649, 'OKR目标删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:goal:remove', '#', 1, NOW(), 'OKR 目标删除', 209, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:goal:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9650, 'KR查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:keyResult:list', '#', 1, NOW(), 'OKR 关键结果列表', 210, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:keyResult:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9651, 'KR详情', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:keyResult:query', '#', 1, NOW(), 'OKR 关键结果详情', 211, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:keyResult:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9652, 'KR新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:keyResult:add', '#', 1, NOW(), 'OKR 关键结果新增', 212, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:keyResult:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9653, 'KR修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:keyResult:edit', '#', 1, NOW(), 'OKR 关键结果修改', 213, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:keyResult:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9654, 'KR删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:keyResult:remove', '#', 1, NOW(), 'OKR 关键结果删除', 214, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:keyResult:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9655, 'OKR打卡查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:checkin:list', '#', 1, NOW(), 'OKR 打卡记录与打卡日历', 215, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:checkin:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9656, 'OKR打卡提交', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:checkin:add', '#', 1, NOW(), 'OKR 每周打卡提交（KR 进度唯一合法写入口）', 216, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:checkin:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9657, 'OKR打卡修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:checkin:edit', '#', 1, NOW(), 'OKR 打卡修改（补卡）', 217, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:checkin:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9658, 'OKR打卡删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:checkin:remove', '#', 1, NOW(), 'OKR 打卡删除', 218, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:checkin:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9659, '阻塞项查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:blocker:list', '#', 1, NOW(), 'OKR 阻塞项查询', 219, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:blocker:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9660, '阻塞项提交', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:blocker:add', '#', 1, NOW(), 'OKR 阻塞项登记', 220, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:blocker:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9661, '阻塞项修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:blocker:edit', '#', 1, NOW(), 'OKR 阻塞项修改与升级', 221, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:blocker:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9662, '阻塞项删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:blocker:remove', '#', 1, NOW(), 'OKR 阻塞项删除', 222, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:blocker:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9663, 'OKR评分查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:score:list', '#', 1, NOW(), 'OKR 评分列表', 223, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:score:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9664, 'OKR评分定稿', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:score:score', '#', 1, NOW(), 'OKR 评分定稿与锁定（两阶段第二阶段）', 224, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:score:score');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9665, 'OKR复盘查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:review:list', '#', 1, NOW(), 'OKR 复盘与学习库查询', 225, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:review:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9666, 'OKR复盘编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:review:edit', '#', 1, NOW(), 'OKR 复盘编辑与提交', 226, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:review:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9667, 'OKR统计查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:stat:query', '#', 1, NOW(), 'OKR 统计看板与雷达图聚合', 227, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:stat:query');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9668, 'OKR统计导出', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:stat:export', '#', 1, NOW(), 'OKR 统计导出 Excel', 228, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:stat:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9669, 'OKR任务关联查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:link:list', '#', 1, NOW(), 'OKR 任务关联查询与双向跳转', 229, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:link:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9670, 'OKR任务挂载', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:link:link', '#', 1, NOW(), 'OKR 任务挂载/解绑与一键拆解', 230, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:link:link');

-- ----------------------------------------------------------------------------
-- task:* 权限点（menu_id 9680 起，补齐 F8 缺口）
-- 方案 §3.4：task:task:add/edit/remove/assign/finish/favorite
--             + task:comment:* / task:attachment:* / task:worklog:* / task:report:* / task:relation:*
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9680, '任务新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:add', '#', 1, NOW(), '任务新增', 250, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9681, '任务修改', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:edit', '#', 1, NOW(), '任务修改', 251, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9682, '任务删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:remove', '#', 1, NOW(), '任务删除', 252, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9683, '任务指派', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:assign', '#', 1, NOW(), '任务指派人', 253, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:assign');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9684, '任务完成', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:finish', '#', 1, NOW(), '任务完成/关闭', 254, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:finish');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9685, '任务收藏', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:task:favorite', '#', 1, NOW(), '任务收藏', 255, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:task:favorite');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9686, '任务评论查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:comment:list', '#', 1, NOW(), '任务评论查询', 256, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:comment:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9687, '任务评论新增', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:comment:add', '#', 1, NOW(), '任务评论新增', 257, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:comment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9688, '任务评论删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:comment:remove', '#', 1, NOW(), '任务评论删除', 258, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:comment:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9689, '任务附件查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:attachment:list', '#', 1, NOW(), '任务附件查询', 259, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:attachment:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9690, '任务附件上传', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:attachment:add', '#', 1, NOW(), '任务附件上传', 260, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:attachment:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9691, '任务附件删除', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:attachment:remove', '#', 1, NOW(), '任务附件删除', 261, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:attachment:remove');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9692, '任务工时查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:worklog:list', '#', 1, NOW(), '任务工时记录查询', 262, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:worklog:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9693, '任务工时登记', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:worklog:add', '#', 1, NOW(), '任务工时登记', 263, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:worklog:add');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9694, '任务报表查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:list', '#', 1, NOW(), '任务报表查询', 264, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9695, '任务报表导出', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:report:export', '#', 1, NOW(), '任务报表导出', 265, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:report:export');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9696, '任务关系查询', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:relation:list', '#', 1, NOW(), '任务依赖关系查询', 266, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:relation:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9697, '任务关系编辑', 1, '', NULL, '1', '0', 'F', '0', '0', 'task:relation:edit', '#', 1, NOW(), '任务依赖关系编辑与管理', 267, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'task:relation:edit');

-- ----------------------------------------------------------------------------
-- okr:intervention:* 中期干预（方案 §4 M5）—— menu_id 9698 起续排
-- 20261010-chenweihua：S2 落地时补登。中期干预是独立能力（第6周健康检查 + 三选一强制决策），
-- 语义上不属于 blocker/score 任何一个既有族，故单独成组；
-- 复用既有权限码会让「谁能做强制决策」无法单独授权——而这是最需要按角色收口的动作。
-- 动作收敛集：list（看强制清单）/ edit（做决策）。
-- ----------------------------------------------------------------------------
INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9698, 'OKR中期干预清单', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:intervention:list', '#', 1, NOW(), '第6周健康检查与强制干预清单', 268, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:intervention:list');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
                      menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show)
SELECT 9699, 'OKR中期干预决策', 1, '', NULL, '1', '0', 'F', '0', '0', 'okr:intervention:edit', '#', 1, NOW(), '三选一强制决策（调整目标/调整资源/放弃）', 269, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'okr:intervention:edit');

-- ----------------------------------------------------------------------------
-- 超级管理员 role_id=1 绑定（若已有则跳过）
-- ----------------------------------------------------------------------------
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE (m.menu_id BETWEEN 9640 AND 9670 OR m.menu_id BETWEEN 9680 AND 9699)
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
