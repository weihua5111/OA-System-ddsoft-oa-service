package org.flowengine.studio.application.ai.observability;

/**
 * Studio AI 请求闸门（并发额度/等待队列）的只读指标来源（STUDIO-AI-17）。
 * <p>
 * 由 API 层 {@code StudioAiConcurrencyGuard} 实现并注入告警评估器，
 * 使告警评估位于应用层而不反向依赖 API 层。
 * 20261228-chenweihua STUDIO-AI-17
 */
public interface StudioAiQueueMetricsSource {

    int activeCount();

    int queueSize();

    int queueCapacity();
}
