-- 20261026-chenweihua：最近使用改为「按本人累计操作次数」收录（文件管理器第 4 项）
-- 访问/编辑/分享/下载每发生一次 access_count +1；
-- 累计达到 3 次（3 的倍数）后才进入【最近使用】，并按次数倒序展示。

ALTER TABLE fe_file_user_record
    ADD COLUMN IF NOT EXISTS access_count INTEGER NOT NULL DEFAULT 0;

COMMENT ON COLUMN fe_file_user_record.access_count IS
    '本人对该文件的累计操作次数（访问/编辑/分享/下载），每操作一次 +1；最近使用按 >=3 且次数倒序';

-- 存量最近访问记录补到收录阈值 3：
-- 旧逻辑没有计数，若保持 0，升级后用户原有的【最近使用】会立刻变空；
-- 补到 3 表示「已有资格入列」，后续排序仍按真实累计次数走（之后每次操作继续 +1）。
UPDATE fe_file_user_record
SET access_count = 3
WHERE type = 1
  AND access_count = 0;

-- 收录阈值过滤（access_count >= 3）与次数排序共用该索引，避免最近使用查询走全表排序
CREATE INDEX IF NOT EXISTS idx_fur_user_type_access
    ON fe_file_user_record (user_id, type, access_count DESC);
