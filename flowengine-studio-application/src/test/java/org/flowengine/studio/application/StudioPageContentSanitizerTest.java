package org.flowengine.studio.application;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 页面 content strip 单测（审计 B5-①）。20260923-chenweihua
 */
@Tag("dev")
@Tag("local")
class StudioPageContentSanitizerTest {

    @Test
    void stripsPageAndNodeEvents() {
        String raw = """
            {"nodes":[{"id":"n1","events":[{"id":"e1","trigger":"click","actions":[]}]}],\
            "events":[{"id":"pe","trigger":"pageLoad","actions":[]}],\
            "variables":[{"id":"v1","name":"a","type":"number","scope":"page","defaultValue":1}],\
            "view":{"x":0,"y":0,"zoom":1}}
            """;
        String out = StudioPageContentSanitizer.stripRuntimeEvents(raw);
        assertFalse(out.contains("\"events\""));
        assertFalse(out.contains("\"variables\""));
        assertTrue(out.contains("\"n1\""));
        assertTrue(out.contains("\"view\""));
    }

    @Test
    void stripsNestedChildrenEvents() {
        String raw = "{\"nodes\":[{\"id\":\"p\",\"children\":[{\"id\":\"c\",\"events\":[{\"id\":\"e\"}]}]}]}";
        String out = StudioPageContentSanitizer.stripRuntimeEvents(raw);
        assertFalse(out.contains("\"events\""));
        assertTrue(out.contains("\"c\""));
    }

    @Test
    void blankAndInvalidPassthrough() {
        assertEquals(null, StudioPageContentSanitizer.stripRuntimeEvents(null));
        assertEquals("", StudioPageContentSanitizer.stripRuntimeEvents(""));
        assertEquals("{not-json", StudioPageContentSanitizer.stripRuntimeEvents("{not-json"));
    }

    @Test
    void skipsParseWhenNoEventKeys() {
        // 干净页：无 "events"/"variables" 键，应原串返回（同引用）。20260923-chenweihua
        String raw = "{\"nodes\":[{\"id\":\"n1\",\"name\":\"box\"}],\"view\":{\"zoom\":1}}";
        assertTrue(raw == StudioPageContentSanitizer.stripRuntimeEvents(raw));
    }
}
