package org.flowengine.answer.application.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Tag("dev")
class HtmlSanitizerTest {

    @Test
    @DisplayName("script 标签与事件属性被清除，正文保留")
    void stripsScriptAndEventHandlers() {
        String dirty = "<p onclick=\"alert(1)\">正文</p><script>alert(2)</script>";
        String clean = HtmlSanitizer.sanitize(dirty);
        assertTrue(clean.contains("<p>正文</p>"));
        assertFalse(clean.contains("script"));
        assertFalse(clean.contains("onclick"));
    }

    @Test
    @DisplayName("javascript: 链接被丢弃，http(s) 链接保留")
    void stripsDangerousHref() {
        String dirty = "<a href=\"javascript:alert(1)\">点我</a><a href=\"https://example.com/a\">正常</a>";
        String clean = HtmlSanitizer.sanitize(dirty);
        assertFalse(clean.contains("javascript:"));
        assertTrue(clean.contains("https://example.com/a"));
        assertTrue(clean.contains("点我"));
    }

    @Test
    @DisplayName("编辑器输出的 style/class 不被清掉（字号、颜色、对齐依赖行内样式）")
    void keepsEditorInlineStyle() {
        String dirty = "<p style=\"text-align: center\"><span style=\"color: #f00; font-size: 18px\">红字</span></p>";
        String clean = HtmlSanitizer.sanitize(dirty);
        // OWASP 会把 CSS 重新序列化成无空格形式（text-align:center），按属性名断言
        assertTrue(clean.contains("text-align"));
        assertTrue(clean.contains("center"));
        assertTrue(clean.contains("color"));
        assertTrue(clean.contains("红字"));
    }

    @Test
    @DisplayName("图片保留 src/alt，data: 内联图片被丢弃")
    void keepsHttpImageOnly() {
        String dirty = "<img src=\"https://cdn.example.com/a.png\" alt=\"图\">"
                + "<img src=\"data:image/png;base64,AAAA\">";
        String clean = HtmlSanitizer.sanitize(dirty);
        assertTrue(clean.contains("https://cdn.example.com/a.png"));
        assertFalse(clean.contains("data:image"));
    }

    @Test
    @DisplayName("空输入归一为空串，避免写侧返回 null")
    void blankBecomesEmpty() {
        assertEquals("", HtmlSanitizer.sanitize(null));
        assertEquals("", HtmlSanitizer.sanitize("   "));
    }
}