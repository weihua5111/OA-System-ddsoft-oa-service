package org.flowengine.partner.procurement.domain.model;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 专家回避历史（附录 TenderExpert.avoidHistory 元素）。
 * 20261117-chenweihua：supplierId(字符串雪花)/reason。抽取时命中本标段投标供应商则剔除。
 */
@Data
@Accessors(chain = true)
public class TenderAvoidRecord {
    private String supplierId;
    private String reason;
}