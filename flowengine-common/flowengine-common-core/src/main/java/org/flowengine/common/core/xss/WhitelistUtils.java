package org.flowengine.common.core.xss;

import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

import java.util.Locale;

/**
 * OWASP HTML 白名单策略构建工具
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class WhitelistUtils {

    private WhitelistUtils() {
    }

    public static PolicyFactory createWhitelist(String tagList, String attrList) {
        HtmlPolicyBuilder builder = new HtmlPolicyBuilder();

        if (tagList != null && !tagList.isBlank()) {
            for (String tag : tagList.split("\\s+")) {
                // 安全加固（Semgrep IMPROPER_UNICODE）：按 Locale.ROOT 归一化，
                // 避免默认 locale 下 i/I 转换差异导致标签匹配结果不一致
                tag = tag.trim().toLowerCase(Locale.ROOT);
                if (!tag.isEmpty()) {
                    builder.allowElements(tag);
                }
            }
        }

        if (attrList != null && !attrList.isBlank()) {
            for (String attr : attrList.split("\\s+")) {
                attr = attr.trim().toLowerCase(Locale.ROOT);
                if (!attr.isEmpty() && !"data-*".equals(attr)) {
                    builder.allowAttributes(attr).onElements();
                }
            }
        }

        return builder.toFactory();
    }

    public static PolicyFactory createRichTextPolicy() {
        HtmlPolicyBuilder builder = new HtmlPolicyBuilder();
        builder.allowElements("a", "abbr", "acronym", "address", "b", "big", "blockquote", "br",
            "caption", "center", "cite", "code", "col", "colgroup", "dd", "del", "dfn",
            "div", "dl", "dt", "em", "font", "h1", "h2", "h3", "h4", "h5", "h6", "hr",
            "i", "img", "ins", "kbd", "li", "ol", "p", "pre", "q", "s", "samp", "small",
            "span", "strike", "strong", "sub", "sup", "table", "tbody", "td", "tfoot",
            "th", "thead", "tr", "tt", "u", "ul", "var");
        builder.allowAttributes("href", "src", "alt", "class", "id", "style", "title", "width",
            "height", "align", "border", "cellpadding", "cellspacing", "colspan", "rowspan",
            "target", "rel", "type", "name", "value", "placeholder").onElements("a", "img", "td", "th", "tr", "table");
        return builder.toFactory();
    }

    public static PolicyFactory createStrictPolicy() {
        HtmlPolicyBuilder builder = new HtmlPolicyBuilder();
        builder.allowElements("b", "i", "u", "strong", "em", "p", "br", "span");
        builder.allowAttributes("class", "id", "style").onElements();
        return builder.toFactory();
    }

    public static PolicyFactory createNormalPolicy() {
        HtmlPolicyBuilder builder = new HtmlPolicyBuilder();
        builder.allowElements("a", "abbr", "acronym", "b", "blockquote", "br", "cite", "code",
            "col", "colgroup", "dd", "del", "dfn", "div", "dl", "dt", "em", "h1", "h2",
            "h3", "h4", "h5", "h6", "hr", "i", "img", "ins", "kbd", "li", "ol", "p",
            "pre", "q", "s", "samp", "small", "span", "strike", "strong", "sub", "sup",
            "table", "tbody", "td", "tfoot", "th", "thead", "tr", "tt", "u", "ul", "var");
        builder.allowAttributes("class", "id", "style", "title", "href", "src", "alt", "width",
            "height", "align", "border", "cellpadding", "cellspacing", "colspan", "rowspan").onElements();
        return builder.toFactory();
    }
}
