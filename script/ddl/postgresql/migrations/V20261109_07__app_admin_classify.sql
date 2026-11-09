-- ============================================================================
-- /app-admin 应用分类独立表 sys_app_admin_classify
--
-- 背景：
--   /app-admin 与 /app-classify 的应用分类此前共用 sys_app_classify 一张表、
--   共用 /sys/appClassify/* 接口。两个页面的字段模型并不一致：/app-classify 用
--   name/code/status/remark 等新字段并承担信息栏目、表单分类、流程分类的数据源，
--   /app-admin 沿用旧 jees 的 groupName/isShow/briefIntroduction 等字段；共用导致
--   /app-admin 表单里近 20 个可填字段无处落库，且任一侧改动都会影响另一侧。
--   本脚本把 /app-admin 的分类拆成独立表，配套独立的 /sys/appAdminClassify/* CRUD。
--
-- 依赖：基线表 sys_app_classify（仅用于一次性存量迁移，迁移后两表不再同步）。
-- 被依赖：org.flowengine.admin.domain.model.business.entity.AppAdminClassifyEntity
--
-- 约束：
--   1. 迁移必须沿用原 id。应用主表 fe_app.app_group 存的是分类 ID 串，重新发号会让
--      存量应用全部丢失分组，因此用 INSERT ... SELECT ... ON CONFLICT (id) DO NOTHING
--      按原 id 复制，且只复制未逻辑删除的记录。
--   2. 业务列一律 NOT NULL DEFAULT ''：MyBatis-Plus 全局 updateStrategy=NOT_NULL，
--      实体里为 null 的列会被 UPDATE 省略，导致「清空图片/清空简介」静默失效。
--   3. 这是快照式迁移，不是视图或同步：此后 /app-admin 只读写新表，
--      /app-classify 继续读写 sys_app_classify，两侧互不影响。
--   4. 幂等：建表/建索引 IF NOT EXISTS，存量迁移按主键冲突跳过，手工重跑不改变结果。
-- ============================================================================

CREATE TABLE IF NOT EXISTS public.sys_app_admin_classify
(
    id                         BIGINT       NOT NULL,
    -- 层级与基础信息（对应 /app-admin 新建分类弹窗的字段）
    parent_id                  BIGINT       NOT NULL DEFAULT 0,
    parent_ids                 VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    group_name                 VARCHAR(200) NOT NULL DEFAULT ''::character varying,
    title                      VARCHAR(200) NOT NULL DEFAULT ''::character varying,
    classify_code              VARCHAR(100) NOT NULL DEFAULT ''::character varying,
    sort                       INTEGER      NOT NULL DEFAULT 1,
    -- 显示开关
    is_show                    CHAR(1)      NOT NULL DEFAULT '1',
    show_in_apps               CHAR(1)      NOT NULL DEFAULT '0',
    pc_show                    CHAR(1)      NOT NULL DEFAULT '1',
    app_show                   CHAR(1)      NOT NULL DEFAULT '1',
    topping                    CHAR(1)      NOT NULL DEFAULT '0',
    -- 展示配置
    list_style                 VARCHAR(100) NOT NULL DEFAULT ''::character varying,
    todo_range                 VARCHAR(100) NOT NULL DEFAULT ''::character varying,
    brief_introduction         TEXT         NOT NULL DEFAULT ''::text,
    title_colour               VARCHAR(50)  NOT NULL DEFAULT ''::character varying,
    brief_introduction_colour  VARCHAR(50)  NOT NULL DEFAULT ''::character varying,
    agency_work                VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    work_done                  VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    reserve_one                VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    reserve_two                VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    reserve_tre                VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    icon                       VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    web_icon                   VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    background_image           VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    background_color           VARCHAR(50)  NOT NULL DEFAULT ''::character varying,
    show_img                   VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    menu_css                   VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    navigation_css             VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    group_parameter            VARCHAR(500) NOT NULL DEFAULT ''::character varying,
    -- 兼容字段：迁移自旧表，便于后续按业务类型/状态检索
    type                       VARCHAR(50)  NOT NULL DEFAULT ''::character varying,
    business_type              VARCHAR(50)  NOT NULL DEFAULT ''::character varying,
    status                     INTEGER      NOT NULL DEFAULT 0,
    remark                     VARCHAR(1000) NOT NULL DEFAULT ''::character varying,
    -- 通用字段
    tenant_id                  BIGINT,
    create_by                  VARCHAR(64)  NOT NULL DEFAULT ''::character varying,
    create_time                TIMESTAMP,
    update_by                  VARCHAR(64)  NOT NULL DEFAULT ''::character varying,
    update_time                TIMESTAMP,
    del_flag                   CHAR(1)      NOT NULL DEFAULT '0',
    CONSTRAINT pk_sys_app_admin_classify PRIMARY KEY (id)
);

COMMENT ON TABLE public.sys_app_admin_classify IS '应用管理（/app-admin）独立应用分类表，与 /app-classify 的 sys_app_classify 互不影响';
COMMENT ON COLUMN public.sys_app_admin_classify.id IS '雪花ID；存量迁移沿用 sys_app_classify.id，保证 fe_app.app_group 引用不失效';
COMMENT ON COLUMN public.sys_app_admin_classify.parent_id IS '上级分类ID，0 表示一级';
COMMENT ON COLUMN public.sys_app_admin_classify.parent_ids IS '上级分类ID串（表单「上级分类」手填值）';
COMMENT ON COLUMN public.sys_app_admin_classify.group_name IS '分类名称（表单 groupName）';
COMMENT ON COLUMN public.sys_app_admin_classify.classify_code IS '分类编码；新建为空时由后端生成';
COMMENT ON COLUMN public.sys_app_admin_classify.is_show IS '是否显示：1-显示，0-隐藏（表单 isShow）';
COMMENT ON COLUMN public.sys_app_admin_classify.show_in_apps IS '应用页面显示：1-显示，0-不显示';
COMMENT ON COLUMN public.sys_app_admin_classify.pc_show IS 'PC显示开关';
COMMENT ON COLUMN public.sys_app_admin_classify.app_show IS 'APP显示开关';
COMMENT ON COLUMN public.sys_app_admin_classify.topping IS '置顶开关';
COMMENT ON COLUMN public.sys_app_admin_classify.todo_range IS '待办范围（表单 range，列名避开 PG 的 range 类型名）';
COMMENT ON COLUMN public.sys_app_admin_classify.brief_introduction IS '分类简介（表单 briefIntroduction）';
COMMENT ON COLUMN public.sys_app_admin_classify.icon IS '分类图标资源路径';
COMMENT ON COLUMN public.sys_app_admin_classify.web_icon IS 'PC图标资源路径';
COMMENT ON COLUMN public.sys_app_admin_classify.background_image IS '背景图片资源路径';
COMMENT ON COLUMN public.sys_app_admin_classify.background_color IS '背景色；迁移自旧表 background_color';
COMMENT ON COLUMN public.sys_app_admin_classify.show_img IS '展示图资源路径';
COMMENT ON COLUMN public.sys_app_admin_classify.group_parameter IS '分组参数';
COMMENT ON COLUMN public.sys_app_admin_classify.status IS '状态：0-正常，1-停用（沿用 sys_normal_disable 口径）';
COMMENT ON COLUMN public.sys_app_admin_classify.del_flag IS '逻辑删除：0-未删除，1-已删除';

CREATE INDEX IF NOT EXISTS idx_app_admin_classify_parent
    ON public.sys_app_admin_classify (parent_id, sort);
CREATE INDEX IF NOT EXISTS idx_app_admin_classify_del_flag
    ON public.sys_app_admin_classify (del_flag, sort);

-- 存量分类一次性快照。DO 块保证在尚未建基线表的环境里也不至于让整个迁移失败。
DO $$
BEGIN
    IF to_regclass('public.sys_app_classify') IS NOT NULL THEN
        INSERT INTO public.sys_app_admin_classify (
            id, parent_id, group_name, classify_code, sort, icon,
            background_color, is_show, show_in_apps, status,
            brief_introduction, type, business_type,
            tenant_id, create_by, create_time, update_by, update_time, del_flag
        )
        SELECT
            s.id,
            COALESCE(s.parent_id, 0),
            COALESCE(s.name, ''),
            COALESCE(s.code, ''),
            COALESCE(s.sort, 1),
            COALESCE(s.icon, ''),
            COALESCE(s.background_color, ''),
            CASE WHEN btrim(COALESCE(s.is_show, '')) IN ('0', '1') THEN btrim(s.is_show) ELSE '1' END,
            CASE WHEN btrim(COALESCE(s.show_in_apps, '')) = '1' THEN '1' ELSE '0' END,
            COALESCE(s.status, 0),
            COALESCE(s.remark, ''),
            COALESCE(s.type, ''),
            COALESCE(s.business_type, ''),
            s.tenant_id,
            COALESCE(s.create_by, ''),
            s.create_time,
            COALESCE(s.update_by, ''),
            s.update_time,
            '0'
        FROM public.sys_app_classify s
        WHERE COALESCE(btrim(s.del_flag), '0') = '0'
        ON CONFLICT (id) DO NOTHING;
    END IF;
END $$;
