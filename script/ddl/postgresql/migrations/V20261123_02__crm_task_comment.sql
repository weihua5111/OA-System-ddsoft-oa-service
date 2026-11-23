-- =============================================================================
-- CMR 模块 · 任务详情「评论记录」落库
-- 20261123-chenweihua
--
-- 背景：
--   任务详情页（/crms/office/task/detail）的「评论记录」区一直是说明卡
--   （「后端暂未提供任务评论接口」）。参照信息平台文章评论
--   （info_article_reply / info_article_reply_like）做同一套两级回复，
--   但任务评论**不做审核**：发表即免审可见，故不设 audit_status 列。
--
-- 表设计：
--   fe_crm_task_comment      评论主表。两级回复：一级 reply_id 为空，
--                            二级 reply_id 指向一级评论 ID（服务端归一，不允许三级）。
--                            file_urls 存 JSON 数组文本 [{name,url}]，
--                            文件本体走统一附件上传（crm 目录），与文章评论同口径。
--   fe_crm_task_comment_like 点赞表。唯一索引 (comment_id, user_id) 防重复点赞，
--                            取消点赞物理删除（点赞是轻量交互，无需逻辑删除留痕）。
--
-- 幂等：IF NOT EXISTS，重复执行结果一致。
-- =============================================================================

CREATE TABLE IF NOT EXISTS fe_crm_task_comment (
    id           bigint       PRIMARY KEY,
    task_id      bigint       NOT NULL,
    reply_id     bigint,
    user_id      bigint       NOT NULL,
    user_name    varchar(64),
    content      text         NOT NULL,
    file_urls    text,
    top_flag     varchar(1)   NOT NULL DEFAULT '0',
    elite_flag   varchar(1)   NOT NULL DEFAULT '0',
    is_acception varchar(1)   NOT NULL DEFAULT '0',
    del_flag     varchar(1)   NOT NULL DEFAULT '0',
    tenant_id    varchar(20),
    create_by    bigint,
    create_time  timestamp,
    update_by    bigint,
    update_time  timestamp
);

CREATE INDEX IF NOT EXISTS idx_crm_task_comment_task ON fe_crm_task_comment (task_id, reply_id, del_flag);

COMMENT ON TABLE fe_crm_task_comment IS 'CRM任务评论（两级回复，免审核）';
COMMENT ON COLUMN fe_crm_task_comment.task_id IS '所属任务ID（fe_crm_task.id）';
COMMENT ON COLUMN fe_crm_task_comment.reply_id IS '父级（一级）评论ID；一级评论为NULL';
COMMENT ON COLUMN fe_crm_task_comment.user_name IS '评论人昵称冗余，列表免回查用户表';
COMMENT ON COLUMN fe_crm_task_comment.file_urls IS '评论附件JSON数组文本：[{name,url}]，文件本体走统一上传（crm 目录）';
COMMENT ON COLUMN fe_crm_task_comment.top_flag IS '置顶标志：0否 1是（管理员）';
COMMENT ON COLUMN fe_crm_task_comment.elite_flag IS '加精标志：0否 1是（管理员）';
COMMENT ON COLUMN fe_crm_task_comment.is_acception IS '采纳标志：0否 1是（任务创建人或管理员）';
COMMENT ON COLUMN fe_crm_task_comment.del_flag IS '逻辑删除：0正常 1删除';

CREATE TABLE IF NOT EXISTS fe_crm_task_comment_like (
    id          bigint    PRIMARY KEY,
    comment_id  bigint    NOT NULL,
    user_id     bigint    NOT NULL,
    create_time timestamp
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_crm_task_comment_like ON fe_crm_task_comment_like (comment_id, user_id);

COMMENT ON TABLE fe_crm_task_comment_like IS 'CRM任务评论点赞（唯一索引防重复，取消点赞物理删除）';