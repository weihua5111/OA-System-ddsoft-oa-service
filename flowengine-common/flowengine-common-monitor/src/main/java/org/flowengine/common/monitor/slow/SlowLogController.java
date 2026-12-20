package org.flowengine.common.monitor.slow;

import cn.dev33.satoken.annotation.SaCheckLogin;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * 慢接口监控接口（/monitor/slow）。
 *
 * <p>：只读管控台。三类能力：
 * <ul>
 *   <li>{@code GET /list}：分页，服务端固定按耗时倒序；</li>
 *   <li>{@code GET /detail/{id}}：单条详情，含逐条 SQL 明细与根因；</li>
 *   <li>{@code POST /export}：CSV 导出（Excel 可直接打开，带 UTF-8 BOM 不乱码）。</li>
 * </ul>
 *
 * <p>写入侧另有 {@code POST /timeout/report}：浏览器 10s 超时提示逐条上报，
 * 与服务端慢请求共用一张表和 traceId，见该接口注释。
 *
 * <p>只用 {@code @SaCheckLogin} 显式声明登录要求，不加 {@code @SaCheckPermission}：
 * 监控面是运维视角的旁路数据，加权限码会让"没有权限种子"的环境直接 403；
 * 数据本身不含业务敏感字段。
 */
@Slf4j
@SaCheckLogin
@RestController
@RequiredArgsConstructor
@RequestMapping("/monitor/slow")
public class SlowLogController {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** 客户端超时上报去重窗口：同用户 + 同接口 + 同事件，窗口内只落一条 */
    private static final long TIMEOUT_DEDUP_WINDOW_MS = 60_000L;

    /** 去重表条目上限：超过后先清过期项，避免故障期无限增长 */
    private static final int TIMEOUT_DEDUP_MAX_ENTRIES = 5000;

    /** key = 用户|接口|事件，value = 上次落库时间戳（毫秒） */
    private final java.util.concurrent.ConcurrentHashMap<String, Long> timeoutReportSeen =
            new java.util.concurrent.ConcurrentHashMap<>();

    private final SlowLogQueryService queryService;
    private final SlowLogWriter slowLogWriter;
    private final SlowLogProperties properties;
    private final PageMetricWriter pageMetricWriter;
    private final PageMetricQueryService pageMetricQueryService;

    /**
     * 采集自检：一眼看清"开关、阈值、MyBatis 注册点、插件链是否挂上"。
     * 排查"有列表没 SQL 明细"时先看这里：{@code sqlRecorderRegistered=false} 就是插件链没接上。
     */
    @GetMapping("/self-check")
    public R<Map<String, Object>> selfCheck() {
        // Map.of 最多 10 对，这里已经 11 项；ofEntries 避免以后再加开关时编译不过
        return R.ok(Map.<String, Object>ofEntries(
                Map.entry("enabled", properties.isEnabled()),
                Map.entry("requestThresholdMs", properties.getRequestThresholdMs()),
                Map.entry("sqlThresholdMs", properties.getSqlThresholdMs()),
                Map.entry("queueCapacity", properties.getQueueCapacity()),
                Map.entry("maxSqlDetailPerRequest", properties.getMaxSqlDetailPerRequest()),
                Map.entry("retentionDays", properties.getRetentionDays()),
                Map.entry("excludePaths", properties.getExcludePaths()),
                Map.entry("pageEnabled", properties.isPageEnabled()),
                Map.entry("pageThresholdMs", properties.getPageThresholdMs()),
                Map.entry("clientTimeoutEnabled", properties.isClientTimeoutEnabled()),
                Map.entry("sqlRecorderRegistered",
                        org.flowengine.common.mybatis.slow.SlowSqlRecorderHolder.get() != null),
                // 20261219-chenweihua：补告警接通与丢弃计数可观测
                Map.entry("droppedCount", slowLogWriter.getDroppedCount()),
                Map.entry("alertEnabled", properties.isAlertEnabled()),
                Map.entry("alertThresholdMs", properties.getAlertThresholdMs())
        ));
    }

    /** 分页列表（默认 total_ms 倒序） */
    @GetMapping("/list")
    public R<SlowLogQuery.Page> list(SlowLogQuery query) {
        return R.ok(queryService.page(query));
    }

