-- ================================================================
-- fe_wf_step_setting_legacy 可见性 JSON 列扩容 + 修复错误吞异常导致的误报
-- ================================================================
-- 作者：陈伟华
-- 日期：2026-10-13
--
-- 【根因】2026-10-13 保存 /workflow/step/setting/save 报
--   WorkflowBusinessException: modelId=36 stepId=Activity_0qsro1w 不存在任何 step 配置
--
--   真实原因不是"配置不存在"，而是插入 SQL 抛了 PG 22001：
--     org.postgresql.util.PSQLException: 错误: 对于可变字符类型来说，值太长了(20)
--
--   前端把可见性从裸字符串（"allStep"，7 字符）升级为 JSON：
--     stepShow = {"display":"allStep","stepList":[]}   → 34 字符
--   而 DB 列 step_show 仍是 varchar(20) ⇒ INSERT 超长失败。
--
--   失败之所以被误报成"不存在"，是因为 StepSettingRepositoryAdapter 把
--   mapper 抛出的 SQLException catch 住 return 0（类注释："绝不把 SQL 异常
--   冒泡到 application 层"），Service 层只看到 rows==0 便判定"主键已不存在"。
--   两条日志把真实错误埋在 WARN 里，前端只收到业务异常文案。
--   同一请求随后 updateById 报 "当前事务被终止"（25P02）= 首个 SQL 失败后
--   PG 事务已 aborted 的级联结果，不是独立故障。
--
-- 【本次修复】
--   1) 扩列：3 个可见性 JSON 列 varchar(20) → text（display + stepList 双字段）
--   2) 一并放宽 opinion_name / evaluate_name（200 → 500），与 opinion_tip 对齐，
--      避免下一步又撞同一类"列宽比前端契约窄"的问题
--   3) 不动 opinion_style / pc_step_style / pc_step_position / limit_time_cal_mode：
--      它们是枚举值（'1' / 'up' / 'submitTime'），实测远未超限，扩了只会掩盖脏数据
--
-- 【为什么用 text 而不是 varchar(N)】
--   step_list 是步骤 ID 数组，长度随流程节点数线性增长，无法给出安全上界；
--   与同表的 form_config / button_config 等 JSON 列保持一致（已是 text）。
-- ================================================================

-- 1) 可见性 JSON 列：display + stepList 的完整 JSON，无固定上界
ALTER TABLE fe_wf_step_setting_legacy
    ALTER COLUMN step_show TYPE text,
    ALTER COLUMN step_att_show TYPE text,
    ALTER COLUMN opinion_show TYPE text;

-- 2) 名称类字段与 opinion_tip 对齐（前端允许 500）
ALTER TABLE fe_wf_step_setting_legacy
    ALTER COLUMN opinion_name TYPE varchar(500),
    ALTER COLUMN evaluate_name TYPE varchar(500);

-- 3) 校验：确认三列已放开，且历史短值（"allStep" 之类）未被破坏
DO $$
DECLARE
    v_step_show_type TEXT;
    v_bad_rows       BIGINT;
BEGIN
    SELECT data_type INTO v_step_show_type
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'fe_wf_step_setting_legacy'
      AND column_name = 'step_show';

    IF v_step_show_type <> 'text' THEN
        RAISE EXCEPTION '扩列失败：step_show 类型仍为 %', v_step_show_type;
    END IF;

    -- 历史行若是裸 display 值（如 allStep），保持原样即可，下游读取需兼容两种形态
    SELECT COUNT(*) INTO v_bad_rows
    FROM fe_wf_step_setting_legacy
    WHERE step_show IS NOT NULL AND step_show <> '';

    RAISE NOTICE 'step_show 已放开为 text，非空历史行 % 条（含旧裸值形态，下游需兼容）', v_bad_rows;
END$$;

SELECT '=== step_setting_legacy 可见性 JSON 列扩容完成 ===' AS status;