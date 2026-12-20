package org.flowengine.common.mybatis.slow;

import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Plugin;
import org.apache.ibatis.plugin.Signature;
import org.apache.ibatis.session.ResultHandler;
import org.apache.ibatis.session.RowBounds;

import java.util.Collection;
import java.util.Properties;

/**
 * 慢 SQL 采集拦截器（MyBatis Executor 层）。
 *
 * <p>：挂在 Executor 而不是 StatementHandler，
 * 是为了拿到 <b>mapper 语句 id</b>（namespace.method）和<b>最终结果行数</b>——
 * 只记 SQL 文本的话，排查时无法回答"是哪个 Mapper 方法慢"。
 *
 * <p>拦截 query/update 两个签名：query 不含 6 参重载（其内部会回调 4 参版本，重复计时会翻倍）。
 *
 * <p>采集实现由 {@link SlowSqlRecorderHolder} 注入；未注册时零成本短路。
 */
@Intercepts({
        @Signature(type = Executor.class, method = "query",
                args = {MappedStatement.class, Object.class, RowBounds.class, ResultHandler.class}),
        @Signature(type = Executor.class, method = "update",
                args = {MappedStatement.class, Object.class})
})
public class SlowSqlInterceptor implements Interceptor {

    @Override
    public Object intercept(Invocation invocation) throws Throwable {
        SlowSqlRecorder recorder = SlowSqlRecorderHolder.get();
        if (recorder == null || !recorder.enabled()) {
            return invocation.proceed();
        }
        long startNanos = System.nanoTime();
        // 清掉同线程上一轮残留：StatementHandler 会写入本次真正的执行耗时
        SlowSqlExecTimer.clear();
        Throwable error = null;
        Object result = null;
        // 20261219-chenweihua：打点，供 JDBC 代理识别「这条 SQL 已由 MyBatis 链采集」，
        // 避免开启裸 JDBC 采集后同一条 SQL 被上报两次。
        MyBatisExecutionMarker.enter();
        try {
            result = invocation.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            MyBatisExecutionMarker.exit();
            Object[] args = invocation.getArgs();
            if (args != null && args.length >= 2 && args[0] instanceof MappedStatement statement) {
                long executorMs = (System.nanoTime() - startNanos) / 1_000_000L;
                // 优先使用 StatementHandler 的纯执行耗时；取不到才回退到 Executor 总耗时
                long execMs = SlowSqlExecTimer.take();
                long durationMs = execMs >= 0 ? execMs : executorMs;
                long rows = -1L;
                if (error == null && result != null) {
                    if (result instanceof Collection<?> collection) {
                        rows = collection.size();
                    } else if (result instanceof Number number) {
                        rows = number.longValue();
                    }
                }
                recorder.record(new SqlTrace(statement, args[1], durationMs, rows, error));
            }
        }
    }

    @Override
    public Object plugin(Object target) {
        return target instanceof Executor ? Plugin.wrap(target, this) : target;
    }

    @Override
    public void setProperties(Properties properties) {
        // 无外部属性：阈值统一由上层 flowengine.slow-log 配置控制
    }
}
