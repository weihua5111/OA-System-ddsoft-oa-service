-- ============================================================================
-- V20261010_01 OKR 目标管理系统 schema（20261010-chenweihua）
--
-- 依据文档：docs/OKR目标管理系统-方案-v3.1.md §3 数据模型（定稿）
-- 目标库  ：PostgreSQL 18.6 @ localhost:5432 / db=postgres
--
-- 幂等性：全部 CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS，
--         在已执行过的库上重放安全，各语句跳过或空转。
-- 事务  ：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务，
--         脚本内再开一层会让「DDL 失败时回滚」的语义与 Flyway 状态表写入错位。
-- DROP  ：本脚本不含任何 DROP TABLE / DROP COLUMN，避免重放毁数据。
--
-- 🔴 字段口径（方案 v3.1 §3.2 F10 实测结论）：
--   project_id 用 bigint，对齐 fe_oa_project.id 实际类型
--   （B 套 FeOaProjectPO 声明为 String 属 PO 与 DB 不一致，勿跟随；
--     C 套 ProjectPO 另有 10 个库中不存在的字段，属声明幻觉，更不可作为建表依据）。
--     实测依据：
--       select column_name,data_type from information_schema.columns
--        where table_name='fe_oa_project'  →  id bigint
--       select column_name,data_type from information_schema.columns
--        where table_name='collab_task'    →  id bigint
--   同理 task_id 用 bigint 对齐 collab_task.id，owner_id 用 bigint 对齐 collab_task.owner_id。
--
-- 统一约定（与预约域一致）：
--   1. 主键统一 bigint，由应用层雪花算法生成（@TableId(type = IdType.ASSIGN_ID)，不建 identity）
--   2. 审计四字段 create_by/create_time/update_by/update_time，由 MyBatis-Plus 自动填充
--   3. del_flag char(1)：'0' 未删 / '1' 已删（方案 §3.1 定稿为 char(1)，非 varchar）
--   4. tenant_id varchar(20) DEFAULT '000000'，多租户隔离列，NOT NULL
--   5. version int 乐观锁（规范 §5.1 表清单要求，实体侧用 @Version 外置于 PO）
-- ============================================================================


