package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.SysDatabaseBackupService;
import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupRecord;
import org.flowengine.admin.domain.model.business.entity.SysDatabaseBackupSetting;
import org.flowengine.admin.infrastructure.business.mapper.SysDatabaseBackupRecordMapper;
import org.flowengine.admin.infrastructure.business.mapper.SysDatabaseBackupSettingMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class SysDatabaseBackupServiceImpl implements SysDatabaseBackupService {

    private static final String ENABLED = "1";
    private static final String SUCCESS = "SUCCESS";
    private static final String FAILED = "FAILED";
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    private final SysDatabaseBackupRecordMapper recordMapper;
    private final SysDatabaseBackupSettingMapper settingMapper;
    private final DataSource dataSource;

    @Value("${spring.datasource.dynamic.datasource.master.url:}")
    private String jdbcUrl;

    @Value("${backup.database.directory:./backup/database}")
    private String backupDirectory;

    // psql 用于恢复备份；密码走 PGPASSWORD 环境变量，避免命令行明文暴露。
    @Value("${backup.database.psql:psql}")
    private String psqlCommand;

    @Value("${spring.datasource.dynamic.datasource.master.password:${spring.datasource.password:}}")
    private String databasePassword;

    @Override
    public Map<String, Object> getOverview() {
        List<SysDatabaseBackupRecord> records = listRecords();
        long totalSize = records.stream().map(SysDatabaseBackupRecord::getFileSize).filter(v -> v != null).mapToLong(Long::longValue).sum();
        Map<String, Object> result = new HashMap<>();
        result.put("recordCount", records.size());
        result.put("totalSize", totalSize);
        result.put("latestBackup", records.isEmpty() ? null : records.get(0));
        result.put("setting", getSetting());
        return result;
    }

    @Override
    public SysDatabaseBackupSetting getSetting() {
        SysDatabaseBackupSetting setting = settingMapper.selectOne(new LambdaQueryWrapper<SysDatabaseBackupSetting>()
            .orderByDesc(SysDatabaseBackupSetting::getId).last("limit 1"));
        if (setting != null) return setting;
        setting = new SysDatabaseBackupSetting();
        setting.setDatabaseName(resolveDatabaseName());
        setting.setEnabled("0");
        setting.setCycle("daily");
        setting.setExecuteTime("02:30");
        setting.setRetentionCount(7);
        settingMapper.insert(setting);
        return setting;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysDatabaseBackupSetting saveSetting(SysDatabaseBackupSetting input) {
        SysDatabaseBackupSetting existing = getSetting();
        existing.setEnabled(ENABLED.equals(input.getEnabled()) ? ENABLED : "0");
        existing.setCycle(validateCycle(input.getCycle()));
        existing.setExecuteTime(validateTime(input.getExecuteTime()));
        existing.setRetentionCount(Math.max(1, Math.min(input.getRetentionCount() == null ? 7 : input.getRetentionCount(), 99)));
        existing.setDatabaseName(resolveDatabaseName());
        settingMapper.updateById(existing);
        return existing;
    }

    @Override
    public List<SysDatabaseBackupRecord> listRecords() {
        return recordMapper.selectList(new LambdaQueryWrapper<SysDatabaseBackupRecord>()
            .orderByDesc(SysDatabaseBackupRecord::getBackupTime));
    }

    @Override
    // 20261129 P1 治理：gzip 落盘、清理旧文件都是长耗时 IO，不应占用数据库事务。
    // 单行 insert/update 各自提交；synchronized 已保证单实例串行，跨实例需另配分布式锁。
    public synchronized SysDatabaseBackupRecord createFullBackup(String databaseName, String triggerType) {
        String actualDatabase = resolveDatabaseName();
        if (databaseName != null && !databaseName.isBlank() && !databaseName.equals(actualDatabase)) {
            throw new IllegalArgumentException("只允许备份当前系统配置的数据库");
        }

        LocalDateTime now = LocalDateTime.now();
        String fileName = actualDatabase + "_full_" + FILE_TIME.format(now) + ".sql.gz";
        Path target = getBackupRoot().resolve(fileName).normalize();
        SysDatabaseBackupRecord record = new SysDatabaseBackupRecord();
        record.setBackupName(fileName);
        record.setDatabaseName(actualDatabase);
        record.setBackupType("FULL");
        record.setFilePath(target.toString());
        record.setTriggerType(triggerType == null ? "MANUAL" : triggerType);
        record.setStatus("RUNNING");
        record.setBackupTime(now);
        recordMapper.insert(record);

        try {
            Files.createDirectories(target.getParent());
            writeJdbcBackup(target, actualDatabase);
            record.setFileSize(Files.size(target));
            record.setStatus(SUCCESS);
            record.setErrorMessage(null);
            recordMapper.updateById(record);
            pruneOldBackups(getSetting().getRetentionCount());
            return record;
        } catch (Exception e) {
            log.error("Database backup failed", e);
            record.setStatus(FAILED);
            record.setErrorMessage(safeError(e));
            recordMapper.updateById(record);
            try { Files.deleteIfExists(target); } catch (IOException ignored) { }
            throw new IllegalStateException("数据库备份失败：" + safeError(e), e);
        }
    }

    @Override
    public Path getDownloadPath(Long id) {
        SysDatabaseBackupRecord record = requireRecord(id);
        if (!SUCCESS.equals(record.getStatus())) throw new IllegalStateException("备份尚未成功完成，不能下载");
        Path target = Paths.get(record.getFilePath()).normalize();
        if (!target.startsWith(getBackupRoot()) || !Files.isRegularFile(target)) {
            throw new IllegalStateException("备份文件不存在或路径非法");
        }
        return target;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteRecord(Long id) {
        SysDatabaseBackupRecord record = requireRecord(id);
        Path target = Paths.get(record.getFilePath()).normalize();
        if (target.startsWith(getBackupRoot())) {
            try { Files.deleteIfExists(target); } catch (IOException e) { throw new IllegalStateException("删除备份文件失败", e); }
        }
        recordMapper.deleteById(id);
    }

    @Override
    public void runDueScheduledBackups() {
        SysDatabaseBackupSetting setting = getSetting();
        if (!ENABLED.equals(setting.getEnabled()) || !isDue(setting, LocalDateTime.now())) return;
        try {
            createFullBackup(setting.getDatabaseName(), "SCHEDULED");
            setting.setLastRunTime(LocalDateTime.now());
            settingMapper.updateById(setting);
        } catch (Exception e) {
            log.error("Scheduled database backup failed", e);
        }
    }

    /**
     * 以前端 {@code DatabaseBackupConfig} 结构返回定时备份配置。
     * 字段名对齐前端 database-backup.ts：enabled(boolean)、cycle、time、retention、lastRunTime、nextRunTime。
     * 其中 nextRunTime 由 cycle + executeTime + lastRunTime 动态推算（表里不存该列）。
     */
    @Override
    public Map<String, Object> getConfig() {
        SysDatabaseBackupSetting setting = getSetting();
        Map<String, Object> result = new HashMap<>();
        result.put("enabled", ENABLED.equals(setting.getEnabled()));
        result.put("cycle", setting.getCycle());
        result.put("time", setting.getExecuteTime());
        result.put("retention", setting.getRetentionCount());
        result.put("lastRunTime", setting.getLastRunTime() == null ? null : setting.getLastRunTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        result.put("nextRunTime", calculateNextRun(setting) == null ? null : calculateNextRun(setting).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return result;
    }

    /**
     * 按前端 {@code DatabaseBackupConfig} 结构保存定时备份配置。
     * 前端字段 time/retention 对应后端的 executeTime/retentionCount，enabled 为布尔。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> saveConfig(Map<String, Object> request) {
        String cycle = String.valueOf(request.getOrDefault("cycle", "daily"));
        String time = String.valueOf(request.getOrDefault("time", "02:30"));
        int retention = request.get("retention") == null ? 7 : Integer.parseInt(String.valueOf(request.get("retention")));
        boolean enabled = Boolean.TRUE.equals(request.get("enabled"));

        SysDatabaseBackupSetting existing = getSetting();
        existing.setEnabled(enabled ? ENABLED : "0");
        existing.setCycle(validateCycle(cycle));
        existing.setExecuteTime(validateTime(time));
        existing.setRetentionCount(Math.max(1, Math.min(retention, 99)));
        existing.setDatabaseName(resolveDatabaseName());
        settingMapper.updateById(existing);
        return getConfig();
    }

    /**
     * 用备份文件恢复数据库：调用 psql 以 --single-transaction + ON_ERROR_STOP 导入。
     * 恢复耗时较长且会覆盖当前库，调用方需自行做业务确认。
     */
    @Override
    public void restore(Long id) {
        SysDatabaseBackupRecord record = requireRecord(id);
        if (!SUCCESS.equals(record.getStatus())) {
            throw new IllegalStateException("备份尚未成功完成，不能恢复");
        }
        Path target = Paths.get(record.getFilePath()).normalize();
        if (!target.startsWith(getBackupRoot()) || !Files.isRegularFile(target)) {
            throw new IllegalStateException("备份文件不存在或路径非法");
        }
        // 从数据源 URL 解析连接信息，显式带上 host/port/username，避免 psql 走默认本地 socket 连不上。
        PgConn conn = parsePgConn();
        List<String> command = new ArrayList<>();
        command.add(psqlCommand);
        command.add("--host=" + conn.host());
        command.add("--port=" + conn.port());
        command.add("--username=" + conn.username());
        command.add("--dbname=" + conn.database());
        command.add("--file=" + target.toAbsolutePath());
        command.add("--single-transaction");
        command.add("--set=ON_ERROR_STOP=on");
        ProcessBuilder builder = new ProcessBuilder(command);
        if (databasePassword != null && !databasePassword.isBlank()) {
            builder.environment().put("PGPASSWORD", databasePassword);
        }
        try {
            builder.redirectErrorStream(true);
            Process process = builder.start();
            StringBuilder output = new StringBuilder();
            try (java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (output.length() < 8000) output.append(line).append('\n');
                }
            }
            int exit = process.waitFor();
            if (exit != 0) {
                // psql 原始输出可能含连接串、账号与本机路径，只写服务端日志；
                // 对外保留退出码即可定位，不把命令输出交给调用方。
                log.error("数据库恢复失败（exit={}），psql 输出: {}", exit, output);
                throw new IllegalStateException("数据库恢复失败（exit=" + exit + "），详情请查看服务端日志");
            }
        } catch (Exception e) {
            if (e instanceof IllegalStateException) throw (IllegalStateException) e;
            throw new IllegalStateException("数据库恢复失败：" + safeError(e), e);
        }
    }

    /** 从数据源 URL 解析 host/port/database/username，供 psql 恢复命令使用。 */
    private PgConn parsePgConn() {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String url = meta.getURL();
            if (url == null || !url.startsWith("jdbc:postgresql://")) {
                throw new IllegalStateException("当前仅支持 PostgreSQL 恢复，检测到：" + url);
            }
            String address = url.substring("jdbc:postgresql://".length()).split("\\?", 2)[0];
            String[] hostAndDb = address.split("/", 2);
            String[] hostAndPort = hostAndDb[0].split(":", 2);
            String host = hostAndPort[0];
            int port = hostAndPort.length > 1 ? Integer.parseInt(hostAndPort[1]) : 5432;
            String database = hostAndDb.length > 1 ? hostAndDb[1] : connection.getCatalog();
            return new PgConn(host, port, database, meta.getUserName());
        } catch (Exception e) {
            if (e instanceof IllegalStateException) throw (IllegalStateException) e;
            throw new IllegalStateException("解析数据库连接信息失败：" + safeError(e), e);
        }
    }

    /** 依据 cycle + executeTime + lastRunTime 推算下一次执行时间；未启用时返回 null。 */
    private LocalDateTime calculateNextRun(SysDatabaseBackupSetting setting) {
        if (!ENABLED.equals(setting.getEnabled())) return null;
        LocalTime target = LocalTime.parse(validateTime(setting.getExecuteTime()));
        LocalDateTime from = setting.getLastRunTime() != null ? setting.getLastRunTime() : LocalDateTime.now();
        LocalDate date = from.toLocalDate();
        LocalDateTime candidate = LocalDateTime.of(date, target);
        if ("weekly".equals(setting.getCycle())) {
            while (candidate.getDayOfWeek() != DayOfWeek.MONDAY || !candidate.isAfter(from)) candidate = candidate.plusDays(1);
        } else if ("monthly".equals(setting.getCycle())) {
            candidate = LocalDateTime.of(date.withDayOfMonth(1), target);
            if (!candidate.isAfter(from)) candidate = candidate.plusMonths(1);
        } else {
            if (!candidate.isAfter(from)) candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    private boolean isDue(SysDatabaseBackupSetting setting, LocalDateTime now) {
        LocalTime configured = LocalTime.parse(validateTime(setting.getExecuteTime()));
        if (now.toLocalTime().getHour() != configured.getHour() || now.toLocalTime().getMinute() != configured.getMinute()) return false;
        LocalDateTime last = setting.getLastRunTime();
        if (last != null && last.toLocalDate().equals(now.toLocalDate())) return false;
        return switch (setting.getCycle()) {
            case "weekly" -> now.getDayOfWeek() == DayOfWeek.MONDAY;
            case "monthly" -> now.getDayOfMonth() == 1;
            default -> true;
        };
    }

    private void pruneOldBackups(int retentionCount) {
        List<SysDatabaseBackupRecord> records = listRecords();
        for (int i = retentionCount; i < records.size(); i++) deleteRecord(records.get(i).getId());
    }

    private SysDatabaseBackupRecord requireRecord(Long id) {
        SysDatabaseBackupRecord record = recordMapper.selectById(id);
        if (record == null) throw new IllegalArgumentException("备份记录不存在");
        return record;
    }

    private Path getBackupRoot() {
        try { return Paths.get(backupDirectory).toAbsolutePath().normalize(); }
        catch (Exception e) { throw new IllegalStateException("备份目录配置无效", e); }
    }

    private String resolveDatabaseName() {
        String url = jdbcUrl;
        int slash = url == null ? -1 : url.lastIndexOf('/');
        if (slash < 0 || slash == url.length() - 1) throw new IllegalStateException("无法从数据源 URL 解析数据库名");
        String database = url.substring(slash + 1);
        int query = database.indexOf('?');
        return query >= 0 ? database.substring(0, query) : database;
    }

    /**
     * Pure JDBC PostgreSQL backup. It uses the application's configured DataSource and therefore
     * requires no pg_dump executable or server PATH configuration. The generated gzip contains
     * executable SQL for table structure, data, sequences and foreign keys in the public schema.
     */
    private void writeJdbcBackup(Path target, String databaseName) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            connection.setReadOnly(true);
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            try (GZIPOutputStream gzip = new GZIPOutputStream(Files.newOutputStream(target));
                 BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(gzip, StandardCharsets.UTF_8))) {
                writer.write("-- FlowEngine JDBC full backup\n");
                writer.write("-- Database: " + databaseName + "\n");
                writer.write("-- Created: " + LocalDateTime.now() + "\n");
                writer.write("SET client_encoding = 'UTF8';\nSET check_function_bodies = false;\n\n");

                List<String> tables = listPublicTables(connection);
                writeTableStructures(connection, tables, writer);
                writeTableData(connection, tables, writer);
                writeSequenceValues(connection, writer);
                writeForeignKeys(connection, tables, writer);
                connection.commit();
            } catch (Exception e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setReadOnly(false);
                connection.setAutoCommit(originalAutoCommit);
            }
        }
    }

    private List<String> listPublicTables(Connection connection) throws Exception {
        List<String> tables = new ArrayList<>();
        try (ResultSet rs = connection.getMetaData().getTables(null, "public", "%", new String[]{"TABLE"})) {
            while (rs.next()) tables.add(rs.getString("TABLE_NAME"));
        }
        tables.sort(String::compareTo);
        return tables;
    }

    private void writeTableStructures(Connection connection, List<String> tables, BufferedWriter writer) throws Exception {
        DatabaseMetaData metadata = connection.getMetaData();
        for (String table : tables) {
            List<String> columns = new ArrayList<>();
            try (ResultSet rs = metadata.getColumns(null, "public", table, "%")) {
                while (rs.next()) {
                    StringBuilder definition = new StringBuilder(quoteIdentifier(rs.getString("COLUMN_NAME")))
                        .append(' ').append(postgresType(rs));
                    if (rs.getString("COLUMN_DEF") != null) definition.append(" DEFAULT ").append(rs.getString("COLUMN_DEF"));
                    if (rs.getInt("NULLABLE") == DatabaseMetaData.columnNoNulls) definition.append(" NOT NULL");
                    columns.add(definition.toString());
                }
            }
            List<String> primaryKeys = new ArrayList<>();
            try (ResultSet rs = metadata.getPrimaryKeys(null, "public", table)) {
                while (rs.next()) primaryKeys.add(quoteIdentifier(rs.getString("COLUMN_NAME")));
            }
            if (!primaryKeys.isEmpty()) columns.add("PRIMARY KEY (" + String.join(", ", primaryKeys) + ")");
            writer.write("DROP TABLE IF EXISTS public." + quoteIdentifier(table) + " CASCADE;\n");
            writer.write("CREATE TABLE public." + quoteIdentifier(table) + " (\n  " + String.join(",\n  ", columns) + "\n);\n\n");
        }
    }

    private void writeTableData(Connection connection, List<String> tables, BufferedWriter writer) throws Exception {
        for (String table : tables) {
            try (Statement statement = connection.createStatement()) {
                statement.setFetchSize(500);
                try (ResultSet rs = statement.executeQuery("SELECT * FROM public." + quoteIdentifier(table))) {
                    ResultSetMetaData metadata = rs.getMetaData();
                    int count = metadata.getColumnCount();
                    List<String> columns = new ArrayList<>();
                    for (int i = 1; i <= count; i++) columns.add(quoteIdentifier(metadata.getColumnName(i)));
                    while (rs.next()) {
                        List<String> values = new ArrayList<>();
                        for (int i = 1; i <= count; i++) values.add(toSqlLiteral(rs.getObject(i), metadata.getColumnType(i)));
                        writer.write("INSERT INTO public." + quoteIdentifier(table) + " (" + String.join(", ", columns) + ") VALUES (" + String.join(", ", values) + ");\n");
                    }
                }
            }
            writer.write("\n");
        }
    }

    private void writeSequenceValues(Connection connection, BufferedWriter writer) throws Exception {
        String sql = "SELECT sequence_schema, sequence_name FROM information_schema.sequences WHERE sequence_schema = 'public' ORDER BY sequence_name";
        try (Statement statement = connection.createStatement(); ResultSet rs = statement.executeQuery(sql)) {
            while (rs.next()) {
                String sequence = rs.getString("sequence_name");
                try (Statement valueStatement = connection.createStatement(); ResultSet value = valueStatement.executeQuery("SELECT last_value, is_called FROM public." + quoteIdentifier(sequence))) {
                    if (value.next()) writer.write("SELECT setval('public." + quoteIdentifier(sequence).replace("'", "''") + "', " + value.getLong(1) + ", " + value.getBoolean(2) + ");\n");
                }
            }
        }
        writer.write("\n");
    }

    private void writeForeignKeys(Connection connection, List<String> tables, BufferedWriter writer) throws Exception {
        DatabaseMetaData metadata = connection.getMetaData();
        for (String table : tables) {
            try (ResultSet rs = metadata.getImportedKeys(null, "public", table)) {
                while (rs.next()) {
                    String fkName = rs.getString("FK_NAME");
                    if (fkName == null) continue;
                    writer.write("ALTER TABLE public." + quoteIdentifier(table) + " ADD CONSTRAINT " + quoteIdentifier(fkName)
                        + " FOREIGN KEY (" + quoteIdentifier(rs.getString("FKCOLUMN_NAME")) + ") REFERENCES public."
                        + quoteIdentifier(rs.getString("PKTABLE_NAME")) + " (" + quoteIdentifier(rs.getString("PKCOLUMN_NAME")) + ");\n");
                }
            }
        }
    }

    private String postgresType(ResultSet rs) throws Exception {
        String type = rs.getString("TYPE_NAME");
        int size = rs.getInt("COLUMN_SIZE");
        int scale = rs.getInt("DECIMAL_DIGITS");
        if (("varchar".equalsIgnoreCase(type) || "character varying".equalsIgnoreCase(type)) && size > 0) return "varchar(" + size + ")";
        if (("numeric".equalsIgnoreCase(type) || "decimal".equalsIgnoreCase(type)) && size > 0) return "numeric(" + size + "," + scale + ")";
        return type;
    }

    private String toSqlLiteral(Object value, int jdbcType) {
        if (value == null) return "NULL";
        if (value instanceof byte[] bytes) return "decode('" + java.util.HexFormat.of().formatHex(bytes) + "', 'hex')";
        if (value instanceof Boolean || value instanceof Number || jdbcType == Types.BIT) return value.toString();
        return "'" + value.toString().replace("'", "''").replace("\\", "\\\\") + "'";
    }

    private String quoteIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }

    private String validateCycle(String cycle) {
        return "weekly".equals(cycle) || "monthly".equals(cycle) ? cycle : "daily";
    }

    private String validateTime(String value) {
        try { return LocalTime.parse(value).toString().length() == 5 ? value : LocalTime.parse(value).format(DateTimeFormatter.ofPattern("HH:mm")); }
        catch (Exception e) { throw new IllegalArgumentException("执行时间必须为 HH:mm 格式"); }
    }

    private String safeError(Exception e) {
        String message = e.getMessage();
        return message == null ? e.getClass().getSimpleName() : message.substring(0, Math.min(message.length(), 1000));
    }

    /** 数据库连接信息，供 psql 恢复命令拼接 host/port/username/database。 */
    private record PgConn(String host, int port, String database, String username) { }
}
