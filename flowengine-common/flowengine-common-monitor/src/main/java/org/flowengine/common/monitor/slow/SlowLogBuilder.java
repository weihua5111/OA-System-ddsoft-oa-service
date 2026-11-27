package org.flowengine.common.monitor.slow;

import org.flowengine.common.mybatis.slow.SqlTrace;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 慢日志记录装配 + 根因判定。
 *
 * <p>20261117-chenweihua：<b>根因不靠人肉看数字</b>——把"时间到底花在哪"直接用一句话写进记录，
 * 前端与导出都展示这句话，排查从"翻日志猜"变成"读一行结论"。
 *
 * <p>判定顺序（先具体后笼统）：
 * <ol>
 *   <li>有异常 → 接口异常优先（5xx 往往伴随长事务/重试）；</li>
 *   <li>SQL 占比 ≥ 60% 且存在超阈值 SQL → 指向具体 mapper；</li>
 *   <li>SQL 占比 ≥ 60% 但单条都不慢 → 累计型慢（N+1 / 循环查询）；</li>
 *   <li>SQL 条数多 → N+1 嫌疑；</li>
 *   <li>一条 SQL 都没打 → 耗时在业务计算、远程调用、锁等待或序列化；</li>
 *   <li>其余 → 混合型，建议线程栈采样。</li>
 * </ol>
 */
public final class SlowLogBuilder {

    /** SQL 占比达到该比例即认定"慢在数据库" */
    private static final double SQL_DOMINANT_RATIO = 0.6;

    /** 单请求 SQL 条数达到该值即提示 N+1 嫌疑 */
    private static final int N_PLUS_ONE_THRESHOLD = 20;

    private SlowLogBuilder() {
    }

    /** 由请求上下文装配一条接口慢记录 */
    public static SlowLogRecord fromRequest(SlowLogContext.Holder holder, String handler, int statusCode,
                                            SlowLogProperties properties) {
        long totalMs = holder.totalMs();
        long sqlMs = holder.sqlTotalMs();
        long otherMs = Math.max(0, totalMs - sqlMs);
        SqlTrace slowest = holder.slowest();
        List<SqlTrace> details = holder.slowDetails();
        if (details.isEmpty()) {
            // 20261128-chenweihua：单条 SQL 都没到阈值时用请求内最慢的几条兜底。
            // 否则「SQL 单条都不慢、总耗时却很高」的记录明细为空，页面只能提示
            // 「慢在业务计算」，排查时看不到任何语句，等于没有线索。
            details = holder.topSlowTraces();
        }
        SqlTrace failed = holder.slowestFailed();

        long slowestMs = slowest == null ? 0 : slowest.durationMs();
        String slowestMapper = slowest == null ? null : slowest.mapperId();
        String slowestSql = slowest == null ? null : slowest.resolveSql();

        SlowLogRecord record = new SlowLogRecord()
                .setLogType(SlowLogRecord.TYPE_REQUEST)
                .setTraceId(holder.traceId())
                .setUri(holder.uri())
                .setHttpMethod(holder.httpMethod())
                .setStatusCode(statusCode)
                .setUserId(holder.userId())
                .setUsername(holder.username())
                .setClientIp(holder.clientIp())
                .setHandler(handler)
                .setTotalMs(totalMs)
                .setSqlMs(sqlMs)
                .setOtherMs(otherMs)
                .setSqlCount(holder.sqlCount())
                .setSlowestSqlMs(slowestMs)
                .setSlowestMapper(truncate(slowestMapper, 300))
                .setSlowestSql(truncate(slowestSql, 4000))
                .setSqlDetail(buildDetailText(details))
                .setCreateTime(LocalDateTime.now());
        record.setRootCause(judge(totalMs, sqlMs, holder.sqlCount(), slowestMs, slowestMapper,
                statusCode, failed != null ? failed.error() : null, properties.getSqlThresholdMs()));
        record.setDetails(toDetailList(details));
        return record;
    }

