package org.flowengine.studio.application.ai.validation;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * STUDIO-AI-11-WP2：部分成功降级结果（可预览的合法节点 + 错误卡 errors 列表 + 可选重试标记）。
 * <p>
 * 不静默丢错误：{@link #errors()} 始终包含校验器返回的全部问题（error + warning），
 * 因父节点被降级移除而连带移除的子节点会追加 NODE_DROPPED_PARENT_INVALID 说明。
 * 20261227-chenweihua
 */
public final class StudioAiDegradationResult {

    private final boolean degraded;
    private final boolean partial;
    private final boolean retryable;
    private final List<JsonNode> previewableNodes;
    private final JsonNode previewDocument;
    private final List<StudioAiValidationIssue> errors;
    private final FailureCategory failureCategory;

    public StudioAiDegradationResult(boolean degraded,
                                     boolean partial,
                                     boolean retryable,
                                     List<JsonNode> previewableNodes,
                                     JsonNode previewDocument,
                                     List<StudioAiValidationIssue> errors,
                                     FailureCategory failureCategory) {
        this.degraded = degraded;
        this.partial = partial;
        this.retryable = retryable;
        this.previewableNodes = previewableNodes == null ? List.of() : List.copyOf(previewableNodes);
        this.previewDocument = previewDocument;
        this.errors = errors == null ? List.of() : List.copyOf(errors);
        this.failureCategory = failureCategory;
    }

    /** 是否存在阻塞错误而进入降级。 */
    public boolean degraded() {
        return degraded;
    }

    /** 是否部分成功（有错误但仍有可预览的合法节点）。 */
    public boolean partial() {
        return partial;
    }

    /** 建议上层是否提供“重试”入口（仍有阻塞错误且修复轮未用尽）。 */
    public boolean retryable() {
        return retryable;
    }

    public List<JsonNode> previewableNodes() {
        return previewableNodes;
    }

    public boolean hasPreview() {
        return !previewableNodes.isEmpty();
    }

    /** 降级后的预览文档（nodes 仅保留合法节点；dataSources/variables/events/actions 过滤非法条目）。 */
    public JsonNode previewDocument() {
        return previewDocument;
    }

    /** 错误卡：包含校验器的全部问题与降级追加的连带移除说明（顺序稳定）。 */
    public List<StudioAiValidationIssue> errors() {
        return errors;
    }

    public FailureCategory failureCategory() {
        return failureCategory;
    }
}
