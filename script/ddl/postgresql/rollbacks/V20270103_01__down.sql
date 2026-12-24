-- D0-10-01 rollback for V20270103_01 (additive only)
DROP INDEX IF EXISTS idx_sys_file_recycle_oss;
DROP INDEX IF EXISTS idx_sys_oss_version_oss;
DROP TABLE IF EXISTS sys_file_recycle;
DROP TABLE IF EXISTS sys_oss_version;