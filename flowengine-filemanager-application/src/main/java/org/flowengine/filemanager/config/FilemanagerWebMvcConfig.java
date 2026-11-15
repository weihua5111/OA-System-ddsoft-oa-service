package org.flowengine.filemanager.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 20261115-chenweihua：P1-07 注册文件管理限流拦截器。
 * 仅覆盖文件管理相关路径，不影响其它模块。限流器选择与开关见 {@link FilemanagerRateLimitInterceptor}。
 */
@Configuration
public class FilemanagerWebMvcConfig implements WebMvcConfigurer {

    private final FilemanagerRateLimitInterceptor rateLimitInterceptor;

    public FilemanagerWebMvcConfig(FilemanagerRateLimitInterceptor rateLimitInterceptor) {
        this.rateLimitInterceptor = rateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(rateLimitInterceptor)
                .addPathPatterns(
                        "/fe/file-manager/**",
                        "/fe/file/**",
                        "/admin/file_manager/**",
                        "/admin/file_manager_del/**",
                        "/admin/file_manager_log/**",
                        "/admin/file_upload/**",
                        "/admin/file_record/**",
                        "/admin/file_auth_manager/**",
                        "/admin/file_share/**",
                        "/admin/file_library/**",
                        "/admin/file_integrity/**"
                );
    }
}