package org.flowengine.pm.application;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 搜索高亮契约（20261128-chenweihua）：
 * ①命中关键词用 &lt;em&gt; 包裹；②标题中的 HTML 必须转义后再高亮——
 * 否则「&lt;img onerror&gt;」这类标题会被 v-html 直接执行（存储型 XSS）；
 * ③无命中时整体转义返回，前端仍可安全渲染。
 */
@Tag("dev")
class PmSearchHighlightTest {

    @Test
    void wrapsKeyword() {
        assertEquals("智能<em>办公</em>平台", PmSearchApplicationService.highlight("智能办公平台", "办公"));
    }

    @Test
    void escapesHtmlBeforeHighlight() {
        String out = PmSearchApplicationService.highlight("<script>alert(1)</script>办公", "办公");
        assertFalse(out.contains("<script>"), "原始标签必须被转义");
        assertTrue(out.contains("&lt;script&gt;"));
        assertTrue(out.contains("<em>办公</em>"));
    }

    @Test
    void escapesWhenNoMatch() {
        assertEquals("&lt;b&gt;无命中&lt;/b&gt;", PmSearchApplicationService.highlight("<b>无命中</b>", "不存在"));
    }

    @Test
    void nullSafe() {
        assertEquals("", PmSearchApplicationService.highlight(null, "x"));
        assertEquals("abc", PmSearchApplicationService.highlight("abc", null));
    }

    @Test
    void caseInsensitiveMatch() {
        assertEquals("<em>Task</em> 标题", PmSearchApplicationService.highlight("Task 标题", "task"));
    }
}
