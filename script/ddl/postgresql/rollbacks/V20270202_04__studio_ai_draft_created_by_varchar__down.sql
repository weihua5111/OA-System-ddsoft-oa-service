ALTER TABLE studio_ai_draft
    ALTER COLUMN created_by TYPE bigint USING created_by::bigint;