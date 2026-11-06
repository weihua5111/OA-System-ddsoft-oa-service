-- ================================================================
-- 20261105-chenweihua：修复 V20261105_06 迁移留下的「按钮配置只有主办人有」缺陷
-- ================================================================
-- 【问题】
--   V20261105_06 只给 sponsor.do 填了 13 个按钮，其余四个角色
--   （signUser / tempSignUser / ccSignUser / assignUser）的 do/done 全是空数组。
--
--   前端 ButtonConfigPanel.initDefaultButtons 的守卫是：
--       if (sponsor.do.length === 0 || signUser.do.length === 0) { ...补齐所有角色... }
--   signUser.do 为空 ⇒ 整个补齐分支被跳过 ⇒ 经办人/临时经办人/被抄送人/指定人员
--   四个角色的按钮位永远渲染不出来，表现为「切换步骤 Tab 时按钮配置大部分空白」。
--
-- 【修法】
--   按 ButtonConfigPanel 的同一套口径补齐五个角色的 do/done：
--     - 候选按钮取 instFunDefineList 的 17 项
--     - 各角色的移除规则与前端一致（sponsor_do_removeFun 等）
--     - 默认启用状态与前端一致（sponsor_do_default 等）
--   已有的 sponsor 配置保持不变（用户改过的 value/foldFlag/position 不被覆盖）。
--
-- 【为什么在 SQL 里做】
--   前端补齐只作用于浏览器内的临时对象，用户一旦不点保存就丢失；
--   详情页 buildFunList 读的是 DB 里的 button_config，角色缺失同样会让
--   经办人角色的按钮取不到。这里把数据本身补齐，前端与后端读的是同一份。
--
-- 【幂等】
--   只补「角色缺失或为空数组」的行，已配置的角色不动；可重复执行。
-- ================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS fe_wf_step_setting_legacy_bak_20261105_02 AS
SELECT * FROM fe_wf_step_setting_legacy;

