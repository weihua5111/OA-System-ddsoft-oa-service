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

        /**
         * 20261128-chenweihua：兜底明细保留条数。
         *
         * <p>原实现只收集「单条 ≥ sql-threshold」的 SQL，实测 288 条慢请求里有 204 条
         * （70%）other_ms ≥ 1000ms，但 sql_detail 全空——因为它们的 SQL 单条都不慢，
         * 排查时打开详情什么也看不到。这里始终额外保留最慢的 3 条，供明细兜底使用。
         */
        private static final int TOP_SLOW_KEEP = 3;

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
        /** 无论是否达到阈值都保留的最慢若干条轨迹（按耗时倒序），用于明细兜底 */
        private final List<SqlTrace> topSlow = new ArrayList<>(TOP_SLOW_KEEP);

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
            keepTopSlow(trace);
        }

        /**
         * 维护「最慢三条」：条数已达上限时，只有比末位更慢才替换。
         *
         * <p>20261128-chenweihua：请求内 SQL 再多也只占 3 个引用，内存开销可忽略；
         * 排序在 3 个元素上做插入，代价恒定。
         */
        private void keepTopSlow(SqlTrace trace) {
            if (topSlow.size() >= TOP_SLOW_KEEP && trace.durationMs() <= topSlow.get(topSlow.size() - 1).durationMs()) {
                return;
            }
            int index = 0;
            while (index < topSlow.size() && topSlow.get(index).durationMs() >= trace.durationMs()) {
                index++;
            }
            topSlow.add(index, trace);
            if (topSlow.size() > TOP_SLOW_KEEP) {
                topSlow.remove(topSlow.size() - 1);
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

        /**
         * 兜底明细：请求内最慢的几条 SQL（不做阈值过滤）。
         *
         * <p>20261128-chenweihua：只有当没有 SQL 超过阈值时才使用——用于回答
         * 「这个请求一条慢 SQL 都没有，那它到底打了哪些 SQL」。
         */
        public List<SqlTrace> topSlowTraces() {
            return List.copyOf(topSlow);
        }

        public SqlTrace slowestFailed() {
            return slowestFailed;
        }
    }
}
