package org.flowengine.workai.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.List;

import org.flowengine.workai.application.support.AiAgentSnapshots;
import org.flowengine.workai.domain.model.ai.AiModels.Agent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Tag;

@Tag("local")
class AiAgentSnapshotsTest {

    @Test
    void snapshotRoundTripKeepsIdentityAndConfig() {
        Agent draft = new Agent(1001L, "hr-assistant", "人事助手", "🤖", "解答人事制度", "人事", "你好，我是人事助手",
                List.of("年假怎么算", "报销流程"), "你是人事专家", 2002L, new BigDecimal("0.30"), 1500,
                List.of("org.user.search", "workflow.todo.list"), List.of(3001L, 3002L), 4001L, List.of(5001L),
                "ROLE", List.of("7"), true, "DRAFT", null, 0, 0);
        String json = AiAgentSnapshots.toSnapshot(draft);
        Agent loaded = AiAgentSnapshots.fromSnapshot(json, 1001L, 9001L);

        assertEquals(1001L, loaded.id());
        assertEquals("hr-assistant", loaded.code());
        assertEquals("人事助手", loaded.name());
        assertEquals("你是人事专家", loaded.systemPrompt());
        assertEquals(2002L, loaded.modelId());
        assertEquals(0, new BigDecimal("0.30").compareTo(loaded.temperature()));
        assertEquals(1500, loaded.maxTokens());
        assertEquals(List.of("org.user.search", "workflow.todo.list"), loaded.toolCodes());
        assertEquals(List.of(3001L, 3002L), loaded.knowledgeIds());
        assertEquals(4001L, loaded.workflowId());
        assertEquals(List.of(5001L), loaded.skillIds());
        assertEquals("ROLE", loaded.scopeType());
        assertEquals(List.of("7"), loaded.scopeIds());
        assertEquals("PUBLISHED", loaded.status());
        assertEquals(9001L, loaded.publishedVersionId());
        assertTrue(loaded.outputSafety());
        assertTrue(loaded.suggestions().contains("年假怎么算"));
    }

    @Test
    void snapshotDefaultsToolCodesToAll() {
        String json = "{\"name\":\"小助手\",\"toolCodes\":[]}";
        Agent loaded = AiAgentSnapshots.fromSnapshot(json, 1L, 2L);
        assertEquals(List.of("*"), loaded.toolCodes());
        assertEquals("ALL", loaded.scopeType());
        assertTrue(loaded.outputSafety());
        assertEquals(new BigDecimal("0.70"), loaded.temperature());
    }
}