package org.flowengine.common.mybatis.slow;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * 20261219-chenweihua 裸 JDBC 慢 SQL 采集自动装配。
 *
 * <p>：覆盖 JdbcTemplate 直查与原生 JDBC（它们不走 MyBatis 插件链）。
 * 开关：{@code flowengine.slow-log.jdbc.enabled}，<b>默认关闭</b>（matchIfMissing=false）——
 * 该代理挂在全站 DataSource 上，且当前仓库无法做完整启动冒烟，由使用方显式开启。
 *
 * <p>开启后仍需 {@code flowengine.slow-log.enabled}（总开关）开启且采集实现已注册，否则代理零成本短路。
 */
@Slf4j
@AutoConfiguration
@ConditionalOnProperty(prefix = "flowengine.slow-log.jdbc", name = "enabled", havingValue = "true", matchIfMissing = false)
public class SlowSqlJdbcAutoConfiguration {

    /**
     * 必须是 static：BeanPostProcessor 要在其它 Bean 初始化之前注册，
     * 否则 DataSource 自身及依赖它的 Bean 会漏挂代理（与 demoModeJdbcTemplatePostProcessor 同理）。
     */
    @Bean
    public static BeanPostProcessor slowSqlJdbcBeanPostProcessor() {
        log.info("[慢SQL] 裸 JDBC 慢 SQL 采集已开启（flowengine.slow-log.jdbc.enabled=true）");
        return new SlowSqlJdbcBeanPostProcessor();
    }
}
