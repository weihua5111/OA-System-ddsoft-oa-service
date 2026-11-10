-- ============================================================================
-- 20261110-chenweihua：OKR 打卡增加「日打卡」粒度
--
-- 背景：
--   fe_okr_checkin 原先只有周打卡一种口径，唯一索引 uk_okr_checkin_kr_week
--   直接按 (key_result_id, cycle_week) 去重。产品要加日打卡 tab：同一条 KR
--   在同一周里既有一条周卡，也可以有多条日卡。若日卡也写进这张表而不区分粒度，
--   第一张日卡就会把该周的周卡名额占掉（周卡再也打不了），反过来周卡也会挡住日卡。
--
-- 为什么把一条唯一索引拆成两条部分索引：
--   去重口径按粒度不同，单条索引表达不了「周卡按周唯一 + 日卡按日唯一」两套规则。
--   用 WHERE granularity=... 切成两个部分索引，各自的判据互不干扰，且优化器只
--   扫描自己那一半行，日卡累积得再多也不会拖慢周卡的查重。
--
-- 旧行的归属（务必确认）：
--   ADD COLUMN ... NOT NULL DEFAULT 'week' 让所有存量行拿到 'week'。PG 对「常量
--   默认值 + 非易变」走 fast-default，不重写表体，但读出来的值确定是 'week'，
--   因此存量打卡全部按周卡口径继续生效，周卡唯一约束的行为与拆分前完全一致。
--   反过来说，日卡是本次新引入的口径，存量库里一行都没有，不需要任何回填 UPDATE。
--
-- 索引维度没有加 cycle_id：
--   与拆分前保持一致。cycle_id 由 key_result_id 唯一决定（KR 不跨周期迁移），
--   加进去不改变约束强度，只是把老索引的形态动掉，本次不顺手改。
-- ============================================================================

BEGIN;

ALTER TABLE fe_okr_checkin
    ADD COLUMN IF NOT EXISTS granularity varchar(16) NOT NULL DEFAULT 'week';

COMMENT ON COLUMN fe_okr_checkin.granularity IS
    '打卡粒度：week 周打卡（一周一条，归属 cycle_week）/ day 日打卡（一天一条，不占周次格子，cycle_week 恒为 0）';

-- 表注释原本写死「每周打卡记录」，日卡进来后这句话已经不成立，留着会误导后来人
COMMENT ON TABLE fe_okr_checkin IS 'OKR 打卡记录（周打卡与日打卡同表存放，按 granularity 区分）';

-- 周卡：沿用拆分前的 (key_result_id, cycle_week) 判据，只多加一个 granularity='week' 条件。
-- cycle_week IS NOT NULL 在当前列定义（NOT NULL DEFAULT 0）下恒成立，留着是为了
-- 将来该列一旦放开非空时，哨兵值行不会被这条索引误约束。
DROP INDEX IF EXISTS uk_okr_checkin_kr_week;
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_checkin_kr_week
    ON fe_okr_checkin (key_result_id, cycle_week)
    WHERE del_flag = '0' AND granularity = 'week' AND cycle_week IS NOT NULL;

-- 日卡：同一条 KR 同一天只允许一条。checkin_date IS NOT NULL 是防御性条件——
-- 该列建表时可空，而写入侧永远补当天日期，真出现 NULL 让它落在唯一约束之外，
-- 比 NULL 之间互相判重更符合「没日期就等于不参与按日去重」的直觉。
CREATE UNIQUE INDEX IF NOT EXISTS uk_okr_checkin_kr_day
    ON fe_okr_checkin (key_result_id, checkin_date)
    WHERE del_flag = '0' AND granularity = 'day' AND checkin_date IS NOT NULL;

-- 日卡列表按「某条 KR 的日期倒序」翻，顺带给上面两条部分索引的 key_result_id 前缀兜底
CREATE INDEX IF NOT EXISTS idx_okr_checkin_kr_date
    ON fe_okr_checkin (key_result_id, checkin_date);

COMMIT;
