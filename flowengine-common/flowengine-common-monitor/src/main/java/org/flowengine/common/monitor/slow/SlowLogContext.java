package org.flowengine.common.monitor.slow;

import org.flowengine.common.mybatis.slow.SqlTrace;
import org.slf4j.MDC;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;

/**
 * 请求级采集上下文（ThreadLocal）。
 *
 * <p>：由 MVC 拦截器在 preHandle 打开、afterCompletion 关闭；
 * MyBatis 拦截器每执行一条 SQL 就往里累计，请求结束时由本上下文回答三个问题：
 * 打了多少条 SQL、SQL 一共花了多久、最慢的那条是什么。
 *
 * <p><b>ThreadLocal 必须成对清理</b>：Tomcat 线程池复用线程，漏清理会把上一条请求的 SQL 轨迹
 * 串到下一条请求的记录里（数据污染且难以复现）。
 *
 * <p><b>20261219-chenweihua：跨线程归属</b>。上下文是 ThreadLocal，SQL 只要不在请求线程上执行
 * （MVC 的 Callable、{@code @Async}、自定义线程池），就拿不到 Holder：
 * {@code SlowSqlRecorderImpl} 会把它当成「无接口的独立慢 SQL」落库，低于阈值的直接消失。
 * 后果是请求记录显示「零 SQL 慢接口」、根因被判成「慢在业务计算」，结论是错的。
 * 因此新增 {@link #adopt(Holder)} 与 {@link #wrap} 两个跨线程入口，
 * 并在 {@code SlowRequestInterceptor} 里为 MVC Callable 自动注册归属拦截器。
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

    /**
     * 20261219-chenweihua：把指定 Holder 挂到当前线程（传 null 即等价于 {@link #close()}）。
     *
     * <p>用于把请求的采集上下文带到另一个线程，使那条线程上执行的 SQL 归属到本请求。
     * <b>调用方必须负责在任务结束时恢复/清理</b>，否则线程池复用会串台。
     */
    public static void adopt(Holder holder) {
        if (holder == null) {
            HOLDER.remove();
        } else {
            HOLDER.set(holder);
        }
    }

    /**
     * 20261219-chenweihua：包装一个任务，使其在别的线程执行时仍归属当前请求。
     *
     * <p>供 {@code @Async} / 自定义线程池在提交处显式使用：
     * {@code executor.submit(SlowLogContext.wrap(() -> ...))}。
     * 同时复制 MDC（traceId 等），让那条线程的日志也能按 traceId 串起来。
     * 任务结束后恢复该线程原有的上下文，不污染线程池。
     */
    public static Runnable wrap(Runnable task) {
        Holder captured = HOLDER.get();
        Map<String, String> mdc = MDC.getCopyOfContextMap();
        return () -> {
            Holder previous = HOLDER.get();
            Map<String, String> previousMdc = MDC.getCopyOfContextMap();
            adopt(captured);
            applyMdc(mdc);
            try {
                task.run();
            } finally {
                adopt(previous);
                applyMdc(previousMdc);
            }
        };
    }

    /** 20261219-chenweihua：{@link #wrap(Runnable)} 的 Callable 版本。 */
    public static <T> Callable<T> wrap(Callable<T> task) {
        Holder captured = HOLDER.get();
        Map<String, String> mdc = MDC.getCopyOfContextMap();
        return () -> {
            Holder previous = HOLDER.get();
            Map<String, String> previousMdc = MDC.getCopyOfContextMap();
            adopt(captured);
            applyMdc(mdc);
            try {
                return task.call();
            } finally {
                adopt(previous);
                applyMdc(previousMdc);
            }
        };
    }

    /** logback 的 MDC.setContextMap 不接受 null，这里统一兜底。 */
    private static void applyMdc(Map<String, String> mdc) {
        if (mdc == null || mdc.isEmpty()) {
            MDC.clear();
        } else {
            MDC.setContextMap(mdc);
        }
    }

    /** 请求内的 SQL 轨迹聚合 */
    public static final class Holder {

        /**
         * 兜底明细保留条数。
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

        /**
         * 由 MyBatis 拦截器逐条回调。
         *
         * <p>20261219-chenweihua：加 synchronized。跨线程归属后，同一个 Holder 可能被请求线程与
         * 异步线程先后写入，而 slowDetails / topSlow 是 ArrayList，并发写会丢数据甚至抛
         * ConcurrentModificationException。临界区只有几次比较与最多 3 个元素的插入，代价可忽略。
         */
        public synchronized void accept(SqlTrace trace, SlowLogProperties properties) {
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
         * <p>：请求内 SQL 再多也只占 3 个引用，内存开销可忽略；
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
            synchronized (this) {
                return sqlCount;
            }
        }

        public long sqlTotalMs() {
            synchronized (this) {
                return sqlTotalMs;
            }
        }

        public SqlTrace slowest() {
            synchronized (this) {
                return slowest;
            }
        }

        /** 明细按耗时倒序，前端/导出直接按顺序展示 */
        public synchronized List<SqlTrace> slowDetails() {
            List<SqlTrace> list = new ArrayList<>(slowDetails);
            list.sort(Comparator.comparingLong(SqlTrace::durationMs).reversed());
            return list;
        }

        /**
         * 兜底明细：请求内最慢的几条 SQL（不做阈值过滤）。
         *
         * <p>：只有当没有 SQL 超过阈值时才使用——用于回答
         * 「这个请求一条慢 SQL 都没有，那它到底打了哪些 SQL」。
         */
        public synchronized List<SqlTrace> topSlowTraces() {
            return List.copyOf(topSlow);
        }

        public synchronized SqlTrace slowestFailed() {
            return slowestFailed;
        }
    }
}
