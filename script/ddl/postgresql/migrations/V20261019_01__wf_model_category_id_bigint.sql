-- 20261019-chenweihua fe_wf_model.category_id 由 varchar 迁移为 bigint
--
-- 为什么要迁：
--   fe_wf_category 有两个容易混淆的列：
--       id          bigint        主键（1/2/3/4 与雪花 ID 2065033820499853313 ...）
--       category_id character varying  业务 UUID（default/approval/6dd7226e...）
--   fe_wf_model.category_id 实际存的是**主键 id**（库上 4 行分别是 '1' 和 '4'），
--   却声明成 varchar(64)。由此产生三个真实问题：
--     1) 无法与 fe_wf_category.id 做等值 JOIN / 建外键，必须每处 CAST；
--     2) '1'、' 1'、'01' 是三个互不相同的字符串，同一个分类在库里可以分裂成多行；
--     3) 字典序排序，category_id > 9 时 '10' < '9'。
--
--   连带还暴露出一个已经在线上生效的 bug：
--     FlowModelApplicationService / ModelDesignApplicationService / ProcessDefinitionApplicationService
--     原先用 categoryRepository.findByCategoryId(...) 去查分类名，而该方法查的是
--     fe_wf_category.category_id（业务 UUID 列），与模型里存的主键值不同源 → 永远查不到，
--     列表「业务分类」列空白。类型收敛后这些调用点统一改为按主键查，bug 一并修复。
--
-- 为什么迁移用 USING NULLIF(btrim(...))::bigint 而不是直接 ::bigint：
--   直接 ::bigint 遇到空串 '' 或带空格的 ' 1' 会抛 invalid input syntax for type bigint，
--   整个迁移回滚。NULLIF(btrim(x),'') 把空串归一成 NULL，btrim 兜住历史脏空格，
--   非数字的真实脏值仍然报错——宁可迁移失败也不要静默写坏数据。
--
-- 幂等性：PostgreSQL 的 ALTER COLUMN ... TYPE 在已是目标类型时是 no-op，
--   重复执行安全；本文件因此不需要 IF EXISTS 判断。
--
-- 影响面：
--   ALTER TABLE 会重写整张表（PG 对多数 ALTER TYPE 走全表重写）并持有 ACCESS EXCLUSIVE 锁，
--   fe_wf_model 当前仅 4 行，耗时可忽略；但生产库若该表已很大，
--   建议先手工执行同样的语句并确认耗时，再让应用启动触发本迁移。
--
-- 上线顺序：必须**先部署后端（Long 类型）再跑本迁移**。
--   反序（先改库、代码还是 String）时，PostgreSQL JDBC 会以 varchar 类型发送参数，
--   直接报 "column category_id is of type bigint but expression is of type character varying"。

ALTER TABLE fe_wf_model
    ALTER COLUMN category_id TYPE bigint USING NULLIF(btrim(category_id), '')::bigint;

COMMENT ON COLUMN fe_wf_model.category_id IS
    '业务分类ID，指向 fe_wf_category.id（bigint）。注意不是 fe_wf_category.category_id 那个业务 UUID 列。'
    '20261019-chenweihua 由 varchar(64) 迁移而来';
