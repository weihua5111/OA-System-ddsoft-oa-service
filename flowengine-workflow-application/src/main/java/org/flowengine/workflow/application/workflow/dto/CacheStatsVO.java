package org.flowengine.workflow.application.workflow.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 缓存统计结果VO (class)
 * 用于返回缓存统计信息
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class CacheStatsVO {
    private long totalKeys;
    private long userCacheKeys;
    private long groupCacheKeys;
    private long overallCacheKeys;
    private double hitRate;
    private Long timestamp;

    /**
     * 创建空的缓存统计
     */
    public static CacheStatsVO empty() {
        return new CacheStatsVO(0, 0, 0, 0, 0.0, System.currentTimeMillis());
    }

    /**
     * 创建缓存统计
     */
    public static CacheStatsVO of(long totalKeys, long userCacheKeys, long groupCacheKeys, long overallCacheKeys, double hitRate) {
        return new CacheStatsVO(totalKeys, userCacheKeys, groupCacheKeys, overallCacheKeys, hitRate, System.currentTimeMillis());
    }
}
