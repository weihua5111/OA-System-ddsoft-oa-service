-- ============================================================================
-- V20261117_06 人事管理 · 考勤每人每日唯一性根治（20261117-chenweihua B1-T6）
--
-- 依据文档：D:\dev\oa-service\.superpowers\sdd\20261117-人事管理模块-后端实施计划\b1-t6-brief.md
-- 背景  ：V20261117_04 对 hr_attendance_daily / hr_schedule 的 (user_id, work_date) 仅建普通索引，
--         服务层 upsert/排重为「先查后写」，两事务并发重算/排班同人同日存在双插窗口
--         （AttendanceAggregateServiceImpl 类头注释备案）。本迁移补部分唯一索引根治：
--         并发双插由唯一冲突使后到事务整体回滚，不再产生孤行。
-- 口径  ：照 V20261117_04——部分索引 WHERE del_flag='0'（逻辑删后可复用同日重算/复排）；
--         服务层 upsert/前置排重保留作双保险（中文提示先于库约束，唯一索引兜底并发窗口）。
--         04 的普通索引 idx_hr_att_daily_user_date / idx_hr_schedule_user_date 保留不动
--         （已应用迁移禁改；与新唯一索引前缀同列，冗余但无害，后续清理任务再裁决）。
-- 前置  ：加索引前 psql 核实两表 (user_id, work_date) WHERE del_flag='0' 无重复行
--         （20261117 实测两表均 0 行，空表安全；见 b1-t6-report.md 迁移证据）。
-- 目标库：PostgreSQL @ 127.0.0.1:5432 / db=postgres（Docker 转发实例；localhost 会命中
--         本机另一旧 postgres 实例——flyway 停在 20261028，勿误连，见 b1-t6-report.md）。
-- 幂等性：CREATE UNIQUE INDEX IF NOT EXISTS，重放安全（psql 两遍 exit 0 验证）。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- DROP  ：本脚本不含任何 DROP。
-- ============================================================================

-- 日汇总：每人每日至多一行未删除记录（recalcDaily upsert 的库级兜底）
CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_att_daily_user_date
    ON hr_attendance_daily (user_id, work_date) WHERE del_flag = '0';

-- 排班：每人每日至多一条未删除排班（HrScheduleApplicationServiceImpl 前置排重的库级兜底）
CREATE UNIQUE INDEX IF NOT EXISTS uk_hr_schedule_user_date
    ON hr_schedule (user_id, work_date) WHERE del_flag = '0';