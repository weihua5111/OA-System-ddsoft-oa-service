-- Migration: Add type column to sys_app_classify for business type association
-- Date: 2026-06-26
-- Author: FlowEngine

-- 添加业务类型字段（存储业务类型编码，如 hhy_office, hhy_project 等）
ALTER TABLE sys_app_classify ADD COLUMN IF NOT EXISTS type VARCHAR(50) DEFAULT NULL;

COMMENT ON COLUMN sys_app_classify.type IS '业务类型编码，关联 sys_hhy_business_type 表的 code 字段';
