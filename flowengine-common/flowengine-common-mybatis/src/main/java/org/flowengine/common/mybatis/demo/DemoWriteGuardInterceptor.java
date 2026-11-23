package org.flowengine.common.mybatis.demo;

import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.flowengine.common.core.demo.DemoModeGuard;

import java.util.Properties;

/**
 * 演示模式下的 MyBatis 写拦截：挂在 {@link Executor#update} 上。
 *
 * <p>20261123-chenweihua：为什么挂在 Executor 而不是 MyBatis-Plus 的 InnerInterceptor。
 * MP 的插件链只处理 MP 自己生成的语句，各域 Mapper 里用 {@code @Insert}/{@code @Update}
 * 注解与 XML 写的自定义 SQL 走不到；Executor 位于所有 Mapper 之下，一条写语句都不会漏，
 * 异步线程与定时任务也同样经过这里（这正是不在 HTTP 层判定的第二个原因）。
 *
 * <p>只对 INSERT/UPDATE/DELETE 取最终 SQL，读语句连 {@code getBoundSql} 都不调用。
 */
@Slf4j
@Intercepts(@Signature(type = Executor.class, method = "update",
        args = {MappedStatement.class, Object.class}))
public class DemoWriteGuardInterceptor implements Interceptor {

    private final DemoModeGuard demoModeGuard;

    public DemoWriteGuardInterceptor(DemoModeGuard demoModeGuard) {
        this.demoModeGuard = demoModeGuard;
    }

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        Object[] args = invocation.getArgs();
        if (demoModeGuard != null && args.length >= 2 && args[0] instanceof MappedStatement statement) {
            SqlCommandType commandType = statement.getSqlCommandType();
            if (commandType == SqlCommandType.INSERT || commandType == SqlCommandType.UPDATE
                    || commandType == SqlCommandType.DELETE) {
                // 这里的 getBoundSql 是框架本就要执行的一次求值，不额外增加动态 SQL 的解析次数
                demoModeGuard.checkWrite(statement.getBoundSql(args[1]).getSql(), statement.getId());
            }
        }
        return invocation.proceed();
    }

    @Override
    public Object plugin(Object target) {
        return target instanceof Executor ? Plugin.wrap(target, this) : target;
    }

    @Override
    public void setProperties(Properties properties) {
        // 无外部属性：判定规则与白名单统一由 DemoModeGuard 承载
    }
}
