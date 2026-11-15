package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndAlertInhibition;

/**
 * 20261115-chenweihua
 * 保存抑制配置请求体（契约 inhibitionSave：{inhibition}）。
 */
public record InhibitionSaveRequest(IndAlertInhibition inhibition) {
}