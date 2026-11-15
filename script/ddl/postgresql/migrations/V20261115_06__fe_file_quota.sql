-- 20261115-chenweihua：P1-03 用户/部门存储配额表。
-- quota_bytes：-1=不限制；>=0=上限字节数。无记录的用户走配置默认值（flowengine.filemanager.quota.default-bytes）。
-- 已用容量不落地存储，按 fe_file_manager 实时 SUM 计算，避免与文件增删漂移。
CREATE TABLE IF NOT EXISTS fe_file_quota (
    id           BIGINT PRIMARY KEY,
    subject_type VARCHAR(20)  NOT NULL DEFAULT 'user',
    subject_id   VARCHAR(64)  NOT NULL,
    quota_bytes  BIGINT       NOT NULL DEFAULT -1,
    tenant_id    VARCHAR(20),
    create_by    VARCHAR(64),
    create_time  TIMESTAMP,
    update_by    VARCHAR(64),
    update_time  TIMESTAMP
);

-- 同一主体在同一租户下唯一（幂等：已存在则跳过）
CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_file_quota_subject
    ON fe_file_quota (subject_type, subject_id, tenant_id);

COMMENT ON TABLE fe_file_quota IS '文件存储配额（P1-03）：subject_type=user/dept，quota_bytes=-1 不限制';