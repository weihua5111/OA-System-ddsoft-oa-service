-- =============================================================================
-- 20260730-陈伟华-FIX：Flowable 8.0 在 database-schema-update=none 模式下不会自动
-- seed ACT_GE_PROPERTY.next.dbid，导致首次部署流程时 DbIdGenerator.getNewBlock()
-- 抛 NullPointerException（Cannot invoke "PropertyEntity.getValue()"）。
--
-- 本迁移做幂等补种：
--   1) 表不存在时直接退出（Flyway 上一条迁移应该已建表，无需在此处理）。
--   2) next.dbid 不存在 → INSERT value=1。
--   3) next.dbid 已存在 → DO NOTHING，绝不覆盖递增中的 ID block，避免分配冲突。
--
-- 注：表名 act_ge_property 无引号，PostgreSQL 默认是 lowercase，等同于 public.act_ge_property。
-- =============================================================================

DO $$
BEGIN
    IF to_regclass('public.act_ge_property') IS NULL THEN
        RAISE NOTICE 'act_ge_property 表不存在，跳过 seed（请先执行流程建表 SQL）';
        RETURN;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM act_ge_property WHERE name_ = 'next.dbid'
    ) THEN
        INSERT INTO act_ge_property (name_, value_, rev_)
        VALUES ('next.dbid', '1', 1);
        RAISE NOTICE '已 seed next.dbid=1';
    ELSE
        RAISE NOTICE 'next.dbid 已存在，跳过';
    END IF;
END $$;
