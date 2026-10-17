-- ================================================================
-- fe_wf_timing_submit_rule 按流程版本隔离（新增 proc_version）
-- ================================================================
-- 作者：陈伟华
-- 日期：2026-10-16
--
-- 【问题】定时提交配置只按 definition_id 唯一定位，全流程所有版本共用一条。
--   在 V1 上编辑定时提交规则，V2..V8 读到的也是这份被改过的配置，
--   即"改一个版本、污染全部版本"。
--
-- 【本次修复】把唯一定位键从 definition_id 扩到 (definition_id, proc_version)：
--   1) 加列 proc_version，历史行回填 1（历史配置本来就是一个模型一份，归属 V1）
--   2) 收紧为 NOT NULL DEFAULT 1
--   3) 删除旧的单列唯一索引 idx_timing_rule_def —— 不删的话，
--      同一 definition_id 的第二个版本永远插不进去，新约束形同虚设
--   4) 建 (definition_id, proc_version) 唯一索引，建之前先清理重复行
--
-- 【为什么唯一索引带 WHERE del_flag = 0】
--   本表是逻辑删除（del_flag），唯一约束若不带该条件，会出现：
--   V1 删除（del_flag=1）后再保存 V1 → 插入新行 → 与那条墓碑行撞唯一键 → 保存失败。
--   同一目录的 uk_process_def_key_version（fe_wf_process_definition）
--   用的正是 model_key + version + WHERE del_flag = 0 的写法，此处与之对齐。
--
-- 【重复行清理】按 (definition_id, proc_version) 分组，保留 update_time 最新的一条；
--   update_time / create_time 可能为 NULL，用 NULLS LAST 兜底，最后以 id 升序定序保证可重复执行结果一致。
--   正常情况下旧单列唯一索引已经保证 definition_id 不重复，这里是防御性处理。
-- ================================================================

-- 1) 新增列（可重复执行）
ALTER TABLE fe_wf_timing_submit_rule
    ADD COLUMN IF NOT EXISTS proc_version integer;

-- 2) 历史数据回填为 1
UPDATE fe_wf_timing_submit_rule
SET proc_version = 1
WHERE proc_version IS NULL;

-- 3) 收紧为 NOT NULL DEFAULT 1
ALTER TABLE fe_wf_timing_submit_rule
    ALTER COLUMN proc_version SET DEFAULT 1;

ALTER TABLE fe_wf_timing_submit_rule
    ALTER COLUMN proc_version SET NOT NULL;

COMMENT ON COLUMN fe_wf_timing_submit_rule.proc_version IS '流程定义版本号，从1开始；定时提交配置按 (definition_id, proc_version) 隔离';

-- 4) 删除旧的单列唯一索引（definition_id 唯一），改为复合唯一
DROP INDEX IF EXISTS idx_timing_rule_def;

-- 5) 清理重复行：同 (definition_id, proc_version) 只保留 update_time 最新的一条
DELETE FROM fe_wf_timing_submit_rule t
WHERE t.id NOT IN (
    SELECT d.keep_id
    FROM (
        SELECT r.id AS keep_id,
               ROW_NUMBER() OVER (
                   PARTITION BY r.definition_id, r.proc_version
                   ORDER BY r.update_time DESC NULLS LAST,
                            r.create_time DESC NULLS LAST,
                            r.id ASC
               ) AS rn
        FROM fe_wf_timing_submit_rule r
    ) d
    WHERE d.rn = 1
);

-- 6) 复合唯一索引：同一流程定义的同一版本只允许一条未删除配置
CREATE UNIQUE INDEX IF NOT EXISTS uk_timing_rule_def_version
    ON fe_wf_timing_submit_rule(definition_id, proc_version)
    WHERE del_flag = 0;

COMMENT ON INDEX uk_timing_rule_def_version IS
    '定时提交配置按版本隔离：同 definition_id 下每个 proc_version 仅一条未删除配置，2026-10-16 整改新增';

-- 7) 校验：列已就位、无重复行、旧单列唯一索引已移除
DO $$
DECLARE
    v_is_nullable TEXT;
    v_dup_count   BIGINT;
    v_old_idx     BIGINT;
    v_rows        BIGINT;
BEGIN
    SELECT is_nullable INTO v_is_nullable
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'fe_wf_timing_submit_rule'
      AND column_name = 'proc_version';

    IF v_is_nullable <> 'NO' THEN
        RAISE EXCEPTION 'proc_version 未收紧为 NOT NULL，当前 is_nullable=%', v_is_nullable;
    END IF;

    SELECT COUNT(*) INTO v_old_idx
    FROM pg_indexes
    WHERE schemaname = 'public'
      AND indexname = 'idx_timing_rule_def';

    IF v_old_idx > 0 THEN
        RAISE EXCEPTION '旧的单列唯一索引 idx_timing_rule_def 未删除，第二个版本将无法插入';
    END IF;

    SELECT COUNT(*) INTO v_dup_count
    FROM (
        SELECT definition_id, proc_version
        FROM fe_wf_timing_submit_rule
        WHERE del_flag = 0
        GROUP BY definition_id, proc_version
        HAVING COUNT(*) > 1
    ) d;

    IF v_dup_count > 0 THEN
        RAISE EXCEPTION '仍存在 % 组 (definition_id, proc_version) 重复的未删除行', v_dup_count;
    END IF;

    SELECT COUNT(*) INTO v_rows FROM fe_wf_timing_submit_rule;

    RAISE NOTICE 'proc_version 已就位（NOT NULL DEFAULT 1），未删除配置无重复，总行数 % 条', v_rows;
END$$;

SELECT '=== 定时提交配置按流程版本隔离改造完成 ===' AS status;
