-- ================================================================
-- fe_wf_ledger_config 台账配置按流程版本隔离（(flow_id, proc_version) 唯一）
-- ================================================================
-- 作者：陈伟华
-- 日期：2026-10-16
--
-- 【根因】台账配置表只按 flow_id 存一行，同一流程的多个版本共用这一行：
--   1) 打开 V1 编辑台账 → 保存 → 落库行 flow_id=X
--   2) 再打开 V2 → GET /model/ledger/config?flowId=X
--      走 SQL「WHERE flow_id = X AND (del_flag=0) LIMIT 1」，
--      LIMIT 1 且无 ORDER BY，命中 V1 那一行 ⇒ V2 页面显示 V1 的台账
--   3) 在 V2 点保存 → 前端把读到的 V1 的 configId 原样回传
--      → UPDATE ... WHERE config_id=<V1 的 configId> ⇒ 直接覆盖了 V1 的配置
--
--   即"读串版本"和"写串版本"是同一个根因的两面：定位键只有 flow_id。
--
-- 【本次修复】
--   台账配置定位键改为 (flow_id, proc_version)：
--   1) 新增 proc_version 列，历史行统一回填 1（即视为 V1 的配置）
--   2) 加 (flow_id, proc_version) 唯一约束，保证"一个流程的一个版本最多一行"
--   3) 加唯一索引 uk_ledger_config_flow_version，配套 selectByFlowId 的版本等值查询
--
-- 【为什么子表 fe_wf_ledger_column 不用改】
--   列配置表只有 config_id，没有 flow_id / proc_version。
--   config_id 由父表按 (flow_id, proc_version) 唯一生成，
--   所以每个版本的列配置天然挂在各自版本的 config_id 下，随父行自动隔离。
--
-- 【去重为什么必须先做】
--   历史表里同一个 flow_id 可能已有多行（被不同版本反复覆盖写入的残留），
--   直接加唯一约束会报 duplicate key 而中断迁移。
--   先按 (flow_id) 分组保留 update_time 最新的一行、其余物理删除，再加约束。
--   被删的残留行其 fe_wf_ledger_column 子行同样失去归属，一并清理。
--
-- 【幂等性】可重复执行：列、约束、索引均用 IF NOT EXISTS / 条件块判断后创建。
-- ================================================================

-- 1) 新增 proc_version 列（可空，便于回填后再收紧）
ALTER TABLE fe_wf_ledger_config
    ADD COLUMN IF NOT EXISTS proc_version integer;

-- 2) 回填历史行：迁移前不存在版本概念，一律视为 V1
UPDATE fe_wf_ledger_config
SET proc_version = 1
WHERE proc_version IS NULL;

-- 3) 先清重复：同一 flow_id 只保留 update_time 最新的一行
--    ROW_NUMBER 按 update_time 倒序、id 倒序兜底（update_time 可能为空或相同）
DELETE FROM fe_wf_ledger_config t
USING (
    SELECT id
    FROM (
        SELECT id,
               ROW_NUMBER() OVER (
                   PARTITION BY flow_id
                   ORDER BY update_time DESC NULLS LAST, id DESC
               ) AS rn
        FROM fe_wf_ledger_config
    ) ranked
    WHERE ranked.rn > 1
) dup
WHERE t.id = dup.id;

-- 4) 清理失去父配置的列配置残留行（config_id 为空的畸形行不在此列，保持原样）
DELETE FROM fe_wf_ledger_column c
WHERE c.config_id IS NOT NULL
  AND NOT EXISTS (
    SELECT 1 FROM fe_wf_ledger_config p WHERE p.config_id = c.config_id
);

-- 5) 收紧为 NOT NULL DEFAULT 1
ALTER TABLE fe_wf_ledger_config
    ALTER COLUMN proc_version SET DEFAULT 1,
    ALTER COLUMN proc_version SET NOT NULL;

-- 6) (flow_id, proc_version) 唯一约束
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conrelid = 'fe_wf_ledger_config'::regclass
          AND conname = 'uk_ledger_config_flow_version'
    ) THEN
        ALTER TABLE fe_wf_ledger_config
            ADD CONSTRAINT uk_ledger_config_flow_version
                UNIQUE (flow_id, proc_version);
        RAISE NOTICE '已创建唯一约束 uk_ledger_config_flow_version';
    END IF;
END$$;

-- 7) 配套唯一索引（约束已自带唯一索引，此处仅确保查询路径有可用索引）
CREATE UNIQUE INDEX IF NOT EXISTS uk_ledger_config_flow_version
    ON fe_wf_ledger_config (flow_id, proc_version);

-- 8) 校验：列已就位且不再有重复
DO $$
DECLARE
    v_col_type   TEXT;
    v_nullable   TEXT;
    v_dup_groups BIGINT;
    v_total      BIGINT;
BEGIN
    SELECT data_type, is_nullable
    INTO v_col_type, v_nullable
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'fe_wf_ledger_config'
      AND column_name = 'proc_version';

    IF v_col_type <> 'integer' OR v_nullable <> 'NO' THEN
        RAISE EXCEPTION 'proc_version 列未就位：type=%, nullable=%', v_col_type, v_nullable;
    END IF;

    SELECT COUNT(*) INTO v_total FROM fe_wf_ledger_config;

    SELECT COUNT(*) INTO v_dup_groups
    FROM (
        SELECT flow_id, proc_version
        FROM fe_wf_ledger_config
        GROUP BY flow_id, proc_version
        HAVING COUNT(*) > 1
    ) d;

    IF v_dup_groups > 0 THEN
        RAISE EXCEPTION '仍存在 (flow_id, proc_version) 重复组合 % 组', v_dup_groups;
    END IF;

    RAISE NOTICE '台账配置版本隔离完成：存量 % 行，全部回填为 proc_version=1，无重复组合', v_total;
END$$;

SELECT '=== fe_wf_ledger_config 按 proc_version 隔离完成 ===' AS status;