    /**
     * 汇总卡片。
     *
     * <p>20261219-chenweihua：接收与 /list 同名的查询参数（含 beginTime/endTime 时间窗）；
     * 不传参数时 query 为空对象，统计范围与旧版全表汇总完全一致。
     */
    @GetMapping("/summary")
    public R<Map<String, Object>> summary(SlowLogQuery query) {
        return R.ok(queryService.summary(query));
    }

    /**
     * 20261219-chenweihua：按接口聚合的慢接口排行（只统计 log_type=REQUEST）。
     *
     * <p>查询参数同 /list（含 beginTime/endTime 等过滤），另加 limit（默认 10、上限 50）。
     * 排序固定：慢次数倒序，其次最大耗时倒序。
     */
    @GetMapping("/top")
    public R<List<Map<String, Object>>> top(SlowLogQuery query,
                                           @RequestParam(value = "limit", required = false, defaultValue = "10") int limit) {
        return R.ok(queryService.topEndpoints(query, limit));
    }

    /** 详情（含 SQL 明细） */
    @GetMapping("/detail/{id}")
    public R<SlowLogRecord> detail(@PathVariable Long id) {
        SlowLogRecord record = queryService.detail(id);
        return record == null ? R.fail("记录不存在或已清理") : R.ok(record);
    }

    /**
     * 浏览器超时上报（前端旁路调用，不走 axios 拦截器）。
     *
     * <p>全局提示做了节流，一轮故障只弹一条；落库侧再做一次 60 秒同接口去重
     * （见 {@link #isDuplicateTimeoutReport}），避免一次后端重启把同一接口刷成几百条。
     * 记录与后端慢请求共用 trace_id：请求真的到了后端时，两边能用同一个 ID 对上；
     * 请求卡在浏览器排队或压根没发出时，这条记录本身就是唯一证据。
     */
    @PostMapping("/timeout/report")
    public R<Boolean> reportClientTimeout(@RequestBody ClientTimeoutReport body, HttpServletRequest request) {
        if (body == null || body.getUri() == null || body.getUri().isBlank()) {
            return R.fail("uri 不能为空");
        }
        if (!properties.isEnabled() || !properties.isClientTimeoutEnabled()) {
            return R.ok(false);
        }
        if (body.getTraceId() == null || body.getTraceId().isBlank()) {
            body.setTraceId(java.util.UUID.randomUUID().toString().replace("-", ""));
        }

        Long userId = currentUserId();
        // 同一「用户 + 接口 + 事件」在 60 秒内只落一条。
        // 后端重启/断网期间，浏览器会把同一条 30s 超时对同一接口反复上报，
        // 实测 7 天 8516 条记录里绝大多数是同接口重复（单小时最多 712 条），
        // 它们不带来任何新信息，只会把真实慢接口挤出列表首页。
        // 去重只影响落库，日志仍然逐条打，排查时在服务端日志里能看全。
        if (isDuplicateTimeoutReport(userId, body)) {
            log.info("[客户端证据] 重复上报已合并（60s 内同用户同接口同事件）traceId={} 接口={} 事件={}",
                    body.getTraceId(), body.getUri(), body.getEventType());
            return R.ok(false);
        }

        SlowLogRecord record = SlowLogBuilder.fromClientTimeout(body, userId, currentUsername(),
                resolveClientIp(request));
        slowLogWriter.enqueue(record);
        log.warn("[客户端证据] {} {} {} 等待 {}ms（事件等待 {}ms，配置超时 {}ms）traceId={} 页面={} 原因：{}",
                body.getEventType() == null ? "TIMEOUT" : body.getEventType(),
                record.getHttpMethod(), record.getUri(), record.getTotalMs(), body.getWaitedMs(),
                body.getTimeoutMs(), record.getTraceId(), record.getSlowestMapper(), record.getRootCause());
        return R.ok(true);
    }

