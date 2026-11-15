-- 20261115-chenweihua：P2-07 文件评论表（楼中楼 + @提及）。
-- parent_id 为空=顶层评论，非空=对某评论的回复；at_users 存被@用户ID逗号串。
CREATE TABLE IF NOT EXISTS fe_file_comment (
    id          BIGINT PRIMARY KEY,
    file_id     BIGINT       NOT NULL,
    parent_id   BIGINT,
    content     TEXT         NOT NULL,
    at_users    VARCHAR(500),
    create_by   VARCHAR(64),
    create_time TIMESTAMP,
    update_time TIMESTAMP,
    del_flag    CHAR(1)      DEFAULT '0',
    tenant_id   VARCHAR(20)
);

CREATE INDEX IF NOT EXISTS idx_fe_file_comment_file ON fe_file_comment (file_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_fe_file_comment_parent ON fe_file_comment (parent_id);

COMMENT ON TABLE fe_file_comment IS '文件评论（P2-07）：楼中楼 + @提及';