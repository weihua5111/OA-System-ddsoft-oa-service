-- 20260922-chenweihua
-- 页面回收站：与画布一致，用 deleted_at 软删；del_flag 留给彻底删除

ALTER TABLE public.studio_page
    ADD COLUMN IF NOT EXISTS deleted_at timestamp(6) without time zone;

COMMENT ON COLUMN public.studio_page.deleted_at IS '非空=回收站；列表默认过滤';

CREATE INDEX IF NOT EXISTS idx_studio_page_trash
    ON public.studio_page (project_id, deleted_at)
    WHERE deleted_at IS NOT NULL AND del_flag = '0';