    /**
     * 超时上报去重判定。
     *
     * <p>：用「上次上报时间」的并发 Map 做 60 秒窗口，
     * 不引入缓存组件也不占内存：条目只在真实上报时增长，超过上限时顺手清一遍过期项。
     */
    private boolean isDuplicateTimeoutReport(Long userId, ClientTimeoutReport body) {
        long now = System.currentTimeMillis();
        String key = userId + "|" + body.getUri() + "|"
                + (body.getEventType() == null ? "TIMEOUT" : body.getEventType());
        if (timeoutReportSeen.size() > TIMEOUT_DEDUP_MAX_ENTRIES) {
            // 故障期条目会短时膨胀，这里只做过期清理，不做全量重建，避免把正在生效的窗口丢掉
            timeoutReportSeen.entrySet().removeIf(entry -> now - entry.getValue() > TIMEOUT_DEDUP_WINDOW_MS);
        }
        Long last = timeoutReportSeen.put(key, now);
        return last != null && now - last < TIMEOUT_DEDUP_WINDOW_MS;
    }

    // ==================== 页面级耗时（ ====================
    // 口径说明：一次页面访问 = 一条记录，判定按"页面墙上时间"而不是单接口。
    // 前端在路由切换后统计该页面发出的全部 API 请求，取 Resource Timing 的
    // 排队/等待/下载三段，网络静默后上报；服务端只做校验与落库，不信任前端阈值。

    /**
     * 页面耗时上报（前端调用，登录态由全局鉴权保证）。
     *
     * <p>低于 {@code page-threshold-ms}（默认 2000ms）的记录直接忽略并返回 false，
     * 避免前端阈值被改动后把全量页面刷进表里。
     */
    @PostMapping("/page/report")
    public R<Boolean> reportPageMetric(@RequestBody PageMetricRecord body, HttpServletRequest request) {
        if (body == null || body.getPagePath() == null || body.getPagePath().isBlank()) {
            return R.fail("pagePath 不能为空");
        }
        if (!properties.isPageEnabled() || body.getTotalMs() < properties.getPageThresholdMs()) {
            return R.ok(false);
        }
        PageMetricRecord record = body
                .setPagePath(body.getPagePath().trim())
                .setUserId(currentUserId())
                .setUsername(currentUsername())
                .setClientIp(resolveClientIp(request))
                .setCreateTime(LocalDateTime.now());
        pageMetricWriter.enqueue(record);
        return R.ok(true);
    }

    /** 页面耗时列表（默认页面总耗时倒序） */
    @GetMapping("/page/list")
    public R<PageMetricQuery.Page> pageList(PageMetricQuery query) {
        return R.ok(pageMetricQueryService.page(query));
    }

    /** 页面耗时汇总卡片 */
    @GetMapping("/page/summary")
    public R<Map<String, Object>> pageSummary() {
        return R.ok(pageMetricQueryService.summary());
    }

