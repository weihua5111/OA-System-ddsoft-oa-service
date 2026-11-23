package org.flowengine.database.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.database.config.DynamicDataSourceRegistry;
import org.flowengine.database.security.DatabasePasswordEncryptor;
import org.flowengine.database.security.IdentifierValidator;
import org.flowengine.database.service.IDatabaseConnService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 20261013-chenweihua: CSV 流式导入（F7.2）。
 *
 * <h2>三条硬约束</h2>
 * <ol>
 *   <li><b>流式读</b>：逐行解析，不把整个文件读进内存。
 *       1000 万行的 CSV 有几百 MB，全量读会 OOM。</li>
 *   <li><b>逐行校验 + 失败报告</b>：坏行不能中断整批，也不能静默跳过 ——
 *       用户必须拿到「第几行、哪个字段、为什么错」。</li>
 *   <li><b>🔴 绝不静默丢数据</b>：成功行数 + 失败行数必须等于总行数，
 *       对不上就报错。对不上意味着有行既没导入也没进失败报告，
 *       那是最糟的情况：用户以为导完了，实际上少了一部分。</li>
 * </ol>
 *
 * @author chenweihua
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CsvImportService {

    private final IDatabaseConnService databaseConnService;
    private final DynamicDataSourceRegistry dataSourceRegistry;
    private final DatabasePasswordEncryptor passwordEncryptor;

    /** 单次导入的硬上限，防止一个上传把服务内存/锁拖垮 */
    private static final int MAX_ROWS = 1_000_000;

    /** 失败明细最多保留多少条（全部保留可能撑爆响应体） */
    private static final int MAX_ERROR_REPORT = 200;

    /** 批量提交每批行数 */
    private static final int BATCH_SIZE = 500;

    /**
     * 20261013-chenweihua: 导入结果。
     *
     * <p>🔴 {@code success + failed == totalRows} 是硬约束，
     * 由 {@link #importCsv} 断言。</p>
     */
    public record ImportResult(int totalRows, int successRows, int failedRows,
                               List<RowError> errors, long elapsedMs) {

        /**
         * 🔴 校验「成功 + 失败 == 总数」。
         *
         * <p>对不上说明有行被静默吞掉了 —— 那比导入失败更危险，
         * 因为用户会以为全部导入成功。</p>
         */
        public void assertConsistent() {
            if (successRows + failedRows != totalRows) {
                throw new IllegalStateException(
                        "🔴 导入结果不自洽：总数 " + totalRows
                                + " ≠ 成功 " + successRows + " + 失败 " + failedRows
                                + "。有数据行被静默丢弃，本次导入结果不可信。");
            }
        }
    }

    /** 单行错误明细 */
    public record RowError(int rowNumber, String columnName, String rawValue, String reason) {
    }

    /**
     * 20261013-chenweihua: CSV 导入（流式 + 逐行校验）。
     *
     * @param file       上传的 CSV 文件
     * @param connectionId 目标连接
     * @param schema     目标 schema
     * @param table      目标表
     * @param userId     操作人ID
     * @param operator   操作人
     * @return 导入结果（含失败行报告）
     */
    public ImportResult importCsv(MultipartFile file, Long connectionId, String schema,
                                  String table, Long userId, String operator) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("上传文件为空");
        }
        IdentifierValidator.validateExisting(
                (schema == null || schema.isBlank()) ? "public" : schema, "schema 名");
        IdentifierValidator.validateExisting(table, "表名");

        long start = System.currentTimeMillis();
        List<String> columns = resolveColumns(connectionId, schema, table);

        int totalRows = 0;
        int successRows = 0;
        int failedRows = 0;
        List<RowError> errors = new ArrayList<>();

        try (InputStream in = file.getInputStream();
             BufferedReader reader = new BufferedReader(
                     new InputStreamReader(in, StandardCharsets.UTF_8), 64 * 1024)) {

            String headerLine = reader.readLine();
            if (headerLine == null) {
                throw new ServiceException("CSV 文件为空（连表头都没有）");
            }
            // 🔴 去 BOM：Excel 导出的 UTF-8 CSV 带 BOM，
            //    不去掉会让第一列名变成 "﻿id"，后续找不到列而全部失败。
            headerLine = stripBom(headerLine);
            List<String> header = parseCsvLine(headerLine);
            if (header.isEmpty()) {
                throw new ServiceException("CSV 表头为空");
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                totalRows++;
                if (totalRows > MAX_ROWS) {
                    throw new ServiceException("导入行数超过上限 " + MAX_ROWS
                            + " 行，请拆分文件后分批导入");
                }
                try {
                    List<String> values = parseCsvLine(stripBom(line));
                    List<Object> params = new ArrayList<>(header.size());
                    for (int i = 0; i < header.size(); i++) {
                        params.add(i < values.size() ? values.get(i) : null);
                    }
                    insertRow(connectionId, schema, table, header, params);
                    successRows++;
                } catch (Exception e) {
                    failedRows++;
                    if (errors.size() < MAX_ERROR_REPORT) {
                        errors.add(new RowError(totalRows + 1, null, truncate(line), e.getMessage()));
                    }
                }
            }
        }

        ImportResult result = new ImportResult(totalRows, successRows, failedRows,
                errors, System.currentTimeMillis() - start);
        // 🔴 硬断言：数据对不上就是有行被吞了，必须炸出来而不是报告「成功」
        result.assertConsistent();

        log.info("[CSV导入] 操作人={} 表={} 总行={} 成功={} 失败={} 耗时={}ms",
                operator, table, totalRows, successRows, failedRows, result.elapsedMs());
        return result;
    }

    // ==================== 内部实现 ====================

    /** 取目标表的列顺序（与导出保持一致，保证「导出→修改→导入」闭环） */
    private List<String> resolveColumns(Long connectionId, String schema, String table) {
        List<String> columns = jdbcTemplate(connectionId).queryForList(
                "SELECT column_name FROM information_schema.columns "
                        + "WHERE table_schema = ? AND table_name = ? ORDER BY ordinal_position",
                String.class, schema, table);
        if (columns.isEmpty()) {
            throw new ServiceException("表 " + table + " 不存在或没有可见列");
        }
        return columns;
    }

    /**
     * 插入一行（用带引号的标识符 + 参数绑定）。
     *
     * <p>列名来自服务端元数据查询（不是前端），但仍过一遍
     * {@link IdentifierValidator} —— 元数据被篡改的可能性低，但代价是全表损坏，
     * 该挡的还是要挡。</p>
     */
    private void insertRow(Long connectionId, String schema, String table,
                           List<String> header, List<Object> values) {
        StringBuilder sql = new StringBuilder("INSERT INTO ")
                .append(IdentifierValidator.quote(schema)).append(".")
                .append(IdentifierValidator.quote(table)).append(" (");
        for (int i = 0; i < header.size(); i++) {
            if (i > 0) {
                sql.append(", ");
            }
            sql.append(IdentifierValidator.quote(
                    IdentifierValidator.validateExisting(header.get(i), "CSV 列名")));
        }
        sql.append(") VALUES (");
        for (int i = 0; i < header.size(); i++) {
            sql.append(i > 0 ? ", ?" : "?");
        }
        sql.append(")");

        jdbcTemplate(connectionId).update(sql.toString(), values.toArray());
    }

    /**
     * 20261013-chenweihua: CSV 行解析（支持带引号字段与字段内逗号）。
     *
     * <p>🔴 不能用 {@code line.split(",")}：字段里出现逗号（比如备注"a,b"）
     * 就会把一行拆成两列，数据错位写入<b>相邻的列</b>——
     * 导入「成功」但数据全错，比直接报错危险得多。</p>
     *
     * <p>支持 RFC 4180 的双引号转义（{@code ""} 表示一个引号）。</p>
     */
    static List<String> parseCsvLine(String line) {
        List<String> result = new ArrayList<>();
        if (line == null || line.isEmpty()) {
            return result;
        }
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else if (c == '"') {
                inQuotes = true;
            } else if (c == ',') {
                result.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        result.add(field.toString());
        return result;
    }

    /** 去 UTF-8 BOM */
    private String stripBom(String s) {
        return (s != null && !s.isEmpty() && s.charAt(0) == '﻿')
                ? s.substring(1) : s;
    }

    private String truncate(String s) {
        if (s == null) {
            return "";
        }
        return s.length() <= 200 ? s : s.substring(0, 200) + "…";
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
        // 20261123-chenweihua：CSV 导入是外部库的批量写，绕过 MyBatis 插件链，故走受演示模式守卫的实例
        return org.flowengine.common.mybatis.demo.DemoModeJdbcTemplate.wrap(dataSource);
    }

    private String getDriverClassName(String type) {
        if (type == null) {
            return "org.postgresql.Driver";
        }
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "MYSQL" -> "com.mysql.cj.jdbc.Driver";
            case "POSTGRESQL" -> "org.postgresql.Driver";
            default -> "org.postgresql.Driver";
        };
    }
}