-- 候选按钮：与前端 ButtonConfigPanel.instFunDefineList 保持一致
WITH btn(key, label, fold_flag) AS (VALUES
    ('submit',          '提交',       false),
    ('saveDraft',       '暂存',       false),
    ('addTempSignUser', '临时增加经办人', false),
    ('copyTo',          '抄送',       false),
    ('sendBack',        '退回',       false),
    ('entrust',         '委托',       false),
    ('withdraw',        '撤回',       false),
    ('urge',            '催办',       false),
    ('instLog',         '日志',       false),
    ('procImage',       '业务图',     false),
    ('freeSubmit',      '自由跳转',   false),
    ('instEnd',         '结束',       false),
    ('deleteFlow',      '删除流程',   false),
    ('holdUp',          '挂起',       false),
    ('instInfo',        '业务处理详情', false),
    ('print',           '打印',       false),
    ('subscribeTo',     '订阅动态',   false)
),
-- 各角色待办/已办的移除规则（与前端同口径）
role_def(role_key, inst_type, remove_keys, default_keys) AS (VALUES
    ('sponsor',      'do',   ',urge,withdraw,',                              ',submit,saveDraft,procImage,instInfo,'),
    ('sponsor',      'done', ',submit,addTempSignUser,saveDraft,entrust,holdUp,instEnd,', ',instLog,procImage,instInfo,'),
    ('signUser',     'do',   ',urge,withdraw,',                              ',submit,saveDraft,procImage,instInfo,'),
    ('signUser',     'done', ',submit,addTempSignUser,saveDraft,entrust,holdUp,instEnd,', ',instLog,procImage,instInfo,'),
    ('tempSignUser', 'do',   ',sendBack,freeSubmit,instEnd,holdUp,urge,deleteFlow,withdraw,', ',submit,procImage,instInfo,'),
    ('tempSignUser', 'done', ',submit,sendBack,addTempSignUser,saveDraft,entrust,freeSubmit,instEnd,urge,deleteFlow,withdraw,', ',procImage,instInfo,'),
    ('ccSignUser',   'do',   ',submit,sendBack,addTempSignUser,saveDraft,entrust,freeSubmit,instEnd,deleteFlow,withdraw,urge,', ',instLog,procImage,instInfo,'),
    ('ccSignUser',   'done', ',submit,sendBack,addTempSignUser,saveDraft,entrust,freeSubmit,instEnd,deleteFlow,withdraw,urge,', ',instLog,procImage,instInfo,'),
    ('assignUser',   'do',   ',submit,sendBack,addTempSignUser,saveDraft,entrust,freeSubmit,instEnd,deleteFlow,withdraw,urge,', ',instLog,procImage,instInfo,'),
    ('assignUser',   'done', ',submit,sendBack,addTempSignUser,saveDraft,entrust,freeSubmit,instEnd,deleteFlow,withdraw,urge,', ',instLog,procImage,instInfo,')
),
-- 为每个角色生成完整的 do/done 列表
built AS (
    SELECT
        rd.role_key,
        rd.inst_type,
        COALESCE(
            jsonb_agg(
                jsonb_build_object(
                    'key', b.key,
                    'label', b.label,
                    'value', (',' || rd.default_keys) LIKE ('%,' || b.key || ',%'),
                    'foldFlag', b.fold_flag,
                    -- 20261105-chenweihua：不写 position。position 的语义是「上/下位置」
                    -- （按钮配置面板存字符串 '1'/'2'），这里填数字 0 是把序号当位置用，
                    -- 会被详情页按「数字 2 = 折叠」的旧判定误判。留空 = 不指定位置。
                    'disabled', false
                )
                ORDER BY b.key
            ) FILTER (WHERE rd.remove_keys NOT LIKE ('%,' || b.key || ',%')),
            '[]'::jsonb
        ) AS arr
    FROM role_def rd
    CROSS JOIN btn b
    GROUP BY rd.role_key, rd.inst_type
),
-- 组装成 role 维度：{ do: [...], done: [...] }
roles AS (
    SELECT role_key,
           jsonb_build_object(
               'do',   COALESCE((SELECT b2.arr FROM built b2 WHERE b2.role_key = b.role_key AND b2.inst_type = 'do'),   '[]'::jsonb),
               'done', COALESCE((SELECT b3.arr FROM built b3 WHERE b3.role_key = b.role_key AND b3.inst_type = 'done'), '[]'::jsonb)
           ) AS doc
    FROM (SELECT DISTINCT role_key FROM built) b
),
-- 需要补齐的行：button_config 存在、且目标角色缺失或 do/done 为空
targets AS (
    SELECT s.model_id, s.proc_version, s.step_id, s.button_config::jsonb AS cfg
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND (
            jsonb_array_length(COALESCE(s.button_config::jsonb->'signUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'signUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'tempSignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'tempSignUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'ccSignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'ccSignUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'assignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'assignUser'->'done', '[]'::jsonb)) = 0
          -- 20261105-chenweihua：sponsor.done 为空也要进补齐范围（.06 只造了 do）
         OR jsonb_array_length(COALESCE(s.button_config::jsonb->'sponsor'->'done', '[]'::jsonb)) = 0
          )
)
UPDATE fe_wf_step_setting_legacy s
SET button_config = (
        SELECT jsonb_set(
                 jsonb_set(
                   jsonb_set(
                     jsonb_set(
                       jsonb_set(
                         t.cfg,
                         '{signUser}',     CASE WHEN jsonb_array_length(COALESCE(t.cfg->'signUser'->'do', '[]'::jsonb)) = 0
                                                 AND jsonb_array_length(COALESCE(t.cfg->'signUser'->'done', '[]'::jsonb)) = 0
                                               THEN r_sign.doc ELSE t.cfg->'signUser' END, true),
                       '{tempSignUser}', CASE WHEN jsonb_array_length(COALESCE(t.cfg->'tempSignUser'->'do', '[]'::jsonb)) = 0
                                                 AND jsonb_array_length(COALESCE(t.cfg->'tempSignUser'->'done', '[]'::jsonb)) = 0
                                               THEN r_temp.doc ELSE t.cfg->'tempSignUser' END, true),
                     '{ccSignUser}',   CASE WHEN jsonb_array_length(COALESCE(t.cfg->'ccSignUser'->'do', '[]'::jsonb)) = 0
                                                 AND jsonb_array_length(COALESCE(t.cfg->'ccSignUser'->'done', '[]'::jsonb)) = 0
                                               THEN r_cc.doc ELSE t.cfg->'ccSignUser' END, true),
                   '{assignUser}',   CASE WHEN jsonb_array_length(COALESCE(t.cfg->'assignUser'->'do', '[]'::jsonb)) = 0
                                                 AND jsonb_array_length(COALESCE(t.cfg->'assignUser'->'done', '[]'::jsonb)) = 0
                                               THEN r_assign.doc ELSE t.cfg->'assignUser' END, true),
                 '{sponsor}',
                 -- 20261105-chenweihua：sponsor 的 do/done 要分别判断。
                 -- 原实现只看 do 是否为空就整体保留 sponsor，
                 -- 而 V20261105_06 造的是「do 有 13 项 + done 为空数组」，
                 -- 于是 do 非空 ⇒ 整体保留 ⇒ done 永远补不上，
                 -- 表现为步骤设置页「主办人 → 已办时」整块空白。
                 jsonb_build_object(
                   'do', CASE WHEN jsonb_array_length(COALESCE(t.cfg->'sponsor'->'do', '[]'::jsonb)) = 0
                             THEN COALESCE((SELECT b2.arr FROM built b2 WHERE b2.role_key = 'sponsor' AND b2.inst_type = 'do'), '[]'::jsonb)
                             ELSE t.cfg->'sponsor'->'do' END,
                   'done', CASE WHEN jsonb_array_length(COALESCE(t.cfg->'sponsor'->'done', '[]'::jsonb)) = 0
                             THEN COALESCE((SELECT b3.arr FROM built b3 WHERE b3.role_key = 'sponsor' AND b3.inst_type = 'done'), '[]'::jsonb)
                             ELSE t.cfg->'sponsor'->'done' END
                 ),
                 true)
        FROM roles r_sign, roles r_temp, roles r_cc, roles r_assign, roles r_sponsor
        WHERE r_sign.role_key = 'signUser'
          AND r_temp.role_key = 'tempSignUser'
          AND r_cc.role_key = 'ccSignUser'
          AND r_assign.role_key = 'assignUser'
          AND r_sponsor.role_key = 'sponsor'
    )::text,
    update_time = CURRENT_TIMESTAMP
FROM targets t
WHERE s.model_id = t.model_id
  AND s.proc_version = t.proc_version
  AND s.step_id = t.step_id;

DO $$
DECLARE
    v_missing BIGINT;
BEGIN
    SELECT COUNT(*) INTO v_missing
    FROM fe_wf_step_setting_legacy
    WHERE model_id IN ('2082744405316296706', '2117267713747210242')
      AND del_flag = 0
      AND button_config IS NOT NULL
      AND btrim(button_config) NOT IN ('', '{}')
      AND (
            jsonb_array_length(COALESCE(button_config::jsonb->'signUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'signUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'tempSignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'tempSignUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'ccSignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'ccSignUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'assignUser'->'do',   '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'assignUser'->'done', '[]'::jsonb)) = 0
         OR jsonb_array_length(COALESCE(button_config::jsonb->'sponsor'->'done', '[]'::jsonb)) = 0
          );

    IF v_missing > 0 THEN
        RAISE EXCEPTION '按钮角色补齐未完成：仍有 % 行角色为空', v_missing;
    END IF;

    RAISE NOTICE '按钮角色补齐校验通过';
END$$;

COMMIT;

SELECT '=== 五角色按钮补齐完成 ===' AS status;
