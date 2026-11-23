-- 20261123-chenweihua：文件统一入口的临时态标记
-- 【为什么】统一上传入口（POST /admin/file_upload/direct）只负责把字节落到磁盘并写 fe_file_manager，
--   业务登记（流程附件、任务附件、印章、图标、合同、轮播图）是第二步。
--   两步之间若第二步失败，会出现「库里有行、但没有任何业务引用」的孤儿文件。
--   用 temp=1 标记这种未被业务确认的上传，72 小时后由 filemanager 的定时任务回收行 + 物理文件。
-- 【为什么不用 del_flag】del_flag 对 filemanager 是逻辑删除语义（回收站可见），
--   临时态不该出现在任何列表里，两者混用会让回收站多出一堆看不见来源的条目。
-- 【兼容】DEFAULT 0：历史行自动视为「已确认」，不参与回收。

ALTER TABLE fe_file_manager
    ADD COLUMN IF NOT EXISTS temp SMALLINT NOT NULL DEFAULT 0;

COMMENT ON COLUMN fe_file_manager.temp IS '临时态：1=已上传未被业务登记，72h 后由定时任务回收；0=已确认或历史数据';

CREATE INDEX IF NOT EXISTS idx_fe_file_manager_temp_ctime
    ON fe_file_manager (temp, create_time)
    WHERE temp = 1;
