package org.flowengine.infrastructure.im.cache;

import com.google.common.hash.BloomFilter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * IM缓存布隆过滤器服务 - 数据去重与存在性判断
 * <p>
 * 功能说明：
 * - 消息ID去重：快速判断消息是否已存在，避免重复存储和发送
 * - 布隆过滤器特性：可能存在误判（返回true可能不存在），但不会漏判（返回false一定不存在）
 * - 布隆过滤器特性：添加到过滤器的数据无法删除，适用于写多读少场景
 * <p>
 * 使用场景：
 * 1. 消息接收时快速去重检查
 * 2. 用户ID快速存在性判断
 * 3. 群组ID快速存在性判断
 *
 * @author 陈伟华
 * @note 2026-04-06-布隆过滤器统计与监控服务
 */
@Service
public class ImBloomFilterService {
    private static final Logger log = LoggerFactory.getLogger(ImBloomFilterService.class);

    private final BloomFilter<String> messageBloomFilter;
    private final BloomFilter<String> userBloomFilter;
    private final BloomFilter<String> groupBloomFilter;

    /** 穿透统计计数器 */
    private final AtomicLong penetrationCount = new AtomicLong(0);
    private final AtomicLong bloomHitCount = new AtomicLong(0);
    private final AtomicLong bloomMissCount = new AtomicLong(0);

    /** 各类型布隆过滤器访问次数统计 - 用于监控各业务线使用情况 */
    private final ConcurrentHashMap<String, AtomicLong> filterHitCounts = new ConcurrentHashMap<>();

    public ImBloomFilterService(
            @Qualifier("messageBloomFilter") BloomFilter<String> messageBloomFilter,
            @Qualifier("userBloomFilter") BloomFilter<String> userBloomFilter,
            @Qualifier("groupBloomFilter") BloomFilter<String> groupBloomFilter) {
        this.messageBloomFilter = messageBloomFilter;
        this.userBloomFilter = userBloomFilter;
        this.groupBloomFilter = groupBloomFilter;
        log.info("[IM-BloomFilter] 布隆过滤器服务初始化完成");
    }

    /**
     * 判断消息ID可能存在于布隆过滤器中
     *
     * @param messageId 消息ID
     * @return true=可能存在,false=一定不存在
     */
    public boolean mightContainMessage(String messageId) {
        incrementBloomAccess("message");
        return messageBloomFilter.mightContain(messageId);
    }

    /**
     * 判断用户ID可能存在于布隆过滤器中
     *
     * @param userId 用户ID
     * @return true=可能存在,false=一定不存在
     */
    public boolean mightContainUser(String userId) {
        incrementBloomAccess("user");
        return userBloomFilter.mightContain(userId);
    }

    /**
     * 判断群组ID可能存在于布隆过滤器中
     *
     * @param groupId 群组ID
     * @return true=可能存在,false=一定不存在
     */
    public boolean mightContainGroup(String groupId) {
        incrementBloomAccess("group");
        return groupBloomFilter.mightContain(groupId);
    }

    /**
     * 将消息ID添加到布隆过滤器
     * 添加后mightContain方法可能返回true
     *
     * @param messageId 消息ID
     */
    public void addMessage(String messageId) {
        messageBloomFilter.put(messageId);
        incrementBloomHit("message");
        log.debug("[IM-BloomFilter] 添加消息ID: {}", messageId);
    }

    /**
     * 将用户ID添加到布隆过滤器
     *
     * @param userId 用户ID
     */
    public void addUser(String userId) {
        userBloomFilter.put(userId);
        incrementBloomHit("user");
        log.debug("[IM-BloomFilter] 添加用户ID: {}", userId);
    }

    /**
     * 将群组ID添加到布隆过滤器
     *
     * @param groupId 群组ID
     */
    public void addGroup(String groupId) {
        groupBloomFilter.put(groupId);
        incrementBloomHit("group");
        log.debug("[IM-BloomFilter] 添加群组ID: {}", groupId);
    }

    /**
     * 批量添加消息ID
     *
     * @param messageIds 消息ID集合
     */
    public void addMessages(Iterable<String> messageIds) {
        for (String messageId : messageIds) {
            messageBloomFilter.put(messageId);
        }
        incrementBloomHit("message");
    }

    /**
     * 批量添加用户ID
     *
     * @param userIds 用户ID集合
     */
    public void addUsers(Iterable<String> userIds) {
        for (String userId : userIds) {
            userBloomFilter.put(userId);
        }
        incrementBloomHit("user");
    }

    /**
     * 批量添加群组ID
     *
     * @param groupIds 群组ID集合
     */
    public void addGroups(Iterable<String> groupIds) {
        for (String groupId : groupIds) {
            groupBloomFilter.put(groupId);
        }
        incrementBloomHit("group");
    }

    /**
     * 检查消息穿透情况
     * <p>
     * 当mightContain返回false时，说明消息一定不存在于布隆过滤器中
     * 这可能表示消息确实不存在，或者布隆过滤器发生误判
     *
     * @param messageId 消息ID
     * @return true=过滤器中可能存在,false=一定不存在
     */
    public boolean checkMessagePenetration(String messageId) {
        if (!mightContainMessage(messageId)) {
            penetrationCount.incrementAndGet();
            log.debug("[IM-BloomFilter] 穿透消息ID: {}", messageId);
            return false;
        }
        return true;
    }

    /**
     * 检查用户穿透情况
     */
    public boolean checkUserPenetration(String userId) {
        if (!mightContainUser(userId)) {
            penetrationCount.incrementAndGet();
            log.debug("[IM-BloomFilter] 穿透用户ID: {}", userId);
            return false;
        }
        return true;
    }

    /**
     * 检查群组穿透情况
     */
    public boolean checkGroupPenetration(String groupId) {
        if (!mightContainGroup(groupId)) {
            penetrationCount.incrementAndGet();
            log.debug("[IM-BloomFilter] 穿透群组ID: {}", groupId);
            return false;
        }
        return true;
    }

    /**
     * 获取布隆过滤器统计数据
     */
    public BloomFilterStats getStats() {
        return new BloomFilterStats(
                penetrationCount.get(),
                bloomHitCount.get(),
                bloomMissCount.get(),
                filterHitCounts.getOrDefault("message", new AtomicLong(0)).get(),
                filterHitCounts.getOrDefault("user", new AtomicLong(0)).get(),
                filterHitCounts.getOrDefault("group", new AtomicLong(0)).get()
        );
    }

    /**
     * 增加布隆过滤器访问次数
     */
    private void incrementBloomAccess(String type) {
        filterHitCounts.computeIfAbsent(type, k -> new AtomicLong(0)).incrementAndGet();
    }

    /**
     * 增加布隆过滤器命中次数
     */
    private void incrementBloomHit(String type) {
        bloomHitCount.incrementAndGet();
    }

    /**
     * 布隆过滤器统计记录
     */
    public record BloomFilterStats(
            long penetrationBlocked,    // 被穿透拦截的请求数
            long bloomHits,             // 布隆过滤器命中总次数
            long bloomMisses,           // 布隆过滤器未命中次数
            long messageAccessCount,    // 消息过滤器访问次数统计
            long userAccessCount,       // 用户过滤器访问次数统计
            long groupAccessCount       // 群组过滤器访问次数统计
    ) {}
}
