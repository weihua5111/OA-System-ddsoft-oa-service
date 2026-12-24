-- 20261221-chenweihua：P1 补齐（知识库引用来源持久化）。
-- 可重复执行；不修改既有历史数据。

ALTER TABLE fe_ai_message ADD COLUMN IF NOT EXISTS citations text;

COMMENT ON COLUMN fe_ai_message.citations IS 'AI 回答引用的知识库来源 JSON 数组（docId/docName/chunkId/content/score）';