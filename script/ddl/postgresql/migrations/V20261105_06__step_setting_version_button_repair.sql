-- ================================================================
-- 20261105-chenweihua：修复步骤配置版本错位后被空对象覆盖的按钮配置
-- ================================================================
-- 【根因】
--   1) 编辑器切版本只改 procVersion、modelId 仍是最新版本行的 ID，(V9 的 ID, V8 的版本号)
--      在 (model_id, proc_version, step_id) 唯一键下没有任何行 → 步骤配置页 Tab 懒加载 404；
--      batch-get 返回空后前端降级到默认值，一次全量保存又把 button_config 写成 '{}'。
--   2) 详情页 ProcessInstanceConfigService.buildFunList 只认 button_config.list，
--      而编辑器保存的是五角色结构；配置被写成 '{}' 后两者都取不到 → "生效步骤无按钮配置"。
--   3) fe_wf_proc_info.modelid = '-1' 是 20261103 insertNewVersionIfAbsent 用
--      RETURNING id 当方法返回值时写入的脏数据，会让版本定位继续出错。
--
-- 【本次修复】
--   1) 备份两张表；
--   2) 把空壳行、以及"只有角色骨架、从未写过 list"的历史行统一恢复成
--      「五角色骨架 + list」双结构：list 供详情页读，角色骨架供编辑器按钮 Tab 渲染，
--      两端都取同一份按钮，避免后续保存再把其中一端抹掉；
--   3) 按 (model_key, proc_version) 回填 fe_wf_proc_info.modelid；
--   4) 校验修复结果。
--
-- 【为什么按钮取 buildDefaultFunList 的 13 项】
--   它们与详情页操作按钮区同源，是本系统既有的默认按钮口径，不引入新的业务配置；
--   sponsor.do 里全部 value=true，编辑器保存角色结构后详情页仍能解析出同一批按钮。
-- ================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS fe_wf_step_setting_legacy_bak_20261105 AS
SELECT * FROM fe_wf_step_setting_legacy;

CREATE TABLE IF NOT EXISTS fe_wf_proc_info_bak_20261105 AS
SELECT * FROM fe_wf_proc_info;

WITH btn(key, label, fold_flag, ord) AS (VALUES
    ('print',          '打印',     true,  1),
    ('saveDraft',      '暂存',     false, 2),
    ('submit',         '提交',     false, 3),
    ('addTempSignUser','临时加签', true,  4),
    ('procImage',      '流程图',   true,  5),
    ('instLog',        '日志',     true,  6),
    ('sendBack',       '退回',     false, 7),
    ('copyTo',         '抄送',     true,  8),
    ('holdUp',         '挂起',     true,  9),
    ('freeSubmit',     '自由调转', true, 10),
    ('instEnd',        '结束流程', true, 11),
    ('instInfo',       '流程详情', true, 12),
    ('entrust',        '委托',     true, 13)
), role_items AS (
    SELECT jsonb_agg(jsonb_build_object(
               'key', key, 'label', label, 'value', true,
               'foldFlag', fold_flag, 'position', ord - 1, 'disabled', false)
           ORDER BY ord) AS arr
    FROM btn
), flat_items AS (
    SELECT jsonb_agg(jsonb_build_object(
               'key', key, 'label', label,
               'foldFlag', fold_flag, 'position', ord - 1)
           ORDER BY ord) AS arr
    FROM btn
), empty_role AS (
    SELECT jsonb_build_object('do', '[]'::jsonb, 'done', '[]'::jsonb) AS doc
), cfg AS (
    SELECT jsonb_build_object(
               'sponsor',       jsonb_build_object('do', role_items.arr, 'done', '[]'::jsonb),
               'signUser',      empty_role.doc,
               'tempSignUser',  empty_role.doc,
               'ccSignUser',    empty_role.doc,
               'assignUser',    empty_role.doc,
               'sponsorBtnList',       '[]'::jsonb,
               'signBtnList',          '[]'::jsonb,
               'tempSignBtnList',      '[]'::jsonb,
               'ccSignBtnList',        '[]'::jsonb,
               'assignBtnList',        '[]'::jsonb,
               'sponsorActionList',    '[]'::jsonb,
               'signActionList',       '[]'::jsonb,
               'tempSignActionList',   '[]'::jsonb,
               'ccSignActionList',     '[]'::jsonb,
               'assignActionList',     '[]'::jsonb,
               'list', flat_items.arr
           ) AS doc
    FROM role_items CROSS JOIN flat_items CROSS JOIN empty_role
)
UPDATE fe_wf_step_setting_legacy s
SET button_config = cfg.doc::text,
    update_time   = CURRENT_TIMESTAMP
FROM cfg
WHERE s.model_id IN ('2082744405316296706', '2117267713747210242')
  AND s.del_flag = 0
  -- 空壳行与"只有角色骨架、从未写过 list"的历史行一并补齐；已含 list 的行不重复写
  AND (s.button_config IS NULL
       OR btrim(s.button_config) IN ('', '{}')
       OR s.button_config NOT LIKE '%"list"%');

-- 按 (model_key, proc_version) 回填被 RETURNING id 缺陷写成 '-1' 的 modelid
UPDATE fe_wf_proc_info p
SET modelid = m.id::text
FROM fe_wf_model m
WHERE p.modelid = '-1'
  AND m.model_key = p.key
  AND m.proc_version = p.proc_version
  AND m.is_draft = FALSE
  AND (m.del_flag = 0 OR m.del_flag IS NULL);

DO $$
DECLARE
    v_empty    BIGINT;
    v_bad_rows BIGINT;
BEGIN
    SELECT COUNT(*) INTO v_empty
    FROM fe_wf_step_setting_legacy
    WHERE model_id IN ('2082744405316296706', '2117267713747210242')
      AND del_flag = 0
      AND (button_config IS NULL OR btrim(button_config) IN ('', '{}'));

    IF v_empty > 0 THEN
        RAISE EXCEPTION '按钮配置修复未完成：仍有 % 行空壳', v_empty;
    END IF;

    SELECT COUNT(*) INTO v_bad_rows
    FROM fe_wf_proc_info
    WHERE modelid = '-1';

    IF v_bad_rows > 0 THEN
        RAISE EXCEPTION 'modelid 回填未完成：仍有 % 行 -1', v_bad_rows;
    END IF;

    RAISE NOTICE '按钮配置与 modelid 回填校验通过';
END$$;

COMMIT;

SELECT '=== 步骤配置按钮/版本归属修复完成 ===' AS status;
