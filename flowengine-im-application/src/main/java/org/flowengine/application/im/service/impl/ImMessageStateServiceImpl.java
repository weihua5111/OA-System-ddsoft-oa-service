package org.flowengine.application.im.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.application.im.dto.MessageAckDTO;
import org.flowengine.application.im.service.ImMessageStateService;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * IM消息状态服务实现
 * <p>
 * 20260902-修复：原先三份状态（已处理/已ACK/离线索引）全是进程内存 Set，
 * 应用一重启去重记录全丢——重启后同一条离线消息会被重复补发，客户端虽能按 cid 去重，
 * 但服务端失去了「这条到底发过没有」的判定能力，多实例部署时更是各判各的。
 * <p>
 * 现改为「本地 Set + Redis」二级结构：
 * <ul>
 *   <li>本地 Set 做一级快速判定，避免高频去重打穿 Redis（消息洪峰时 isProcessed 是热路径）；</li>
 *   <li>Redis Set/List 做持久层，应用重启、多实例都能读到同一份状态。</li>
 * </ul>
 * Redis 不可用时自动降级为纯内存，不影响主流程。
 *
 * @author ChenWeihua, FlowEngine
 */
@Slf4j
@Service
public class ImMessageStateServiceImpl implements ImMessageStateService {

    /** 状态保留时长：7 天（秒）。超过这个时间的消息不会再被补发，留着只是占空间。 */
    private static final long STATE_TTL_SECONDS = 7L * 24 * 60 * 60;

    /**
     * 已处理/已ACK 按天分 key：{@code im:state:processed:20260902}。
     * 不用一个全局 Set 是因为全局 Set 没法整体设过期，会无限膨胀；按天切分后每天一个 key，
     * TTL 与离线队列窗口对齐（7 天 + 1 天缓冲），查询时回看近 8 天分片。
     */
    private static final String PROCESSED_PREFIX = "im:state:processed:";
    private static final String ACKED_PREFIX = "im:state:acked:";
    /** 20260911-修复：按天切片 TTL 对齐离线 7 天窗口（+1 天缓冲） */
    private static final long DAILY_KEY_TTL_SECONDS = 8L * 24 * 60 * 60;
    /** 查询回看天数：覆盖离线补发窗口，避免跨天去重失效 */
    private static final int LOOKBACK_DAYS = 8;

    private static final String OFFLINE_INDEX_PREFIX = "im:state:offline:";

    /** 一级缓存：进程内快速判定，重启丢失由 Redis 兜底补回 */
    private final Set<String> processedMsgIds = ConcurrentHashMap.newKeySet();
    private final Set<String> ackedMsgIds = ConcurrentHashMap.newKeySet();

    private final RedisTemplate<String, Object> imRedisTemplate;

    public ImMessageStateServiceImpl(RedisTemplate<String, Object> imRedisTemplate) {
        this.imRedisTemplate = imRedisTemplate;
    }

    @Override
    public void ack(MessageAckDTO ack) {
        if (ack == null || ack.msgId() == null || ack.msgId().isBlank()) return;
        String msgId = ack.msgId();
        ackedMsgIds.add(msgId);
        try {
            imRedisTemplate.opsForSet().add(ackedKey(), msgId);
            imRedisTemplate.expire(ackedKey(), DAILY_KEY_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[IM-State] ACK 持久化失败，仅保留内存态: msgId={}, err={}", msgId, e.getMessage());
        }
        log.info("[IM-State] ACK: msgId={}, userId={}, status={}", msgId, ack.userId(), ack.status());
    }

    @Override
    public boolean isProcessed(String msgId) {
        if (msgId == null || msgId.isBlank()) return false;
        // 一级：内存命中直接返回，热路径零网络开销
        if (processedMsgIds.contains(msgId)) return true;
        try {
            // 二级：内存没有就问 Redis（可能是别的实例标记过，或本实例刚重启）。
            // 回看近 LOOKBACK_DAYS 天分片，覆盖离线 7 天补发窗口。
            for (String key : recentProcessedKeys()) {
                Boolean member = imRedisTemplate.opsForSet().isMember(key, msgId);
                if (Boolean.TRUE.equals(member)) {
                    processedMsgIds.add(msgId);
                    return true;
                }
            }
        } catch (Exception e) {
            log.debug("[IM-State] 已处理状态查询失败，按未处理返回: msgId={}, err={}", msgId, e.getMessage());
        }
        return false;
    }

    @Override
    public void markProcessed(String msgId) {
        if (msgId == null || msgId.isBlank()) return;
        processedMsgIds.add(msgId);
        try {
            String key = processedKey();
            imRedisTemplate.opsForSet().add(key, msgId);
            imRedisTemplate.expire(key, DAILY_KEY_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[IM-State] 已处理状态持久化失败，仅保留内存态: msgId={}, err={}", msgId, e.getMessage());
        }
    }

    private String processedKey() {
        return PROCESSED_PREFIX + java.time.LocalDate.now();
    }

    private String ackedKey() {
        return ACKED_PREFIX + java.time.LocalDate.now();
    }

    /** 近 LOOKBACK_DAYS 天的已处理分片 key（今天起往前） */
    private List<String> recentProcessedKeys() {
        java.time.LocalDate today = java.time.LocalDate.now();
        List<String> keys = new ArrayList<>(LOOKBACK_DAYS);
        for (int i = 0; i < LOOKBACK_DAYS; i++) {
            keys.add(PROCESSED_PREFIX + today.minusDays(i));
        }
        return keys;
    }

    @Override
    public List<String> listPendingOfflineMessages(String userId) {
        if (userId == null || userId.isBlank()) return Collections.emptyList();
        try {
            List<Object> list = imRedisTemplate.opsForList().range(OFFLINE_INDEX_PREFIX + userId, 0, -1);
            if (list == null || list.isEmpty()) return Collections.emptyList();
            List<String> result = new ArrayList<>(list.size());
            for (Object item : list) {
                if (item != null) result.add(String.valueOf(item));
            }
            return result;
        } catch (Exception e) {
            log.warn("[IM-State] 查询待补发离线消息失败: userId={}, err={}", userId, e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public void addPendingOfflineMessage(String userId, String msgId) {
        if (userId == null || userId.isBlank() || msgId == null || msgId.isBlank()) return;
        try {
            String key = OFFLINE_INDEX_PREFIX + userId;
            // 同一条消息重复入索引没有意义，先去重再写
            imRedisTemplate.opsForList().remove(key, 0, msgId);
            imRedisTemplate.opsForList().rightPush(key, msgId);
            imRedisTemplate.expire(key, STATE_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.warn("[IM-State] 登记待补发离线消息失败: userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
        }
    }

    @Override
    public void removePendingOfflineMessage(String userId, String msgId) {
        if (userId == null || userId.isBlank() || msgId == null || msgId.isBlank()) return;
        try {
            imRedisTemplate.opsForList().remove(OFFLINE_INDEX_PREFIX + userId, 0, msgId);
        } catch (Exception e) {
            log.warn("[IM-State] 移除待补发离线消息失败: userId={}, msgId={}, err={}", userId, msgId, e.getMessage());
        }
    }
}
