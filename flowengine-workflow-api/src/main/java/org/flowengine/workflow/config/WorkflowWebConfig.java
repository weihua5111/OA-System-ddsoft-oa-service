package org.flowengine.workflow.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.security.CorsOriginUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * 工作流Web配置
 * 配置CORS、拦截器、高性能线程池
 */
@Slf4j
@Configuration
public class WorkflowWebConfig implements WebMvcConfigurer {

    /**
     * 20261018-chenweihua-安全整改：原为 allowedOriginPatterns("*") + allowCredentials(true)，
     * 等价于放行任意站点携带 Cookie 跨域读工作流接口。adapter 侧已按
     * flowengine.cors.allowed-origins 收紧，本处此前漏改，使 /workflow/** 成为绕过口。
     * 口径与 CorsSecurityConfig 一致：白名单为空时不注册任何来源（只放同源）。
     */
    @Value("${flowengine.cors.allowed-origins:}")
    private String allowedOrigins;

    /**
     * CORS跨域配置
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        CorsRegistration registration = registry.addMapping("/workflow/**")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);

        Set<String> origins = CorsOriginUtils.parse(allowedOrigins);
        if (origins.isEmpty()) {
            log.warn("[安全告警] flowengine.cors.allowed-origins 为空，/workflow/** 已关闭全部跨域授权"
                + "（同源不受影响）；需要跨域时必须显式枚举前端来源域名。");
        } else {
            registration.allowedOrigins(origins.toArray(new String[0]));
        }
    }
}
