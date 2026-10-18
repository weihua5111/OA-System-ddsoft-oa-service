-- 20260917-chenweihua
-- Studio 综合设计工具表结构（对齐 domain 实体，PG 18）
-- 主键均为雪花 bigint；大字段用 text（整块读写，不依赖 jsonb 查询）

CREATE TABLE IF NOT EXISTS public.studio_project (
    id              bigint                      NOT NULL,
    project_name    character varying(200)      NOT NULL,
    project_type    character varying(32)       DEFAULT 'design',
    description     character varying(1000),
    canvas_width    integer                     DEFAULT 1440,
    canvas_height   integer                     DEFAULT 900,
    cover_url       character varying(500),
    starred         character(1)                DEFAULT '0',
    status          character(1)                DEFAULT '0',
    revision        integer                     DEFAULT 0,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_project PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_project IS 'Studio 项目（文档容器）';
COMMENT ON COLUMN public.studio_project.revision IS '乐观锁版本号';
COMMENT ON COLUMN public.studio_project.starred IS '是否收藏：0否 1是';

CREATE INDEX IF NOT EXISTS idx_studio_project_name ON public.studio_project (project_name);
CREATE INDEX IF NOT EXISTS idx_studio_project_del ON public.studio_project (del_flag);

CREATE TABLE IF NOT EXISTS public.studio_page (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    page_name       character varying(200)      NOT NULL,
    sort_order      integer                     DEFAULT 0,
    width           integer,
    height          integer,
    background      text,
    content         text,
    revision        integer                     DEFAULT 0,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_page PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_page IS 'Studio 页面（整页 JSON 快照）';
CREATE INDEX IF NOT EXISTS idx_studio_page_project ON public.studio_page (project_id, del_flag);

CREATE TABLE IF NOT EXISTS public.studio_asset (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    asset_name      character varying(255),
    asset_type      character varying(32),
    file_url        character varying(1000),
    file_size       bigint,
    mime_type       character varying(128),
    width           integer,
    height          integer,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_asset PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_asset IS 'Studio 素材引用（文件本体在文件服务）';
CREATE INDEX IF NOT EXISTS idx_studio_asset_project ON public.studio_asset (project_id, del_flag);

CREATE TABLE IF NOT EXISTS public.studio_comment (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    page_id         bigint                      NOT NULL,
    node_id         character varying(64),
    pos_x           numeric(16, 4),
    pos_y           numeric(16, 4),
    content         text,
    parent_id       bigint,
    resolved        character(1)                DEFAULT '0',
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_comment PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_comment IS 'Studio 评论（节点钉或画布坐标）';
CREATE INDEX IF NOT EXISTS idx_studio_comment_page ON public.studio_comment (page_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_comment_project ON public.studio_comment (project_id, del_flag);

CREATE TABLE IF NOT EXISTS public.studio_version (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    page_id         bigint,
    version_label   character varying(200),
    snapshot        text,
    node_count      integer,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_version PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_version IS 'Studio 版本快照（只增不改）';
CREATE INDEX IF NOT EXISTS idx_studio_version_project ON public.studio_version (project_id, del_flag);

CREATE TABLE IF NOT EXISTS public.studio_component_set (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    set_name        character varying(200),
    variant_axes    text,
    layout          text,
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_component_set PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_component_set IS 'Studio 组件集（变体矩阵）';
CREATE INDEX IF NOT EXISTS idx_studio_component_set_project ON public.studio_component_set (project_id, del_flag);

CREATE TABLE IF NOT EXISTS public.studio_component (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    set_id          bigint,
    component_name  character varying(200),
    main_node_id    character varying(64),
    variant_values  text,
    prop_defs       text,
    description     character varying(1000),
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_component PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_component IS 'Studio 组件定义（主组件）';
CREATE INDEX IF NOT EXISTS idx_studio_component_project ON public.studio_component (project_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_component_set ON public.studio_component (set_id);

CREATE TABLE IF NOT EXISTS public.studio_token_collection (
    id              bigint                      NOT NULL,
    project_id      bigint                      NOT NULL,
    collection_name character varying(200),
    modes           text,
    tokens          text,
    is_readonly     character(1)                DEFAULT '0',
    create_by       character varying(64),
    create_time     timestamp(6) without time zone,
    update_by       character varying(64),
    update_time     timestamp(6) without time zone,
    del_flag        character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_token_collection PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_token_collection IS 'Studio Design Token 集合';
CREATE INDEX IF NOT EXISTS idx_studio_token_collection_project ON public.studio_token_collection (project_id, del_flag);
