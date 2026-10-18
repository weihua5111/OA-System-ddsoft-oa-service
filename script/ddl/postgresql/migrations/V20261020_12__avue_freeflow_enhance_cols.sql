-- 20261003-chenweihua：自由流增强（G5 撤回 / 催办 / 超时）增量列
-- 意图：D1 三表已按 20261003_chenweihua_avue_freeflow.sql 落地，本脚本只做增量扩展、
--       不重建表。全部 ADD COLUMN IF NOT EXISTS 幂等，可重跑。
--       撤回不新增列（实例 status 复用 varchar(16) 空间，值 recalled），终态任务动作复用
--       action 列（值 cancelled）；催办与超时的次数/标记落任务行，免去新建表。
-- 决策 B：自由流独立实现、与流程引擎（BPMN 系）零耦合，本表无任何外键依赖引擎侧表。

BEGIN;

-- 催办：次数与最近催办时间（原子自增由仓储 SQL 完成，不设触发器）
ALTER TABLE fe_avue_freeflow_task ADD COLUMN IF NOT EXISTS urge_count int NOT NULL DEFAULT 0;
ALTER TABLE fe_avue_freeflow_task ADD COLUMN IF NOT EXISTS urge_time timestamp;

-- 超时：任务级可配置超时小时数（默认 72=3 天，0=不设超时守卫）；
--       timeout_flag=1 表示扫描已标定超时，timeout_time 为标定时刻；
--       标定不改变 action（超时只标记、不阻塞原有处理路由）
ALTER TABLE fe_avue_freeflow_task ADD COLUMN IF NOT EXISTS timeout_hours int NOT NULL DEFAULT 72;
ALTER TABLE fe_avue_freeflow_task ADD COLUMN IF NOT EXISTS timeout_flag smallint NOT NULL DEFAULT 0;
ALTER TABLE fe_avue_freeflow_task ADD COLUMN IF NOT EXISTS timeout_time timestamp;

COMMENT ON COLUMN fe_avue_freeflow_task.urge_count IS '催办次数（发起人/参与人每催一次 +1）';
COMMENT ON COLUMN fe_avue_freeflow_task.urge_time IS '最近一次催办时间';
COMMENT ON COLUMN fe_avue_freeflow_task.timeout_hours IS '任务超时小时数，0=不设守卫，默认 72（3 天）';
COMMENT ON COLUMN fe_avue_freeflow_task.timeout_flag IS '超时标定 0=未超时 1=已超时（不阻塞处理）';
COMMENT ON COLUMN fe_avue_freeflow_task.timeout_time IS '超时标定时间';

COMMIT;