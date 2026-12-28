package org.flowengine.studio.application.ai.validation;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * STUDIO-AI-11：模型输出安全规则（脚本注入、URL 白名单、颜色对比度 WCAG 口径）。
 * <p>
 * URL 白名单口径（明确记录）：
 * <ul>
 *   <li>允许 {@code http://} / {@code https://}（必须带合法 host，不允许空白/控制字符/反斜杠）；</li>
 *   <li>允许 {@code /} 开头的站内路径；拒绝 {@code //} 协议相对外链；</li>
 *   <li>允许 {@code data:image/}（但拒绝可内嵌脚本的 {@code data:image/svg+xml}）；</li>
 *   <li>拒绝 {@code javascript:} / {@code vbscript:} / {@code data:text/*} 及其它所有 scheme（相对路径非 / 开头也拒绝）。</li>
 * </ul>
 * 脚本检测口径：HTML 危险标签（script/iframe/object/embed/svg/img/link/style/meta）、内联事件属性 on*=、
 * javascript:/vbscript:、data:text/html、CSS expression(、new Function、字符串函数/箭头函数。
 * 对比度口径对齐前端 core/designSystem/contrast.ts：仅解析 #rgb/#rrggbb/#rrggbbaa（忽略 alpha），
 * 按 WCAG 2.x 相对亮度计算对比度，低于 4.5:1 判定阻塞。20261227-chenweihua
 */
public final class OutputSafetyRules {

    private static final List<DangerPattern> SCRIPT_PATTERNS = List.of(
            new DangerPattern(Pattern.compile("<\\s*script\\b", Pattern.CASE_INSENSITIVE), "禁止 <script> 标签"),
            new DangerPattern(Pattern.compile("<\\s*(?:iframe|object|embed|svg|img|link|style|meta)\\b",
                    Pattern.CASE_INSENSITIVE), "禁止危险 HTML 标签"),
            new DangerPattern(Pattern.compile("\\bon[a-z]+\\s*=", Pattern.CASE_INSENSITIVE), "禁止内联事件属性（on*=）"),
            new DangerPattern(Pattern.compile("(?:javascript|vbscript)\\s*:", Pattern.CASE_INSENSITIVE),
                    "禁止脚本 URL（javascript:/vbscript:）"),
            new DangerPattern(Pattern.compile("data\\s*:\\s*text\\/html", Pattern.CASE_INSENSITIVE),
                    "禁止 HTML data URL"),
            new DangerPattern(Pattern.compile("expression\\s*\\(", Pattern.CASE_INSENSITIVE), "禁止 CSS expression"),
            new DangerPattern(Pattern.compile("\\bnew\\s+Function\\b", Pattern.CASE_INSENSITIVE),
                    "禁止动态构造函数"),
            new DangerPattern(Pattern.compile("^\\s*(?:async\\s+)?function\\b", Pattern.CASE_INSENSITIVE),
                    "禁止函数字符串（以 function 开头）"),
            new DangerPattern(Pattern.compile("^\\s*(?:\\([^)]*\\)|[A-Za-z_$][\\w$]*)\\s*=>"),
                    "禁止箭头函数字符串")
    );

    /** 前端 optionValidator.ts 的危险字符串口径 + 外链资源引用。 */
    private static final List<DangerPattern> CHART_DANGER_PATTERNS = List.of(
            new DangerPattern(Pattern.compile("^\\s*(?:async\\s+)?function\\b", Pattern.CASE_INSENSITIVE),
                    "禁止函数字符串（以 function 开头）"),
            new DangerPattern(Pattern.compile("^\\s*(?:\\([^)]*\\)|[A-Za-z_$][\\w$]*)\\s*=>"),
                    "禁止箭头函数字符串"),
            new DangerPattern(Pattern.compile("</?[a-zA-Z!/?]"), "禁止 HTML 标签/内容"),
            new DangerPattern(Pattern.compile("\\bon[a-z]+\\s*=", Pattern.CASE_INSENSITIVE),
                    "禁止内联事件属性（on*=）"),
            new DangerPattern(Pattern.compile("(?:javascript|vbscript)\\s*:", Pattern.CASE_INSENSITIVE),
                    "禁止脚本 URL（javascript:/vbscript:）"),
            new DangerPattern(Pattern.compile("data\\s*:\\s*text\\/html", Pattern.CASE_INSENSITIVE),
                    "禁止 HTML data URL"),
            new DangerPattern(Pattern.compile("expression\\s*\\(", Pattern.CASE_INSENSITIVE),
                    "禁止 CSS expression"),
            new DangerPattern(Pattern.compile("\\bnew\\s+Function\\b", Pattern.CASE_INSENSITIVE),
                    "禁止动态构造函数"),
            new DangerPattern(Pattern.compile("@import\\b", Pattern.CASE_INSENSITIVE),
                    "禁止外部资源引用（@import）"),
            new DangerPattern(Pattern.compile("url\\s*\\(\\s*['\"]?\\s*(?:https?:)?//", Pattern.CASE_INSENSITIVE),
                    "禁止外部资源引用（url()）"),
            new DangerPattern(Pattern.compile("(?:^|[\\s;])(?:src|href)\\s*=\\s*['\"]?\\s*(?:https?:)?//",
                    Pattern.CASE_INSENSITIVE), "禁止外部资源引用（src/href 外链）")
    );

    private static final Pattern HEX_COLOR = Pattern.compile("^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})$");
    private static final Pattern URL_PROP_KEY = Pattern.compile("(?is).*(?:url|href|src|link)$|^backgroundImage$");
    private static final Pattern CSS_URL_VALUE = Pattern.compile("(?is)^url\\(\\s*['\"]?([^'\")]+?)['\"]?\\s*\\)$");
    private static final Pattern CSS_URL_EMBEDDED = Pattern.compile("(?is)url\\(\\s*['\"]?([^'\")]+?)['\"]?\\s*\\)");

    private OutputSafetyRules() {
    }

    private record DangerPattern(Pattern pattern, String reason) {
    }

    /** 通用节点内容（props/style/name/action 等）脚本注入检测；安全返回 null。 */
    public static String scriptInjectionReason(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        for (DangerPattern item : SCRIPT_PATTERNS) {
            if (item.pattern().matcher(value).find()) {
                return item.reason();
            }
        }
        return null;
    }

    /** ECharts option 字符串危险内容检测（语义对齐前端 optionValidator.ts）；安全返回 null。 */
    public static String chartDangerousStringReason(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        for (DangerPattern item : CHART_DANGER_PATTERNS) {
            if (item.pattern().matcher(value).find()) {
                return item.reason();
            }
        }
        return null;
    }

    /** URL 字段名判定（props 键/嵌套对象键）。 */
    public static boolean isUrlPropKey(String key) {
        return key != null && URL_PROP_KEY.matcher(key).matches();
    }

    /** URL 白名单检测；允许返回 null，拒绝返回原因。 */
    public static String unsafeUrlReason(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        if (value.isEmpty()) {
            return null;
        }
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            if (Character.isWhitespace(ch) || Character.isISOControl(ch)) {
                return "URL 不允许包含空白或控制字符";
            }
        }
        if (value.indexOf('\\') >= 0) {
            return "URL 不允许包含反斜杠";
        }
        String lower = value.toLowerCase(Locale.ROOT);
        String compact = lower.replace(" ", "");
        if (compact.startsWith("javascript:") || compact.startsWith("vbscript:")) {
            return "禁止脚本 URL（" + value + "）";
        }
        if (compact.startsWith("data:")) {
            if (!lower.startsWith("data:image/")) {
                return "禁止非图片 data URL（仅允许 data:image/）";
            }
            if (lower.startsWith("data:image/svg")) {
                return "禁止 data:image/svg+xml（可内嵌脚本）";
            }
            return null;
        }
        if (lower.startsWith("//")) {
            return "禁止协议相对外链（//）";
        }
        if (lower.startsWith("/")) {
            return null;
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            try {
                URI uri = new URI(value);
                String host = uri.getHost();
                if (host == null || host.isBlank()) {
                    return "http/https URL 缺少合法 host";
                }
                return null;
            } catch (Exception e) {
                return "http/https URL 格式非法";
            }
        }
        return "URL 不在白名单内（仅允许 http/https、/ 开头的站内路径、data:image/）";
    }

    /** URL 字段值检测：支持直接 URL 或 CSS url(...) 包裹；允许返回 null。 */
    public static String unsafeUrlValueReason(String raw) {
        if (raw == null) {
            return null;
        }
        String value = raw.trim();
        var matcher = CSS_URL_VALUE.matcher(value);
        if (matcher.matches()) {
            return unsafeUrlReason(matcher.group(1));
        }
        return unsafeUrlReason(raw);
    }

    /** 文本中嵌入的 CSS url(...) 检测；未发现或均安全返回 null。 */
    public static String embeddedUnsafeUrlReason(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        var matcher = CSS_URL_EMBEDDED.matcher(raw);
        while (matcher.find()) {
            String reason = unsafeUrlReason(matcher.group(1));
            if (reason != null) {
                return reason;
            }
        }
        return null;
    }

    /** WCAG 对比度（仅解析 #rgb/#rrggbb/#rrggbbaa；任一颜色非法返回 null）。 */
    public static Double contrastRatio(String foreground, String background) {
        int[] fg = parseHexColor(foreground);
        int[] bg = parseHexColor(background);
        if (fg == null || bg == null) {
            return null;
        }
        double l1 = relativeLuminance(fg);
        double l2 = relativeLuminance(bg);
        double lighter = Math.max(l1, l2);
        double darker = Math.min(l1, l2);
        return (lighter + 0.05) / (darker + 0.05);
    }

    private static int[] parseHexColor(String value) {
        if (value == null) {
            return null;
        }
        String raw = value.trim();
        var matcher = HEX_COLOR.matcher(raw);
        if (!matcher.matches()) {
            return null;
        }
        String hex = matcher.group(1);
        if (hex.length() == 3) {
            StringBuilder expanded = new StringBuilder(6);
            for (int i = 0; i < 3; i++) {
                char ch = hex.charAt(i);
                expanded.append(ch).append(ch);
            }
            hex = expanded.toString();
        } else if (hex.length() > 6) {
            hex = hex.substring(0, 6);
        }
        return new int[]{
                Integer.parseInt(hex.substring(0, 2), 16),
                Integer.parseInt(hex.substring(2, 4), 16),
                Integer.parseInt(hex.substring(4, 6), 16)
        };
    }

    private static double relativeLuminance(int[] rgb) {
        return 0.2126 * channelLuminance(rgb[0])
                + 0.7152 * channelLuminance(rgb[1])
                + 0.0722 * channelLuminance(rgb[2]);
    }

    private static double channelLuminance(int channel) {
        double value = channel / 255.0;
        return value <= 0.03928 ? value / 12.92 : Math.pow((value + 0.055) / 1.055, 2.4);
    }
}
