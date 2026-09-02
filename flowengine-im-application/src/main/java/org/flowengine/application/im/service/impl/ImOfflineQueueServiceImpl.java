package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 20260902-新增：Redis List 版离线队列实现。
 * <p>
 * 用 RPUSH 入队、循环 RPOP 出队，配合 EXPIRE 做 TTL。选 List 而不是 ZSet/Sorted Set
 * 是因为离线补发只要求「按产生顺序取走再删」，不需要按分数排序，List 的 RPOP 是 O(1) 且语义最直接。
 * <p>
 * 队列元素存 {@code Map<String,String>} 而非 DTO：Redis 序列化器是
 * {@code GenericJackson2JsonRedisSerializer} 且开了 default typing，直接塞 DTO 会在
 * 字段增减（尤其 LocalDateTime）时反序列化失败，用扁平字符串 Map 最稳。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImOfflineQueueServiceImpl implements ImOfflineQueueService {

    private static final String QUEUE_PREFIX = "im:offline:q:";

    private final RedisTemplate<String, Object> imRedisTemplate;

    @Override
    public void enqueue(String userId, Map<String, String> envelope, long ttlSeconds) {
        if (userId == null || userId.isBlank() || envelope == null || envelope.isEmpty()) return;
        String key = QUEUE_PREFIX + userId;
        try {
            imRedisTemplate.opsForList().rightPush(key, envelope);
            imRedisTemplate.expire(key, Math.max(ttlSeconds, 60L), TimeUnit.SECONDS);
            log.debug("[IM-OfflineQ] 入队成功: userId={}, msgId={}", userId, envelope.get("msgId"));
        } catch (Exception e) {
            // 队列写失败不能影响主流程：内存队列仍在，最坏情况是靠历史记录兜底
            log.error("[IM-OfflineQ] 入队失败: userId={}, msgId={}, err={}",
                    userId, envelope.get("msgId"), e.getMessage());
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> drain(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        String key = QUEUE_PREFIX + userId;
        List<Map<String, String>> result = new ArrayList<>();
        try {
            // RPOP 是原子的，多实例同时补发也不会重复取到同一条
            Object item;
            while ((item = imRedisTemplate.opsForList().rightPop(key)) != null) {
                if (item instanceof Map<?, ?> raw) {
                    Map<String, String> normalized = new LinkedHashMap<>();
                    raw.forEach((k, v) -> normalized.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                    result.add(normalized);
                }
            }
            if (!result.isEmpty()) {
                log.info("[IM-OfflineQ] 取出离线消息: userId={}, count={}", userId, result.size());
            }
        } catch (Exception e) {
            log.error("[IM-OfflineQ] 取出离线消息失败: userId={}, err={}", userId, e.getMessage());
        }
        return result;
    }

    @Override
    public void remove(String userId, String msgId) {
        if (userId == null || msgId == null) return;
        // 队列元素是 Map，LREM 匹配不到原始 msgId，只能取出后过滤再回写。
        // 离线队列通常很短（断网期间的消息），且本方法只在补发成功/消息撤回这类低频场景调用，开销可接受。
        try {
            List<Map<String, String>> remaining = drain(userId).stream()
                    .filter(item -> !msgId.equals(item.get("msgId")))
                    .toList();
            if (remaining.isEmpty()) {
                imRedisTemplate.delete(QUEUE_PREFIX + userId);
                return;
            }
            for (Map<String, String> item : remaining) {
                imRedisTemplate.opsForList().rightPush(QUEUE_PREFIX + userId, item);
            }
        } catch (Exception e) {
            log.warn("[IM-OfflineQ] 删除离线消息失败: userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
        }
    }

    @Override
    public long size(String userId) {
        if (userId == null || userId.isBlank()) return 0L;
        try {
            Long size = imRedisTemplate.opsForList().size(QUEUE_PREFIX + userId);
            return size == null ? 0L : size;
        } catch (Exception e) {
            return 0L;
        }
    }
}
