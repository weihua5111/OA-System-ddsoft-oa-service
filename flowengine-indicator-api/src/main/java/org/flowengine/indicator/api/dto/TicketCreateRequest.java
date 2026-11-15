package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndTicketDraft;

/**
 * 20261115-chenweihua
 * 新建工单请求体（契约 ticketCreate：{data: TicketDraft}）。工单号由后端发号。
 */
public record TicketCreateRequest(IndTicketDraft data) {
}