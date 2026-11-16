package org.flowengine.dataquery.infrastructure.ratelimit;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.ports.QueryRateLimiter;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 公开端限流：同一 IP 每分钟最多 {@link DataQueryCodes#RATE_LIMIT_PER_MINUTE} 次查询。
 *
 * <p>20261116-chenweihua：公开链接是免登录的，不加限流等于把一个可被随意刷的接口
 * 暴露在公网。用 Redis INCR + 首次设置过期，是单键原子操作，多实例部署也一致。
 *
 * <p><b>Redis 不可用时放行（fail-open）</strong>：限流是「防刷」而不是「访问控制」，
 * 真正决定能不能查的是启停、截止时间与次数。Redis 抖动时把整个查询页打成不可用，
 * 代价远大于短时间的限流失效，因此这里只告警不拦截。
 */
@Slf4j
@Component
public class RedisQueryRateLimiter implements QueryRateLimiter {

    private static final String KEY_PREFIX = "dataquery:rate:";
    private static final long WINDOW_SECONDS = 60L;

    @Override
    public boolean allow(String bucket) {
        String key = KEY_PREFIX + (bucket == null || bucket.isBlank() ? "unknown" : bucket.trim());
        try {
            long count = RedisUtils.increment(key);
            if (count == 1L) {
                RedisUtils.expire(key, WINDOW_SECONDS, TimeUnit.SECONDS);
            }
            return count <= DataQueryCodes.RATE_LIMIT_PER_MINUTE;
        } catch (Exception e) {
            log.warn("限流计数失败，本次放行：key={}", key, e);
            return true;
        }
    }
}
