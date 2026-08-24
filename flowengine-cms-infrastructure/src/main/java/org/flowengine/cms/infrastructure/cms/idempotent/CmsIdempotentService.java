package org.flowengine.cms.infrastructure.cms.idempotent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * CMS幂等性服务（基础设施层）
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CmsIdempotentService {

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String IDEMPOTENT_PREFIX = "cms:idempotent:";

    /**
     * 验证并消费幂等Token
     */
    public boolean validateAndConsumeToken(String token) {
        String key = IDEMPOTENT_PREFIX + token;
        Boolean result = redisTemplate.opsForValue().setIfAbsent(key, "1", 5, TimeUnit.MINUTES);
        return result != null && result;
    }

    /**
     * 检查Token是否存在
     */
    public boolean checkToken(String token) {
        String key = IDEMPOTENT_PREFIX + token;
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    /**
     * 删除Token
     */
    public void removeToken(String token) {
        String key = IDEMPOTENT_PREFIX + token;
        redisTemplate.delete(key);
    }

    /**
     * 生成评论幂等Key
     */
    public static String commentIdempotentKey(Long articleId, String userId) {
        return "cms:comment:" + articleId + ":" + userId;
    }
}
