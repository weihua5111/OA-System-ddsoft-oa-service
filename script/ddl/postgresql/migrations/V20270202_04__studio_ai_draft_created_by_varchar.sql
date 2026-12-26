-- STUDIO-S4 实名缺陷修复：studio_ai_draft.created_by 与实体/领域层 String 契约对齐（其余 Studio 表均为 varchar）
ALTER TABLE studio_ai_draft
    ALTER COLUMN created_by TYPE varchar(64) USING created_by::text;