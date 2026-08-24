package org.flowengine.application.cqrs.config;

import org.flowengine.application.cqrs.interceptor.CqrsInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.AuditInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.CircuitBreakerInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.ContextInitInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.IdempotencyInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.LoggingInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.MetricsInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.RateLimiterInterceptor;
import org.flowengine.application.cqrs.interceptor.impl.TransactionInterceptor;
import org.flowengine.application.cqrs.metrics.CqrsMetrics;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * CQRS 自动装配
 * <p>
 * 默认装配所有拦截器。如果用户自定义了同名 Bean，则使用用户 Bean。
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@Configuration
@ConditionalOnProperty(prefix = "flowengine.cqrs", name = "enabled", havingValue = "true", matchIfMissing = true)
public class CqrsAutoConfiguration {

    // ==================== 配置属性 ====================

    @Bean
    @ConditionalOnMissingBean
    public CqrsProperties cqrsProperties() {
        return new CqrsProperties();
    }

    // ==================== 拦截器默认实现 ====================

    @Bean
    @ConditionalOnMissingBean
    public ContextInitInterceptor contextInitInterceptor() {
        return new ContextInitInterceptor();
    }

    @Bean
    @ConditionalOnMissingBean
    public LoggingInterceptor loggingInterceptor() {
        return new LoggingInterceptor();
    }

    @Bean
    @ConditionalOnMissingBean
    public MetricsInterceptor metricsInterceptor(CqrsMetrics metrics) {
        return new MetricsInterceptor(metrics);
    }

    @Bean
    @ConditionalOnMissingBean
    public IdempotencyInterceptor idempotencyInterceptor(ApplicationContext ctx,
                                                          CqrsProperties properties,
                                                          org.flowengine.application.cqrs.metrics.CqrsMetrics metrics) {
        return new IdempotencyInterceptor(ctx, properties, metrics);
    }

    @Bean(name = "cqrsTransactionInterceptor")
    @ConditionalOnMissingBean
    public TransactionInterceptor transactionInterceptor(PlatformTransactionManager txManager,
                                                        CqrsProperties properties) {
        return new TransactionInterceptor(txManager, properties);
    }

    @Bean
    @ConditionalOnMissingBean
    public CircuitBreakerInterceptor circuitBreakerInterceptor(CqrsProperties properties,
                                                                org.flowengine.application.cqrs.metrics.CqrsMetrics metrics) {
        return new CircuitBreakerInterceptor(properties, metrics);
    }

    @Bean
    @ConditionalOnMissingBean
    public RateLimiterInterceptor rateLimiterInterceptor(CqrsProperties properties,
                                                          org.flowengine.application.cqrs.metrics.CqrsMetrics metrics) {
        return new RateLimiterInterceptor(properties, metrics);
    }

    @Bean
    @ConditionalOnMissingBean
    public AuditInterceptor auditInterceptor(org.flowengine.application.cqrs.audit.CqrsAuditLogger auditLogger) {
        return new AuditInterceptor(auditLogger);
    }

    /**
     * 把所有拦截器装配成 List（CqrsDispatcher 通过 ObjectProvider 注入）
     */
    @Bean
    @ConditionalOnMissingBean(name = "cqrsInterceptorList")
    public List<CqrsInterceptor> cqrsInterceptorList(
            ContextInitInterceptor contextInit,
            LoggingInterceptor logging,
            MetricsInterceptor metrics,
            IdempotencyInterceptor idempotency,
            @org.springframework.beans.factory.annotation.Qualifier("cqrsTransactionInterceptor") TransactionInterceptor transaction,
            CircuitBreakerInterceptor circuitBreaker,
            RateLimiterInterceptor rateLimiter,
            AuditInterceptor audit) {
        List<CqrsInterceptor> list = new ArrayList<>(8);
        list.add(contextInit);
        list.add(logging);
        list.add(metrics);
        list.add(idempotency);
        list.add(transaction);
        list.add(circuitBreaker);
        list.add(rateLimiter);
        list.add(audit);
        return list;
    }
}
