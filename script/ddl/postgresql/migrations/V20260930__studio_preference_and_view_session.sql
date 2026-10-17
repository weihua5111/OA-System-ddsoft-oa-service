-- ============================================================
-- V20260930__studio_preference_and_view_session.sql
-- Studio 综合设计工具 后台数据持久化方案（文档 35）P0 迁移
-- 2026-09-30 chenweihua
--
-- 目的：
--   1. 新增用户偏好表，把主题/网格/吸附/面板宽度等此前落在 localStorage 的
--      本机偏好迁到后台，实现跨设备同步（文档 35 §3.1.1）。
--   2. 新增项目偏好表，承载项目内协作者共享的设置（文档 35 §3.1.2）。
--   3. 新增视口会话表，按 用户×项目×页面 记录平移/缩放，配合 localStorage
--      实现「刷新还原 + 跨设备同步」双路径（文档 35 §3.1.3）。
--   4. 补登 studio_event / studio_variable 正式 DDL：两表此前由运行时
--      API 建表缺口补齐（20260922_studio_event.sql 已在库），本次纳入
--      Flyway 版本管理；全部 IF NOT EXISTS，与现有结构幂等一致。
--
-- 约定（与既有 17 张 studio_* 表保持一致）：
--   主键为应用侧雪花 bigint（MyBatis-Plus IdType.ASSIGN_ID），不用 SERIAL；
--   JSON 类字段用 text 整块读写；del_flag 逻辑删除；部分索引 WHERE del_flag='0'。
-- ============================================================

