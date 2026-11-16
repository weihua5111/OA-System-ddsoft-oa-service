package org.flowengine.common.monitor.slow;

import org.flowengine.common.mybatis.slow.SlowSqlRecorder;
import org.flowengine.common.mybatis.slow.SlowSqlRecorderHolder;
import org.flowengine.common.mybatis.slow.SqlTrace;
import lombok.extern.slf4j.Slf4j;

/**
 * 慢 SQL 采集实现（由 monitor 模块注册给 MyBatis 拦截器）。
 *
 * <p>20261117-chenweihua：两条出路——
 * <ul>
 *   <li><b>处于 HTTP 请求内</b>：只往 {@link SlowLogContext} 累计，不落库。
 *       落不落库由请求结束时统一判定（否则一次请求 50 条 SQL 会写 50 行，把表刷成流水账）；</li>
 *   <li><b>不在请求内</b>（定时任务、异步线程、MQ 消费）：超过阈值就地落一条 SQL 记录，
 *       这类慢查询没有接口可归因，但同样会把库拖死，必须留下证据。</li>
 * </ul>
 */
@Slf4j
public class SlowSqlRecorderImpl implements SlowSqlRecorder {
    private final SlowLogProperties properties;
    private final SlowLogWriter writer;

    public SlowSqlRecorderImpl(SlowLogProperties properties, SlowLogWriter writer) {
        this.properties = properties;
        this.writer = writer;
    }

    /** 由容器在启动时调用：把实现挂到 MyBatis 拦截器的静态注册点 */
    public void register() {
        if (properties.isEnabled()) {
            SlowSqlRecorderHolder.register(this);
            log.info("[慢日志] SQL 采集实现已注册（sql-threshold={}ms），注册点={}",
                    properties.getSqlThresholdMs(), SlowSqlRecorderHolder.get() != null);
        }
    }

    /** 容器关闭时摘除，避免热部署/重启后旧实现残留 */
    public void unregister() {
        SlowSqlRecorderHolder.unregister();
    }

    @Override
    public boolean enabled() {
        return properties.isEnabled();
    }

    @Override
    public void record(SqlTrace trace) {
        if (trace == null) {
            return;
        }
        SlowLogContext.Holder holder = SlowLogContext.peek();
        if (holder != null) {
            holder.accept(trace, properties);
            return;
        }
        if (trace.durationMs() >= properties.getSqlThresholdMs()) {
            writer.enqueue(SlowLogBuilder.fromSql(trace, properties));
        }
    }
}
