package org.flowengine.answer.application.support;

import org.flowengine.common.core.xss.WhitelistUtils;
import org.owasp.html.PolicyFactory;

/**
 * 问答富文本入站清洗：落库前按白名单裁剪 HTML。
 *
 * <p>为什么必须在写侧做：前端 v-html 渲染 + 存储型内容，只在展示侧转义会漏掉
 * 管理端/导出/其它消费方；OWASP 策略同时拦截 script、事件属性与 javascript: 链接。
 * 选用 normal 策略（而非 richText）：normal 保留全局 style/class，编辑器输出的
 * 字号、颜色、对齐不会丢；richText 仅在 a/img/td 上放行 style，会把正文格式清空。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class HtmlSanitizer {

    private static final PolicyFactory POLICY = WhitelistUtils.createNormalPolicy();

    private HtmlSanitizer() {
    }

    public static String sanitize(String html) {
        if (html == null || html.isBlank()) {
            return "";
        }
        return POLICY.sanitize(html);
    }
}