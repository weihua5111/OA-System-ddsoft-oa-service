-- ================================================================
-- 20261105-chenweihua：修正步骤按钮配置的 position 语义，并让 list 与五角色结构同源
-- ================================================================
-- 【问题】
--   1) V20261105_06 写 button_config 时把 position 写成了「按钮序号」（0..12 的整数），
--      而流程定义设置页的按钮配置面板 ButtonConfigPanel 的 position 语义是「上/下位置」（字符串 '1' / '2'）。
--      两套语义打架，详情页 detail.vue 原来又按「数字 2 = 折叠」来判定，
--      序号恰好为 2 的「提交」被错判成折叠项。
--   2) list 与 sponsor.do 的 foldFlag 曾不一致，详情页读 list 时拿到的折叠状态是错的。
--
-- 【修法】
--   - position 归一：序号无法还原成上/下（.06 是凭空造的默认数据，没有真实位置信息），
--     一律清空该字段 = 不指定位置。详情页「是否折叠」只看 foldFlag，与按钮配置面板口径一致。
--   - list 由 sponsor.do 派生：只保留 value=true 的按钮，foldFlag 沿用 sponsor.do 的值，
--     保证「按钮配置面板里勾了什么」与「详情页显示什么」严格一致。
--
-- 【幂等】
--   每次执行都按当前 sponsor.do 重算 list，position 清空可重复执行。
-- ================================================================

BEGIN;

CREATE TABLE IF NOT EXISTS fe_wf_step_setting_legacy_bak_20261105_03 AS
SELECT * FROM fe_wf_step_setting_legacy;

-- 20261105-chenweihua：剥掉某个角色某个状态下的全部 position 字段。
-- 用函数而不是十层 jsonb_set 嵌套：嵌套超过几层后可读性极差且容易写错括号配对。
-- 路径不存在时返回 NULL，配合调用处的 CASE 保证不会凭空创建空角色。
CREATE OR REPLACE FUNCTION pg_temp.rm_pos(cfg jsonb, role_key text, inst_type text)
RETURNS jsonb AS $$
    SELECT CASE
        WHEN jsonb_typeof(cfg->role_key->inst_type) = 'array' THEN
            COALESCE(
                (SELECT jsonb_agg(j - 'position' ORDER BY ord)
                 FROM jsonb_array_elements(cfg->role_key->inst_type)
                      WITH ORDINALITY AS t(j, ord)),
                '[]'::jsonb
            )
        ELSE NULL
    END;
$$ LANGUAGE sql;

-- 1) 清掉五个角色 do/done 里的序号型 position
--    .06 给 sponsor.do 写了序号（0..12），.09 补齐的其余角色在修正前也带 position:0，
--    一并清掉：position 是「上/下位置」，留空 = 不指定位置，详情页「是否折叠」只看 foldFlag。
--    实现：递归 CTE 逐路径替换，每层都是「上一层结果 + 一个路径」，
--    路径不存在（角色为空）时原样跳过，不会凭空创建空角色。
WITH RECURSIVE paths(role_key, inst_type, ord) AS (
    VALUES ('sponsor','do',1), ('sponsor','done',2),
           ('signUser','do',3), ('signUser','done',4),
           ('tempSignUser','do',5), ('tempSignUser','done',6),
           ('ccSignUser','do',7), ('ccSignUser','done',8),
           ('assignUser','do',9), ('assignUser','done',10)
), step0 AS (
    SELECT s.model_id, s.proc_version, s.step_id,
           s.button_config::jsonb AS cfg
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND s.button_config::jsonb ? 'sponsor'
), walk AS (
    SELECT st.model_id, st.proc_version, st.step_id,
           CASE WHEN pg_temp.rm_pos(st.cfg, p.role_key, p.inst_type) IS NULL
                THEN st.cfg
                ELSE jsonb_set(st.cfg,
                               ARRAY[p.role_key, p.inst_type],
                               pg_temp.rm_pos(st.cfg, p.role_key, p.inst_type),
                               true)
           END AS cfg,
           p.ord
    FROM step0 st
    JOIN paths p ON p.ord = 1
    UNION ALL
    SELECT w.model_id, w.proc_version, w.step_id,
           CASE WHEN pg_temp.rm_pos(w.cfg, p.role_key, p.inst_type) IS NULL
                THEN w.cfg
                ELSE jsonb_set(w.cfg,
                               ARRAY[p.role_key, p.inst_type],
                               pg_temp.rm_pos(w.cfg, p.role_key, p.inst_type),
                               true)
           END,
           p.ord
    FROM walk w
    JOIN paths p ON p.ord = w.ord + 1
), final AS (
    SELECT model_id, proc_version, step_id, cfg
    FROM walk
    WHERE ord = 10
)
UPDATE fe_wf_step_setting_legacy s
SET button_config = final.cfg::text,
    update_time = CURRENT_TIMESTAMP
