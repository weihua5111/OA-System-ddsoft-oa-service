-- ============================================================
-- V20261217_01__frm_inst_id_drop_not_null_all.sql
-- 创建：2026-12-17  chenweihua
-- 库：PostgreSQL（RDS 实例）· schema：flowengine_oa_market_dev_2
--
-- 【背景】
-- 独立填报 / 超级表单新建实例走的是 bizKey 口径写物理表
-- （FormDataSaveService 先 bizData.remove("inst_id")，再 FormDataRepository.upsertByBizKey）。
-- 这条路没有流程实例，inst_id 必然是 NULL，所以数据表的 inst_id 列必须可空。
--
-- 【为什么还要再跑一次】
-- V20261013_23__frm_inst_id_nullable.sql 是硬编码 fd_1..fd_6 六张表的一次性脚本，
-- 之后新建的表单（如 fd_8）不在名单里；而建表模板
-- FormTableManagerService#generateCreateTableSql 当时也漏改，仍输出
-- "inst_id VARCHAR(64) NOT NULL" —— 于是每新建一张表单就复发一次
-- 「null value in column "inst_id" violates not-null constraint」
-- （2026-12-17 超级表单新建实例点确定，后台 INSERT INTO fe_frm_fd_8_v1 即此报错）。
-- 模板已同步改为可空，本脚本负责把库里已存在的表一次性放开。
--
-- 【做法】
-- 改成按 information_schema 动态遍历，凡 fe_frm_* 数据表上 inst_id 仍是 NOT NULL 的都放开：
-- 不再需要每新增一张表就补一段脚本。命中集合与后端判据
-- PlusTenantLineHandler#isFormDataTable 保持一致（fe_frm_ 前缀 + 元数据表黑名单）。
-- 脚本幂等：已放开（is_nullable=YES）的表不会被选中，重复执行只会输出 0 张。
--
-- 【不动什么】
-- 各表上 UNIQUE (inst_id, step_id) 约束保持原样：PG 里 NULL 彼此不相等，
-- 独立填报的行 inst_id 全为 NULL，不会互相撞这个约束，放开可空不会引入重复数据风险。
-- 流程路径的行仍带 inst_id，行为与放开前完全一致。
-- ============================================================

DO $$
DECLARE
    r         RECORD;
    v_altered INT := 0;
BEGIN
    FOR r IN
        SELECT c.table_name
          FROM information_schema.columns c
         WHERE c.table_schema = current_schema()
           -- 下划线是 LIKE 的通配符，必须转义，否则 fe_frmx 这类名字也会被扫到
           AND c.table_name LIKE 'fe\_frm\_%' ESCAPE '\'
           AND c.column_name = 'inst_id'
           AND c.is_nullable = 'NO'
           -- 元数据表黑名单，与 PlusTenantLineHandler.FRM_META_TABLE_PREFIXES 同一份名单
           AND c.table_name NOT IN (
               'fe_frm_physical_table', 'fe_frm_field_meta', 'fe_frm_sub_table',
               'fe_frm_ddl_log', 'fe_frm_migration_log', 'fe_frm_index_meta',
               'fe_frm_field_rename'
           )
         ORDER BY c.table_name
    LOOP
        EXECUTE format('ALTER TABLE %I ALTER COLUMN inst_id DROP NOT NULL', r.table_name);
        v_altered := v_altered + 1;
        RAISE NOTICE 'inst_id 已放开 NOT NULL: %', r.table_name;
    END LOOP;

    RAISE NOTICE '完成：本次共放开 % 张 fe_frm_* 数据表的 inst_id NOT NULL', v_altered;
END $$;

-- 验证（期望 0 行；执行前跑一次可看到待放开的表清单）
-- SELECT table_name, is_nullable
--   FROM information_schema.columns
--  WHERE table_schema = current_schema()
--    AND table_name LIKE 'fe\_frm\_%' ESCAPE '\'
--    AND column_name = 'inst_id'
--    AND is_nullable = 'NO'
--  ORDER BY table_name;
