package org.flowengine.system.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;
import org.flowengine.common.core.utils.SpringUtils;
import org.flowengine.system.service.impl.FaultInjectionService;
import org.springframework.stereotype.Component;

/**
 * GS-02 WP-6 DB 故障注入拦截器：仅拦截写操作（Executor.update：insert/update/delete），
 * 不拦截任何查询，避免影响正常读链路。
 *
 * <p>仅在 {@code flowengine.fault-injection.enabled=true} 且 {@code db} 注入处于激活状态时生效：</p>
 * <ul>
 *   <li>{@code delayMs}：写操作前延迟（上限 10s，防误配拖死线程）；</li>
 *   <li>{@code failClosed=true}：写操作直接抛异常；</li>
 *   <li>{@code sys_ops_action_event} 的写入（故障注入审计自身）始终跳过，保证激活/恢复事件可审计、可恢复。</li>
 * </ul>
 * 未开启注入时每笔写仅多做一次内存状态判断，行为与改动前完全一致。
 *
 * <p>注册方式：{@code MybatisPlusConfig.sqlSessionFactory} 按 bean 名 {@code faultDbInterceptor} 懒查后
 * 追加到插件链；此处不构造期依赖 Mapper，避免与 SqlSessionFactory 创建形成循环依赖。</p>
 */
@Slf4j
@Component("faultDbInterceptor")
@Intercepts({
    @Signature(type = Executor.class, method = "update", args = {MappedStatement.class, Object.class})
})
public class FaultDbInterceptor implements Interceptor {

    private static final String AUDIT_STATEMENT_SUFFIX = "SysOpsActionEventMapper.insert";
    private static final long MAX_INJECTED_DELAY_MS = 10_000L;

    private volatile FaultInjectionService faultInjection;

    public FaultDbInterceptor() {
    }

    public FaultDbInterceptor(FaultInjectionService faultInjection) {
        this.faultInjection = faultInjection;
    }

    private FaultInjectionService service() {
        FaultInjectionService f = faultInjection;
        if (f != null) {
            return f;
        }
        try {
            f = SpringUtils.getBean(FaultInjectionService.class);
            if (f != null) {
                faultInjection = f;
            }
            return f;
        } catch (Throwable ignored) {
            // 容器未就绪或无该 Bean（单测/窄上下文）：视为未开启注入
            return null;
        }
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        FaultInjectionService svc = service();
        FaultInjectionService.ActiveFault fault = svc == null ? null : svc.active(FaultInjectionService.TYPE_DB);
        if (fault == null) {
            return invocation.proceed();
        }
        Object[] args = invocation.getArgs();
        MappedStatement ms = args != null && args.length > 0 && args[0] instanceof MappedStatement m ? m : null;
        String msId = ms == null ? "" : ms.getId();
        if (msId != null && msId.endsWith(AUDIT_STATEMENT_SUFFIX)) {
            return invocation.proceed();
        }
        long delayMs = fault.longParam("delayMs", 0L);
        boolean failClosed = fault.booleanParam("failClosed", false);
        // 20261227-chenweihua：真实拦截到写操作即上报观测（实际降级路径），未激活时不会走到这里
        svc.recordObservation(FaultInjectionService.TYPE_DB, "degradeActivated", true);
        svc.recordObservation(FaultInjectionService.TYPE_DB, "degradePath",
            failClosed ? "db-write-fail-closed" : (delayMs > 0 ? "db-write-delayed" : "db-write-observed"));
        if (delayMs > 0) {
            try {
                Thread.sleep(Math.min(delayMs, MAX_INJECTED_DELAY_MS));
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw new RuntimeException("[FAULT_INJECTED_DB_INTERRUPTED] db fault injection sleep interrupted", ie);
            }
        }
        if (failClosed) {
            throw new RuntimeException("[FAULT_INJECTED_DB_FAIL_CLOSED] db fault injection fail-closed on write: " + msId);
        }
        return invocation.proceed();
    }

    /** 仅供单测直接注入/清除，Spring 不会调用。 */
    public void setFaultInjection(FaultInjectionService faultInjection) {
        this.faultInjection = faultInjection;
    }

    @Override
    public Object plugin(Object target) {
        return Interceptor.super.plugin(target);
    }

    @Override
    public void setProperties(java.util.Properties properties) {
        Interceptor.super.setProperties(properties);
    }
}
