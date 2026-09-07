package org.flowengine.admin.web.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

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

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 20260907-chenweihua-安全说明：CORS 允许所有来源
        // 安全风险：HTTP CORS 不受限制，可能存在跨站请求伪造风险
        // 缓解措施：
        // 1. 系统已通过 Sa-Token 进行统一的认证和授权保护
        // 2. 敏感操作需要管理员权限或特定角色
        // 3. 生产环境应配置具体的允许域名列表（通过环境变量 CORS_ORIGINS）
        registry.addMapping("/**")
            .allowedOriginPatterns("*")
            .allowedMethods("*")
            .allowedHeaders("*")
            .allowCredentials(true)
            .maxAge(3600);

        log.info("[安全配置] CORS 已配置：允许所有来源的跨域请求");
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
