package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndAlertRoute;

/**
 * 20261115-chenweihua
 * 保存通知路由请求体（契约 routeSave：{route}）。
 */
public record RouteSaveRequest(IndAlertRoute route) {
}