-- =====================================================================
-- 20261013-chenweihua: 表单物理表加业务主键 biz_key（批次 B4 / F4.1）
--
-- 背景：原设计把 (inst_id, step_id) 当业务唯一键，数据必须挂在流程实例上。
--       非流程场景（独立填报、数据收集）根本存不进去 —— 写入侧校验
--       instId == null 直接返回失败。用户需求是「以后不管什么地方用这个表单
--       新建的数据都保存到这个表中」，所以唯一性必须换成与流程无关的 biz_key。
--
-- 🔴 无损要求：本脚本只 ADD COLUMN + UPDATE + CREATE INDEX，不 DROP / DELETE / TRUNCATE。
--    迁移前后各表的 count(*) 必须完全一致（fd_1=31 行、fd_2=5 行是可核对的基准）。
--
-- 🔴 存量表逐个 ALTER，不用动态 SQL 循环：便于回滚与 code review。
--    表名取自 fe_frm_physical_table 实查（form_key = fd_1..fd_6，版本均为 1）。
--    若将来出现新版本物理表（fe_frm_fd_7_v1 等），需另行追加对应 ALTER 语句 ——
--    本脚本不覆盖未来表，这是刻意的：自动 ALTER 全部表在生产上不可回滚。
--
-- ⚠️ 本脚本幂等：可重复执行。ADD COLUMN IF NOT EXISTS / UPDATE ... WHERE biz_key IS NULL /
--    CREATE UNIQUE INDEX IF NOT EXISTS 三者均可重入。
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. 加 biz_key 列（业务主键，可空：存量表在回填前必然有 NULL）
--    VARCHAR(128) 足够容纳 {instId(64)}:{stepId(64)} 与 #id 后缀
-- ---------------------------------------------------------------------
ALTER TABLE fe_frm_fd_1_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);
ALTER TABLE fe_frm_fd_2_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);
ALTER TABLE fe_frm_fd_3_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);
ALTER TABLE fe_frm_fd_4_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);
ALTER TABLE fe_frm_fd_5_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);
ALTER TABLE fe_frm_fd_6_v1 ADD COLUMN IF NOT EXISTS biz_key VARCHAR(128);

COMMENT ON COLUMN fe_frm_fd_1_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';
COMMENT ON COLUMN fe_frm_fd_2_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';
COMMENT ON COLUMN fe_frm_fd_3_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';
COMMENT ON COLUMN fe_frm_fd_4_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';
COMMENT ON COLUMN fe_frm_fd_5_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';
COMMENT ON COLUMN fe_frm_fd_6_v1.biz_key IS '业务主键,脱离流程实例的稳定标识';

-- ---------------------------------------------------------------------
-- 2. 回填存量 biz_key
--
-- 🔴 格式必须与 BizKeyGenerator.forProcess() 逐字符一致：{instId}:{stepId}。
--    清单原文建议回填成 formKey||':'||inst_id（带 fd_1 前缀），**本脚本刻意不照做**：
--    生成器产出的键不带 formKey 前缀，若存量回填带了前缀，同一条数据就会有两个键：
--      存量行 biz_key = "fd_1:inst-abc:step-1"   （按清单回填）
--      再次保存     biz_key = "inst-abc:step-1"   （BizKeyGenerator 产出）
--    两者在唯一索引上都不冲突 ⇒ upsert 走 INSERT 分支 ⇒ 每次保存都新增一行，
--    数据静默翻倍且不报错。这比"键不好看"严重得多。
--    跨表单隔离由唯一索引的 form_key 列保证，不需要在键里再编码一次 formKey。
--
--    ⚠️ step_id 为空的存量行走 'main'，与 BizKeyGenerator.DEFAULT_STEP 一致。
--       若用空串，键会变成 "inst-abc:"，与后续新写入的 "inst-abc:main" 对不上。
-- ---------------------------------------------------------------------
UPDATE fe_frm_fd_1_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;
UPDATE fe_frm_fd_2_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;
UPDATE fe_frm_fd_3_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;
UPDATE fe_frm_fd_4_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;
UPDATE fe_frm_fd_5_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;
UPDATE fe_frm_fd_6_v1 SET biz_key = coalesce(nullif(btrim(inst_id), ''), 'standalone') || ':' || coalesce(nullif(btrim(step_id), ''), 'main') WHERE biz_key IS NULL;

