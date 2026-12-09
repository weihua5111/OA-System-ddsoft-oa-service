package org.flowengine.infrastructure.im.config;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImDynamicConfigMonitorPort;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * IM动态配置监控服务
 * <p>
 * 功能说明：
 * 1. 定期监控在线用户数变化
 * 2. 根据在线用户数自动调整系统配置
 * 3. 避免频繁配置调整（滞后因子）
 * 4. 记录配置变更历史和统计信息
 * <p>
 * 监控策略：
 * - 每隔指定间隔检查一次在线用户数
 * - 当用户数跨越规模边界时触发配置调整
 * - 使用滞后因子避免频繁调整
 *
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "flowengine.im", name = "dynamic-config-enabled", havingValue = "true")
public class ImDynamicConfigMonitor implements ImDynamicConfigMonitorPort {

    private final ImDynamicConfigService dynamicConfigService;
    private final ImSseService sseService;
    private final ImWebSocketSessionRegistry wsRegistry;
    private final ImPushBackPressureService backPressureService;
    private final ImRealtimePushService realtimePushService;

    /** 监控间隔（秒） */
    private volatile long monitorIntervalSeconds = 30;

    /** 滞后因子（0-1），避免频繁调整 */
    private volatile double adjustmentLag = 0.1;

    /** 上次记录的在线用户数 */
    private volatile int lastOnlineUsers = 0;

    /** 上次配置调整时间 */
    private volatile long lastConfigChangeTime = 0;

    /** 最小配置调整间隔（毫秒），避免频繁调整 */
    private static final long MIN_CONFIG_CHANGE_INTERVAL = 60000; // 1分钟

    /** 监控执行器 */
    private ScheduledExecutorService monitorExecutor;

