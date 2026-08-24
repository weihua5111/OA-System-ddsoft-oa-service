-- ================================================================
-- 彻底废弃 v3 step setting 体系（PR #5 B 方案）
-- ================================================================
-- 作者：陈伟华
-- 日期：2026-08-05
-- 说明：PR #5 复盘发现 v3 表 + v3_etag 表全链路已无业务代码使用
--      （PR #1~#4 期间已全面改走 legacy 表），物理 DROP 不会影响任何业务路径。
--      PR #5 决定一次性彻底改造 + DROP，避免"假废弃 + 真依赖"的过渡态。
--
-- DROP 范围：
--   1) fe_wf_step_setting_v3 —— 步骤配置 v3 主表（0 行）
--   2) fe_wf_step_setting_v3_etag —— v3 乐观锁表（0 行）
--   3) fe_wf_step_setting_v3_revision —— v3 历史 revision 表（实际不存在，但 DO 块兜底）
--
-- 已同步删除的 Java 文件（无需 DROP SQL）：
--   - StepSettingV3Mapper.java / StepSettingPO3.java
--   - StepSettingEtagMapper.java / StepSettingEtagPO.java
--   - StepDocRepository.java / StepSettingEtagRepository.java
--   - StepSettingPoAdapter(StepSettingPO3) 构造方法
--
-- 受影响的代码路径（已全部改走 legacy）：
--   - ProcessPublisher.publish() / forkToDraft()
--   - FlowModelApplicationService.copyStepSettingsToNewVersion()
--   - ProcessVersionApplicationService.extractStepSettings()
--   - ProcessSubmitApplicationService / WorkflowStartStepApplicationService /
--     SubmitPostProcessService 的 stepSetting 读取（4 处 v3 兜底全删）
--
-- ================================================================

-- 1. DROP v3 主表（IF EXISTS 兜底：v3 表可能已被手工 rename）
DROP TABLE IF EXISTS fe_wf_step_setting_v3 CASCADE;

-- 2. DROP v3 乐观锁表
DROP TABLE IF EXISTS fe_wf_step_setting_v3_etag CASCADE;

-- 3. DROP v3 历史 revision 表（兜底：实际生产不存在）
DROP TABLE IF EXISTS fe_wf_step_setting_v3_revision CASCADE;

-- 4. DROP PR #5 rename 引入的 deprecation 状态表（如果走了 rename 方案，这里清掉）
DROP TABLE IF EXISTS step_setting_v3_deprecation_status CASCADE;

-- 5. 校验：v3 系列表已全部不存在
DO $$
DECLARE
    v_remaining INTEGER;
BEGIN
    SELECT COUNT(*) INTO v_remaining
    FROM information_schema.tables
    WHERE table_schema = 'public'
      AND table_name IN (
          'fe_wf_step_setting_v3',
          'fe_wf_step_setting_v3_etag',
          'fe_wf_step_setting_v3_revision',
          'fe_wf_step_setting_v3_deprecated',
          'step_setting_v3_deprecation_status'
      );
    IF v_remaining > 0 THEN
        RAISE EXCEPTION 'PR #5 DROP 失败：仍有 % 个 v3 相关表残留', v_remaining;
    ELSE
        RAISE NOTICE 'PR #5 DROP 完成：所有 v3 表已清理';
    END IF;
END$$;

-- 6. 校验：legacy 表正常存在 + 有数据
DO $$
DECLARE
    v_legacy_rows BIGINT;
BEGIN
    SELECT COUNT(*) INTO v_legacy_rows FROM fe_wf_step_setting_legacy;
    RAISE NOTICE 'PR #5 校验：fe_wf_step_setting_legacy 仍有 % 行（生产数据完整）', v_legacy_rows;
    IF v_legacy_rows = 0 THEN
        RAISE WARNING 'PR #5 警告：fe_wf_step_setting_legacy 0 行，请确认是否需要从 v3 回迁';
    END IF;
END$$;

SELECT '=== PR #5 DROP v3 step setting tables ===' AS status;