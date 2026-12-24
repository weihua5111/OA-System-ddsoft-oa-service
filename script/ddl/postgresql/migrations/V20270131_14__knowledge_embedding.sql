-- D1-11 知识库：真实稠密向量列（本地特征哈希 embedding，支持余弦相似度检索）
ALTER TABLE sys_knowledge_chunk ADD COLUMN IF NOT EXISTS embedding_json text;
CREATE INDEX IF NOT EXISTS idx_kb_chunk_doc_no ON sys_knowledge_chunk(tenant_id, doc_id, chunk_no);