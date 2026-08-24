package org.flowengine.common.core.xss;

import org.owasp.html.HtmlStreamEventReceiver;
import org.owasp.html.HtmlStreamRenderer;
import org.owasp.html.PolicyFactory;
import org.owasp.html.Sanitizers;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * XSS 清理工具类 - 基于 OWASP Java HTML Sanitizer
 *
 * <p>提供三种清理模式：
 * <ul>
 *   <li>STRICT - 严格模式，仅保留最基础的文本格式标签</li>
 *   <li>NORMAL - 普通模式，允许常见的安全标签和属性</li>
 *   <li>RICH_TEXT - 富文本模式，允许富文本编辑器使用的标签</li>
 * </ul>
 *
 * @author 陈伟华
 * @since JDK 25
 */
public final class XssSanitizer {

    private static final Logger log = LoggerFactory.getLogger(XssSanitizer.class);

    private static final Set<String> CACHE = ConcurrentHashMap.newKeySet();

    private XssSanitizer() {
    }

    public static String sanitizeStrict(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        return sanitize(html, XssConstants.STRICT_TAGS, XssConstants.DEFAULT_SAFE_ATTRS);
    }

    public static String sanitizeNormal(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        return sanitize(html, XssConstants.DEFAULT_SAFE_TAGS, XssConstants.DEFAULT_SAFE_ATTRS);
    }

    public static String sanitizeRichText(String html) {
        if (html == null || html.isBlank()) {
            return html;
        }
        return sanitize(html, XssConstants.RICH_TEXT_TAGS, XssConstants.DEFAULT_SAFE_ATTRS);
    }

    public static String sanitize(String html, String[] safeTags, String[] safeAttrs) {
        if (html == null) {
            return html;
        }
        if (safeTags == null || safeAttrs == null) {
            return HtmlEscapeUtils.escapeHtml(html);
        }

        try {
            String tagList = String.join(" ", safeTags);
            String attrList = String.join(" ", safeAttrs);
            String cacheKey = tagList + "|" + attrList;

            PolicyFactory policy = WhitelistUtils.createWhitelist(tagList, attrList);

            if (!CACHE.contains(cacheKey)) {
                CACHE.add(cacheKey);
            }

            return policy.sanitize(html);
        } catch (Exception e) {
            log.warn("XSS sanitization failed, returning escaped text. Input length: {}", html.length(), e);
            return HtmlEscapeUtils.escapeHtml(html);
        }
    }

    public static boolean containsXss(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        for (String pattern : XssConstants.XSS_PATTERNS) {
            if (Pattern.compile(pattern, Pattern.CASE_INSENSITIVE).matcher(text).find()) {
                return true;
            }
        }
        return false;
    }

    public static boolean isPlainText(String text) {
        if (text == null || text.isBlank()) {
            return true;
        }
        return !text.contains("<") && !text.contains(">");
    }

    public static String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return filename;
        }
        return filename.replaceAll("[<>:\"/\\\\|?*\\x00-\\x1F]", "_")
                       .replaceAll("\\.\\.", "_")
                       .trim();
    }
}
