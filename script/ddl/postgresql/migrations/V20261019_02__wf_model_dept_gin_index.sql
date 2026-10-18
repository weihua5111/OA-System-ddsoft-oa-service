-- 20261019-chenweihua 让 fe_wf_model.dept 的逗号分隔多值可被索引
--
-- 问题：dept 列存的是逗号分隔的部门ID多选（实测值 '103,104,105,106' / '104'），
--   这种形态在普通 B-tree 里无法定位——'104,105' 里也包含 '104'，
--   但 WHERE dept = '104' 匹配不上，LIKE '%,104,%' 又用不上索引且要全表扫描。
--
-- 为什么建 GIN 表达式索引而不是拆关联表：
--   20261019 审计确认：全仓**没有任何查询在用 dept**。逐个 WHERE 条件核对过
--   WorkflowModelMapper 的 7 个 @Select 与 WorkflowModelMapper.xml / ModelMapper.xml 的 5 条 SQL，
--   dept 只出现在 WorkflowModelRepositoryAdapter 的读写映射（:270 / :333）与各 SELECT 的列清单里，
--   从未出现在过滤条件中。
--   在这种情况下拆 fe_wf_model_dept 关联表，要新增 PO、Mapper、写穿逻辑与回填脚本（约 150 行），
--   换来的结构**当前一行查询都读不到**，却先引入了写穿丢数据、回填不全等新的失败面。
--   这与本项目"禁占位代码、最小范围、存量不追溯"的约定相反，因此本迁移只解决
--   "无法索引"这个已确认的缺陷本身：让它在真正有人写这条查询的那天，索引已经就位。
--
-- 索引用法（当前无调用方，留此注释供后续开发直接照抄）：
--   WHERE string_to_array(dept, ',') @> ARRAY['104']::text[]
--
-- 为什么用 CONCURRENTLY 不行：Flyway 在事务里执行迁移，PG 不允许
--   CREATE INDEX CONCURRENTLY 出现在事务中，两者只能二选一。
--   生产库若 fe_wf_model 已很大，可先用下方同等的 CONCURRENTLY 语句手工建好
--   （IF NOT EXISTS 保证可重复执行），本迁移再跑到时会因索引已存在而变成 no-op。
--
-- 表达式可建索引的前提是 IMMUTABLE：string_to_array(text, text) 是 IMMUTABLE，满足。
--   dept 为 NULL 时表达式结果为 NULL，GIN 索引不收录 NULL 行 —— 正是期望行为
--   （未选部门的模型不该被任何 dept 过滤命中）。
--
-- 当前 fe_wf_model 仅 4 行，建索引耗时可忽略，不存在写锁长时间阻塞的问题。

CREATE INDEX IF NOT EXISTS idx_model_dept_gin
    ON fe_wf_model USING gin (string_to_array(dept, ','));

COMMENT ON INDEX idx_model_dept_gin IS
    '逗号分隔的多部门ID多值索引。查询写法：WHERE string_to_array(dept, '','') @> ARRAY[''104'']::text[]。'
    '20261019-chenweihua 补：dept 此前无法索引；当时全仓无查询使用该列，故只加索引不拆关联表';
