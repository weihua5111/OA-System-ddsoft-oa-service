-- 20261115-chenweihua：P1-08 内容寻址存储对象台账（物理去重 + 引用计数）。
-- 同一 content_hash 只保留一份物理文件；多个文件记录共享该对象，ref_count 记引用数。
-- 删除文件时 ref_count-1，归零才真正删物理文件与台账行。
-- 存量（去重上线前上传的）文件无台账行，删除时按旧逻辑直接删物理文件（向后兼容）。
CREATE TABLE IF NOT EXISTS fe_file_storage_object (
    id            BIGINT PRIMARY KEY,
    content_hash  VARCHAR(64)  NOT NULL,
    physical_path VARCHAR(500) NOT NULL,
    ref_count     BIGINT       NOT NULL DEFAULT 1,
    size_bytes    BIGINT,
    suffix        VARCHAR(20),
    create_time   TIMESTAMP,
    update_time   TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_file_storage_hash ON fe_file_storage_object (content_hash);
CREATE INDEX IF NOT EXISTS idx_fe_file_storage_path ON fe_file_storage_object (physical_path);

COMMENT ON TABLE fe_file_storage_object IS '内容寻址存储对象（P1-08）：同 hash 单份物理文件，ref_count 归零才删';