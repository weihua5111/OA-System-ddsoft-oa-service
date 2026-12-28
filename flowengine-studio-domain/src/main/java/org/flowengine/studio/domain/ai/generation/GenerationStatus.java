package org.flowengine.studio.domain.ai.generation;

/**
 * Studio AI 生成 run 状态机的终态/运行态集合。
 * 20261227-chenweihua STUDIO-AI-08
 */
public enum GenerationStatus {
    RUNNING,
    SUCCEEDED,
    FAILED,
    CANCELLED
}
