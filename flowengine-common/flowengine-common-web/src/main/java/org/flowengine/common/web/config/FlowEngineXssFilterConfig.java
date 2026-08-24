package org.flowengine.common.web.config;

import jakarta.servlet.DispatcherType;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.web.config.properties.XssProperties;
import org.flowengine.common.web.filter.XssFilter;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistration;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;

/**
 * XSS 过滤器自动配置
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(XssProperties.class)
public class FlowEngineXssFilterConfig {

    @Bean
    @ConditionalOnProperty(value = "xss.enabled", havingValue = "true", matchIfMissing = true)
    @FilterRegistration(
        name = "flowEngineXssFilter",
        urlPatterns = "/*",
        order = FilterRegistrationBean.HIGHEST_PRECEDENCE + 1,
        dispatcherTypes = DispatcherType.REQUEST
    )
    public XssFilter xssFilter(XssProperties properties) {
        log.info("XSS Filter enabled with mode: {}, exclude URLs: {}",
            properties.getMode(), properties.getExcludeUrls().size());
        XssFilter filter = new XssFilter();
        filter.setExcludeUrls(properties.getExcludeUrls());
        filter.setProperties(properties);
        return filter;
    }
}
