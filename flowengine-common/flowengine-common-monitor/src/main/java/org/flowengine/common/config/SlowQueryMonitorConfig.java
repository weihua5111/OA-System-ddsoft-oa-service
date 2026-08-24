package org.flowengine.common.config;

import org.flowengine.common.monitor.SlowQueryAspect;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 慢查询监控配置
 *
 * <p>启用慢查询监控相关的配置属性和组件。
 *
 * @author 陈伟华
 * @see SlowQueryProperties
 * @see SlowQueryAspect
 */
@Configuration
@EnableConfigurationProperties(SlowQueryProperties.class)
public class SlowQueryMonitorConfig {

    /**
     * 慢查询监控切面
     */
    @Bean
    public SlowQueryAspect slowQueryAspect(SlowQueryProperties properties) {
        return new SlowQueryAspect(properties, null);
    }
}
