-- P1-5: 消息搜索收口 — 全文加速索引 + 搜索历史表
-- 执行时间: 2026-09-13
-- 注意: 若库中已有旧版 im_message_search_history（含 search_keyword 列），
--       请先执行同目录 20260913_im_message_search_history_compat.sql

CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- 文本内容三元组索引，加速 strpos/ILIKE 类子串搜索
CREATE INDEX IF NOT EXISTS idx_im_message_content_trgm
  ON public.im_message USING gin (lower(content) gin_trgm_ops)
  WHERE del_flag = '0' AND withdraw_time IS NULL;

CREATE INDEX IF NOT EXISTS idx_im_message_session_send_time
  ON public.im_message (session_id, send_time DESC)
  WHERE del_flag = '0';

CREATE TABLE IF NOT EXISTS public.im_message_search_history (
  id varchar(64) PRIMARY KEY,
  user_id varchar(64) NOT NULL,
  keyword varchar(256) NOT NULL,
  search_count int4 NOT NULL DEFAULT 1,
  last_search_time timestamp(6) NOT NULL DEFAULT CURRENT_TIMESTAMP,
  create_time timestamp(6) DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT uk_im_search_hist_user_kw UNIQUE (user_id, keyword)
);

COMMENT ON TABLE public.im_message_search_history IS 'IM消息搜索历史';
COMMENT ON COLUMN public.im_message_search_history.keyword IS '搜索关键词';
COMMENT ON COLUMN public.im_message_search_history.search_count IS '累计搜索次数';

CREATE INDEX IF NOT EXISTS idx_im_search_hist_user_time
  ON public.im_message_search_history (user_id, last_search_time DESC);
