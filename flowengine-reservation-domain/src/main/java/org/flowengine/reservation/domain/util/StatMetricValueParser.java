package org.flowengine.reservation.domain.util;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 统计快照指标值解析工具。
 * 20261007-chenweihua：P5 审计收口。
 *
 * <p>快照表的 metric_value 是 jsonb（{@code {"v": 数值, "dims": {...}}}），
 * 但统计侧只需要 v。原先 BiQueryApplicationService 与 StatSnapshotApplicationService
 * 各抄了一份手写字符串扫描，问题是两份实现已经漂移：BI 那份用 {@code (long)} 收口，
 * 把 {@code 0.25} 这种比率截成 0，取消率类指标全部归零。
 *
 * <p>「同一个解析抄两遍」本身就是缺陷来源——两份代码从同一个起点出发，
 * 只有一份被修过时就会静默不一致。所以收口到这里，签名唯一。
 */
public final class StatMetricValueParser {

    /**
     * v 字段的正则。
     *
     * <p>用正则而不是逐字符扫描：逐字符要手写终止条件，遇到 {@code 1e-5} 这类
     * 科学计数法或 {@code "dims"}{"v":2} 这种嵌套就会误截。
     */
    private static final Pattern V_PATTERN = Pattern.compile("\"v\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)");

    private StatMetricValueParser() {
    }

    /**
     * 从指标值 JSON 中提取 v。
     *
     * @param metricValue 形如 {@code {"v":123,"dims":{...}}}；可为 null
     * @return v 的数值；解析不出或为 null 时返回 {@code 0}
     */
    public static double parse(String metricValue) {
        if (metricValue == null || metricValue.isBlank()) {
            return 0;
        }
        Matcher m = V_PATTERN.matcher(metricValue);
        if (!m.find()) {
            return 0;
        }
        try {
            return Double.parseDouble(m.group(1));
        } catch (NumberFormatException e) {
            // 坏行不阻断报表：指标值解析失败按 0 计，与原有行为一致
            return 0;
        }
    }

    /**
     * 提取 v 并按整型返回，供计数类指标（book_count / done_count 等）使用。
     *
     * @param metricValue 形如 {@code {"v":123,"dims":{...}}}
     * @return v 四舍五入后的整数值；解析不出时返回 0
     */
    public static long parseLong(String metricValue) {
        return Math.round(parse(metricValue));
    }
}