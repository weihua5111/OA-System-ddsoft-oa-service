-- ================================================================
-- 删除 ct（协作任务重写版）全部表与菜单入口
-- 生成日期: 2026-12-08
-- 背景：任务域存在三代并存实现——① 老 OA 任务（/oa/task/list、/oa/task/mini/*，
--       后端已不存在）、② Collab（/oa/task/*，41 张 collab_task_* 表，900 条活跃任务）、
--       ③ ct（/oa/ct/*，38 张 ct_* 表）。经 2026-12-08 全量对撞核实：
--       ct 仅覆盖任务本体 21 个接口（无验收/附件/审计/基线/认领/工时/报表等），
--       库内仅 1 条任务数据、总计约 47 行且多为配置，自建表后未再更新；
--       而前端「我的任务」「项目空间」两个菜单入口指向 ct 页面，导致同一菜单下
--       「我的任务」空、「仪表盘」900 条的可见割裂。
-- 决策：任务域只保留 Collab，ct 整体下线（含后端 171 个 Java 文件与前端 4 个页面）。
-- 范围：38 张 ct_* 表（由 V20261116_33__ct_support_schema.sql 建出）；
--       菜单 11101 我的任务 / 11102 项目空间 及其 sys_role_menu 授权行。
-- 说明：建表迁移保持不动（已应用的迁移不可修改），本迁移只做删除。
--       ct_* 表无任何外键（已核 pg_constraint，0 条），无需 CASCADE。
-- ================================================================

-- 1) 菜单入口与角色授权
DELETE FROM sys_role_menu WHERE menu_id IN (11101, 11102);
DELETE FROM sys_menu WHERE menu_id IN (11101, 11102);

-- 2) ct 表（子表在前，父表 ct_task 在后；无外键，顺序仅为可读性）
DROP TABLE IF EXISTS ct_acceptance;
DROP TABLE IF EXISTS ct_activity;
DROP TABLE IF EXISTS ct_attachment;
DROP TABLE IF EXISTS ct_automation_log;
DROP TABLE IF EXISTS ct_automation;
DROP TABLE IF EXISTS ct_baseline_item;
DROP TABLE IF EXISTS ct_baseline;
DROP TABLE IF EXISTS ct_check_record;
DROP TABLE IF EXISTS ct_checklist;
DROP TABLE IF EXISTS ct_comment_at;
DROP TABLE IF EXISTS ct_comment;
DROP TABLE IF EXISTS ct_cost;
DROP TABLE IF EXISTS ct_dependency;
DROP TABLE IF EXISTS ct_favorite;
DROP TABLE IF EXISTS ct_field_def;
DROP TABLE IF EXISTS ct_member;
DROP TABLE IF EXISTS ct_metric_daily;
DROP TABLE IF EXISTS ct_notify_rule;
DROP TABLE IF EXISTS ct_notify;
DROP TABLE IF EXISTS ct_progress_notify;
DROP TABLE IF EXISTS ct_progress;
DROP TABLE IF EXISTS ct_read_receipt;
DROP TABLE IF EXISTS ct_recurrence;
DROP TABLE IF EXISTS ct_relation;
DROP TABLE IF EXISTS ct_risk;
DROP TABLE IF EXISTS ct_set;
DROP TABLE IF EXISTS ct_share_log;
DROP TABLE IF EXISTS ct_share;
DROP TABLE IF EXISTS ct_status_scheme;
DROP TABLE IF EXISTS ct_status;
DROP TABLE IF EXISTS ct_tag_rel;
DROP TABLE IF EXISTS ct_tag;
DROP TABLE IF EXISTS ct_template;
DROP TABLE IF EXISTS ct_transition;
DROP TABLE IF EXISTS ct_type;
DROP TABLE IF EXISTS ct_view;
DROP TABLE IF EXISTS ct_worklog;
DROP TABLE IF EXISTS ct_task;
