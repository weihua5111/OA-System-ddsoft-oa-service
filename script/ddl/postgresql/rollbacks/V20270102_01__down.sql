-- D0-10-01 rollback for V20270102_01 (additive only)
DROP INDEX IF EXISTS idx_sys_notice_event_agg;
DROP TABLE IF EXISTS sys_notice_event;