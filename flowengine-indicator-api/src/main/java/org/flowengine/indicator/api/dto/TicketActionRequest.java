package org.flowengine.indicator.api.dto;

/**
 * 20261115-chenweihua
 * 工单流转请求体（契约 ticketAction：{id, action, remark?}）。
 * action ∈ approve/reject/feedback/confirm/return（以 TS 契约为准）。
 */
public record TicketActionRequest(String id, String action, String remark) {
}