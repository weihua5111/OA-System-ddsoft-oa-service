-- ============================================================
-- 步骤配置事实表 fe_wf_step_setting_legacy：用户可编辑列放宽为 text
--
-- 日期   ：2026-11-02
-- 作者   ：chenweihua
-- 背景   ：《步骤配置字段往返实测结论》R4。页面 13 个 Tab 的配置按字段拆列落到
--          fe_wf_step_setting_legacy 的 75 列上，其中 15 个「用户可直接输入/选择」的
--          列仍是历史遗留的窄 varchar：opinion_style / pc_step_style 只有 varchar(10)，
--          limit_time_cal_mode / pc_step_position varchar(20)，week_day_exclude varchar(50)，
--          default_version varchar(32)，default_form / menu_type_id varchar(64)，
--          opinion_name / opinion_tip / evaluate_name / feedback_copywriting /
--          icon_imgurl(2/3) varchar(500)。
--          前后端都没有长度校验，超长值一路写到 PG 才报
--          「value too long for type character varying(n)」，被 MybatisExceptionHandler
--          统一盖成 500「数据访问异常，请稍后重试」，用户看不到字段级原因
--          （实测首跑即复现：14 字符写 varchar(10)）。
--
-- 处置   ：把这 15 列统一放宽为 text（无长度上限），从根上支持超长配置值。
--          定位键列不动：model_id / proc_id / step_id 保持 varchar(64)、
--          tenant_id 保持 varchar(20)、create_by / update_by 保持 varchar(64)——
--          它们是索引/唯一约束与多租户过滤所用，不是用户可编辑内容。
--
-- 安全性 ：
--   1) varchar(n) 与 text 在 PG 中物理表示完全相同（同为 varlena），且不涉及 USING
--      表达式，属于二进制兼容的字符类型切换，只更新列的元数据，不重写表、不搬数据。
--   2) ALTER COLUMN TYPE 需要取短暂 ACCESS EXCLUSIVE 锁；本表行数与步骤数同量级
--      （每个 model+version 一组行），实际执行是瞬时的。
--   3) 15 列里只有 menu_type_id 上有索引（idx_step_setting_menu_type，已用 text_ops），
--      放宽后索引可直接复用；唯一约束 uk_step_setting_model_ver_step 不含任何被改列。
--   4) 列上的 DEFAULT（如 opinion_style DEFAULT '1'、pc_step_position DEFAULT 'up'、
--      limit_time_cal_mode DEFAULT 'submitTime'）会被 PG 自动转成新类型的等价默认值，
--      语义不变，无需重建 DEFAULT。
--   5) 脚本幂等：逐列查 information_schema，只有「仍存在长度上限」的列才执行 ALTER，
--      因此可重复执行；若某库这些列本来就是 text，则一条 ALTER 也不会发出。
--
-- 执行   ：psql -d <db> -f 20261102_step_setting_legacy_column_width.sql
--          或直接把整份内容粘进客户端执行（末尾附校验查询，执行后肉眼确认）。
-- 回滚   ：不需要。放宽长度不丢任何既有数据；若确要回退，需按原宽度重新截断数据，
--          属破坏性操作，故不提供回滚脚本。
-- ============================================================

DO $$
DECLARE
    v_cols  text[] := ARRAY[
        -- 意见框配置
        'opinion_name',
        'opinion_tip',
        'opinion_style',
        -- 步骤展示样式 / 限时计算
        'pc_step_position',
        'pc_step_style',
        'limit_time_cal_mode',
        'week_day_exclude',
        'menu_type_id',
        -- 效率评价 / 反馈文案
        'evaluate_name',
        'feedback_copywriting',
        -- 图标配置
        'icon_imgurl',
        'icon_imgurl2',
        'icon_imgurl3',
        -- 表单设置（默认表单标识与版本）
        'default_form',
        'default_version'
    ];
    v_col   text;
    v_hit   boolean;
BEGIN
    FOREACH v_col IN ARRAY v_cols
    LOOP
        -- 只处理「当前仍带长度上限」的列：保证脚本幂等，且不会误改已是 text 的库
        SELECT EXISTS (
                   SELECT 1
                   FROM information_schema.columns c
                   WHERE c.table_schema = 'public'
                     AND c.table_name   = 'fe_wf_step_setting_legacy'
                     AND c.column_name  = v_col
                     AND c.character_maximum_length IS NOT NULL
               )
        INTO v_hit;

        IF v_hit THEN
            EXECUTE format(
                'ALTER TABLE public.fe_wf_step_setting_legacy ALTER COLUMN %I TYPE text',
                v_col
            );
            RAISE NOTICE '[widen] fe_wf_step_setting_legacy.%：varchar → text', v_col;
        ELSE
            RAISE NOTICE '[skip ] fe_wf_step_setting_legacy.%：已是 text 或列不存在', v_col;
        END IF;
    END LOOP;
END
$$;

-- ---------- 校验：改完后这 15 列应全部 character_maximum_length IS NULL ----------
SELECT c.column_name,
       c.data_type,
       c.character_maximum_length,
       c.column_default
FROM information_schema.columns c
WHERE c.table_schema = 'public'
  AND c.table_name   = 'fe_wf_step_setting_legacy'
  AND c.column_name = ANY (ARRAY[
        'opinion_name', 'opinion_tip', 'opinion_style',
        'pc_step_position', 'pc_step_style', 'limit_time_cal_mode', 'week_day_exclude',
        'menu_type_id', 'evaluate_name', 'feedback_copywriting',
        'icon_imgurl', 'icon_imgurl2', 'icon_imgurl3',
        'default_form', 'default_version'
      ])
ORDER BY c.ordinal_position;
