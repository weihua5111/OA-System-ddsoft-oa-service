-- ================================================================
-- 便签主表补充置顶/星标标记，支撑 /api/note 的置顶与星标切换
-- 幂等：表不存在或列已存在时均为 no-op
-- ================================================================

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.tables
        WHERE table_schema = current_schema() AND table_name = 'fe_note_total'
    ) THEN
        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = current_schema() AND table_name = 'fe_note_total' AND column_name = 'is_top'
        ) THEN
            ALTER TABLE fe_note_total ADD COLUMN is_top smallint NOT NULL DEFAULT 0;
            COMMENT ON COLUMN fe_note_total.is_top IS '是否置顶：0-否，1-是';
        END IF;

        IF NOT EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = current_schema() AND table_name = 'fe_note_total' AND column_name = 'is_star'
        ) THEN
            ALTER TABLE fe_note_total ADD COLUMN is_star smallint NOT NULL DEFAULT 0;
            COMMENT ON COLUMN fe_note_total.is_star IS '是否星标：0-否，1-是';
        END IF;
    END IF;
END $$;
