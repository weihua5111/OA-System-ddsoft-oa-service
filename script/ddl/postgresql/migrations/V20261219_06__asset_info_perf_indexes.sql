-- ============================================================================
-- 台账高频查询补索引（V20261219_06）
-- 20261219-chenweihua
--
-- 【为什么】台账分页默认按 create_time DESC 排序（AssetInfoRepositoryImpl.buildWrapper
--   的 orderByDesc(createTime)），但 fe_asset_info 现有索引没有任何以 create_time 结尾的，
--   PG 只能对筛选结果集做额外排序（filesort）；数据量大时是全批排序节点。
--   criticality 也是常用筛选维度，当前只能靠 idx_asset_tenant 兜底后回表过滤。
--
-- 【为什么单独开迁移】V20261219_01 已可能被应用，不能改动已入库的迁移脚本；
--   索引属增量 DDL，用新版本号追加，Flyway 按序执行。
--
-- 【幂等】CREATE INDEX IF NOT EXISTS + 部分索引 WHERE del_flag='0'，
--   与既有索引同约定；重跑不重复、不锁已删除行。
-- ============================================================================

-- 默认排序路径：tenant + del_flag 过滤后按 create_time 倒序，索引有序扫描免排序。
CREATE INDEX IF NOT EXISTS idx_asset_tenant_ct
    ON fe_asset_info (tenant_id, create_time DESC)
    WHERE del_flag = '0';

-- 关键度筛选：与 status/criticality 类筛选对齐，避免回表过滤。
CREATE INDEX IF NOT EXISTS idx_asset_criticality
    ON fe_asset_info (tenant_id, criticality)
    WHERE del_flag = '0';
