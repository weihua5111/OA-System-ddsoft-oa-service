package org.flowengine.common.web.config;

import cn.hutool.core.lang.Validator;
import org.flowengine.common.web.interceptor.PlusWebInvokeTimeInterceptor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.format.FormatterRegistry;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;

import java.util.Date;

/**
 * 通用配置
 *
 * @author 陈伟华
 */
@AutoConfiguration
public class ResourcesConfig {

    @Bean
    public PlusWebInvokeTimeInterceptor plusWebInvokeTimeInterceptor() {
        return new PlusWebInvokeTimeInterceptor();
    }

    @Bean
    public FormatterRegistry dateFormatterRegistry(FormatterRegistry registry) {
        // 全局日期格式转换配置
        registry.addConverter(String.class, Date.class, source -> {
            if (Validator.isNull(source) || source.isBlank()) {
                return null;
            }
            try {
                return cn.hutool.core.date.DateUtil.parse(source).toJdkDate();
            } catch (Exception e) {
                return null;
            }
        });
        return registry;
    }

    /**
     * 跨域配置
     *
     * 20260907-chenweihua-安全说明：CORS 允许所有来源，支持环境变量覆盖
     * 安全风险：HTTP CORS 不受限制，可能存在跨站请求伪造风险
     * 缓解措施：
     * 1. 系统已通过 Sa-Token 进行统一的认证和授权保护
     * 2. 敏感操作需要管理员权限或特定角色
     * 3. 生产环境应通过环境变量 CORS_ORIGINS 配置具体的允许域名列表
     *    例如：CORS_ORIGINS=https://domain1.com,https://domain2.com
     */
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        // 优先使用环境变量配置的具体域名
        String allowedOrigins = System.getenv("CORS_ORIGINS");
        if (allowedOrigins != null && !allowedOrigins.isBlank()) {
            for (String origin : allowedOrigins.split(",")) {
                config.addAllowedOriginPattern(origin.trim());
            }
        } else {
            // 默认允许所有来源，便于开发环境使用
            config.addAllowedOriginPattern("*");
        }
        // 设置访问源请求头
        config.addAllowedHeader("*");
        // 设置访问源请求方法
        config.addAllowedMethod("*");
        // 有效期 1800秒
        config.setMaxAge(1800L);
        // 添加映射路径，拦截一切请求
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        // 返回新的CorsFilter
        return new CorsFilter(source);
    }
}