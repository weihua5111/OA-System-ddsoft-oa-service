package org.flowengine.wiki.application.support;

import org.flowengine.common.core.xss.WhitelistUtils;
import org.owasp.html.PolicyFactory;

/**
 * 百科富文本入站处理。
 * 20261127-chenweihua：与 answer 域 HtmlSanitizer 同源，但百科额外需要「摘要自动截取」，
 * 故把「清洗 + 去标签」合在这一个工具类，避免两处实现漂移。
 *
 * <p>为什么必须在写侧清洗：正文以 HTML 存储并在前端 v-html 渲染，
 * 只在展示侧转义会漏掉管理端、导出、其它消费方；OWASP normal 策略同时拦截
 * script、事件属性与 javascript: 链接，但保留编辑器输出的字号/颜色/对齐。
 */
public final class WikiText {

    private static final PolicyFactory POLICY = WhitelistUtils.createNormalPolicy();

    /** 自动摘要长度：卡片两行展示刚好，过长会被前端截断但存储浪费 */
    private static final int SUMMARY_LEN = 120;

    private WikiText() {
    }

    /** 白名单清洗（null/空白返回空串） */
    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return POLICY.sanitize(html);
    }

    /**
     * 去标签抽纯文本（供 ILIKE / pg_trgm 检索与自动摘要）。
     * 先剥标签再还原常见实体（&amp; 最后还原，避免二次转义链），空白折叠为单空格。
     */
    public static String stripHtml(String html) {
        if (html == null) {
            return "";
        }
        String text = html.replaceAll("<[^>]+>", " ");
        // 清洗后 &nbsp; 可能已是字面量 NBSP（U+00A0），Java \s 不匹配它，先归一为普通空格
        text = text.replace('\u00A0', ' ')
                .replace("&#160;", " ")
                .replace("&nbsp;", " ")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&amp;", "&");
        return text.replaceAll("\\s+", " ").trim();
    }

    /** 自动摘要：取纯文本前 {@value SUMMARY_LEN} 字，超出补省略号 */
    public static String autoSummary(String plainText) {
        if (plainText == null) {
            return "";
        }
        return plainText.length() <= SUMMARY_LEN ? plainText : plainText.substring(0, SUMMARY_LEN) + "…";
    }
}
