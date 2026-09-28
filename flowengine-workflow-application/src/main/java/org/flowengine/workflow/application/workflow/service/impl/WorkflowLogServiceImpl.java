package org.flowengine.workflow.application.workflow.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.utils.SecurityPathUtils;
import org.flowengine.workflow.application.workflow.service.WorkflowLogService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;

/**
 * 工作流日志服务实现
 *
 * <p>实现日志监控、配置、分析等功能，支持23个日志管理接口。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowLogServiceImpl implements WorkflowLogService {

    private static final String DEFAULT_LOG_PATH = "logs";
    private static final String LOG_FILE_PATTERN = "*.log";
    private static final String GZ_FILE_PATTERN = "*.gz";
    private static final int MAX_LOG_LINES = 1000;
    private static final Pattern BUSINESS_LOG_PATTERN = Pattern.compile(".*business.*", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERFORMANCE_LOG_PATTERN = Pattern.compile(".*performance.*", Pattern.CASE_INSENSITIVE);

    @Value("${logging.file.path:${LOG_PATH:logs}}")
    private String logPath;

    private final AtomicBoolean logEnabled = new AtomicBoolean(true);
    private final AtomicLong logDisableTime = new AtomicLong(0L);
    private final AtomicLong enableDurationSeconds = new AtomicLong(0L);

    private volatile Map<String, String> businessLogConfig = new HashMap<>();
    private volatile Map<String, String> performanceLogConfig = new HashMap<>();

    // ==================== 9.1 日志控制 (5个接口) ====================

    @Override
    public Map<String, Object> getLogStatus() {
        Map<String, Object> status = new HashMap<>();
        status.put("enabled", logEnabled.get());
        status.put("logPath", getLogDirectory());
        status.put("disableTime", logDisableTime.get());
        status.put("enableDurationSeconds", enableDurationSeconds.get());
        status.put("timestamp", System.currentTimeMillis());

        if (logDisableTime.get() > 0) {
            long remainingSeconds = (logDisableTime.get() / 1000) - (System.currentTimeMillis() / 1000);
            status.put("remainingSeconds", Math.max(0, remainingSeconds));
        } else {
            status.put("remainingSeconds", -1);
        }

        return status;
    }

    @Override
    public Map<String, Object> getLogUsage() {
        Map<String, Object> usage = new HashMap<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            usage.put("totalSize", 0L);
            usage.put("fileCount", 0);
            usage.put("totalLines", 0L);
            return usage;
        }

        File[] logFiles = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        long totalSize = 0;
        long totalLines = 0;
        List<Map<String, Object>> fileDetails = new ArrayList<>();

        if (logFiles != null) {
            for (File file : logFiles) {
                totalSize += file.length();
                long lines = countLines(file);
                totalLines += lines;

                Map<String, Object> fileInfo = new HashMap<>();
                fileInfo.put("name", file.getName());
                fileInfo.put("size", file.length());
                fileInfo.put("lines", lines);
                fileInfo.put("lastModified", file.lastModified());
                fileInfo.put("formattedSize", formatFileSize(file.length()));
                fileDetails.add(fileInfo);
            }
        }

        usage.put("totalSize", totalSize);
        usage.put("fileCount", logFiles != null ? logFiles.length : 0);
        usage.put("totalLines", totalLines);
        usage.put("files", fileDetails);
        usage.put("formattedSize", formatFileSize(totalSize));

        return usage;
    }

    @Override
    public Map<String, Object> enableLog(Integer seconds) {
        Map<String, Object> result = new HashMap<>();
        logEnabled.set(true);
        logDisableTime.set(0L);

        if (seconds != null && seconds > 0) {
            enableDurationSeconds.set(seconds);
            long disableAt = System.currentTimeMillis() + (seconds * 1000L);
            logDisableTime.set(disableAt);

            CompletableFuture.runAsync(() -> {
                try {
                    Thread.sleep(seconds * 1000L);
                    if (logDisableTime.get() > 0 && System.currentTimeMillis() >= logDisableTime.get()) {
                        logEnabled.set(false);
                        log.info("日志自动禁用时间到达");
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });

            result.put("message", "日志已启用，持续 " + seconds + " 秒");
            result.put("durationSeconds", seconds);
        } else {
            enableDurationSeconds.set(0L);
            result.put("message", "日志已永久启用");
            result.put("durationSeconds", -1);
        }

        result.put("success", true);
        result.put("timestamp", System.currentTimeMillis());
        log.info("日志已启用, seconds={}", seconds);
        return result;
    }

    @Override
    public Map<String, Object> disableLog() {
        Map<String, Object> result = new HashMap<>();
        logEnabled.set(false);
        logDisableTime.set(0L);
        enableDurationSeconds.set(0L);

        result.put("success", true);
        result.put("message", "日志已禁用");
        result.put("timestamp", System.currentTimeMillis());
        log.info("日志已禁用");
        return result;
    }

    @Override
    public Map<String, Object> setBusinessLog(String module, String level) {
        Map<String, Object> result = new HashMap<>();
        businessLogConfig.put("module", module);
        businessLogConfig.put("level", level);
        businessLogConfig.put("enabled", "true");
        businessLogConfig.put("timestamp", String.valueOf(System.currentTimeMillis()));

        result.put("success", true);
        result.put("message", String.format("业务日志已设置: 模块=%s, 级别=%s", module, level));
        result.put("config", businessLogConfig);
        log.info("业务日志已配置, module={}, level={}", module, level);
        return result;
    }

    @Override
    public Map<String, Object> getBusinessLogStatus() {
        Map<String, Object> status = new HashMap<>(businessLogConfig);
        status.put("logPath", getLogDirectory());
        status.put("pattern", ".*business.*");

        long fileCount = getLogFiles(BUSINESS_LOG_PATTERN).size();
        status.put("fileCount", fileCount);

        return status;
    }

    @Override
    public Map<String, Object> setPerformanceLog(String module, String level) {
        Map<String, Object> result = new HashMap<>();
        performanceLogConfig.put("module", module);
        performanceLogConfig.put("level", level);
        performanceLogConfig.put("enabled", "true");
        performanceLogConfig.put("timestamp", String.valueOf(System.currentTimeMillis()));

        result.put("success", true);
        result.put("message", String.format("性能日志已设置: 模块=%s, 级别=%s", module, level));
        result.put("config", performanceLogConfig);
        log.info("性能日志已配置, module={}, level={}", module, level);
        return result;
    }

    @Override
    public Map<String, Object> getPerformanceLogStatus() {
        Map<String, Object> status = new HashMap<>(performanceLogConfig);
        status.put("logPath", getLogDirectory());
        status.put("pattern", ".*performance.*");

        long fileCount = getLogFiles(PERFORMANCE_LOG_PATTERN).size();
        status.put("fileCount", fileCount);

        return status;
    }

    // ==================== 9.2 新日志监控 (5个接口) ====================

    @Override
    public List<Map<String, Object>> getNewLogs() {
        List<Map<String, Object>> result = new ArrayList<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        File[] logFiles = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        if (logFiles == null || logFiles.length == 0) {
            return result;
        }

        Arrays.stream(logFiles)
                .sorted((f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()))
                .forEach(file -> {
                    Map<String, Object> fileInfo = new HashMap<>();
                    fileInfo.put("name", file.getName());
                    fileInfo.put("size", file.length());
                    fileInfo.put("lastModified", file.lastModified());
                    fileInfo.put("formattedSize", formatFileSize(file.length()));
                    fileInfo.put("lines", countLines(file));
                    result.add(fileInfo);
                });

        return result;
    }

    @Override
    public Map<String, Object> getNewLogContent(String fileName) {
        Map<String, Object> result = new HashMap<>();
        File logDir = getLogDirectory();
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：文件名片段白名单校验，阻断 ../ 读取任意日志文件
        SecurityPathUtils.validateSegment(fileName, "fileName");
        File logFile = new File(logDir, fileName);

        if (!logFile.exists() || !logFile.isFile()) {
            result.put("success", false);
            result.put("message", "日志文件不存在: " + fileName);
            return result;
        }

        try {
            String content = readLogFileAsync(logFile, MAX_LOG_LINES);
            result.put("success", true);
            result.put("fileName", fileName);
            result.put("content", content);
            result.put("size", logFile.length());
            result.put("lastModified", logFile.lastModified());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "读取日志文件失败: " + e.getMessage());
            log.error("读取日志文件失败: {}, error: {}", fileName, e.getMessage());
        }

        return result;
    }

    @Override
    public List<Map<String, Object>> getTodayLogs() {
        List<Map<String, Object>> result = new ArrayList<>();
        File logDir = getLogDirectory();
        String todayPattern = new SimpleDateFormat("yyyy-MM-dd").format(new Date());

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        File[] logFiles = logDir.listFiles((dir, name) -> name.contains(todayPattern) && name.endsWith(".log"));
        if (logFiles == null || logFiles.length == 0) {
            return result;
        }

        for (File file : logFiles) {
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("name", file.getName());
            fileInfo.put("size", file.length());
            fileInfo.put("lastModified", file.lastModified());
            fileInfo.put("formattedSize", formatFileSize(file.length()));
            fileInfo.put("lines", countLines(file));
            result.add(fileInfo);
        }

        return result;
    }

    @Override
    public Map<String, Object> getLogConfig() {
        Map<String, Object> config = new HashMap<>();

        File logDir = getLogDirectory();
        config.put("logPath", logDir.getAbsolutePath());
        config.put("maxFileSize", "10MB");
        config.put("maxHistory", 30);
        config.put("totalSizeCap", "1GB");

        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;

        config.put("jvm", Map.of(
                "maxMemory", maxMemory,
                "totalMemory", totalMemory,
                "freeMemory", freeMemory,
                "usedMemory", usedMemory,
                "usagePercent", String.format("%.2f", (double) usedMemory / maxMemory * 100)
        ));

        config.put("businessLogConfig", businessLogConfig);
        config.put("performanceLogConfig", performanceLogConfig);
        config.put("logEnabled", logEnabled.get());

        return config;
    }

    @Override
    public Map<String, Object> getLogTrend() {
        Map<String, Object> trend = new HashMap<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return trend;
        }

        List<Map<String, Object>> hourlyStats = new ArrayList<>();
        SimpleDateFormat hourFormat = new SimpleDateFormat("yyyy-MM-dd HH:00");

        File[] logFiles = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        if (logFiles != null) {
            for (File file : logFiles) {
                Map<String, Object> stat = new HashMap<>();
                stat.put("fileName", file.getName());
                stat.put("size", file.length());
                stat.put("lastModified", file.lastModified());
                stat.put("hour", hourFormat.format(new Date(file.lastModified())));
                stat.put("formattedSize", formatFileSize(file.length()));
                hourlyStats.add(stat);
            }
        }

        trend.put("hourlyStats", hourlyStats);
        trend.put("totalFiles", hourlyStats.size());
        trend.put("timestamp", System.currentTimeMillis());

        return trend;
    }

    // ==================== 9.3 压缩日志 (3个接口) ====================

    @Override
    public List<Map<String, Object>> getCompressedLogs() {
        List<Map<String, Object>> result = new ArrayList<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        File[] gzFiles = logDir.listFiles((dir, name) -> name.endsWith(".gz"));
        if (gzFiles == null || gzFiles.length == 0) {
            return result;
        }

        Arrays.stream(gzFiles)
                .sorted((f1, f2) -> Long.compare(f2.lastModified(), f1.lastModified()))
                .forEach(file -> {
                    Map<String, Object> fileInfo = new HashMap<>();
                    fileInfo.put("name", file.getName());
                    fileInfo.put("size", file.length());
                    fileInfo.put("lastModified", file.lastModified());
                    fileInfo.put("formattedSize", formatFileSize(file.length()));
                    result.add(fileInfo);
                });

        return result;
    }

    @Override
    public Map<String, Object> getCompressedLogContent(String fileName) {
        Map<String, Object> result = new HashMap<>();
        File logDir = getLogDirectory();
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：文件名片段白名单校验，阻断 ../ 读取任意压缩日志
        SecurityPathUtils.validateSegment(fileName, "fileName");
        File gzFile = new File(logDir, fileName);

        if (!gzFile.exists() || !gzFile.isFile()) {
            result.put("success", false);
            result.put("message", "压缩日志文件不存在: " + fileName);
            return result;
        }

        try {
            String content = readGzipFileAsync(gzFile, MAX_LOG_LINES);
            result.put("success", true);
            result.put("fileName", fileName);
            result.put("content", content);
            result.put("size", gzFile.length());
            result.put("lastModified", gzFile.lastModified());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "读取压缩日志文件失败: " + e.getMessage());
            log.error("读取压缩日志文件失败: {}, error: {}", fileName, e.getMessage());
        }

        return result;
    }

    @Override
    public List<Map<String, Object>> getCompressedLogList() {
        List<Map<String, Object>> result = new ArrayList<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        File[] gzFiles = logDir.listFiles((dir, name) -> name.endsWith(".gz"));
        if (gzFiles == null) {
            return result;
        }

        for (File file : gzFiles) {
            Map<String, Object> info = new HashMap<>();
            info.put("name", file.getName());
            info.put("size", file.length());
            info.put("lastModified", file.lastModified());
            info.put("formattedSize", formatFileSize(file.length()));
            result.add(info);
        }

        result.sort((a, b) -> Long.compare((Long) b.get("lastModified"), (Long) a.get("lastModified")));
        return result;
    }

    // ==================== 9.4 日志监控 (2个接口) ====================

    @Override
    public List<Map<String, Object>> getBusinessLogs() {
        List<Map<String, Object>> result = new ArrayList<>();

        getLogFiles(BUSINESS_LOG_PATTERN).forEach(file -> {
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("name", file.getName());
            fileInfo.put("size", file.length());
            fileInfo.put("lastModified", file.lastModified());
            fileInfo.put("formattedSize", formatFileSize(file.length()));
            fileInfo.put("lines", countLines(file));
            result.add(fileInfo);
        });

        return result;
    }

    @Override
    public Map<String, Object> getLogAnalysis() {
        Map<String, Object> analysis = new HashMap<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return analysis;
        }

        File[] logFiles = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        Map<String, Integer> levelCounts = new HashMap<>();
        levelCounts.put("ERROR", 0);
        levelCounts.put("WARN", 0);
        levelCounts.put("INFO", 0);
        levelCounts.put("DEBUG", 0);

        long totalLines = 0;
        long errorLines = 0;

        if (logFiles != null) {
            for (File file : logFiles) {
                try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        totalLines++;
                        if (line.contains("ERROR")) {
                            errorLines++;
                            levelCounts.merge("ERROR", 1, Integer::sum);
                        } else if (line.contains("WARN")) {
                            levelCounts.merge("WARN", 1, Integer::sum);
                        } else if (line.contains("INFO")) {
                            levelCounts.merge("INFO", 1, Integer::sum);
                        } else if (line.contains("DEBUG")) {
                            levelCounts.merge("DEBUG", 1, Integer::sum);
                        }
                    }
                } catch (IOException e) {
                    log.warn("读取日志文件失败: {}, error: {}", file.getName(), e.getMessage());
                }
            }
        }

        analysis.put("totalLines", totalLines);
        analysis.put("errorLines", errorLines);
        analysis.put("levelCounts", levelCounts);
        analysis.put("errorRate", totalLines > 0 ? String.format("%.2f", (double) errorLines / totalLines * 100) : "0.00");
        analysis.put("fileCount", logFiles != null ? logFiles.length : 0);

        return analysis;
    }

    // ==================== 9.5 性能日志 (2个接口) ====================

    @Override
    public List<Map<String, Object>> getPerformanceLogs() {
        List<Map<String, Object>> result = new ArrayList<>();

        getLogFiles(PERFORMANCE_LOG_PATTERN).forEach(file -> {
            Map<String, Object> fileInfo = new HashMap<>();
            fileInfo.put("name", file.getName());
            fileInfo.put("size", file.length());
            fileInfo.put("lastModified", file.lastModified());
            fileInfo.put("formattedSize", formatFileSize(file.length()));
            fileInfo.put("lines", countLines(file));
            result.add(fileInfo);
        });

        return result;
    }

    @Override
    public Map<String, Object> getPerformanceLogContent(String fileName) {
        Map<String, Object> result = new HashMap<>();
        File logDir = getLogDirectory();
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：文件名片段白名单校验，阻断 ../ 读取任意性能日志
        SecurityPathUtils.validateSegment(fileName, "fileName");
        File logFile = new File(logDir, fileName);

        if (!logFile.exists() || !logFile.isFile()) {
            result.put("success", false);
            result.put("message", "性能日志文件不存在: " + fileName);
            return result;
        }

        try {
            String content = readLogFileAsync(logFile, MAX_LOG_LINES);
            result.put("success", true);
            result.put("fileName", fileName);
            result.put("content", content);
            result.put("size", logFile.length());
            result.put("lastModified", logFile.lastModified());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "读取性能日志文件失败: " + e.getMessage());
            log.error("读取性能日志文件失败: {}, error: {}", fileName, e.getMessage());
        }

        return result;
    }

    // ==================== 9.6 业务日志 (2个接口) ====================

    @Override
    public List<Map<String, Object>> getBusinessLogsAlt() {
        return getBusinessLogs();
    }

    @Override
    public Map<String, Object> getBusinessLogContent(String fileName) {
        Map<String, Object> result = new HashMap<>();
        File logDir = getLogDirectory();
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：文件名片段白名单校验，阻断 ../ 读取任意业务日志
        SecurityPathUtils.validateSegment(fileName, "fileName");
        File logFile = new File(logDir, fileName);

        if (!logFile.exists() || !logFile.isFile()) {
            result.put("success", false);
            result.put("message", "业务日志文件不存在: " + fileName);
            return result;
        }

        try {
            String content = readLogFileAsync(logFile, MAX_LOG_LINES);
            result.put("success", true);
            result.put("fileName", fileName);
            result.put("content", content);
            result.put("size", logFile.length());
            result.put("lastModified", logFile.lastModified());
        } catch (Exception e) {
            result.put("success", false);
            result.put("message", "读取业务日志文件失败: " + e.getMessage());
            log.error("读取业务日志文件失败: {}, error: {}", fileName, e.getMessage());
        }

        return result;
    }

    // ==================== 私有辅助方法 ====================

    private File getLogDirectory() {
        String path = System.getProperty("logging.file.path",
                System.getenv().getOrDefault("LOG_PATH", DEFAULT_LOG_PATH));
        return new File(path);
    }

    private List<File> getLogFiles(Pattern pattern) {
        List<File> result = new ArrayList<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        File[] files = logDir.listFiles((dir, name) -> name.endsWith(".log"));
        if (files == null) {
            return result;
        }

        for (File file : files) {
            if (pattern.matcher(file.getName()).matches()) {
                result.add(file);
            }
        }

        return result;
    }

    private String readLogFileAsync(File file, int maxLines) {
        if (file.length() > 5 * 1024 * 1024) {
            return CompletableFuture.supplyAsync(() -> readLogFile(file, maxLines)).join();
        }
        return readLogFile(file, maxLines);
    }

    private String readLogFile(File file, int limit) {
        int maxLines = limit > 0 ? limit : MAX_LOG_LINES;
        StringBuilder content = new StringBuilder();
        LinkedList<String> lines = new LinkedList<>();

        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lines.add(line);
                if (lines.size() > maxLines) {
                    lines.removeFirst();
                }
            }
        } catch (IOException e) {
            log.error("读取日志文件失败: {}, error: {}", file.getName(), e.getMessage());
            return "读取日志文件失败: " + e.getMessage();
        }

        for (String l : lines) {
            content.append(l).append("\n");
        }

        return content.toString();
    }

    private String readGzipFileAsync(File gzFile, int maxLines) {
        if (gzFile.length() > 5 * 1024 * 1024) {
            return CompletableFuture.supplyAsync(() -> readGzipFile(gzFile, maxLines)).join();
        }
        return readGzipFile(gzFile, maxLines);
    }

    private String readGzipFile(File gzFile, int limit) {
        int maxLines = limit > 0 ? limit : MAX_LOG_LINES;
        StringBuilder content = new StringBuilder();
        LinkedList<String> lines = new LinkedList<>();

        try (GZIPInputStream gis = new GZIPInputStream(new FileInputStream(gzFile));
             InputStreamReader reader = new InputStreamReader(gis, StandardCharsets.UTF_8);
             BufferedReader br = new BufferedReader(reader)) {

            String line;
            while ((line = br.readLine()) != null) {
                lines.add(line);
                if (lines.size() > maxLines) {
                    lines.removeFirst();
                }
            }
        } catch (IOException e) {
            log.error("读取压缩日志文件失败: {}, error: {}", gzFile.getName(), e.getMessage());
            return "读取压缩日志文件失败: " + e.getMessage();
        }

        for (String l : lines) {
            content.append(l).append("\n");
        }

        return content.toString();
    }

    private long countLines(File file) {
        long lines = 0;
        try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
            while (reader.readLine() != null) {
                lines++;
            }
        } catch (IOException e) {
            log.warn("统计日志文件行数失败: {}, error: {}", file.getName(), e.getMessage());
        }
        return lines;
    }

    private String formatFileSize(long size) {
        if (size < 1024) {
            return size + " B";
        } else if (size < 1024 * 1024) {
            return String.format("%.2f KB", size / 1024.0);
        } else if (size < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", size / (1024.0 * 1024));
        } else {
            return String.format("%.2f GB", size / (1024.0 * 1024 * 1024));
        }
    }

    @Override
    public Map<String, Object> getLogDetail(String logId) {
        Map<String, Object> detail = new HashMap<>();
        
        if (logId == null || logId.isBlank()) {
            detail.put("success", false);
            detail.put("message", "日志ID不能为空");
            return detail;
        }

        File logDir = getLogDirectory();
        // 安全加固（Semgrep CUSTOM_INJECTION-2）：logId 片段白名单校验，阻断 ../ 读取任意日志
        SecurityPathUtils.validateSegment(logId, "logId");
        File logFile = new File(logDir, logId);

        if (!logFile.exists() || !logFile.isFile()) {
            detail.put("success", false);
            detail.put("message", "日志文件不存在: " + logId);
            return detail;
        }

        try {
            String content = readLogFileAsync(logFile, MAX_LOG_LINES);
            detail.put("success", true);
            detail.put("logId", logId);
            detail.put("fileName", logFile.getName());
            detail.put("content", content);
            detail.put("size", logFile.length());
            detail.put("formattedSize", formatFileSize(logFile.length()));
            detail.put("lastModified", logFile.lastModified());
            detail.put("lines", countLines(logFile));
        } catch (Exception e) {
            detail.put("success", false);
            detail.put("message", "读取日志详情失败: " + e.getMessage());
            log.error("读取日志详情失败: {}, error: {}", logId, e.getMessage());
        }

        return detail;
    }

    @Override
    public List<Map<String, Object>> filterLogs(Map<String, Object> filter) {
        List<Map<String, Object>> result = new ArrayList<>();
        File logDir = getLogDirectory();

        if (!logDir.exists() || !logDir.isDirectory()) {
            return result;
        }

        String keyword = filter != null ? (String) filter.get("keyword") : null;
        String level = filter != null ? (String) filter.get("level") : null;
        String startTime = filter != null ? (String) filter.get("startTime") : null;
        String endTime = filter != null ? (String) filter.get("endTime") : null;
        String filePattern = filter != null ? (String) filter.get("filePattern") : null;

        File[] logFiles = logDir.listFiles((dir, name) -> {
            if (!name.endsWith(".log")) {
                return false;
            }
            if (filePattern != null && !filePattern.isBlank() && !name.contains(filePattern)) {
                return false;
            }
            return true;
        });

        if (logFiles == null || logFiles.length == 0) {
            return result;
        }

        for (File file : logFiles) {
            try (BufferedReader reader = new BufferedReader(new FileReader(file, StandardCharsets.UTF_8))) {
                String line;
                int lineNumber = 0;
                while ((line = reader.readLine()) != null) {
                    lineNumber++;
                    
                    if (keyword != null && !keyword.isBlank() && !line.contains(keyword)) {
                        continue;
                    }
                    
                    if (level != null && !level.isBlank() && !line.contains(level)) {
                        continue;
                    }

                    Map<String, Object> logEntry = new HashMap<>();
                    logEntry.put("fileName", file.getName());
                    logEntry.put("lineNumber", lineNumber);
                    logEntry.put("content", line);
                    logEntry.put("timestamp", file.lastModified());
                    result.add(logEntry);

                    if (result.size() >= MAX_LOG_LINES) {
                        break;
                    }
                }
            } catch (IOException e) {
                log.warn("过滤日志文件失败: {}, error: {}", file.getName(), e.getMessage());
            }

            if (result.size() >= MAX_LOG_LINES) {
                break;
            }
        }

        result.sort((a, b) -> Long.compare((Long) b.get("timestamp"), (Long) a.get("timestamp")));
        return result;
    }
}
