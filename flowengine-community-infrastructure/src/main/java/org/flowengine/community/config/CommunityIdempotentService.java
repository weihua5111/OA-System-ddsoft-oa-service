package org.flowengine.community.config;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 社区模块幂等性服务
 * <p>
 * 使用Redis实现简单的幂等Token机制，防止重复提交
 * </p>
 */
@Service
@RequiredArgsConstructor
public class CommunityIdempotentService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityIdempotentService.class);

    private final StringRedisTemplate communityStringRedisTemplate;

    private static final String TOKEN_PREFIX = CommunityRedisConfig.CACHE_IDEMPOTENT;
    private static final Duration TOKEN_TTL = Duration.ofMinutes(5);

    /**
     * 验证并消费幂等Token
     *
     * @param token    幂等Token
     * @return true-验证通过（首次请求），false-重复请求
     */
    // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
    public boolean validateAndConsumeToken(String token) {
        String key = TOKEN_PREFIX + token;
        Boolean result = communityStringRedisTemplate.opsForValue().setIfAbsent(key, "1", TOKEN_TTL);
        if (Boolean.TRUE.equals(result)) {
            log.debug("[Community] 幂等Token验证通过: {}***", cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length())));
            return true;
        }
        log.warn("[Community] 幂等Token重复请求: {}***", cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length())));
        return false;
    }

    /**
     * 检查Token是否存在（不消费）
     */
    public boolean existsToken(String token) {
        String key = TOKEN_PREFIX + token;
        return Boolean.TRUE.equals(communityStringRedisTemplate.hasKey(key));
    }

    /**
     * 删除Token（用于测试或撤销）
     */
    public void removeToken(String token) {
        String key = TOKEN_PREFIX + token;
        communityStringRedisTemplate.delete(key);
    }

    /**
     * 尝试获取令牌（幂等性检查）
     *
     * @param token 幂等Token
     * @param windowSeconds 窗口期（秒）
     * @return true-获取成功（首次请求），false-重复请求
     */
    public boolean tryAcquire(String token, int windowSeconds) {
        String key = TOKEN_PREFIX + token;
        Duration ttl = Duration.ofSeconds(windowSeconds);
        Boolean result = communityStringRedisTemplate.opsForValue().setIfAbsent(key, "1", ttl);
        if (Boolean.TRUE.equals(result)) {
            log.debug("[Community] 幂等令牌获取成功: {}", token);
            return true;
        }
        log.warn("[Community] 幂等令牌重复请求: {}", token);
        return false;
    }
}
