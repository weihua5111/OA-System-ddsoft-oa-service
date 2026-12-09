package org.flowengine.infrastructure.im.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImMessageMonitorPort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM消息监控服务 - 增强版
 * <p>
 * 提供消息发送性能监控和异常告警功能。
 *
 */
@Slf4j
@Service
public class ImMessageMonitorService implements ImMessageMonitorPort {

    // ==================== 计数器 ====================
    private final Map<String, AtomicLong> counters = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> timers = new ConcurrentHashMap<>();
    private final Map<String, Object> settings = new ConcurrentHashMap<>();

    // ==================== 性能记录 ====================
    private final List<PerformanceRecord> recentRecords = new CopyOnWriteArrayList<>();
    private static final int MAX_RECENT_RECORDS = 1000;

    // ==================== 告警阈值 ====================
    private static final long SLOW_MESSAGE_THRESHOLD_MS = 500;  // 慢消息阈值
    private static final long VERY_SLOW_MESSAGE_THRESHOLD_MS = 1000; // 极慢消息阈值
    private static final int ERROR_RATE_WARNING_THRESHOLD = 10;  // 错误率告警阈值（每分钟）

    public ImMessageMonitorService() {
        log.info("[Monitor] ImMessageMonitorService initialized");
    }

    // ==================== 基础监控 ====================

    public void recordSend(Long userId) {
        counters.computeIfAbsent("send:" + userId, k -> new AtomicLong()).incrementAndGet();
        counters.computeIfAbsent("send:total", k -> new AtomicLong()).incrementAndGet();
    }

    public void recordReceive(Long userId) {
        counters.computeIfAbsent("recv:" + userId, k -> new AtomicLong()).incrementAndGet();
    }

    public Map<String, Long> getStats() {
        Map<String, Long> result = new ConcurrentHashMap<>();
        counters.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }

    // ==================== 性能监控 ====================

    /**
     * 记录消息发送耗时
     *
     * @param msgId       消息ID
     * @param userId      发送者ID
     * @param toUserId    接收者ID
     * @param durationMs  耗时（毫秒）
     * @param success     是否成功
     */
    public void recordSendPerformance(String msgId, String userId, String toUserId, 
                                      long durationMs, boolean success) {
        // 更新计数器
        String successKey = success ? "perf:success" : "perf:fail";
        counters.computeIfAbsent(successKey, k -> new AtomicLong()).incrementAndGet();

        // 更新总耗时统计
        counters.computeIfAbsent("perf:total_count", k -> new AtomicLong()).incrementAndGet();
        AtomicLong totalTime = counters.computeIfAbsent("perf:total_time", k -> new AtomicLong());
        totalTime.addAndGet(durationMs);

        // 记录慢消息
        if (durationMs > SLOW_MESSAGE_THRESHOLD_MS) {
            counters.computeIfAbsent("perf:slow", k -> new AtomicLong()).incrementAndGet();
            
            if (durationMs > VERY_SLOW_MESSAGE_THRESHOLD_MS) {
                counters.computeIfAbsent("perf:very_slow", k -> new AtomicLong()).incrementAndGet();
                log.warn("[Monitor] 极慢消息告警: msgId={}, from={}, to={}, cost={}ms", 
                        msgId, userId, toUserId, durationMs);
            } else {
                log.warn("[Monitor] 慢消息: msgId={}, from={}, to={}, cost={}ms", 
                        msgId, userId, toUserId, durationMs);
            }
        }

        // 保存最近记录
        addRecentRecord(msgId, userId, toUserId, durationMs, success);

        // 打印成功日志（抽样）
        if (success && durationMs < 100) {
            log.debug("[Monitor] 消息发送: msgId={}, cost={}ms", msgId, durationMs);
        } else if (success) {
            log.info("[Monitor] 消息发送: msgId={}, from={}, to={}, cost={}ms", 
                    msgId, userId, toUserId, durationMs);
        }
    }

    /**
     * 记录推送结果
     *
     * @param msgId       消息ID
     * @param pushType    推送类型（STREAM/WEBSOCKET）
     * @param success     是否成功
     * @param errorMsg    错误信息
     */
    public void recordPushResult(String msgId, String pushType, boolean success, String errorMsg) {
        String key = "push:" + pushType + ":" + (success ? "success" : "fail");
        counters.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();

        if (!success) {
            log.error("[Monitor] 推送失败: msgId={}, type={}, err={}", msgId, pushType, errorMsg);
        }
    }

    /**
     * 记录重试次数
     *
     * @param msgId     消息ID
     * @param retryCount 重试次数
     */
    public void recordRetry(String msgId, int retryCount) {
        String key = "retry:" + Math.min(retryCount, 5);
        counters.computeIfAbsent(key, k -> new AtomicLong()).incrementAndGet();
        
        if (retryCount >= 3) {
            log.warn("[Monitor] 推送重试多次: msgId={}, retries={}", msgId, retryCount);
        }
    }

    /**
     * 记录离线补偿触发
     *
     * @param msgId    消息ID
     * @param userId   用户ID
     */
    public void recordOfflineFallback(String msgId, String userId) {
        counters.computeIfAbsent("fallback:offline", k -> new AtomicLong()).incrementAndGet();
        log.info("[Monitor] 触发离线补偿: msgId={}, userId={}", msgId, userId);
    }

    private void addRecentRecord(String msgId, String userId, String toUserId,
                                 long durationMs, boolean success) {
        if (recentRecords.size() >= MAX_RECENT_RECORDS) {
            recentRecords.remove(0);
        }
        recentRecords.add(new PerformanceRecord(msgId, userId, toUserId, durationMs, success, System.currentTimeMillis()));
    }

    // ==================== 性能统计 ====================

