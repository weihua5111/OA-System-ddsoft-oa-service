package org.flowengine.indicator.api.dto;

/**
 * 保存手工提示语请求体（契约 hintSave：{id, text}）。
 */
public record HintRequest(String id, String text) {
}