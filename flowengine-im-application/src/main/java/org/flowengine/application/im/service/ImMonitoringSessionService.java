package org.flowengine.application.im.service;

import cn.hutool.core.collection.CollUtil;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MonitoringCheckDTO;
import org.flowengine.application.im.dto.MonitoringOperationDTO;
import org.flowengine.application.im.dto.MonitoringSessionDTO;
import org.flowengine.application.im.dto.MonitoringSessionListDTO;
import org.flowengine.infrastructure.im.cache.ImMultiLevelCacheService;
import org.flowengine.infrastructure.im.config.ImIdempotencyService;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.flowengine.infrastructure.im.config.ImSecurityUtil;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * IM监控会话服务
 *
 * @author 陈伟华
 */
@Slf4j
@Service
public class ImMonitoringSessionService {

    private static final String MONITORING_KEY_PREFIX = ImRedisConfig.CACHE_MONITORING;
    private static final String MONITORING_SESSION_CACHE_PREFIX = ImRedisConfig.CACHE_KEY_PREFIX + "monitoring:session:";
    private static final int MAX_MONITORING_PER_USER = 50;

    private final RedisTemplate<String, Object> redisTemplate;
    private final SetOperations<String, Object> setOps;
    private final ImMultiLevelCacheService cacheService;
    private final ImSecurityUtil securityUtil;
    private final ImIdempotencyService idempotencyService;

    private final Counter monitoringListCounter;
    private final Counter monitoringAddCounter;
    private final Counter monitoringRemoveCounter;
    private final Timer monitoringOperationTimer;

    public ImMonitoringSessionService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            ImMultiLevelCacheService cacheService,
            ImSecurityUtil securityUtil,
            ImIdempotencyService idempotencyService,
            MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.setOps = redisTemplate.opsForSet();
        this.cacheService = cacheService;
        this.securityUtil = securityUtil;
        this.idempotencyService = idempotencyService;

        this.monitoringListCounter = Counter.builder("im.monitoring.list")
                .tag("module", "monitoring")
                .description("监控会话列表查询次数")
                .register(meterRegistry);

        this.monitoringAddCounter = Counter.builder("im.monitoring.add")
                .tag("module", "monitoring")
                .description("添加监控次数")
                .register(meterRegistry);

        this.monitoringRemoveCounter = Counter.builder("im.monitoring.remove")
                .tag("module", "monitoring")
                .description("移除监控次数")
                .register(meterRegistry);

