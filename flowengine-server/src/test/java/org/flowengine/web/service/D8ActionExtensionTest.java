package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.flowengine.system.domain.SysD8ContentGovernance;
import org.flowengine.system.service.D8CommunityActionPort;
import org.flowengine.system.service.D8ContentActionPort;
import org.flowengine.system.service.D8ExamActionPort;
import org.flowengine.system.service.D8KnowledgeActionPort;
import org.flowengine.system.service.D8QaActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** D8 治理执行扩展：supports 18 码、参数解析与默认值、读包装 {items,count}、缺端口快速失败。 */
@Tag("local")
class D8ActionExtensionTest {

    private final D8CommunityActionPort community = mock(D8CommunityActionPort.class);
    private final D8ContentActionPort content = mock(D8ContentActionPort.class);
    private final D8ExamActionPort exam = mock(D8ExamActionPort.class);
    private final D8KnowledgeActionPort knowledge = mock(D8KnowledgeActionPort.class);
    private final D8QaActionPort qa = mock(D8QaActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D8ActionExtension extension() {
        return new D8ActionExtension(provider(community), provider(content), provider(exam),
                provider(knowledge), provider(qa));
    }

    @Test
    void supportsExactlyTheEighteenD8Codes() {
        D8ActionExtension ext = extension();
        String[] codes = {"d8.community.query", "d8.community.moderate", "d8.community.appeal",
                "d8.community.points.adjust", "d8.content.query", "d8.content.draft", "d8.content.review",
                "d8.exam.query", "d8.exam.grade.ai", "d8.exam.score.review", "d8.exam.cheat.flag",
                "d8.knowledge.query", "d8.knowledge.draft", "d8.knowledge.register", "d8.knowledge.expire",
                "d8.qa.duplicate.check", "d8.qa.draft", "d8.qa.adopt"};
        for (String code : codes) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("d30101.save"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalArgumentException.class, () -> ext.execute("unknown", Map.of(), "t1", 1L));
    }

    @Test
    void contentQueryWrapsListResult() {
        SysD8ContentGovernance row = new SysD8ContentGovernance();
        when(content.query(eq("ARTICLE"), eq("PUBLISHED"), eq("COL1"))).thenReturn(List.of(row));

        Map<String, Object> result = extension().execute("d8.content.query",
                Map.of("contentType", "ARTICLE", "status", "PUBLISHED", "columnCode", "COL1"), "t1", 1L);

        assertEquals(List.of(row), result.get("items"));
        assertEquals(1, result.get("count"));
    }

    @Test
    void communityWriteActionsParseIdsAndRequestKey() {
        when(community.moderate(anyString(), any(), anyString(), any(), anyString()))
                .thenReturn(Map.of("ok", true));

        extension().execute("d8.community.moderate", Map.of(
                "subjectType", "POST", "subjectId", "12", "decision", "PUBLISH",
                "reason", "合规", "requestKey", "rk-1"), "t1", 1L);
        verify(community).moderate("POST", 12L, "PUBLISH", "合规", "rk-1");

        extension().execute("d8.community.points.adjust", Map.of(
                "actorId", "7", "pointsDelta", "5", "reason", "纠错"), "t1", 1L);
        verify(community).adjustPoints(eq(7L), eq(5), eq("纠错"), anyString());

        extension().execute("d8.community.appeal", Map.of("subjectId", 9), "t1", 1L);
        verify(community).appeal(eq(9L), eq(null), anyString());
    }

    @Test
    void contentReviewDefaultsHumanOriginated() {
        when(content.review(any(), anyString(), any(), anyBoolean())).thenReturn(Map.of("ok", true));

        extension().execute("d8.content.review", Map.of("id", "5", "decision", "approve"), "t1", 1L);

        verify(content).review(5L, "approve", null, false);
    }

    @Test
    void examActionsParseDecimalsAndDefaults() {
        when(exam.aiGrade(any(), any(), any(), anyString())).thenReturn(Map.of("ok", true));
        when(exam.reviewScore(any(), any(), any(), anyBoolean(), anyString())).thenReturn(Map.of("ok", true));

        extension().execute("d8.exam.grade.ai", Map.of(
                "examId", "3", "answerSheetId", "4", "aiScore", "88.5"), "t1", 1L);
        verify(exam).aiGrade(eq(3L), eq(4L), eq(new BigDecimal("88.5")), anyString());

        extension().execute("d8.exam.score.review", Map.of("examId", 3, "answerSheetId", 4), "t1", 1L);
        verify(exam).reviewScore(eq(3L), eq(4L), eq(null), eq(false), anyString());

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d8.exam.grade.ai", Map.of("examId", "not-number"), "t1", 1L));
    }

    @Test
    void qaActionsParseIdsAndDefaultBountyPoints() {
        when(qa.duplicateCheck(any(), any())).thenReturn(Map.of("duplicate", false));
        when(qa.adopt(any(), any(), anyInt(), anyString())).thenReturn(Map.of("ok", true));

        Map<String, Object> check = extension().execute("d8.qa.duplicate.check",
                Map.of("questionId", "55", "content", "重复吗"), "t1", 1L);
        assertEquals(false, check.get("duplicate"));
        verify(qa).duplicateCheck(55L, "重复吗");

        extension().execute("d8.qa.adopt", Map.of("questionId", "55"), "t1", 1L);
        verify(qa).adopt(eq(55L), eq(null), eq(0), anyString());
    }

    @Test
    void missingRequiredArgAndMissingPortFailFast() {
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d8.content.query", Map.of(), "t1", 1L));
        assertTrue(bad.getMessage().contains("contentType"));

        D8ActionExtension noPorts = new D8ActionExtension(provider(null), provider(null), provider(null),
                provider(null), provider(null));
        IllegalStateException ex = assertThrows(IllegalStateException.class,
                () -> noPorts.execute("d8.content.query", Map.of("contentType", "ARTICLE"), "t1", 1L));
        assertTrue(ex.getMessage().contains("D8_PORT_UNAVAILABLE"));
    }

    @Test
    void knowledgeQueryReturnsEmptyListWrapperWhenPortReturnsEmpty() {
        when(knowledge.query(anyString(), any(), any())).thenReturn(List.of());
        Map<String, Object> result = extension().execute("d8.knowledge.query",
                Map.of("knowledgeType", "POLICY"), "t1", 1L);
        assertEquals(0, result.get("count"));
        assertEquals(List.of(), result.get("items"));
    }
}
