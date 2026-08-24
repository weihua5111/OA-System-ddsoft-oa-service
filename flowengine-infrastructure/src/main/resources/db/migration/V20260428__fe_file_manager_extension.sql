-- ============================================
-- V20260428__fe_file_manager_extension.sql
-- 文件管理表新增字段
-- 用于文件管理扩展接口
-- ============================================

-- 1. 添加 is_top 字段 (是否置顶: 0=否, 1=是)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS is_top VARCHAR(1) DEFAULT '0';

-- 2. 添加 download 字段 (下载次数)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS download INTEGER DEFAULT 0;

-- 3. 更新现有记录的 download 字段默认值
UPDATE fe_file_manager SET download = 0 WHERE download IS NULL;

-- 4. 添加索引提升查询性能
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_is_top ON fe_file_manager(is_top);
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_download ON fe_file_manager(download);

-- ============================================
-- 验证脚本 (可选)
-- ============================================
-- SELECT column_name, data_type, column_default, is_nullable
-- FROM information_schema.columns
-- WHERE table_name = 'fe_file_manager'
--   AND column_name IN ('is_top', 'download');
