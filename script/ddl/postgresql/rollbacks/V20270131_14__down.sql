-- rollback for V20270131_14 (D1-11 知识库：embedding_json 列与 idx_kb_chunk_doc_no 索引)
DROP INDEX IF EXISTS idx_kb_chunk_doc_no;
ALTER TABLE sys_knowledge_chunk DROP COLUMN IF EXISTS embedding_json;
