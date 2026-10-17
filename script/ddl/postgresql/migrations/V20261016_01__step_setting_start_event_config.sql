-- ================================================================
-- fe_wf_step_setting_legacy 新增开始事件子配置列 start_event_config
-- ================================================================
-- 日期：2026-10-16
--
-- 【根因】开始事件面板的三个子配置（触发条件 conditionSubmit、
--   事件配置 eventSubmit、接口提交 apiSubmit）此前只存在于前端内存：
--   保存请求体没有对应字段，DB 没有对应列，查询链路也没有回填入口。
--   用户配好这三项后保存，刷新页面全部回到初始值 —— "配了没生效"，
--   而后端日志里看不到任何异常，因为整条链路上根本没有这三个值的落点。
--
-- 【本次修复】
--   新增单列 start_event_config，把 {conditionSubmit, eventSubmit, apiSubmit}
--   三项作为一个 JSON 对象整体存放，按 (model_id, proc_version, step_id)
--   三元组随行保存 —— 与同表 button_config / user_config / form_config
--   等既有 JSON 列完全一致的存取方式，不额外拆三列：
--   三项同属"开始事件"这一个面板、独立演进、整体读写，拆列只会让
--   INSERT 列表与 VALUES 元组再长 6 个位置，加剧错位风险。
--
-- 【为什么用 text 而不是 varchar(N)】
--   三项子配置各自都是对象形态（条件含操作符与取值、事件含类型与目标、
--   接口含地址与方法），序列化后长度随配置项数量线性增长，给不出安全上界；
--   与同表 *_config 列（已是 text）保持一致。
--
-- 【兼容性】
--   历史行为 NULL 读出，兼容"从未配置开始事件"的既有流程；
--   与 step_show 等 JSON 列一致，读侧解析失败降级为 null（见
--   StepSettingQueryApplicationService#parseJson），不让单字段拖垮整批响应。
--
-- 【幂等】IF NOT EXISTS 保证重复执行安全，末尾校验块确认列已就位。
-- ================================================================

ALTER TABLE fe_wf_step_setting_legacy
    ADD COLUMN IF NOT EXISTS start_event_config text;

COMMENT ON COLUMN fe_wf_step_setting_legacy.start_event_config IS
    'start event sub-config JSON: {conditionSubmit, eventSubmit, apiSubmit}, added 2026-10-16';

-- 校验：确认列已就位且类型为 text；nullable 且无历史数据回填（开始事件此前无处存放，无历史值可回填）
DO $$
DECLARE
    v_type TEXT;
BEGIN
    SELECT data_type INTO v_type
    FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'fe_wf_step_setting_legacy'
      AND column_name = 'start_event_config';

    IF v_type IS DISTINCT FROM 'text' THEN
        RAISE EXCEPTION 'add column failed: start_event_config type is % (expected text)', v_type;
    END IF;

    RAISE NOTICE 'start_event_config ready (text, nullable)';
END$$;

SELECT '=== step_setting_legacy start_event_config added ===' AS status;
