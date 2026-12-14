-- ================================================================
-- 下线【退回(sendBack)】【自由跳转(freeSubmit)】两个流程按钮的存量配置
-- ================================================================
-- 【背景】
--   20261213：这两个顶栏按钮已彻底下线 —— 同样的能力在「提交」弹出的步骤选择器里
--   已经提供（动作类型：退回 / 自由提交），配置侧不再暴露入口，详情页也不再渲染。
--   前端已做过滤，本脚本只是把库里残留的配置一并清掉，避免以后被别的读取方再翻出来。
--
-- 【清理范围】（只动这三处，备份表 *_bak_* 一律不碰）
--   1) fe_wf_step_setting_legacy.button_config      —— 步骤按钮配置（五角色 do/done + 扁平 list）
--   2) fe_wf_inst_info.snapshot_button_config       —— 实例按钮快照
--   3) fe_wf_inst_info.snapshot_step_settings[].doc.buttonConfig —— 实例步骤快照里的按钮配置（JSON 字符串）
--
-- 【口径】
--   - 只删除 key 为 sendBack / freeSubmit 的数组元素，其余元素、顺序、字段一律原样保留；
--   - 路径不存在或不是数组时原样跳过，不会凭空创建角色/列表；
--   - 不改 update_time：前端靠它做跨设备变更检测，改了会触发一次无意义的全量重载。
--
-- 【幂等】可重复执行；第二次执行时命中行数为 0，备份表也不会重复插入。
-- ================================================================

BEGIN;

-- ---------- 0. 备份（只备命中行） ----------
CREATE TABLE IF NOT EXISTS bak_f6_step_setting_legacy_20261213 (
    id             bigint,
    button_config  text,
    backed_at      timestamptz DEFAULT now()
);

INSERT INTO bak_f6_step_setting_legacy_20261213 (id, button_config)
SELECT s.id, s.button_config
FROM fe_wf_step_setting_legacy s
WHERE s.button_config IS NOT NULL
  AND (s.button_config ILIKE '%sendBack%' OR s.button_config ILIKE '%freeSubmit%')
  AND NOT EXISTS (SELECT 1 FROM bak_f6_step_setting_legacy_20261213 b WHERE b.id = s.id);

CREATE TABLE IF NOT EXISTS bak_f6_inst_info_20261213 (
    inst_id                 varchar,
    snapshot_button_config  text,
    snapshot_step_settings  text,
    backed_at               timestamptz DEFAULT now()
);

INSERT INTO bak_f6_inst_info_20261213 (inst_id, snapshot_button_config, snapshot_step_settings)
SELECT i.inst_id, i.snapshot_button_config, i.snapshot_step_settings
FROM fe_wf_inst_info i
WHERE (i.snapshot_button_config ILIKE '%sendBack%' OR i.snapshot_button_config ILIKE '%freeSubmit%'
       OR i.snapshot_step_settings ILIKE '%sendBack%' OR i.snapshot_step_settings ILIKE '%freeSubmit%')
  AND NOT EXISTS (SELECT 1 FROM bak_f6_inst_info_20261213 b WHERE b.inst_id = i.inst_id);

-- ---------- 1. 清理函数（会话级临时函数，不污染 schema） ----------
-- 从一个按钮数组里剔除已下线的 key；非数组原样返回 NULL（调用方据此跳过）。
CREATE OR REPLACE FUNCTION pg_temp.f6_clean_btn_array(arr jsonb)
RETURNS jsonb AS $$
    SELECT CASE
        WHEN jsonb_typeof(arr) = 'array' THEN
            COALESCE(
                (SELECT jsonb_agg(j ORDER BY ord)
                 FROM jsonb_array_elements(arr) WITH ORDINALITY AS t(j, ord)
                 WHERE j->>'key' NOT IN ('sendBack', 'freeSubmit')),
                '[]'::jsonb
            )
        ELSE NULL
    END;
$$ LANGUAGE sql;

-- 清理一整份按钮配置：扁平 list + 五个角色的 do / done。
CREATE OR REPLACE FUNCTION pg_temp.f6_clean_btn_cfg(cfg jsonb)
RETURNS jsonb AS $$
DECLARE
    res  jsonb := cfg;
    arr  jsonb;
    role text;
    st   text;
BEGIN
    IF cfg IS NULL OR jsonb_typeof(cfg) <> 'object' THEN
        RETURN cfg;
    END IF;

    arr := pg_temp.f6_clean_btn_array(cfg->'list');
    IF arr IS NOT NULL THEN
        res := jsonb_set(res, '{list}', arr);
    END IF;

    FOREACH role IN ARRAY ARRAY['sponsor', 'signUser', 'tempSignUser', 'ccSignUser', 'assignUser'] LOOP
        FOREACH st IN ARRAY ARRAY['do', 'done'] LOOP
            arr := pg_temp.f6_clean_btn_array(cfg->role->st);
            IF arr IS NOT NULL THEN
                res := jsonb_set(res, ARRAY[role, st], arr);
            END IF;
        END LOOP;
    END LOOP;

    RETURN res;
END;
$$ LANGUAGE plpgsql;

-- ---------- 2. 步骤按钮配置 ----------
UPDATE fe_wf_step_setting_legacy s
SET button_config = pg_temp.f6_clean_btn_cfg(s.button_config::jsonb)::text
WHERE s.button_config IS NOT NULL
  AND btrim(s.button_config) NOT IN ('', '{}')
  AND s.button_config ~ '^\s*[{[]'
  AND (s.button_config ILIKE '%sendBack%' OR s.button_config ILIKE '%freeSubmit%');

-- ---------- 3. 实例按钮快照 ----------
UPDATE fe_wf_inst_info i
SET snapshot_button_config = pg_temp.f6_clean_btn_cfg(i.snapshot_button_config::jsonb)::text
WHERE i.snapshot_button_config IS NOT NULL
  AND btrim(i.snapshot_button_config) NOT IN ('', '{}')
  AND i.snapshot_button_config ~ '^\s*[{[]'
  AND (i.snapshot_button_config ILIKE '%sendBack%' OR i.snapshot_button_config ILIKE '%freeSubmit%');

-- ---------- 4. 实例步骤快照（doc.buttonConfig 是 JSON 字符串，写回时仍保持字符串） ----------
UPDATE fe_wf_inst_info i
SET snapshot_step_settings = (
    SELECT jsonb_agg(
        CASE
            WHEN jsonb_typeof(d->'doc'->'buttonConfig') = 'string'
                 AND btrim(d->'doc'->>'buttonConfig') NOT IN ('', '{}')
                 AND (d->'doc'->>'buttonConfig') ~ '^\s*[{[]'
                THEN jsonb_set(
                        d,
                        '{doc,buttonConfig}',
                        to_jsonb(pg_temp.f6_clean_btn_cfg((d->'doc'->>'buttonConfig')::jsonb)::text)
                     )
            ELSE d
        END
        ORDER BY ord
    )
    FROM jsonb_array_elements(i.snapshot_step_settings::jsonb) WITH ORDINALITY AS t(d, ord)
)::text
WHERE i.snapshot_step_settings IS NOT NULL
  AND btrim(i.snapshot_step_settings) NOT IN ('', '{}')
  AND (i.snapshot_step_settings ILIKE '%sendBack%' OR i.snapshot_step_settings ILIKE '%freeSubmit%');

COMMIT;
