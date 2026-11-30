package org.flowengine.common.mybatis.aspect;

import org.springframework.aop.support.StaticMethodMatcherPointcut;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;

/**
 * 定时任务数据源切点：匹配所有带 {@link Scheduled} 注解的方法。
 *
 * <p>20261130-chenweihua：Web 请求与定时任务共用 master 连接池时，
 * 一旦 Web 请求把池占满（长事务 / 慢查询 / 连接泄漏），定时任务会排队直到
 * connectionTimeout 超时。这里把定时任务整体切到独立的 scheduler 数据源，
 * 让它拥有自己的连接池，不再受 Web 流量挤占。
 *
 * <p>用 AnnotatedElementUtils 而不是 method.isAnnotationPresent，是为了覆盖
 * 注解被元注解包装 / CGLIB 代理方法的情况。
 */
public class ScheduledDataSourcePointcut extends StaticMethodMatcherPointcut {

    @Override
    public boolean matches(Method method, Class<?> targetClass) {
        return AnnotatedElementUtils.hasAnnotation(method, Scheduled.class);
    }
}
