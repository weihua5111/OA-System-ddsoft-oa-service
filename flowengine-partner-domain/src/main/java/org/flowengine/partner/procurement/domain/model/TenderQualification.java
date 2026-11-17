package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 供应商资质（附录 TenderSupplier.qualifications 元素）。
 * 20261117-chenweihua：name/validTo(yyyy-MM-dd)。
 */
@Data
@Accessors(chain = true)
public class TenderQualification {
    private String name;
    private String validTo;
}