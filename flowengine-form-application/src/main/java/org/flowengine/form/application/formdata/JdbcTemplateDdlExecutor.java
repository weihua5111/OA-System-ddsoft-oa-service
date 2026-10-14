package org.flowengine.form.application.formdata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * 20261013-chenweihua: 动态表 DDL 唯一执行出口（方案 §11.3 / 清单 B6 F6.4）
 *
 * <p><b>为什么要有这个类</b>：改造前 DDL 有多个生成 + 执行点
 * （FormTableManagerService / FormSubTableManagerService 各写各的 SQL），
 * 后果是三件事都做不到：</p>
 * <ol>
 *   <li>审计不全 —— 有人的 DDL 路径忘了写 fe_frm_ddl_log</li>
 *   <li>加锁无门 —— 锁只加在某一条路径上，另一条照样能并发建表</li>
 *   <li>排障靠猜 —— 出问题时无法回答「到底执行了哪些 DDL」</li>
 * </ol>
 *
 * <p><b>本类的契约</b>：所有动态表 DDL（CREATE/ALTER/DROP/INDEX）必须经过这里。
 * 新增 DDL 路径时<b>不要</b>直接用 {@code jdbcTemplate.execute}，
 * 否则审计与加锁会再次分叉。</p>
 *
 * <p><b>🔴 关于耗时统计的统计口径</b>：本类只统计 DDL 语句本身的执行耗时
 * （{@code System.nanoTime()} 包住 execute）。刻意<b>不</b>把审计日志的写入耗时算进去 ——
 * 把「被观测手段的开销」计进「被观测对象」，会让 DDL 耗时指标随审计表增长而漂移，
 * 到某个量级后运维会误判成「建表变慢了」而去查错误的方向。</p>
 *
 * @author chenweihua
 */
@Component
public class JdbcTemplateDdlExecutor {

    private static final Logger log = LoggerFactory.getLogger(JdbcTemplateDdlExecutor.class);

    /** 触发来源取值（与 fe_frm_ddl_log.trigger_source 的注释保持一致） */
    public static final String TRIGGER_DESIGNER_SAVE = "DESIGNER_SAVE";
    public static final String TRIGGER_FORM_PUBLISH = "FORM_PUBLISH";
    public static final String TRIGGER_MANUAL = "MANUAL";
    public static final String TRIGGER_MIGRATION = "MIGRATION";

    private final JdbcTemplate jdbcTemplate;

