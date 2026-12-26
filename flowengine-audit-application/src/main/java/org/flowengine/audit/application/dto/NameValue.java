package org.flowengine.audit.application.dto;

/**
 * 看板分布项：code + 中文标签 + 数值。
 */
public record NameValue(String code, String label, long value) {
}