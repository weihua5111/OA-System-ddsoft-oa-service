-- Migration: V20260727__fe_wf_model_add_model_step_json.sql
-- Purpose: 修复 fe_wf_model 表缺少 model_step_json / kb_set 列的问题
--          Java PO 类 WorkflowModelPO 中定义了 @TableField("model_step_json") 字段，
--          fe_wf_model.mapper.getFlowKbSet 中查询了 kb_set 字段，
--          但数据库表中缺少这两列，导致查询报错。
-- Author: flowengine-reborn
-- Date: 2026-07-27

-- ============================================================
-- 添加缺失列（IF NOT EXISTS 模式，安全升级）
-- ============================================================

-- model_step_json: 流程步骤配置的 JSON 缓存
-- 用于前端 bpmn-editor 保存时同步提取并缓存步骤信息（步骤ID、名称、类型等）
-- 与 fe_wf_step_setting 表配合使用，前端读取时优先从此处获取缓存
ALTER TABLE fe_wf_model ADD COLUMN IF NOT EXISTS model_step_json TEXT;

-- kb_set: 流程知识库设置（供 getFlowKbSet 使用）
ALTER TABLE fe_wf_model ADD COLUMN IF NOT EXISTS kb_set TEXT;

-- ============================================================
-- 完成
-- ============================================================