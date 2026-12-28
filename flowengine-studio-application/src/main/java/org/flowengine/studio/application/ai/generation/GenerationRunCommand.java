package org.flowengine.studio.application.ai.generation;

import org.flowengine.studio.domain.ai.generation.GenerationIntent;

import java.util.Locale;

/**
 * 一次生成 run 的入参（显式身份 + 显式租户，避免异步线程丢失登录上下文）。
 * 20261227-chenweihua STUDIO-AI-08 WP1
 * 20261227-chenweihua STUDIO-AI-09：末尾追加新建目标与模板/Block 起点字段（保留 16 参构造兼容既有调用方）。
 * 20261227-chenweihua STUDIO-AI-10：末尾追加 baseRevision（多轮按元素 id Patch 模式触发条件之一；
 * 保留 16 参/21 参构造兼容既有调用方）。
 */
public record GenerationRunCommand(
        String tenantId,
        Long userId,
        boolean admin,
        GenerationIntent intent,
        Long projectId,
        Long pageId,
        String sessionId,
        String workaiRunId,
        String modelKey,
        String prompt,
        String pageContext,
        String selectionContext,
        int maxOutputTokens,
        String referenceType,
        String referenceRef,
        long timeoutMs,
        String targetType,
        String projectName,
        String projectType,
        String templateId,
        String blockId,
        Integer baseRevision
) {

    public static final int DEFAULT_MAX_OUTPUT_TOKENS = 4096;
    public static final long DEFAULT_TIMEOUT_MS = 300_000L;
    private static final int MAX_PROMPT_CHARS = 20_000;

    /** 兼容 STUDIO-AI-08 既有构造签名（不指定新建目标与起点）。 */
    public GenerationRunCommand(String tenantId, Long userId, boolean admin, GenerationIntent intent,
                                Long projectId, Long pageId, String sessionId, String workaiRunId,
                                String modelKey, String prompt, String pageContext, String selectionContext,
                                int maxOutputTokens, String referenceType, String referenceRef, long timeoutMs) {
        this(tenantId, userId, admin, intent, projectId, pageId, sessionId, workaiRunId, modelKey, prompt,
                pageContext, selectionContext, maxOutputTokens, referenceType, referenceRef, timeoutMs,
                null, null, null, null, null, null);
    }

    /** 兼容 STUDIO-AI-09 既有构造签名（不指定 baseRevision，走整页生成路径）。 */
    public GenerationRunCommand(String tenantId, Long userId, boolean admin, GenerationIntent intent,
                                Long projectId, Long pageId, String sessionId, String workaiRunId,
                                String modelKey, String prompt, String pageContext, String selectionContext,
                                int maxOutputTokens, String referenceType, String referenceRef, long timeoutMs,
                                String targetType, String projectName, String projectType, String templateId,
                                String blockId) {
        this(tenantId, userId, admin, intent, projectId, pageId, sessionId, workaiRunId, modelKey, prompt,
                pageContext, selectionContext, maxOutputTokens, referenceType, referenceRef, timeoutMs,
                targetType, projectName, projectType, templateId, blockId, null);
    }

    public GenerationRunCommand {
        tenantId = tenantId == null || tenantId.isBlank() ? "000000" : tenantId.trim();
        if (userId == null) {
            throw new IllegalArgumentException("用户身份不能为空");
        }
        if (prompt == null || prompt.isBlank()) {
            throw new IllegalArgumentException("prompt 不能为空");
        }
        if (prompt.length() > MAX_PROMPT_CHARS) {
            throw new IllegalArgumentException("prompt 不能超过 " + MAX_PROMPT_CHARS + " 个字符");
        }
        intent = intent == null ? (pageId == null ? GenerationIntent.CREATE_PAGE : GenerationIntent.EDIT_PAGE) : intent;
        maxOutputTokens = maxOutputTokens <= 0
                ? DEFAULT_MAX_OUTPUT_TOKENS
                : Math.min(Math.max(maxOutputTokens, 128), 32_768);
        timeoutMs = timeoutMs <= 0 ? DEFAULT_TIMEOUT_MS : timeoutMs;
        pageContext = pageContext == null ? "{}" : pageContext;
        selectionContext = selectionContext == null ? "{}" : selectionContext;
        targetType = blankToNull(targetType);
        if (targetType != null) {
            targetType = targetType.toUpperCase(Locale.ROOT);
        }
        projectName = blankToNull(projectName);
        projectType = blankToNull(projectType);
        templateId = blankToNull(templateId);
        blockId = blankToNull(blockId);
        if (baseRevision != null && baseRevision < 0) {
            baseRevision = null;
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
