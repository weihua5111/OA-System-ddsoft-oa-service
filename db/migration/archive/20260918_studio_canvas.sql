-- 20260918-chenweihua
-- Studio 画布表 + 页面归属（文档 17 方案 B / N1）
-- 对齐 live 表名 studio_project / studio_page（非文档 02 旧名 studio_document）

CREATE TABLE IF NOT EXISTS public.studio_canvas (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    canvas_name     character varying(200)      NOT NULL,
    sort_order      integer                     DEFAULT 0,
    folder_id       bigint,
    width           integer                     DEFAULT 1440,
    height          integer                     DEFAULT 900,
    background      text,
    deleted_at      timestamp(6) without time zone,
    revision        integer                     DEFAULT 0,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_canvas PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_canvas IS 'Studio 画布（项目内多画布；软删进回收站用 deleted_at）';
COMMENT ON COLUMN public.studio_canvas.deleted_at IS '非空表示在回收站；列表默认过滤';

CREATE INDEX IF NOT EXISTS idx_studio_canvas_project ON public.studio_canvas (project_id, del_flag, sort_order);

-- 页面挂画布；可空以便迁移前旧行存在
ALTER TABLE public.studio_page
    ADD COLUMN IF NOT EXISTS canvas_id bigint;

COMMENT ON COLUMN public.studio_page.canvas_id IS '归属画布；迁移后非空';

CREATE INDEX IF NOT EXISTS idx_studio_page_canvas ON public.studio_page (canvas_id, del_flag);

-- 每个项目补一张默认画布（id 复用 project_id，表间无冲突），并把无 canvas_id 的页挂上去
INSERT INTO public.studio_canvas (
    id, project_id, canvas_name, sort_order, width, height,
    create_time, update_time, del_flag, revision
)
SELECT
    p.id,
    p.id,
    '画布',
    0,
    COALESCE(p.canvas_width, 1440),
    COALESCE(p.canvas_height, 900),
    NOW(),
    NOW(),
    '0',
    0
FROM public.studio_project p
WHERE p.del_flag = '0'
  AND NOT EXISTS (
      SELECT 1 FROM public.studio_canvas c
      WHERE c.project_id = p.id AND c.del_flag = '0'
  );

UPDATE public.studio_page pg
SET canvas_id = c.id
FROM public.studio_canvas c
WHERE pg.project_id = c.project_id
  AND pg.canvas_id IS NULL
  AND c.del_flag = '0'
  AND c.deleted_at IS NULL;
