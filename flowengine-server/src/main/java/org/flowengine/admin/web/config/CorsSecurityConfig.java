package org.flowengine.admin.web.config;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.security.CorsOriginUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.config.annotation.CorsRegistration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Set;

/**
 * 20260513-修复：CORS 和安全响应头配置
 * <p>
 * 允许 WebSocket 连接：
 * - Access-Control-Allow-Origin: *
 * - Access-Control-Allow-Headers: *
 * - Access-Control-Allow-Methods: *
 * - Content-Security-Policy: connect-src * ws: wss:
 *
 * @author 陈伟华
 */
@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
@Slf4j
public class CorsSecurityConfig implements WebMvcConfigurer {

    @Value("${flowengine.oss.local.root:/data/oss}")
    private String localRoot;

    /**
     * 跨域来源白名单，与 SecurityHeaderFilter、加密响应包装器共用同一配置项。
     * 留空表示尚未配置，此时沿用历史行为（任意来源），以保证存量前端不被收紧策略打断。
     */
    @Value("${flowengine.cors.allowed-origins:}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        CorsRegistration registration = registry.addMapping("/**")
            .allowedMethods("GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);

        Set<String> origins = CorsOriginUtils.parse(allowedOrigins);
        if (origins.isEmpty()) {
            // 未配置白名单时保持历史行为：直接拒绝会让尚未登记的部署方前端整体不可用
            registration.allowedOriginPatterns("*");
            log.warn("[安全告警] flowengine.cors.allowed-origins 未配置，CORS 仍允许任意来源携带凭证跨域访问；"
                + "生产环境必须显式枚举前端来源域名并重启生效。");
        } else {
            registration.allowedOrigins(origins.toArray(new String[0]));
            log.info("[安全配置] CORS 白名单已启用：{}", origins);
        }
    }

    /**
     * 20260515-陈伟华-配置静态资源映射：将 /files/** 映射到本地文件系统
     * 用于 IM 图片、文件等静态资源的访问
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 映射 /files/** 到本地文件系统
        String fileLocation = "file:" + localRoot + "/";
        registry.addResourceHandler("/files/**")
                .addResourceLocations(fileLocation);
        log.info("[静态资源] 映射配置完成: /files/** -> {}", fileLocation);
    }
}
