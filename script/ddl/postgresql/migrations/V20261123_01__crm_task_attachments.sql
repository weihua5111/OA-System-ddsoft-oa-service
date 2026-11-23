-- =============================================================================
-- CMR 模块 · 任务详情「相关附件」落库
-- 20261123-chenweihua
--
-- 背景：
--   任务详情页（/crms/office/task/detail）的「相关附件」区一直是说明卡
--   （「后端暂未提供按任务查询附件的接口」）—— fe_crm_task 没有附件列，
--   页头的「上传附件」按钮也是假按钮。
--
-- 处理方式：
--   fe_crm_task 加 attachments jsonb 列，元素形状：
--   [{id, name, url, size, uploaderId, uploaderName, uploadTime}]
--   文件本体走统一附件上传（/admin/file_upload/direct，模块目录 crm），
--   本列只存文件元数据 + 访问地址，与《20260812-统一附件上传使用指南》口径一致。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重复执行结果一致；存量行默认空数组。
-- =============================================================================

ALTER TABLE fe_crm_task ADD COLUMN IF NOT EXISTS attachments jsonb NOT NULL DEFAULT '[]'::jsonb;

COMMENT ON COLUMN fe_crm_task.attachments IS '相关附件JSON数组：[{id,name,url,size,uploaderId,uploaderName,uploadTime}]，文件本体走统一上传（crm 目录）';