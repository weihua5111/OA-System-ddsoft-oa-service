-- ===============================================
-- Migration: Add status column to sys_app_classify
-- Date: 2026-06-25
-- Description: 为应用分类表添加 status 字段（0-禁用，1-启用）
-- ===============================================

-- 添加 status 列（如果不存在）
ALTER TABLE sys_app_classify ADD COLUMN IF NOT EXISTS status VARCHAR(2) DEFAULT '1';

-- 更新现有记录的 status 为 1（启用）
UPDATE sys_app_classify SET status = '1' WHERE status IS NULL;

-- 设置 status 字段的注释
COMMENT ON COLUMN sys_app_classify.status IS '状态：0-禁用，1-启用';
