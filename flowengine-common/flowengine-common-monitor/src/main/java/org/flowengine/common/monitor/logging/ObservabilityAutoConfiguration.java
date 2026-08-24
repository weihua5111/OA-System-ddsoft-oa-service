package org.flowengine.common.monitor.logging;

import org.flowengine.common.monitor.trace.TraceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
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
 *
 * @author 陈伟华
 * @since 2026-04-14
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

    /**
     * 注册 TraceContext Bean
     */
    @Bean
    public TraceContext traceContext() {
        return new TraceContext();
    }
}