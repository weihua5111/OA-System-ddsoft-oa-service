package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndAlertSilence;

/**
 * 20261115-chenweihua
 * 保存静默窗口请求体（契约 silenceSave：{silence}）。
 */
public record SilenceSaveRequest(IndAlertSilence silence) {
}