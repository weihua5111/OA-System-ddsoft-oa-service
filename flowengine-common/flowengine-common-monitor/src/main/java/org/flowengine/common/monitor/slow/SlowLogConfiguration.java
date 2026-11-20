package org.flowengine.common.monitor.slow;

import org.flowengine.common.monitor.trace.TraceContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Lazy;

import javax.sql.DataSource;

/**
 * 慢请求 / 慢 SQL 监控装配。
 *
 * <p>20261117-chenweihua：以 AutoConfiguration 方式装配，而不是依赖组件扫描——
 * monitor 是"被各业务模块当 jar 依赖"的基础设施，很多场景下不会扫描 org.flowengine.common.monitor，
 * 自动配置能保证引入 jar 即生效。
 *
 * <p>拦截器注册放在 {@link SlowLogWebConfiguration}（无注解的普通类，只在此处以 @Bean 注册一次），
 * 避免两件事：一是"配置类构造器依赖自己定义的 Bean"造成的循环依赖；
 * 二是类上带 @Configuration 时被组件扫描二次注册，导致拦截器挂两遍。
 *
 * <p>{@code flowengine.slow-log.enabled=false} 时整体不装配：
 * 拦截器因实现未注册而短路，业务 SQL 连一次计时都不付。
 */
@Slf4j
@AutoConfiguration
@EnableConfigurationProperties(SlowLogProperties.class)
@ConditionalOnProperty(prefix = "flowengine.slow-log", name = "enabled", havingValue = "true", matchIfMissing = true)
public class SlowLogConfiguration {

    /** 异步落库器（有界队列，写库失败不影响业务） */
    @Bean
    @ConditionalOnMissingBean
    public SlowLogWriter slowLogWriter(DataSource dataSource, SlowLogProperties properties) {
        return new SlowLogWriter(dataSource, properties);
    }

    /** 查询服务（JdbcTemplate 直查，绕过 MyBatis 插件避免自采集） */
    @Bean
    @ConditionalOnMissingBean
    public SlowLogQueryService slowLogQueryService(DataSource dataSource) {
        return new SlowLogQueryService(dataSource);
    }

    /** 页面耗时异步落库器（20261118-chenweihua，独立队列，不和请求级日志互相挤占） */
    @Bean
    @ConditionalOnMissingBean
    public PageMetricWriter pageMetricWriter(DataSource dataSource, SlowLogProperties properties) {
        return new PageMetricWriter(dataSource, properties);
    }

    /** 页面耗时查询服务 */
    @Bean
    @ConditionalOnMissingBean
    public PageMetricQueryService pageMetricQueryService(DataSource dataSource) {
        return new PageMetricQueryService(dataSource);
    }

    /** MyBatis 采集实现：启动时注册进 SlowSqlRecorderHolder，关闭时摘除 */
    /**
     * MyBatis 采集实现：启动时注册进 SlowSqlRecorderHolder，关闭时摘除。
     *
     * <p><b>必须 {@code @Lazy(false)}</b>：本项目开了 {@code spring.main.lazy-initialization=true}，
     * 该 Bean 没有任何注入点（靠 initMethod 反向注册），懒加载下永远不会被实例化，
     * initMethod 也就不执行 —— 表现为"接口耗时记到了，但 sql_count 恒为 0"，且日志里没有任何异常。
     * 显式强制立即初始化，才能保证 SQL 插件拿到注册点。
     */
    @Bean(initMethod = "register", destroyMethod = "unregister")
    @Lazy(false)
    @ConditionalOnMissingBean
    public SlowSqlRecorderImpl slowSqlRecorder(SlowLogProperties properties, SlowLogWriter writer) {
        log.info("[慢日志] 装配 SQL 采集实现：request-threshold={}ms sql-threshold={}ms",
                properties.getRequestThresholdMs(), properties.getSqlThresholdMs());
        return new SlowSqlRecorderImpl(properties, writer);
    }

    /** MVC 拦截器：负责请求级计时与归属人采集 */
    @Bean
    @ConditionalOnMissingBean
    public SlowRequestInterceptor slowRequestInterceptor(SlowLogProperties properties, SlowLogWriter writer,
                                                         TraceContext traceContext) {
        return new SlowRequestInterceptor(properties, writer, traceContext);
    }

    /** 把拦截器挂到 MVC 链上（单例注册，不会重复挂载） */
    @Bean
    public SlowLogWebConfiguration slowLogWebConfiguration(SlowRequestInterceptor slowRequestInterceptor) {
        return new SlowLogWebConfiguration(slowRequestInterceptor);
    }
}
