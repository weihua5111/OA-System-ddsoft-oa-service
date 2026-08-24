package org.flowengine.common.result.config;

import org.flowengine.common.result.R;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * FlowEngine 统一响应自动配置
 *
 * @author 陈伟华
 */
@AutoConfiguration
public class CommonAutoConfiguration {

    @Bean
    public R<?> r() {
        return new R<>();
    }
}