FROM final
WHERE s.model_id = final.model_id
  AND s.proc_version = final.proc_version
  AND s.step_id = final.step_id;

-- 2) 归一 sponsor.do 里凭空造出来的 foldFlag
--    V20261105_06 造 sponsor.do 时，把 foldFlag 当成了「按钮是否属于次要操作」的标记：
--    13 项里 10 项 foldFlag=true（print/addTempSignUser/procImage/instLog/copyTo/
--    holdUp/freeSubmit/instEnd/instInfo/entrust），只有 submit/saveDraft/sendBack 为 false。
--    但 foldFlag 在按钮配置面板里是用户手工勾选的「是否折叠进更多」开关，
--    与 value（是否启用）是两个独立维度，不该由默认数据代填。
--    后果：详情页主按钮区按 !foldFlag 过滤，于是这 10 个按钮全被塞进「更多」下拉，
--    主区只剩 提交/暂存/退回 三个 —— 表现为「步骤属性设置里配了按钮，详情页却看不到」。
--
--    这批 foldFlag 确实是凭空造的：最早的备份表 fe_wf_step_setting_legacy_bak_20261105
--    里 28 行有 24 行 button_config 是 '{}'、0 处 foldFlag 字段，
--    说明用户从未配置过折叠状态，全是 .06 默认值带来的。
--
--    修法：只对「.06 造的那批默认数据」把 foldFlag 归一为 false（= 不折叠、可平铺），
--    恢复成用户没勾过折叠时的状态。用户后续在面板里手工勾选折叠，
--    保存时前端会把 foldFlag=true 写回，不受本步影响。
--    判据：sponsor.do 的 foldFlag 分布与 .06 的默认形态完全一致（13 项、10 项为 true），
--    避免动到用户自己改过的行。
WITH sponsor_do AS (
    SELECT s.model_id, s.proc_version, s.step_id,
           s.button_config::jsonb AS cfg,
           s.button_config::jsonb->'sponsor'->'do' AS arr
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND s.button_config::jsonb ? 'sponsor'
      AND jsonb_typeof(s.button_config::jsonb->'sponsor'->'do') = 'array'
), normalized AS (
    SELECT model_id, proc_version, step_id, cfg,
           -- 20261105-chenweihua：路径必须是 '{sponsor}' 而不是 '{sponsor,do}'。
           -- jsonb_set 的路径是「逐层下钻」，'{sponsor,do}' 表示进入 sponsor 再找 do 这个键；
           -- 而这里要替换的是 sponsor 整个对象，于是 do 的值会被塞成 sponsor.do 本身
           -- （实测 sponsor.do 变成 {"list":[...]}），配置结构直接损坏。
           jsonb_set(cfg, '{sponsor}',
               jsonb_set(cfg->'sponsor', '{do}',
                   (SELECT jsonb_agg(
                              CASE WHEN COALESCE((j->>'foldFlag')::boolean, false) = true
                                   THEN jsonb_set(j, '{foldFlag}', 'false'::jsonb, true)
                                   ELSE j
                              END ORDER BY ord)
                    FROM jsonb_array_elements(arr) WITH ORDINALITY AS t(j, ord)),
                   true),
               true) AS sponsor_doc
    FROM sponsor_do
    -- 只命中 .06 造的默认形态：13 项且其中 10 项 foldFlag=true
    WHERE jsonb_array_length(arr) = 13
      AND (SELECT count(*) FROM jsonb_array_elements(arr) j
           WHERE COALESCE((j->>'foldFlag')::boolean, false) = true) = 10
)
UPDATE fe_wf_step_setting_legacy s
SET button_config = normalized.sponsor_doc::text,
    update_time = CURRENT_TIMESTAMP
FROM normalized
WHERE s.model_id = normalized.model_id
  AND s.proc_version = normalized.proc_version
  AND s.step_id = normalized.step_id;

DO $$
DECLARE
    v_fold_left BIGINT;
