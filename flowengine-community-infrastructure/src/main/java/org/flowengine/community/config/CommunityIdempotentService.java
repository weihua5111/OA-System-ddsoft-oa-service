package org.flowengine.community.config;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.community.domain.service.CommunityIdempotentPort;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 社区模块幂等性服务
 * <p>
 * 使用Redis实现简单的幂等Token机制，防止重复提交。
 * SETNX / 存在性判定 / 删除已收敛到 common-idempotent 的 IdempotentSupport，
 * 本类只保留社区自己的 token 前缀与 TTL。原实现走 communityStringRedisTemplate，
 * 该 bean 用的就是 redissonConnectionFactory，且共享实现显式指定 StringCodec，
 * 因此键的字节布局不变、存量 token 仍然可用。
 * </p>
 */
@Service
@RequiredArgsConstructor
public class CommunityIdempotentService implements CommunityIdempotentPort {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(CommunityIdempotentService.class);

    private final IdempotentSupport idempotentSupport;

    private static final String TOKEN_PREFIX = CommunityRedisConfig.CACHE_IDEMPOTENT;
    private static final Duration TOKEN_TTL = Duration.ofMinutes(5);

    /**
     * 验证并消费幂等Token
     *
     * @param token    幂等Token
     * @return true-验证通过（首次请求），false-重复请求
     */
    // 日志Token截断，修复SEC-H7明文Token泄露
    public boolean validateAndConsumeToken(String token) {
        boolean result = idempotentSupport.tryAcquire(TOKEN_PREFIX + token, TOKEN_TTL, false);
        if (result) {
            log.debug("[Community] 幂等Token验证通过: {}***", maskToken(token));
            return true;
        }
        log.warn("[Community] 幂等Token重复请求: {}***", maskToken(token));
        return false;
    }

    /**
     * 检查Token是否存在（不消费）
     */
    public boolean existsToken(String token) {
        return idempotentSupport.peek(TOKEN_PREFIX + token) != null;
    }

    /**
     * 删除Token（用于测试或撤销）
     */
    public void removeToken(String token) {
        idempotentSupport.release(TOKEN_PREFIX + token);
    }

    /**
     * 尝试获取令牌（幂等性检查）
     *
     * @param token 幂等Token
     * @param windowSeconds 窗口期（秒）
     * @return true-获取成功（首次请求），false-重复请求
     */
    public boolean tryAcquire(String token, int windowSeconds) {
        boolean result = idempotentSupport.tryAcquire(
                TOKEN_PREFIX + token, Duration.ofSeconds(windowSeconds), false);
        if (result) {
            // 安全加固：幂等令牌可直接用于重放请求，日志必须与 validateAndConsumeToken 一样脱敏
            log.debug("[Community] 幂等令牌获取成功: {}***", maskToken(token));
            return true;
        }
        log.warn("[Community] 幂等令牌重复请求: {}***", maskToken(token));
        return false;
    }

    /**
     * 日志用的令牌脱敏：只保留前 10 位，够定位问题又不足以被拿去重放。
     */
    private static String maskToken(String token) {
        if (token == null) {
            return null;
        }
        return cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length()));
    }
}
