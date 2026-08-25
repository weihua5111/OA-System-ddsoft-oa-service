package org.flowengine.search.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 搜索模块配置属性
 * <p>
 * 用于配置搜索模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-02
 */
@Data
@ConfigurationProperties(prefix = "flowengine.search")
public class SearchProperties {

    /**
     * 是否启用搜索模块，默认true
     */
    private boolean enabled = true;

    /**
     * 搜索历史是否启用，默认true
     */
    private boolean historyEnabled = true;

    /**
     * 搜索收藏是否启用，默认true
     */
    private boolean favoriteEnabled = true;

    /**
     * 搜索趋势是否启用，默认true
     */
    private boolean trendingEnabled = true;

    /**
     * 全文搜索是否启用，默认true
     */
    private boolean fullTextEnabled = true;

    /**
     * 搜索结果缓存时间（秒），默认300
     */
    private int cacheExpireSeconds = 300;

    /**
     * 热门搜索数量上限，默认10
     */
    private int trendingLimit = 10;

    /**
     * 搜索历史数量上限，默认50
     */
    private int historyLimit = 50;
}
