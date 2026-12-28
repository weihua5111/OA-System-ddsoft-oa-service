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
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.im.domain.repository.ImMultiLevelCachePort;
import org.flowengine.infrastructure.im.config.ImRedisConfig;
import org.flowengine.im.domain.repository.ImIdempotencyPort;
import org.flowengine.im.domain.repository.ImPolicyDecisionPort;
import org.flowengine.im.domain.repository.ImSecurityPort;
import org.flowengine.im.domain.repository.ImMonitoringOperationPort;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * IM监控会话服务
 *
 */
@Slf4j
@Service
public class ImMonitoringSessionService {

    private static final String MONITORING_KEY_PREFIX = ImRedisConfig.CACHE_MONITORING;

    /**
     * 监控关系的 Redis 存活期。
     * <p>
     * 原先散落在写入路径里的裸 {@code Duration.ofDays(30)}，
     * 现在 DB 兜底也要用同一个 TTL（回写 Redis），两处口径必须一致，
     * 否则「正常写入 30 天、兜底回填 N 天」会让同一份关系出现两套过期语义。
     */
    private static final Duration MONITORING_TTL = Duration.ofDays(30);
    private static final String MONITORING_SESSION_CACHE_PREFIX = ImRedisConfig.CACHE_KEY_PREFIX + "monitoring:session:";
    /** 20261227-chenweihua：监控管理统一权限口径，与 Controller @SaCheckPermission 及 Manifest 同源。 */
    private static final String PERM_MONITORING_MANAGE = "im:monitoring:manage";

    private final RedisTemplate<String, Object> redisTemplate;
    private final SetOperations<String, Object> setOps;
    private final ImMultiLevelCachePort cacheService;
    private final ImSecurityPort securityUtil;
    private final ImIdempotencyPort idempotencyService;
    private final ImPolicyDecisionPort policyPort;
    /**
     * 监控关系此前只写 Redis Set，im_monitoring_operation 表从未被写入，
     * Redis 一过期（下面固定 30 天）或被清掉，用户监控关系就整体消失且无法恢复。
     * 这里注入领域服务补上持久化，Redis 继续承担热路径，DB 作为兜底。
     */
    private final ImMonitoringOperationPort monitoringOperationPort;

    private final Counter monitoringListCounter;
    private final Timer monitoringOperationTimer;

    public ImMonitoringSessionService(
            @Qualifier("imRedisTemplate") RedisTemplate<String, Object> redisTemplate,
            ImMultiLevelCachePort cacheService,
            ImSecurityPort securityUtil,
            ImIdempotencyPort idempotencyService,
            ImPolicyDecisionPort policyPort,
            ImMonitoringOperationPort monitoringOperationPort,
            MeterRegistry meterRegistry) {
        this.redisTemplate = redisTemplate;
        this.setOps = redisTemplate.opsForSet();
        this.cacheService = cacheService;
        this.securityUtil = securityUtil;
        this.idempotencyService = idempotencyService;
        this.policyPort = policyPort;
        this.monitoringOperationPort = monitoringOperationPort;

        this.monitoringListCounter = Counter.builder("im.monitoring.list")
                .tag("module", "monitoring")
                .description("监控会话列表查询次数")
                .register(meterRegistry);

        this.monitoringOperationTimer = Timer.builder("im.monitoring.operations")
                .tag("module", "monitoring")
                .description("监控操作耗时")
                .register(meterRegistry);
    }

    /**
     * 20261227-chenweihua：监督式授权判定经 Policy Kernel 落 sys_policy_decision_log，
     * DENY 一律抛 ServiceException，禁止仅凭 @SaCheckLogin 放行任意 targetUserId。
     */
    private void enforcePolicy(String action, String actorId, String targetUserId) {
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("action", action);
        request.put("resourceType", "ImUser");
        request.put("resourceId", targetUserId == null ? "" : targetUserId);
        request.put("permission", PERM_MONITORING_MANAGE);
        Map<String, Object> facts = new LinkedHashMap<>();
        facts.put("actorId", actorId);
        facts.put("targetId", targetUserId);
        facts.put("relation", "monitoring");
        request.put("facts", facts);
        Map<String, Object> decision = policyPort.decideRuntime(request);
        if (decision == null || "DENY".equals(String.valueOf(decision.get("decision")))) {
            String reason = decision == null ? "no decision" : String.valueOf(decision.getOrDefault("reason", "policy denied"));
            throw new ServiceException("[IM_POLICY_DENY] " + action + ": " + reason);
        }
    }

