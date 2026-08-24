package org.flowengine.admin.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import jakarta.servlet.DispatcherType;

/**
 * Security 配置
 * 提供 PasswordEncoder 等安全相关 Bean
 * 注意：禁用 Spring Security 表单登录，只使用 Sa-Token 进行认证
 *
 * <p><b>2026-06-17 修复</b>：Flowable 8.0.0 的 flowable-spring-boot-starter-rest 会注册多个
 * DispatcherServlet（/process-api, /cmmn-api, /dmn-api, /event-registry-api, /idm-api），
 * Spring Security 6 的 requestMatchers("/xxx") 无法解析（抛 IllegalArgumentException
 * "more than one mappable servlet"），改用 dispatcherTypeMatchers 限定主 DispatcherServlet。
 *
 * <p>20260723-说明：本项目使用 Sa-Token 做认证 + 自定义注解做权限控制，
 * 不依赖 Spring Security 的方法级权限，故未开启 {@code @EnableMethodSecurity}。
 *
 * @author 陈伟华
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * 禁用 Spring Security 表单登录，只使用 Sa-Token
     * 否则所有请求都会被 Spring Security 拦截并返回登录表单
     */
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws 
    Exception {
        http
            // 禁用 CSRF（Sa-Token 会处理）
            .csrf(AbstractHttpConfigurer::disable)
            // 禁用 HTTP Basic 认证
            .httpBasic(AbstractHttpConfigurer::disable)
            // 禁用表单登录（只使用 Sa-Token）
            .formLogin(AbstractHttpConfigurer::disable)
            // 禁用登出（Sa-Token 会处理）
            .logout(AbstractHttpConfigurer::disable)
            // 允许所有请求通过（Sa-Token 拦截器已处理认证）
            // 2026-06-17：用 dispatcherTypeMatchers(REQUEST) 限定主 DispatcherServlet，
            // 避免 Spring Security 6 在多 servlet 容器（Flowable 8 starter-rest 注入 5 个）下
            // 无法解析 requestMatchers("/xxx") 的 servlet 归属
            .authorizeHttpRequests(auth -> auth
                .dispatcherTypeMatchers(DispatcherType.REQUEST).permitAll()
                .anyRequest().permitAll()
            );
        return http.build();
    }
}
