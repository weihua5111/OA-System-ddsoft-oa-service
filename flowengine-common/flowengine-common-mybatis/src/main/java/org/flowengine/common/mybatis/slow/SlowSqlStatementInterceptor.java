package org.flowengine.common.mybatis.slow;

import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;

import java.sql.Statement;
import java.util.Properties;

/**
 * JDBC 语句执行计时（MyBatis StatementHandler 层）。
 *
 * <p>20261118-chenweihua：与 {@link SlowSqlInterceptor} 配合使用。
 * Executor 层包裹的 {@code invocation.proceed()} 包含连接获取、MyBatis 上下文准备等
 * 与 SQL 本身无关的耗时；这里只测 {@code StatementHandler.query/update}，
 * 即真正驱动 JDBC 执行（含结果集映射）的那一段。
 *
 * <p>只记时、不改写、不吞异常；未注册慢日志实现时同样零额外开销。
 */
@Intercepts({
        @Signature(type = StatementHandler.class, method = "query",
                args = {Statement.class, ResultHandler.class}),
        @Signature(type = StatementHandler.class, method = "update",
                args = {Statement.class})
})
public class SlowSqlStatementInterceptor implements Interceptor {

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        long startNanos = System.nanoTime();
        try {
            return invocation.proceed();
        } finally {
            SlowSqlExecTimer.record((System.nanoTime() - startNanos) / 1_000_000L);
        }
    }

    @Override
    public Object plugin(Object target) {
        return target instanceof StatementHandler ? Plugin.wrap(target, this) : target;
    }

    @Override
    public void setProperties(Properties properties) {
        // 无外部属性
    }
}
