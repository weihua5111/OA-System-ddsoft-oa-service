-- 部门扩展字段：分管领导 / 部门文员（2026-11-30）
--
-- 背景：部门管理页支持配置「分管领导」「部门文员」，字段落在 sys_dept.deputy_leader / clerk，
--       代码侧 SysDeptExtendMapper 显式 SELECT 这两列。历史上只在开发库手工加过列，
--       Flyway 链里一直没有对应迁移 ⇒ 新环境（旧 dump + Flyway 增量）启动后部门管理必报
--       「字段 "deputy_leader" 不存在」。
--
-- 幂等：ADD COLUMN IF NOT EXISTS，重放安全。
-- 事务：不写 BEGIN/COMMIT —— Flyway 自动为每个 migration 包事务。
-- 类型：与线上库一致 varchar(500)，存用户 ID 的 JSON 数组（如 "[3]"），不是 bigint。

DO $$
BEGIN
    IF to_regclass('public.sys_dept') IS NULL THEN
        RAISE NOTICE 'sys_dept 不存在，跳过部门扩展字段迁移';
        RETURN;
    END IF;

    ALTER TABLE sys_dept ADD COLUMN IF NOT EXISTS deputy_leader varchar(500);
    ALTER TABLE sys_dept ADD COLUMN IF NOT EXISTS clerk varchar(500);

    COMMENT ON COLUMN sys_dept.deputy_leader IS '部门副负责人(用户ID JSON数组)';
    COMMENT ON COLUMN sys_dept.clerk IS '部门文员(用户ID JSON数组)';
END $$;
