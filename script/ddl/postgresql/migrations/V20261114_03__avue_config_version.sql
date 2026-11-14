-- =============================================================================
-- 20261114 avue_config 增加乐观锁版本号
--
-- 背景：配置器是"整份读取 - 整份覆盖"的编辑模式，后端 update 此前没有任何并发控制，
--       同一配置被两个人/两个标签页打开时，后保存者会把前者的 option 静默覆盖掉，
--       且两侧都提示"保存成功"。加一列版本号，让 UPDATE 带上 version 条件，
--       受影响行数为 0 即判定并发冲突，改为提示重新加载。
--
-- 约定：ADD COLUMN IF NOT EXISTS，可重复执行；NOT NULL DEFAULT 0 让存量行直接参与比较。
-- =============================================================================

ALTER TABLE avue_config ADD COLUMN IF NOT EXISTS version INTEGER NOT NULL DEFAULT 0;

COMMENT ON COLUMN avue_config.version IS '乐观锁版本号：每次成功更新 +1，更新时须匹配读取到的值';
