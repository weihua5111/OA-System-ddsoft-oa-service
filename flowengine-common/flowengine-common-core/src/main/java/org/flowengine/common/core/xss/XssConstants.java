package org.flowengine.common.core.xss;

/**
 * XSS 防护常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class XssConstants {

    /**
     * 默认安全标签白名单（富文本编辑器常用）
     */
    public static final String[] DEFAULT_SAFE_TAGS = {
        "a", "abbr", "acronym", "b", "blockquote", "br", "cite", "code", "col",
        "colgroup", "dd", "del", "dfn", "div", "dl", "dt", "em", "h1", "h2",
        "h3", "h4", "h5", "h6", "hr", "i", "img", "ins", "kbd", "li", "ol",
        "p", "pre", "q", "s", "samp", "small", "span", "strike", "strong",
        "sub", "sup", "table", "tbody", "td", "tfoot", "th", "thead", "tr",
        "tt", "u", "ul", "var", "b", "i", "u"
    };

    /**
     * 默认安全属性白名单
     */
    public static final String[] DEFAULT_SAFE_ATTRS = {
        "class", "id", "style", "title", "href", "src", "alt", "width", "height",
        "align", "border", "cellpadding", "cellspacing", "colspan", "rowspan",
        "target", "rel", "type", "name", "value", "placeholder", "maxlength",
        "checked", "selected", "disabled", "readonly", "data-*"
    };

    /**
     * 严格模式标签白名单（仅允许最基础的文本格式）
     */
    public static final String[] STRICT_TAGS = {
        "b", "i", "u", "strong", "em", "p", "br", "span"
    };

    /**
     * 富文本编辑器允许的额外标签
     */
    public static final String[] RICH_TEXT_TAGS = {
        "font", "strike", "tt", "var", "big", "small", "center", "address",
        "div", "span", "p", "br", "pre", "code", "blockquote", "ol", "ul",
        "li", "dl", "dt", "dd", "table", "caption", "thead", "tbody", "tfoot",
        "tr", "th", "td", "col", "colgroup", "hr", "h1", "h2", "h3", "h4",
        "h5", "h6", "img", "a", "b", "i", "u", "strong", "em", "strike",
        "sub", "sup", "tt", "var", "big", "small", "blockquote", "pre", "code"
    };

    /**
     * 常见 XSS 攻击 Payload 模式（用于检测）
     */
    public static final String[] XSS_PATTERNS = {
        "<script.*?>.*?</script>",
        "<iframe.*?>.*?</iframe>",
        "<object.*?>.*?</object>",
        "<embed.*?>.*?</embed>",
        "<base.*?>",
        "<link.*?>",
        "<style.*?>.*?</style>",
        "javascript:",
        "vbscript:",
        "onload=",
        "onerror=",
        "onclick=",
        "ondblclick=",
        "onfocus=",
        "onblur=",
        "onchange=",
        "oninput=",
        "onkeydown=",
        "onkeypress=",
        "onkeyup=",
        "onmousedown=",
        "onmousemove=",
        "onmouseout=",
        "onmouseover=",
        "onmouseup=",
        "alert\\(",
        "confirm\\(",
        "prompt\\(",
        "eval\\(",
        "expression\\(",
        "document\\.cookie",
        "document\\.location",
        "window\\.location",
        "localStorage",
        "sessionStorage"
    };

    private XssConstants() {
        // 工具类禁止实例化
    }
}