    /**
     * 获取平均发送耗时
     */
    public double getAverageSendTime() {
        AtomicLong count = counters.get("perf:total_count");
        AtomicLong totalTime = counters.get("perf:total_time");
        if (count == null || count.get() == 0) return 0;
        return (double) totalTime.get() / count.get();
    }

    /**
     * 获取推送成功率
     */
    public double getPushSuccessRate() {
        AtomicLong success = counters.get("push:STREAM:success");
        AtomicLong fail = counters.get("push:STREAM:fail");
        if (success == null && fail == null) return 100.0;
        long s = success != null ? success.get() : 0;
        long f = fail != null ? fail.get() : 0;
        long total = s + f;
        return total > 0 ? (double) s / total * 100 : 100.0;
    }

    /**
     * 获取完整监控报告
     */
    public Map<String, Object> getMonitorReport() {
        return Map.of(
            "totalSend", getCounter("send:total"),
            "avgSendTime", getAverageSendTime(),
            "pushSuccessRate", getPushSuccessRate(),
            "slowMessages", getCounter("perf:slow"),
            "verySlowMessages", getCounter("perf:very_slow"),
            "offlineFallbacks", getCounter("fallback:offline"),
            "totalRetries", getTotalRetries()
        );
    }

    private long getCounter(String key) {
        AtomicLong counter = counters.get(key);
        return counter != null ? counter.get() : 0;
    }

    private long getTotalRetries() {
        long total = 0;
        for (int i = 1; i <= 5; i++) {
            AtomicLong c = counters.get("retry:" + i);
            if (c != null) total += c.get() * i;
        }
        return total;
    }

    // ==================== 定时清理 ====================

    @Scheduled(fixedRate = 60000)
    public void cleanupOldRecords() {
        int beforeSize = recentRecords.size();
        long oneHourAgo = System.currentTimeMillis() - 3600000;
        recentRecords.removeIf(r -> r.timestamp < oneHourAgo);
        int cleaned = beforeSize - recentRecords.size();
        if (cleaned > 0) {
            log.debug("[Monitor] 清理过期记录: cleaned={}, remaining={}", cleaned, recentRecords.size());
        }
    }

    @Scheduled(fixedRate = 300000)
    public void printStatistics() {
        long total = getCounter("send:total");
        double avgTime = getAverageSendTime();
        double successRate = getPushSuccessRate();
        long slow = getCounter("perf:slow");
        
        log.info("[Monitor] 统计报告: 总发送={}, 平均耗时={}ms, 推送成功率={}%, 慢消息={}", 
                total, String.format("%.2f", avgTime), String.format("%.2f", successRate), slow);
    }

    // ==================== 用户设置 ====================

    public Map<String, Object> getUserSettings(String userId) {
        return Map.of(
            "messageMonitoringEnabled", settings.getOrDefault("msgMonitor:" + userId, false),
            "deleteMonitoringEnabled", settings.getOrDefault("deleteMonitor:" + userId, false),
            "globalMuted", settings.getOrDefault("globalMute:" + userId, false),
            "imDisabled", settings.getOrDefault("imDisabled:" + userId, false),
            "recallDays", settings.getOrDefault("recallDays:" + userId, 259200),
            "recallTrace", settings.getOrDefault("recallTrace:" + userId, true)
        );
    }

    public void setMessageMonitoring(String userId, boolean enabled) {
        settings.put("msgMonitor:" + userId, enabled);
    }

    public boolean isMessageMonitoringEnabled(String userId) {
        Boolean val = (Boolean) settings.getOrDefault("msgMonitor:" + userId, false);
        return val != null ? val : false;
    }

    public boolean isDeleteMonitoringEnabled(String userId) {
        Boolean val = (Boolean) settings.getOrDefault("deleteMonitor:" + userId, false);
        return val != null ? val : false;
    }

    public boolean isGlobalMuted(String userId) {
        Boolean val = (Boolean) settings.getOrDefault("globalMute:" + userId, false);
        return val != null ? val : false;
    }

    public boolean isImDisabled(String userId) {
        Boolean val = (Boolean) settings.getOrDefault("imDisabled:" + userId, false);
        return val != null ? val : false;
    }

    public void setGlobalMute(String userId, boolean muted) {
        settings.put("globalMute:" + userId, muted);
    }

    public void setImDisabled(String userId, boolean disabled) {
        settings.put("imDisabled:" + userId, disabled);
    }

    public void setDeleteMonitoring(String userId, boolean enabled) {
        settings.put("deleteMonitor:" + userId, enabled);
    }

    public void setHistoryTimeLimit(String userId, int days) {
        settings.put("historyLimit:" + userId, days);
    }

    public void setRecallTrace(String userId, boolean show) {
        settings.put("recallTrace:" + userId, show);
    }

    public void setRecallDays(String userId, int days) {
        settings.put("recallDays:" + userId, days);
    }

    public int getRecallDays(String userId) {
        Object val = settings.getOrDefault("recallDays:" + userId, 259200);
        if (val instanceof Integer) {
            return (Integer) val;
        }
        return 259200;
    }

    public void setUserSettings(String userId, Map<String, Object> settingsMap) {
        settingsMap.forEach((key, value) -> {
            settings.put(key + ":" + userId, value);
        });
    }

    // ==================== 内部类 ====================

    private record PerformanceRecord(
        String msgId,
        String userId,
        String toUserId,
        long durationMs,
        boolean success,
        long timestamp
    ) {
        PerformanceRecord {
            // 确保时间戳始终设置
        }
    }

    private static PerformanceRecord createRecord(
        String msgId,
        String userId,
        String toUserId,
        long durationMs,
        boolean success
    ) {
        return new PerformanceRecord(msgId, userId, toUserId, durationMs, success, System.currentTimeMillis());
    }
}
