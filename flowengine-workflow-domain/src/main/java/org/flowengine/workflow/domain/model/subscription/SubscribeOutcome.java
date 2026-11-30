package org.flowengine.workflow.domain.model.subscription;

/**
 * 订阅操作结果（领域语义）。
 *
 * <p> 第 6 批新增：等价替换原 infrastructure
 * {@code SubscriptionInfraService.SubscribeResult}——端口返回类型不许泄漏
 * infrastructure 的内部类型，字段逐字一致。
 *
 */
public record SubscribeOutcome(
        String subscribeId,
        boolean success,
        String message
) {}
