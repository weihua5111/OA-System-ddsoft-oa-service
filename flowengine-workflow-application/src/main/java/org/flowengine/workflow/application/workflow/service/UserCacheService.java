package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.redis.utils.RedisUtils;
import org.springframework.stereotype.Service;

import java.util.Set;

/**
 * 用户缓存服务
 * 清除操作统一走 RedisUtils.deleteKeys（SCAN/模式删除），避免 redisTemplate.keys 阻塞。
 *
 * 开发时间：2026-09-11
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class UserCacheService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(UserCacheService.class);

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
            deleteByPattern(USER_TODO_KEY + userId + ":*", "待办");
            deleteByPattern(USER_DONE_KEY + userId + ":*", "已办");
            deleteByPattern(USER_CC_KEY + userId + ":*", "抄送");
            deleteByPattern(USER_CACHE_PREFIX + userId + ":*", "用户通用");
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
            deleteByPattern(USER_CACHE_PREFIX + "*", "所有用户");
            deleteByPattern(USER_TODO_KEY + "*", "所有待办");
            deleteByPattern(USER_DONE_KEY + "*", "所有已办");
            deleteByPattern(USER_CC_KEY + "*", "所有抄送");
            log.info("[缓存] 清除所有用户缓存完成");
        } catch (Exception e) {
            log.error("[缓存] 清除所有用户缓存异常", e);
        }
    }

    private void deleteByPattern(String pattern, String label) {
        Set<String> keys = RedisUtils.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            RedisUtils.deleteObject(keys);
            log.info("[缓存] 清除{}缓存: count={}", label, keys.size());
        }
    }
}
