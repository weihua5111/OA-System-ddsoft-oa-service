package org.flowengine.infrastructure.im.config;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.repository.ImDevicePresencePort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * IM 多端设备在线登记（Redis Hash）。
 * <p>
 * key: {@code im:devices:{userId}} field=deviceId value=JSON
 * 设备类型：WEB / PC / MOBILE / TABLET
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImDevicePresenceService implements ImDevicePresencePort {

    public static final String DEVICE_KEY_PREFIX = "im:devices:";
    private static final long DEVICE_TTL_SECONDS = 24L * 3600; // 元数据长 TTL；是否在线看 lastActive
    private static final long DEVICE_ONLINE_WINDOW_MS = 180_000L; // 3 分钟无心跳视为离线


    private final StringRedisTemplate stringRedisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public void register(String userId, String deviceId, String deviceType, String deviceName) {
        if (blank(userId) || blank(deviceId)) return;
        try {
            String type = normalizeType(deviceType);
            Map<String, Object> meta = new HashMap<>();
            meta.put("deviceId", deviceId);
            meta.put("deviceType", type);
            meta.put("deviceName", blank(deviceName) ? defaultName(type) : deviceName.trim());
            meta.put("lastActive", System.currentTimeMillis());
            meta.put("online", true);
            String key = DEVICE_KEY_PREFIX + userId;
            stringRedisTemplate.opsForHash().put(key, deviceId, objectMapper.writeValueAsString(meta));
            stringRedisTemplate.expire(key, DEVICE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[Device] 登记失败: userId={}, deviceId={}, err={}", userId, deviceId, e.getMessage());
        }
    }

    public void refresh(String userId, String deviceId) {
        if (blank(userId) || blank(deviceId)) return;
        try {
            String key = DEVICE_KEY_PREFIX + userId;
            Object raw = stringRedisTemplate.opsForHash().get(key, deviceId);
            if (raw == null) return;
            Map<String, Object> meta = objectMapper.readValue(String.valueOf(raw), new TypeReference<>() {});
            meta.put("lastActive", System.currentTimeMillis());
            meta.put("online", true);
            stringRedisTemplate.opsForHash().put(key, deviceId, objectMapper.writeValueAsString(meta));
            stringRedisTemplate.expire(key, DEVICE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.debug("[Device] 续期失败: userId={}, deviceId={}", userId, deviceId);
        }
    }

    public void unregister(String userId, String deviceId) {
        if (blank(userId) || blank(deviceId)) return;
        try {
            String key = DEVICE_KEY_PREFIX + userId;
            stringRedisTemplate.opsForHash().delete(key, deviceId);
            Long size = stringRedisTemplate.opsForHash().size(key);
            if (size == null || size <= 0) {
                stringRedisTemplate.delete(key);
            }
        } catch (Exception e) {
            log.debug("[Device] 注销失败: userId={}, deviceId={}", userId, deviceId);
        }
    }

    public List<Map<String, Object>> listDevices(String userId) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (blank(userId)) return result;
        try {
            String key = DEVICE_KEY_PREFIX + userId;
            Map<Object, Object> entries = stringRedisTemplate.opsForHash().entries(key);
            if (entries == null || entries.isEmpty()) return result;
            long now = System.currentTimeMillis();
            for (Map.Entry<Object, Object> e : entries.entrySet()) {
                try {
                    Map<String, Object> meta = objectMapper.readValue(String.valueOf(e.getValue()), new TypeReference<>() {});
                    long last = toLong(meta.get("lastActive"));
                    // 超过在线窗口视为离线，顺带清理
                    if (last > 0 && now - last > DEVICE_ONLINE_WINDOW_MS) {
                        stringRedisTemplate.opsForHash().delete(key, e.getKey());
                        continue;
                    }
                    result.add(meta);
                } catch (Exception ignored) {
                    // skip bad entry
                }
            }
        } catch (Exception e) {
            log.warn("[Device] 查询失败: userId={}, err={}", userId, e.getMessage());
        }
        return result;
    }

    public static String normalizeType(String deviceType) {
        if (deviceType == null || deviceType.isBlank()) return "WEB";
        String t = deviceType.trim().toUpperCase();
        return switch (t) {
            case "PC", "DESKTOP" -> "PC";
            case "MOBILE", "PHONE", "ANDROID", "IOS" -> "MOBILE";
            case "TABLET", "PAD", "IPAD" -> "TABLET";
            case "WEB", "BROWSER" -> "WEB";
            default -> "WEB";
        };
    }

    private static String defaultName(String type) {
        return switch (type) {
            case "PC" -> "电脑端";
            case "MOBILE" -> "手机端";
            case "TABLET" -> "平板端";
            default -> "网页端";
        };
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private static long toLong(Object v) {
        if (v == null) return 0L;
        if (v instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(String.valueOf(v));
        } catch (Exception e) {
            return 0L;
        }
    }
}
