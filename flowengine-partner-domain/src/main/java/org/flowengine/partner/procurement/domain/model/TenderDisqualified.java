package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 开标废标条目（附录 OpeningRecord.disqualified 元素）。
 * 20261117-chenweihua：supplierName/reason。
 */
@Data
@Accessors(chain = true)
public class TenderDisqualified {
    private String supplierName;
    private String reason;
}