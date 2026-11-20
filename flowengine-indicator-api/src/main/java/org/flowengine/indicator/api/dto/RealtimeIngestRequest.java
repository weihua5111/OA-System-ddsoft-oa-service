package org.flowengine.indicator.api.dto;

import org.flowengine.indicator.domain.model.IndRealtimeItem;

import java.util.List;

/**
 * 20261115-chenweihua
 * 批量采集实时值请求体（采集链路：{items: RealtimeItem[]}）。
 * 复用契约模型 IndRealtimeItem 作采集项（与 TicketCreateRequest 包裹 domain 模型同一范式）；
 * value 必填，新增 id 须带 name，curve 若提供须 24 点。
 */
public record RealtimeIngestRequest(List<IndRealtimeItem> items) {
}