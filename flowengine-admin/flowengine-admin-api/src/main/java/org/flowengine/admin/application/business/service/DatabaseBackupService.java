package org.flowengine.admin.application.business.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

/** PostgreSQL 数据库全量备份服务。 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DatabaseBackupService {

    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final DateTimeFormatter DISPLAY_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbcTemplate;
    private final DataSource dataSource;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Value("${spring.datasource.dynamic.datasource.master.password:${spring.datasource.password:}}")
    private String databasePassword;

    @Value("${flowengine.backup.directory:./data/database-backups}")
    private String backupDirectory;

    @Value("${flowengine.backup.pg-dump:pg_dump}")
    private String pgDumpCommand;

    @Value("${flowengine.backup.psql:psql}")
    private String psqlCommand;

    @PostConstruct
    public void initialize() throws IOException {
        Files.createDirectories(backupRoot());
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS sys_database_backup_config (
                id BIGINT PRIMARY KEY,
                enabled BOOLEAN NOT NULL DEFAULT FALSE,
                cycle VARCHAR(16) NOT NULL DEFAULT 'daily',
                execute_time VARCHAR(5) NOT NULL DEFAULT '02:30',
                retention_count INTEGER NOT NULL DEFAULT 7,
                last_run_time TIMESTAMP,
                next_run_time TIMESTAMP,
                update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
            )
            """);
        jdbcTemplate.execute("""
            CREATE TABLE IF NOT EXISTS sys_database_backup_record (
                id BIGSERIAL PRIMARY KEY,
                backup_name VARCHAR(160) NOT NULL,
                database_name VARCHAR(128) NOT NULL,
                backup_type VARCHAR(16) NOT NULL,
                file_path VARCHAR(600),
                file_size BIGINT NOT NULL DEFAULT 0,
                status VARCHAR(16) NOT NULL,
                error_message VARCHAR(1000),
                trigger_type VARCHAR(16) NOT NULL,
                create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
                finish_time TIMESTAMP
            )
            """);
        Integer count = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM sys_database_backup_config", Integer.class);
        if (count == null || count == 0) {
            jdbcTemplate.update("""
                INSERT INTO sys_database_backup_config
                    (id, enabled, cycle, execute_time, retention_count, next_run_time)
                VALUES (1, FALSE, 'daily', '02:30', 7, NULL)
                """);
        }
    }

    @EventListener(ApplicationReadyEvent.class)
    public void startSchedulerAfterAppReady() {
        Thread.ofVirtual().name("database-backup-scheduler").start(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    runScheduledBackupIfDue();
                    Thread.sleep(java.time.Duration.ofMinutes(1));
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                } catch (Exception ex) {
                    log.error("Database backup scheduler loop failed", ex);
                }
            }
        });
    }

    @PreDestroy
    public void stopScheduler() {
        // virtual thread exits naturally when interrupted; kept for lifecycle clarity.
    }

    public Map<String, Object> overview() throws Exception {
        List<Map<String, Object>> records = records();
        Map<String, Object> config = getConfig();
        long totalSize = records.stream().mapToLong(row -> number(row.get("fileSize"))).sum();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("databaseName", databaseInfo().database());
        result.put("recordCount", records.size());
        result.put("totalSize", totalSize);
        result.put("lastBackupTime", records.isEmpty() ? null : records.get(0).get("finishTime"));
        result.put("nextRunTime", config.get("nextRunTime"));
        result.put("running", running.get());
        return result;
    }

    public List<Map<String, Object>> records() {
        return jdbcTemplate.query("""
            SELECT id, backup_name, database_name, backup_type, file_size, status,
                   error_message, trigger_type, create_time, finish_time
            FROM sys_database_backup_record
            ORDER BY id DESC
            LIMIT 200
            """, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", rs.getLong("id"));
            row.put("name", rs.getString("backup_name"));
            row.put("databaseName", rs.getString("database_name"));
            row.put("type", rs.getString("backup_type"));
            row.put("fileSize", rs.getLong("file_size"));
            row.put("status", rs.getString("status"));
            row.put("errorMessage", rs.getString("error_message"));
            row.put("triggerType", rs.getString("trigger_type"));
            row.put("createTime", toText(rs.getTimestamp("create_time") == null ? null : rs.getTimestamp("create_time").toLocalDateTime()));
            row.put("finishTime", toText(rs.getTimestamp("finish_time") == null ? null : rs.getTimestamp("finish_time").toLocalDateTime()));
            return row;
        });
    }

    public Map<String, Object> getConfig() {
        return jdbcTemplate.queryForObject("""
            SELECT enabled, cycle, execute_time, retention_count, last_run_time, next_run_time
            FROM sys_database_backup_config WHERE id = 1
            """, (rs, rowNum) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("enabled", rs.getBoolean("enabled"));
            row.put("cycle", rs.getString("cycle"));
            row.put("time", rs.getString("execute_time"));
            row.put("retention", rs.getInt("retention_count"));
            row.put("lastRunTime", toText(rs.getTimestamp("last_run_time") == null ? null : rs.getTimestamp("last_run_time").toLocalDateTime()));
            row.put("nextRunTime", toText(rs.getTimestamp("next_run_time") == null ? null : rs.getTimestamp("next_run_time").toLocalDateTime()));
            return row;
        });
    }

    @Transactional
    public Map<String, Object> saveConfig(Map<String, Object> request) {
        boolean enabled = Boolean.TRUE.equals(request.get("enabled"));
        String cycle = String.valueOf(request.getOrDefault("cycle", "daily"));
        String time = String.valueOf(request.getOrDefault("time", "02:30"));
        int retention = Math.max(1, Math.min(99, Integer.parseInt(String.valueOf(request.getOrDefault("retention", 7)))));
        if (!List.of("daily", "weekly", "monthly").contains(cycle)) {
            throw new IllegalArgumentException("备份周期只允许 daily、weekly 或 monthly");
        }
        LocalTime.parse(time);
        LocalDateTime next = enabled ? calculateNextRun(cycle, time, LocalDateTime.now()) : null;
        jdbcTemplate.update("""
            UPDATE sys_database_backup_config
            SET enabled = ?, cycle = ?, execute_time = ?, retention_count = ?, next_run_time = ?, update_time = CURRENT_TIMESTAMP
            WHERE id = 1
            """, enabled, cycle, time, retention, next);
        return getConfig();
    }

    public Map<String, Object> createManualBackup() throws Exception {
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("当前已有备份任务正在执行");
        }
        DatabaseInfo info = databaseInfo();
        String name = info.database() + "_full_" + LocalDateTime.now().format(FILE_TIME);
        jdbcTemplate.update("""
            INSERT INTO sys_database_backup_record
                (backup_name, database_name, backup_type, status, trigger_type)
            VALUES (?, ?, 'FULL', 'RUNNING', 'MANUAL')
            """, name, info.database());
        Long id = jdbcTemplate.queryForObject("SELECT id FROM sys_database_backup_record WHERE backup_name = ? ORDER BY id DESC LIMIT 1", Long.class, name);
        Thread.ofVirtual().name("database-backup-" + id).start(() -> executeBackup(id, name, info, "MANUAL"));
        return Map.of("id", id, "name", name, "status", "RUNNING");
    }

    private void executeBackup(Long id, String name, DatabaseInfo info, String triggerType) {
        Path output = backupRoot().resolve(name + ".sql").normalize();
        try {
            ensureInsideRoot(output);
            List<String> command = new ArrayList<>();
            command.add(pgDumpCommand);
            command.add("--host=" + info.host());
            command.add("--port=" + info.port());
            command.add("--username=" + info.username());
            command.add("--dbname=" + info.database());
            command.add("--format=plain");
            command.add("--clean");
            command.add("--if-exists");
            command.add("--no-owner");
            command.add("--no-privileges");
            command.add("--file=" + output.toAbsolutePath());
            runProcess(command);
            long size = Files.size(output);
            jdbcTemplate.update("""
                UPDATE sys_database_backup_record
                SET file_path = ?, file_size = ?, status = 'SUCCESS', finish_time = CURRENT_TIMESTAMP
                WHERE id = ?
                """, output.toAbsolutePath().toString(), size, id);
            if ("SCHEDULED".equals(triggerType)) {
                jdbcTemplate.update("UPDATE sys_database_backup_config SET last_run_time = CURRENT_TIMESTAMP WHERE id = 1");
            }
            applyRetention();
        } catch (Exception ex) {
            log.error("Database backup failed: {}", name, ex);
            try { Files.deleteIfExists(output); } catch (IOException ignored) { }
            jdbcTemplate.update("""
                UPDATE sys_database_backup_record
                SET status = 'FAILED', error_message = ?, finish_time = CURRENT_TIMESTAMP
                WHERE id = ?
                """, abbreviate(ex.getMessage()), id);
        } finally {
            running.set(false);
        }
    }

    public void runScheduledBackupIfDue() {
        try {
            Map<String, Object> config = getConfig();
            if (!Boolean.TRUE.equals(config.get("enabled")) || running.get()) return;
            String nextText = (String) config.get("nextRunTime");
            if (nextText == null || LocalDateTime.parse(nextText, DISPLAY_TIME).isAfter(LocalDateTime.now())) return;
            if (!running.compareAndSet(false, true)) return;
            DatabaseInfo info = databaseInfo();
            String name = info.database() + "_full_" + LocalDateTime.now().format(FILE_TIME);
            jdbcTemplate.update("""
                INSERT INTO sys_database_backup_record
                    (backup_name, database_name, backup_type, status, trigger_type)
                VALUES (?, ?, 'FULL', 'RUNNING', 'SCHEDULED')
                """, name, info.database());
            Long id = jdbcTemplate.queryForObject("SELECT id FROM sys_database_backup_record WHERE backup_name = ? ORDER BY id DESC LIMIT 1", Long.class, name);
            LocalDateTime next = calculateNextRun((String) config.get("cycle"), (String) config.get("time"), LocalDateTime.now());
            jdbcTemplate.update("UPDATE sys_database_backup_config SET next_run_time = ? WHERE id = 1", next);
            Thread.ofVirtual().name("database-backup-" + id).start(() -> executeBackup(id, name, info, "SCHEDULED"));
        } catch (Exception ex) {
            running.set(false);
            log.error("Scheduled database backup failed", ex);
        }
    }

    public FileSystemResource download(long id) throws IOException {
        Path file = recordPath(id);
        if (!Files.isRegularFile(file)) throw new IllegalArgumentException("备份文件不存在");
        return new FileSystemResource(file);
    }

    @Transactional
    public void delete(long id) throws IOException {
        Path file = recordPath(id);
        Files.deleteIfExists(file);
        jdbcTemplate.update("DELETE FROM sys_database_backup_record WHERE id = ?", id);
    }

    public void restore(long id) throws Exception {
        if (!running.compareAndSet(false, true)) throw new IllegalStateException("当前已有备份或恢复任务正在执行");
        try {
            Path file = recordPath(id);
            if (!Files.isRegularFile(file)) throw new IllegalArgumentException("备份文件不存在");
            DatabaseInfo info = databaseInfo();
            runProcess(List.of(psqlCommand,
                "--host=" + info.host(), "--port=" + info.port(), "--username=" + info.username(),
                "--dbname=" + info.database(), "--file=" + file.toAbsolutePath(), "--single-transaction",
                "--set=ON_ERROR_STOP=on"));
        } finally {
            running.set(false);
        }
    }

    private void runProcess(List<String> command) throws Exception {
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        if (databasePassword != null && !databasePassword.isBlank()) builder.environment().put("PGPASSWORD", databasePassword);
        Process process = builder.start();
        StringBuilder output = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (output.length() < 8000) output.append(line).append('\n');
            }
        }
        int exit = process.waitFor();
        if (exit != 0) throw new IllegalStateException("数据库命令执行失败（exit=" + exit + "）：" + output);
    }

    private DatabaseInfo databaseInfo() throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData meta = connection.getMetaData();
            String url = meta.getURL();
            if (url == null || !url.startsWith("jdbc:postgresql://")) {
                throw new IllegalStateException("当前真实备份实现仅支持 PostgreSQL，检测到：" + url);
            }
            String address = url.substring("jdbc:postgresql://".length()).split("\\?", 2)[0];
            String[] hostAndDb = address.split("/", 2);
            String[] hostAndPort = hostAndDb[0].split(":", 2);
            String host = hostAndPort[0];
            int port = hostAndPort.length > 1 ? Integer.parseInt(hostAndPort[1]) : 5432;
            String db = hostAndDb.length > 1 ? hostAndDb[1] : connection.getCatalog();
            return new DatabaseInfo(host, port, db, meta.getUserName());
        }
    }

    private LocalDateTime calculateNextRun(String cycle, String time, LocalDateTime from) {
        LocalTime targetTime = LocalTime.parse(time);
        LocalDate date = from.toLocalDate();
        LocalDateTime candidate = LocalDateTime.of(date, targetTime);
        if ("daily".equals(cycle)) {
            if (!candidate.isAfter(from)) candidate = candidate.plusDays(1);
        } else if ("weekly".equals(cycle)) {
            while (candidate.getDayOfWeek() != DayOfWeek.MONDAY || !candidate.isAfter(from)) candidate = candidate.plusDays(1);
        } else {
            candidate = LocalDateTime.of(date.withDayOfMonth(1), targetTime);
            if (!candidate.isAfter(from)) candidate = candidate.plusMonths(1);
        }
        return candidate;
    }

    private void applyRetention() throws IOException {
        Integer retention = jdbcTemplate.queryForObject("SELECT retention_count FROM sys_database_backup_config WHERE id = 1", Integer.class);
        List<Long> ids = jdbcTemplate.queryForList("SELECT id FROM sys_database_backup_record WHERE status = 'SUCCESS' ORDER BY id DESC OFFSET ?", Long.class, retention == null ? 7 : retention);
        for (Long id : ids) delete(id);
    }

    private Path recordPath(long id) {
        String value = jdbcTemplate.queryForObject("SELECT file_path FROM sys_database_backup_record WHERE id = ? AND status = 'SUCCESS'", String.class, id);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("备份记录或文件不存在");
        Path path = Paths.get(value).toAbsolutePath().normalize();
        ensureInsideRoot(path);
        return path;
    }

    private Path backupRoot() {
        return Paths.get(backupDirectory).toAbsolutePath().normalize();
    }

    private void ensureInsideRoot(Path path) {
        if (!path.toAbsolutePath().normalize().startsWith(backupRoot())) throw new SecurityException("非法备份文件路径");
    }

    private static String toText(LocalDateTime value) {
        return value == null ? null : value.format(DISPLAY_TIME);
    }

    private static long number(Object value) {
        return value instanceof Number n ? n.longValue() : 0L;
    }

    private static String abbreviate(String value) {
        if (value == null) return "未知错误";
        return value.length() <= 1000 ? value : value.substring(0, 1000);
    }

    private record DatabaseInfo(String host, int port, String database, String username) { }
}
