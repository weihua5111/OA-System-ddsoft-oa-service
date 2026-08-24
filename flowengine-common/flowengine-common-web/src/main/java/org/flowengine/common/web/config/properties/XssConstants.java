package org.flowengine.common.web.config.properties;

/**
 * XSS 常量
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class XssConstants {

    private XssConstants() {
        // 工具类禁止实例化
    }

    /**
     * 严格模式 - 仅保留基础文本格式标签
     */
    public static final String XSS_MODE_STRICT = "strict";

    /**
     * 普通模式 - 允许常见安全标签（默认）
     */
    public static final String XSS_MODE_NORMAL = "normal";

    /**
     * 富文本模式 - 允许富文本编辑器标签
     */
    public static final String XSS_MODE_RICH = "rich";
}
