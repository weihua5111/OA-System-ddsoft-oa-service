-- 20260922
-- Studio 事件系统表结构：事件 + 变量（对齐 studio_ 域约定，PostgreSQL 18）
-- 主键为雪花 bigint（应用侧 IdType.ASSIGN_ID 生成）；大字段 text 整块读写；del_flag 逻辑删除；revision 乐观锁

CREATE TABLE IF NOT EXISTS public.studio_event (
    id            bigint                      NOT NULL,
    project_id    bigint                      NOT NULL,
    page_id       bigint                      NOT NULL,
    node_id       character varying(64)       NOT NULL DEFAULT '',
    scope         character varying(16)       NOT NULL,
    trigger       character varying(32)       NOT NULL,
    trigger_param character varying(64),
    actions       text,
    sort_no       integer                     DEFAULT 0,
    enabled       character(1)                DEFAULT '1',
    revision      integer                     DEFAULT 0,
    create_by     character varying(64),
    create_time   timestamp(6) without time zone,
    update_by     character varying(64),
    update_time   timestamp(6) without time zone,
    del_flag      character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_event PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_event IS 'Studio 事件（页面事件与组件事件；actions 存整条动作链 JSON 文本）';
COMMENT ON COLUMN public.studio_event.node_id IS '组件节点 ID；页面事件为空串';
COMMENT ON COLUMN public.studio_event.scope IS 'page：页面事件；component：组件事件';
COMMENT ON COLUMN public.studio_event.trigger IS '触发器枚举（click/pageLoad/custom 等）';
COMMENT ON COLUMN public.studio_event.trigger_param IS 'delay 毫秒数或键码等，可空';
COMMENT ON COLUMN public.studio_event.actions IS '该事件动作链 JSON（含条件递归分支），text 整块读写';
COMMENT ON COLUMN public.studio_event.sort_no IS '同一对象下多条事件的顺序';
COMMENT ON COLUMN public.studio_event.enabled IS '是否启用：1 启用 0 禁用';
COMMENT ON COLUMN public.studio_event.revision IS '乐观锁版本号';

CREATE TABLE IF NOT EXISTS public.studio_variable (
    id          bigint                      NOT NULL,
    project_id  bigint                      NOT NULL,
    page_id     bigint,
    scope       character varying(16)       NOT NULL,
    name        character varying(64)       NOT NULL,
    value       text,
    value_type  character varying(16)       NOT NULL,
    sort_no     integer                     DEFAULT 0,
    revision    integer                     DEFAULT 0,
    create_by   character varying(64),
    create_time timestamp(6) without time zone,
    update_by   character varying(64),
    update_time timestamp(6) without time zone,
    del_flag    character(1)                DEFAULT '0',
    CONSTRAINT pk_studio_variable PRIMARY KEY (id)
);

COMMENT ON TABLE public.studio_variable IS 'Studio 变量（全局/页面作用域；local 局部变量不落库）';
COMMENT ON COLUMN public.studio_variable.page_id IS '页面变量所属页；全局变量为 NULL';
COMMENT ON COLUMN public.studio_variable.scope IS 'global：全局变量；page：页面变量';
COMMENT ON COLUMN public.studio_variable.value_type IS 'text|number|boolean|color';
COMMENT ON COLUMN public.studio_variable.revision IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_studio_event_page    ON public.studio_event (page_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_event_node    ON public.studio_event (page_id, node_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_event_project ON public.studio_event (project_id, del_flag);

CREATE INDEX IF NOT EXISTS idx_studio_variable_scope ON public.studio_variable (project_id, scope, page_id, del_flag);
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_variable_global ON public.studio_variable (project_id, name) WHERE scope = 'global' AND del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_variable_page   ON public.studio_variable (project_id, page_id, name) WHERE scope = 'page' AND del_flag = '0';