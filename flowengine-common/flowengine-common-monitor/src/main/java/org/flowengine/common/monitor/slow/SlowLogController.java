package org.flowengine.common.monitor.slow;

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
 * <p>20261117-chenweihua：只读管控台。三类能力：
 * <ul>
 *   <li>{@code GET /list}：分页，服务端固定按耗时倒序；</li>
 *   <li>{@code GET /detail/{id}}：单条详情，含逐条 SQL 明细与根因；</li>
 *   <li>{@code POST /export}：CSV 导出（Excel 可直接打开，带 UTF-8 BOM 不乱码）。</li>
 * </ul>
 *
 * <p>不加 {@code @SaCheckPermission}：监控面是运维视角的旁路数据，
 * 加权限码会让"没有权限种子"的环境直接 403；登录态由全局鉴权保证，数据本身不含业务敏感字段。
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@RequestMapping("/monitor/slow")
public class SlowLogController {

    private static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final SlowLogQueryService queryService;
    private final SlowLogProperties properties;
    private final PageMetricWriter pageMetricWriter;
    private final PageMetricQueryService pageMetricQueryService;

    /**
     * 采集自检：一眼看清"开关、阈值、MyBatis 注册点、插件链是否挂上"。
     * 排查"有列表没 SQL 明细"时先看这里：{@code sqlRecorderRegistered=false} 就是插件链没接上。
     */
    @GetMapping("/self-check")
    public R<Map<String, Object>> selfCheck() {
        return R.ok(Map.of(
                "enabled", properties.isEnabled(),
                "requestThresholdMs", properties.getRequestThresholdMs(),
                "sqlThresholdMs", properties.getSqlThresholdMs(),
                "queueCapacity", properties.getQueueCapacity(),
                "maxSqlDetailPerRequest", properties.getMaxSqlDetailPerRequest(),
                "retentionDays", properties.getRetentionDays(),
                "excludePaths", properties.getExcludePaths(),
                "pageEnabled", properties.isPageEnabled(),
                "pageThresholdMs", properties.getPageThresholdMs(),
                "sqlRecorderRegistered",
                org.flowengine.common.mybatis.slow.SlowSqlRecorderHolder.get() != null
        ));
    }

    /** 分页列表（默认 total_ms 倒序） */
    @GetMapping("/list")
    public R<SlowLogQuery.Page> list(SlowLogQuery query) {
        return R.ok(queryService.page(query));
    }

    /** 汇总卡片 */
    @GetMapping("/summary")
    public R<Map<String, Object>> summary() {
        return R.ok(queryService.summary());
    }

    /** 详情（含 SQL 明细） */
    @GetMapping("/detail/{id}")
    public R<SlowLogRecord> detail(@PathVariable Long id) {
        SlowLogRecord record = queryService.detail(id);
        return record == null ? R.fail("记录不存在或已清理") : R.ok(record);
    }

    // ==================== 页面级耗时（20261118-chenweihua） ====================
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
