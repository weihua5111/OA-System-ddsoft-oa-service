package org.flowengine.common.mybatis.aspect;

import com.baomidou.dynamic.datasource.toolkit.DynamicDataSourceContextHolder;
import lombok.extern.slf4j.Slf4j;
import org.aopalliance.aop.Advice;
import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.Pointcut;
import org.springframework.aop.support.AbstractPointcutAdvisor;
import org.springframework.core.Ordered;

/**
 * 定时任务数据源隔离 Advisor。
 *
 * <p>20261130-chenweihua：把 {@code @Scheduled} 方法整体切到独立的 scheduler 数据源，
 * 与 Web 请求用的 master 池物理隔离。这样即使 Web 侧长事务/慢查询把 master 的 100 个连接占满，
 * 定时任务仍能拿到自己的连接池，不再出现
 * {@code CannotGetJdbcConnectionException: Failed to obtain JDBC Connection}。
 *
 * <p>【为什么 order 要尽量靠前】数据源切换必须发生在事务开启之前——事务一旦用 master 连接 begin，
 * 后续再切数据源对已开启的事务无效。事务 Advisor 走默认 {@link Ordered#LOWEST_PRECEDENCE}，
 * 本 Advisor 设为 {@code HIGHEST_PRECEDENCE + 100}，保证先切换、后开事务。
 *
 * <p>【与 @DS 注解共存】带 {@code @DS} 的方法其 Advisor 默认也是 LOWEST_PRECEDENCE，
 * 会晚于本 Advisor 执行；此时 {@code @DS} 显式指定的数据源会覆盖 scheduler，符合"显式优先"预期。
 * push/poll 为栈结构，嵌套顺序天然正确。
 */
@Slf4j
public class ScheduledDataSourceAdvisor extends AbstractPointcutAdvisor {

    /** 定时任务独立数据源名，与 application-{dev,prod}.yml 中的 key 一致 */
    public static final String SCHEDULER_DATASOURCE = "scheduler";

    private final Pointcut pointcut = new ScheduledDataSourcePointcut();

    private final Advice advice = (MethodInterceptor) invocation -> {
        DynamicDataSourceContextHolder.push(SCHEDULER_DATASOURCE);
        try {
            return invocation.proceed();
        } finally {
            DynamicDataSourceContextHolder.poll();
        }
    };

    public ScheduledDataSourceAdvisor() {
        setOrder(Ordered.HIGHEST_PRECEDENCE + 100);
    }

    @Override
    public Pointcut getPointcut() {
        return pointcut;
    }

    @Override
    public Advice getAdvice() {
        return advice;
    }
}