-- ---------------------------------------------------------------------
-- 2b. 消除回填后残留的键冲突 —— 只改键，绝不删行
--
-- 🔴 为什么会有冲突（实测 fd_1：29 行冲突）：
--    存量约束是 UNIQUE(inst_id, step_id)，而 PostgreSQL 的 UNIQUE 把多个 NULL 视为
--    **互不相同**。这批行的 step_id 全是 NULL，于是
--      - ON CONFLICT (inst_id, step_id) 永远不命中 ⇒ 每次保存都 INSERT 一行
--      - 同一 inst_id 的 29 次保存就攒成 29 行（实测 id = 5,6,10,31,...,5096）
--    所以它们不是 29 份不同业务数据，而是同一次保存被重复写入 29 次的历史产物
--    （实测 29 行 data_status 全为 draft、业务列全为空）。
--
-- 🔴 为什么不能删行去重：本脚本承诺无损。哪怕这些行内容相同，删掉也是拿生产数据
--    冒险 —— 万一某行的业务列有值，删除就是静默丢数据，且不可回滚。
--    正确做法是让每行都拿到**唯一但确定**的键：保留一行规范键，其余追加 #id 后缀。
--
--    保留规范键的是 id 最小的那行（最早创建的那次保存）。选它而不是"最新一行"是
--    刻意的：最新行可能是用户误操作产生的空草稿，而下一次按 biz_key 的 upsert
--    会命中规范键那行，把它更新成最新数据 —— 这正是 upsert 应有的语义
--    （「这条业务数据只有一个位置，后续保存都更新它」）。
--
--    该 UPDATE 幂等：WHERE 里限定了「同键且非最小 id」，重跑时影响 0 行。
-- ---------------------------------------------------------------------
UPDATE fe_frm_fd_1_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_1_v1 x WHERE x.biz_key = d.biz_key);
UPDATE fe_frm_fd_2_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_2_v1 x WHERE x.biz_key = d.biz_key);
UPDATE fe_frm_fd_3_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_3_v1 x WHERE x.biz_key = d.biz_key);
UPDATE fe_frm_fd_4_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_4_v1 x WHERE x.biz_key = d.biz_key);
UPDATE fe_frm_fd_5_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_5_v1 x WHERE x.biz_key = d.biz_key);
UPDATE fe_frm_fd_6_v1 d SET biz_key = d.biz_key || '#' || d.id
 WHERE d.id > (SELECT min(x.id) FROM fe_frm_fd_6_v1 x WHERE x.biz_key = d.biz_key);

-- ---------------------------------------------------------------------
-- 3. 部分唯一索引（partial unique index）
--
-- 🔴 为什么用 CREATE UNIQUE INDEX 而不是 ALTER TABLE ADD CONSTRAINT UNIQUE：
--    1) 带 WHERE del_flag = 0 —— 软删的行不该占用业务主键。
--       用户「删掉一条重建」时 del_flag=1 的旧行还在库里，若约束不带条件，
--       新行会撞上旧行的键，用户永远建不出第二条相同业务数据。
--    2) PG 的 UNIQUE 约束对 NULL 是「多行不冲突」（就是上面 2b 踩的坑），
--       语义与本场景不符：biz_key 为 NULL 的行会彼此放过，唯一性形同虚设。
--       业务上应由写入侧保证总是带上 biz_key（见 FormDataSaveService）。
--    3) 索引名带表名短码，避免多表在同一 schema 下重名。
--
-- ⚠️ 建索引前 PG 会扫全表；fd_1 当前仅 31 行，代价可忽略。
--    若将来物理表行数上百万，应改为 CREATE UNIQUE INDEX CONCURRENTLY（不能在事务内跑）。
-- ---------------------------------------------------------------------
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_1_v1 ON fe_frm_fd_1_v1 (form_key, biz_key) WHERE del_flag = 0;
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_2_v1 ON fe_frm_fd_2_v1 (form_key, biz_key) WHERE del_flag = 0;
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_3_v1 ON fe_frm_fd_3_v1 (form_key, biz_key) WHERE del_flag = 0;
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_4_v1 ON fe_frm_fd_4_v1 (form_key, biz_key) WHERE del_flag = 0;
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_5_v1 ON fe_frm_fd_5_v1 (form_key, biz_key) WHERE del_flag = 0;
CREATE UNIQUE INDEX IF NOT EXISTS uk_frm_biz_fd_6_v1 ON fe_frm_fd_6_v1 (form_key, biz_key) WHERE del_flag = 0;
