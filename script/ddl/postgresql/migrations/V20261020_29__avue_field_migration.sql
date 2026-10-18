-- 20261003-chenweihua：G1 字段三步迁移的执行记录表 + 权限种子（计划 8.5/G1）
-- 背景：表单设计器发布链路只做增量 ADD COLUMN；已发布表单"改名/删字段/改类型"
--       造成的物理漂移无人处理。G1 用"新列+数据迁移+旧列归档下线"补齐这段，
--       旧列只 RENAME 归档（_arc_ 前缀）不 DROP，数据必须留在库里等回滚。
-- 记录表的存在理由：迁移改物理结构，执行前先把 forward/rollback SQL 落盘，
--       回滚只重放执行当时的 rollback_sql，绝不重新生成——防止"回滚脚本和执行脚本对不上"。
-- 约定：与 20261002_sys_icon_permissions.sql 同风格——幂等 + 事务包裹；
--       menu_id 取 9630-9631（9621-9629 已被 avue 既有权限占用，实测空闲）；超管 role_id=1 绑定。

BEGIN;

CREATE TABLE IF NOT EXISTS fe_avue_field_migration (
    id            bigint       NOT NULL,
    form_key      varchar(64)  NOT NULL,
    table_id      bigint       NOT NULL,
    table_name    varchar(64)  NOT NULL,
    form_version  integer,
    change_kind   varchar(16)  NOT NULL,
    old_field     varchar(64),
    new_field     varchar(64),
    old_column    varchar(64),
    new_column    varchar(64),
    old_type      varchar(32),
    new_type      varchar(32),
    forward_sql   text,
    rollback_sql  text,
    status        varchar(16)  NOT NULL DEFAULT 'pending',
    create_by     varchar(64),
    create_time   timestamp,
    executed_by   varchar(64),
    executed_at   timestamp,
    del_flag      char(1)      NOT NULL DEFAULT '0',
    CONSTRAINT pk_fe_avue_field_migration PRIMARY KEY (id)
);

COMMENT ON TABLE fe_avue_field_migration IS 'Avue 字段三步迁移执行记录：脚本先落盘后执行，回滚重放存档 SQL';
COMMENT ON COLUMN fe_avue_field_migration.change_kind IS 'rename=改名 drop=删字段（归档） type=改类型';
COMMENT ON COLUMN fe_avue_field_migration.status IS 'pending=待执行 done=已执行 rolled_back=已回滚';
COMMENT ON COLUMN fe_avue_field_migration.rollback_sql IS '回滚脚本（执行当时存档），一行一条语句';

CREATE INDEX IF NOT EXISTS idx_avue_migration_form
    ON fe_avue_field_migration (form_key, status) WHERE del_flag = '0';

-- 权限点：查询迁移计划/历史；执行与回滚共用一个写权限
INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9630, 'Avue迁移查询', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:migration:query', '#', 1, NOW(),
       'Avue 字段漂移检测与迁移历史查询', 110, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:migration:query');

INSERT INTO sys_menu (
    menu_id, menu_name, parent_id, path, component, is_frame, is_cache,
    menu_type, visible, status, perms, icon, create_by, create_time, remark, sort, del_flag, is_show
)
SELECT 9631, 'Avue迁移执行', 1, '', NULL, '1', '0',
       'F', '0', '0', 'avue:migration:execute', '#', 1, NOW(),
       'Avue 字段三步迁移的执行与回滚', 111, '0', 1
WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'avue:migration:execute');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, m.menu_id
FROM sys_menu m
WHERE m.menu_id BETWEEN 9630 AND 9631
  AND NOT EXISTS (SELECT 1 FROM sys_role_menu rm WHERE rm.role_id = 1 AND rm.menu_id = m.menu_id);

COMMIT;
