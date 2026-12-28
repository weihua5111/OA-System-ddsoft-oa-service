package org.flowengine.studio.application.ai.validation;

/**
 * STUDIO-AI-11：服务端校验上限（防模型输出超大/超深）。
 * <p>默认值故意保守且公开，便于调用方与测试对边界做精确断言。20261227-chenweihua
 */
public record StudioAiValidationLimits(
        int maxNodes,
        int maxDepth,
        int maxTextLength,
        int maxNameLength
) {

    public static final int DEFAULT_MAX_NODES = 500;
    public static final int DEFAULT_MAX_DEPTH = 32;
    public static final int DEFAULT_MAX_TEXT_LENGTH = 2000;
    public static final int DEFAULT_MAX_NAME_LENGTH = 120;

    public StudioAiValidationLimits {
        if (maxNodes < 1 || maxDepth < 1 || maxTextLength < 1 || maxNameLength < 1) {
            throw new IllegalArgumentException("校验上限必须为正整数");
        }
    }

    public static StudioAiValidationLimits defaults() {
        return new StudioAiValidationLimits(DEFAULT_MAX_NODES, DEFAULT_MAX_DEPTH,
                DEFAULT_MAX_TEXT_LENGTH, DEFAULT_MAX_NAME_LENGTH);
    }
}