    public JdbcTemplateDdlExecutor(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    /**
     * 执行一条 DDL 并写审计日志。
     *
     * @param sql           完整 DDL 语句
     * @param triggerSource 谁触发的，见本类 TRIGGER_* 常量
     */
    public void execute(String sql, String triggerSource) {
        execute(sql, null, triggerSource);
    }

    /**
     * 执行一条 DDL 并写审计日志（带目标表名）。
     *
     * @param sql           完整 DDL 语句
     * @param tableName     目标表名，可为 null（如 CREATE SEQUENCE 之类无目标表的操作）
     * @param triggerSource 谁触发的，见本类 TRIGGER_* 常量
     */
    public void execute(String sql, String tableName, String triggerSource) {
        execute(sql, tableName, triggerSource, null, null, "system");
    }

    /**
     * 执行一条 DDL 并写审计日志（带完整归属信息）。
     *
     * <p>20261014-chenweihua（F6.4 收尾）：原三参重载的审计行
     * {@code form_key}/{@code form_version} 恒为 {@code null}、{@code executed_by} 恒为 {@code "system"}。
     * 子表路径（{@code FormSubTableManagerService}）原本<b>自己写审计</b>（带 formKey/version/execBy），
     * 若直接改成走本执行器会出现**一条 DDL 两条审计**；故补此重载，
     * 让子表删掉本地审计 SQL 后归属信息不丢，审计仍是全库唯一出口。</p>
     *
     * @param formKey      表单标识，可为 null（无归属的 DDL，如元数据表维护）
     * @param formVersion  表单版本，可为 null
     * @param execBy       执行人，为空降级为 "system"
     */
    public void execute(String sql, String tableName, String triggerSource,
                        String formKey, Integer formVersion, String execBy) {
        long startNano = System.nanoTime();
        String ddlType = resolveDdlType(sql);
        boolean success = false;
        String errorMessage = null;
        try {
            jdbcTemplate.execute(sql);
            success = true;
        } catch (Exception e) {
            errorMessage = e.getMessage();
            throw e;
        } finally {
            long elapsedMs = (System.nanoTime() - startNano) / 1_000_000L;
            writeAuditLog(tableName, ddlType, sql, triggerSource, success, errorMessage, elapsedMs,
                formKey, formVersion,
                execBy == null || execBy.isBlank() ? "system" : execBy);
        }
    }

    /**
     * 在<b>指定连接</b>上执行 DDL（会话级 advisory lock 场景专用）。
     *
     * <p>🔴 这个重载存在的唯一理由是锁：pg_advisory_lock 是<b>会话级</b>锁，
     * 必须保证「加锁 → 建表 → 解锁」落在同一条物理连接上。
     * 若加锁用 JdbcTemplate.query、执行 DDL 也用 JdbcTemplate.execute，
     * 两次调用可能借到不同的连接，解锁就会失败并造成锁泄漏。</p>
     *
     * @param conn          已持有且已 setAutoCommit(true) 的连接
     * @param sql           完整 DDL 语句
     * @param tableName     目标表名，可为 null
     * @param triggerSource 谁触发的
     */
    public void executeOn(Connection conn, String sql, String tableName, String triggerSource) {
        long startNano = System.nanoTime();
        String ddlType = resolveDdlType(sql);
        boolean success = false;
        String errorMessage = null;
        try (Statement st = conn.createStatement()) {
            st.execute(sql);
            success = true;
        } catch (SQLException e) {
            errorMessage = e.getMessage();
            throw new DdlExecutionException("DDL 执行失败: " + sql, e);
        } finally {
            long elapsedMs = (System.nanoTime() - startNano) / 1_000_000L;
            writeAuditLog(tableName, ddlType, sql, triggerSource, success, errorMessage, elapsedMs,
                null, null, "system");
        }
    }

    /**
     * 从 SQL 文本推断 DDL 类型（审计表的 ddl_type 列，限长 16）。
     *
     * <p>不要求调用方传 —— 从语句首关键字推断可保证「审计里一定有类型」，
     * 漏传参数造成的空类型会让运维按类型过滤时静默查不到数据。</p>
     */
    static String resolveDdlType(String sql) {
        if (sql == null) {
            return "UNKNOWN";
        }
        String s = sql.trim().toUpperCase(java.util.Locale.ROOT);
        if (s.startsWith("CREATE TABLE")) return "CREATE_TABLE";
        if (s.startsWith("CREATE UNIQUE INDEX") || s.startsWith("CREATE INDEX")) return "CREATE_INDEX";
        if (s.startsWith("ALTER TABLE")) return "ALTER_TABLE";
        if (s.startsWith("DROP TABLE")) return "DROP_TABLE";
        if (s.startsWith("DROP INDEX")) return "DROP_INDEX";
        if (s.startsWith("COMMENT ON")) return "COMMENT_ON";
        if (s.startsWith("CREATE SEQUENCE")) return "CREATE_SEQUENCE";
        return "OTHER";
    }

    /**
     * 写审计日志（best-effort，绝不影响主流程）。
     *
     * <p>审计写失败只打 WARN：审计是观测设施，它坏了不该让用户的建表操作失败。
     * 这与 {@code PhysicalTableStatus} 那条「状态表坏了不该让保存失败」是同一条原则。</p>
     */
    private void writeAuditLog(String tableName, String ddlType, String sql,
                               String triggerSource, boolean success, String errorMessage, long elapsedMs,
                               String formKey, Integer formVersion, String execBy) {
        try {
            jdbcTemplate.update(
                "INSERT INTO fe_frm_ddl_log(form_key, form_version, ddl_type, ddl_sql, target_table, " +
                    "executed_by, executed_at, success, error_message, duration_ms, trigger_source) " +
                    "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                formKey,
                formVersion,
                ddlType,
                truncate(sql, 8000),
                tableName,
                execBy,
                java.time.LocalDateTime.now(),
                (short) (success ? 1 : 0),
                truncate(errorMessage, 1000),
                (int) elapsedMs,
                triggerSource
            );
        } catch (Exception ex) {
            log.warn("[DdlExecutor] DDL 审计日志写入失败（不影响 DDL 本身）: ddlType={}, err={}",
                ddlType, ex.getMessage());
        }
    }

    private String truncate(String s, int maxLen) {
        if (s == null) {
            return null;
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }

    /** DDL 执行失败。独立异常类型，便于上层区分「DDL 失败」与「业务校验失败」。 */
    public static class DdlExecutionException extends RuntimeException {
        public DdlExecutionException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