-- ----------------------------------------------------------------------------
-- 3.1.1 周期（状态机 + week_count）
-- ----------------------------------------------------------------------------
-- 周期是 OKR 的时间容器，一个周期内才允许挂目标。状态机 draft→active→scoring→archived
-- 单向不可逆：归档后全周期只读，这是「历史季度不可篡改」的落地方式。
-- week_count 落库而非每次现算：周次推算依赖周期起止日，重算口径一旦改动会让历史打卡
-- 的「第几周」集体漂移，落库后口径与写入当时一致。
CREATE TABLE IF NOT EXISTS fe_okr_cycle (
    id            bigint       NOT NULL,
    cycle_name    varchar(128) NOT NULL,
    cycle_code    varchar(64),
    cycle_type    varchar(32)  NOT NULL DEFAULT 'quarter',
    start_date    date         NOT NULL,
    end_date      date         NOT NULL,
    week_count    integer      NOT NULL DEFAULT 0,
    status        varchar(32)  NOT NULL DEFAULT 'draft',
    is_current    char(1)      NOT NULL DEFAULT '0',
    dept_id       bigint,
    remark        varchar(512),
    del_flag      char(1)      NOT NULL DEFAULT '0',
    tenant_id     varchar(20)  NOT NULL DEFAULT '000000',
    version       integer      NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_okr_cycle PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_cycle IS 'OKR 周期';
COMMENT ON COLUMN fe_okr_cycle.cycle_type IS 'quarter 季度 / half_year 半年 / year 年度';
COMMENT ON COLUMN fe_okr_cycle.status IS 'draft 草稿 / active 进行中 / scoring 评分中 / archived 已归档';
COMMENT ON COLUMN fe_okr_cycle.is_current IS '1 当前周期（全局唯一，由服务层保证）';
COMMENT ON COLUMN fe_okr_cycle.week_count IS '周期总周数，创建时按起止日推算落库，避免重算导致历史打卡周次漂移';

CREATE INDEX IF NOT EXISTS idx_okr_cycle_status ON fe_okr_cycle (status);
CREATE INDEX IF NOT EXISTS idx_okr_cycle_current ON fe_okr_cycle (is_current);
CREATE INDEX IF NOT EXISTS idx_okr_cycle_dates ON fe_okr_cycle (start_date, end_date);


-- ----------------------------------------------------------------------------
-- 3.1.2 目标 O（对齐树 parent_id/level/weight/owner_id NOT NULL + project_id/project_no）
-- ----------------------------------------------------------------------------
-- 对齐树靠 parent_id + level 双写：parent_id 定父子，level 定深度。
-- level 冗余落库是为了一次 SQL 取出「某层全部目标」而不用递归 CTE——
-- 组织下钻是统计页最高频查询，递归在大周期上代价不可接受。
-- project_id/project_no 是真实关联（v3.1 由「预留空字段」改为可写入），
-- 一对多关系写在 O 上而非独立关联表：项目关系低频且单向，独立表是过度设计。
CREATE TABLE IF NOT EXISTS fe_okr_objective (
    id            bigint       NOT NULL,
    cycle_id      bigint       NOT NULL,
    parent_id     bigint       NOT NULL DEFAULT 0,
    objective_no  varchar(64),
    title         varchar(500) NOT NULL,
    description   text,
    level         integer      NOT NULL DEFAULT 1,
    owner_id      bigint       NOT NULL,
    dept_id       bigint,
    weight        numeric(6,2) NOT NULL DEFAULT 0,
    progress      integer      NOT NULL DEFAULT 0,
    status        varchar(32)  NOT NULL DEFAULT 'draft',
    objective_type varchar(32) NOT NULL DEFAULT 'committed',
    -- 20261010-chenweihua: project_id 用 bigint，对齐 fe_oa_project.id 实际类型（B套PO声明为String属不一致，勿跟随）
    project_id    bigint,
    project_no    varchar(64),
    is_public     char(1)      NOT NULL DEFAULT '0',
    abandon_reason varchar(512),
    sort_order    integer      NOT NULL DEFAULT 0,
    del_flag      char(1)      NOT NULL DEFAULT '0',
    tenant_id     varchar(20)  NOT NULL DEFAULT '000000',
    version       integer      NOT NULL DEFAULT 0,
    create_by     bigint,
    create_time   timestamp,
    update_by     bigint,
    update_time   timestamp,
    CONSTRAINT pk_fe_okr_objective PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_objective IS 'OKR 目标 O（对齐树）';
COMMENT ON COLUMN fe_okr_objective.parent_id IS '父目标，0 表示顶层（公司级）';
COMMENT ON COLUMN fe_okr_objective.level IS '层级深度，1 起；冗余落库供组织下钻免递归查询';
COMMENT ON COLUMN fe_okr_objective.weight IS '同级权重，0-100；同级合计校验由服务层保证';
COMMENT ON COLUMN fe_okr_objective.owner_id IS '唯一负责人，NOT NULL：多人共责等于无人负责，方案 §4 M2 明确定稿';
COMMENT ON COLUMN fe_okr_objective.project_id IS '关联项目，bigint 对齐 fe_oa_project.id；OKR 只读该表';
COMMENT ON COLUMN fe_okr_objective.abandon_reason IS '放弃目标必填原因，方案 §4 M2 要求';
COMMENT ON COLUMN fe_okr_objective.objective_type IS 'committed 承诺型 / aspirational 挑战型';

CREATE INDEX IF NOT EXISTS idx_okr_obj_cycle ON fe_okr_objective (cycle_id);
CREATE INDEX IF NOT EXISTS idx_okr_obj_parent ON fe_okr_objective (parent_id);
CREATE INDEX IF NOT EXISTS idx_okr_obj_owner ON fe_okr_objective (owner_id);
CREATE INDEX IF NOT EXISTS idx_okr_obj_project ON fe_okr_objective (project_id);
CREATE INDEX IF NOT EXISTS idx_okr_obj_dept ON fe_okr_objective (dept_id);
CREATE INDEX IF NOT EXISTS idx_okr_obj_cycle_level ON fe_okr_objective (cycle_id, level);


-- ----------------------------------------------------------------------------
-- 3.1.3 关键结果 KR（指标类型、kr_type、方向、三值、owner_id NOT NULL）
-- ----------------------------------------------------------------------------
-- 三值 target_value / start_value / current_value 是评分引擎的输入：
--   score = (current - start) / (target - start)，方向由 direction 决定
-- start_value 是「基线」，必须填写（方案 §4 M4 基线必填）——不填基线则
-- 任何进步都算达成，评分失去意义。current_value 只由 CheckIn 打卡写入，
-- 任务/项目进度一律不落此列（方案 §2 核心红线）。
CREATE TABLE IF NOT EXISTS fe_okr_key_result (
    id             bigint       NOT NULL,
    objective_id   bigint       NOT NULL,
    cycle_id       bigint       NOT NULL,
    kr_no          varchar(64),
    title          varchar(500) NOT NULL,
    description    text,
    metric_type    varchar(32)  NOT NULL DEFAULT 'numeric',
    kr_type        varchar(32)  NOT NULL DEFAULT 'committed',
    direction      varchar(16)  NOT NULL DEFAULT 'increase',
    unit           varchar(32),
    start_value    numeric(20,4),
    target_value   numeric(20,4),
    current_value  numeric(20,4),
    owner_id       bigint       NOT NULL,
    dept_id        bigint,
    weight         numeric(6,2) NOT NULL DEFAULT 0,
    confidence     varchar(16)  NOT NULL DEFAULT 'on_track',
    progress       integer      NOT NULL DEFAULT 0,
    score          numeric(5,4),
    status         varchar(32)  NOT NULL DEFAULT 'draft',
    sort_order     integer      NOT NULL DEFAULT 0,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_key_result PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_key_result IS 'OKR 关键结果 KR';
COMMENT ON COLUMN fe_okr_key_result.metric_type IS 'numeric 数值 / percent 百分比 / milestone 里程碑 / boolean 布尔';
COMMENT ON COLUMN fe_okr_key_result.kr_type IS 'committed 承诺型 / aspirational 挑战型（方案 §4 M3 四类型之一）';
COMMENT ON COLUMN fe_okr_key_result.direction IS 'increase 越大越好 / decrease 越小越好 / maintain 保持区间';
COMMENT ON COLUMN fe_okr_key_result.start_value IS '基线值，评分分母来源，方案 §4 M4 要求必填';
COMMENT ON COLUMN fe_okr_key_result.current_value IS '当前指标值，仅 CheckIn 打卡写入；任务/项目进度绝不写此列';
COMMENT ON COLUMN fe_okr_key_result.score IS '得分 0-1，评分引擎产出，周期末人工定稿';

CREATE INDEX IF NOT EXISTS idx_okr_kr_objective ON fe_okr_key_result (objective_id);
CREATE INDEX IF NOT EXISTS idx_okr_kr_cycle ON fe_okr_key_result (cycle_id);
CREATE INDEX IF NOT EXISTS idx_okr_kr_owner ON fe_okr_key_result (owner_id);
CREATE INDEX IF NOT EXISTS idx_okr_kr_status ON fe_okr_key_result (status);


-- ----------------------------------------------------------------------------
-- 3.1.4 每周打卡（confidence、current_value、进展描述）
-- ----------------------------------------------------------------------------
-- 打卡是 KR 进度唯一的合法写入口。confidence 单独成列而非从数值推断：
-- 「数值在涨但负责人没信心」是最需要被提前发现的信号，而它恰恰与数值方向相反。
-- cycle_week 落库而非按打卡时间反算：补卡场景下打卡时间与归属周次必然不一致。
CREATE TABLE IF NOT EXISTS fe_okr_checkin (
    id             bigint       NOT NULL,
    key_result_id  bigint       NOT NULL,
    objective_id   bigint,
    cycle_id       bigint       NOT NULL,
    cycle_week     integer      NOT NULL DEFAULT 0,
    checkin_date   date,
    current_value  numeric(20,4),
    confidence     varchar(16)  NOT NULL DEFAULT 'on_track',
    progress_desc  text,
    blocker_flag   char(1)      NOT NULL DEFAULT '0',
    owner_id       bigint,
    dept_id        bigint,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_checkin PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_checkin IS 'OKR 每周打卡记录';
COMMENT ON COLUMN fe_okr_checkin.cycle_week IS '归属第几周，落库而非按打卡时间反算（补卡时二者不一致）';
COMMENT ON COLUMN fe_okr_checkin.confidence IS 'on_track 正常 / at_risk 有风险 / off_track 已偏航；不惩罚，仅作信号';
COMMENT ON COLUMN fe_okr_checkin.current_value IS '本次打卡后的指标值，回写 fe_okr_key_result.current_value';

CREATE INDEX IF NOT EXISTS idx_okr_checkin_kr ON fe_okr_checkin (key_result_id);
CREATE INDEX IF NOT EXISTS idx_okr_checkin_cycle_week ON fe_okr_checkin (cycle_id, cycle_week);
CREATE INDEX IF NOT EXISTS idx_okr_checkin_owner ON fe_okr_checkin (owner_id);
-- 同一 KR 同一周只允许一条打卡：漏填提醒与「本周是否已打卡」都靠这个唯一性判定，
-- 应用层靠先查后写会并发写重，故在库上兜底（方案 §4 M4 每周打卡）。
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_checkin_kr_week
    ON fe_okr_checkin (key_result_id, cycle_week) WHERE del_flag = '0';


-- ----------------------------------------------------------------------------
-- 3.1.5 阻塞项（状态、escalated）
-- ----------------------------------------------------------------------------
-- 阻塞项与打卡分离：打卡是周期性的正面汇报，阻塞是事件性的负面信号，
-- 二者的生命周期完全不同（阻塞可跨周存在，打卡每周重置）。
CREATE TABLE IF NOT EXISTS fe_okr_blocker (
    id             bigint       NOT NULL,
    key_result_id  bigint,
    objective_id   bigint,
    cycle_id       bigint,
    title          varchar(500) NOT NULL,
    description    text,
    blocker_type   varchar(32)  NOT NULL DEFAULT 'other',
    severity       varchar(16)  NOT NULL DEFAULT 'medium',
    status         varchar(32)  NOT NULL DEFAULT 'open',
    escalated      char(1)      NOT NULL DEFAULT '0',
    escalate_to    bigint,
    escalate_time  timestamp,
    resolve_desc   text,
    owner_id       bigint,
    dept_id        bigint,
    due_date       date,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_blocker PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_blocker IS 'OKR 阻塞项';
COMMENT ON COLUMN fe_okr_blocker.status IS 'open 未解决 / resolving 处理中 / resolved 已解决 / closed 已关闭';
COMMENT ON COLUMN fe_okr_blocker.escalated IS '1 已升级；升级后进入上级风险看板（方案 §4 M5）';

CREATE INDEX IF NOT EXISTS idx_okr_blocker_kr ON fe_okr_blocker (key_result_id);
CREATE INDEX IF NOT EXISTS idx_okr_blocker_status ON fe_okr_blocker (status);
CREATE INDEX IF NOT EXISTS idx_okr_blocker_cycle ON fe_okr_blocker (cycle_id);


-- ----------------------------------------------------------------------------
-- 3.1.6 评分（suggest_score vs final_score + 理由）
-- ----------------------------------------------------------------------------
-- 两阶段定稿：suggest_score 由引擎算，final_score 由人定。分开存是为了让
-- 「人工改了多少、为什么改」永久可追溯——只有一个 score 列时，人一旦覆盖，
-- 引擎口径是否正确就再也无法事后校验。
CREATE TABLE IF NOT EXISTS fe_okr_score (
    id             bigint       NOT NULL,
    cycle_id       bigint       NOT NULL,
    objective_id   bigint,
    key_result_id  bigint,
    target_type    varchar(32)  NOT NULL DEFAULT 'key_result',
    owner_id       bigint,
    dept_id        bigint,
    suggest_score  numeric(5,4),
    final_score    numeric(5,4),
    score_level    varchar(16),
    -- 20261010-chenweihua：引擎口径快照（基线/目标/当前三值），
    -- 周期末复核时若发现分数异常，可据此还原当时输入而不用翻历史版本
    score_basis    jsonb,
    adjust_reason  varchar(512),
    locked_flag    char(1)      NOT NULL DEFAULT '0',
    lock_time      timestamp,
    scorer_id      bigint,
    score_time     timestamp,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by     bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_score PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_score IS 'OKR 评分（两阶段定稿）';
COMMENT ON COLUMN fe_okr_score.target_type IS 'objective 目标级 / key_result 关键结果级';
COMMENT ON COLUMN fe_okr_score.suggest_score IS '评分引擎建议分 0-1，不落 final_score';
COMMENT ON COLUMN fe_okr_score.final_score IS '人工定稿分 0-1，与 suggest_score 的差异即人工调整量';
COMMENT ON COLUMN fe_okr_score.score_level IS 'excellent 达标 / good 基本达标 / poor 未达标（方案 §4 M6 三档）';
COMMENT ON COLUMN fe_okr_score.locked_flag IS '1 已锁定，锁定后不可再改（方案 §4 M6）';

CREATE INDEX IF NOT EXISTS idx_okr_score_cycle ON fe_okr_score (cycle_id);
CREATE INDEX IF NOT EXISTS idx_okr_score_objective ON fe_okr_score (objective_id);
CREATE INDEX IF NOT EXISTS idx_okr_score_kr ON fe_okr_score (key_result_id);


-- ----------------------------------------------------------------------------
-- 3.1.7 变更留痕（before/after JSONB）
-- ----------------------------------------------------------------------------
-- 用 JSONB 存前后快照而非逐字段建列：留痕要记录的是「任意字段的任意变更」，
-- 逐字段建列意味着每次新增业务字段都要同时改留痕表，那是永无止境的迁移。
-- JSONB 让留痕表对业务字段完全免疫。
CREATE TABLE IF NOT EXISTS fe_okr_change_log (
    id             bigint       NOT NULL,
    cycle_id       bigint,
    target_type    varchar(32)  NOT NULL,
    target_id      bigint       NOT NULL,
    action         varchar(32)  NOT NULL,
    field_name     varchar(128),
    before_value   jsonb,
    after_value    jsonb,
    change_reason  varchar(512),
    operator_id    bigint,
    operator_name  varchar(128),
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time   timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_change_log PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_change_log IS 'OKR 变更留痕';
COMMENT ON COLUMN fe_okr_change_log.target_type IS 'objective / key_result / cycle / score 等被改对象类型';
COMMENT ON COLUMN fe_okr_change_log.action IS 'create / update / delete / abandon / lock 等动作';
COMMENT ON COLUMN fe_okr_change_log.before_value IS '变更前快照（jsonb），字段级单位为值，整对象级为对象快照';
COMMENT ON COLUMN fe_okr_change_log.change_reason IS '变更原因，方案 §4 M7 要求必填';

CREATE INDEX IF NOT EXISTS idx_okr_chg_target ON fe_okr_change_log (target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_okr_chg_cycle ON fe_okr_change_log (cycle_id);
CREATE INDEX IF NOT EXISTS idx_okr_chg_time ON fe_okr_change_log (create_time);


-- ----------------------------------------------------------------------------
-- 3.1.8 复盘（学习沉淀）
-- ----------------------------------------------------------------------------
-- 复盘按周期存一条，四个维度（做得好/不足/学到/下季改进）拆列而非一个长文本：
-- 学习库检索要按维度召回，塞进一个 text 里就只能全文模糊匹配。
CREATE TABLE IF NOT EXISTS fe_okr_review (
    id             bigint       NOT NULL,
    cycle_id       bigint       NOT NULL,
    objective_id   bigint,
    dept_id        bigint,
    title          varchar(500) NOT NULL,
    summary        text,
    good_points    text,
    bad_points     text,
    learnings      text,
    next_actions   text,
    owner_id       bigint,
    status         varchar(32)  NOT NULL DEFAULT 'draft',
    is_shared      char(1)      NOT NULL DEFAULT '0',
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_review PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_review IS 'OKR 复盘记录';
COMMENT ON COLUMN fe_okr_review.status IS 'draft 草稿 / submitted 已提交';
COMMENT ON COLUMN fe_okr_review.is_shared IS '1 进入学习库，全公司可见（方案 §4 M9）';

CREATE INDEX IF NOT EXISTS idx_okr_review_cycle ON fe_okr_review (cycle_id);
CREATE INDEX IF NOT EXISTS idx_okr_review_dept ON fe_okr_review (dept_id);


-- ----------------------------------------------------------------------------
-- 3.1.9 任务关联（key_result_id ↔ task_id + 双向索引）
-- ----------------------------------------------------------------------------
-- 自建关联表而非给 collab_task 加 okr_id 列（方案 §1.3 方案 C）：
-- ①任务域零侵入，不加列不触发任务域重构；②多对多关系独立表才装得下；
-- ③索引按 OKR 查询模式（已知 KR 找任务 / 已知任务找 KR 双向）分别建。
-- 不用 collab_task_relation：其 external_no 是 varchar，承载不了雪花 bigint，
-- 且那是任务域所有的表，跨域写违反规范 §5.4。
CREATE TABLE IF NOT EXISTS fe_okr_task_link (
    id             bigint       NOT NULL,
    key_result_id  bigint       NOT NULL,
    objective_id   bigint,
    cycle_id       bigint,
    task_id        bigint       NOT NULL,
    link_type      varchar(32)  NOT NULL DEFAULT 'support',
    milestone_flag char(1)      NOT NULL DEFAULT '0',
    sort_order     integer      NOT NULL DEFAULT 0,
    del_flag       char(1)      NOT NULL DEFAULT '0',
    tenant_id      varchar(20)  NOT NULL DEFAULT '000000',
    version        integer      NOT NULL DEFAULT 0,
    create_by      bigint,
    create_time    timestamp,
    update_by      bigint,
    update_time    timestamp,
    CONSTRAINT pk_fe_okr_task_link PRIMARY KEY (id)
);
COMMENT ON TABLE fe_okr_task_link IS 'OKR 任务关联（KR ↔ 任务多对多）';
COMMENT ON COLUMN fe_okr_task_link.task_id IS 'bigint 对齐 collab_task.id，OKR 侧只读任务表';
COMMENT ON COLUMN fe_okr_task_link.link_type IS 'support 支撑 / milestone 里程碑';
COMMENT ON COLUMN fe_okr_task_link.milestone_flag IS '1 里程碑型任务（方案 §4 M11）';

-- 双向索引：KR→任务（详情页列出关联任务）与 任务→KR（任务页回显所属 OKR）都是高频路径
CREATE INDEX IF NOT EXISTS idx_okr_link_kr ON fe_okr_task_link (key_result_id);
CREATE INDEX IF NOT EXISTS idx_okr_link_task ON fe_okr_task_link (task_id);
CREATE INDEX IF NOT EXISTS idx_okr_link_objective ON fe_okr_task_link (objective_id);
-- 同一 KR 与同一任务不重复挂载；del_flag 参与条件保证解绑后可重新挂
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_link_kr_task
    ON fe_okr_task_link (key_result_id, task_id) WHERE del_flag = '0';
