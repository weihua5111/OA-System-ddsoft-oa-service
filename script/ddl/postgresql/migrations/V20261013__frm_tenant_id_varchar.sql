-- =============================================================================
-- V20261013__frm_tenant_id_varchar.sql
--
-- 目的：把表单动态物理表的 tenant_id 从 BIGINT 统一成 VARCHAR(20)
--
-- 背景（2026-10-13）：
--   FormTableManagerService.generateCreateTableSql() 建表模板写的是
--       tenant_id BIGINT NOT NULL DEFAULT 0
--   而全库700+ 张表（含 fe_frm_physical_table / fe_frm_field_meta 等元数据表）
--   统一是
--       tenant_id VARCHAR(20) NOT NULL DEFAULT '000000'
--   当前动态表读写全走 JdbcTemplate 绕开了 MyBatis-Plus 租户拦截器链，
--   所以类型不一致一直没暴露。一旦动态表进入 MP 视野（@TableName 或 BaseEntity），
--   拦截器会注入 StringValue('000000')，PG 立刻报
--       invalid input syntax for type bigint: "000000"
--
-- 幂等性：
--   - 判断 varchar 用 a.atttypid <> 1043。
--     ⚠ 1043 才是 varchar 的 pg_type OID，25 是 text。这个数字写错会让已经是
--       varchar(20) 的表（fe_frm_ddl_log 等 5 张元数据表）被误判为待迁移，
--       然后 USING 'xxx'::varchar 撞上「操作符不存在: character varying = integer」。
--     用 format_type() 做精确判断更稳（见下方 WHERE），OID 仅作快筛。
--   - 已改过的表直接跳过
--   - 数据为 0 的表用 ALTER ... TYPE 瞬时完成，不产生全表重写
--   - 存量非 0 值的表走 USING，把数字转成文本
--
-- 影响面（执行前实测）：
--   fe_frm_fd_1_v1 ~ fe_frm_fd_6_v1 共 6 张表，全部 0 行
-- =============================================================================

DO $$
DECLARE
    r        RECORD;
    v_cnt    BIGINT;
    v_sql    TEXT;
BEGIN
    -- 1) 找出所有 fe_frm_ 开头的表里tenant_id 不是 varchar 的
    FOR r IN
        SELECT c.relname AS tbl
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'tenant_id'
        WHERE n.nspname = 'public'
          AND c.relkind = 'r'
          AND c.relname LIKE 'fe_frm%'
          AND a.attnum > 0
          AND NOT a.attisdropped
          AND a.atttypid <> 1043        -- 1043 = varchar；25 是 text，别用错
          AND format_type(a.atttypid, a.atttypmod) NOT LIKE 'character varying%'
    LOOP
        EXECUTE 'SELECT count(*) FROM ' || quote_ident(r.tbl) INTO v_cnt;

        -- 2) 默认值：0 → '000000'，保证与元数据表一致
        v_sql := 'ALTER TABLE ' || quote_ident(r.tbl) || ' ALTER COLUMN tenant_id TYPE VARCHAR(20)';

        IF v_cnt = 0 THEN
            -- 空表：无 USING 子句，PG 直接改元数据，瞬时完成
            v_sql := v_sql || ' USING ''000000''::varchar';
        ELSE
            -- 有数据：把 bigint 值转成文本；0 归一为 '000000' 以对齐默认租户
            v_sql := v_sql || ' USING CASE WHEN tenant_id = 0 THEN ''000000'' ELSE tenant_id::text END';
        END IF;

        EXECUTE v_sql;

        -- 3) 恢复 NOT NULL + 默认值
        EXECUTE 'ALTER TABLE ' || quote_ident(r.tbl) || ' ALTER COLUMN tenant_id SET DEFAULT ''000000''';
        EXECUTE 'ALTER TABLE ' || quote_ident(r.tbl) || ' ALTER COLUMN tenant_id SET NOT NULL';

        RAISE NOTICE '[V20261013] tenant_id 已改varchar(20): % (存量行数=%)', r.tbl, v_cnt;
    END LOOP;

    IF NOT FOUND THEN
        RAISE NOTICE '[V20261013] 所有 fe_frm_* 表tenant_id 已是 varchar(20)，无需迁移';
    END IF;
END $$;

-- ----------------------------------------------------------------------------
-- 校验（迁移后手工执行确认，应返回 0 行）
-- SELECT c.relname, t.typname
--   FROM pg_class c
--   JOIN pg_namespace n ON n.oid = c.relnamespace
--   JOIN pg_attribute a ON a.attrelid = c.oid AND a.attname = 'tenant_id'
--   JOIN pg_type t ON t.oid = a.atttypid
--  WHERE n.nspname = 'public' AND c.relname LIKE 'fe_frm%'
--    AND t.typname <> 'varchar';
-- ----------------------------------------------------------------------------