        this.monitoringOperationTimer = Timer.builder("im.monitoring.operations")
                .tag("module", "monitoring")
                .description("监控操作耗时")
                .register(meterRegistry);
    }

    public MonitoringSessionListDTO getMonitoringSessionList(String userId) {
        return monitoringOperationTimer.record(() -> {
            log.debug("[IM-Monitoring] 获取监控会话列表: userId={}", userId);

            if (securityUtil.isRateLimited("monitoring:list:" + userId, 60, 60)) {
                log.warn("[IM-Monitoring] 监控列表查询限流: userId={}", userId);
                return new MonitoringSessionListDTO(0, Collections.emptyList());
            }

            monitoringListCounter.increment();

            String monitoringKey = MONITORING_KEY_PREFIX + userId;

            Set<Object> monitoredUserIds = setOps.members(monitoringKey);
            if (CollUtil.isEmpty(monitoredUserIds)) {
                log.debug("[IM-Monitoring] 用户未监控任何用户: userId={}", userId);
                return new MonitoringSessionListDTO(0, Collections.emptyList());
            }

            List<String> userIds = monitoredUserIds.stream()
                    .map(Object::toString)
                    .toList();

            List<MonitoringSessionDTO> sessions = new ArrayList<>();
            for (String monitoredUserId : userIds) {
                MonitoringSessionDTO session = buildMonitoringSession(userId, monitoredUserId);
                if (session != null) {
                    sessions.add(session);
                }
            }

            sessions.sort((a, b) -> {
                LocalDateTime aTime = a.getLastMessageTime();
                LocalDateTime bTime = b.getLastMessageTime();
                if (aTime == null && bTime == null) return 0;
                if (aTime == null) return 1;
                if (bTime == null) return -1;
                return bTime.compareTo(aTime);
            });

            log.info("[IM-Monitoring] 获取监控会话列表完成: userId={}, count={}", userId, sessions.size());
            return new MonitoringSessionListDTO(sessions.size(), sessions);
        });
    }

    public MonitoringOperationDTO addMonitoring(String userId, String targetUserId) {
        return monitoringOperationTimer.record(() -> {
            log.info("[IM-Monitoring] 添加监控请求: userId={}, targetUserId={}", userId, targetUserId);

            if (userId == null || targetUserId == null || userId.equals(targetUserId)) {
                log.warn("[IM-Monitoring] 参数无效: userId={}, targetUserId={}", userId, targetUserId);
                return new MonitoringOperationDTO(false, "参数无效，不能监控自己", "add", targetUserId);
            }

            String idempotentKey = idempotencyService.generateKey("monitoring", userId, targetUserId, "add");
            if (!idempotencyService.tryAcquire(idempotentKey, 10)) {
                log.warn("[IM-Monitoring] 添加监控请求重复: userId={}, targetUserId={}", userId, targetUserId);
                return new MonitoringOperationDTO(false, "请求正在处理中，请勿重复提交", "add", targetUserId);
            }

            try {
                if (securityUtil.isRateLimited("monitoring:add:" + userId, 30, 60)) {
                    log.warn("[IM-Monitoring] 添加监控限流: userId={}", userId);
                    return new MonitoringOperationDTO(false, "操作过于频繁，请稍后再试", "add", targetUserId);
                }

                String monitoringKey = MONITORING_KEY_PREFIX + userId;

                Long currentCount = setOps.size(monitoringKey);
                if (currentCount != null && currentCount >= MAX_MONITORING_PER_USER) {
                    log.warn("[IM-Monitoring] 监控数量已达上限: userId={}, count={}", userId, currentCount);
                    return new MonitoringOperationDTO(false, "监控数量已达上限（" + MAX_MONITORING_PER_USER + "个）", "add", targetUserId);
                }

                Boolean isMember = setOps.isMember(monitoringKey, targetUserId);
                if (Boolean.TRUE.equals(isMember)) {
                    log.debug("[IM-Monitoring] 已监控该用户: userId={}, targetUserId={}", userId, targetUserId);
                    return new MonitoringOperationDTO(true, "已监控该用户", "add", targetUserId);
                }

                String lockKey = "monitoring:add:" + userId + ":" + targetUserId;
                String lockValue = securityUtil.tryLock(lockKey, 10, 3);
                if (lockValue == null) {
                    log.warn("[IM-Monitoring] 获取分布式锁失败: userId={}, targetUserId={}", userId, targetUserId);
                    return new MonitoringOperationDTO(false, "系统繁忙，请稍后再试", "add", targetUserId);
                }

                try {
                    Long result = setOps.add(monitoringKey, targetUserId);
                    if (result != null && result > 0) {
                        redisTemplate.expire(monitoringKey, Duration.ofDays(30));

                        cacheService.evict(MONITORING_SESSION_CACHE_PREFIX, userId);

                        monitoringAddCounter.increment();
                        log.info("[IM-Monitoring] 添加监控成功: userId={}, targetUserId={}", userId, targetUserId);
                        return new MonitoringOperationDTO(true, "监控添加成功", "add", targetUserId);
                    } else {
                        return new MonitoringOperationDTO(false, "监控添加失败", "add", targetUserId);
                    }
                } finally {
                    securityUtil.unlock(lockValue);
                }
            } finally {
                idempotencyService.release(idempotentKey);
            }
        });
    }

    public MonitoringOperationDTO removeMonitoring(String userId, String targetUserId) {
        return monitoringOperationTimer.record(() -> {
            log.info("[IM-Monitoring] 移除监控请求: userId={}, targetUserId={}", userId, targetUserId);

            if (userId == null || targetUserId == null) {
                log.warn("[IM-Monitoring] 参数无效: userId={}, targetUserId={}", userId, targetUserId);
                return new MonitoringOperationDTO(false, "参数无效", "remove", targetUserId);
            }

            String idempotentKey = idempotencyService.generateKey("monitoring", userId, targetUserId, "remove");
            if (!idempotencyService.tryAcquire(idempotentKey, 10)) {
                log.warn("[IM-Monitoring] 移除监控请求重复: userId={}, targetUserId={}", userId, targetUserId);
                return new MonitoringOperationDTO(false, "请求正在处理中，请勿重复提交", "remove", targetUserId);
            }

            try {
                if (securityUtil.isRateLimited("monitoring:remove:" + userId, 30, 60)) {
                    log.warn("[IM-Monitoring] 移除监控限流: userId={}", userId);
                    return new MonitoringOperationDTO(false, "操作过于频繁，请稍后再试", "remove", targetUserId);
                }

                String monitoringKey = MONITORING_KEY_PREFIX + userId;

                String lockKey = "monitoring:remove:" + userId + ":" + targetUserId;
                String lockValue = securityUtil.tryLock(lockKey, 10, 3);
                if (lockValue == null) {
                    log.warn("[IM-Monitoring] 获取分布式锁失败: userId={}, targetUserId={}", userId, targetUserId);
                    return new MonitoringOperationDTO(false, "系统繁忙，请稍后再试", "remove", targetUserId);
                }

                try {
                    Long result = setOps.remove(monitoringKey, targetUserId);
                    if (result != null && result > 0) {
                        cacheService.evict(MONITORING_SESSION_CACHE_PREFIX, userId);

                        monitoringRemoveCounter.increment();
                        log.info("[IM-Monitoring] 移除监控成功: userId={}, targetUserId={}", userId, targetUserId);
                        return new MonitoringOperationDTO(true, "监控已移除", "remove", targetUserId);
                    } else {
                        log.debug("[IM-Monitoring] 未监控该用户: userId={}, targetUserId={}", userId, targetUserId);
                        return new MonitoringOperationDTO(true, "未监控该用户", "remove", targetUserId);
                    }
                } finally {
                    securityUtil.unlock(lockValue);
                }
            } finally {
                idempotencyService.release(idempotentKey);
            }
        });
    }

    public MonitoringCheckDTO isMonitoring(String userId, String targetUserId) {
        log.debug("[IM-Monitoring] 检查监控状态: userId={}, targetUserId={}", userId, targetUserId);

        if (userId == null || targetUserId == null) {
            return new MonitoringCheckDTO(targetUserId, false);
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Boolean isMember = setOps.isMember(monitoringKey, targetUserId);

        return new MonitoringCheckDTO(targetUserId, Boolean.TRUE.equals(isMember));
    }

    public List<String> getMonitoredUserIds(String userId) {
        if (userId == null) {
            return Collections.emptyList();
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Set<Object> members = setOps.members(monitoringKey);

        if (CollUtil.isEmpty(members)) {
            return Collections.emptyList();
        }

        return members.stream()
                .map(Object::toString)
                .toList();
    }

    public long getMonitoringCount(String userId) {
        if (userId == null) {
            return 0;
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Long size = setOps.size(monitoringKey);
        return size != null ? size : 0;
    }

    private MonitoringSessionDTO buildMonitoringSession(String userId, String monitoredUserId) {
        try {
            return new MonitoringSessionDTO(
                    "monitor_" + monitoredUserId,
                    userId,
                    monitoredUserId,
                    "User_" + monitoredUserId,
                    null,
                    "friend",
                    LocalDateTime.now(),
                    0,
                    false,
                    false
            );
        } catch (RuntimeException e) {
            log.error("[IM-Monitoring] 构建监控会话信息失败(运行时异常): userId={}, monitoredUserId={}", userId, monitoredUserId, e);
            return null;
        }
    }
}
