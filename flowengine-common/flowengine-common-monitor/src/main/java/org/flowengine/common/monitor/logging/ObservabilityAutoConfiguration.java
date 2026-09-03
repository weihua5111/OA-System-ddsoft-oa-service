package org.flowengine.common.monitor.logging;

import org.flowengine.common.monitor.trace.TraceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * FlowEngine 可观测性自动配置
 * <p>
 * 配置链路追踪和日志拦截器。
 * <p>
 * 配置开关：
 * <ul>
 *   <li>flowengine.monitor.trace.enabled（默认true）</li>
 *   <li>flowengine.monitor.logging.enabled（默认true）</li>
 * </ul>
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.monitor", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ObservabilityAutoConfiguration implements WebMvcConfigurer {

    @Autowired
    private TraceContext traceContext;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new ModuleLoggingInterceptor(traceContext))
                .addPathPatterns("/**")
                .excludePathPatterns("/actuator/**", "/error", "/health");
    }

    // TraceContext Bean 由其自身的 @Component 单一注册，避免与本类的 @Bean 撞名导致
    // allow-bean-definition-overriding 开启下的同名覆盖 + @Configuration 自引用循环。
}