-- 20261018-chenweihua 流程模块查询性能索引（补 Flyway 落地路径）
--
-- 为什么要重做这一个迁移：
--   同样内容的迁移早先是 flowengine-workflow-infrastructure/src/main/resources/db/migration/
--   下的 V20261015__wf_query_perf_indexes.sql，但 Flyway 的 locations 只配了
--   filesystem:script/ddl/postgresql/migrations（见 flowengine-server/src/main/resources/application.yml），
--   classpath 下的 db/migration/ 从来不在扫描范围内。也就是说那份脚本自 2026-10-15 起
--   就一直没被执行过 —— 审计报告里「已补索引」的说法与实际库状态是不符的。
--   本文件把同样的语句放进真正生效的目录，用新的版本号而不是沿用 V20261015，
--   是为了避免在已应用过更高版本迁移的环境里触发 Flyway 的 out-of-order 校验失败。
--
-- 索引列的取舍（沿用 20261015 的分析，结论仍然成立）：
--   idx_inst_info_status 用 (status, create_time) 复合而不是单列 status。
--   依据：InstInfoMapper#selectByStatus 的形状是
--       WHERE status = ? AND (del_flag = 0 OR del_flag IS NULL) ORDER BY create_time DESC LIMIT ? OFFSET ?
--   等值列在前、排序列在后，该索引可直接供这条查询做「定位 + 有序取数」，
--   同时以 status 前缀覆盖 countByCriteria 的等值统计；单列 status 反而要为排序再排一次。
--
--   idx_inst_info_starter_time 用 (starter, create_time)。单列 starter 索引只能定位，
--   排序列 create_time 用不上，命中行仍要全量排序，深分页随 offset 线性劣化。
--
-- 为什么用普通 CREATE INDEX 而不是 CONCURRENTLY：
--   Flyway 在事务里执行迁移，而 PostgreSQL 不允许 CREATE INDEX CONCURRENTLY 出现在事务中，
--   两者只能二选一。本文件走迁移以保证新环境自动获得索引（可追溯、可重放）；
--   生产库若表已很大，建议先用同等的 CONCURRENTLY 语句手工建好（IF NOT EXISTS 保证可重复执行），
--   本迁移再跑到时会因索引已存在而变成 no-op，从而避开建索引期间的写锁等待。
--
-- 影响面提示：三条语句都是 CREATE INDEX IF NOT EXISTS，重复执行安全。
--   但首次执行会在建索引期间持有 SHARE 锁阻塞该表写入，耗时随表规模增长，
--   建议在业务低峰或确认表规模可接受后再让应用启动触发本迁移。

CREATE INDEX IF NOT EXISTS idx_sign_task_id
    ON fe_wf_step_sign_user(task_id);

CREATE INDEX IF NOT EXISTS idx_inst_info_status
    ON fe_wf_inst_info(status, create_time);

CREATE INDEX IF NOT EXISTS idx_inst_info_starter_time
    ON fe_wf_inst_info(starter, create_time);

COMMENT ON INDEX idx_sign_task_id IS
    '审批热路径：按 Flowable task_id 定位待办。原迁移位于 db/migration/ 未被 Flyway 执行，20261018 补入生效目录';
COMMENT ON INDEX idx_inst_info_status IS
    '按状态筛选 + 按创建时间排序（统计与监控查询），20261018 补入生效目录';
COMMENT ON INDEX idx_inst_info_starter_time IS
    '按发起人过滤 + 按创建时间排序（我的申请/导出）。20261017-chenweihua 修复 CurrentUser 误用带前缀 loginId 的
     P0 之前，starter 恒以 ''sys_user:1001'' 形式匹配、命中 0 行，该过滤从未真正生效；修复后按裸 userId 精确匹配，
     本索引是这个过滤第一次真正生效后的必要支撑，缺失会导致列表与统计查询全表扫描 + 排序';
