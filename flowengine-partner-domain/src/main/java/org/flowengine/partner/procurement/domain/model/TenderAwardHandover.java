package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 定标移交（附录 Award.handover，可选对象，fe_tender_award.handover text 列）。
 * 20261117-chenweihua：contractId?/orderId?/at。移交只回传 id（HT-{lotId}-01 / PO-{lotId}-01），不写既有模块。
 * 类型化子对象（非 JsonTextSerializer）：null 时输出 null，避免空数组误形状。
 */
@Data
@Accessors(chain = true)
public class TenderAwardHandover {
    private String contractId;
    private String orderId;
    private String at;
}