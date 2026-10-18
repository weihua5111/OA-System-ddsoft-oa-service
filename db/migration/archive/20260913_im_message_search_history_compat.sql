-- P1-5 兼容执行：旧版 im_message_search_history 结构与新代码不兼容
-- 旧表为空（0 行）时安全重建为新结构

DO $$
BEGIN
  IF EXISTS (
    SELECT 1 FROM information_schema.columns
    WHERE table_schema = 'public'
      AND table_name = 'im_message_search_history'
      AND column_name = 'search_keyword'
  ) THEN
    ALTER TABLE public.im_message_search_history
      RENAME TO im_message_search_history_legacy_20260913;
  END IF;
END $$;
