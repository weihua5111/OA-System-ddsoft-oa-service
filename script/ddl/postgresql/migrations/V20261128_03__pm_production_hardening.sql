-- 20261128-chenweihua: PM 生产可用性加固（搜索索引 / 审计不可变 / 定时任务运行记录 / 列表索引 / 可见性值域）
-- 背景：全局搜索 5 表 LIKE 无索引且内存分页；pm_activity 应用层约定 append-only 但数据库无约束；
--       定时任务用 SETNX 日锁，无运行记录、无重跑入口，失败静默。本迁移补齐数据层兜底。
-- 幂等：全部 IF NOT EXISTS / CREATE OR REPLACE / DROP TRIGGER IF EXISTS，可重复执行。
BEGIN;

-- ========== 1. 搜索：模糊匹配走 trigram 索引（中文子串可用，不依赖分词扩展） ==========
-- 现场库由 dump 恢复时 gin_trgm_ops 已存在但 pg_extension 无登记，直接 CREATE EXTENSION 会因重名对象失败；
-- 按操作符类存在性判定，既可在全新库安装，也可在已带对象的库跳过。
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_opclass WHERE opcname = 'gin_trgm_ops') THEN
        CREATE EXTENSION pg_trgm;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_project_name_trgm ON pm_project USING gin (name gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_project_desc_trgm ON pm_project USING gin (description gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_task_title_trgm ON pm_task USING gin (title gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_task_desc_trgm ON pm_task USING gin (description gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_risk_desc_trgm ON pm_risk USING gin (description gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_issue_title_trgm ON pm_issue USING gin (title gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_issue_desc_trgm ON pm_issue USING gin (description gin_trgm_ops);
CREATE INDEX IF NOT EXISTS idx_document_name_trgm ON pm_document USING gin (name gin_trgm_ops);

-- ========== 2. 审计流 append-only：数据库层兜底（应用层 bug / 注入也改不了历史） ==========
-- UPDATE 一律拒绝；DELETE 仅在回收站物理清理事务内放开（事务级 GUC，连接池不残留）
CREATE OR REPLACE FUNCTION pm_activity_guard() RETURNS trigger AS $$
BEGIN
    IF TG_OP = 'UPDATE' THEN
        RAISE EXCEPTION 'pm_activity 为 append-only 审计表，禁止 UPDATE';
    END IF;
    IF coalesce(current_setting('pm.activity.purge', true), 'off') <> 'on' THEN
        RAISE EXCEPTION 'pm_activity 禁止直接 DELETE，仅允许回收站物理清理';
    END IF;
    RETURN OLD;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_pm_activity_guard ON pm_activity;
CREATE TRIGGER trg_pm_activity_guard
    BEFORE UPDATE OR DELETE ON pm_activity
    FOR EACH ROW EXECUTE FUNCTION pm_activity_guard();

-- ========== 3. 定时任务运行记录（幂等 + 可观测 + 可重跑） ==========
-- 唯一键 (job_name, run_date, shard_no)：同一任务同一分片同日只有一条记录，
-- 多实例通过 INSERT ... ON CONFLICT DO NOTHING 抢占，抢占失败即跳过，天然防重。
CREATE TABLE IF NOT EXISTS pm_job_run (
    id bigint NOT NULL PRIMARY KEY,
    job_name varchar(64) NOT NULL,
    run_date date NOT NULL,
    shard_no int DEFAULT 0 NOT NULL,
    status varchar(16) DEFAULT 'running' NOT NULL,
    total int DEFAULT 0,
    done int DEFAULT 0,
    failed int DEFAULT 0,
    attempt int DEFAULT 1,
    started_at timestamp DEFAULT CURRENT_TIMESTAMP,
    finished_at timestamp,
    error text,
    tenant_id varchar(20) DEFAULT '000000'
);
COMMENT ON TABLE pm_job_run IS 'PM 定时任务运行记录（幂等抢占 + 失败重跑 + 进度可观测）';
CREATE UNIQUE INDEX IF NOT EXISTS uk_job_run ON pm_job_run (job_name, run_date, shard_no);
CREATE INDEX IF NOT EXISTS idx_job_run_status ON pm_job_run (status, run_date);

-- ========== 4. 列表/统计索引补齐（列表默认按 status 过滤、按更新时间倒序） ==========
CREATE INDEX IF NOT EXISTS idx_project_status_update_time ON pm_project (status, update_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_task_status_update_time ON pm_task (status, update_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_worklog_approver_status ON pm_worklog (approver_id, status) WHERE del_flag = '0';

-- ========== 5. 可见性值域收敛（三档：public 公开 / private 私有 / secret 保密） ==========
UPDATE pm_project SET visibility = 'private' WHERE visibility IS NULL OR visibility NOT IN ('public', 'private', 'secret');
ALTER TABLE pm_project DROP CONSTRAINT IF EXISTS ck_project_visibility;
ALTER TABLE pm_project ADD CONSTRAINT ck_project_visibility CHECK (visibility IN ('public', 'private', 'secret'));

COMMIT;
