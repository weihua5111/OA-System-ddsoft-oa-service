-- CRM 任务统一到 collab_task 总表（20261206-chenweihua）
--
-- 背景：项目任务已直接存 collab_task（与任务中心同一行）。CRM 任务仍是「fe_crm_task 主表 +
-- 同步一份副本到 collab_task」的双份数据：任务中心改副本、CRM 页改原表，两边经常性不一致。
-- 本脚本与项目任务同口径收口：
--   · 保留 CRM 任务界面（列表/详情/评论/附件/动态），底层表换成 collab_task，原 id 不变，
--     因此 fe_crm_task_comment、审批流水、附件 jsonb 的 task_id 引用全部继续有效；
--   · CRM 专有字段落 crm_ 扩展列（状态文案、结果、备注、紧要程度、姓名冗余、参与人、提醒、附件、删除标记）；
--   · 语义一致、类型兼容的字段直接复用总表列（title/description/type/biz_*/plan_start/plan_end/
--     complete_time/owner_id/creator_id/dept_id/version 等），并把状态/优先级投影成总表九态/1-4 整型，
--     任务中心的列表、看板、详情与 CRM 页看到的是同一行数据；
--   · 历史上按 (source='CRM', source_id) 生成的副本行合并回原任务后删除；副本上的评论/附件不丢，
--     分别并入 CRM 评论表与任务附件 jsonb；
--   · 迁移完成后删除 fe_crm_task 物理表。

BEGIN;

-- 1) CRM 扩展列：只放总表没有、或类型不一致无法直接复用的字段
ALTER TABLE collab_task
    ADD COLUMN IF NOT EXISTS crm_task_type varchar(20),
    ADD COLUMN IF NOT EXISTS crm_status varchar(20),
    ADD COLUMN IF NOT EXISTS crm_priority varchar(20),
    ADD COLUMN IF NOT EXISTS crm_result text,
    ADD COLUMN IF NOT EXISTS crm_remark varchar(1000),
    ADD COLUMN IF NOT EXISTS crm_creator_name varchar(64),
    ADD COLUMN IF NOT EXISTS crm_owner_name varchar(64),
    ADD COLUMN IF NOT EXISTS crm_participants jsonb DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS crm_remind_type varchar(20),
    ADD COLUMN IF NOT EXISTS crm_remind_way varchar(20),
    ADD COLUMN IF NOT EXISTS crm_attachments jsonb DEFAULT '[]'::jsonb,
    ADD COLUMN IF NOT EXISTS crm_del_flag char(1) DEFAULT '0';

COMMENT ON COLUMN collab_task.crm_task_type IS 'CRM 任务类型 normal/followup（总表 type 是工作项类型，不能混用）';
COMMENT ON COLUMN collab_task.crm_status IS 'CRM 任务状态文案：not_started/doing/finished/unfinished/timeout/cancelled';
COMMENT ON COLUMN collab_task.crm_priority IS 'CRM 紧要程度（原型文案）：重要 / 普通 / 重要且紧急';
COMMENT ON COLUMN collab_task.crm_result IS 'CRM 任务结果（完结时回填）';
COMMENT ON COLUMN collab_task.crm_remark IS 'CRM 任务备注';
COMMENT ON COLUMN collab_task.crm_creator_name IS 'CRM 创建人姓名冗余';
COMMENT ON COLUMN collab_task.crm_owner_name IS 'CRM 负责人姓名冗余';
COMMENT ON COLUMN collab_task.crm_participants IS 'CRM 参与人员JSON数组：[{userId,name}]';
COMMENT ON COLUMN collab_task.crm_remind_type IS 'CRM 任务提醒时机（只存储展示）';
COMMENT ON COLUMN collab_task.crm_remind_way IS 'CRM 提醒方式（只存储展示）';
COMMENT ON COLUMN collab_task.crm_attachments IS 'CRM 相关附件JSON数组：[{id,name,url,size,uploaderId,uploaderName,uploadTime}]';
COMMENT ON COLUMN collab_task.crm_del_flag IS 'CRM 任务逻辑删除标记 0存在/1删除（总表 del_flag 同步投影）';

-- 2) 副本上的评论并入 CRM 评论表（副本 id ≠ CRM 原任务 id，删除副本前先搬走）
INSERT INTO fe_crm_task_comment (id, task_id, reply_id, user_id, user_name, content, file_urls, del_flag,
                                 tenant_id, create_by, create_time, update_by, update_time)
SELECT c.id,
       ct.source_id,
       c.parent_id,
       COALESCE(c.user_id, 0),
       c.user_name,
       -- content 在 CRM 评论表是 NOT NULL：只带附件、没写正文的旧评论用空串兜底
       COALESCE(c.content, ''),
       NULL,
       CASE WHEN c.del_flag = 1 THEN '1' ELSE '0' END,
       COALESCE(c.tenant_id, '000000'),
       c.create_by,
       c.create_time,
       c.update_by,
       c.update_time
FROM collab_task_comment c
JOIN collab_task ct ON ct.id = c.task_id
WHERE ct.source = 'CRM'
  AND ct.source_id IS NOT NULL
  AND ct.source_id <> ct.id
  AND c.del_flag = 0
  AND NOT EXISTS (SELECT 1 FROM fe_crm_task_comment x WHERE x.id = c.id);

