package org.flowengine.common.monitor.slow;

import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 慢接口拦截器的 MVC 注册。
 *
 * <p>20261117-chenweihua：<b>刻意不加 {@code @Configuration}/{@code @Component}</b>。
 * 只由 {@link SlowLogConfiguration} 用 {@code @Bean} 注册一次：
 * <ul>
 *   <li>若加了 @Configuration，monitor 包被组件扫描时会再生成一个同名 Bean，
 *       拦截器被注册两次（虽不致命，但会重复计时、重复开上下文）；</li>
 *   <li>若让 SlowLogConfiguration 自己实现 WebMvcConfigurer 并在构造器注入自己定义的
 *       interceptor Bean，会形成"配置类实例 ↔ Bean"的循环依赖。</li>
 * </ul>
 */
public class SlowLogWebConfiguration implements WebMvcConfigurer {

    private final SlowRequestInterceptor slowRequestInterceptor;

    public SlowLogWebConfiguration(SlowRequestInterceptor slowRequestInterceptor) {
        this.slowRequestInterceptor = slowRequestInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 采集口径与排除路径由 SlowLogProperties 控制，这里挂全路径
        registry.addInterceptor(slowRequestInterceptor).addPathPatterns("/**");
    }
}
