package org.flowengine.application.im.service;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MonitoringOperationDTO;
import org.flowengine.im.domain.repository.ImIdempotencyPort;
import org.flowengine.im.domain.repository.ImMonitoringOperationPort;
import org.flowengine.im.domain.repository.ImMultiLevelCachePort;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;

/**
 * 20261227-chenweihua：监控关系写操作的确定性领域服务，供 Action Mesh 执行器委派。
 *
 * <p>将实际 Redis/DB 写入从 {@code ImMonitoringSessionService} 拆出，使授权门禁服务与
 * Action 执行器之间不形成 Spring 构造器循环依赖；业务规则（不能监控自己、上限 50、
 * 30 次/60 秒限流、幂等与分布式锁）逐字保留，权限与 Policy 判定由上游门禁与网关统一承担。
 */
@Slf4j
@Service
public class ImMonitoringWriteService {

    private static final String MONITORING_KEY_PREFIX = ImRedisConfig.CACHE_MONITORING;
    private static final Duration MONITORING_TTL = Duration.ofDays(30);
    private static final String MONITORING_SESSION_CACHE_PREFIX = ImRedisConfig.CACHE_KEY_PREFIX + "monitoring:session:";
    private static final int MAX_MONITORING_PER_USER = 50;

    private final RedisTemplate<String, Object> redisTemplate;
    private final SetOperations<String, Object> setOps;
    private final ImMultiLevelCachePort cacheService;
    private final ImSecurityPort securityUtil;
    private final ImIdempotencyPort idempotencyService;
    private final ImMonitoringOperationPort monitoringOperationPort;
    private final Counter monitoringAddCounter;
    private final Counter monitoringRemoveCounter;
    private final Timer monitoringWriteTimer;

    public ImMonitoringWriteService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            ImMultiLevelCachePort cacheService,
            ImSecurityPort securityUtil,
            ImIdempotencyPort idempotencyService,
            ImMonitoringOperationPort monitoringOperationPort,
            MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.setOps = redisTemplate.opsForSet();
        this.cacheService = cacheService;
        this.securityUtil = securityUtil;
        this.idempotencyService = idempotencyService;
        this.monitoringOperationPort = monitoringOperationPort;
        this.monitoringAddCounter = Counter.builder("im.monitoring.add")
                .tag("module", "monitoring").description("添加监控次数").register(meterRegistry);
        this.monitoringRemoveCounter = Counter.builder("im.monitoring.remove")
                .tag("module", "monitoring").description("移除监控次数").register(meterRegistry);
        this.monitoringWriteTimer = Timer.builder("im.monitoring.operations")
                .tag("module", "monitoring").description("监控操作耗时").register(meterRegistry);
    }

    /** 经 Action Gateway 闸门放行后调用，args 至少包含 actorId 与 targetUserId。 */
    public Map<String, Object> applyAdd(Map<String, Object> args) {
        MonitoringOperationDTO result = monitoringWriteTimer.record(() ->
                addMonitoring(str(args.get("actorId")), str(args.get("targetUserId"))));
        return toResult(result);
    }

    /** 经 Action Gateway 闸门放行后调用，args 至少包含 actorId 与 targetUserId。 */
    public Map<String, Object> applyRemove(Map<String, Object> args) {
        MonitoringOperationDTO result = monitoringWriteTimer.record(() ->
                removeMonitoring(str(args.get("actorId")), str(args.get("targetUserId"))));
        return toResult(result);
    }

    private Map<String, Object> toResult(MonitoringOperationDTO dto) {
        return Map.of(
                "success", dto.success(),
                "message", dto.message() == null ? "" : dto.message(),
                "operationType", dto.operationType() == null ? "" : dto.operationType(),
                "targetUserId", dto.targetUserId() == null ? "" : dto.targetUserId());
    }

    private MonitoringOperationDTO addMonitoring(String userId, String targetUserId) {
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
                    redisTemplate.expire(monitoringKey, MONITORING_TTL);
                    cacheService.evict(MONITORING_SESSION_CACHE_PREFIX, userId);
                    persistAdd(userId, targetUserId);
                    monitoringAddCounter.increment();
                    log.info("[IM-Monitoring] 添加监控成功: userId={}, targetUserId={}", userId, targetUserId);
                    return new MonitoringOperationDTO(true, "监控添加成功", "add", targetUserId);
                }
                return new MonitoringOperationDTO(false, "监控添加失败", "add", targetUserId);
            } finally {
                securityUtil.unlock(lockValue);
            }
        } finally {
            idempotencyService.release(idempotentKey);
        }
    }

    private MonitoringOperationDTO removeMonitoring(String userId, String targetUserId) {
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
                    persistRemove(userId, targetUserId);
                    monitoringRemoveCounter.increment();
                    log.info("[IM-Monitoring] 移除监控成功: userId={}, targetUserId={}", userId, targetUserId);
                    return new MonitoringOperationDTO(true, "监控已移除", "remove", targetUserId);
                }
                log.debug("[IM-Monitoring] 未监控该用户: userId={}, targetUserId={}", userId, targetUserId);
                return new MonitoringOperationDTO(true, "未监控该用户", "remove", targetUserId);
            } finally {
                securityUtil.unlock(lockValue);
            }
        } finally {
            idempotencyService.release(idempotentKey);
        }
    }

    private void persistAdd(String userId, String targetUserId) {
        try {
            monitoringOperationPort.persistMonitoring(userId, targetUserId);
        } catch (Exception e) {
            log.error("[IM-Monitoring] 监控关系持久化失败(Redis 已写入): userId={}, targetUserId={}",
                    userId, targetUserId, e);
        }
    }

    private void persistRemove(String userId, String targetUserId) {
        try {
            monitoringOperationPort.deleteMonitoring(userId, targetUserId);
        } catch (Exception e) {
            log.error("[IM-Monitoring] 监控关系持久化删除失败(Redis 已删除): userId={}, targetUserId={}",
                    userId, targetUserId, e);
        }
    }

    private static String str(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
