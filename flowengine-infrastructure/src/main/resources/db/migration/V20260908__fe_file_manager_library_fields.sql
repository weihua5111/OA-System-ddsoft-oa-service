-- ============================================
-- V20260908__fe_file_manager_library_fields.sql
-- 文件管理表新增文库配置字段
-- 用于解决字段不存在的SQL错误
-- ============================================

-- 1. 添加 cover_url 字段 (封面URL)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS cover_url VARCHAR(500);

-- 2. 添加 icon 字段 (图标)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS icon VARCHAR(100);

-- 3. 添加 color 字段 (颜色)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS color VARCHAR(50);

-- 4. 添加 library_type 字段 (文库类型)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS library_type VARCHAR(50);

-- 5. 添加 sort_order 字段 (排序)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS sort_order INTEGER DEFAULT 0;

-- 6. 添加 status 字段 (状态)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS status VARCHAR(20) DEFAULT '1';

-- 7. 添加 remark 字段 (备注)
ALTER TABLE fe_file_manager ADD COLUMN IF NOT EXISTS remark VARCHAR(500);

-- ============================================
-- 验证脚本 (可选)
-- ============================================
-- SELECT column_name, data_type, column_default, is_nullable
-- FROM information_schema.columns
-- WHERE table_name = 'fe_file_manager'
--   AND column_name IN ('cover_url', 'icon', 'color', 'library_type', 'sort_order', 'status', 'remark');
