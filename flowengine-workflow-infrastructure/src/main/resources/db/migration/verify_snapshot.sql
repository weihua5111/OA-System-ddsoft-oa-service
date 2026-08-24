-- ============================================================
-- 实例快照机制验证脚本
-- 时间：2026-07-23
-- 用途：验证"已启动实例不受改图影响"机制是否正常工作
-- ============================================================

-- 1. 查看所有实例的快照状态
SELECT
    inst_id,
    proc_key,
    status,
    CASE
        WHEN bpmn_xml_snapshot IS NULL THEN '✗ 缺失快照'
        WHEN LENGTH(bpmn_xml_snapshot) = 0 THEN '✗ 空快照'
        ELSE '✓ 已有快照'
    END AS snapshot_status,
    LENGTH(bpmn_xml_snapshot) AS snap_bytes,
    create_time
FROM fe_wf_inst_info
ORDER BY create_time DESC
LIMIT 20;

-- 2. 对比模型最新 XML 与实例快照是否一致（如果一致说明没改图）
SELECT
    i.inst_id,
    i.proc_key,
    CASE
        WHEN i.bpmn_xml_snapshot = m.bpmn_xml THEN '✓ 快照与模型一致（未改图）'
        WHEN m.bpmn_xml IS NULL THEN '✗ 模型已被删除'
        ELSE '⚠ 模型已被修改，快照保持旧版（这是我们想要的效果）'
    END AS consistency_check
FROM fe_wf_inst_info i
LEFT JOIN fe_wf_model m ON i.proc_key = m.model_key
WHERE i.del_flag = 0
ORDER BY i.create_time DESC
LIMIT 10;

-- 3. 统计有快照的实例数 / 总实例数
SELECT
    COUNT(*) AS total_inst,
    COUNT(bpmn_xml_snapshot) AS with_snapshot,
    COUNT(*) - COUNT(bpmn_xml_snapshot) AS missing_snapshot,
    ROUND(COUNT(bpmn_xml_snapshot) * 100.0 / NULLIF(COUNT(*), 0), 2) AS coverage_pct
FROM fe_wf_inst_info
WHERE del_flag = 0;