    @PostConstruct
    public void init() {
        // 创建监控执行器
        monitorExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "im-dynamic-config-monitor");
            t.setDaemon(true);
            return t;
        });

        // 启动监控任务
        monitorExecutor.scheduleAtFixedRate(
                this::monitorAndAdjust,
                monitorIntervalSeconds,
                monitorIntervalSeconds,
                TimeUnit.SECONDS
        );

        log.info("[DynamicConfigMonitor] 动态配置监控服务已启动，监控间隔: {}秒", monitorIntervalSeconds);
    }

    @PreDestroy
    public void shutdown() {
        if (monitorExecutor != null && !monitorExecutor.isShutdown()) {
            monitorExecutor.shutdown();
            try {
                if (!monitorExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    monitorExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                monitorExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        log.info("[DynamicConfigMonitor] 动态配置监控服务已关闭");
    }

    /**
     * 监控并调整配置
     */
    private void monitorAndAdjust() {
        try {
            // 获取当前在线用户数
            int currentOnlineUsers = getCurrentOnlineUsers();

            // 检查是否需要调整配置
            if (shouldAdjustConfig(currentOnlineUsers)) {
                adjustConfig(currentOnlineUsers);
            }

            lastOnlineUsers = currentOnlineUsers;

        } catch (Exception e) {
            log.error("[DynamicConfigMonitor] 监控调整配置时发生异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 获取当前在线用户数
     */
    private int getCurrentOnlineUsers() {
        // 统计SSE和WebSocket的在线用户数
        int sseUsers = sseService.getOnlineUsers().size();
        int wsUsers = wsRegistry.onlineCount();

        // 去重合并（实际应用中可能需要更精确的去重逻辑）
        int totalUsers = Math.max(sseUsers, wsUsers);

        log.debug("[DynamicConfigMonitor] 当前在线用户数: SSE={}, WebSocket={}, 总计={}",
                sseUsers, wsUsers, totalUsers);

        return totalUsers;
    }

    /**
     * 判断是否需要调整配置
     */
    private boolean shouldAdjustConfig(int currentOnlineUsers) {
        // 检查最小调整间隔
        long now = System.currentTimeMillis();
        if (now - lastConfigChangeTime < MIN_CONFIG_CHANGE_INTERVAL) {
            log.debug("[DynamicConfigMonitor] 距离上次配置调整时间不足，跳过本次检查");
            return false;
        }

        // 获取当前用户规模
        ImDynamicConfigService.UserScale currentScale = dynamicConfigService.getCurrentScale();
        ImDynamicConfigService.UserScale newScale = ImDynamicConfigService.UserScale.getScale(currentOnlineUsers);

        // 如果规模没有变化，不需要调整
        if (currentScale == newScale) {
            return false;
        }

        // 应用滞后因子，避免频繁调整
        int threshold = (int) (currentScale.maxUsers * (1 - adjustmentLag));
        if (currentScale == ImDynamicConfigService.UserScale.SMALL && currentOnlineUsers < threshold) {
            log.debug("[DynamicConfigMonitor] 用户数未达到调整阈值: current={}, threshold={}",
                    currentOnlineUsers, threshold);
            return false;
        }

        return true;
    }

    /**
     * 调整配置
     */
    private void adjustConfig(int currentOnlineUsers) {
        String reason = String.format("在线用户数变化: %d -> %d", lastOnlineUsers, currentOnlineUsers);

        // 更新动态配置
        boolean configChanged = dynamicConfigService.updateOnlineUsers(currentOnlineUsers, reason);

        if (configChanged) {
            lastConfigChangeTime = System.currentTimeMillis();

            // 通知各个服务响应配置变更
            notifyServicesConfigChanged();

            log.info("[DynamicConfigMonitor] 配置调整完成: 在线用户数={}, 当前规模={}",
                    currentOnlineUsers, dynamicConfigService.getCurrentScale().name());
        }
    }

    /**
     * 通知各个服务响应配置变更
     */
    private void notifyServicesConfigChanged() {
        try {
            sseService.onDynamicConfigChanged();
            wsRegistry.onDynamicConfigChanged();
            backPressureService.onDynamicConfigChanged();
            realtimePushService.onDynamicConfigChanged();
        } catch (Exception e) {
            log.error("[DynamicConfigMonitor] 通知服务配置变更时发生异常: {}", e.getMessage(), e);
        }
    }

    /**
     * 手动触发配置检查和调整
     */
    public void manualCheckAndAdjust() {
        log.info("[DynamicConfigMonitor] 手动触发配置检查");
        monitorAndAdjust();
    }

    /**
     * 设置监控间隔
     */
    public void setMonitorIntervalSeconds(long intervalSeconds) {
        this.monitorIntervalSeconds = intervalSeconds;
        log.info("[DynamicConfigMonitor] 监控间隔已更新: {}秒", intervalSeconds);

        // 重启监控任务
        if (monitorExecutor != null && !monitorExecutor.isShutdown()) {
            monitorExecutor.shutdown();
            try {
                if (!monitorExecutor.awaitTermination(5, TimeUnit.SECONDS)) {
                    monitorExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                monitorExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }

            // 重新启动
            init();
        }
    }

    /**
     * 设置滞后因子
     */
    public void setAdjustmentLag(double lag) {
        if (lag < 0 || lag > 1) {
            throw new IllegalArgumentException("滞后因子必须在0-1之间");
        }
        this.adjustmentLag = lag;
        log.info("[DynamicConfigMonitor] 滞后因子已更新: {}", lag);
    }

    /**
     * 获取监控统计信息
     */
    public java.util.Map<String, Object> getStats() {
        return java.util.Map.of(
                "monitorIntervalSeconds", monitorIntervalSeconds,
                "adjustmentLag", adjustmentLag,
                "lastOnlineUsers", lastOnlineUsers,
                "lastConfigChangeTime", lastConfigChangeTime,
                "currentScale", dynamicConfigService.getCurrentScale().name(),
                "configChangeCount", dynamicConfigService.getConfigChangeCount(),
                "isMonitorRunning", monitorExecutor != null && !monitorExecutor.isShutdown()
        );
    }
}
