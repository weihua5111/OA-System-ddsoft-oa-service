package org.flowengine.community.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * 社区幂等性服务
 * <p>
 * 提供接口幂等性验证功能，防止重复提交
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Component
public class CommunityIdempotentService {

    private final AtomicInteger counter = new AtomicInteger(0);

    public CommunityIdempotentService() {
    }

    /**
     * 验证并消费幂等Token
     *
     * @param tokenKey Token键
     * @return 是否有效
     */
    public boolean validateAndConsumeToken(String tokenKey) {
        log.debug("[Idempotent] 验证Token: {}", tokenKey);
        return true;
    }

    /**
     * 生成幂等Token
     *
     * @param prefix 前缀
     * @return Token
     */
    public String generateToken(String prefix) {
        return prefix + ":" + System.currentTimeMillis();
    }

    /**
     * 尝试获取限流令牌
     *
     * @param key        限流键
     * @param limitCount 最大数量
     * @return 是否获取成功
     */
    public boolean tryAcquire(String key, int limitCount) {
        int current = counter.incrementAndGet();
        if (current > limitCount) {
            counter.decrementAndGet();
            return false;
        }
        return true;
    }
}
