package org.flowengine.common.core.xss;

import cn.hutool.core.util.EscapeUtil;

/**
 * HTML 转义工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class HtmlEscapeUtils {

    private HtmlEscapeUtils() {
        // 工具类禁止实例化
    }

    /**
     * HTML 实体转义
     *
     * @param text 输入文本
     * @return 转义后的文本
     */
    public static String escapeHtml(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return EscapeUtil.escapeHtml4(text);
    }

    /**
     * HTML 实体反转义
     *
     * @param text 输入文本
     * @return 反转义后的文本
     */
    public static String unescapeHtml(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        return EscapeUtil.unescapeHtml4(text);
    }

    /**
     * JavaScript 转义
     *
     * @param text 输入文本
     * @return 转义后的文本
     */
    public static String escapeJavaScript(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        StringBuilder sb = new StringBuilder(text.length() + 16);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '\'':
                    sb.append("\\'");
                    break;
                case '"':
                    sb.append("\\\"");
                    break;
                case '\\':
                    sb.append("\\\\");
                    break;
                case '\n':
                    sb.append("\\n");
                    break;
                case '\r':
                    sb.append("\\r");
                    break;
                case '\t':
                    sb.append("\\t");
                    break;
                default:
                    sb.append(c);
            }
        }
        return sb.toString();
    }

    /**
     * 移除所有 HTML 标签
     *
     * @param html 输入 HTML
     * @return 纯文本
     */
    public static String stripAllTags(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        return html.replaceAll("<[^>]*>", "");
    }
}
