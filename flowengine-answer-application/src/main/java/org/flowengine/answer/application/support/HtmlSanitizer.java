package org.flowengine.answer.application.support;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

/**
 * 问答富文本入站清洗：落库前按白名单裁剪 HTML。
 *
 * <p>为什么必须在写侧做：前端 v-html 渲染 + 存储型内容，只在展示侧转义会漏掉
 * 管理端/导出/其它消费方；本策略同时拦截 script、事件属性与 javascript: 链接。
 * 注意不能用 common-core 的 createNormalPolicy——它没配 URL 协议与 CSS schema，
 * 会把 href/src/style 一并清掉，编辑器输出的图片、链接、字号/颜色/对齐全部丢失。
 */
public final class HtmlSanitizer {

    /**
     * 块级 + 行内格式 + 表格 + 链接/图片；style 走 OWASP 安全 CSS 子集（color/font-size/
     * text-align 等），图片协议仅 http/https（data: 一并拒绝）。
     */
    private static final PolicyFactory POLICY = new HtmlPolicyBuilder()
            .allowCommonInlineFormattingElements()
            .allowCommonBlockElements()
            .allowElements("pre", "hr", "dl", "dt", "dd",
                    "table", "caption", "colgroup", "col", "thead", "tbody", "tfoot", "tr", "td", "th",
                    "a", "img")
            .allowUrlProtocols("http", "https", "mailto")
            .allowAttributes("href", "title").onElements("a")
            .allowAttributes("src", "alt", "width", "height", "border").onElements("img")
            .allowAttributes("align", "valign", "border", "cellpadding", "cellspacing",
                    "colspan", "rowspan", "width", "height")
            .onElements("table", "colgroup", "col", "thead", "tbody", "tfoot", "tr", "td", "th")
            .allowAttributes("class", "id").globally()
            .allowStyling()
            .requireRelNofollowOnLinks()
            .toFactory();

    private HtmlSanitizer() {
    }

    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return POLICY.sanitize(html);
    }
}