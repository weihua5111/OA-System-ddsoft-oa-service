-- 20261115-chenweihua：P2-08 标签字典表（独立标签主数据）。
-- 文件与标签的关联沿用 fe_file_manager.tags 逗号串（既有口径）；本表提供标签字典与颜色，
-- 供标签云/筛选/标签驱动策略（如 DLP「敏感」标签自动禁外链）使用。
CREATE TABLE IF NOT EXISTS fe_file_tag (
    id          BIGINT PRIMARY KEY,
    tag_name    VARCHAR(50)  NOT NULL,
    color       VARCHAR(20),
    create_by   VARCHAR(64),
    create_time TIMESTAMP,
    tenant_id   VARCHAR(20)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_fe_file_tag_name ON fe_file_tag (tag_name, tenant_id);

COMMENT ON TABLE fe_file_tag IS '文件标签字典（P2-08）';

-- 预置 DLP 敏感标签（与 DlpScanService.SENSITIVE_TAG 一致），幂等
INSERT INTO fe_file_tag (id, tag_name, color, create_by, create_time)
SELECT 1, '敏感', '#F56C6C', 'system', CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM fe_file_tag WHERE tag_name = '敏感');