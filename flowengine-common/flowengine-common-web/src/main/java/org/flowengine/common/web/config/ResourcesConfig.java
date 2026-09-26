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
     * 跨域配置：只允许白名单来源。
     * <p>
     * 安全加固：原先在环境变量缺失时回落到通配来源 "*"，且同时开启 allowCredentials(true)，
     * 任意站点都能携带用户 Cookie 跨域调用本系统接口。此处改为默认仅放开本地前端开发地址，
     * 生产必须通过环境变量 CORS_ORIGINS 指定真实域名，例如：
     * CORS_ORIGINS=https://domain1.com,https://domain2.com
     */
    private static final String DEFAULT_ALLOWED_ORIGINS =
            "http://localhost:5173,https://localhost:5173,http://127.0.0.1:5173";

    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        // 优先使用环境变量配置的具体域名
        String allowedOrigins = System.getenv("CORS_ORIGINS");
        if (allowedOrigins == null || allowedOrigins.isBlank()) {
            allowedOrigins = DEFAULT_ALLOWED_ORIGINS;
        }
        for (String origin : allowedOrigins.split(",")) {
            if (!origin.isBlank()) {
                config.addAllowedOriginPattern(origin.trim());
            }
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