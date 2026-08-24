package org.flowengine.infrastructure.im.config;

import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnels;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

/**
 * IM布隆过滤器配置类
 * <p>
 * 用于高性能去重和数据存在性判断：
 * - 消息ID去重：快速判断消息是否已存在，避免重复存储
 * - 误判率控制：1%的误判率在存储空间和准确性间取得平衡
 * - 容量规划：消息100万、用户50万、群组10万容量设计
 * <p>
 * 应用场景：
 * - 新消息入库前快速去重检查
 * - 用户ID快速存在性判断
 * - 群组ID快速存在性判断
 *
 * @author 陈伟华
 * @note 2026-04-06-优化配置以获得最佳性能
 */
@Configuration
public class ImBloomFilterConfig {
    private static final Logger log = LoggerFactory.getLogger(ImBloomFilterConfig.class);

    /** 消息布隆过滤器预期插入数量 */
    private static final long MESSAGE_BLOOM_CAPACITY = 1_000_000;

    /** 用户布隆过滤器预期插入数量 */
    private static final long USER_BLOOM_CAPACITY = 500_000;

    /** 群组布隆过滤器预期插入数量 */
    private static final long GROUP_BLOOM_CAPACITY = 100_000;

    /** 期望误判率 1% */
    private static final double DEFAULT_FPP = 0.01;

    /**
     * 消息布隆过滤器实例
     * 用于消息ID去重和快速存在性判断
     * <p>
     * 容量规划：100万消息
     * 误判率控制：1%
     * 内存占用：约1.2MB
     */
    @Bean("messageBloomFilter")
    public BloomFilter<String> messageBloomFilter() {
        BloomFilter<String> filter = BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                MESSAGE_BLOOM_CAPACITY,
                DEFAULT_FPP
        );
        log.info("[IM-BloomFilter] 消息布隆过滤器已创建，容量: {}, 误判率: {}",
                MESSAGE_BLOOM_CAPACITY, DEFAULT_FPP);
        return filter;
    }

    /**
     * 用户布隆过滤器实例
     * 用于用户ID存在性快速判断
     * <p>
     * 容量规划：50万用户
     * 误判率控制：1%
     * 内存占用：约600KB
     */
    @Bean("userBloomFilter")
    public BloomFilter<String> userBloomFilter() {
        BloomFilter<String> filter = BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                USER_BLOOM_CAPACITY,
                DEFAULT_FPP
        );
        log.info("[IM-BloomFilter] 用户布隆过滤器已创建，容量: {}, 误判率: {}",
                USER_BLOOM_CAPACITY, DEFAULT_FPP);
        return filter;
    }

    /**
     * 群组布隆过滤器实例
     * 用于群组ID存在性快速判断
     * <p>
     * 容量规划：10万群组
     * 误判率控制：1%
     * 内存占用：约120KB
     */
    @Bean("groupBloomFilter")
    public BloomFilter<String> groupBloomFilter() {
        BloomFilter<String> filter = BloomFilter.create(
                Funnels.stringFunnel(StandardCharsets.UTF_8),
                GROUP_BLOOM_CAPACITY,
                DEFAULT_FPP
        );
        log.info("[IM-BloomFilter] 群组布隆过滤器已创建，容量: {}, 误判率: {}",
                GROUP_BLOOM_CAPACITY, DEFAULT_FPP);
        return filter;
    }
}
