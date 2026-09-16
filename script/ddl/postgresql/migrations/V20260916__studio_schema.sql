-- ============================================================
-- Studio 综合设计工具 建表脚本
-- 20260916-chenweihua
--
-- 说明：
--   1. 共 8 张 studio_* 表。节点数据以整页 JSON 快照存储（studio_page.content），
--      不建行级节点表 —— 编辑器是「整页读入 → 编辑 → 整页保存」模型，快照最契合，
--      且省去服务端树结构重组逻辑。
--   2. JSON 类字段统一用 text 而非 jsonb：本场景是整块读写，不依赖 PG 的 JSON 查询能力，
--      text 省掉 jsonb 的解析与 key 重排开销，且能直接用 MyBatis-Plus BaseMapper 自动映射，
--      无需为每张表注册 TypeHandler。
--   3. 审计字段与逻辑删除遵循项目统一约定（create_by/create_time/update_by/update_time/del_flag），
--      不使用外键约束（与既有表一致）。
--   4. 索引使用部分索引（WHERE del_flag='0'）：逻辑删除场景下索引体积更小、命中率更高。
-- ============================================================

-- 1. 项目（文档容器）
CREATE TABLE IF NOT EXISTS studio_project (
    id              BIGINT       PRIMARY KEY,
    project_name    VARCHAR(200) NOT NULL,
    project_type    VARCHAR(32)  NOT NULL DEFAULT 'design',
    description     VARCHAR(1000),
    canvas_width    INTEGER      NOT NULL DEFAULT 1440,
    canvas_height   INTEGER      NOT NULL DEFAULT 900,
    cover_url       VARCHAR(500),
    starred         CHAR(1)      NOT NULL DEFAULT '0',
    status          CHAR(1)      NOT NULL DEFAULT '0',
    revision        INTEGER      NOT NULL DEFAULT 0,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_project IS 'Studio 项目（文档容器）';
COMMENT ON COLUMN studio_project.project_type IS '项目类型：design 设计 / proto 原型 / whiteboard 白板';
COMMENT ON COLUMN studio_project.revision IS '乐观锁版本号，每次保存自增';
CREATE INDEX IF NOT EXISTS idx_studio_project_type    ON studio_project (project_type) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_project_updated ON studio_project (update_time DESC) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_project_starred ON studio_project (starred) WHERE del_flag = '0';

-- 2. 页面（含内容快照）
CREATE TABLE IF NOT EXISTS studio_page (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    page_name       VARCHAR(200) NOT NULL,
    sort_order      INTEGER      NOT NULL DEFAULT 0,
    width           INTEGER      NOT NULL DEFAULT 1440,
    height          INTEGER      NOT NULL DEFAULT 900,
    background      TEXT,
    content         TEXT,
    revision        INTEGER      NOT NULL DEFAULT 0,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_page IS 'Studio 页面，一页一行';
COMMENT ON COLUMN studio_page.background IS '画布背景配置 JSON：{type:"solid|linear|radial|image",stops:[],angle:0,imageUrl:""}';
COMMENT ON COLUMN studio_page.content IS '页面内容快照 JSON：{nodes:[],components:[],tokenCollections:[]}';
COMMENT ON COLUMN studio_page.revision IS '乐观锁版本号，编辑器保存时校验';
CREATE INDEX IF NOT EXISTS idx_studio_page_project ON studio_page (project_id, sort_order) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_page_updated ON studio_page (update_time DESC) WHERE del_flag = '0';

-- 3. 组件定义（主组件）
CREATE TABLE IF NOT EXISTS studio_component (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    set_id          BIGINT,
    component_name  VARCHAR(200) NOT NULL,
    main_node_id    VARCHAR(64)  NOT NULL,
    variant_values  TEXT,
    prop_defs       TEXT,
    description     VARCHAR(1000),
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_component IS 'Studio 组件定义（主组件）';
COMMENT ON COLUMN studio_component.main_node_id IS '主组件对应的画布节点 ID（字符串节点 ID，不是数据库主键）';
COMMENT ON COLUMN studio_component.variant_values IS '变体轴取值 JSON：{"Size":"M","State":"Hover"}';
COMMENT ON COLUMN studio_component.prop_defs IS '暴露给实例的属性定义 JSON 数组';
CREATE INDEX IF NOT EXISTS idx_studio_component_project ON studio_component (project_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_component_set     ON studio_component (set_id)     WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_component_node    ON studio_component (main_node_id) WHERE del_flag = '0';

-- 4. 组件集（变体矩阵容器）
CREATE TABLE IF NOT EXISTS studio_component_set (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    set_name        VARCHAR(200) NOT NULL,
    variant_axes    TEXT         NOT NULL,
    layout          TEXT,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_component_set IS 'Studio 组件集（变体矩阵容器）';
COMMENT ON COLUMN studio_component_set.variant_axes IS '变体轴定义 JSON：{"Size":["S","M","L"]}';
COMMENT ON COLUMN studio_component_set.layout IS '变体成员排列方式 JSON：{gap,pad}';
CREATE INDEX IF NOT EXISTS idx_studio_compset_project ON studio_component_set (project_id) WHERE del_flag = '0';

-- 5. 变量集合（Design Token）
CREATE TABLE IF NOT EXISTS studio_token_collection (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    collection_name VARCHAR(200) NOT NULL,
    modes           TEXT         NOT NULL,
    tokens          TEXT         NOT NULL,
    is_readonly     CHAR(1)      NOT NULL DEFAULT '0',
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_token_collection IS 'Studio 变量集合（Design Token）';
COMMENT ON COLUMN studio_token_collection.modes  IS '模式列表 JSON：[{"id":"m1","name":"Light"}]';
COMMENT ON COLUMN studio_token_collection.tokens IS '变量数组 JSON，值可为字面量或对其它变量的别名引用';
CREATE INDEX IF NOT EXISTS idx_studio_token_project ON studio_token_collection (project_id) WHERE del_flag = '0';

-- 6. 素材引用
CREATE TABLE IF NOT EXISTS studio_asset (
    id              BIGINT        PRIMARY KEY,
    project_id      BIGINT        NOT NULL,
    asset_name      VARCHAR(300),
    asset_type      VARCHAR(32)   NOT NULL DEFAULT 'image',
    file_url        VARCHAR(1000) NOT NULL,
    file_size       BIGINT,
    mime_type       VARCHAR(128),
    width           INTEGER,
    height          INTEGER,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)       NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_asset IS 'Studio 素材引用（文件本体走既有文件服务，本表只登记引用与元信息）';
COMMENT ON COLUMN studio_asset.asset_type IS '素材类型：image / video / font / other';
CREATE INDEX IF NOT EXISTS idx_studio_asset_project ON studio_asset (project_id, asset_type) WHERE del_flag = '0';

-- 7. 版本快照
CREATE TABLE IF NOT EXISTS studio_version (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    page_id         BIGINT,
    version_label   VARCHAR(200),
    snapshot        TEXT         NOT NULL,
    node_count      INTEGER      NOT NULL DEFAULT 0,
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_version IS 'Studio 版本历史快照（只增不改，无 update_by/update_time）';
COMMENT ON COLUMN studio_version.snapshot IS '快照内容 JSON';
CREATE INDEX IF NOT EXISTS idx_studio_version_project ON studio_version (project_id, create_time DESC) WHERE del_flag = '0';

-- 8. 评论
CREATE TABLE IF NOT EXISTS studio_comment (
    id              BIGINT       PRIMARY KEY,
    project_id      BIGINT       NOT NULL,
    page_id         BIGINT,
    node_id         VARCHAR(64),
    pos_x           NUMERIC(12,2),
    pos_y           NUMERIC(12,2),
    content         TEXT,
    parent_id       BIGINT,
    resolved        CHAR(1)      NOT NULL DEFAULT '0',
    create_by       VARCHAR(64),
    create_time     TIMESTAMP,
    update_by       VARCHAR(64),
    update_time     TIMESTAMP,
    del_flag        CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_comment IS 'Studio 评论（parent_id 自关联实现回复）';
COMMENT ON COLUMN studio_comment.node_id IS '绑定的节点 ID（可为空，表示纯坐标定位）';
COMMENT ON COLUMN studio_comment.resolved IS '是否已解决：0未解决 1已解决';
CREATE INDEX IF NOT EXISTS idx_studio_comment_project ON studio_comment (project_id, page_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_comment_parent  ON studio_comment (parent_id) WHERE del_flag = '0';
