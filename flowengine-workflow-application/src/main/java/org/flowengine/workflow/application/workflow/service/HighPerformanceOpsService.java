package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class HighPerformanceOpsService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(HighPerformanceOpsService.class);

    private final RedisTemplate<String, Object> redisTemplate;
    private final ObjectMapper objectMapper;

    private static final String OPS_PREFIX = "workflow:ops:";
    private static final String LOG_LEVEL_PREFIX = "workflow:log:level:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final ConcurrentHashMap<String, String> logLevelCache = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> optimizationFlags = new ConcurrentHashMap<>();

    public Map<String, String> getLogLevels() {
        Map<String, String> levels = new ConcurrentHashMap<>();
        logLevelCache.forEach(levels::put);
        if (levels.isEmpty()) {
            levels.put("root", "INFO");
            levels.put("org.flowengine", "INFO");
        }
        return levels;
    }

    public void setLogLevel(String loggerName, String level) {
        log.info("设置日志级别: logger={}, level={}", loggerName, level);
        logLevelCache.put(loggerName, level);
        redisTemplate.opsForValue().set(LOG_LEVEL_PREFIX + loggerName, level, CACHE_TTL);
    }

    public void resetLogLevel(String loggerName) {
        logLevelCache.remove(loggerName);
        redisTemplate.delete(LOG_LEVEL_PREFIX + loggerName);
    }

    public List<Map<String, Object>> getLogLevelHistory() {
        List<Map<String, Object>> history = new ArrayList<>();
        // 开发时间：2026-09-11 作者：chenweihua — SCAN 替代 KEYS
        Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(LOG_LEVEL_PREFIX + "*:history");
        if (keys != null) {
            for (String key : keys) {
                Object value = redisTemplate.opsForValue().get(key);
                if (value != null) {
                    Map<String, Object> record = new HashMap<>();
                    record.put("logger", key.replace(LOG_LEVEL_PREFIX, "").replace(":history", ""));
                    record.put("level", value);
                    history.add(record);
                }
            }
        }
        return history;
    }

    public Map<String, Boolean> getOptimizationFlags() {
        Map<String, Boolean> flags = new ConcurrentHashMap<>(optimizationFlags);
        flags.putIfAbsent("cache.enabled", true);
        flags.putIfAbsent("async.enabled", true);
        flags.putIfAbsent("batch.enabled", true);
        flags.putIfAbsent("compress.enabled", false);
        return flags;
    }

    public void setOptimizationFlag(String flagName, boolean enabled) {
        log.info("设置优化开关: flag={}, enabled={}", flagName, enabled);
        optimizationFlags.put(flagName, enabled);
        redisTemplate.opsForValue().set(OPS_PREFIX + "flag:" + flagName, enabled, CACHE_TTL);
    }

    public boolean getOptimizationFlag(String flagName) {
        Boolean flag = optimizationFlags.get(flagName);
        if (flag == null) {
            Object value = redisTemplate.opsForValue().get(OPS_PREFIX + "flag:" + flagName);
            if (value != null) {
                flag = (Boolean) value;
                optimizationFlags.put(flagName, flag);
            } else {
                flag = true;
            }
        }
        return flag;
    }

    public void applyOptimizationProfile(String profile) {
        log.info("应用优化配置: profile={}", profile);
        Map<String, Boolean> profileConfig = new HashMap<>();
        
        if ("high-performance".equals(profile)) {
            profileConfig.put("cache.enabled", true);
            profileConfig.put("async.enabled", true);
            profileConfig.put("batch.enabled", true);
            profileConfig.put("compress.enabled", false);
        } else if ("low-latency".equals(profile)) {
            profileConfig.put("cache.enabled", true);
            profileConfig.put("async.enabled", true);
            profileConfig.put("batch.enabled", false);
            profileConfig.put("compress.enabled", false);
        } else if ("high-throughput".equals(profile)) {
            profileConfig.put("cache.enabled", true);
            profileConfig.put("async.enabled", true);
            profileConfig.put("batch.enabled", true);
            profileConfig.put("compress.enabled", true);
        }
        
        profileConfig.forEach(this::setOptimizationFlag);
    }

    public Map<String, Object> getRebuildTaskStatus(String taskId) {
        Map<String, Object> status = new ConcurrentHashMap<>();
        Object cachedStatus = redisTemplate.opsForValue().get(OPS_PREFIX + "rebuild:" + taskId);
        if (cachedStatus != null && cachedStatus instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> cached = (Map<String, Object>) cachedStatus;
            status.putAll(cached);
        } else {
            status.put("taskId", taskId);
            status.put("status", "NOT_FOUND");
        }
        return status;
    }

    public String createRebuildTask(String procId, LocalDateTime startTime, LocalDateTime endTime) {
        String taskId = UUID.randomUUID().toString();
        Map<String, Object> task = new ConcurrentHashMap<>();
        task.put("taskId", taskId);
        task.put("procId", procId);
        task.put("startTime", startTime.toString());
        task.put("endTime", endTime.toString());
        task.put("status", "PENDING");
        task.put("createdAt", LocalDateTime.now().toString());
        redisTemplate.opsForValue().set(OPS_PREFIX + "rebuild:" + taskId, task, Duration.ofHours(24));
        log.info("创建历史数据重建任务: taskId={}, procId={}", taskId, procId);
        return taskId;
    }

    public void cancelRebuildTask(String taskId) {
        log.info("取消重建任务: taskId={}", taskId);
        Object cachedStatus = redisTemplate.opsForValue().get(OPS_PREFIX + "rebuild:" + taskId);
        if (cachedStatus instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> task = (Map<String, Object>) cachedStatus;
            task.put("status", "CANCELLED");
            task.put("cancelledAt", LocalDateTime.now().toString());
            redisTemplate.opsForValue().set(OPS_PREFIX + "rebuild:" + taskId, task, Duration.ofHours(24));
        }
    }

    public List<Map<String, Object>> getRebuildTasks() {
        List<Map<String, Object>> tasks = new ArrayList<>();
        // 开发时间：2026-09-11 作者：chenweihua — SCAN 替代 KEYS
        Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(OPS_PREFIX + "rebuild:*");
        if (keys != null) {
            for (String key : keys) {
                Object value = redisTemplate.opsForValue().get(key);
                if (value instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> task = (Map<String, Object>) value;
                    tasks.add(task);
                }
            }
        }
        tasks.sort((a, b) -> {
            String aTime = String.valueOf(a.getOrDefault("createdAt", ""));
            String bTime = String.valueOf(b.getOrDefault("createdAt", ""));
            return bTime.compareTo(aTime);
        });
        return tasks;
    }

    public Map<String, Object> getModelDebugInfo(String modelId) {
        Map<String, Object> debugInfo = new ConcurrentHashMap<>();
        debugInfo.put("modelId", modelId);
        debugInfo.put("timestamp", LocalDateTime.now().toString());
        debugInfo.put("definitionCount", 1L);
        debugInfo.put("instanceCount", 0L);
        debugInfo.put("parseStatus", "SUCCESS");
        debugInfo.put("parseTime", System.currentTimeMillis());
        return debugInfo;
    }

    public Map<String, Object> testModelDeploy(String modelId) {
        Map<String, Object> result = new ConcurrentHashMap<>();
        result.put("modelId", modelId);
        result.put("timestamp", LocalDateTime.now().toString());
        result.put("status", "SUCCESS");
        result.put("deploymentId", "deploy_" + System.currentTimeMillis());
        return result;
    }

    public Map<String, Object> validateModel(String modelJson) {
        Map<String, Object> validation = new ConcurrentHashMap<>();
        validation.put("timestamp", LocalDateTime.now().toString());
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (modelJson == null || modelJson.isEmpty()) {
            errors.add("模型JSON不能为空");
        }

        try {
            objectMapper.readTree(modelJson);
            validation.put("format", "VALID");
        } catch (Exception e) {
            errors.add("JSON格式错误: " + e.getMessage());
            validation.put("format", "INVALID");
        }

        validation.put("errors", errors);
        validation.put("warnings", warnings);
        validation.put("valid", errors.isEmpty());
        return validation;
    }

    @Scheduled(fixedRate = 3600000)
    public void cleanupExpiredData() {
        log.debug("清理过期运维数据");
        // 开发时间：2026-09-11 作者：chenweihua — SCAN 替代 KEYS
        Set<String> keys = org.flowengine.common.redis.utils.RedisUtils.keys(OPS_PREFIX + "rebuild:*");
        if (keys != null) {
            for (String key : keys) {
                Object value = redisTemplate.opsForValue().get(key);
                if (value instanceof Map) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> task = (Map<String, Object>) value;
                    String status = String.valueOf(task.get("status"));
                    if ("COMPLETED".equals(status) || "CANCELLED".equals(status)) {
                        redisTemplate.delete(key);
                    }
                }
            }
        }
    }
}
