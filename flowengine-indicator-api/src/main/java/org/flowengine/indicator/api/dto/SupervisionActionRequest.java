package org.flowengine.indicator.api.dto;

/**
 * 20261115-chenweihua
 * 督办操作请求体（契约 supervisionAction：{id, action}）。action ∈ urge/complete/delay。
 */
public record SupervisionActionRequest(String id, String action) {
}