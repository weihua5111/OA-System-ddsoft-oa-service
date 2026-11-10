-- ============================================================================
-- 20261110-chenweihua：OKR 报告表 fe_okr_report（日报 / 周报 / 月报 / 复盘）
--
-- 背景：
--   产品要求「目标或 KR 要可以写日报（日打卡）、周报（周打卡）、月报和复盘」，并且报告能挂
--   项目、KR、目标、日程、流程实例、合同、客户等业务对象上。挂接这件事本轮不新建表，直接复用
--   刚落地的通用关联表 fe_okr_relation（V20261110_02），报告侧只多出 source_type + source_id
--   两列，与 fe_okr_relation 的源对象语义完全同构，前端一次接入即可复用关联选择器。
--   本表只承载报告的<b>叙述性正文</b>（KPTP 五段）与周期定位。
--
-- 为什么不复用 fe_okr_checkin：
--   打卡记的是「本周期的指标读数」——current_value 是 numeric、带 target_value、delta_value、
--   direction、完成率、confidence，整套字段服务于 KR 进度与风险趋势的<b>数值计算</b>，
--   且回写路径（freshest reading 判据、按周重算进度）都建立在这些列上。
--   报告是纯文本叙述，没有读数、不参与任何进度计算；两者同表会让一半列对另一半场景恒空，
--   还会让「这一周打了几次卡」和「这一周写了几份报告」两套唯一约束互相打架。
--   日/周打卡本身保留，不在报告里重做。
--
-- 为什么不复用 fe_crm_work_report：
--   CRM 工作报告的主键语义是「某人在某时段的工作汇报」（submitter_id + period_start/end +
--   自由文本 content），不绑定 OKR 对象、没有 KPTP 分栏，也没有 confidence/status 的 OKR 口径；
--   跨域复用等于把 CRM 的表结构拉进 OKR 域，违反分域规范，且 CRM 侧已有的列表/审批逻辑会被牵连。
--
-- 与 fe_okr_review 的边界（复盘为什么还在本表再加一档）：
--   fe_okr_review 是<b>周期复盘</b>的产物：cycle_id 必填、title 必填、字段是
--   good/bad/learnings/next_actions，带 is_shared 进学习库，服务的是「这个周期开过一次复盘会」。
--   本表的 review 是<b>某条目标/KR 的复盘报告</b>，与日/周/月报共用同一套 KPTP 分栏和同一个
--   列表入口，前端在一条 KR 下面能连着看它的日报、周报、月报和复盘。两者不互相替代。
--
-- 周期定位的取舍（为什么不照抄 fe_okr_checkin 的 cycle_week）：
--   checkin 只有一个粒度（周），用整数 cycle_week 表达「周期内第几周」最直接。报告有四种粒度，
--   日 / 月 / 复盘都没有周次可填，硬加 cycle_week 只能服务四分之一的行，还会和日期各说一套、
--   互相漂移。故统一用一列 period_start 表达锚点日期：
--     day    = 当天
--     week   = 该周周一（与 fe_okr_checkin.week_start 同口径，两边可直接按日期对齐）
--     month  = 当月 1 号
--     review = 成文日期（唯一性由 cycle_id 那条部分唯一索引保证，与日期无关）
--   归一化由服务层写库前完成，「第几周」需要时按 cycle_id 关联周期起始日推算，不落冗余列。
--
-- confidence 为什么可空（checkin 里它是 NOT NULL DEFAULT 'on_track'）：
--   打卡的信心度是每周必答项，且 KR 风险趋势统计只读 fe_okr_checkin.confidence；报告的信心度
--   只是作者的主观附注，允许留空。给它一个 'on_track' 默认值会把「没填」伪装成「正常」，
--   所以留空就是 NULL，本表的 confidence <b>不参与</b>任何 KR 统计，避免与打卡双口径重复计数。
--
-- 不建 owner_id / dept_id：归属对象已经带着 owner 与部门，报告的可见性一律通过源对象的
--   数据范围断言（与 fe_okr_relation 同一套判据），「谁写的」由 create_by 回答，再加两列
--   冗余列只会在源对象换人后变成脏数据。
--
-- 约定（与 V20261010_01__okr_schema.sql 同风格）：
--   id 用雪花 bigint；主键约束显式命名；索引 IF NOT EXISTS 幂等；表和每列都带 COMMENT。
-- ============================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS fe_okr_report (
    id              bigint      NOT NULL,
    source_type     varchar(16) NOT NULL,
    source_id       bigint      NOT NULL,
    objective_id    bigint      NOT NULL,
    cycle_id        bigint      NOT NULL,
    report_type     varchar(16) NOT NULL,
    period_start    date        NOT NULL,
    keep_text       text,
    problem_text    text,
    try_text        text,
    unfinished_text text,
    plan_text       text,
    confidence      varchar(16),
    status          varchar(16) NOT NULL DEFAULT 'draft',
    del_flag        char(1)     NOT NULL DEFAULT '0',
    tenant_id       varchar(20) NOT NULL DEFAULT '000000',
    version         integer     NOT NULL DEFAULT 0,
    create_by       bigint,
    create_time     timestamp,
    update_by       bigint,
    update_time     timestamp,
    CONSTRAINT pk_fe_okr_report PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_report IS 'OKR 报告（目标/KR 的日报、周报、月报、复盘正文）';
COMMENT ON COLUMN fe_okr_report.id IS '主键，雪花 ID（非自增）';
COMMENT ON COLUMN fe_okr_report.source_type IS '报告挂在什么对象上：objective 目标 / key_result 关键结果（与 fe_okr_relation.source_type 同语义）';
COMMENT ON COLUMN fe_okr_report.source_id IS '源对象 id，按 source_type 分别对齐 fe_okr_objective.id / fe_okr_key_result.id';
COMMENT ON COLUMN fe_okr_report.objective_id IS '归属目标 id，由源对象继承（源是 KR 时取 KR 的 objective_id），不接受调用方传入';
COMMENT ON COLUMN fe_okr_report.cycle_id IS '归属周期 id，同样由源对象继承；复盘的唯一性按这一列判定';
COMMENT ON COLUMN fe_okr_report.report_type IS 'day 日报 / week 周报 / month 月报 / review 复盘';
COMMENT ON COLUMN fe_okr_report.period_start IS '周期锚点：day=当天、week=该周周一、month=当月 1 号、review=成文日期（写库前归一化）';
COMMENT ON COLUMN fe_okr_report.keep_text IS 'Keep 本期完成了哪些';
COMMENT ON COLUMN fe_okr_report.problem_text IS 'Problem 遇到什么问题';
COMMENT ON COLUMN fe_okr_report.try_text IS 'Try 准备尝试什么';
COMMENT ON COLUMN fe_okr_report.unfinished_text IS '本期未完成事项';
COMMENT ON COLUMN fe_okr_report.plan_text IS 'Plan 下期任务';
COMMENT ON COLUMN fe_okr_report.confidence IS '作者主观信心度：on_track 正常 / at_risk 风险 / off_track 失控；可空，不参与 KR 风险趋势统计（那套只读 fe_okr_checkin）';
COMMENT ON COLUMN fe_okr_report.status IS 'draft 草稿 / submitted 已提交（取值与 fe_okr_review.status 同口径）';
COMMENT ON COLUMN fe_okr_report.del_flag IS '删除标志：0 代表存在，1 代表删除';
COMMENT ON COLUMN fe_okr_report.tenant_id IS '租户编号';
COMMENT ON COLUMN fe_okr_report.version IS '乐观锁版本号（沿用 OKR 表清单约定，当前代码未启用 @Version）';
COMMENT ON COLUMN fe_okr_report.create_by IS '创建人，即写这份报告的人，对齐 sys_user.user_id；接口出参的报告人昵称由该列翻译';
COMMENT ON COLUMN fe_okr_report.create_time IS '创建时间';
COMMENT ON COLUMN fe_okr_report.update_by IS '更新人';
COMMENT ON COLUMN fe_okr_report.update_time IS '更新时间';

-- 按源对象翻报告：某条 KR 下面从新到旧的历史列表
CREATE INDEX IF NOT EXISTS idx_okr_report_source ON fe_okr_report (source_type, source_id, period_start);
-- 目标维度汇总：一条目标（含其下所有 KR）的报告
CREATE INDEX IF NOT EXISTS idx_okr_report_objective ON fe_okr_report (objective_id);
-- 周期维度汇总 + 复盘唯一性判定的前缀
CREATE INDEX IF NOT EXISTS idx_okr_report_cycle ON fe_okr_report (cycle_id);
-- 「我写的报告」：create_by 选择性最高，再按周期倒序
CREATE INDEX IF NOT EXISTS idx_okr_report_creator ON fe_okr_report (create_by, period_start);

-- 同一归属对象 + 同一报告类型 + 同一周期只允许一份（防止同一天写两份日报）。
-- del_flag 参与条件：软删的那份不占坑，允许重建。
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_report_source_period
    ON fe_okr_report (source_type, source_id, report_type, period_start) WHERE del_flag = '0';
-- 复盘按周期判定而不是按日期：同一个目标/KR 在一个周期里只有一份复盘，
-- 换天重写不该绕过这条规则，所以单独一条部分唯一索引（只对 review 生效）。
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_report_review_cycle
    ON fe_okr_report (source_type, source_id, cycle_id) WHERE del_flag = '0' AND report_type = 'review';

COMMIT;
