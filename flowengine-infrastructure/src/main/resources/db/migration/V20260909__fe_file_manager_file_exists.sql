-- ============================================
-- V20260909__fe_file_manager_file_exists.sql
-- 文件管理表新增file_exists字段
-- 用于标记物理文件是否存在，避免每次查询都检查
-- ============================================

-- 添加 file_exists 字段 (物理文件是否存在)
-- 1: 存在, 0: 不存在, null: 未检查
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS file_exists SMALLINT DEFAULT NULL;

-- 添加 file_exists_check_time 字段 (文件存在状态检查时间)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS file_exists_check_time TIMESTAMP DEFAULT NULL;

-- 创建索引提高查询性能
CREATE INDEX IF NOT EXISTS idx_fe_file_manager_file_exists ON fe_file_manager(file_exists);

-- ============================================
-- 验证脚本 (可选)
-- ============================================
-- SELECT column_name, data_type, column_default, is_nullable
-- FROM information_schema.columns
-- WHERE table_name = 'fe_file_manager'
--   AND column_name IN ('file_exists', 'file_exists_check_time');
