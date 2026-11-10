-- ============================================================================
-- 开发时间：2026-11-10  作者：chenweihua
-- OKR 新增「计划(Plan)」层：周期 → 目标(O) → 关键结果(KR) → 计划 → 任务
--
-- 背景：
--   产品规则要求「每个 KR 都要有具体计划、每个计划都要有具体的支撑任务」。
--   落地前 KR 与任务是 fe_okr_task_link 上的一张多对多关联，中间没有承载
--   「怎么干、谁在干、干到哪一步」的实体，于是：
--     1) 计划信息只能写在 KR 描述里，无法单独排期、单独负责人、单独看完成度；
--     2) 打卡只能报到 KR，报不到「哪条计划上的哪个任务」；
--     3) 前端要展示整棵 OKR 树时只能逐层拼，页面一卡就 N+1。
--   本次补 fe_okr_plan 一张表，并给关联表/打卡表各挂一个 plan_id 外键列。
--
-- 影响面：
--   * 新表 fe_okr_plan：纯增量，存量数据零回填（历史 KR 允许没有计划，
--     校验只在「新建 KR 时带计划」与「打卡时该 KR 已有计划」两条新链路上生效）。
--   * fe_okr_task_link.plan_id：可空。NULL 即「仅挂 KR」的历史关联，
--     读取链路一律按 NULL 处理，不做迁移，避免把历史任务硬塞进某个计划。
--   * fe_okr_checkin.plan_id / task_id：可空。历史打卡保持原样。
--   * 不建外键约束：与 V20261010_01 既有 OKR 表一致（分库/归档时外键是负担），
--     引用完整性由应用层校验。
--   * 不给 plan 加 status 列：计划状态一律由该计划下任务的完成情况派生
--     （见 PlanApplicationService#deriveStatus），落库就会产生「任务全完成了、
--     计划还是未开始」这种需要同步器维护的双写状态。
--
-- 幂等：应用此刻在跑，脚本必须可重复执行，故全部 IF NOT EXISTS。
-- ============================================================================

CREATE TABLE IF NOT EXISTS fe_okr_plan (
    id            bigint        NOT NULL,
    kr_id         bigint        NOT NULL,
    objective_id  bigint        NOT NULL,
    cycle_id      bigint        NOT NULL,
    title         varchar(200)  NOT NULL,
    description   varchar(1000),
    start_date    date,
    end_date      date,
    owner_id      bigint,
    dept_id       bigint,
    sort_order    integer       NOT NULL DEFAULT 0,
    del_flag      char(1)       NOT NULL DEFAULT '0',
    tenant_id     varchar(20)   NOT NULL DEFAULT '000000',
    version       integer       NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_okr_plan PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_plan IS 'OKR 计划（KR 与任务之间的一层，一个 KR 可有多条计划）';
COMMENT ON COLUMN fe_okr_plan.id IS '雪花 bigint，应用层生成，不建 identity';
COMMENT ON COLUMN fe_okr_plan.kr_id IS '所属关键结果，对齐 fe_okr_key_result.id';
COMMENT ON COLUMN fe_okr_plan.objective_id IS '冗余所属目标，对齐统计按目标汇总时免 join';
COMMENT ON COLUMN fe_okr_plan.cycle_id IS '冗余所属周期，一次 SQL 取整棵 OKR 树的关键列';
COMMENT ON COLUMN fe_okr_plan.title IS '计划名称';
COMMENT ON COLUMN fe_okr_plan.description IS '计划说明（怎么做、交付物）';
COMMENT ON COLUMN fe_okr_plan.start_date IS '计划开始日，可空；与 end_date 同时给出时校验 start<=end';
COMMENT ON COLUMN fe_okr_plan.end_date IS '计划结束日';
COMMENT ON COLUMN fe_okr_plan.owner_id IS '计划负责人；为空时服务层取所属 KR 的负责人';
COMMENT ON COLUMN fe_okr_plan.dept_id IS '归属部门，数据权限用';
COMMENT ON COLUMN fe_okr_plan.sort_order IS '同 KR 内展示顺序，小在前';
COMMENT ON COLUMN fe_okr_plan.del_flag IS '逻辑删除：0 未删 / 1 已删';
-- 20261110-chenweihua（审计 C11）：这一列原先注释成「乐观锁」，但全模块没有任何 PO 标注
-- @Version（V20261010_01 建表时也只是按规范表清单预留），并发保护实际靠的是服务层的
-- 条件更新与唯一约束。照抄 fe_okr_relation / fe_okr_report 的口径写清「未启用」，
-- 避免后来人以为改冲突已有版本控制兜底。
COMMENT ON COLUMN fe_okr_plan.version IS '乐观锁版本号（沿用 OKR 表清单约定，当前代码未启用 @Version）';

-- 四个高频过滤列各一条部分索引：只索引未删行，删除线以下的历史行不进索引
CREATE INDEX IF NOT EXISTS idx_okr_plan_kr ON fe_okr_plan (kr_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_okr_plan_objective ON fe_okr_plan (objective_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_okr_plan_cycle ON fe_okr_plan (cycle_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_okr_plan_owner ON fe_okr_plan (owner_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 任务关联挂到计划：一个任务只属于一个计划（plan_id 单值列，不是关联表）
-- ----------------------------------------------------------------------------
ALTER TABLE fe_okr_task_link ADD COLUMN IF NOT EXISTS plan_id bigint;
COMMENT ON COLUMN fe_okr_task_link.plan_id IS '任务支撑的计划，NULL 表示仅挂 KR（历史数据兼容）';
CREATE INDEX IF NOT EXISTS idx_okr_link_plan ON fe_okr_task_link (plan_id) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 打卡关联计划与任务：kr 有打卡要关联计划任务
-- ----------------------------------------------------------------------------
ALTER TABLE fe_okr_checkin ADD COLUMN IF NOT EXISTS plan_id bigint;
ALTER TABLE fe_okr_checkin ADD COLUMN IF NOT EXISTS task_id bigint;
COMMENT ON COLUMN fe_okr_checkin.plan_id IS '本次打卡支撑的计划，NULL 表示只报到 KR（历史数据/无计划 KR 兼容）';
COMMENT ON COLUMN fe_okr_checkin.task_id IS '本次打卡支撑的任务，须已关联到 plan_id（plan_id 为空时须已关联到该 KR）';
