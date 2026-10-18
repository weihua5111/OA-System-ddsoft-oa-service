-- 为 10 张预约运行/明细表补齐 6 个审计列
-- 20261009-chenweihua
-- 背景：手册 §0.4 要求所有业务表带 tenant_id 与 6 个审计列
--   （create_by/create_time/update_by/update_time/del_flag/tenant_id）。
--   tenant_id 已由 TenantColumnBootstrap 启动时 ALTER 补齐，但另5 个审计列
--   没有任何机制兜底，只能靠本脚本补。
--
-- 涉及的 10 张表（按缺 create_by 精确筛出，与审计报告 §7-11 一致）：
--   fe_rsv_access_log / fe_rsv_flow_step / fe_rsv_order_change / fe_rsv_order_confirm
--   fe_rsv_order_dispatch / fe_rsv_order_resource / fe_rsv_order_slot
--   fe_rsv_order_trace / fe_rsv_resource_tag / fe_rsv_stat_snapshot
--
-- 为什么 del_flag 给 DEFAULT '0' 而不是 nullable：
--   与 fe_rsv_service 等合规表的列定义保持一致（character NOT NULL DEFAULT '0'），
--   避免同一套代码里出现两种软删标记口径——查询条件 del_flag = '0' 在 NULL 行上不成立，
--   nullable 会让「补了列但没赋值」的行凭空查不出来。
--
-- 为什么历史行不补值：
--   create_time 等列可空，历史行留空即表示「建表时没有该信息」，
--   补一个假的当前时间比留空更坏——会把上线时间点误当成业务发生时间。
--
-- 幂等：全部 ADD COLUMN IF NOT EXISTS，可重复执行。
-- 加索引：只给 del_flag 建单列索引会显著拖慢写入，且这 10 张表目前都随主键或
--   业务键检索（如 order_id），没有「全表扫未删除行」的场景，故不建索引。

-- fe_rsv_access_log
ALTER TABLE fe_rsv_access_log ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_access_log ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_access_log ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_access_log ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_access_log ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_flow_step
ALTER TABLE fe_rsv_flow_step ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_flow_step ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_flow_step ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_flow_step ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_flow_step ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_change
ALTER TABLE fe_rsv_order_change ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_change ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_change ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_change ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_change ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_confirm
ALTER TABLE fe_rsv_order_confirm ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_confirm ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_confirm ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_confirm ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_confirm ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_dispatch
ALTER TABLE fe_rsv_order_dispatch ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_dispatch ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_dispatch ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_dispatch ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_dispatch ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_resource
ALTER TABLE fe_rsv_order_resource ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_resource ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_resource ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_resource ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_resource ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_slot
ALTER TABLE fe_rsv_order_slot ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_slot ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_slot ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_slot ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_slot ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_order_trace
ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_order_trace ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_resource_tag
ALTER TABLE fe_rsv_resource_tag ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_resource_tag ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_resource_tag ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_resource_tag ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_resource_tag ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- fe_rsv_stat_snapshot
ALTER TABLE fe_rsv_stat_snapshot ADD COLUMN IF NOT EXISTS create_by bigint;
ALTER TABLE fe_rsv_stat_snapshot ADD COLUMN IF NOT EXISTS create_time timestamp;
ALTER TABLE fe_rsv_stat_snapshot ADD COLUMN IF NOT EXISTS update_by bigint;
ALTER TABLE fe_rsv_stat_snapshot ADD COLUMN IF NOT EXISTS update_time timestamp;
ALTER TABLE fe_rsv_stat_snapshot ADD COLUMN IF NOT EXISTS del_flag char(1) NOT NULL DEFAULT '0';

-- tenant_id：手册 §0.4 要求预约表带租户列。
-- 运行期由 TenantColumnBootstrap 启动时 ALTER 补齐，但 DDL 本身不含这一列，
-- 意味着「只执行建表脚本、不启动应用」的部署（初始化新库、跑数据校验）拿不到租户列。
-- 这里用 DO 块一次性补齐所有 fe_rsv_ 表，避免依赖应用启动顺序。
-- 列定义与 TenantColumnBootstrap#COLUMN_DEF 保持一致（VARCHAR(20) NOT NULL DEFAULT '000000'），
-- 两处若不一致会出现「启动补的和脚本补的类型不同」，反而更糟。
DO $$
DECLARE
    t text;
BEGIN
    FOR t IN
        SELECT c.relname
        FROM pg_class c
        JOIN pg_namespace n ON n.oid = c.relnamespace
        WHERE c.relkind = 'r'
          AND n.nspname = 'public'
          AND c.relname LIKE 'fe\_rsv\_%' ESCAPE '\'
    LOOP
        EXECUTE format('ALTER TABLE %I ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(20) NOT NULL DEFAULT %L',
                       t, '000000');
    END LOOP;
END $$;
