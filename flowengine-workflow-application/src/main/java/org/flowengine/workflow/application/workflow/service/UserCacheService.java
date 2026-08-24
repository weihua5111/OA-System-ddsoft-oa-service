package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 用户缓存服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class UserCacheService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserCacheService.class);

    private final RedisTemplate<String, Object> redisTemplate;

    private static final String USER_CACHE_PREFIX = "flowengine:user:";
    private static final String USER_TODO_KEY = "flowengine:user:todo:";
    private static final String USER_DONE_KEY = "flowengine:user:done:";
    private static final String USER_CC_KEY = "flowengine:user:cc:";

    /**
     * 清除用户缓存
     */
    public void clearUserCache(String userId) {
        if (userId == null || userId.isBlank()) {
            log.warn("[缓存] 清除用户缓存失败: userId为空");
            return;
        }

        log.info("[缓存] 清除用户缓存开始: userId={}", userId);

        try {
            // 清除待办缓存
            Set<String> todoKeys = redisTemplate.keys(USER_TODO_KEY + userId + ":*");
            if (todoKeys != null && !todoKeys.isEmpty()) {
                redisTemplate.delete(todoKeys);
                log.info("[缓存] 清除待办缓存: count={}", todoKeys.size());
            }

            // 清除已办缓存
            Set<String> doneKeys = redisTemplate.keys(USER_DONE_KEY + userId + ":*");
            if (doneKeys != null && !doneKeys.isEmpty()) {
                redisTemplate.delete(doneKeys);
                log.info("[缓存] 清除已办缓存: count={}", doneKeys.size());
            }

            // 清除抄送缓存
            Set<String> ccKeys = redisTemplate.keys(USER_CC_KEY + userId + ":*");
            if (ccKeys != null && !ccKeys.isEmpty()) {
                redisTemplate.delete(ccKeys);
                log.info("[缓存] 清除抄送缓存: count={}", ccKeys.size());
            }

            // 清除用户通用缓存
            Set<String> userKeys = redisTemplate.keys(USER_CACHE_PREFIX + userId + ":*");
            if (userKeys != null && !userKeys.isEmpty()) {
                redisTemplate.delete(userKeys);
                log.info("[缓存] 清除用户通用缓存: count={}", userKeys.size());
            }

            log.info("[缓存] 清除用户缓存完成: userId={}", userId);
        } catch (Exception e) {
            log.error("[缓存] 清除用户缓存异常: userId={}", userId, e);
        }
    }

    /**
     * 清除所有用户缓存
     */
    public void clearAllUserCache() {
        log.info("[缓存] 清除所有用户缓存开始");

        try {
            Set<String> userKeys = redisTemplate.keys(USER_CACHE_PREFIX + "*");
            if (userKeys != null && !userKeys.isEmpty()) {
                redisTemplate.delete(userKeys);
                log.info("[缓存] 清除所有用户缓存: count={}", userKeys.size());
            }

            Set<String> todoKeys = redisTemplate.keys(USER_TODO_KEY + "*");
            if (todoKeys != null && !todoKeys.isEmpty()) {
                redisTemplate.delete(todoKeys);
                log.info("[缓存] 清除所有待办缓存: count={}", todoKeys.size());
            }

            Set<String> doneKeys = redisTemplate.keys(USER_DONE_KEY + "*");
            if (doneKeys != null && !doneKeys.isEmpty()) {
                redisTemplate.delete(doneKeys);
                log.info("[缓存] 清除所有已办缓存: count={}", doneKeys.size());
            }

            Set<String> ccKeys = redisTemplate.keys(USER_CC_KEY + "*");
            if (ccKeys != null && !ccKeys.isEmpty()) {
                redisTemplate.delete(ccKeys);
                log.info("[缓存] 清除所有抄送缓存: count={}", ccKeys.size());
            }

            log.info("[缓存] 清除所有用户缓存完成");
        } catch (Exception e) {
            log.error("[缓存] 清除所有用户缓存异常", e);
        }
    }
}