-- 1. 用户偏好
CREATE TABLE IF NOT EXISTS studio_user_preference (
    id               BIGINT       PRIMARY KEY,
    user_id          BIGINT       NOT NULL,
    preference_key   VARCHAR(100) NOT NULL,
    preference_value TEXT         NOT NULL,
    create_by        VARCHAR(64),
    create_time      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    update_by        VARCHAR(64),
    update_time      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    del_flag         CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_user_preference IS 'Studio 用户偏好（设备无关，跨会话同步）';
COMMENT ON COLUMN studio_user_preference.preference_key   IS '偏好键：theme/grid/showGrid/snapToGuide/leftPanelWidth/rightPanelWidth/...';
COMMENT ON COLUMN studio_user_preference.preference_value IS '偏好值 JSON：{"mode":"dark"} 或简单字符串/数字';

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_pref_user_key ON studio_user_preference (user_id, preference_key) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_pref_user ON studio_user_preference (user_id) WHERE del_flag = '0';

-- 2. 项目偏好
CREATE TABLE IF NOT EXISTS studio_project_preference (
    id               BIGINT       PRIMARY KEY,
    project_id       BIGINT       NOT NULL,
    preference_key   VARCHAR(100) NOT NULL,
    preference_value TEXT         NOT NULL,
    create_by        VARCHAR(64),
    create_time      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    update_by        VARCHAR(64),
    update_time      TIMESTAMP    DEFAULT CURRENT_TIMESTAMP,
    del_flag         CHAR(1)      NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_project_preference IS 'Studio 项目级偏好（所有协作者共享）';
COMMENT ON COLUMN studio_project_preference.preference_key   IS '偏好键，与用户偏好同语义';
COMMENT ON COLUMN studio_project_preference.preference_value IS '偏好值 JSON';

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_proj_pref ON studio_project_preference (project_id, preference_key) WHERE del_flag = '0';

-- 3. 视口会话
CREATE TABLE IF NOT EXISTS studio_view_session (
    id          BIGINT        PRIMARY KEY,
    user_id     BIGINT        NOT NULL,
    project_id  BIGINT        NOT NULL,
    page_id     BIGINT        NOT NULL,
    view_x      NUMERIC(12,2) NOT NULL DEFAULT 0,
    view_y      NUMERIC(12,2) NOT NULL DEFAULT 0,
    view_zoom   NUMERIC(8,4)  NOT NULL DEFAULT 1,
    update_time TIMESTAMP     DEFAULT CURRENT_TIMESTAMP,
    del_flag    CHAR(1)       NOT NULL DEFAULT '0'
);
COMMENT ON TABLE  studio_view_session IS 'Studio 视口会话缓存（刷新后还原）';
COMMENT ON COLUMN studio_view_session.view_x    IS '视口平移 X（世界坐标）';
COMMENT ON COLUMN studio_view_session.view_y    IS '视口平移 Y（世界坐标）';
COMMENT ON COLUMN studio_view_session.view_zoom IS '视口缩放比，1 为 100%';

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_view_session ON studio_view_session (user_id, project_id, page_id) WHERE del_flag = '0';
CREATE INDEX IF NOT EXISTS idx_studio_view_project ON studio_view_session (project_id) WHERE del_flag = '0';

-- 4. 事件正式 DDL（幂等补登：20260922 已在库，此处纳入 Flyway 版本管理）
CREATE TABLE IF NOT EXISTS studio_event (
    id            BIGINT       PRIMARY KEY,
    project_id    BIGINT       NOT NULL,
    page_id       BIGINT       NOT NULL,
    node_id       VARCHAR(64)  NOT NULL DEFAULT '',
    scope         VARCHAR(16)  NOT NULL,
    trigger       VARCHAR(32)  NOT NULL,
    trigger_param VARCHAR(64),
    actions       TEXT,
    sort_no       INTEGER      DEFAULT 0,
    enabled       CHAR(1)      DEFAULT '1',
    revision      INTEGER      DEFAULT 0,
    create_by     VARCHAR(64),
    create_time   TIMESTAMP,
    update_by     VARCHAR(64),
    update_time   TIMESTAMP,
    del_flag      CHAR(1)      DEFAULT '0'
);
COMMENT ON TABLE  studio_event IS 'Studio 事件（页面事件与组件事件；actions 存整条动作链 JSON 文本）';
COMMENT ON COLUMN studio_event.node_id IS '组件节点 ID；页面事件为空串';
COMMENT ON COLUMN studio_event.scope IS 'page：页面事件；component：组件事件';
COMMENT ON COLUMN studio_event.trigger IS '触发器枚举（click/pageLoad/custom 等）';
COMMENT ON COLUMN studio_event.trigger_param IS 'delay 毫秒数或键码等，可空';
COMMENT ON COLUMN studio_event.sort_no IS '同一对象下多条事件的顺序';
COMMENT ON COLUMN studio_event.revision IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_studio_event_page    ON studio_event (page_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_event_node    ON studio_event (page_id, node_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_studio_event_project ON studio_event (project_id, del_flag);

-- 5. 变量正式 DDL（幂等补登）
CREATE TABLE IF NOT EXISTS studio_variable (
    id          BIGINT       PRIMARY KEY,
    project_id  BIGINT       NOT NULL,
    page_id     BIGINT,
    scope       VARCHAR(16)  NOT NULL,
    name        VARCHAR(64)  NOT NULL,
    value       TEXT,
    value_type  VARCHAR(16)  NOT NULL,
    sort_no     INTEGER      DEFAULT 0,
    revision    INTEGER      DEFAULT 0,
    create_by   VARCHAR(64),
    create_time TIMESTAMP,
    update_by   VARCHAR(64),
    update_time TIMESTAMP,
    del_flag    CHAR(1)      DEFAULT '0'
);
COMMENT ON TABLE  studio_variable IS 'Studio 变量（全局/页面作用域；local 局部变量不落库）';
COMMENT ON COLUMN studio_variable.page_id IS '页面变量所属页；全局变量为 NULL';
COMMENT ON COLUMN studio_variable.scope IS 'global：全局变量；page：页面变量';
COMMENT ON COLUMN studio_variable.value_type IS 'text|number|boolean|color';
COMMENT ON COLUMN studio_variable.revision IS '乐观锁版本号';

CREATE INDEX IF NOT EXISTS idx_studio_variable_scope ON studio_variable (project_id, scope, page_id, del_flag);
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_variable_global ON studio_variable (project_id, name) WHERE scope = 'global' AND del_flag = '0';
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_variable_page   ON studio_variable (project_id, page_id, name) WHERE scope = 'page' AND del_flag = '0';