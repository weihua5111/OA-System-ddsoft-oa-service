package org.flowengine.adapter.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置
 *
 * 配置内容：
 * - CORS 跨域配置
 * - 拦截器配置
 * - 路径映射
 * - 静态资源映射
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${flowengine.oss.local.root:/data/oss}")
    private String localRoot;

    /**
     * CORS 允许的来源白名单。
     * 安全加固：原先为 "*:*"，等价于放行任意站点，且配合 allowCredentials(true)
     * 可让外部页面携带用户 Cookie 跨域调用全部接口；改为白名单后默认只放开本地前端开发地址，
     * 生产环境通过 flowengine.cors.allowed-origins 配置真实域名。
     */
    @Value("${flowengine.cors.allowed-origins:http://localhost:5173,https://localhost:5173,http://127.0.0.1:5173}")
    private String[] allowedOrigins;

    /**
     * 配置 CORS 跨域
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .exposedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
        log.info("CORS 跨域配置完成，允许来源: {}", java.util.Arrays.toString(allowedOrigins));
    }

    /**
     * 配置拦截器
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 可添加自定义拦截器
        // registry.addInterceptor(new XxxInterceptor())
        //         .addPathPatterns("/api/**")
        //         .excludePathPatterns("/api/public/**");
        log.info("拦截器配置完成");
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
        log.info("静态资源映射配置完成: /files/** -> {}", fileLocation);
    }
}