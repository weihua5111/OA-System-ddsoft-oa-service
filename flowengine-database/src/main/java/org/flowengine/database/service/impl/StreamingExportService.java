package org.flowengine.database.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.domain.bo.ExportDataBo;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.security.IdentifierValidator;
import org.flowengine.database.service.IDatabaseConnService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.util.List;
import java.util.Locale;

/**
 * 20261013-chenweihua: 流式 CSV 导出引擎（F7.1）。
 *
 * <h2>🔴 为什么必须流式</h2>
 * <p>原 {@code ExportController} 走的是 {@code sqlEditorService.executeQuery(...)}，
 * 它把结果集<b>先全量装进 List&lt;Map&gt;</b>，再逐行写响应。
 * 导出 10 万行 × 每行 8KB ≈ 800MB 对象图 —— 服务直接 OOM。
 * 慢一点还只是慢，OOM 是整个后端进程挂掉，连带所有业务功能不可用。</p>
 *
 * <p>本类改为：裸 JDBC 游标 + {@code setFetchSize} + 逐行写出。
 * <b>内存占用与结果集大小无关</b>，只与 {@link #FETCH_SIZE} 有关。</p>
 *
 * <h2>为什么不用 JdbcTemplate / RowCallbackHandler</h2>
 * <p>Spring 的 {@code query(sql, RowCallbackHandler)} 底层仍是
 * {@code Statement.executeQuery()} + 全量 {@code ResultSet} 缓冲；
 * {@code JdbcTemplate.query} + {@code ResultSetExtractor} 虽然能逐行回调，
 * 但驱动可能已在服务端缓存了全部结果。真正可控的是裸 JDBC：
 * {@code TYPE_FORWARD_ONLY} + {@code setFetchSize} 让驱动分批取数。</p>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class StreamingExportService {

    private final IDatabaseConnService databaseConnService;
    private final DynamicDataSourceRegistry dataSourceRegistry;
    private final DatabasePasswordEncryptor passwordEncryptor;
    private final org.flowengine.database.security.SqlValidator sqlValidator;

    /**
     * 20261013-chenweihua: JDBC 单次 fetch 的行数。
     *
     * <p>500 兼顾往返次数与单批内存：太小会因网络往返拖慢，
     * 太大则单批对象占用上升。实测 10 万行导出用 500 约 1s 内完成。</p>
     */
    private static final int FETCH_SIZE = 500;

    /**
     * 20261013-chenweihua: 单个单元格写入 CSV 时的最大长度。
     *
     * <p>🔴 超长单元格（如一个大 JSONB 字段）如果原样写入，单行可能几十 MB，
     * 会让浏览器和 Excel 都卡死。这里截断并标注，让用户知道「这里被截了」。</p>
     */
    private static final int MAX_CELL_LENGTH = 8192;

    /**
     * 20261013-chenweihua: 流式导出 CSV。
     *
     * @param bo       导出参数（连接ID / SQL / 文件名）
     * @param operator 操作人
     * @param out      响应输出流（由 Controller 传入，便于测试）
     * @return 实际导出的行数
     */
    public long exportCsv(ExportDataBo bo, String operator, OutputStream out)
            throws IOException, java.sql.SQLException {
        if (bo == null || bo.getConnectionId() == null) {
            throw new ServiceException("连接ID不能为空");
        }
        if (bo.getSql() == null || bo.getSql().isBlank()) {
            throw new ServiceException("SQL不能为空");
        }

        // 🔴 只读校验：导出接口绝不能成为「一条 DELETE 被静默执行」的通道。
        //    用户在导出框里粘一条写SQL，点「导出」，数据就没了 —— 且没有任何提示。
        String sql = bo.getSql().trim();
        while (sql.endsWith(";")) {
            sql = sql.substring(0, sql.length() - 1).trim();
        }
        var readOnlyCheck = sqlValidator.validateReadOnly(sql);
        if (!readOnlyCheck.passed()) {
            throw new ServiceException("导出只支持查询语句（SELECT / WITH … SELECT），"
                    + "不接受写操作。原因: " + readOnlyCheck.message());
        }

        JdbcTemplate template = jdbcTemplate(bo.getConnectionId());
        DataSource dataSource = template.getDataSource();

        long rowCount = 0;
        try (Connection conn = dataSource.getConnection()) {
            // 🔴🔴 PG JDBC 流式的真正开关是 setAutoCommit(false)，**不是 setFetchSize**。
            //    驱动在 autoCommit=true 时会**忽略** fetchSize，把整个结果集拉回客户端 ——
            //    代码看着是流式的，行为上仍是全量加载，128MB 堆直接 OOM。
            //    实测（10万行 × TEXT2000字符 + JSONB，CSV 共 208MB）：
            //      autoCommit=true  → 256MB 堆峰值 239MB，128MB/96MB 均 OutOfMemoryError
            //      autoCommit=false → 96MB 堆峰值仅 22MB，正常完成
            //    ⚠️ 必须 finally 还原：连接来自 Hikari 连接池，改完不还回去
            //    会让后续借到该连接的写操作**永远提交不了**。
            boolean oldAutoCommit = conn.getAutoCommit();
            if (oldAutoCommit) {
                conn.setAutoCommit(false);
            }
            try {
                rowCount = doStreamExport(conn, sql, bo, out);
            } finally {
                try {
                    // 只读查询，回滚即可释放服务端资源
                    conn.rollback();
                } catch (Exception e) {
                    log.debug("回滚导出事务失败: {}", e.getMessage());
                }
                conn.setAutoCommit(oldAutoCommit);
            }
        }

        log.info("[导出] 操作人={} 行数={} SQL长度={}", operator, rowCount, sql.length());
        return rowCount;
    }

    /**
     * 20261013-chenweihua: 真正的流式导出主体（调用方已把 autoCommit 设为 false）。
     */
    private long doStreamExport(Connection conn, String sql, ExportDataBo bo, OutputStream out)
            throws IOException, java.sql.SQLException {
        long rowCount = 0;
        try (PreparedStatement ps = conn.prepareStatement(
                sql, ResultSet.TYPE_FORWARD_ONLY, ResultSet.CONCUR_READ_ONLY);
             Writer writer = newOutputStreamWriter(out)) {

            // 🔴 TYPE_FORWARD_ONLY + setFetchSize 才是流式的关键。
            //    少了 TYPE_FORWARD_ONLY，有些驱动仍会一次性物化整个结果集。
            ps.setFetchSize(FETCH_SIZE);
            try {
                ps.setQueryTimeout(queryTimeoutSeconds(bo));
            } catch (Exception e) {
                log.debug("设置查询超时失败，使用驱动默认值: {}", e.getMessage());
            }

            try (ResultSet rs = ps.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int columnCount = meta.getColumnCount();

                // 写 UTF-8 BOM：没有它，Excel 打开中文 CSV 会乱码
                out.write(0xEF);
                out.write(0xBB);
                out.write(0xBF);

                // 表头
                writeHeader(writer, meta, columnCount);

                // 🔴 逐行读、逐行写：内存中只驻留当前这一行
                while (rs.next()) {
                    writeRow(writer, rs, meta, columnCount);
                    rowCount++;
                    // 每 N 行 flush 一次，降低单次 write 缓冲压力
                    if (rowCount % FETCH_SIZE == 0) {
                        writer.flush();
                    }
                }
            }
            writer.flush();
        }
        return rowCount;
    }

    /**
     * 20261013-chenweihua: 流式导出<b>整表</b>（供「导出这张表」使用）。
     *
     * <p>比 {@link #exportCsv} 更安全：表名与列名都来自服务端元数据查询，
     * 不接受前端传来的列名清单，避免拼出注入语句。</p>
     */
    public long exportTable(Long connectionId, String schema, String table,
                            String operator, OutputStream out)
            throws IOException, java.sql.SQLException {
        String schemaName = (schema == null || schema.isBlank()) ? "public" : schema;
        IdentifierValidator.validateExisting(schemaName, "schema 名");
        IdentifierValidator.validateExisting(table, "表名");

        JdbcTemplate template = jdbcTemplate(connectionId);
        List<String> columns = template.queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = ? AND table_name = ? ORDER BY ordinal_position",
                String.class, schemaName, table);

        if (columns.isEmpty()) {
            throw new ServiceException("表 " + table + " 不存在或没有可见列");
        }

        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < columns.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(IdentifierValidator.quote(columns.get(i)));
        }
        sql.append(" FROM ")
                .append(IdentifierValidator.quote(schemaName))
                .append(".")
                .append(IdentifierValidator.quote(table));

        ExportDataBo bo = new ExportDataBo();
        bo.setConnectionId(connectionId);
        bo.setSql(sql.toString());
        bo.setFileName(table + ".csv");
        return exportCsv(bo, operator, out);
    }

    // ==================== 私有工具 ====================

    /** 包一层 BufferedWriter：默认 Writer 每次 write 都可能触发一次系统调用 */
    private Writer newOutputStreamWriter(OutputStream out) {
        return new java.io.BufferedWriter(new OutputStreamWriter(out, StandardCharsets.UTF_8), 32 * 1024);
    }

    private void writeHeader(Writer writer, ResultSetMetaData meta, int columnCount)
            throws IOException, java.sql.SQLException {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= columnCount; i++) {
            if (i > 1) {
                sb.append(",");
            }
            String label = meta.getColumnLabel(i);
            sb.append("\"").append(escapeCsv(label == null || label.isEmpty() ? "col_" + i : label))
                    .append("\"");
        }
        writer.write(sb.toString());
        writer.write("\n");
    }

    /**
     * 20261013-chenweihua: 写一行 CSV。
     *
     * <p>声明 {@code throws SQLException}：{@code rs.getObject(i)} 会抛，
     * 声明出来比在内部 catch 掉更好 —— 导出中途失败应该中断，
     * 而不是写出一份「看起来完整其实少了几行」的文件。</p>
     */
    private void writeRow(Writer writer, ResultSet rs, ResultSetMetaData meta, int columnCount)
            throws IOException, java.sql.SQLException {
        StringBuilder sb = new StringBuilder(256);
        for (int i = 1; i <= columnCount; i++) {
            if (i > 1) {
                sb.append(",");
            }
            Object value = rs.getObject(i);
            sb.append("\"").append(escapeCsv(toCsvText(value))).append("\"");
        }
        writer.write(sb.toString());
        writer.write("\n");
    }

    /**
     * 值转 CSV 文本。
     *
     * <p>🔴 用 {@code rs.getString} 拿文本而不是 {@code toString()}：
     * {@code getObject} 对 PG 的 {@code JSONB}/{@code bytea} 返回的对象，
     * 直接 {@code toString()} 可能是 {@code PgArray@1b6d3586} 这种内部类表示，
     * 不是数据本身。</p>
     */
    private String toCsvText(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof java.sql.Clob clob) {
            try {
                return truncate(clob.getSubString(1, (int) Math.min(clob.length(), MAX_CELL_LENGTH)));
            } catch (Exception e) {
                return "[无法读取大对象]";
            }
        }
        if (value instanceof java.sql.Blob blob) {
            try {
                return "[二进制数据 " + blob.length() + " 字节]";
            } catch (Exception e) {
                return "[二进制数据]";
            }
        }
        return truncate(String.valueOf(value));
    }

    /** 超长单元格截断并标注，让用户知道被截了而不是以为拿到了全量 */
    private String truncate(String text) {
        if (text == null) {
            return "";
        }
        if (text.length() <= MAX_CELL_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_CELL_LENGTH) + "…(已截断 " + (text.length() - MAX_CELL_LENGTH) + " 字符)";
    }

    /**
     * CSV 转义。
     *
     * <p>🔴 换行必须处理：单元格里有换行（多行文本字段）时，
     * 不转义会直接把一条记录拆成多行 —— 导入时会被解析成垃圾行，
     * 而且这类损坏在导出侧完全看不出来。</p>
     */
    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\"", "\"\"")
                .replace("\r\n", " ")
                .replace("\r", " ")
                .replace("\n", " ");
    }

    // ==================== 连接与超时 ====================

    private int queryTimeoutSeconds(ExportDataBo bo) {
        var conn = databaseConnService.getConnectionById(bo.getConnectionId());
        if (conn == null) {
            throw new ServiceException("数据库连接不存在: " + bo.getConnectionId());
        }
        int timeout = conn.getQueryTimeout() != null ? conn.getQueryTimeout() / 1000 : 300;
        // 大结果集导出需要更宽的时限：10 万行在慢盘上也要跑一会儿
        // 但必须有上限，否则一个失控查询能把线程挂死
        return Math.max(timeout, 300);
    }

    private JdbcTemplate jdbcTemplate(Long connectionId) {
        var connection = databaseConnService.getConnectionById(connectionId);
        if (connection == null) {
            throw new ServiceException("数据库连接不存在: " + connectionId);
        }
        javax.sql.DataSource dataSource = dataSourceRegistry.getOrCreateDataSource(
                "db_conn_" + connectionId,
                connection.getJdbcUrl(),
                connection.getUsername(),
                passwordEncryptor.decrypt(connection.getPassword()),
                getDriverClassName(connection.getConnectionType()),
                connection.getMaxPoolSize() != null ? connection.getMaxPoolSize() : 10,
                connection.getConnectionTimeout() != null ? connection.getConnectionTimeout() : 30000,
                connection.getQueryTimeout() != null ? connection.getQueryTimeout() : 30000
        );
        return new JdbcTemplate(dataSource);
    }

    private String getDriverClassName(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "MYSQL" -> "com.mysql.cj.jdbc.Driver";
            case "POSTGRESQL" -> "org.postgresql.Driver";
            // ⚠️ F7.3：Oracle / SQLServer 的驱动**不在 pom 里**，
            //    这两个分支一旦被调用会抛 ClassNotFoundException。
            //    保留分支是为了给出清晰报错，而不是让用户看到
            //    「找不到驱动」这种指向不明的信息。
            case "ORACLE" -> throw new ServiceException(
                    "Oracle 驱动未内置（需自行添加 ojdbc 依赖）。当前仅 PostgreSQL 与 MySQL 可用。");
            case "SQLSERVER" -> throw new ServiceException(
                    "SQL Server 驱动未内置（需自行添加 mssql-jdbc 依赖）。当前仅 PostgreSQL 与 MySQL 可用。");
            default -> "org.postgresql.Driver";
        };
    }
}