-- 20260918-chenweihua
-- Studio 画布文件夹（文档 17 C9）：一层分组，不嵌套
-- 画布 studio_canvas.folder_id 指向本表；删夹时画布回根（folder_id 置空）

CREATE TABLE IF NOT EXISTS public.studio_folder (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    folder_name     character varying(200)      NOT NULL,
    sort_order      integer                     DEFAULT 0,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_folder PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_folder IS 'Studio 画布文件夹（项目内一层分组；不嵌套）';
COMMENT ON COLUMN public.studio_folder.folder_name IS '文件夹显示名';

CREATE INDEX IF NOT EXISTS idx_studio_folder_project ON public.studio_folder (project_id, del_flag, sort_order);