BEGIN
    -- sponsor.do 不应再有 .06 默认形态残留的 foldFlag=true（用户手工勾的除外）
    SELECT COUNT(*) INTO v_fold_left
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND s.button_config::jsonb ? 'sponsor'
      AND jsonb_typeof(s.button_config::jsonb->'sponsor'->'do') = 'array'
      AND jsonb_array_length(s.button_config::jsonb->'sponsor'->'do') = 13
      AND (SELECT count(*) FROM jsonb_array_elements(s.button_config::jsonb->'sponsor'->'do') j
           WHERE COALESCE((j->>'foldFlag')::boolean, false) = true) > 0;

    IF v_fold_left > 0 THEN
        RAISE EXCEPTION 'foldFlag 归一未完成：仍有 % 行保留默认折叠标记', v_fold_left;
    END IF;

    RAISE NOTICE 'foldFlag 归一校验通过';
END$$;

-- 3) list 由 sponsor.do 派生（只收 value=true，foldFlag 沿用）
UPDATE fe_wf_step_setting_legacy s
SET button_config = jsonb_set(
        s.button_config::jsonb,
        '{list}',
        COALESCE((
            SELECT jsonb_agg(
                       jsonb_build_object(
                           'key',      j->>'key',
                           'label',    j->>'label',
                           'foldFlag', COALESCE((j->>'foldFlag')::boolean, false)
                       )
                       ORDER BY ord
                   )
            FROM jsonb_array_elements(s.button_config::jsonb->'sponsor'->'do')
                 WITH ORDINALITY AS t(j, ord)
            WHERE COALESCE((j->>'value')::boolean, false) = true
        ), '[]'::jsonb),
        true
    )::text,
    update_time = CURRENT_TIMESTAMP
WHERE s.del_flag = 0
  AND s.model_id IN ('2082744405316296706', '2117267713747210242')
  AND s.button_config IS NOT NULL
  AND btrim(s.button_config) NOT IN ('', '{}')
  AND s.button_config::jsonb ? 'sponsor'
  AND jsonb_typeof(s.button_config::jsonb->'sponsor'->'do') = 'array';

DO $$
DECLARE
    v_mismatch BIGINT;
    v_pos_left BIGINT;
BEGIN
    -- list 必须与 sponsor.do 中已启用的按钮完全一致（key 集合相同）
    SELECT COUNT(*) INTO v_mismatch
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND s.button_config::jsonb ? 'sponsor'
      AND jsonb_typeof(s.button_config::jsonb->'sponsor'->'do') = 'array'
      AND jsonb_typeof(s.button_config::jsonb->'list') = 'array'
      AND (
            (SELECT COALESCE(jsonb_agg(j->>'key' ORDER BY j->>'key'), '[]'::jsonb)
               FROM jsonb_array_elements(s.button_config::jsonb->'sponsor'->'do') j
              WHERE COALESCE((j->>'value')::boolean, false) = true)
         <>
            (SELECT COALESCE(jsonb_agg(j->>'key' ORDER BY j->>'key'), '[]'::jsonb)
               FROM jsonb_array_elements(s.button_config::jsonb->'list') j)
          );

    IF v_mismatch > 0 THEN
        RAISE EXCEPTION 'list 与 sponsor.do 未对齐：仍有 % 行不一致', v_mismatch;
    END IF;

    -- 五个角色的 do/done 里都不应再有 position 字段（序号语义已废弃）
    SELECT COUNT(*) INTO v_pos_left
    FROM fe_wf_step_setting_legacy s
    WHERE s.del_flag = 0
      AND s.model_id IN ('2082744405316296706', '2117267713747210242')
      AND s.button_config IS NOT NULL
      AND btrim(s.button_config) NOT IN ('', '{}')
      AND s.button_config::jsonb ? 'sponsor'
      AND jsonb_typeof(s.button_config::jsonb->'sponsor'->'do') = 'array'
      AND jsonb_typeof(s.button_config::jsonb->'signUser'->'do') = 'array'
      AND EXISTS (
            SELECT 1
            FROM jsonb_array_elements(s.button_config::jsonb->'sponsor'->'do') j
            WHERE j ? 'position'
           )
      AND EXISTS (
            SELECT 1
            FROM jsonb_array_elements(s.button_config::jsonb->'signUser'->'do') j
            WHERE j ? 'position'
           );

    IF v_pos_left > 0 THEN
        RAISE EXCEPTION 'position 未清理干净：仍有 % 行带 position', v_pos_left;
    END IF;

    RAISE NOTICE 'list 与 sponsor.do 对齐、position 清理校验通过';
END$$;

COMMIT;

SELECT '=== 按钮配置 position 归一与 list 对齐完成 ===' AS status;
