-- PM 附件磁盘化改造（后端文件存物理硬盘、无 OSS）。
-- 背景：原 pm_attachment 只有 oss_id，登记/下载走 /resource/oss，但本部署没有 OSS，附件链路整体失效。
-- 改为对齐《docs/20260812-统一附件上传使用指南.md》：前端走统一入口落盘拿 fileHref，
-- PM 只登记 file_href（相对路径 {module}/{yyyy-MM}/{文件名}，不带前导斜杠）并受 PM 权限保护下载。
-- oss_id 列保留不删，兼容历史数据；新链路以 file_href 为准。
ALTER TABLE pm_attachment ADD COLUMN IF NOT EXISTS file_href varchar(500);

COMMENT ON COLUMN pm_attachment.file_href IS '统一上传入口返回的相对访问路径（磁盘文件），PM 附件下载真源';
