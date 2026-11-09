-- 20261109-chenweihua：新建群时可绑定「群文件夹」（文件管理目录），群信息面板需要展示
-- 只增列，不影响存量数据；IF NOT EXISTS 保证重复执行幂等。
ALTER TABLE im_group ADD COLUMN IF NOT EXISTS folder_id   varchar(64);
ALTER TABLE im_group ADD COLUMN IF NOT EXISTS folder_name varchar(200);

COMMENT ON COLUMN im_group.folder_id   IS '群文件夹ID（file_manager_folder.id）';
COMMENT ON COLUMN im_group.folder_name IS '群文件夹名称（冗余存储，避免群信息接口再查文件模块）';
