package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * 开标唱标记录（附录 OpeningRecord.records 元素）。
 * 20261117-chenweihua：supplierName/quoteAmount(万元)/at(yyyy-MM-dd HH:mm:ss)。
 */
@Data
@Accessors(chain = true)
public class TenderOpeningItem {
    private String supplierName;
    private BigDecimal quoteAmount;
    private String at;
}