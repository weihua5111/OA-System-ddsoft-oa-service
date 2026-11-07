-- 20261107-chenweihua：信息评论支持附件
-- 附件以 JSON 数组文本落库，元素为 {"name":"文件名","url":"/filemanager/2026-11/xxx.pdf"}。
-- 为空（NULL）表示该条评论没有附件；前端解析后渲染下载链接。
ALTER TABLE info_article_reply ADD COLUMN IF NOT EXISTS file_urls text;

COMMENT ON COLUMN info_article_reply.file_urls IS '回复附件（JSON数组，元素为 {name,url}）';
