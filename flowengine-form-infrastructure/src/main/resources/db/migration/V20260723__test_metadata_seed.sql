INSERT INTO fe_frm_physical_table(form_key, form_version, table_name, table_comment, schema_json, proc_keys, status, activated, created_by, created_time, updated_time)
VALUES ('fd_9', 1, 'fe_frm_fd_9_v1', 'Test Form',
  '[{"fieldName":"F24imr8ntdw7abc","title":"Slider","widgetType":"slider","dbType":"VARCHAR","dbLength":255,"dbDecimal":0,"nullable":1}]'::jsonb,
  '[]'::jsonb, 1, 1, 'test', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO fe_frm_field_meta(table_id, field_name, db_column, db_type, db_length, db_decimal, nullable, db_comment, ordinal, widget_type, created_time)
SELECT id, 'F24imr8ntdw7abc', 'f_f24imr8ntdw7abc', 'VARCHAR', 255, 0, 1, 'Slider', 0, 'slider', CURRENT_TIMESTAMP
FROM fe_frm_physical_table WHERE form_key='fd_9' AND form_version=1;

SELECT 'physical_table' AS t, COUNT(*) AS cnt FROM fe_frm_physical_table
UNION ALL SELECT 'field_meta', COUNT(*) FROM fe_frm_field_meta
UNION ALL SELECT 'fe_frm_fd_9_v1', COUNT(*) FROM fe_frm_fd_9_v1;