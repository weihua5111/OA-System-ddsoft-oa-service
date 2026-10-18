-- ============================================================
-- 流程实例 BPMN XML 快照字段
--
-- 用途：解决"改了流程图影响运行中实例"问题
--
-- 业务背景：
--   - 当前 fe_wf_inst_info 流程实例表只保存 proc_id（流程定义ID，带版本号）
--   - 详情页查步骤时直接用 proc_key 去 fe_wf_model 取最新 BPMN XML 实时解析
--   - 一旦用户改了流程图（保存或部署了新版本），运行中的实例步骤就跟着变
--
-- 解决方案：
--   - 在流程启动时（WorkflowStartStepApplicationService.initStartStep）
--     把"启动那一刻的 BPMN XML"整段文本存入 bpmn_xml_snapshot 字段
--   - 详情页解析步骤时优先用这个快照，没有快照才回退到读 fe_wf_model 当前最新 XML
--
-- 兼容性：
--   - 字段允许 NULL，老数据快照为空时自动回退到最新模型（不影响存量数据）
--   - 启动时已经自动判断，零业务感知
--
-- 数据库：PostgreSQL
-- 变更时间：2026-07-22
-- ============================================================

-- 添加字段（仅当不存在时）
ALTER TABLE fe_wf_inst_info ADD COLUMN IF NOT EXISTS bpmn_xml_snapshot TEXT;

-- 注释
COMMENT ON COLUMN fe_wf_inst_info.bpmn_xml_snapshot IS
    '流程启动时的 BPMN XML 快照。详情页解析步骤时优先读取此字段，避免被后续修改的流程图影响。NULL 时回退读取 fe_wf_model 当前版本。';
