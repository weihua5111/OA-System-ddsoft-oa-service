-- =====================================================================
-- 20261013-chenweihua: DDL 审计补全（清单 B6 / F6.2）
--
-- ⚠️ 与清单任务卡描述的偏差（实测 information_schema 后修正，勿再照抄清单）：
--   清单说「审计信息不全」并列出 sql_text / elapsed_ms / create_time 三个字段，
--   实测 fe_frm_ddl_log 早已有等价列，只是命名不同：
--     清单 sql_text   → 实际 ddl_sql      （text，NOT NULL，已有）
--     清单 elapsed_ms → 实际 duration_ms  （integer，已有）
--     清单 create_time→ 实际 executed_at  （timestamp NOT NULL，已有）
--   且 success / error_message 早已存在。
--   ⇒ **真正缺的只有 trigger_source 一个列**。
--   ⇒ 不新建 sql_text / elapsed_ms / create_time 这三个重复列 ——
--     同义异名列会让「查审计」这件事有两种写法，运维时必然查错一半。
--     下方统一用真实列名给验收 SQL。
-- =====================================================================

-- 触发来源：谁触发的这次 DDL
--   DESIGNER_SAVE —— 设计器保存（FormDesignApplicationService.saveContent 路径）
--   FORM_PUBLISH  —— 表单发布（publish 路径）
--   MANUAL        —— 手工/运维执行
--   MIGRATION     —— 数据迁移（FormDataMigrationService 路径）
ALTER TABLE fe_frm_ddl_log
    ADD COLUMN IF NOT EXISTS trigger_source VARCHAR(16);

COMMENT ON COLUMN fe_frm_ddl_log.trigger_source IS
    'DDL触发来源: DESIGNER_SAVE(设计器保存)/FORM_PUBLISH(表单发布)/MANUAL(手工)/MIGRATION(数据迁移)';

-- 存量 63 行（实测 count(*) = 63）全部由历史代码写入，那时没有 trigger_source 概念。
-- 回填为 UNKNOWN 而不是 DEFAULT 表达式：
--   存量行的真实来源无法从数据反推，标成 DESIGNER_SAVE 等于伪造审计信息。
-- ⚠️ 这里必须用 UPDATE ... SET，不能用 `ALTER TABLE ... SET trigger_source = '...'`：
--   ALTER TABLE 的 SET 子句是改**会话/GUC 配置项**（SET search_path、SET timezone），
--   不是改列值。写成 ALTER TABLE ... SET col 会直接报语法错误。
--   （本脚本首次执行时正是这样翻车的：ADD COLUMN 成功但整脚本因 ON_ERROR_STOP 中断。）
ALTER TABLE fe_frm_ddl_log
    ALTER COLUMN trigger_source SET DEFAULT 'UNKNOWN';

UPDATE fe_frm_ddl_log
    SET trigger_source = 'UNKNOWN'
    WHERE trigger_source IS NULL OR trigger_source = '';

-- 🔴 保持可空，不加 NOT NULL：
--   executeDdl 写日志走的是「失败也不能影响主流程」的 best-effort 路径
--   （writeDdlLogSafely 吞异常）。若这里设 NOT NULL，
--   任何一次「主 DDL 成功但日志插入因漏传 trigger_source 失败」都会变成硬错误，
--   把审计设施的反噬打到建表主流程上 —— 这正是 F1.3 fromCode 要防的那类事故。
--
-- 索引：F6.2 验收要按 trigger_source 分组统计近 1 天 DDL。
--   ddl_log 是持续增长的表（每次表单保存都写一行），不能等它变大再加索引。
CREATE INDEX IF NOT EXISTS idx_frm_ddl_log_trigger_source
    ON fe_frm_ddl_log (trigger_source);


-- =====================================================================
-- 20261013-chenweihua: 归档只读触发器函数（B9 / F9.3）
--
-- 为什么用触发器而不是 REVOKE：
--   本项目数据源连的是 postgres 超级用户，REVOKE 对超级用户完全无效
--   （超级用户绕过所有权限检查）。而「归档」必须是真正拦得住的 ——
--   一个看起来归档了、实际还能被写穿的归档，等于没归档。
--
-- 为什么不用 ALTER TABLE ... SET READ ONLY：
--   那是 MySQL 的表空间属性，PostgreSQL 没有对应语法。
--
-- 🔴 拦截范围刻意包含 DELETE：只挡 INSERT/UPDATE 的话，
--   「归档表不允许被物理删除」这条最关键的约束反而是空的。
-- =====================================================================

CREATE OR REPLACE FUNCTION fe_frm_reject_write() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION '表 % 已归档为只读，不允许写操作（归档表只读，如需修改请先取消归档）', TG_TABLE_NAME
        USING ERRCODE = '55000';   -- object_not_in_prerequisite_state
END;
$$ LANGUAGE plpgsql;

COMMENT ON FUNCTION fe_frm_reject_write() IS
    '归档只读拦截：挂在归档表的 BEFORE INSERT/UPDATE/DELETE 上抛异常；对超级用户同样生效';