-- 3) 副本上的附件并入 CRM 原任务的 attachments jsonb（保留 id/名称/地址/大小/上传人/上传时间）
UPDATE fe_crm_task t
SET attachments = COALESCE(t.attachments, '[]'::jsonb) || COALESCE((
        SELECT jsonb_agg(jsonb_build_object(
                'id', a.id::text,
                'name', COALESCE(a.file_name, '附件'),
                'url', a.file_url,
                'size', a.file_size,
                'uploaderId', a.upload_by::text,
                'uploaderName', a.upload_by_name,
                'uploadTime', to_char(a.create_time, 'YYYY-MM-DD HH24:MI:SS')))
        FROM collab_task_attachment a
        JOIN collab_task ct ON ct.id = a.task_id
            AND ct.source = 'CRM'
            AND ct.source_id = t.id
            AND ct.source_id <> ct.id
        WHERE a.del_flag = 0
    ), '[]'::jsonb)
WHERE EXISTS (SELECT 1 FROM collab_task ct
              WHERE ct.source = 'CRM' AND ct.source_id = t.id AND ct.source_id <> ct.id);

-- 4) 删除副本行及副本上的评论/附件（任务本体保留在 fe_crm_task，稍后整体迁入 collab_task）
DELETE FROM collab_task_comment
WHERE task_id IN (SELECT id FROM collab_task WHERE source = 'CRM' AND source_id IS NOT NULL AND source_id <> id);

DELETE FROM collab_task_attachment
WHERE task_id IN (SELECT id FROM collab_task WHERE source = 'CRM' AND source_id IS NOT NULL AND source_id <> id);

DELETE FROM collab_task
WHERE source = 'CRM' AND source_id IS NOT NULL AND source_id <> id;

-- 5) CRM 任务写入 collab_task（保留原 id 作为总表 id，评论/流水/附件引用无需改号）
INSERT INTO collab_task (
    id, task_no, title, description, type, category, status, priority,
    plan_start, plan_end, due_date, complete_time,
    owner_id, creator_id, dept_id, level, progress, read_flag, sort_order, weight, version,
    biz_type, biz_id, biz_name, source, source_id, source_status, source_url,
    crm_task_type, crm_status, crm_priority, crm_result, crm_remark, crm_creator_name, crm_owner_name,
    crm_participants, crm_remind_type, crm_remind_way, crm_attachments, crm_del_flag,
    participant_ids,
    create_by, create_time, update_by, update_time, tenant_id, del_flag
)
SELECT t.id,
       t.task_no,
       t.title,
       t.content,
       'task',
       'CRM',
       CASE t.status
           WHEN 'doing' THEN 3
           WHEN 'finished' THEN 6
           WHEN 'cancelled' THEN 8
           WHEN 'unfinished' THEN 7
           WHEN 'timeout' THEN 7
           ELSE 2 END,
       CASE t.priority
           WHEN '重要且紧急' THEN 4
           WHEN '重要' THEN 3
           WHEN 'urgent' THEN 4
           WHEN 'high' THEN 3
           WHEN 'low' THEN 1
           ELSE 2 END,
       t.start_time,
       t.deadline,
       t.deadline,
       t.finish_time,
       t.owner_id,
       t.creator_id,
       t.dept_id,
       1,
       0,
       0,
       0,
       1,
       COALESCE(t.version, 0),
       t.biz_type,
       t.biz_id,
       t.biz_name,
       'CRM',
       t.id,
       t.status,
       '/crms/office/task/detail?id=' || t.id,
       t.task_type,
       t.status,
       t.priority,
       t.result,
       t.remark,
       t.creator_name,
       t.owner_name,
       COALESCE(t.participants, '[]'::jsonb),
       t.remind_type,
       t.remind_way,
       COALESCE(t.attachments, '[]'::jsonb),
       t.del_flag,
       -- 参与人投影：沿用旧副本口径，jsonb 文本直接放 participant_ids
       COALESCE(t.participants, '[]'::jsonb)::text,
       t.create_by,
       t.create_time,
       t.update_by,
       t.update_time,
       COALESCE(t.tenant_id, '000000'),
       CASE WHEN t.del_flag = '1' THEN 1 ELSE 0 END
FROM fe_crm_task t
WHERE NOT EXISTS (SELECT 1 FROM collab_task c WHERE c.id = t.id);

-- 6) 删除旧表（数据已全部迁入 collab_task）
DROP TABLE IF EXISTS fe_crm_task;

-- 7) CRM 任务列表索引：CRM 页按负责人 / 截止时间 / 状态取数，加部分索引避免扫全表
CREATE INDEX IF NOT EXISTS idx_collab_task_crm_owner
    ON collab_task (owner_id) WHERE source = 'CRM' AND crm_del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_collab_task_crm_deadline
    ON collab_task (plan_end) WHERE source = 'CRM' AND crm_del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_collab_task_crm_status
    ON collab_task (crm_status) WHERE source = 'CRM' AND crm_del_flag = '0';

COMMIT;
