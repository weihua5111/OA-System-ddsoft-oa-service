package org.flowengine.common.mybatis.demo;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 把容器里的 {@link JdbcTemplate} 统一换成 {@link DemoModeJdbcTemplate}。
 *
 * <p>20261123-chenweihua：为什么用 BeanPostProcessor 而不是在配置类里自己声明一个
 * {@code JdbcTemplate} Bean。本仓除 Spring Boot 自动配置的那个实例外，还有
 * {@code @Bean("auditJdbcTemplate")} 这样的额外实例（{@code DatabaseConfig}），
 * 自己声明只能覆盖其中一个；后处理器覆盖全部，且业务代码一个字段都不用改。
 *
 * <p>特意不注入 {@code DemoModeGuard}：BeanPostProcessor 若依赖普通 Bean，会让那个 Bean
 * 在「所有后处理器注册完成之前」就被创建，丢掉自动注入（典型症状是 {@code @Value} 全为默认值）。
 * 守卫在这里按需从容器取，取不到（单测场景）就原样返回。
 */
@Slf4j
public class DemoModeJdbcTemplatePostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String beanName) {
        if (!(bean instanceof JdbcTemplate jdbcTemplate) || bean instanceof DemoModeJdbcTemplate) {
            return bean;
        }
        JdbcTemplate guarded = DemoModeJdbcTemplate.wrap(jdbcTemplate);
        if (guarded != jdbcTemplate) {
            log.info("[DemoMode] JdbcTemplate「{}」已挂上演示模式守卫", beanName);
        }
        return guarded;
    }
}
