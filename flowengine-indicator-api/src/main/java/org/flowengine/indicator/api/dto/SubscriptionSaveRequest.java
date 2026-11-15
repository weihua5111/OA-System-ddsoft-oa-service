package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndSubscription;

/**
 * 20261115-chenweihua
 * 保存订阅请求体（契约 subscriptionSave：{subscription}）。id 由后端生成，前端携带的 id 不被信任。
 */
public record SubscriptionSaveRequest(IndSubscription subscription) {
}