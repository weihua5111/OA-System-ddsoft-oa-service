package org.flowengine.studio.application.ai.generation;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 模型输出解析验收：JSON 围栏、节点非法、引用图、脚本注入与节点上限。
 * 20261227-chenweihua
 */
@Tag("local")
class GenerationOutputParserTest {

    @Test
    void parsesValidContentIncludingFencedMarkdown() {
        assertTrue(GenerationOutputParser.parse(GenerationTestSupport.VALID_CONTENT).ok());
        String fenced = "```json\n" + GenerationTestSupport.VALID_CONTENT + "\n```";
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(fenced);
        assertTrue(parsed.ok());
        assertEquals(2, parsed.nodes().size());
        assertEquals("text", parsed.nodes().get(0).type());
    }

    @Test
    void returnsStructuredIssuesForMalformedOrUnsafeContent() {
        assertEquals("EMPTY_OUTPUT", firstCode("  "));
        assertEquals("INVALID_JSON", firstCode("not-json"));
        assertEquals("EMPTY_NODES", firstCode("{\"nodes\":[]}"));
        assertEquals("INVALID_NODE", firstCode("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"name\":\"x\","
                + "\"left\":0,\"top\":0,\"width\":0,\"height\":20,\"props\":{}}]}"));
        assertEquals("NODE_GRAPH_INVALID", firstCode("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"parentId\":\"n1\","
                + "\"name\":\"x\",\"left\":0,\"top\":0,\"width\":10,\"height\":20,\"props\":{}}]}"));
        assertEquals("NODE_GRAPH_INVALID", firstCode("{\"nodes\":[{\"id\":\"n1\",\"type\":\"text\",\"parentId\":\"ghost\","
                + "\"name\":\"x\",\"left\":0,\"top\":0,\"width\":10,\"height\":20,\"props\":{}}]}"));
        assertEquals("UNSAFE_CONTENT", firstCode(GenerationTestSupport.UNSAFE_CONTENT));
        assertEquals("UNSAFE_CONTENT", firstCode("{\"nodes\":[{\"id\":\"n1\",\"type\":\"button\",\"name\":\"x\","
                + "\"left\":0,\"top\":0,\"width\":10,\"height\":20,\"props\":{\"text\":\"ok\",\"onclick\":\"alert(1)\"}}]}"));
    }

    @Test
    void rejectsMoreThanMaxNodes() {
        String nodes = IntStream.range(0, GenerationOutputParser.MAX_NODES + 1)
                .mapToObj(i -> "{\"id\":\"n" + i + "\",\"type\":\"text\",\"name\":\"n" + i
                        + "\",\"left\":0,\"top\":0,\"width\":10,\"height\":20,\"props\":{}}")
                .collect(Collectors.joining(","));
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse("{\"nodes\":[" + nodes + "]}");
        assertFalse(parsed.ok());
        assertEquals("TOO_MANY_NODES", parsed.issues().get(0).code());
    }

    private static String firstCode(String raw) {
        GenerationOutputParser.ParseResult parsed = GenerationOutputParser.parse(raw);
        assertFalse(parsed.ok());
        return parsed.issues().get(0).code();
    }
}
