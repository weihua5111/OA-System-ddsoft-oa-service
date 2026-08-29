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
     * ⚠️ 安全警告：生产环境必须限制 allowedOriginPatterns
     * 建议通过环境变量配置：CORS_ORIGINS=https://domain1.com,https://domain2.com
     */
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        // ⚠️ 开发环境允许所有来源，生产环境必须限制
        // 使用通配符模式支持子域名：https://*.example.com
        // 生产环境建议配置具体域名列表
        String allowedOrigins = System.getenv("CORS_ORIGINS");
        if (allowedOrigins != null && !allowedOrigins.isBlank()) {
            for (String origin : allowedOrigins.split(",")) {
                config.addAllowedOriginPattern(origin.trim());
            }
        } else {
            // 开发环境允许所有来源，避免跨网段开发时的 CORS 问题
            // 生产环境务必通过 CORS_ORIGINS 环境变量限制具体域名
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