    /** 页面耗时导出 CSV */
    @PostMapping("/page/export")
    public void exportPageMetric(PageMetricQuery query, HttpServletResponse response) {
        List<PageMetricRecord> records = pageMetricQueryService.exportList(query);
        String filename = URLEncoder.encode("慢页面日志-" + timestampSuffix() + ".csv", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        response.setHeader("Download-Filename", filename);
        try (OutputStream out = response.getOutputStream()) {
            out.write(0xEF);
            out.write(0xBB);
            out.write(0xBF);
            out.write(("时间,页面,标题,页面总耗时(ms),请求数,排队合计(ms),等待首字节合计(ms),"
                    + "下载合计(ms),最慢请求,最慢请求耗时(ms),最慢请求拆分,用户,IP,设备,视口,接口明细\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            for (PageMetricRecord record : records) {
                out.write(toPageCsvLine(record).getBytes(StandardCharsets.UTF_8));
            }
            out.flush();
        } catch (Exception e) {
            log.warn("[慢页面] 导出中断: {}", e.getMessage());
        }
    }

    private String toPageCsvLine(PageMetricRecord record) {
        StringBuilder sb = new StringBuilder();
        append(sb, record.getCreateTime() == null ? "" : record.getCreateTime().format(DATETIME));
        append(sb, record.getPagePath());
        append(sb, record.getPageTitle());
        append(sb, String.valueOf(record.getTotalMs()));
        append(sb, String.valueOf(record.getRequestCount()));
        append(sb, String.valueOf(record.getQueueMs()));
        append(sb, String.valueOf(record.getTtfbMs()));
        append(sb, String.valueOf(record.getDownloadMs()));
        append(sb, record.getSlowestUri());
        append(sb, String.valueOf(record.getSlowestMs()));
        append(sb, record.getSlowestBreakdown());
        append(sb, record.getUsername());
        append(sb, record.getClientIp());
        append(sb, record.getDevice());
        append(sb, record.getViewport());
        appendLast(sb, (record.getRequestDetail() == null ? "" : record.getRequestDetail()).replace("\n", " | "));
        return sb.toString();
    }

    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    private String currentUsername() {
        try {
            String nick = LoginHelper.getNickName();
            return nick == null || nick.isBlank() ? LoginHelper.getUsername() : nick;
        } catch (Exception e) {
            return null;
        }
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            int comma = forwarded.indexOf(',');
            return comma > 0 ? forwarded.substring(0, comma).trim() : forwarded.trim();
        }
        String realIp = request.getHeader("X-Real-IP");
        if (realIp != null && !realIp.isBlank()) {
            return realIp.trim();
        }
        return request.getRemoteAddr();
    }

    /** 导出 CSV */
    @PostMapping("/export")
    public void export(SlowLogQuery query, HttpServletResponse response) {
        List<SlowLogRecord> records = queryService.exportList(query);
        String filename = URLEncoder.encode("慢请求日志-" + timestampSuffix() + ".csv", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("text/csv;charset=UTF-8");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Content-Disposition", "attachment; filename=\"" + filename + "\"");
        // 前端 useDownload 以该响应头决定文件名（它自己编码，这里给 URL 编码后的值）
        response.setHeader("Download-Filename", filename);
        try (OutputStream out = response.getOutputStream()) {
            // UTF-8 BOM：Excel 双击打开中文不乱码
            out.write(0xEF);
            out.write(0xBB);
            out.write(0xBF);
            out.write(("时间,类型,接口,方法,状态码,总耗时(ms),SQL耗时(ms),其他耗时(ms),SQL条数,"
                    + "最慢SQL耗时(ms),最慢SQL所属Mapper,用户,IP,根因,traceId,命中方法,最慢SQL\r\n")
                    .getBytes(StandardCharsets.UTF_8));
            for (SlowLogRecord record : records) {
                out.write(toCsvLine(record).getBytes(StandardCharsets.UTF_8));
            }
            out.flush();
        } catch (Exception e) {
            // 响应可能已提交（部分字节已写出），此处只能留痕，不能抛给前端造成二次错误
            log.warn("[慢日志] 导出中断: {}", e.getMessage());
        }
    }

    private String toCsvLine(SlowLogRecord record) {
        StringBuilder sb = new StringBuilder();
        append(sb, record.getCreateTime() == null ? "" : record.getCreateTime().format(DATETIME));
        append(sb, record.getLogType());
        append(sb, record.getUri());
        append(sb, record.getHttpMethod());
        append(sb, record.getStatusCode() == null ? "" : String.valueOf(record.getStatusCode()));
        append(sb, String.valueOf(record.getTotalMs()));
        append(sb, String.valueOf(record.getSqlMs()));
        append(sb, String.valueOf(record.getOtherMs()));
        append(sb, String.valueOf(record.getSqlCount()));
        append(sb, String.valueOf(record.getSlowestSqlMs()));
        append(sb, record.getSlowestMapper());
        append(sb, record.getUsername());
        append(sb, record.getClientIp());
        append(sb, record.getRootCause());
        append(sb, record.getTraceId());
        append(sb, record.getHandler());
        appendLast(sb, record.getSlowestSql());
        return sb.toString();
    }

    /** CSV 字段：包一层双引号并转义内部引号，换行压成空格，避免一行变多行 */
    private void append(StringBuilder sb, String value) {
        sb.append('"').append(escape(value)).append('"').append(',');
    }

    private void appendLast(StringBuilder sb, String value) {
        sb.append('"').append(escape(value)).append('"').append("\r\n");
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("\"", "\"\"").replace("\r", " ").replace("\n", " ");
    }

    private String timestampSuffix() {
        return LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
    }
}