    /** 由浏览器超时上报装配记录：耗时口径是前端实测等待，不是服务端处理时长 */
    public static SlowLogRecord fromClientTimeout(ClientTimeoutReport body, Long userId, String username,
                                                  String clientIp) {
        long timeoutMs = body.getTimeoutMs() == null ? 0 : body.getTimeoutMs();
        long elapsedMs = body.getElapsedMs() == null ? 0 : body.getElapsedMs();
        long totalMs = Math.max(elapsedMs, timeoutMs);

        String pagePath = clean(body.getPagePath(), 300);
        String pageTitle = clean(body.getPageTitle(), 120);
        String breakdown = clean(body.getBreakdown(), 300);
        String errorCode = clean(body.getErrorCode(), 60);
        String message = clean(body.getMessage(), 200);
        String clientTime = clean(body.getReportedAt() != null ? body.getReportedAt() : body.getClientTime(), 60);
        String device = clean(body.getDevice(), 40);
        String viewport = clean(body.getViewport(), 40);
        String uri = clean(body.getUri(), 500);
        String httpMethod = clean(body.getHttpMethod(), 16);
        String eventType = clean(body.getEventType(), 40);
        String detail = clean(body.getDetail(), 300);
        long waitedMs = body.getWaitedMs() == null ? 0 : body.getWaitedMs();

        // 事件名进根因首句和 handler：管控台按 traceId/关键字查时，能一眼区分
        // 「浏览器超时」和「后台未响应/等待重启」，不再把两类提示混成一类。
        String eventLabel = "浏览器请求超时";
        if ("BACKEND_DOWN".equals(eventType)) {
            eventLabel = "后台服务未响应，等待启动/重启";
        } else if ("BACKEND_RECOVERED".equals(eventType)) {
            eventLabel = "后台服务已恢复";
        } else if ("BACKEND_STILL_DOWN".equals(eventType)) {
            eventLabel = "后台等待超时仍未就绪";
        }

        StringBuilder cause = new StringBuilder();
        cause.append(eventLabel).append("；");
        cause.append("触发请求 ").append(httpMethod == null ? "GET" : httpMethod).append(" ")
                .append(uri == null ? "-" : uri).append("；");
        cause.append("浏览器等待 ").append(timeoutMs > 0 ? timeoutMs + "ms" : "响应")
                .append(" 未收到响应（实测 ").append(elapsedMs).append("ms）");
        if (waitedMs > 0) {
            cause.append("；事件等待 ").append(waitedMs).append("ms");
        }
        if (pagePath != null) {
            cause.append("；页面 ").append(pagePath);
        }
        if (breakdown != null) {
            cause.append("；").append(breakdown);
        }
        if (errorCode != null) {
            cause.append("；错误码 ").append(errorCode);
        }
        if (message != null) {
            cause.append("；").append(message);
        }
        if (detail != null) {
            cause.append("；").append(detail);
        }
        if (clientTime != null) {
            cause.append("；客户端时间 ").append(clientTime);
        }

        StringBuilder detailText = new StringBuilder();
        appendLine(detailText, "事件", eventLabel + (eventType == null ? "" : " (" + eventType + ")"));
        appendLine(detailText, "等待/探活", waitedMs > 0 ? waitedMs + "ms" : null);
        appendLine(detailText, "探活结论", detail);
        appendLine(detailText, "发生时刻", clientTime);
        appendLine(detailText, "页面", pagePath == null ? null : pagePath + (pageTitle == null ? "" : " " + pageTitle));
        appendLine(detailText, "设备", device == null && viewport == null ? null : device + " " + viewport);
        appendLine(detailText, "错误", errorCode == null && message == null ? null : errorCode + " " + message);
        appendLine(detailText, "分段", breakdown);

        return new SlowLogRecord()
                .setLogType(SlowLogRecord.TYPE_CLIENT_TIMEOUT)
                .setTraceId(clean(body.getTraceId(), 64))
                .setUri(uri)
                .setHttpMethod(httpMethod)
                // 408 只是记录语义：浏览器没有拿到任何响应，不能写成 200
                .setStatusCode(408)
                .setUserId(userId)
                .setUsername(username)
                .setClientIp(clientIp)
                .setHandler(SlowLogRecord.TYPE_CLIENT_TIMEOUT + ":" + (eventType == null ? "TIMEOUT" : eventType))
                .setTotalMs(totalMs)
                .setSqlMs(0)
                .setOtherMs(totalMs)
                .setSqlCount(0)
                .setSlowestSqlMs(0)
                .setSlowestMapper(pagePath)
                .setSlowestSql(breakdown)
                .setRootCause(truncate(cause.toString(), 1000))
                .setSqlDetail(detailText.toString())
                .setCreateTime(java.time.LocalDateTime.now());
    }

    /** 无 HTTP 上下文（定时任务 / 异步线程）的单条慢 SQL */
    public static SlowLogRecord fromSql(SqlTrace trace, SlowLogProperties properties) {
        long durationMs = trace.durationMs();
        String mapper = trace.mapperId();
        String sql = trace.resolveSql();
        SlowLogRecord record = new SlowLogRecord()
                .setLogType(SlowLogRecord.TYPE_SQL)
                .setTotalMs(durationMs)
                .setSqlMs(durationMs)
                .setOtherMs(0)
                .setSqlCount(1)
                .setSlowestSqlMs(durationMs)
                .setSlowestMapper(truncate(mapper, 300))
                .setSlowestSql(truncate(sql, 4000))
                .setSqlDetail(buildDetailText(List.of(trace)))
                .setCreateTime(LocalDateTime.now());
        record.setRootCause(trace.error() == null
                ? "非 HTTP 请求触发的慢 SQL（定时任务/异步线程），语句：" + mapper
                : "非 HTTP 请求触发的慢 SQL 且执行失败：" + trace.error().getMessage());
        record.setDetails(toDetailList(List.of(trace)));
        return record;
    }

