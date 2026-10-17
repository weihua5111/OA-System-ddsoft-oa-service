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
import org.flowengine.infrastructure.im.service.ImMonitoringOperationDomainService;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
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

    /**
     * 监控关系的 Redis 存活期。
     * <p>
     * 20261017-chenweihua：原先散落在写入路径里的裸 {@code Duration.ofDays(30)}，
     * 现在 DB 兜底也要用同一个 TTL（回写 Redis），两处口径必须一致，
     * 否则「正常写入 30 天、兜底回填 N 天」会让同一份关系出现两套过期语义。
     */
    private static final Duration MONITORING_TTL = Duration.ofDays(30);
    private static final String MONITORING_SESSION_CACHE_PREFIX = ImRedisConfig.CACHE_KEY_PREFIX + "monitoring:session:";
    private static final int MAX_MONITORING_PER_USER = 50;

    private final RedisTemplate<String, Object> redisTemplate;
    private final SetOperations<String, Object> setOps;
    private final ImMultiLevelCacheService cacheService;
    private final ImSecurityUtil securityUtil;
    private final ImIdempotencyService idempotencyService;
    /**
     * 20261017-chenweihua：监控关系此前只写 Redis Set，im_monitoring_operation 表从未被写入，
     * Redis 一过期（下面固定 30 天）或被清掉，用户监控关系就整体消失且无法恢复。
     * 这里注入领域服务补上持久化，Redis 继续承担热路径，DB 作为兜底。
     */
    private final ImMonitoringOperationDomainService monitoringOperationDomainService;

    private final Counter monitoringListCounter;
    private final Counter monitoringAddCounter;
    private final Counter monitoringRemoveCounter;
    private final Timer monitoringOperationTimer;

    public ImMonitoringSessionService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            ImMultiLevelCacheService cacheService,
            ImSecurityUtil securityUtil,
            ImIdempotencyService idempotencyService,
            ImMonitoringOperationDomainService monitoringOperationDomainService,
            MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.setOps = redisTemplate.opsForSet();
        this.cacheService = cacheService;
        this.securityUtil = securityUtil;
        this.idempotencyService = idempotencyService;
        this.monitoringOperationDomainService = monitoringOperationDomainService;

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
            List<String> userIds;
            if (CollUtil.isEmpty(monitoredUserIds)) {
                // 20261017-chenweihua：Redis 空不等于用户没监控。这个 key 固定 30 天过期，
                // 过期或被清之后原来直接返回空列表，用户的监控关系就无声消失了。
                // 这里回落到 DB 兜底，DB 也没有才算真的没有。
                userIds = loadPersistedMonitoredUserIds(userId);
                if (userIds.isEmpty()) {
                    log.debug("[IM-Monitoring] 用户未监控任何用户: userId={}", userId);
                    return new MonitoringSessionListDTO(0, Collections.emptyList());
                }
            } else {
                userIds = monitoredUserIds.stream()
                        .map(Object::toString)
                        .toList();
            }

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
                        redisTemplate.expire(monitoringKey, MONITORING_TTL);

                        cacheService.evict(MONITORING_SESSION_CACHE_PREFIX, userId);

                        persistAdd(userId, targetUserId);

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

                        persistRemove(userId, targetUserId);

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

        // 20261017-chenweihua：同 getMonitoringSessionList，Redis 未命中时回落 DB 兜底
        if (CollUtil.isEmpty(members)) {
            return loadPersistedMonitoredUserIds(userId);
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

    /**
     * 20261017-chenweihua：把监控关系落库。
     * <p>
     * 这里刻意不让异常冒泡：Redis 写入此刻已经成功，一旦抛出，接口会返回「添加监控失败」，
     * 但关系其实已经进了 Redis，客户端看到的结果和真实状态正好相反，比单纯写失败更难排查。
     * 因此只记 ERROR 日志交由告警兜住，接口语义维持「Redis 写成功即成功」，DB 是兜底而不是前置条件。
     */
    private void persistAdd(String userId, String targetUserId) {
        try {
            monitoringOperationDomainService.addMonitoring(userId, targetUserId);
        } catch (Exception e) {
            log.error("[IM-Monitoring] 监控关系持久化失败(Redis 已写入): userId={}, targetUserId={}",
                    userId, targetUserId, e);
        }
    }

    private void persistRemove(String userId, String targetUserId) {
        try {
            monitoringOperationDomainService.removeMonitoring(userId, targetUserId);
        } catch (Exception e) {
            log.error("[IM-Monitoring] 监控关系持久化删除失败(Redis 已删除): userId={}, targetUserId={}",
                    userId, targetUserId, e);
        }
    }

    /**
     * Redis 未命中时从 DB 兜底读取监控对象ID。
     * <p>
     * 这里用 lambda 取 targetUserId 而不直接引用领域层的 MonitoringSessionDTO：
     * 同名 DTO 在 application 和 im-api 两个包里各有一份，写全限定名会很啰嗦，直接写类型则撞名。
     */
    private List<String> loadPersistedMonitoredUserIds(String userId) {
        try {
            List<String> ids = monitoringOperationDomainService.getMonitoringList(userId).stream()
                    .map(session -> session.getTargetUserId())
                    .filter(Objects::nonNull)
                    .toList();
            // 20261017-chenweihua：兜底读到后必须回写 Redis，否则 key 一过期就每次都打 DB，
            // 而 Redis 永远补不回来 —— 监控会话的 Redis 热路径等于白建，且列表接口退化成纯 DB 查询。
            // 回写 TTL 与写入路径保持同一个 30 天口径，避免兜底写出与正常写入两套过期语义。
            if (!ids.isEmpty()) {
                try {
                    String key = MONITORING_KEY_PREFIX + userId;
                    setOps.add(key, ids.toArray());
                    redisTemplate.expire(key, MONITORING_TTL);
                    log.info("[IM-Monitoring] DB 兜底命中，已回填 Redis: userId={}, count={}", userId, ids.size());
                } catch (Exception ex) {
                    // 回填失败不影响本次返回：DB 数据已经拿到了，Redis 只是缓存
                    log.warn("[IM-Monitoring] 回填 Redis 失败: userId={}, error={}", userId, ex.getMessage());
                }
            }
            return ids;
        } catch (Exception e) {
            log.warn("[IM-Monitoring] 监控关系 DB 兜底读取失败: userId={}, error={}", userId, e.getMessage());
            return Collections.emptyList();
        }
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
