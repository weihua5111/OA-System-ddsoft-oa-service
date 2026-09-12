package org.flowengine.infrastructure.im.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 群成员缓存服务
 * 解决P1-8问题：群成员每次查库；使用Redis缓存成员ID列表
 * 
 * 缓存策略：
 * - key: im:group:members:{groupId}
 * - value: Set<String> 成员userId集合
 * - TTL: 5分钟（成员变更时主动失效）
 * 
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImGroupMemberCacheService {

    private static final String GROUP_MEMBERS_KEY_PREFIX = "im:group:members:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 获取群成员ID列表（优先从缓存）
     */
    public Set<String> getGroupMembers(String groupId) {
        try {
            String key = GROUP_MEMBERS_KEY_PREFIX + groupId;
            @SuppressWarnings("unchecked")
            Set<String> members = (Set<String>) redisTemplate.opsForValue().get(key);
            if (members != null && !members.isEmpty()) {
                log.debug("[GroupCache] 命中缓存: groupId={}, members={}", groupId, members.size());
                return members;
            }
        } catch (Exception e) {
            log.warn("[GroupCache] 获取缓存失败: groupId={}, err={}", groupId, e.getMessage());
        }
        return null;
    }

    /**
     * 缓存群成员ID列表
     */
    public void cacheGroupMembers(String groupId, Set<String> memberIds) {
        try {
            String key = GROUP_MEMBERS_KEY_PREFIX + groupId;
            redisTemplate.opsForValue().set(key, memberIds, CACHE_TTL);
            log.debug("[GroupCache] 缓存成员: groupId={}, count={}", groupId, memberIds.size());
        } catch (Exception e) {
            log.warn("[GroupCache] 缓存失败: groupId={}, err={}", groupId, e.getMessage());
        }
    }

    /**
     * 失效群成员缓存
     */
    public void invalidateGroupMembers(String groupId) {
        try {
            String key = GROUP_MEMBERS_KEY_PREFIX + groupId;
            redisTemplate.delete(key);
            log.debug("[GroupCache] 失效缓存: groupId={}", groupId);
        } catch (Exception e) {
            log.warn("[GroupCache] 失效缓存失败: groupId={}, err={}", groupId, e.getMessage());
        }
    }

    /**
     * 批量失效群成员缓存
     */
    public void invalidateGroupMembersBatch(List<String> groupIds) {
        if (groupIds == null || groupIds.isEmpty()) return;
        try {
            List<String> keys = groupIds.stream()
                .map(groupId -> GROUP_MEMBERS_KEY_PREFIX + groupId)
                .toList();
            redisTemplate.delete(keys);
            log.debug("[GroupCache] 批量失效缓存: count={}", keys.size());
        } catch (Exception e) {
            log.warn("[GroupCache] 批量失效缓存失败: err={}", e.getMessage());
        }
    }

    /**
     * 添加单个成员到缓存
     */
    public void addMemberToCache(String groupId, String userId) {
        try {
            String key = GROUP_MEMBERS_KEY_PREFIX + groupId;
            redisTemplate.opsForSet().add(key, userId);
            redisTemplate.expire(key, CACHE_TTL);
            log.debug("[GroupCache] 添加成员: groupId={}, userId={}", groupId, userId);
        } catch (Exception e) {
            log.warn("[GroupCache] 添加成员失败: groupId={}, userId={}, err={}", groupId, userId, e.getMessage());
        }
    }

    /**
     * 从缓存移除成员
     */
    public void removeMemberFromCache(String groupId, String userId) {
        try {
            String key = GROUP_MEMBERS_KEY_PREFIX + groupId;
            redisTemplate.opsForSet().remove(key, userId);
            log.debug("[GroupCache] 移除成员: groupId={}, userId={}", groupId, userId);
        } catch (Exception e) {
            log.warn("[GroupCache] 移除成员失败: groupId={}, userId={}, err={}", groupId, userId, e.getMessage());
        }
    }
}