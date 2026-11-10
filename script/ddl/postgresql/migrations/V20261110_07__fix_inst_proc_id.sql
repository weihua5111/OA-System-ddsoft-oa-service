-- 20261110-chenweihua：修复历史流程实例 proc_id 被写成模型主键的问题
-- 【问题】发起页（/workflow/start）只把模型主键 fe_wf_model.id 当作 procId 传给后端，
--   后端未做规范化就直接落库，导致 fe_wf_inst_info.proc_id / fe_wf_inst_step.proc_id
--   存成了纯数字（如 2084543768862633985）。这两个字段约定存 Flowable 定义 ID
--   （{key}:{version}:{deploymentId}），详情页、运行时快照、提交后处理都靠它解析版本号，
--   解析失败即整页报「无法确定应加载哪个版本的配置」。
-- 【修复】以 Flowable 历史实例表 act_hi_procinst 里该实例真实的 proc_def_id_ 为准回填，
--   不按「当前最新版本」猜——实例当初启动时用的哪个版本，定义 ID 就是哪个版本，
--   版本号直接取定义 ID 的中间段，保证与引擎实际执行的定义完全一致。
-- 【幂等】仅处理 proc_id 为纯数字的历史脏数据，正常数据与已修复数据都不会被命中。

-- 1) 实例主表：proc_id / modelid / proc_version 一次性补齐
UPDATE fe_wf_inst_info i
SET proc_id = d.proc_def_id,
    modelid = d.model_id,
    proc_version = d.version
FROM (
    SELECT DISTINCT ON (h.business_key_)
           h.business_key_ AS inst_id,
           h.proc_def_id_ AS proc_def_id,
           split_part(h.proc_def_id_, ':', 2)::int AS version,
           p.modelid AS model_id
    FROM act_hi_procinst h
    LEFT JOIN fe_wf_proc_info p ON p.proc_id = h.proc_def_id_
    WHERE h.proc_def_id_ ~ '^[^:]+:[0-9]+:[0-9]+$'
    ORDER BY h.business_key_, h.start_time_ DESC NULLS LAST
) d
WHERE i.inst_id = d.inst_id
  AND i.proc_id ~ '^[0-9]+$'
  AND d.model_id IS NOT NULL;

-- 2) 实例步骤表：同步 proc_id，保持与主表一致
UPDATE fe_wf_inst_step s
SET proc_id = i.proc_id
FROM fe_wf_inst_info i
WHERE s.inst_id = i.inst_id
  AND s.proc_id ~ '^[0-9]+$'
  AND i.proc_id !~ '^[0-9]+$';

-- 3) 待办表：补空的 model_id（proc_version 发起时已写入，不做覆盖）
UPDATE fe_wf_step_sign_user u
SET model_id = i.modelid
FROM fe_wf_inst_info i
WHERE u.inst_id = i.inst_id
  AND (u.model_id IS NULL OR u.model_id = '')
  AND i.modelid IS NOT NULL
  AND i.modelid <> '';
