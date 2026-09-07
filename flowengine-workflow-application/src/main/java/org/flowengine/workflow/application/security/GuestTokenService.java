package org.flowengine.workflow.application.security;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 访客Token服务
 *
 * 功能:
 * - 外部系统访客访问的Token生成/验证
 * - 临时访问令牌管理
 * - 访客会话管理
 *
 * 对应第三方方法: UserTokenUtil.getYouKe()
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class GuestTokenService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(GuestTokenService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    /** 访客Token前缀 */
    private static final String GUEST_TOKEN_PREFIX = "flowengine:guest:token:";

    /** 访客会话前缀 */
    private static final String GUEST_SESSION_PREFIX = "flowengine:guest:session:";

    /** 默认Token有效时长（分钟） */
    private static final long DEFAULT_TTL_MINUTES = 30;

    /** 访客类型标识 */
    private static final String GUEST_TYPE = "guest";

    /** 当前活跃的会话集合 */
    private final Map<String, GuestSession> activeSessions = new ConcurrentHashMap<>();

    /**
     * 生成访客Token
     * 对应第三方方法: UserTokenUtil.getYouKe()
     *
     * @param source 来源系统
     * @param expireMinutes 有效时长（分钟）
     * @return 访客Token信息
     */
    public GuestTokenInfo generateToken(String source, Long expireMinutes) {
        String token = generateTokenString();
        long ttl = expireMinutes != null ? expireMinutes : DEFAULT_TTL_MINUTES;

        log.info("[访客] 生成Token: source={}, ttl={}min", source, ttl);

        // 保存Token信息到Redis
        GuestTokenInfo tokenInfo = new GuestTokenInfo();
        tokenInfo.setToken(token);
        tokenInfo.setGuestId(GUEST_TYPE + "_" + IdUtil.fastSimpleUUID());
        tokenInfo.setSource(source);
        tokenInfo.setCreateTime(LocalDateTime.now());
        tokenInfo.setExpireTime(LocalDateTime.now().plusMinutes(ttl));

        String key = GUEST_TOKEN_PREFIX + token;
        redisTemplate.opsForValue().set(key, tokenInfo, Duration.ofMinutes(ttl));

        // 创建访客会话
        GuestSession session = new GuestSession();
        session.setToken(token);
        session.setGuestId(tokenInfo.getGuestId());
        session.setSource(source);
        session.setCreateTime(LocalDateTime.now());
        session.setLastAccessTime(LocalDateTime.now());
        session.setAccessCount(0);

        String sessionKey = GUEST_SESSION_PREFIX + tokenInfo.getGuestId();
        redisTemplate.opsForValue().set(sessionKey, session, Duration.ofMinutes(ttl));

        // 记录活跃会话
        activeSessions.put(token, session);

        // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
        log.info("[访客] Token生成成功: guestId={}, token={}***", tokenInfo.getGuestId(), StrUtil.sub(token, 0, Math.min(10, token.length())));
        return tokenInfo;
    }

    /**
     * 验证访客Token
     *
     * @param token 访客Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }

        String key = GUEST_TOKEN_PREFIX + token;
        Boolean exists = redisTemplate.hasKey(key);

        if (Boolean.TRUE.equals(exists)) {
            // 更新最后访问时间
            updateLastAccessTime(token);
            return true;
        }

        // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
        log.debug("[访客] Token验证失败: token={}***", StrUtil.sub(token, 0, Math.min(10, token.length())));
        return false;
    }

    /**
     * 获取访客信息
     *
     * @param token 访客Token
     * @return 访客信息
     */
    public GuestTokenInfo getGuestInfo(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }

        String key = GUEST_TOKEN_PREFIX + token;
        Object value = redisTemplate.opsForValue().get(key);

        if (value instanceof GuestTokenInfo info) {
            return info;
        }

        return null;
    }

    /**
     * 刷新Token有效时长
     *
     * @param token 访客Token
     * @param expireMinutes 新的有效时长（分钟）
     * @return 是否成功
     */
    public boolean refreshToken(String token, Long expireMinutes) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return false;
        }

        long ttl = expireMinutes != null ? expireMinutes : DEFAULT_TTL_MINUTES;
        info.setExpireTime(LocalDateTime.now().plusMinutes(ttl));

        String key = GUEST_TOKEN_PREFIX + token;
        redisTemplate.opsForValue().set(key, info, Duration.ofMinutes(ttl));

        // 同时刷新会话
        String sessionKey = GUEST_SESSION_PREFIX + info.getGuestId();
        GuestSession session = getSession(info.getGuestId());
        if (session != null) {
            session.setLastAccessTime(LocalDateTime.now());
            redisTemplate.opsForValue().set(sessionKey, session, Duration.ofMinutes(ttl));
        }

        log.info("[访客] Token刷新成功: guestId={}, newExpireTime={}", info.getGuestId(), info.getExpireTime());
        return true;
    }

    /**
     * 注销访客Token
     *
     * @param token 访客Token
     * @return 是否成功
     */
    public boolean logout(String token) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return false;
        }

        // 删除Token
        String tokenKey = GUEST_TOKEN_PREFIX + token;
        redisTemplate.delete(tokenKey);

        // 删除会话
        String sessionKey = GUEST_SESSION_PREFIX + info.getGuestId();
        redisTemplate.delete(sessionKey);

        // 移除活跃会话
        activeSessions.remove(token);

        log.info("[访客] 注销Token: guestId={}", info.getGuestId());
        return true;
    }

    /**
     * 获取访客会话
     */
    public GuestSession getSession(String guestId) {
        String sessionKey = GUEST_SESSION_PREFIX + guestId;
        Object value = redisTemplate.opsForValue().get(sessionKey);

        if (value instanceof GuestSession session) {
            return session;
        }

        return null;
    }

    /**
     * 更新最后访问时间
     */
    private void updateLastAccessTime(String token) {
        GuestTokenInfo info = getGuestInfo(token);
        if (info == null) {
            return;
        }

        GuestSession session = getSession(info.getGuestId());
        if (session != null) {
            session.setLastAccessTime(LocalDateTime.now());
            session.setAccessCount(session.getAccessCount() + 1);

            String sessionKey = GUEST_SESSION_PREFIX + info.getGuestId();
            long ttl = Duration.between(LocalDateTime.now(), info.getExpireTime()).toMinutes();
            if (ttl > 0) {
                redisTemplate.opsForValue().set(sessionKey, session, Duration.ofMinutes(ttl));
            }

            // 更新活跃会话
            activeSessions.put(token, session);
        }
    }

    /**
     * 生成Token字符串
     */
    private String generateTokenString() {
        return "G_" + UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 获取活跃访客数量
     */
    public long getActiveGuestCount() {
        return activeSessions.size();
    }

    /**
     * 获取活跃访客列表
     */
    public Map<String, GuestSession> getActiveSessions() {
        return Map.copyOf(activeSessions);
    }

    // ==================== 内部类 ====================

    /**
     * 访客Token信息
     */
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

    /**
     * 访客会话信息
     */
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