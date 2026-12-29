package org.flowengine.studio.application.ai.generation;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261228-chenweihua STUDIO-AI-15 审计可追溯与脱敏验收：
 * 审计日志带 traceId（MDC 优先、缺失回退 runId），字段齐全，且不落 prompt 原文/密钥类敏感值。
 */
@Tag("local")
class LoggingGenerationAuditAdapterTest {

    private static String captureOne(GenerationAuditPort.AuditRecord record, Runnable before) {
        Logger logger = (Logger) LoggerFactory.getLogger(LoggingGenerationAuditAdapter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            if (before != null) {
                before.run();
            }
            new LoggingGenerationAuditAdapter().record(record);
            assertEquals(1, appender.list.size(), "审计记录应输出 1 条结构化日志");
            return appender.list.get(0).getFormattedMessage();
        } finally {
            MDC.remove("traceId");
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    @Test
    void auditLineCarriesTraceIdAndStructuredFieldsWithoutPromptOrSecrets() {
        GenerationAuditPort.AuditRecord record = new GenerationAuditPort.AuditRecord(
                "generation.finished", "run-1", "tenant-a", "1001", "EDIT_PAGE", "FAILED",
                4321L, 1, "VALIDATION_FAILED", 120, 30, 456L);

        String line = captureOne(record, () -> MDC.put("traceId", "trace-abc-123"));

        assertTrue(line.contains("action=generation.finished"), line);
        assertTrue(line.contains("traceId=trace-abc-123"), line);
        assertTrue(line.contains("runId=run-1"), line);
        assertTrue(line.contains("tenantId=tenant-a"), line);
        assertTrue(line.contains("userId=1001"), line);
        assertTrue(line.contains("intent=EDIT_PAGE"), line);
        assertTrue(line.contains("status=FAILED"), line);
        assertTrue(line.contains("draftId=4321"), line);
        assertTrue(line.contains("repairCount=1"), line);
        assertTrue(line.contains("errorCode=VALIDATION_FAILED"), line);
        assertTrue(line.contains("promptTokens=120"), line);
        assertTrue(line.contains("completionTokens=30"), line);
        assertTrue(line.contains("latencyMs=456"), line);
        // 审计行只含结构化摘要字段，不得出现 prompt 原文或密钥样式值
        assertFalse(line.contains("prompt="), line);
        assertFalse(line.contains("sk-"), line);
        assertFalse(line.contains("Bearer "), line);
        assertFalse(line.contains("password"), line);
    }

    @Test
    void auditLineFallsBackToRunIdWhenMdcTraceIdMissing() {
        GenerationAuditPort.AuditRecord record = new GenerationAuditPort.AuditRecord(
                "generation.started", "run-fallback-9", "tenant-b", "2002", "CREATE_PAGE", "RUNNING",
                null, 0, null, 0, 0, 0L);

        String line = captureOne(record, () -> MDC.remove("traceId"));

        assertTrue(line.contains("traceId=run-fallback-9"), "无 MDC traceId 时应回退 runId: " + line);
        assertTrue(line.contains("runId=run-fallback-9"), line);
        assertTrue(line.contains("action=generation.started"), line);
    }

    @Test
    void nullRecordIsIgnoredWithoutLogging() {
        Logger logger = (Logger) LoggerFactory.getLogger(LoggingGenerationAuditAdapter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        logger.addAppender(appender);
        try {
            new LoggingGenerationAuditAdapter().record(null);
            assertEquals(0, appender.list.size());
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }
}
