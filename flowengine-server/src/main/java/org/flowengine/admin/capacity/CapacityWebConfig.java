package org.flowengine.admin.capacity;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 注册 L2 单用户配额拦截器：order 10，排在 SaInterceptor（默认 order 0）之后，
 * 确保进入拦截器时登录态已经解析。
 */
@Configuration
public class CapacityWebConfig implements WebMvcConfigurer {

    private final UserQuotaInterceptor userQuotaInterceptor;

    public CapacityWebConfig(UserQuotaInterceptor userQuotaInterceptor) {
        this.userQuotaInterceptor = userQuotaInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(userQuotaInterceptor).addPathPatterns("/**").order(10);
    }
}