    /** 一句话根因（阈值由配置传入，避免"配置改了但结论还按 500ms 判"的不一致） */
    public static String judge(long totalMs, long sqlMs, int sqlCount, long slowestMs,
                               String slowestMapper, int statusCode, Throwable error, long sqlThresholdMs) {
        StringBuilder sb = new StringBuilder();
        if (error != null) {
            sb.append("接口执行异常（").append(shortMessage(error)).append("）；");
        }
        if (statusCode >= 500) {
            sb.append("返回 5xx；");
        }
        String timeDesc = "总耗时 " + totalMs + "ms，SQL " + sqlMs + "ms，其他 " + Math.max(0, totalMs - sqlMs) + "ms";
        if (totalMs <= 0) {
            return sb.append("耗时为 0，未采集到有效采样").toString();
        }
        double ratio = (double) sqlMs / totalMs;
        if (sqlCount > 0 && ratio >= SQL_DOMINANT_RATIO) {
            if (slowestMs >= sqlThresholdMs && slowestMapper != null) {
                sb.append(timeDesc).append("：主要慢在 SQL —— 最慢语句 ")
                        .append(slowestMapper).append(" 耗时 ").append(slowestMs).append("ms");
            } else {
                sb.append(timeDesc).append("：SQL 累计占 ").append(percent(ratio))
                        .append("，单条均不慢，疑似循环查询/N+1");
            }
        } else if (sqlCount >= N_PLUS_ONE_THRESHOLD) {
            sb.append(timeDesc).append("：单请求执行 ").append(sqlCount)
                    .append(" 条 SQL，疑似 N+1 查询（含在循环里查库）");
        } else if (sqlCount == 0) {
            sb.append(timeDesc).append("：请求内没有任何 SQL，慢在业务计算、远程调用、锁等待或序列化");
        } else {
            sb.append(timeDesc).append("：SQL 占比 ").append(percent(ratio))
                    .append("，其余耗时在业务/框架层，建议对该接口做线程栈采样");
        }
        return sb.toString();
    }

    /** 明细文本：每行 "耗时ms\t行数\tmapper\tSQL" */
    public static String buildDetailText(List<SqlTrace> traces) {
        if (traces == null || traces.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (SqlTrace trace : traces) {
            if (trace == null) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append('\n');
            }
            sb.append(trace.durationMs()).append('\t')
                    .append(trace.rows()).append('\t')
                    .append(trace.error() != null ? "[ERROR]" : "")
                    .append(trace.mapperId()).append('\t')
                    .append(truncate(trace.resolveSql(), 4000));
        }
        return sb.toString();
    }

    private static List<SlowLogRecord.SlowSqlDetail> toDetailList(List<SqlTrace> traces) {
        java.util.ArrayList<SlowLogRecord.SlowSqlDetail> list = new java.util.ArrayList<>();
        if (traces == null) {
            return list;
        }
        for (SqlTrace trace : traces) {
            if (trace == null) {
                continue;
            }
            list.add(new SlowLogRecord.SlowSqlDetail()
                    .setDurationMs(trace.durationMs())
                    .setRows(trace.rows())
                    .setMapper(trace.mapperId())
                    .setSql(truncate(trace.resolveSql(), 4000))
                    .setFailed(trace.error() != null));
        }
        return list;
    }

    private static String percent(double ratio) {
        return Math.round(ratio * 100) + "%";
    }

    private static String shortMessage(Throwable error) {
        String message = error.getMessage();
        if (message == null) {
            return error.getClass().getSimpleName();
        }
        return truncate(message, 200);
    }

    private static void appendLine(StringBuilder sb, String label, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        if (sb.length() > 0) {
            sb.append('\n');
        }
        sb.append(label).append('\t').append(clean(value, 400));
    }

    /** 上报字段全部来自浏览器，进库前统一压平换行，避免污染 CSV 与日志 */
    private static String clean(String value, int max) {
        if (value == null) {
            return null;
        }
        String oneLine = value.replaceAll("\\s+", " ").trim();
        if (oneLine.isEmpty()) {
            return null;
        }
        return truncate(oneLine, max);
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() > max ? value.substring(0, max) : value;
    }
}
