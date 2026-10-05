package org.flowengine.application.im.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.service.ImOfflineQueueService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 20260902-新增：Redis List 版离线队列实现。
 * <p>
 * 用 RPUSH 入队、循环 LPOP 出队，配合 EXPIRE 做 TTL。选 List 而不是 ZSet/Sorted Set
 * 是因为离线补发只要求「按产生顺序取走再删」（FIFO：RPUSH + LPOP），List 语义最直接。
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
    private static final String LOCK_PREFIX = "im:offline:lock:";
    private static final long LOCK_TTL_SECONDS = 10L;
    private static final long DEFAULT_QUEUE_TTL_SECONDS = 7L * 24 * 60 * 60;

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
            // 20260911-修复：LPOP 保证 FIFO（与 RPUSH 配对）；批量上限防止一次打满内存
            final int maxBatch = 500;
            Object item;
            int n = 0;
            while (n < maxBatch && (item = imRedisTemplate.opsForList().leftPop(key)) != null) {
                n++;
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
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> peek(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        String key = QUEUE_PREFIX + userId;
        List<Map<String, String>> result = new ArrayList<>();
        try {
            // G1-5 修复：LRANGE 只读快照不删除，配合「推送成功后才 remove」实现至少一次投递
            final int maxBatch = 500;
            List<Object> items = imRedisTemplate.opsForList().range(key, 0, maxBatch - 1L);
            if (items == null || items.isEmpty()) {
                return result;
            }
            for (Object item : items) {
                if (item instanceof Map<?, ?> raw) {
                    Map<String, String> normalized = new LinkedHashMap<>();
                    raw.forEach((k, v) -> normalized.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                    result.add(normalized);
                }
            }
            if (!result.isEmpty()) {
                log.debug("[IM-OfflineQ] 读取离线消息快照: userId={}, count={}", userId, result.size());
            }
        } catch (Exception e) {
            log.error("[IM-OfflineQ] 读取离线消息快照失败: userId={}, err={}", userId, e.getMessage());
        }
        return result;
    }

    @Override
    public void remove(String userId, String msgId) {
        if (userId == null || msgId == null) return;
        removeBatch(userId, List.of(msgId));
    }

    @Override
    public void removeBatch(String userId, Collection<String> msgIds) {
        if (userId == null) return;
        // 空集合直接返回：逐条版传单个 msgId 时集合恒非空，这里只是多一道防御
        Set<String> targets = msgIds == null ? Set.of()
                : msgIds.stream().filter(id -> id != null && !id.isBlank()).collect(Collectors.toSet());
        if (targets.isEmpty()) return;
        // 20260911-修复：加锁 + LRANGE 快照过滤再重建，避免 drain 并发窗口丢入队消息
        String lockKey = LOCK_PREFIX + userId;
        String lockToken = UUID.randomUUID().toString();
        Boolean locked = Boolean.FALSE;
        try {
            locked = imRedisTemplate.opsForValue().setIfAbsent(lockKey, lockToken, LOCK_TTL_SECONDS, TimeUnit.SECONDS);
            if (!Boolean.TRUE.equals(locked)) {
                // 逐条版锁被占时只跳过这一条，下一条消息的删除仍会执行；
                // 批量版若同样直接放弃，放大效应就是整批都删不掉 ——
                // Stream 补发路径里消息已从 Stream 删除，残留在这里会导致下次上线重复推送。
                // 锁 TTL 只有几秒，短退避后重试一次即可。
                log.warn("[IM-OfflineQ] 删除时锁被占用，短退避后重试: userId={}, count={}", userId, targets.size());
                if (!acquireAfterBackoff(imRedisTemplate, lockKey, lockToken)) {
                    log.warn("[IM-OfflineQ] 重试仍未获得锁，本批删除放弃（消息将保留并在下次补发时重试）: userId={}, count={}",
                            userId, targets.size());
                    return;
                }
                locked = Boolean.TRUE;
            }
            String key = QUEUE_PREFIX + userId;
            List<Object> all = imRedisTemplate.opsForList().range(key, 0, -1);
            if (all == null || all.isEmpty()) {
                return;
            }
            List<Map<String, String>> remaining = new ArrayList<>(all.size());
            // 逐条版对同一 msgId 只删首条匹配，这里用 consumed 复刻该行为：
            // 队列里若存在重复 msgId，批量删除不能比逐条删除删得更多
            Set<String> consumed = new HashSet<>();
            boolean removed = false;
            for (Object item : all) {
                if (!(item instanceof Map<?, ?> raw)) {
                    continue;
                }
                Map<String, String> normalized = new LinkedHashMap<>();
                raw.forEach((k, v) -> normalized.put(String.valueOf(k), v == null ? "" : String.valueOf(v)));
                String itemMsgId = normalized.get("msgId");
                if (targets.contains(itemMsgId) && consumed.add(itemMsgId)) {
                    removed = true;
                    continue;
                }
                remaining.add(normalized);
            }
            if (!removed) {
                return;
            }
            imRedisTemplate.delete(key);
            if (remaining.isEmpty()) {
                return;
            }
            for (Map<String, String> item : remaining) {
                imRedisTemplate.opsForList().rightPush(key, item);
            }
            imRedisTemplate.expire(key, DEFAULT_QUEUE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[IM-OfflineQ] 删除离线消息失败: userId={}, count={}, err={}",
                    userId, targets.size(), e.getMessage());
        } finally {
            if (Boolean.TRUE.equals(locked)) {
                try {
                    Object current = imRedisTemplate.opsForValue().get(lockKey);
                    if (lockToken.equals(String.valueOf(current))) {
                        imRedisTemplate.delete(lockKey);
                    }
                } catch (Exception ignored) {
                    // lock TTL 会兜底释放
                }
            }
        }
    }

    /**
     * 短退避后重试一次加锁。
     * <p>
     * 退避量刻意取小于锁 TTL 的随机值：既给持锁方（drain / 逐条删除）让出执行窗口，
     * 又不会等到锁自然过期才动手。加锁失败只说明此刻有人在改同一个用户的队列，
     * 不是错误，所以不抛异常，由调用方决定放弃还是继续。
     * </p>
     */
    private boolean acquireAfterBackoff(RedisTemplate<String, Object> template, String lockKey, String lockToken) {
        long backoffMs = 30L + (long) (Math.random() * 90);
        try {
            Thread.sleep(backoffMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
        try {
            return Boolean.TRUE.equals(template.opsForValue()
                    .setIfAbsent(lockKey, lockToken, LOCK_TTL_SECONDS, TimeUnit.SECONDS));
        } catch (Exception e) {
            log.warn("[IM-OfflineQ] 重试加锁异常: lockKey={}, err={}", lockKey, e.getMessage());
            return false;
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
