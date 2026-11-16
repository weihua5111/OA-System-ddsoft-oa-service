package org.flowengine.common.monitor.slow;

import org.flowengine.common.mybatis.slow.SqlTrace;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * 请求级采集上下文（ThreadLocal）。
 *
 * <p>20261117-chenweihua：由 MVC 拦截器在 preHandle 打开、afterCompletion 关闭；
 * MyBatis 拦截器每执行一条 SQL 就往里累计，请求结束时由本上下文回答三个问题：
 * 打了多少条 SQL、SQL 一共花了多久、最慢的那条是什么。
 *
 * <p><b>ThreadLocal 必须成对清理</b>：Tomcat 线程池复用线程，漏清理会把上一条请求的 SQL 轨迹
 * 串到下一条请求的记录里（数据污染且难以复现）。
 */
public final class SlowLogContext {

    private static final ThreadLocal<Holder> HOLDER = new ThreadLocal<>();

    private SlowLogContext() {
    }

    public static void open(String uri, String httpMethod, String clientIp, String traceId,
                            Long userId, String username, long startNanos) {
        Holder holder = new Holder();
        holder.uri = uri;
        holder.httpMethod = httpMethod;
        holder.clientIp = clientIp;
        holder.traceId = traceId;
        holder.userId = userId;
        holder.username = username;
        holder.startNanos = startNanos;
        HOLDER.set(holder);
    }

    public static Holder peek() {
        return HOLDER.get();
    }

    public static void close() {
        HOLDER.remove();
    }

    /** 请求内的 SQL 轨迹聚合 */
    public static final class Holder {

        private String uri;
        private String httpMethod;
        private String clientIp;
        private String traceId;
        private Long userId;
        private String username;
        private long startNanos;

        private int sqlCount;
        private long sqlTotalMs;
        private SqlTrace slowest;
        private long slowestMs = -1L;
        private SqlTrace slowestFailed;
        private long slowestFailedMs = -1L;
        private final List<SqlTrace> slowDetails = new ArrayList<>();

        /** 由 MyBatis 拦截器逐条回调 */
        public void accept(SqlTrace trace, SlowLogProperties properties) {
            if (trace == null) {
                return;
            }
            sqlCount++;
            sqlTotalMs += trace.durationMs();
            if (trace.durationMs() > slowestMs) {
                slowestMs = trace.durationMs();
                slowest = trace;
            }
            if (trace.error() != null && trace.durationMs() > slowestFailedMs) {
                slowestFailedMs = trace.durationMs();
                slowestFailed = trace;
            }
            if (trace.durationMs() >= properties.getSqlThresholdMs()
                    && slowDetails.size() < properties.getMaxSqlDetailPerRequest()) {
                slowDetails.add(trace);
            }
        }

        public long totalMs() {
            return (System.nanoTime() - startNanos) / 1_000_000L;
        }

        public String uri() {
            return uri;
        }

        public String httpMethod() {
            return httpMethod;
        }

        public String clientIp() {
            return clientIp;
        }

        public String traceId() {
            return traceId;
        }

        public Long userId() {
            return userId;
        }

        public String username() {
            return username;
        }

        public int sqlCount() {
            return sqlCount;
        }

        public long sqlTotalMs() {
            return sqlTotalMs;
        }

        public SqlTrace slowest() {
            return slowest;
        }

        /** 明细按耗时倒序，前端/导出直接按顺序展示 */
        public List<SqlTrace> slowDetails() {
            List<SqlTrace> list = new ArrayList<>(slowDetails);
            list.sort(Comparator.comparingLong(SqlTrace::durationMs).reversed());
            return list;
        }

        public SqlTrace slowestFailed() {
            return slowestFailed;
        }
    }
}
