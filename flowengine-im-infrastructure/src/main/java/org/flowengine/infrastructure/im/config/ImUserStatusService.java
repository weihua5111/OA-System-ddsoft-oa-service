package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImUserStatusPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * IM 用户在线状态（online / busy / away / offline）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImUserStatusService implements ImUserStatusPort {

    public static final String STATUS_KEY_PREFIX = "im:user_status:";
    private static final long STATUS_TTL_SECONDS = 7L * 24 * 3600;
    private static final Set<String> ALLOWED = Set.of("online", "busy", "away", "offline");

    private final StringRedisTemplate stringRedisTemplate;
    private final ImRealtimePushService realtimePushService;
    private final ImSseService sseService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void updateStatus(String userId, String status) {
        if (userId == null || userId.isBlank()) return;
        String normalized = normalize(status);
        try {
            stringRedisTemplate.opsForValue().set(
                    STATUS_KEY_PREFIX + userId, normalized, STATUS_TTL_SECONDS, TimeUnit.SECONDS);
            // 显式状态（busy/away/隐身）只改展示，不改连接级 presence，避免隐身时跨实例投递中断
            Map<String, Object> event = Map.of(
                    "type", "user_status",
                    "userId", userId,
                    "status", normalized,
                    "content", normalized,
                    "timestamp", System.currentTimeMillis()
            );
            String json = objectMapper.writeValueAsString(event);
            realtimePushService.broadcastToWebSocket(json, Set.of());
            sseService.broadcast("user_status", event);
            log.info("[Status] 更新状态: userId={}, status={}", userId, normalized);
        } catch (Exception e) {
            log.error("[Status] 更新失败: userId={}, status={}", userId, status, e);
        }
    }

    public String getStatus(String userId) {
        if (userId == null || userId.isBlank()) return "offline";
        try {
            String cached = stringRedisTemplate.opsForValue().get(STATUS_KEY_PREFIX + userId);
            if (cached != null && !cached.isBlank()) {
                return normalize(cached);
            }
        } catch (Exception e) {
            log.debug("[Status] 读取失败: userId={}", userId);
        }
        return realtimePushService.isOnline(userId) ? "online" : "offline";
    }

    public Map<String, Object> getUserStatus(String userId) {
        String status = getStatus(userId);
        boolean transportOnline = realtimePushService.isOnline(userId);
        // 隐身：Redis 为 offline 但连接仍在 → 对外仍显示 offline
        if ("offline".equals(status)) {
            Map<String, Object> result = new HashMap<>();
            result.put("userId", userId);
            result.put("status", "offline");
            result.put("online", false);
            result.put("connected", transportOnline);
            result.put("timestamp", System.currentTimeMillis());
            return result;
        }
        if (("busy".equals(status) || "away".equals(status) || "online".equals(status)) && !transportOnline) {
            status = "offline";
        }
        Map<String, Object> result = new HashMap<>();
        result.put("userId", userId);
        result.put("status", status);
        result.put("online", !"offline".equals(status));
        result.put("connected", transportOnline);
        result.put("timestamp", System.currentTimeMillis());
        return result;
    }

    public static String normalize(String status) {
        if (status == null || status.isBlank()) return "online";
        String s = status.trim().toLowerCase();
        if (ALLOWED.contains(s)) return s;
        return "online";
    }
}
