package org.flowengine.carousel.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 轮播图模块配置属性
 * <p>
 * 用于配置轮播图模块的启用状态和相关参数
 *
 * @author 陈伟华
 * @date 2026-04-07
 */
@Data
@ConfigurationProperties(prefix = "flowengine.carousel")
public class CarouselProperties {

    /**
     * 是否启用轮播图模块，默认true
     */
    private boolean enabled = true;

    /**
     * 虚拟线程池是否启用，默认true
     * <p>
     * JDK 25 虚拟线程用于高并发I/O场景
     */
    private boolean virtualThreadEnabled = true;

    /**
     * 轮播图管理是否启用，默认true
     */
    private boolean carouselEnabled = true;
}
