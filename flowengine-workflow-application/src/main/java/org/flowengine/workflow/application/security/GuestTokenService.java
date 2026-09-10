package org.flowengine.workflow.application.security;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 访客Token服务
 *
 * <p>会话与 Token 仅存 Redis（开发时间：2026-09-11 去掉 JVM ConcurrentHashMap，避免多实例不一致/泄漏）。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class GuestTokenService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GuestTokenService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String GUEST_TOKEN_PREFIX = "flowengine:guest:token:";
    private static final String GUEST_SESSION_PREFIX = "flowengine:guest:session:";
    private static final long DEFAULT_TTL_MINUTES = 30;
    private static final long MAX_TTL_MINUTES = 8 * 60;
    private static final String GUEST_TYPE = "guest";

    public GuestTokenInfo generateToken(String source, Long expireMinutes) {
        String token = generateTokenString();
        long ttl = normalizeTtl(expireMinutes);

        log.info("[访客] 生成Token: source={}, ttl={}min", source, ttl);

        GuestTokenInfo tokenInfo = new GuestTokenInfo();
        tokenInfo.setToken(token);
        tokenInfo.setGuestId(GUEST_TYPE + "_" + IdUtil.fastSimpleUUID());
        tokenInfo.setSource(source);
        tokenInfo.setCreateTime(LocalDateTime.now());
        tokenInfo.setExpireTime(LocalDateTime.now().plusMinutes(ttl));

        redisTemplate.opsForValue().set(GUEST_TOKEN_PREFIX + token, tokenInfo, Duration.ofMinutes(ttl));

        GuestSession session = new GuestSession();
        session.setToken(token);
        session.setGuestId(tokenInfo.getGuestId());
        session.setSource(source);
        session.setCreateTime(LocalDateTime.now());
        session.setLastAccessTime(LocalDateTime.now());
        session.setAccessCount(0);
        redisTemplate.opsForValue().set(
                GUEST_SESSION_PREFIX + tokenInfo.getGuestId(), session, Duration.ofMinutes(ttl));

        log.info("[访客] Token生成成功: guestId={}, token={}***",
                tokenInfo.getGuestId(), StrUtil.sub(token, 0, Math.min(10, token.length())));
        return tokenInfo;
    }

    public boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        Boolean exists = redisTemplate.hasKey(GUEST_TOKEN_PREFIX + token);
        if (Boolean.TRUE.equals(exists)) {
            updateLastAccessTime(token);
            return true;
        }
        log.debug("[访客] Token验证失败: token={}***", StrUtil.sub(token, 0, Math.min(10, token.length())));
        return false;
    }

    public GuestTokenInfo getGuestInfo(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        Object value = redisTemplate.opsForValue().get(GUEST_TOKEN_PREFIX + token);
        if (value instanceof GuestTokenInfo info) {
            return info;
        }
        return null;
    }

    public boolean refreshToken(String token, Long expireMinutes) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return false;
        }
        long ttl = normalizeTtl(expireMinutes);
        info.setExpireTime(LocalDateTime.now().plusMinutes(ttl));
        redisTemplate.opsForValue().set(GUEST_TOKEN_PREFIX + token, info, Duration.ofMinutes(ttl));

        GuestSession session = getSession(info.getGuestId());
        if (session != null) {
            session.setLastAccessTime(LocalDateTime.now());
            redisTemplate.opsForValue().set(
                    GUEST_SESSION_PREFIX + info.getGuestId(), session, Duration.ofMinutes(ttl));
        }
        log.info("[访客] Token刷新成功: guestId={}, newExpireTime={}", info.getGuestId(), info.getExpireTime());
        return true;
    }

    public boolean logout(String token) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return false;
        }
        redisTemplate.delete(GUEST_TOKEN_PREFIX + token);
        redisTemplate.delete(GUEST_SESSION_PREFIX + info.getGuestId());
        log.info("[访客] 注销Token: guestId={}", info.getGuestId());
        return true;
    }

    public GuestSession getSession(String guestId) {
        Object value = redisTemplate.opsForValue().get(GUEST_SESSION_PREFIX + guestId);
        if (value instanceof GuestSession session) {
            return session;
        }
        return null;
    }

    private void updateLastAccessTime(String token) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return;
        }
        GuestSession session = getSession(info.getGuestId());
        if (session == null) {
            return;
        }
        session.setLastAccessTime(LocalDateTime.now());
        int count = session.getAccessCount() == null ? 0 : session.getAccessCount();
        session.setAccessCount(count + 1);
        long ttl = Duration.between(LocalDateTime.now(), info.getExpireTime()).toMinutes();
        if (ttl > 0) {
            redisTemplate.opsForValue().set(
                    GUEST_SESSION_PREFIX + info.getGuestId(), session, Duration.ofMinutes(ttl));
        }
    }

    private String generateTokenString() {
        return "G_" + UUID.randomUUID().toString().replace("-", "");
    }

    private long normalizeTtl(Long expireMinutes) {
        long ttl = expireMinutes != null ? expireMinutes : DEFAULT_TTL_MINUTES;
        if (ttl <= 0) {
            ttl = DEFAULT_TTL_MINUTES;
        }
        if (ttl > MAX_TTL_MINUTES) {
            log.warn("[访客] expireMinutes={} 超过上限 {}，已截断", expireMinutes, MAX_TTL_MINUTES);
            ttl = MAX_TTL_MINUTES;
        }
        return ttl;
    }

    /** 活跃访客数量（SCAN Redis 会话 key） */
    public long getActiveGuestCount() {
        Set<String> keys = RedisUtils.keys(GUEST_SESSION_PREFIX + "*");
        return keys != null ? keys.size() : 0;
    }

    /**
     * 活跃访客列表（仅 Redis，token 脱敏）
     */
    public Map<String, GuestSession> getActiveSessions() {
        Map<String, GuestSession> sanitized = new LinkedHashMap<>();
        Set<String> keys = RedisUtils.keys(GUEST_SESSION_PREFIX + "*");
        if (keys == null || keys.isEmpty()) {
            return Map.of();
        }
        for (String key : keys) {
            Object value = redisTemplate.opsForValue().get(key);
            if (!(value instanceof GuestSession src)) {
                continue;
            }
            GuestSession copy = new GuestSession();
            copy.setGuestId(src.getGuestId());
            copy.setSource(src.getSource());
            copy.setCreateTime(src.getCreateTime());
            copy.setLastAccessTime(src.getLastAccessTime());
            copy.setAccessCount(src.getAccessCount());
            copy.setToken(src.getToken() != null
                    ? StrUtil.sub(src.getToken(), 0, Math.min(8, src.getToken().length())) + "***"
                    : null);
            String mapKey = src.getGuestId() != null ? src.getGuestId() : key;
            sanitized.put(mapKey, copy);
        }
        return Map.copyOf(sanitized);
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class GuestTokenInfo {
        private String token;
        private String guestId;
        private String source;
        private LocalDateTime createTime;
        private LocalDateTime expireTime;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class GuestSession {
        private String token;
        private String guestId;
        private String source;
        private LocalDateTime createTime;
        private LocalDateTime lastAccessTime;
        private Integer accessCount;
    }
}
