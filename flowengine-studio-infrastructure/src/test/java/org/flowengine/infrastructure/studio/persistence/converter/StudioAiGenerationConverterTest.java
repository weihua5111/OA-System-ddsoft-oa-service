package org.flowengine.infrastructure.studio.persistence.converter;

import org.flowengine.infrastructure.studio.persistence.StudioAiGenerationPO;
import org.flowengine.studio.domain.ai.generation.StudioAiGeneration;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * StudioAiGeneration PO ↔ 领域实体转换验收：全字段往返等价 + 字段集一致 + null 透传。
 * 20261227-chenweihua STUDIO-AI-08 WP2
 */
@Tag("local")
class StudioAiGenerationConverterTest {

    @Test
    void roundTripPreservesEveryField() {
        LocalDateTime createTime = LocalDateTime.of(2026, 12, 27, 20, 0, 0);
        LocalDateTime updateTime = createTime.plusSeconds(3);
        StudioAiGeneration entity = new StudioAiGeneration()
                .setId(9L)
                .setRunId("run-1")
                .setProjectId(7L)
                .setPageId(11L)
                .setDraftId(555L)
                .setSessionId("session-1")
                .setWorkaiRunId("wa-run-1")
                .setUserId("1001")
                .setIntent("EDIT_PAGE")
                .setStatus("SUCCEEDED")
                .setModelKey("ep-a:gpt-x")
                .setReferenceType("TEXT")
                .setReferenceRef("sha256:abc")
                .setFidelityJson("{\"ssim\":0.9}")
                .setPromptTokens(30)
                .setCompletionTokens(40)
                .setLatencyMs(1234)
                .setRepairCount(1)
                .setErrorCode(null)
                .setRequestSummaryJson("{\"intent\":\"EDIT_PAGE\"}")
                .setResultSummaryJson("{\"validation\":{\"ok\":true}}")
                .setCreatedBy("1001")
                .setCreateTime(createTime)
                .setUpdateTime(updateTime)
                .setDelFlag(0);

        StudioAiGenerationPO po = StudioAiGenerationConverter.toPO(entity);
        StudioAiGeneration back = StudioAiGenerationConverter.toDomain(po);

        assertEquals(entity, back);
        assertEquals(9L, po.getId());
        assertEquals("run-1", po.getRunId());
        assertEquals("EDIT_PAGE", po.getIntent());
        assertEquals(30, po.getPromptTokens());
        assertEquals(40, po.getCompletionTokens());
        assertEquals(1234, po.getLatencyMs());
        assertEquals(1, po.getRepairCount());
        assertEquals(createTime, po.getCreateTime());
        assertEquals(updateTime, po.getUpdateTime());
        assertEquals(0, po.getDelFlag());
    }

    @Test
    void fieldSetsMatchBetweenPoAndDomain() {
        java.util.Set<String> poFields = new java.util.TreeSet<>();
        for (java.lang.reflect.Field field : StudioAiGenerationPO.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                poFields.add(field.getName());
            }
        }
        java.util.Set<String> domainFields = new java.util.TreeSet<>();
        for (java.lang.reflect.Field field : StudioAiGeneration.class.getDeclaredFields()) {
            if (!java.lang.reflect.Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                domainFields.add(field.getName());
            }
        }
        assertEquals(poFields, domainFields);
    }

    @Test
    void nullsPassThroughAndListConversionHandlesNullOrEmpty() {
        assertNull(StudioAiGenerationConverter.toDomain(null));
        assertNull(StudioAiGenerationConverter.toPO(null));
        assertTrue(StudioAiGenerationConverter.toDomainList(null).isEmpty());
        assertTrue(StudioAiGenerationConverter.toDomainList(List.of()).isEmpty());

        StudioAiGeneration empty = new StudioAiGeneration();
        StudioAiGenerationPO po = StudioAiGenerationConverter.toPO(empty);
        assertNull(po.getRunId());
        assertNull(po.getDraftId());
        assertNull(StudioAiGenerationConverter.toDomain(po).getErrorCode());
        assertEquals(1, StudioAiGenerationConverter.toDomainList(List.of(po)).size());
    }
}