    public MonitoringSessionListDTO getMonitoringSessionList(String userId) {
        return monitoringOperationTimer.record(() -> {
            enforcePolicy("im.monitoring.list", userId, null);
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
                // Redis 空不等于用户没监控。这个 key 固定 30 天过期，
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

    /**
     * 20261227-chenweihua：先经 Policy Kernel 决策，再经 Action Mesh 执行写动作，
     * 由网关统一落 sys_action_invocation、HITL 与事件 Outbox；实际业务写入在
     * ImMonitoringWriteService 内执行，业务规则逐字保留。
     */
    public MonitoringOperationDTO addMonitoring(String userId, String targetUserId) {
        return monitoringOperationTimer.record(() -> {
            enforcePolicy("im.monitoring.add", userId, targetUserId);
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("actorId", userId);
            args.put("targetUserId", targetUserId);
            String requestKey = idempotencyService.generateKey("monitoring", userId, targetUserId, "add");
            Map<String, Object> result = policyPort.invokeAction("im.monitoring.add", requestKey, args, "studio-rest");
            return toOperationDTO(result, "add", targetUserId);
        });
    }

    /** 20261227-chenweihua：移除监控同样经 Policy Kernel + Action Mesh 审计闸门。 */
    public MonitoringOperationDTO removeMonitoring(String userId, String targetUserId) {
        return monitoringOperationTimer.record(() -> {
            enforcePolicy("im.monitoring.remove", userId, targetUserId);
            Map<String, Object> args = new LinkedHashMap<>();
            args.put("actorId", userId);
            args.put("targetUserId", targetUserId);
            String requestKey = idempotencyService.generateKey("monitoring", userId, targetUserId, "remove");
            Map<String, Object> result = policyPort.invokeAction("im.monitoring.remove", requestKey, args, "studio-rest");
            return toOperationDTO(result, "remove", targetUserId);
        });
    }

    private static MonitoringOperationDTO toOperationDTO(Map<String, Object> result, String op, String targetUserId) {
        if (result == null) {
            throw new ServiceException("[IM_MONITORING_EMPTY_RESULT] 监控写动作未返回结果");
        }
        return new MonitoringOperationDTO(
                Boolean.TRUE.equals(result.get("success")),
                String.valueOf(result.getOrDefault("message", "")),
                op,
                String.valueOf(result.getOrDefault("targetUserId", targetUserId == null ? "" : targetUserId)));
    }

    public MonitoringCheckDTO isMonitoring(String userId, String targetUserId) {
        log.debug("[IM-Monitoring] 检查监控状态: userId={}, targetUserId={}", userId, targetUserId);
        enforcePolicy("im.monitoring.check", userId, targetUserId);

        if (userId == null || targetUserId == null) {
            return new MonitoringCheckDTO(targetUserId, false);
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Boolean isMember = setOps.isMember(monitoringKey, targetUserId);

        return new MonitoringCheckDTO(targetUserId, Boolean.TRUE.equals(isMember));
    }

    public List<String> getMonitoredUserIds(String userId) {
        enforcePolicy("im.monitoring.users", userId, null);
        if (userId == null) {
            return Collections.emptyList();
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Set<Object> members = setOps.members(monitoringKey);

        // 同 getMonitoringSessionList，Redis 未命中时回落 DB 兜底
        if (CollUtil.isEmpty(members)) {
            return loadPersistedMonitoredUserIds(userId);
        }

        return members.stream()
                .map(Object::toString)
                .toList();
    }

    public long getMonitoringCount(String userId) {
        enforcePolicy("im.monitoring.count", userId, null);
        if (userId == null) {
            return 0;
        }

        String monitoringKey = MONITORING_KEY_PREFIX + userId;
        Long size = setOps.size(monitoringKey);
        return size != null ? size : 0;
    }

    /**
     * Redis 未命中时从 DB 兜底读取监控对象ID。
     * <p>
     * 这里用 lambda 取 targetUserId 而不直接引用领域层的 MonitoringSessionDTO：
     * 同名 DTO 在 application 和 im-api 两个包里各有一份，写全限定名会很啰嗦，直接写类型则撞名。
     * <p>
     * 第二十波 im9：该 lambda 连同 null 过滤逐字下沉到
     * {@code ImMonitoringOperationPort#listMonitoredTargetUserIds}（适配器内实现同一串流操作），
     * 本类由此不再引用 infrastructure 类型，返回顺序与过滤口径完全一致。
     */
    private List<String> loadPersistedMonitoredUserIds(String userId) {
        try {
            List<String> ids = monitoringOperationPort.listMonitoredTargetUserIds(userId);
            // 兜底读到后必须回写 Redis，否则 key 一过期就每次都打 DB，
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
