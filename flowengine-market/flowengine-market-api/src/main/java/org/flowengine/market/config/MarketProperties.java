package org.flowengine.market.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 招投标 + 市场 + 培训 + 图书馆 + 问答 + 百科模块配置属性
 * <p>
 * 用于配置市场相关模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-03
 */
@Data
@ConfigurationProperties(prefix = "flowengine.market")
public class MarketProperties {

    /**
     * 是否启用市场模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 招投标管理是否启用，默认true
     */
    private boolean biddingEnabled = true;

    /**
     * 海合云市场是否启用，默认true
     */
    private boolean cloudMarketEnabled = true;

    /**
     * 培训学院是否启用，默认true
     */
    private boolean trainingEnabled = true;

    /**
     * 图书馆管理是否启用，默认true
     */
    private boolean libraryEnabled = true;

    /**
     * 问答管理是否启用，默认true
     */
    private boolean qaEnabled = true;

    /**
     * 百科管理是否启用，默认true
     */
    private boolean wikiEnabled = true;

    /**
     * 模块管理是否启用，默认true
     */
    private boolean moduleEnabled = true;
}
